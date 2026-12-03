
package com.abamitbala.abbot

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

data class Candle(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val bullish: Boolean,
    val centerX: Int
)

object CandleAnalyzer {

    fun analyze(
        bitmap: Bitmap,
        chartLeft: Int = 0,
        chartTop: Int = 0,
        chartRight: Int = bitmap.width,
        chartBottom: Int = bitmap.height,
        calibration: PriceScaleCalibration? = null
    ): List<Candle> {

        if (bitmap.isRecycled || calibration == null) {
            return emptyList()
        }

        if (bitmap.width < 2 || bitmap.height < 2) {
            return emptyList()
        }

        val left = chartLeft.coerceIn(0, bitmap.width - 1)
        val right = chartRight.coerceIn(left + 1, bitmap.width)
        val top = chartTop.coerceIn(0, bitmap.height - 1)
        val bottom = chartBottom.coerceIn(top + 1, bitmap.height)

        val activeColumns = mutableListOf<Int>()

        for (x in left until right) {

            var count = 0

            for (y in top until bottom) {
                if (isCandleColor(bitmap.getPixel(x, y))) {
                    count++
                }
            }

            if (count >= 2) {
                activeColumns.add(x)
            }
        }

        if (activeColumns.isEmpty()) {
            return emptyList()
        }

        // পাশাপাশি সক্রিয় কলামগুলোকে গ্রুপ করা
        val groups = mutableListOf<Pair<Int, Int>>()

        var start = activeColumns.first()
        var previous = start

        for (x in activeColumns.drop(1)) {

            if (x > previous + 1) {
                groups.add(start to previous)
                start = x
            }

            previous = x
        }

        groups.add(start to previous)

        val candles = mutableListOf<Candle>()

        for ((startX, endX) in groups) {

            val rowCounts = IntArray(bottom - top)

            var minY = bottom
            var maxY = top

            var greenPixels = 0
            var redPixels = 0

            for (x in startX..endX) {

                for (y in top until bottom) {

                    val color = bitmap.getPixel(x, y)

                    if (!isCandleColor(color)) {
                        continue
                    }

                    rowCounts[y - top]++

                    minY = min(minY, y)
                    maxY = max(maxY, y)

                    if (isBullishColor(color)) {
                        greenPixels++
                    } else {
                        redPixels++
                    }
                }
            }

            if (minY >= maxY) continue

            val groupWidth = endX - startX + 1

            val bodyThreshold =
                max(1, ceil(groupWidth * 0.5).toInt())

            var bodyTop = -1
            var bodyBottom = -1

            for (index in rowCounts.indices) {

                if (rowCounts[index] >= bodyThreshold) {

                    val y = top + index

                    if (bodyTop == -1) {
                        bodyTop = y
                    }

                    bodyBottom = y
                }
            }

            if (bodyTop < 0 || bodyBottom <= bodyTop) {
                continue
            }

            val bullish = greenPixels > redPixels

            // Wick-এর দুই প্রান্তের প্রকৃত দাম
            val priceAtTop =
                calibration.priceAt(minY) ?: continue

            val priceAtBottom =
                calibration.priceAt(maxY) ?: continue

            val high = max(priceAtTop, priceAtBottom)
            val low = min(priceAtTop, priceAtBottom)

            // Body-এর দুই প্রান্তের দাম
            val priceAtBodyTop =
                calibration.priceAt(bodyTop) ?: continue

            val priceAtBodyBottom =
                calibration.priceAt(bodyBottom) ?: continue

            val bodyHigh = max(
                priceAtBodyTop,
                priceAtBodyBottom
            )

            val bodyLow = min(
                priceAtBodyTop,
                priceAtBodyBottom
            )

            // Bullish: Open নিচে, Close উপরে
            // Bearish: Open উপরে, Close নিচে
            val open = if (bullish) {
                bodyLow
            } else {
                bodyHigh
            }

            val close = if (bullish) {
                bodyHigh
            } else {
                bodyLow
            }

            if (!high.isFinite() || !low.isFinite()) {
                continue
            }

            if (high <= low || low <= 0.0) {
                continue
            }

            if (open !in low..high || close !in low..high) {
                continue
            }

            candles.add(
                Candle(
                    open = open,
                    high = high,
                    low = low,
                    close = close,
                    bullish = bullish,
                    centerX = (startX + endX) / 2
                )
            )
        }

        return candles.sortedBy { it.centerX }
    }

    private fun isCandleColor(color: Int): Boolean {

        val red = Color.red(color)
        val green = Color.green(color)
        val blue = Color.blue(color)

        val bullish =
            green > red * 1.15 &&
            green > blue * 1.10 &&
            green > 70

        val bearish =
            red > green * 1.15 &&
            red > blue * 1.10 &&
            red > 70

        return bullish || bearish
    }

    private fun isBullishColor(color: Int): Boolean {

        val red = Color.red(color)
        val green = Color.green(color)
        val blue = Color.blue(color)

        return green > red * 1.15 &&
                green > blue * 1.10 &&
                green > 70
    }
}
