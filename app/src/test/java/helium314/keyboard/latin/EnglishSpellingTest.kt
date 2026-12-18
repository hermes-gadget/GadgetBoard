// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EnglishSpellingTest {
    @Test fun restoresIrregularSpellingsEvenWhenMissingFromShortlist() {
        for ((typed, expected) in mapOf(
            "Teh" to "the", "definatly" to "definitely", "becuase" to "because",
            "seperate" to "separate", "recieve" to "receive", "neccessary" to "necessary",
            "freind" to "friend", "tommorow" to "tomorrow", "wierd" to "weird",
        )) assertEquals(expected, EnglishSpelling.correction(typed, emptyList()), typed)
    }

    @Test fun promotesUniqueSwapsAndRepeatedLetters() {
        assertEquals("world", EnglishSpelling.correction("wrold", listOf("word", "world")))
        assertEquals("typing", EnglishSpelling.correction("typign", listOf("tying", "typing")))
        assertEquals("coffee", EnglishSpelling.correction("cofee", listOf("coffee", "cafe")))
        assertEquals("letter", EnglishSpelling.correction("lettter", listOf("let", "letter")))
    }

    @Test fun leavesAmbiguousOrNonWordInputAlone() {
        assertNull(EnglishSpelling.correction("stopp", listOf("stop", "stoop")))
        for (typed in listOf("TEH", "teH", "teh2", "teh@example.org", "teh.com", "", "it's",
                "receive", "tomorrow", "their", "there", "weird", "definitely", "hello")) {
            assertNull(EnglishSpelling.correction(typed, listOf(typed)), typed)
        }
    }
}
