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
 * 
 * ملاحظة: الإشعارات تُدار الآن عبر NotificationPlugin
 */
class OverlayService : AccessibilityService(), 
    SharedPreferences.OnSharedPreferenceChangeListener,
    PluginCallback {

    private val TAG = "OverlayService"

    // ═══════════════════════════════════════════════════════════
    // Plugin System
    // ═══════════════════════════════════════════════════════════
    
    /**
     * مدير الـ Plugins
     * يدير طابور الـ Plugins وينسق ظهورهم
     */
    lateinit var pluginManager: PluginManager
        private set
    
    /**
     * محتوى الـ Plugin الحالي (Composable)
     * يُحدّث عند ربط/فك ربط Plugin
     */
    private val currentPluginContent = mutableStateOf<(@Composable () -> Unit)?>(null)
    
    /**
     * Plugin الحالي المرتبط
     */
    private val currentPlugin = mutableStateOf<BasePlugin?>(null)
    
    /**
     * قائمة الـ Plugins المسجلة
     */
    private val registeredPlugins = mutableListOf<BasePlugin>()
    
    // ═══════════════════════════════════════════════════════════
    // Overlay Window
    // ═══════════════════════════════════════════════════════════
    
    private var windowManager: WindowManager? = null
    
    /**
     * ComposeView للـ Overlay
     * public لكي تتمكن Plugins من استخدامه (مثل postDelayed)
     */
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
    // Service Lifecycle
    // ═══════════════════════════════════════════════════════════
    
    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "========== OverlayService CONNECTED! ==========")

        if (isShowing) return

        // تهيئة الـ Preferences
        preferences = IslandPreferencesImpl(this)
        loadPrefs()
        preferences.registerChangeListener(this)

        // ═══════════════════════════════════════════════════════
        // تهيئة Plugin System
        // ═══════════════════════════════════════════════════════
        initPluginSystem()

        // إنشاء نافذة الـ Overlay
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
            Log.d(TAG, "✅ Overlay created with Plugin System!")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error: ${e.message}")
        }
    }
    
    // ═══════════════════════════════════════════════════════════
    // Plugin System Initialization
    // ═══════════════════════════════════════════════════════════
    
    /**
     * تهيئة نظام الـ Plugins
     */
    private fun initPluginSystem() {
        Log.d(TAG, "Initializing Plugin System...")
        
        // إنشاء PluginManager
        pluginManager = PluginManager()
        
        // تعيين هذا الـ Service كـ callback
        pluginManager.setCallback(this)
        
        // ═══════════════════════════════════════════════════════
        // تسجيل الـ Plugins
        // ═══════════════════════════════════════════════════════
        
        // 1. NotificationPlugin - يدير الإشعارات
        val notificationPlugin = NotificationPlugin()
        registerPlugin(notificationPlugin)
        
        Log.d(TAG, "✅ Plugin System initialized with ${registeredPlugins.size} plugins!")
    }
    
    /**
     * تسجيل Plugin جديد
     */
    private fun registerPlugin(plugin: BasePlugin) {
        if (pluginManager.registerPlugin(plugin)) {
            // تعيين مرجع OverlayService
            plugin.setOverlayService(this)
            
            // استدعاء onCreate
            plugin.onCreate(this)
            
            // إضافة للقائمة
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
            // تحديث الـ Plugin الحالي
            currentPlugin.value = plugin
            
            // الحصول على محتوى الـ Plugin
            currentPluginContent.value = plugin.onBind()
            
            // استدعاء onBindComplete
            plugin.onBindComplete()
        }
    }
    
    override fun onPluginUnbound(plugin: BasePlugin) {
        Log.d(TAG, "📌 Plugin unbound: ${plugin.name}")
        
        handler.post {
            // استدعاء onUnbind
            plugin.onUnbind()
            
            // مسح المحتوى
            currentPlugin.value = null
            currentPluginContent.value = null
        }
    }
    
    override fun onPluginExpanded(plugin: BasePlugin) {
        Log.d(TAG, "📌 Plugin expanded: ${plugin.name}")
        // سيتم إضافة الرسوم المتحركة في المرحلة الخامسة
    }
    
    override fun onPluginCollapsed(plugin: BasePlugin) {
        Log.d(TAG, "📌 Plugin collapsed: ${plugin.name}")
        // سيتم إضافة الرسوم المتحركة في المرحلة الخامسة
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
        }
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

        when {
            // أولوية: Plugin Content
            plugin != null && pluginContent != null -> {
                pluginContent!!()
            }
            
            // أخيراً: الجزيرة الافتراضية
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
        // تدمير جميع الـ Plugins
        registeredPlugins.forEach { plugin ->
            plugin.onDestroy()
        }
        registeredPlugins.clear()
        
        // تدمير PluginManager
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
 * يسمح باستخدام Compose في الـ Service
 */
class ServiceLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = androidx.savedstate.SavedStateRegistryController.create(this)
    init { savedStateRegistryController.performRestore(null) }
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    fun handleLifecycleEvent(event: Lifecycle.Event) { lifecycleRegistry.handleLifecycleEvent(event) }
}
