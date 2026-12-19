# English spelling and glide ranking

19 December 2026 · Linux x86-64 · Both English dictionaries · No learned words

This test asks which word the decoder ranks first. The keyboard still has to decide whether to replace what you typed. The [Android editor comparison](README.md) measures what actually appears in the text field.

## Synthetic prompts

We compiled the C++ sources from v5.0.1 (`b6e57c9f`) and GadgetBoard with the same [host runner](../../tools/typing-lab/runner.cpp). Both used the same dictionaries, key geometry and previous word. The release fixtures use seed 502. We retired the pilot fixtures after finding vocabulary overlap with spelling practice. The [fixture generator](../../tools/typing-lab/cases.py) excludes those families.

| English | First choice on 500 typos, v5.0.1 | First choice, GadgetBoard | Top three, v5.0.1 | Top three, GadgetBoard |
| --- | ---: | ---: | ---: | ---: |
| UK | 456 (91.2%) | 476 (95.2%) | 485 (97.0%) | 497 (99.4%) |
| US | 452 (90.4%) | 472 (94.4%) | 475 (95.0%) | 494 (98.8%) |

GadgetBoard gained 22 first choices and lost two in UK English, with 476 ties. US English gained 24 and lost four, with 472 ties. On 1,000 controls both engines ranked the intended word first 998 times in UK English and 999 times in US English. These counts include case-insensitive matches. They do not measure false replacements in an editor.

The engines tied on every native swipe. At 155, 315 and 550 ms respectively, 191, 196 and 197 of the 200 UK paths matched. The US results were 190, 197 and 197. Timing, keyboard insets and actual pointer delivery can all differ on Android.

[Counts, intervals and paired comparisons](native-counts.json) · [Missed cases and regressions](native-misses.tsv)

## Harder spellings

We ran the two builds on [Roger Mitton’s spelling collections](https://titan.dcs.bbk.ac.uk/~roger/corpora.html) with no sentence context. Each row below counts the eligible input and target pairs in that file. The [filter](../../tools/typing-lab/external.py) removes duplicates, competing targets, unchanged spellings, entries outside the Latin letter and length limits, development families and typed forms already valid in the active dictionary. This explains the different denominators. Frequencies in the source files carry no extra weight.

| List | English | Pairs | First, v5.0.1 | First, GadgetBoard | Top three, v5.0.1 | Top three, GadgetBoard |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Birkbeck | UK | 25,808 | 8,718 | 11,815 | 10,707 | 14,448 |
| Holbrook | UK | 779 | 259 | 311 | 393 | 456 |
| Aspell | UK | 424 | 209 | 246 | 257 | 313 |
| Wikipedia | UK | 1,674 | 1,426 | 1,470 | 1,529 | 1,591 |
| Birkbeck | US | 25,827 | 8,707 | 11,775 | 10,668 | 14,370 |
| Holbrook | US | 789 | 256 | 307 | 392 | 454 |
| Aspell | US | 424 | 214 | 252 | 264 | 320 |
| Wikipedia | US | 1,677 | 1,437 | 1,483 | 1,538 | 1,604 |

Birkbeck remains difficult. First-choice accuracy in UK English rose from 33.8% to 45.8%. Long words with several simultaneous errors and uncommon words still need manual repair. We inspected aggregate results during development, so these cross-checks should be read separately from the fixed release comparison. They cannot predict an individual’s accuracy.

## What changed

The spatial decoder still handles nearby-key errors. For nonwords a bounded second pass tries sound-alike spellings, doubled letters and combinations of errors in the active dictionary. It uses context and frequency, limits direct alternatives to 40 lookups and caps the weighted search at 4,500 trie nodes. Lower-confidence results can appear in the strip without authorising automatic replacement. Word and name protection, shortcut expansion, regional preferences and undo run in the Android layer.

The spelling pass uses the existing local dictionary and runs without a network connection. The extra CPU work is limited to the affected words. Its impact on battery life has not been measured on a physical phone. The desktop runner also replayed 2,307 inputs per locale under AddressSanitizer and UndefinedBehaviorSanitizer, including empty previous-word contexts. Both runs passed after fixing zero-length dictionary lookups. JVM leak detection was disabled.

## Predictions after a space

The bundled UK dictionary returned no next words on our held-out English text. We added a small read-only list of common continuations. After a space, GadgetBoard checks the previous two words and then the previous word alone. The strip can show up to three choices. A user has to tap one to insert it. These choices stay out of spelling and glide scores.

| English | Positions with a suggestion | Intended first | Intended in first three |
| --- | ---: | ---: | ---: |
| UK dictionary alone | 0 | 0 | 0 |
| UK with continuations | 39,885 | 6,816 | 10,139 (20.6%) |
| US dictionary alone | 47,203 | 2,758 | 6,844 (13.9%) |
| US with continuations | 47,383 | 7,313 | 11,573 (23.6%) |

All rows score the same 49,110 positions. These are dictionary and lookup results. They exclude personal vocabulary, editor behaviour, gesture input and the Android interface. The test uses one collection of written sentences. Daily conversations may be quite different. For most positions the actual next word was absent from all three choices.

The [generator](../../tools/typing-lab/next_words.py) used [Tatoeba’s English CC0 subset](https://tatoeba.org/en/downloads) from 12 December 2026. Normalised sentences were deduplicated and assigned to groups before splitting on punctuation. We used 61,206 phrases to build the table, reserved 7,854 for development and evaluated 7,872. The app ships 7,814 contexts and short word lists (41,112 bytes compressed, 117,621 bytes uncompressed). It reads the list once when English dictionaries load, searches it only at a word boundary and never writes to it. The [machine-readable results](next-words.json) identify the source and the shipped asset by SHA-256.
