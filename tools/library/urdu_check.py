"""Lists the lines of urdu.txt that are wrong in a way a machine can see, before a native speaker reads them.

  urdu_check.py [file]     default app/src/main/assets/languages/ur/urdu.txt; exits 1 if it lists anything
It says nothing about whether the Urdu or the Hindi is good.
"""
import os, re, sys

TEXTS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../app/src/main/assets/languages/ur/urdu.txt')
CHOICE = re.compile(r'\{[^{}/]+/[^{}/]+\}')     # {what a man says/what a woman says}
ARABIC = re.compile(r'[\u0621-\u064a\u0671-\u06d3]')
DEVANAGARI = re.compile(r'[\u0904-\u0939\u0958-\u0961]')

def problems(line):
    return list(faults(line))

def faults(line):
    fields = [x.strip() for x in line.split('|')]
    if len(fields) != 3 or not all(fields):
        yield 'not three filled fields: key | Urdu | Devanagari'
        return
    key, ur, hi = fields
    # The script lessons quote letters of the other script, so only a field that is mostly the wrong one counts.
    if len(DEVANAGARI.findall(ur)) > len(ARABIC.findall(ur)): yield 'the Urdu is mostly Devanagari'
    if len(ARABIC.findall(hi)) > len(DEVANAGARI.findall(hi)) and key != 'Urdu':     # the language's own name
        yield 'the Devanagari is mostly Urdu script'
    if any(re.search('[{}]', CHOICE.sub('', x)) for x in (ur, hi)): yield 'a {…} that is not {one/other}'
    elif len(CHOICE.findall(ur)) != len(CHOICE.findall(hi)): yield 'not the same number of {…} in both'
    if len({tuple(re.findall(r'%(?:0\d)?[sd]', x)) for x in fields}) > 1: yield 'the %s and %d differ'

def check(lines):
    """(line number, what is wrong, line) for each problem."""
    found, seen = [], {}
    for n, l in enumerate(lines, 1):
        if not l.strip() or l.startswith('#'): continue
        key = l.split('|')[0].strip()
        found += [(n, p, l.rstrip('\n')) for p in problems(l) + ([f'the same key as line {seen[key]}, which it hides'] if key in seen else [])]
        seen[key] = n
    return found

if __name__ == '__main__':
    with open(sys.argv[1] if len(sys.argv) > 1 else TEXTS, encoding='utf8') as f:
        found = check(f)
    for n, p, l in found: print(f'{n}: {p}: {l}')
    sys.exit(1 if found else 0)
