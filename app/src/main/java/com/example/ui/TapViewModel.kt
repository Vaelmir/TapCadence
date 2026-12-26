package com.example.ui

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.TapRepository
import com.example.data.model.SandboxRipple
import com.example.data.model.TapPreset
import com.example.data.model.TapSession
import com.example.data.model.TapTarget
import com.example.data.model.StopConditionMode
import com.example.engine.NaturalTapEngine
import com.example.service.LiveServiceStatus
import com.example.service.ServiceBridge
import com.example.update.AppUpdateManager
import com.example.update.UpdateCheckState
import com.example.update.UpdatePreferences
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class AppTab {
  STUDIO,
  SANDBOX,
  PRESETS,
  ACTIVITY,
}

data class SandboxUiState(
  val isRunning: Boolean = false,
  val tapCount: Int = 0,
  val restCount: Int = 0,
  val lastIntervalMs: Int = 0,
  val lastHoldMs: Int = 0,
  val lastOffsetLabel: String = "0.0, 0.0 dp",
  val elapsedMs: Long = 0L,
  val recentIntervalsMs: List<Int> = emptyList(),
  val ripples: List<SandboxRipple> = emptyList(),
  val heatmapPoints: List<Pair<Float, Float>> = emptyList(),
  val showHeatmap: Boolean = true,
  val showDriftVectors: Boolean = true,
) {
  val averageIntervalMs: Int
    get() = if (recentIntervalsMs.isNotEmpty()) recentIntervalsMs.average().roundToInt() else 0

  val minObservedMs: Int
    get() = recentIntervalsMs.minOrNull() ?: 0

  val maxObservedMs: Int
    get() = recentIntervalsMs.maxOrNull() ?: 0

  val currentTps: Float
    get() = if (elapsedMs > 200L) (tapCount * 1000f / elapsedMs) else 0f
}

