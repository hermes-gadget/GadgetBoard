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
// Lookups go to the active dictionary. Try a single sound change, then use the
// weighted search for mixtures of omissions, transpositions and sound changes.
class EnglishPhonetics {
 public:
    static void suggest(const DictionaryStructureWithBufferPolicy *dict,
            const int *input, int size, const NgramContext *context, SuggestionResults *results) {
        if (size < 3 || size > 30) return;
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

        static constexpr struct { const char *typed; const char *written; bool initial = false; } rules[] = {
            {"shun","tion"}, {"sion","tion"}, {"shon","tion"}, {"tion","sion"},
            {"tch","ch"}, {"ch","tch"}, {"sch","sh"}, {"kw","qu"}, {"sh","ti"},
            {"oo","ough"}, {"uu","ough"}, {"uff","ough"}, {"uf","ough"}, {"ort","ought"}, {"awt","ought"},
            {"sum","some"}, {"shus","scious"}, {"air","are"}, {"tshun","tion"},
            {"udnt","ouldn't"}, {"oodnt","ouldn't"}, {"udve","ould've"},
            {"udof","ould've"}, {"ouldof","ould've"},
            {"ud","ould"}, {"ood","ould"}, {"out","oubt"}, {"owt","out"},
            {"cos","cause"}, {"cuz","cause"}, {"eet","eipt"}, {"exs","exc"}, {"see","cei"}, {"sci","si"},
            {"wh","w",true}, {"n","kn",true}, {"r","wr",true}, {"s","ps",true},
            {"ee","ea"}, {"ea","ee"}, {"ie","ei"}, {"ei","ie"}, {"ay","ai"},
            {"ay","eigh"}, {"ey","eigh"}, {"ei","eigh"}, {"e","eigh"},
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
        auto offer = [&](const std::string &alternative, int bonus) {
            if (++probes > 40 || alternative.size() >= MAX_WORD_LENGTH) return;
            std::copy(alternative.begin(), alternative.end(), codes);
            const int id = dict->getWordId(CodePointArrayView(codes, alternative.size()), false);
            if (id == NOT_A_WORD_ID || std::find(seen.begin(), seen.end(), id) != seen.end()) return;
            seen.push_back(id);
            const auto attrs = dict->getWordAttributesInContext(prev, id, nullptr);
            const int p = attrs.getProbability();
            if (p < 48 || attrs.isNotAWord() || attrs.isBlacklisted() || attrs.isPossiblyOffensive()) return;
            // Modal contractions have lower dictionary frequencies than the
            // corresponding verbs and compete with literal splits like "could of".
            const bool contraction = alternative.find('\'') != std::string::npos;
            const int score = std::min(510000, 134000 + p * 2050 + bonus + (contraction ? 135000 : 0));
            int minimum = 92;
            if (contraction) minimum = 60;
            else if (size <= 4) minimum = alternative.compare(0, 2, "ph") == 0 ? 120 : 132;
            const int flags = p >= minimum
                    ? Dictionary::KIND_FLAG_APPROPRIATE_FOR_AUTOCORRECTION : 0;
            results->promoteCorrection(codes, alternative.size(), score, Dictionary::KIND_CORRECTION | flags);
        };
        for (int i = 2; i < size; ++i) {
            if (word[i] == word[i-1] && word[i] == word[i-2]) {
                offer(std::string(word).erase(i, 1), 72000);
                break;
            }
        }
        for (const auto &rule : rules) {
            if (probes >= 40) break;
            for (size_t pos = word.find(rule.typed); pos != std::string::npos;
                    pos = word.find(rule.typed, pos + 1)) {
                if ((rule.initial && pos != 0) || probes >= 40) break;
                const size_t length = std::char_traits<char>::length(rule.typed);
                // Try an omitted -igh only before a plausible following letter.
                if (length == 1 && rule.typed[0] == 'e' && (pos + 1 == word.size()
                        || (word[pos + 1] != 'b' && word[pos + 1] != 't'))) continue;
                // Restrict three-letter inputs to short -ud/-uf endings.
                if (size == 3 && (pos != 1 || length != 2 || word[1] != 'u' ||
                        (word[2] != 'd' && word[2] != 'f'))) continue;
                if (size == 4 && length == 1 && !rule.initial && !(pos == 0 && word[0] == 'f')) continue;
                // A triple letter is much more likely to be key repetition than a digraph.
                if (length == 2 && word[pos] == word[pos+1] &&
                        ((pos && word[pos-1] == word[pos]) ||
                         (pos+2 < word.size() && word[pos+2] == word[pos]))) continue;
                std::string alternative = word;
                alternative.replace(pos, length, rule.written);
                const bool distinctive = rule.initial || (pos == 0 && word[0] == 'f');
                offer(alternative, distinctive ? 82000 : length >= 3 ? 72000 : 0);
                // A repeated sound can use the same phonetic spelling twice.
                if (length == 1 && word[pos] == 'f') {
                    const auto next = alternative.find('f', pos + 2);
                    if (next != std::string::npos) {
                        alternative.replace(next, 1, rule.written);
                        offer(alternative, 0);
                    }
                }
            }
        }
        // A confident spatial match, exact spelling or dictionary shortcut takes precedence.
        std::vector<int> scores(results->getSuggestionCount());
        results->getSortedScores(scores.data());
        if (size > 4 && (scores.empty() || scores.front() < 415000)) {
            EnglishEditSearch(dict, word).suggest(prev, results, scores.empty() ? 0 : scores.front());
        }
    }
};
} // namespace latinime
#endif
