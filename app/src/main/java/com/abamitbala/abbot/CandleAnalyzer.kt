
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

        if (activeColumns.isEmpty()) return emptyList()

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

                    if (!isCandleColor(color)) continue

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

            val width = endX - startX + 1
            val bodyThreshold = max(1, ceil(width * 0.5).toInt())

            var bodyTop = -1
            var bodyBottom = -1

            for (index in rowCounts.indices) {
                if (rowCounts[index] >= bodyThreshold) {
                    val y = top + index

                    if (bodyTop == -1) bodyTop = y
                    bodyBottom = y
                }
            }

            if (bodyTop < 0 || bodyBottom <= bodyTop) continue

            val bullish = greenPixels > redPixels

            val high = calibration.priceAt(minY) ?: continue
            val low = calibration.priceAt(maxY) ?: continue

            val openY = if (bullish) bodyBottom else bodyTop
            val closeY = if (bullish) bodyTop else bodyBottom

            val open = calibration.priceAt(openY) ?: continue
            val close = calibration.priceAt(closeY) ?: continue

            if (high <= low) continue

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

        return candles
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
