# Spelling and glide results, 5.1.0

19 December 2026 · Linux x86-64 native runner · English (UK) and English (US) dictionaries · no learned words

The spelling and glide engine is unchanged between 5.0.2 and 5.1.0. The only input change is that the asset trim kept just `main_en-GB.dict` and `main_en-US.dict`; the 5.1.0 native runs below re-checked those dictionaries with the same fixed corpus, seed 502 and runner. **No spelling or glide accuracy improvement is claimed for 5.1.0** — the Phase 5 tuning pass was not executed; its baseline is recorded here for the next iteration.

## Before and after (native ranking)

| Measure | 5.0.2 baseline (documented) | 5.1.0 re-run |
| --- | ---: | ---: |
| UK typos ranked first | 476/500 (95.2%) | 476/500 (95.2%) |
| UK top three | 497/500 (99.4%) | 497/500 (99.4%) |
| US typos ranked first | 472/500 (94.4%) | 472/500 (94.4%) |
| US top three | 494/500 (98.8%) | 494/500 (98.8%) |
| UK controls kept | 998/1000 | 998/1000 |
| US controls kept | 999/1000 | 999/1000 |
| Glide UK 155 / 315 / 550 ms | 191 / 196 / 197 of 200 | 191 / 196 / 197 of 200 |
| Glide US 155 / 315 / 550 ms | 190 / 197 / 197 of 200 | not re-run |

These are engine-ranking numbers. They are not what the user sees in the editor.

## Android end-to-end

The Android end-to-end suite (the fixed 1,500-case corpus) and the 500 complete-sentence trial per locale were **not re-run for 5.1.0**. The engine and rules are unchanged, so the documented 5.0.2 numbers and the last development captures remain the reference: 475/500 UK typo corrections (497/500 top three) and 937/938 controls on Android, with glide 191/196/197 of 200 at 155/315/550 ms. Those are development captures, not published 5.1.0 results; [docs/typing-v5.0.2/spelling.md](../typing-v5.0.2/spelling.md) and [README](../typing-v5.0.2/README.md) hold the baseline tables and corpus definitions.

## Method

- Command: `python3 tools/typing-lab/lab.py suite --locale en-GB|en-US --native --output out/v5.1-native-suite-<locale>.jsonl` and `lab.py glide --locale en-GB --native --output out/v5.1-native-glide-en-GB.jsonl`, run 19 December 2026 with the 5.1.0 assets.
- Fixed corpus, seed 502, order unchanged; no fixture edits.
- The Phase 5 items (targeted weak-class tuning, whole-message trials, Android glide re-run) remain open; see the plan's executed block.
