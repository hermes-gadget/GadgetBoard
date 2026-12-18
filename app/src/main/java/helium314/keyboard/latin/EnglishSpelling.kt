// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

/** A conservative second pass for spelling errors that aren't nearby-key errors. */
internal object EnglishSpelling {
    // Irregular spellings may not survive the native edit-distance cutoff.
    private val irregular = mapOf(
        "accomodate" to "accommodate", "acheive" to "achieve", "adress" to "address",
        "alot" to "a lot", "apparant" to "apparent", "arguement" to "argument",
        "becuase" to "because", "becouse" to "because", "beacuse" to "because",
        "beleive" to "believe", "buisness" to "business", "calender" to "calendar",
        "comming" to "coming", "concious" to "conscious", "definatly" to "definitely",
        "definately" to "definitely", "definetly" to "definitely", "dissapear" to "disappear",
        "embarassed" to "embarrassed", "enviroment" to "environment", "existance" to "existence",
        "experiance" to "experience", "febuary" to "February", "finaly" to "finally",
        "freind" to "friend", "goverment" to "government", "happend" to "happened",
        "immediatly" to "immediately", "independant" to "independent", "intresting" to "interesting",
        "knowlege" to "knowledge", "langauge" to "language", "maintainance" to "maintenance",
        "neccessary" to "necessary", "necesary" to "necessary", "occured" to "occurred",
        "oppurtunity" to "opportunity", "peice" to "piece", "pepole" to "people",
        "probly" to "probably", "proberly" to "probably", "realy" to "really",
        "recieve" to "receive", "recieved" to "received", "reccomend" to "recommend",
        "recomend" to "recommend", "remeber" to "remember", "restaraunt" to "restaurant",
        "seperate" to "separate", "succesful" to "successful", "suprise" to "surprise",
        "teh" to "the", "thier" to "their", "tommorow" to "tomorrow",
        "tomorow" to "tomorrow", "tommorrow" to "tomorrow", "tounge" to "tongue",
        "untill" to "until", "wierd" to "weird", "wich" to "which", "writting" to "writing",
    )

    // Only promote an unambiguous alternative from the dictionary's safe shortlist.
    fun correction(typed: String, candidates: List<String>): String? {
        if (typed.length !in 3..32 || typed.drop(1).any { it !in 'a'..'z' }
            || typed.first().lowercaseChar() !in 'a'..'z') return null
        val word = typed.lowercase()
        irregular[word]?.let { return it }
        if (word.length < 5) return null
        return candidates.distinct().filter { candidate ->
            candidate != word && candidate.all { it in 'a'..'z' } &&
                (isTransposition(word, candidate) || collapse(word) == collapse(candidate))
        }.singleOrNull()
    }

    private fun collapse(word: String) = word.filterIndexed { i, c -> i == 0 || c != word[i - 1] }

    private fun isTransposition(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        val i = a.commonPrefixWith(b).length
        return i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i]
                && a.regionMatches(i + 2, b, i + 2, a.length - i - 2)
    }
}
