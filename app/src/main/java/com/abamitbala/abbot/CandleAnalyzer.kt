
package com.abamitbala.abbot

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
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
        chartBottom: Int = bitmap.height
    ): List<Candle> {

        if (bitmap.isRecycled) return emptyList()

        val left = chartLeft.coerceIn(0, bitmap.width - 1)
        val right = chartRight.coerceIn(left + 1, bitmap.width)
        val top = chartTop.coerceIn(0, bitmap.height - 1)
        val bottom = chartBottom.coerceIn(top + 1, bitmap.height)

        val candles = mutableListOf<Candle>()

        val columnGroups = mutableListOf<Pair<Int, Int>>()
        var groupStart = -1
        var previousX = -1

        for (x in left until right) {
            var coloredPixels = 0

            for (y in top until bottom step 2) {
                val color = bitmap.getPixel(x, y)

                if (isCandleColor(color)) {
                    coloredPixels++
                }
            }

            if (coloredPixels >= 2) {
                if (groupStart == -1) groupStart = x
                previousX = x
            } else if (groupStart != -1) {
                if (previousX - groupStart >= 1) {
                    columnGroups.add(groupStart to previousX)
                }
                groupStart = -1
            }
        }

        if (groupStart != -1 &&
            previousX - groupStart >= 1
        ) {
            columnGroups.add(groupStart to previousX)
        }

        for ((startX, endX) in columnGroups) {

            val centerX = (startX + endX) / 2

            var minY = bottom
            var maxY = top
            var bullishPixels = 0
            var bearishPixels = 0

            for (x in startX..endX) {
                for (y in top until bottom) {

                    val color = bitmap.getPixel(x, y)

                    if (isCandleColor(color)) {
                        minY = min(minY, y)
                        maxY = max(maxY, y)

                        if (isBullishColor(color)) {
                            bullishPixels++
                        } else {
                            bearishPixels++
                        }
                    }
                }
            }

            if (minY >= maxY) continue

            val bullish = bullishPixels > bearishPixels

            // Screen coordinates only, not actual market prices.
            val high = (bottom - minY).toDouble()
            val low = (bottom - maxY).toDouble()

            val open = if (bullish) low else high
            val close = if (bullish) high else low

            candles.add(
                Candle(
                    open = open,
                    high = high,
                    low = low,
                    close = close,
                    bullish = bullish,
                    centerX = centerX
                )
            )
        }

        return candles
    }

    private fun isCandleColor(color: Int): Boolean {
        val red = Color.red(color)
        val green = Color.green(color)
        val blue = Color.blue(color)

        val bullish = green > red * 1.15 &&
                green > blue * 1.10 &&
                green > 70

        val bearish = red > green * 1.15 &&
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
