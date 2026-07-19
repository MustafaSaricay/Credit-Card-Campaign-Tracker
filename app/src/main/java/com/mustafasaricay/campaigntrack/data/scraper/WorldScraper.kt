package com.mustafasaricay.campaigntrack.data.scraper

import com.mustafasaricay.campaigntrack.data.db.Bank

/** Scrapes Yapı Kredi World card campaigns from worldcard.com.tr/kampanyalar. */
class WorldScraper : HeuristicListScraper() {
    override val bankId = Bank.WORLD
    override val listUrl = "https://www.worldcard.com.tr/kampanyalar"
    override val detailLinkHrefMatchers = listOf("kampanya")
}
