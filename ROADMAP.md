# GadgetBoard goals and parity roadmap

**Product goal** — Type a message with fewer interruptions. Fix common spelling errors automatically, leave intentional words alone and make any wrong correction easy to reverse. Prioritise iPhone key placement and editing gestures, then Gboard’s typing tools. Keep the default keyboard offline, open source and ready to use after setup.

**Scope for GadgetBoard** — Six things only: a keyboard with autocorrect and swipe typing, an emoji picker, a GIF picker, speech-to-text, one minimal settings page and the release itself. English (UK) and English (US), no writing assistant. Exclude clipboard history, keyboard tool pages, one-handed/split/floating keyboards, number pads, dictionary downloads, spell checking, handwriting, scanning and translation. Do not add extra tools just to match a feature list.

**v5.1.5 candidate** — Improve UK spelling with local dictionaries. Measure missed corrections and unwanted changes [alongside 5.1.4 and Gboard](docs/typing-v5.1.5/README.md). Keep the keys at the same height when switching into password, number and PIN fields. Give Space the room previously used by the extra 12/34 button on the symbols page. Fields that request numbers still open the keypad. Centre Android’s inline autofill suggestions in the word strip.

**v5.1.4 (19 December 2026)** — Keeps the keyboard touch region above the gesture-bar strip so Android's system down-arrow to dismiss the keyboard is not swallowed by the accessory row.

**v5.1.3 (19 December 2026)** — Rounds the keyboard top corners, matches the iPhone suggestion-strip height and text size, trims letter labels and sizes the outlined emoji and microphone icons to the reference. Removes the stray grey focus patch behind the emoji key.

**v5.1.2 (19 December 2026)** — Finishes the iPhone-style look: capital keycap letters, flatter 10 dp rounded keys and plain outlined emoji/microphone icons. Rebuilds the emoji picker as a Search Emoji field at the top, five rows of emoji and a bottom bar with ABC, category icons, GIF and delete; opens on smileys with no clipped row.

**v5.1.1 (19 December 2026)** — Fixes the bottom strip reported on Android 17: GIF search moves into the emoji picker (ABC, search, GIF, space, delete), and the emoji/mic accessory row stays compact under the keys with a gesture-bar cushion instead of leaving an empty band that lifted the keyboard and put emoji taps in the system gesture area. Keyboard 5.1.1 ships as a patch on the 5.1.0 build.

**v5.1.0 (19 December 2026)** — Matches the iPhone 14 iOS 26 keyboard’s light/dark palette, key rows, blank spacebar, suggestion strip and emoji/mic accessory row; drops to en-GB + en-US dictionaries, layouts and translations; adds a KLIPY GIF picker and on-keyboard dictation. Verified results and remaining hardware checks are in the [5.1.0 report](docs/typing-v5.1/README.md).

## Where v5.0.1 started

