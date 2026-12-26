package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.TapSession
import com.example.ui.components.IntervalSparkline
import com.example.ui.components.MetricPill
import com.example.update.AppUpdateManager
import com.example.update.UpdateCheckState
import com.example.update.UpdatePreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ActivityScreen(
  sessions: List<TapSession>,
  updatePreferences: UpdatePreferences,
  updateState: UpdateCheckState,
  onSaveUpdateSettings: (repoSlug: String, autoCheck: Boolean) -> Unit,
  onCheckForUpdates: () -> Unit,
  onOpenDownload: (String) -> Unit,
  onClearHistory: () -> Unit,
  onOpenInfo: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val totalTaps = remember(sessions) { sessions.sumOf { it.tapCount } }
  val avgGap = remember(sessions) {
    if (sessions.isEmpty()) 0 else sessions.map { it.averageIntervalMs }.average().toInt()
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // KPI strip
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          MetricPill(
            label = "Sessions",
            value = "${sessions.size}",
            modifier = Modifier.weight(1f),
          )
          MetricPill(
            label = "Total Taps",
            value = "$totalTaps",
            accentColor = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1.1f),
          )
          MetricPill(
            label = "Mean Gap",
            value = if (avgGap > 0) "${avgGap}ms" else "--",
            accentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
        }
      }

      // App Updates card
      item {
        AppUpdatesCard(
          preferences = updatePreferences,
          updateState = updateState,
          onSaveSettings = onSaveUpdateSettings,
          onCheckNow = onCheckForUpdates,
          onOpenDownload = onOpenDownload,
        )
      }

      // Transparency & Responsible Use Card
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Transparent & Device-Local",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text = "No screen reading, cloud sync, or stealth cloaking. Review usage notes anytime.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            TextButton(
              onClick = onOpenInfo,
              modifier = Modifier.testTag("activity_info_btn"),
            ) {
              Text("Details")
            }
          }
        }
      }

      if (sessions.isNotEmpty()) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Recent Sessions",
              style = MaterialTheme.typography.titleLarge,
            )
            TextButton(
              onClick = onClearHistory,
              modifier = Modifier.testTag("clear_sessions_btn"),
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteSweep,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text("Clear", color = MaterialTheme.colorScheme.error)
            }
          }
        }

        items(sessions, key = { it.id }) { session ->
          SessionCard(session = session)
        }
      } else {
        item {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 4.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(40.dp),
              )
              Text(
                text = "No sessions recorded yet",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "Run a quick rhythm test in Sandbox or use the floating toolbar to log timing metrics here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AppUpdatesCard(
  preferences: UpdatePreferences,
  updateState: UpdateCheckState,
  onSaveSettings: (repoSlug: String, autoCheck: Boolean) -> Unit,
  onCheckNow: () -> Unit,
  onOpenDownload: (String) -> Unit,
) {
  var repoInput by remember(preferences.repoSlug) { mutableStateOf(preferences.repoSlug) }
  var autoCheck by remember(preferences.autoCheckEnabled) { mutableStateOf(preferences.autoCheckEnabled) }

  val isUpdateReady = updateState is UpdateCheckState.UpdateAvailable
  val borderColor = if (isUpdateReady) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = if (isUpdateReady) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f)
    else MaterialTheme.colorScheme.surface,
    border = BorderStroke(if (isUpdateReady) 1.5.dp else 1.dp, borderColor),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = if (isUpdateReady) Icons.Rounded.CloudDownload else Icons.Rounded.SystemUpdateAlt,
            contentDescription = null,
            tint = if (isUpdateReady) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
          Column {
            Text(
              text = "App Updates",
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = "Installed v${BuildConfig.VERSION_NAME}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (updateState is UpdateCheckState.UpToDate) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "UP TO DATE",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      if (updateState is UpdateCheckState.UpdateAvailable) {
        val release = updateState.release
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = buildString {
                append("New release: ${release.title} (v${release.displayVersion})")
                if (release.isPreRelease) append(" · Pre-release")
              },
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.secondary,
            )
            if (release.notes.isNotBlank()) {
              Text(
                text = release.notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Button(
              onClick = { onOpenDownload(release.downloadUrl) },
              colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .testTag("update_direct_download_btn"),
            ) {
              Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(
                if (release.directApkUrl != null) "Direct Download (${release.apkFileName ?: "APK"})"
                else "Download Latest Release",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      } else if (updateState is UpdateCheckState.Error) {
        Text(
          text = updateState.message,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      } else if (updateState is UpdateCheckState.NotConfigured) {
        Text(
          text = "Enter your GitHub Releases repository (owner/repo) to enable automatic new-release alerts and direct APK downloads.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      OutlinedTextField(
        value = repoInput,
        onValueChange = { repoInput = it },
        label = { Text("GitHub releases repo or URL") },
        placeholder = { Text(AppUpdateManager.DEFAULT_RELEASES_URL) },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("update_repo_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Auto-check on app open",
          style = MaterialTheme.typography.bodyMedium,
        )
        Switch(
          checked = autoCheck,
          onCheckedChange = {
            autoCheck = it
            onSaveSettings(repoInput, it)
          },
          modifier = Modifier.testTag("update_autocheck_switch"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = { onSaveSettings(repoInput, autoCheck) },
          modifier = Modifier
            .weight(1f)
            .testTag("update_save_repo_btn"),
        ) {
          Text("Save Source")
        }
        Button(
          onClick = {
            if (repoInput != preferences.repoSlug) {
              onSaveSettings(repoInput, autoCheck)
            } else {
              onCheckNow()
            }
          },
          enabled = updateState !is UpdateCheckState.Checking,
          modifier = Modifier
            .weight(1f)
            .testTag("update_check_now_btn"),
        ) {
          if (updateState is UpdateCheckState.Checking) {
            CircularProgressIndicator(
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Checking…")
          } else {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Check Now")
          }
        }
      }

      TextButton(
        onClick = { onOpenDownload(AppUpdateManager.releasesPageUrlFor(repoInput)) },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("update_open_releases_page_btn"),
      ) {
        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Open Releases Page (${AppUpdateManager.normalizeRepoSlug(repoInput).ifBlank { AppUpdateManager.DEFAULT_REPO_SLUG }})")
      }
    }
  }
}

@Composable
private fun SessionCard(session: TapSession) {
  val timestamp = remember(session.createdAt) {
    SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()).format(Date(session.createdAt))
  }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = session.presetName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "$timestamp  ·  ${session.source}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Text(
            text = "${session.tapCount} taps",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      IntervalSparkline(
        samples = session.intervalSamplesMs,
        referenceMs = session.averageIntervalMs,
        height = 40.dp,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Avg ${session.averageIntervalMs}ms (${session.minObservedMs}–${session.maxObservedMs})",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "${session.formattedDuration}  ·  ${session.restPausesCount} rests",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.secondary,
        )
      }
    }
  }
}
