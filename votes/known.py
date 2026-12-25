#!/usr/bin/env python3
"""Writes known.sql, the recordings that can be voted on: python3 known.py <folder of packs>

Run it again after publishing packs, then load it (see README.md). It only adds, so votes on recordings that were dropped do no harm."""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '../tools/library'))
import readaloud

if len(sys.argv) != 2:
    sys.exit(__doc__)
text = open(os.path.join(HERE, '../app/src/main/assets/languages/ur/voices.txt'), encoding='utf8').read()
built = sorted(c.id for c in readaloud.clips('built in', text))
ids = sorted({c.id for c in readaloud.packs(sys.argv[1])} - set(built))
if not ids:
    sys.exit('No packs there.')
rows = [f"('{i}', 1)" for i in built] + [f"('{i}', 0)" for i in ids]
with open(os.path.join(HERE, 'known.sql'), 'w', encoding='utf8') as f:
    f.write('-- Made by known.py.\n')
    for n in range(0, len(rows), 200):
        f.write('INSERT OR IGNORE INTO recordings (id, built) VALUES\n' + ',\n'.join(rows[n:n + 200]) + ';\n')
print(f'{len(built)} built in, {len(ids)} from packs')
