#!/usr/bin/env python3
"""Makes readings.txt: the words whose rank in common.txt, which knows Urdu script only, is wrong for one of their Devanagari spellings.

  readings.py        writes it from common.txt, the dictionary and the app's own phrases and stories; run it again when any of those changes
"""
import os, re
from dictionary import ASSETS, hi_key, ur_key

HEADER = """# Urdu | Devanagari | the place in common.txt to score it at. Made by tools/library/readings.py; don't edit.
# From dictionary/words.tsv, so under CC BY-SA 4.0 like it: see dictionary/LICENSE.txt.
"""

def read(name): return open(os.path.join(ASSETS, name), encoding='utf8').read().split('\n')
def urdu(s): return re.findall('[\u0621-\u06d3\u06d5]+', re.sub('[\u064b-\u0655\u0670\u0640]', '', s))
def devanagari(s): return re.findall('[\u0900-\u0963\u0966-\u097f\u200c\u200d]+', s)

common = {w: i for i, w in enumerate(l for l in read('common.txt') if l.strip())}
rows = [l.split('\t') for l in read('dictionary/words.tsv') if l and l[0] != '#']
spelled, said, found, formed = {}, {}, {}, {}
for rank, row in enumerate(rows):   # the Hindi forms of each part, after its first ~
    for part in row[3].split('|'):
        for form in part.split('~')[1].split() if '~' in part else []: formed.setdefault(hi_key(form.lstrip('!')), rank)
for rank, (u, h, *_) in enumerate(rows):   # the commonest headword comes first
    u, h = ur_key(u), hi_key(h)
    if u and h and ' ' not in u + h:
        spelled.setdefault(u, []).append((rank, h)); said.setdefault(h, u)
# A spelling several words share: the rarer ones are no commoner than their headwords.
for u, words in spelled.items():
    if u not in common: continue
    for rank, h in words[1:]:
        # Not one that is also a form of a commoner word: kar is rare as "hand", but not as "do".
        if h != words[0][1] and formed.get(h, rank) >= rank and rank > max(common[u] * 3, common[u] + 500): found.setdefault((u, h), rank)
# A common word spelled another way in our own texts.
for name in ('phrases.txt', 'stories.txt', 'tales.txt'):
    for l in read(name):
        c = [x.strip() for x in l.lstrip('=').split('|')]
        if name == 'phrases.txt': c = c[1:]
        elif not l.startswith('='): continue
        if l.startswith('#') or len(c) < 2: continue
        us, hs = urdu(c[0]), devanagari(c[1])
        if len(us) != len(hs): continue
        for u, h in zip(us, hs):
            usual = said.get(hi_key(h))
            if u not in common and usual in common: found[u, hi_key(h)] = common[usual]

with open(os.path.join(ASSETS, 'readings.txt'), 'w', encoding='utf8') as out:
    out.write(HEADER + ''.join(f'{u} | {h} | {rank}\n' for (u, h), rank in sorted(found.items())))
