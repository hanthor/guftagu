"""Makes a reading sheet for a native speaker: one HTML page that works offline.

  review_sheet.py out.html                 the app's texts; see docs/native-review.md
  review_sheet.py --dictionary out.html    the dictionary's meanings; see docs/dictionary-review.md
"""
import hashlib, html, os, random, re, sys
from collections import Counter, namedtuple
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import dictionary

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
URDU, DIALOGUES, STORIES, TALES = (f'app/src/main/assets/languages/ur/{n}.txt' for n in ('urdu', 'dialogues', 'stories', 'tales'))
BRIDGE, READS = 'app/src/main/assets/languages/ur/bridge.txt', 'core/src/texts/reads.txt'
REAL = 'app/src/main/assets/languages/ur/real.txt'
TITLES = 'library/titles.txt'
# The texts of the activities of phases 1 to 6. reads.txt has a section of its own above. plots.txt and comeback.txt hold
# English notes and wiring only, so they are left out; test_review_sheet.py fails if a file is added here or there unsorted.
ACTIVITIES_DIR = 'core/src/texts'
ACTIVITIES = tuple(f'{ACTIVITIES_DIR}/{n}.txt' for n in (
    'acting', 'alone', 'behind', 'films', 'frames', 'groups', 'known_plots', 'lifelists', 'market', 'meeting', 'newer',
    'news', 'noticing', 'questions', 'sessions', 'shared', 'sittings', 'steps', 'stretch', 'turns', 'unseen', 'ways',
    'weeks', 'when', 'writing'))
NOT_READ = tuple(f'{ACTIVITIES_DIR}/{n}.txt' for n in ('reads', 'plots', 'comeback'))
# The rest of the authored texts in languages/ur, each read as its Kotlin reader reads it. urdu.txt, dialogues.txt, stories.txt,
# tales.txt, bridge.txt and real.txt have readers and sections of their own above. The marks that are kept or left out are in SKIP and ONLY.
UR_DIR = 'app/src/main/assets/languages/ur'
UR_TEXTS = tuple(f'{UR_DIR}/{n}.txt' for n in (
    'books', 'phrases', 'teacher', 'teacher_hi', 'teacher_both', 'topics', 'week', 'make', 'strips', 'structured_input',
    'role_plays', 'interviews', 'life_prompts', 'silent_videos', 'shows', 'numbers', 'commands', 'places', 'maps', 'pointing',
    'rounds', 'phonemes', 'halves', 'voices', 'topics_clips'))
UR_LETTERS = tuple(f'{UR_DIR}/{n}.txt' for n in ('devanagari', 'script'))
HINDI = f'{UR_DIR}/hindi.txt'
# Left out on purpose: word lists made from the corpus or the dictionary (common, readings), and files of ids, times, numbers,
# drawings and settings, none of which has text written for a learner, and the clip lists that ship empty until a reviewer has
# watched and signed off the clips (listener_cues.txt, video-questions.txt). test_review_sheet.py checks that every file is here or read.
NOT_READ_UR = tuple(f'{UR_DIR}/{n}.txt' for n in (
    'art', 'book-times', 'common', 'course', 'doubts', 'drawings', 'language', 'metadata', 'pace', 'readings', 'scenes', 'times',
    'listener_cues', 'video-questions', 'watch'))
# Marks of lines that are left out: a tale's credit, the raw questions that rounds.txt is keyed by, and the corpus clips of
# voices.txt ("="). real.txt has its own reader, real(), and section above.
SKIP = {'books.txt': '@', 'rounds.txt': '@'}
ONLY = {'shows.txt': '?', 'topics_clips.txt': '?', 'voices.txt': '?*'}
ARABIC, DEVANAGARI = re.compile('[\u0600-\u06ff\ufb50-\ufdff\ufe70-\ufeff]'), re.compile('[\u0900-\u097f]')
OWN, WORDS = 'tools/library/dictionary.txt', 'app/src/main/assets/languages/ur/dictionary/words.tsv'
SAMPLE = 200
COMMON = 1000       # words.tsv is in order of how much each word is heard
Row = namedtuple('Row', 'file line id ur hi en')

