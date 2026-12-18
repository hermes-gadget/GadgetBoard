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
    int costs[MAX_WORD_LENGTH + 1][LIMIT + 1];
    int candidate[MAX_WORD_LENGTH + 1] = {};
    std::array<Match, 3> best{};

    static bool vowel(int c) {
        return c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u' || c == 'y';
    }

    static int omission(int c, int previous) {
        if (c == previous) return 34;
        if (vowel(c)) return 64;
        return c == 'h' || c == 'w' ? 75 : 100;
    }

    static int sound(int c) {
        switch (c) {
            case 'q': case 'c': return 'k';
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
        if (vowel(a) && vowel(b)) return 47;
        if (sound(a) == sound(b)) return 46;
        return 100;
    }

    void consider(const DicNode &node, int depth, int cost) {
        const auto a = dict->getWordAttributesInContext(node.getPrevWordIds(), node.getWordId(), nullptr);
        const int p = a.getProbability();
        if (p < 38 || a.isNotAWord() || a.isBlacklisted() || a.isPossiblyOffensive()) return;
        const int score = 182000 + std::min(p, 200) * 1920
                + std::min(n, 11) * 9400 - cost * 1460;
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
        if (depth > n + 4 || visited >= MAX_VISITS) return;
        DicNodeVector children;
        DicNodeUtils::getAllChildDicNodes(&parent, dict, &children);
        for (int i = 0; i < children.getSizeAndLock(); ++i) {
            if (++visited > MAX_VISITS) return;
            const DicNode &node = *children[i];
            const int c = node.getNodeCodePoint();
            if (c < 'a' || c > 'z') continue;
            // The spatial search covers wrong initial keys. Here preserve the
            // initial sound so an uncommon spelling cannot drift to a frequent word.
            if (depth == 1 && sound(c) != sound(typed[0])) continue;
            const int previous = candidate[depth - 1];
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
                if (depth > 1 && ((previous == 'p' && c == 'h' && t == 'f')
                        || (previous == 'c' && c == 'k' && t == 'k')
                        || (previous == 'q' && c == 'u' && t == 'k')))
                    current = std::min(current, costs[depth-2][j-1] + 38);
                row[j] = current;
                minimum = std::min(minimum, current);
            }
            if (minimum > budget) continue;
            if (depth >= 3 && row[n] <= budget && node.isTerminalDicNode()) consider(node, depth, row[n]);
            if (!node.isLeavingNode() || node.hasChildren()) visit(node, depth + 1);
        }
    }

 public:
    EnglishEditSearch(const DictionaryStructureWithBufferPolicy *dictionary, const std::string &word)
        : dict(dictionary), typed(word), n(word.size()), budget(std::min(245, n * 21 + 23)) {}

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
            // A less certain answer is still useful on the strip. Do not
            // promote it to an automatic replacement based on sound alone.
            const bool confident = &match == &best[0] && visited < MAX_VISITS
                    && match.probability >= 96 && match.cost <= 150
                    && match.score - best[1].score >= 40000;
            const int flags = confident ? Dictionary::KIND_FLAG_APPROPRIATE_FOR_AUTOCORRECTION : 0;
            const bool singleSlip = match.cost <= 54 && confident;
            // Mixed errors help most when the spatial model is unsure. Avoid
            // displacing a good suggestion with a distant, more frequent word.
            const int ceiling = singleSlip ? 440000 : spatial >= 235000 ? spatial - 1 : 300000;
            const int score = std::min(ceiling, match.score - (confident ? 0 : 50000));
            if (score < 50000) continue;
            results->promoteCorrection(match.codes, match.size, score,
                    Dictionary::KIND_CORRECTION | flags);
        }
    }
};
} // namespace latinime
#endif
