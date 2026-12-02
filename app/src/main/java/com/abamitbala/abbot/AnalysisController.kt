
package com.abamitbala.abbot

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper

data class AnalysisSnapshot(
    val market: String,
    val price: Double?,
    val time: String?,
    val signal: TradeSignal,
    val confidence: Int,
    val reason: String,
    val detectedText: String,
    val candleCount: Int,
    val updatedAt: Long
)

object AnalysisController {

    @Volatile
    var latestResult: AnalysisSnapshot? = null
        private set

    @Volatile
    var isAnalyzing = false
        private set

    private val mainHandler = Handler(Looper.getMainLooper())

    fun analyze(
        bitmap: Bitmap,
        onComplete: (AnalysisSnapshot) -> Unit = {}
    ) {
        if (isAnalyzing || bitmap.isRecycled) return

        isAnalyzing = true

        val safeBitmap = try {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } catch (e: Exception) {
            null
        }

        if (safeBitmap == null) {
            isAnalyzing = false
            return
        }

        ScreenTextRecognizer.analyze(
            safeBitmap,
            onSuccess = { text ->

                try {
                    val marketData = MarketDataExtractor.extract(text)

                    val candles = CandleAnalyzer.analyze(
                        safeBitmap
                    )

                    val signalResult = SignalEngine.analyze(
                        candles
                    )

                    val snapshot = AnalysisSnapshot(
                        market = marketData.marketName,
                        price = marketData.price,
                        time = marketData.timeText,
                        signal = signalResult.signal,
                        confidence = signalResult.confidence,
                        reason = signalResult.reason,
                        detectedText = text,
                        candleCount = candles.size,
                        updatedAt = System.currentTimeMillis()
                    )

                    latestResult = snapshot

                    mainHandler.post {
                        onComplete(snapshot)
                    }

                } catch (e: Exception) {
                    // Analysis failed. No signal is generated.
                } finally {
                    if (!safeBitmap.isRecycled) {
                        safeBitmap.recycle()
                    }
                    isAnalyzing = false
                }
            },
            onError = {
                if (!safeBitmap.isRecycled) {
                    safeBitmap.recycle()
                }
                isAnalyzing = false
            }
        )
    }

    fun reset() {
        latestResult = null
        isAnalyzing = false
    }
}
