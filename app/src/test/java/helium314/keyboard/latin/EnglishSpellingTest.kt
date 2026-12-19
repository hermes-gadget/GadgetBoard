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
        assertTrue(EnglishSpelling.preserveSpelling("ok", "OK"))
        assertTrue(EnglishSpelling.preserveSpelling("Us", "US"))
        assertFalse(EnglishSpelling.preserveSpelling("i", "I"))
        assertEquals(listOf("there", "they're"), EnglishSpelling.alternatives("Their"))
        assertTrue(EnglishSpelling.preserveSpelling("you’re", "your"))
        assertTrue(EnglishSpelling.preserveSpelling("to", "too"))
        assertFalse(EnglishSpelling.preserveSpelling("thier", "their"))
    }

    @Test fun regionalPreferencesDoNotRewriteValidVariants() {
        for ((uk, us) in listOf("colour" to "color", "favour" to "favor", "catalogue" to "catalog",
            "theatre" to "theater", "kilometres" to "kilometers", "centre" to "center",
            "analyse" to "analyze", "travelled" to "traveled",
            "organise" to "organize", "defence" to "defense")) {
            assertTrue(EnglishSpelling.preserveSpelling(uk, us))
            assertTrue(EnglishSpelling.preserveSpelling(us, uk))
        }
        assertFalse(EnglishSpelling.preserveSpelling("untill", "until"))
        assertFalse(EnglishSpelling.preserveSpelling("freind", "friend"))
        assertFalse(EnglishSpelling.preserveSpelling("watre", "water"))
        assertFalse(EnglishSpelling.preserveSpelling("mothers", "mothres"))
    }

    @Test fun keepIrregularRegionalWordsEvenWhenTheDictionaryPrefersSomethingElse() {
        for (word in listOf("yoghurt", "Yoghurts", "yogurt", "aluminium", "aluminum", "jewellery",
            "sceptical", "skeptical", "manoeuvres", "maneuvers", "tyres", "tire", "cheque", "check")) {
            assertTrue(EnglishSpelling.preserveSpelling(word, "other"), word)
        }
        assertFalse(EnglishSpelling.preserveSpelling("yoghrt", "yoghurt"))
        assertFalse(EnglishSpelling.preserveSpelling("alumnium", "aluminium"))
        assertFalse(EnglishSpelling.preserveSpelling("fufil", "fulfil"))
        assertFalse(EnglishSpelling.prefersVariant("GB", "chek", "check", "cheque"))
        assertFalse(EnglishSpelling.prefersVariant("GB", "tiree", "tire", "tyre"))
    }

    @Test fun aSharedEndingAloneDoesNotMakeAnEnglishVariant() {
        for ((typed, correct) in listOf(
            "speling" to "spelling", "feelling" to "feeling", "misspeled" to "misspelled",
            "dweling" to "dwelling", "seler" to "seller", "sciense" to "science",
            "sentense" to "sentence", "experiense" to "experience", "errour" to "error"
        )) {
            assertFalse(EnglishSpelling.preserveSpelling(typed, correct), typed)
            assertFalse(EnglishSpelling.prefersVariant("GB", "other", correct, typed), typed)
        }
        for ((uk, us) in listOf(
            "travellers" to "travelers", "travelling" to "traveling", "labelled" to "labeled",
            "cancelled" to "canceled", "counsellor" to "counselor", "licences" to "licenses",
            "defences" to "defenses", "offence" to "offense",
            "neighbours" to "neighbors", "behaviour" to "behavior", "colourful" to "colorful"
        )) {
            assertTrue(EnglishSpelling.preserveSpelling(uk, us), uk)
            assertTrue(EnglishSpelling.preserveSpelling(us, uk), us)
        }
    }

    @Test fun preferLocalCorrectionsWithoutChangingDeliberateVariants() {
        for ((typo, uk, us) in listOf(Triple("colur", "colour", "color"),
            Triple("Centar", "Centre", "Center"), Triple("favrite", "favourite", "favorite"),
            Triple("yoghrt", "yoghurt", "yogurt"), Triple("aerplanes", "aeroplanes", "airplanes"),
            Triple("scepticl", "sceptical", "skeptical"),
            Triple("analise", "analyse", "analyze"))) {
            assertTrue(EnglishSpelling.prefersVariant("GB", typo, us, uk))
            assertTrue(EnglishSpelling.prefersVariant("US", typo, uk, us))
            assertFalse(EnglishSpelling.prefersVariant("GB", typo, uk, us))
            assertFalse(EnglishSpelling.prefersVariant("GB", us, us, uk))
            assertFalse(EnglishSpelling.prefersVariant("US", uk, uk, us))
            assertTrue(EnglishSpelling.preserveSpelling(uk, us))
            assertTrue(EnglishSpelling.preserveSpelling(us, uk))
        }
        assertFalse(EnglishSpelling.prefersVariant("GB", "watre", "water", "watre"))
        assertFalse(EnglishSpelling.prefersVariant("GB", "stroe", "store", "stour"))
        assertFalse(EnglishSpelling.prefersVariant("CA", "colur", "color", "colour"))
    }

    @Test fun keepNamesInsideSentencesAndCommonShorthand() {
        for (prefix in listOf("Ask ", "Meet  ", "Hello, ", "To: ")) {
            assertTrue(EnglishSpelling.manualName("Orla", prefix + "Orla here", prefix.length + 4))
        }
        for (prefix in listOf("", ". ", "? ", "! ", "\n", "  ")) {
            assertFalse(EnglishSpelling.manualName("Teh", prefix + "Teh", prefix.length + 3))
        }
        assertFalse(EnglishSpelling.manualName("name", "A name", 6))
        assertFalse(EnglishSpelling.manualName("Orla", "A name", 6))
        assertTrue(EnglishSpelling.preserveSpelling("grey", "Greg"))
        assertTrue(EnglishSpelling.preserveSpelling("lol", "mol"))
        assertTrue(EnglishSpelling.preserveSpelling("BRB", "BIB"))
        assertFalse(EnglishSpelling.preserveSpelling("teh", "the"))
    }

    @Test fun codeAndAddressesAreProtectedOnlyForTheCurrentToken() {
        for (token in listOf("dev@some.teh", "foo_teh", "https://teh", "#teh", "pkg.teh", "a=teh", "v2teh")) {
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
