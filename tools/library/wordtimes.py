#!/usr/bin/env python3
"""Works out when each word of the recordings is said, once, on a computer. LIBRARY.md says how to use it.

  wordtimes.py align <model> <found.jsonl> <folder of an unpacked pack, or the language's assets>...
  wordtimes.py pack <found.jsonl> <the language's assets> <folder>...

align needs torch, transformers, numpy and ffmpeg. <model> is a folder holding huggingface.co/Harveenchadha/hindi_large_wav2vec2,
a Hindi speech model under Apache 2.0. (Meta's MMS aligner is the usual choice, but its licence is non-commercial.) It says how likely
each letter is at each moment, so a text we already have can be lined up with its sound: CTC forced alignment.
"""
import json, os, re, subprocess, sys, time, unicodedata

HOP = 0.02      # seconds in one step of the models
PAD = 0.15      # sound taken in before and after each line
LONG = ord("~") - 48   # as in Times.kt
LATE = 0.04     # the models notice a word this long after it starts, measured against made speech with known times


def clips(folder):
    """(id, sound file, [(start, end, Devanagari)]) for each recording of an unpacked pack, or of the app's assets."""
    built = os.path.join(folder, "voices.txt")
    text, sound = (built, os.path.join(folder, "voices")) if os.path.exists(built) else (os.path.join(folder, "clips.txt"), folder)
    for block in re.split(r"(?m)^#", open(text, encoding="utf-8").read())[1:]:
        head, *rows = block.split("\n")
        head = [c.strip() for c in head.split("|")]
        lines = []
        for row in rows:
            if row[:1] == "=":
                c = [x.strip() for x in row[1:].split("|")]
                lines.append((float(c[0]), float(c[1]), c[3][3:] if len(head) > 6 else c[3]))
        yield head[0], os.path.join(sound, head[0] + ".ogg"), lines


