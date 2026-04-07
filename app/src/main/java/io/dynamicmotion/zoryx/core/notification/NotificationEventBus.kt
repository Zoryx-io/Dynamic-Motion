package io.dynamicmotion.zoryx.core.notification

import android.util.Log
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object NotificationEventBus {
    
    private const val TAG = "NotificationEventBus"
    
    private val _notificationFlow = MutableSharedFlow<NotificationData>(
        extraBufferCapacity = 16,
        replay = 0
    )
    
    val notificationFlow: SharedFlow<NotificationData> = _notificationFlow.asSharedFlow()
    
    // Flow لأحداث إزالة الإشعارات
    private val _removalFlow = MutableSharedFlow<NotificationRemovedEvent>(
        extraBufferCapacity = 16,
        replay = 0
    )
    
    val removalFlow: SharedFlow<NotificationRemovedEvent> = _removalFlow.asSharedFlow()
    
    fun emit(notification: NotificationData): Boolean {
        val success = _notificationFlow.tryEmit(notification)
        Log.d(TAG, "Emit notification: ${notification.packageName}, id=${notification.notificationId}, success=$success, subscribers=${subscriberCount()}")
        return success
    }
    
    fun emitRemoval(event: NotificationRemovedEvent): Boolean {
        val success = _removalFlow.tryEmit(event)
        Log.d(TAG, "Emit removal: id=${event.notificationId}, package=${event.packageName}, success=$success")
        return success
    }
    
    fun subscriberCount(): Int = _notificationFlow.subscriptionCount.value
    
    fun removalSubscriberCount(): Int = _removalFlow.subscriptionCount.value
}