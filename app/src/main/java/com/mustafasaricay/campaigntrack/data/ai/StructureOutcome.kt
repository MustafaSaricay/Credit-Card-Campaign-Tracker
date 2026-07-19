package com.mustafasaricay.campaigntrack.data.ai

/**
 * Per-campaign result of a structuring attempt. [Failure] carries a human-readable reason
 * (HTTP status + response body snippet, or an exception message) instead of a bare null —
 * the debug screen's per-campaign retry surfaces this directly so "why did this fail" is
 * visible without digging through logcat.
 */
sealed interface StructureOutcome {
    data class Success(val campaign: StructuredCampaign) : StructureOutcome
    data class Failure(val message: String) : StructureOutcome
}
