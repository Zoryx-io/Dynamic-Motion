package io.dynamicmotion.zoryx.core.notification

import android.util.Log
import io.dynamicmotion.zoryx.core.cache.ImageCache
import java.util.concurrent.PriorityBlockingQueue

/**
 * Thread-safe priority queue for managing multiple notifications.
 * Handles notifications sequentially without visual indicators.
 */
object NotificationQueue {

    private const val TAG = "NotificationQueue"
    private const val MAX_QUEUE_SIZE = 10

    private val queue = PriorityBlockingQueue<NotificationData>(
        11,
        compareByDescending<NotificationData> { it.priority }
            .thenBy { it.timestamp }
    )

    private var currentNotification: NotificationData? = null

    fun enqueue(notification: NotificationData): Boolean {
        synchronized(this) {
            if (currentNotification?.equals(notification) == true) return false
            if (queue.contains(notification)) return false

            if (queue.size >= MAX_QUEUE_SIZE) {
                removeLowestPriority()?.let { cleanupNotification(it) }
            }

            val added = queue.offer(notification)
            if (added) {
                Log.d(TAG, "Enqueued: ${notification.packageName} (size=${queue.size})")
            }
            return added
        }
    }

    fun dequeue(): NotificationData? {
        synchronized(this) {
            val notification = queue.poll()
            if (notification != null) {
                currentNotification = notification
                Log.d(TAG, "Dequeued: ${notification.packageName} (remaining=${queue.size})")
            }
            return notification
        }
    }

    fun completeCurrent(): NotificationData? {
        synchronized(this) {
            currentNotification?.let { cleanupNotification(it) }
            currentNotification = null
            return dequeue()
        }
    }

    fun clearAll() {
        synchronized(this) {
            queue.forEach { cleanupNotification(it) }
            queue.clear()
            currentNotification?.let { cleanupNotification(it) }
            currentNotification = null
            Log.d(TAG, "Queue cleared")
        }
    }

    private fun removeLowestPriority(): NotificationData? {
        if (queue.isEmpty()) return null

        var lowest: NotificationData? = null
        queue.forEach { current ->
            if (lowest == null ||
                current.priority < lowest!!.priority ||
                (current.priority == lowest!!.priority && current.timestamp > lowest!!.timestamp)
            ) {
                lowest = current
            }
        }

        lowest?.let { queue.remove(it) }
        return lowest
    }

    private fun cleanupNotification(notification: NotificationData) {
        ImageCache.remove(notification.senderIconCacheKey)
        ImageCache.remove(notification.appIconCacheKey)
    }

    fun size(): Int = queue.size
    fun isEmpty(): Boolean = queue.isEmpty()
}