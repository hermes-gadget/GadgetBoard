// SPDX-License-Identifier: GPL-3.0-only
// Host-only runner. Drives the same native trie and decoder compiled into the IME.
#include <chrono>
#include <cmath>
#include <filesystem>
#include <iostream>
#include <map>
#include <sstream>
#include <vector>
#include "dictionary/structure/dictionary_structure_with_buffer_policy_factory.h"
#include "suggest/core/dictionary/dictionary.h"
#include "suggest/core/layout/proximity_info.h"
#include "suggest/core/result/suggestion_results.h"
#include "suggest/core/session/dic_traverse_session.h"
#include "suggest/core/suggest_options.h"

using namespace latinime;
using namespace std;
using Clock = chrono::steady_clock;

static jintArray integers(JNIEnv *env, vector<int> data) {
    jintArray result = env->NewIntArray(data.size());
    env->SetIntArrayRegion(result, 0, data.size(), data.data());
    return result;
}

static jfloatArray floats(JNIEnv *env, vector<float> data) {
    jfloatArray result = env->NewFloatArray(data.size());
    env->SetFloatArrayRegion(result, 0, data.size(), data.data());
    return result;
}

struct Point { int x, y; };
struct Layout {
    map<char, Point> key;

    ProximityInfo make(JNIEnv *env) {
        vector<int> xs, ys, codes;
        vector<float> cx, cy;
        const string rows[] = {"qwertyuiop", "asdfghjkl", "zxcvbnm", " "};
        for (int y = 0; y < 4; ++y) {
            int x = 500 - (int(rows[y].size()) - 1) * 50;
            for (char c : rows[y]) {
                int pos = y * 138 + 69;
                key[c] = {x, pos};
                xs.push_back(x-50);
                ys.push_back(pos-69);
                cx.push_back(x);
                cy.push_back(pos);
                codes.push_back(c);
                x += 100;
            }
        }
        vector<int> near(20 * 8 * MAX_PROXIMITY_CHARS_SIZE, -1);
        for (int i = 0; i < 20 * 8; ++i) {
            int j = 0;
            for (auto [c, p] : key) {
                if (hypot(i%20*50+25 - p.x, i/20*69+34 - p.y) < 160 &&
                        j < MAX_PROXIMITY_CHARS_SIZE)
                    near[i * MAX_PROXIMITY_CHARS_SIZE + j++] = c;
            }
        }
        int n = codes.size();
        return ProximityInfo(env, 1000, 552, 20, 8, 100, 138, integers(env, near), n,
                integers(env,xs), integers(env,ys), integers(env,vector<int>(n,100)),
                integers(env,vector<int>(n,138)), integers(env,codes),
                floats(env,cx), floats(env,cy), floats(env,vector<float>(n,65)));
    }

    vector<Point> trace(const string &word, int ms, const string &variant) {
        vector<Point> points;
        for (char c : word) {
            if (c >= 'A' && c <= 'Z') c += 'a' - 'A';
            if (!key.count(c)) throw runtime_error("Expected an English letter");
            Point b = key.at(c);
            if (!points.empty() && ms) {
                auto a = points.back();
                int n = max(2, int(ceil(hypot(a.x-b.x,a.y-b.y) / 25)));
                for (int i = 1; i < n; ++i)
                    points.push_back({a.x+(b.x-a.x)*i/n,a.y+(b.y-a.y)*i/n});
            }
            points.push_back(b);
        }
        if (!ms) return points;
        // Resample at 120 Hz. Timing affects delivered touch samples.
        vector<Point> samples;
        int n = max(1, int(round(ms * .12)));
        for (int i = 0; i <= n; ++i) {
            double t = double(i)/n;
            if (variant == "pause") t = t < .375 ? t/.75 : t > .625 ? (t-.25)/.75 : .5;
            double f = t*(points.size()-1);
            int j = int(f);
            Point a = points[j], b = points[min(j+1, int(points.size()-1))];
            Point p{int(round(a.x+(b.x-a.x)*(f-j))), int(round(a.y+(b.y-a.y)*(f-j)))};
            if (variant == "noise") { p.x += sin(17*t)*12; p.y += cos(21*t)*12; }
            if (variant == "offset") { p.x += 26; p.y -= 18; }
            samples.push_back(p);
        }
        return samples;
    }
};

