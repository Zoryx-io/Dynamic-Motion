package io.dynamicmotion.zoryx.plugins.notification

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.dynamicmotion.zoryx.core.Constants
import io.dynamicmotion.zoryx.core.cache.ImageCache
import io.dynamicmotion.zoryx.core.notification.NotificationData
import io.dynamicmotion.zoryx.core.util.BitmapUtils
import io.dynamicmotion.zoryx.ui.notifications.AnimatedIsland

/**
 * محتوى Notification Plugin
 * 
 * يدعم حالتين:
 * - Compact: عرض مصغر (أيقونة المرسل + أيقونة التطبيق)
 * - Expanded: عرض موسع (صورة كبيرة + عنوان + نص + وقت)
 * 
 * @param notification الإشعار المراد عرضه
 * @param isExpanded هل الجزيرة في الحالة الموسعة
 * @param onExpand استدعاء عند طلب التوسيع
 * @param onCollapse استدعاء عند طلب الطي
 * @param onClick استدعاء عند النقر
 * @param onLongPress استدعاء عند الضغط الطويل
 * @param onSwipeUp استدعاء عند السحب للأعلى (للطي)
 */
@Composable
fun NotificationPluginContent(
    notification: NotificationData?,
    isExpanded: Boolean = false,
    onExpand: () -> Unit = {},
    onCollapse: () -> Unit = {},
    onClick: () -> Unit = {},
    onLongPress: () -> Unit = {},
    onSwipeLeft: () -> Unit = {},
    onSwipeRight: () -> Unit = {},
    onSwipeUp: () -> Unit = {}
) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val configuration = LocalConfiguration.current
    
    // حساب عرض الشاشة للتكيف
    val screenWidth = configuration.screenWidthDp.dp
    
    if (notification == null) {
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
        androidx.compose.runtime.DisposableEffect(notification.senderIconCacheKey, notification.appIconCacheKey) {
            ImageCache.setCurrentNotification(
                senderKey = notification.senderIconCacheKey,
                appKey = notification.appIconCacheKey
            )
            onDispose { }
        }

        // الجزيرة المتحركة
        AnimatedIsland(
            isExpanded = isExpanded,
            onExpand = onExpand,
            onCollapse = onCollapse,
            onClick = onClick,
            onLongPress = onLongPress,
            onSwipeLeft = onSwipeLeft,
            onSwipeRight = onSwipeRight,
            onSwipeUp = onSwipeUp,  // السحب للأعلى للطي
            compactContent = {
                // ═══════════════════════════════════════════════
                // المحتوى المصغر (Compact)
                // ═══════════════════════════════════════════════
                CompactIslandContent(
                    senderBitmap = senderBitmap,
                    appBitmap = appBitmap
                )
            },
            expandedContent = {
                // ═══════════════════════════════════════════════
                // المحتوى الموسع (Expanded)
                // ═══════════════════════════════════════════════
                ExpandedIslandContent(
                    notification = notification,
                    senderBitmap = senderBitmap,
                    appBitmap = appBitmap
                )
            },
            screenWidth = screenWidth  // تمرير عرض الشاشة للتكيف
        )
    }
}

/**
 * الجزيرة الفارغة (بدون إشعار)
 */
@Composable
fun EmptyIsland() {
    Box(
        modifier = Modifier
            .size(
                width = Constants.Island.COMPACT_WIDTH_DP.dp, 
                height = Constants.Island.COMPACT_HEIGHT_DP.dp
            )
            .clip(RoundedCornerShape(Constants.Island.COMPACT_CORNER_RADIUS_DP.dp))
            .background(Color.Black)
    )
}

/**
 * محتوى الجزيرة المصغرة
 */
@Composable
private fun CompactIslandContent(
    senderBitmap: Bitmap?,
    appBitmap: Bitmap?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // أيقونة المرسل على اليسار
        senderBitmap?.let { bitmap ->
            SenderAvatar(bitmap = bitmap, size = 28.dp)
        } ?: appBitmap?.let { bitmap ->
            SenderAvatar(bitmap = bitmap, size = 28.dp)
        }

        // مسافة فارغة في المنتصف
        Box(modifier = Modifier.weight(1f))

        // أيقونة التطبيق على اليمين
        appBitmap?.let { bitmap ->
            AppIcon(bitmap = bitmap, size = 20.dp)
        }
    }
}

/**
 * محتوى الجزيرة الموسعة
 */
@Composable
private fun ExpandedIslandContent(
    notification: NotificationData,
    senderBitmap: Bitmap?,
    appBitmap: Bitmap?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Constants.Island.PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(Constants.Island.SPACING_DP.dp)
    ) {
        // الصف العلوي: الصورة + اسم التطبيق + الوقت
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // صورة المرسل (كبيرة)
            senderBitmap?.let { bitmap ->
                SenderAvatar(bitmap = bitmap, size = Constants.Icon.SENDER_SIZE_EXPANDED_DP.dp)
            } ?: appBitmap?.let { bitmap ->
                SenderAvatar(bitmap = bitmap, size = Constants.Icon.SENDER_SIZE_EXPANDED_DP.dp)
            }
            
            Spacer(modifier = Modifier.width(Constants.Island.ICON_SPACING_DP.dp))
            
            // معلومات التطبيق والوقت
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                // اسم التطبيق
                BasicText(
                    text = notification.appName ?: notification.packageName.substringAfterLast("."),
                    style = TextStyle(
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                
                // الوقت
                BasicText(
                    text = notification.getFormattedTime(),
                    style = TextStyle(
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 10.sp
                    )
                )
            }
            
            // أيقونة التطبيق صغيرة
            appBitmap?.let { bitmap ->
                AppIcon(bitmap = bitmap, size = Constants.Icon.APP_SIZE_EXPANDED_DP.dp)
            }
        }
        
        // العنوان
        if (notification.title.isNotEmpty()) {
            BasicText(
                text = notification.title,
                style = TextStyle(
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
        
        // النص
        if (notification.text.isNotEmpty()) {
            BasicText(
                text = notification.text,
                style = TextStyle(
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal
                ),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
        
        // شريط التقدم (إذا وجد)
        if (notification.hasProgress()) {
            ProgressIndicator(
                progress = notification.progress.toFloat() / notification.progressMax,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * أيقونة المرسل
 */
@Composable
private fun SenderAvatar(bitmap: Bitmap, size: androidx.compose.ui.unit.Dp) {
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "Sender",
        modifier = Modifier
            .size(size)
            .clip(CircleShape),
        contentScale = ContentScale.Crop
    )
}

/**
 * أيقونة التطبيق
 */
@Composable
private fun AppIcon(bitmap: Bitmap, size: androidx.compose.ui.unit.Dp) {
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "App",
        modifier = Modifier
            .size(size)
            .clip(CircleShape),
        contentScale = ContentScale.Crop
    )
}

/**
 * شريط التقدم
 */
@Composable
private fun ProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.2f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.8f))
        )
    }
}
