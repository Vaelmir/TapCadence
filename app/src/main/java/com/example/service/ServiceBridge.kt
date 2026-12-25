package com.example.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.TextUtils
import com.example.data.model.TapPreset
import com.example.data.model.TapTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LiveServiceStatus(
  val isConnected: Boolean = false,
  val isOverlayVisible: Boolean = false,
  val isRunning: Boolean = false,
  val showTargets: Boolean = true,
  val liveTapCount: Int = 0,
  val lastIntervalMs: Int = 0,
  val lastDriftLabel: String = "",
  val stopReason: String = "",
)

object ServiceBridge {
  private val _status = MutableStateFlow(LiveServiceStatus())
  val status: StateFlow<LiveServiceStatus> = _status.asStateFlow()

  private val _activePreset = MutableStateFlow<TapPreset?>(null)
  val activePreset: StateFlow<TapPreset?> = _activePreset.asStateFlow()

  var onTargetsMovedFromOverlay: ((List<TapTarget>) -> Unit)? = null

  @Volatile
  internal var activeService: TapCadenceAccessibilityService? = null

  fun setActivePreset(preset: TapPreset) {
    _activePreset.value = preset
    activeService?.onPresetUpdated(preset)
  }

  fun updateStatus(transform: (LiveServiceStatus) -> LiveServiceStatus) {
    _status.value = transform(_status.value)
  }

  fun showOverlay() {
    activeService?.showOverlayControls()
  }

  fun hideOverlay() {
    activeService?.hideOverlayControls()
  }

  fun toggleOverlay() {
    if (_status.value.isOverlayVisible) {
      hideOverlay()
    } else {
      showOverlay()
    }
  }

  fun stopRunning() {
    activeService?.stopAutomation()
  }

  fun isServiceEnabledInSettings(context: Context): Boolean {
    val expected = ComponentName(context, TapCadenceAccessibilityService::class.java)
    val enabled = Settings.Secure.getString(
      context.contentResolver,
      Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    val splitter = TextUtils.SimpleStringSplitter(':')
    splitter.setString(enabled)
    while (splitter.hasNext()) {
      val name = ComponentName.unflattenFromString(splitter.next())
      if (name == expected) return true
    }
    return false
  }

  fun openAccessibilitySettings(context: Context) {
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  }
}
