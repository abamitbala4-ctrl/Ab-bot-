
package com.abamitbala.abbot

import kotlin.math.abs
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

        // OHLC ডেটা যাচাই
        for (candle in candles) {

            val values = listOf(
                candle.open,
                candle.high,
                candle.low,
                candle.close
            )

            if (values.any { !it.isFinite() || it <= 0.0 }) {
                return waitResult("ক্যান্ডেলের দাম অবৈধ")
            }

            if (
                candle.high < candle.low ||
                candle.high < candle.open ||
                candle.high < candle.close ||
                candle.low > candle.open ||
                candle.low > candle.close
            ) {
                return waitResult("OHLC ডেটা অসামঞ্জস্যপূর্ণ")
            }
        }

        val closes = candles.map { it.close }

        val ema9Series = emaSeries(closes, 9)
        val ema20Series = emaSeries(closes, 20)
        val ema50Series = emaSeries(closes, 50)

        val ema9 = ema9Series.last()
        val ema20 = ema20Series.last()
        val ema50 = ema50Series.last()

        val previousEma9 = ema9Series[ema9Series.lastIndex - 1]
        val previousEma20 = ema20Series[ema20Series.lastIndex - 1]

        val rsi = calculateRsi(closes, 14)

        val ema12 = emaSeries(closes, 12)
        val ema26 = emaSeries(closes, 26)

        val macdLine = ema12.indices.map {
            ema12[it] - ema26[it]
        }

        val signalLine = emaSeries(macdLine, 9)

        val histogram =
            macdLine.last() - signalLine.last()

        if (
            !ema9.isFinite() ||
            !ema20.isFinite() ||
            !ema50.isFinite() ||
            !rsi.isFinite() ||
            !histogram.isFinite()
        ) {
            return waitResult("ইন্ডিকেটর গণনা করা যায়নি")
        }

        var buyScore = 0
        var sellScore = 0

        // EMA trend
        if (ema9 > ema20) buyScore += 2
        if (ema9 < ema20) sellScore += 2

        if (ema20 > ema50) buyScore += 2
        if (ema20 < ema50) sellScore += 2

        // EMA direction
        if (ema9 > previousEma9) buyScore++
        if (ema9 < previousEma9) sellScore++

        if (ema20 > previousEma20) buyScore++
        if (ema20 < previousEma20) sellScore++

        // RSI confirmation
        if (rsi in 52.0..68.0) buyScore++
        if (rsi in 32.0..48.0) sellScore++

        // MACD confirmation
        if (histogram > 0.0) buyScore++
        if (histogram < 0.0) sellScore++

        // Extreme RSI: avoid chasing overbought/oversold moves
        if (rsi >= 75.0) buyScore = 0
        if (rsi <= 25.0) sellScore = 0

        val strongestScore = max(buyScore, sellScore)
        val scoreDifference = abs(buyScore - sellScore)

        val confidence = (strongestScore * 10)
            .coerceIn(0, 100)

        val signal = when {

            buyScore >= 6 &&
                    scoreDifference >= 3 ->
                TradeSignal.BUY

            sellScore >= 6 &&
                    scoreDifference >= 3 ->
                TradeSignal.SELL

            else ->
                TradeSignal.WAIT
        }

        val reason = when (signal) {

            TradeSignal.BUY ->
                "Bullish trend: EMA, RSI and MACD confirmation"

            TradeSignal.SELL ->
                "Bearish trend: EMA, RSI and MACD confirmation"

            TradeSignal.WAIT ->
                "পর্যাপ্ত দিকনির্দেশক মিল পাওয়া যায়নি"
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

            current =
                (value - current) * multiplier + current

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

            if (change > 0.0) {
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
