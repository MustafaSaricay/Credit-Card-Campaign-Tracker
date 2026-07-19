package com.mustafasaricay.campaigntrack.data.ai

/** One campaign's title + raw scraped text, ready to be structured. */
data class UnstructuredCampaign(val title: String, val rawText: String)

/**
 * Anything that can turn scraped campaign text into [StructuredCampaign] — implemented by
 * [com.mustafasaricay.campaigntrack.data.claude.ClaudeClient] and
 * [com.mustafasaricay.campaigntrack.data.gemini.GeminiClient].
 *
 * Batched rather than one-at-a-time: sending every new campaign from a bank in a single
 * request (as one JSON array in, one JSON array out) means one API call per refresh
 * instead of one per campaign — which is what was blowing through Gemini's free-tier
 * per-minute rate limit when several campaigns were new at once. A single campaign is just
 * a batch of one — this is also what the debug screen's per-campaign retry calls.
 */
interface CampaignStructurer {
    /**
     * Returns one [StructureOutcome] per input, in the same order. A [StructureOutcome.Failure]
     * at an index means that specific campaign failed to parse, or the whole batch failed
     * (network error, rate limit, malformed response) — in the latter case every index in
     * the batch carries the same failure message.
     */
    suspend fun structureCampaigns(items: List<UnstructuredCampaign>): List<StructureOutcome>
}
