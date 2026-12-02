
package com.abamitbala.abbot

data class MarketData(
    val marketName: String,
    val price: Double?,
    val timeText: String?,
    val detectedText: String
)

object MarketDataExtractor {

    private val pricePattern = Regex(
        """(?<![A-Za-z])\d{1,6}(?:[.,]\d{1,8})?(?![A-Za-z])"""
    )

    private val timePattern = Regex(
        """\b\d{1,2}:\d{2}(?::\d{2})?\b"""
    )

    private val knownMarkets = listOf(
        "EUR/USD", "GBP/USD", "USD/JPY",
        "AUD/USD", "USD/CAD", "USD/CHF",
        "NZD/USD", "EUR/GBP", "EUR/JPY",
        "GBP/JPY", "BTC/USD", "ETH/USD",
        "EURUSD", "GBPUSD", "USDJPY",
        "AUDUSD", "USDCAD", "USDCHF",
        "NZDUSD", "BTCUSD", "ETHUSD"
    )

    fun extract(text: String): MarketData {

        val cleanText = text
            .replace('\n', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()

        val market = findMarket(cleanText)
        val price = findPrice(cleanText)
        val time = timePattern.find(cleanText)?.value

        return MarketData(
            marketName = market,
            price = price,
            timeText = time,
            detectedText = cleanText
        )
    }

    private fun findMarket(text: String): String {

        val upperText = text.uppercase()

        for (market in knownMarkets) {
            if (upperText.contains(market)) {
                return normalizeMarket(market)
            }
        }

        val customPattern = Regex(
            """\b[A-Z]{3}\s*/?\s*[A-Z]{3}\b""",
            RegexOption.IGNORE_CASE
        )

        val match = customPattern.find(text)

        return match?.value
            ?.uppercase()
            ?.replace(Regex("""\s+"""), "")
            ?.let {
                if (it.contains("/")) it
                else it.substring(0, 3) + "/" + it.substring(3)
            }
            ?: "UNKNOWN"
    }

    private fun normalizeMarket(value: String): String {
        val clean = value.replace("/", "")

        return if (clean.length == 6) {
            clean.substring(0, 3) + "/" + clean.substring(3)
        } else {
            value
        }
    }

    private fun findPrice(text: String): Double? {

        val matches = pricePattern.findAll(text)
            .mapNotNull { match ->
                match.value
                    .replace(",", ".")
                    .toDoubleOrNull()
            }
            .filter { it > 0.0 }
            .toList()

        return matches.lastOrNull()
    }
}
