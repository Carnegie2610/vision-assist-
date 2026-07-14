package com.visionassist.app.ui

import android.view.MotionEvent
import kotlin.math.abs

/**
 * Detects a two-finger horizontal swipe (specs/function3.md Flow B review
 * gestures: rewind/skip 10s). GestureDetector does not support multi-touch
 * swipes natively, so this tracks the average X/Y of exactly two pointers
 * across the gesture and classifies it on ACTION_UP.
 */
class TwoFingerSwipeDetector(
    private val onSwipeLeft: () -> Unit,
    private val onSwipeRight: () -> Unit
) {
    private var startX = 0f
    private var startY = 0f
    private var tracking = false

    companion object {
        private const val MIN_HORIZONTAL_DISTANCE = 150f
        private const val MAX_VERTICAL_DRIFT = 200f
    }

    /** Returns true if the event was consumed as part of a two-finger gesture. */
    fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount == 2) {
                    startX = averageX(event)
                    startY = averageY(event)
                    tracking = true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (tracking && event.pointerCount != 2) {
                    tracking = false
                }
            }
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> {
                if (tracking && event.pointerCount == 2) {
                    val deltaX = averageX(event) - startX
                    val deltaY = averageY(event) - startY
                    tracking = false
                    if (abs(deltaY) < MAX_VERTICAL_DRIFT && abs(deltaX) > MIN_HORIZONTAL_DISTANCE) {
                        if (deltaX > 0) onSwipeRight() else onSwipeLeft()
                        return true
                    }
                }
            }
        }
        return false
    }

    private fun averageX(event: MotionEvent): Float =
        (event.getX(0) + event.getX(1)) / 2f

    private fun averageY(event: MotionEvent): Float =
        (event.getY(0) + event.getY(1)) / 2f
}
