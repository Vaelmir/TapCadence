package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TapPreset
import com.example.ui.components.CadenceWaveformStrip

@Composable
fun PresetsScreen(
  presets: List<TapPreset>,
  activePresetId: Long,
  selectedCategory: String,
  waveformProvider: (TapPreset) -> List<Int>,
  onCategorySelected: (String) -> Unit,
  onSelectPreset: (TapPreset) -> Unit,
  onToggleFavorite: (TapPreset) -> Unit,
  onCreatePreset: () -> Unit,
  onEditPreset: (TapPreset) -> Unit,
  onDuplicatePreset: (TapPreset) -> Unit,
  onDeletePreset: (TapPreset) -> Unit,
  modifier: Modifier = Modifier,
) {
  val categories = remember { listOf("All", "Favorites", "Balanced", "Fast", "Sequence", "Slow", "Testing", "Custom") }
  val filtered = remember(presets, selectedCategory) {
    when (selectedCategory) {
      "All" -> presets
      "Favorites" -> presets.filter { it.isFavorite }
      else -> presets.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
    ) {
      // Category filter row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        categories.forEach { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { onCategorySelected(cat) },
            label = { Text(cat) },
            modifier = Modifier.testTag("filter_chip_$cat"),
          )
        }
      }

      if (filtered.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Bookmarks,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
              modifier = Modifier.size(44.dp),
            )
            Text(
              text = "No presets in \"$selectedCategory\"",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "Tap the + button to save your current Studio tuning as a reusable preset.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(filtered, key = { it.id }) { item ->
            val isActive = item.id == activePresetId
            val waveform = remember(item.baseIntervalMs, item.intervalVarianceMs, item.distribution) {
              waveformProvider(item)
            }
            PresetCard(
              preset = item,
              isActive = isActive,
              waveformSamples = waveform,
              canDelete = presets.size > 1,
              onClick = { onSelectPreset(item) },
              onToggleFavorite = { onToggleFavorite(item) },
              onEdit = { onEditPreset(item) },
              onDuplicate = { onDuplicatePreset(item) },
              onDelete = { onDeletePreset(item) },
            )
          }
        }
      }
    }

    FloatingActionButton(
      onClick = onCreatePreset,
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(18.dp)
        .testTag("create_preset_fab"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Add,
        contentDescription = stringResource(R.string.action_new_preset),
      )
    }
  }
}

@Composable
private fun PresetCard(
  preset: TapPreset,
  isActive: Boolean,
  waveformSamples: List<Int>,
  canDelete: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  onEdit: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("preset_card_${preset.id}"),
    shape = MaterialTheme.shapes.large,
    color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
    else MaterialTheme.colorScheme.surface,
    border = BorderStroke(
      width = if (isActive) 1.5.dp else 1.dp,
      color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
    ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
              Text(
                text = preset.category.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
            if (isActive) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Active preset",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "ACTIVE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
          Spacer(Modifier.height(4.dp))
          Text(
            text = preset.name,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        IconButton(
          onClick = onToggleFavorite,
          modifier = Modifier.testTag("preset_fav_${preset.id}"),
        ) {
          Icon(
            imageVector = if (preset.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
            contentDescription = stringResource(R.string.cd_toggle_favorite),
            tint = if (preset.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Box {
          IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.testTag("preset_menu_${preset.id}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.MoreVert,
              contentDescription = stringResource(R.string.cd_more_options),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
          ) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_edit)) },
              leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onEdit()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_duplicate)) },
              leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onDuplicate()
              },
            )
            if (canDelete) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                  Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                  )
                },
                onClick = {
                  menuExpanded = false
                  onDelete()
                },
              )
            }
          }
        }
      }

      if (preset.description.isNotBlank()) {
        Text(
          text = preset.description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(end = 10.dp),
        )
      }

      CadenceWaveformStrip(
        intervalsMs = waveformSamples,
        baseIntervalMs = preset.baseIntervalMs,
        modifier = Modifier
          .height(36.dp)
          .padding(end = 10.dp),
      )

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(end = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${preset.baseIntervalMs}ms ±${preset.intervalVarianceMs}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
          text = preset.distribution.label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        Text(
          text = "${preset.targets.size} pt${if (preset.targets.size == 1) "" else "s"}  ·  ${String.format("%.1f/s", preset.estimatedTps)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.secondary,
        )
      }
    }
  }
}
