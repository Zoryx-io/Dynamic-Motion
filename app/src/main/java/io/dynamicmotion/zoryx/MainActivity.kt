package io.dynamicmotion.zoryx

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    val amoledBlack = Color(0xFF000000)
    val iosBlue = Color(0xFF0A84FF)
    val iosGreen = Color(0xFF32D74B)
    val iosGray = Color(0xFF8E8E93)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(amoledBlack)
    ) {
        // تأثير التوهج الخلفي (Glow Effect)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-150).dp)
                .size(400.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(iosBlue.copy(alpha = 0.12f), Color.Transparent)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            
            // العنوان مع التدرج اللوني المصلح
            Text(
                text = "Dynamic Motion",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp,
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White, iosGray)
                    )
                ),
                fontSize = 32.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // قسم الصلاحيات
            IosSettingsGroup(title = "النظام والصلاحيات") {
                val subscriberCount = NotificationEventBus.subscriberCount()
                val isConnected = subscriberCount > 0
                
                IosSettingsRow(
                    title = "حالة الاتصال",
                    subtitle = if (isConnected) "نشط" else "متوقف",
                    icon = Icons.Rounded.Info,
                    iconBgColor = if (isConnected) iosGreen else Color(0xFFFF453A),
                    showDivider = true,
                    onClick = {}
                )

                IosSettingsRow(
                    title = "إعدادات الوصول",
                    icon = Icons.Rounded.Settings,
                    iconBgColor = iosGray,
                    showDivider = true,
                    onClick = {
                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                )

                IosSettingsRow(
                    title = "صلاحية الإشعارات",
                    icon = Icons.Rounded.Notifications,
                    iconBgColor = Color(0xFFFF9F0A),
                    showDivider = true,
                    onClick = {
                        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                )

                IosSettingsRow(
                    title = "تجربة الجزيرة الآن",
                    icon = Icons.Rounded.PlayArrow,
                    iconBgColor = iosBlue,
                    showDivider = false,
                    onClick = {
                        val testData = NotificationData(
                            packageName = "com.whatsapp",
                            title = "تجربة التصميم",
                            text = "هذا إشعار تجريبي لاختبار التأثيرات",
                            senderIconCacheKey = null,
                            appIconCacheKey = null,
                            timestamp = System.currentTimeMillis()
                        ).withAutoPriority()
                        NotificationEventBus.emit(testData)
                        Toast.makeText(context, "تم إرسال التجربة", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            // قسم الأبعاد
            IosSettingsGroup(title = "أبعاد الجزيرة") {
                IosSliderControl(
                    label = "العرض",
                    value = islandWidth,
                    range = Constants.Slider.Range.WIDTH_MIN..Constants.Slider.Range.WIDTH_MAX,
                    onValueChange = { islandWidth = it },
                    onValueChangeFinished = { preferences.islandWidth = islandWidth.toInt() },
                    showDivider = true
                )

                IosSliderControl(
                    label = "الطول",
                    value = islandHeight,
                    range = Constants.Slider.Range.HEIGHT_MIN..Constants.Slider.Range.HEIGHT_MAX,
                    onValueChange = { islandHeight = it },
                    onValueChangeFinished = { preferences.islandHeight = islandHeight.toInt() },
                    showDivider = false
                )
            }

            // قسم الموضع
            IosSettingsGroup(title = "موضع الشاشة") {
                IosSliderControl(
                    label = "الأفقي (X)",
                    value = islandX,
                    range = Constants.Slider.Range.X_MIN..Constants.Slider.Range.X_MAX,
                    onValueChange = { islandX = it },
                    onValueChangeFinished = { preferences.islandX = islandX.toInt() },
                    showDivider = true
                )

                IosSliderControl(
                    label = "العمودي (Y)",
                    value = islandY,
                    range = Constants.Slider.Range.Y_MIN..Constants.Slider.Range.Y_MAX,
                    onValueChange = { islandY = it },
                    onValueChangeFinished = { preferences.islandY = islandY.toInt() },
                    showDivider = false
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun IosSettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(),
            color = Color(0xFF8E8E93),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 2.dp, shape = RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF1C1C1E))
        ) {
            content()
        }
    }
}

@Composable
fun IosSettingsRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    iconBgColor: Color,
    showDivider: Boolean,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(30.dp).clip(RoundedCornerShape(7.dp)).background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Text(text = title, color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f))
            if (subtitle != null) {
                Text(text = subtitle, color = Color(0xFF8E8E93), fontSize = 17.sp)
            }
        }
        if (showDivider) {
            HorizontalDivider(color = Color(0xFF38383A), thickness = 0.5.dp, modifier = Modifier.padding(start = 62.dp))
        }
    }
}

@Composable
fun IosSliderControl(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    showDivider: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = Color.White, fontSize = 17.sp)
            Text(text = "${value.toInt()}", color = Color(0xFF0A84FF), fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color(0xFF0A84FF),
                inactiveTrackColor = Color(0xFF38383A)
            )
        )
        if (showDivider) {
            HorizontalDivider(color = Color(0xFF38383A), thickness = 0.5.dp, modifier = Modifier.padding(start = 16.dp, top = 8.dp))
        }
    }
}
