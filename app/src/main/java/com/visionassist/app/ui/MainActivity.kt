package com.visionassist.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Range
import android.view.GestureDetector
import android.view.MotionEvent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.visionassist.app.R
import com.visionassist.app.camera.TorchController
import com.visionassist.app.data.AppDatabase
import com.visionassist.app.data.SavedDocument
import com.visionassist.app.databinding.ActivityMainBinding
import com.visionassist.app.feedback.HapticController
import com.visionassist.app.feedback.SoundEffectController
import com.visionassist.app.feedback.SpeechController
import com.visionassist.app.ocr.DocumentParser
import com.visionassist.app.ocr.TextRecognizerController
import com.visionassist.app.sensors.BatteryLevelProvider
import com.visionassist.app.sensors.MotionSensorManager
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * Reader / Read-Aloud Mode only — Currency Mode (Phase 2, ORB/homography
 * matching) is abandoned; see specs/plan.md "Scope Decision" for why.
 *
 * Covers: CameraX preview + sensor/haptic/TTS/torch foundation (Phase 1),
 * double-tap OCR capture with NLP summary (Phase 3 steps 18-20). Perspective
 * transform / adaptive thresholding / blur detection (Phase 3 steps 15-17)
 * are also dropped (OpenCV-dependent). Remaining Phase 4 gestures (two-finger
 * rewind/skip, shake-to-save) and Phase 5 visual polish are still pending.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var sensorManager: MotionSensorManager
    private lateinit var hapticController: HapticController
    private lateinit var speechController: SpeechController
    private lateinit var soundEffectController: SoundEffectController
    private lateinit var textRecognizer: TextRecognizerController
    private lateinit var gestureDetector: GestureDetector
    private lateinit var twoFingerSwipeDetector: TwoFingerSwipeDetector
    private val torchController = TorchController()
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private var imageCapture: ImageCapture? = null
    private var cameraProvider: ProcessCameraProvider? = null

    // IoT power-preservation loop (specs/function3.md §3.C): throttle camera
    // FPS after 30s of gyroscope stillness, restore on motion.
    private val stillnessHandler = Handler(Looper.getMainLooper())
    private var isThrottled = false
    // Tracks whether the 30s timer is currently counting down. Without this,
    // handleGyroForPowerLoop re-armed postDelayed() on every single still
    // gyro reading (~50/sec at SENSOR_DELAY_GAME) instead of once per
    // still-period, so a single momentary noise spike above threshold would
    // restart the whole 30s wait — in practice the timer almost never
    // survived long enough to fire on real hardware.
    private var isStillnessTimerArmed = false
    private val stillnessRunnable = Runnable {
        isStillnessTimerArmed = false
        enterThrottledFps()
    }

    companion object {
        private const val STILLNESS_TIMEOUT_MS = 30_000L
        private const val GYRO_STILL_THRESHOLD = 0.15f
        private val FULL_FPS_RANGE = Range(5, 5)
        private val THROTTLED_FPS_RANGE = Range(1, 1)
    }

    private var latestLux: Float = -1f
    private var latestGyro: Float = 0f
    // Last OCR readout, kept for shake-to-save and single-tap replay
    // (specs/function3.md §3.B). null until the first successful capture.
    private var currentBuffer: DocumentParser.ParseResult? = null
    private var currentBufferRawText: String? = null

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startCameraPreview()
            } else {
                binding.statusText.text = getString(R.string.status_camera_permission_denied)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        hapticController = HapticController(this)
        speechController = SpeechController(this)
        soundEffectController = SoundEffectController()
        textRecognizer = TextRecognizerController()
        sensorManager = MotionSensorManager(this)

        speechController.onSpeechFinished = {
            soundEffectController.playEndOfTextHum()
            speechController.announce("End of text.")
        }
        speechController.onProgressChanged = { percent ->
            binding.readingProgressBar.progress = percent
        }

        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                captureForOcr()
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (!speechController.hasBuffer) {
                    return true
                }
                if (speechController.hasFinishedReadout) {
                    speechController.replay()
                } else {
                    speechController.togglePauseResume()
                }
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                hapticController.shortClick()
                speechController.cycleSpeechRate()
            }
        })
        twoFingerSwipeDetector = TwoFingerSwipeDetector(
            onSwipeLeft = { speechController.skipForward() },
            onSwipeRight = { speechController.rewind() }
        )
        binding.root.setOnTouchListener { _, event ->
            val consumedByTwoFinger = twoFingerSwipeDetector.onTouchEvent(event)
            if (!consumedByTwoFinger) {
                gestureDetector.onTouchEvent(event)
            }
            true
        }
        sensorManager.onLuxChanged = { lux ->
            latestLux = lux
            updateStatusText()
        }
        sensorManager.onGyroscopeMagnitude = { magnitude ->
            latestGyro = magnitude
            updateStatusText()
            handleGyroForPowerLoop(magnitude)
        }
        sensorManager.onShakeDetected = { saveCurrentBuffer() }

        if (hasCameraPermission()) {
            startCameraPreview()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
        }

        hapticController.longSmoothPulse()
        speechController.announce("Reader Mode active.")
    }

    override fun onResume() {
        super.onResume()
        sensorManager.start()
    }

    override fun onPause() {
        super.onPause()
        sensorManager.stop()
        hapticController.stopContinuous()
    }

    override fun onDestroy() {
        super.onDestroy()
        stillnessHandler.removeCallbacks(stillnessRunnable)
        speechController.shutdown()
        soundEffectController.release()
        textRecognizer.close()
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun startCameraPreview(targetFpsRange: Range<Int> = FULL_FPS_RANGE) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val provider = cameraProviderFuture.get()
            cameraProvider = provider

            val preview = Preview.Builder()
                .setTargetFrameRate(targetFpsRange)
                .build()
                .also { it.setSurfaceProvider(binding.cameraPreview.surfaceProvider) }

            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                provider.unbindAll()
                val camera = provider.bindToLifecycle(
                    this, cameraSelector, preview, capture
                )
                imageCapture = capture
                torchController.attach(camera)
                updateStatusText()
            } catch (exc: Exception) {
                binding.statusText.text = getString(R.string.status_camera_init_failed)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /**
     * IoT power-preservation loop (specs/function3.md §3.C): 30s of
     * gyroscope stillness throttles the capture thread from 5 FPS to 1 FPS;
     * motion detected ramps back to full speed with a subtle click.
     */
    private fun handleGyroForPowerLoop(magnitude: Float) {
        val isStill = magnitude < GYRO_STILL_THRESHOLD
        if (isStill) {
            if (!isThrottled && !isStillnessTimerArmed) {
                isStillnessTimerArmed = true
                stillnessHandler.postDelayed(stillnessRunnable, STILLNESS_TIMEOUT_MS)
            }
        } else {
            if (isStillnessTimerArmed) {
                stillnessHandler.removeCallbacks(stillnessRunnable)
                isStillnessTimerArmed = false
            }
            if (isThrottled) {
                exitThrottledFps()
            }
        }
    }

    private fun enterThrottledFps() {
        isThrottled = true
        startCameraPreview(THROTTLED_FPS_RANGE)
    }

    private fun exitThrottledFps() {
        isThrottled = false
        startCameraPreview(FULL_FPS_RANGE)
        hapticController.shortClick()
    }

    /**
     * OCR capture trigger (specs/function3.md Flow B: double-tap → capture
     * → OCR → NLP summary). Motion-gated capture delay (gyroscope steady
     * state) is not yet wired here — see Phase 3 remainder in specs/plan.md.
     */
    private fun captureForOcr() {
        val capture = imageCapture ?: return
        if (latestLux >= 0) {
            torchController.triggerIfDark(latestLux)
        }
        capture.takePicture(
            analysisExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    runOnUiThread {
                        soundEffectController.playShutterClick()
                        torchController.setTorch(false)
                    }
                    val mediaImage = image.image
                    if (mediaImage == null) {
                        image.close()
                        return
                    }
                    runOnUiThread { soundEffectController.playProcessingTick() }
                    textRecognizer.recognize(
                        mediaImage,
                        image.imageInfo.rotationDegrees,
                        onSuccess = { rawText ->
                            image.close()
                            runOnUiThread { handleOcrResult(rawText) }
                        },
                        onFailure = { _ ->
                            image.close()
                            runOnUiThread {
                                speechController.announce("Could not read text. Please try again.")
                            }
                        }
                    )
                }

                override fun onError(exception: ImageCaptureException) {
                    runOnUiThread {
                        speechController.announce("Capture failed. Please try again.")
                    }
                }
            }
        )
    }

    private fun handleOcrResult(rawText: String) {
        if (rawText.isBlank()) {
            speechController.announce("No text found.")
            return
        }
        val result = DocumentParser.parse(rawText)
        currentBuffer = result
        currentBufferRawText = rawText
        binding.readoutBanner.text = result.summary
        speechController.speak(result.summary)
    }

    /**
     * Shake-to-save (specs/function3.md §3.B): persists the current readout
     * buffer to Room, plays a "folder slide" style confirmation cue. No-op
     * if nothing has been captured yet.
     */
    private fun saveCurrentBuffer() {
        val buffer = currentBuffer ?: return
        val rawText = currentBufferRawText ?: return

        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                AppDatabase.getInstance(this@MainActivity).savedDocumentDao().insert(
                    SavedDocument(
                        summary = buffer.summary,
                        rawText = rawText,
                        savedAtEpochMillis = System.currentTimeMillis()
                    )
                )
            }
            soundEffectController.playProcessingTick()
            speechController.announce("Document saved.")
        }
    }

    /**
     * Persistent status bar (specs/function4.md §2 mockup: "STATUS: ONLINE
     * (5 FPS) ... Battery: 94%"). FPS reflects the IoT power-loop state.
     */
    private fun updateStatusText() {
        val fps = if (isThrottled) 1 else 5
        binding.statusText.text = getString(R.string.status_online_fps, fps)
        binding.batteryText.text =
            getString(R.string.battery_format, BatteryLevelProvider.getBatteryPercent(this))
    }
}
