#!/usr/bin/env python3
"""Chooses between Devanagari spellings that look the same in Urdu script by listening: سر is सर or सिर, میں is में or मैं.
The bigram model in devanagari.py only guesses these from the words beside them. Run it on new packs before they are published.

  hearwords.py test <model> <pack with human Devanagari>...     how often the ear agrees with the person who wrote it
  hearwords.py find <model> <fixes.tsv> <pack>...               writes each word that should change: id, line, word, old, new, how sure
  hearwords.py apply <fixes.tsv> <pack>...                      changes them in packs that aren't published yet

<model> is the same Hindi speech model as in wordtimes.py. The sound is never changed."""
import collections, io, json, os, re, subprocess, sys, zipfile
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import wordtimes

# Only pairs where the ear agreed with people nearly always. It can't tell सौ from सो, or मैम from मेम.
GROUPS = [g.split() for g in ('सर सिर', 'में मैं', 'क्या किया', 'इस उस', 'इसमें उसमें', 'इसका उसका', 'इसके उसके', 'इसकी उसकी', 'इन उन', 'कितने कुत्ते')]
OTHERS = {w: [o for o in g if o != w] for g in GROUPS for w in g}
SURE = 3.0      # how much greater the log chance of the twin must be before a word is changed
# Reading 200 changes in their sentences showed where it is too eager, so these need more: a hurried मैं or क्या, and में after these words.
WARY = {'मैं': 8.0, 'क्या': 8.0, 'किया': 8.0, 'सर': 99.0}
AFTER = {('बाद', 'में'), ('टाइम', 'में')}

def sure(words, k, more): return more > max(WARY.get(words[k], SURE), 6 if (words[k - 1] if k else '', words[k]) in AFTER else 0)

def lines(text):
    """(id, line number, start, end, Devanagari words, tag) for each line of clips.txt."""
    ident = n = None
    for l in text.split('\n'):
        if l.startswith('#'): ident = l[1:].split('|')[0].strip(); n = -1
        elif l.startswith('='):
            n += 1; c = [x.strip() for x in l[1:].split('|')]
            yield ident, n, float(c[0]), float(c[1]), re.sub(r'^[AB]: ', '', c[3]).split()

class Ear:
    def __init__(self, folder):
        import torch
        torch.set_num_threads(int(os.environ.get('THREADS', '2'))); self.t = torch; self.m = wordtimes.Model(folder)
    def chance(self, lp, texts):
        """The log chance of each text, given what was heard."""
        t = self.t; want = []
        for words in texts:
            ids = []
            for w in words:
                s = self.m.spell(w)
                if s: ids += ([self.m.gap] if ids else []) + s
            want.append(ids)
        size = [len(i) for i in want]
        return (-t.nn.functional.ctc_loss(t.from_numpy(lp)[:, None].expand(-1, len(want), -1), t.tensor(sum(want, [])), t.tensor([len(lp)] * len(want)), t.tensor(size), blank=self.m.blank, reduction='none')).tolist()

def judged(folder, packs, done=()):
    """For each word with a twin: (pack, id, line, place, the line's words, likeliest twin, how much likelier the twin is)."""
    import numpy as np
    ear = Ear(folder)
    for p in packs:
        z = zipfile.ZipFile(p); by = collections.defaultdict(list)
        for i, n, a, b, words in lines(z.read('clips.txt').decode('utf8')):
            at = [k for k, w in enumerate(words) if w in OTHERS]
            if at and i not in done: by[i].append((n, a, b, words, at))
        for i, todo in by.items():
            x = np.frombuffer(subprocess.run(['ffmpeg', '-v', 'error', '-i', '-', '-ar', '16000', '-ac', '1', '-f', 'f32le', '-'], input=z.read(i + '.ogg'), capture_output=True, check=True).stdout, np.float32)
            for n, a, b, words, at in todo:
                s = x[int(max(0, a - wordtimes.PAD) * 16000):int((b + wordtimes.PAD) * 16000)]
                if len(s) < 800: continue
                tries = [(k, o) for k in at for o in OTHERS[words[k]]]
                got = ear.chance(ear.m.hear(s), [words] + [words[:k] + [o] + words[k + 1:] for k, o in tries])
                for k in at:
                    best, o = max((c, o) for (j, o), c in zip(tries, got[1:]) if j == k)
                    if got[0] > -1e8: yield p, i, n, k, words, o, best - got[0]

def test(folder, packs):
    seen = collections.defaultdict(list)
    for p, i, n, k, words, o, more in judged(folder, packs): seen[words[k]].append((more, o, sure(words, k, more)))
    for w, v in sorted(seen.items(), key=lambda x: -len(x[1])):
        wrong = collections.Counter(o for m, o, yes in v if yes)
        print(f'{w}: {len(v)} written, kept {1 - sum(wrong.values()) / len(v):.1%}, surely heard {sum(x[0] < -SURE for x in v) / len(v):.0%}', dict(wrong), flush=True)

def find(folder, out, packs):
    """Carries on where it stopped: the numbers in <fixes.tsv>.done have been listened to."""
    done = set(open(out + '.done').read().split()) if os.path.exists(out + '.done') else set(); last = None
    with open(out, 'a', encoding='utf8') as f, open(out + '.done', 'a') as d:
        for p, i, n, k, words, o, more in judged(folder, packs, done):
            if last and i != last: print(last, file=d, flush=True)
            last = i
            if sure(words, k, more): print(i, n, k, words[k], o, f'{more:.1f}', sep='\t', file=f, flush=True)
        if last: print(last, file=d)

def apply(fixes, packs):
    want = collections.defaultdict(dict)
    for l in open(fixes, encoding='utf8'): i, n, k, w, o = l.rstrip('\n').split('\t')[:5]; want[i, int(n)][int(k)] = (w, o)
    for p in packs:
        with zipfile.ZipFile(p) as z: files = [(n, z.read(n)) for n in z.namelist()]
        done = 0; out = []; ident = n = None
        for l in dict(files)['clips.txt'].decode('utf8').split('\n'):
            if l.startswith('#'): ident = l[1:].split('|')[0].strip(); n = -1
            elif l.startswith('='):
                n += 1; c = l.split(' | '); tag, words = re.match(r'([AB]: )?(.*)', c[3], re.S).groups(); words = words.split(' ')
                for k, (w, o) in want.get((ident, n), {}).items():
                    if words[k] != w: sys.exit(f'{ident} line {n} no longer says {w}')
                    words[k] = o; done += 1
                c[3] = (tag or '') + ' '.join(words); l = ' | '.join(c)
            out.append(l)
        if not done: print(os.path.basename(p), 'left as it is'); continue   # writing it again would change its checksum
        with zipfile.ZipFile(p + '.new', 'w', zipfile.ZIP_STORED) as z:
            for name, b in files: z.writestr(name, '\n'.join(out).encode('utf8') if name == 'clips.txt' else b)
        os.replace(p + '.new', p); print(os.path.basename(p), done, 'words changed')

if __name__ == '__main__':
    a = sys.argv[1:]
    if a[:1] == ['test'] and len(a) > 2: test(a[1], a[2:])
    elif a[:1] == ['find'] and len(a) > 3: find(a[1], a[2], a[3:])
    elif a[:1] == ['apply'] and len(a) > 2: apply(a[1], a[2:])
    else: sys.exit(__doc__)
