package com.mustafasaricay.campaigntrack

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.mustafasaricay.campaigntrack.data.ai.AiProvider
import com.mustafasaricay.campaigntrack.data.ai.CampaignStructurer
import com.mustafasaricay.campaigntrack.data.claude.ClaudeClient
import com.mustafasaricay.campaigntrack.data.db.AppDatabase
import com.mustafasaricay.campaigntrack.data.gemini.GeminiClient
import com.mustafasaricay.campaigntrack.data.scraper.BankScraper
import com.mustafasaricay.campaigntrack.data.scraper.BankkartScraper
import com.mustafasaricay.campaigntrack.data.scraper.WorldScraper
import com.mustafasaricay.campaigntrack.data.settings.SettingsRepository
import com.mustafasaricay.campaigntrack.domain.RefreshCampaignsUseCase
import com.mustafasaricay.campaigntrack.domain.ScoringEngine
import com.mustafasaricay.campaigntrack.work.WorkScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Application entry point. Holds process-wide singletons (DB, settings, network clients,
 * use cases) so every component (Activity, WorkManager worker) reaches them the same way,
 * without a DI framework — the app is small enough that manual wiring stays easy to follow.
 */
class CampaignTrackApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.build(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }

    /** Every supported bank's scraper — callers filter this by the user's enabled-banks setting. */
    val allScrapers: List<BankScraper> by lazy { listOf(WorldScraper(), BankkartScraper()) }

    val claudeClient: ClaudeClient by lazy {
        ClaudeClient(apiKeyProvider = { settingsRepository.getApiKey(AiProvider.CLAUDE) })
    }

    val geminiClient: GeminiClient by lazy {
        GeminiClient(apiKeyProvider = { settingsRepository.getApiKey(AiProvider.GEMINI) })
    }

    /** Resolves which backend structures campaigns, based on the user's provider setting. */
    fun structurerFor(provider: String): CampaignStructurer =
        if (provider == AiProvider.GEMINI) geminiClient else claudeClient

    val refreshUseCase: RefreshCampaignsUseCase by lazy {
        RefreshCampaignsUseCase(database.campaignDao())
    }

    val scoringEngine: ScoringEngine by lazy { ScoringEngine(database.featureWeightDao()) }

    /** Process-lifetime scope for app-startup bookkeeping (e.g. reading a Flow's first value). */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        appScope.launch {
            val hours = settingsRepository.refreshIntervalHours.first()
            WorkScheduler.schedulePeriodic(this@CampaignTrackApp, hours)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                REFRESH_CHANNEL_ID,
                "Kampanya Güncellemeleri",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Yeni kampanya tarama sonuçları ve hatalar"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val REFRESH_CHANNEL_ID = "campaign_refresh"
    }
}
