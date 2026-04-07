package io.dynamicmotion.zoryx.plugins

import androidx.compose.runtime.Composable
import io.dynamicmotion.zoryx.core.Constants
import io.dynamicmotion.zoryx.services.OverlayService

/**
 * الفئة الأساسية لجميع Plugins
 * 
 * كل Plugin يجب أن يرث من هذه الفئة ويطبق الدوال المطلوبة.
 * هذا يضمن أن جميع Plugins لها نفس الواجهة ويمكن إدارتها بواسطة PluginManager.
 * 
 * دورة حياة Plugin:
 * 1. onCreate() - عند إنشاء Plugin
 * 2. onBind() - عند ربط Plugin بالـ Overlay
 * 3. onBindComplete() - بعد اكتمال الربط
 * 4. [onClick/onExpand/onCollapse/swipes] - تفاعلات المستخدم
 * 5. onUnbind() - عند فك الربط
 * 6. onDestroy() - عند تدمير Plugin
 * 
 * مثال استخدام:
 * ```kotlin
 * class NotificationPlugin : BasePlugin() {
 *     override val id = "notification_plugin"
 *     override val name = "Notifications"
 *     override val priority = PluginPriority.NORMAL
 *     
 *     override fun onBind(): @Composable () -> Unit {
 *         return { NotificationContent() }
 *     }
 * }
 * ```
 */
abstract class BasePlugin {
    
    // ═══════════════════════════════════════════════════════════
    // الخصائص الأساسية - يجب تجاوزها
    // ═══════════════════════════════════════════════════════════
    
    /**
     * معرف فريد للـ Plugin
     * يُستخدم للمقارنة والتتبع في PluginManager
     * مثال: "notification_plugin", "media_session_plugin"
     */
    abstract val id: String
    
    /**
     * اسم العرض للـ Plugin
     * يُستخدم في واجهة الإعدادات
     * مثال: "Notifications", "Media Session"
     */
    abstract val name: String
    
    /**
     * أولوية الـ Plugin
     * تحدد ترتيب الظهور في الطابور
     */
    abstract val priority: PluginPriority
    
    // ═══════════════════════════════════════════════════════════
    // الحالة الداخلية
    // ═══════════════════════════════════════════════════════════
    
    /**
     * الحالة الحالية للـ Plugin
     */
    var state: PluginState = PluginState.IDLE
        internal set
    
    /**
     * مرجع لـ OverlayService
     * يُستخدم للتواصل مع الـ Overlay
     */
    protected var overlayService: OverlayService? = null
        private set
    
    /**
     * هل Plugin مفعّل؟
     * يمكن للمستخدم تعطيل Plugin من الإعدادات
     */
    open var isEnabled: Boolean = true
    
    // ═══════════════════════════════════════════════════════════
    // دورة الحياة
    // ═══════════════════════════════════════════════════════════
    
    /**
     * يُستدعى عند إنشاء Plugin
     * هنا يتم تسجيل المستمعين والتهيئة الأولية
     * 
     * @param service مرجع لـ OverlayService
     */
    abstract fun onCreate(service: OverlayService)
    
    /**
     * يُستدعى عند تدمير Plugin
     * هنا يتم إلغاء تسجيل المستمعين وتحرير الموارد
     */
    abstract fun onDestroy()
    
    // ═══════════════════════════════════════════════════════════
    // الربط مع Overlay
    // ═══════════════════════════════════════════════════════════
    
    /**
     * يُستدعى عند ربط Plugin بالـ Overlay
     * يجب أن يُرجع Composable function للعرض
     * 
     * @return دالة Composable تعرض محتوى Plugin
     */
    abstract fun onBind(): @Composable () -> Unit
    
    /**
     * يُستدعى بعد اكتمال ربط Plugin
     * هنا يمكن بدء الرسوم المتحركة للظهور
     */
    open fun onBindComplete() {}
    
    /**
     * يُستدعى عند فك ربط Plugin من الـ Overlay
     * هنا يمكن إيقاف الرسوم المتحركة وتنظيف الحالة
     */
    abstract fun onUnbind()
    
    // ═══════════════════════════════════════════════════════════
    // التفاعلات
    // ═══════════════════════════════════════════════════════════
    
    /**
     * يُستدعى عند النقر على Plugin
     * السلوك الافتراضي: فتح التطبيق المرتبط
     */
    abstract fun onClick()
    
