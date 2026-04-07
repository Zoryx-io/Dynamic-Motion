package io.dynamicmotion.zoryx.services

import android.app.Notification
import android.app.Person
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import io.dynamicmotion.zoryx.core.Constants
import io.dynamicmotion.zoryx.core.cache.ImageCache
import io.dynamicmotion.zoryx.core.notification.NotificationData
import io.dynamicmotion.zoryx.core.notification.NotificationEventBus
import io.dynamicmotion.zoryx.core.notification.NotificationRemovedEvent
import io.dynamicmotion.zoryx.core.util.BitmapUtils

class NotiService : NotificationListenerService() {

    companion object {
        private const val TAG = "NotiService"
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "========== NotiService Created! ==========")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val notification = sbn.notification
        
        if (notification.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        
        val notificationPackage = sbn.packageName
        val extras = notification.extras
        
        val title = extras.getString(NotificationCompat.EXTRA_TITLE)?.toString() ?: ""
        val text = extras.getCharSequence(NotificationCompat.EXTRA_TEXT)?.toString() ?: ""
        
        if (title.isEmpty() && text.isEmpty()) return
        
        Log.d(TAG, "========== NOTIFICATION ==========")
        Log.d(TAG, "Package: $notificationPackage")
        Log.d(TAG, "Title: $title")
        Log.d(TAG, "ID: ${sbn.id}, Key: ${sbn.key}")
        
        var senderIconCacheKey: String? = null
        var senderName: String? = null
        
        val density = resources.displayMetrics.density
        
        // ===== METHOD 1: Get sender from EXTRA_MESSAGES =====
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                Log.d(TAG, "EXTRA_MESSAGES count: ${messages?.size}")
                
                if (!messages.isNullOrEmpty()) {
                    val firstMessage = messages.firstOrNull()
                    Log.d(TAG, "First message type: ${firstMessage?.javaClass?.simpleName}")
                    
                    if (firstMessage is Bundle) {
                        val senderPerson = firstMessage.getParcelable<Person>("sender_person")
                            ?: firstMessage.getParcelable<Person>("person")
                        
                        Log.d(TAG, "Sender person: $senderPerson")
                        
                        if (senderPerson != null) {
                            senderName = senderPerson.name?.toString()
                            val icon = senderPerson.icon
                            Log.d(TAG, "Sender name: $senderName, Icon: $icon")
                            
                            if (icon != null) {
                                val drawable = icon.loadDrawable(this)
                                if (drawable != null) {
                                    senderIconCacheKey = storeSenderIcon(
                                        notificationPackage, 
                                        sbn.postTime, 
                                        drawable, 
                                        density
                                    )
                                    Log.d(TAG, "✅ Got SENDER image from EXTRA_MESSAGES!")
                                }
                            }
                        }
                    }
                    
                    // Try Notification.MessagingStyle.Message
                    if (senderIconCacheKey == null && firstMessage is Notification.MessagingStyle.Message) {
                        val person = firstMessage.senderPerson
                        Log.d(TAG, "Message sender: ${person?.name}")
                        
                        person?.icon?.let { icon ->
                            val drawable = icon.loadDrawable(this)
                            if (drawable != null) {
                                senderIconCacheKey = storeSenderIcon(
                                    notificationPackage, 
                                    sbn.postTime, 
                                    drawable, 
                                    density
                                )
                                senderName = person.name?.toString()
                                Log.d(TAG, "✅ Got SENDER from MessagingStyle.Message!")
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error EXTRA_MESSAGES: ${e.message}")
            }
        }
        
        // ===== METHOD 2: EXTRA_MESSAGING_PERSON (skip if "You") =====
        if (senderIconCacheKey == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val person = extras.getParcelable<Person>(Notification.EXTRA_MESSAGING_PERSON)
                
                if (person != null) {
                    val name = person.name?.toString() ?: ""
                    Log.d(TAG, "EXTRA_MESSAGING_PERSON name: $name")
                    
                    if (name.isNotEmpty() && name != "You" && name != "أنت") {
                        person.icon?.let { icon ->
                            val drawable = icon.loadDrawable(this)
                            if (drawable != null) {
                                senderIconCacheKey = storeSenderIcon(
                                    notificationPackage, 
                                    sbn.postTime, 
                                    drawable, 
                                    density
                                )
                                senderName = name
                                Log.d(TAG, "✅ Got from MESSAGING_PERSON: $name")
                            }
                        }
                    } else {
                        Log.d(TAG, "⏭️ Skipping MESSAGING_PERSON (it's 'You')")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error MESSAGING_PERSON: ${e.message}")
            }
        }
        
        // ===== METHOD 3: LargeIcon =====
        if (senderIconCacheKey == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                notification.getLargeIcon()?.let { icon ->
                    val drawable = icon.loadDrawable(this)
                    if (drawable != null) {
                        senderIconCacheKey = storeSenderIcon(
                            notificationPackage, 
                            sbn.postTime, 
                            drawable, 
                            density
                        )
                        Log.d(TAG, "✅ Got from LargeIcon!")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error LargeIcon: ${e.message}")
            }
        }
        
        // ===== METHOD 4: EXTRA_PICTURE =====
        if (senderIconCacheKey == null) {
            try {
                val picture = extras.get(NotificationCompat.EXTRA_PICTURE)
                if (picture is Bitmap) {
                    senderIconCacheKey = storeSenderBitmap(notificationPackage, sbn.postTime, picture)
                    Log.d(TAG, "✅ Got from EXTRA_PICTURE!")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error EXTRA_PICTURE: ${e.message}")
            }
        }
        
        // App icon and name
        var appIconCacheKey: String? = null
        var appName: String? = null
        try {
            val iconResId = notification.icon
            if (iconResId != 0) {
                val ctx = createPackageContext(notificationPackage, 0)
                ctx.getDrawable(iconResId)?.let { drawable ->
                    appIconCacheKey = storeAppIcon(notificationPackage, drawable, density)
                }
            }
            
            // استخراج اسم التطبيق
            val appInfo = packageManager.getApplicationInfo(notificationPackage, 0)
            appName = packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            Log.e(TAG, "Error app icon/name: ${e.message}")
        }
        
        // استخراج معلومات إضافية
        val subText = extras.getCharSequence(NotificationCompat.EXTRA_SUB_TEXT)?.toString()
        val progress = extras.getInt(NotificationCompat.EXTRA_PROGRESS, -1)
        val progressMax = extras.getInt(NotificationCompat.EXTRA_PROGRESS_MAX, 100)
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val category = notification.category
        
        Log.d(TAG, "========== FINAL ==========")
        Log.d(TAG, "Sender: $senderName")
        Log.d(TAG, "App: $appName")
        Log.d(TAG, "Cache stats: ${ImageCache.getStats()}")
        
        // Create notification data and emit via Flow
        val notificationData = NotificationData(
            packageName = notificationPackage,
            title = title,
            text = text,
            senderIconCacheKey = senderIconCacheKey,
            appIconCacheKey = appIconCacheKey,
            timestamp = sbn.postTime,
            notificationId = sbn.id,
            notificationKey = sbn.key,
            appName = appName,
            subText = subText,
            progress = progress,
            progressMax = progressMax,
            isOngoing = isOngoing,
            category = category
        ).withAutoPriority()
        
        Log.d(TAG, "========== EMITTING NOTIFICATION ==========")
        Log.d(TAG, "Priority: ${notificationData.priority}")
        Log.d(TAG, "EventBus subscribers: ${NotificationEventBus.subscriberCount()}")
        
        NotificationEventBus.emit(notificationData)
    }
    
    /**
     * Stores sender icon in cache - crops to center square for proper aspect ratio.
     */
    private fun storeSenderIcon(packageName: String, timestamp: Long, drawable: Drawable, density: Float): String {
        val key = ImageCache.generateSenderKey(packageName, timestamp)
        val useAlpha = BitmapUtils.hasTransparency(drawable)
        val bitmap = BitmapUtils.drawableToBitmap(drawable, Constants.Icon.SENDER_SIZE_DP, density, useAlpha)
        ImageCache.put(key, bitmap)
        return key
    }
    
    /**
     * Stores sender bitmap - crops to center square maintaining aspect ratio.
     */
    private fun storeSenderBitmap(packageName: String, timestamp: Long, bitmap: Bitmap): String {
        val key = ImageCache.generateSenderKey(packageName, timestamp)
        val maxSizePx = (Constants.Icon.SENDER_SIZE_DP * resources.displayMetrics.density).toInt()
        
        // Scale and crop to center square - no distortion
        val processedBitmap = BitmapUtils.scaleAndCropCenter(bitmap, maxSizePx)
        ImageCache.put(key, processedBitmap)
        return key
    }
    
    /**
     * Stores app icon in cache.
     */
    private fun storeAppIcon(packageName: String, drawable: Drawable, density: Float): String {
        val key = ImageCache.generateAppKey(packageName)
        val bitmap = BitmapUtils.drawableToBitmap(drawable, Constants.Icon.APP_SIZE_DP, density, useAlpha = true)
        ImageCache.put(key, bitmap)
        return key
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        Log.d(TAG, "========== NOTIFICATION REMOVED ==========")
        Log.d(TAG, "Package: ${sbn.packageName}")
        Log.d(TAG, "ID: ${sbn.id}, Key: ${sbn.key}")
        
        // إرسال حدث الإزالة
        val removalEvent = NotificationRemovedEvent(
            notificationId = sbn.id,
            packageName = sbn.packageName,
            notificationKey = sbn.key
        )
        
        NotificationEventBus.emitRemoval(removalEvent)
    }
    
    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "========== NotiService CONNECTED! ==========")
    }
}