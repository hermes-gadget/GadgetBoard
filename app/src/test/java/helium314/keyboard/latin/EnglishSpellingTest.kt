// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import java.io.File
import java.util.Locale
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

    @Test fun aContractionNeedsToFitThePrecedingWord() {
        assertTrue(EnglishSpelling.preserveSpelling("ill", "I'll", "Feel"))
        assertTrue(EnglishSpelling.preserveSpelling("id", "I'd", "my"))
        assertTrue(EnglishSpelling.preserveSpelling("lets", "let's", "she"))
        assertFalse(EnglishSpelling.preserveSpelling("ill", "I'll", "think"))
        assertFalse(EnglishSpelling.preserveSpelling("id", "I'd", "maybe"))
        assertFalse(EnglishSpelling.preserveSpelling("lets", "let's"))
        assertFalse(EnglishSpelling.preserveSpelling("dont", "don't", "I"))
    }

    @Test fun splitOnlyWhenTheLettersSupportIt() {
        assertFalse(EnglishSpelling.speculativeSplit("Thankyou", "Thank you"))
        assertFalse(EnglishSpelling.speculativeSplit("seebyou", "see you"))
        assertFalse(EnglishSpelling.speculativeSplit("imnot", "I'm not"))
        assertFalse(EnglishSpelling.speculativeSplit("imbnot", "I’m not"))
        assertFalse(EnglishSpelling.speculativeSplit("itsfine", "it's fine"))
        assertFalse(EnglishSpelling.speculativeSplit("wontgo", "won't go"))
        assertFalse(EnglishSpelling.speculativeSplit("Jill’sbag", "Jill's bag"))
        assertTrue(EnglishSpelling.speculativeSplit("jillsbag", "Jill’s bag"))
        assertTrue(EnglishSpelling.speculativeSplit("Jills’bag", "Jill's bag"))
        assertTrue(EnglishSpelling.speculativeSplit("anywon", "any wonky"))
        assertTrue(EnglishSpelling.speculativeSplit("wensday", "Wen's day"))
        assertTrue(EnglishSpelling.speculativeSplit("cantente", "can ten to"))
    }

    @Test fun protectOnlyCompleteBritishSpellingsInTheBritishLayout() {
        val words = File("src/main/assets/spelling/en-GB.txt").readLines(Charsets.US_ASCII)
        assertEquals(words.sorted().distinct(), words)
        val wordPattern = Regex("[a-z]{6,30}")
        assertTrue(words.all(wordPattern::matches))
        for (word in listOf("Comfiest", "overclock", "Sterilisers", "opioids", "serialisable")) {
            assertTrue(EnglishSpelling.additionalBritishWord(word, Locale.UK, words), word)
            assertFalse(EnglishSpelling.additionalBritishWord(word, Locale.US, words), word)
            assertFalse(EnglishSpelling.additionalBritishWord(word, Locale.UK, null), word)
        }
        for (word in listOf("happyest", "dentest", "freindliest", "companys", "churchs",
            "addresss", "freinds", "steriliserss", "serialisabl"))
            assertFalse(EnglishSpelling.additionalBritishWord(word, Locale.UK, words), word)
    }

    @Test fun requireBothASafeCandidateAndEvidenceForThePair() {
        val table = EnglishNextWords(listOf("a bit\tof", "thank\tyou", "we are\tgoing"))
        assertEquals("we are", EnglishSpelling.correction("weare", listOf("were", "we are"), table))
        assertEquals("a bit", EnglishSpelling.correction("Abit", listOf("a bit", "a bit"), table))
        assertEquals("thank you", EnglishSpelling.correction("thankyou", listOf("thank you"), table))
        assertNull(EnglishSpelling.correction("weare", listOf("were"), table))
        assertNull(EnglishSpelling.correction("weare", listOf("we are")))
        assertNull(EnglishSpelling.correction("anywon", listOf("any won"), table))
        assertNull(EnglishSpelling.correction("weare", listOf("wear e"), table))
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

    @Test fun widerScoreGapsRequireANamedRegionalPair() {
        assertTrue(EnglishSpelling.prefersVariant("GB", "colur", "color", "colour", namedOnly = true))
        assertTrue(EnglishSpelling.prefersVariant("US", "travling", "travelling", "traveling", namedOnly = true))
        assertFalse(EnglishSpelling.prefersVariant("GB", "color", "color", "colour", namedOnly = true))
        assertFalse(EnglishSpelling.prefersVariant("GB", "priz", "prize", "prise", namedOnly = true))
        assertFalse(EnglishSpelling.prefersVariant("GB", "chek", "check", "cheque", namedOnly = true))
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
