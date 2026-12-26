# GadgetBoard 5.0.2 typing tests

19 December 2026 · [Typing lab](../../tools/typing-lab/README.md) · [Key positions and everyday tools](layout.md) · [Native spelling and prediction](spelling.md) · [Project goals](../../ROADMAP.md)

The native decoder ranked the intended word first for 476 of 500 UK typos, up from 456 in v5.0.1. This measures ranking inside the dictionary engine. The Android comparison measures what the user actually gets after pressing Space or punctuation. The six Android profiles and the separate [whole-message trials](../../tools/typing-lab/README.md#complete-sentences) are in progress.

## What changed during validation

An earlier signed candidate (`da6f8487`) corrected 466/500 UK typos and placed the target in the first three suggestions for 489. It preserved 999/1,000 controls. It changed “yoghurt” to “yogurt” against the writer’s choice. In separate development examples the ending rules also kept “feelling” and “sciense”. We tightened the spelling rules and added checks for 20 UK and US pairs. The original 1,500 prompts, order and comparison APK for the test editor stayed the same. The release results are a rerun, with “yoghurt” now a known regression. We report the 500 complete sentences separately.

A second candidate lost a selection while Android was switching back from emoji search. The search could also close prematurely on a transient change to keyboard visibility. Results now wait for the original app, field and cursor to return. Repeated results, late results from older searches and changes of destination are rejected. Selection logs no longer contain the chosen emoji.

## Release checks

The signed APK is 20,465,739 bytes, down from 22,403,185 in [v5.0.1](https://github.com/hermes-gadget/GadgetBoard/releases/tag/v5.0.1). Both have the same signing certificate and Android application ID, `helium314.keyboard.personal`. The new package reports version 5.0.2 (5002). Its SHA-256 is `3b372a159e0ee53827bbfe5243fdd442888e05e567f1762db1943f5b89fd78f6`.

- **Upgrade** — On Android 14 the first install date, selected keyboard and disabled vibration survived an in-place update from 4.3-beta2 (4301). The retired number-row preference stopped overriding the layout. An old preference disabling correction undo stopped suppressing it.
- **First use** — Launching settings cold after the update took 5.35 s on the emulator. On the first “teh”, 663 ms elapsed between the last letter's key-down and the editor callback. Space produced “the” and Backspace restored “teh”. Warm typing measures a different interaction.
- **Editor changes** — Reusing one editor across 43 field changes showed swipe-deletion undo in all 29 ordinary cases and withheld it in all 14 private cases. A separate repeated-word run passed 28 cases including 14 exact restores.
- **Local checks** — Both Android unit-test variants passed 251 tests each. The comparison tools passed 27 tests. Workflow lint passed. Android lint reported 67 warnings and the baseline covers 68 existing TalkBack translation gaps outside English.
- **Package** — The [APK verifier](../../tools/verify_personal_apk.py) checked the signing certificate, assets, permissions and 16 KB alignment. No internet permission is present. Voice input uses a separate keyboard with its own permissions.

### Installed APK checks

Both installations matched the SHA-256 above. Each ran on a portrait x86-64 emulator with a 390 × 844 dp display at 240 dpi. The keyboard used UK English. The Android 17 system language was US English. GadgetBoard still started with UK English. The two web-text runs use Android’s web-edit input flag. [WebView and Chrome](layout.md#everyday-checks) had separate, shorter checks.

| Android | Guest page size | Install | First use | Exact undo | Editing | Web-text editing |
| --- | ---: | --- | ---: | ---: | ---: | ---: |
| 14 (API 34) | 4 KB | In-place update | 18/18 | 8/8 | 20/20 | 20/20 |
| 17 (API 37) | 16 KB | Clean install | 18/18 | 8/8 | 20/20 | 20/20 |

The API 37 image used build `CE2A.260420.051.A3`. With a 1.5 GB memory cap the guest logged System UI and phone service timeouts during boot, before we installed GadgetBoard. We disabled unused preinstalled Google apps, including Play Services, on that guest. Neither APK check produced a crash in Android’s crash log. These runs check compatibility. The keyboard comparisons use separate Android 14 guests.

## What the emulator cannot establish

The [layout measurements](layout.md) use an iPhone 14 screenshot. The emulator checks key placement and injected taps. A [two-day trial on real phones](../phone-trial.md) is still needed for thumb accuracy, reach, typing speed, vibration and subjective comfort. The test voice keyboard accepts synthetic input, so live dictation accuracy and offline availability depend on the installed provider.
