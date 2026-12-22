#!/usr/bin/env python3
"""Joins the reports that learners shared from the app: python3 reports.py report1.txt report2.txt

Prints the recordings reported as faulty, which can go in a file for harvest.py --skip, and how hard the others were.
Ratings only rank recordings that at least --least people have rated; with fewer, they say more about the people."""
import argparse
import collections
import re

LINE = re.compile(r'([\w-]+) (easy|right|hard|-) (\d+)/(\d+) (sound|words|unsuitable|-)')


def read(texts):
    """Recording id to a list of (felt, right, asked, fault). Raises ValueError on anything that isn't a report."""
    all = collections.defaultdict(list)
    for t in texts:
        first, *lines = t.strip().splitlines()
        if first.strip() != 'guftagu-recordings 1':
            raise ValueError('not a Guftagu report: ' + first[:40])
        for l in filter(str.strip, lines):
            m = LINE.fullmatch(l.strip())
            if not m:
                raise ValueError('unreadable line: ' + l[:60])
            all[m[1]].append((m[2], int(m[3]), int(m[4]), m[5]))
    return all


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('files', nargs='+')
    p.add_argument('--least', type=int, default=10)
    o = p.parse_args()
    all = read(open(f, encoding='utf8').read() for f in o.files)
    print('# Reported as faulty')
    for id, rows in sorted(all.items()):
        faults = collections.Counter(r[3] for r in rows if r[3] != '-')
        if faults:
            print(id, ', '.join(f'{k} x{n}' for k, n in faults.most_common()))
    print(f'# Hardest first, rated by at least {o.least}')
    ranked = []
    for id, rows in all.items():
        felt = [r[0] for r in rows if r[0] != '-']
        if len(felt) >= o.least:
            asked = sum(r[2] for r in rows)
            ranked.append(((felt.count('hard') - felt.count('easy')) / len(felt), id, len(felt), 100 * sum(r[1] for r in rows) // max(asked, 1)))
    for score, id, n, right in sorted(ranked, reverse=True):
        print(f'{id} {score:+.2f} from {n} people, {right}% right first time')


if __name__ == '__main__':
    main()
