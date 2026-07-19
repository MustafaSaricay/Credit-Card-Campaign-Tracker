package com.mustafasaricay.campaigntrack.data.scraper

interface BankScraper {
    val bankId: String
    val listUrl: String

    /** Scrapes the bank's campaign list page. Returns an empty list on failure — never throws. */
    suspend fun fetchList(): List<ScrapedItem>

    /** Fetches and extracts the plain-text body of a single campaign's detail page. */
    suspend fun fetchDetailText(detailUrl: String): String?
}
