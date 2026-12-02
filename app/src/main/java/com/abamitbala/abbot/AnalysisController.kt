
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

                    val marketData =
                        MarketDataExtractor.extract(text)

                    val chartTop =
                        (safeBitmap.height * 0.11).toInt()

                    val chartBottom =
                        (safeBitmap.height * 0.73).toInt()

                    val chartRight =
                        (safeBitmap.width * 0.88).toInt()

                    val calibration =
                        PriceScaleCalibrator.calibrate(
                            bitmap = safeBitmap,
                            blocks = ScreenTextRecognizer.latestBlocks,
                            chartTop = chartTop,
                            chartBottom = chartBottom
                        )

                    val candles = if (calibration != null) {

                        CandleAnalyzer.analyze(
                            bitmap = safeBitmap,
                            chartLeft = 0,
                            chartTop = chartTop,
                            chartRight = chartRight,
                            chartBottom = chartBottom,
                            calibration = calibration
                        )

                    } else {
                        emptyList()
                    }

                    val signalResult =
                        SignalEngine.analyze(candles)

                    val finalReason = if (calibration == null) {
                        "প্রাইস স্কেল পাওয়া যায়নি, বিশ্লেষণ অসম্পূর্ণ"
                    } else if (candles.size < 30) {
                        "পর্যাপ্ত নির্ভরযোগ্য ক্যান্ডেল পাওয়া যায়নি"
                    } else {
                        signalResult.reason
                    }

                    val finalSignal = if (
                        calibration == null || candles.size < 30
                    ) {
                        TradeSignal.WAIT
                    } else {
                        signalResult.signal
                    }

                    val snapshot = AnalysisSnapshot(
                        market = marketData.marketName,
                        price = marketData.price,
                        time = marketData.timeText,
                        signal = finalSignal,
                        confidence = if (finalSignal == TradeSignal.WAIT) {
                            0
                        } else {
                            signalResult.confidence
                        },
                        reason = finalReason,
                        detectedText = text,
                        candleCount = candles.size,
                        updatedAt = System.currentTimeMillis()
                    )

                    latestResult = snapshot

                    mainHandler.post {
                        onComplete(snapshot)
                    }

                } catch (e: Exception) {

                    android.util.Log.e(
                        "AB_BOT",
                        "Analysis failed",
                        e
                    )

                } finally {

                    if (!safeBitmap.isRecycled) {
                        safeBitmap.recycle()
                    }

                    isAnalyzing = false
                }
            },

            onError = { error ->

                android.util.Log.e(
                    "AB_BOT",
                    "OCR failed",
                    error
                )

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
