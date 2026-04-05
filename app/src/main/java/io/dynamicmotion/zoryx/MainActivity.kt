package io.dynamicmotion.zoryx

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.dynamicmotion.zoryx.core.Constants
import io.dynamicmotion.zoryx.core.notification.NotificationData
import io.dynamicmotion.zoryx.core.notification.NotificationEventBus
import io.dynamicmotion.zoryx.core.preferences.IslandPreferencesImpl
import io.dynamicmotion.zoryx.ui.theme.MyComposeApplicationTheme

class MainActivity : ComponentActivity() {

    private lateinit var preferences: IslandPreferencesImpl

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = IslandPreferencesImpl(this)
        
        setContent {
            MyComposeApplicationTheme {
                Scaffold { padding ->
                    SettingsScreen(
                        modifier = Modifier.padding(padding),
                        preferences = preferences
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    preferences: IslandPreferencesImpl
) {
    val context = LocalContext.current

    var islandX by remember { mutableFloatStateOf(preferences.islandX.toFloat()) }
    var islandY by remember { mutableFloatStateOf(preferences.islandY.toFloat()) }
    var islandWidth by remember { mutableFloatStateOf(preferences.islandWidth.toFloat()) }
    var islandHeight by remember { mutableFloatStateOf(preferences.islandHeight.toFloat()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Zoryx Dynamic Island",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        ) {
            Text("تفعيل Accessibility")
        }

        Button(
            onClick = {
                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        ) {
            Text("تفعيل الإشعارات")
        }

        Button(
            onClick = {
                // Send test notification via Flow
                val testData = NotificationData(
                    packageName = "com.whatsapp",
                    title = "Test",
                    text = "Test Message",
                    senderIconCacheKey = null,
                    appIconCacheKey = null,
                    timestamp = System.currentTimeMillis()
                )
                val emitted = NotificationEventBus.emit(testData)
                android.util.Log.d("MainActivity", "Test notification emitted: $emitted, subscribers: ${NotificationEventBus.subscriberCount()}")
            }
        ) {
            Text("إرسال إشعار تجريبي")
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "مكان الجزيرة",
            style = MaterialTheme.typography.titleMedium
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            Text("الموضع الأفقي (X): ${islandX.toInt()}")
            Slider(
                value = islandX,
                onValueChange = { 
                    islandX = it
                    preferences.islandX = it.toInt()
                },
                valueRange = Constants.Slider.Range.X_MIN..Constants.Slider.Range.X_MAX,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Text("الموضع العمودي (Y): ${islandY.toInt()}")
            Slider(
                value = islandY,
                onValueChange = { 
                    islandY = it
                    preferences.islandY = it.toInt()
                },
                valueRange = Constants.Slider.Range.Y_MIN..Constants.Slider.Range.Y_MAX,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "حجم الجزيرة",
            style = MaterialTheme.typography.titleMedium
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            Text("العرض: ${islandWidth.toInt()} dp")
            Slider(
                value = islandWidth,
                onValueChange = { 
                    islandWidth = it
                    preferences.islandWidth = it.toInt()
                },
                valueRange = Constants.Slider.Range.WIDTH_MIN..Constants.Slider.Range.WIDTH_MAX,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Text("الطول: ${islandHeight.toInt()} dp")
            Slider(
                value = islandHeight,
                onValueChange = { 
                    islandHeight = it
                    preferences.islandHeight = it.toInt()
                },
                valueRange = Constants.Slider.Range.HEIGHT_MIN..Constants.Slider.Range.HEIGHT_MAX,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}