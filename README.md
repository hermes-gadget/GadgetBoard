# GadgetBoard

An Android keyboard for UK English, built on [HeliBoard](https://github.com/HeliBorg/HeliBoard). The portrait layout uses the iPhone 14 keyboard at default zoom as its reference. Spelling suggestions and swipe typing work locally. Emoji, GIFs and dictation are available from the keyboard, with one settings page for typing and privacy.

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="30%" alt="GadgetBoard suggests definitely for definatly">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="30%" alt="Typing in dark mode with a suggested ending">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="30%" alt="GadgetBoard settings with four switches">
</p>

## Install

Download the signed APK and its checksum from [this fork’s releases](https://github.com/hermes-gadget/GadgetBoard/releases). Check the version and release notes before installing. Signed updates install over earlier GadgetBoard releases. Upstream HeliBoard can stay installed alongside it.

1. Open **GadgetBoard** and tap **Enable in Settings**.
2. Enable the keyboard in Android. Return to the app and choose it.
3. Try a sentence in the test field. If you want US English, open **Languages**, enable English (US) and turn off English (UK).

## Typing

- **Spelling** — Touch a suggestion to choose it. Tap your spelling to keep it. After an unwanted correction, press backspace once or tap the temporary restore button. Corrections can still be wrong, particularly with names and real words that sound alike.
- **Password managers** — On Android 11 and later, supported sign-in fields can show your password manager in the word strip. Tap the centred suggestion to fill, the arrows to change accounts or × to dismiss. For Proton Pass, [enable it as Android’s autofill service](https://proton.me/support/pass-setup-android), then choose **Settings → Autofill → Autofill display → Inline (above keyboard)** in Pass. A security-key PIN prompt may offer no autofill options.
- **Names and shortcuts** — Open **My words & shortcuts**. Add a name or type a full phrase and assign a shorter trigger. The same page lets you edit saved words and clear learning.
- **Suggestions** — Some editors show a faint preview of a word ending. Tap the full word in the strip to accept it. After a space, tap a suggested next word to insert it.
- **Glide** — Drag through the letters of one word at a time. The decoder uses the bundled dictionaries and the actual keyboard layout.
- **Editing** — Slide along the spacebar to move the cursor. Hold Space to use the keyboard as a trackpad. Touch it with a second finger to select. Slide left from Backspace to select words and release to delete. Tap Undo to put them back. Double-tap space for a full stop.
- **Languages** — English (UK) and English (US) are included. Switch with the globe when both are enabled. English variants keep separate spelling preferences.
- **Emoji** — Tap the face below the keys. The picker opens on smileys with a Search Emoji field, recent emoji and categories along the bottom; tap **ABC** to return.
- **GIFs** — Tap **GIF** in the emoji picker’s bottom bar to search KLIPY and insert a GIF into editors that accept images. The picker only appears on the network when you open it.
- **Dictation** — Tap the microphone and speak. Android’s speech recogniser fills the field, with the device’s on-device recogniser preferred when it is available. Allow microphone access the first time.

## Privacy

Typing, spelling, glide, emoji search and personalisation run on the device. **Private typing** pauses learning. The keyboard asks for network access for the GIF panel only: when you open it, it fetches trending GIFs or your search terms from KLIPY and shows “Powered by KLIPY”. No typed text is sent to KLIPY. Dictation uses Android’s speech recogniser (on-device when available; otherwise the installed recognition service, whose own privacy and network rules apply) and the microphone permission is requested the first time you tap the mic.

## Build and verify

Use JDK 21 with Android SDK 37 and NDK 28.0.13004108. The Java bytecode target is 17.

```sh
./gradlew :app:testRunTestsUnitTest :app:testDebugUnitTest :app:lintDebug :app:assembleNouserlib --continue
```

Sign the APK in `app/build/outputs/apk/nouserlib/` with your own key for a separate installation. Android requires a matching signer for upgrades to `helium314.keyboard.personal`. GadgetBoard loads only the bundled native decoder.

See the [UK autocorrect comparison](docs/typing-v5.1.5/README.md), [keyboard height and autofill tests](docs/typing-v5.1.5/layout.md), [5.1.0 test results](docs/typing-v5.1/README.md), [roadmap](ROADMAP.md) and [test harness](tools/typing-lab/README.md). The [phone trial](docs/phone-trial.md) covers thumb accuracy, reach and typing speed on physical devices.

## Upstream

[HeliBoard](https://github.com/HeliBorg/HeliBoard) supplies the keyboard, layouts and language infrastructure. The upstream [layout format](layouts.md) and [dictionary collection](https://codeberg.org/Helium314/aosp-dictionaries) remain useful to contributors. Changes specific to GadgetBoard belong in this fork.

## Licence

GadgetBoard builds on HeliBoard and OpenBoard and is licensed under GNU GPL v3.0.

 > Permissions of this strong copyleft license are conditioned on making available complete source code of licensed works and modifications, which include larger works using a licensed work, under the same license. Copyright and license notices must be preserved. Contributors provide an express grant of patent rights.

Read the [licence](LICENSE).

For UK English, GadgetBoard also recognises [additional British spellings](app/src/main/assets/licences/UK-spelling.txt) checked against the Aspell and Hunspell dictionaries. These words can prevent an unwanted correction. They never become new suggestions. The [generation script](tools/typing-lab/british_words.py) runs off-device.

Since the app is based on Apache 2.0 licensed AOSP Keyboard, an [Apache 2.0](LICENSE-Apache-2.0) license file is provided.
The original HeliBoard artwork in the source tree is licensed under [Creative Commons BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). A [license file](LICENSE-CC-BY-SA-4.0) is also included.

## Credits
- GIF search by [KLIPY](https://klipy.com)
- [Inter](https://rsms.me/inter/) typeface (SIL Open Font License 1.1)
- Original upstream icon by [Fabian OvrWrt](https://github.com/FabianOvrWrt) with contributions from [The Eclectic Dyslexic](https://github.com/the-eclectic-dyslexic)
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
