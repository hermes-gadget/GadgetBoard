// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PhoneGeometryTest {
    @Test fun referenceSizeAtThreeDensities() {
        for (density in listOf(1, 2, 3)) {
            val width = 390 * density
            val rows = PhoneGeometry.rows(width, density.toFloat(), 220 * density)
            assertEquals(216 * density, rows)
            for (nav in listOf(44, 48)) {
                val actions = PhoneGeometry.accessoryHeight(width, density.toFloat(), nav*density, false)
                val space = actions.toFloat()/density + nav + PhoneGeometry.FACE/2
                assertTrue(abs(space - 99.8f) < 3.9f)
            }
        }
    }

    @Test fun firstFrameBeforeCaptionIsReportedMatchesFinalPosition() {
        for ((width, density) in listOf(360 to 1f, 390 to 1f, 1080 to 2.75f, 1290 to 3f)) {
            for (enlarged in listOf(false, true)) {
                val bar = (48 * density).toInt()
                val finalHeight = bar + PhoneGeometry.accessoryHeight(width, density, bar, enlarged)
                for (navDp in listOf(0, 16, 24, 32, 44, 48)) {
                    val nav = (navDp * density).toInt()
                    for (overlap in listOf(0, nav / 2, nav)) {
                        val padding = PhoneGeometry.bottomPadding(density, nav, overlap)
                        val actions = PhoneGeometry.accessoryHeight(width, density, nav, enlarged)
                        assertEquals(finalHeight, nav - overlap + padding + actions)
                        assertTrue(padding >= overlap)
                    }
                }
            }
        }
        assertEquals(24, PhoneGeometry.bottomPadding(1f, 0, 0))
        assertEquals(0, PhoneGeometry.bottomPadding(1f, 24, 0))
        assertEquals(26, PhoneGeometry.accessoryHeight(390, 1f, 72, false))
        assertEquals(48, PhoneGeometry.accessoryHeight(390, 1f, 72, true))
    }

    @Test fun sameKeyHeightWithReservedAndOverlaidSystemControls() {
        for (density in listOf(1f, 2.75f, 3f)) {
            val bar = (48 * density).toInt()
            val half = (24 * density).toInt()
            for (overlap in listOf(0, half, bar)) {
                // Android 14 reserves all 48 dp outside the view. Android 17 draws its
                // caption or navigation buttons inside, including on compact layouts.
                val outside = bar - overlap
                val padding = PhoneGeometry.bottomPadding(density, bar, overlap)
                assertEquals(overlap, padding)
                assertEquals(bar, outside + padding)
                val actions = PhoneGeometry.accessoryHeight((390 * density).toInt(), density, bar, false)
                val spaceCentre = (actions + padding + outside) / density + PhoneGeometry.FACE / 2
                assertTrue(abs(spaceCentre - PhoneGeometry.SPACE_CENTRE) < 1f)
            }
            assertEquals(bar, PhoneGeometry.bottomPadding(density, half, bar))
        }
    }

    @Test fun respectsScreenAndAccessibilityConstraints() {
        assertEquals(160, PhoneGeometry.rows(430, 1f, 160))
        assertEquals(199, PhoneGeometry.rows(360, 1f, 212))
        assertEquals(48, PhoneGeometry.accessoryHeight(390, 1f, 48, true))
        for (width in listOf(360, 390, 430)) {
            for (nav in listOf(44, 48)) {
                val height = PhoneGeometry.accessoryHeight(width, 1f, nav, false)
                val centre = (height + nav) * PhoneGeometry.WIDTH / width + PhoneGeometry.FACE / 2
                assertTrue(abs(centre - PhoneGeometry.SPACE_CENTRE) < 3.9f)
                assertTrue(height >= 26)
            }
        }
    }
}
