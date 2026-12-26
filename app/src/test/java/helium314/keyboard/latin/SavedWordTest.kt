// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import helium314.keyboard.settings.screens.SavedWord
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SavedWordTest {
    private val entry = SavedWord(7, "On my way", "omw", Locale.UK)

    @Test fun matchesPhraseAndShortcut() {
        assertTrue(entry.matches("OMW"))
        assertTrue(entry.matches("my wa"))
        assertFalse(entry.matches("oom"))
    }

    @Test fun onlyOtherEntriesInTheSameLanguageConflict() {
        assertTrue(entry.copy(id = null, word = "  On my way ").conflictsWith(entry))
        assertFalse(entry.copy(shortcut = "onw").conflictsWith(entry))
        assertFalse(entry.copy(id = null, locale = Locale.US).conflictsWith(entry))
    }
}
