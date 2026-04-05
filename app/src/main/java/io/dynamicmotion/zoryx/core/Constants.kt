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
    }

    object Icon {
        const val SENDER_SIZE_DP = 50
        const val APP_SIZE_DP = 20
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
}