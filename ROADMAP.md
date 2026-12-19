# GadgetBoard goals and parity roadmap

**Product goal** — Type a message with fewer interruptions. Fix common spelling errors automatically, leave intentional words alone and make any wrong correction easy to reverse. Prioritise iPhone key placement and editing gestures, then Gboard’s typing tools. Keep the default keyboard offline, open source and ready to use after setup.

**Scope for GadgetBoard** — Borrow the typing and editing behaviour that makes Gboard and the iPhone keyboard useful. Keep one page of settings, English (UK) first, and no writing assistant. Exclude sticker making, combining emoji, media catalogues, GIF selection, handwriting, scanning and translation. Standard emoji, search, recent emoji and pasting remain part of typing. Do not add extra tools just to match a feature list.

## Starting point

[Release v5.0.1](https://github.com/hermes-gadget/GadgetBoard/releases/tag/v5.0.1) uses commit `b6e57c9f`. Android shows 4.3-beta2 (4301). GadgetBoard keeps the application ID `helium314.keyboard.personal`. Version 5.0.2 (5002) must use the same signing certificate.

| Area | What we observed | What remains unknown |
| --- | --- | --- |
| English corrections | Seven example misspellings corrected on Android 14. Backspace restored “Teh”. “their”, “there” and “weird” survived unchanged. | Accuracy on unseen sentences, names and ambiguous words |
| Layout | Four rows, spaced keys, light and dark themes, six settings sections | Measured iPhone geometry and real thumb accuracy |
| Glide | A quick T to O stroke produced “To”. A slower one produced “I”. | Reliability across speeds, layouts and devices |
| Quality | Local CI variant passed 198 tests. Debug passed 193. | Five debug failures, dispatcher exceptions and 68 missing TalkBack translations need triage |

These are smoke tests. The targets below are proposed acceptance criteria. Record measured results alongside each target before marking it complete.

## 1. Establish a fair comparison

- [ ] Build a repeatable Android editor test that sends real key taps, spaces, punctuation, backspace and timed swipe paths. Recalculate coordinates whenever the keyboard or navigation bar changes size.
- [ ] Compare the tagged APK, each candidate and Gboard on the same Android phone. Use an iPhone of similar usable width for touch layout and manual typing comparisons. Record device, OS, keyboard version, locale, display scale, orientation and learning state.
- [ ] Start with English UK and US. Use synthetic or licensed examples. Keep personal examples local and opt-in. Never collect normal keystrokes, passwords or clipboard contents.
- [ ] Reserve 500 unseen typo sentences and 1,000 correctly typed controls per locale. Keep word families separate from tuning examples. Include phonetic spellings, swapped or missing letters, extra letters, missing spaces, contractions, slang, proper names and regional variants. Label acceptable answers and cases where the keyboard should abstain.
- [ ] Save counts by error type, missed examples and regressions in a versioned report. Run clean profiles and learned profiles separately. Report ties and uncertainty when results are close.

**First implementation PR** — Add the editor harness, a small public fixture set and a baseline report. Reproduce the seven smoke cases and the speed-sensitive glide failure before changing ranking.

## 2. Make autocorrect trustworthy

- [ ] Extend `EnglishSpelling.kt` and `DictionaryFacilitatorImpl.kt` beyond the small exception list. Generate candidates from keyboard distance, sound-alike spellings, omitted letters and word boundaries. Rank using local word frequency and preceding words.
- [ ] Keep the original visible in the suggestion strip. Offer ambiguous alternatives like “their” and “there” without silently replacing a valid word. Preserve case, apostrophes, punctuation, user dictionary entries and deliberate corrections.
- [ ] Make one backspace undo the last correction. Prevent immediate reapplication. Where Android editors permit it, briefly underline changed text and offer the original on tap. Keep a strip fallback for other editors.
- [ ] Test personal vocabulary, shortcuts, forgetting a word and clearing learned data. Disable correction and learning in password fields. Respect private mode and editor restrictions. Protect addresses, URLs and code-like tokens.
- [ ] Consider a small local language model only if a blind comparison improves accuracy within the latency and privacy limits. Document licensing, storage and battery costs. Keep generative writing tools out of the default experience.

| Measure | Proposed passing result in each locale |
| --- | --- |
| Intended word committed after space or punctuation | ≥90% of unambiguous typos and within 2 percentage points of Gboard or better |
| Intended word among first three suggestions | ≥97% of unambiguous typos |
| Correct input changed incorrectly | ≤5 per 1,000 controls and no worse than Gboard |
| Protected input changed or sensitive text learned | Zero in the dedicated test set |
| Undo restores exact spelling and case | 100% of scripted cases |
| Time from key press to visible suggestions | 95th percentile ≤100 ms on the reference Android phone |

## 3. Match iPhone reach and editing

- [ ] Measure the reference phone’s usable keyboard width, row height, key centres, gutters, row offsets, spacebar and bottom inset. Compare screenshots at equal usable width. Check physical size on hardware. Record the chosen iPhone model and display zoom.
- [ ] Tune visible keycaps and touch targets separately. Target letter centres within 1% of usable width and row heights within 5% of the reference on matched phones. Document Android inset differences. Keep letter positions fixed when suggestions appear.
- [ ] Test 360, 390 and 430 dp widths, large text, both navigation modes, landscape and a tablet. Require no clipped labels, inaccessible actions or overlapping keys. Check TalkBack, contrast, haptics and one-handed reach.
- [ ] Verify spacebar cursor movement, selection, swipe deletion and recovery, double-space punctuation, rapid shift and caps lock, accents, symbol shortcuts, emoji and text replacements in chat, browser and document editors.
- [ ] Type the same 20 short messages on each phone in alternating order. Record elapsed time, unintended taps and manual repairs. Repeat on two days. Aim for no more repairs than the preferred keyboard and median time within 10% or faster.

## 4. Make glide and predictions reliable

- [ ] Replay 200 words at three speeds in `glide_decoder.h` integration tests. Include short strokes, repeated letters, corners, pauses, noisy paths and near misses. Verify the same T to O path at 155 and 315 ms.
- [ ] Tune path sampling, endpoint weighting and contextual ranking. Test switching between taps and swipes, spacing, punctuation and deleting one glided word.
- [ ] Aim for ≥90% first-choice accuracy at each speed, within 3 percentage points of Gboard or better, and 95th percentile release-to-word time ≤150 ms. Confirm with real thumb strokes.
- [ ] Compare next-word suggestions and inline completion on held-out messages. Require explicit acceptance of completions and no duplicated text when moving the cursor.

## 5. Keep the everyday tools useful

For each row record supported locales, tested devices, offline availability and any Android or provider dependency. Keep common actions within two taps. Limit settings to languages, personal vocabulary and five typing or privacy switches.

| Priority | Capability | Completion check |
| --- | --- | --- |
| Daily | Clipboard history, pins, expiry, paste and editing controls | Pin, paste, expire and clear items. Sensitive clips never enter history. |
| Daily | Emoji search, recents, symbols, multilingual suggestions and language switching | Find an emoji, alternate two languages in a sentence and retain per-language vocabulary. |
| Daily | Voice input and dictation | Start, cancel, insert punctuation and resume typing. Identify the provider and test offline behaviour and missing-provider fallback. |
| Extended | One-handed, floating and split layouts, number pad and hardware keyboard | Switch modes, rotate and return to the original cursor position without losing text. |

Keep network-dependent services outside the keyboard process. Show what leaves the device before an optional handoff. Record unavailable proprietary features as gaps. A provider shortcut counts as partial support until the full task works.

## Release decision

**Daily typing parity** requires sections 1–4 and the daily rows above to pass on real hardware. Maintain a dated feature inventory against the selected Gboard and iOS versions. Full catalogue parity is outside the scope of this fork. Recheck the inventory when either reference keyboard changes.

Before each release, run `./gradlew :app:testRunTestsUnitTest :app:testDebugUnitTest :app:lintDebug :app:assembleNouserlib --continue` with Java 21 available. Compare failures with the baseline, investigate background exceptions and block new regressions. Check cold start, upgrade from the previous signed APK, offline operation, permissions, signing certificate and 16 KB alignment. Publish the checksum, comparison report and known limitations with the tag.

### Reference behaviours

- [Apple keyboard layout, QuickPath and cursor movement](https://support.apple.com/guide/iphone/type-with-the-onscreen-keyboard-iph3c50f96e/ios)
- [Apple correction review, shortcuts and prediction](https://support.apple.com/en-us/104995)
- [Gboard glide typing](https://support.google.com/gboard/answer/2811346?co=GENIE.Platform%3DAndroid)
- [Gboard typing tools](https://support.google.com/gboard/answer/2842292)
