#!/usr/bin/env python3
"""Joins the reports that learners shared from the app: python3 reports.py report1.txt report2.txt

A .json file is a list of GitHub issues instead (see docs/feedback-plan.md). Each person's newest report there replaces their older ones.

Prints the recordings reported as faulty, which can go in a file for harvest.py --skip, and how hard the others were.
Ratings only rank recordings that at least --least people have rated; with fewer, they say more about the people."""
import argparse
import collections
import json
import re

LINE = re.compile(r'([\w-]+) (easy|right|hard|-) (\d+)/(\d+) (read|slow|sound|words|cut|unsuitable|-)(?: (talking|stiff|read))?')


def read(texts):
    """Recording id to a list of (felt, right, asked, fault, sounded). The last is None if they didn't say, as in older reports. Raises ValueError on anything that isn't a report."""
    all = collections.defaultdict(list)
    for t in texts:
        first, *lines = t.strip().splitlines()
        if first.strip() != 'guftagu-recordings 1':
            raise ValueError('not a Guftagu report: ' + first[:40])
        for l in filter(str.strip, lines):
            m = LINE.fullmatch(l.strip())
            if not m:
                raise ValueError('unreadable line: ' + l[:60])
            all[m[1]].append((m[2], int(m[3]), int(m[4]), m[5], m[6]))
    return all


def issues(found):
    """The newest report from each person."""
    newest = {}
    for i in sorted(found, key=lambda i: i['created_at']):
        m = re.search(r'^guftagu-recordings 1$.*?(?=^```|\Z)', (i.get('body') or '').replace('\r', ''), re.S | re.M)
        if m and 'pull_request' not in i:
            newest[i['user']['login']] = m[0]
    return list(newest.values())


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('files', nargs='+')
    p.add_argument('--least', type=int, default=10)
    o = p.parse_args()
    texts = []
    for f in o.files:
        t = open(f, encoding='utf8').read()
        texts += issues(json.loads(t)) if f.endswith('.json') else [t]
    all = read(texts)
    print('# Reported as faulty')
    for id, rows in sorted(all.items()):
        faults = collections.Counter(r[3] for r in rows if r[3] != '-')
        if faults:
            print(id, ', '.join(f'{k} x{n}' for k, n in faults.most_common()))
    print('# How they sounded, most read out first')
    voices = {id: collections.Counter(r[4] for r in rows if r[4]) for id, rows in all.items()}
    for id, n in sorted(voices.items(), key=lambda v: (-(v[1]['read'] + v[1]['stiff'] / 2) / max(v[1].total(), 1), v[0])):
        if n:
            print(id, ', '.join(f'{k} x{c}' for k, c in n.most_common()))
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