    /**
     * يُستدعى عند النقر الطويل أو طلب التوسيع
     * هنا يجب عرض تفاصيل أكثر
     */
    abstract fun onExpand()
    
    /**
     * يُستدعى عند طلب الطي
     * هنا يجب العودة للحالة المصغرة
     */
    abstract fun onCollapse()
    
    /**
     * يُستدعى عند السحب لليسار
     * السلوك المقترح: إغلاق أو رفض
     */
    open fun onSwipeLeft() {}
    
    /**
     * يُستدعى عند السحب لليمين
     * السلوك المقترح: إجراء آخر
     */
    open fun onSwipeRight() {}
    
    // ═══════════════════════════════════════════════════════════
    // الأحجام
    // ═══════════════════════════════════════════════════════════
    
    /**
     * حجم Plugin في الحالة المصغرة (Compact)
     * @return زوج (العرض, الارتفاع) بالـ Dp
     */
    open fun getCompactSize(): Pair<Int, Int> = Pair(126, 37)
    
    /**
     * حجم Plugin في الحالة الموسعة (Expanded)
     * @param screenWidth عرض الشاشة بالـ Dp (للحساب التكيفي)
     * @return زوج (العرض, الارتفاع) بالـ Dp
     */
    open fun getExpandedSize(screenWidth: Int? = null): Pair<Int, Int> {
        // إذا تم تمرير عرض الشاشة، استخدمه للحساب التكيفي
        val width = screenWidth?.let { it - Constants.Island.EXPANDED_MARGIN_DP } 
            ?: Constants.Island.EXPANDED_WIDTH_DP
        return Pair(width, 200)
    }
    
    // ═══════════════════════════════════════════════════════════
    // الإعدادات
    // ═══════════════════════════════════════════════════════════
    
    /**
     * إعدادات Plugin
     * يُستخدم في شاشة الإعدادات
     * 
     * @return قائمة بالإعدادات أو null إذا لم يكن هناك إعدادات
     */
    open fun getSettings(): List<PluginSetting>? = null
    
    // ═══════════════════════════════════════════════════════════
    // الأذونات
    // ═══════════════════════════════════════════════════════════
    
    /**
     * الأذونات المطلوبة لـ Plugin
     * @return مصفوفة بأسماء الأذونات أو null إذا لم يكن هناك أذونات خاصة
     */
    open fun getRequiredPermissions(): Array<String>? = null
    
    // ═══════════════════════════════════════════════════════════
    // دوال مساعدة
    // ═══════════════════════════════════════════════════════════
    
    /**
     * تحديث الحالة الداخلية
     * يُستدعى فقط من PluginManager
     */
    internal fun updateState(newState: PluginState) {
        state = newState
    }
    
    /**
     * تعيين مرجع OverlayService
     * يُستدعى فقط من PluginManager
     */
    internal fun setOverlayService(service: OverlayService?) {
        overlayService = service
    }
    
    /**
     * طلب الظهور في الـ Overlay
     * يضيف Plugin للطابور
     */
    fun requestShow() {
        overlayService?.pluginManager?.enqueue(this)
    }
    
    /**
     * طلب الإخفاء من الـ Overlay
     * يزيل Plugin من الطابور
     */
    fun requestHide() {
        overlayService?.pluginManager?.dequeue(this)
    }
    
    // ═══════════════════════════════════════════════════════════
    // مقارنة وتساوي
    // ═══════════════════════════════════════════════════════════
    
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BasePlugin) return false
        return id == other.id
    }
    
    override fun hashCode(): Int {
        return id.hashCode()
    }
    
    override fun toString(): String {
        return "Plugin($id, $name, priority=$priority, state=$state)"
    }
}

/**
 * إعداد Plugin
 * يمثل إعداد واحد في قائمة الإعدادات
 */
data class PluginSetting(
    val key: String,
    val title: String,
    val description: String? = null,
    val type: SettingType = SettingType.TOGGLE,
    val defaultValue: Any? = null,
    val onValueChanged: ((Any) -> Unit)? = null
) {
    enum class SettingType {
        TOGGLE,      // مفتاح تبديل (Boolean)
        SLIDER,      // شريط تمرير (Float/Int)
        DROPDOWN,    // قائمة منسدلة
        CUSTOM       // مخصص
    }
}
