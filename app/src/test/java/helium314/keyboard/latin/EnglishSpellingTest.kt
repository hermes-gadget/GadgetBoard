// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse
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

    @Test fun usersChooseBetweenRealWords() {
        assertEquals(listOf("there", "they're"), EnglishSpelling.alternatives("Their"))
        assertTrue(EnglishSpelling.preserveSpelling("you’re", "your"))
        assertTrue(EnglishSpelling.preserveSpelling("to", "too"))
        assertFalse(EnglishSpelling.preserveSpelling("thier", "their"))
    }

    @Test fun regionalPreferencesDoNotRewriteValidVariants() {
        for ((uk, us) in listOf("colour" to "color", "favour" to "favor", "catalogue" to "catalog",
            "theatre" to "theater", "analyse" to "analyze", "travelled" to "traveled",
            "organise" to "organize", "defence" to "defense")) {
            assertTrue(EnglishSpelling.preserveSpelling(uk, us))
            assertTrue(EnglishSpelling.preserveSpelling(us, uk))
        }
        assertFalse(EnglishSpelling.preserveSpelling("untill", "until"))
        assertFalse(EnglishSpelling.preserveSpelling("freind", "friend"))
    }

    @Test fun codeAndAddressesAreProtectedOnlyForTheCurrentToken() {
        for (token in listOf("dev@some.teh", "foo_teh", "https://teh", "#teh", "pkg.teh", "a=teh")) {
            assertTrue(EnglishSpelling.isLiteral("teh", token, token.length))
            assertFalse(EnglishSpelling.isLiteral("teh", "$token teh", token.length + 4))
        }
        assertTrue(EnglishSpelling.isLiteral("someName", null, 0))
        assertFalse(EnglishSpelling.isLiteral("Teh", null, 0))
        assertFalse(EnglishSpelling.isLiteral("don't", null, 0))
    }

    @Test fun leavesAmbiguousOrNonWordInputAlone() {
        assertNull(EnglishSpelling.correction("stopp", listOf("stop", "stoop")))
        for (typed in listOf("TEH", "teH", "teh2", "teh@example.org", "teh.com", "", "it's",
                "receive", "tomorrow", "their", "there", "weird", "definitely", "hello")) {
            assertNull(EnglishSpelling.correction(typed, listOf(typed)), typed)
        }
    }
}
