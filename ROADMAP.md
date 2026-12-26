# GadgetBoard goals and parity roadmap

**Product goal** — Finish a message, edit a document or sign in without fighting the keyboard. Keep the keys within easy reach, respond to taps and swipes promptly and protect what people type. Keep the iOS styling and use Gboard’s four-row portrait layout as the reference for Android phones. Aim to beat Gboard on everyday UK English corrections while keeping intended words intact and mistakes easy to undo.

**Scope** — UK and US English, local spelling and glide, emoji, GIFs in compatible apps, dictation and one short settings page. Number and PIN fields have their own keypad. Leave out the optional keypad shortcut, clipboard history, keyboard tool pages, one-handed, split and floating keyboards, dictionary downloads, a separate spell checker, handwriting, scanning, translation and writing assistants.

**v5.1.8** — Keep the iOS colours and rounded keys on a four-row Android grid. Move emoji beside Space and dictation to the toolbar. Show digit hints on the top row and keep the keys clear of Android navigation controls.

**v5.1.7** — Show lowercase letters on the keys until Shift or Caps Lock is active.

**v5.1.6** — Restore the outlined Shift arrow for lowercase. A filled arrow indicates temporary Shift and an underline indicates Caps Lock.

**v5.1.5** — [Keep the keys level](docs/typing-v5.1.5/layout.md) in password, number and PIN fields. Give Space the room previously occupied by the 12/34 button. Centre Android’s inline autofill suggestions in the word strip. Check typing after emoji search, GIFs and microphone permission prompts. [Compare everyday UK typing](docs/typing-v5.1.5/README.md) with 5.1.4 and Gboard, including unwanted replacements.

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
- [ ] Compare the tagged APK, each candidate and Gboard on the same Android phone. Record device, OS, keyboard version, locale, display scale, orientation and learning state.
- [x] Start with English UK and US. Use synthetic or licensed examples. Keep personal examples local and opt-in. Never collect normal keystrokes, passwords or clipboard contents for testing.
- [x] Reserve 500 typos in short contexts and 1,000 correctly typed controls per locale. Exclude development word families. Include phonetic spellings, swapped or missing letters, extra letters, missing spaces and regional variants. Score contractions, slang, names, cases that should stay unchanged and full messages separately.
- [x] Replay 500 complete UK English sentences with one generated error and 500 clean versions. Compare the text that reached the editor.
- [ ] Repeat the full sentence comparison for US English when changing US spelling behaviour.
- [ ] Save counts by error type, missed examples and regressions in a versioned report. Run clean profiles and learned profiles separately. Report ties and uncertainty when results are close.

The [typing lab](tools/typing-lab/README.md) runs independently of the keyboard. The [first baseline](docs/typing-baseline.md) used pilot vocabulary. The [matched comparison](docs/typing-v5.0.2/spelling.md) uses the same revised fixtures for both releases. The controlled set uses words in short contexts. Full messages, practice examples and ambiguous spellings have their own scores.

## 2. Make autocorrect trustworthy

