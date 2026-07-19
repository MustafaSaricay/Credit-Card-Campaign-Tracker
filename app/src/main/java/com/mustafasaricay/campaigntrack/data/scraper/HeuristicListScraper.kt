package com.mustafasaricay.campaigntrack.data.scraper

import android.util.Log
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * Shared extraction logic for banks whose campaign list page is static HTML with a
 * "Son Gün dd.MM.yyyy" style deadline next to each campaign (confirmed true for both
 * worldcard.com.tr/kampanyalar and bankkart.com.tr/kampanyalar at the time this was written).
 *
 * IMPORTANT — this is a best-effort heuristic, not a hand-verified CSS selector set:
 * we don't have a saved copy of either site's real DOM to pin exact class names against,
 * so instead of guessing selectors that would silently return zero results the day they're
 * wrong, we walk up from every detail-page anchor to the nearest ancestor block whose text
 * contains a "Son Gün"-style date, and treat that block as one campaign card. This is more
 * resilient to markup changes (class renames, wrapper div changes) than a brittle selector,
 * but it can still misfire — verify against the live page after the first real run and
 * tighten [detailLinkHrefMatchers] / [containerSearchDepth] per bank if extraction is noisy.
 */
abstract class HeuristicListScraper(
    private val fetcher: HtmlFetcher = HtmlFetcher()
) : BankScraper {

    /** Substrings a candidate detail-page href should contain (case-insensitive, OR'd). */
    protected abstract val detailLinkHrefMatchers: List<String>

    /** How many ancestor levels to walk up from an anchor looking for a date-bearing container. */
    protected open val containerSearchDepth: Int = 5

    /** Keywords used to guess a coarse category hint; Claude does the real sector normalization. */
    private val categoryKeywords = listOf(
        "Market", "Gıda", "Yemek", "Giyim", "Akaryakıt", "E-ticaret", "E-Ticaret",
        "Seyahat", "Elektronik", "Kültür", "Sanat", "Eğlence", "Diğer"
    )

    override suspend fun fetchList(): List<ScrapedItem> = runCatching {
        val doc = fetcher.fetchDocument(listUrl)
        extractItems(doc)
    }.getOrElse { error ->
        Log.w(TAG, "fetchList failed for $bankId: ${error.message}")
        emptyList()
    }

    override suspend fun fetchDetailText(detailUrl: String): String? = runCatching {
        val doc = fetcher.fetchDocument(detailUrl)
        extractMainText(doc)
    }.getOrElse { error ->
        Log.w(TAG, "fetchDetailText failed for $detailUrl: ${error.message}")
        null
    }

    private fun extractItems(doc: Document): List<ScrapedItem> {
        val candidates = doc.select("a[href]")
        val seenUrls = mutableSetOf<String>()
        val items = mutableListOf<ScrapedItem>()

        for (anchor in candidates) {
            val href = anchor.absUrl("href")
            if (href.isBlank() || !isDetailLink(href)) continue
            if (!seenUrls.add(href)) continue

            val container = findDateBearingAncestor(anchor) ?: anchor
            val containerText = container.text()
            val endDate = extractEndDateMillis(containerText)

            // Anchors that don't sit near a "Son Gün ..." block are almost certainly nav
            // links, not campaign cards — skip them rather than recording junk.
            if (endDate == null && !containerText.contains("Son Gün", ignoreCase = true)) continue

            val title = extractTitle(anchor, container)
            if (title.isBlank()) continue

            items += ScrapedItem(
                bank = bankId,
                title = title,
                detailUrl = href,
                imageUrl = extractImageUrl(container),
                endDate = endDate,
                categoryHint = categoryKeywords.firstOrNull {
                    containerText.contains(it, ignoreCase = true)
                }
            )
        }
        return items
    }

    private fun isDetailLink(href: String): Boolean =
        detailLinkHrefMatchers.any { href.contains(it, ignoreCase = true) }

    private fun findDateBearingAncestor(anchor: Element): Element? {
        var current: Element? = anchor
        repeat(containerSearchDepth) {
            current = current?.parent()
            val text = current?.text().orEmpty()
            if (text.contains("Son Gün", ignoreCase = true)) return current
        }
        return null
    }

    private fun extractTitle(anchor: Element, container: Element): String {
        val fromImgAlt = anchor.selectFirst("img[alt]")?.attr("alt")?.trim()
        if (!fromImgAlt.isNullOrBlank()) return fromImgAlt

        val anchorText = anchor.text().trim()
        if (anchorText.isNotBlank() && !anchorText.equals("DETAYLAR", ignoreCase = true)) {
            return anchorText
        }

        // Fall back to the first heading-like element in the card container.
        val heading = container.selectFirst("h1, h2, h3, h4, strong, b")?.text()?.trim()
        return heading.orEmpty()
    }

    private fun extractImageUrl(container: Element): String? =
        container.selectFirst("img[src]")?.absUrl("src")?.takeIf { it.isNotBlank() }

    private fun extractMainText(doc: Document): String {
        val main = doc.selectFirst("article, main, .content, .campaign-detail, .kampanya-detay")
        val text = (main ?: doc.body()).text()
        return text.take(MAX_DETAIL_TEXT_CHARS)
    }

    companion object {
        private const val TAG = "HeuristicListScraper"
        private const val MAX_DETAIL_TEXT_CHARS = 4000
    }
}
