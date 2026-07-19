package com.mustafasaricay.campaigntrack.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface FeatureWeightDao {

    @Query("SELECT * FROM feature_weights")
    suspend fun getAll(): List<FeatureWeight>

    @Query("SELECT weight FROM feature_weights WHERE featureKey = :key")
    suspend fun getWeight(key: String): Double?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(weight: FeatureWeight)
}
