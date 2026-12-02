
package com.abamitbala.abbot

import kotlin.math.max

enum class TradeSignal {
    BUY, SELL, WAIT
}

data class SignalResult(
    val signal: TradeSignal,
    val confidence: Int,
    val reason: String,
    val emaFast: Double?,
    val emaSlow: Double?,
    val rsi: Double?,
    val macd: Double?
)

object SignalEngine {

    fun analyze(candles: List<Candle>): SignalResult {

        if (candles.size < 50) {
            return waitResult("কমপক্ষে ৫০টি ক্যান্ডেল প্রয়োজন")
        }

        val closes = candles.map { it.close }

        if (closes.any { !it.isFinite() || it <= 0.0 }) {
            return waitResult("ক্যান্ডেলের দাম যাচাই করা যায়নি")
        }

        val ema9Series = emaSeries(closes, 9)
        val ema20Series = emaSeries(closes, 20)
        val ema50Series = emaSeries(closes, 50)

        val ema9 = ema9Series.last()
        val ema20 = ema20Series.last()
        val ema50 = ema50Series.last()

        val rsi = calculateRsi(closes, 14)

        val ema12 = emaSeries(closes, 12)
        val ema26 = emaSeries(closes, 26)

        val macdLine = ema12.indices.map {
            ema12[it] - ema26[it]
        }

        val signalLine = emaSeries(macdLine, 9)
        val histogram = macdLine.last() - signalLine.last()

        var buyScore = 0
        var sellScore = 0

        if (ema9 > ema20) buyScore += 2
        if (ema9 < ema20) sellScore += 2

        if (ema20 > ema50) buyScore++
        if (ema20 < ema50) sellScore++

        if (rsi in 52.0..68.0) buyScore++
        if (rsi in 32.0..48.0) sellScore++

        if (histogram > 0.0) buyScore++
        if (histogram < 0.0) sellScore++

        val strongestScore = max(buyScore, sellScore)

        val confidence = (strongestScore * 20)
            .coerceIn(0, 100)

        val signal = when {
            buyScore >= 4 &&
                    buyScore - sellScore >= 2 ->
                TradeSignal.BUY

            sellScore >= 4 &&
                    sellScore - buyScore >= 2 ->
                TradeSignal.SELL

            else -> TradeSignal.WAIT
        }

        val reason = when (signal) {
            TradeSignal.BUY ->
                "Bullish EMA, RSI and MACD confirmation"

            TradeSignal.SELL ->
                "Bearish EMA, RSI and MACD confirmation"

            TradeSignal.WAIT ->
                "দিক নিশ্চিত করার মতো পর্যাপ্ত মিল নেই"
        }

        return SignalResult(
            signal = signal,
            confidence = confidence,
            reason = reason,
            emaFast = ema9,
            emaSlow = ema20,
            rsi = rsi,
            macd = histogram
        )
    }

    private fun emaSeries(
        values: List<Double>,
        period: Int
    ): List<Double> {

        val multiplier = 2.0 / (period + 1)
        val result = mutableListOf<Double>()

        var current = values.first()
        result.add(current)

        for (value in values.drop(1)) {
            current = (value - current) * multiplier + current
            result.add(current)
        }

        return result
    }

    private fun calculateRsi(
        values: List<Double>,
        period: Int
    ): Double {

        if (values.size <= period) return 50.0

        var gains = 0.0
        var losses = 0.0

        for (i in 1..period) {
            val change = values[i] - values[i - 1]

            if (change > 0) {
                gains += change
            } else {
                losses += -change
            }
        }

        var averageGain = gains / period
        var averageLoss = losses / period

        for (i in period + 1 until values.size) {
            val change = values[i] - values[i - 1]

            averageGain =
                (averageGain * (period - 1) +
                        max(change, 0.0)) / period

            averageLoss =
                (averageLoss * (period - 1) +
                        max(-change, 0.0)) / period
        }

        if (averageLoss == 0.0) {
            return if (averageGain == 0.0) 50.0 else 100.0
        }

        val rs = averageGain / averageLoss

        return 100.0 - (100.0 / (1.0 + rs))
    }

    private fun waitResult(reason: String): SignalResult {
        return SignalResult(
            signal = TradeSignal.WAIT,
            confidence = 0,
            reason = reason,
            emaFast = null,
            emaSlow = null,
            rsi = null,
            macd = null
        )
    }
}
