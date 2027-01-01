#!/usr/bin/env python3
"""A sheet of published recordings for a person to listen to, and what their verdicts add up to.

  python3 listening.py write <folder of pack zips>   writes or renews docs/listening-sheet.md, keeping verdicts
  python3 listening.py sum                           says how often the read-aloud check was right, and what to remove
  python3 listening.py page <folder of pack zips> <out folder>   an offline page for hearing the recordings on the sheet and choosing verdicts
  python3 listening.py apply <decisions file>        writes the verdicts exported from that page, as `id | verdict` lines, into the sheet

The sheet has ten recordings from each newer pack and all those in doubts.txt, which readaloud.py thinks were read aloud.
Which those are is in an HTML comment on the row, unseen on the rendered page, so it doesn't sway the listener."""
import argparse
import hashlib
import html
import json
import os
import re
import zipfile

import readaloud
import titles

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../..')
SHEET = os.path.join(ROOT, 'docs/listening-sheet.md')
SITE = 'https://guftagu-web.trogdor30001.workers.dev'
NEWER = ('-easy-4', '-calls-5', '-6')                   # "-6" takes in "-formal-6"
EACH = 10
READ = 'sounds read aloud'
BAD = (READ, 'bad sound', "words don't match", 'cut off', 'not suitable')
VERDICTS = ('fine', *BAD)
# The last pipe may be left off. Every other cell is held to its shape, so that a verdict typed in the wrong place is not dropped.
ROW = re.compile(r'\|(?P<title>[^|]*)\|(?P<pack> *[\w-]+ *)\|(?P<length> *\d+:\d\d *)\| *\[(?P<id>[\w-]+)\]\([^)\s]*/r/(?P=id)\)'
                 r'(?P<flagged><!--flagged-->)? *\|(?P<verdict>[^|]*)\|?')
RULE = re.compile(r'\|(?: *:?-+:? *\|){5}')                 # the line under the table's headings

HEAD = f"""# Listening sheet

Written by `tools/library/listening.py`; [how to use it](../LIBRARY.md#listening-to-what-is-published). Type only in the last column.

Play all of a recording, then write one of: {", ".join(f"`{v}`" for v in VERDICTS)}. Leave it empty until you have heard it.

| Title | Pack | Length | Listen | Verdict |
|---|---|---|---|---|
"""


def order(id):
    """A shuffle that comes out the same on every run."""
    return hashlib.sha256(id.encode()).hexdigest()


def rows(text):
    """Recording id to the cells of its row. Stops at any line of the table it cannot read, as a verdict may be on it."""
    found, wrong, table = {}, [], False
    for n, line in enumerate(text.splitlines(), 1):
        line = line.strip()
        if not table:
            table = bool(RULE.fullmatch(line))
        elif line:
            m = ROW.fullmatch(line)
            if m and m['id'] not in found:
                found[m['id']] = {k: (v or '').strip() for k, v in m.groupdict().items()} | {'flagged': 'yes' if m['flagged'] else ''}
            else:
                wrong.append(f'line {n}{", a second row for one recording" if m else ""}: {line}')
    if text.strip() and not table:
        raise SystemExit('The table on the sheet has lost the line under its heading, |---|---|---|---|---|')
    if wrong:
        raise SystemExit('Cannot read these lines of the sheet. Put them right, so that no verdict is lost:\n' + '\n'.join(wrong))
    return found


