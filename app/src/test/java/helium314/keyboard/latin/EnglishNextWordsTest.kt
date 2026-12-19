// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@RunWith(RobolectricTestRunner::class)
class EnglishNextWordsTest {
    private fun context(vararg words: String) =
        NgramContext(*words.reversed().map { NgramContext.WordInfo(it) }.toTypedArray())

    @Test fun packagedContextsPrioritiseTheMoreSpecificPhrase() {
        val assets = ApplicationProvider.getApplicationContext<Context>().assets
        val table = assertNotNull(EnglishNextWords.load(assets))
        assertEquals(listOf("for", "have", "can"), table.suggest(context("Thank", "YOU")))
        assertEquals("not", table.suggest(context("I’m")).first())
    }

    @Test fun backoffDropsDuplicatesAndRequiresCompleteWords() {
        val table = EnglishNextWords(listOf("a\tnew", "a bit\tof more", "bit\tmore by"))
        assertEquals(listOf("of", "more", "by"), table.suggest(context("a", "bit")))
        assertEquals(listOf("more", "by"), table.suggest(context("that", "bit")))
        assertEquals(listOf("new"), table.suggest(context("a")))
        assertEquals(emptyList(), table.suggest(context("bi")))
        assertEquals(emptyList(), table.suggest(context("a bit")))
        assertEquals(emptyList(), table.suggest(context("@bit")))
        assertEquals(emptyList(), table.suggest(NgramContext.BEGINNING_OF_SENTENCE))
        assertEquals(emptyList(), table.suggest(NgramContext.EMPTY_PREV_WORDS_INFO))
    }
}
