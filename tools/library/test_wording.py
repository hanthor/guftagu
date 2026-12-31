"""The person who sits with the learner is their guide: rehnuma, रहनुमा, رہنما. "Helper" can mean household staff in India.

This finds the old words (helper, nurturer, madadgaar) in what people read: the app's and the website's texts, and the pages about them.
Names in the code, comments, routes and saved data may keep them.
"""
import os
import re
import subprocess

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
ENGLISH = re.compile(r"\b(?:helper|nurturer)s?\b", re.I)
LOCAL = re.compile(r'मददगार|مددگار|\bmadadg\w+', re.I)
# What the local word still means elsewhere: an AI assistant, helpful, and a grammar term.
OTHER = re.compile(r'\bassistants?\b|\bhelpful\b|\bhelping verbs?\b', re.I)
TEXTS = 'app/src/main/assets/languages/ur'
# It turns names that earlier versions saved into today's.
SAVED = 'core/src/commonMain/kotlin/app/guftagu/OldNames.kt'
PAGES = ('README.md', 'web/README.md', 'docs/privacy.md', 'docs/practise-with-someone.md', 'docs/backup-format.md', 'docs/spec/', 'store/')


def literals(code, js=False):
    """Each piece of text in quotes in Kotlin or JavaScript, as (line, text), without comments or the code inside ${}."""
    found, stack, i, n = [], [], 0, len(code)  # The stack holds open strings as [quote, start, parts], and None or '{' for code inside one.
    while i < n:
        top = stack[-1] if stack else None
        if isinstance(top, list):
            quote = top[0]
            if code[i] == '\\' and quote != '"""':
                top[2].append(code[i + 1:i + 2] if code[i + 1:i + 2] in '\'"`' else ' '); i += 2
            elif code.startswith(quote, i):
                found.append((code.count('\n', 0, top[1]) + 1, ''.join(top[2]))); stack.pop(); i += len(quote)
            elif code.startswith('${', i) and (not js or quote == '`'):
                top[2].append('…'); stack.append(None); i += 2
            else:
                top[2].append(code[i]); i += 1
        elif code.startswith('//', i):
            i = code.find('\n', i) if '\n' in code[i:] else n
        elif code.startswith('/*', i):
            i = code.index('*/', i) + 2
        elif js and code[i] == '/' and re.search(r'(?:^|[(,=:\[!&|?{};>]|return)\s*$', code[max(0, i - 20):i]):
            i = re.compile(r'/(?:\\.|\[(?:\\.|[^\]\\\n])*\]|[^/\\\n\[])+/').match(code, i).end()
        elif not js and code[i] == "'":
            i = re.compile(r"'(?:\\u....|\\.|[^\\])'").match(code, i).end()
        elif code.startswith('"""', i) and not js:
            stack.append(['"""', i, []]); i += 3
        elif code[i] == '"' or js and code[i] in "'`":
            stack.append([code[i], i, []]); i += 1
        else:
            if stack and code[i] == '{': stack.append('{')
            elif stack and code[i] == '}': stack.pop()
            i += 1
    assert not stack
    return found


def shown(text):
    """Whether a piece of text in the code is for people to read, and not a name such as "helper" or "pair:nurturer"."""
    return bool(LOCAL.search(text) or any(' ' in text.strip() or m.group().istitle() for m in ENGLISH.finditer(text)))


def tracked(*where):
    return subprocess.run(['git', 'ls-files', '--cached', '--others', '--exclude-standard', *where], cwd=ROOT, capture_output=True, text=True, check=True).stdout.split('\n')[:-1]


def read(path):
    with open(os.path.join(ROOT, path), encoding='utf8') as f:
        return f.read()


def old_words():
    faults = []
    for path in tracked('core/src/*Main/*', 'ui/src/*Main/*', 'app/src/main/java', 'web/src/*.js', ':(glob)web/*.mjs'):
        if path.endswith(('.kt', '.js', '.mjs')) and path != SAVED:
            faults += [f'{path}:{n}: {t}' for n, t in literals(read(path), not path.endswith('.kt')) if shown(t) and not (OTHER.search(t) and not ENGLISH.search(t))]
    for path in tracked(f'{TEXTS}/*.txt', f':!{TEXTS}/common.txt', 'core/src/texts', 'app/src/main/res/*.xml', 'iosApp/*.strings', 'iosApp/*.plist', 'iosApp/*.swift'):
        for n, line in enumerate(read(path).split('\n'), 1):
            if not line.startswith(('//', '#')) and (ENGLISH.search(line) or LOCAL.search(line) and not OTHER.search(line)): faults.append(f'{path}:{n}: {line}')
    for path in tracked(*PAGES):
        if path.endswith(('.md', '.txt')) and not path.endswith('/status.md'):  # Made from the others, by the daily release.
            for n, line in enumerate(read(path).split('\n'), 1):
                words = re.sub(r'`[^`]*`|\]\([^)]*\)|^- Have: .*', '', line)
                if ENGLISH.search(words) or LOCAL.search(words): faults.append(f'{path}:{n}: {line}')
    return faults


def test_people_read_guide_and_not_helper():
    faults = old_words()
    assert not faults, 'Say "guide", रहनुमा or رہنما (docs/practise-with-someone.md):\n' + '\n'.join(faults)


def test_the_search_tells_texts_from_names():
    code = '''val helper = 1 // Your helper
        /* "Your helper" */ open("pair:nurturer"); tr("Your helper reads"); say("${helper.of("With a helper")} now"); val q = '"'; "Nurturer"'''
    assert [t for _, t in literals(code) if shown(t)] == ['Your helper reads', 'With a helper', 'Nurturer']
    page = '''const a = x.replace(/"/g, ''), b = `${helper ? k('For the helper') : ''} helper`; h('div', { 'data-card': 'helper' }) // it's a helper'''
    assert [t for _, t in literals(page, True) if shown(t)] == ['For the helper', '… helper']


if __name__ == '__main__':
    print('\n'.join(old_words()))
