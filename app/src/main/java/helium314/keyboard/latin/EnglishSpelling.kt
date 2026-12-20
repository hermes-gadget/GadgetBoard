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
        listOf("licence", "license"), listOf("stationary", "stationery"), listOf("grey", "gray")
    ).flatMap { group -> group.map { it to (group - it) } }.toMap()

    fun alternatives(word: String): List<String> = choices[word.lowercase().replace('’', '\'')].orEmpty()

    // Short initialisms look like one nearby-key error in a general dictionary.
    private val shorthand = setOf("afaik", "afk", "asap", "brb", "btw", "ffs", "fwiw", "fyi",
        "idk", "iirc", "imho", "imo", "irl", "jk", "lmao", "lmk", "lol", "np", "nvm", "ok",
        "omg", "pls", "rn", "rofl", "smh", "tbf", "tbh", "thx", "tldr", "ttyl", "wfh")

    private val regionalEndings = listOf(
        "ise" to "ize", "ised" to "ized", "ises" to "izes", "ising" to "izing",
        "isation" to "ization", "yse" to "yze", "our" to "or", "ours" to "ors",
        "oured" to "ored", "ouring" to "oring", "ourite" to "orite",
        "ourites" to "orites", "ourful" to "orful", "ogue" to "og",
        "gement" to "gment", "elled" to "eled", "elling" to "eling",
        "eller" to "eler", "ellers" to "elers", "ellor" to "elor", "ellors" to "elors",
        "amme" to "am"
    )

    // Only some families alternate. For example, "travel" can double its L
    // across dialects, but neither "feelling" nor "speling" is a variant.
    private val doubleLRoots = setOf(
        "barrel", "bevel", "cancel", "channel", "chisel", "counsel", "cruel", "dishevel", "drivel",
        "duel", "enamel", "fuel", "funnel", "gravel", "grovel", "hostel", "jewel", "kennel",
        "label", "level", "libel", "marvel", "model", "panel", "parallel", "parcel", "pummel",
        "quarrel", "refuel", "relabel", "remodel", "revel", "shovel", "shrivel", "snorkel",
        "squirrel", "swivel", "towel", "travel", "tunnel", "unravel", "weasel", "yodel"
    )
    private val ourRoots = setOf(
        "arbour", "ardour", "armour", "behaviour", "belabour", "candour", "clamour", "colour",
        "demeanour", "discolour", "disfavour", "dishonour", "enamour", "endeavour", "favour", "fervour", "flavour",
        "glamour", "harbour", "honour", "humour", "labour", "misbehaviour", "misdemeanour",
        "neighbour", "odour", "parlour", "rancour", "rigour", "rumour", "saviour", "savour",
        "splendour", "succour", "tricolour", "tumour", "valour", "vapour", "vigour", "watercolour"
    )

    // A change inside a word is unsafe to generalise to an ending. Use exact
    // spellings for these pairs, including plurals that can take a plain s.
    private val regionalWords = buildMap {
        put("ageing", "aging")
        put("aluminium", "aluminum")
        put("anaemia", "anemia")
        put("cosy", "cozy")
        put("fulfil", "fulfill")
        put("jewellery", "jewelry")
        put("paediatric", "pediatric")
        put("pyjamas", "pajamas")
        put("sceptical", "skeptical")
        put("scepticism", "skepticism")
        put("sulphur", "sulfur")
        for ((uk, us) in listOf(
            "aeroplane" to "airplane", "anaesthetic" to "anesthetic", "defence" to "defense",
            "instalment" to "installment", "offence" to "offense", "pretence" to "pretense",
            "manoeuvre" to "maneuver", "mould" to "mold", "omelette" to "omelet",
            "plough" to "plow", "sceptic" to "skeptic", "yoghurt" to "yogurt"
        )) {
            put(uk, us)
            put(uk + "s", us + "s")
        }
    }

    // Words such as "check" and "tire" can also be verbs in UK English.
    // Preserve deliberate spellings without promoting a noun over a verb.
    private val keepRegional = regionalWords.keys + regionalWords.values + setOf(
        "cheque", "cheques", "check", "checks", "tyre", "tyres", "tire", "tires",
        "kerb", "kerbs", "curb", "curbs", "draught", "draughts", "draft", "drafts",
        "licences", "licenses"
    )

    // A general -re/-er rule would mistake "watre" and "mothre" for UK spellings.
    // Match the actual pairs, including compound units and plurals.
    private val regionalRe = listOf("centre", "metre", "litre", "fibre", "theatre", "calibre",
        "lustre", "sabre", "sceptre", "spectre", "sombre", "meagre", "mitre", "ochre", "saltpetre")

    private fun hasReVariant(uk: String, us: String): Boolean {
        if (uk.length != us.length) return false
        val plural = uk.endsWith("res") && us.endsWith("ers")
        val count = if (plural) 3 else 2
        if (!plural && !(uk.endsWith("re") && us.endsWith("er"))) return false
        if (!uk.regionMatches(0, us, 0, uk.length - count)) return false
        val stem = if (plural) uk.dropLast(1) else uk
        return regionalRe.any { stem.endsWith(it) }
    }

    private fun isRegionalPair(british: String, american: String, namedOnly: Boolean = false): Boolean {
        if (regionalWords[british] == american || hasReVariant(british, american)) return true
        return regionalEndings.any { (uk, us) ->
            val prefix = british.length - uk.length
            prefix >= 2 && prefix == american.length - us.length &&
                british.endsWith(uk) && american.endsWith(us) &&
                british.regionMatches(0, american, 0, prefix) && when {
                    uk.startsWith("ell") -> british.substring(0, prefix + 2) in doubleLRoots
                    uk.startsWith("our") -> british.substring(0, prefix + 3) in ourRoots
                    else -> !namedOnly
                }
        }
    }

    /** Only break a tie between two dictionary corrections for the same nonword. */
    fun prefersVariant(country: String, typed: String, first: String, other: String,
                       namedOnly: Boolean = false): Boolean {
        if (typed.length < 4 || first.length < 4 || other.length < 4 ||
            first.equals(typed, true) || other.equals(typed, true)) return false
        return when (country) {
            "GB" -> isRegionalPair(other.lowercase(), first.lowercase(), namedOnly)
            "US" -> isRegionalPair(first.lowercase(), other.lowercase(), namedOnly)
            else -> false
        }
    }

    fun preserveSpelling(typed: String, suggestion: String, previous: CharSequence? = null): Boolean {
        if (typed.isEmpty()) return false
        if (typed.length <= 5 && typed.lowercase() in shorthand) return true
        // Don't turn informal words like "ok" or "us" into all-caps abbreviations.
        if (typed.equals(suggestion, true)) return typed.length > 1 &&
            typed.any { it.isLowerCase() } && suggestion.all { it.isUpperCase() }
        if (alternatives(typed).isNotEmpty()) return true
        // The English dictionary forces contractions even in "feel ill", "my ID"
        // and "she lets". Keep the contraction on the strip in these contexts.
        if (previous != null && typed.length in 2..4 && ('\'' in suggestion || '’' in suggestion)) {
            val before = previous.toString().lowercase()
            when (typed.lowercase()) {
                "ill" -> if (before in illContexts) return true
                "id" -> if (before in idContexts) return true
                "lets" -> if (before in letsContexts) return true
            }
        }
        if (typed.length < 4) return false
        val a = typed.lowercase()
        if (a in keepRegional) return true
        val b = suggestion.lowercase()
        return isRegionalPair(a, b) || isRegionalPair(b, a)
    }

    private val illContexts = setOf("feel", "feels", "felt", "feeling", "fall", "fell", "fallen",
        "am", "are", "is", "was", "were", "been", "very", "quite", "still", "seriously", "mentally")
    private val idContexts = setOf("an", "the", "my", "your", "his", "her", "our", "their",
        "photo", "valid", "user", "order", "booking", "reference", "show")
    private val letsContexts = setOf("he", "she", "it", "this", "that", "who", "which")

    // Exact spellings accepted by both British spelling dictionaries. These words have
    // no frequency or touch score, so they must never be proposed as replacements.
    fun additionalBritishWord(typed: String, locale: java.util.Locale, words: List<String>?): Boolean =
        typed.length in 6..30 && locale.language == "en" && locale.country == "GB" &&
            words != null && words.binarySearch(typed.lowercase()) >= 0

    // An inserted 's can turn part of a single word into a made-up possessive.
    // Keep common contractions available when a space and an apostrophe are both absent.
    private val contractedS = setOf("it's", "he's", "she's", "that's", "there's", "here's", "let's",
        "what's", "who's", "where's", "when's", "how's", "why's")
    private val contractionEndings = setOf("m", "re", "ve", "ll", "d")

    fun speculativeSplit(typed: String, suggestion: String): Boolean {
        if (' ' !in suggestion) return false
        val input = typed.replace('’', '\'')
        var pair = suggestion.replace('’', '\'')
        if ('\'' in pair && '\'' !in input) {
            for (piece in pair.lowercase().split(' ')) {
                if ('\'' !in piece) continue
                if (piece !in contractedS && !piece.endsWith("n't") &&
                    piece.substringAfter('\'') !in contractionEndings) return true
            }
            pair = pair.replace("'", "")
        }
        val space = pair.indexOf(' ')
        if (space != pair.lastIndexOf(' ')) return true
        val letters = pair.removeRange(space, space + 1)
        if (letters.equals(input, true)) return false
        return space !in input.indices || input[space] !in "cvbnm" ||
            !letters.equals(input.removeRange(space, space + 1), true)
    }

    /** A manually shifted initial inside a sentence often marks a name or place. */
    fun manualName(typed: String, text: CharSequence?, cursor: Int): Boolean {
        if (text == null || cursor !in typed.length..text.length || typed.length < 2 ||
            !typed.first().isUpperCase() || !typed[1].isLowerCase()) return false
        val start = cursor - typed.length
        if (!text.regionMatches(start, typed, 0, typed.length)) return false
        var i = start - 1
        if (i < 0 || text[i] != ' ') return false
        while (i >= 0 && text[i] == ' ') i--
        return i >= 0 && (text[i].isLetterOrDigit() || text[i] == ',' || text[i] == ':')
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
            if (beforeCursor[end - 1].isDigit() || beforeCursor[end - 1] in "@_/#=\\") return true
            end--
        }
        val token = beforeCursor.subSequence(end, cursor).toString()
        return token.contains("://") || token.indexOf('.') in 1 until token.lastIndex
    }

    // A one-off rejection should preserve the current edit without teaching
    // a recurring typo. Explicit entries in My words still take priority.
    @JvmStatic
    fun isCommonMisspelling(word: String) = word.lowercase() in irregular

    // Only promote an unambiguous alternative from the dictionary's safe shortlist.
    fun correction(typed: String, candidates: List<String>, phrases: EnglishNextWords? = null): String? {
        if (typed.length !in 3..32 || typed.drop(1).any { it !in 'a'..'z' }
            || typed.first().lowercaseChar() !in 'a'..'z') return null
        val word = typed.lowercase()
        irregular[word]?.let { return it }
        if (word.length >= 4 && phrases != null) {
            candidates.filter { candidate ->
                candidate.length == word.length + 1 && ' ' in candidate &&
                    candidate.replace(" ", "").equals(word, true) && phrases.containsPair(candidate)
            }.distinct().singleOrNull()?.let { return it }
        }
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
