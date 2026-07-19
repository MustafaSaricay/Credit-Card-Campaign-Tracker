package com.mustafasaricay.campaigntrack.data.ai

import java.text.SimpleDateFormat
import java.util.Locale

/** Parses the `YYYY-MM-DD` dates every [StructuredCampaign] date field uses. Shared between
 *  [com.mustafasaricay.campaigntrack.domain.RefreshCampaignsUseCase] (bulk refresh) and the
 *  debug screen's per-campaign retry, so both apply structured results identically. */
fun parseIsoDate(value: String): Long? = runCatching {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    formatter.parse(value)?.time
}.getOrNull()
