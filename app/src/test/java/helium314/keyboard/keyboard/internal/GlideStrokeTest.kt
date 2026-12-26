// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.internal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.common.InputPointers
import helium314.keyboard.latin.settings.Settings
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class GlideStrokeTest {
    private fun stroke(afterKey: Int = 50): GestureStrokeRecognitionPoints {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.getInstance().loadSettings(context)
        return GestureStrokeRecognitionPoints(0, GestureStrokeRecognitionParams.DEFAULT).apply {
            setKeyboardGeometry(60, 340)
            addDownEventPoint(270, 42, 0, afterKey)
        }
    }

    @Test fun sparseTtoOReachesTheReleaseKeyAfterTyping() {
        for (duration in listOf(155, 315, 550)) {
            val stroke = stroke()
            stroke.addEventPoint(390, 42, duration / 2, true)
            stroke.addEventPoint(451, 42, duration - 37, true)
            assertTrue(stroke.finishStroke(510, 42, duration))
            val points = InputPointers(8)
            stroke.appendAllBatchPoints(points)
            val last = points.pointerSize - 1
            assertEquals(510, points.getXCoordinates()[last])
            assertEquals(duration, points.times[last])
        }
    }

    @Test fun timerCannotDiscardReleaseOrAddItTwice() {
        val stroke = stroke(1200)
        stroke.addEventPoint(505, 42, 275, true)
        stroke.duplicateLastPointWith(335)
        assertTrue(stroke.finishStroke(510, 42, 315))
        val points = InputPointers(8)
        stroke.appendAllBatchPoints(points)
        stroke.appendAllBatchPoints(points)
        assertEquals(4, points.pointerSize)
        assertEquals(510, points.getXCoordinates()[3])
        assertEquals(335, points.times[3])
    }

    @Test fun accidentalTapMotionIsNotAGlide() {
        val stroke = stroke()
        stroke.addEventPoint(281, 41, 20, true)
        assertFalse(stroke.finishStroke(292, 51, 190))
        assertFalse(stroke().finishStroke(510, 42, 20))
        assertFalse(stroke().finishStroke(510, 420, 310))
    }
}
