package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.StopConditionMode
import com.example.data.model.TapPreset
import com.example.data.model.TimingDistribution
import com.example.service.LiveServiceStatus
import com.example.ui.components.CadenceWaveformStrip
import com.example.ui.components.MetricPill
import com.example.ui.components.SectionCard
import com.example.ui.components.StudioSliderRow
import kotlin.math.roundToInt

@Composable
fun StudioScreen(
  preset: TapPreset,
  hasUnsavedChanges: Boolean,
  isServiceEnabled: Boolean,
  serviceStatus: LiveServiceStatus,
  waveformSamples: List<Int>,
  onUpdatePreset: ((TapPreset) -> TapPreset) -> Unit,
  onSavePreset: () -> Unit,
  onOpenDisclosure: () -> Unit,
  onToggleOverlay: () -> Unit,
  onStopService: () -> Unit,
  onOpenSandbox: () -> Unit,
  onOpenPresets: () -> Unit,
  onAddTarget: () -> Unit,
  onRemoveTarget: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Service status banner
      item {
        ServiceStatusCard(
          isServiceEnabled = isServiceEnabled,
          serviceStatus = serviceStatus,
          onOpenDisclosure = onOpenDisclosure,
          onToggleOverlay = onToggleOverlay,
          onStopService = onStopService,
          onOpenSandbox = onOpenSandbox,
        )
      }

      // Active preset hero card with waveform preview
      item {
        ActivePresetHeroCard(
          preset = preset,
          hasUnsavedChanges = hasUnsavedChanges,
          waveformSamples = waveformSamples,
          onSavePreset = onSavePreset,
          onOpenPresets = onOpenPresets,
          onOpenSandbox = onOpenSandbox,
        )
      }

      // Timing Distribution & Core Pace
      item {
        SectionCard {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Timing & Rhythm",
              style = MaterialTheme.typography.titleLarge,
            )
          }

          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            TimingDistribution.entries.forEachIndexed { index, dist ->
              SegmentedButton(
                selected = preset.distribution == dist,
                onClick = { onUpdatePreset { it.copy(distribution = dist) } },
                shape = SegmentedButtonDefaults.itemShape(index, TimingDistribution.entries.size),
                modifier = Modifier.testTag("dist_btn_${dist.name}"),
              ) {
                Text(dist.label, style = MaterialTheme.typography.labelLarge)
              }
            }
          }

          Text(
            text = preset.distribution.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          // Quick Speed Mode Selector
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Speed Tiers",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              val tiers = listOf(
                Triple("Gentle", 380, 95),
                Triple("Brisk", 155, 50),
                Triple("Pulse Surge", 50, 35),
                Triple("Super Fast", 65, 18),
                Triple("Ultra Fast", 32, 10),
                Triple("God Mode", 15, 5),
              )
              tiers.forEach { (label, interval, variance) ->
                val selected = preset.baseIntervalMs == interval && (label != "Pulse Surge" || preset.burstRestEnabled)
                FilterChip(
                  selected = selected,
                  onClick = {
                    val isPulse = label == "Pulse Surge"
                    val (minH, maxH) = when (label) {
                      "God Mode" -> 10 to 16
                      "Ultra Fast" -> 14 to 24
                      "Pulse Surge" -> 12 to 20
                      "Super Fast" -> 20 to 36
                      "Brisk" -> 32 to 74
                      else -> 48 to 112
                    }
                    onUpdatePreset {
                      it.copy(
                        distribution = if (isPulse || label == "God Mode") TimingDistribution.UNIFORM else TimingDistribution.GAUSSIAN,
                        baseIntervalMs = interval,
                        intervalVarianceMs = variance,
                        holdDurationMinMs = minH,
                        holdDurationMaxMs = maxH,
                        burstRestEnabled = isPulse || interval >= 150,
                        burstMinTaps = if (isPulse) 15 else it.burstMinTaps,
                        burstMaxTaps = if (isPulse) 45 else it.burstMaxTaps,
                        restMinMs = if (isPulse) 1000 else it.restMinMs,
                        restMaxMs = if (isPulse) 10000 else it.restMaxMs,
                        microDriftEnabled = isPulse || interval >= 60,
                      )
                    }
                  },
                  label = {
                    Text(
                      text = label,
                      style = MaterialTheme.typography.labelLarge,
                    )
                  },
                  modifier = Modifier.testTag("speed_tier_${label.lowercase().replace(' ', '_')}"),
                )
              }
            }
          }

          StudioSliderRow(
            title = "Base Interval",
            subtitle = "Target gap between consecutive taps (down to 15ms)",
            valueLabel = "${preset.baseIntervalMs} ms",
            value = preset.baseIntervalMs.toFloat(),
            valueRange = 15f..2500f,
            step = 5f,
            onValueChange = { next ->
              onUpdatePreset { it.copy(baseIntervalMs = next.roundToInt()) }
            },
            testTagPrefix = "base_interval",
          )

          StudioSliderRow(
            title = "Interval Variance",
            subtitle = "Randomized spread around the base tempo",
            valueLabel = "±${preset.intervalVarianceMs} ms",
            value = preset.intervalVarianceMs.toFloat(),
            valueRange = 0f..600f,
            step = 5f,
            accentColor = MaterialTheme.colorScheme.secondary,
            onValueChange = { next ->
              onUpdatePreset { it.copy(intervalVarianceMs = next.roundToInt()) }
            },
            testTagPrefix = "variance",
          )

          StudioSliderRow(
            title = "Hold Duration Range",
            subtitle = "Varies finger contact time per tap",
            valueLabel = "${preset.holdDurationMinMs}–${preset.holdDurationMaxMs} ms",
            value = preset.holdDurationMaxMs.toFloat(),
            valueRange = 15f..260f,
            step = 5f,
            onValueChange = { nextMax ->
              val clampedMax = nextMax.roundToInt().coerceAtLeast(15)
              val matchedMin = (clampedMax * 0.55f).roundToInt().coerceIn(10, clampedMax - 4)
              onUpdatePreset {
                it.copy(holdDurationMinMs = matchedMin, holdDurationMaxMs = clampedMax)
              }
            },
            testTagPrefix = "hold_max",
          )
        }
      }

      // Organic Motion & Spatial Dispersion
      item {
        SectionCard {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.TouchApp,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Natural Finger Motion",
              style = MaterialTheme.typography.titleLarge,
            )
          }

          StudioSliderRow(
            title = "Touch Dispersion Radius",
            subtitle = "Scatters taps gently around each target point",
            valueLabel = "${preset.positionRadiusDp.roundToInt()} dp",
            value = preset.positionRadiusDp,
            valueRange = 0f..36f,
            step = 1f,
            onValueChange = { next ->
              onUpdatePreset { it.copy(positionRadiusDp = next.roundToInt().toFloat()) }
            },
            testTagPrefix = "radius",
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Micro-Drift Curve",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text = "Adds a subtle curved shift during finger contact",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
              checked = preset.microDriftEnabled,
              onCheckedChange = { enabled ->
                onUpdatePreset { it.copy(microDriftEnabled = enabled) }
              },
              modifier = Modifier.testTag("micro_drift_switch"),
            )
          }

          AnimatedVisibility(visible = preset.microDriftEnabled) {
            StudioSliderRow(
              title = "Drift Length",
              valueLabel = "${preset.microDriftDistanceDp.roundToInt()} dp",
              value = preset.microDriftDistanceDp,
              valueRange = 1f..14f,
              step = 1f,
              accentColor = MaterialTheme.colorScheme.secondary,
              onValueChange = { next ->
                onUpdatePreset { it.copy(microDriftDistanceDp = next.roundToInt().toFloat()) }
              },
              testTagPrefix = "drift_len",
            )
          }
        }
      }

      // Burst & Rest Cadence
      item {
        SectionCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Rounded.PauseCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp),
              )
              Column {
                Text(
                  text = "Burst & Rest Cycle",
                  style = MaterialTheme.typography.titleLarge,
                )
                Text(
                  text = "Inserts brief pauses between natural tap bursts",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = preset.burstRestEnabled,
              onCheckedChange = { enabled ->
                onUpdatePreset { it.copy(burstRestEnabled = enabled) }
              },
              modifier = Modifier.testTag("burst_rest_switch"),
            )
          }

          AnimatedVisibility(visible = preset.burstRestEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              StudioSliderRow(
                title = "Taps Per Burst",
                valueLabel = "${preset.burstMinTaps}–${preset.burstMaxTaps}",
                value = preset.burstMaxTaps.toFloat(),
                valueRange = 6f..60f,
                step = 1f,
                accentColor = MaterialTheme.colorScheme.secondary,
                onValueChange = { nextMax ->
                  val maxVal = nextMax.roundToInt().coerceAtLeast(6)
                  val minVal = (maxVal * 0.35f).roundToInt().coerceIn(3, maxVal - 1)
                  onUpdatePreset { it.copy(burstMinTaps = minVal, burstMaxTaps = maxVal) }
                },
                testTagPrefix = "burst_max",
              )

              StudioSliderRow(
                title = "Rest Min Duration",
                valueLabel = String.format("%.1f s", preset.restMinMs / 1000f),
                value = preset.restMinMs.toFloat(),
                valueRange = 250f..9500f,
                step = 250f,
                accentColor = MaterialTheme.colorScheme.secondary,
                onValueChange = { nextMin ->
                  val minVal = nextMin.roundToInt().coerceIn(250, 9500)
                  val maxVal = preset.restMaxMs.coerceAtLeast(minVal)
                  onUpdatePreset { it.copy(restMinMs = minVal, restMaxMs = maxVal) }
                },
                testTagPrefix = "rest_min",
              )

              StudioSliderRow(
                title = "Rest Max Duration",
                valueLabel = String.format("%.1f s", preset.restMaxMs / 1000f),
                value = preset.restMaxMs.toFloat(),
                valueRange = 500f..10000f,
                step = 250f,
                accentColor = MaterialTheme.colorScheme.secondary,
                onValueChange = { nextMax ->
                  val maxVal = nextMax.roundToInt().coerceIn(500, 10000)
                  val minVal = preset.restMinMs.coerceAtMost(maxVal)
                  onUpdatePreset { it.copy(restMinMs = minVal, restMaxMs = maxVal) }
                },
                testTagPrefix = "rest_max",
              )
            }
          }
        }
      }

      // Stop Conditions
      item {
        SectionCard {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Timer,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Session Limit",
              style = MaterialTheme.typography.titleLarge,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            StopConditionMode.entries.forEach { mode ->
              FilterChip(
                selected = preset.stopMode == mode,
                onClick = { onUpdatePreset { it.copy(stopMode = mode) } },
                label = {
                  Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                modifier = Modifier
                  .weight(1f)
                  .testTag("stop_mode_${mode.name}"),
              )
            }
          }

          AnimatedVisibility(visible = preset.stopMode == StopConditionMode.TAP_COUNT) {
            StudioSliderRow(
              title = "Stop After Taps",
              valueLabel = "${preset.stopTapCount} taps",
              value = preset.stopTapCount.toFloat(),
              valueRange = 10f..1000f,
              step = 10f,
              onValueChange = { next ->
                onUpdatePreset { it.copy(stopTapCount = next.roundToInt()) }
              },
              testTagPrefix = "stop_taps",
            )
          }

          AnimatedVisibility(visible = preset.stopMode == StopConditionMode.DURATION_SECONDS) {
            StudioSliderRow(
              title = "Stop After Duration",
              valueLabel = "${preset.stopDurationSeconds} s",
              value = preset.stopDurationSeconds.toFloat(),
              valueRange = 10f..600f,
              step = 5f,
              onValueChange = { next ->
                onUpdatePreset { it.copy(stopDurationSeconds = next.roundToInt()) }
              },
              testTagPrefix = "stop_seconds",
            )
          }
        }
      }

      // Target sequence summary
      item {
        SectionCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Layers,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = "Tap Sequence (${preset.targets.size})",
                style = MaterialTheme.typography.titleLarge,
              )
            }

            OutlinedButton(
              onClick = onAddTarget,
              enabled = preset.targets.size < 6,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag("add_target_btn"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AddLocationAlt,
                contentDescription = stringResource(R.string.cd_add_target),
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text("Add", style = MaterialTheme.typography.labelLarge)
            }
          }

          preset.targets.forEachIndexed { index, target ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = target.label,
                    style = MaterialTheme.typography.titleSmall,
                  )
                  Text(
                    text = "X ${(target.xFraction * 100).roundToInt()}%  ·  Y ${(target.yFraction * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (preset.targets.size > 1) {
                  IconButton(
                    onClick = { onRemoveTarget(target.id) },
                    modifier = Modifier.testTag("remove_target_${target.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.DeleteOutline,
                      contentDescription = stringResource(R.string.cd_remove_target),
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
            }
          }

          Text(
            text = "Open Sandbox to drag target markers interactively, or adjust them with the floating overlay.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun ServiceStatusCard(
  isServiceEnabled: Boolean,
  serviceStatus: LiveServiceStatus,
  onOpenDisclosure: () -> Unit,
  onToggleOverlay: () -> Unit,
  onStopService: () -> Unit,
  onOpenSandbox: () -> Unit,
) {
  val accentColor = when {
    serviceStatus.isRunning -> MaterialTheme.colorScheme.secondary
    isServiceEnabled -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.outline
  }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = if (isServiceEnabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    else MaterialTheme.colorScheme.surface,
    border = BorderStroke(
      1.dp,
      if (isServiceEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
      else MaterialTheme.colorScheme.outlineVariant,
    ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (isServiceEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.AccessibilityNew,
            contentDescription = null,
            tint = if (isServiceEnabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = when {
              serviceStatus.isRunning -> "Active · ${serviceStatus.liveTapCount} taps dispatched"
              isServiceEnabled -> stringResource(R.string.service_enabled_title)
              else -> stringResource(R.string.service_disabled_title)
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = when {
              serviceStatus.isRunning -> "Last gap ${serviceStatus.lastIntervalMs} ms · Offset ${serviceStatus.lastDriftLabel}"
              serviceStatus.stopReason.isNotBlank() && isServiceEnabled -> "Last run: ${serviceStatus.stopReason} (${serviceStatus.liveTapCount} taps)"
              isServiceEnabled -> stringResource(R.string.service_enabled_subtitle)
              else -> stringResource(R.string.service_disabled_subtitle)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (!isServiceEnabled) {
          Button(
            onClick = onOpenDisclosure,
            modifier = Modifier
              .weight(1f)
              .testTag("enable_service_btn"),
          ) {
            Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.action_enable_service))
          }
          OutlinedButton(
            onClick = onOpenSandbox,
            modifier = Modifier
              .weight(1f)
              .testTag("try_sandbox_btn"),
          ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Try Sandbox")
          }
        } else {
          if (serviceStatus.isRunning) {
            Button(
              onClick = onStopService,
              colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              ),
              modifier = Modifier
                .weight(1f)
                .testTag("stop_service_btn"),
            ) {
              Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.action_stop_tap))
            }
          }
          Button(
            onClick = onToggleOverlay,
            enabled = serviceStatus.isConnected,
            modifier = Modifier
              .weight(1f)
              .testTag("toggle_overlay_btn"),
          ) {
            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              if (serviceStatus.isOverlayVisible) stringResource(R.string.action_hide_overlay)
              else stringResource(R.string.action_launch_overlay),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ActivePresetHeroCard(
  preset: TapPreset,
  hasUnsavedChanges: Boolean,
  waveformSamples: List<Int>,
  onSavePreset: () -> Unit,
  onOpenPresets: () -> Unit,
  onOpenSandbox: () -> Unit,
) {
  val bgPrimary = MaterialTheme.colorScheme.surfaceContainer
  val bgAccent = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
  val rangeText = remember(preset.minIntervalMs, preset.maxIntervalMs) {
    "${preset.minIntervalMs}–${preset.maxIntervalMs}ms"
  }
  val tpsText = remember(preset.estimatedTps) {
    String.format("%.1f /s", preset.estimatedTps)
  }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = Color.Transparent,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.linearGradient(colors = listOf(bgPrimary, bgAccent)),
        )
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "ACTIVE PRESET",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            if (hasUnsavedChanges) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
              ) {
                Text(
                  text = "MODIFIED",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
          Spacer(Modifier.height(2.dp))
          Text(
            text = preset.name,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
              .clickable(onClick = onOpenPresets)
              .testTag("active_preset_title"),
          )
        }

        if (hasUnsavedChanges) {
          Button(
            onClick = onSavePreset,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag("save_active_preset_btn"),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(stringResource(R.string.action_save))
          }
        } else {
          OutlinedButton(
            onClick = onOpenPresets,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag("switch_preset_btn"),
          ) {
            Text("Switch")
          }
        }
      }

      CadenceWaveformStrip(
        intervalsMs = waveformSamples,
        baseIntervalMs = preset.baseIntervalMs,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricPill(label = "Avg Pace", value = tpsText, modifier = Modifier.weight(1f))
        MetricPill(
          label = "Spread",
          value = rangeText,
          accentColor = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.weight(1.25f),
        )
        MetricPill(
          label = "Targets",
          value = "${preset.targets.size} pt${if (preset.targets.size == 1) "" else "s"}",
          accentColor = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(0.85f),
        )
      }

      OutlinedButton(
        onClick = onOpenSandbox,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("open_sandbox_from_hero_btn"),
      ) {
        Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Preview & Drag Targets in Sandbox")
      }
    }
  }
}
