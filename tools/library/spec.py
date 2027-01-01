#!/usr/bin/env python3
"""Reads the specification in docs/spec, checks what it claims against this repository, and says what to build next.

  python3 tools/library/spec.py            how far each phase has come
  python3 tools/library/spec.py --next     the next pieces that can be started, most useful first
  python3 tools/library/spec.py --show P1-02
  python3 tools/library/spec.py --write    rewrite docs/spec/status.md, which the daily release does on main; pull requests leave it alone
  python3 tools/library/spec.py --check    exit 1 if a claim doesn't hold (CI runs this through pytest)

docs/spec/README.md says how an entry is written.
"""
import argparse
import dataclasses
import os
import re
import sys

import ramp_audit

ROOT = ramp_audit.ROOT
FOLDER = 'docs/spec'
FILES = [('everywhere.md', 'Every phase'), ('phase-1.md', 'Phase 1'), ('phase-2.md', 'Phase 2'), ('phase-3.md', 'Phase 3'),
         ('phase-4.md', 'Phase 4'), ('phase-5.md', 'Phase 5'), ('phase-6.md', 'Phase 6')]
STATUSES = ('built', 'partial', 'missing')
OWNERS = {'code': 'Code', 'content': 'Writing and drawing', 'people': 'Speakers, reviewers and learners'}
ONE = ('Status', 'Owner', 'Needs', 'Have', 'Gap', 'Source')
MANY = ('Must', 'Check', 'Audit')
HEAD = re.compile(r'^### ((?:X|P[1-6])-\d\d) · (.+)$')
FIELD = re.compile(r'^- ([A-Z][a-z]+): (.+)$')


@dataclasses.dataclass
class Entry:
    id: str
    title: str
    file: str
    fields: dict

    @property
    def status(self): return self.fields.get('Status', '')
    @property
    def owner(self): return self.fields.get('Owner', '')
    @property
    def needs(self): return split(self.fields.get('Needs', ''))
    @property
    def have(self): return split(self.fields.get('Have', ''))
    @property
    def gap(self): return self.fields.get('Gap', '')
    @property
    def link(self):
        """The heading's anchor, as GitHub makes it."""
        text = f'{self.id} · {self.title}'.lower()
        return self.file + '#' + re.sub(r'[^\w\- ]', '', text).replace(' ', '-')


def split(text):
    return [p.strip() for p in text.split(',') if p.strip()]


def text_of(path):
    with open(os.path.join(ROOT, path), encoding='utf8') as f:
        return f.read()


def parse(text, file):
    """The entries of one file, and what is wrong with how they're written."""
    entries, faults, now = [], [], None
    for line in text.splitlines():
        if line.startswith('### '):
            m = HEAD.match(line)
            if not m:
                faults.append(f'{file}: "{line}" should read "### P1-02 · Title"')
                now = None
                continue
            now = Entry(m[1], m[2], file, {})
            entries.append(now)
        elif line.startswith('#'):
            now = None
        elif now and line.startswith('- '):
            m = FIELD.match(line)
            if not m or m[1] not in ONE + MANY:
                faults.append(f'{now.id}: not a field: "{line}"')
            elif m[1] in MANY:
                now.fields.setdefault(m[1], []).append(m[2])
            elif m[1] in now.fields:
                faults.append(f'{now.id}: {m[1]} is given twice')
            else:
                now.fields[m[1]] = m[2]
    return entries, faults


def load():
    entries, faults = [], []
    for file, _ in FILES:
        e, f = parse(text_of(f'{FOLDER}/{file}'), file)
        entries += e
        faults += f
    return entries, faults


# What the content holds now, counted from the files the app reads.

def asset(name):
    path = f'app/src/main/assets/languages/ur/{name}'
    return text_of(path) if os.path.exists(os.path.join(ROOT, path)) else ''


def heads(name, starts='# '):
    return [l for l in asset(name).splitlines() if l.startswith(starts)]


def listed(name):
    """How many entries a list in Together.kt has."""
    body = re.search(rf'val {name} = listOf\((.*?)\n\n', text_of('core/src/commonMain/kotlin/app/guftagu/Together.kt'), re.S)[1]
    if name == 'RESCUE':
        return len(re.findall(r'^\s*line\(', body, re.M))
    return len(re.findall(r'(?:^\s*|Line\([^()]*\), )"\w+" to ', body, re.M))


def each(name):
    """The pictures one line stands for: number_21..29 is nine."""
    several = re.fullmatch(r'(.*_)(\d+)\.\.(\d+)', name)
    return [f'{several[1]}{n}' for n in range(int(several[2]), int(several[3]) + 1)] if several else [name]


