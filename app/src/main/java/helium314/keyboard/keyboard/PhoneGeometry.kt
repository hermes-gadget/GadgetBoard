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

    fun accessoryHeight(width: Int, density: Float, navigation: Int, enlarged: Boolean): Int {
        // With a 48 dp navigation bar, a 360 dp phone only has 24.5 dp
        // below the spacebar. Fit the 24 dp icons and keep their full width.
        // Some IME windows (edge-to-edge Android 17) report no navigation inset even
        // though the gesture area is still there; assuming 48 dp keeps the accessory
        // row compact instead of letting it grow to the full 72 dp band and pushing
        // the whole keyboard up the screen.
        val minimum = ((if (enlarged) 48 else 26) * density).roundToInt()
        val safeNavigation = if (navigation > 0) navigation else (48 * density).roundToInt()
        val belowFace = width * (SPACE_CENTRE - FACE / 2) / WIDTH
        return (belowFace - safeNavigation).roundToInt().coerceIn(minimum, (72 * density).roundToInt())
    }
}
