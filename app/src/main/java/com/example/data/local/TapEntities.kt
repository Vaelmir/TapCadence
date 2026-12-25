package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tap_presets")
data class TapPresetEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val category: String,
  val description: String,
  val distributionName: String,
  val baseIntervalMs: Int,
  val intervalVarianceMs: Int,
  val holdDurationMinMs: Int,
  val holdDurationMaxMs: Int,
  val positionRadiusDp: Float,
  val microDriftEnabled: Boolean,
  val microDriftDistanceDp: Float,
  val burstRestEnabled: Boolean,
  val burstMinTaps: Int,
  val burstMaxTaps: Int,
  val restMinMs: Int,
  val restMaxMs: Int,
  val stopModeName: String,
  val stopTapCount: Int,
  val stopDurationSeconds: Int,
  val isFavorite: Boolean,
  val encodedTargets: String,
  val updatedAt: Long,
)

@Entity(tableName = "tap_sessions")
data class TapSessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val presetId: Long,
  val presetName: String,
  val source: String,
  val tapCount: Int,
  val durationMs: Long,
  val averageIntervalMs: Int,
  val minObservedMs: Int,
  val maxObservedMs: Int,
  val restPausesCount: Int,
  val distributionName: String,
  val encodedSamples: String,
  val createdAt: Long,
)
