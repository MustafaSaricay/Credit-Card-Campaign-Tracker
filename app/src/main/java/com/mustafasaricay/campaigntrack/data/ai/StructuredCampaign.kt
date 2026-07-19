package com.mustafasaricay.campaigntrack.data.ai

import kotlinx.serialization.Serializable

/** The provider-neutral structured result — every [CampaignStructurer] produces this same shape. */
@Serializable
data class StructuredCampaign(
    val brand: String? = null,
    val sector: String,
    val startDate: String? = null,
    val endDate: String? = null,
    val minSpend: Double? = null,
    val discountAmount: Double? = null,
    val discountRate: Double? = null
)
