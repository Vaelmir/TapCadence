package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.example.TapCadenceApp
import com.example.data.model.StopConditionMode
import com.example.data.model.TapPreset
import com.example.data.model.TapSession
import com.example.data.model.TapTarget
import com.example.engine.NaturalTapEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Transparent Android AccessibilityService that dispatches user-configured tap gestures
 * with natural timing variance and micro-drift using official dispatchGesture APIs.
 * Does NOT read screen content (canRetrieveWindowContent = false).
 */
class TapCadenceAccessibilityService : AccessibilityService() {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val engine = NaturalTapEngine()

  private var windowManager: WindowManager? = null
  private var toolbarView: View? = null
  private var toolbarParams: WindowManager.LayoutParams? = null
  private var statusLabel: TextView? = null
  private var playButton: ImageButton? = null
  private var targetsButton: ImageButton? = null

  private val markerViews = mutableListOf<Pair<View, WindowManager.LayoutParams>>()
  private var automationJob: Job? = null
  private var isRunning = false
  private var showTargets = true

  private var sessionStartMs = 0L
  private var sessionTapCount = 0
  private var sessionRestCount = 0
  private val sessionIntervals = mutableListOf<Int>()

  override fun onServiceConnected() {
    super.onServiceConnected()
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    ServiceBridge.activeService = this
    ServiceBridge.updateStatus { it.copy(isConnected = true) }
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    // Intentionally unused: this service never reads window content or events.
  }

  override fun onInterrupt() {
    // Do not abort active tap sessions on transient system focus/feedback interrupts.
    // Automation stops only on explicit user Stop, configured limit, or service destroy.
  }

  override fun onDestroy() {
    stopAutomation()
    hideOverlayControls()
    if (ServiceBridge.activeService === this) {
      ServiceBridge.activeService = null
    }
    ServiceBridge.updateStatus {
      LiveServiceStatus(isConnected = false, isOverlayVisible = false, isRunning = false)
    }
    scope.cancel()
    super.onDestroy()
  }

  fun onPresetUpdated(preset: TapPreset) {
    if (toolbarView != null && !isRunning) {
      rebuildTargetMarkers(preset.targets)
    }
  }

  fun showOverlayControls() {
    if (toolbarView != null) return
    val wm = windowManager ?: return
    val density = resources.displayMetrics.density

    val container = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      setPadding((10 * density).toInt(), (8 * density).toInt(), (10 * density).toInt(), (8 * density).toInt())
      background = GradientDrawable().apply {
        setColor(Color.parseColor("#EE161B22"))
        cornerRadius = 28 * density
        setStroke((1.5f * density).toInt(), Color.parseColor("#2A3240"))
      }
      elevation = 10 * density
    }

