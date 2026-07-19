package com.mustafasaricay.campaigntrack.work

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mustafasaricay.campaigntrack.CampaignTrackApp
import com.mustafasaricay.campaigntrack.data.db.Bank
import kotlinx.coroutines.flow.first

/**
 * Runs the scrape → dedupe → Claude → save pipeline in the background (periodic schedule;
 * see [WorkScheduler]). A failure in one bank's scraper or in structuring never fails the
 * whole job — [RefreshCampaignsUseCase] already isolates those — so this worker only
 * fails/retries on something unexpected (e.g. the DB itself being unavailable).
 */
class RefreshWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as CampaignTrackApp
        val provider = app.settingsRepository.selectedProvider.first()

        if (app.settingsRepository.getApiKey(provider) == null) {
            // Nothing to do without a key; not an error — don't burn retries on it.
            return Result.success()
        }

        return runCatching {
            val worldOn = app.settingsRepository.worldEnabled.first()
            val bankkartOn = app.settingsRepository.bankkartEnabled.first()
            val enabledScrapers = app.allScrapers.filter { scraper ->
                when (scraper.bankId) {
                    Bank.WORLD -> worldOn
                    Bank.BANKKART -> bankkartOn
                    else -> true
                }
            }

            val result = app.refreshUseCase.refresh(enabledScrapers, app.structurerFor(provider))
            notifyResult(result.newCampaigns, result.failedToStructure)
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    private fun notifyResult(newCampaigns: Int, failedToStructure: Int) {
        if (newCampaigns == 0) return // Quiet when there's nothing new — avoid notification fatigue.

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val text = buildString {
            append("$newCampaigns yeni kampanya bulundu")
            if (failedToStructure > 0) append(", $failedToStructure işlenemedi")
        }

        val notification = NotificationCompat.Builder(applicationContext, CampaignTrackApp.REFRESH_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Campaign Track")
            .setContentText(text)
            .setAutoCancel(true)
            .build()

        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
    }
}
