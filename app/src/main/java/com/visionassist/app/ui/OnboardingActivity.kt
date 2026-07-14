package com.visionassist.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import androidx.appcompat.app.AppCompatActivity
import com.visionassist.app.R
import com.visionassist.app.databinding.ActivityOnboardingBinding
import com.visionassist.app.feedback.HapticController
import com.visionassist.app.feedback.SpeechController
import kotlin.math.abs

/**
 * Entry point of the app (see AndroidManifest.xml). Presents a swipeable
 * picker between Reader Mode and Saved History rather than diving straight
 * into a capture-ready camera screen. Also the screen returned to when
 * either destination activity's back navigation fires (see MainActivity /
 * SavedHistoryActivity), so a "session" always begins and ends here.
 */
class OnboardingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOnboardingBinding
    private lateinit var hapticController: HapticController
    private lateinit var speechController: SpeechController
    private lateinit var gestureDetector: GestureDetector

    private enum class Option(val labelRes: Int) {
        READER_MODE(R.string.option_reader_mode),
        SAVED_HISTORY(R.string.option_saved_history)
    }

    private val options = Option.entries.toTypedArray()
    private var selectedIndex = 0

    companion object {
        private const val SWIPE_MIN_DISTANCE = 100
        private const val SWIPE_MIN_VELOCITY = 100
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        hapticController = HapticController(this)
        speechController = SpeechController(this)

        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                launchSelectedOption()
                return true
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null) return false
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
    }

    override fun onResume() {
        super.onResume()
        updateSelection(speak = true)
    }

    override fun onDestroy() {
        super.onDestroy()
        speechController.shutdown()
    }

    private fun selectNext() {
        selectedIndex = (selectedIndex + 1) % options.size
        hapticController.doubleVibePulse()
        updateSelection(speak = true)
    }

    private fun selectPrevious() {
        selectedIndex = (selectedIndex - 1 + options.size) % options.size
        hapticController.doubleVibePulse()
        updateSelection(speak = true)
    }

    private fun updateSelection(speak: Boolean) {
        val option = options[selectedIndex]
        binding.optionLabel.text = getString(option.labelRes)
        if (speak) {
            speechController.announce(getString(option.labelRes))
        }
    }

    private fun launchSelectedOption() {
        val target = when (options[selectedIndex]) {
            Option.READER_MODE -> MainActivity::class.java
            Option.SAVED_HISTORY -> SavedHistoryActivity::class.java
        }
        startActivity(Intent(this, target))
    }
}
