
package com.abamitbala.abbot

enum class TradeSignal {
    BUY,
    SELL,
    WAIT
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

        if (candles.size < 30) {
            return waitResult("পর্যাপ্ত ক্যান্ডেল নেই")
        }

        val closes = candles.map { it.close }

        val ema9 = ema(closes, 9)
        val ema20 = ema(closes, 20)
        val ema50 = ema(closes, 50)

        val rsi = calculateRsi(closes, 14)

        val macdLine = ema(closes, 12) - ema(closes, 26)
        val signalLine = calculateMacdSignal(closes)

        val macdHistogram = macdLine - signalLine

        var buyScore = 0
        var sellScore = 0

        if (ema9 > ema20) buyScore += 2
        if (ema9 < ema20) sellScore += 2

        if (ema20 > ema50) buyScore++
        if (ema20 < ema50) sellScore++

        if (rsi > 52 && rsi < 70) buyScore++
        if (rsi < 48 && rsi > 30) sellScore++

        if (macdHistogram > 0) buyScore++
        if (macdHistogram < 0) sellScore++

        val totalScore = maxOf(buyScore, sellScore)
        val confidence = (totalScore * 20).coerceIn(0, 100)

        val signal = when {
            buyScore >= 4 && buyScore - sellScore >= 2 ->
                TradeSignal.BUY

            sellScore >= 4 && sellScore - buyScore >= 2 ->
                TradeSignal.SELL

            else -> TradeSignal.WAIT
        }

        val reason = when (signal) {
            TradeSignal.BUY -> "Bullish trend confirmation"
            TradeSignal.SELL -> "Bearish trend confirmation"
            TradeSignal.WAIT -> "দিক নিশ্চিত নয়"
        }

        return SignalResult(
            signal = signal,
            confidence = confidence,
            reason = reason,
            emaFast = ema9,
            emaSlow = ema20,
            rsi = rsi,
            macd = macdHistogram
        )
    }

    private fun ema(
        values: List<Double>,
        period: Int
    ): Double {

        val multiplier = 2.0 / (period + 1)

        var result = values.first()

        for (value in values.drop(1)) {
            result = (value - result) * multiplier + result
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
            val difference = values[i] - values[i - 1]

            if (difference > 0) {
                gains += difference
            } else {
                losses += -difference
            }
        }

        var averageGain = gains / period
        var averageLoss = losses / period

        for (i in period + 1 until values.size) {
            val difference = values[i] - values[i - 1]

            averageGain =
                (averageGain * (period - 1) +
                        maxOf(difference, 0.0)) / period

            averageLoss =
                (averageLoss * (period - 1) +
                        maxOf(-difference, 0.0)) / period
        }

        if (averageLoss == 0.0) return 100.0

        val rs = averageGain / averageLoss

        return 100.0 - (100.0 / (1.0 + rs))
    }

    private fun calculateMacdSignal(
        values: List<Double>
    ): Double {

        if (values.size < 35) return 0.0

        val multiplier = 2.0 / 10.0

        var macd = 0.0
        var signal = 0.0

        for (value in values) {
            macd = ema(values, 12) - ema(values, 26)
            signal = (macd - signal) * multiplier + signal
        }

        return signal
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
