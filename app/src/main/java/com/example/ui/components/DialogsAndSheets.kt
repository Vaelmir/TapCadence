package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TapPreset

@Composable
fun AccessibilityDisclosureDialog(
  onDismiss: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    icon = {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
      ) {
        Icon(
          imageVector = Icons.Rounded.AccessibilityNew,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(10.dp).size(26.dp),
        )
      }
    },
    title = {
      Text(
        text = stringResource(R.string.disclosure_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "TapCadence uses Android's official AccessibilityService gesture API only to dispatch taps you configure and explicitly start.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DisclosureBullet("Screen reading is disabled (canRetrieveWindowContent = false).")
        DisclosureBullet("No text, passwords, or app contents are read or stored.")
        DisclosureBullet("No stealth, spoofing, or anti-detection behavior is included.")
        DisclosureBullet("Stop immediately anytime from the floating bar or System Settings.")
      }
    },
    confirmButton = {
      Button(
        onClick = onOpenSettings,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier.testTag("disclosure_open_settings_btn"),
      ) {
        Text(stringResource(R.string.disclosure_continue))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("disclosure_cancel_btn"),
      ) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
private fun DisclosureBullet(text: String) {
  Row(
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = Icons.Rounded.CheckCircle,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.padding(top = 2.dp).size(16.dp),
    )
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
fun TransparencyInfoDialog(
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    icon = {
      Icon(
        imageVector = Icons.Rounded.Shield,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = "How TapCadence Works",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Designed for accessibility, repetitive comfort, and UI testing with organic timing variation.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = "Responsible Use & Scope",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Text(
              text = "All timing variance, radial offset, and drift curves use transparent Android dispatchGesture calls. This app does not include anti-detection, stealth cloaking, or anti-cheat bypass mechanisms. Please respect the terms of service of any app you use.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Text(
          text = "Everything stays local on your device inside Room storage. Zero network requests or cloud accounts required.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        modifier = Modifier.testTag("info_dialog_close_btn"),
      ) {
        Text("Got It")
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresetEditorDialog(
  initialPreset: TapPreset,
  onDismiss: () -> Unit,
  onSave: (TapPreset) -> Unit,
) {
  var name by remember(initialPreset.id) { mutableStateOf(initialPreset.name) }
  var description by remember(initialPreset.id) { mutableStateOf(initialPreset.description) }
  var category by remember(initialPreset.id) { mutableStateOf(initialPreset.category) }
  var isFavorite by remember(initialPreset.id) { mutableStateOf(initialPreset.isFavorite) }
  val categories = remember { listOf("Balanced", "Fast", "Sequence", "Slow", "Testing", "Custom") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = if (initialPreset.id == 0L) "New Preset" else "Edit Preset",
          style = MaterialTheme.typography.titleLarge,
        )
        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cd_close_dialog),
          )
        }
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { if (it.length <= 36) name = it },
          label = { Text("Preset name") },
          placeholder = { Text("e.g., Afternoon Reading") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("preset_name_input"),
        )

        OutlinedTextField(
          value = description,
          onValueChange = { if (it.length <= 120) description = it },
          label = { Text("Notes (optional)") },
          placeholder = { Text("Describe the pacing or purpose") },
          maxLines = 2,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("preset_description_input"),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Category",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            categories.forEach { cat ->
              FilterChip(
                selected = category == cat,
                onClick = { category = cat },
                label = { Text(cat, style = MaterialTheme.typography.bodySmall) },
                modifier = Modifier.testTag("preset_category_chip_$cat"),
              )
            }
          }
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Pin to favorites",
            style = MaterialTheme.typography.bodyMedium,
          )
          Switch(
            checked = isFavorite,
            onCheckedChange = { isFavorite = it },
            modifier = Modifier.testTag("preset_favorite_switch"),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            initialPreset.copy(
              name = name,
              description = description,
              category = category,
              isFavorite = isFavorite,
            ),
          )
        },
        modifier = Modifier.testTag("preset_dialog_save_btn"),
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("preset_dialog_cancel_btn"),
      ) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}
