package io.dynamicmotion.zoryx.plugins

/**
 * حالات الـ Plugin خلال دورة حياته
 * 
 * يمر كل Plugin بعدة حالات:
 * 1. IDLE: الحالة الافتراضية - Plugin موجود لكن غير نشط
 * 2. QUEUED: Plugin في الطابور ينتظر دوره للظهور
 * 3. BOUND: Plugin مربوط بالـ Overlay ويعرض محتواه
 * 4. EXPANDED: Plugin في حالة التوسيع (عرض تفاصيل أكثر)
 */
enum class PluginState {
    /**
     * الحالة الخاملة - Plugin غير نشط
     * هذا هو الوضع الافتراضي عند إنشاء Plugin
     */
    IDLE,
    
    /**
     * في الطابور - ينتظر دوره للظهور
     * Plugin طلب الظهور لكن هناك plugin آخر يعرض حالياً
     */
    QUEUED,
    
    /**
     * مربوط بالـ Overlay - يعرض محتواه
     * Plugin هو الحالي الظاهر للمستخدم
     */
    BOUND,
    
    /**
     * حالة التوسيع - يعرض تفاصيل أكثر
     * المستخدم قام بتوسيع Plugin (long press أو expand gesture)
     */
    EXPANDED;
    
    /**
     * التحقق من حالة النشاط
     */
    fun isActive(): Boolean = this == BOUND || this == EXPANDED
    
    /**
     * التحقق من حالة الانتظار
     */
    fun isWaiting(): Boolean = this == QUEUED
    
    /**
     * التحقق من حالة التوسيع
     */
    fun isExpanded(): Boolean = this == EXPANDED
}
