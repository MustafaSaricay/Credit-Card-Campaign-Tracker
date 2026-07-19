package com.mustafasaricay.campaigntrack.domain

import com.mustafasaricay.campaigntrack.data.ai.CampaignStructurer
import com.mustafasaricay.campaigntrack.data.ai.StructureOutcome
import com.mustafasaricay.campaigntrack.data.ai.UnstructuredCampaign
import com.mustafasaricay.campaigntrack.data.ai.parseIsoDate
import com.mustafasaricay.campaigntrack.data.db.Campaign
import com.mustafasaricay.campaigntrack.data.db.CampaignDao
import com.mustafasaricay.campaigntrack.data.db.ParseStatus
import com.mustafasaricay.campaigntrack.data.scraper.BankScraper
import com.mustafasaricay.campaigntrack.data.scraper.ScrapedItem

data class RefreshResult(
    val newCampaigns: Int,
    val failedToStructure: Int,
    val banksFailed: List<String>
)

/**
 * The end-to-end refresh pipeline: scrape each enabled bank's list → skip campaigns already
 * in the DB (dedupe, so the AI provider is only ever spent on genuinely new campaigns) →
 * fetch detail text for new ones → structure via [CampaignStructurer] in batches → save.
 * A scraper or structuring failure for one campaign never blocks the rest — see
 * [ParseStatus.RAW_ONLY] handling below.
 *
 * New campaigns are structured [BATCH_SIZE] at a time in a single request rather than one
 * request per campaign — sending them one-by-one is what was tripping Gemini's free-tier
 * per-minute rate limit the moment more than a couple of campaigns were new at once.
 */
class RefreshCampaignsUseCase(
    private val campaignDao: CampaignDao
) {
    /**
     * [scrapers] and [structurer] are passed in per call so callers can filter by the
     * user's enabled-banks setting and currently selected AI provider (Claude/Gemini).
     */
    suspend fun refresh(scrapers: List<BankScraper>, structurer: CampaignStructurer): RefreshResult {
        var newCount = 0
        var failedCount = 0
        val banksFailed = mutableListOf<String>()

        for (scraper in scrapers) {
            val items = scraper.fetchList()
            if (items.isEmpty()) {
                banksFailed += scraper.bankId
                continue
            }

            val existingUrls = campaignDao.findExistingUrls(items.map { it.detailUrl }).toSet()
            val newItems = items.filterNot { it.detailUrl in existingUrls }
            if (newItems.isEmpty()) continue

            val rawTexts = newItems.map { item -> scraper.fetchDetailText(item.detailUrl) ?: item.title }

            for (chunkStart in newItems.indices step BATCH_SIZE) {
                val chunkEnd = minOf(chunkStart + BATCH_SIZE, newItems.size)
                val chunkItems = newItems.subList(chunkStart, chunkEnd)
                val chunkRawTexts = rawTexts.subList(chunkStart, chunkEnd)

                val outcomes = structurer.structureCampaigns(
                    chunkItems.mapIndexed { i, item -> UnstructuredCampaign(item.title, chunkRawTexts[i]) }
                )

                chunkItems.forEachIndexed { i, item ->
                    val outcome = outcomes.getOrNull(i)
                    campaignDao.upsert(item.toCampaign(chunkRawTexts[i], outcome))
                    newCount++
                    if (outcome !is StructureOutcome.Success) failedCount++
                }
            }
        }

        return RefreshResult(newCount, failedCount, banksFailed)
    }

    private fun ScrapedItem.toCampaign(rawText: String, outcome: StructureOutcome?): Campaign {
        val structured = (outcome as? StructureOutcome.Success)?.campaign
        val errorMessage = (outcome as? StructureOutcome.Failure)?.message
        return Campaign(
            sourceUrl = detailUrl,
            bank = bank,
            title = title,
            brand = structured?.brand,
            sector = structured?.sector ?: categoryHint,
            startDate = structured?.startDate?.let(::parseIsoDate),
            endDate = structured?.endDate?.let(::parseIsoDate) ?: endDate,
            minSpend = structured?.minSpend,
            discountAmount = structured?.discountAmount,
            discountRate = structured?.discountRate,
            rawText = rawText,
            parseStatus = if (structured != null) ParseStatus.OK else ParseStatus.RAW_ONLY,
            imageUrl = imageUrl,
            fetchedAt = System.currentTimeMillis(),
            feedback = 0,
            lastError = errorMessage
        )
    }

    companion object {
        /** Max campaigns per structuring request — keeps prompt/output size sane and bounds
         *  the blast radius of a single mismatched or malformed batch response. */
        private const val BATCH_SIZE = 20
    }
}
