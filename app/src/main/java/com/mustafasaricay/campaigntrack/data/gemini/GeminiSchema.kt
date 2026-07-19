package com.mustafasaricay.campaigntrack.data.gemini

import com.mustafasaricay.campaigntrack.data.db.Sector
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Gemini's `responseSchema` is an OpenAPI-ish shape, not JSON Schema — it has no
 * `"type": ["string", "null"]` unions like Claude's schema (see
 * [com.mustafasaricay.campaigntrack.data.claude.campaignBatchJsonSchema]). A nullable field
 * is instead a single uppercase `type` (STRING/NUMBER/OBJECT/ARRAY/BOOLEAN/INTEGER) plus a
 * separate `"nullable": true`. The two schemas describe the same fields but aren't
 * interchangeable at the wire level.
 */
private val geminiCampaignObjectSchema: JsonObject = buildJsonObject {
    put("type", JsonPrimitive("OBJECT"))
    put("properties", buildJsonObject {
        put("brand", buildJsonObject {
            put("type", JsonPrimitive("STRING"))
            put("nullable", JsonPrimitive(true))
            put("description", JsonPrimitive("The merchant/brand name the campaign applies to, if any."))
        })
        put("sector", buildJsonObject {
            put("type", JsonPrimitive("STRING"))
            put("enum", buildJsonArray {
                listOf(
                    Sector.MARKET, Sector.YEMEK, Sector.GIYIM, Sector.AKARYAKIT,
                    Sector.ETICARET, Sector.SEYAHAT, Sector.ELEKTRONIK, Sector.DIGER
                ).forEach { add(JsonPrimitive(it)) }
            })
        })
        put("startDate", buildJsonObject {
            put("type", JsonPrimitive("STRING"))
            put("nullable", JsonPrimitive(true))
            put("description", JsonPrimitive("Campaign start date as YYYY-MM-DD, or null if not stated."))
        })
        put("endDate", buildJsonObject {
            put("type", JsonPrimitive("STRING"))
            put("nullable", JsonPrimitive(true))
            put("description", JsonPrimitive("Campaign end date as YYYY-MM-DD, or null if not stated."))
        })
        put("minSpend", buildJsonObject {
            put("type", JsonPrimitive("NUMBER"))
            put("nullable", JsonPrimitive(true))
            put("description", JsonPrimitive("Minimum spend in TL required to qualify, or null."))
        })
        put("discountAmount", buildJsonObject {
            put("type", JsonPrimitive("NUMBER"))
            put("nullable", JsonPrimitive(true))
            put("description", JsonPrimitive("Flat discount/cashback amount in TL, or null."))
        })
        put("discountRate", buildJsonObject {
            put("type", JsonPrimitive("NUMBER"))
            put("nullable", JsonPrimitive(true))
            put("description", JsonPrimitive("Discount rate as a percentage (e.g. 20 for 20%), or null."))
        })
    })
    put("required", buildJsonArray { add(JsonPrimitive("sector")) })
}

/**
 * Top-level `responseSchema` — an array of [geminiCampaignObjectSchema], one element per
 * campaign in the batch, same order. Batching every new campaign from a bank into a single
 * request (instead of one request per campaign) is what keeps this well under Gemini's
 * free-tier per-minute rate limit.
 */
val geminiCampaignBatchSchema: JsonObject = buildJsonObject {
    put("type", JsonPrimitive("ARRAY"))
    put("items", geminiCampaignObjectSchema)
}
