package com.mustafasaricay.campaigntrack.data.ai

import android.util.Log
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Executes [request], automatically retrying on HTTP 429 (rate limited) with backoff.
 * Both Claude and — especially — Gemini's free tier can return this when several
 * campaigns are structured back-to-back. Honors a numeric `Retry-After` header when the
 * API sends one, otherwise backs off exponentially (2s, 4s, 8s, ...). Any other status
 * (2xx, other 4xx/5xx) is returned immediately as-is — this only retries the specific
 * "you're going too fast" case, not general failures.
 *
 * Caller owns the returned [Response] and must close it (e.g. via `.use { }`).
 */
suspend fun executeWithRetry(
    client: OkHttpClient,
    request: Request,
    maxRetries: Int = 3,
    tag: String = "HttpRetry"
): Response {
    var attempt = 0
    while (true) {
        val response = client.newCall(request).execute()
        if (response.code != 429 || attempt >= maxRetries) return response

        val retryAfterMs = response.header("Retry-After")?.toLongOrNull()?.times(1000)
        response.close()
        val backoffMs = retryAfterMs ?: (2000L shl attempt)
        Log.w(tag, "Rate limited (429) — retrying in ${backoffMs}ms (attempt ${attempt + 1}/$maxRetries)")
        delay(backoffMs)
        attempt++
    }
}
