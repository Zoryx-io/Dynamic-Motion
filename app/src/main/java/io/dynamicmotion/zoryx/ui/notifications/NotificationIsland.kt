package io.dynamicmotion.zoryx.ui.notifications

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
import androidx.compose.runtime.key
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

@Composable
fun NotificationIsland(
    notification: NotificationData,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density

    // Use key to force recomposition only when notification changes
    key(notification.timestamp, notification.packageName) {
        
        // Get bitmaps from cache - instant lookup
        val senderBitmap = remember(notification.senderIconCacheKey) {
            notification.senderIconCacheKey?.let { ImageCache.get(it) }
        }

        val appBitmap = remember(notification.appIconCacheKey) {
            notification.appIconCacheKey?.let { ImageCache.get(it) }
                ?: try {
                    context.packageManager.getApplicationIcon(notification.packageName)
                        ?.let { drawable ->
                            BitmapUtils.drawableToBitmap(drawable, Constants.Icon.APP_SIZE_DP, density, useAlpha = true)
                        }
                } catch (e: Exception) { null }
        }

        DisposableEffect(notification.senderIconCacheKey, notification.appIconCacheKey) {
            ImageCache.setCurrentNotification(
                senderKey = notification.senderIconCacheKey,
                appKey = notification.appIconCacheKey
            )
            onDispose { }
        }

        // iOS-style Dynamic Island layout
        Box(
            modifier = modifier
                .size(width = Constants.Prefs.Defaults.WIDTH.dp, height = Constants.Prefs.Defaults.HEIGHT.dp)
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
                // Sender avatar on LEFT edge
                senderBitmap?.let { bitmap ->
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Sender",
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } ?: appBitmap?.let { bitmap ->
                    // No sender: show app icon on left as placeholder
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "App",
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }

                // Spacer to push app icon to the right
                Box(modifier = Modifier.weight(1f))

                // App icon on RIGHT edge
                appBitmap?.let { bitmap ->
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "App",
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }
    }
}