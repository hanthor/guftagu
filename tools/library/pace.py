"""How fast and how clearly each recording is spoken, measured from the word times that wordtimes.py found.

    pace.py <pace.txt> <found.jsonl>...

Each line of pace.txt is a recording's id, its words a second while the person is talking (longer pauses count as half a second), and
how clear it is, from 0 to 100: how surely a speech recogniser heard the words that were written down. Later files win, so new packs are
added by naming the old and the new results; recordings already in pace.txt and in none of the files stay as they are.
"""
import json, os, sys

PAUSE = .5
FEWEST = 8


def measure(lines):
    """(words a second, clearness 0 to 100) from a recording's [start, end, score, ...] for each word, or None if there's too little to go by."""
    lines = [[w for w in line or [] if w] for line in lines]
    words = [w for line in lines for w in line]
    if len(words) < FEWEST: return None
    time = sum(sum(min(b[0] - a[0], a[1] - a[0] + PAUSE) for a, b in zip(l, l[1:])) + l[-1][1] - l[-1][0] for l in lines if l)
    if time <= 0: return None
    return round(min(len(words) / time, 6), 1), round(100 * sum(w[2] for w in words) / len(words))


def main(out, *found):
    have = {}
    if os.path.exists(out):
        for line in open(out, encoding='utf-8'):
            if line.strip(): have[line.split()[0]] = line.split()[1:]
    for name in found:
        for line in open(name, encoding='utf-8'):
            row = json.loads(line); got = measure(row['lines'])
            if got: have[row['id']] = [f'{got[0]:.1f}', str(got[1])]
    with open(out, 'w', encoding='utf-8', newline='\n') as f:
        for i in sorted(have): f.write(' '.join([i, *have[i]]) + '\n')
    print(len(have), 'recordings')


if __name__ == '__main__': main(*sys.argv[1:])
