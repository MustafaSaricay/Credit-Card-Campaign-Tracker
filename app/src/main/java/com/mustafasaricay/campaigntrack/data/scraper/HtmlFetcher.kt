package com.mustafasaricay.campaigntrack.data.scraper

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.util.concurrent.TimeUnit

/** Shared HTTP fetching for scrapers — one client, one User-Agent, one timeout policy. */
class HtmlFetcher(
    private val client: OkHttpClient = defaultClient()
) {
    suspend fun fetchDocument(url: String): Document = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw ScrapeException("HTTP ${response.code} for $url")
            }
            val body = response.body?.string() ?: throw ScrapeException("Empty body for $url")
            Jsoup.parse(body, url)
        }
    }

    companion object {
        // A realistic desktop UA — some bank sites serve different (or no) markup to
        // unrecognized clients.
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}

class ScrapeException(message: String) : Exception(message)
