package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.service.ServiceBridge
import com.example.ui.components.AccessibilityDisclosureDialog
import com.example.ui.components.PresetEditorDialog
import com.example.ui.components.TransparencyInfoDialog
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.PresetsScreen
import com.example.ui.screens.SandboxScreen
import com.example.ui.screens.StudioScreen
import com.example.update.UpdateCheckState

private data class NavDestination(
  val tab: AppTab,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val Destinations = listOf(
  NavDestination(AppTab.STUDIO, R.string.nav_studio, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_studio"),
  NavDestination(AppTab.SANDBOX, R.string.nav_sandbox, Icons.Rounded.TouchApp, Icons.Outlined.TouchApp, "nav_sandbox"),
  NavDestination(AppTab.PRESETS, R.string.nav_presets, Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks, "nav_presets"),
  NavDestination(AppTab.ACTIVITY, R.string.nav_activity, Icons.Rounded.History, Icons.Outlined.History, "nav_activity"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TapCadenceRoot(viewModel: TapViewModel) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
  val activePreset by viewModel.activePreset.collectAsStateWithLifecycle()
  val hasUnsavedChanges by viewModel.hasUnsavedChanges.collectAsStateWithLifecycle()
  val presets by viewModel.presets.collectAsStateWithLifecycle()
  val sessions by viewModel.sessions.collectAsStateWithLifecycle()
  val isServiceEnabled by viewModel.isServiceEnabledInSettings.collectAsStateWithLifecycle()
  val serviceStatus by viewModel.serviceStatus.collectAsStateWithLifecycle()
  val showDisclosure by viewModel.showDisclosureDialog.collectAsStateWithLifecycle()
  val showInfo by viewModel.showInfoSheet.collectAsStateWithLifecycle()
  val editingPreset by viewModel.editingPresetDialog.collectAsStateWithLifecycle()
  val filterCategory by viewModel.presetFilterCategory.collectAsStateWithLifecycle()
  val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
  val sandboxState by viewModel.sandboxState.collectAsStateWithLifecycle()
  val updatePreferences by viewModel.updatePreferences.collectAsStateWithLifecycle()
  val updateState by viewModel.updateState.collectAsStateWithLifecycle()
  val updateBannerDismissed by viewModel.updateBannerDismissed.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshServiceStatus(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    viewModel.refreshServiceStatus(context)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(feedback) {
    val msg = feedback ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearFeedback()
  }

  if (currentTab != AppTab.STUDIO) {
    BackHandler { viewModel.selectTab(AppTab.STUDIO) }
  }

  val waveformSamples = remember(
    activePreset.baseIntervalMs,
    activePreset.intervalVarianceMs,
    activePreset.distribution,
  ) {
    viewModel.previewWaveform(activePreset)
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 680.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      containerColor = MaterialTheme.colorScheme.background,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
          ),
          title = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              TapCadenceMark()
              Column {
                Text(
                  text = stringResource(R.string.app_name),
                  style = MaterialTheme.typography.titleLarge,
                )
                Text(
                  text = when (currentTab) {
                    AppTab.STUDIO -> "Cadence & motion tuning"
                    AppTab.SANDBOX -> "Interactive visualizer pad"
                    AppTab.PRESETS -> "${presets.size} saved presets"
                    AppTab.ACTIVITY -> "Local session logs"
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          },
          actions = {
            IconButton(
              onClick = { viewModel.openInfoSheet() },
              modifier = Modifier.testTag("top_bar_info_btn"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = stringResource(R.string.cd_open_info),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          },
        )
      },
      bottomBar = {
        if (!useRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
          ) {
            Destinations.forEach { dest ->
              val selected = currentTab == dest.tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = {
                  Text(
                    text = stringResource(dest.labelRes),
                    style = MaterialTheme.typography.labelLarge,
                  )
                },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.primary,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag(dest.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            Spacer(Modifier.size(16.dp))
            Destinations.forEach { dest ->
              val selected = currentTab == dest.tab
              NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                colors = NavigationRailItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.primary,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag(dest.testTag),
              )
            }
          }
          Spacer(Modifier.width(4.dp))
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
          val availableRelease = (updateState as? UpdateCheckState.UpdateAvailable)?.release
          AnimatedVisibility(visible = availableRelease != null && !updateBannerDismissed) {
            availableRelease?.let { release ->
              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "Update v${release.displayVersion} available",
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                      text = release.title,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                      maxLines = 1,
                    )
                  }
                  Button(
                    onClick = { viewModel.openUpdateDownload(release.downloadUrl) },
                    colors = ButtonDefaults.buttonColors(
                      containerColor = MaterialTheme.colorScheme.secondary,
                      contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("update_banner_download_btn"),
                  ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Download", style = MaterialTheme.typography.labelLarge)
                  }
                  IconButton(
                    onClick = viewModel::dismissUpdateBanner,
                    modifier = Modifier.testTag("update_banner_dismiss_btn"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = stringResource(R.string.cd_close_dialog),
                      tint = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }

          Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Crossfade(
              targetState = currentTab,
              animationSpec = tween(durationMillis = 180),
              label = "tab_crossfade",
            ) { tab ->
              when (tab) {
                AppTab.STUDIO -> StudioScreen(
                  preset = activePreset,
                  hasUnsavedChanges = hasUnsavedChanges,
                  isServiceEnabled = isServiceEnabled,
                  serviceStatus = serviceStatus,
                  waveformSamples = waveformSamples,
                  onUpdatePreset = viewModel::updateActivePreset,
                  onSavePreset = viewModel::saveActivePresetChanges,
                  onOpenDisclosure = viewModel::openDisclosureDialog,
                  onToggleOverlay = { ServiceBridge.toggleOverlay() },
                  onStopService = { ServiceBridge.stopRunning() },
                  onOpenSandbox = { viewModel.selectTab(AppTab.SANDBOX) },
                  onOpenPresets = { viewModel.selectTab(AppTab.PRESETS) },
                  onAddTarget = viewModel::addTargetPoint,
                  onRemoveTarget = viewModel::removeTargetPoint,
                )

                AppTab.SANDBOX -> SandboxScreen(
                  preset = activePreset,
                  sandboxState = sandboxState,
                  onStartStop = viewModel::startOrStopSandbox,
                  onReset = viewModel::resetSandbox,
                  onToggleHeatmap = viewModel::toggleHeatmap,
                  onToggleDriftVectors = viewModel::toggleDriftVectors,
                  onMoveTarget = viewModel::moveTargetPoint,
                )

                AppTab.PRESETS -> PresetsScreen(
                  presets = presets,
                  activePresetId = activePreset.id,
                  selectedCategory = filterCategory,
                  waveformProvider = viewModel::previewWaveform,
                  onCategorySelected = viewModel::setCategoryFilter,
                  onSelectPreset = { preset -> viewModel.selectPreset(preset, switchToStudio = true) },
                  onToggleFavorite = viewModel::toggleFavorite,
                  onCreatePreset = viewModel::openNewPresetDialog,
                  onEditPreset = viewModel::openEditPresetDialog,
                  onDuplicatePreset = viewModel::duplicatePreset,
                  onDeletePreset = viewModel::deletePreset,
                )

                AppTab.ACTIVITY -> ActivityScreen(
                  sessions = sessions,
                  updatePreferences = updatePreferences,
                  updateState = updateState,
                  onSaveUpdateSettings = viewModel::saveUpdateSettings,
                  onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
                  onOpenDownload = viewModel::openUpdateDownload,
                  onClearHistory = viewModel::clearSessionHistory,
                  onOpenInfo = viewModel::openInfoSheet,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showDisclosure) {
    AccessibilityDisclosureDialog(
      onDismiss = viewModel::closeDisclosureDialog,
      onOpenSettings = {
        viewModel.closeDisclosureDialog()
        ServiceBridge.openAccessibilitySettings(context)
      },
    )
  }

  if (showInfo) {
    TransparencyInfoDialog(onDismiss = viewModel::closeInfoSheet)
  }

  editingPreset?.let { draft ->
    PresetEditorDialog(
      initialPreset = draft,
      onDismiss = viewModel::closePresetDialog,
      onSave = viewModel::savePresetFromDialog,
    )
  }
}

@Composable
private fun TapCadenceMark(modifier: Modifier = Modifier) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  Canvas(modifier = modifier.size(26.dp)) {
    val r = size.minDimension / 2f
    drawCircle(
      color = primary.copy(alpha = 0.28f),
      radius = r * 0.96f,
      style = Stroke(width = 2.dp.toPx()),
    )
    drawCircle(
      color = primary.copy(alpha = 0.72f),
      radius = r * 0.62f,
      style = Stroke(width = 1.8.dp.toPx()),
    )
    drawCircle(
      color = secondary,
      radius = r * 0.26f,
    )
  }
}
