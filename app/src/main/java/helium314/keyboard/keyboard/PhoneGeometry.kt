// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.content.Context
import android.content.res.Configuration
import helium314.keyboard.latin.settings.Settings
import kotlin.math.roundToInt

/** Keep text, symbol and numeric fields on the same four-row grid. */
internal fun KeyboardId.usesPhoneGeometry(context: Context): Boolean {
    val config = context.resources.configuration
    return config.orientation == Configuration.ORIENTATION_PORTRAIT &&
        config.smallestScreenWidthDp < 600 && config.screenHeightDp >= 600 &&
        !oneHandedModeEnabled && !isSplitLayout && !Settings.getValues().mIsFloatingKeyboard &&
        (element.takesFunctionalKeys || element.isNumberLayout) && !numberRowEnabled
}

/** Normalise the reference portrait keyboard to the active IME width, in pixels. */
internal object PhoneGeometry {
    // Reference pixels. Letter centres are 107 px apart, with a half-key stagger on A–L.
    const val WIDTH = 1080f
    const val PITCH = 164f
    const val FACE = 133f
    const val SIDE_INSET = 5f
    const val HORIZONTAL_GAP = 14f
    const val TOP_PADDING = 24f
    private const val BELOW_KEYS = 176f

    fun rows(width: Int, density: Float, available: Int): Int =
        (width * 4 * PITCH / WIDTH).coerceIn(192 * density, 264 * density)
            .roundToInt().coerceAtMost(available)

    /** The clearance below Space includes Android's own controls. Keep it stable
     * before the caption bar arrives and count space outside the IME only once.
     * Compact layouts only need a minimum cushion for the gesture handle. */
    fun bottomPadding(density: Float, navigation: Int, overlap: Int, phoneWidth: Int): Int {
        val reservedOutside = (navigation - overlap).coerceAtLeast(0)
        val clearance = if (phoneWidth > 0)
            (phoneWidth * BELOW_KEYS / WIDTH).coerceIn(52 * density, 72 * density)
        else 24 * density
        return maxOf(overlap, clearance.roundToInt() - reservedOutside)
    }
}
