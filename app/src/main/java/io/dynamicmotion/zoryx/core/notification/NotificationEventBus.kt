package io.dynamicmotion.zoryx.core.notification

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object NotificationEventBus {
    
    private val _notificationFlow = MutableSharedFlow<NotificationData>(
        extraBufferCapacity = 16,
        replay = 0
    )
    
    val notificationFlow: SharedFlow<NotificationData> = _notificationFlow.asSharedFlow()
    
    fun emit(notification: NotificationData): Boolean {
        return _notificationFlow.tryEmit(notification)
    }
    
    fun subscriberCount(): Int = _notificationFlow.subscriptionCount.value
}