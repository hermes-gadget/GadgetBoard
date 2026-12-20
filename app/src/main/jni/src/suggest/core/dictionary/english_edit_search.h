// SPDX-License-Identifier: GPL-3.0-only
#ifndef LATINIME_ENGLISH_EDIT_SEARCH_H
#define LATINIME_ENGLISH_EDIT_SEARCH_H

#include <algorithm>
#include <array>
#include <string>
#include "dictionary/interface/dictionary_structure_with_buffer_policy.h"
#include "dictionary/property/ngram_context.h"
#include "suggest/core/dicnode/dic_node.h"
#include "suggest/core/dicnode/dic_node_utils.h"
#include "suggest/core/dicnode/dic_node_vector.h"
#include "suggest/core/dictionary/dictionary.h"
#include "suggest/core/result/suggestion_results.h"

namespace latinime {

// Bounded weighted Damerau search over the active English trie. This is a second
// source of suggestions for nonwords, independent of key proximity. Costs are
// in hundredths of an ordinary edit. No secondary word list or typed data cache.
class EnglishEditSearch {
    static constexpr int LIMIT = 30;
    static constexpr int EXTRA = 4;
    static_assert(LIMIT + EXTRA < MAX_WORD_LENGTH, "Candidate must fit the dictionary buffer");
    static constexpr int MAX_VISITS = 4500;
    struct Match {
        int score = 0;
        int cost = 0;
        int probability = 0;
        int size = 0;
        int codes[MAX_WORD_LENGTH] = {};
    };

    const DictionaryStructureWithBufferPolicy *const dict;
    const std::string &typed;
    const int n;
    const int budget;
    int visited = 0;
    // Siblings at one depth can reuse the same child storage. The parent
    // remains alive at the preceding depth while its children are visited.
    DicNodeVector levels[LIMIT + EXTRA + 1];
    int costs[LIMIT + EXTRA + 1][LIMIT + 1];
    int candidate[LIMIT + EXTRA + 1] = {};
    std::array<Match, 3> best{};

    static bool vowel(int c) {
        return c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u' || c == 'y';
    }

    static int omission(int c, int previous) {
        if (c == previous) return 27;
        if (c == 'e') return 48;
        if (vowel(c)) return 57;
        if (c == 'r' && vowel(previous)) return 69;
        return c == 'h' || c == 'w' ? 75 : 100;
    }

    static int sound(int c) {
        switch (c) {
            case 'q': case 'c': return 'k';
            case 'i': return 'e'; // Unstressed initial vowels, as in "en-" and "in-".
            case 'z': return 's';
            case 'v': return 'f';
            case 'g': return 'j';
            case 'd': return 't';
            case 'b': return 'p';
            default: return c;
        }
    }

    static int substitution(int a, int b) {
        if (a == b) return 0;
        if (vowel(a) && vowel(b)) {
            if ((a == 'y' && b != 'i' && b != 'e') || (b == 'y' && a != 'i' && a != 'e')) return 65;
            return 43;
        }
        if (sound(a) == sound(b)) return 46;
        return 100;
    }

    // A silent initial letter or a digraph can span two trie edges. Only
    // explore these alternative initial branches when the next edge fits.
    static int initialContinuation(int first, int t) {
        switch (first) {
            case 'k': case 'g': return t == 'n' ? 'n' : 0;
            case 'w': return t == 'r' ? 'r' : 0;
            case 'p': return t == 's' ? 's' : t == 'f' ? 'h' : 0;
            case 't': return t == 'f' ? 'h' : 0;
            case 'r': return t == 'r' ? 'h' : 0;
            default: return 0;
        }
    }

    static bool digraph(int first, int second, int t) {
        return initialContinuation(first, t) == second
                || (first == 'c' && (second == 'k' || second == 'h') && t == 'k')
                || (first == 's' && second == 'c' && t == 's')
                || (first == 'w' && second == 'h' && t == 'w')
                || (first == 'm' && second == 'b' && t == 'm')
                || (first == 'o' && second == 'w' && t == 'o')
                || (first == 'e' && second == 'a' && t == 'e')
                || (first == 'i' && second == 'e' && t == 'y')
                || (first == 'q' && second == 'u' && t == 'k');
    }

