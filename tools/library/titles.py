#!/usr/bin/env python3
"""Short titles and tags for the recordings in the packs, kept in library/titles.txt because a published pack never changes.

  titles.py show <folder of packs> [pack]      the recordings that have no title yet, with their words, ready to be read
  titles.py check <folder of packs>            what is missing or badly formed
  titles.py waiting <folder of packs> <out.md> lists the recordings that wait for a person's check
  titles.py listen <folder of packs> <out folder>   an offline page for hearing each waiting recording and choosing clear or keep
  titles.py apply <decisions file>                  clears what the listener cleared, saves why the rest are kept, and stamps the catalogue
  titles.py stamp <catalog.json>               writes the new version and checksum into the list the app downloads

Each line is `id | tags | English | Urdu | Devanagari`. A tag ending in "!" keeps its recording out of recommendations until a person removes the "!".
Raise the number in the first line whenever anything changes, then run stamp: phones only fetch a higher version."""
import collections, glob, hashlib, html, json, os, re, sys, zipfile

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

def read(file=None):
    return {p[0]: p for p in ([x.strip() for x in l.split('|')] for l in open(file or FILE, encoding='utf8') if l.strip() and l[0] != '#')}

def recordings(folder):
    for f in sorted(glob.glob(os.path.join(folder, '*.zip'))):
        c = None
        for l in zipfile.ZipFile(f).read('clips.txt').decode('utf8').splitlines():
            p = [x.strip() for x in l[1:].split('|')]
            if l[:1] == '#': 
                if c: yield c
                c = {'id': p[0], 'pack': os.path.basename(f), 'topic': p[2], 'place': p[3], 'seconds': float(p[5]), 'ask': '', 'asked': '', 'text': [], 'lines': []}
            elif l[:1] == '@': c['asked'], c['ask'] = p[0], p[1]
            elif l[:1] == '=': c['text'].append(p[3]); c['lines'].append(p[2:])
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

def waits(p):
    return '!' in p[1]

def kept():
    """Why each recording that was heard and not cleared stays marked, from kept.txt beside titles.txt."""
    f = os.path.join(os.path.dirname(FILE), 'kept.txt')
    return dict([x.strip() for x in l.split('|', 1)] for l in open(f, encoding='utf8') if l.strip() and l[0] != '#') if os.path.exists(f) else {}

PAGE = r"""<!doctype html><meta charset="utf-8"><title>Recordings to check</title>
<style>body{font:16px/1.6 sans-serif;max-width:45em;margin:auto;padding:1em}article{border-top:1px solid #999;padding:1em 0}audio,textarea{width:100%}header{position:sticky;top:0;background:#fff;padding:.5em 0}</style>
<header><b id="count"></b> <button id="export">Export decisions</button></header>
<p>Listen to all of each recording. Clear it if it is fair, kind and suitable for a learner of any background. Otherwise keep it and say why.
Your choices are saved in this browser, so you can stop and carry on. Export whenever you like, and send the file back.</p>
<!--recordings-->
<script>
const all = [...document.querySelectorAll('article')], saved = JSON.parse(localStorage.getItem('decisions') || '{}')
const choice = a => a.querySelector('input:checked')?.value, why = a => a.querySelector('textarea').value.replace(/\s+/g, ' ').trim()
const done = a => choice(a) === 'clear' || (choice(a) === 'keep' && why(a) !== '')
const count = () => document.getElementById('count').textContent = all.filter(done).length + ' of ' + all.length + ' decided'
for (const a of all) {
  const s = saved[a.id]
  if (s) { a.querySelectorAll('input').forEach(i => i.checked = i.value === s[0]); a.querySelector('textarea').value = s[1] }
  a.oninput = () => { saved[a.id] = [choice(a), a.querySelector('textarea').value]; localStorage.setItem('decisions', JSON.stringify(saved)); count() }
}
document.getElementById('export').onclick = () => {
  const half = all.filter(a => choice(a) === 'keep' && !done(a))
  if (half.length) alert(half.length + ' kept without a reason are left out of the file.')
  const lines = all.filter(done).map(a => a.id + ' | ' + choice(a) + (choice(a) === 'keep' ? ' | ' + why(a) : '') + '\n')
  const link = document.createElement('a'); link.href = URL.createObjectURL(new Blob(lines, {type: 'text/plain'})); link.download = 'decisions.txt'; link.click()
}
count()
</script>
"""

def listen(folder, out):
    have, why, e, parts = read(), kept(), html.escape, []
    waiting = {c['id']: c for c in recordings(folder) if c['id'] in have and waits(have[c['id']])}
    os.makedirs(os.path.join(out, 'audio'), exist_ok=True)
    for i, c in waiting.items():
        with zipfile.ZipFile(os.path.join(folder, c['pack'])) as z, open(os.path.join(out, 'audio', i + '.ogg'), 'wb') as f: f.write(z.read(i + '.ogg'))
        p, reason = have[i], why.get(i, '')
        said = ''.join(f'<p dir="auto">{e(x)}</p>' for x in [c['asked'], c['ask'], *(x for line in c['lines'] for x in line)] if x)
        parts.append(f'<article id="{e(i)}"><h2>{e(p[2])}</h2><p dir="auto">{e(p[3])} · {e(p[4])}</p><p>{e(p[1])} · {e(c["topic"])} · {e(c["place"])} · {e(i)}</p>'
                     f'<audio controls preload="none" src="audio/{e(i)}.ogg"></audio><details><summary>Transcript</summary>{said}</details>'
                     f'<label><input type="radio" name="{e(i)}" value="clear"> Clear</label> <label><input type="radio" name="{e(i)}" value="keep"{" checked" if reason else ""}> Keep, because:</label>'
                     f'<textarea>{e(reason)}</textarea></article>')
    with open(os.path.join(out, 'index.html'), 'w', encoding='utf8') as f: f.write(PAGE.replace('<!--recordings-->', '\n'.join(parts)))
    print(len(waiting), 'to hear,', sum(map(waits, have.values())) - len(waiting), 'not in these packs:', os.path.join(out, 'index.html'))

