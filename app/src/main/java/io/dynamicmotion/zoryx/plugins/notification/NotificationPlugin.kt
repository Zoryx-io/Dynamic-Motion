package io.dynamicmotion.zoryx.plugins.notification

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import io.dynamicmotion.zoryx.core.Constants
import io.dynamicmotion.zoryx.core.notification.NotificationData
import io.dynamicmotion.zoryx.core.notification.NotificationEventBus
import io.dynamicmotion.zoryx.core.notification.NotificationQueue
import io.dynamicmotion.zoryx.plugins.BasePlugin
import io.dynamicmotion.zoryx.plugins.PluginPriority
import io.dynamicmotion.zoryx.plugins.PluginState
import io.dynamicmotion.zoryx.services.OverlayService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Plugin للإشعارات
 * 
 * مسؤول عن:
 * - الاستماع للإشعارات الجديدة عبر NotificationEventBus
 * - إدارة طابور الإشعارات
 * - عرض الإشعارات على الجزيرة
 * - التعامل مع تفاعلات المستخدم
 * 
 * الأولوية: NORMAL - ينتظر دوره بين الـ Plugins الأخرى
 */
class NotificationPlugin : BasePlugin() {

    companion object {
        private const val TAG = "NotificationPlugin"
    }

    // ═══════════════════════════════════════════════════════════
    // خصائص BasePlugin
    // ═══════════════════════════════════════════════════════════
    
    override val id: String = "notification_plugin"
    override val name: String = "Notifications"
    override val priority: PluginPriority = PluginPriority.NORMAL
    
    // ═══════════════════════════════════════════════════════════
    // الحالة الداخلية
    // ═══════════════════════════════════════════════════════════
    
    /**
     * الإشعار الحالي المعروض
     */
    private val currentNotification = mutableStateOf<NotificationData?>(null)
    
    /**
     * هل يوجد إشعار معروض حالياً؟
     */
    private var isShowingNotification = false
    
    /**
     * Coroutine scope للـ plugin
     */
    private var pluginScope: CoroutineScope? = null
    
    /**
     * Job لمراقبة الإشعارات
     */
    private var notificationCollectorJob: Job? = null
    
    /**
     * Handler للـ main thread
     */
    private var handler: Handler? = null
    
    /**
     * Runnable لإخفاء الإشعار بعد فترة
     */
    private var dismissRunnable: Runnable? = null
    
    /**
     * مرجع للـ ComposeView لإزالة callbacks
     */
    private var composeViewRef: android.view.View? = null
    
    // Debounce
    private var lastNotificationWithImage: NotificationData? = null
    private var lastNotificationTime: Long = 0

    // ═══════════════════════════════════════════════════════════
    // دورة الحياة
    // ═══════════════════════════════════════════════════════════
    
    override fun onCreate(service: OverlayService) {
        Log.d(TAG, "Creating NotificationPlugin...")
        
        // تعيين مرجع OverlayService
        setOverlayService(service)
        
        // تهيئة المتغيرات
        pluginScope = CoroutineScope(Dispatchers.Default)
        handler = Handler(Looper.getMainLooper())
        composeViewRef = service.composeView
        
        // بدء مراقبة الإشعارات
        startNotificationCollector()
        
        Log.d(TAG, "✅ NotificationPlugin created!")
    }
    
    override fun onDestroy() {
        Log.d(TAG, "Destroying NotificationPlugin...")
        
        // إيقاف مراقبة الإشعارات
        stopNotificationCollector()
        
        // إلغاء أي dismissRunnable معلق
        dismissRunnable?.let { composeViewRef?.removeCallbacks(it) }
        
        // مسح الطابور
        NotificationQueue.clearAll()
        
        // مسح الحالة
        currentNotification.value = null
        isShowingNotification = false
        
        // تنظيف الموارد
        pluginScope = null
        handler = null
        composeViewRef = null
        
        Log.d(TAG, "NotificationPlugin destroyed!")
    }

    // ═══════════════════════════════════════════════════════════
    // مراقبة الإشعارات
    // ═══════════════════════════════════════════════════════════
    
    /**
     * بدء مراقبة الإشعارات من NotificationEventBus
     */
    private fun startNotificationCollector() {
        notificationCollectorJob = NotificationEventBus.notificationFlow
            .onEach { notification ->
                handleNewNotification(notification)
            }
            .catch { e ->
                Log.e(TAG, "Error collecting notifications: ${e.message}")
            }
            .launchIn(pluginScope ?: return)
        
        Log.d(TAG, "Started notification collector")
    }
    
    /**
     * إيقاف مراقبة الإشعارات
     */
    private fun stopNotificationCollector() {
        notificationCollectorJob?.cancel()
        notificationCollectorJob = null
        Log.d(TAG, "Stopped notification collector")
    }
    
