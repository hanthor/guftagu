#!/usr/bin/env python3
"""How many hours would move down a level if level 5 recordings in published packs were cut at pauses, and, with --out, those stretches.

  cuts.py <folder of published packs> [--pause 0.1] [--shortest 6]                   only measures
  cuts.py <folder of published packs> --out <folder> --round <name> [...]            also writes new packs there; needs ffmpeg

A cut falls in the middle of a pause between two timed lines of clips.txt, where choose.py would let a stretch end and the next begin.
Lines there are padded by 0.1 seconds on each side, so the default is a silence of 0.3 seconds. Each recording is shared out whole among
its stretches, to get the most time at level 2, then at 3 or lower, then at 4 or lower. The level rule is ramp_audit.py's; a stretch
keeps its recording's pace and number of speakers. A recording in several packs is counted once.

--out writes, for one-person level 5 recordings only, the stretches that come out at level 2 to 4 as new recordings, which have no pace of
their own, and that pass choose.fit. With the packs go cuts.tsv, listing each stretch and what it was cut from, and sample/, about 30
of them to listen to, Urdu ones first. Nothing is published.

A recording that is held back for a person's check (a "!" tag in library/titles.txt) or may have been read aloud (doubts.txt) is not cut
for --out: a stretch has a new id, so it would lose that mark. The measurement still counts these recordings.
"""
import argparse, collections, glob, hashlib, json, os, re, shutil, subprocess, sys, tempfile, zipfile
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import choose, coverage, harvest, ramp_audit, titles

GROUPS = ('two speakers', 'over 90 seconds', 'other level 5', 'levels 2 to 4')

def clips(folder):
    """(id, pack, seconds, speakers, [(start, end, words)]) for each recording in the packs, once."""
    out = {}
    for path in sorted(glob.glob(f'{folder}/*.zip')):
        pack = os.path.splitext(os.path.basename(path))[0]
        for head, rows in ramp_audit.blocks(zipfile.ZipFile(path).read('clips.txt').decode('utf8')):
            lines = [ramp_audit.cells(r[1:]) for r in rows if r.startswith('=')]
            out.setdefault(head[0], (head[0], pack, float(head[5]), len(head) - 6, [(float(c[0]), float(c[1]), ramp_audit.words_ur(c[2])) for c in lines]))
    return list(out.values())

def level(seconds, lines, speakers, common, pace, pack):
    load = ramp_audit.smoothed_load([w for _, _, words in lines for w in words], common, pace, speakers)
    return ramp_audit.clip_phase(seconds, load, speakers, pace, pack)

def cut(seconds, lines, speakers, common, pace, pack, pause, shortest):
    """The seconds at each level after cutting, and the stretches chosen: (start, end, first line, line after the last, level)."""
    edges, first = [0.0], [0]                          # where a cut may fall, and the line that follows it
    for i in range(1, len(lines)):
        a, b = lines[i-1], lines[i]
        if b[0] - a[1] >= pause - 1e-6 and a[2] and b[2] and a[2][-1] not in choose.HANGS and b[2][0] not in choose.LEANS_BACK:
            edges.append((a[1] + b[0]) / 2); first.append(i)
    edges.append(seconds); first.append(len(lines))
    best = [((0, 0, 0), collections.Counter(), [])]    # for the time up to each edge: seconds at <=2, <=3 and <=4, at each level, and the stretches
    for j in range(1, len(edges)):
        score, at, took = best[j-1]; found = (score, at + collections.Counter({5: edges[j] - edges[j-1]}), took)
        for i in range(j - 1, -1, -1):
            long = edges[j] - edges[i]
            if long > 90: break
            part = lines[first[i]:first[j]]
            if long < shortest or not part: continue
            p = level(long, part, speakers, common, pace, pack)
            if p == 5: continue
            score, at, took = best[i]; new = tuple(s + (long if p <= top else 0) for s, top in zip(score, (2, 3, 4)))
            if new > found[0]: found = (new, at + collections.Counter({p: long}), took + [(edges[i], edges[j], first[i], first[j], p)])
        best.append(found)
    return best[-1][1:]

