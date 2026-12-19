# GadgetBoard 5.1.x test results

19 December 2026 · [Typing lab](../../tools/typing-lab/README.md) · [Key positions and palette](layout.md) · [Spelling and glide](spelling.md) · [Baseline](baseline.md) · [Project goals](../../ROADMAP.md)

GadgetBoard 5.1.0 matches the iPhone 14 iOS 26 keyboard and keeps six capabilities: the keyboard with autocorrect and swipe typing, an emoji picker, a GIF picker, speech-to-text, one settings page and the release itself. Everything else (clipboard history, the keyboard tools page, dictionary downloads, spell checker, extra languages, one-handed/split/floating keyboards, number pad and D-pad) is removed from the keyboard’s visible paths; its assets and strings are removed from the release APK. Dormant engine branches for floating, one-handed, split and number-row modes remain in code with no shipped setting or layout reaching them; the clipboard class now only reads the current plain-text clip for paste, with no history.

## 5.1.4 fixes (19 December 2026)

- **System down-arrow to dismiss the keyboard** — `KeyboardSwitcher.updateInsets` now ends the touchable region at the keyboard content (subtracting the overlay gesture cushion when present) instead of extending 100 px below it. The gesture-bar strip and its system hide-keyboard button therefore stay outside the IME touch region and keep receiving taps instead of being swallowed by the accessory hit boxes. Verified on the Android 14 emulator debug build: emoji key still opens the picker; system down-chevron hides the keyboard (`mInputShown` true → false). Gate: 247 tests × 2 variants, 0 failures; lint 0 errors / 125 warnings / 1 hint.

## 5.1.3 fixes (19 December 2026)

Measured 5.1.2 against the iOS light reference at 390 units and closed the remaining geometry gaps:

- Keyboard panel top corners are rounded at 10 dp, so the background curves where the keyboard meets the app (letter keyboard and emoji picker). The keyboard top sits at 809 px in the normalised 619 px reference, matching the reference's 809 px.
- Suggestion strip height is 51 dp (reference ~52 dp) with 16 dp suggestion text: suggestion text spans y 837–859 vs the reference 838–856; the baseline gap to the first key row matches.
- Letter-label ratio trimmed to 52%; capital Q measures 23×29 px vs the reference 19×28 (Inter’s Q is wider than SF Pro).
- Accessory icons use a 40 dp box: emoji glyph 42×41 px vs reference 43×43; microphone 31×40 px vs 30×45; horizontal positions match (emoji x 46–87 vs 46–89; mic x 537–567 vs 536–566). Disabled Android’s default focus highlight, removing the grey rectangle that appeared behind the emoji key.
- Emoji cell height factor set to 0.68 so five rows still fill the picker grid after the strip grew.
- Android 17 edge-to-edge inset padding is cleared from the keyboard containers (`InputView`, the main frame and `KeyboardWrapperView`, including the keyboard view), and the wrapper is clamped to the visible keyboard height when keys are showing. This removes the empty band that pushed the key rows high above the emoji row on 5.1.2. The API 37 emulator on this VM crashes SurfaceFlinger (`hasReadColorBufferDma`) during input, so this specific Android 17 layout fix could not be screenshot-verified here; Android 14 layout is unchanged (rows and accessory positions identical before/after) and the fix targets only system-applied bottom padding.
- Gate: 247 tests × 2 variants, 0 failures; lint 0 errors / 125 warnings / 1 hint. Verified on the Android 14 emulator debug build: rounded top corners on letter keyboard and emoji picker, suggestion strip with suggestions, emoji picker five rows intact.

## 5.1.2 fixes (19 December 2026)

Ben reported that the keyboard still did not look like iOS, that the emoji/mic controls should sit plainly at the bottom left/right, and that the emoji picker was poor.

- **Keyboard** — alphabet keycaps display capital letters like iPhone (typing output still follows shift); rounded keycap radius is 10 dp with no dark bottom bevel; shift is a solid arrow; the accessory row is a plain outlined emoji icon bottom-left and outlined microphone bottom-right on the keyboard background, with no dark circular button.
- **Emoji picker** — new layout: rounded Search Emoji field at the top (opens the emoji search activity), a five-row eight-column grid that fills the picker without peeking/clipping, and a bottom bar with **ABC**, the category tabs (recent, smileys, people, nature, food, travel, activities, objects, symbols, flags), **GIF** and delete. It always opens on the smileys tab. The old top category strip, spacebar and separate search key are gone. A 24 dp home-indicator cushion sits below the bar.
- **Verified on the Android 14 emulator debug build:** tapping an emoji inserted it into the field; **ABC** returned to the letter keyboard; **GIF** launched `GifSearchActivity`; the search field launched `EmojiSearchActivity`; dark mode uses the iOS dark palette. Unit gate: 247 tests x2 variants, 0 failures; parser expectations updated for capital display labels.