class TapViewModel(
  private val repository: TapRepository,
  private val updateManager: AppUpdateManager,
) : ViewModel() {

  val presets: StateFlow<List<TapPreset>> = repository.presets
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val sessions: StateFlow<List<TapSession>> = repository.sessions
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val serviceStatus: StateFlow<LiveServiceStatus> = ServiceBridge.status

  private val _currentTab = MutableStateFlow(AppTab.STUDIO)
  val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

  private val _activePreset = MutableStateFlow(
    TapPreset(
      name = "Gentle Rhythm",
      category = "Balanced",
      description = "Relaxed bell-curve spacing with soft touch drift.",
    ),
  )
  val activePreset: StateFlow<TapPreset> = _activePreset.asStateFlow()

  private val _hasUnsavedChanges = MutableStateFlow(false)
  val hasUnsavedChanges: StateFlow<Boolean> = _hasUnsavedChanges.asStateFlow()

  private val _isServiceEnabledInSettings = MutableStateFlow(false)
  val isServiceEnabledInSettings: StateFlow<Boolean> = _isServiceEnabledInSettings.asStateFlow()

  private val _showDisclosureDialog = MutableStateFlow(false)
  val showDisclosureDialog: StateFlow<Boolean> = _showDisclosureDialog.asStateFlow()

  private val _showInfoSheet = MutableStateFlow(false)
  val showInfoSheet: StateFlow<Boolean> = _showInfoSheet.asStateFlow()

  private val _editingPresetDialog = MutableStateFlow<TapPreset?>(null)
  val editingPresetDialog: StateFlow<TapPreset?> = _editingPresetDialog.asStateFlow()

  private val _presetFilterCategory = MutableStateFlow("All")
  val presetFilterCategory: StateFlow<String> = _presetFilterCategory.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  private val _sandboxState = MutableStateFlow(SandboxUiState())
  val sandboxState: StateFlow<SandboxUiState> = _sandboxState.asStateFlow()

  private val _updatePreferences = MutableStateFlow(updateManager.loadPreferences())
  val updatePreferences: StateFlow<UpdatePreferences> = _updatePreferences.asStateFlow()

  private val _updateState = MutableStateFlow<UpdateCheckState>(
    if (updateManager.loadPreferences().repoSlug.isBlank()) UpdateCheckState.NotConfigured
    else UpdateCheckState.Idle,
  )
  val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

  private val _updateBannerDismissed = MutableStateFlow(false)
  val updateBannerDismissed: StateFlow<Boolean> = _updateBannerDismissed.asStateFlow()

  private val engine = NaturalTapEngine()
  private var sandboxJob: Job? = null
  private var sandboxStartMs: Long = 0L
  private var rippleCounter: Long = 0L
  private var hasLoadedInitialPreset = false

  init {
    viewModelScope.launch {
      repository.ensureSeeded()
    }
    viewModelScope.launch {
      repository.presets.collect { list ->
        if (list.isNotEmpty() && !hasLoadedInitialPreset) {
          hasLoadedInitialPreset = true
          val initial = list.first()
          _activePreset.value = initial
          ServiceBridge.setActivePreset(initial)
        }
      }
    }
    ServiceBridge.onTargetsMovedFromOverlay = { movedTargets ->
      _activePreset.update { it.copy(targets = movedTargets) }
      _hasUnsavedChanges.value = true
    }
    val prefs = _updatePreferences.value
    if (prefs.autoCheckEnabled && prefs.repoSlug.isNotBlank()) {
      checkForUpdates(silent = true)
    }
  }

  fun saveUpdateSettings(repoSlug: String, autoCheckEnabled: Boolean) {
    val normalized = AppUpdateManager.normalizeRepoSlug(repoSlug)
    updateManager.savePreferences(normalized, autoCheckEnabled)
    _updatePreferences.value = UpdatePreferences(repoSlug = normalized, autoCheckEnabled = autoCheckEnabled)
    _updateBannerDismissed.value = false
    if (normalized.isBlank()) {
      _updateState.value = UpdateCheckState.NotConfigured
      _feedbackMessage.value = "Update source cleared"
    } else {
      _feedbackMessage.value = "Saved update source"
      checkForUpdates(silent = false)
    }
  }

  fun checkForUpdates(silent: Boolean = false) {
    val slug = _updatePreferences.value.repoSlug
    if (slug.isBlank()) {
      _updateState.value = UpdateCheckState.NotConfigured
      if (!silent) _feedbackMessage.value = "Add a GitHub repo (owner/repo) first"
      return
    }
    _updateState.value = UpdateCheckState.Checking
    viewModelScope.launch {
      val result = updateManager.checkForUpdates(slug)
      _updateState.value = result
      if (result is UpdateCheckState.UpdateAvailable) {
        _updateBannerDismissed.value = false
      } else if (!silent) {
        _feedbackMessage.value = when (result) {
          is UpdateCheckState.UpToDate -> "You are on the latest version (v${result.currentVersion})"
          is UpdateCheckState.Error -> result.message
          else -> null
        }
      }
    }
  }

  fun dismissUpdateBanner() {
    _updateBannerDismissed.value = true
  }

  fun openUpdateDownload(url: String) {
    if (!updateManager.openDownloadLink(url)) {
      _feedbackMessage.value = "Could not open download link"
    }
  }

  override fun onCleared() {
    sandboxJob?.cancel()
    ServiceBridge.onTargetsMovedFromOverlay = null
    super.onCleared()
  }

  fun refreshServiceStatus(context: Context) {
    _isServiceEnabledInSettings.value = ServiceBridge.isServiceEnabledInSettings(context)
  }

  fun selectTab(tab: AppTab) {
    _currentTab.value = tab
  }

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  fun openDisclosureDialog() {
    _showDisclosureDialog.value = true
  }

  fun closeDisclosureDialog() {
    _showDisclosureDialog.value = false
  }

  fun openInfoSheet() {
    _showInfoSheet.value = true
  }

  fun closeInfoSheet() {
    _showInfoSheet.value = false
  }

  fun setCategoryFilter(category: String) {
    _presetFilterCategory.value = category
  }

  fun openNewPresetDialog() {
    _editingPresetDialog.value = _activePreset.value.copy(
      id = 0L,
      name = "",
      category = "Custom",
      description = "",
      isFavorite = false,
    )
  }

  fun openEditPresetDialog(preset: TapPreset) {
    _editingPresetDialog.value = preset
  }

  fun closePresetDialog() {
    _editingPresetDialog.value = null
  }

  fun selectPreset(preset: TapPreset, switchToStudio: Boolean = false) {
    _activePreset.value = preset
    _hasUnsavedChanges.value = false
    ServiceBridge.setActivePreset(preset)
    if (switchToStudio) {
      _currentTab.value = AppTab.STUDIO
    }
    _feedbackMessage.value = "Loaded \"${preset.name}\""
  }

  fun updateActivePreset(transform: (TapPreset) -> TapPreset) {
    val updated = transform(_activePreset.value)
    _activePreset.value = updated
    _hasUnsavedChanges.value = true
    ServiceBridge.setActivePreset(updated)
  }

  fun saveActivePresetChanges() {
    val current = _activePreset.value
    viewModelScope.launch {
      val savedId = repository.savePreset(current)
      val synced = current.copy(id = savedId)
      _activePreset.value = synced
      _hasUnsavedChanges.value = false
      ServiceBridge.setActivePreset(synced)
      _feedbackMessage.value = "Saved \"${synced.name}\""
    }
  }

  fun savePresetFromDialog(preset: TapPreset) {
    val cleanedName = preset.name.trim().ifEmpty { "Custom Preset" }
    val cleaned = preset.copy(
      name = cleanedName,
      category = preset.category.trim().ifEmpty { "Custom" },
      description = preset.description.trim(),
    )
    viewModelScope.launch {
      val id = repository.savePreset(cleaned)
      val synced = cleaned.copy(id = id)
      _editingPresetDialog.value = null
      if (_activePreset.value.id == id || _activePreset.value.id == 0L || preset.id == 0L) {
        _activePreset.value = synced
        _hasUnsavedChanges.value = false
        ServiceBridge.setActivePreset(synced)
      }
      _feedbackMessage.value = if (preset.id == 0L) "Created \"$cleanedName\"" else "Updated \"$cleanedName\""
    }
  }

  fun toggleFavorite(preset: TapPreset) {
    viewModelScope.launch {
      val toggled = preset.copy(isFavorite = !preset.isFavorite)
      repository.savePreset(toggled)
      if (_activePreset.value.id == preset.id) {
        _activePreset.value = _activePreset.value.copy(isFavorite = toggled.isFavorite)
      }
    }
  }

  fun duplicatePreset(preset: TapPreset) {
    viewModelScope.launch {
      repository.duplicatePreset(preset)
      _feedbackMessage.value = "Duplicated \"${preset.name}\""
    }
  }

  fun deletePreset(preset: TapPreset) {
    viewModelScope.launch {
      repository.deletePreset(preset.id)
      if (_activePreset.value.id == preset.id) {
        val fallback = presets.value.firstOrNull { it.id != preset.id }
        if (fallback != null) {
          _activePreset.value = fallback
          _hasUnsavedChanges.value = false
          ServiceBridge.setActivePreset(fallback)
        }
      }
      _feedbackMessage.value = "Deleted \"${preset.name}\""
    }
  }

  fun addTargetPoint() {
    val current = _activePreset.value
    if (current.targets.size >= 6) return
    val nextId = (current.targets.maxOfOrNull { it.id } ?: 0) + 1
    val offset = ((current.targets.size) % 3) * 0.14f - 0.14f
    val newPoint = TapTarget(
      id = nextId,
      label = "Point $nextId",
      xFraction = (0.5f + offset).coerceIn(0.15f, 0.85f),
      yFraction = (0.48f + ((current.targets.size % 2) * 0.16f - 0.08f)).coerceIn(0.18f, 0.82f),
    )
    updateActivePreset { it.copy(targets = it.targets + newPoint) }
  }

  fun removeTargetPoint(id: Int) {
    val current = _activePreset.value
    if (current.targets.size <= 1) return
    updateActivePreset { it.copy(targets = it.targets.filterNot { t -> t.id == id }) }
  }

  fun moveTargetPoint(index: Int, xFraction: Float, yFraction: Float) {
    updateActivePreset { preset ->
      val updated = preset.targets.mapIndexed { idx, target ->
        if (idx == index) {
          target.copy(
            xFraction = xFraction.coerceIn(0.08f, 0.92f),
            yFraction = yFraction.coerceIn(0.08f, 0.92f),
          )
        } else {
          target
        }
      }
      preset.copy(targets = updated)
    }
  }

  fun clearSessionHistory() {
    viewModelScope.launch {
      repository.clearSessions()
      _feedbackMessage.value = "Session history cleared"
    }
  }

  fun toggleHeatmap() {
    _sandboxState.update { it.copy(showHeatmap = !it.showHeatmap) }
  }

  fun toggleDriftVectors() {
    _sandboxState.update { it.copy(showDriftVectors = !it.showDriftVectors) }
  }

  fun resetSandbox() {
    stopSandbox(logSession = false)
    _sandboxState.value = SandboxUiState(
      showHeatmap = _sandboxState.value.showHeatmap,
      showDriftVectors = _sandboxState.value.showDriftVectors,
    )
  }

  fun startOrStopSandbox() {
    if (_sandboxState.value.isRunning) {
      stopSandbox(logSession = true)
    } else {
      startSandbox()
    }
  }

  private fun startSandbox() {
    if (_sandboxState.value.isRunning) return
    engine.resetSession()
    sandboxStartMs = SystemClock.elapsedRealtime()
    _sandboxState.update {
      it.copy(
        isRunning = true,
        tapCount = 0,
        restCount = 0,
        lastIntervalMs = 0,
        lastHoldMs = 0,
        elapsedMs = 0L,
        recentIntervalsMs = emptyList(),
        ripples = emptyList(),
        heatmapPoints = emptyList(),
      )
    }

    sandboxJob = viewModelScope.launch {
      var index = 0
      val virtualW = 1000f
      val virtualH = 1000f
      val virtualDensity = 2.75f

      var totalTaps = 0
      var totalRests = 0
      val localIntervals = ArrayDeque<Int>(52)
      val localRipples = ArrayDeque<SandboxRipple>(20)
      val localHeat = ArrayDeque<Pair<Float, Float>>(128)
      var lastEmitMs = 0L

      while (isActive) {
        val preset = _activePreset.value
        val elapsed = SystemClock.elapsedRealtime() - sandboxStartMs
        if (preset.stopMode == StopConditionMode.TAP_COUNT && totalTaps >= preset.stopTapCount) {
          break
        }
        if (preset.stopMode == StopConditionMode.DURATION_SECONDS && elapsed >= preset.stopDurationSeconds * 1000L) {
          break
        }

        val tap = engine.nextTap(preset, index, virtualW, virtualH, virtualDensity)
        val ripple = SandboxRipple(
          id = ++rippleCounter,
          xFraction = (tap.startX / virtualW).coerceIn(0.03f, 0.97f),
          yFraction = (tap.startY / virtualH).coerceIn(0.03f, 0.97f),
          endXFraction = (tap.endX / virtualW).coerceIn(0.03f, 0.97f),
          endYFraction = (tap.endY / virtualH).coerceIn(0.03f, 0.97f),
          holdDurationMs = tap.holdDurationMs,
          targetIndex = index % preset.targets.size.coerceAtLeast(1),
          isRestMarker = tap.isRestPauseAfter,
          createdAtNanos = System.nanoTime(),
        )

        totalTaps += 1
        if (tap.isRestPauseAfter) totalRests += 1

        if (localIntervals.size >= 48) localIntervals.removeFirst()
        localIntervals.addLast(tap.delayBeforeNextMs.toInt())

        if (localRipples.size >= 16) localRipples.removeFirst()
        localRipples.addLast(ripple)

        if (localHeat.size >= 120) localHeat.removeFirst()
        localHeat.addLast(ripple.xFraction to ripple.yFraction)

        val nowMs = SystemClock.elapsedRealtime()
        val isSlowPace = tap.delayBeforeNextMs >= 45L
        if (isSlowPace || nowMs - lastEmitMs >= 33L) {
          lastEmitMs = nowMs
          val intervalsSnap = localIntervals.toList()
          val ripplesSnap = localRipples.toList()
          val heatSnap = localHeat.toList()
          val offsetLabel = String.format("%.1f, %.1f dp", tap.offsetDpX, tap.offsetDpY)
          _sandboxState.update { state ->
            state.copy(
              tapCount = totalTaps,
              restCount = totalRests,
              lastIntervalMs = tap.delayBeforeNextMs.toInt(),
              lastHoldMs = tap.holdDurationMs.toInt(),
              lastOffsetLabel = offsetLabel,
              elapsedMs = nowMs - sandboxStartMs,
              recentIntervalsMs = intervalsSnap,
              ripples = ripplesSnap,
              heatmapPoints = heatSnap,
            )
          }
        }

        index += 1
        delay(tap.holdDurationMs + tap.delayBeforeNextMs)
      }
      _sandboxState.update { state ->
        state.copy(
          tapCount = totalTaps,
          restCount = totalRests,
          elapsedMs = SystemClock.elapsedRealtime() - sandboxStartMs,
          recentIntervalsMs = localIntervals.toList(),
          ripples = localRipples.toList(),
          heatmapPoints = localHeat.toList(),
        )
      }
      stopSandbox(logSession = true)
    }
  }

  private fun stopSandbox(logSession: Boolean) {
    val wasRunning = _sandboxState.value.isRunning
    sandboxJob?.cancel()
    sandboxJob = null
    val state = _sandboxState.value
    val preset = _activePreset.value
    _sandboxState.update { it.copy(isRunning = false) }

    if (logSession && wasRunning && state.tapCount >= 2) {
      val durationMs = (SystemClock.elapsedRealtime() - sandboxStartMs).coerceAtLeast(1L)
      val session = TapSession(
        presetId = preset.id,
        presetName = preset.name,
        source = "Sandbox Canvas",
        tapCount = state.tapCount,
        durationMs = durationMs,
        averageIntervalMs = state.averageIntervalMs.takeIf { it > 0 } ?: preset.baseIntervalMs,
        minObservedMs = state.minObservedMs.takeIf { it > 0 } ?: preset.baseIntervalMs,
        maxObservedMs = state.maxObservedMs.takeIf { it > 0 } ?: preset.baseIntervalMs,
        restPausesCount = state.restCount,
        distribution = preset.distribution,
        intervalSamplesMs = state.recentIntervalsMs,
      )
      viewModelScope.launch {
        repository.logSession(session)
      }
    }
  }

  fun previewWaveform(preset: TapPreset): List<Int> = engine.previewWaveformIntervals(preset, 20)

  class Factory(
    private val repository: TapRepository,
    private val updateManager: AppUpdateManager,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return TapViewModel(repository, updateManager) as T
    }
  }
}
