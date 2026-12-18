// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import helium314.keyboard.latin.suggestions.InlineCompletion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InlineCompletionTest {
    @Test fun previewOnlyTheMissingLetters() {
        assertEquals("opter", InlineCompletion.suffix("helic", "helicopter"))
        assertEquals("olate", InlineCompletion.suffix("Choc", "Chocolate"))
    }

    @Test fun noCorrectionsNamesAddressesOrAmbiguousFragments() {
        assertNull(InlineCompletion.suffix("he", "hello"))
        assertNull(InlineCompletion.suffix("the", "the"))
        assertNull(InlineCompletion.suffix("teh", "the"))
        assertNull(InlineCompletion.suffix("your", "you're"))
        assertNull(InlineCompletion.suffix("alex", "Alexandra"))
        assertNull(InlineCompletion.suffix("abc", "abc123"))
        assertNull(InlineCompletion.suffix("www", "www.example.net"))
        assertNull(InlineCompletion.suffix("long", "long enough"))
    }
}
