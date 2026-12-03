
package com.abamitbala.abbot

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.Log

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

        if (ScreenTextRecognizer.isProcessing) {
            publishWait(
                "আগের OCR বিশ্লেষণ এখনো চলছে",
                "",
                onComplete
            )
            return
        }

        val safeBitmap = try {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } catch (e: Exception) {
            null
        }

        if (safeBitmap == null) {
            publishWait(
                "স্ক্রিন ছবি প্রস্তুত করা যায়নি",
                "",
                onComplete
            )
            return
        }

        try {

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

                        val finalReason = when {
                            marketData.marketName == "UNKNOWN" ->
                                "মার্কেট শনাক্ত করা যায়নি"

                            calibration == null ->
                                "প্রাইস স্কেল পাওয়া যায়নি"

                            candles.size < 30 ->
                                "পর্যাপ্ত ক্যান্ডেল পাওয়া যায়নি"

                            else ->
                                signalResult.reason
                        }

                        val finalSignal = if (
                            marketData.marketName == "UNKNOWN" ||
                            calibration == null ||
                            candles.size < 30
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
                            confidence = if (
                                finalSignal == TradeSignal.WAIT
                            ) {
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

                        finishAnalysis(safeBitmap) {
                            onComplete(snapshot)
                        }

                    } catch (e: Exception) {

                        Log.e(
                            "AB_BOT",
                            "Analysis failed",
                            e
                        )

                        publishWait(
                            "বিশ্লেষণে সমস্যা হয়েছে",
                            text,
                            onComplete,
                            safeBitmap
                        )
                    }
                },

                onError = { error ->

                    Log.e(
                        "AB_BOT",
                        "OCR failed",
                        error
                    )

                    publishWait(
                        "স্ক্রিনের লেখা পড়া যায়নি",
                        "",
                        onComplete,
                        safeBitmap
                    )
                }
            )

        } catch (e: Exception) {

            Log.e(
                "AB_BOT",
                "Analysis start failed",
                e
            )

            publishWait(
                "বিশ্লেষণ শুরু করা যায়নি",
                "",
                onComplete,
                safeBitmap
            )
        }
    }

    private fun publishWait(
        message: String,
        detectedText: String,
        onComplete: (AnalysisSnapshot) -> Unit,
        bitmap: Bitmap? = null
    ) {

        val snapshot = AnalysisSnapshot(
            market = "UNKNOWN",
            price = null,
            time = null,
            signal = TradeSignal.WAIT,
            confidence = 0,
            reason = message,
            detectedText = detectedText,
            candleCount = 0,
            updatedAt = System.currentTimeMillis()
        )

        latestResult = snapshot

        finishAnalysis(bitmap) {
            onComplete(snapshot)
        }
    }

    private fun finishAnalysis(
        bitmap: Bitmap?,
        callback: () -> Unit
    ) {

        bitmap?.let {
            if (!it.isRecycled) {
                it.recycle()
            }
        }

        isAnalyzing = false

        mainHandler.post {
            callback()
        }
    }

    fun reset() {
        latestResult = null
        isAnalyzing = false
    }
}
