#!/usr/bin/env python3
"""Counts the content at each level: what there is of each kind, how much is Hindi or Urdu, and the recordings on each topic.

Reads only files in this repository, so the same files give the same numbers. Pass and fail against the goals is in docs/goals.md.
"""
import collections
import os

import ramp_audit

LEVELS = range(1, 7)
SIDES = ('Urdu', 'Hindi', 'either')

# What the learner meets, by the keys ramp_audit counts under.
KINDS = [
    ('Videos', ('watch',)), ('Picture books', ('books',)), ('Recordings checked by hand', ('voices',)),
    ('Picture strips', ('strips_solo',)), ('Stories and tales', ('stories', 'tales')), ('Silent videos to tell', ('silent_videos',)),
    ('First-word packs', ('pointing',)), ('Routines of commands', ('commands',)), ('Boards to put things on', ('places',)), ('Maps to find the way on', ('maps',)), ('Listen-and-point sets', ('structured_input',)), ('Sound pairs', ('phonemes',)), ('Everyday routines', ('make',)),
    ('Conversations', ('dialogues',)), ('Role-plays for two', ('role_plays',)), ('Phrases', ('phrases',)), ('Speaking topics', ('topics',)),
    ('Real-line sets', ('real',)), ('Prompts and interview guides', ('life_prompts', 'interviews')), ('Shows outside the app', ('shows',)),
]


def rows(*path):
    with open(os.path.join(ramp_audit.ROOT, *path), encoding='utf8') as f:
        return [l.rstrip('\n') for l in f if l.strip()]


def units():
    """The course's topics, in order: id and title."""
    path = ('app/src/main/assets/languages/ur/course.txt',)
    return [[c.strip() for c in l[1:].split('|')][:2] for l in rows(*path) if l.startswith('#')]


def packs():
    """(level, side, unit, recordings, seconds) from the last measure of the downloadable packs."""
    out = []
    for l in rows('library/levels.tsv'):
        if not l.startswith('#'):
            _, _, level, side, unit, items, seconds = l.split('\t')
            out.append((int(level), side, unit, int(items), int(seconds)))
    return out


def videos():
    """(level, side) for each video."""
    out = []
    for l in rows('app/src/main/assets/languages/ur/watch.txt'):
        c = [x.strip() for x in l.split('|')]
        side = {'ur': 'Urdu', 'both': 'either'}.get(c[5] if len(c) > 5 else '', 'Hindi')
        out.append((int(c[0]), side))
    return out


def table(title, heads, body):
    widths = [max(len(str(r[i])) for r in [heads] + body) for i in range(len(heads))]
    line = lambda r: '  '.join(str(v).ljust(w) if i == 0 else str(v).rjust(w) for i, (v, w) in enumerate(zip(r, widths)))
    return '\n'.join([title, line(heads), line(['-' * w for w in widths])] + [line(r) for r in body])


def count():
    """Every table, as (title, column heads, rows)."""
    by_phase = ramp_audit.audit()['by_phase']
    heads = ['', *(f'L{n}' for n in LEVELS), 'all']
    total = lambda values: [*values, sum(values)]

    kinds = [[name, *total([sum(by_phase.get(str(n), {}).get(k, 0) for k in keys) for n in LEVELS])] for name, keys in KINDS]
    down = packs()
    kinds.append(['Recordings to download', *total([sum(r[3] for r in down if r[0] == n) for n in LEVELS])])

    seen = videos()
    sides = [[f'{what}, {s}', *total(values)] for s in SIDES for what, values in (
        ('Videos', [sum(1 for v in seen if v == (n, s)) for n in LEVELS]),
        ('Downloads', [sum(r[3] for r in down if r[0] == n and r[1] == s) for n in LEVELS]),
    )]
    sides.sort(key=lambda r: r[0].split(',')[0], reverse=True)

    topics = [[title, *total([sum(r[3] for r in down if r[0] == n and r[2] == unit) for n in LEVELS])] for unit, title in units()]
    topics.append(['No topic', *total([sum(r[3] for r in down if r[0] == n and r[2] == '-') for n in LEVELS])])

    return [('What there is at each level', heads, kinds), ('Hindi and Urdu', heads, sides), ('Recordings to download, by topic', heads, topics)]


if __name__ == '__main__':
    print('\n\n'.join(table(*t) for t in count()))
