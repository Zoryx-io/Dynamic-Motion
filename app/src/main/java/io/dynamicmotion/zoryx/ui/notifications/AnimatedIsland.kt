package io.dynamicmotion.zoryx.ui.notifications

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.dynamicmotion.zoryx.core.Constants
import kotlin.math.abs

/**
 * حالة الجزيرة
 */
enum class IslandState {
    COMPACT,    // الحالة المصغرة
    EXPANDING,  // جاري التوسيع
    EXPANDED,   // الحالة الموسعة
    COLLAPSING  // جاري الطي
}

/**
 * جزيرة متحركة تدعم expand/collapse مع إيماءات السحب
 * 
 * @param isExpanded هل الجزيرة في الحالة الموسعة
 * @param onExpand استدعاء عند طلب التوسيع
 * @param onCollapse استدعاء عند طلب الطي
 * @param onClick استدعاء عند النقر
 * @param onLongPress استدعاء عند الضغط الطويل
 * @param onSwipeLeft استدعاء عند السحب لليسار
 * @param onSwipeRight استدعاء عند السحب لليمين
 * @param onSwipeUp استدعاء عند السحب للأعلى (للإغلاق)
 * @param compactContent محتوى الحالة المصغرة
 * @param expandedContent محتوى الحالة الموسعة
 * @param screenWidth عرض الشاشة للحساب التكيفي (يُستخدم في الحالة المصغرة فقط)
 */
@Composable
fun AnimatedIsland(
    isExpanded: Boolean,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onSwipeLeft: () -> Unit = {},
    onSwipeRight: () -> Unit = {},
    onSwipeUp: () -> Unit = {},
    compactContent: @Composable () -> Unit,
    expandedContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    screenWidth: Dp? = null
) {
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    
    // حساب عرض الشاشة للتكيف
    val actualScreenWidth = screenWidth ?: configuration.screenWidthDp.dp
    
    // أحجام الجزيرة المصغرة
    val compactWidth = Constants.Island.COMPACT_WIDTH_DP.dp
    val compactHeight = Constants.Island.COMPACT_HEIGHT_DP.dp
    
    // في الحالة الموسعة، نستخدم fillMaxSize لأن حجم النافذة يُدار بواسطة WindowManager
    // ولا نحتاج لحساب العرض هنا
    
    val compactCornerRadius = Constants.Island.COMPACT_CORNER_RADIUS_DP.dp
    val expandedCornerRadius = Constants.Island.EXPANDED_CORNER_RADIUS_DP.dp
    
    // الرسوم المتحركة
    var animationTarget by remember { mutableStateOf(if (isExpanded) 1f else 0f) }
    
    val progress by animateFloatAsState(
        targetValue = animationTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "island_progress"
    )
    
    // تحديث الهدف عند تغيير الحالة
    LaunchedEffect(isExpanded) {
        animationTarget = if (isExpanded) 1f else 0f
    }
    
    // حساب نصف قطر الزوايا
    val currentCornerRadius = lerp(compactCornerRadius, expandedCornerRadius, progress)
    
    // متغيرات للسحب
    var dragStartY by remember { mutableFloatStateOf(0f) }
    var dragStartX by remember { mutableFloatStateOf(0f) }
    
    // Box الرئيسي مع الرسوم المتحركة والإيماءات
    Box(
        modifier = modifier
            .then(
                if (isExpanded) {
                    // في الحالة الموسعة: نستخدم fillMaxSize لأن حجم النافذة يُدار بواسطة WindowManager
                    Modifier.fillMaxSize()
                } else {
                    // في الحالة المصغرة: نحدد الحجم مباشرة
                    Modifier.width(compactWidth).height(compactHeight)
                }
            )
            .clip(RoundedCornerShape(currentCornerRadius))
            .background(Color.Black)
            .pointerInput(Unit) {
                // اكتشاف السحب
                detectDragGestures(
                    onDragStart = { offset ->
                        dragStartY = offset.y
                        dragStartX = offset.x
                    },
                    onDragEnd = {
                        // لا نفعل شيء هنا - نتعامل مع النقرات بشكل منفصل
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        
                        // حساب المسافة الكلية للسحب
                        val totalDragY = change.position.y - dragStartY
                        val totalDragX = change.position.x - dragStartX
                        
                        // تحويل للأبعاد الفعلية
                        val distanceY = with(density) { abs(totalDragY).toDp() }
                        val distanceX = with(density) { abs(totalDragX).toDp() }
                        
                        // السحب للأعلى (Y سالب) - للإغلاق
                        if (totalDragY < -Constants.Touch.MIN_SWIPE_DISTANCE_DP.dp.value && distanceY > Constants.Touch.MIN_SWIPE_DISTANCE_DP.dp) {
                            if (isExpanded) {
                                onSwipeUp()
                                onCollapse()
                            }
                        }
                        // السحب لليسار
                        else if (totalDragX < -Constants.Touch.MIN_SWIPE_DISTANCE_DP.dp.value && distanceX > Constants.Touch.MIN_SWIPE_DISTANCE_DP.dp) {
                            onSwipeLeft()
                        }
                        // السحب لليمين
                        else if (totalDragX > Constants.Touch.MIN_SWIPE_DISTANCE_DP.dp.value && distanceX > Constants.Touch.MIN_SWIPE_DISTANCE_DP.dp) {
                            onSwipeRight()
                        }
                    }
                )
            }
            .pointerInput(isExpanded) {
                // اكتشاف النقر
                detectTapGestures(
                    onTap = {
                        if (isExpanded) {
                            onClick()
                        } else {
                            onExpand()
                        }
                    },
                    onLongPress = {
                        if (isExpanded) {
                            onCollapse()
                        } else {
                            onLongPress()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // محتوى متحرك
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // تأثير التكبير للانتقال
                    scaleX = 0.95f + (0.05f * progress)
                    scaleY = 0.95f + (0.05f * progress)
                }
        ) {
            // المحتوى المصغر - يظهر فقط في الحالة المصغرة (بناءً على isExpanded وليس progress)
            if (!isExpanded) {
                Box(modifier = Modifier.align(Alignment.Center)) {
                    compactContent()
                }
            }
            
            // المحتوى الموسع - يظهر فقط في الحالة الموسعة (بناءً على isExpanded وليس progress)
            if (isExpanded) {
                Box(modifier = Modifier.fillMaxSize()) {
                    expandedContent()
                }
            }
        }
    }
}

/**
 * دالة مساعدة للتحويل الخطي
 */
private fun lerp(start: Dp, end: Dp, fraction: Float): Dp {
    return start + (end - start) * fraction
}

/**
 * إصدار مبسط للجزيرة المتحركة
 */
@Composable
fun AnimatedNotificationIsland(
    isExpanded: Boolean,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    compactContent: @Composable () -> Unit,
    expandedContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedIsland(
        isExpanded = isExpanded,
        onExpand = onExpand,
        onCollapse = onCollapse,
        onClick = onClick,
        onLongPress = onLongPress,
        compactContent = compactContent,
        expandedContent = expandedContent,
        modifier = modifier
    )
}
