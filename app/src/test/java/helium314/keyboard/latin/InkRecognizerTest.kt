// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import helium314.keyboard.latin.tools.InkRecognizer
import helium314.keyboard.latin.tools.InkRecognizer.Point
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InkRecognizerTest {
    private fun line(vararg xy: Int) = xy.toList().chunked(2).map { (x, y) -> Point(x.toFloat(), y.toFloat()) }

    @Test fun independentStrokesAndUnevenSpacing() {
        val strokes = listOf(line(25, 30, 26, 41, 25, 100),
            line(88, 101, 87, 31), line(26, 66, 88, 65))
        val h = InkRecognizer.recognise(strokes)
        assertEquals('H', h.first())
        assertEquals(5, h.distinct().size)
        val moved = strokes.reversed().map { it.reversed().map { p -> Point(p.x * 2 + 37, p.y * 2 - 4) } }
        assertEquals('H', InkRecognizer.recognise(moved).first())
    }

    @Test fun lettersNumbersAndAmbiguity() {
        val samples = mapOf(
            'A' to listOf(line(5, 100, 42, 10, 81, 97), line(15, 67, 68, 68)),
            'L' to listOf(line(8, 8, 9, 88, 64, 88)),
            'X' to listOf(line(5, 6, 89, 90), line(6, 89, 88, 6)),
            '7' to listOf(line(8, 10, 82, 9, 26, 92))
        )
        for ((letter, strokes) in samples) assertTrue(letter in InkRecognizer.recognise(strokes).take(3), "$letter")
        val vertical = InkRecognizer.recognise(listOf(line(20, 9, 20, 93)))
        assertTrue(vertical.containsAll(listOf('1', 'I')))
    }

    @Test fun noAccidentalChoiceForADot() {
        assertTrue(InkRecognizer.recognise(emptyList()).isEmpty())
        assertTrue(InkRecognizer.recognise(listOf(line(42, 7, 42, 7))).isEmpty())
        assertTrue(InkRecognizer.recognise(listOf(listOf(Point(Float.NaN, 0f)))).isEmpty())
    }
}
