package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.SandboxRipple
import com.example.data.model.TapPreset
import com.example.data.model.TapTarget
import com.example.ui.SandboxUiState
import com.example.ui.components.IntervalSparkline
import com.example.ui.components.MetricPill
import kotlin.math.hypot

@Composable
fun SandboxScreen(
  preset: TapPreset,
  sandboxState: SandboxUiState,
  onStartStop: () -> Unit,
  onReset: () -> Unit,
  onToggleHeatmap: () -> Unit,
  onToggleDriftVectors: () -> Unit,
  onMoveTarget: (index: Int, xFraction: Float, yFraction: Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val onPrimary = MaterialTheme.colorScheme.onPrimary
  val outlineVariant = MaterialTheme.colorScheme.outlineVariant
  val surfaceBg = MaterialTheme.colorScheme.surface
  val surfaceAlt = MaterialTheme.colorScheme.surfaceContainer

  val frameNanosState = remember { mutableLongStateOf(System.nanoTime()) }
  LaunchedEffect(sandboxState.isRunning, sandboxState.ripples.lastOrNull()?.id) {
    while (sandboxState.isRunning || sandboxState.ripples.isNotEmpty()) {
      withFrameNanos { frameNanosState.longValue = it }
      if (
        !sandboxState.isRunning &&
        sandboxState.ripples.all { (frameNanosState.longValue - it.createdAtNanos) > 1_200_000_000L }
      ) {
        break
      }
    }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Compact controls strip
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onStartStop,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (sandboxState.isRunning) MaterialTheme.colorScheme.error else primary,
            contentColor = if (sandboxState.isRunning) MaterialTheme.colorScheme.onError else onPrimary,
          ),
          contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
          modifier = Modifier.testTag("sandbox_start_stop_btn"),
        ) {
          Icon(
            imageVector = if (sandboxState.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(if (sandboxState.isRunning) "Stop Test" else "Run Test")
        }

        FilterChip(
          selected = sandboxState.showHeatmap,
          onClick = onToggleHeatmap,
          leadingIcon = {
            Icon(Icons.Rounded.BlurOn, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          label = { Text("Scatter") },
          modifier = Modifier.testTag("sandbox_heatmap_chip"),
        )

        FilterChip(
          selected = sandboxState.showDriftVectors,
          onClick = onToggleDriftVectors,
          leadingIcon = {
            Icon(Icons.Rounded.Timeline, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          label = { Text("Arcs") },
          modifier = Modifier.testTag("sandbox_arcs_chip"),
        )

        Spacer(Modifier.weight(1f))

        IconButton(
          onClick = onReset,
          modifier = Modifier.testTag("sandbox_reset_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = stringResource(R.string.action_reset),
          )
        }
      }

      // Interactive Visualizer Pad with draw-phase-only drag & ripple updates
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        border = BorderStroke(
          1.5.dp,
          if (sandboxState.isRunning) primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline,
        ),
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(colors = listOf(surfaceAlt, surfaceBg))),
        ) {
          SandboxCanvas(
            targets = preset.targets,
            positionRadiusDp = preset.positionRadiusDp,
            heatmapPoints = sandboxState.heatmapPoints,
            ripples = sandboxState.ripples,
            showHeatmap = sandboxState.showHeatmap,
            showDriftVectors = sandboxState.showDriftVectors,
            frameNanosState = frameNanosState,
            primary = primary,
            secondary = secondary,
            onPrimary = onPrimary,
            outlineVariant = outlineVariant,
            onMoveTarget = onMoveTarget,
            modifier = Modifier
              .fillMaxSize()
              .clip(MaterialTheme.shapes.large)
              .testTag("sandbox_canvas"),
          )

          // Helper overlay badge inside top-left of canvas
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(12.dp),
          ) {
            Text(
              text = if (sandboxState.isRunning) {
                "LIVE · ${preset.baseIntervalMs}MS ${preset.distribution.label.uppercase()}"
              } else {
                "Drag numbered markers to reposition"
              },
              style = MaterialTheme.typography.labelSmall,
              color = if (sandboxState.isRunning) primary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }
      }

      // Live Telemetry Strip
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricPill(
          label = "Taps",
          value = "${sandboxState.tapCount}",
          modifier = Modifier.weight(1f),
        )
        MetricPill(
          label = "Avg Gap",
          value = if (sandboxState.averageIntervalMs > 0) "${sandboxState.averageIntervalMs}ms" else "--",
          accentColor = secondary,
          modifier = Modifier.weight(1.1f),
        )
        MetricPill(
          label = "Hold",
          value = if (sandboxState.lastHoldMs > 0) "${sandboxState.lastHoldMs}ms" else "--",
          accentColor = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        MetricPill(
          label = "Pace",
          value = if (sandboxState.currentTps > 0f) String.format("%.1f/s", sandboxState.currentTps) else "--",
          modifier = Modifier.weight(1f),
        )
      }

      // Live Interval Sparkline Card
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Observed Intervals",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              text = if (sandboxState.recentIntervalsMs.isEmpty()) "Waiting for test run"
              else "${sandboxState.minObservedMs}–${sandboxState.maxObservedMs} ms · Offset ${sandboxState.lastOffsetLabel}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IntervalSparkline(
            samples = sandboxState.recentIntervalsMs,
            referenceMs = preset.baseIntervalMs,
            height = 46.dp,
          )
        }
      }
      Spacer(Modifier.height(2.dp))
    }
  }
}

