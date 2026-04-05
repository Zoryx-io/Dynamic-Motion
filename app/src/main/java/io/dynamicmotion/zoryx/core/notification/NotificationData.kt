package io.dynamicmotion.zoryx.core.notification

/**
 * Data class representing notification information.
 */
data class NotificationData(
    val packageName: String,
    val title: String,
    val text: String,
    val senderIconCacheKey: String?,
    val appIconCacheKey: String?,
    val timestamp: Long,
    val priority: Int = Priority.NORMAL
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

    fun withAutoPriority(): NotificationData {
        return copy(priority = Priority.fromPackage(packageName, hasSenderIcon()))
    }
}