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

    // These words need meaning, not just a highest-frequency spelling. Keep the
    // user's choice and put alternatives within one tap, including apostrophes.
    private val choices = listOf(
        listOf("there", "their", "they're"), listOf("your", "you're"),
        listOf("its", "it's"), listOf("than", "then"), listOf("where", "were", "we're"),
        listOf("to", "too", "two"), listOf("weather", "whether"),
        listOf("effect", "affect"), listOf("hear", "here"), listOf("lose", "loose"),
        listOf("accept", "except"), listOf("whose", "who's"), listOf("right", "write"),
        listOf("compliment", "complement"), listOf("allowed", "aloud"),
        listOf("practice", "practise"), listOf("advice", "advise"),
        listOf("licence", "license"), listOf("stationary", "stationery")
    ).flatMap { group -> group.map { it to (group - it) } }.toMap()

    fun alternatives(word: String): List<String> = choices[word.lowercase().replace('’', '\'')].orEmpty()

    private val regionalEndings = listOf(
        "ise" to "ize", "ised" to "ized", "ises" to "izes", "ising" to "izing",
        "isation" to "ization", "yse" to "yze", "our" to "or", "ours" to "ors",
        "oured" to "ored", "ouring" to "oring", "ogue" to "og", "re" to "er",
        "res" to "ers", "ence" to "ense", "gement" to "gment", "elled" to "eled",
        "elling" to "eling", "eller" to "eler", "amme" to "am"
    )

    fun preserveSpelling(typed: String, suggestion: String): Boolean {
        if (typed.isEmpty() || typed.equals(suggestion, true)) return false
        if (alternatives(typed).isNotEmpty()) return true
        if (typed.length < 4) return false
        val a = typed.lowercase()
        val b = suggestion.lowercase()
        return regionalEndings.any { (uk, us) ->
            (a.endsWith(uk) && b.endsWith(us) && a.dropLast(uk.length) == b.dropLast(us.length))
                || (a.endsWith(us) && b.endsWith(uk) && a.dropLast(us.length) == b.dropLast(uk.length))
        }
    }

    /** Inspect only the token being composed. An ordinary following word remains eligible. */
    @JvmStatic
    fun isLiteral(typed: String, beforeCursor: CharSequence?, cursor: Int): Boolean {
        if (typed.isEmpty()) return false
        if (typed.indexOf('.') in 1 until typed.lastIndex) return true
        if (typed.any { it.isDigit() || it in "@_/#=\\:" }) return true
        if (typed.drop(1).any { it.isUpperCase() } && typed.any { it.isLowerCase() }) return true
        if (beforeCursor == null || cursor !in 1..beforeCursor.length) return false
        val begin = (cursor - 100).coerceAtLeast(0)
        var end = cursor
        while (end > begin && !beforeCursor[end - 1].isWhitespace()) {
            if (beforeCursor[end - 1] in "@_/#=\\") return true
            end--
        }
        val token = beforeCursor.subSequence(end, cursor).toString()
        return token.contains("://") || token.indexOf('.') in 1 until token.lastIndex
    }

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