## 5.1.1 fixes (19 December 2026)

Issues reported on the signed 5.1.0 build on Android 17:

- **GIF placement** — the GIF entry moved out of the accessory strip and into the emoji picker bottom row (`ABC`, emoji search, `GIF`, space, delete), so GIF search opens from inside the emoji picker. The accessory strip below the keys is emoji on the left and mic on the right, with no centred label.
- **Empty band / raised keyboard** — `PhoneGeometry.accessoryHeight` now keeps the accessory row compact (44 dp content band) when an edge-to-edge IME window reports no navigation inset, adding a 24 dp bottom cushion for the gesture bar instead of expanding to the 72 dp band. The keys return to the bottom of the screen and the emoji/mic controls sit directly below them.
- **Emoji tap closing the keyboard** — the emoji control no longer sits inside the bottom gesture area, so taps reach the key instead of falling through to the app and dismissing the IME. Verified on the emulator with a forced edge-to-edge (navigation inset 0) layout: the emoji picker opens from the accessory row's emoji key.
- **GIF inside emoji picker flow** — verified on the Android 14 emulator with the KLIPY key configured: emoji key → emoji picker → GIF key → trending GIFs load (3-column grid, “Powered by KLIPY”) → tap first result commits `image/gif` (615,271 bytes, `GIF89a`) to the test editor and the emoji picker stays open.
- Unit gate added `missingNavigationInsetKeepsCompactRowWithGestureCushion`; test counts unchanged at 247 per variant.

## What changed from 5.0.2

- **Look and dimensions** — iOS 26 light palette (`#CFD1D0` background, `#FEFEFE` keys, near-black labels and `#DEDEDE` key edge) and dark palette (`#1C1C1E` background, `#48484A` keys, white labels), rounded keycaps, blank spacebar, `123` / space / return bottom row, three-cell suggestion strip with hairline dividers and no tool button, and the accessory row with an outlined emoji on the left and an outlined microphone on the right. Inter is bundled for the keyboard and suggestion strip (SIL OFL 1.1, shown in the licence dialogue).
- **Settings** — one page with Languages, My words & shortcuts and four switches: Autocorrect, Swipe to type, Vibrate, Private typing.
- **Languages** — English (UK) and English (US) only. The other 16 dictionaries, non-English emoji-search tables, layouts, locale key text, and 117 translated value directories are gone. Release resource shrinking removes the unused strings and drawables.
- **GIF picker** — the **GIF** control in the emoji picker’s bottom row opens a KLIPY-backed trending/search panel (3-column grid, “Powered by KLIPY”). It does not touch the network unless opened and only appears useful where the current editor advertises `image/gif` (or `image/*`). A GIF is saved to the app cache and committed with `commitContent`.
- **Dictation** — the microphone key starts Android’s `SpeechRecognizer` directly (on-device recognizer when available on Android 13+), shows partial text as composing text, commits the final result, and cancels cleanly on a second tap or a field change. First use asks for microphone permission once.
- **Removed** — clipboard history (database, provider, UI, prefs), keyboard tools page, dictionary download/import UI and `StuffReceiver` dictionary broadcasts, Android spell-checker service, bundled lexicon extras, the old voice-keyboard hand-off and every settings entry for those features.

## Measured results

### Key geometry (390 dp portrait, light)

Measured with `tools/typing-lab/measure.py` against the iPhone 14 iOS 26 reference (619×1340 screenshot copied to 390 units):

| Measure | Result | Limit |
| --- | ---: | ---: |
| Letter centre error (max, % of width) | 0.25% | 1% |
| Pitch error | 0.75% | 5% |
| Key height error | 0.23% | 5% |

Font-scale invariance was re-measured on the signed 5.1.0 build at 100%, 145% and 200% text size: all three measured 0.25% centre error, 0.75% pitch error and 0.23% height error, `in_target=true`. Letter and symbol sizes are in `dp`, not `sp`. The layout, palette and geometry are described in [layout.md](layout.md).

### Spelling and glide (native ranking, re-run on 5.1.0)

The spelling and glide engine is unchanged from 5.0.2; the trimmed asset set was re-run to confirm the bundled English dictionaries still load. Results match the 5.0.2 documented native numbers:

| Locale | Typos corrected to the intended word (native ranking) | Top three | Controls kept |
| --- | ---: | ---: | ---: |
| en-GB | 476/500 (95.2%) | 497/500 | 998/1000 |
| en-US | 472/500 (94.4%) | 494/500 | 999/1000 |

