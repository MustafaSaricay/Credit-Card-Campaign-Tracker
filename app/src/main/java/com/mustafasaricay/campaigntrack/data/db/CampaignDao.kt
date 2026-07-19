package com.mustafasaricay.campaigntrack.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CampaignDao {

    /** Insert or replace by primary key — used both for fresh scrapes and re-structuring. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(campaign: Campaign)

    @Update
    suspend fun update(campaign: Campaign)

    /** Cheap existence check used by the dedupe step before hitting Claude. */
    @Query("SELECT sourceUrl FROM campaigns WHERE sourceUrl IN (:urls)")
    suspend fun findExistingUrls(urls: List<String>): List<String>

    @Query("SELECT * FROM campaigns WHERE sourceUrl = :sourceUrl")
    suspend fun findBySourceUrl(sourceUrl: String): Campaign?

    /** All non-expired campaigns, newest-fetched first — scoring is applied in-memory (see ScoringEngine). */
    @Query("SELECT * FROM campaigns WHERE endDate IS NULL OR endDate >= :nowMillis ORDER BY fetchedAt DESC")
    fun observeActive(nowMillis: Long): Flow<List<Campaign>>

    @Query("SELECT * FROM campaigns ORDER BY fetchedAt DESC")
    fun observeAll(): Flow<List<Campaign>>

    @Query("UPDATE campaigns SET feedback = :feedback WHERE sourceUrl = :sourceUrl")
    suspend fun setFeedback(sourceUrl: String, feedback: Int)

    @Query("SELECT COUNT(*) FROM campaigns WHERE parseStatus != :ok")
    fun observeUnprocessedCount(ok: String = ParseStatus.OK): Flow<Int>

    /** Debug-screen-only: wipes the table so a refresh can be re-tested from a clean slate. */
    @Query("DELETE FROM campaigns")
    suspend fun deleteAll()
}