def apply(decisions):
    have, why, clear, seen, bad = read(), kept(), set(), set(), []
    for l in open(decisions, encoding='utf-8-sig'):
        if not l.strip() or l[0] == '#': continue
        i, what, reason = ([x.strip() for x in l.split('|', 2)] + ['', ''])[:3]
        if i not in have: bad.append(f'{i}: no such recording')
        elif i in seen: bad.append(f'{i}: twice')
        elif what == 'clear': clear.add(i); why.pop(i, None)
        elif what != 'keep': bad.append(f'{i}: say clear or keep')
        elif not reason: bad.append(f'{i}: keep needs a reason')
        elif not waits(have[i]): bad.append(f'{i}: is not waiting, so put its "!" back by hand first')
        else: why[i] = reason
        seen.add(i)
    if bad: sys.exit('Nothing was changed.\n' + '\n'.join(bad))
    clear = {i for i in clear if waits(have[i])}; here = os.path.dirname(FILE)
    if clear:
        lines = open(FILE, encoding='utf8').read().split('\n'); number = version(lines[0] + '\n') + 1
        for n, l in enumerate(lines):
            p = l.split('|')
            if l[:1] != '#' and p[0].strip() in clear: p[1] = p[1].replace('!', ''); lines[n] = '|'.join(p)
        lines[0] = f'# version {number}'
        with open(FILE, 'w', encoding='utf8') as f: f.write('\n'.join(lines))
    with open(os.path.join(here, 'kept.txt'), 'w', encoding='utf8') as f:
        f.write('# id | why it stays marked. Written by titles.py apply.\n' + ''.join(f'{i} | {r}\n' for i, r in sorted(why.items())))
    stamp(os.path.join(here, 'catalog.json'))
    print(len(clear), 'cleared,', len(why), 'kept with a reason')

def main():
    what, args = (sys.argv[1:2] or [''])[0], sys.argv[2:]
    if what == 'stamp': stamp(args[0])
    elif what == 'listen': listen(*args)
    elif what == 'apply': apply(*args)
    elif what == 'check': sys.exit(0 if check(args[0]) else 1)
    elif what == 'show':
        have = read() if os.path.exists(FILE) else {}
        for c in recordings(args[0]):
            if c['id'] not in have and (len(args) < 2 or args[1] in c['pack']): print(f"{c['id']} | {c['topic']} | {c['place']} | {c['seconds']} s\n? {c['ask']}\n{' '.join(c['text'])}\n")
    elif what == 'waiting':
        have, why = read(), kept(); rows = [(c, have[c['id']]) for c in recordings(args[0]) if c['id'] in have and waits(have[c['id']])]
        with open(args[1], 'w', encoding='utf8') as f:
            f.write(f'# Recordings waiting for a check\n\n{len(rows)} downloaded recordings touch on faith, politics, caste or law. The app lists them and finds them in a search, but until a person has listened, never picks a new one; one you have already heard can come back on Today.\n\n'
                    '**To check them:** run `python3 tools/library/titles.py listen <folder of packs> <out folder>` and open `index.html` there in Firefox or Chrome. It works offline. '
                    'Listen to all of each recording, then choose clear (it is fair, kind and suitable for a learner of any background) or keep, with a reason. Export the decisions, in as many batches as you like, and apply each with '
                    '`python3 tools/library/titles.py apply decisions.txt`. That removes the `!` from what was cleared, saves the reasons in [`library/kept.txt`](../library/kept.txt), raises the version in [`library/titles.txt`](../library/titles.txt) if anything was cleared, and stamps `library/catalog.json`. Then make this list again.'
                    '\n\nThis list is made by `titles.py waiting`. Don\'t edit it by hand.\n')
            for t in sorted(SENSITIVE):
                mine = [(c, p) for c, p in rows if t + '!' in [x.strip() for x in p[1].split(',')]]
                if not mine: continue
                said = any(c['id'] in why for c, p in mine)
                reason = lambda i: f" {why.get(i, '').replace('|', chr(92) + '|')} |" if said else ''
                f.write(f'\n## {t.capitalize()} ({len(mine)})\n\n| Title | Topic | Place | Length | Number |' + (' Why it stays marked |' if said else '') + '\n|---|---|---|---|---|' + ('---|' if said else '') + '\n'
                        + ''.join(f"| {p[2]} | {c['topic']} | {c['place']} | {int(c['seconds']) // 60}:{int(c['seconds']) % 60:02d} | {c['id']} |{reason(c['id'])}\n" for c, p in mine))
        print(len(rows), 'waiting')
    else: sys.exit(__doc__)

if __name__ == '__main__': main()
