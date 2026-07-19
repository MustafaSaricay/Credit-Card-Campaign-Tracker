package com.mustafasaricay.campaigntrack.data.claude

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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Talks to the Claude Messages API directly over OkHttp (no SDK dependency — this app
 * already carries OkHttp for scraping, and a single endpoint doesn't justify the extra
 * dependency weight). Structures a whole batch of campaigns in one request (see
 * [CampaignStructurer]), returning a [StructureOutcome] per input in the same order.
 */
class ClaudeClient(
    private val apiKeyProvider: () -> String?,
    private val client: OkHttpClient = defaultClient()
) : CampaignStructurer {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun structureCampaigns(items: List<UnstructuredCampaign>): List<StructureOutcome> {
        if (items.isEmpty()) return emptyList()

        return withContext(Dispatchers.IO) {
            val apiKey = apiKeyProvider() ?: run {
                Log.w(TAG, "No API key configured — skipping structuring")
                return@withContext failAll(items.size, "Claude API anahtarı girilmemiş")
            }

            val requestBody = buildJsonObject {
                put("model", JsonPrimitive(MODEL))
                put("max_tokens", JsonPrimitive(maxTokensFor(items.size)))
                put("output_config", buildJsonObject {
                    put("format", buildJsonObject {
                        put("type", JsonPrimitive("json_schema"))
                        put("schema", campaignBatchJsonSchema)
                    })
                })
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", JsonPrimitive("user"))
                        put("content", JsonPrimitive(buildPrompt(items)))
                    })
                })
            }.toString().toRequestBody(JSON_MEDIA_TYPE)

            val request = Request.Builder()
                .url(ENDPOINT)
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .header("content-type", "application/json")
                .post(requestBody)
                .build()

            runCatching {
                executeWithRetry(client, request, tag = TAG).use { response ->
                    val bodyString = response.body?.string()
                    if (!response.isSuccessful || bodyString == null) {
                        val detail = bodyString?.take(500) ?: "boş yanıt"
                        Log.w(TAG, "Claude request failed: HTTP ${response.code}: $detail")
                        return@use failAll(items.size, "HTTP ${response.code}: $detail")
                    }
                    parseBatchResponse(bodyString, items.size)
                }
            }.getOrElse { error ->
                Log.w(TAG, "Claude request threw: ${error.message}")
                failAll(items.size, "İstek başarısız: ${error.message}")
            }
        }
    }

    private fun parseBatchResponse(bodyString: String, expectedCount: Int): List<StructureOutcome> {
        val root = json.parseToJsonElement(bodyString).jsonObject

        val stopReason = root["stop_reason"]?.jsonPrimitive?.content
        if (stopReason == "refusal") {
            return failAll(expectedCount, "Claude bu kampanyaları yapılandırmayı reddetti (refusal)")
        }

        val textBlock = root["content"]?.jsonArray
            ?.map { it.jsonObject }
            ?.firstOrNull { it["type"]?.jsonPrimitive?.content == "text" }
            ?: return failAll(expectedCount, "Yanıtta metin bloğu bulunamadı: ${bodyString.take(500)}")

        val text = textBlock["text"]?.jsonPrimitive?.content
            ?: return failAll(expectedCount, "Metin bloğu boş")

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
        private const val TAG = "ClaudeClient"
        private const val ENDPOINT = "https://api.anthropic.com/v1/messages"
        private const val MODEL = "claude-haiku-4-5"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