MEASURES = {
    'art': lambda: len(heads('art.txt')) + len(heads('drawings.txt')),
    'pointing_packs': lambda: len(heads('pointing.txt')),
    'pointing_items': lambda: len({n for l in asset('pointing.txt').splitlines() if l.startswith('= ') for n in each(l.split('|')[0].strip(' ='))}),
    'rescue': lambda: listed('RESCUE'),
    'scenes': lambda: len(re.findall(r'^# busy ', text_of('core/src/texts/sittings.txt'), re.M)),
    'phoneme_packs': lambda: len(heads('phonemes.txt')),
    'si_sets': lambda: len(heads('structured_input.txt')),
    'si_items': lambda: len(heads('structured_input.txt', '= ')),
    'wordless_stories': lambda: len(re.findall(r'^# wordless ', text_of('core/src/texts/sittings.txt'), re.M)),
    'strip_situations': lambda: len(heads('strips.txt')),
    'make_routines': lambda: len(heads('make.txt')),
    'life_prompts': lambda: len(heads('life_prompts.txt')),
    'bridge_stories': lambda: len(heads('bridge.txt')),
    'routine_guides': lambda: sum('| routine |' in h for h in heads('interviews.txt')),
    'known_places': lambda: sum('| place |' in h for h in heads('interviews.txt')),
    'walks_of_life': lambda: sum('| work |' in h and 'grand_workday' not in h for h in heads('interviews.txt')),
    'role_plays': lambda: len(heads('role_plays.txt')),
    'silent_videos': lambda: len(heads('silent_videos.txt')),
    'acts': lambda: len(heads('real.txt', '# act')),
    'forms': lambda: len(heads('real.txt', '# form')),
    'shows': lambda: len(heads('shows.txt')),
    'stretch_subjects': lambda: len(re.findall(r'^# (?:view|work|talk|parts) \w', text_of('core/src/texts/stretch.txt'), re.M)),
    'ways_of_speaking': lambda: len(re.findall(r'^# way \w', text_of('core/src/texts/ways.txt'), re.M)),
    'things_to_read': lambda: len(re.findall(r'^# piece \w', text_of('core/src/texts/reads.txt'), re.M)),
    'recordings_by_setting': lambda: sum(len(l.split()) for l in re.findall(r'^clips \|(.*)$', text_of('core/src/texts/ways.txt'), re.M)),
    'film_guides': lambda: len(re.findall(r'^# film ', text_of('core/src/texts/films.txt'), re.M)),
}
CHECK = re.compile(r'^(\w+) >= (\d+)$')


def reached(check):
    """(what we have, what it takes) for a line such as "scenes >= 16"."""
    m = CHECK.match(check)
    return MEASURES[m[1]](), int(m[2])


def problems(entries, archetypes):
    """Every claim in the specification that this repository doesn't bear out. [archetypes] is each audit activity's status."""
    out, by_id = [], {}
    for e in entries:
        if e.id in by_id:
            out.append(f'{e.id}: used twice')
        by_id[e.id] = e
    for e in entries:
        say = lambda what: out.append(f'{e.id}: {what}')
        if e.status not in STATUSES: say(f'Status should be one of {", ".join(STATUSES)}')
        if e.owner not in OWNERS: say(f'Owner should be one of {", ".join(OWNERS)}')
        if not e.fields.get('Must'): say('has no Must line, so nobody can tell when it is done')
        if 'Source' not in e.fields: say('has no Source')
        if e.status != 'missing' and not e.have: say('needs a Have line that points at what exists')
        if e.status == 'partial' and not e.gap: say('is partial, so it needs a Gap line')
        if e.status == 'built' and e.gap: say('is built, so it can have no Gap line')
        for n in e.needs:
            if n not in by_id: say(f'needs {n}, which does not exist')
            elif e.status == 'built' and by_id[n].status == 'missing': say(f'is built but needs {n}, which is missing')
        for h in e.have:
            path, _, words = h.partition('#')
            if not os.path.exists(os.path.join(ROOT, path)): say(f'{path} does not exist')
            elif words and words not in text_of(path): say(f'"{words}" is not in {path}')
        for c in e.fields.get('Check', []):
            m = CHECK.match(c)
            if not m or m[1] not in MEASURES: say(f'cannot measure "{c}"')
            elif e.status == 'built' and reached(c)[0] < reached(c)[1]: say(f'is built, but {m[1]} is {reached(c)[0]} of {m[2]}')
        for a in e.fields.get('Audit', []):
            if a not in archetypes: say(f'{a} is not an activity in ramp_audit.py')
            elif e.status == 'missing' and archetypes[a] == 'built': say(f'is missing, but the audit calls {a} built')
    # Something that waits for itself can never be started.
    for e in entries:
        seen, todo = set(), list(e.needs)
        while todo:
            n = todo.pop()
            if n == e.id:
                out.append(f'{e.id}: waits for itself')
                break
            if n in by_id and n not in seen:
                seen.add(n)
                todo += by_id[n].needs
    return out


ROAD = 'core/src/commonMain/kotlin/app/guftagu/Road.kt'


