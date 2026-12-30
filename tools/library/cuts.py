#!/usr/bin/env python3
"""How many hours would move down a level if level 5 recordings in published packs were cut at pauses. It only measures.

  cuts.py <folder of published packs> [--pause 0.1] [--shortest 6]

A cut falls in the middle of a pause between two timed lines of clips.txt, where choose.py would let a stretch end and the next begin.
Lines there are padded by 0.1 seconds on each side, so the default is a silence of 0.3 seconds. Each recording is shared out whole among
its stretches, to get the most time at level 2, then at 3 or lower, then at 4 or lower. The level rule is ramp_audit.py's; a stretch
keeps its recording's pace and number of speakers. A recording in several packs is counted once.
"""
import argparse, collections, glob, os, sys, zipfile
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import choose, coverage, ramp_audit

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
    """The seconds at each level after cutting."""
    edges, first = [0.0], [0]                          # where a cut may fall, and the line that follows it
    for i in range(1, len(lines)):
        a, b = lines[i-1], lines[i]
        if b[0] - a[1] >= pause - 1e-6 and a[2] and b[2] and a[2][-1] not in choose.HANGS and b[2][0] not in choose.LEANS_BACK:
            edges.append((a[1] + b[0]) / 2); first.append(i)
    edges.append(seconds); first.append(len(lines))
    best = [((0, 0, 0), collections.Counter())]        # for the time up to each edge: seconds at <=2, <=3 and <=4, and at each level
    for j in range(1, len(edges)):
        score, at = best[j-1]; found = (score, at + collections.Counter({5: edges[j] - edges[j-1]}))
        for i in range(j - 1, -1, -1):
            long = edges[j] - edges[i]
            if long > 90: break
            part = lines[first[i]:first[j]]
            if long < shortest or not part: continue
            p = level(long, part, speakers, common, pace, pack)
            if p == 5: continue
            score, at = best[i]; new = tuple(s + (long if p <= top else 0) for s, top in zip(score, (2, 3, 4)))
            if new > found[0]: found = (new, at + collections.Counter({p: long}))
        best.append(found)
    return best[-1][1]

def measure(found, common, pace, pause=0.1, shortest=6.0):
    """{group: (seconds at each level as published, and after cutting)}"""
    out = {g: (collections.Counter(), collections.Counter()) for g in GROUPS}
    for ident, pack, seconds, speakers, lines in found:
        p = level(seconds, lines, speakers, common, pace.get(ident), pack)
        group = 'levels 2 to 4' if p < 5 else 'two speakers' if speakers >= 2 else 'over 90 seconds' if seconds > 90 else 'other level 5'
        out[group][0][p] += seconds
        out[group][1].update(cut(seconds, lines, speakers, common, pace.get(ident), pack, pause, shortest) if p == 5 else {p: seconds})
    return out

def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('packs'); ap.add_argument('--pause', type=float, default=0.1); ap.add_argument('--shortest', type=float, default=6.0)
    o = ap.parse_args()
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

if __name__ == '__main__': main()
