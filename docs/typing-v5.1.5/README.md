# GadgetBoard 5.1.5 keyboard checks

This is a signed update candidate for 5.1.4. The APK is 7,445,641 bytes, an increase of 32,916 bytes (0.44%). Its Android package, signing certificate and permissions are unchanged.

## Everyday use

* **Number entry and passwords.** On the 1080 × 2410 test display, changing from text to a password, PIN or number field kept the bottom key faces 80 dp above the bottom of the screen. Both symbol pages give Space the room previously occupied by the optional keypad button. Apps that request a numeric keypad still get one.
* **Password managers.** Android’s inline autofill row centres the provider’s offer where the word strip usually appears. The Android 14 and 17 upgrades passed the synthetic provider checks, including switching accounts, filling and dismissing. The [layout report](layout.md) covers first frames, field changes, emoji, device sizes, navigation modes and how to configure Proton Pass. No live vault was involved.
* **Editing.** All 20 exercises passed in a normal editor and again with the Android web text variation. They cover cursor movement, crossing a selection, cancelling and undoing deletion, private fields, Shift, Caps Lock, accents, symbols, punctuation, undoing a correction and moving on from a swipe.
* **Returning to a draft.** On Android 14 and 17, the keyboard stayed usable after emoji search, opening GIFs offline and declining the microphone prompt. The test also switched languages mid-sentence, typed with hardware keys, saved and used a shortcut, undid a correction in a local WebView and checked that all four settings persisted. See [everyday controls](layout.md#everyday-controls).
* **Swipe typing.** The Android replay entered 586 of 600 words exactly. At 155, 315 and 550 ms per gesture the counts were 195, 196 and 195 out of 200.
* **First use.** The 18 initial checks passed. The separate everyday set produced the expected committed text on 148 of 149 inputs. The remaining miss changed “relly” to “rely” where the sentence called for “really”. Some desired next words also failed to appear in the strip. See [keyboard checks](keyboard-counts.json) and [individual synthetic misses](autocorrect-misses.tsv).

### Which build ran each check?

The [spelling and glide results](keyboard-counts.json) and the three-way comparison below use the [initial 5.1.5 candidate](https://github.com/hermes-gadget/GadgetBoard/commit/e5b11068). Later changes fix the emoji search panel, hide GIFs in incompatible editors and keep the microphone permission prompt separate from Settings. They leave the spelling and glide engines unchanged. The [layout and everyday checks](layout-counts.json) cover the updated APK. Each Android report identifies the APK tested by its SHA-256 checksum.

The updated APK was built with the changes in [c288c785](https://github.com/hermes-gadget/GadgetBoard/commit/c288c785) before they were committed. Its embedded Git revision records the parent, `f70c93a9`. The tested APK’s SHA-256 is `7aa442ec130eacff9087cc50e0ad0ce58e60556c3a2ae3fb2f4804926375d4da`.

## UK English in the editor

These counts compare the same keystrokes on three keyboards in separate Android 14 profiles. Gboard was version 17.2.2.895242737-preload-x86_64, used offline. The entries are exact matches after typing, including the separator. Higher is better in this table.

| Test | 5.1.5 | 5.1.4 | Gboard |
| --- | ---: | ---: | ---: |
| Ordinary generated typos fixed | 471/500 | 467/500 | 411/500 |
| Clean words intact | 1,000/1,000 | 999/1,000 | 993/1,000 |
| Sentences with one generated error fixed | 451/500 | 448/500 | 371/500 |
| Clean sentences intact | 500/500 | 498/500 | 496/500 |
| Harder spellings fixed | 193/500 | 134/500 | 36/500 |
| Matching clean words intact | 500/500 | 500/500 | 500/500 |

GadgetBoard recovered more errors here and also made more wrong replacements than Gboard. With ordinary typos the intended word appeared among the first three choices on 489 of 500 inputs, against 489 in 5.1.4 and 464 in Gboard. For harder spellings those figures were 292, 251 and 140.

| Error outcomes per 500 attempts | 5.1.5 | 5.1.4 | Gboard |
| --- | ---: | ---: | ---: |
| Ordinary typo replaced with a different wrong word | 25 | 29 | 14 |
| Ordinary typo left unchanged | 4 | 4 | 75 |
| Harder spelling replaced with a different wrong word | 195 | 200 | 60 |
| Harder spelling left unchanged | 112 | 166 | 404 |

The differences from 5.1.4 on ordinary typos and sentences were small. Of 500 sentences, nine improved and six regressed. The larger gain was on harder spellings, where many errors remain. One 5.1.4 clean control was already different before the final separator. The [paired results](autocorrect-counts.json) include these cases. A separate smoke test tapped the wrong key in Gboard’s password layout. We corrected that test’s number-row detection, checked all three password cases again and excluded smoke tests from the comparison above.

### Phone slips

In the separate [mobile study replay](keyboard-counts.json), 5.1.5 fixed 222 of 271 slips absent from the UK list, and 12 of 229 slips that were themselves listed words. Overall it corrected 234 of 500 slips, left 226 alone and changed 40 to a different wrong word. The intended word was among the first three choices 359 times. It left 494 of 500 correctly typed targets intact. This was a candidate-only check, so it provides no head-to-head result for real phone slips.

## What changed

GadgetBoard still uses the local English dictionary. Its spelling search now handles combinations of sound substitutions, omitted or doubled letters and transpositions. It reuses the same child buffers across sibling dictionary branches and keeps the 4,500-node search limit. The commit decision still checks the type of field, the word as typed, personal vocabulary, eligibility for autocorrection and the selected English variant.

* The local next-word table can confirm a missing space. An unrelated phrase with extra letter changes is less likely to replace a single word.
* The preceding word helps distinguish “feel ill” from “think I’ll” and “she lets” from “let’s”. Valid alternatives such as “their” and “there” remain choices for the writer.
* Two safe dictionary candidates can share confidence for named regional pairs. A sorted list of additional British spellings protects exact words such as “sterilisers” without proposing them as replacements.

### Dictionary checks

These [host results](native-counts.json) measure the rank of a candidate before the Android keyboard decides whether to change the text. The [miss list](native-misses.tsv) covers the synthetic input only.

| Native test | 5.1.4 | 5.1.5 |
| --- | ---: | ---: |
| UK first choice | 476/500 | 478/500 |
| UK first three | 497/500 | 495/500 |
| US first choice | 472/500 | 472/500 |
| US first three | 494/500 | 492/500 |
| UK controls ranked first | 998/1,000 | 998/1,000 |
| US controls ranked first | 999/1,000 | 999/1,000 |

Both lost two top-three matches on merged words in the native test. The Android test separately measures the effect of the phrase check. Native glide results stayed the same at all three replay speeds. For 155, 315 and 550 ms gestures, the UK scores were 191, 196 and 197 out of 200. The US scores were 190, 197 and 197 out of 200.

See the [open-source dictionary comparison](dictionaries.md) for the choice of spelling engine, data and licences.

## How to read the tests

The score measures the text that reached the editor. For the spelling trials the runner taps the centre of each key, then Space or a full stop. Capitalisation, punctuation and the whole prefix must match. A dropped tap counts against the keyboard. The reports also count mismatches before the separator. A replacement with the wrong word costs extra effort, so each word test separates these from errors left alone.

* **Phone slips.** The [Aalto mobile typing study](https://userinterfaces.aalto.fi/typing37k/) supplied 500 transcriptions from 500 people. The selection used participant and section IDs before the phone replay. Only the candidate ran this extra trial. Each has one changed lower-case word and one unchanged preceding word, with no swiping, prediction or autocorrection recorded for the section. The runner supplies the preceding word, types the changed word, and separately types each intended word correctly. Of the slips, 229 were themselves words on a UK list and 271 were absent. A real word can still be wrong for that sentence. The study spans languages and devices, and the original finger positions and timing are unavailable here.
* **Harder spellings.** [Birkbeck](https://titan.dcs.bbk.ac.uk/~roger/corpora.html) supplies 500 distinct UK targets with two to four edits, plus the same 500 targets without errors. A hash reserved targets before development. The test excludes other fixture words and inputs listed as UK or US words. This collection includes handwriting and several populations. It measures recovery of difficult spellings, with no claim about their frequency in messages.
* **Everyday taps.** A fixed set covers 500 generated typos and 1,000 controls. A second test replays 500 [Tatoeba](https://tatoeba.org/en/downloads) sentences with one generated error each and then repeats the clean sentences. The runner types the first capital, all the spaces and the final full stop. Even one incorrect change fails the whole sentence.
* **Safety checks.** The lab checks punctuation, UK and US spelling choices, contractions, the previous word, undo, repeated input, and fields where suggestions or learning are inappropriate. Specific examples used in development are regression checks. They stay separate from the independent comparisons.

Each keyboard ran in fresh Android 14 Google APIs x86-64 profiles with UK English, gesture navigation, a 390 × 844 display at 160 dpi, no accounts, Wi-Fi and mobile data off, and the editor's no-personalised-learning flag. These are reproducible offline trials. They cannot predict any individual's typing accuracy, touch errors, dictionary history, or performance with downloaded models. The JSON results include paired wins, losses and timing samples. Treat the intervals and sign tests for word and sentence groups as descriptive, since related cases can be correlated. A top-three score uses cases where the suggestion strip could be read. Timing includes emulator and accessibility overhead.

See [how to reproduce the tests](../../tools/typing-lab/README.md#uk-autocorrection). Source rows from the Birkbeck and Aalto studies and all participant IDs are excluded from the repository and APK.