def path_problems(entries, road):
    """What learners would miss on the page of a level: [road] is the source of Road.kt, which lists its activities in the order of the specification."""
    steps, aside = re.findall(r'(?:RoadItem|sets)\("(P\d-\d\d)"', road), re.findall(r'"(P\d-\d\d)" to "', road)
    order = [e.id for e in entries if e.id.startswith('P')]
    out = [f'{i}: is in {ROAD}, but not in the specification' for i in dict.fromkeys(steps + aside) if i not in order]
    out += [f'{i}: is in both ALL and ASIDE of {ROAD}' for i in dict.fromkeys(steps) if i in aside]
    out += [f'{e.id}: learners don\'t see it in the activities of its level. Give it a RoadItem in {ROAD}, or name it in ASIDE there if it isn\'t something to open'
            for e in entries if e.id in order and e.status in ('built', 'partial') and e.id not in steps + aside]
    known = [i for i in steps if i in order]
    out += [f'{b}: stands after {a} in {ROAD}, and should come before it, as in the specification' for a, b in zip(known, known[1:]) if order.index(b) < order.index(a)]
    return out


def waiting(entries, entry):
    """Everything unfinished that rests on [entry], however far down."""
    found, todo = set(), [entry.id]
    while todo:
        n = todo.pop()
        for e in entries:
            if n in e.needs and e.id not in found and e.status != 'built':
                found.add(e.id)
                todo.append(e.id)
    return found


def ready(entries, owner=None):
    """What can be started now. A piece can start once everything it needs is at least partly there. First comes what the most other pieces wait for, then the earlier phase."""
    by_id = {e.id: e for e in entries}
    free = [e for e in entries if e.status != 'built' and (owner is None or e.owner == owner) and all(by_id[n].status != 'missing' for n in e.needs)]
    return sorted(free, key=lambda e: (-len(waiting(entries, e)), entries.index(e)))


def tally(entries):
    return [(name, file, *(sum(e.file == file and e.status == s for e in entries) for s in STATUSES)) for file, name in FILES]


def status_page(entries):
    out = ['# Where the specification stands', '',
           '*Written on main with each release, so it can be a day behind. Leave it out of pull requests. `just spec` and `just next` say how things stand now.*', '',
           '| | Built | Partly | Missing |', '| --- | ---: | ---: | ---: |']
    rows = tally(entries)
    out += [f'| [{name}]({file}) | {b} | {p} | {m} |' for name, file, b, p, m in rows]
    out += [f'| **All** | **{sum(r[2] for r in rows)}** | **{sum(r[3] for r in rows)}** | **{sum(r[4] for r in rows)}** |', '',
            '## What can start now', '',
            'Each list is in order: first what the most other pieces wait for, then the earlier phase. The three lists don\'t hold each other up, so they can go on side by side.', '']
    for owner, name in OWNERS.items():
        out += [f'### {name}', '']
        for e in ready(entries, owner)[:8]:
            n = len(waiting(entries, e))
            tail = f' ({n} {"waits" if n == 1 else "wait"} for it)' if n else ''
            out.append(f'1. [{e.id} {e.title}]({e.link}){tail}')
        out.append('')
    counts = [(e, *CHECK.match(c).groups(), reached(c)[0]) for e in entries for c in e.fields.get('Check', [])]
    out += ['## Counted from the content', '', '| Entry | What | Have | Needed |', '| --- | --- | ---: | ---: |']
    out += [f'| [{e.id}]({e.link}) | {what.replace("_", " ")} | {have} | {need} |' for e, what, need, have in counts]
    out += ['', '## Still open', '', '| Entry | Status | Who | What is missing |', '| --- | --- | --- | --- |']
    out += [f'| [{e.id} {e.title}]({e.link}) | {e.status} | {e.owner} | {e.gap or "All of it."} |' for e in entries if e.status != 'built']
    return '\n'.join(out) + '\n'


def archetypes():
    return {a['id']: a['status'] for a in ramp_audit.audit()['archetypes']}


def check():
    entries, faults = load()
    return faults + problems(entries, archetypes()) + path_problems(entries, text_of(ROAD))


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument('--next', action='store_true')
    p.add_argument('--owner', choices=OWNERS, help='with --next, only what this kind of work can do')
    p.add_argument('--show', metavar='ID')
    p.add_argument('--write', action='store_true')
    p.add_argument('--check', action='store_true')
    a = p.parse_args(argv)
    entries, faults = load()
    if a.check:
        faults = check()
        print('\n'.join(faults) or 'The specification holds.')
        return 1 if faults else 0
    if a.write:
        with open(os.path.join(ROOT, FOLDER, 'status.md'), 'w', encoding='utf8') as f:
            f.write(status_page(entries))
    elif a.next:
        for e in ready(entries, a.owner)[:8]:
            print(f'{e.id}  {e.title}  [{e.status}, {e.owner}, {len(waiting(entries, e))} wait for it]\n       {e.gap or "Nothing yet."}')
    elif a.show:
        found = re.search(rf'^### {re.escape(a.show)} .*?(?=^#|\Z)', '\n'.join(text_of(f'{FOLDER}/{f}') for f, _ in FILES), re.S | re.M)
        print(found[0].strip() if found else f'No entry {a.show}')
        return 0 if found else 1
    else:
        for name, _, b, part, m in tally(entries):
            print(f'{name:<12} built {b:>2}   partly {part:>2}   missing {m:>2}')
    return 0


if __name__ == '__main__':
    sys.exit(main())
