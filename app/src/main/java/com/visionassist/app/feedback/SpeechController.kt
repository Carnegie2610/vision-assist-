package com.visionassist.app.feedback

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

/**
 * TTS wrapper with pause/resume/rewind/skip semantics for the OCR readout
 * review gestures (specs/function3.md, Flow B). Utterances are split into
 * sentence-sized chunks so playback position can be tracked and rewound
 * without needing raw audio seeking.
 */
class SpeechController(context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false

    // Pending call queued before the TTS engine finished initializing.
    // Tracks *which* method was invoked (announce vs. speak) so it's
    // replayed the same way once ready — using speak() for everything
    // caused a one-off announce() to be treated as a full "readout" and
    // immediately fire onSpeechFinished (spurious "End of text.").
    private sealed class PendingCall {
        data class Announce(val text: String) : PendingCall()
        data class Speak(val text: String) : PendingCall()
    }
    private var pendingCall: PendingCall? = null

    private var chunks: List<String> = emptyList()
    private var currentChunkIndex = 0
    private var isPaused = false
    private var isFinished = false

    // Speech rate presets, cycled via long-press (see MainActivity). Order
    // matters: cycling always advances to the next entry, wrapping around.
    private val ratePresets = listOf(
        1.0f to "Normal speed",
        1.5f to "Fast speed",
        2.0f to "Very fast speed",
        0.75f to "Slow speed"
    )
    private var ratePresetIndex = 0

    var onSpeechFinished: (() -> Unit)? = null

    /** Fired whenever playback position changes — drives the reading progress bar (specs/function4.md §3B). */
    var onProgressChanged: ((percent: Int) -> Unit)? = null

    /** True once a readout has completed (per Flow B "standby" state) — a single-tap in this state should replay, not pause/resume. */
    val hasFinishedReadout: Boolean get() = isFinished

    /** True if there is a loaded document buffer to replay/pause/resume/rewind. */
    val hasBuffer: Boolean get() = chunks.isNotEmpty()

    /** 0-100 position through the current readout, by sentence-chunk index. */
    val progressPercent: Int
        get() = if (chunks.isEmpty()) 0
        else (((currentChunkIndex + 1) * 100) / chunks.size).coerceIn(0, 100)

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                ready = true
                when (val pending = pendingCall) {
                    is PendingCall.Announce -> announce(pending.text)
                    is PendingCall.Speak -> speak(pending.text)
                    null -> Unit
                }
                pendingCall = null
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                // Guard against one-off announce() calls (e.g. "Reader Mode
                // active.", "End of text." itself) being mistaken for the
                // end of a real multi-chunk readout.
                if (chunks.isEmpty() || isFinished) return

                if (!isPaused && currentChunkIndex >= chunks.size - 1) {
                    isFinished = true
                    onProgressChanged?.invoke(100)
                    onSpeechFinished?.invoke()
                } else if (!isPaused) {
                    currentChunkIndex++
                    onProgressChanged?.invoke(progressPercent)
                    speakCurrentChunk()
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = Unit
        })
    }

    /** Speaks a short, one-off announcement (e.g. "Ten dollars", mode switch cues). Does not affect chunk/readout state. */
    fun announce(text: String) {
        if (!ready) {
            pendingCall = PendingCall.Announce(text)
            return
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    /** Loads a full document readout, splitting into sentence chunks for review gestures. */
    fun speak(fullText: String) {
        if (!ready) {
            pendingCall = PendingCall.Speak(fullText)
            return
        }
        chunks = fullText.split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }
        currentChunkIndex = 0
        isPaused = false
        isFinished = false
        onProgressChanged?.invoke(progressPercent)
        speakCurrentChunk()
    }

    fun pause() {
        isPaused = true
        tts?.stop()
    }

    fun resume() {
        if (!isPaused) return
        isPaused = false
        speakCurrentChunk()
    }

    fun togglePauseResume() {
        if (isPaused) resume() else pause()
    }

    /** Rewinds ~10s of readout, approximated as going back one sentence chunk. */
    fun rewind() {
        currentChunkIndex = (currentChunkIndex - 1).coerceAtLeast(0)
        onProgressChanged?.invoke(progressPercent)
        if (!isPaused) speakCurrentChunk()
    }

    /** Skips ~10s of readout, approximated as advancing one sentence chunk. */
    fun skipForward() {
        currentChunkIndex = (currentChunkIndex + 1).coerceAtMost((chunks.size - 1).coerceAtLeast(0))
        onProgressChanged?.invoke(progressPercent)
        if (!isPaused) speakCurrentChunk()
    }

    /** Replays the current buffer from the beginning without re-running capture/OCR. */
    fun replay() {
        currentChunkIndex = 0
        isPaused = false
        isFinished = false
        onProgressChanged?.invoke(progressPercent)
        speakCurrentChunk()
    }

    private fun speakCurrentChunk() {
        if (chunks.isEmpty() || currentChunkIndex !in chunks.indices) return
        tts?.speak(
            chunks[currentChunkIndex],
            TextToSpeech.QUEUE_FLUSH,
            null,
            UUID.randomUUID().toString()
        )
    }

    /**
     * Cycles to the next speech rate preset (long-press gesture) and speaks
     * the new preset name aloud as confirmation, since this app has no
     * visual-only way to convey the change.
     */
    fun cycleSpeechRate() {
        ratePresetIndex = (ratePresetIndex + 1) % ratePresets.size
        val (rate, label) = ratePresets[ratePresetIndex]
        tts?.setSpeechRate(rate)
        announce(label)
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
    }
}