def lines(name):
    """(line number, line) for each line that isn't blank."""
    with open(os.path.join(ROOT, name), encoding='utf8') as f:
        return [(n, l) for n, l in enumerate(f.read().split('\n'), 1) if l.strip()]

def cells(text):
    return [x.strip() for x in text.split('|')]

def on_screen():
    # As Words.kt reads it: key | Urdu | Devanagari. A key is the English text, or a phrase's id.
    for n, l in lines(URDU):
        if not l.startswith('#'):
            key, ur, hi = cells(l)
            yield Row(URDU, n, key, ur, hi, '')

def blocks(name):
    # As Content.kt reads them: "# id | English title | Urdu title | English subtitle", then lines marked by their first character.
    block = None
    for n, l in lines(name):
        mark, p = l[0], cells(l[1:])
        if mark == '#':
            block, goal = p[0], ''
            yield Row(name, n, block, p[2], '', f'Title: {p[1]}. {p[3]}')
        elif mark == '@':
            continue    # who wrote a tale: English only
        elif mark == '?' and name == DIALOGUES:
            goal = p[0]     # what the learner is asked to do: English only, so it is shown beside the replies
        else:
            en = p[3]
            if mark == '?': en += ' Answers: ' + ' / '.join(p[4:])
            elif len(p) > 4: en += f' (Note: {p[4]})'
            if mark in '+~-': en = f'Reply to "{goal}" marked {mark}: {en}'
            yield Row(name, n, block, p[0], p[1], en)

def bridge():
    # As Content.kt reads it: "# id | English title | Urdu title | English subtitle", then "=" story lines, "?" questions and "*" words.
    block = ''
    for n, l in lines(BRIDGE):
        mark, p = l[0], cells(l[1:])
        if mark == '#':
            block = p[0]
            yield Row(BRIDGE, n, block, p[2], '', f'Title: {p[1]}. {p[3]}')
        else:
            en = p[3]
            if mark == '?': en += ' Answers: ' + ' / '.join(p[4:])
            elif mark == '*': en = 'Word: ' + en
            yield Row(BRIDGE, n, block, p[0], p[1], en)

def real():
    # As Real.kt reads it: "# talk|act|form|say <id>", then lines marked by their first character. ">" (a title or a moment),
    # "*" (what to notice or what it means), "?" (a task) and a saying's "=" are Urdu | Devanagari | roman | English. A recorded
    # "=" is clip | from | to | pack | Urdu | Devanagari | roman | English [| who], with the form in [ ] in the Urdu, and a "<"
    # after it is from | to | Urdu | Devanagari | roman | English. The clip, the times, the pack and the roman are not read here.
    kind = block = ''
    for n, l in lines(REAL):
        mark, p = l[0], cells(l[1:])
        if mark == '#':
            kind = p[0]
            block = f'{kind} {p[1]}'
        elif mark == '=' and kind != 'say':
            en = p[7] + (f' ({p[8]})' if len(p) > 8 else '')
            yield Row(REAL, n, block, p[4].replace('[', '').replace(']', ''), p[5], en)
        elif mark == '<':
            yield Row(REAL, n, block, p[2], p[3], 'Said just before: ' + p[5])
        else:
            label = {'>': 'Moment' if kind == 'say' else 'Title', '*': 'What it means' if kind == 'say' else 'To notice', '?': 'Task'}.get(mark)
            yield Row(REAL, n, block, p[0], p[1], f'{label}: {p[3]}' if label else p[3])