class Model:
    def __init__(self, folder):
        import torch
        from transformers import Wav2Vec2ForCTC
        self.torch = torch
        self.net = Wav2Vec2ForCTC.from_pretrained(folder, dtype=torch.bfloat16).eval()
        v = json.load(open(os.path.join(folder, "vocab.json"), encoding="utf-8"))
        self.blank, self.gap = v["<pad>"], v["|"]
        self.letters = {unicodedata.normalize("NFD", k): i for k, i in v.items() if k not in ("|", "<s>", "</s>", "<pad>", "<unk>")}

    def spell(self, word):
        word, out, i = unicodedata.normalize("NFD", word), [], 0
        while i < len(word):
            n = 2 if len(word[i:i + 2]) == 2 and word[i:i + 2] in self.letters else 1
            if word[i:i + n] in self.letters: out.append(self.letters[word[i:i + n]])
            i += n
        return out

    def hear(self, x):
        """The log chance of each letter at each step."""
        import numpy as np
        t = self.torch
        x = (x - x.mean()) / np.sqrt(x.var() + 1e-7)
        with t.inference_mode():
            return t.log_softmax(self.net(t.from_numpy(x.astype(np.float32))[None].to(t.bfloat16)).logits[0].float(), -1).numpy()

    def align(self, x, start, end, words):
        """[start, end, score 0 to 1] for each word, None for one without letters; or None if the words can't fit."""
        import numpy as np
        a = max(0, start - PAD)
        x = x[int(a * 16000):int(min(len(x) / 16000, end + PAD) * 16000)]
        if len(x) < 800: return None
        lp = self.hear(x)
        want, own = [], []
        for i, w in enumerate(words):
            t = self.spell(w)
            if t and want: want.append(self.gap); own.append(-1)
            want += t; own += [i] * len(t)
        n, frames = len(want), len(lp)
        if n == 0 or frames < n + sum(p == q for p, q in zip(want, want[1:])): return None
        # Viterbi over blank, letter, blank, letter… The gap between two words may be skipped.
        size, none = 2 * n + 1, -1e9
        emit = np.empty((frames, size), np.float32)
        emit[:, 0::2] = lp[:, [self.blank]]; emit[:, 1::2] = lp[:, want]
        over = np.zeros(size, bool); over[1::2] = [k > 0 and want[k] != want[k - 1] for k in range(n)]
        over[[2 * k + 2 for k in range(n) if own[k] < 0]] = True
        best = np.full(size, none, np.float32); best[:2] = emit[0, :2]
        back = np.zeros((frames, size), np.int8)
        for f in range(1, frames):
            ways = np.full((3, size), none, np.float32)
            ways[0] = best; ways[1, 1:] = best[:-1]; ways[2, 2:] = best[:-2]; ways[2, ~over] = none
            back[f] = ways.argmax(0); best = ways.max(0) + emit[f]
        s = size - 1 if best[-1] >= best[-2] else size - 2
        path = [0] * frames
        for f in range(frames - 1, -1, -1): path[f] = s; s -= int(back[f, s])
        hits = [{} for _ in words]
        for f, s in enumerate(path):
            if s % 2 and own[s // 2] >= 0: hits[own[s // 2]].setdefault(s // 2, []).append((f, float(np.exp(lp[f, want[s // 2]]))))
        out = []
        for h in hits:
            at = [f for v in h.values() for f, _ in v]
            out.append([round(a + min(at) * HOP, 2), round(a + (max(at) + 1) * HOP, 2), round(sum(max(p for _, p in v) for v in h.values()) / len(h), 3)] if h else None)
        return out


def loudness(x):
    """How loud each hundredth of a second is: 0 is this recording's quiet, 1 its loud."""
    import numpy as np
    e = 10 * np.log10((x[:len(x) // 160 * 160].reshape(-1, 160) ** 2).mean(1) + 1e-9)
    low, high = np.quantile(e, [.1, .9])
    return (e - low) / max(high - low, 1)


def align(model, found, folders):
    """Adds to each word how loud it is where it starts, and for how long there is loud sound between it and the next word."""
    import numpy as np, torch
    torch.set_num_threads(int(os.environ.get("THREADS", "2")))
    done = {json.loads(l)["id"] for l in open(found)} if os.path.exists(found) else set()
    todo = [c for f in folders for c in clips(f) if c[0] not in done]
    m = Model(model)
    total, heard, began = sum(c[2][-1][1] for c in todo), 0, time.time()
    for i, (id, file, lines) in enumerate(todo):
        x = np.frombuffer(subprocess.run(["ffmpeg", "-v", "error", "-i", file, "-ar", "16000", "-ac", "1", "-f", "f32le", "-"], capture_output=True, check=True).stdout, np.float32)
        loud, rows = loudness(x), []
        for s, e, t in lines:
            row = m.align(x, s, e, t.split())
            said = [w for w in row or [] if w]
            for w, after in zip(said, [n[0] for n in said[1:]] + [e]):
                at = int(w[0] * 100)
                w += [round(float(loud[at:at + 8].mean()), 2) if at < len(loud) else 0, round(float((loud[int(w[1] * 100):int(after * 100)] > .4).sum()) / 100, 2)]
            rows.append(row)
        with open(found, "a") as out: out.write(json.dumps({"id": id, "lines": rows}) + "\n")
        heard += lines[-1][1]
        if i % 10 == 0: print(f"{time.strftime('%H:%M')} {i + 1} of {len(todo)}, {(total - heard) * (time.time() - began) / heard / 3600:.1f} hours left", flush=True)
    print("finished", flush=True)


def doubt(row):
    """Why a line's times can't be trusted, or None if they can. A word the model didn't recognise is still held in place by its
    neighbours, so what counts is how long the stretches without a sure word are."""
    if not row: return "no fit"
    said = [w for w in row if w]
    sure = [w for w in said if w[2] >= .5]
    if len(sure) < len(said) * .6: return "wrong words"
    ends = [said[0][0]] + [t for w in sure for t in w[:2]] + [said[-1][1]]
    for a, b in zip(ends[::2], ends[1::2]):
        if b - a > 1.5 and sum(a <= w[0] < b for w in said if w not in sure) > 1: return "part wrong"
    if any(w[4] > 1.5 for w in said): return "words missing"                    # someone talks on, and the text doesn't
    if sum(w[3] < .2 and w not in sure for w in said) > max(1, len(said) * .1): return "in silence"
    return None


def write(row, start, end):
    """A line's times as Times.kt reads them: for each word, the steps of 0.02 s since the one before."""
    out, last = "", 0
    times = [w and w[0] - LATE for w in row]
    for i, t in enumerate(times):
        # A word without letters, such as a dash, goes with the one after it.
        t = next((n for n in times[i:] if n is not None), end)
        step = max(last, round((t - start) / HOP))
        out += "~" * ((step - last) // LONG) + chr(48 + (step - last) % LONG)
        last = step
    return out


def pack(found, assets, folders):
    from collections import Counter
    all = {}
    for l in open(found):
        o = json.loads(l)
        all[o["id"]] = o["lines"]
    why, words = Counter(), Counter()
    for f in folders:
        built = os.path.exists(os.path.join(f, "voices.txt"))
        out = ""
        for id, _, lines in clips(f):
            if id not in all: print("not aligned:", f, id); continue
            out += "#" + id + "\n"
            for (s, e, text), row in zip(lines, all[id]):
                bad = doubt(row)
                why[bad] += 1; words[bad] += len(text.split())
                out += ("" if bad else write(row, s, e)) + "\n"
        name = os.path.join(assets, "times.txt" if built else os.path.join("times", json.load(open(os.path.join(f, "pack.json")))["id"] + ".txt"))
        os.makedirs(os.path.dirname(name), exist_ok=True)
        open(name, "w").write(out)
    for k, n in why.most_common(): print(f"{k or 'timed'}: {n} lines, {words[k]} words, {words[k] / sum(words.values()):.1%}")


if __name__ == "__main__":
    what, *rest = sys.argv[1:] or [""]
    if what == "align" and len(rest) > 2: align(rest[0], rest[1], rest[2:])
    elif what == "pack" and len(rest) > 2: pack(rest[0], rest[1], rest[2:])
    else: sys.exit(__doc__)
