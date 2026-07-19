package com.mustafasaricay.campaigntrack.data.scraper

import com.mustafasaricay.campaigntrack.data.db.Bank

/** Scrapes Ziraat Bankkart campaigns from bankkart.com.tr/kampanyalar. */
class BankkartScraper : HeuristicListScraper() {
    override val bankId = Bank.BANKKART
    override val listUrl = "https://www.bankkart.com.tr/kampanyalar"
    override val detailLinkHrefMatchers = listOf("kampanya")
}
