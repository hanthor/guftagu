#!/usr/bin/env python3
"""Shows what each unit of the course has and what it still needs, so harvesting starts from the gaps.

  coverage.py <folder of packs>            the course as it stands
  coverage.py <folder of packs> a.tsv ...  also what surveyed archives could add (see harvest.py survey), leaving out what the packs already hold
"""
import collections, glob, hashlib, os, re, sys, zipfile

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../app/src/main/assets/languages/ur')
WANT = 30                                              # library recordings a unit should have
BANDS = [('<20s', 0, 20), ('20-45', 20, 45), ('45-90', 45, 90), ('>90s', 90, 1e9)]
EACH = 5                                               # and at least this many of each length

def rows(name): return [l.rstrip('\n') for l in open(f'{ASSETS}/{name}', encoding='utf8') if l.strip()]
def head(l): return [c.strip() for c in l[1:].split('|')]

def units():
    out = []
    for l in rows('course.txt'):
        if l[0] == '#': i, title, _ = head(l); out.append({'id': i, 'title': title, 'phrases': [], 'clips': [], 'talk': [], 'story': [], 'speak': [], 'topics': [], 'shows': []})
        else:
            k, v = l.split(':', 1)
            out[-1][k] += [x.strip() for x in v.split(',')] if k == 'topics' else v.split()
    return out

def held(folder):
    for f in sorted(glob.glob(f'{folder}/*.zip')):
        for l in zipfile.ZipFile(f).read('clips.txt').decode().splitlines():
            if l[0] == '#': c = head(l); yield c[0], c[2], float(c[5])

def main():
    if len(sys.argv) < 2: sys.exit(__doc__)
    have = list(held(sys.argv[1])); ids = {i for i, _, _ in have}
    more = []
    for path in sys.argv[2:]:
        for l in open(path, encoding='utf8'):
            c = l.rstrip('\n').split('\t')
            if len(c) == 8 and not c[7] and 'x' + hashlib.sha1(c[0].encode()).hexdigest()[:10] not in ids: more.append((c[1], float(c[4])))
    print(f'{"unit":<34}{"checked":>8}{"library":>8}{"minutes":>8}   ' + ''.join(f'{b[0]:>7}' for b in BANDS) + (f'{"found":>8}' if more else '') + '   needs')
    topics = set()
    for u in units():
        topics |= set(u['topics']); mine = [s for _, t, s in have if t in u['topics']]
        lengths = [sum(a <= s < b for s in mine) for _, a, b in BANDS]
        needs = [f'{n} {k}' for k, n in (('checked recordings', 3 - len(u['clips'])), ('conversation', 1 - len(u['talk'])), ('story', 1 - len(u['story'])), ('speaking topic', 1 - len(u['speak'])), ('phrases', 10 - len(u['phrases']))) if n > 0]
        needs += [f'{WANT - len(mine)} library'] if len(mine) < WANT else []
        needs += [f'{BANDS[i][0]}: {EACH - n}' for i, n in enumerate(lengths) if n < EACH] if len(mine) >= WANT else []
        print(f'{u["title"]:<34}{len(u["clips"]):>8}{len(mine):>8}{sum(mine) / 60:>8.0f}   ' + ''.join(f'{n:>7}' for n in lengths) + (f'{sum(t in u["topics"] for t, _ in more):>8}' if more else '') + '   ' + ', '.join(needs))
    print(f'\n{len(have)} library recordings, {sum(s for _, _, s in have) / 3600:.1f} hours' + (f'; surveyed archives hold {len(more)} more that pass the filter, sound aside, {sum(s for _, s in more) / 3600:.1f} hours' if more else ''))
    lost = {t for _, t, _ in have} - topics
    if lost: sys.exit(f'These topics belong to no unit; add them to course.txt: {sorted(lost)}')

if __name__ == '__main__': main()
