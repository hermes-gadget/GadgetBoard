// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import helium314.keyboard.latin.common.ComposedData
import helium314.keyboard.latin.common.InputPointers
import helium314.keyboard.latin.dictionary.EmojiSearchDictionary
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class EmojiSearchTest {
    @Test fun searchWithoutDownloadingADictionary() {
        val gb = EmojiSearchDictionary(RuntimeEnvironment.getApplication(), Locale.UK)
        fun search(query: String) = gb.getSuggestions(ComposedData(InputPointers(1), false, query),
            null, 0, null, 0, 1f, null).sortedByDescending { it.score }.map { it.word }

        assertEquals("🍕", search("PiZzA").first())
        assertTrue("⚽" in search("football").take(3))
        assertTrue("👍" in search("thumb").take(4))
        assertTrue("❤️" in search("heart").take(5))
        assertTrue(search("").isEmpty())
        assertEquals("red heart", gb.getWordProperty("❤", false)?.mShortcutTargets?.first()?.mWord)
        assertFalse(gb.isInDictionary("pizza"))
    }

    @Test fun localizedSearchTerms() {
        val fr = EmojiSearchDictionary(RuntimeEnvironment.getApplication(), Locale.FRANCE)
        assertTrue(fr.getSuggestions(ComposedData(InputPointers(1), false, "chien"),
            null, 0, null, 0, 1f, null).any { it.word == "🐶" })
    }
}
