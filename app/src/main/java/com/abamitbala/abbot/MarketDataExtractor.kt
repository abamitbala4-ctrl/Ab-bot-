
package com.abamitbala.abbot

data class MarketData(
    val marketName: String,
    val price: Double?,
    val timeText: String?,
    val detectedText: String
)

object MarketDataExtractor {

    private val timePattern = Regex(
        """\b\d{1,2}:\d{2}(?::\d{2})?\b"""
    )

    // কেবল স্পষ্ট Price বা Rate লেবেলের পাশের সংখ্যা গ্রহণ করবে
    private val labelledPricePattern = Regex(
        """\b(?:PRICE|RATE|CURRENT\s*PRICE)\s*[:=]?\s*(\d{1,6}(?:[.,]\d{1,8})?)\b""",
        RegexOption.IGNORE_CASE
    )

    // যেমন USD/EGP, EUR/USD, USDJPY
    private val marketPattern = Regex(
        """(?<![A-Z])([A-Z]{3})\s*/?\s*([A-Z]{3})(?:\s+OTC)?(?![A-Z])""",
        RegexOption.IGNORE_CASE
    )

    private val invalidCodes = setOf(
        "PAY", "OUT", "WIN", "PRO", "BUY", "SEL",
        "PUT", "CALL", "OTC", "USD"
    )

    fun extract(text: String): MarketData {

        val cleanText = text
            .replace('\n', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()

        return MarketData(
            marketName = findMarket(cleanText),
            price = findPrice(cleanText),
            timeText = timePattern.find(cleanText)?.value,
            detectedText = cleanText
        )
    }

    private fun findMarket(text: String): String {

        val matches = marketPattern.findAll(text)

        for (match in matches) {

            val first = match.groupValues[1].uppercase()
            val second = match.groupValues[2].uppercase()

            if (first in invalidCodes || second in invalidCodes) {
                continue
            }

            return "$first/$second"
        }

        return "UNKNOWN"
    }

    private fun findPrice(text: String): Double? {

        val match = labelledPricePattern.find(text)
            ?: return null

        return match.groupValues[1]
            .replace(",", ".")
            .toDoubleOrNull()
            ?.takeIf { it > 0.0 }
    }
}
