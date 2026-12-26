// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.res.AssetManager
import java.io.IOException

/** Read-only two-word contexts. No typed text or personalised state is kept here. */
internal class EnglishNextWords(private val rows: List<String>) {
    fun suggest(context: NgramContext): List<String> {
        val latest = key(context.getNthPrevWord(1)) ?: return emptyList()
        val earlier = key(context.getNthPrevWord(2))
        val exact = if (earlier == null) emptyList() else lookup("$earlier $latest")
        return if (exact.size == 3) exact else (exact + lookup(latest)).distinct().take(3)
    }

    /** Evidence for a missing space, from the same local data as next-word suggestions. */
    fun containsPair(pair: String): Boolean {
        val space = pair.indexOf(' ')
        if (space <= 0 || space == pair.lastIndex || space != pair.lastIndexOf(' ')) return false
        val first = pair.substring(0, space).lowercase()
        val second = pair.substring(space + 1).lowercase()
        return lookup("$first $second").isNotEmpty() || lookup(first).any { it.equals(second, true) }
    }

    private fun key(word: CharSequence?): String? {
        if (word == null || word.length !in 1..22) return null
        val key = word.toString().lowercase().replace('’', '\'')
        return key.takeIf { it.all { c -> c in 'a'..'z' || c == '\'' } }
    }

    private fun lookup(context: String): List<String> {
        // A tab sorts before the payload. Its insertion point is the only possible match.
        val prefix = "$context\t"
        val row = rows.getOrNull(rows.binarySearch(prefix).inv()) ?: return emptyList()
        return if (row.startsWith(prefix)) row.substring(prefix.length).split(' ') else emptyList()
    }

    companion object {
        fun load(assets: AssetManager): EnglishNextWords? = try {
            assets.open("predictions/en.tsv").bufferedReader(Charsets.US_ASCII).use {
                EnglishNextWords(it.readLines())
            }
        } catch (_: IOException) {
            null // Ordinary dictionaries still work without the optional table.
        }
    }
}
