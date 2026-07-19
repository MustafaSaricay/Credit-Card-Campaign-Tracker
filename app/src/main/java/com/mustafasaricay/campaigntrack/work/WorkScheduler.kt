package com.mustafasaricay.campaigntrack.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/** Schedules and reschedules the periodic background refresh — see [RefreshWorker]. */
object WorkScheduler {

    private const val UNIQUE_WORK_NAME = "campaign_refresh_periodic"

    fun schedulePeriodic(context: Context, intervalHours: Int) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<RefreshWorker>(intervalHours.toLong(), TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            // REPLACE so a changed interval (Settings screen) takes effect immediately.
            ExistingPeriodicWorkPolicy.REPLACE,
            request
        )
    }
}
