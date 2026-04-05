package io.dynamicmotion.zoryx.plugins

/**
 * مدير الـ Plugins
 * 
 * مسؤول عن:
 * - تسجيل وإلغاء تسجيل الـ Plugins
 * - إدارة طابور الـ Plugins
 * - تنسيق ظهور الـ Plugins على الـ Overlay
 * - التواصل مع OverlayService عبر PluginCallback
 * 
 * دورة حياة Plugin في PluginManager:
 * 1. registerPlugin() → Plugin مسجل
 * 2. enqueue() → Plugin في الطابور (QUEUED)
 * 3. bindNextPlugin() → Plugin مربوط (BOUND)
 * 4. expandPlugin() → Plugin موسع (EXPANDED)
 * 5. collapsePlugin() → Plugin مطوي (BOUND)
 * 6. dequeue() → Plugin خارج (IDLE)
 */
class PluginManager {
    
    // ═══════════════════════════════════════════════════════════
    // Callback
    // ═══════════════════════════════════════════════════════════
    
    /**
     * مرجع لـ PluginCallback (عادة OverlayService)
     * يُستخدم لإعلام الـ Overlay بالتغييرات
     */
    private var callback: PluginCallback? = null
    
    /**
     * تعيين الـ callback
     */
    fun setCallback(callback: PluginCallback?) {
        this.callback = callback
    }
    
    // ═══════════════════════════════════════════════════════════
    // القوائم والطابور
    // ═══════════════════════════════════════════════════════════
    
    /**
     * جميع الـ Plugins المسجلة
     */
    private val registeredPlugins = mutableListOf<BasePlugin>()
    
    /**
     * طابور الـ Plugins المنتظرة للظهور
     */
    private val pluginQueue = mutableListOf<BasePlugin>()
    
    /**
     * الـ Plugin الحالي الظاهر
     */
    var currentPlugin: BasePlugin? = null
        private set
    
    // ═══════════════════════════════════════════════════════════
    // التسجيل
    // ═══════════════════════════════════════════════════════════
    
    /**
     * تسجيل Plugin جديد
     * 
     * @param plugin الـ Plugin المراد تسجيله
     * @return true إذا تم التسجيل بنجاح
     */
    fun registerPlugin(plugin: BasePlugin): Boolean {
        if (registeredPlugins.any { it.id == plugin.id }) {
            return false // Plugin مسجل مسبقاً
        }
        registeredPlugins.add(plugin)
        return true
    }
    
    /**
     * إلغاء تسجيل Plugin
     * 
     * @param plugin الـ Plugin المراد إلغاء تسجيله
     * @return true إذا تم الإلغاء بنجاح
     */
    fun unregisterPlugin(plugin: BasePlugin): Boolean {
        // إزالة من الطابور إذا موجود
        val wasInQueue = pluginQueue.remove(plugin)
        
        // إذا كان الـ Plugin الحالي، فك الربط
        if (currentPlugin == plugin) {
            unbindCurrentPlugin()
        }
        
        // تحديث حالة
        if (wasInQueue || currentPlugin == plugin) {
            plugin.updateState(PluginState.IDLE)
        }
        
        return registeredPlugins.remove(plugin)
    }
    
    /**
     * الحصول على Plugin بواسطة المعرف
     */
    fun getPluginById(id: String): BasePlugin? {
        return registeredPlugins.find { it.id == id }
    }
    
    /**
     * الحصول على جميع الـ Plugins المسجلة
     */
    fun getAllPlugins(): List<BasePlugin> = registeredPlugins.toList()
    
    // ═══════════════════════════════════════════════════════════
    // الطابور
    // ═══════════════════════════════════════════════════════════
    
    /**
     * إضافة Plugin للطابور
     * 
     * @param plugin الـ Plugin المراد إضافته
     * @return true إذا تمت الإضافة بنجاح
     */
    fun enqueue(plugin: BasePlugin): Boolean {
        // التحقق من أن Plugin مسجل
        if (!registeredPlugins.contains(plugin)) {
            return false
        }
        
        // التحقق من أن Plugin ليس في الطابور بالفعل
        if (pluginQueue.contains(plugin)) {
            return false
        }
        
        // التحقق من أن Plugin ليس هو الحالي
        if (currentPlugin == plugin) {
            return false
        }
        
        // إضافة للطابور مع مراعاة الأولوية
        val position = insertByPriority(plugin)
        
        // تحديث حالة Plugin
        plugin.updateState(PluginState.QUEUED)
        
        // إعلام الـ callback
        callback?.onPluginEnqueued(plugin, position)
        
        // إذا لم يكن هناك plugin حالي، ربط هذا Plugin
        if (currentPlugin == null) {
            bindNextPlugin()
        }
        
        return true
    }
    
    /**
     * إزالة Plugin من الطابور
     * 
     * @param plugin الـ Plugin المراد إزالته
     * @return true إذا تمت الإزالة بنجاح
     */
    fun dequeue(plugin: BasePlugin): Boolean {
        val wasInQueue = pluginQueue.remove(plugin)
        
        // إذا كان الـ Plugin الحالي، فك الربط
        if (currentPlugin == plugin) {
            unbindCurrentPlugin()
        }
        
        // تحديث حالة Plugin
        if (wasInQueue || currentPlugin == plugin) {
            plugin.updateState(PluginState.IDLE)
            callback?.onPluginDequeued(plugin)
        }
        
        // ربط الـ Plugin التالي
        if (currentPlugin == null && pluginQueue.isNotEmpty()) {
            bindNextPlugin()
        } else if (currentPlugin == null && pluginQueue.isEmpty()) {
            callback?.onQueueEmpty()
        }
        
        return wasInQueue
    }
    