[Release v5.0.1](https://github.com/hermes-gadget/GadgetBoard/releases/tag/v5.0.1) uses commit `b6e57c9f`. Android shows 4.3-beta2 (4301). GadgetBoard keeps the application ID `helium314.keyboard.personal`. Version 5.0.2 (5002) must use the same signing certificate.

| Area | What we observed | What remains unknown |
| --- | --- | --- |
| English corrections | Seven example misspellings corrected on Android 14. Backspace restored “Teh”. “their”, “there” and “weird” survived unchanged. | Accuracy on unseen sentences, names and ambiguous words |
| Layout | Four rows, spaced keys, light and dark themes, six settings sections | Measured iPhone geometry and real thumb accuracy |
| Glide | A quick T to O stroke produced “To”. A slower one produced “I”. | Reliability across speeds, layouts and devices |
| Quality | Local CI variant passed 198 tests. Debug passed 193. | Five debug failures, dispatcher exceptions and 68 missing TalkBack translations need triage |

These were initial smoke tests. A tick records an implemented or tested item. See the [5.0.2 results](docs/typing-v5.0.2/README.md) for the numerical targets and the [phone trial](docs/phone-trial.md) for outstanding hardware checks.

## 1. Establish a fair comparison

- [x] Build a repeatable Android editor test that sends real key taps, spaces, punctuation, backspace and timed swipe paths. Recalculate coordinates whenever the keyboard or navigation bar changes size.
- [ ] Compare the tagged APK, each candidate and Gboard on the same Android phone. Use an iPhone of similar usable width for touch layout and manual typing comparisons. Record device, OS, keyboard version, locale, display scale, orientation and learning state.
- [x] Start with English UK and US. Use synthetic or licensed examples. Keep personal examples local and opt-in. Never collect normal keystrokes, passwords or clipboard contents for testing.
- [x] Reserve 500 typos in short contexts and 1,000 correctly typed controls per locale. Exclude development word families. Include phonetic spellings, swapped or missing letters, extra letters, missing spaces and regional variants. Score contractions, slang, names, cases that should stay unchanged and full messages separately.
- [ ] Extend the 20-message replay to 500 unseen complete typo sentences per locale. A supplied prefix isolates the final word but misses earlier mistakes in a sentence.
- [ ] Save counts by error type, missed examples and regressions in a versioned report. Run clean profiles and learned profiles separately. Report ties and uncertainty when results are close.

The [typing lab](tools/typing-lab/README.md) runs independently of the keyboard. The [first baseline](docs/typing-baseline.md) used pilot vocabulary. The [matched comparison](docs/typing-v5.0.2/spelling.md) uses the same revised fixtures for both releases. The controlled set uses words in short contexts. Full messages, practice examples and ambiguous spellings have their own scores.

## 2. Make autocorrect trustworthy

- [x] Extend spelling suggestions beyond the small exception list. Generate candidates from keyboard distance, sound-alike spellings, omitted letters and word boundaries. Rank using local word frequency and preceding words.
- [x] Keep the original visible in the suggestion strip. Offer alternatives like “their” and “there” without silently choosing a meaning. Check case, apostrophes, punctuation, saved words and deliberate corrections.
- [x] Make one backspace undo the last correction. Prevent immediate reapplication. Use Android correction spans where editors support them and keep a temporary restore action in the strip.
- [x] Test personal vocabulary, shortcuts, forgetting a word and clearing learned data. Disable correction and learning in password fields. Respect private mode and editor restrictions. Test addresses, URLs and code-like tokens.
- [x] Keep generative writing tools out of the keyboard. A [small offline table](docs/typing-v5.0.2/spelling.md#predictions-after-a-space) offers next words after a space. It cannot silently rewrite a sentence. Reconsider a model only with evidence of better typing, measured latency and energy use, a suitable licence and no loss of privacy.

| Measure | Proposed passing result in each locale |
| --- | --- |
| Intended word committed after space or punctuation | ≥90% of unambiguous typos and within 2 percentage points of Gboard or better |
| Intended word among first three suggestions | ≥97% of unambiguous typos |
| Correct input changed incorrectly | ≤5 per 1,000 controls and no worse than Gboard |
| Protected input changed or sensitive text learned | Zero in the dedicated test set |
| Undo restores exact spelling and case | 100% of scripted cases |
| Time from key press to visible suggestions | 95th percentile ≤100 ms on the reference Android phone |

## 3. Match iPhone reach and editing

- [x] Measure the iPhone 14 reference at an assumed default zoom. [Compare screenshots](docs/typing-v5.0.2/layout.md) at equal usable width, including centres, row heights, gutters, spacebar and bottom inset.
- [x] Tune visible keycaps and touch targets separately. Target letter centres within 1% of usable width and row heights within 5% on standard portrait phones. Document Android inset differences and keep letters still as suggestions appear.
- [x] Test 360, 390 and 430 dp widths, 145% text, both navigation modes, landscape and a tablet. Check all 26 centre taps on each grid. Check TalkBack focus and key activation.
- [x] Verify spacebar cursor movement, selection, swipe deletion and recovery, double-space punctuation, rapid shift and caps lock, accents and symbol shortcuts in Android text and web-text fields. Test correction and undo in WebView and Chrome.
- [ ] Confirm physical sizing on the reference phone. Check key edges, clipping, contrast, TalkBack speech, vibration, one-handed reach and the full editing sequence in everyday chat, browser and document apps. Large text shifts the grid above the reference position.
- [ ] Type the same 20 short messages on each phone in alternating order. Record elapsed time, unintended taps and manual repairs. Repeat on two days. Aim for no more repairs than the preferred keyboard and median time within 10% or faster.

## 4. Make glide and predictions reliable

- [x] Replay 200 words at three speeds through `glide_decoder.h`. Cover clean, noisy, offset and paused paths. Verify the same T to O path at 155 and 315 ms on Android.
- [x] Include the actual release point and check the segments between sparse samples. Test switching between taps and swipes, spacing, punctuation and deleting a glided word.
- [ ] Evaluate endpoint weighting and contextual ranking on fresh paths with repeated letters, sharp corners and short strokes. Retain changes only if they improve held-out accuracy without extra accidental swipes.
- [ ] Aim for ≥90% first-choice accuracy at each speed, within 3 percentage points of Gboard or better, and 95th percentile release-to-word time ≤150 ms. Confirm with real thumb strokes.
- [ ] Compare next-word suggestions and inline completion on held-out messages. Require explicit acceptance of completions and no duplicated text when moving the cursor.

## 5. Keep the everyday tools useful

The [feature inventory](docs/typing-v5.0.2/layout.md#everyday-checks) records the tested devices, locales and provider dependencies. Keep common actions within two taps. Limit settings to languages, personal vocabulary and five typing or privacy switches.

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
