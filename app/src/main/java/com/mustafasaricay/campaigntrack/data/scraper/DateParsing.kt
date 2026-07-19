package com.mustafasaricay.campaigntrack.data.scraper

import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Both worldcard.com.tr and bankkart.com.tr render the campaign deadline as free text
 * like "Son Gün 20.07.2026" or "Son Gün 31.10.2026". Rather than depending on a specific
 * wrapping element (which is exactly what breaks first when a bank redesigns its page),
 * we just regex the dd.MM.yyyy pattern out of the surrounding text.
 */
private val DATE_PATTERN = Regex("""(\d{1,2})\.(\d{1,2})\.(\d{4})""")

fun extractEndDateMillis(text: String): Long? {
    val match = DATE_PATTERN.find(text) ?: return null
    val (day, month, year) = match.destructured
    return runCatching {
        val formatter = SimpleDateFormat("dd.MM.yyyy", Locale.forLanguageTag("tr-TR"))
        formatter.isLenient = false
        formatter.parse("$day.$month.$year")?.time
    }.getOrNull()
}
