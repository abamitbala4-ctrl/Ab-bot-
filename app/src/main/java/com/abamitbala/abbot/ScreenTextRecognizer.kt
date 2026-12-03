
package com.abamitbala.abbot

import android.graphics.Bitmap
import android.graphics.Rect
import android.util.Log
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
        private set

    @Synchronized
    fun analyze(
        bitmap: Bitmap,
        onSuccess: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {

        if (bitmap.isRecycled) {
            onError(IllegalStateException("Bitmap is recycled"))
            return
        }

        if (isProcessing) {
            onError(IllegalStateException("OCR already running"))
            return
        }

        isProcessing = true

        try {

            val image = InputImage.fromBitmap(bitmap, 0)

            recognizer.process(image)
                .addOnSuccessListener { result: Text ->

                    try {

                        latestText = result.text

                        latestBlocks = result.textBlocks.mapNotNull { block ->

                            val bounds: Rect =
                                block.boundingBox ?: return@mapNotNull null

                            DetectedTextBlock(
                                text = block.text,
                                left = bounds.left,
                                top = bounds.top,
                                right = bounds.right,
                                bottom = bounds.bottom
                            )
                        }

                        onSuccess(result.text)

                    } catch (e: Exception) {

                        Log.e("AB_BOT_OCR", "OCR result error", e)
                        onError(e)

                    } finally {
                        isProcessing = false
                    }
                }
                .addOnFailureListener { error ->

                    isProcessing = false
                    Log.e("AB_BOT_OCR", "OCR failed", error)
                    onError(error)
                }

        } catch (e: Exception) {

            isProcessing = false
            Log.e("AB_BOT_OCR", "OCR start failed", e)
            onError(e)
        }
    }

    fun close() {
        recognizer.close()
        latestText = ""
        latestBlocks = emptyList()
        isProcessing = false
    }
}
