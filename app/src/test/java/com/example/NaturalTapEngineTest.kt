package com.example

import com.example.data.model.TapPreset
import com.example.data.model.TapTarget
import com.example.data.model.TargetCodec
import com.example.data.model.TimingDistribution
import com.example.engine.NaturalTapEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class NaturalTapEngineTest {

  @Test
  fun gaussianIntervalsStayWithinConfiguredBounds() {
    val preset = TapPreset(
      name = "Test",
      distribution = TimingDistribution.GAUSSIAN,
      baseIntervalMs = 300,
      intervalVarianceMs = 80,
      burstRestEnabled = false,
    )
    val engine = NaturalTapEngine(Random(1234))
    repeat(200) {
      val delay = engine.sampleIntervalMs(preset)
      assertTrue("Delay $delay < min ${preset.minIntervalMs}", delay >= preset.minIntervalMs)
      assertTrue("Delay $delay > max ${preset.maxIntervalMs}", delay <= preset.maxIntervalMs)
    }
  }

  @Test
  fun uniformIntervalsVaryAcrossSpread() {
    val preset = TapPreset(
      name = "Spread",
      distribution = TimingDistribution.UNIFORM,
      baseIntervalMs = 400,
      intervalVarianceMs = 150,
      burstRestEnabled = false,
    )
    val engine = NaturalTapEngine(Random(99))
    val samples = List(150) { engine.sampleIntervalMs(preset) }
    assertTrue("Expected distinct values", samples.toSet().size > 20)
    assertTrue(samples.min() >= preset.minIntervalMs)
    assertTrue(samples.max() <= preset.maxIntervalMs)
  }

  @Test
  fun radialOffsetAndDriftStayBounded() {
    val density = 3f
    val radiusDp = 12f
    val preset = TapPreset(
      name = "Offset",
      positionRadiusDp = radiusDp,
      microDriftEnabled = true,
      microDriftDistanceDp = 6f,
      targets = listOf(TapTarget(1, "Center", 0.5f, 0.5f)),
    )
    val engine = NaturalTapEngine(Random(7))
    repeat(100) { idx ->
      val tap = engine.nextTap(preset, idx, widthPx = 1080f, heightPx = 2400f, density = density)
      val offsetDp = hypot(tap.offsetDpX, tap.offsetDpY)
      assertTrue("Offset $offsetDp exceeded radius $radiusDp", offsetDp <= radiusDp + 0.05f)
      assertTrue(tap.hasDriftArc)
      assertTrue(tap.holdDurationMs in preset.holdDurationMinMs.toLong()..preset.holdDurationMaxMs.toLong())
    }
  }

  @Test
  fun burstRestInsertsPauseWithinExpectedWindow() {
    val preset = TapPreset(
      name = "Burst",
      baseIntervalMs = 200,
      intervalVarianceMs = 20,
      burstRestEnabled = true,
      burstMinTaps = 5,
      burstMaxTaps = 7,
      restMinMs = 800,
      restMaxMs = 1200,
    )
    val engine = NaturalTapEngine(Random(55))
    val taps = List(20) { i ->
      engine.nextTap(preset, i, widthPx = 1000f, heightPx = 1000f, density = 2f)
    }
    val pauses = taps.filter { it.isRestPauseAfter }
    assertTrue("Expected at least 2 rest pauses", pauses.size >= 2)
    pauses.forEach { pause ->
      assertTrue(pause.delayBeforeNextMs in 800L..1200L)
    }
  }

  @Test
  fun targetCodecRoundTripsMultiplePoints() {
    val targets = listOf(
      TapTarget(1, "Left", 0.25f, 0.45f),
      TapTarget(2, "Right", 0.75f, 0.65f),
    )
    val encoded = TargetCodec.encode(targets)
    val decoded = TargetCodec.decode(encoded)
    assertEquals(2, decoded.size)
    assertEquals("Left", decoded[0].label)
    assertEquals(0.25f, decoded[0].xFraction, 0.005f)
    assertEquals(0.65f, decoded[1].yFraction, 0.005f)
  }

  @Test
  fun godModeSupportsUltraFastIntervalsAndShortHolds() {
    val godMode = TapPreset(
      name = "God Mode",
      distribution = TimingDistribution.UNIFORM,
      baseIntervalMs = 15,
      intervalVarianceMs = 5,
      holdDurationMinMs = 10,
      holdDurationMaxMs = 16,
      microDriftEnabled = false,
      burstRestEnabled = false,
    )
    val engine = NaturalTapEngine(Random(2026))
    repeat(50) { idx ->
      val tap = engine.nextTap(godMode, idx, 1080f, 2400f, 3f)
      assertTrue("Delay ${tap.delayBeforeNextMs} out of range", tap.delayBeforeNextMs in 15L..20L)
      assertTrue("Hold ${tap.holdDurationMs} out of range", tap.holdDurationMs in 10L..16L)
    }
  }

  @Test
  fun updateVersionAndRepoHelpersWorkCorrectly() {
    assertEquals(
      "acme/TapCadence",
      com.example.update.AppUpdateManager.normalizeRepoSlug("https://github.com/acme/TapCadence.git/"),
    )
    assertEquals(
      "Vaelmir/TapCadence",
      com.example.update.AppUpdateManager.normalizeRepoSlug("https://github.com/Vaelmir/TapCadence/releases?tag=v1.0#top"),
    )
    assertEquals(
      "https://github.com/Vaelmir/TapCadence/releases",
      com.example.update.AppUpdateManager.releasesPageUrlFor("https://github.com/Vaelmir/TapCadence/releases"),
    )
    assertTrue(com.example.update.AppUpdateManager.isNewerVersion("v1.2.0", "1.0"))
    assertTrue(com.example.update.AppUpdateManager.isNewerVersion("2.0.1", "2.0.0"))
    assertEquals(false, com.example.update.AppUpdateManager.isNewerVersion("1.0.0", "1.0"))
    assertEquals(false, com.example.update.AppUpdateManager.isNewerVersion("0.9.5", "1.0"))
  }

  @Test
  fun pulseSurgeHasFastBurstsAndOneToTenSecondRests() {
    val pulseSurge = TapPreset(
      name = "Pulse Surge",
      distribution = TimingDistribution.UNIFORM,
      baseIntervalMs = 50,
      intervalVarianceMs = 35,
      holdDurationMinMs = 12,
      holdDurationMaxMs = 20,
      burstRestEnabled = true,
      burstMinTaps = 15,
      burstMaxTaps = 45,
      restMinMs = 1000,
      restMaxMs = 10000,
    )
    val engine = NaturalTapEngine(Random(31415))
    val taps = List(220) { idx ->
      engine.nextTap(pulseSurge, idx, 1080f, 2400f, 3f)
    }
    val burstTaps = taps.filterNot { it.isRestPauseAfter }
    val restTaps = taps.filter { it.isRestPauseAfter }

    assertTrue("Expected fast burst intervals inside 15..85ms", burstTaps.all { it.delayBeforeNextMs in 15L..85L })
    assertTrue("Expected varied tap speeds", burstTaps.map { it.delayBeforeNextMs }.toSet().size > 20)
    assertTrue("Expected at least 3 rest pauses", restTaps.size >= 3)
    assertTrue("Expected rests inside 1..10s", restTaps.all { it.delayBeforeNextMs in 1000L..10000L })
  }
}
