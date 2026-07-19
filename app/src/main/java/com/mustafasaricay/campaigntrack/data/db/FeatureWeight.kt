package com.mustafasaricay.campaigntrack.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A learned preference weight for one feature (e.g. "sector:market", "brand:migros").
 * Updated incrementally as the user likes/dislikes campaigns — see ScoringEngine.
 */
@Entity(tableName = "feature_weights")
data class FeatureWeight(
    @PrimaryKey val featureKey: String,
    val weight: Double
)
