package com.mustafasaricay.campaigntrack.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Campaign::class, FeatureWeight::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun campaignDao(): CampaignDao
    abstract fun featureWeightDao(): FeatureWeightDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun build(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "campaign_track.db"
                )
                    // Schema is still evolving during active development — rather than hand-write
                    // a migration for every field added at this stage, just recreate the DB on a
                    // mismatch. Scraped campaigns are cheap to re-fetch; this is not appropriate
                    // once the schema stabilizes for a real release.
                    .fallbackToDestructiveMigration()
                    .build().also { instance = it }
            }
    }
}
