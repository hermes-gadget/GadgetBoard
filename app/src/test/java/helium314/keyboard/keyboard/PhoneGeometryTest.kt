// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PhoneGeometryTest {
    @Test fun scalesRowsAndClearanceWithPhoneWidth() {
        for (density in listOf(1f, 1.5f, 2.75f, 3f)) {
            for (dp in listOf(320, 360, 390, 430)) {
                val width = (dp * density).roundToInt()
                assertEquals((width * 656f / 1080).roundToInt(),
                    PhoneGeometry.rows(width, density, (270 * density).roundToInt()))
                assertEquals((width * 176f / 1080).roundToInt(),
                    PhoneGeometry.bottomPadding(density, 0, 0, width))
            }
        }
    }

    @Test fun firstFrameBeforeCaptionIsReportedMatchesFinalPosition() {
        for ((width, density) in listOf(320 to 1f, 360 to 1f, 390 to 1f, 1080 to 2.75f, 1290 to 3f)) {
            val expected = PhoneGeometry.bottomPadding(density, 0, 0, width)
            for (navDp in listOf(0, 16, 24, 32, 44, 48)) {
                val nav = (navDp * density).roundToInt()
                for (overlap in listOf(0, nav / 2, nav)) {
                    // Android may reserve space outside the IME or overlay its controls.
                    val padding = PhoneGeometry.bottomPadding(density, nav, overlap, width)
                    assertEquals(expected, nav - overlap + padding)
                    assertTrue(padding >= overlap)
                }
            }
        }
    }

    @Test fun respectsScreenAndSystemControlBounds() {
        assertEquals(160, PhoneGeometry.rows(430, 1f, 160))
        assertEquals(192, PhoneGeometry.rows(300, 1f, 212))
        assertEquals(264, PhoneGeometry.rows(540, 1f, 340))
        assertEquals(72, PhoneGeometry.bottomPadding(1f, 72, 72, 390))
        assertEquals(0, PhoneGeometry.bottomPadding(1f, 72, 0, 390))
        assertEquals(24, PhoneGeometry.bottomPadding(1f, 0, 0, 0))
        assertEquals(0, PhoneGeometry.bottomPadding(1f, 24, 0, 0))
        assertEquals(48, PhoneGeometry.bottomPadding(1f, 24, 48, 0))
    }
}
