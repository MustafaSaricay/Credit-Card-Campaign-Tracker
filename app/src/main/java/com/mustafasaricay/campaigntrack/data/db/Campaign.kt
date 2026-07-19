package com.mustafasaricay.campaigntrack.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Parse outcome for a scraped campaign — tracks how far structuring got. */
object ParseStatus {
    const val OK = "ok"
    const val RAW_ONLY = "raw_only"
    const val FAILED = "failed"
}

/** Known sectors a campaign can be normalized into — kept in sync with the Claude JSON schema. */
object Sector {
    const val MARKET = "market"
    const val YEMEK = "yemek"
    const val GIYIM = "giyim"
    const val AKARYAKIT = "akaryakit"
    const val ETICARET = "eticaret"
    const val SEYAHAT = "seyahat"
    const val ELEKTRONIK = "elektronik"
    const val DIGER = "diger"
}

/** Bank identifiers — matches the scraper implementations. */
object Bank {
    const val WORLD = "world"
    const val BANKKART = "bankkart"
}

/**
 * A single scraped-and-(possibly)-structured campaign.
 *
 * [sourceUrl] (the campaign's detail page URL) is both the primary key and the dedupe
 * key — it's already unique and stable, so there's no need for a separately derived id.
 */
@Entity(tableName = "campaigns")
data class Campaign(
    @PrimaryKey val sourceUrl: String,
    val bank: String,
    val title: String,
    val brand: String?,
    val sector: String?,
    val startDate: Long?,
    val endDate: Long?,
    val minSpend: Double?,
    val discountAmount: Double?,
    val discountRate: Double?,
    val rawText: String,
    val parseStatus: String,
    val imageUrl: String?,
    val fetchedAt: Long,
    val feedback: Int = 0,
    /** The AI provider's failure reason from the last structuring attempt — null when
     *  [parseStatus] is [ParseStatus.OK], or when it hasn't been retried since a failure. */
    val lastError: String? = null
)
