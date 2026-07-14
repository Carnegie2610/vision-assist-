package com.visionassist.app.ui

import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.visionassist.app.R
import com.visionassist.app.data.AppDatabase
import com.visionassist.app.data.SavedDocument
import com.visionassist.app.databinding.ActivitySavedHistoryBinding
import com.visionassist.app.feedback.HapticController
import com.visionassist.app.feedback.SpeechController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Browsable list over shake-saved documents (see MainActivity.saveCurrentBuffer()
 * and data/SavedDocument.kt). Reuses the same swipe-to-browse,
 * double-tap-to-act interaction pattern as OnboardingActivity. Reached only
 * from the onboarding picker; back navigation returns there rather than
 * exiting the app.
 */
class SavedHistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySavedHistoryBinding
    private lateinit var hapticController: HapticController
    private lateinit var speechController: SpeechController
    private lateinit var gestureDetector: GestureDetector

    private var documents: List<SavedDocument> = emptyList()
    private var selectedIndex = 0

    companion object {
        private const val SWIPE_MIN_DISTANCE = 100
        private const val SWIPE_MIN_VELOCITY = 100
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySavedHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        hapticController = HapticController(this)
        speechController = SpeechController(this)

        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                replaySelected()
                return true
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null || documents.isEmpty()) return false
                val deltaX = e2.x - e1.x
                val deltaY = e2.y - e1.y
                if (abs(deltaX) > abs(deltaY) &&
                    abs(deltaX) > SWIPE_MIN_DISTANCE &&
                    abs(velocityX) > SWIPE_MIN_VELOCITY
                ) {
                    if (deltaX > 0) selectPrevious() else selectNext()
                    return true
                }
                return false
            }
        })
        binding.root.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
        }

        loadDocuments()
    }

    override fun onDestroy() {
        super.onDestroy()
        speechController.shutdown()
    }

    private fun loadDocuments() {
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                AppDatabase.getInstance(this@SavedHistoryActivity).savedDocumentDao().getAll()
            }
            documents = loaded
            selectedIndex = 0
            if (documents.isEmpty()) {
                binding.entrySummary.text = getString(R.string.saved_history_empty)
                binding.positionLabel.text = ""
                speechController.announce(getString(R.string.saved_history_empty))
            } else {
                updateSelection(speak = true)
            }
        }
    }

    private fun selectNext() {
        selectedIndex = (selectedIndex + 1) % documents.size
        hapticController.doubleVibePulse()
        updateSelection(speak = true)
    }

    private fun selectPrevious() {
        selectedIndex = (selectedIndex - 1 + documents.size) % documents.size
        hapticController.doubleVibePulse()
        updateSelection(speak = true)
    }

    private fun updateSelection(speak: Boolean) {
        val doc = documents.getOrNull(selectedIndex) ?: return
        binding.entrySummary.text = doc.summary
        binding.positionLabel.text =
            getString(R.string.saved_history_position_format, selectedIndex + 1, documents.size)
        if (speak) {
            speechController.announce(doc.summary)
        }
    }

    private fun replaySelected() {
        val doc = documents.getOrNull(selectedIndex) ?: return
        speechController.speak(doc.summary)
    }
}
