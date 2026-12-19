# Layout and everyday tools

19 December 2026 · GadgetBoard 5.0.2 · English (UK) · Portrait unless noted

## Reference keyboards

The [Gboard listing and screenshots](https://play.google.com/store/apps/details?hl=en_GB&id=com.google.android.inputmethod.latin) and Google's [typing](https://support.google.com/gboard/answer/2842292?co=GENIE.Platform%3DAndroid&hl=en) and [glide](https://support.google.com/gboard/answer/2811346?co=GENIE.Platform%3DAndroid&hl=en) guides informed the cursor gesture, swipe deletion, suggestions and tools. For repeatable comparisons we used **Gboard 12.4.05.482060964-preload-x86_64**, preinstalled on the offline Android 14 image. Google can change features across versions and devices.

Our target is the 6.1-inch [iPhone 14](https://support.apple.com/en-gb/111850) at default zoom. We measured the full portrait messaging screenshot in [Vodafone’s iOS 26 guide](https://deviceguides.vodafone.co.uk/apple/iphone-14-ios-26/messaging/write-and-send-text-messages). It measures 1060 × 2293 pixels. We inferred default zoom from the standard layout. The site does not expose that setting. Apple's guides describe [keyboard gestures and selection](https://support.apple.com/en-euro/guide/iphone/iph3c50f96e/ios) and [corrections, predictions and shortcuts](https://support.apple.com/en-gb/104995).

## Key spacing

We normalised each uncropped screenshot to a width of 390 units, including the navigation area in the vertical measurement. Distances start at the bottom edge of the display. This makes the space for the home indicator or navigation buttons part of the comparison. It does not establish physical key sizes in millimetres.

Each pair shows **iPhone / GadgetBoard** in units of the 390-wide layout. The Android capture for this table was 1170 × 2532 pixels. The width and gap refer to the middle key and its left neighbour.

| Row | Centre above bottom | First letter or Space centre from left | Cap width | Gap | Cap height |
| --- | ---: | ---: | ---: | ---: | ---: |
| Q–P | 261.4 / 261.8 | 24.5 / 24.8 | 32.0 / 31.7 | 5.8 / 5.9 | 43.0 / 42.3 |
| A–L | 207.3 / 207.8 | 43.2 / 43.8 | 31.6 / 31.7 | 6.3 / 5.9 | 43.0 / 42.3 |
| Z–M | 153.4 / 153.8 | 81.3 / 81.5 | 31.6 / 31.7 | 6.3 / 5.9 | 42.7 / 42.3 |
| Space | 99.5 / 99.8 | 195.0 / 195.2 | 183.2 / 183.0 | 6.3 / 6.3 | 43.0 / 42.3 |

The [measurement tool](../../tools/typing-lab/measure.py) checks all 26 letter centres. Each percentage below uses the largest difference. Pitch measures the distance between adjacent row centres. Key height uses the median visible keycap height in each row. The limits are 1% of screen width for the straight-line distance between matching centres and 5% for pitch and height.

| Android width and mode | Centre error | Pitch error | Height error |
| --- | ---: | ---: | ---: |
| 360 dp | 0.57% | 0.74% | 2.56% |
| 360 dp, three buttons | 0.57% | 0.74% | 2.56% |
| 390 dp | 0.27% | 0.19% | 0.70% |
| 390 dp at 3× | 0.20% | 0.19% | 1.63% |
| 390 dp at 3× during typing | 0.20% | 0.19% | 1.63% |
| 390 dp, two languages | 0.27% | 0.19% | 0.70% |
| 390 dp, three buttons | 0.27% | 0.19% | 0.70% |
| 430 dp | 0.24% | 0.93% | 1.63% |
| 390 dp, 145% text | 4.62% | 0.19% | 0.70% |

At 390 dp and 3× density, the furthest letter was 0.78 units from the reference centre. The letter positions stayed fixed when typing started. The standard 360, 390 and 430 dp phone layouts, both navigation modes and the bilingual keyboard met all three geometry limits. At 145% text size, larger controls below Space moved the letter grid upwards. Its spacing remained within range, but the centres missed the 1% target.

The [grid check](../../tools/typing-lab/platform_checks.py) tapped all 26 visible letter centres on each of eight layouts. All 208 taps produced the intended letters. The test covered 360, 390 and 430 dp, 145% text, dark mode, three buttons, landscape and an 800 dp tablet. It checks centre taps only. Thumb precision along key edges, reach and vibration still need a physical phone.

[Full geometry including centres, widths and heights](geometry.json) · [Two-day physical phone test](../phone-trial.md)

## Everyday checks

The signed build ran offline on a disposable Android 14 x86-64 emulator. The standard device for these checks used 585 × 1266 pixels at 240 dpi. We tested 20 editing tasks in an Android EditText and repeated them with the web-text input flag. Both runs passed all 20 tasks. WebView and Chrome 113.0.5672.136 also corrected “my freind” and restored the typed spelling on Backspace. Chrome used a local test page on the development machine.

| Task | What the test exercised | Scope |
| --- | --- | --- |
| Correction | One backspace or the temporary strip action restores the original. Cursor movement cancels stale actions. | UK and US spelling. Editors control underlines and editable spans. |
| Cursor and deletion | Space slide, held trackpad, two-finger selection across the anchor, swipe deletion, cancellation, recovery, double space, accents, symbol shortcuts and caps lock | English QWERTY. The two Android input types share the same gesture suite. |
| Completion | Faint preview at the caret with explicit acceptance in the strip, cursor movement without duplication and next-word insertion | English. The preview depends on the editor reporting a visible caret. |
| Words and shortcuts | Add, use, edit or delete an entry, forget learning and keep saved vocabulary separate | Local Android user dictionary, including a Spanish-only shortcut. |
| Two languages | Type “today quiero coffee”, switching twice in one sentence | English and Spanish. Other languages depend on available offline dictionaries. |
| Emoji | Find a standard emoji and reuse it from recents | Search uses bundled Unicode CLDR names. No external catalogue. |
| Clipboard | Paste, pin, unpin, clear, expire and reject clips flagged as sensitive or copied during private typing | All languages. Android supplies the sensitive flag. Unmarked secrets can still appear in history. |
| Layouts | One hand, split, floating, move, resize, rotate, return to the cursor, number pad and hardware key events | The keyboard uses the space Android makes available. Hardware events were injected. |
| Voice | Identify a provider, handle none, cancel, insert a punctuated phrase and continue typing | The test voice keyboard runs only in the lab. Real speech recognition, supported languages, privacy and offline use depend on the selected provider. |

With TalkBack 14.2.0.618048417 enabled, the accessibility tree exposed all 26 letters plus Space, Delete, Emoji and Full stop. An accessibility focus request survived a node refresh and activating the key inserted “q”. Speech output, navigation by ear and physical haptics still need independent testing.

The APK includes dictionaries for Bulgarian, Bengali, German, Greek, UK and US English, Spanish, French, Hungarian, Italian, Dutch, Polish, Brazilian and European Portuguese, Romanian, Russian, Swedish and Turkish. English spelling rules and the next-word table apply to English only. Bundling a dictionary gives no guarantee about its correction quality.
