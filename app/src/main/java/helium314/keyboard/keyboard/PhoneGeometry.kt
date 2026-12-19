// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import kotlin.math.roundToInt

/** Normalise the reference portrait keyboard to the active IME width, in pixels. */
internal object PhoneGeometry {
    const val WIDTH = 390f
    const val PITCH = 54f
    const val FACE = 42.5f
    const val SPACE_CENTRE = 99.8f

    fun rows(width: Int, density: Float, available: Int): Int =
        (width * 4 * PITCH / WIDTH).roundToInt().coerceAtLeast((184 * density).roundToInt())
            .coerceAtMost(available)

    const val ACCESSORY_CONTENT_DP = 44f
    const val ACCESSORY_CONTENT_ENLARGED_DP = 48f
    const val GESTURE_CUSHION_DP = 24f

    /** Gesture navigation insets (0–24 dp) sit over the keyboard on edge-to-edge IMEs. */
    private const val OVERLAY_GESTURE_MAX_DP = 40f

    private fun navigationIsOverlayGesture(density: Float, navigation: Int): Boolean =
        navigation < (OVERLAY_GESTURE_MAX_DP * density).roundToInt()

    fun accessoryHeight(width: Int, density: Float, navigation: Int, enlarged: Boolean): Int {
        // Edge-to-edge IME windows (Android 17 gesture navigation) report a 0–24 dp
        // navigation inset even though the gesture bar still sits at the bottom.
        // Give the row a normal content band plus a gesture cushion, so icons stay
        // tappable above the system gesture area instead of being pushed down into it
        // (or inflating to the 72 dp band and lifting the keyboard).
        if (navigationIsOverlayGesture(density, navigation)) {
            val content = if (enlarged) ACCESSORY_CONTENT_ENLARGED_DP else ACCESSORY_CONTENT_DP
            return ((content + GESTURE_CUSHION_DP) * density).roundToInt()
        }
        // A reserved 44–48 dp bar already leaves its own bottom space. With a 48 dp
        // bar, a 360 dp phone only has 24.5 dp below the spacebar; fit the 24 dp icons.
        val minimum = ((if (enlarged) 48 else 26) * density).roundToInt()
        val belowFace = width * (SPACE_CENTRE - FACE / 2) / WIDTH
        return (belowFace - navigation).roundToInt().coerceIn(minimum, (72 * density).roundToInt())
    }

    /** Bottom padding for the gesture bar when the IME window draws edge-to-edge. */
    fun accessoryBottomPadding(density: Float, navigation: Int): Int =
        if (navigationIsOverlayGesture(density, navigation)) (GESTURE_CUSHION_DP * density).roundToInt() else 0
}
