// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictionary

import android.content.Context
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.common.ComposedData
import helium314.keyboard.latin.makedict.ProbabilityInfo
import helium314.keyboard.latin.makedict.WeightedString
import helium314.keyboard.latin.makedict.WordProperty
import helium314.keyboard.latin.settings.SettingsValuesForSuggestion
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import java.util.Locale

/** CLDR names and keywords are only loaded when someone searches or requests a description. */
internal class EmojiSearchDictionary(context: Context, locale: Locale) : Dictionary(TYPE_EMOJI, locale) {
    private val assets = context.assets
    private val entries by lazy {
        assets.open("emoji-search/${mLocale.language}.tsv").bufferedReader().useLines { lines ->
            lines.map { line -> Entry(line.substringBefore('\t'), line.substringAfter('\t')) }
                .associateBy { it.emoji.replace("\uFE0F", "") }
        }
    }

    private class Entry(val emoji: String, terms: String) {
        val name = terms.substringBefore('\t')
        // A single string per entry keeps the in-memory index small, even with extra languages.
        private val words = "\t$terms\t".replace(' ', '\t').replace('-', '\t')
        fun relevance(query: String, start: String, exact: String): Int = when {
            name == query -> 600
            name.startsWith("$query ") -> 500
            name.endsWith(" $query") -> 500
            exact in words -> 400
            name.startsWith(query) -> 300
            start in words -> 200
            else -> 0
        }
    }

    override fun isInDictionary(word: String?) = word != null && word.replace("\uFE0F", "") in entries

    override fun getWordProperty(word: String, isBeginningOfSentence: Boolean): WordProperty? {
        val hit = entries[word.replace("\uFE0F", "")] ?: return null
        return WordProperty(word, ProbabilityInfo(1), arrayListOf(WeightedString(hit.name, 1)), null, false, false)
    }

    override fun getSuggestions(
        composedData: ComposedData, ngramContext: NgramContext?, proximityInfoHandle: Long,
        settingsValuesForSuggestion: SettingsValuesForSuggestion?, sessionId: Int,
        weightForLocale: Float, inOutWeightOfLangModelVsSpatialModel: FloatArray?
    ): ArrayList<SuggestedWordInfo> {
        val result = arrayListOf<SuggestedWordInfo>()
        val query = composedData.mTypedWord.trim().lowercase()
        if (query.isBlank() || query.length > 64 || '\t' in query) return result
        val start = "\t$query"
        val exact = "$start\t"
        for (hit in entries.values) {
            val relevance = hit.relevance(query, start, exact)
            if (relevance == 0) continue
            val score = relevance - hit.name.length.coerceAtMost(40)
            result.add(SuggestedWordInfo(hit.emoji, "", score, SuggestedWordInfo.KIND_CORRECTION, this,
                SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE))
        }
        return result
    }

    companion object {
        fun available(context: Context, locale: Locale) =
            context.assets.list("emoji-search")?.contains("${locale.language}.tsv") == true
    }
}
