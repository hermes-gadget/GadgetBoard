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
    private const val CONTROL_BAR_DP = 48f
    private const val GESTURE_CUSHION_DP = 24f

    /** Leave only the part of the controls inside our window clear. When an OEM
     * reports no bottom inset, keep a minimum gap for the gesture handle. */
    fun bottomPadding(density: Float, navigation: Int, overlap: Int): Int {
        val reservedOutside = (navigation - overlap).coerceAtLeast(0)
        return maxOf(overlap, (GESTURE_CUSHION_DP * density).roundToInt() - reservedOutside)
    }

    /** Keep the bottom key faces in place even on the first measurement, when the
     * 48 dp caption bar may not have arrived yet. Let the actions use any spare
     * space above the real system controls. Larger controls take priority. */
    fun accessoryHeight(width: Int, density: Float, navigation: Int, enlarged: Boolean): Int {
        val standardBar = (CONTROL_BAR_DP * density).roundToInt()
        val minimum = ((if (enlarged) 48 else 26) * density).roundToInt()
        val maximum = maxOf(minimum, (ACCESSORY_CONTENT_DP * density).roundToInt())
        val belowFace = (width * (SPACE_CENTRE - FACE / 2) / WIDTH).roundToInt()
            .coerceIn(standardBar + minimum, standardBar + maximum)
        val controls = maxOf(navigation, (GESTURE_CUSHION_DP * density).roundToInt())
        return maxOf(minimum, belowFace - controls)
    }
}