def reads():
    # As Reads.kt reads it: "# piece <id>", an "about" line of settings (not text), then "title" and "from" lines and
    # paragraphs, each Urdu | Devanagari | roman | English. The roman is not read here.
    piece = ''
    for n, l in lines(READS):
        if l.startswith('//'): continue
        if l.startswith('# piece '):
            piece = l[8:].strip()
        elif not l.startswith('about |'):
            p = cells(l)
            label = p.pop(0) if p[0] in ('title', 'from') else ''
            en = f'{label.capitalize()}: {p[3]}' if label else p[3]
            yield Row(READS, n, piece, p[0], p[1], en)

def texts(c, title=False):
    """(Urdu, Devanagari, English) for each Urdu cell of a line's cells that a Devanagari cell follows, the English being
    the fourth cell of them when it is not another text or a link. In a title an Urdu cell may stand alone, and the
    English is the cell before it, or the one after the roman when that is a picture's name."""
    def heading(i):
        before = c[i - 1] if i and not ARABIC.search(c[i - 1]) else ''
        after = c[i + 3] if i + 3 < len(c) and not ARABIC.search(c[i + 3]) else ''
        return before if ' ' in before or not after else after

    i = 0
    while i < len(c):
        if not ARABIC.search(c[i]):
            i += 1
        elif i + 1 < len(c) and DEVANAGARI.search(c[i + 1]):
            if title:
                yield c[i], c[i + 1], heading(i)
                i += 2
                continue
            en = c[i + 3] if i + 3 < len(c) and not ARABIC.search(c[i + 3]) and not c[i + 3].startswith('http') else ''
            yield c[i], c[i + 1], en
            i += 4 if en else 3
        elif title:
            yield c[i], '', heading(i)
            i += 1
        else:
            i += 1

def activities():
    # As the readers of core/src/texts/*.txt read them: "# part" lines, then lines of some fields that are not text (an id, a
    # picture, a number, a link) and then one or more Urdu | Devanagari | roman | English, the English sometimes left off.
    # A line with no Urdu (a picture, a clip, a session's numbers) is wiring and is left out, and so is a "//" comment.
    for name in ACTIVITIES:
        part = ''
        for n, l in lines(name):
            if l.startswith('//'): continue
            if l.startswith('#'):
                part = l[1:].strip()
                continue
            c = cells(l)
            key = c[0] if c and not ARABIC.search(c[0]) else ''
            for found, (ur, hi, en) in enumerate(texts(c), 1):
                yield Row(name, n, ' / '.join(x for x in (part, key) if x) + (f' #{found}' if found > 1 else ''), ur, hi, en)

MARK = re.compile(r'^([#@=~+*?!<>^.-]|\d) ')

def authored(name):
    # As the readers of languages/ur/*.txt read them: lines are marked by their first character (#, @, =, ~, +, *, ?, !, >, . and
    # the like, some with none), with the text as Urdu | Devanagari | roman | English, one or more to a line, among fields that
    # are not text (an id, a time, a picture, a number). "//" lines and lines with no Urdu are not read.
    part, base = '', os.path.basename(name)
    for n, l in lines(name):
        if l.startswith('//'): continue
        c = cells(l)
        m = MARK.match(c[0])
        mark = m[1] if m else ''
        if m: c[0] = c[0][2:]
        if mark == '#':
            part = c[0]
        if mark and mark in SKIP.get(base, ''): continue
        if base in ONLY and mark not in ONLY[base] + '#': continue
        key = c[0] if c[0] and not ARABIC.search(c[0]) and mark != '#' else ''
        if mark == '#' and base == 'phonemes.txt':
            # "# id | title | Urdu | Devanagari | sounds | Urdu | Devanagari | sounds | range | note": the two sides of a contrast.
            for side, i in enumerate((2, 5), 1):
                yield Row(name, n, part + (' #2' if side > 1 else ''), c[i], c[i + 1], f'{c[1]}: {c[i + 2]}')
            continue
        extra = ' Answers: ' + ' / '.join(x for x in c[4:] if x) if mark == '?' and base == 'voices.txt' else ''
        for found, (ur, hi, en) in enumerate(texts(c, mark == '#'), 1):
            id = part if mark == '#' else ' / '.join(x for x in (part, key) if x)
            yield Row(name, n, id + (f' #{found}' if found > 1 else ''), ur, hi, en + extra)

