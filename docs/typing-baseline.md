# Typing comparison for v5.0.1

Native source at `b6e57c9f`, measured 18 December 2026 on Linux x86-64 using the [typing lab](../tools/typing-lab/README.md). Scores include empty results as misses. This was the initial pilot with seed 501. Subsequent spelling development used some of the same words. The [release comparison](typing-v5.0.2/) reruns both versions on the same revised fixtures with those word families excluded. Use its paired results when comparing versions.

| Dictionary | Scenario | First choice | In first three | Native p95 |
| --- | --- | ---: | ---: | ---: |
| UK | Typo | 457/500 | 484/500 | 5.31 ms |
| UK | Unchanged word | 998/1,000 | 998/1,000 | 6.21 ms |
| UK | 155 ms swipe | 191/200 | 195/200 | 3.11 ms |
| UK | 315 ms swipe | 196/200 | 199/200 | 3.38 ms |
| UK | 550 ms swipe | 197/200 | 200/200 | 3.79 ms |
| US | Typo | 456/500 | 488/500 | 6.50 ms |
| US | Unchanged word | 999/1,000 | 999/1,000 | 6.89 ms |
| US | 155 ms swipe | 190/200 | 194/200 | 3.52 ms |
| US | 315 ms swipe | 197/200 | 200/200 | 3.99 ms |
| US | 550 ms swipe | 197/200 | 200/200 | 4.24 ms |

The 95% Wilson intervals for first-choice typo ranking are 88.6–93.6% UK and 88.4–93.4% US. Similar numbers here cannot establish equivalence to another keyboard. The native test omits UI, composition and the final decision whether to change a word. In the original Android 14 smoke check, seven misspellings were corrected, three controls survived, and immediate backspace restored the typed word. T to O produced “To” at 155 ms but “I” at 315 ms on that emulator. The difference from the host replay warrants testing touch capture separately.
