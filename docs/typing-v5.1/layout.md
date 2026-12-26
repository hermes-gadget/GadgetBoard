# Layout, palette and geometry

19 December 2026 · GadgetBoard 5.1.0 · English (UK) · Portrait 390 dp reference

## Reference

The target is the iPhone 14 iOS 26 keyboard at default zoom, measured from the 1060 × 2293 messaging screenshot in Vodafone’s iOS 26 device guide (normalised to 390 units wide; keyboard rows 42.8 units tall at a 54.2-unit pitch, background `#CFD1D0`, keys `#FEFEFE`, labels near `#000000`, key edge `#DEDEDE`; light palette measured from the reference screenshot). The dark palette uses iOS system dark values (`#1C1C1E` background, `#48484A` keys, white labels).

## Structure

- Suggestion strip: three text cells, hairline dividers, no left tool button.
- Letter rows: Q–P inset 14 units, A–L inset 44 units, Shift + Z–M + Delete, bottom row `123` / blank space / return.
- Accessory row below the keys: an outlined emoji face on the left and an outlined microphone on the right when voice input is available, both drawn directly on the keyboard background (no dark circular button). The spacebar has no visible label. GIF search is a tab in the emoji picker bottom bar.
- Letter keycap dimensions: 50 × 68 px at 619 px wide = 31.5 × 42.8 units; corner radius ≈ 10 units; row pitch 60 px = 54.2 units (measured from the reference). Letter labels display as capitals like iPhone; typing output follows the shift state.
- Font: bundled Inter for the keyboard, suggestion strip and GIF panel (SIL OFL 1.1; licence shown in the settings dialogue).
- Keyboard surface: top corners rounded at 10 dp, matching the reference; suggestion strip 51 dp tall with 16 dp suggestion text; letter-label ratio 52% of key height; accessory icons drawn in a 40 dp box.

## Measurement at 390 dp (585 × 1266 emulator screenshot, density 240)

`tools/typing-lab/measure.py --colour --reference …/ios26-light-619x1340.png`:

| Metric | Result | Target |
| --- | ---: | ---: |
| Max straight-line centre error | 0.25% of width | ≤ 1% |
| Max pitch change | 0.75% | ≤ 5% |
| Max key height change | 0.23% | ≤ 5% |
| Colour probes | match reference palette | pass |

Font-scale check on the signed 5.1.0 build: 100%, 145% and 200% all measured 0.25% centre, 0.75% pitch and 0.23% height error (`in_target=true`); sizes are derived in dp from screen width.

## Deviations from the reference

- Android’s own navigation bar (gesture pill and IME switcher chevron) remains visible below the keyboard.
- Emoji picker: rounded **Search Emoji** field at the top; eight-column emoji grid showing five full rows; bottom bar with **ABC** left, category tabs (recent, smileys, people, nature, food, travel, activities, objects, symbols, flags) and **GIF** in the middle, and delete right. It opens on smileys and has a 24 dp home-indicator cushion; no spacebar or separate search key.
- GIF search is a tab in the emoji picker bottom bar instead of the accessory row; the reference’s emoji-left/mic-right accessory positions are otherwise unchanged.
- On edge-to-edge IME windows (no navigation inset) the accessory row reserves a 24 dp gesture-bar cushion below the controls so the emoji and mic keys stay tappable.
- Android default focus highlight is disabled on the accessory icon buttons; without this the emoji key draws a grey rectangular highlight behind its glyph.
- The IME touchable region ends at the keyboard content (root height minus the overlay gesture cushion); it does not extend below the keyboard, so the system navigation strip and its hide-keyboard down-arrow always receive their own taps.
- System-applied navigation-bar inset padding is stripped from the InputView root, main keyboard frame and KeyboardWrapperView/MainKeyboardView; PhoneTypingRow alone owns the gesture cushion. The wrapper height is clamped to the visible keyboard view when letters are showing.
- Dark-mode reference values are colour-sampled from iOS system dark values rather than a second copyrighted screenshot; the implementation uses a neutral dark grey keyboard and does not reproduce iOS’s translucent purple-tinted background.