def sheet(folder, catalog, doubts, named, old=''):
    have, chosen = {}, set()
    for p in catalog['packs']:
        with zipfile.ZipFile(os.path.join(folder, f'{p["id"]}-v{p["version"]}.zip')) as z:
            clips = {c.id: c for c in readaloud.clips(p['id'], z.read('clips.txt').decode('utf8'))}
        have |= clips
        if p['id'].endswith(NEWER):
            chosen |= set(sorted(clips, key=order)[:EACH])
    if doubts - have.keys():
        raise SystemExit('In doubts.txt but in no pack: ' + ', '.join(sorted(doubts - have.keys())))
    before = rows(old)
    heard = {i: r for i, r in before.items() if r['verdict']}
    out = []
    for i in sorted(chosen | doubts | heard.keys(), key=order):
        was, c = heard.get(i), have.get(i)
        title = named[i][2] if i in named else c.topic if c else was['title']
        pack, length = (c.pack, f'{int(c.seconds) // 60}:{int(c.seconds) % 60:02}') if c else (was['pack'], was['length'])
        # Once heard, a row stays as flagged as it was then, or running the check again would change its hit rate.
        flagged = was['flagged'] if was else i in doubts
        out.append(f'| {title} | {pack} | {length} | [{i}]({SITE}/r/{i}){"<!--flagged-->" if flagged else ""} | {was["verdict"] if was else ""} |\n')
    return HEAD + ''.join(out)


def summary(text):
    all = rows(text)
    said = {i: r['verdict'].lower() for i, r in all.items() if r['verdict']}
    wrong = [f'{i}: "{v}"' for i, v in sorted(said.items()) if v not in VERDICTS]
    if wrong:
        raise SystemExit(f'Not a verdict ({", ".join(VERDICTS)}):\n' + '\n'.join(wrong))
    if not said:
        return 'Nothing has been heard yet.'
    out = []
    for name, flagged in (('Flagged', 'yes'), ('Not flagged', '')):
        group = [i for i, r in all.items() if r['flagged'] == flagged]
        heard = [said[i] for i in group if i in said]
        share = f', {heard.count(READ)} ({heard.count(READ) / len(heard):.0%}) sound read aloud' if heard else ''
        out.append(f'{name}: {len(heard)} of {len(group)} heard{share}.')
    bad = [f'{i} {v}' for i, v in sorted(said.items()) if v in BAD]
    return '\n'.join(out + (['Bad, to remove:', *bad] if bad else ['Nothing bad so far.']))


PAGE = r"""<!doctype html><meta charset="utf-8"><title>Recordings to hear</title>
<style>body{font:16px/1.6 sans-serif;max-width:45em;margin:auto;padding:1em}article{border-top:1px solid #999;padding:1em 0}audio{width:100%}header{position:sticky;top:0;background:#fff;padding:.5em 0}label{display:inline-block;margin-right:1em}</style>
<header><b id="count"></b> <button id="export">Export decisions</button></header>
<p>Play all of each recording, then choose what it was. Leave it alone until you have heard it. Your choices are saved in this browser, so you can stop and carry on. Export whenever you like, and send the file back.</p>
<!--recordings-->
<script>
const all = [...document.querySelectorAll('article')], saved = JSON.parse(localStorage.getItem('listening') || '{}')
const choice = a => a.querySelector('input:checked')?.value
const count = () => document.getElementById('count').textContent = all.filter(choice).length + ' of ' + all.length + ' decided'
for (const a of all) {
  const original = choice(a) || ''  // what the sheet says; a choice saved against something else is out of date
  const kept = saved[a.id]?.was === original && [...a.querySelectorAll('input')].find(i => i.value === saved[a.id].v)
  if (kept) a.querySelectorAll('input').forEach(i => i.checked = i === kept)
  a.oninput = () => { saved[a.id] = {v: choice(a), was: original}; localStorage.setItem('listening', JSON.stringify(saved)); count() }
}
document.getElementById('export').onclick = () => {
  const lines = all.filter(choice).map(a => a.id + ' | ' + choice(a) + '\n')
  const link = document.createElement('a'); link.href = URL.createObjectURL(new Blob(lines, {type: 'text/plain'})); link.download = 'decisions.txt'; link.click()
}
count()
</script>
"""


