# Should the keyboard switch spelling engines?

GadgetBoard keeps the HeliBoard keyboard engine and adds a small British word list. In these tests SymSpell found more answers in the first three guesses and Hunspell changed fewer correctly spelt words. Neither produced a clear first-choice improvement over the native UK dictionary. A replacement would also need the keyboard's touch positions, language settings, context and undo behaviour.

## What each engine suggested

This is a desktop comparison of **word choices**. For a recognised word we keep its spelling. For an unknown word we take the engine’s ranked guesses without applying the keyboard’s confidence threshold. An empty list counts as a miss on an error and leaves a control unchanged. The [counts](alternative-counts.json) include abstentions, which vary considerably by engine. The [Android trials](README.md) measure actual changes after typing.

| Engine | First of 5,680 | First three | First of 978 separate pairs | First three | Changed reference words of 2,123 | Changed SMS words of 1,384 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| GadgetBoard UK native | 4,505 | 5,098 | 716 | 795 | 62 | 149 |
| Native with additional UK spellings | 4,505 | 5,098 | 716 | 795 | 57 | 149 |
| SymSpell, packaged English | 4,479 | 5,129 | 705 | 814 | 35 | 164 |
| SymSpell, UK list and keyboard frequency | 4,365 | 5,042 | 642 | 756 | 96 | 194 |
| GNU Aspell UK | 4,149 | 4,951 | 697 | 807 | 73 | 135 |
| Hunspell UK | 3,842 | 4,753 | 625 | 758 | 32 | 149 |

* [TOEFL-Spell](https://github.com/EducationalTestingService/TOEFL-Spell) contains spelling annotations from English learners. The first test includes repeated errors and only alphabetic single-word replacements marked M. The second uses each distinct pair once and excludes both words if they occurred in the Birkbeck data or the UK development and comparison vocabulary. The reference column tests the distinct intended words from the full set. They include legitimate variants from outside Britain. See [Flor, Fried and Rozovskaya, 2019](https://aclanthology.org/W19-4407/).
* The [UCI SMS Spam Collection](https://doi.org/10.24432/C5CC84) provides a separate sample of informal vocabulary. We counted lower-case alphabetic words in at least four non-spam messages. Those words include abbreviations, names and typos. A change here measures how often the engine intervenes. The data do not say whether that change helped.
* The sources include many styles of English. They do not identify a particular person’s spelling patterns or predict how often someone will need to correct the keyboard. A guess with the right letters can still be wrong in its sentence.

## What goes on the phone

The UK supplement protects 4,033 complete spellings missing from the keyboard’s UK dictionary. It expands the British [Aspell](https://github.com/GNUAspell/aspell) word list and checks the entries against both Aspell and [Hunspell](https://hunspell.github.io/). These lists have shared [SCOWL](https://wordlist.aspell.net/) ancestry. This limits what agreement between them can tell us about correctness.

The keyboard looks up the typed word, ignoring case, in the sorted list. A match can stop a replacement. The list provides no new predictions or automatic replacements. It contains no test pairs or typing history. Only the word data and [licence notices](../../app/src/main/assets/licences/UK-spelling.txt) ship with the APK. The other engines are optional [desktop tools](../../tools/typing-lab/README.md#open-source-spelling-engines).