Glide at 155/315/550 ms: 191/196/197 of 200.

These are engine ranking numbers. The Android end-to-end suite was not repeated on 5.1.0 because the policy and dictionaries are unchanged; the 5.0.2 Android numbers in [docs/typing-v5.0.2](../typing-v5.0.2/README.md) and the development Android captures (475/500 en-GB corrections, 937/938 controls) remain the reference for what the user sees.

### GIF picker (Android 14 emulator, 2026-12-19)

Verified with a debug-only test editor that declares `image/gif` and records `commitContent` bytes:

- KLIPY trending and a typed search loaded thumbnail grids in the panel above the keyboard.
- Selecting a result downloaded `image/gif` 615,271 bytes (first six bytes `GIF89a`) through the app cache and delivered it to the editor via `commitContent` after the original field regained focus.
- Tapping **GIF** in a field that does not advertise GIF support shows the “This field can’t accept that file.” toast and does not open the panel (re-verified on the signed 5.1.0 build in the settings test field).
- Builds read `GIF_API_KEY` from the environment at build time; an empty value leaves the GIF panel reporting a missing key. The 5.1.0 APK was built with a KLIPY test-mode key (100 requests/hour) embedded in the APK and must be treated as public; replace it with a production key for higher limits. KLIPY attribution is shown in the panel.

### Dictation (Android 14 emulator, 2026-12-19)

- First microphone tap raised the system microphone permission prompt; granting it was remembered as “While using the app”.
- A second tap started Android’s recognition service (the Google speech services package on the emulator loaded the offline recognizer and opened the microphone).
- A further tap cancelled the session without a crash; cancelling/clearing composing text and the no-service/error toast paths are implemented in `DictationController`.
- Live recognition accuracy, offline availability and the final inserted text require a physical phone with microphone audio; the emulator was launched with `-no-audio` and cannot supply speech.

### Local and release checks

Final gate (2026-12-19, fresh `app/build/test-results`, JDK 21):

- `testDebugUnitTest`: **240 tests, 0 failures, 0 errors** (includes `KlipyGifsTest` and `GifSearchReturnTest`; removed spell-checker, Hangul, non-English layout, dictionary-link and clipboard tests).
- `testRunTestsUnitTest`: **240 tests, 0 failures, 0 errors**.
- `lintDebug`: **0 errors**, 118 warnings, 1 hint.
- `assembleNouserlib`: unsigned `GadgetBoard_5.1.0-nouserlib.apk` 7,362,782 bytes.
- Typing-lab tool self-tests: native suite and glide re-runs as above.

## Release checks

- Signed APK: `GadgetBoard-5.1.0.apk`, **7,408,517 bytes**; SHA-256 `5be219937793ec909976f04e762031053a3d5a1a9d09933f0b4d7a8c5e146497`.
- Package `helium314.keyboard.personal`, versionCode **5100**, versionName **5.1.0**; minSdk 21, targetSdk 37.
- Signing certificate SHA-256 `81d4b97e6a8d72d65db2a2636201b8ae3e41955e735fa23b703b139e911a13aa` (`CN=HeliBoard Personal`), same as 5.0.2 for in-place upgrade; `verify_personal_apk.py --previous` passed.
- Permissions: `READ_USER_DICTIONARY`, `WRITE_USER_DICTIONARY`, `RECEIVE_BOOT_COMPLETED`, `VIBRATE`, `INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, plus the app’s own `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` from AndroidX.
- APK contents: only en-GB/en-US dictionaries, English emoji search, shared English key texts and the layouts the English QWERTY flow loads; no other languages, no models, no clipboard database.
- Android 14 emulator: clean install of signed v5.0.2 → in-place upgrade to signed 5.1.0 succeeded; versionName 5.1.0 shown in settings; the four switches, light/dark keyboards, emoji picker and autocorrect suggestion (“definitely” for “definatly”) all worked on the release build.
- Screenshots in `fastlane/.../phoneScreenshots/` refreshed from the release build.
- Not repeated for 5.1.0: Android 17 16 KB-page clean install (no 5.1.0-specific native change), landscape/tablet layout, physical-phone trials. The 5.0.2 upgrade path on a phone with existing prefs follows the same `AppUpgrade` code (`retirePersonalControls`).

### Still to verify on a physical phone

- Live dictation accuracy and whether the phone has an on-device en-GB recognizer.
- GIF insertion in real messaging apps (WhatsApp/Signal/Telegram) and whether they advertise `image/gif`.
- Thumb reach/accuracy, vibration feel, TalkBack speech and real-world typing speed (see [phone trial](../phone-trial.md)).
- Landscape/tablet generic layout after the language and asset trim.
