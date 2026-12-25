package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.StopConditionMode
import com.example.data.model.TapTarget
import com.example.data.model.TargetCodec
import com.example.data.model.TimingDistribution

@Database(
  entities = [TapPresetEntity::class, TapSessionEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class TapDatabase : RoomDatabase() {
  abstract fun tapDao(): TapDao

  companion object {
    @Volatile
    private var INSTANCE: TapDatabase? = null

    fun getInstance(context: Context): TapDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          TapDatabase::class.java,
          "tap_cadence.db",
        )
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { INSTANCE = it }
      }
    }

    fun starterPresets(now: Long = System.currentTimeMillis()): List<TapPresetEntity> = listOf(
      TapPresetEntity(
        name = "Gentle Rhythm",
        category = "Balanced",
        description = "Relaxed bell-curve spacing with soft touch drift for everyday comfort.",
        distributionName = TimingDistribution.GAUSSIAN.name,
        baseIntervalMs = 380,
        intervalVarianceMs = 95,
        holdDurationMinMs = 48,
        holdDurationMaxMs = 112,
        positionRadiusDp = 14f,
        microDriftEnabled = true,
        microDriftDistanceDp = 5f,
        burstRestEnabled = true,
        burstMinTaps = 10,
        burstMaxTaps = 18,
        restMinMs = 800,
        restMaxMs = 1500,
        stopModeName = StopConditionMode.UNLIMITED.name,
        stopTapCount = 120,
        stopDurationSeconds = 60,
        isFavorite = true,
        encodedTargets = TargetCodec.encode(
          listOf(TapTarget(1, "Center", 0.5f, 0.52f)),
        ),
        updatedAt = now,
      ),
      TapPresetEntity(
        name = "Brisk Cadence",
        category = "Fast",
        description = "Quicker single-point cadence with natural variance and brief breathers.",
        distributionName = TimingDistribution.GAUSSIAN.name,
        baseIntervalMs = 155,
        intervalVarianceMs = 50,
        holdDurationMinMs = 32,
        holdDurationMaxMs = 74,
        positionRadiusDp = 16f,
        microDriftEnabled = true,
        microDriftDistanceDp = 6f,
        burstRestEnabled = true,
        burstMinTaps = 14,
        burstMaxTaps = 26,
        restMinMs = 550,
        restMaxMs = 1150,
        stopModeName = StopConditionMode.UNLIMITED.name,
        stopTapCount = 180,
        stopDurationSeconds = 45,
        isFavorite = true,
        encodedTargets = TargetCodec.encode(
          listOf(TapTarget(1, "Tap Zone", 0.5f, 0.58f)),
        ),
        updatedAt = now - 10_000L,
      ),
      TapPresetEntity(
        name = "Dual Alternating",
        category = "Sequence",
        description = "Alternates smoothly between two targets with organic offset spread.",
        distributionName = TimingDistribution.UNIFORM.name,
        baseIntervalMs = 260,
        intervalVarianceMs = 75,
        holdDurationMinMs = 45,
        holdDurationMaxMs = 95,
        positionRadiusDp = 12f,
        microDriftEnabled = true,
        microDriftDistanceDp = 4f,
        burstRestEnabled = false,
        burstMinTaps = 12,
        burstMaxTaps = 20,
        restMinMs = 600,
        restMaxMs = 1200,
        stopModeName = StopConditionMode.UNLIMITED.name,
        stopTapCount = 100,
        stopDurationSeconds = 60,
        isFavorite = false,
        encodedTargets = TargetCodec.encode(
          listOf(
            TapTarget(1, "Left", 0.30f, 0.56f),
            TapTarget(2, "Right", 0.70f, 0.56f),
          ),
        ),
        updatedAt = now - 20_000L,
      ),
      TapPresetEntity(
        name = "Reading Advance",
        category = "Slow",
        description = "Calm periodic tap ideal for hands-free page turning or slow slideshows.",
        distributionName = TimingDistribution.GAUSSIAN.name,
        baseIntervalMs = 1850,
        intervalVarianceMs = 340,
        holdDurationMinMs = 60,
        holdDurationMaxMs = 125,
        positionRadiusDp = 10f,
        microDriftEnabled = false,
        microDriftDistanceDp = 3f,
        burstRestEnabled = false,
        burstMinTaps = 8,
        burstMaxTaps = 14,
        restMinMs = 1000,
        restMaxMs = 2000,
        stopModeName = StopConditionMode.DURATION_SECONDS.name,
        stopTapCount = 40,
        stopDurationSeconds = 180,
        isFavorite = false,
        encodedTargets = TargetCodec.encode(
          listOf(TapTarget(1, "Page Edge", 0.80f, 0.50f)),
        ),
        updatedAt = now - 30_000L,
      ),
      TapPresetEntity(
        name = "Precision QA",
        category = "Testing",
        description = "Tight, repeatable interval spread for verifying UI button responsiveness.",
        distributionName = TimingDistribution.UNIFORM.name,
        baseIntervalMs = 250,
        intervalVarianceMs = 25,
        holdDurationMinMs = 50,
        holdDurationMaxMs = 65,
        positionRadiusDp = 4f,
        microDriftEnabled = false,
        microDriftDistanceDp = 2f,
        burstRestEnabled = false,
        burstMinTaps = 10,
        burstMaxTaps = 15,
        restMinMs = 500,
        restMaxMs = 800,
        stopModeName = StopConditionMode.TAP_COUNT.name,
        stopTapCount = 50,
        stopDurationSeconds = 30,
        isFavorite = false,
        encodedTargets = TargetCodec.encode(
          listOf(TapTarget(1, "Target A", 0.5f, 0.48f)),
        ),
        updatedAt = now - 40_000L,
      ),
      TapPresetEntity(
        name = "Super Fast",
        category = "Fast",
        description = "High-tempo 65ms cadence with crisp holds and light natural scatter.",
        distributionName = TimingDistribution.GAUSSIAN.name,
        baseIntervalMs = 65,
        intervalVarianceMs = 18,
        holdDurationMinMs = 20,
        holdDurationMaxMs = 36,
        positionRadiusDp = 12f,
        microDriftEnabled = true,
        microDriftDistanceDp = 3f,
        burstRestEnabled = false,
        burstMinTaps = 20,
        burstMaxTaps = 35,
        restMinMs = 350,
        restMaxMs = 700,
        stopModeName = StopConditionMode.UNLIMITED.name,
        stopTapCount = 300,
        stopDurationSeconds = 45,
        isFavorite = true,
        encodedTargets = TargetCodec.encode(
          listOf(TapTarget(1, "Center", 0.5f, 0.54f)),
        ),
        updatedAt = now - 5_000L,
      ),
      TapPresetEntity(
        name = "Ultra Fast",
        category = "Fast",
        description = "Rapid 32ms spacing with short 14–24ms touch contacts (~20 taps/sec).",
        distributionName = TimingDistribution.GAUSSIAN.name,
        baseIntervalMs = 32,
        intervalVarianceMs = 10,
        holdDurationMinMs = 14,
        holdDurationMaxMs = 24,
        positionRadiusDp = 10f,
        microDriftEnabled = false,
        microDriftDistanceDp = 2f,
        burstRestEnabled = false,
        burstMinTaps = 24,
        burstMaxTaps = 40,
        restMinMs = 300,
        restMaxMs = 600,
        stopModeName = StopConditionMode.UNLIMITED.name,
        stopTapCount = 500,
        stopDurationSeconds = 30,
        isFavorite = true,
        encodedTargets = TargetCodec.encode(
          listOf(TapTarget(1, "Center", 0.5f, 0.54f)),
        ),
        updatedAt = now - 3_000L,
      ),
      TapPresetEntity(
        name = "God Mode",
        category = "Fast",
        description = "Maximum 15ms burst cadence with ultra-short 10–16ms contacts (~36 taps/sec).",
        distributionName = TimingDistribution.UNIFORM.name,
        baseIntervalMs = 15,
        intervalVarianceMs = 5,
        holdDurationMinMs = 10,
        holdDurationMaxMs = 16,
        positionRadiusDp = 8f,
        microDriftEnabled = false,
        microDriftDistanceDp = 1f,
        burstRestEnabled = false,
        burstMinTaps = 30,
        burstMaxTaps = 50,
        restMinMs = 250,
        restMaxMs = 450,
        stopModeName = StopConditionMode.UNLIMITED.name,
        stopTapCount = 800,
        stopDurationSeconds = 30,
        isFavorite = true,
        encodedTargets = TargetCodec.encode(
          listOf(TapTarget(1, "Center", 0.5f, 0.54f)),
        ),
        updatedAt = now - 1_000L,
      ),
    )
  }
}
