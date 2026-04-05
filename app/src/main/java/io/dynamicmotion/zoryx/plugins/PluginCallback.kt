package io.dynamicmotion.zoryx.plugins

/**
 * واجهة الاتصال بين PluginManager و OverlayService
 * 
 * تُستخدم لإعلام OverlayService بالتغييرات في الـ Plugins
 * مثل: ربط plugin، فك ربط، توسيع، طي، إلخ.
 * 
 * مثال استخدام:
 * ```kotlin
 * class OverlayService : AccessibilityService(), PluginCallback {
 *     override fun onPluginBound(plugin: BasePlugin) {
 *         // تحديث الـ UI لعرض plugin
 *     }
 *     
 *     override fun onPluginUnbound(plugin: BasePlugin) {
 *         // إزالة plugin من الـ UI
 *     }
 * }
 * ```
 */
interface PluginCallback {
    
    /**
     * يُستدعى عند ربط Plugin بالـ Overlay
     * 
     * @param plugin الـ Plugin الذي تم ربطه
     * 
     * هنا يجب:
     * - تحديث الـ UI لعرض محتوى Plugin
     * - استدعاء plugin.onBindComplete() بعد اكتمال الرسم
     */
    fun onPluginBound(plugin: BasePlugin)
    
    /**
     * يُستدعى عند فك ربط Plugin من الـ Overlay
     * 
     * @param plugin الـ Plugin الذي تم فك ربطه
     * 
     * هنا يجب:
     * - إزالة محتوى Plugin من الـ UI
     * - التجهيز لعرض Plugin التالي (إن وجد)
     */
    fun onPluginUnbound(plugin: BasePlugin)
    
    /**
     * يُستدعى عند توسيع Plugin
     * 
     * @param plugin الـ Plugin الذي تم توسيعه
     * 
     * هنا يجب:
     * - تكبير حجم الجزيرة
     * - عرض تفاصيل أكثر
     */
    fun onPluginExpanded(plugin: BasePlugin)
    
    /**
     * يُستدعى عند طي Plugin
     * 
     * @param plugin الـ Plugin الذي تم طيه
     * 
     * هنا يجب:
     * - تصغير حجم الجزيرة للحجم العادي
     * - إخفاء التفاصيل الإضافية
     */
    fun onPluginCollapsed(plugin: BasePlugin)
    
    /**
     * يُستدعى عند إضافة Plugin للطابور
     * 
     * @param plugin الـ Plugin الذي أُضيف للطابور
     * @param position موقعه في الطابور
     */
    fun onPluginEnqueued(plugin: BasePlugin, position: Int)
    
    /**
     * يُستدعى عند إزالة Plugin من الطابور
     * 
     * @param plugin الـ Plugin الذي أُزيل من الطابور
     */
    fun onPluginDequeued(plugin: BasePlugin)
    
    /**
     * يُستدعى عندما يصبح الطابور فارغاً
     * 
     * هنا يجب:
     * - عرض الجزيرة الأساسية (بدون محتوى)
     * - أو إخفاء الجزيرة حسب الإعدادات
     */
    fun onQueueEmpty()
}
