// SPDX-License-Identifier: GPL-3.0-only
#ifndef LATINIME_ENGLISH_PHONETICS_H
#define LATINIME_ENGLISH_PHONETICS_H

#include <algorithm>
#include <string>
#include <vector>
#include "dictionary/interface/dictionary_structure_with_buffer_policy.h"
#include "dictionary/property/ngram_context.h"
#include "suggest/core/dictionary/dictionary.h"
#include "suggest/core/dictionary/english_edit_search.h"
#include "suggest/core/result/suggestion_results.h"

namespace latinime {

// Search English graphemes which sound alike even when distant on the keyboard.
// Only one group may change. Lookups go to the active dictionary, never a network.
class EnglishPhonetics {
 public:
    static void suggest(const DictionaryStructureWithBufferPolicy *dict,
            const int *input, int size, const NgramContext *context, SuggestionResults *results) {
        if (size < 5 || size > 30) return;
        std::string word;
        for (int i = 0; i < size; ++i) {
            int c = input[i];
            if (i == 0 && c >= 'A' && c <= 'Z') c += 'a' - 'A';
            if (c < 'a' || c > 'z') return;
            word.push_back(c);
        }
        int codes[MAX_WORD_LENGTH];
        std::copy(word.begin(), word.end(), codes);
        if (dict->getWordId(CodePointArrayView(codes, size), false) != NOT_A_WORD_ID) return;

        static constexpr struct { const char *typed; const char *written; } rules[] = {
            {"shun","tion"}, {"sion","tion"}, {"shon","tion"}, {"tion","sion"},
            {"tch","ch"}, {"ch","tch"}, {"sch","sh"}, {"kw","qu"}, {"fone","phone"},
            {"ee","ea"}, {"ea","ee"}, {"ie","ei"}, {"ei","ie"}, {"ay","ai"},
            {"ow","ou"}, {"ou","ow"}, {"ur","er"}, {"er","ur"}, {"oo","u"},
            {"u","oo"}, {"f","ph"}, {"ph","f"}, {"k","ck"}, {"k","c"},
            {"ite","ight"}, {"i","igh"}, {"t","ght"}, {"s","ss"},
            {"able","ible"}, {"ible","able"}, {"ance","ence"}, {"ence","ance"},
            {"ant","ent"}, {"ent","ant"}, {"ary","ery"}, {"ery","ary"},
            {"ed","ead"}, {"or","our"}, {"all","al"}, {"al","all"}
        };
        WordIdArray<MAX_PREV_WORD_COUNT_FOR_N_GRAM> ids;
        const auto prev = context->getPrevWordIds(dict, &ids, true);
        int probes = 0;
        std::vector<int> seen;
        for (const auto &rule : rules) {
            for (size_t pos = word.find(rule.typed); pos != std::string::npos;
                    pos = word.find(rule.typed, pos + 1)) {
                if (++probes > 32) break;
                std::string alternative = word;
                alternative.replace(pos, std::char_traits<char>::length(rule.typed), rule.written);
                std::copy(alternative.begin(), alternative.end(), codes);
                const int id = dict->getWordId(CodePointArrayView(codes, alternative.size()), false);
                if (id == NOT_A_WORD_ID || std::find(seen.begin(), seen.end(), id) != seen.end())
                    continue;
                seen.push_back(id);
                const auto attrs = dict->getWordAttributesInContext(prev, id, nullptr);
                const int p = attrs.getProbability();
                if (p < 48 || attrs.isNotAWord() || attrs.isBlacklisted()
                        || attrs.isPossiblyOffensive()) continue;
                // Retain the spatial model's strong alternatives. A rare match
                // can be picked explicitly but cannot force an automatic change.
                const int score = std::min(510000, 134000 + p * 2050);
                const int flags = p >= 92 ? Dictionary::KIND_FLAG_APPROPRIATE_FOR_AUTOCORRECTION : 0;
                results->promoteCorrection(codes, alternative.size(), score,
                        Dictionary::KIND_CORRECTION | flags);
            }
        }
        // A confident spatial match, exact spelling or dictionary shortcut takes precedence.
        std::vector<int> scores(results->getSuggestionCount());
        results->getSortedScores(scores.data());
        if (scores.empty() || scores.front() < 360000) {
            EnglishEditSearch(dict, word).suggest(prev, results, scores.empty() ? 0 : scores.front());
        }
    }
};
} // namespace latinime
#endif