def measure(found, common, pace, pause=0.1, shortest=6.0):
    """{group: (seconds at each level as published, and after cutting)}"""
    out = {g: (collections.Counter(), collections.Counter()) for g in GROUPS}
    for ident, pack, seconds, speakers, lines in found:
        p = level(seconds, lines, speakers, common, pace.get(ident), pack)
        group = 'levels 2 to 4' if p < 5 else 'two speakers' if speakers >= 2 else 'over 90 seconds' if seconds > 90 else 'other level 5'
        out[group][0][p] += seconds
        out[group][1].update(cut(seconds, lines, speakers, common, pace.get(ident), pack, pause, shortest)[0] if p == 5 else {p: seconds})
    return out

def stretches(folder, round_, common, pace, pause=0.1, shortest=6.0, skipped=None):
    """The new recordings to write, without their sound. [skipped] gets the ids left out as 'held' and as 'doubted'."""
    skipped = {} if skipped is None else skipped
    marked = {'held': {i for i, p in titles.read().items() if titles.waits(p)}, 'doubted': set(coverage.rows('doubts.txt'))}
    for why in marked: skipped[why] = set()
    info, rows = {}, {}
    for path in sorted(glob.glob(f'{folder}/*.zip')):
        with zipfile.ZipFile(path) as z:
            name = os.path.splitext(os.path.basename(path))[0]
            info[name] = json.loads(z.read('pack.json'))
            for head, body in ramp_audit.blocks(z.read('clips.txt').decode('utf8')): rows[name, head[0]] = (head, body)
    if any(re.search(rf'-{re.escape(round_)}(-\d+)?$', i['id']) for i in info.values()):
        sys.exit(f'Packs of round {round_} are there already; choose another --round.')
    out = []
    for source, pack, seconds, speakers, lines in clips(folder):
        if speakers >= 2 or level(seconds, lines, speakers, common, pace.get(source), pack) < 5: continue
        why = [w for w, ids in marked.items() if source in ids]
        for w in why: skipped[w].add(source)
        if why: continue
        head, body = rows[pack, source]
        timed = [ramp_audit.cells(r[1:]) for r in body if r.startswith('=')]
        was = info[pack]
        into = was['title'].lower().replace(' ', '-') + ''.join(f'-{k}' for k in ('hindi', 'formal') if f'-{k}' in pack) + f'-cut-{round_}'
        for a, z, i, j, _ in cut(seconds, lines, speakers, common, pace.get(source), pack, pause, shortest)[1]:
            part = lines[i:j]; long = round(z - a, 1)
            # As the app will see it: a new id is not in pace.txt.
            p = level(long, part, speakers, common, None, into)
            if p == 5 or not choose.fit([(float(c[0]), float(c[1]), 0, c[2], c[3]) for c in timed[i:j]]): continue
            ident = 'x' + hashlib.sha1(f'{source}@{a:.2f}'.encode()).hexdigest()[:10]
            block = [f'# {ident} | {harvest.step(long)} | ' + ' | '.join([*head[2:5], f'{long:.1f}'])]
            block += [r for r in body if r.startswith('@')]
            block.append(f'< {source}')   # so that the app doesn't offer both as new
            block += ['= ' + ' | '.join([f'{max(0, float(c[0]) - a):.2f}', f'{min(float(c[1]) - a, long):.2f}', *c[2:]]) for c in timed[i:j]]
            out.append(dict(id=ident, source=source, pack=pack, start=a, end=z, level=p, title=was['title'], into=into,
                            words=' '.join(c[2] for c in timed[i:j]), block='\n'.join(block),
                            info={**{k: was[k] for k in ('credit', 'source', 'licence', 'licenceUrl')}, 'changes': was['changes'] + ' Cut from a longer recording.'}))
    return out

def language(g): return 'hindi' if '-hindi' in g.get('into', '') else 'urdu'

def hours(found):
    """{language: hours} of the stretches; the Urdu side is the one levels 1 to 3 are short of."""
    out = {'urdu': 0.0, 'hindi': 0.0}
    for g in found: out[language(g)] += (g['end'] - g['start']) / 3600
    return out

def sample(found, size=30):
    """About [size] stretches, taken in turn from each place and level, Urdu before Hindi at each turn."""
    groups = collections.defaultdict(list)
    for g in sorted(found, key=lambda g: g['id']): groups[language(g), g['title'], g['level']].append(g)
    turns = [(n, key[0] == 'hindi', key[1:], g) for key, members in groups.items() for n, g in enumerate(members)]
    return [t[-1] for t in sorted(turns, key=lambda t: t[:3])][:size]

