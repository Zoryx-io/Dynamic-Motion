package io.dynamicmotion.zoryx.plugins.notification

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.dynamicmotion.zoryx.core.Constants
import io.dynamicmotion.zoryx.core.cache.ImageCache
import io.dynamicmotion.zoryx.core.notification.NotificationData
import io.dynamicmotion.zoryx.core.util.BitmapUtils

/**
 * محتوى Notification Plugin
 * 
 * يعرض الإشعار في شكل Dynamic Island:
 * - أيقونة المرسل على اليسار (إذا وجدت)
 * - أيقونة التطبيق على اليمين
 * - خلفية سوداء مع زوايا دائرية
 * 
 * @param notification الإشعار المراد عرضه (يمكن أن يكون null)
 */
@Composable
fun NotificationPluginContent(
    notification: NotificationData?
) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    
    if (notification == null) {
        // عرض الجزيرة الفارغة
        EmptyIsland()
        return
    }
    
    // استخدام key لإعادة الرسم عند تغيير الإشعار
    androidx.compose.runtime.key(notification.timestamp, notification.packageName) {
        
        // الحصول على الصور من الـ cache
        val senderBitmap = remember(notification.senderIconCacheKey) {
            notification.senderIconCacheKey?.let { ImageCache.get(it) }
        }

        val appBitmap = remember(notification.appIconCacheKey) {
            notification.appIconCacheKey?.let { ImageCache.get(it) }
                ?: try {
                    context.packageManager.getApplicationIcon(notification.packageName)
                        ?.let { drawable ->
                            BitmapUtils.drawableToBitmap(
                                drawable, 
                                Constants.Icon.APP_SIZE_DP, 
                                density, 
                                useAlpha = true
                            )
                        }
                } catch (e: Exception) { null }
        }

        // تحديث الـ cache reference
        DisposableEffect(notification.senderIconCacheKey, notification.appIconCacheKey) {
            ImageCache.setCurrentNotification(
                senderKey = notification.senderIconCacheKey,
                appKey = notification.appIconCacheKey
            )
            onDispose { }
        }

        // تخطيط Dynamic Island
        Box(
            modifier = Modifier
                .size(
                    width = Constants.Prefs.Defaults.WIDTH.dp, 
                    height = Constants.Prefs.Defaults.HEIGHT.dp
                )
                .clip(RoundedCornerShape(50))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // أيقونة المرسل على اليسار
                senderBitmap?.let { bitmap ->
                    SenderAvatar(bitmap = bitmap)
                } ?: appBitmap?.let { bitmap ->
                    // إذا لم توجد أيقونة مرسل، عرض أيقونة التطبيق
                    SenderAvatar(bitmap = bitmap)
                }

                // مسافة فارغة في المنتصف
                Box(modifier = Modifier.weight(1f))

                // أيقونة التطبيق على اليمين
                appBitmap?.let { bitmap ->
                    AppIcon(bitmap = bitmap)
                }
            }
        }
    }
}

/**
 * الجزيرة الفارغة (بدون إشعار)
 */
@Composable
private fun EmptyIsland() {
    Box(
        modifier = Modifier
            .size(
                width = Constants.Prefs.Defaults.WIDTH.dp, 
                height = Constants.Prefs.Defaults.HEIGHT.dp
            )
            .clip(RoundedCornerShape(50))
            .background(Color.Black)
    )
}

/**
 * أيقونة المرسل
 */
@Composable
private fun SenderAvatar(bitmap: Bitmap) {
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "Sender",
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape),
        contentScale = ContentScale.Crop
    )
}

/**
 * أيقونة التطبيق
 */
@Composable
private fun AppIcon(bitmap: Bitmap) {
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "App",
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape),
        contentScale = ContentScale.Crop
    )
}