    static bool similarPair(int first, int second, int a, int b) {
        return (a == 's' && b == 'h' && second == 'i' &&
                        (first == 'c' || first == 't' || first == 's'))
                || (a == 'e' && b == 'e' && (second == 'i' || second == 'a') && first == 'e')
                || (a == 'k' && b == 'w' && first == 'q' && second == 'u');
    }

    void consider(const DicNode &node, int depth, int cost) {
        const auto a = dict->getWordAttributesInContext(node.getPrevWordIds(), node.getWordId(), nullptr);
        const int p = a.getProbability();
        if (p < 38 || a.isNotAWord() || a.isBlacklisted() || a.isPossiblyOffensive()) return;
        // Cap the influence of frequency so a common word with different
        // sounds doesn't beat a plausible spelling of a less common word.
        const bool sameStart = candidate[2] == typed[1]
                || initialContinuation(candidate[1], typed[0]) == candidate[2];
        const int score = 245000 + std::min(p, 155) * 1100 + std::min(n, 11) * 17100
                + (sameStart ? 16000 : 0) - cost * 1280;
        if (score <= best.back().score) return;
        auto &slot = best.back();
        slot.score = score;
        slot.cost = cost;
        slot.probability = p;
        slot.size = depth;
        std::copy(candidate + 1, candidate + depth + 1, slot.codes);
        for (int i = 2; i > 0 && best[i].score > best[i-1].score; --i)
            std::swap(best[i], best[i-1]);
    }

    void visit(const DicNode &parent, int depth) {
        if (depth > n + EXTRA || visited >= MAX_VISITS) return;
        DicNodeVector &children = levels[depth];
        children.clear();
        DicNodeUtils::getAllChildDicNodes(&parent, dict, &children);
        // Allow more combined errors as the prefix grows. Spending the
        // entire budget on the first few letters can exhaust the visit cap.
        const int limit = std::min(budget, 85 + 20 * depth);
        const int count = children.getSizeAndLock();
        for (int i = 0; i < count; ++i) {
            if (++visited > MAX_VISITS) return;
            const DicNode &node = *children[i];
            const int c = node.getNodeCodePoint();
            if (c < 'a' || c > 'z') continue;
            // The spatial search covers wrong initial keys. Here preserve the
            // initial sound so an uncommon spelling cannot drift to a frequent word.
            if (depth == 1 && sound(c) != sound(typed[0]) && !initialContinuation(c, typed[0])
                    && !(c == 'c' && typed[0] == 's')) continue;
            const int previous = candidate[depth - 1];
            if (depth == 2 && sound(previous) != sound(typed[0])
                    && initialContinuation(previous, typed[0]) != c
                    && !(previous == 'c' && typed[0] == 's' && (c == 'e' || c == 'i' || c == 'y'))) continue;
            candidate[depth] = c;
            const int missing = omission(c, previous);
            int *row = costs[depth];
            const int *prev = costs[depth - 1];
            row[0] = prev[0] + missing;
            int minimum = row[0];
            for (int j = 1; j <= n; ++j) {
                const int t = typed[j - 1], before = j > 1 ? typed[j - 2] : 0;
                int current = std::min(prev[j-1] + substitution(c, t),
                        std::min(prev[j] + missing, row[j-1] + omission(t, before)));
                if (j > 1 && depth > 1 && c == before && previous == t)
                    current = std::min(current, costs[depth-2][j-2] + 52);
                if (depth > 1 && digraph(previous, c, t))
                    current = std::min(current, costs[depth-2][j-1] + 38);
                if (j > 1 && depth > 1 && similarPair(previous, c, before, t))
                    current = std::min(current, costs[depth-2][j-2] + 42);
                if (j > 1 && ((before == 'k' && t == 's') || (before == 'g' && t == 'z')) && c == 'x')
                    current = std::min(current, costs[depth-1][j-2] + 44);
                // Count a sound once, even when the spelling uses several
                // letters. This can be combined with a swap or missing vowel.
                if (j > 1 && before == 's' && t == 'h' && c == 't')
                    current = std::min(current, prev[j-2] + 48);
                if (j > 1 && (before == 'e' || before == 'i') && t == 'e' && c == 'y')
                    current = std::min(current, prev[j-2] + 45);
                if (depth > 1 && j == n && previous == 'e' && c == 'd' && t == 't')
                    current = std::min(current, costs[depth-2][j-1] + 46);
                if (depth >= 3 && candidate[depth-2] == 'i') {
                    if (previous == 'g' && c == 'h' && t == 'i')
                        current = std::min(current, costs[depth-3][j-1] + 42);
                    if (previous == 'o' && c == 'u' && t == 'u')
                        current = std::min(current, costs[depth-3][j-1] + 47);
                }
                // Soft c sounds like s. The vowel can also be mistyped, or
                // either spelling can double the consonant in the same word.
                if (j > 1 && depth > 1 && previous == 'c' && before == 's' &&
                        (c == 'e' || c == 'i' || c == 'y') && vowel(t)) {
                    const int soft = c == t ? 43 : 68;
                    current = std::min(current, costs[depth-2][j-2] + soft);
                    if (j >= 3 && typed[j-3] == 's')
                        current = std::min(current, costs[depth-2][j-3] + soft);
                }
                if (c == 's' && t == 'c' && j < n && depth > 1) {
                    const int cost = typed[j] == 'e' || typed[j] == 'i' || typed[j] == 'y' ? 43 : 75;
                    current = std::min(current, prev[j-1] + cost);
                    if (previous == 's') current = std::min(current, costs[depth-2][j-1] + cost);
                }
                row[j] = current;
                minimum = std::min(minimum, current);
            }
            if (minimum > limit) continue;
            if (depth >= 3 && row[n] <= budget && node.isTerminalDicNode()) consider(node, depth, row[n]);
            if (!node.isLeavingNode() || node.hasChildren()) visit(node, depth + 1);
        }
    }