def write(folder, out, found):
    """Cuts the sound of [found] out of the packs in [folder] and writes the new packs and lists to [out]."""
    os.makedirs(f'{out}/sample', exist_ok=True)
    with tempfile.TemporaryDirectory() as work:
        for g in found:
            whole = f"{work}/{g['source']}.ogg"
            if not os.path.exists(whole):
                with zipfile.ZipFile(f"{folder}/{g['pack']}.zip") as z, open(whole, 'wb') as f: f.write(z.read(f"{g['source']}.ogg"))
            g['file'] = f"{work}/{g['id']}.ogg"
            subprocess.run(harvest.FFMPEG + ['-ss', f"{g['start']:.3f}", '-t', f"{g['end'] - g['start']:.3f}", '-i', whole, '-map_metadata', '-1',
                                             '-ac', '1', '-c:a', 'libopus', '-b:a', '24k', '-page_duration', '60000', g['file']], check=True)
        groups = collections.defaultdict(list)
        for g in found: groups[g['into'], g['title'], tuple(g['info'].items())].append(g)
        names = collections.Counter()
        for (into, title, say), members in sorted(groups.items()):
            names[into] += 1                               # packs that differ in credit or changes can't be one
            name = into if names[into] == 1 else f'{into[:into.rindex("-cut-")]}-{names[into]}{into[into.rindex("-cut-"):]}'
            harvest.write([(g['end'] - g['start'], g['id'], g['block'], g['file']) for g in members], name, title, False, out, say=dict(say))
        for g in sample(found): shutil.copy(g['file'], f"{out}/sample/level{g['level']}-{g['title'].lower().replace(' ', '-')}-{g['id']}.ogg")
    for name, listed in (('cuts.tsv', found), ('sample/sample.tsv', sample(found))):
        with open(f'{out}/{name}', 'w', encoding='utf8') as f:
            print('id', 'source', 'source pack', 'start', 'end', 'level', 'words', sep='\t', file=f)
            for g in listed: print(g['id'], g['source'], g['pack'], f"{g['start']:.2f}", f"{g['end']:.2f}", g['level'], g['words'], sep='\t', file=f)
    return found

def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('packs'); ap.add_argument('--pause', type=float, default=0.1); ap.add_argument('--shortest', type=float, default=6.0)
    ap.add_argument('--out', help='write the stretches as new packs here'); ap.add_argument('--round', help='goes in the new pack names; must be new, as published packs never change')
    o = ap.parse_args()
    if bool(o.out) != bool(o.round): ap.error('--out and --round go together')
    common = {}
    for i, w in enumerate(coverage.rows('common.txt')): common.setdefault(w.strip(), i)
    pace = {c[0]: (float(c[1]), int(c[2])) for c in map(str.split, coverage.rows('pace.txt'))}
    found = clips(o.packs)
    if not found: sys.exit(f'No packs in {o.packs}')
    got = measure(found, common, pace, o.pause, o.shortest)
    print(f'{len(found)} recordings, pause {o.pause}, shortest stretch {o.shortest}. Hours, before -> after cutting')
    print(f'{"":<18}' + ''.join(f'{f"level {p}":>15}' for p in (2, 3, 4, 5)))
    total = tuple(sum((g[side] for g in got.values()), collections.Counter()) for side in (0, 1))
    for name, (before, after) in [*got.items(), ('all', total)]:
        print(f'{name:<18}' + ''.join(f'{f"{before[p] / 3600:.1f} -> {after[p] / 3600:.1f}":>15}' for p in (2, 3, 4, 5)))
    if not o.out: return
    skipped = {}
    made = write(o.packs, o.out, stretches(o.packs, o.round, common, pace, o.pause, o.shortest, skipped))
    limit = sum((got[g][1] for g in ('over 90 seconds', 'other level 5')), collections.Counter())
    print(f'{len(made)} stretches written to {o.out}. Hours written, with the upper limit measured above for one-person level 5 recordings')
    print(f'Source recordings skipped: {len(skipped["held"])} held for a check, {len(skipped["doubted"])} doubted (one can be both). The upper limit still includes them.')
    by = hours(made); print(f'Hours written by language: Urdu {by["urdu"]:.2f}, Hindi {by["hindi"]:.2f}')
    for p in (2, 3, 4): print(f'level {p}: {sum(g["end"] - g["start"] for g in made if g["level"] == p) / 3600:.2f} of {limit[p] / 3600:.2f}')

if __name__ == '__main__': main()
