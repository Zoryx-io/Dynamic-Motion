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
import io.dynamicmotion.zoryx.core.notification.NotificationRemovedEvent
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
 * - عرض الإشعارات على الجزيرة (compact و expanded)
 * - التعامل مع تفاعلات المستخدم (expand/collapse/swipe)
 * - الاستماع لإزالة الإشعارات من النظام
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
     * هل الجزيرة في الحالة الموسعة
     */
    private val isExpanded = mutableStateOf(false)
    
    /**
     * هل يوجد إشعار معروض حالياً؟
     */
    private var isShowingNotification = false
    
    /**
     * Coroutine scope للـ plugin
     */
    private var pluginScope: CoroutineScope? = null
    
    /**
     * Job لمراقبة الإشعارات الجديدة
     */
    private var notificationCollectorJob: Job? = null
    
    /**
     * Job لمراقبة إزالة الإشعارات
     */
    private var removalCollectorJob: Job? = null
    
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
        startRemovalCollector()
        
        Log.d(TAG, "✅ NotificationPlugin created!")
    }
    
    override fun onDestroy() {
        Log.d(TAG, "Destroying NotificationPlugin...")
        
        // إيقاف مراقبة الإشعارات
        stopNotificationCollector()
        stopRemovalCollector()
        
        // إلغاء أي dismissRunnable معلق
        dismissRunnable?.let { composeViewRef?.removeCallbacks(it) }
        
        // مسح الطابور
        NotificationQueue.clearAll()
        
        // مسح الحالة
        currentNotification.value = null
        isExpanded.value = false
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
        Log.d(TAG, "Starting notification collector...")
        Log.d(TAG, "Current EventBus subscribers before: ${NotificationEventBus.subscriberCount()}")
        
        val scope = pluginScope
        if (scope == null) {
            Log.e(TAG, "ERROR: pluginScope is null!")
            return
        }
        
        notificationCollectorJob = NotificationEventBus.notificationFlow
            .onEach { notification ->
                Log.d(TAG, "*** FLOW RECEIVED: ${notification.packageName} ***")
                handleNewNotification(notification)
            }
            .catch { e ->
                Log.e(TAG, "Error collecting notifications: ${e.message}", e)
            }
            .launchIn(scope)
        
        // انتظار قصير ثم التحقق
        handler?.postDelayed({
            Log.d(TAG, "EventBus subscribers after: ${NotificationEventBus.subscriberCount()}")
            Log.d(TAG, "Collector job active: ${notificationCollectorJob?.isActive}")
        }, 500)
        
        Log.d(TAG, "Started notification collector, job: $notificationCollectorJob")
    }
    
    /**
     * بدء مراقبة إزالة الإشعارات
     */
    private fun startRemovalCollector() {
        Log.d(TAG, "Starting removal collector...")
        
        val scope = pluginScope
        if (scope == null) {
            Log.e(TAG, "ERROR: pluginScope is null!")
            return
        }
        
        removalCollectorJob = NotificationEventBus.removalFlow
            .onEach { removalEvent ->
                Log.d(TAG, "*** REMOVAL EVENT: id=${removalEvent.notificationId}, package=${removalEvent.packageName} ***")
                handleNotificationRemoval(removalEvent)
            }
            .catch { e ->
                Log.e(TAG, "Error collecting removals: ${e.message}", e)
            }
            .launchIn(scope)
        
        Log.d(TAG, "Started removal collector, job: $removalCollectorJob")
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
     * إيقاف مراقبة إزالة الإشعارات
     */
    private fun stopRemovalCollector() {
        removalCollectorJob?.cancel()
        removalCollectorJob = null
        Log.d(TAG, "Stopped removal collector")
    }
    
    /**
     * معالجة إزالة إشعار من النظام
     */
    private fun handleNotificationRemoval(event: NotificationRemovedEvent) {
        val current = currentNotification.value
        
        Log.d(TAG, "========== HANDLE REMOVAL ==========")
        Log.d(TAG, "Removed: id=${event.notificationId}, package=${event.packageName}")
        Log.d(TAG, "Current: id=${current?.notificationId}, package=${current?.packageName}")
        
        // التحقق إذا كان الإشعار المحذوف هو الإشعار الحالي
        if (current != null) {
            val isCurrentNotification = current.notificationId == event.notificationId &&
                current.packageName == event.packageName
            
            if (isCurrentNotification) {
                Log.d(TAG, "Current notification was removed from system - dismissing")
                dismissCurrent()
            } else {
                // إزالة من الطابور إذا كان موجوداً
                NotificationQueue.removeById(event.notificationId, event.packageName)
                Log.d(TAG, "Removed from queue, remaining: ${NotificationQueue.size()}")
            }
        } else {
            // لا يوجد إشعار حالي، إزالة من الطابور فقط
            NotificationQueue.removeById(event.notificationId, event.packageName)
            Log.d(TAG, "No current notification, removed from queue: ${NotificationQueue.size()}")
        }
    }
    
    /**
     * معالجة إشعار جديد
     */
    private fun handleNewNotification(notification: NotificationData) {
        val now = System.currentTimeMillis()
        
        Log.d(TAG, "========== NEW NOTIFICATION ==========")
        Log.d(TAG, "Package: ${notification.packageName}")
        Log.d(TAG, "Title: ${notification.title}")
        Log.d(TAG, "Text: ${notification.text}")
        Log.d(TAG, "ID: ${notification.notificationId}")
        Log.d(TAG, "isShowingNotification: $isShowingNotification")
        Log.d(TAG, "state: $state")
        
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
        
        // إذا كان Plugin مربوط بالفعل، حدّث المحتوى مباشرة
        if (state == PluginState.BOUND || state == PluginState.EXPANDED) {
            Log.d(TAG, "Plugin already bound - updating content directly")
            handler?.post {
                currentNotification.value = notification
                isExpanded.value = false
                // إعادة جدولة الإخفاء
                scheduleDismiss()
            }
            return
        }
        
        // إضافة للطابور
        val enqueued = NotificationQueue.enqueue(notification)
        Log.d(TAG, "Enqueue result: $enqueued, queue size: ${NotificationQueue.size()}")
        
        if (enqueued) {
            Log.d(TAG, "Will show notification, isShowingNotification: $isShowingNotification")
            
            // دائماً حاول عرض الإشعار
            showNextNotification()
        }
    }
    
    /**
     * عرض الإشعار التالي من الطابور
     */
    private fun showNextNotification() {
        val notification = NotificationQueue.dequeue()
        if (notification == null) {
            Log.d(TAG, "No notification in queue")
            return
        }
        
        Log.d(TAG, "========== SHOWING NOTIFICATION ==========")
        Log.d(TAG, "Package: ${notification.packageName}")
        Log.d(TAG, "Title: ${notification.title}")
        Log.d(TAG, "Current state: $state")
        
        val h = handler
        if (h == null) {
            Log.e(TAG, "ERROR: handler is null!")
            return
        }
        
        h.post {
            Log.d(TAG, "Inside handler.post - setting notification")
            currentNotification.value = notification
            isExpanded.value = false
            isShowingNotification = true
            
            Log.d(TAG, "State before requestShow: $state")
            
            // طلب الظهور في الـ Overlay فقط إذا لم نكن مربوطين
            if (state != PluginState.BOUND && state != PluginState.EXPANDED) {
                Log.d(TAG, "Calling requestShow()")
                val pm = overlayService?.pluginManager
                Log.d(TAG, "PluginManager: $pm")
                requestShow()
                Log.d(TAG, "State after requestShow: $state")
            } else {
                Log.d(TAG, "Already bound - content updated")
            }
            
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
            // إذا كان موسع، لا تخفيه تلقائياً
            if (!isExpanded.value) {
                dismissCurrent()
            }
        }
        
        composeViewRef?.postDelayed(dismissRunnable!!, Constants.Timing.DISMISS_DELAY_MS)
    }
    
    /**
     * إخفاء الإشعار الحالي
     */
    private fun dismissCurrent() {
        Log.d(TAG, "dismissCurrent called")
        
        // إلغاء أي dismissRunnable معلق
        dismissRunnable?.let { composeViewRef?.removeCallbacks(it) }
        
        handler?.post {
            currentNotification.value = null
            isExpanded.value = false
            lastNotificationWithImage = null
            isShowingNotification = false
            
            NotificationQueue.completeCurrent()
            
            // التحقق من وجود إشعارات أخرى
            if (NotificationQueue.size() > 0) {
                Log.d(TAG, "More notifications in queue, showing next")
                showNextNotification()
            } else {
                Log.d(TAG, "No more notifications, hiding")
                // لا توجد إشعارات أخرى، طلب الإخفاء
                requestHide()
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
                notification = currentNotification.value,
                isExpanded = isExpanded.value,
                onExpand = { handleExpand() },
                onCollapse = { handleCollapse() },
                onClick = { onClick() },
                onLongPress = { onExpand() },
                onSwipeLeft = { onSwipeLeft() },
                onSwipeRight = { onSwipeRight() }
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
    
    /**
     * التوسيع
     */
    private fun handleExpand() {
        Log.d(TAG, "handleExpand")
        if (currentNotification.value != null && !isExpanded.value) {
            handler?.post {
                isExpanded.value = true
                // إلغاء الإخفاء التلقائي عند التوسيع
                dismissRunnable?.let { composeViewRef?.removeCallbacks(it) }
                // إعلام OverlayService بتغيير الحجم
                overlayService?.pluginManager?.expandCurrentPlugin()
            }
        }
    }
    
    /**
     * الطي
     */
    private fun handleCollapse() {
        Log.d(TAG, "handleCollapse")
        if (isExpanded.value) {
            handler?.post {
                isExpanded.value = false
                // إعلام OverlayService بتغيير الحجم
                overlayService?.pluginManager?.collapseCurrentPlugin()
                // إعادة جدولة الإخفاء
                scheduleDismiss()
            }
        }
    }
    
    override fun onClick() {
        Log.d(TAG, "onClick")
        val notification = currentNotification.value
        if (notification != null) {
            if (isExpanded.value) {
                // في الحالة الموسعة: النقر يفتح الإشعار
                openNotification(notification)
            } else {
                // في الحالة المصغرة: النقر يوسع
                handleExpand()
            }
        }
    }
    
    override fun onExpand() {
        Log.d(TAG, "onExpand - showing details")
        handleExpand()
    }
    
    override fun onCollapse() {
        Log.d(TAG, "onCollapse - hiding details")
        handleCollapse()
    }
    
    override fun onSwipeLeft() {
        Log.d(TAG, "onSwipeLeft - dismissing notification")
        // إغلاق الإشعار
        dismissCurrent()
    }
    
    override fun onSwipeRight() {
        Log.d(TAG, "onSwipeRight - dismissing notification")
        // يمكن تغييره لاحقاً ليكون إجراء آخر
        dismissCurrent()
    }
    
    /**
     * فتح الإشعار (فتح التطبيق)
     */
    private fun openNotification(notification: NotificationData) {
        Log.d(TAG, "Opening notification for: ${notification.packageName}")
        // يمكن إضافة منطق فتح التطبيق هنا
        // مثال: استخدام PendingIntent من الإشعار الأصلي
        dismissCurrent()
    }

    // ═══════════════════════════════════════════════════════════
    // الأحجام
    // ═══════════════════════════════════════════════════════════
    
    override fun getCompactSize(): Pair<Int, Int> {
        return Pair(Constants.Island.COMPACT_WIDTH_DP, Constants.Island.COMPACT_HEIGHT_DP)
    }
    
    override fun getExpandedSize(screenWidth: Int?): Pair<Int, Int> {
        // العرض يتكيف مع حجم الشاشة
        val width = screenWidth?.let { it - Constants.Island.EXPANDED_MARGIN_DP } 
            ?: Constants.Island.EXPANDED_WIDTH_DP
        return Pair(width, Constants.Island.EXPANDED_HEIGHT_DP)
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
    
    /**
     * هل الجزيرة موسعة؟
     */
    fun isCurrentlyExpanded(): Boolean = isExpanded.value
}