    /**
     * إدخال Plugin في الطابور حسب الأولوية
     * @return موضع الإدخال في الطابور
     */
    private fun insertByPriority(plugin: BasePlugin): Int {
        val insertIndex = pluginQueue.indexOfFirst { 
            it.priority.order > plugin.priority.order 
        }
        
        return if (insertIndex == -1) {
            pluginQueue.add(plugin)
            pluginQueue.size - 1
        } else {
            pluginQueue.add(insertIndex, plugin)
            insertIndex
        }
    }
    
    // ═══════════════════════════════════════════════════════════
    // الربط
    // ═══════════════════════════════════════════════════════════
    
    /**
     * ربط الـ Plugin التالي من الطابور
     */
    private fun bindNextPlugin(): Boolean {
        val nextPlugin = pluginQueue.firstOrNull() ?: return false
        
        // إزالة من الطابور
        pluginQueue.removeAt(0)
        
        // ربط
        currentPlugin = nextPlugin
        nextPlugin.updateState(PluginState.BOUND)
        
        // إعلام الـ callback
        callback?.onPluginBound(nextPlugin)
        
        return true
    }
    
    /**
     * فك ربط الـ Plugin الحالي
     */
    private fun unbindCurrentPlugin() {
        currentPlugin?.let { plugin ->
            plugin.updateState(PluginState.IDLE)
            callback?.onPluginUnbound(plugin)
        }
        currentPlugin = null
    }
    
    // ═══════════════════════════════════════════════════════════
    // التوسيع والطي
    // ═══════════════════════════════════════════════════════════
    
    /**
     * توسيع الـ Plugin الحالي
     */
    fun expandCurrentPlugin(): Boolean {
        val plugin = currentPlugin ?: return false
        
        if (plugin.state == PluginState.EXPANDED) {
            return false // موسع بالفعل
        }
        
        plugin.updateState(PluginState.EXPANDED)
        plugin.onExpand()
        callback?.onPluginExpanded(plugin)
        
        return true
    }
    
    /**
     * طي الـ Plugin الحالي
     */
    fun collapseCurrentPlugin(): Boolean {
        val plugin = currentPlugin ?: return false
        
        if (plugin.state != PluginState.EXPANDED) {
            return false // ليس موسع
        }
        
        plugin.updateState(PluginState.BOUND)
        plugin.onCollapse()
        callback?.onPluginCollapsed(plugin)
        
        return true
    }
    
    /**
     * تبديل حالة التوسيع للـ Plugin الحالي
     */
    fun toggleExpand(): Boolean {
        return if (currentPlugin?.state == PluginState.EXPANDED) {
            collapseCurrentPlugin()
        } else {
            expandCurrentPlugin()
        }
    }
    
    // ═══════════════════════════════════════════════════════════
    // التفاعلات
    // ═══════════════════════════════════════════════════════════
    
    /**
     * معالجة النقر على الـ Plugin الحالي
     */
    fun handleClick(): Boolean {
        currentPlugin?.let { plugin ->
            plugin.onClick()
            return true
        }
        return false
    }
    
    /**
     * معالجة السحب لليسار
     */
    fun handleSwipeLeft(): Boolean {
        currentPlugin?.let { plugin ->
            plugin.onSwipeLeft()
            return true
        }
        return false
    }
    
    /**
     * معالجة السحب لليمين
     */
    fun handleSwipeRight(): Boolean {
        currentPlugin?.let { plugin ->
            plugin.onSwipeRight()
            return true
        }
        return false
    }
    
    // ═══════════════════════════════════════════════════════════
    // الاستعلام
    // ═══════════════════════════════════════════════════════════
    
    /**
     * عدد الـ Plugins في الطابور
     */
    fun queueSize(): Int = pluginQueue.size
    
    /**
     * هل الطابور فارغ؟
     */
    fun isQueueEmpty(): Boolean = pluginQueue.isEmpty()
    
    /**
     * هل هناك plugin حالي مربوط؟
     */
    fun hasCurrentPlugin(): Boolean = currentPlugin != null
    
    /**
     * هل الـ Plugin الحالي موسع؟
     */
    fun isCurrentPluginExpanded(): Boolean {
        return currentPlugin?.state == PluginState.EXPANDED
    }
    
    /**
     * مسح كل شيء
     */
    fun clearAll() {
        // فك ربط الـ Plugin الحالي
        unbindCurrentPlugin()
        
        // مسح الطابور
        pluginQueue.forEach { it.updateState(PluginState.IDLE) }
        pluginQueue.clear()
        
        // إعلام أن الطابور فارغ
        callback?.onQueueEmpty()
    }
    
    /**
     * تدمير PluginManager وتحرير جميع الموارد
     */
    fun destroy() {
        // إزالة callback
        callback = null
        
        // فك ربط وإزالة جميع الـ Plugins
        currentPlugin?.onDestroy()
        registeredPlugins.forEach { 
            it.updateState(PluginState.IDLE)
        }
        
        pluginQueue.clear()
        registeredPlugins.clear()
        currentPlugin = null
    }
}
