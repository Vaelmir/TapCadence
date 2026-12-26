package com.example.engine

import com.example.data.model.SynthesizedTap
import com.example.data.model.TapPreset
import com.example.data.model.TimingDistribution
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Generates natural-feeling touch timing intervals, radial spatial offsets,
 * variable press durations, and optional micro-drift arcs.
 */
class NaturalTapEngine(private val random: Random = Random.Default) {
  private var tapsSinceLastRest: Int = 0
  private var nextBurstLimit: Int = 0

  fun resetSession() {
    tapsSinceLastRest = 0
    nextBurstLimit = 0
  }

  fun nextTap(
    preset: TapPreset,
    tapIndex: Int,
    widthPx: Float,
    heightPx: Float,
    density: Float,
  ): SynthesizedTap {
    val safeTargets = preset.targets.ifEmpty {
      listOf(com.example.data.model.TapTarget(1, "Point 1", 0.5f, 0.5f))
    }
    val target = safeTargets[tapIndex % safeTargets.size]
    val baseX = (target.xFraction * widthPx).coerceIn(1f, (widthPx - 1f).coerceAtLeast(1f))
    val baseY = (target.yFraction * heightPx).coerceIn(1f, (heightPx - 1f).coerceAtLeast(1f))

    val radiusPx = preset.positionRadiusDp.coerceAtLeast(0f) * density
    val (offsetPxX, offsetPxY) = sampleOffset(radiusPx, preset.distribution)
    val startX = (baseX + offsetPxX).coerceIn(4f, (widthPx - 4f).coerceAtLeast(4f))
    val startY = (baseY + offsetPxY).coerceIn(4f, (heightPx - 4f).coerceAtLeast(4f))

    val hasDriftArc = preset.microDriftEnabled && preset.microDriftDistanceDp > 0.5f
    var endX = startX
    var endY = startY
    var controlX = startX
    var controlY = startY

    if (hasDriftArc) {
      val driftMaxPx = preset.microDriftDistanceDp * density
      val driftLen = driftMaxPx * (0.35f + random.nextFloat() * 0.65f)
      val angle = random.nextDouble(0.0, 2.0 * PI)
      val dx = (cos(angle) * driftLen).toFloat()
      val dy = (sin(angle) * driftLen).toFloat()
      endX = (startX + dx).coerceIn(4f, (widthPx - 4f).coerceAtLeast(4f))
      endY = (startY + dy).coerceIn(4f, (heightPx - 4f).coerceAtLeast(4f))

      val perpAngle = angle + (if (random.nextBoolean()) PI / 2.0 else -PI / 2.0)
      val curveBend = driftLen * (0.25f + random.nextFloat() * 0.35f)
      controlX = (((startX + endX) / 2f) + (cos(perpAngle) * curveBend).toFloat())
        .coerceIn(4f, (widthPx - 4f).coerceAtLeast(4f))
      controlY = (((startY + endY) / 2f) + (sin(perpAngle) * curveBend).toFloat())
        .coerceIn(4f, (heightPx - 4f).coerceAtLeast(4f))
    }

    val minHold = preset.holdDurationMinMs.coerceIn(10, 450)
    val maxHold = preset.holdDurationMaxMs.coerceIn(minHold, 500)
    val holdDurationMs = sampleRangeInt(minHold, maxHold, preset.distribution).toLong()

    var delayMs = sampleIntervalMs(preset)
    var isRestAfter = false

    if (preset.burstRestEnabled) {
      if (nextBurstLimit <= 0) {
        val bMin = preset.burstMinTaps.coerceAtLeast(3)
        val bMax = preset.burstMaxTaps.coerceAtLeast(bMin)
        nextBurstLimit = random.nextInt(bMin, bMax + 1)
      }
      tapsSinceLastRest += 1
      if (tapsSinceLastRest >= nextBurstLimit) {
        val rMin = preset.restMinMs.coerceAtLeast(250)
        val rMax = preset.restMaxMs.coerceAtLeast(rMin)
        val restMs = sampleRangeInt(rMin, rMax, preset.distribution)
        delayMs = restMs.toLong()
        isRestAfter = true
        tapsSinceLastRest = 0
        nextBurstLimit = 0
      }
    }

    return SynthesizedTap(
      tapIndex = tapIndex,
      target = target,
      startX = startX,
      startY = startY,
      controlX = controlX,
      controlY = controlY,
      endX = endX,
      endY = endY,
      holdDurationMs = holdDurationMs,
      delayBeforeNextMs = delayMs,
      isRestPauseAfter = isRestAfter,
      hasDriftArc = hasDriftArc,
      offsetDpX = if (density > 0f) offsetPxX / density else 0f,
      offsetDpY = if (density > 0f) offsetPxY / density else 0f,
    )
  }

  fun sampleIntervalMs(preset: TapPreset): Long {
    val minInterval = preset.minIntervalMs
    val maxInterval = preset.maxIntervalMs
    return sampleRangeInt(minInterval, maxInterval, preset.distribution).toLong().coerceAtLeast(15L)
  }

  private fun sampleRangeInt(minValue: Int, maxValue: Int, distribution: TimingDistribution): Int {
    if (maxValue <= minValue) return minValue
    return when (distribution) {
      TimingDistribution.UNIFORM -> random.nextInt(minValue, maxValue + 1)
      TimingDistribution.GAUSSIAN -> {
        val mean = (minValue + maxValue) / 2.0
        val sigma = (maxValue - minValue) / 5.2
        val raw = mean + nextGaussian() * sigma
        raw.toInt().coerceIn(minValue, maxValue)
      }
    }
  }

  private fun sampleOffset(radiusPx: Float, distribution: TimingDistribution): Pair<Float, Float> {
    if (radiusPx <= 0.1f) return 0f to 0f
    val angle = random.nextDouble(0.0, 2.0 * PI)
    val distance = when (distribution) {
      TimingDistribution.UNIFORM -> sqrt(random.nextDouble()) * radiusPx
      TimingDistribution.GAUSSIAN -> {
        val norm = abs(nextGaussian()) * 0.42
        norm.coerceIn(0.0, 1.0) * radiusPx
      }
    }
    val ox = (cos(angle) * distance).toFloat()
    val oy = (sin(angle) * distance).toFloat()
    return ox to oy
  }

  /**
   * Standard Box-Muller transform for bell-curve sampling.
   */
  private fun nextGaussian(): Double {
    val u1 = random.nextDouble().coerceAtLeast(1e-7)
    val u2 = random.nextDouble()
    return sqrt(-2.0 * ln(u1)) * cos(2.0 * PI * u2)
  }

  fun previewWaveformIntervals(preset: TapPreset, count: Int = 18): List<Int> {
    val local = NaturalTapEngine(Random(42 + preset.baseIntervalMs + preset.intervalVarianceMs))
    return List(count) {
      local.sampleIntervalMs(preset).toInt()
    }
  }
}
