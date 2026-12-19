// SPDX-License-Identifier: GPL-3.0-only

package helium314.keyboard.latin.dictionary

import helium314.keyboard.latin.utils.ScriptUtils.defaultScript
import helium314.keyboard.latin.utils.ScriptUtils.script
import helium314.keyboard.latin.utils.SubtypeLocaleUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.locale
import java.util.Locale

/** creates the request (string and args) to content resolver to get personal dictionary content */
fun createPersonalDictionaryRequest(locale: Locale, alsoUseMoreRestrictiveLocales: Boolean): Pair<String, Array<String>> {
    val request = StringBuilder("(locale is NULL)")
    if (locale.script() != locale.defaultScript) {
        // non-default script (e.g. sr-Latn / sr__#Latn) -> we want an exact match
        request.append(" or (locale=?)")
        return request.toString() to arrayOf(locale.toString())
    }
    // this really needs to be the locale string, as it interacts with system
    val localeString = if (locale.language == SubtypeLocaleUtils.NO_LANGUAGE)
        "" // If we don't have a locale, use the "all locales" user dictionary.
    else locale.toString()

    // process e.g. "en_US_foo_bar_qux" to ["en", "en_US", "en_US_foo_bar_qux"] and build the request string
    val localeSplit = localeString.split("_", limit = 3)
    var localeSoFar = ""
    val localeStrings = localeSplit.mapTo(mutableListOf()) {
        localeSoFar += if (localeSoFar.isEmpty()) it else "_$it"
        request.append(" or (locale=?)")
        localeSoFar
    }

    if (alsoUseMoreRestrictiveLocales && localeStrings.size < 3) {
        request.append(" or (locale like ?)")
        localeStrings.add("${localeString}_%")
    }

    SubtypeSettings.getSystemLocales().forEach {
        if (it.language != locale.language || localeString == it.toString()) return@forEach
        if (it.country.isNullOrEmpty() || locale.country.isNullOrEmpty() || it.country == locale.country) return@forEach
        if (SubtypeSettings.getEnabledSubtypes(true).any { enabled -> enabled.locale() == it }) return@forEach
        // same language, different (but existing) countries, no subtype specifically for that system locale
        // in that case we also want to use the personal dictionary of that locale (e.g. en_GB dict and en_IE system locale)
        request.append(" or (locale=?)")
        localeStrings.add("${it.language}_${it.country}")
        if (alsoUseMoreRestrictiveLocales) {
            request.append(" or (locale like ?)")
            localeStrings.add("${it.language}_${it.country}_%")
        }
    }
    return request.toString() to localeStrings.toTypedArray()
}
