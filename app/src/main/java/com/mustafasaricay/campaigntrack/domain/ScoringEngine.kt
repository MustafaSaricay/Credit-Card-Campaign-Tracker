package com.mustafasaricay.campaigntrack.domain

import com.mustafasaricay.campaigntrack.data.db.Campaign
import com.mustafasaricay.campaigntrack.data.db.FeatureWeight
import com.mustafasaricay.campaigntrack.data.db.FeatureWeightDao

/**
 * On-device, API-free preference learning: every like/dislike nudges the weight of that
 * campaign's features (sector, brand); the list is then sorted by summed feature weight
 * plus a bounded discount-attractiveness component. Simple, offline, and predictable —
 * no LLM call needed to rank an already-structured list.
 */
class ScoringEngine(private val featureWeightDao: FeatureWeightDao) {

    /** Call when the user likes (+1) or dislikes (-1) a campaign. */
    suspend fun recordFeedback(campaign: Campaign, feedback: Int) {
        val delta = feedback * LEARNING_RATE
        for (key in featureKeys(campaign)) {
            val current = featureWeightDao.getWeight(key) ?: 0.0
            featureWeightDao.upsert(FeatureWeight(key, current + delta))
        }
    }

    /** Returns [campaigns] sorted by learned preference (highest first). */
    suspend fun sortByPreference(campaigns: List<Campaign>): List<Campaign> {
        val weights = featureWeightDao.getAll().associate { it.featureKey to it.weight }
        return campaigns.sortedByDescending { score(it, weights) }
    }

    private fun score(campaign: Campaign, weights: Map<String, Double>): Double {
        val featureScore = featureKeys(campaign).sumOf { weights[it] ?: 0.0 }
        return featureScore + discountScore(campaign)
    }

    private fun featureKeys(campaign: Campaign): List<String> = buildList {
        campaign.sector?.let { add("sector:$it") }
        campaign.brand?.let { add("brand:${it.lowercase()}") }
    }

    /**
     * Folds rate (already ~0-100) and flat amount (unbounded TL) into one comparable
     * 0..1-ish signal, so a 5000 TL cashback outlier doesn't swamp everything else —
     * it's a tiebreaker on top of learned preference, not the primary ranking signal.
     */
    private fun discountScore(campaign: Campaign): Double {
        val rateComponent = (campaign.discountRate ?: 0.0) / 100.0
        val amountComponent = campaign.discountAmount?.let { minOf(it / 1000.0, 1.0) } ?: 0.0
        return maxOf(rateComponent, amountComponent) * DISCOUNT_WEIGHT
    }

    companion object {
        private const val LEARNING_RATE = 1.0
        private const val DISCOUNT_WEIGHT = 0.5
    }
}
