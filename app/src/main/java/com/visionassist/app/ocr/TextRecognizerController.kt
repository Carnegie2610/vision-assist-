package com.visionassist.app.ocr

import android.media.Image
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * On-device OCR via ML Kit Text Recognition (specs/function-2.md §3, plan
 * step 18). Unlike the OpenCV path, ML Kit's model is delivered/managed by
 * Google Play Services at runtime and has no NDK/native-library dependency
 * of our own — it is unaffected by the OpenCV libc++_shared.so blocker
 * (see specs/plan.md).
 */
class TextRecognizerController {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /**
     * Recognizes text from a camera frame. [rotationDegrees] should match
     * the frame's rotation (e.g. from ImageProxy.imageInfo.rotationDegrees).
     */
    fun recognize(
        mediaImage: Image,
        rotationDegrees: Int,
        onSuccess: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val inputImage = InputImage.fromMediaImage(mediaImage, rotationDegrees)
        recognizer.process(inputImage)
            .addOnSuccessListener { text -> onSuccess(text.text) }
            .addOnFailureListener { e -> onFailure(e) }
    }

    fun close() {
        recognizer.close()
    }
}
