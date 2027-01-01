#!/usr/bin/env python3
"""Writes docs/lines-to-check.md, the sheet for checking by ear the "Keep the talk going" phrases, the "Sorry, please, would you mind" lines, the newer "Ten real lines" sets, and the chai lesson:
python3 tools/library/linestocheck.py"""
import json
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parents[2]
ASSETS, SHEET = ROOT / 'app/src/main/assets/languages/ur', ROOT / 'docs/lines-to-check.md'
CORE_TESTS = 'core/src/commonTest/kotlin/app/guftagu'
SCRIPTS = ('Urdu', 'Devanagari', 'Roman', 'English')
# The "Ten real lines" sets on the sheet.
FORMS = ('hum', 'mereko', 'karke', 'waala', 'lagna', 'milna', 'jo', 'karwaana')

INTRO = """# Lines waiting to be checked by ear

Nobody has listened to these yet. It takes someone who understands spoken Urdu or Hindi.

This sheet is made by `tools/library/linestocheck.py`. Don't edit it by hand. Copy it or print it to fill in the verdicts, and note the wrong lines on [issue #102](https://github.com/hanthor/guftagu/issues/102). That is all the checking takes: whoever changes the lines can follow the last part of this introduction.

## How to hear each line

**Phrases.** Download the recordings first: every pack named below, or "Download everything" on the "Get more recordings" page. Then open Library, Speaking, "Keep the talk going" and the set. The phrases come in the order given here. Press play on each. Where something was said just before, you hear that first, and "Just the phrase" repeats the phrase alone. At the end of a set, tap any phrase to hear it again. To hear the whole recording, search for its title.

**Sorry, please, would you mind.** The same way, under Library, Speaking, "Sorry, please, would you mind". Each line also says who is speaking to whom: we read that from the transcript, so say if it sounds wrong.

**Ten real lines.** With the recordings downloaded, open Library, Speaking, "Ten real lines" and the set. Press "Play them all": the lines come in the order given here.

**Chai lesson.** On a phone with an Urdu or Hindi voice, open Library, Speaking, "Make chai". Listen to the two lines on that page, then go through all three rounds. Press "Show me one way to say it" and the listen button where a line is only spoken on a tap.

**Then hear the other gender.** Where a line has `{one}`, the app says only one of the two: the first if the learner says "karta hoon" about themself, the second if "karti hoon". Open Progress, find "About myself I say", choose the one you didn't have, and go through "Say it as you do it" and "Teach somebody who gets it wrong" again.

## For whoever corrects or removes a line

- **A phrase** is in [`app/src/main/assets/languages/ur/real.txt`](../app/src/main/assets/languages/ur/real.txt). Its line begins with `=`: recording number, start, end, pack, then the four texts. A line beginning with `<` under it is what was said just before: start, end, the four texts. Correct the text or the times there. To remove a phrase, delete its `=` line and the `<` line under it, if it has one. To remove only what was said before, delete the `<` line.
- **A line of "Sorry, please, would you mind"** is there too, with who says it to whom in English at the end. The same words are in `urdu.txt`, translated. `RealTest.kt` wants at least 7 lines in each of these sets.
- **A line of a "Ten real lines" set** is in the same file and written the same way, with the word that shows the form in brackets in the Urdu. `RealTest.kt` wants 9 or 10 lines in each of these sets.
- **A chai line** is in [`app/src/main/assets/languages/ur/make.txt`](../app/src/main/assets/languages/ur/make.txt). Correct the text there. To remove a step, delete its `=`, `~` and `+` lines together; to remove a slip, its `!` and `-` lines.

Then run `python3 tools/library/linestocheck.py` to make this sheet again. The app's tests count and quote some of these lines, so change them in the same go:

- **Removing a phrase.** `core/src/commonTest/kotlin/app/guftagu/RealTest.kt` wants at least {least} phrases in every set. {tight} For such a set, put another phrase in its place or lower the number, though not below 2: the app leaves out a set with fewer.
- **The set `no`.** `app/src/test/java/app/guftagu/RealTest.kt` counts its phrases, steps through them, and expects something said before the first.
- **Removing a step or slip.** `core/src/commonTest/kotlin/app/guftagu/MakeTest.kt` and `app/src/test/java/app/guftagu/MakeTest.kt` expect {steps} steps and {slips} slips.
- **Correcting.** Both `MakeTest.kt` files expect some of the lesson's wording, such as every "Say it" answer ending in "raha hoon" or "rahi hoon". The core `RealTest.kt` wants what was said before to end near where its phrase starts. `core/src/jvmTest/kotlin/app/guftagu/DictionaryTest.kt` wants nearly every Urdu word of the phrases and the lesson to be in the app's dictionary.
- **Against the recordings.** `RealLinesTest` compares the Devanagari text and the times of each phrase, and of what was said before it, with the recording's own transcript. It doesn't check the Urdu, roman or English. It only runs when `GUFTAGU_PACKS` gives the absolute path of a folder of pack zips: download every pack that `real.txt` names, from its `url` in `library/catalog.json`. `RealLinesTest` doesn't open the zips, so first run `gradle :app:testDebugUnitTest --tests "*LearnerTest.twoMonths" --rerun`, which unpacks them into `installed` inside that folder. Then run `gradle :app:testDebugUnitTest --tests "*RealLinesTest" --rerun`. After adding or updating a zip, delete `installed` and unpack again.
"""


