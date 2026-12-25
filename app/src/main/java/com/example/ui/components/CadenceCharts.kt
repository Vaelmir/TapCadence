package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import kotlin.math.roundToInt

@Composable
fun CadenceWaveformStrip(
  intervalsMs: List<Int>,
  baseIntervalMs: Int,
  modifier: Modifier = Modifier,
  barColor: Color = MaterialTheme.colorScheme.primary,
  outlierColor: Color = MaterialTheme.colorScheme.secondary,
  trackColor: Color = MaterialTheme.colorScheme.outlineVariant,
) {
  val safeSamples = if (intervalsMs.isEmpty()) List(16) { baseIntervalMs.coerceAtLeast(100) } else intervalsMs
  val maxSample = (safeSamples.maxOrNull() ?: baseIntervalMs).coerceAtLeast(baseIntervalMs).coerceAtLeast(100)
  val minSample = (safeSamples.minOrNull() ?: baseIntervalMs).coerceAtMost(baseIntervalMs)
  val spread = (maxSample - minSample).coerceAtLeast(1)

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(54.dp),
  ) {
    val w = size.width
    val h = size.height
    val count = safeSamples.size
    val gap = 4.dp.toPx()
    val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(3.dp.toPx())

    val baseNorm = ((baseIntervalMs - minSample).toFloat() / spread).coerceIn(0.15f, 0.85f)
    val baseY = h - (baseNorm * (h * 0.78f)) - h * 0.1f
    drawLine(
      color = trackColor,
      start = Offset(0f, baseY),
      end = Offset(w, baseY),
      strokeWidth = 1.dp.toPx(),
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
    )

    safeSamples.forEachIndexed { index, value ->
      val ratio = ((value - minSample).toFloat() / spread).coerceIn(0.08f, 1f)
      val barH = (ratio * h * 0.8f).coerceAtLeast(8.dp.toPx())
      val x = index * (barW + gap)
      val y = h - barH
      val isOutlier = value > baseIntervalMs * 1.25f || value < baseIntervalMs * 0.75f
      val color = if (isOutlier) outlierColor else barColor
      drawRoundRect(
        brush = Brush.verticalGradient(
          colors = listOf(color, color.copy(alpha = 0.45f)),
          startY = y,
          endY = h,
        ),
        topLeft = Offset(x, y),
        size = Size(barW, barH),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
      )
    }
  }
}

@Composable
fun IntervalSparkline(
  samples: List<Int>,
  referenceMs: Int,
  modifier: Modifier = Modifier,
  height: Dp = 44.dp,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val outline = MaterialTheme.colorScheme.outlineVariant
  val surfaceContainer = MaterialTheme.colorScheme.surfaceContainerHigh

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(height)
      .clip(RoundedCornerShape(10.dp))
      .background(surfaceContainer.copy(alpha = 0.65f)),
  ) {
    val padX = 8.dp.toPx()
    val padY = 6.dp.toPx()
    val plotW = (size.width - padX * 2).coerceAtLeast(10f)
    val plotH = (size.height - padY * 2).coerceAtLeast(10f)

    if (samples.isEmpty()) {
      drawLine(
        color = outline,
        start = Offset(padX, size.height / 2f),
        end = Offset(size.width - padX, size.height / 2f),
        strokeWidth = 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
      )
      return@Canvas
    }

    val maxVal = (samples.maxOrNull() ?: referenceMs).coerceAtLeast(referenceMs).coerceAtLeast(100)
    val count = samples.size
    val gap = 2.dp.toPx()
    val barW = ((plotW - gap * (count - 1)) / count).coerceIn(2.dp.toPx(), 10.dp.toPx())

    samples.forEachIndexed { idx, value ->
      val isPause = value >= referenceMs * 1.6f && value >= 450
      val barH = ((value.toFloat() / maxVal) * plotH).coerceAtLeast(4.dp.toPx())
      val x = padX + idx * (barW + gap)
      val y = padY + (plotH - barH)
      drawRoundRect(
        color = if (isPause) secondary else primary.copy(alpha = 0.85f),
        topLeft = Offset(x, y),
        size = Size(barW, barH),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
      )
    }
  }
}

@Composable
fun StudioSliderRow(
  title: String,
  valueLabel: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  step: Float,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  testTagPrefix: String = "slider",
) {
  val animatedFraction by animateFloatAsState(
    targetValue = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.01f))
      .coerceIn(0f, 1f),
    animationSpec = tween(durationMillis = 120),
    label = "slider_fraction",
  )

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Spacer(Modifier.width(8.dp))
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = accentColor.copy(alpha = 0.14f),
        border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
      ) {
        Text(
          text = valueLabel,
          style = MaterialTheme.typography.labelMedium,
          color = accentColor,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = {
          val next = (value - step).coerceIn(valueRange.start, valueRange.endInclusive)
          onValueChange((next / step).roundToInt() * step)
        },
        modifier = Modifier.testTag("${testTagPrefix}_dec"),
      ) {
        Box(
          modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Remove,
            contentDescription = stringResource(R.string.cd_decrease_value),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      Slider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = { onValueChange(it) },
        valueRange = valueRange,
        colors = SliderDefaults.colors(
          thumbColor = accentColor,
          activeTrackColor = accentColor,
          inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
        modifier = Modifier
          .weight(1f)
          .testTag("${testTagPrefix}_track"),
      )

      IconButton(
        onClick = {
          val next = (value + step).coerceIn(valueRange.start, valueRange.endInclusive)
          onValueChange((next / step).roundToInt() * step)
        },
        modifier = Modifier.testTag("${testTagPrefix}_inc"),
      ) {
        Box(
          modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = stringResource(R.string.cd_increase_value),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    // Subtle precision gauge under slider
    if (animatedFraction >= 0f) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 48.dp)
          .height(2.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth(animatedFraction)
            .height(2.dp)
            .background(accentColor.copy(alpha = 0.65f)),
        )
      }
    }
  }
}

@Composable
fun SectionCard(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      content()
    }
  }
}

@Composable
fun MetricPill(
  label: String,
  value: String,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.labelLarge,
        color = accentColor,
      )
    }
  }
}
