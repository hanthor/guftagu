#!/usr/bin/env python3
"""Writes known.sql, the recordings that can be voted on and how hard each one measures: python3 known.py <folder of packs>

Run it again after publishing packs, then load it (see README.md). It only adds, so votes on recordings that were dropped do no harm."""
import glob
import math
import os
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '../tools/library'))
import choose
import readaloud


def texts(folder):
    for path in sorted(glob.glob(f'{folder}/*.zip')):
        yield zipfile.ZipFile(path).read('clips.txt').decode()


def measured(files):
    """Each recording's place on the scale of src/scale.js: the common words it takes, times what its speed and clearness add, as in Pace.strain in the app."""
    pace = {l.split()[0]: l.split()[1:] for l in open(os.path.join(HERE, '../app/src/main/assets/languages/ur/pace.txt'), encoding='utf8') if l.strip()}
    lines = {}
    for text in files:
        for l in text.splitlines():
            if l.startswith('#'):
                now = lines[l[1:].split('|')[0].strip()] = []
            elif l.startswith('='):
                now.append([None, None, None, l[1:].split('|')[2]])
    for i, said in sorted(lines.items()):
        rate, clear = map(float, pace.get(i, (3, 85)))
        strain = min(2, max(.6, math.exp(.35 * (rate - 3) + (85 - clear) / 100)))
        yield i, 2 * math.log(max(1, int(choose.need(said) * strain)) / 1000)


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
    hard = [f"('{i}', {s:.2f})" for i, s in measured([text, *texts(sys.argv[1])])]
    for n in range(0, len(hard), 200):
        f.write('INSERT OR REPLACE INTO measured (recording, start) VALUES\n' + ',\n'.join(hard[n:n + 200]) + ';\n')
print(f'{len(built)} built in, {len(ids)} from packs')
