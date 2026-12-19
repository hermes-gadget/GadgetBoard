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
            for (nav in listOf(24, 44, 48)) {
                val actions = PhoneGeometry.accessoryHeight(width, density.toFloat(), nav*density, false)
                val space = actions.toFloat()/density + nav + PhoneGeometry.FACE/2
                assertTrue(abs(space - 99.8f) < 3.9f)
            }
        }
    }

    @Test fun missingNavigationInsetDoesNotInflateTheAccessoryRow() {
        // Edge-to-edge IME windows can report navigation = 0. Keep the row compact (about 31 dp
        // at 390 dp width) rather than filling the whole 72 dp band and raising the keyboard.
        assertEquals(31, PhoneGeometry.accessoryHeight(390, 1f, 0, false))
        assertEquals(92, PhoneGeometry.accessoryHeight(390 * 3, 3f, 0, false))
        assertEquals(48, PhoneGeometry.accessoryHeight(390, 1f, 0, true))
    }

    @Test fun respectsScreenAndAccessibilityConstraints() {
        assertEquals(160, PhoneGeometry.rows(430, 1f, 160))
        assertEquals(199, PhoneGeometry.rows(360, 1f, 212))
        assertEquals(48, PhoneGeometry.accessoryHeight(390, 1f, 48, true))
        for (width in listOf(360, 390, 430)) {
            for (nav in listOf(24, 48)) {
                val height = PhoneGeometry.accessoryHeight(width, 1f, nav, false)
                val centre = (height + nav) * PhoneGeometry.WIDTH / width + PhoneGeometry.FACE / 2
                assertTrue(abs(centre - PhoneGeometry.SPACE_CENTRE) < 3.9f)
                assertTrue(height >= 26)
            }
        }
    }
}