    val dragHandle = TextView(this).apply {
      text = "⋮⋮"
      setTextColor(Color.parseColor("#8B949E"))
      textSize = 15f
      setPadding((6 * density).toInt(), (4 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
      contentDescription = getString(com.example.R.string.cd_overlay_drag)
    }

    val playBtn = createOverlayButton(
      iconRes = android.R.drawable.ic_media_play,
      tintHex = "#0E1116",
      bgHex = "#2DD4BF",
      density = density,
      contentDesc = getString(com.example.R.string.cd_overlay_play),
    ).apply {
      setOnClickListener {
        if (isRunning) stopAutomation() else startAutomation()
      }
    }
    playButton = playBtn

    val targetsBtn = createOverlayButton(
      iconRes = android.R.drawable.ic_menu_mylocation,
      tintHex = "#E6EDF3",
      bgHex = "#1F2630",
      density = density,
      contentDesc = getString(com.example.R.string.cd_overlay_targets),
    ).apply {
      setOnClickListener {
        showTargets = !showTargets
        ServiceBridge.updateStatus { it.copy(showTargets = showTargets) }
        if (showTargets && !isRunning) {
          val targets = ServiceBridge.activePreset.value?.targets.orEmpty()
          rebuildTargetMarkers(targets)
        } else {
          clearTargetMarkers()
        }
      }
    }
    targetsButton = targetsBtn

    val countText = TextView(this).apply {
      text = "0"
      setTextColor(Color.parseColor("#E6EDF3"))
      textSize = 13f
      typeface = Typeface.MONOSPACE
      setPadding((8 * density).toInt(), 0, (8 * density).toInt(), 0)
    }
    statusLabel = countText

    val closeBtn = createOverlayButton(
      iconRes = android.R.drawable.ic_menu_close_clear_cancel,
      tintHex = "#FB7185",
      bgHex = "#1F2630",
      density = density,
      contentDesc = getString(com.example.R.string.cd_overlay_close),
    ).apply {
      setOnClickListener {
        stopAutomation()
        hideOverlayControls()
      }
    }

    container.addView(dragHandle)
    container.addView(playBtn)
    container.addView(spacerView(density, 6))
    container.addView(targetsBtn)
    container.addView(countText)
    container.addView(closeBtn)

    val params = WindowManager.LayoutParams(
      WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = Gravity.TOP or Gravity.START
      x = (24 * density).toInt()
      y = (160 * density).toInt()
    }

    attachDragBehavior(dragHandle, container, params, wm)

    try {
      wm.addView(container, params)
      toolbarView = container
      toolbarParams = params
      ServiceBridge.updateStatus { it.copy(isOverlayVisible = true) }
      if (showTargets) {
        val preset = ServiceBridge.activePreset.value
        if (preset != null) rebuildTargetMarkers(preset.targets)
      }
    } catch (_: Exception) {
      toolbarView = null
      toolbarParams = null
    }
  }

  fun hideOverlayControls() {
    clearTargetMarkers()
    val wm = windowManager
    val view = toolbarView
    if (wm != null && view != null) {
      try {
        wm.removeView(view)
      } catch (_: Exception) {
      }
    }
    toolbarView = null
    toolbarParams = null
    statusLabel = null
    playButton = null
    targetsButton = null
    ServiceBridge.updateStatus {
      it.copy(isOverlayVisible = false, isRunning = false)
    }
  }

  private fun startAutomation() {
    val preset = ServiceBridge.activePreset.value ?: return
    if (isRunning) return
    isRunning = true
    engine.resetSession()
    sessionStartMs = SystemClock.elapsedRealtime()
    sessionTapCount = 0
    sessionRestCount = 0
    sessionIntervals.clear()

    // Remove interactive markers during active gesture dispatch so touches pass cleanly through.
    clearTargetMarkers()
    updateToolbarVisuals()
    ServiceBridge.updateStatus {
      it.copy(isRunning = true, liveTapCount = 0, lastIntervalMs = 0, stopReason = "")
    }

    val (screenW, screenH) = getScreenSizePx()
    val density = resources.displayMetrics.density

    automationJob = scope.launch {
      delay(250L) // Brief beat after pressing Start.
      var idx = 0
      var lastUiUpdateMs = 0L
      var stopReason = "Stopped by user"

      while (isActive && isRunning) {
        val active = ServiceBridge.activePreset.value ?: preset
        val elapsedMs = SystemClock.elapsedRealtime() - sessionStartMs
        if (active.stopMode == StopConditionMode.TAP_COUNT && sessionTapCount >= active.stopTapCount) {
          stopReason = "Reached ${active.stopTapCount}-tap limit"
          break
        }
        if (active.stopMode == StopConditionMode.DURATION_SECONDS && elapsedMs >= active.stopDurationSeconds * 1000L) {
          stopReason = "Reached ${active.stopDurationSeconds}s time limit"
          break
        }

        val tap = engine.nextTap(active, idx, screenW.toFloat(), screenH.toFloat(), density)
        val (safeStartX, safeStartY, safeEndX, safeEndY) = nudgeOutsideToolbar(
          tap.startX,
          tap.startY,
          tap.endX,
          tap.endY,
          screenH.toFloat(),
          density,
        )

        val dispatched = dispatchGestureAndAwait(
          startX = safeStartX,
          startY = safeStartY,
          controlX = if (safeStartX == tap.startX && safeStartY == tap.startY) tap.controlX else safeStartX,
          controlY = if (safeStartX == tap.startX && safeStartY == tap.startY) tap.controlY else safeStartY,
          endX = safeEndX,
          endY = safeEndY,
          holdDurationMs = tap.holdDurationMs,
        )

        if (!isRunning || !isActive) break

        if (!dispatched) {
          // System gesture dispatcher was briefly busy; back off gently and continue loop.
          delay(25L)
          continue
        }

        sessionTapCount += 1
        sessionIntervals.add(tap.delayBeforeNextMs.toInt())
        if (sessionIntervals.size > 120) sessionIntervals.removeAt(0)
        if (tap.isRestPauseAfter) sessionRestCount += 1

        val nowMs = SystemClock.elapsedRealtime()
        if (tap.delayBeforeNextMs >= 45L || nowMs - lastUiUpdateMs >= 100L) {
          lastUiUpdateMs = nowMs
          statusLabel?.text = sessionTapCount.toString()
          ServiceBridge.updateStatus {
            it.copy(
              liveTapCount = sessionTapCount,
              lastIntervalMs = tap.delayBeforeNextMs.toInt(),
              lastDriftLabel = "${tap.offsetDpX.roundToInt()},${tap.offsetDpY.roundToInt()}dp",
            )
          }
        }

        idx += 1
        // Gesture hold already completed inside dispatchGestureAndAwait, so sleep only the inter-tap interval.
        delay(tap.delayBeforeNextMs.coerceAtLeast(10L))
      }

      if (isRunning) {
        finishAutomation(ServiceBridge.activePreset.value ?: preset, stopReason)
      }
    }
  }

  fun stopAutomation(reason: String = "Stopped by user") {
    val preset = ServiceBridge.activePreset.value
    if (!isRunning && automationJob == null) return
    automationJob?.cancel()
    automationJob = null
    if (isRunning && preset != null) {
      finishAutomation(preset, reason)
    } else {
      isRunning = false
      updateToolbarVisuals()
      ServiceBridge.updateStatus { it.copy(isRunning = false, stopReason = reason) }
    }
  }

  private fun finishAutomation(preset: TapPreset, reason: String) {
    isRunning = false
    automationJob = null
    val durationMs = (SystemClock.elapsedRealtime() - sessionStartMs).coerceAtLeast(1L)
    if (sessionTapCount > 0) {
      val avg = if (sessionIntervals.isNotEmpty()) sessionIntervals.average().roundToInt() else preset.baseIntervalMs
      val minObs = sessionIntervals.minOrNull() ?: preset.baseIntervalMs
      val maxObs = sessionIntervals.maxOrNull() ?: preset.baseIntervalMs
      val session = TapSession(
        presetId = preset.id,
        presetName = preset.name,
        source = "Overlay Service",
        tapCount = sessionTapCount,
        durationMs = durationMs,
        averageIntervalMs = avg,
        minObservedMs = minObs,
        maxObservedMs = maxObs,
        restPausesCount = sessionRestCount,
        distribution = preset.distribution,
        intervalSamplesMs = sessionIntervals.takeLast(48),
      )
      scope.launch(Dispatchers.IO) {
        try {
          TapCadenceApp.instance.repository.logSession(session)
        } catch (_: Exception) {
        }
      }
    }
    updateToolbarVisuals()
    ServiceBridge.updateStatus { it.copy(isRunning = false, stopReason = reason) }
    if (showTargets && toolbarView != null) {
      rebuildTargetMarkers(preset.targets)
    }
  }

  private suspend fun dispatchGestureAndAwait(
    startX: Float,
    startY: Float,
    controlX: Float,
    controlY: Float,
    endX: Float,
    endY: Float,
    holdDurationMs: Long,
  ): Boolean {
    val safeHold = holdDurationMs.coerceIn(10L, 600L)
    val path = Path().apply {
      moveTo(startX, startY)
      if (endX != startX || endY != startY) {
        quadTo(controlX, controlY, endX, endY)
      }
    }
    val stroke = GestureDescription.StrokeDescription(path, 0L, safeHold)
    val gesture = GestureDescription.Builder().addStroke(stroke).build()

    // Bound wait so a missed OEM callback can never deadlock the loop.
    val result = withTimeoutOrNull(safeHold + 140L) {
      suspendCancellableCoroutine<Boolean> { cont ->
        val accepted = try {
          dispatchGesture(
            gesture,
            object : GestureResultCallback() {
              override fun onCompleted(gestureDescription: GestureDescription?) {
                if (cont.isActive) cont.resume(true)
              }

              override fun onCancelled(gestureDescription: GestureDescription?) {
                // Treat cancellation gracefully so the next tap continues without stalling.
                if (cont.isActive) cont.resume(true)
              }
            },
            null,
          )
        } catch (_: Exception) {
          false
        }
        if (!accepted && cont.isActive) {
          cont.resume(false)
        }
      }
    }
    return result ?: true
  }

  private fun nudgeOutsideToolbar(
    startX: Float,
    startY: Float,
    endX: Float,
    endY: Float,
    screenH: Float,
    density: Float,
  ): FloatArray {
    val bar = toolbarView ?: return floatArrayOf(startX, startY, endX, endY)
    val loc = IntArray(2)
    bar.getLocationOnScreen(loc)
    val pad = (12 * density).toInt()
    val rect = Rect(
      loc[0] - pad,
      loc[1] - pad,
      loc[0] + bar.width + pad,
      loc[1] + bar.height + pad,
    )
    if (!rect.contains(startX.toInt(), startY.toInt())) {
      return floatArrayOf(startX, startY, endX, endY)
    }
    // Shift just below (or above if near bottom edge) the floating bar to avoid self-tapping Pause/Close.
    val candidateBelow = rect.bottom + (14f * density)
    val shiftedY = if (candidateBelow < screenH - 24f * density) {
      candidateBelow
    } else {
      (rect.top - 14f * density).coerceAtLeast(24f * density)
    }
    val dy = shiftedY - startY
    return floatArrayOf(startX, shiftedY, endX, (endY + dy).coerceIn(4f, screenH - 4f))
  }

  private fun updateToolbarVisuals() {
    val density = resources.displayMetrics.density
    playButton?.let { btn ->
      btn.setImageResource(
        if (isRunning) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
      )
      btn.setColorFilter(Color.parseColor("#0E1116"))
      btn.background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor(if (isRunning) "#FB7185" else "#2DD4BF"))
      }
    }
    targetsButton?.alpha = if (isRunning) 0.45f else 1f
    if (!isRunning) {
      statusLabel?.text = if (sessionTapCount > 0) sessionTapCount.toString() else "0"
    }
    toolbarView?.elevation = (if (isRunning) 14 else 10) * density
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun rebuildTargetMarkers(targets: List<TapTarget>) {
    clearTargetMarkers()
    if (!showTargets || isRunning) return
    val wm = windowManager ?: return
    val density = resources.displayMetrics.density
    val (screenW, screenH) = getScreenSizePx()
    val sizePx = (48 * density).toInt()
    val half = sizePx / 2

    targets.forEachIndexed { index, target ->
      val view = TextView(this).apply {
        text = (index + 1).toString()
        gravity = Gravity.CENTER
        setTextColor(Color.parseColor("#0E1116"))
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable().apply {
          shape = GradientDrawable.OVAL
          setColor(Color.parseColor("#CC2DD4BF"))
          setStroke((2.5f * density).toInt(), Color.parseColor("#FFFFFF"))
        }
        elevation = 8 * density
      }

      val params = WindowManager.LayoutParams(
        sizePx,
        sizePx,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = ((target.xFraction * screenW) - half).roundToInt().coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
        y = ((target.yFraction * screenH) - half).roundToInt().coerceIn(0, (screenH - sizePx).coerceAtLeast(0))
      }

      var downRawX = 0f
      var downRawY = 0f
      var startX = 0
      var startY = 0

      view.setOnTouchListener { _, event ->
        when (event.actionMasked) {
          MotionEvent.ACTION_DOWN -> {
            downRawX = event.rawX
            downRawY = event.rawY
            startX = params.x
            startY = params.y
            true
          }
          MotionEvent.ACTION_MOVE -> {
            params.x = (startX + (event.rawX - downRawX)).roundToInt()
              .coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
            params.y = (startY + (event.rawY - downRawY)).roundToInt()
              .coerceIn(0, (screenH - sizePx).coerceAtLeast(0))
            try {
              wm.updateViewLayout(view, params)
            } catch (_: Exception) {
            }
            true
          }
          MotionEvent.ACTION_UP -> {
            val active = ServiceBridge.activePreset.value ?: return@setOnTouchListener true
            val newFracX = ((params.x + half).toFloat() / screenW.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
            val newFracY = ((params.y + half).toFloat() / screenH.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
            val updated = active.targets.mapIndexed { i, item ->
              if (i == index) item.copy(xFraction = newFracX, yFraction = newFracY) else item
            }
            ServiceBridge.setActivePreset(active.copy(targets = updated))
            ServiceBridge.onTargetsMovedFromOverlay?.invoke(updated)
            true
          }
          else -> false
        }
      }

      try {
        wm.addView(view, params)
        markerViews.add(view to params)
      } catch (_: Exception) {
      }
    }
  }

  private fun clearTargetMarkers() {
    val wm = windowManager ?: return
    markerViews.forEach { (view, _) ->
      try {
        wm.removeView(view)
      } catch (_: Exception) {
      }
    }
    markerViews.clear()
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun attachDragBehavior(
    handle: View,
    root: View,
    params: WindowManager.LayoutParams,
    wm: WindowManager,
  ) {
    var downRawX = 0f
    var downRawY = 0f
    var startX = 0
    var startY = 0

    handle.setOnTouchListener { _, event ->
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          downRawX = event.rawX
          downRawY = event.rawY
          startX = params.x
          startY = params.y
          true
        }
        MotionEvent.ACTION_MOVE -> {
          params.x = (startX + (event.rawX - downRawX)).roundToInt()
          params.y = (startY + (event.rawY - downRawY)).roundToInt()
          try {
            wm.updateViewLayout(root, params)
          } catch (_: Exception) {
          }
          true
        }
        else -> false
      }
    }
  }

  private fun createOverlayButton(
    iconRes: Int,
    tintHex: String,
    bgHex: String,
    density: Float,
    contentDesc: String,
  ): ImageButton {
    val size = (44 * density).toInt()
    val pad = (10 * density).toInt()
    return ImageButton(this).apply {
      layoutParams = LinearLayout.LayoutParams(size, size)
      setPadding(pad, pad, pad, pad)
      setImageResource(iconRes)
      setColorFilter(Color.parseColor(tintHex))
      background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor(bgHex))
      }
      contentDescription = contentDesc
    }
  }

  private fun spacerView(density: Float, dp: Int): View = View(this).apply {
    layoutParams = LinearLayout.LayoutParams((dp * density).toInt(), 1)
  }

  private fun getScreenSizePx(): Pair<Int, Int> {
    val wm = windowManager ?: return 1080 to 2400
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val bounds = wm.currentWindowMetrics.bounds
      bounds.width() to bounds.height()
    } else {
      val dm = DisplayMetrics()
      val displayManager = getSystemService(DisplayManager::class.java)
      val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
      @Suppress("DEPRECATION")
      display?.getRealMetrics(dm)
      (dm.widthPixels.takeIf { it > 0 } ?: 1080) to (dm.heightPixels.takeIf { it > 0 } ?: 2400)
    }
  }
}