def letters(name):
    # As Script.kt reads it: "# heading | explanation", then lines of letters "ک=k~ک" (a letter, its sound, the same in the other
    # script, either way round) and of words "काम,کام,kaam" (in the order the file gives, Devanagari, Urdu and roman or the reverse).
    part = ''
    for n, l in lines(name):
        if l.startswith('#'):
            part = cells(l[1:])[0]
            continue
        for cell in cells(l):
            if '~' in cell:
                (a, _, sound), (b, _, more) = (x.partition('=') for x in cell.split('~', 1))
                ur, hi = (a, b) if ARABIC.search(a) else (b, a)
                yield Row(name, n, part, ur, hi, '; '.join(x for x in (sound, more) if x))
            else:
                w = [x.strip() for x in cell.split(',')]
                if len(w) == 3:
                    ur, hi = next(x for x in w if ARABIC.search(x)), next(x for x in w if DEVANAGARI.search(x))
                    yield Row(name, n, part, ur, hi, next(x for x in w if x not in (ur, hi)))

def hindi():
    # As Words.kt reads it: English key | natural Hindi in Devanagari, for the No-English mode. There is no Urdu.
    for n, l in lines(HINDI):
        if not l.startswith('#'):
            key, hi = cells(l)
            yield Row(HINDI, n, key, '', hi, '')