 public:
    EnglishEditSearch(const DictionaryStructureWithBufferPolicy *dictionary, const std::string &word)
        : dict(dictionary), typed(word), n(word.size()), budget(std::min(340, n * 30 + 28)) {}

    void suggest(WordIdArrayView prev, SuggestionResults *results, const int spatial) {
        if (n < 5 || n > LIMIT) return;
        costs[0][0] = 0;
        for (int i = 1; i <= n; ++i)
            costs[0][i] = costs[0][i-1] + omission(typed[i-1], i > 1 ? typed[i-2] : 0);
        DicNode root;
        DicNodeUtils::initAsRoot(dict, prev, &root);
        visit(root, 1);
        for (const auto &match : best) {
            if (!match.score) break;
            // A single inexpensive edit can recover a less common word (e.g.
            // a missing vowel in "volin"). For a substitution keep a strong
            // touch match ahead of this lower-frequency alternative.
            const bool close = match.cost <= 72 && match.probability >= 70
                    && match.score > spatial + 35000 && spatial < 380000
                    && (match.size != n || spatial < 330000);
            // A less certain answer is still useful on the strip. Do not
            // promote it to an automatic replacement based on sound alone.
            const bool confident = &match == &best[0] && visited < MAX_VISITS
                    && (close || match.probability >= (n < 7 ? 100 : 82))
                    && match.cost <= std::min(285, n * 25 - 20)
                    && match.score - best[1].score >= 30000;
            const int flags = confident ? Dictionary::KIND_FLAG_APPROPRIATE_FOR_AUTOCORRECTION : 0;
            const bool promote = confident && (close || match.cost <= 54 || spatial < 275000
                    || (spatial < 330000 && (n >= 8 || match.probability >= 115)));
            // Preserve the order of the other matches when capping their
            // scores below a strong touch-based result.
            const int ceiling = promote ? 445000 : (spatial >= 210000 ? spatial - 1 : 295000)
                    - (best[0].score - match.score) / 2;
            const int score = std::min(ceiling, match.score + (confident ? 42000 : -42000));
            if (score < 50000) continue;
            results->promoteCorrection(match.codes, match.size, score,
                    Dictionary::KIND_CORRECTION | flags);
        }
    }
};
} // namespace latinime
#endif
