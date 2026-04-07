package io.dynamicmotion.zoryx.core

object Constants {

    object Prefs {
        const val FILE_NAME = "island_prefs"

        object Keys {
            const val ISLAND_X = "island_x"
            const val ISLAND_Y = "island_y"
            const val ISLAND_WIDTH = "island_width"
            const val ISLAND_HEIGHT = "island_height"
        }

        object Defaults {
            const val WIDTH = 126
            const val HEIGHT = 37
            const val X = 0
            const val Y = 0
        }
    }

    object Timing {
        const val DISMISS_DELAY_MS = 4000L
        const val DEBOUNCE_THRESHOLD_MS = 500L
        const val QUEUE_TRANSITION_DELAY_MS = 50L
        // أوقات الرسوم المتحركة
        const val ANIMATION_DURATION_MS = 300
        const val EXPAND_ANIMATION_DURATION_MS = 400
        const val COLLAPSE_ANIMATION_DURATION_MS = 250
    }

    object Icon {
        const val SENDER_SIZE_DP = 50
        const val APP_SIZE_DP = 20
        // أحجام الأيقونات في الحالة الموسعة
        const val SENDER_SIZE_EXPANDED_DP = 50
        const val APP_SIZE_EXPANDED_DP = 24
    }

    object Slider {
        object Range {
            val X_MIN = -500f
            val X_MAX = 500f
            val Y_MIN = -300f
            val Y_MAX = 500f
            val WIDTH_MIN = 50f
            val WIDTH_MAX = 400f
            val HEIGHT_MIN = 20f
            val HEIGHT_MAX = 200f
        }
    }
    
    // ═══════════════════════════════════════════════════════════
    // أحجام الجزيرة (Island Sizes)
    // ═══════════════════════════════════════════════════════════
    
    object Island {
        // الحالة المصغرة (Compact)
        const val COMPACT_WIDTH_DP = 126
        const val COMPACT_HEIGHT_DP = 37
        const val COMPACT_CORNER_RADIUS_DP = 50
        
        // الحالة الموسعة (Expanded)
        // العرض يتكيف مع الشاشة: screenWidth - EXPANDED_MARGIN_DP
        const val EXPANDED_MARGIN_DP = 16  // هامش من عرض الشاشة (8dp من كل جانب) - مطابق للمشروع المرجعي
        const val EXPANDED_WIDTH_DP = 350  // قيمة افتراضية (يُستخدم كfallback)
        const val EXPANDED_HEIGHT_DP = 160
        const val EXPANDED_CORNER_RADIUS_DP = 28
        
        // الحالة الموسعة الكبيرة (للإشعارات الطويلة)
        const val EXPANDED_LARGE_HEIGHT_DP = 200
        
        // المسافات
        const val PADDING_DP = 12
        const val SPACING_DP = 8
        const val ICON_SPACING_DP = 6
    }
    
    // ═══════════════════════════════════════════════════════════
    // اللمس والتفاعل (Touch & Interaction)
    // ═══════════════════════════════════════════════════════════
    
    object Touch {
        const val MIN_SWIPE_DISTANCE_DP = 50
        const val LONG_PRESS_TIMEOUT_MS = 500L
        const val TAP_TIMEOUT_MS = 200L
        const val DOUBLE_TAP_TIMEOUT_MS = 300L
    }
}