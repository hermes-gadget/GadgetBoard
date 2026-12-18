# Keyboard comparisons

Use a disposable emulator with no real accounts or messages. This directory builds independently of the keyboard. The test editor has no network permission, uses only generated examples and refuses physical devices in the launcher. Keep individual results under the ignored `out/` directory.

## Quick native comparison

On Linux, set `JAVA_HOME` to a JDK 17 or 21 installation. Run from this directory with Python 3.10+, GNU make and a C++17 compiler.

```sh
python3 -m unittest
make -j2
for locale in en-GB en-US; do
  for suite in suite glide; do
    python3 lab.py "$suite" --locale "$locale" --native --output "out/native-$suite-$locale.jsonl"
  done
done
```

The host runner uses the production C++ sources, real main dictionaries and a fixed QWERTY layout. Its first choice and first three results measure ranking. The subsequent Android policy decides whether to replace text. The host p95 covers the native call only. Swipe paths are resampled at 120 Hz with deterministic pauses, offsets or noise. No personal dictionary or learned words are loaded.

## Real taps on Android

Use a light, full-width portrait English QWERTY layout, default zoom, Android 11 or later. Select the intended keyboard and locale in the disposable profile. The locale flag chooses the corpus, it cannot select a private keyboard setting. Confirm the active language before comparing runs. Set `ANDROID_HOME`, install platform 34 and build-tools 36.0.0, and use an isolated adb server if other devices are attached.

```sh
./build.sh
export ANDROID_SERIAL=emulator-5580
python3 lab.py smoke --install --output out/smoke.jsonl
python3 lab.py suite --locale en-GB --output out/uk.jsonl
python3 lab.py glide --locale en-GB --output out/swipe.jsonl
```

`--install` replaces only the disposable test package. Use a fresh output path per version, profile and locale. Run the same commands with `--ime com.google.android.inputmethod.latin` after selecting Gboard. Run `smoke` first to check the detected geometry, letters, punctuation and modifier keys. Inspect the recorded composing string for dropped or misplaced taps. The runner sets the preceding phrase in the editor, injects the target word, captures visible suggestions when accessible and taps the final separator. It requests no personalised learning by default. The score checks the whole committed text, preserving case, spacing and punctuation. A missing accessibility strip is reported as unavailable. A missing native result is a miss. Never infer end-to-end speed from host timings.

Use `--limit N` for smaller samples and `--resume` for interrupted runs on the **same build**. Keep test profiles separate. Record Android and keyboard versions, locale, device size, navigation mode and learning settings with each report.

## Corpus and limits

The original synthetic phrase fragments in words.txt are paired with generated errors by cases.py. The held-out set excludes the initial development vocabulary. Each locale has 500 typo cases and 1,000 controls. Some control words also appear mutated in a different context. The first three suggestions are compared without case. Each speed gets the same 200 swipe words. Treat intervals as descriptive because related cases are correlated. These are controlled inputs, with no claim that they represent the frequency of errors in personal messages. Keep new development examples separate and freeze the corpus for comparisons. For manual editing and physical comparisons see [the roadmap](../../ROADMAP.md).

## Offline emoji search

The generated TSVs in `app/src/main/assets/emoji-search` contain names and keywords for the existing keyboard palette, extracted from [Unicode CLDR release 48](https://github.com/unicode-org/cldr/tree/release-48/common). The Unicode licence is included beside the files. With that checkout available, run `python3 tools/typing-lab/emoji_index.py /path/to/cldr`. Searches use the first token of each palette row so the existing tone and family popups still work. Unannotated entries remain available in the palette.

The on-demand **Test build** workflow has an optional full benchmark. It uses six disposable Google APIs x86_64 guests on API 34 at 390 dp. Each keyboard and locale gets a separate guest. The scripts verify the selected input method, language configuration, old release checksum and candidate package. Normal device and app networking are disabled in each guest before input. In the candidate US run, the harness changes the language through the same Settings page a user sees.

The 1,500 cases in `suite` and 600 in `glide` run with the Android no-learning flag. `everyday` records extra examples separately, including preferred spellings, names, informal words, contractions, literals, ambiguity, suggested endings, next words and punctuation undo. `train` and `repeat` allow learning for a separate 100-case replay. This tests behaviour with the flag cleared. It cannot guarantee what any particular provider learned.

`visible_ms` is the first time the harness can read the original word in the suggestion strip after final key release. It includes accessibility polling and IPC, so it is an upper estimate for that visible update only. `release_ms` is the last observed change in editor text after a swipe. Missing timings and unreadable suggestion strips are left blank. Inspect the sample counts before interpreting any percentile. For measurements below 100 ms on target hardware use frame capture and the manual protocol too.
