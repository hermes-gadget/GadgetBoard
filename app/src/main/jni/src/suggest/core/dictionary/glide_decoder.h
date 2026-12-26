// SPDX-License-Identifier: GPL-3.0-only
#ifndef LATINIME_GLIDE_DECODER_H
#define LATINIME_GLIDE_DECODER_H

#include <algorithm>
#include <cmath>
#include <vector>
#include "dictionary/interface/dictionary_structure_with_buffer_policy.h"
#include "dictionary/property/ngram_context.h"
#include "suggest/core/dicnode/dic_node.h"
#include "suggest/core/dicnode/dic_node_utils.h"
#include "suggest/core/dicnode/dic_node_vector.h"
#include "suggest/core/dictionary/dictionary.h"
#include "suggest/core/layout/proximity_info.h"
#include "suggest/core/result/suggestion_results.h"
#include "suggest/core/suggest_options.h"

namespace latinime {

// Compare paths by distance travelled so pauses and changes of speed do not
// affect recognition. Coordinates and errors are in units of one key width.
class GlideDecoder {
    struct Point {
        float x, y;
        float distance(const Point other) const {
            return std::hypot(x - other.x, y - other.y);
        }
    };

    struct Path {
        std::vector<Point> points;
        std::vector<float> lengths;

        void append(Point p) {
            lengths.push_back(points.empty() ? 0 : lengths.back() + points.back().distance(p));
            points.push_back(p);
        }

        Point sample(float fraction) const {
            const float target = fraction * lengths.back();
            const auto it = std::lower_bound(lengths.begin(), lengths.end(), target);
            if (it == lengths.begin()) return points.front();
            if (it == lengths.end()) return points.back();
            const int i = it - lengths.begin();
            const float t = (target - lengths[i - 1]) / (lengths[i] - lengths[i - 1]);
            return {points[i-1].x + t * (points[i].x - points[i-1].x),
                    points[i-1].y + t * (points[i].y - points[i-1].y)};
        }
    };

    const DictionaryStructureWithBufferPolicy *const dict;
    const ProximityInfo *const keyboard;
    const SuggestOptions *const options;
    SuggestionResults *const results;
    const float width;
    Path trace, word;
    static constexpr int SAMPLE_COUNT = 32;
    Point samples[SAMPLE_COUNT];
    Point centers[MAX_KEY_COUNT_IN_A_KEYBOARD];
    bool reachable[MAX_KEY_COUNT_IN_A_KEYBOARD] = {};

    void visit(const DicNode &parent) {
        DicNodeVector children;
        DicNodeUtils::getAllChildDicNodes(&parent, dict, &children);
        for (int i = 0; i < children.getSizeAndLock(); ++i) {
            const DicNode &node = *children[i];
            const int code = node.getNodeCodePoint();
            int key = keyboard->getKeyIndexOf(CharUtils::toLowerCase(code));
            if (key == NOT_AN_INDEX) key = keyboard->getKeyIndexOf(CharUtils::toBaseLowerCase(code));
            if (key == NOT_AN_INDEX) {
                if (code == KEYCODE_SINGLE_QUOTE && !word.points.empty()
                        && (!node.isLeavingNode() || node.hasChildren())) visit(node);
                continue;
            }
            if (!reachable[key]) continue;
            const Point p = centers[key];
            if (word.points.empty() && p.distance(trace.points.front()) > 1.05f) continue;
            word.append(p);
            // Prune entire trie branches once the ideal path is already too long.
            if (word.lengths.back() <= trace.lengths.back() * 1.45f + 1.5f) {
                if (node.isTerminalDicNode() && word.points.size() > 1
                        && p.distance(trace.points.back()) <= 1.1f) score(node);
                if (!node.isLeavingNode() || node.hasChildren()) visit(node);
            }
            word.points.pop_back();
            word.lengths.pop_back();
        }
    }

    void score(const DicNode &node) {
        float error = 0;
        for (int i = 0; i < SAMPLE_COUNT; ++i) {
            const float d = word.sample(i / float(SAMPLE_COUNT - 1)).distance(samples[i]);
            error += d * d;
            if (error > SAMPLE_COUNT * 0.85f) return;
        }
        const auto attrs = dict->getWordAttributesInContext(node.getPrevWordIds(),
                node.getWordId(), nullptr);
        if (attrs.getProbability() == NOT_A_PROBABILITY || attrs.isNotAWord()
                || attrs.isBlacklisted() || (options->blockOffensiveWords()
                && attrs.isPossiblyOffensive())) return;
        const float ends = word.points.front().distance(trace.points.front())
                + word.points.back().distance(trace.points.back());
        const int value = static_cast<int>(850000 + 1600 * attrs.getProbability()
                - 600000 * error / SAMPLE_COUNT - 90000 * ends);
        results->addSuggestion(node.getOutputWordBuf(), node.getNodeCodePointCount(),
                value, Dictionary::KIND_CORRECTION, NOT_AN_INDEX, NOT_A_FIRST_WORD_CONFIDENCE);
    }

 public:
    GlideDecoder(const DictionaryStructureWithBufferPolicy *dictionary,
            const ProximityInfo *layout, const SuggestOptions *settings, SuggestionResults *out)
        : dict(dictionary), keyboard(layout), options(settings), results(out),
          width(layout->getMostCommonKeyWidth()) {}

    void decode(const int *x, const int *y, int size, const NgramContext *context) {
        if (size < 2 || width <= 0) return;
        for (int i = 0; i < size; ++i) trace.append({x[i] / width, y[i] / width});
        if (trace.lengths.back() < 0.5f) return;
        for (int i = 0; i < SAMPLE_COUNT; ++i) {
            samples[i] = trace.sample(i / float(SAMPLE_COUNT - 1));
        }
        // Once per stroke, exclude keys that the finger never approached.
        // This bounds the search on longer paths without allocating a word index.
        for (int key = 0; key < keyboard->getKeyCount(); ++key) {
            centers[key] = {
                keyboard->getKeyCenterXOfKeyIdG(key, NOT_A_COORDINATE, true) / width,
                keyboard->getKeyCenterYOfKeyIdG(key, NOT_A_COORDINATE, true) / width
            };
            // Use distance to each segment, not only its sampled endpoints.
            // This keeps a sparse driver from excluding an intermediate letter.
            for (int i = 1; i < size; ++i) {
                const Point a = trace.points[i - 1], b = trace.points[i];
                const float dx = b.x - a.x, dy = b.y - a.y;
                const float x0 = centers[key].x - a.x, y0 = centers[key].y - a.y;
                const float len2 = dx * dx + dy * dy;
                const float t = len2 > 0 ? std::max(0.0f, std::min(1.0f,
                        (x0 * dx + y0 * dy) / len2)) : 0.0f;
                const float ex = x0 - t * dx, ey = y0 - t * dy;
                if (ex * ex + ey * ey <= 1.15f * 1.15f) {
                    reachable[key] = true;
                    break;
                }
            }
        }
        WordIdArray<MAX_PREV_WORD_COUNT_FOR_N_GRAM> ids;
        DicNode root;
        DicNodeUtils::initAsRoot(dict, context->getPrevWordIds(dict, &ids, true), &root);
        visit(root);
    }
};
} // namespace latinime
#endif