- [x] Extend spelling suggestions beyond the small exception list. Generate candidates from keyboard distance, sound-alike spellings, omitted letters and word boundaries. Rank using local word frequency and preceding words.
- [x] Keep the original visible in the suggestion strip. Offer alternatives like “their” and “there” without silently choosing a meaning. Check case, apostrophes, punctuation, saved words and deliberate corrections.
- [x] Make one backspace undo the last correction. Prevent immediate reapplication. Use Android correction spans where editors support them and keep a temporary restore action in the strip.
- [x] Test personal vocabulary, shortcuts, forgetting a word and clearing learned data. Disable correction and learning in password fields. Respect private mode and editor restrictions. Test addresses, URLs and code-like tokens.
- [x] Keep generative writing tools out of the keyboard. A [small offline table](docs/typing-v5.0.2/spelling.md#predictions-after-a-space) offers next words after a space. It cannot silently rewrite a sentence. Reconsider a model only with evidence of better typing, measured latency and energy use, a suitable licence and no loss of privacy.

Use these targets to spot regressions. Include real typing slips and clean text as well as generated errors. Prioritise issues that interrupt typing over improving a score on a fixed list.

| Measure | Target in each locale |
| --- | --- |
| Intended word committed after space or punctuation | ≥90% of unambiguous typos and within 2 percentage points of Gboard or better |
| Intended word among first three suggestions | ≥97% of unambiguous typos |
| Correct input changed incorrectly | ≤5 per 1,000 controls and no worse than Gboard |
| Protected input changed or sensitive text learned | Zero in the dedicated test set |
| Undo restores exact spelling and case | 100% of scripted cases |
| Time from key press to visible suggestions | 95th percentile ≤100 ms on the reference Android phone |

## 3. Check reach and editing on Android

- [x] Measure the iPhone 14 reference at an assumed default zoom. [Compare screenshots](docs/typing-v5.0.2/layout.md) at equal usable width, including centres, row heights, gutters, spacebar and bottom inset.
- [x] [Compare all four rows](tools/typing-lab/README.md#screen-measurements) with the Android reference. At 1080 px wide the [dark keyboard](docs/keyboard/dark.png) places all 34 key centres within 1.2 px of Gboard and matches the 414 px spacebar.
- [x] Tune visible keycaps and touch targets separately. Target letter centres within 1% of usable width and row heights within 5% on standard portrait phones. Document Android inset differences and keep letters still as suggestions appear.
- [x] Test 360, 390 and 430 dp widths, 145% text, both navigation modes, landscape and a tablet. Check all 26 centre taps on each grid. Check TalkBack focus and key activation.
- [x] Verify spacebar cursor movement, selection, swipe deletion and recovery, double-space punctuation, rapid shift and caps lock, accents and symbol shortcuts in Android text and web-text fields. Test correction and undo in WebView and Chrome.
- [ ] Confirm physical sizing on the reference phone. Check key edges, clipping, contrast, TalkBack speech, vibration, one-handed reach and the full editing sequence in everyday chat, browser and document apps.
- [ ] Type the same 20 short messages on each phone in alternating order. Record elapsed time, unintended taps and manual repairs. Repeat on two days. Aim for no more repairs than the preferred keyboard and median time within 10% or faster.

## 4. Make glide and predictions reliable

- [x] Replay 200 words at three speeds through `glide_decoder.h`. Cover clean, noisy, offset and paused paths. Verify the same T to O path at 155 and 315 ms on Android.
- [x] Include the actual release point and check the segments between sparse samples. Test switching between taps and swipes, spacing, punctuation and deleting a glided word.
- [ ] Evaluate endpoint weighting and contextual ranking on fresh paths with repeated letters, sharp corners and short strokes. Retain changes only if they improve held-out accuracy without extra accidental swipes.
- [ ] Aim for ≥90% first-choice accuracy at each speed, within 3 percentage points of Gboard or better, and 95th percentile release-to-word time ≤150 ms. Confirm with real thumb strokes.
- [ ] Compare next-word suggestions and inline completion on held-out messages. Require explicit acceptance of completions and no duplicated text when moving the cursor.

## 5. Keep the everyday tools useful

The [5.0.2 inventory](docs/typing-v5.0.2/layout.md#everyday-checks) describes the older build. Keep common actions within two taps. The current settings page has languages, personal vocabulary, a test field and four switches for autocorrect, swipe typing, vibration and private typing.

| Everyday task | Completion check |
| --- | --- |
| Chat, documents and browser forms | Type, select, delete and undo with touch and hardware keys. Keep the cursor and draft when changing fields. |
| Passwords and number entry | Open each field directly and switch between them. Keep keys above Android’s controls from the first frame in both navigation modes. Check the system dismiss button. |
| Password managers | Centre inline offers, select an account, fill and dismiss. Clear the offer on a field change. Verify with a test provider and on a phone with Proton Pass. |
| Emoji, symbols and language switching | Search, insert, reuse a recent emoji and return to letters. Switch between UK and US English in the same sentence. |
| GIFs | Offer the picker only in compatible editors. Test insertion online. Check that an offline failure leaves the draft intact. |
| Dictation | Check granting and declining microphone access. Start, cancel, insert punctuation and resume typing. Test missing recognition services. |

Keep typing, prediction, swipe decoding and emoji search local. Document how opening GIFs or using a speech service affects privacy and network use.

## Release decision

Judge daily use by time, repairs and comfort on a physical phone. Track layout, editing, privacy, glide and the everyday tasks above alongside spelling. Keep emulator results separate from [phone trials](docs/phone-trial.md).

Before each release, run `./gradlew :app:testRunTestsUnitTest :app:testDebugUnitTest :app:lintDebug :app:assembleNouserlib --continue` with Java 21 available. Compare failures with the baseline, investigate background exceptions and block new regressions. Check cold start, upgrade from the previous signed APK, offline operation, permissions, signing certificate and 16 KB alignment. Publish the checksum, comparison report and known limitations with the tag.

### Reference behaviours

- [Apple keyboard layout, QuickPath and cursor movement](https://support.apple.com/guide/iphone/type-with-the-onscreen-keyboard-iph3c50f96e/ios)
- [Apple correction review, shortcuts and prediction](https://support.apple.com/en-us/104995)
- [Gboard glide typing](https://support.google.com/gboard/answer/2811346?co=GENIE.Platform%3DAndroid)
- [Gboard typing tools](https://support.google.com/gboard/answer/2842292)
