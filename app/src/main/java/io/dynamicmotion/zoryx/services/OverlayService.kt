package io.dynamicmotion.zoryx.services

import android.accessibilityservice.AccessibilityService
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.animation.OvershootInterpolator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.dynamicmotion.zoryx.core.Constants
import io.dynamicmotion.zoryx.core.preferences.IslandPreferences
import io.dynamicmotion.zoryx.core.preferences.IslandPreferencesImpl
import io.dynamicmotion.zoryx.plugins.BasePlugin
import io.dynamicmotion.zoryx.plugins.PluginCallback
import io.dynamicmotion.zoryx.plugins.PluginManager
import io.dynamicmotion.zoryx.plugins.notification.NotificationPlugin

/**
 * خدمة الـ Overlay الرئيسية
 * 
 * مسؤوليات:
 * - إنشاء وإدارة نافذة الـ Overlay
 * - تنسيق الـ Plugins عبر PluginManager
 * - عرض محتوى الـ Plugin الحالي
 * - التعامل مع اللمس والتفاعلات
 * - الرسوم المتحركة للـ expand/collapse
 */
class OverlayService : AccessibilityService(), 
    SharedPreferences.OnSharedPreferenceChangeListener,
    PluginCallback {

    private val TAG = "OverlayService"

    // ═══════════════════════════════════════════════════════════
    // Plugin System
    // ═══════════════════════════════════════════════════════════
    
    lateinit var pluginManager: PluginManager
        private set
    
    private val currentPluginContent = mutableStateOf<(@Composable () -> Unit)?>(null)
    private val currentPlugin = mutableStateOf<BasePlugin?>(null)
    private val registeredPlugins = mutableListOf<BasePlugin>()
    
    // ═══════════════════════════════════════════════════════════
    // Overlay Window
    // ═══════════════════════════════════════════════════════════
    
    private var windowManager: WindowManager? = null
    var composeView: ComposeView? = null
        private set
    
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isShowing = false
    private var lifecycleOwner: ServiceLifecycleOwner? = null
    private lateinit var preferences: IslandPreferences
    private val handler = Handler(Looper.getMainLooper())
    
    // أحجام الجزيرة
    private val islandWidth = mutableStateOf(Constants.Prefs.Defaults.WIDTH)
    private val islandHeight = mutableStateOf(Constants.Prefs.Defaults.HEIGHT)
    private val islandX = mutableStateOf(Constants.Prefs.Defaults.X)
    private val islandY = mutableStateOf(Constants.Prefs.Defaults.Y)
    
    // ═══════════════════════════════════════════════════════════
    // Animation State
    // ═══════════════════════════════════════════════════════════
    
    private var isExpanded = mutableStateOf(false)
    private var currentAnimator: ValueAnimator? = null
    
    // Touch handling
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var touchStartTime = 0L
    private var isLongPressTriggered = false
    
    // عرض الشاشة للحساب التكيفي
    val screenWidthPx: Int
        get() = resources.displayMetrics.widthPixels
    
    val screenHeightPx: Int
        get() = resources.displayMetrics.heightPixels
    
    val screenWidthDp: Int
        get() = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()

    // ═══════════════════════════════════════════════════════════
    // Service Lifecycle
    // ═══════════════════════════════════════════════════════════
    
    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "========== OverlayService CONNECTED! ==========")

        if (isShowing) return

        preferences = IslandPreferencesImpl(this)
        loadPrefs()
        preferences.registerChangeListener(this)

        initPluginSystem()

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
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                        WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,  // لاكتشاف اللمس خارج الجزيرة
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
                
                // معالجة اللمس خارج الجزيرة
                setOnTouchListener { _, event ->
                    if (event.action == MotionEvent.ACTION_OUTSIDE) {
                        Log.d(TAG, "Touch outside island - collapsing")
                        // إذا كانت الجزيرة موسعة، قم بطيها
                        if (isExpanded.value) {
                            pluginManager.collapseCurrentPlugin()
                        }
                        true
                    } else {
                        false
                    }
                }
            }

            windowManager?.addView(composeView, layoutParams)
            isShowing = true
            Log.d(TAG, "✅ Overlay created with Plugin System!")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error: ${e.message}")
        }
    }
    
    // ═══════════════════════════════════════════════════════════
    // Plugin System Initialization
    // ═══════════════════════════════════════════════════════════
    
    private fun initPluginSystem() {
        Log.d(TAG, "Initializing Plugin System...")
        
        pluginManager = PluginManager()
        pluginManager.setCallback(this)
        
        val notificationPlugin = NotificationPlugin()
        registerPlugin(notificationPlugin)
        
        Log.d(TAG, "✅ Plugin System initialized with ${registeredPlugins.size} plugins!")
    }
    
    private fun registerPlugin(plugin: BasePlugin) {
        if (pluginManager.registerPlugin(plugin)) {
            plugin.setOverlayService(this)
            plugin.onCreate(this)
            registeredPlugins.add(plugin)
            Log.d(TAG, "📌 Registered plugin: ${plugin.name}")
        } else {
            Log.w(TAG, "⚠️ Failed to register plugin: ${plugin.name}")
        }
    }
    
    // ═══════════════════════════════════════════════════════════
    // PluginCallback Implementation
    // ═══════════════════════════════════════════════════════════
    
    override fun onPluginBound(plugin: BasePlugin) {
        Log.d(TAG, "📌 Plugin bound: ${plugin.name}")
        
        handler.post {
            currentPlugin.value = plugin
            currentPluginContent.value = plugin.onBind()
            
            // تأخير بسيط للسماح للمحتوى بالتحديث قبل بدء الرسوم المتحركة
            composeView?.post {
                // تحريك الجزيرة لحجم compact
                val compactSize = plugin.getCompactSize()
                Log.d(TAG, "Animating to compact size: ${compactSize.first}x${compactSize.second} dp")
                animateIslandSize(compactSize.first, compactSize.second)
            }
            
            plugin.onBindComplete()
        }
    }
    
    override fun onPluginUnbound(plugin: BasePlugin) {
        Log.d(TAG, "📌 Plugin unbound: ${plugin.name}")
        
        handler.post {
            plugin.onUnbind()
            currentPlugin.value = null
            currentPluginContent.value = null
            isExpanded.value = false
            
            // تحريك الجزيرة للعودة لحجم idle
            animateToIdleSize()
        }
    }
    
    override fun onPluginExpanded(plugin: BasePlugin) {
        Log.d(TAG, "📌 Plugin expanded: ${plugin.name}")
        isExpanded.value = true
        
        // حساب العرض الموسع مثل المشروع المرجعي: عرض الشاشة - 15dp
        val density = resources.displayMetrics.density
        val marginPx = (15 * density).toInt()  // 15dp هامش - مطابق للمشروع المرجعي
        val targetWidthPx = screenWidthPx - marginPx
        
        // الحصول على الارتفاع
        val expandedSize = plugin.getExpandedSize(screenWidthDp)
        val targetHeightPx = (expandedSize.second * density).toInt()
        
        Log.d(TAG, "Expanding: screenWidthPx=$screenWidthPx, marginPx=$marginPx, targetWidthPx=$targetWidthPx")
        
        animateIslandSizePx(targetWidthPx, targetHeightPx)
    }
    
    override fun onPluginCollapsed(plugin: BasePlugin) {
        Log.d(TAG, "📌 Plugin collapsed: ${plugin.name}")
        isExpanded.value = false
        
        // تحديث حجم النافذة
        val compactSize = plugin.getCompactSize()
        animateIslandSize(compactSize.first, compactSize.second)
    }
    
    override fun onPluginEnqueued(plugin: BasePlugin, position: Int) {
        Log.d(TAG, "📌 Plugin enqueued: ${plugin.name} at position $position")
    }
    
    override fun onPluginDequeued(plugin: BasePlugin) {
        Log.d(TAG, "📌 Plugin dequeued: ${plugin.name}")
    }
    
    override fun onQueueEmpty() {
        Log.d(TAG, "📌 Plugin queue is empty - showing default island")
        
        handler.post {
            currentPlugin.value = null
            currentPluginContent.value = null
            isExpanded.value = false
            
            // تحريك الجزيرة للعودة لحجم idle
            animateToIdleSize()
        }
    }

    // ═══════════════════════════════════════════════════════════
    // Animation Methods
    // ═══════════════════════════════════════════════════════════
    
    /**
     * تحريك الجزيرة للعودة لحجم idle الافتراضي
     */
    private fun animateToIdleSize() {
        Log.d(TAG, "Animating to idle size: ${islandWidth.value}x${islandHeight.value} dp")
        animateIslandSize(islandWidth.value, islandHeight.value)
    }
    
    /**
     * تحريك حجم الجزيرة (بالبكسل)
     * @param targetWidthPx العرض المستهدف بالبكسل
     * @param targetHeightPx الارتفاع المستهدف بالبكسل
     * @param durationMs مدة الرسوم المتحركة (اختياري، يتم الحساب تلقائياً إذا لم يتم تحديده)
     */
    private fun animateIslandSizePx(targetWidthPx: Int, targetHeightPx: Int, durationMs: Int? = null) {
        currentAnimator?.cancel()
        
        val params = layoutParams ?: return
        
        // استخدام حجم النافذة الحالي أو حجم idle كبداية
        val density = resources.displayMetrics.density
        val idleWidthPx = (islandWidth.value * density).toInt()
        val idleHeightPx = (islandHeight.value * density).toInt()
        
        val startWidth = composeView?.width?.takeIf { it > 0 } ?: idleWidthPx
        val startHeight = composeView?.height?.takeIf { it > 0 } ?: idleHeightPx
        
        Log.d(TAG, "Animating island size: ${startWidth}px -> ${targetWidthPx}px (width), ${startHeight}px -> ${targetHeightPx}px (height)")
        
        val widthAnimator = ValueAnimator.ofInt(startWidth, targetWidthPx)
        val heightAnimator = ValueAnimator.ofInt(startHeight, targetHeightPx)
        
        // تحديد المدة: إما المحددة أو بناءً على الحالة
        val duration = durationMs ?: if (isExpanded.value) {
            Constants.Timing.EXPAND_ANIMATION_DURATION_MS
        } else {
            Constants.Timing.ANIMATION_DURATION_MS
        }
        
        widthAnimator.duration = duration.toLong()
        heightAnimator.duration = duration.toLong()
        
        widthAnimator.interpolator = OvershootInterpolator(1f)
        heightAnimator.interpolator = OvershootInterpolator(1f)
        
        widthAnimator.addUpdateListener { animator ->
            params.width = animator.animatedValue as Int
            composeView?.let { windowManager?.updateViewLayout(it, params) }
        }
        
        heightAnimator.addUpdateListener { animator ->
            params.height = animator.animatedValue as Int
            composeView?.let { windowManager?.updateViewLayout(it, params) }
        }
        
        widthAnimator.start()
        heightAnimator.start()
        
        currentAnimator = widthAnimator
    }
    
    /**
     * تحريك حجم الجزيرة (بالـ Dp)
     * @param targetWidthDp العرض المستهدف بالـ Dp
     * @param targetHeightDp الارتفاع المستهدف بالـ Dp
     * @param durationMs مدة الرسوم المتحركة (اختياري)
     */
    private fun animateIslandSize(targetWidthDp: Int, targetHeightDp: Int, durationMs: Int? = null) {
        val density = resources.displayMetrics.density
        val targetWidthPx = (targetWidthDp * density).toInt()
        val targetHeightPx = (targetHeightDp * density).toInt()
        animateIslandSizePx(targetWidthPx, targetHeightPx, durationMs)
    }

    // ═══════════════════════════════════════════════════════════
    // Compose UI
    // ═══════════════════════════════════════════════════════════
    
    @Composable
    private fun IslandContent() {
        val width by islandWidth
        val height by islandHeight
        val plugin by currentPlugin
        val pluginContent by currentPluginContent
        val expanded by isExpanded

        when {
            plugin != null && pluginContent != null -> {
                pluginContent!!()
            }
            
            else -> {
                Box(
                    modifier = Modifier
                        .size(width = width.dp, height = height.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black)
                )
            }
        }
    }

    // ═══════════════════════════════════════════════════════════
    // Preferences
    // ═══════════════════════════════════════════════════════════
    
    private fun loadPrefs() {
        islandWidth.value = preferences.islandWidth
        islandHeight.value = preferences.islandHeight
        islandX.value = preferences.islandX
        islandY.value = preferences.islandY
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

    // ═══════════════════════════════════════════════════════════
    // Accessibility Service
    // ═══════════════════════════════════════════════════════════

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        registeredPlugins.forEach { plugin ->
            plugin.onDestroy()
        }
        registeredPlugins.clear()
        
        pluginManager.destroy()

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

/**
 * LifecycleOwner للخدمة
 */
class ServiceLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = androidx.savedstate.SavedStateRegistryController.create(this)
    init { savedStateRegistryController.performRestore(null) }
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    fun handleLifecycleEvent(event: Lifecycle.Event) { lifecycleRegistry.handleLifecycleEvent(event) }
}