    /**
     * معالجة إشعار جديد
     */
    private fun handleNewNotification(notification: NotificationData) {
        val now = System.currentTimeMillis()
        
        // Debounce: تخطي الإشعارات بدون صورة إذا أظهرنا واحداً بصورة مؤخراً
        if (!notification.hasSenderIcon()) {
            if (lastNotificationWithImage != null &&
                now - lastNotificationTime < Constants.Timing.DEBOUNCE_THRESHOLD_MS) {
                Log.d(TAG, "Skipped notification (debounce): ${notification.packageName}")
                return
            }
        }
        
        // تتبع آخر إشعار بصورة
        if (notification.hasSenderIcon()) {
            lastNotificationWithImage = notification
            lastNotificationTime = now
        }
        
        // إضافة للطابور
        val enqueued = NotificationQueue.enqueue(notification)
        if (enqueued) {
            Log.d(TAG, "Enqueued notification: ${notification.packageName}")
            
            // إذا لم يكن هناك إشعار معروض، اعرض هذا
            if (!isShowingNotification) {
                showNextNotification()
            }
        }
    }
    
    /**
     * عرض الإشعار التالي من الطابور
     */
    private fun showNextNotification() {
        val notification = NotificationQueue.dequeue() ?: return
        
        isShowingNotification = true
        
        handler?.post {
            currentNotification.value = notification
            
            // طلب الظهور في الـ Overlay
            requestShow()
            
            // جدولة الإخفاء
            scheduleDismiss()
        }
    }
    
    /**
     * جدولة إخفاء الإشعار بعد فترة
     */
    private fun scheduleDismiss() {
        dismissRunnable?.let { composeViewRef?.removeCallbacks(it) }
        
        dismissRunnable = Runnable {
            dismissCurrent()
        }
        
        composeViewRef?.postDelayed(dismissRunnable!!, Constants.Timing.DISMISS_DELAY_MS)
    }
    
    /**
     * إخفاء الإشعار الحالي
     */
    private fun dismissCurrent() {
        handler?.post {
            currentNotification.value = null
            lastNotificationWithImage = null
            
            pluginScope?.launch {
                NotificationQueue.completeCurrent()
                isShowingNotification = false
                
                // التحقق من وجود إشعارات أخرى
                if (NotificationQueue.size() > 0) {
                    showNextNotification()
                } else {
                    // لا توجد إشعارات أخرى، طلب الإخفاء
                    requestHide()
                }
            }
        }
    }

    // ═══════════════════════════════════════════════════════════
    // الربط
    // ═══════════════════════════════════════════════════════════
    
    override fun onBind(): @Composable () -> Unit {
        Log.d(TAG, "onBind called")
        return {
            NotificationPluginContent(
                notification = currentNotification.value
            )
        }
    }
    
    override fun onBindComplete() {
        Log.d(TAG, "onBindComplete - notification showing")
    }
    
    override fun onUnbind() {
        Log.d(TAG, "onUnbind called")
        // إلغاء أي dismissRunnable معلق
        dismissRunnable?.let { composeViewRef?.removeCallbacks(it) }
    }

    // ═══════════════════════════════════════════════════════════
    // التفاعلات
    // ═══════════════════════════════════════════════════════════
    
    override fun onClick() {
        Log.d(TAG, "onClick - opening notification")
        // فتح الإشعار (يمكن إضافة منطق فتح التطبيق هنا)
        dismissCurrent()
    }
    
    override fun onExpand() {
        Log.d(TAG, "onExpand - showing details")
        // سيتم التوسيع في المرحلة الخامسة
    }
    
    override fun onCollapse() {
        Log.d(TAG, "onCollapse - hiding details")
        // سيتم الطي في المرحلة الخامسة
    }
    
    override fun onSwipeLeft() {
        Log.d(TAG, "onSwipeLeft - dismissing notification")
        // إغلاق الإشعار
        dismissCurrent()
    }
    
    override fun onSwipeRight() {
        Log.d(TAG, "onSwipeRight - dismissing notification")
        // إغلاق الإشعار (يمكن تغييره لاحقاً)
        dismissCurrent()
    }

    // ═══════════════════════════════════════════════════════════
    // الأحجام
    // ═══════════════════════════════════════════════════════════
    
    override fun getCompactSize(): Pair<Int, Int> {
        return Pair(Constants.Prefs.Defaults.WIDTH, Constants.Prefs.Defaults.HEIGHT)
    }
    
    override fun getExpandedSize(): Pair<Int, Int> {
        return Pair(350, 150) // سيتم تعديله في المرحلة الخامسة
    }
    
    // ═══════════════════════════════════════════════════════════
    // طرق مساعدة
    // ═══════════════════════════════════════════════════════════
    
    /**
     * الحصول على عدد الإشعارات في الطابور
     */
    fun getQueueSize(): Int = NotificationQueue.size()
    
    /**
     * هل هناك إشعار معروض؟
     */
    fun isShowing(): Boolean = currentNotification.value != null
}