def page(folder, out, text):
    """Writes out/index.html and out/audio for the recordings on the sheet, in its order, and says how many were left out.
    Nothing on the page says which recordings the read-aloud check flagged."""
    have = {c['id']: c for c in titles.recordings(folder)}
    os.makedirs(os.path.join(out, 'audio'), exist_ok=True)
    e, parts, missing = html.escape, [], 0
    for i, r in rows(text).items():
        c = have.get(i)
        if not c:
            missing += 1
            continue
        with zipfile.ZipFile(os.path.join(folder, c['pack'])) as z, open(os.path.join(out, 'audio', i + '.ogg'), 'wb') as f:
            f.write(z.read(i + '.ogg'))
        said = ''.join(f'<p dir="auto">{e(x)}</p>' for x in [c['asked'], c['ask'], *(x for line in c['lines'] for x in line)] if x)
        radios = ' '.join(f'<label><input type="radio" name="{e(i)}" value="{e(v)}"{" checked" if v == r["verdict"].lower() else ""}> {e(v)}</label>' for v in VERDICTS)
        parts.append(f'<article id="{e(i)}"><h2 dir="auto">{e(r["title"])}</h2><p>{e(r["pack"])} · {e(r["length"])} · {e(i)}</p>'
                     f'<audio controls preload="none" src="audio/{e(i)}.ogg"></audio><details><summary>Transcript</summary>{said}</details><p>{radios}</p></article>')
    with open(os.path.join(out, 'index.html'), 'w', encoding='utf8') as f:
        f.write(PAGE.replace('<!--recordings-->', '\n'.join(parts)))
    print(len(parts), 'to hear,', missing, 'on the sheet but not in these packs:', os.path.join(out, 'index.html'))


def apply(text, decisions):
    """The sheet with the verdicts of `id | verdict` lines written into it, or SystemExit naming every fault, with nothing changed."""
    have, said, bad = rows(text), {}, []
    for n, line in enumerate(decisions.splitlines(), 1):
        if not line.strip() or line.lstrip().startswith('#'):
            continue
        i, bar, v = (x.strip() for x in line.partition('|'))
        v = v.lower()
        if not bar:
            bad.append(f'line {n}: write id | verdict: {line.strip()}')
        elif i not in have:
            bad.append(f'{i}: no such recording on the sheet')
        elif i in said:
            bad.append(f'{i}: twice')
        elif v not in VERDICTS:
            bad.append(f'{i}: "{v}" is not a verdict ({", ".join(VERDICTS)})')
        else:
            said[i] = v
    if bad:
        raise SystemExit('Nothing was changed.\n' + '\n'.join(bad))
    out, table = [], False
    for line in text.split('\n'):
        m = ROW.fullmatch(line.strip()) if table else None
        table = table or bool(RULE.fullmatch(line.strip()))
        if m and m['id'] in said:
            s = line.strip()  # what follows the verdict cell is only its closing pipe
            line = f'{s[:m.start("verdict")]} {said[m["id"]]} |'
        out.append(line)
    return '\n'.join(out)


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    what = p.add_subparsers(dest='what', required=True)
    what.add_parser('write').add_argument('folder')
    what.add_parser('sum')
    pg = what.add_parser('page')
    pg.add_argument('folder')
    pg.add_argument('out')
    what.add_parser('apply').add_argument('decisions')
    o = p.parse_args()
    old = open(SHEET, encoding='utf8').read() if os.path.exists(SHEET) else ''
    if o.what == 'sum':
        return print(summary(old))
    if o.what == 'page':
        return page(o.folder, o.out, old)
    if o.what == 'apply':
        with open(o.decisions, encoding='utf-8-sig') as f:
            text = apply(old, f.read())
        with open(SHEET, 'w', encoding='utf8') as f:
            f.write(text)
        return print(len(rows(text)), 'rows,', sum(bool(r['verdict']) for r in rows(text).values()), 'with a verdict')
    with open(os.path.join(ROOT, 'library/catalog.json'), encoding='utf8') as f:
        catalog = json.load(f)
    with open(os.path.join(ROOT, 'app/src/main/assets/languages/ur/doubts.txt'), encoding='utf8') as f:
        doubts = set(f.read().split())
    text = sheet(o.folder, catalog, doubts, titles.read(), old)
    with open(SHEET, 'w', encoding='utf8') as f:
        f.write(text)
    print(len(rows(text)), 'recordings on', os.path.relpath(SHEET))


if __name__ == '__main__':
    main()
