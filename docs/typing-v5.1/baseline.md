# 5.1.0 baseline (written from the recorded 19 Dec 2026 starting point)

This is the v5.0.2 reference used for the 5.1.0 work. The Phase 0 suites were **not re-run as a separate exercise** before implementation; the figures below are the documented v5.0.2 results and the recorded starting state in the 19 December plan.

- Repo: `~/projects/HeliBoard`, branch `codex/personal-keyboard`, starting HEAD `d999be7d` (tag `v5.0.2`), 75 commits ahead of upstream `main` (`10638635`).
- Release artifact: `GadgetBoard-5.0.2.apk`, 20,465,739 bytes, SHA-256 `3b372a159e0ee53827bbfe5243fdd442888e05e567f1762db1943f5b89fd78f6`, versionCode 5002 / versionName 5.0.2, package `helium314.keyboard.personal`, certificate SHA-256 `81d4b97e6a8d72d65db2a2636201b8ae3e41955e735fa23b703b139e911a13aa`.
- APK contents: 18 dictionaries (14.97 MB compressed), 16 emoji-search TSVs (0.65 MB), 118 `values*` resource dirs, 100 layout files, 81 locale key texts; permissions READ/WRITE_USER_DICTIONARY, RECEIVE_BOOT_COMPLETED, VIBRATE (no INTERNET, no RECORD_AUDIO).
- Unit tests: 251 per variant (both passed), lint 0 errors, 67 warnings.
- Native spelling: UK 476/500 first choice, 497/500 top three; US 472/500, 494/500; controls 998/1000 UK and 999/1000 US; glide UK 191/196/197, US 190/197/197.
- Geometry at 390 dp documented for 5.0.2: centre error 0.27%, pitch 0.19%, height 0.70%; 145% text size failed at 4.62% centre error (addressed in 5.1.0).
- Android 14 emulator and Android 17 (16 KB page) clean-install checks passed for 5.0.2; see [../typing-v5.0.2/README.md](../typing-v5.0.2/README.md).
- Reference: iPhone 14 iOS 26 Messages screenshot (Vodafone device guide), measured at 619×1340 normalised to 390 units; light background `#CFD1D0`, keys `#FEFEFE`, key edge `#DEDEDE`, labels near `#000000`.