/**
 * Isolated draw-phase Canvas so dragging markers and animating ripples never
 * trigger recomposition of the surrounding screen or cancel drag gestures.
 */
@Composable
private fun SandboxCanvas(
  targets: List<TapTarget>,
  positionRadiusDp: Float,
  heatmapPoints: List<Pair<Float, Float>>,
  ripples: List<SandboxRipple>,
  showHeatmap: Boolean,
  showDriftVectors: Boolean,
  frameNanosState: State<Long>,
  primary: Color,
  secondary: Color,
  onPrimary: Color,
  outlineVariant: Color,
  onMoveTarget: (index: Int, xFraction: Float, yFraction: Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()

  val latestTargets by rememberUpdatedState(targets)
  val latestOnMoveTarget by rememberUpdatedState(onMoveTarget)

  var canvasSize by remember { mutableStateOf(IntSize.Zero) }
  // Local drag state updated ONLY inside draw phase for zero-lag dragging.
  val draggedIndex = remember { mutableIntStateOf(-1) }
  val dragFracX = remember { mutableFloatStateOf(0.5f) }
  val dragFracY = remember { mutableFloatStateOf(0.5f) }

  // Pre-measured marker labels ("1".."6") so draw never measures text.
  val markerLabels = remember(textMeasurer, onPrimary) {
    (1..6).map { num ->
      textMeasurer.measure(
        text = num.toString(),
        style = TextStyle(
          color = onPrimary,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
        ),
      )
    }
  }

  val sequenceDash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f)) }
  val ringDash = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) }

  Box(
    modifier = modifier
      .onSizeChanged { canvasSize = it }
      // Key strictly on canvasSize & target count so moving x/y never cancels drag!
      .pointerInput(canvasSize, targets.size) {
        val hitRadiusPx = with(density) { 46.dp.toPx() }
        detectDragGestures(
          onDragStart = { startOffset ->
            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
            var closest = -1
            var bestDist = hitRadiusPx
            latestTargets.forEachIndexed { idx, target ->
              val tx = target.xFraction * w
              val ty = target.yFraction * h
              val d = hypot(startOffset.x - tx, startOffset.y - ty)
              if (d < bestDist) {
                bestDist = d
                closest = idx
              }
            }
            if (closest >= 0) {
              draggedIndex.intValue = closest
              dragFracX.floatValue = latestTargets[closest].xFraction
              dragFracY.floatValue = latestTargets[closest].yFraction
            }
          },
          onDragEnd = {
            val idx = draggedIndex.intValue
            if (idx in latestTargets.indices) {
              latestOnMoveTarget(idx, dragFracX.floatValue, dragFracY.floatValue)
            }
            draggedIndex.intValue = -1
          },
          onDragCancel = {
            draggedIndex.intValue = -1
          },
          onDrag = { change, _ ->
            val idx = draggedIndex.intValue
            if (idx >= 0 && canvasSize.width > 0 && canvasSize.height > 0) {
              change.consume()
              dragFracX.floatValue = (change.position.x / canvasSize.width.toFloat()).coerceIn(0.08f, 0.92f)
              dragFracY.floatValue = (change.position.y / canvasSize.height.toFloat()).coerceIn(0.08f, 0.92f)
            }
          },
        )
      }
      .drawWithCache {
        val w = size.width
        val h = size.height
        val step = 32.dp.toPx()
        val gridPath = Path().apply {
          var gx = step
          while (gx < w) {
            moveTo(gx, 0f)
            lineTo(gx, h)
            gx += step
          }
          var gy = step
          while (gy < h) {
            moveTo(0f, gy)
            lineTo(w, gy)
            gy += step
          }
        }
        val gridColor = outlineVariant.copy(alpha = 0.25f)
        val heatRadius = 3.2.dp.toPx()
        val seqStroke = Stroke(width = 2.dp.toPx(), pathEffect = sequenceDash)
        val dispStroke = Stroke(width = 1.25.dp.toPx(), pathEffect = ringDash)
        val rippleStroke = Stroke(width = 2.dp.toPx())
        val markerBorderStroke = Stroke(width = 2.dp.toPx())
        val driftWidth = 2.dp.toPx()
        val dotRadius = 2.4.dp.toPx()
        val markerRadius = 15.dp.toPx()
        val dragHaloRadius = 22.dp.toPx()
        val dispPx = (positionRadiusDp * density.density * 1.4f).coerceAtLeast(16.dp.toPx())
        val restFillBase = 8.dp.toPx()
        val restFillGrow = 54.dp.toPx()
        val normFillGrow = 34.dp.toPx()
        val ringBase = 6.dp.toPx()

        onDrawBehind {
          // Cached single-call grid
          drawPath(path = gridPath, color = gridColor, style = Stroke(width = 1f))

          val activeDrag = draggedIndex.intValue
          fun targetX(idx: Int): Float =
            (if (idx == activeDrag) dragFracX.floatValue else targets[idx].xFraction) * w

          fun targetY(idx: Int): Float =
            (if (idx == activeDrag) dragFracY.floatValue else targets[idx].yFraction) * h

          // Sequence connecting dashes
          if (targets.size > 1) {
            val seqColor = primary.copy(alpha = 0.3f)
            for (i in targets.indices) {
              val next = (i + 1) % targets.size
              drawLine(
                color = seqColor,
                start = Offset(targetX(i), targetY(i)),
                end = Offset(targetX(next), targetY(next)),
                strokeWidth = seqStroke.width,
                pathEffect = sequenceDash,
              )
            }
          }

          // Scatter heatmap dots
          if (showHeatmap && heatmapPoints.isNotEmpty()) {
            val count = heatmapPoints.size.toFloat()
            for (idx in heatmapPoints.indices) {
              val pt = heatmapPoints[idx]
              val alpha = 0.14f + ((idx + 1f) / count) * 0.34f
              drawCircle(
                color = primary.copy(alpha = alpha),
                radius = heatRadius,
                center = Offset(pt.first * w, pt.second * h),
              )
            }
          }

          // Ripples read frameNanos ONLY in draw phase
          val nowNanos = frameNanosState.value
          for (i in ripples.indices) {
            val ripple = ripples[i]
            val ageSec = ((nowNanos - ripple.createdAtNanos) / 1_000_000_000f).coerceAtLeast(0f)
            val lifeSec = if (ripple.isRestMarker) 1.05f else 0.58f
            if (ageSec <= lifeSec) {
              val progress = ageSec / lifeSec
              val alpha = (1f - progress) * (1f - progress)
              val sx = ripple.xFraction * w
              val sy = ripple.yFraction * h
              val start = Offset(sx, sy)
              val ringColor = if (ripple.isRestMarker) secondary else primary
              val grow = if (ripple.isRestMarker) restFillGrow else normFillGrow

              drawCircle(
                color = ringColor.copy(alpha = alpha * 0.22f),
                radius = restFillBase + progress * grow,
                center = start,
              )
              drawCircle(
                color = ringColor.copy(alpha = alpha * 0.88f),
                radius = ringBase + progress * grow,
                center = start,
                style = rippleStroke,
              )

              if (showDriftVectors) {
                val ex = ripple.endXFraction * w
                val ey = ripple.endYFraction * h
                if (hypot(ex - sx, ey - sy) > 1.5f) {
                  val end = Offset(ex, ey)
                  drawLine(
                    color = secondary.copy(alpha = alpha * 0.9f),
                    start = start,
                    end = end,
                    strokeWidth = driftWidth,
                  )
                  drawCircle(
                    color = secondary.copy(alpha = alpha),
                    radius = dotRadius,
                    center = end,
                  )
                }
              }
            }
          }

          // Dispersion zones & draggable numbered target markers
          for (idx in targets.indices) {
            val center = Offset(targetX(idx), targetY(idx))
            val isDraggingThis = idx == activeDrag

            if (isDraggingThis) {
              drawCircle(
                color = primary.copy(alpha = 0.26f),
                radius = dragHaloRadius,
                center = center,
              )
            }
            drawCircle(
              color = primary.copy(alpha = 0.08f),
              radius = dispPx,
              center = center,
            )
            drawCircle(
              color = primary.copy(alpha = 0.42f),
              radius = dispPx,
              center = center,
              style = dispStroke,
            )
            drawCircle(
              color = primary,
              radius = markerRadius,
              center = center,
            )
            drawCircle(
              color = Color.White,
              radius = markerRadius,
              center = center,
              style = markerBorderStroke,
            )

            val labelLayout = markerLabels[idx.coerceIn(0, markerLabels.lastIndex)]
            drawText(
              textLayoutResult = labelLayout,
              topLeft = Offset(
                center.x - labelLayout.size.width / 2f,
                center.y - labelLayout.size.height / 2f,
              ),
            )
          }
        }
      },
  )
}
