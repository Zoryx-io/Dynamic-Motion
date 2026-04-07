package io.dynamicmotion.zoryx.core.notification

/**
 * Data class representing notification information.
 * Supports both compact and expanded display modes.
 */
data class NotificationData(
    val packageName: String,
    val title: String,
    val text: String,
    val senderIconCacheKey: String?,
    val appIconCacheKey: String?,
    val timestamp: Long,
    val notificationId: Int = 0,  // معرف الإشعار للإزالة
    val notificationKey: String? = null,  // مفتاح الإشعار للإزالة
    val priority: Int = Priority.NORMAL,
    // بيانات إضافية للعرض الموسع
    val appName: String? = null,
    val subText: String? = null,
    val progress: Int = -1,  // -1 means no progress
    val progressMax: Int = 100,
    val isOngoing: Boolean = false,
    val category: String? = null
) {
    object Priority {
        const val LOW = 0
        const val NORMAL = 1
        const val HIGH = 2

        fun fromPackage(packageName: String, hasImage: Boolean): Int {
            return when {
                packageName.contains("whatsapp", ignoreCase = true) ||
                packageName.contains("telegram", ignoreCase = true) ||
                packageName.contains("messenger", ignoreCase = true) ||
                packageName.contains("instagram", ignoreCase = true) -> if (hasImage) HIGH else NORMAL

                packageName.contains("android") ||
                packageName.contains("systemui") -> LOW

                else -> NORMAL
            }
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as NotificationData
        return packageName == other.packageName && timestamp == other.timestamp
    }

    override fun hashCode(): Int = 31 * packageName.hashCode() + timestamp.hashCode()

    fun hasSenderIcon(): Boolean = !senderIconCacheKey.isNullOrEmpty()
    
    fun hasProgress(): Boolean = progress >= 0

    fun withAutoPriority(): NotificationData {
        return copy(priority = Priority.fromPackage(packageName, hasSenderIcon()))
    }
    
    /**
     * تنسيق الوقت للعرض
     */
    fun getFormattedTime(): String {
        val now = System.currentTimeMillis()
        val diff = now - timestamp
        
        return when {
            diff < 60_000 -> "الآن"  // أقل من دقيقة
            diff < 3600_000 -> "${diff / 60_000} د"  // دقائق
            diff < 86400_000 -> "${diff / 3600_000} س"  // ساعات
            else -> "${diff / 86400_000} ي"  // أيام
        }
    }
}

/**
 * حدث إزالة الإشعار
 */
data class NotificationRemovedEvent(
    val notificationId: Int,
    val packageName: String,
    val notificationKey: String?
)