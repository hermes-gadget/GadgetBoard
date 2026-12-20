# Keyboard position and password managers

## Why the last row moved

An ordinary text field had an extra strip for emoji and dictation. When a field hid those actions, the keys took their place. On the Android 17 test phone, the system also put input-method controls over the bottom of the keyboard. The gesture bar reported 24 dp, while the caption bar covered 48 dp and intercepted touches there. Measuring only the gesture handle missed the rest of that area.

[KeyboardFrame](../../app/src/main/java/helium314/keyboard/keyboard/KeyboardFrame.kt) now uses the bottom edge of the combined navigation and caption bars. The input view reserves only the portion that overlaps its own window. The touchable region stops above that space. The [phone layout](../../app/src/main/java/helium314/keyboard/keyboard/PhoneTypingRow.kt) keeps the same room below the keys when it hides the actions. Compact layouts also clear the system controls.

The symbol pages give Space the extra width freed by the 12/34 key. An editor asking for numbers still gets a keypad, including immediately after the emoji picker.

## How much room is there below the keys?

We installed the signed 5.1.4 APK, upgraded to 5.1.5 in place, and used Android 14 and Android 17 Google APIs emulators at 1080 × 2410 pixels, 440 dpi, in portrait. The numbers measure the distance in Android dp from the lower edge of a key face to the bottom of the screen, including system controls. See the [per-layout measurements](layout-counts.json).

| Field | 5.1.4 Android 14 | 5.1.4 Android 17 | 5.1.5 on both |
| --- | ---: | ---: | ---: |
| Ordinary text | 80.0 | 68.7 | 80.0 |
| Password | 58.9 | 10.9 | 80.0 |
| Number | 58.5 | 10.2 | 80.0 |
| PIN | 58.5 | 10.2 | 80.0 |

Both gesture navigation and three-button navigation gave **80.0 dp** clearance and **100.9 dp** to the last row’s centre in 5.1.5 across 33 screenshots per configuration. The checks cover opening the keyboard, changing fields without closing it, both symbol pages, decimal and signed input, phone numbers, dates, times, email, URLs, names, addresses, web fields and messages. They also enter 10 on the number pad, test the system dismiss arrow, and compare the top edge before and after opening emoji.

### First frame

A new keyboard view can attach to an existing window before it receives its share of the system insets. In a development build that waited until after layout to ask for them, a live change to navigation mode briefly produced an 805 px or 871 px keyboard before it reached 937 px. The keyboard now requests insets on attachment and keeps the combined height of the actions and system bar steady as those insets arrive.

With system animations off, we recorded the editor’s IME inset on every animation callback from its first positive value. Each run restarted the same editor 21 times, 350 ms apart. We tested both navigation modes and switched between them six times on each Android version, starting in number, PIN and password fields. On Android 17 we repeated the series from six starting fields. All **9,295** samples across **462** field changes measured **937 px**, including the first sample of each run. On 5.1.4 a run of 21 field changes on Android 14 ranged from 882 to 937 px. This tests movement after the keyboard appears. It does not measure how quickly Android starts the keyboard process.

### Other screens and touch targets

| Android 17 profile | Clearance in dp across seven field states |
| --- | ---: |
| 360 × 800 dp | 75.3 |
| 360 × 560 dp | 49.3 |
| 844 × 390 dp, landscape | 48.7 |
| 800 × 1152 dp, tablet | 68.0 |

Short and wide layouts omit the phone actions. The seven states include normal text, password, number, PIN, phone, decimal and return to text. Backspace, Q and P stay usable for sliding from the sides, while [Android Back](https://developer.android.com/develop/ui/views/touch-and-input/gestures/gesturenav) still works at the side of the editor. We checked this by starting each gesture 12 dp from the edge.

The [iPhone 14 reference](../typing-v5.0.2/layout.md#reference-keyboards) uses a 6.1-inch phone with default zoom inferred from the image. At a width of 390 dp and 3× density the maximum letter-centre difference was 0.30% of keyboard width. The biggest letter-height difference was 3.95%, and the row pitch differed by at most 0.19%. These are image comparisons, with no claim of identical physical dimensions. The letter grid check preceded the final numeric comma alignment and initial inset changes. We tapped each letter on eight configurations and got the expected character on all 208 taps.

## Inline autofill

On Android 11 or newer, [Android routes suggestions from the selected provider](https://developer.android.com/identity/autofill/ime-autofill) to the keyboard. The provider supplies the visible content and handles selection. GadgetBoard hosts the views in the suggestion strip. It keeps an active response alive while its views load, prevents late word suggestions from overwriting it and clears the row on dismissal or a field change.

Three problems showed up in the lab.

* Reusing generic layout parameters misplaced a small remote surface. The keyboard now centres the surface at its supplied size.
* [Android’s asynchronous callback](https://github.com/aosp-mirror/platform_frameworks_base/blob/master/core/java/android/view/inputmethod/InlineSuggestion.java) uses a weak reference. During forced collections an earlier build showed no accounts on three of five openings. Each view now holds onto its request for the lifetime of the response.
* Dragging a login asks [Android to transfer the touch](https://github.com/aosp-mirror/platform_frameworks_base/blob/master/core/java/android/service/autofill/InlineSuggestionRoot.java#L56-L80). Two quick requests could [cancel the inline response](https://github.com/aosp-mirror/platform_frameworks_base/blob/master/services/autofill/java/com/android/server/autofill/ui/RemoteInlineSuggestionViewConnector.java#L119-L130) on the test phone. The final layout uses previous and next buttons when there are several choices. The vault shortcut stays in place.

The [test provider](../../tools/typing-lab/autofill/Vault.java) runs only against the synthetic editor. It exercises a lone shortcut, a single suggestion, a suggestion with a pinned icon, and multiple accounts with titles and subtitles. This follows the structure of [Proton Pass’s Android responses](https://github.com/protonpass/android-pass/blob/main/pass/autofill/impl/src/main/kotlin/proton/android/pass/autofill/AutofillServiceManager.kt#L128-L166). No real vault, passwords or accounts were used.

For Proton Pass, [select Pass for Android autofill](https://proton.me/support/pass-setup-android) and set [Autofill display](https://github.com/protonpass/android-pass/blob/main/pass/features/settings/src/main/res/values/strings.xml#L65-L68) to **Inline (above keyboard)**. Use a supported sign-in form with a saved entry to check it. A security key’s PIN dialogue can request a keyboard without offering any password entries.

See the [reproduction instructions](../../tools/typing-lab/README.md#field-changes-keyboard-position-and-inline-autofill).

On the signed upgrade, both Android versions filled from a single account, a pinned shortcut and a multi-account list. The test selected a later account with six options, checked wraparound in both directions, dismissed the offer and changed fields. The measured horizontal offset from the centre was at most 0.2 dp. Five further runs per Android version kept the account visible under forced garbage collection.

The Android 14 guest logged two unrelated system service timeouts during boot. Neither final upgrade run logged a keyboard or fixture crash or application-not-responding event. These results cover emulators and the synthetic provider. Real devices, system overlays and providers may behave differently.
