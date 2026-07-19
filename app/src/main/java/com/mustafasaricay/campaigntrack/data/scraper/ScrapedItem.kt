package com.mustafasaricay.campaigntrack.data.scraper

/** One campaign as seen on a bank's list page, before Claude structures it. */
data class ScrapedItem(
    val bank: String,
    val title: String,
    val detailUrl: String,
    val imageUrl: String?,
    val endDate: Long?,
    val categoryHint: String?
)
