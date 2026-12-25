#!/usr/bin/env python3
"""A sheet of published recordings for a person to listen to, and what their verdicts add up to.

  python3 listening.py write <folder of pack zips>   writes or renews docs/listening-sheet.md, keeping verdicts
  python3 listening.py sum                           says how often the read-aloud check was right, and what to remove

The sheet has ten recordings from each newer pack and all those in doubts.txt, which readaloud.py thinks were read aloud.
Which those are is in an HTML comment on the row, unseen on the rendered page, so it doesn't sway the listener."""
import argparse
import hashlib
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


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    what = p.add_subparsers(dest='what', required=True)
    what.add_parser('write').add_argument('folder')
    what.add_parser('sum')
    o = p.parse_args()
    old = open(SHEET, encoding='utf8').read() if os.path.exists(SHEET) else ''
    if o.what == 'sum':
        return print(summary(old))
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
