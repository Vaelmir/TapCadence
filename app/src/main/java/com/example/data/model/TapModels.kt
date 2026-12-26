package com.example.data.model

import kotlin.math.roundToInt

enum class TimingDistribution(val label: String, val subtitle: String) {
  GAUSSIAN(
    label = "Bell Curve",
    subtitle = "Most taps cluster near your base tempo with gentle outliers",
  ),
  UNIFORM(
    label = "Even Spread",
    subtitle = "Every interval inside your min–max range is equally likely",
  ),
}

enum class StopConditionMode(val label: String) {
  UNLIMITED("Continuous"),
  TAP_COUNT("Tap Limit"),
  DURATION_SECONDS("Time Limit"),
}

data class TapTarget(
  val id: Int,
  val label: String,
  val xFraction: Float,
  val yFraction: Float,
)

data class TapPreset(
  val id: Long = 0L,
  val name: String,
  val category: String = "Custom",
  val description: String = "",
  val distribution: TimingDistribution = TimingDistribution.GAUSSIAN,
  val baseIntervalMs: Int = 360,
  val intervalVarianceMs: Int = 85,
  val holdDurationMinMs: Int = 42,
  val holdDurationMaxMs: Int = 108,
  val positionRadiusDp: Float = 14f,
  val microDriftEnabled: Boolean = true,
  val microDriftDistanceDp: Float = 5f,
  val burstRestEnabled: Boolean = false,
  val burstMinTaps: Int = 12,
  val burstMaxTaps: Int = 22,
  val restMinMs: Int = 700,
  val restMaxMs: Int = 1500,
  val stopMode: StopConditionMode = StopConditionMode.UNLIMITED,
  val stopTapCount: Int = 120,
  val stopDurationSeconds: Int = 60,
  val isFavorite: Boolean = false,
  val targets: List<TapTarget> = listOf(TapTarget(id = 1, label = "Point 1", xFraction = 0.5f, yFraction = 0.52f)),
  val updatedAt: Long = System.currentTimeMillis(),
) {
  val estimatedTps: Float
    get() {
      val avgHold = (holdDurationMinMs + holdDurationMaxMs) / 2f
      val baseCycle = (baseIntervalMs + avgHold).coerceAtLeast(40f)
      return if (burstRestEnabled) {
        val avgBurst = (burstMinTaps + burstMaxTaps) / 2f
        val avgRest = (restMinMs + restMaxMs) / 2f
        val cycleMs = avgBurst * baseCycle + avgRest
        ((avgBurst * 1000f) / cycleMs).coerceAtLeast(0.1f)
      } else {
        1000f / baseCycle
      }
    }

  val minIntervalMs: Int
    get() = (baseIntervalMs - intervalVarianceMs).coerceAtLeast(15)

  val maxIntervalMs: Int
    get() = (baseIntervalMs + intervalVarianceMs).coerceAtLeast(minIntervalMs)
}

data class TapSession(
  val id: Long = 0L,
  val presetId: Long,
  val presetName: String,
  val source: String,
  val tapCount: Int,
  val durationMs: Long,
  val averageIntervalMs: Int,
  val minObservedMs: Int,
  val maxObservedMs: Int,
  val restPausesCount: Int,
  val distribution: TimingDistribution,
  val intervalSamplesMs: List<Int>,
  val createdAt: Long = System.currentTimeMillis(),
) {
  val averageTps: Float
    get() = if (durationMs > 0L) (tapCount * 1000f / durationMs).coerceAtLeast(0f) else 0f

  val formattedDuration: String
    get() {
      val totalSec = (durationMs / 1000L).toInt()
      val mins = totalSec / 60
      val secs = totalSec % 60
      return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
    }
}

data class SynthesizedTap(
  val tapIndex: Int,
  val target: TapTarget,
  val startX: Float,
  val startY: Float,
  val controlX: Float,
  val controlY: Float,
  val endX: Float,
  val endY: Float,
  val holdDurationMs: Long,
  val delayBeforeNextMs: Long,
  val isRestPauseAfter: Boolean,
  val hasDriftArc: Boolean,
  val offsetDpX: Float,
  val offsetDpY: Float,
)

data class SandboxRipple(
  val id: Long,
  val xFraction: Float,
  val yFraction: Float,
  val endXFraction: Float,
  val endYFraction: Float,
  val holdDurationMs: Long,
  val targetIndex: Int,
  val isRestMarker: Boolean,
  val createdAtNanos: Long,
)

object TargetCodec {
  private const val ENTRY_SEP = ";"
  private const val FIELD_SEP = ","

  fun encode(targets: List<TapTarget>): String {
    if (targets.isEmpty()) {
      return "1,Point 1,0.500,0.520"
    }
    return targets.joinToString(ENTRY_SEP) { target ->
      val safeLabel = target.label.replace(ENTRY_SEP, " ").replace(FIELD_SEP, " ").trim().ifEmpty { "Point ${target.id}" }
      val x = ((target.xFraction.coerceIn(0.08f, 0.92f)) * 1000f).roundToInt() / 1000f
      val y = ((target.yFraction.coerceIn(0.08f, 0.92f)) * 1000f).roundToInt() / 1000f
      "${target.id}$FIELD_SEP$safeLabel$FIELD_SEP$x$FIELD_SEP$y"
    }
  }

  fun decode(raw: String): List<TapTarget> {
    if (raw.isBlank()) {
      return listOf(TapTarget(id = 1, label = "Point 1", xFraction = 0.5f, yFraction = 0.52f))
    }
    val parsed = raw.split(ENTRY_SEP).mapNotNull { entry ->
      val parts = entry.split(FIELD_SEP)
      if (parts.size < 4) return@mapNotNull null
      val id = parts[0].toIntOrNull() ?: return@mapNotNull null
      val label = parts[1].ifBlank { "Point $id" }
      val x = parts[2].toFloatOrNull()?.coerceIn(0.08f, 0.92f) ?: 0.5f
      val y = parts[3].toFloatOrNull()?.coerceIn(0.08f, 0.92f) ?: 0.5f
      TapTarget(id = id, label = label, xFraction = x, yFraction = y)
    }
    return parsed.ifEmpty {
      listOf(TapTarget(id = 1, label = "Point 1", xFraction = 0.5f, yFraction = 0.52f))
    }
  }

  fun encodeSamples(samples: List<Int>): String {
    return samples.takeLast(60).joinToString(",")
  }

  fun decodeSamples(raw: String): List<Int> {
    if (raw.isBlank()) return emptyList()
    return raw.split(",").mapNotNull { it.trim().toIntOrNull() }
  }
}
