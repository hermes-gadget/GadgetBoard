# HeliBoard Personal

An offline Android keyboard for UK English, built on [HeliBoard](https://github.com/HeliBorg/HeliBoard). You get four rows of separated keys, a suggestion strip and a single settings page. The personal app has its own package ID so you can keep your existing keyboard installed.

## Install

Download the signed APK and its checksum from [this fork’s releases](https://github.com/hermes-gadget/HeliBoard/releases). Check the version and release notes before installing. The original v5.0.1 release displays 4.3-beta2 in Android. This branch contains changes since that release.

1. Open **HeliBoard Personal** and tap **Enable in Settings**.
2. Enable the keyboard in Android. Return to the app and choose it.
3. Try a sentence in the test field. If you want US English, open **Languages**, enable English (US) and turn off English (UK).

## Typing

- **Spelling** — Touch a suggestion to choose it. Tap your spelling to keep it. After an unwanted correction, press backspace once or tap the temporary restore button. Corrections can still be wrong, particularly with names and real words that sound alike.
- **Names and shortcuts** — Open **My words & shortcuts**. Add a name or type a full phrase and assign a shorter trigger. The same page lets you edit saved words and clear learning.
- **Glide** — Drag through the letters of one word at a time. The decoder uses the bundled dictionaries and the actual keyboard layout.
- **Editing** — Slide along the spacebar to move the cursor. Swipe up from it for touchpad mode. Slide left from delete to select words. Double-tap space for a full stop.
- **Languages** — Switch with the globe when multiple keyboards are enabled. Up to two other installed languages with a compatible script can contribute suggestions. English variants keep separate spelling preferences.
- **Tools** — Tap the first button on the suggestion strip. Use the clipboard, cursor controls, number pad, one-handed, split or floating keyboard. Hold an emoji in **Favourites** to pin it. **Combine two emoji** offers a sticker in editors that accept PNG files.

## Privacy

Typing, spelling, glide, search and personalisation run on the device. The keyboard has no internet permission. **Private typing** pauses learning and clipboard history. Unpinned clips expire after ten minutes by default. Sensitive clips are excluded when an app marks them as sensitive. The keyboard cannot reliably identify secrets copied without that flag.

Voice input uses a separate Android voice keyboard. Check the named provider before switching. Its own privacy and network rules apply. Keep the keyboard you trust installed so you can switch back.

## Build and verify

Use JDK 21 with Android SDK 37 and NDK 28.0.13004108. The Java bytecode target is 17.

```sh
./gradlew :app:testRunTestsUnitTest :app:testDebugUnitTest :app:lintDebug :app:assembleNouserlib --continue
```

Sign the APK in `app/build/outputs/apk/nouserlib/` with your own key for a separate installation. Android requires a matching signer for upgrades to `helium314.keyboard.personal`. The personal build loads only the bundled native decoder.

See the [roadmap](ROADMAP.md), [test harness](tools/typing-lab/README.md) and [baseline measurements](docs/typing-baseline.md). Results from this project do not establish hardware parity with another keyboard.

## Upstream

[HeliBoard](https://github.com/HeliBorg/HeliBoard) supplies the keyboard, layouts and language infrastructure. The upstream [layout format](layouts.md) and [dictionary collection](https://codeberg.org/Helium314/aosp-dictionaries) remain useful to contributors. Please report changes specific to this fork here.

## Licence

HeliBoard (as a fork of OpenBoard) is licensed under GNU General Public License v3.0.

 > Permissions of this strong copyleft license are conditioned on making available complete source code of licensed works and modifications, which include larger works using a licensed work, under the same license. Copyright and license notices must be preserved. Contributors provide an express grant of patent rights.

See repo's [LICENSE](/LICENSE) file.

Since the app is based on Apache 2.0 licensed AOSP Keyboard, an [Apache 2.0](LICENSE-Apache-2.0) license file is provided.
The icon is licensed under [Creative Commons BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). A [license file](LICENSE-CC-BY-SA-4.0) is also included.

## Credits
- Icon by [Fabian OvrWrt](https://github.com/FabianOvrWrt) with contributions from [The Eclectic Dyslexic](https://github.com/the-eclectic-dyslexic)
- [OpenBoard](https://github.com/openboard-team/openboard)
- [AOSP Keyboard](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/)
- [LineageOS](https://review.lineageos.org/admin/repos/LineageOS/android_packages_inputmethods_LatinIME)
- [Simple Keyboard](https://github.com/rkkr/simple-keyboard)
- [Indic Keyboard](https://gitlab.com/indicproject/indic-keyboard)
- [FlorisBoard](https://github.com/florisboard/florisboard/)
- Our [contributors](https://github.com/HeliBorg/HeliBoard/graphs/contributors)

## Upstream funding

The upstream project is funded through [NGI Mobifree Fund](https://nlnet.nl/mobifree), a fund established by [NLnet](https://nlnet.nl) with financial support from the European Commission's [Next Generation Internet](https://ngi.eu) program. Learn more at the [NLnet project page](https://nlnet.nl/project/GestureTyping).

[<img src="https://nlnet.nl/logo/banner.png" alt="NLnet foundation logo" width="20%" />](https://nlnet.nl)

The upstream project also benefits from user donations.
