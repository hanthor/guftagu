#!/usr/bin/env python3
"""Lists recordings that may have been read aloud, from the text and timings in the packs: python3 readaloud.py <folder of packs>

  --evidence found.tsv   writes the evidence for every recording judged, likeliest first
  --out doubts.txt       writes the ids of the flagged ones, for app/src/main/assets/languages/ur/doubts.txt

People making it up as they go use fillers, start again, and hurry and slow down. This looks for one person speaking slowly for at least
15 seconds with hardly any of that. It hears nothing: careful speakers look the same, and NOBODY HAS LISTENED TO CHECK IT. So the app only
puts the flagged ones lower, and never hides them for it.

Packs made from the Hindi archives are left out, since their transcripts were tidied and have lost the slips."""
import argparse
import collections
import glob
import math
import os
import statistics
import zipfile

FILLERS = set('تو مطلب وغیرہ ہاں جی نا بس یعنی اچھا دیکھیے دیکھئے ویسے ارے اوکے'.split())
# Said twice on purpose: "slowly slowly", "each his own".
MEANT = set('''الگ دھیرے آہستہ اچھے اچھی اچھا کبھی ساتھ کیا ایسے ایسی طرح چھوٹے چھوٹی بڑے بڑی ایک دور بہت اپنے اپنی اپنا نئے نئی بار باری ادھر جگہ کون کہیں کیسے کیسی دیکھ
صبح جیسے سندر کرتے کوئی تھوڑا تھوڑے گول تیر کئی دو چار گھر تیرتے ہلکے ہلکی لمبی لمبے بیٹھے آتے کچھ آرام پی کم کتنا جلدی پیارے خوبصورت تازہ دیکھتے بناتے ہر الٹا کس کسی سن
چلتے روز گاؤں شہر گلی قسم رات پل پھر جاتے کہاں رنگ ٹھنڈا ٹھنڈی گرم ہرے سبھی باہر اوپر'''.split())
# Words of written Urdu that people seldom use when they just talk. Ones that belong to a single subject are left out.
WRITTEN = set('''صرف بلکہ اگرچہ تاہم لہذا لہٰذا نیز مزید فراہم فراہمی مختلف اہم اہمیت لازمی مناسب پہلو پہلوؤں ذریعے ذریعہ تاکہ علاوہ ضروریات اقدامات مقصد مواقع موثر مؤثر دوران شامل مثلا مثلاً
حاصل کردار معیار معیاری توجہ مرکوز بہترین منفرد نمایاں متعدد مخصوص متعلق باعث جبکہ یقینی دستیاب درج ذیل پیچیدہ انتہائی مجموعی بنیادی اضافہ فروغ مسائل عناصر عمل ممکن خصوصا خصوصاً تجربات تجربہ دلچسپ مشتمل
اثرات جدید روایتی ثقافت ثقافتی معاشرے رہنمائی صلاحیت صلاحیتوں کارکردگی مددگار ثابت'''.split())
SHORTEST, SLOW = 15, 3.2                               # seconds, and words a second: faster than nine in ten is rarely reading
ODDS = 0.002                                           # how rarely someone with ordinary habits would slip this little and sound this written
MOST = 200                                             # words that count, or length alone would decide

Clip = collections.namedtuple('Clip', 'id pack topic who seconds people lines')


def packs(folder):
    """The recordings in a folder of pack zips, or of unpacked packs."""
    for path in sorted(glob.glob(f'{folder}/*.zip')) or sorted(glob.glob(f'{folder}/*/clips.txt')):
        if path.endswith('.zip'):
            name, text = os.path.basename(path)[:-4], zipfile.ZipFile(path).read('clips.txt').decode()
        else:
            name, text = os.path.basename(os.path.dirname(path)), open(path, encoding='utf8').read()
        yield from clips(name, text)


def clips(pack, text):
    out = []
    for l in text.splitlines():
        cell = [c.strip() for c in l[1:].split('|')]
        if l.startswith('#'):
            out.append(Clip(cell[0], pack, cell[2], cell[4], float(cell[5]), max(1, len(cell) - 6), []))
        elif l.startswith('='):
            out[-1].lines.append((float(cell[0]), float(cell[1]), cell[2].split()))
    return out


def restarts(words):
    """Words or pairs of words said twice running, less those that are said twice on purpose."""
    n = sum(a == b and a not in MEANT for a, b in zip(words, words[1:]))
    return n + sum(words[i:i + 2] == words[i + 2:i + 4] and words[i] != words[i + 1] for i in range(len(words) - 3))


def fillers(words):
    return sum(w in FILLERS for w in words) + sum(a == 'ٹھیک' and b == 'ہے' for a, b in zip(words, words[1:]))


def measure(c):
    words = [w for _, _, ws in c.lines for w in ws]
    talk = sum(e - s for s, e, _ in c.lines)
    paces = [len(ws) / (e - s) for s, e, ws in c.lines if e - s > 1.5]
    return dict(words=len(words), written=sum(w in WRITTEN for w in words), pace=len(words) / max(talk, .1), fillers=fillers(words), restarts=restarts(words),
                sway=statistics.pstdev(paces) / statistics.mean(paces) if len(paces) > 2 else None)


def at_most(k, mean):
    """The chance of no more than [k], where [mean] is usual."""
    return sum(math.exp(-mean) * mean ** i / math.factorial(i) for i in range(k + 1))


def slips(m): return m['fillers'] + m['restarts']


def judge(all):
    """(chance, clip, measures) for each recording that can be judged, the likeliest to be read first."""
    fit = [(c, measure(c)) for c in all if c.people == 1 and c.seconds >= SHORTEST and 'hindi' not in c.pack]
    total = max(1, sum(m['words'] for _, m in fit))
    few, bookish = (sum(f(m) for _, m in fit) / total for f in (slips, lambda m: m['written']))
    rows = []
    for c, m in fit:
        n = min(m['words'], MOST); part = n / max(m['words'], 1)
        rows.append((at_most(round(slips(m) * part), few * n) * (1 - at_most(round(m['written'] * part) - 1, bookish * n)), c, m))
    return sorted(rows, key=lambda r: (r[0], r[1].id))


def doubtful(row):
    return row[0] <= ODDS and row[2]['pace'] <= SLOW


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument('folder')
    p.add_argument('--evidence')
    p.add_argument('--out')
    o = p.parse_args()
    all = list(packs(o.folder))
    rows = judge(all)
    bad = [r for r in rows if doubtful(r)]
    if o.evidence:
        with open(o.evidence, 'w', encoding='utf8') as f:
            print('flagged', 'id', 'pack', 'topic', 'who', 'seconds', 'words', 'words a second', 'fillers', 'restarts', 'written words', 'pace varies by', 'chance', 'opening', sep='\t', file=f)
            for r in rows:
                chance, c, m = r
                print('yes' if doubtful(r) else '', c.id, c.pack, c.topic, c.who, f'{c.seconds:.0f}', m['words'], f'{m["pace"]:.2f}', m['fillers'], m['restarts'], m['written'],
                      '' if m['sway'] is None else f'{m["sway"]:.0%}', f'{chance:.4f}', ' '.join(w for l in c.lines for w in l[2])[:120], sep='\t', file=f)
    if o.out:
        with open(o.out, 'w', encoding='utf8') as f:
            f.writelines(c.id + '\n' for c in sorted(r[1] for r in bad))
    print(f'{len(bad)} of {len(rows)} recordings judged may have been read aloud. {len(all) - len(rows)} were not judged: calls, short ones and the Hindi archives.')
    print('Nobody has listened to check this list.')


if __name__ == '__main__':
    main()