def titles():
    # As Labels.kt reads it: id | tags | English | Urdu | Devanagari. The sample is spread evenly over the file.
    good = [(n, p) for n, l in lines(TITLES) if not l.startswith('#') for p in [cells(l)] if len(p) == 5 and all(p)]
    count = min(SAMPLE, len(good))
    for n, p in (good[i * len(good) // count] for i in range(count)):
        yield Row(TITLES, n, p[0], p[3], p[4], p[2])

SECTIONS = (('Texts on screen', (URDU,)), ('Conversations and stories', (DIALOGUES, STORIES, TALES)),
            ('Bridge stories', (BRIDGE,)), ('Real lines and sayings', (REAL,)), ('Readings for adults', (READS,)),
            *((f'Lessons and phrases: {os.path.basename(name)}', (name,)) for name in (*UR_TEXTS, *UR_LETTERS, HINDI)),
            *((f'Activity texts: {os.path.basename(name)}', (name,)) for name in ACTIVITIES),
            ('A sample of titles of recordings', (TITLES,)))

def rows():
    return [*on_screen(), *(r for name in (DIALOGUES, STORIES, TALES) for r in blocks(name)),
            *bridge(), *real(), *reads(), *(r for name in UR_TEXTS for r in authored(name)), *(r for name in UR_LETTERS for r in letters(name)),
            *hindi(), *activities(), *titles()]

def own_entries():
    # The loan and gap lines of dictionary.txt that nobody has marked "checked", read as dictionary.py reads them.
    for n, l in lines(OWN):
        if l[0] == '#': continue
        kind, *c = cells(l)
        if kind == 'loan' and c[-1] != 'checked':
            yield Row(OWN, n, kind, c[0], c[1], c[2])
        elif kind == 'gap' and c[-1] != 'checked':
            yield Row(OWN, n, kind, c[0], c[1], f'{c[3]} (part of speech: {c[2]})')

def readable(parts):
    """A headword's parts as words.tsv has them, [part of speech, [label]meaning, …], in plain text."""
    return ' / '.join(f'{kind}: ' + '; '.join(re.sub(r'^\[([^\]]*)\]', r'(\1) ', s) for s in senses) for kind, *senses in parts)

def common_words():
    # The same sample of the commonest words each run, commonest first. Entries of our own (*) are in the first section.
    numbers = [n for n, l in lines(WORDS) if not l.startswith('#')]
    book = dictionary.Book(os.path.join(ROOT, WORDS))
    good = [(n, row) for n, row in list(zip(numbers, book.rows))[:COMMON] if not any(p[0].startswith('*') for p in row[3])]
    for n, (ur, hi, _, parts) in sorted(random.Random(104).sample(good, min(SAMPLE, len(good)))):
        yield Row(WORDS, n, hi or ur, ur, hi, readable(parts))

def dictionary_rows():
    return [*own_entries(), *common_words()]

PAGE = """<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Guftagu: %TITLE%</title>
<style>
body { font: 16px/1.5 system-ui, sans-serif; margin: 0 auto; max-width: 50rem; padding: 0 1rem 4rem }
header { position: sticky; top: 0; background: #fff; padding: .5rem 0; border-bottom: 1px solid #999 }
select { font: inherit; max-width: 100% }
table, tbody, tr, td { display: block }
tr { border-bottom: 1px solid #ccc; padding: .75rem 0; content-visibility: auto; contain-intrinsic-size: auto 18rem }
[lang=ur] { font: 1.4rem/2.4 "Noto Nastaliq Urdu", "Jameel Noori Nastaleeq", serif; text-align: right }
[lang=hi] { font-size: 1.15rem }
small { color: #555 }
textarea { box-sizing: border-box; width: 100%; font: inherit }
</style></head><body>
<header><button id="save">Download my marks</button> <span id="count"></span> <strong id="warn"></strong>
%FILTER%</header>
<h1>%TITLE%</h1>
<p>%ASK%
Your marks are kept in this browser. Press <b>Download my marks</b> and send the file back.</p>
%BODY%
<script>
const STORE = '%STORE%', rows = [...document.querySelectorAll('tr[data-key]')];
const warn = () => document.getElementById('warn').textContent = 'This browser is not keeping your marks. Download them before you close the page.';
let marks = {};
try { marks = JSON.parse(localStorage.getItem(STORE)) || {}; localStorage.setItem(STORE, JSON.stringify(marks)); } catch (e) { warn(); }
const field = (tr, name) => tr.querySelector('[name=' + name + ']');
const count = () => document.getElementById('count').textContent = Object.keys(marks).length + ' of ' + rows.length + ' rows marked';
for (const tr of rows) {
  const m = marks[tr.dataset.key];
  if (m) { field(tr, 'ok').checked = m.ok; field(tr, 'fix').value = m.fix; field(tr, 'note').value = m.note; }
}
document.addEventListener('input', e => {
  const tr = e.target.closest('tr[data-key]');
  if (!tr) return;
  const m = { ok: field(tr, 'ok').checked, fix: field(tr, 'fix').value, note: field(tr, 'note').value };
  if (m.ok || m.fix || m.note) marks[tr.dataset.key] = m; else delete marks[tr.dataset.key];
  try { localStorage.setItem(STORE, JSON.stringify(marks)); } catch (e) { warn(); }
  count();
});
document.getElementById('save').onclick = () => {
  const quote = s => '"' + String(s).replace(/"/g, '""') + '"';
  const out = [['file', 'line', 'id', 'ok', 'urdu', 'devanagari', %HEADING%'correction', 'note']];
  for (const tr of rows) {
    const m = marks[tr.dataset.key], text = c => tr.querySelector('.' + c)?.textContent || '';
    if (m) out.push([tr.dataset.file, tr.dataset.line, tr.dataset.id, m.ok ? 'OK' : '', text('ur'), text('hi'), %CELL%m.fix, m.note]);
  }
  const a = document.createElement('a');
  a.href = URL.createObjectURL(new Blob(['\\ufeff' + out.map(r => r.map(quote).join(',')).join('\\r\\n')], { type: 'text/csv' }));
  a.download = '%CSV%';
  a.click();
};
document.getElementById('section').onchange = e => {
  for (const s of document.querySelectorAll('section[data-section]')) s.hidden = e.target.value !== '' && s.dataset.section !== e.target.value;
};
count();
</script></body></html>
"""

Sheet = namedtuple('Sheet', 'title ask store csv sections meaning')
TEXTS = Sheet('Urdu and Hindi reading sheet',
    'Tick <b>OK</b> if a row reads well. If not, type how it should read, and a note if that helps.',
    'guftagu-review', 'guftagu-corrections.csv', SECTIONS, False)
MEANINGS = Sheet('dictionary reading sheet',
    'For each row, ask: is the meaning right for the word as people say it? A spelling that reads well is not enough. '
    'Tick <b>OK</b> if the meaning and both spellings are right. If not, type what it should say, and a note if that helps.',
    'guftagu-dictionary-review', 'guftagu-dictionary-corrections.csv',
    (('Meanings written for the app', (OWN,)), ('A sample of the commonest words', (WORDS,))), True)

def dictionary_page(all_rows):
    return page(all_rows, MEANINGS)

def page(all_rows, sheet=TEXTS):
    e = html.escape
    seen = Counter()

    def tr(r):
        # A mark is kept under the text it was made on, not the line number, so a newer sheet can't move it to another row.
        # Where the meaning is what is marked, a changed meaning is a new row too.
        text = f'{r.ur}|{r.hi}|{r.en}' if sheet.meaning else f'{r.ur}|{r.hi}'
        key = f'{r.file}|{r.id}|{hashlib.sha256(text.encode()).hexdigest()[:12]}'
        seen[key] += 1
        ur = f'<td class="ur" lang="ur" dir="rtl">{e(r.ur)}</td>' if r.ur else ''
        hi = f'<td class="hi" lang="hi">{e(r.hi)}</td>' if r.hi else ''
        en = ' class="en"' if sheet.meaning else ''
        return (f'<tr data-key="{e(key)}|{seen[key]}" data-file="{e(r.file)}" data-line="{r.line}" data-id="{e(r.id)}">'
                f'<td><small>{e(r.file)}, line {r.line}: {e(r.id)}</small></td>{ur}{hi}<td{en}>{e(r.en)}</td>'
                '<td><label><input type="checkbox" name="ok"> OK</label>'
                '<textarea name="fix" dir="auto" rows="1" placeholder="Correction"></textarea>'
                '<textarea name="note" dir="auto" rows="1" placeholder="Note"></textarea></td></tr>')

    groups = [(heading, [r for r in all_rows if r.file in files]) for heading, files in sheet.sections]
    # Rows from anywhere else would be left out of every section.
    rest = [r for r in all_rows if not any(r.file in files for _, files in sheet.sections)]
    if rest: groups.append(('Other', rest))
    body = [f'<section data-section="{i}"><h2>{e(h)}</h2>\n<table>\n' + '\n'.join(map(tr, rs)) + '\n</table></section>'
            for i, (h, rs) in enumerate(groups)]
    filt = ('<label>Show <select id="section"><option value="">All sections (%d)</option>' % len(all_rows)
            + ''.join(f'<option value="{i}">{e(h)} ({len(rs)})</option>' for i, (h, rs) in enumerate(groups))
            + '</select></label>')
    out = PAGE
    for mark, value in (('%TITLE%', sheet.title), ('%ASK%', sheet.ask), ('%STORE%', sheet.store), ('%CSV%', sheet.csv),
                        ('%HEADING%', "'meaning', " if sheet.meaning else ''), ('%CELL%', "text('en'), " if sheet.meaning else ''),
                        ('%FILTER%', filt), ('%BODY%', '\n'.join(body))):
        out = out.replace(mark, value)
    return out

def main(args):
    meanings = args[:1] == ['--dictionary']
    if len(args) != 1 + meanings: sys.exit(__doc__)
    with open(args[-1], 'w', encoding='utf8') as f:
        f.write(dictionary_page(dictionary_rows()) if meanings else page(rows()))

if __name__ == '__main__':
    main(sys.argv[1:])
