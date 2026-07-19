package com.mustafasaricay.campaigntrack.data.claude

import com.mustafasaricay.campaigntrack.data.db.Sector
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Schema for a single structured campaign. Keep [Sector]'s constants and this enum list in
 * sync — the sector value is what ScoringEngine keys its feature weights on, so drift here
 * silently breaks scoring.
 *
 * kotlinx.serialization's JsonObjectBuilder.put / JsonArrayBuilder.add only accept
 * JsonElement — there are no raw String/Boolean convenience overloads — so every literal
 * below is wrapped in JsonPrimitive explicitly.
 */
private val campaignObjectSchema: JsonObject = buildJsonObject {
    put("type", JsonPrimitive("object"))
    put("properties", buildJsonObject {
        put("brand", buildJsonObject {
            put("type", buildJsonArray { add(JsonPrimitive("string")); add(JsonPrimitive("null")) })
            put("description", JsonPrimitive("The merchant/brand name the campaign applies to, if any."))
        })
        put("sector", buildJsonObject {
            put("type", JsonPrimitive("string"))
            put("enum", buildJsonArray {
                listOf(
                    Sector.MARKET, Sector.YEMEK, Sector.GIYIM, Sector.AKARYAKIT,
                    Sector.ETICARET, Sector.SEYAHAT, Sector.ELEKTRONIK, Sector.DIGER
                ).forEach { add(JsonPrimitive(it)) }
            })
        })
        put("startDate", buildJsonObject {
            put("type", buildJsonArray { add(JsonPrimitive("string")); add(JsonPrimitive("null")) })
            put("description", JsonPrimitive("Campaign start date as YYYY-MM-DD, or null if not stated."))
        })
        put("endDate", buildJsonObject {
            put("type", buildJsonArray { add(JsonPrimitive("string")); add(JsonPrimitive("null")) })
            put("description", JsonPrimitive("Campaign end date as YYYY-MM-DD, or null if not stated."))
        })
        put("minSpend", buildJsonObject {
            put("type", buildJsonArray { add(JsonPrimitive("number")); add(JsonPrimitive("null")) })
            put("description", JsonPrimitive("Minimum spend in TL required to qualify, or null."))
        })
        put("discountAmount", buildJsonObject {
            put("type", buildJsonArray { add(JsonPrimitive("number")); add(JsonPrimitive("null")) })
            put("description", JsonPrimitive("Flat discount/cashback amount in TL, or null."))
        })
        put("discountRate", buildJsonObject {
            put("type", buildJsonArray { add(JsonPrimitive("number")); add(JsonPrimitive("null")) })
            put("description", JsonPrimitive("Discount rate as a percentage (e.g. 20 for 20%), or null."))
        })
    })
    put("required", buildJsonArray { add(JsonPrimitive("sector")) })
    put("additionalProperties", JsonPrimitive(false))
}

/**
 * Top-level schema for [output_config.format] — an array of [campaignObjectSchema], one
 * element per campaign in the batch, in the same order. Batching every new campaign from
 * a bank into a single request (instead of one request per campaign) is what keeps this
 * well under any provider's per-minute rate limit.
 */
val campaignBatchJsonSchema: JsonObject = buildJsonObject {
    put("type", JsonPrimitive("array"))
    put("items", campaignObjectSchema)
}
