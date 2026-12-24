#!/usr/bin/env python3
"""Short titles and tags for the recordings in the packs, kept in library/titles.txt because a published pack never changes.

  titles.py show <folder of packs> [pack]      the recordings that have no title yet, with their words, ready to be read
  titles.py check <folder of packs>            what is missing or badly formed
  titles.py waiting <folder of packs> <out.md> lists the recordings that wait for a person's check
  titles.py stamp <catalog.json>               writes the new version and checksum into the list the app downloads

Each line is `id | tags | English | Urdu | Devanagari`. A tag ending in "!" keeps its recording out of recommendations until a person removes the "!".
Raise the number in the first line whenever anything changes, then run stamp: phones only fetch a higher version."""
import collections, glob, hashlib, json, os, re, sys, zipfile

HERE = os.path.dirname(os.path.abspath(__file__)); FILE = os.path.join(HERE, '..', '..', 'library', 'titles.txt')
TAGS = set('food home shopping family love work study health music film art travel city history language nature farming animals sport technology people faith politics caste law'.split())
SENSITIVE = {'faith', 'politics', 'caste', 'law'}

def version(text):
    m = re.match(r'# version (\d+)\n', text); return int(m[1]) if m else sys.exit('titles.txt must start with "# version <number>"')

def entry(catalog):
    """What the catalogue says about the titles beside it."""
    f = os.path.join(os.path.dirname(os.path.abspath(catalog)), 'titles.txt')
    if not os.path.exists(f): return {}
    b = open(f, 'rb').read(); return {'titles': {'version': version(b.decode('utf8')), 'url': 'titles.txt', 'sha256': hashlib.sha256(b).hexdigest()}}

def stamp(catalog):
    c = json.load(open(catalog, encoding='utf8')); c.pop('titles', None)
    json.dump(c | entry(catalog), open(catalog, 'w', encoding='utf8'), ensure_ascii=False, indent=1)

def read(file=FILE):
    return {p[0]: p for p in ([x.strip() for x in l.split('|')] for l in open(file, encoding='utf8') if l.strip() and l[0] != '#')}

def recordings(folder):
    for f in sorted(glob.glob(os.path.join(folder, '*.zip'))):
        c = None
        for l in zipfile.ZipFile(f).read('clips.txt').decode('utf8').splitlines():
            p = [x.strip() for x in l[1:].split('|')]
            if l[:1] == '#': 
                if c: yield c
                c = {'id': p[0], 'pack': os.path.basename(f), 'topic': p[2], 'place': p[3], 'seconds': float(p[5]), 'ask': '', 'text': []}
            elif l[:1] == '@': c['ask'] = p[1]
            elif l[:1] == '=': c['text'].append(p[3])
        if c: yield c

def check(folder):
    have = read(); ids = {c['id'] for c in recordings(folder)}; bad = []
    ids_in_file = [l.split('|')[0].strip() for l in open(FILE, encoding='utf8') if l.strip() and l[0] != '#']
    bad += [f'{i}: twice' for i, n in collections.Counter(ids_in_file).items() if n > 1] + [f'{i}: no title' for i in ids - have.keys()] + [f'{i}: no such recording' for i in have.keys() - ids]
    for i, p in have.items():
        if len(p) != 5 or not all(p): bad.append(f'{i}: needs five parts'); continue
        tags = [t.strip() for t in p[1].split(',')]
        if {t.rstrip('!') for t in tags} - TAGS: bad.append(f'{i}: unknown tag in {p[1]}')
        if any(t.endswith('!') and t[:-1] not in SENSITIVE for t in tags): bad.append(f'{i}: only {", ".join(sorted(SENSITIVE))} wait for a check')
        if not 2 <= len(p[2].split()) <= 6: bad.append(f'{i}: "{p[2]}" is not two to six words')
        if re.search('[A-Za-z\u0900-\u097f]', p[3]) or re.search('[A-Za-z\u0600-\u06ff]', p[4]) or re.search(r'\d{4,}', p[2] + p[3] + p[4]): bad.append(f'{i}: wrong script or a long number')
    same = {t: n for t, n in collections.Counter(p[2].lower() for p in have.values() if len(p) == 5).items() if n > 1}
    print('\n'.join(bad)); print(len(have), 'titles,', len(bad), 'faults,', sum(same.values()), 'share a title:', dict(sorted(same.items(), key=lambda x: -x[1])[:15])); return not bad

def main():
    what, args = (sys.argv[1:2] or [''])[0], sys.argv[2:]
    if what == 'stamp': stamp(args[0])
    elif what == 'check': sys.exit(0 if check(args[0]) else 1)
    elif what == 'show':
        have = read() if os.path.exists(FILE) else {}
        for c in recordings(args[0]):
            if c['id'] not in have and (len(args) < 2 or args[1] in c['pack']): print(f"{c['id']} | {c['topic']} | {c['place']} | {c['seconds']} s\n? {c['ask']}\n{' '.join(c['text'])}\n")
    elif what == 'waiting':
        have = read(); rows = [(c, have[c['id']]) for c in recordings(args[0]) if c['id'] in have and '!' in have[c['id']][1]]
        with open(args[1], 'w', encoding='utf8') as f:
            f.write(f'# Recordings waiting for a check\n\n{len(rows)} downloaded recordings touch on faith, politics, caste or law. The app lists them and finds them in a search, but never picks or suggests them until a person has listened.\n\n'
                    '**To check one:** listen to all of it in the app (search for its title). If it is fair, kind and suitable for a learner of any background, remove the `!` after its tag in [`library/titles.txt`](../library/titles.txt), raise the version in the first line, and run `python3 tools/library/titles.py stamp library/catalog.json`. '
                    'If it isn\'t, leave the `!` there.\n\nThis list is made by `titles.py waiting`. Don\'t edit it by hand.\n')
            for t in sorted(SENSITIVE):
                mine = [(c, p) for c, p in rows if t + '!' in [x.strip() for x in p[1].split(',')]]
                if mine: f.write(f'\n## {t.capitalize()} ({len(mine)})\n\n| Title | Topic | Place | Length | Number |\n|---|---|---|---|---|\n' + ''.join(f"| {p[2]} | {c['topic']} | {c['place']} | {int(c['seconds']) // 60}:{int(c['seconds']) % 60:02d} | {c['id']} |\n" for c, p in mine))
        print(len(rows), 'waiting')
    else: sys.exit(__doc__)

if __name__ == '__main__': main()
