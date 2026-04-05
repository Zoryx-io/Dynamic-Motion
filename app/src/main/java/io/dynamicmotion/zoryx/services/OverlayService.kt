package io.dynamicmotion.zoryx.services

import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.dynamicmotion.zoryx.core.Constants
import io.dynamicmotion.zoryx.core.notification.NotificationData
import io.dynamicmotion.zoryx.core.notification.NotificationEventBus
import io.dynamicmotion.zoryx.core.notification.NotificationQueue
import io.dynamicmotion.zoryx.core.preferences.IslandPreferences
import io.dynamicmotion.zoryx.core.preferences.IslandPreferencesImpl
import io.dynamicmotion.zoryx.ui.notifications.NotificationIsland
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

class OverlayService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {

    private val TAG = "OverlayService"

    private var windowManager: WindowManager? = null
    private var composeView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isShowing = false
    private var lifecycleOwner: ServiceLifecycleOwner? = null
    private lateinit var preferences: IslandPreferences
    private val handler = Handler(Looper.getMainLooper())

    private val serviceScope = CoroutineScope(Dispatchers.Default)
    private var notificationCollectorJob: Job? = null

    private val currentNotification = mutableStateOf<NotificationData?>(null)
    private val islandWidth = mutableStateOf(Constants.Prefs.Defaults.WIDTH)
    private val islandHeight = mutableStateOf(Constants.Prefs.Defaults.HEIGHT)
    private val islandX = mutableStateOf(Constants.Prefs.Defaults.X)
    private val islandY = mutableStateOf(Constants.Prefs.Defaults.Y)

    private var dismissRunnable: Runnable? = null
    private var isShowingNotification = false

    // Debounce: skip summary notifications after showing one with image
    private var lastNotificationWithImage: NotificationData? = null
    private var lastNotificationTime: Long = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "========== OverlayService CONNECTED! ==========")

        if (isShowing) return

        preferences = IslandPreferencesImpl(this)
        loadPrefs()
        preferences.registerChangeListener(this)

        startNotificationCollector()

        try {
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

            lifecycleOwner = ServiceLifecycleOwner()
            lifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

            layoutParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                x = islandX.value
                y = islandY.value

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            composeView = ComposeView(this).apply {
                setViewTreeLifecycleOwner(lifecycleOwner)
                setViewTreeSavedStateRegistryOwner(lifecycleOwner)
                setContent { IslandContent() }
            }

            windowManager?.addView(composeView, layoutParams)
            isShowing = true
            Log.d(TAG, "✅ Overlay created!")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error: ${e.message}")
        }
    }

    private fun loadPrefs() {
        islandWidth.value = preferences.islandWidth
        islandHeight.value = preferences.islandHeight
        islandX.value = preferences.islandX
        islandY.value = preferences.islandY
    }

    private fun startNotificationCollector() {
        notificationCollectorJob = NotificationEventBus.notificationFlow
            .onEach { notification ->
                // Debounce: Skip summary notifications (no image) if we just showed one with image
                val now = System.currentTimeMillis()
                if (!notification.hasSenderIcon()) {
                    if (lastNotificationWithImage != null &&
                        now - lastNotificationTime < Constants.Timing.DEBOUNCE_THRESHOLD_MS) {
                        return@onEach
                    }
                }

                // Track last notification with image
                if (notification.hasSenderIcon()) {
                    lastNotificationWithImage = notification
                    lastNotificationTime = now
                }

                // Enqueue and show immediately if not busy
                val enqueued = NotificationQueue.enqueue(notification)
                if (enqueued && !isShowingNotification) {
                    showNextNotification()
                }
            }
            .catch { e ->
                Log.e(TAG, "Error collecting notifications: ${e.message}")
            }
            .launchIn(serviceScope)
    }

    private fun showNextNotification() {
        val notification = NotificationQueue.dequeue() ?: return
        
        isShowingNotification = true
        
        // Show immediately on main thread
        handler.post {
            currentNotification.value = notification

            dismissRunnable?.let { composeView?.removeCallbacks(it) }
            dismissRunnable = Runnable {
                dismissCurrent()
            }
            composeView?.postDelayed(dismissRunnable!!, Constants.Timing.DISMISS_DELAY_MS)
        }
    }

    @Composable
    private fun IslandContent() {
        val width by islandWidth
        val height by islandHeight
        val notification by currentNotification

        if (notification != null) {
            NotificationIsland(
                notification = notification!!,
                modifier = Modifier.pointerInput(Unit) {
                    detectTapGestures { dismissNotification() }
                }
            )
        } else {
            Box(
                modifier = Modifier
                    .size(width = width.dp, height = height.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black)
            )
        }
    }

    private fun dismissCurrent() {
        handler.post {
            currentNotification.value = null
            lastNotificationWithImage = null

            serviceScope.launch {
                NotificationQueue.completeCurrent()
                isShowingNotification = false

                // Check if there are more notifications
                if (NotificationQueue.size() > 0) {
                    showNextNotification()
                }
            }
        }
    }

    private fun dismissNotification() {
        dismissRunnable?.let { composeView?.removeCallbacks(it) }
        dismissCurrent()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        when (key) {
            Constants.Prefs.Keys.ISLAND_WIDTH -> islandWidth.value = preferences.islandWidth
            Constants.Prefs.Keys.ISLAND_HEIGHT -> islandHeight.value = preferences.islandHeight
            Constants.Prefs.Keys.ISLAND_X -> {
                islandX.value = preferences.islandX
                updatePosition()
            }
            Constants.Prefs.Keys.ISLAND_Y -> {
                islandY.value = preferences.islandY
                updatePosition()
            }
        }
    }

    private fun updatePosition() {
        layoutParams?.let { params ->
            params.x = islandX.value
            params.y = islandY.value
            composeView?.let { windowManager?.updateViewLayout(it, params) }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        notificationCollectorJob?.cancel()
        dismissRunnable?.let { composeView?.removeCallbacks(it) }
        NotificationQueue.clearAll()

        preferences.unregisterChangeListener(this)
        lifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)

        super.onDestroy()

        try {
            composeView?.let { windowManager?.removeView(it) }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to remove view", e)
        }
        isShowing = false

        Log.d(TAG, "OverlayService destroyed")
    }
}

class ServiceLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = androidx.savedstate.SavedStateRegistryController.create(this)
    init { savedStateRegistryController.performRestore(null) }
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    fun handleLifecycleEvent(event: Lifecycle.Event) { lifecycleRegistry.handleLifecycleEvent(event) }
}