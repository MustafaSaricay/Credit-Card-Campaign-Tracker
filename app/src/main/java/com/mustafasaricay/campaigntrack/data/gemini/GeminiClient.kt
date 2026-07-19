package com.mustafasaricay.campaigntrack.data.gemini

import android.util.Log
import com.mustafasaricay.campaigntrack.data.ai.CampaignStructurer
import com.mustafasaricay.campaigntrack.data.ai.StructureOutcome
import com.mustafasaricay.campaigntrack.data.ai.StructuredCampaign
import com.mustafasaricay.campaigntrack.data.ai.UnstructuredCampaign
import com.mustafasaricay.campaigntrack.data.ai.executeWithRetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Talks to Google's Gemini API (generateContent) as a free-tier alternative to Claude for
 * structuring campaigns — handy for testing the pipeline without spending Claude credits.
 * Structures a whole batch of campaigns in one request (see [CampaignStructurer]), which is
 * also what keeps this well under Gemini's free-tier per-minute rate limit — sending one
 * request per campaign is what triggers 429s the moment more than a couple of campaigns are
 * new at once.
 *
 * Model is a compile-time constant ([MODEL]) rather than a user setting — Google renames/
 * retires free-tier model IDs periodically, so if requests start failing with 404, check
 * https://ai.google.dev/gemini-api/docs/models for the current free-tier model name and
 * update it here.
 */
class GeminiClient(
    private val apiKeyProvider: () -> String?,
    private val client: OkHttpClient = defaultClient()
) : CampaignStructurer {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun structureCampaigns(items: List<UnstructuredCampaign>): List<StructureOutcome> {
        if (items.isEmpty()) return emptyList()

        return withContext(Dispatchers.IO) {
            val apiKey = apiKeyProvider() ?: run {
                Log.w(TAG, "No Gemini API key configured — skipping structuring")
                return@withContext failAll(items.size, "Gemini API anahtarı girilmemiş")
            }

            val requestBody = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("role", JsonPrimitive("user"))
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", JsonPrimitive(buildPrompt(items))) })
                        })
                    })
                })
                put("generationConfig", buildJsonObject {
                    put("responseMimeType", JsonPrimitive("application/json"))
                    put("responseSchema", geminiCampaignBatchSchema)
                    put("maxOutputTokens", JsonPrimitive(maxTokensFor(items.size)))
                })
            }.toString().toRequestBody(JSON_MEDIA_TYPE)

            val url = "$ENDPOINT_BASE/$MODEL:generateContent".toHttpUrl().newBuilder()
                .addQueryParameter("key", apiKey)
                .build()

            val request = Request.Builder()
                .url(url)
                .header("content-type", "application/json")
                .post(requestBody)
                .build()

            runCatching {
                executeWithRetry(client, request, tag = TAG).use { response ->
                    val bodyString = response.body?.string()
                    if (!response.isSuccessful || bodyString == null) {
                        val detail = bodyString?.take(500) ?: "boş yanıt"
                        Log.w(TAG, "Gemini request failed: HTTP ${response.code}: $detail")
                        return@use failAll(items.size, "HTTP ${response.code}: $detail")
                    }
                    parseBatchResponse(bodyString, items.size)
                }
            }.getOrElse { error ->
                Log.w(TAG, "Gemini request threw: ${error.message}")
                failAll(items.size, "İstek başarısız: ${error.message}")
            }
        }
    }

    private fun parseBatchResponse(bodyString: String, expectedCount: Int): List<StructureOutcome> {
        val root = json.parseToJsonElement(bodyString).jsonObject

        // On errors (e.g. 429), Gemini wraps the detail in a top-level "error" object even
        // when the HTTP status somehow doesn't surface it to us — surface that text too.
        root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content?.let { message ->
            return failAll(expectedCount, "Gemini hata: $message")
        }

        val firstCandidate = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject

        val finishReason = firstCandidate?.get("finishReason")?.jsonPrimitive?.content
        if (finishReason == "SAFETY" || finishReason == "RECITATION") {
            return failAll(expectedCount, "Gemini bu kampanyaları yapılandırmayı reddetti ($finishReason)")
        }

        val text = firstCandidate
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("text")?.jsonPrimitive?.content
            ?: return failAll(expectedCount, "Yanıtta metin bulunamadı: ${bodyString.take(500)}")

        val array = runCatching { json.parseToJsonElement(text).jsonArray }
            .getOrElse { return failAll(expectedCount, "Yanıt JSON dizisi değil: ${text.take(500)}") }

        if (array.size != expectedCount) {
            return failAll(
                expectedCount,
                "Beklenen $expectedCount kampanya, dönen ${array.size} — batch reddedildi"
            )
        }

        return array.map { element ->
            runCatching { json.decodeFromJsonElement<StructuredCampaign>(element) }
                .fold(
                    onSuccess = { StructureOutcome.Success(it) },
                    onFailure = { StructureOutcome.Failure("JSON ayrıştırma hatası: ${it.message}") }
                )
        }
    }

    private fun buildPrompt(items: List<UnstructuredCampaign>): String {
        val entries = items.withIndex().joinToString("\n\n") { (index, item) ->
            "${index + 1}. Başlık: ${item.title}\nDetay metni:\n${item.rawText}"
        }
        return """
            Aşağıda birden fazla kredi kartı kampanyasının başlığı ve detay metni var. Her biri
            için verilen şemaya uygun bir JSON nesnesi üret ve hepsini TEK bir JSON dizisi olarak
            döndür. Dizideki eleman sayısı ve sırası, aşağıdaki kampanya sırasıyla birebir aynı
            olmalı (yani girdideki N. kampanya, çıktı dizisinin N. elemanı olmalı). Tarih
            bulamazsan, tutar belirtilmemişse ilgili alanı null bırak. Sektörü verilen sabit
            kategorilerden en uygun olanına ata; hiçbiri uymuyorsa "diger" kullan.

            $entries
        """.trimIndent()
    }

    /** Scales with batch size (~200 tokens per structured campaign) so large batches don't truncate. */
    private fun maxTokensFor(itemCount: Int): Int = (300 + itemCount * 220).coerceIn(512, 8192)

    private fun failAll(count: Int, message: String): List<StructureOutcome> =
        List(count) { StructureOutcome.Failure(message) }

    companion object {
        private const val TAG = "GeminiClient"
        private const val ENDPOINT_BASE = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val MODEL = "gemini-3.1-flash-lite"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
