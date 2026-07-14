package com.visionassist.app.camera

import androidx.camera.core.Camera

/**
 * Torch control gated on ambient lux, per specs/function-1.md §2A and
 * specs/function-2.md §2A: triggers at medium brightness when a scan is
 * requested in a dark environment (~<50 lux), avoiding harsh glare spots.
 *
 * Uses CameraX's Camera.cameraControl.enableTorch() rather than the raw
 * CameraManager.setTorchMode() API — CameraX owns the camera2 session once
 * bound (see MainActivity), and the raw API silently fails/throws if another
 * client already holds the session.
 */
class TorchController {

    private var camera: Camera? = null
    private var torchOn = false

    companion object {
        const val LUX_THRESHOLD = 50f
    }

    fun attach(camera: Camera) {
        this.camera = camera
    }

    /** Enables torch only if lux is below threshold and it isn't already on. */
    fun triggerIfDark(currentLux: Float) {
        if (currentLux < LUX_THRESHOLD && !torchOn) {
            setTorch(true)
        }
    }

    fun setTorch(enabled: Boolean) {
        val control = camera?.cameraControl ?: return
        control.enableTorch(enabled)
        torchOn = enabled
    }
}
