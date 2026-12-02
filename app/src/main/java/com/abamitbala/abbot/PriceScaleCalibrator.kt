
package com.abamitbala.abbot

import android.graphics.Bitmap

data class PriceScalePoint(
    val y: Int,
    val price: Double
)

class PriceScaleCalibration(
    val points: List<PriceScalePoint>
) {

    fun priceAt(y: Int): Double? {
        if (points.size < 2) return null

        val pair = when {
            y <= points.first().y -> {
                points[0] to points[1]
            }

            y >= points.last().y -> {
                points[points.size - 2] to points.last()
            }

            else -> {
                val index = points.indexOfFirst {
                    it.y >= y
                }

                points[index - 1] to points[index]
            }
        }

        val first = pair.first
        val second = pair.second

        val heightDifference = second.y - first.y

        if (heightDifference == 0) return null

        val priceDifference = second.price - first.price

        val pricePerPixel =
            priceDifference / heightDifference.toDouble()

        return first.price +
                (y - first.y) * pricePerPixel
    }
}

object PriceScaleCalibrator {

    private val pricePattern = Regex(
        """(?<!\d)\d{1,6}[.,]\d{2,8}(?!\d)"""
    )

    fun calibrate(
        bitmap: Bitmap,
        blocks: List<DetectedTextBlock>,
        chartTop: Int,
        chartBottom: Int
    ): PriceScaleCalibration? {

        if (bitmap.isRecycled) return null
        if (chartBottom <= chartTop) return null

        val rightSideStart =
            (bitmap.width * 0.72).toInt()

        val points = blocks.mapNotNull { block ->

            if (block.left < rightSideStart) {
                return@mapNotNull null
            }

            val centerY =
                (block.top + block.bottom) / 2

            if (centerY !in chartTop..chartBottom) {
                return@mapNotNull null
            }

            val match = pricePattern.find(block.text)
                ?: return@mapNotNull null

            val price = match.value
                .replace(',', '.')
                .toDoubleOrNull()
                ?: return@mapNotNull null

            if (price <= 0.0) {
                return@mapNotNull null
            }

            PriceScalePoint(
                y = centerY,
                price = price
            )
        }
            .distinctBy { it.y }
            .sortedBy { it.y }

        if (points.size < 2) return null

        val hasDifferentPrices = points
            .map { it.price }
            .distinct()
            .size >= 2

        if (!hasDifferentPrices) return null

        return PriceScaleCalibration(points)
    }
}
