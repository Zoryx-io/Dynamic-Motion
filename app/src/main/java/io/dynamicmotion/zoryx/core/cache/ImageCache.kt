package io.dynamicmotion.zoryx.core.cache

import android.graphics.Bitmap
import android.util.LruCache

/**
 * LRU cache for notification images.
 * Automatically manages memory by evicting least-recently-used entries.
 * Provides centralized bitmap lifecycle management.
 */
object ImageCache {
    
    // Maximum cache size: ~4MB for images
    private const val MAX_CACHE_SIZE_KB = 4 * 1024
    
    // LRU cache with size-based eviction
    private val cache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(MAX_CACHE_SIZE_KB * 1024) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int {
            // Return size in bytes
            return bitmap.allocationByteCount
        }
        
        override fun entryRemoved(evicted: Boolean, key: String, oldValue: Bitmap, newValue: Bitmap?) {
            // Recycle bitmap when it's removed from cache
            if (evicted && !oldValue.isRecycled) {
                oldValue.recycle()
            }
        }
    }
    
    // Track cached keys for current notification
    private var currentSenderKey: String? = null
    private var currentAppKey: String? = null
    
    /**
     * Stores a bitmap in cache with the given key.
     * Returns the key for reference.
     */
    fun put(key: String, bitmap: Bitmap): String {
        // Remove old entry with same key if exists
        cache.remove(key)
        cache.put(key, bitmap)
        return key
    }
    
    /**
     * Retrieves a bitmap from cache.
     * Returns null if not found or recycled.
     */
    fun get(key: String?): Bitmap? {
        if (key == null) return null
        val bitmap = cache.get(key)
        return if (bitmap != null && !bitmap.isRecycled) bitmap else null
    }
    
    /**
     * Removes a bitmap from cache and recycles it.
     */
    fun remove(key: String?) {
        if (key == null) return
        cache.remove(key)
    }
    
    /**
     * Clears current notification images and recycles them.
     */
    fun clearCurrentNotification() {
        currentSenderKey?.let { cache.remove(it) }
        currentAppKey?.let { cache.remove(it) }
        currentSenderKey = null
        currentAppKey = null
    }
    
    /**
     * Sets the current notification's image keys.
     * Used for lifecycle tracking.
     */
    fun setCurrentNotification(senderKey: String?, appKey: String?) {
        currentSenderKey = senderKey
        currentAppKey = appKey
    }
    
    /**
     * Generates a unique cache key for a sender icon.
     */
    fun generateSenderKey(packageName: String, timestamp: Long): String {
        return "sender_${packageName}_${timestamp}"
    }
    
    /**
     * Generates a unique cache key for an app icon.
     */
    fun generateAppKey(packageName: String): String {
        return "app_${packageName}"
    }
    
    /**
     * Gets current cache stats for debugging.
     */
    fun getStats(): String {
        return "Cache: ${cache.size() / 1024}KB / ${MAX_CACHE_SIZE_KB}KB (${cache.hitCount()} hits, ${cache.missCount()} misses)"
    }
}