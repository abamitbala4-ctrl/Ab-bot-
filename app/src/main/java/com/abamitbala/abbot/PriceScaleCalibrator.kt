
package com.abamitbala.abbot

import android.graphics.Bitmap
import kotlin.math.abs

data class PriceScalePoint(
    val y: Int,
    val price: Double
)

class PriceScaleCalibration(
    val points: List<PriceScalePoint>
) {

    fun priceAt(y: Int): Double? {

        if (points.size < 2) return null

        // স্কেলের বাইরের অবস্থানে অনুমান করা হবে না
        if (y < points.first().y || y > points.last().y) {
            return null
        }

        val index = points.indexOfFirst {
            it.y >= y
        }

        val pair = when {
            index == -1 -> {
                points[points.size - 2] to points.last()
            }

            index == 0 -> {
                points[0] to points[1]
            }

            else -> {
                points[index - 1] to points[index]
            }
        }

        val first = pair.first
        val second = pair.second

        val heightDifference = second.y - first.y

        if (heightDifference <= 0) return null

        val priceDifference = second.price - first.price

        val pricePerPixel =
            priceDifference / heightDifference.toDouble()

        val result =
            first.price + (y - first.y) * pricePerPixel

        return result.takeIf {
            it.isFinite() && it > 0.0
        }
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
        if (bitmap.width <= 0 || bitmap.height <= 0) return null
        if (chartBottom <= chartTop) return null

        // স্ক্রিনের ডান পাশের প্রাইস স্কেল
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

            if (!price.isFinite() || price <= 0.0) {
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

        // একই দামের পুনরাবৃত্তি বাদ দিয়ে যাচাই
        if (points.map { it.price }.distinct().size < 2) {
            return null
        }

        // ওপর থেকে নিচে দাম একই দিকে পরিবর্তিত হচ্ছে কি না
        val differences = points.zipWithNext { first, second ->
            second.price - first.price
        }

        val increasing = differences.all { it > 0.0 }
        val decreasing = differences.all { it < 0.0 }

        if (!increasing && !decreasing) {
            return null
        }

        return PriceScaleCalibration(points)
    }
}
