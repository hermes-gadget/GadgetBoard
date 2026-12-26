// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import helium314.keyboard.latin.utils.companionLanguages
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class TypingLanguagesTest {
    private val enabled = listOf(Locale.US, Locale("ru"), Locale.FRANCE, Locale.CANADA_FRENCH,
        Locale.GERMAN, Locale.ITALIAN, Locale.UK)

    @Test fun onlyChooseDistinctCompatibleInstalledLanguages() {
        assertEquals(listOf(Locale.FRANCE, Locale.GERMAN), companionLanguages(Locale.UK, enabled) { true })
        assertEquals(listOf(Locale.US, Locale.ITALIAN), companionLanguages(Locale.FRENCH, enabled) { it != Locale.GERMAN })
        assertEquals(emptyList(), companionLanguages(Locale.UK, enabled) { false })
        assertEquals(emptyList(), companionLanguages(Locale("ru"), enabled) { true })
    }
}
