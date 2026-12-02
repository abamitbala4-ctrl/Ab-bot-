
package com.abamitbala.abbot

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

object ScreenTextRecognizer {

    private val recognizer = TextRecognition.getClient(
        TextRecognizerOptions.DEFAULT_OPTIONS
    )

    @Volatile
    var latestText: String = ""

    @Volatile
    var isProcessing: Boolean = false

    fun analyze(
        bitmap: Bitmap,
        onSuccess: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (isProcessing) return

        isProcessing = true

        val image = InputImage.fromBitmap(bitmap, 0)

        recognizer.process(image)
            .addOnSuccessListener { result: Text ->

                val detectedText = result.text

                latestText = detectedText

                isProcessing = false

                onSuccess(detectedText)
            }
            .addOnFailureListener { error ->

                isProcessing = false

                onError(error)
            }
    }

    fun close() {
        recognizer.close()
        isProcessing = false
    }
}