static void benchmark(JNIEnv *env, const char *path, bool spelling) {
    auto policy = DictionaryStructureWithBufferPolicyFactory::newPolicyForExistingDictFile(
            path, 0, filesystem::file_size(path), false);
    if (!policy) throw runtime_error("Unable to load dictionary");
    Dictionary dictionary(env, move(policy));
    Layout layout;
    auto keyboard = layout.make(env);
    auto count = env->NewIntArray(1), scores = env->NewIntArray(MAX_RESULTS);
    auto output = env->NewIntArray(MAX_RESULTS * MAX_WORD_LENGTH);
    auto types = env->NewIntArray(MAX_RESULTS), spaces = env->NewIntArray(MAX_RESULTS);
    auto first = env->NewIntArray(1);
    auto weight = env->NewFloatArray(1);
    string word, previous, variant;
    int duration;
    while (cin >> word >> duration >> variant >> previous) {
        if (word.size() >= MAX_WORD_LENGTH || previous.size() >= MAX_WORD_LENGTH ||
                duration < 0 || duration > 2000) throw runtime_error("Invalid test input");
        if (variant == "probability") {
            vector<int> codes(word.begin(), word.end());
            cout << "0\t" << dictionary.getProbability(CodePointArrayView(codes.data(), codes.size())) << '\n';
            continue;
        }
        auto path = layout.trace(word, duration, variant);
        vector<int> x, y, t, ids(path.size()), codes(word.begin(), word.end());
        for (auto p : path) {
            x.push_back(p.x);
            y.push_back(p.y);
            t.push_back(t.size() * (duration ? 8 : 60));
        }
        if (previous == "-") previous.clear();
        vector<int> prev(previous.begin(),previous.end());
        const NgramContext context(prev.data(),prev.size(),previous.empty());
        const int options[] = {duration > 0, 0, 1, 0, 1000, spelling};
        const SuggestOptions opts(options, 6);
        DicTraverseSession session(env,nullptr,true);
        SuggestionResults results(MAX_RESULTS);
        auto begin = Clock::now();
        if (variant == "next") {
            dictionary.getPredictions(&context, &results);
        } else {
            dictionary.getSuggestions(&keyboard,&session,x.data(),y.data(),t.data(),ids.data(),
                    codes.data(),path.size(),&context,&opts,-1,&results);
        }
        auto micros = chrono::duration_cast<chrono::microseconds>(Clock::now()-begin).count();
        int n = results.getSuggestionCount();
        results.outputSuggestions(env,count,output,scores,spaces,types,first,weight);
        cout << micros << '\t' << dictionary.getProbability(CodePointArrayView(codes.data(), codes.size()));
        for (int i = 0; i < n; ++i) {
            int stringBuffer[MAX_WORD_LENGTH] = {}, score, type;
            char utf8[MAX_WORD_LENGTH*4+1];
            env->GetIntArrayRegion(output,i*MAX_WORD_LENGTH,MAX_WORD_LENGTH,stringBuffer);
            env->GetIntArrayRegion(scores,i,1,&score);
            env->GetIntArrayRegion(types,i,1,&type);
            intArrayToCharArray(stringBuffer,MAX_WORD_LENGTH,utf8,sizeof(utf8));
            cout << '\t' << utf8 << '\t' << score << '\t' << type;
        }
        cout << '\n';
    }
}

int main(int argc, char **argv) {
    if (argc != 2 && (argc != 3 || string(argv[2]) != "--stock")) return 2;
    JavaVM *vm;
    JNIEnv *env;
    JavaVMInitArgs args{};
    args.version = JNI_VERSION_1_8;
    if (JNI_CreateJavaVM(&vm, reinterpret_cast<void **>(&env), &args) != JNI_OK) return 1;
    int status = 0;
    try {
        benchmark(env, argv[1], argc == 2);
    } catch (const exception &e) {
        cerr << e.what() << '\n';
        status = 2;
    }
    vm->DestroyJavaVM();
    return status;
}
