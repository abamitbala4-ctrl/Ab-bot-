
package com.abamitbala.abbot

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

data class DetectedTextBlock(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)

object ScreenTextRecognizer {

    private val recognizer = TextRecognition.getClient(
        TextRecognizerOptions.DEFAULT_OPTIONS
    )

    @Volatile
    var latestText: String = ""

    @Volatile
    var latestBlocks: List<DetectedTextBlock> = emptyList()

    @Volatile
    var isProcessing: Boolean = false

    fun analyze(
        bitmap: Bitmap,
        onSuccess: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (isProcessing || bitmap.isRecycled) return

        isProcessing = true

        val image = InputImage.fromBitmap(bitmap, 0)

        recognizer.process(image)
            .addOnSuccessListener { result: Text ->

                latestText = result.text

                latestBlocks = result.textBlocks.mapNotNull { block ->
                    val bounds: Rect = block.boundingBox ?: return@mapNotNull null

                    DetectedTextBlock(
                        text = block.text,
                        left = bounds.left,
                        top = bounds.top,
                        right = bounds.right,
                        bottom = bounds.bottom
                    )
                }

                onSuccess(result.text)
                isProcessing = false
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
