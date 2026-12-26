#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Compile only the emoji in our palette from an unpacked CLDR release-48 checkout."""
from collections import defaultdict
from pathlib import Path
from shutil import copyfile
import argparse
import xml.etree.ElementTree as ET

ASSETS = Path(__file__).resolve().parents[2] / 'app/src/main/assets'


def annotations(source, locale):
    index = defaultdict(dict)
    for tag in [locale] + (['en_GB'] if locale == 'en' else []):
        for folder in ['annotations', 'annotationsDerived']:
            if tag == 'en_GB' and folder == 'annotationsDerived':
                continue
            for item in ET.parse(source / 'common' / folder / f'{tag}.xml').iter('annotation'):
                for word in (item.text or '').split('|'):
                    word = ' '.join(word.lower().split())
                    if not word or word in {'↑↑↑', '∅∅∅'}:
                        continue
                    key = item.get('cp').replace('\ufe0f', '')
                    # Keep the name ahead of looser search terms. Retain UK and US spellings.
                    weight = 0 if item.get('type') == 'tts' else 1
                    index[key][word] = min(index[key].get(word, 1), weight)
    return index


def compile_index(source):
    target = ASSETS / 'emoji-search'
    target.mkdir(exist_ok=True)
    copyfile(source / 'LICENSE', target / 'LICENSE')
    palette = dict.fromkeys(line.split()[0] for file in sorted((ASSETS / 'emoji').glob('*.txt'))
                            if file.stem not in {'EMOTICONS', 'minApi'}
                            for line in file.read_text(encoding='utf-8').splitlines() if line.strip())
    languages = sorted({file.stem.split('_')[1].split('-')[0]
                        for file in (ASSETS / 'dicts').glob('main_*.dict')})
    for locale in languages:
        entries = annotations(source, locale)
        rows = []
        for emoji in palette:
            terms = entries.get(emoji.replace('\ufe0f', ''))
            if terms:
                rows.append('\t'.join([emoji] + sorted(terms, key=terms.get)) + '\n')
        if len(rows) < len(palette) * 0.8:
            raise ValueError(f'Incomplete CLDR data for {locale}')
        (target / f'{locale}.tsv').write_text(''.join(rows), encoding='utf-8')
        print(locale, len(rows), 'of', len(palette))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path)
    compile_index(parser.parse_args().source)
