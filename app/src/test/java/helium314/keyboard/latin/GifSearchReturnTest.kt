// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GifSearchReturnTest {
    private val editor = EmojiSearchReturn.Editor("chat", 7, "message", 1, 4, 4)
    private val selected = GifSearchReturn.Result("/cache/gifs/cat.gif")
    private val handoff = GifSearchReturn().apply { begin(10, editor) }

    @Test fun resultBeforeInputConnectionIsDeliveredOnce() {
        assertTrue(handoff.receive(10, selected))
        assertFalse(handoff.receive(10, selected))
        assertNull(handoff.take(null))
        assertEquals(selected, handoff.take(editor))
        assertNull(handoff.take(editor))
        assertFalse(handoff.receive(10, selected))
    }

    @Test fun inputConnectionBeforeResultAlsoWorks() {
        assertNull(handoff.take(editor))
        assertTrue(handoff.receive(10, selected))
        assertEquals(selected, handoff.take(editor))
        assertFalse(handoff.active)
    }

    @Test fun neverReplayAnOldChoiceInAnotherFieldOrAtANewCursor() {
        for (changed in listOf(editor.copy(packageName = "other"), editor.copy(fieldId = 8),
            editor.copy(fieldName = "password"), editor.copy(inputType = 129),
            editor.copy(start = 3), editor.copy(end = 5))) {
            handoff.begin(11, editor)
            assertTrue(handoff.receive(11, selected))
            assertNull(handoff.take(changed))
            assertNull(handoff.take(editor))
        }
    }

    @Test fun expireStaleResultsWithoutCancellingANewSearch() {
        assertTrue(handoff.receive(10, selected))
        handoff.expire(10)
        assertNull(handoff.take(editor))
        handoff.begin(12, editor)
        assertFalse(handoff.receive(10, selected))
        val cancelled = GifSearchReturn.Result(null)
        assertTrue(handoff.receive(12, cancelled))
        handoff.expire(10)
        assertEquals(cancelled, handoff.take(editor))
    }
}
