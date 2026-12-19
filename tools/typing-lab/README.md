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

The original synthetic phrases in `words.txt` are paired with generated errors by `cases.py`. Seed 502 excludes the spelling families used for development. The earlier pilot used seed 501 and a smaller exclusion list. Measure every version again when changing the fixtures. Some control words also appear mutated in a different context.

Each locale has 500 typos and 1,000 controls. Every fifth case in each group ends with a full stop. The rest end with a space. The tests check exact editor text and compare visible suggestions without case. Before freezing this set, we screened for typos that appeared in the British or American word lists from `wbritish` and `wamerican` and excluded those ambiguous inputs. A dictionary cannot catch every ambiguity.

Each swipe speed gets the same 200 words. Android swipe scores use editor text. A keyboard may already be showing predictions for the following word by the time we can read the strip after a swipe. Native scores include the actual ranked swipe choices.

Treat intervals as descriptive because related cases are correlated. These controlled inputs cannot estimate how often anyone makes each error in daily use. See the [physical comparison protocol](../../docs/phone-trial.md) for the separate test with real thumbs.

To cross-check the native ranker on [Roger Mitton’s published spelling lists](https://titan.dcs.bbk.ac.uk/~roger/corpora.html), supply those files locally. `external.py` drops non-alphabetic pairs, repeated examples, competing targets, known words and development families. It runs the current spatial engine alone and the combined engine on the same inputs. Do not include the downloaded files in a commit.

```sh
python3 external.py --locale en-GB /path/to/aspell.dat /path/to/birkbeck.dat
```

## Offline emoji search

The generated TSVs in `app/src/main/assets/emoji-search` contain names and keywords for the existing keyboard palette, extracted from [Unicode CLDR release 48](https://github.com/unicode-org/cldr/tree/release-48/common). The Unicode licence is included beside the files. With that checkout available, run `python3 tools/typing-lab/emoji_index.py /path/to/cldr`. Searches use the first token of each palette row so the existing tone and family popups still work. Unannotated entries remain available in the palette.

## Release comparison

The on-demand **Test build** workflow runs a short Android 14 smoke test and editing checks. The long comparison stays local. Use a separate clean Google APIs x86_64 guest for each of the six engine and locale combinations. Run `build.sh` once. The launcher hashes the installed APK and lab, and records Android version, input method, locale, screen metrics and navigation in each output folder.

Use 390 × 844 px at 160 dpi, font scale 1 and gesture navigation for all six profiles. The smaller framebuffer keeps software rendering costs down. The visual and editing checks below use the same logical width and height at 240 dpi.

Disable network access and animations. Set the Android language and the selected keyboard to English (UK) for each UK run and English (US) for each US run. The locale argument validates Android and chooses fixtures. Check the actual keyboard language independently. The runner cannot change a proprietary keyboard's private settings.

```sh
# Select one matching keyboard per fresh guest. Run each line on its own guest.
python3 run_profile.py candidate en-GB --install
python3 run_profile.py tagged en-GB --install
python3 run_profile.py gboard en-GB --install
# Repeat with en-US on three more guests. Once all six have finished
python3 report.py out out/report --source "revision and date"
```

On a fresh, separate candidate guest, `python3 editing.py --install --output out/editing.jsonl` checks text, cursor and selection after physical touches. Repeat with `--web` for an Android web-edit field. This is an input-type test and does not exercise a browser engine.

Every prompt restarts input and waits for the editor to open a new input connection. The first prompt and changes of field type get 1,100 ms plus an accessibility idle check before calibration. Other tap prompts settle for 275 ms, swipe prompts for 580 ms and editing exercises for 490 ms plus an idle check. Word taps start at least 85 ms apart. The last tap goes straight into the observation loop after the usual release interval. Editing checks can wait up to 1,200 ms for a button to appear. They send a single touch, with no retries if the result is wrong. Keep the runner APK identical across comparisons.

The 1,500 cases in `suite` and 600 in `glide` run with the Android no-learning flag. `everyday` records extra examples separately, including preferred spellings, names, informal words, contractions, literals, ambiguity, suggested endings, next words and punctuation undo. It also contains 40 development examples and 20 whole sentences. `train` and `repeat` allow learning for a separate 100-case replay. This tests behaviour with the flag cleared. It cannot guarantee what any particular provider learned.

`press_to_strip_ms` times the last key press to the first observation of the typed word in the strip. `visible_ms` measures from release instead. Both include Android accessibility polling. This measures when the typed spelling becomes readable, which can differ from the first visible frame of a proposed correction. `release_ms` is the last observed change in editor text after a swipe. Missing timings and unreadable suggestion strips are left blank. Inspect sample counts before interpreting any percentile. For measurements below 100 ms on target hardware use frame capture and the manual protocol too.

Two diagnostics help identify delays. `strip_read_ms` records the duration of the successful accessibility query. `press_to_editor_ms` times the last key press to the editor's last text change before the separator. These events can overlap. Never subtract one percentile from another. For next-word checks, `next_visible_ms` times the space release to the first observation of the final changed strip, sampled for 300 ms.

## Regional spelling regressions

Run `python3 lab.py regional --locale en-GB --output out/regional.jsonl` on a UK keyboard with the lab installed. Repeat with a US keyboard and a different output file. These 20 pairs test whether pressing Space or a full stop preserves each spelling. The checks include the “yoghurt” regression from development and are separate from the main comparison.

## Complete sentences

Run a second set of six clean guests with the same settings. Use the same lab APK. These trials request no personalised learning and start with an empty field. Every character, space, Shift and full stop is a key press. A hit requires the entire sentence to match, including capitalisation. The same 500 sentences run in both locales. A mistake earlier in a message can make the entire trial fail even if the keyboard fixes the intended typo.

```sh
# Run each line on its own fresh guest, then repeat with en-US.
python3 run_profile.py candidate en-GB --install --messages-only
python3 run_profile.py tagged en-GB --install --messages-only
python3 run_profile.py gboard en-GB --install --messages-only
python3 report.py out out/report --messages-only --source "revision and date"
```

[messages.tsv](messages.tsv) contains the Tatoeba ID, error type, zero-based word position, replacement input and reference text without its final full stop. The English text comes from [Tatoeba’s CC0 export](https://tatoeba.org/en/downloads) dated 12 December 2026. This file is only for tests. No sentences go into the APK. Each target is distinct. Of the 500 errors, 25 remove a space and 95 each swap letters, omit a letter, repeat a letter, substitute a neighbouring key or change a spelling pattern.

[message_cases.py](message_cases.py) selects sentences from the held-out partition of the [next-word test](next_words.py). Sentences contain three to nine words with a single initial capital and no internal punctuation. Single-word targets exclude the original word bank. All targets exclude development families. The generator checks that the inputs with errors are absent from both reference word lists. This cannot rule out every name, abbreviation or alternative spelling. The selection uses no score from any keyboard.

To regenerate the file, use the same archived CC0 export and the British and American word lists from `wbritish` and `wamerican` version 2020.12.07-2. The generator validates all three digests. Running the trials only requires the checked-in file.

```sh
python3 message_cases.py /path/to/en.tsv.bz2 /usr/share/dict/british-english /usr/share/dict/american-english > out/messages.tsv
cmp messages.tsv out/messages.tsv
```

## Screen measurements

Use a full, uncropped portrait screenshot with the light theme. Open the [iPhone 14 messaging guide](https://deviceguides.vodafone.co.uk/apple/iphone-14-ios-26/messaging/write-and-send-text-messages) and use the keyboard shown at the send step. Keep the reference image local. Install NumPy and OpenCV in your test environment for this step.

```sh
python3 measure.py out/local/keyboard-390.png --colour --reference /path/to/iphone.png --json
```

The script uses connected key faces and measures from the bottom of the display. It scales both images to 390 units wide. For each of the 26 letters it calculates the straight-line distance between key centres. The reported percentage uses the largest of those distances. The height comparison uses the median cap height in each letter row. An incomplete grid fails the measurement. Run each display width independently and keep navigation buttons in the capture.

## Local instrumentation

The optional local checks assume an isolated, disposable Android 14 Google APIs guest named `HeliTest` at `emulator-5580`, with its own adb server on port 5049. Do not use a guest with personal accounts or files. Start with a light, full-width UK keyboard at 585 × 1266 px and 240 dpi, gesture navigation and default font size. Build the lab and install `lab.apk`, `out/chat.apk` and `out/writer.apk`. The synthetic chat and document apps include a test-only voice provider and a local WebView. They are never included in the keyboard APK.

```sh
export HELI_LAB_LOCAL=HeliTest ANDROID_SERIAL=emulator-5580 ANDROID_ADB_SERVER_PORT=5049
python3 ui_checks.py visuals
python3 platform_checks.py restart start-expiry next-word correction-switch spanish
python3 platform_checks.py placement grid first-drag talkback chrome preview repeated-words
# Run at least ten minutes after start-expiry on the same guest
python3 platform_checks.py end-expiry
python3 measure.py out/local --batch --reference /path/to/iphone.png > out/geometry.json
```

The batch check needs NumPy and OpenCV. It compares all 26 letter centres, keycap heights and distances between successive rows at each standard phone width. It also requires the 3× grid to stay still when typing starts. The 145% font setting is reported separately because it enlarges controls below the keyboard.

The visual checks change display size, theme, navigation, font scale, subtypes and synthetic clipboard entries in the guest. The preview test clears learned words. The TalkBack and Chrome checks need these apps preinstalled. The browser uses a local test page over adb. Use a fresh guest for the comparison series. Retain only screenshots containing the synthetic fixtures.

## Rebuild the optional English prediction data

The [Tatoeba English CC0 export](https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences_CC0.tsv.bz2) is updated periodically. The generator checks the compressed file against the digest of the 12 December 2026 snapshot. Read [the licence information](https://tatoeba.org/en/downloads) before using a newer export. Keep the source archive outside the application. Only the short context and word counts are used to choose up to three words for each context.

```sh
make
python3 next_words.py /path/to/eng_sentences_CC0.tsv.bz2 \
  ../../app/src/main/assets/predictions/en.tsv \
  --report ../../docs/typing-v5.0.2/next-words.json
python3 -m unittest
```

The split is deterministic by normalised sentence. About 80% of the sentences supply counts, 10% are set aside for development and 10% for evaluation. Predictions must occur with the context at least three times, appear at least 40 times overall and have a positive frequency in both shipped dictionaries. The comparison scores the held-out word against dictionary predictions alone and with the new table. This measures available candidates in a fresh profile. The Android checks separately measure what the user can see and tap.
