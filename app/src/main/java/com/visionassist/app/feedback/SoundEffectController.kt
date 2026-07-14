package com.visionassist.app.feedback

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Non-speech audio cues for the OCR/Read Aloud flow, per specs/function3.md
 * Flow B: shutter click on capture, a low rhythmic tick while processing,
 * and a low hum on readout completion ("End of text").
 *
 * All three cues use ToneGenerator on STREAM_MUSIC — the same stream TTS
 * speech plays on. Originally the shutter click used MediaActionSound and
 * the tones used STREAM_NOTIFICATION; both were reported inaudible on a
 * real device even though TTS speech played fine. Root cause: (a)
 * MediaActionSound.load() is asynchronous and playing before it completes
 * silently no-ops, and (b) STREAM_NOTIFICATION can be muted/lowered
 * independently of the media/ringtone volume the user actually has up.
 * Using one synchronous API on one consistently-audible stream for all
 * three cues avoids both problems.
 */
class SoundEffectController {

    private val toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 80)

    /** Short, sharp tone confirming a frame was captured. */
    fun playShutterClick() {
        toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP2, 100)
    }

    /** Short beep signaling background processing (OCR) is running. */
    fun playProcessingTick() {
        toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
    }

    /** Low hum signaling the readout has reached the end ("End of text"). */
    fun playEndOfTextHum() {
        toneGenerator.startTone(ToneGenerator.TONE_PROP_ACK, 300)
    }

    fun release() {
        toneGenerator.release()
    }
}