def cells(line):
    return [x.strip() for x in line[1:].split('|')]


def lines(name):
    return [l for l in (ASSETS / name).read_text(encoding='utf8').splitlines() if l.strip()]


def talk(kind='talk'):
    """Each "# talk" set, or set of another [kind]: its id, its title in English, and its phrases, each with what was said before it or None."""
    sets, on = [], False
    for l in lines('real.txt'):
        if l.startswith('#'):
            on = cells(l)[0] == kind
            if on:
                sets.append([cells(l)[1], '', []])
        elif on and l[0] == '>':
            sets[-1][1] = cells(l)[3]
        elif on and l[0] == '=':
            sets[-1][2].append([cells(l), None])
        elif on and l[0] == '<':
            sets[-1][2][-1][1] = cells(l)
    return sets


def block(start, end, text):
    return [f'- Time: {float(start):.2f} to {float(end):.2f} seconds'] + [f'- {n}: {t.replace("[", "").replace("]", "")}' for n, t in zip(SCRIPTS, text)] + ['- Verdict:', '']


def phrases():
    packs = {p['id']: p['title'] for p in json.loads((ROOT / 'library/catalog.json').read_text(encoding='utf8'))['packs']}
    titles = {c[0]: c[2] for c in (cells(' ' + l) for l in (ROOT / 'library/titles.txt').read_text(encoding='utf8').splitlines() if l and not l.startswith('#'))}
    out = []
    forms = [s for s in talk('form') if s[0] in FORMS]
    for heading, noun, sets in (('Keep the talk going', 'Phrase', talk()), ('Sorry, please, would you mind', 'Line', talk('act')), ('Ten real lines', 'Line', forms)):
        out += [f'## {heading}', '']
        out += heard(noun, sets, packs, titles)
    return out


def heard(noun, sets, packs, titles):
    out = []
    for id, title, found in sets:
        out += [f'### {title} (set `{id}`)', '']
        for i, ((clip, start, end, pack, *text), before) in enumerate(found, 1):
            where = f'Recording {clip}, "{titles[clip]}", pack `{pack}` ({packs[pack]})'
            out += [f'#### {noun} {i}', '', where, ''] + ([f'- Who: {text[4]}'] if len(text) > 4 else []) + block(start, end, text)
            if before:
                out += [f'#### Said just before {noun.lower()} {i}', '', where, ''] + block(before[0], before[1], before[2:])
    return out


def chai():
    """Every line of each routine in make.txt in the order it is met, with whether the phone's voice speaks it."""
    blocks = []
    for l in lines('make.txt'):
        if l.startswith('#'):
            parts = cells(l)
            blocks.append((parts[0], parts[1] if len(parts) > 1 else '', {k: [] for k in '>*=~+!-.'}))
        else:
            blocks[-1][2][l[0]].append(cells(l))
    tap, auto = 'on a tap', 'by itself'
    head = ['Round', 'Line', "Phone's voice", *SCRIPTS, 'Verdict']
    out = ['## Make chai', '', 'Where a line has `{one/other}`, hear both forms: see "Then hear the other gender" above.', '']
    for idx, (rid, title, of) in enumerate(blocks):
        if idx > 0:
            out += ['', f'### {title or rid}', '']
        rows = [('Front page', 'what is made', tap, of['>'][0]), ('Front page', "what you'll need", tap, of['*'][0])]
        rows += [('1. Do it', f'step {i}', auto, x) for i, x in enumerate(of['='], 1)]
        for i, (cue, doing) in enumerate(zip(of['~'], of['+']), 1):
            rows += [('2. Say it', f'cue {i}', 'no, written only', cue), ('2. Say it', f'answer {i}', tap, doing)]
        for i, (wrong, right) in enumerate(zip(of['!'], of['-']), 1):
            rows += [('3. Teach', f'slip {i}', auto, wrong), ('3. Teach', f'answer {i}', tap, right)]
        rows += [('3. Teach', 'last word', auto, of['.'][0])]
        out += ['| ' + ' | '.join(head) + ' |', '|' + '---|' * len(head)]
        out += [f'| {r} | {n} | {voice} | ' + ' | '.join(text[:4]) + ' | |' for r, n, voice, text in rows]
    return out


def wanted(test, pattern):
    """The numbers that a core test expects, so that the sheet says what the test does."""
    return [int(x) for x in re.search(pattern, (ROOT / CORE_TESTS / test).read_text(encoding='utf8')).groups()]


def sheet():
    least, = wanted('RealTest.kt', r'lines\.size >= (\d+)')
    steps, slips = wanted('MakeTest.kt', r'assertEquals\((\d+), m\.steps\.size\); assertEquals\((\d+), m\.slips\.size\)')
    # The sets that can't lose a phrase without failing RealTest.
    tight = ', '.join(f'`{id}`' for id, _, found in talk() if len(found) <= least)
    intro = INTRO.format(one='{one/other}', least=least, steps=steps, slips=slips,
                         tight=f'Sets with no more than that now: {tight}.' if tight else 'No set is down to that now.')
    return '\n'.join([intro] + phrases() + chai()) + '\n'


if __name__ == '__main__':
    SHEET.write_text(sheet(), encoding='utf8')
