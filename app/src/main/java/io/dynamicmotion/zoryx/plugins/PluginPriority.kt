package io.dynamicmotion.zoryx.plugins

/**
 * أولويات الـ Plugins
 * تحدد ترتيب ظهور الـ Plugins في الطابور
 * 
 * كل Plugin له أولوية تحدد متى يظهر مقارنة بـ Plugins الأخرى:
 * - HIGH: يظهر فوراً حتى لو كان هناك plugin آخر (مثل الموسيقى)
 * - NORMAL: ينتظر دوره حسب ترتيب الوصول (مثل الإشعارات)
 * - LOW: يظهر فقط عندما لا يكون هناك plugins أخرى (مثل البطارية)
 */
enum class PluginPriority(val order: Int) {
    /**
     * أولوية عالية - يظهر فوراً
     * مثال: MediaSession (الموسيقى تعمل)
     */
    HIGH(1),
    
    /**
     * أولوية طبيعية - ينتظر دوره
     * مثال: Notifications (إشعارات جديدة)
     */
    NORMAL(2),
    
    /**
     * أولوية منخفضة - يظهر عندما لا يكون هناك شيء آخر
     * مثال: Battery (الشحن يعمل)
     */
    LOW(3);
    
    /**
     * مقارنة الأولويات
     * القيمة الأقل = أولوية أعلى
     */
    fun isHigherThan(other: PluginPriority): Boolean {
        return this.order < other.order
    }
    
    fun isLowerThan(other: PluginPriority): Boolean {
        return this.order > other.order
    }
}
