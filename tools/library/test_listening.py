import json
import re
import shutil
import subprocess
import zipfile

import pytest

import listening as l


def publish(folder, packs, version=1):
    """A folder of pack zips and the catalog that lists them. [packs] maps a pack id to its recording ids."""
    for pack, ids in packs.items():
        with zipfile.ZipFile(folder / f'{pack}-v{version}.zip', 'w') as z:
            z.writestr('clips.txt', ''.join(f'# {i} | 3 | Travel | Lucknow | Man, 18-30 | 75.4\n' for i in ids))
    return {'packs': [{'id': p, 'version': version} for p in packs]}


def fill(text, verdicts):
    """The sheet with a verdict typed into the rows of these ids."""
    for id, v in verdicts.items():
        row = next(r for r in text.splitlines() if f'[{id}]' in r)
        text = text.replace(row, row.removesuffix('|  |') + f'| {v} |')
    return text


BIG = [f'b{i:02}' for i in range(30)]


def test_sample_is_ten_of_each_newer_pack_and_every_suspect(tmp_path):
    catalog = publish(tmp_path, {'x-easy-4': BIG, 'x-calls-5': ['c1', 'c2'], 'x-formal-6': ['f1'], 'x': ['old', 'suspect']})
    text = l.sheet(tmp_path, catalog, {'suspect'}, {'b00': ['b00', '', 'A | is never in a title']})
    rows = l.rows(text)
    assert len([i for i in rows if i in BIG]) == 10
    assert {'c1', 'c2', 'f1', 'suspect'} <= set(rows) and 'old' not in rows
    assert rows['suspect']['flagged'] == 'yes' and rows['c1']['flagged'] == ''
    assert f'| Travel | x-calls-5 | 1:15 | [c1]({l.SITE}/r/c1) |' in text, 'no title, so its topic'
    again = publish(tmp_path, {'x-easy-4': BIG[::-1], 'x-calls-5': ['c2', 'c1'], 'x-formal-6': ['f1'], 'x': ['suspect', 'old']})
    assert set(l.rows(l.sheet(tmp_path, again, {'suspect'}, {}))) == set(rows), 'the same choice every run'


def test_verdicts_are_kept(tmp_path):
    catalog = publish(tmp_path, {'x-6': ['a', 'b'], 'x': ['s']})
    old = fill(l.sheet(tmp_path, catalog, {'s'}, {}), {'a': 'fine', 's': 'sounds read aloud'})
    # Since then the check has changed its mind about "s", and it has left the packs: what was heard stays.
    catalog = publish(tmp_path, {'x-6': ['a', 'b'], 'x': []})
    new = l.rows(l.sheet(tmp_path, catalog, set(), {}, old))
    assert (new['a']['verdict'], new['b']['verdict']) == ('fine', '')
    assert (new['s']['verdict'], new['s']['flagged']) == ('sounds read aloud', 'yes')


def test_a_missing_pack_or_suspect_stops_it(tmp_path):
    catalog = publish(tmp_path, {'x-6': ['a']})
    with pytest.raises(SystemExit, match='gone'):
        l.sheet(tmp_path, catalog, {'gone'}, {})
    with pytest.raises(FileNotFoundError):
        l.sheet(tmp_path, {'packs': [{'id': 'y', 'version': 2}]}, set(), {})


def test_summary(tmp_path):
    text = l.sheet(tmp_path, publish(tmp_path, {'x-6': ['a', 'b', 'c'], 'x': ['s', 't', 'u']}), {'s', 't', 'u'}, {})
    assert l.summary(text) == 'Nothing has been heard yet.'
    out = l.summary(fill(text, {'s': 'Sounds read aloud', 't': 'fine', 'a': 'cut off', 'b': 'fine', 'c': 'fine'}))
    assert 'Flagged: 2 of 3 heard, 1 (50%) sound read aloud.' in out
    assert 'Not flagged: 3 of 3 heard, 0 (0%) sound read aloud.' in out
    assert out.endswith('Bad, to remove:\na cut off\ns sounds read aloud')
    with pytest.raises(SystemExit, match='a: "fnie"'):
        l.summary(fill(text, {'a': 'fnie'}))


def one_row(tmp_path):
    """A sheet of one recording, the catalog it came from, and that recording's row."""
    catalog = publish(tmp_path, {'x-6': ['a']})
    text = l.sheet(tmp_path, catalog, set(), {})
    return catalog, text, next(r for r in text.splitlines() if '[a]' in r)


@pytest.mark.parametrize('edit', [
    lambda r: r.removesuffix('|  |') + '| cut off | at the end |',
    lambda r: r + ' fine',
    lambda r: r + '\nfine',
    lambda r: r.replace('| 1:15 |', '| 1:15 fine |'),
    lambda r: r.replace('| x-6 |', '| x-6 fine |'),
    lambda r: r.replace(') |', ') fine |'),
    lambda r: r.replace('/r/a)', '/r/a fine)'),
    lambda r: r.replace('[a]', '[a fine]'),
    lambda r: r.replace('/r/a', '/r/') + ' fine',
    lambda r: r.removeprefix('|').removesuffix('|  |') + '| fine |',
    lambda r: r.removesuffix('|  |') + '| fine |\n' + r,
])
def test_a_broken_row_stops_it_before_a_verdict_is_lost(tmp_path, edit):
    catalog, text, row = one_row(tmp_path)
    broken = text.replace(row, edit(row))
    with pytest.raises(SystemExit, match='line'):
        l.summary(broken)
    with pytest.raises(SystemExit, match='line'):
        l.sheet(tmp_path, catalog, set(), {}, broken)


@pytest.mark.parametrize('edit', [
    lambda r: r.removesuffix('|  |') + '| cut off',
    lambda r: r.removesuffix('|  |') + '|cut off|  ',
])
def test_a_row_without_its_last_pipe_or_padding_is_read(tmp_path, edit):
    catalog, text, row = one_row(tmp_path)
    edited = text.replace(row, edit(row))
    assert l.summary(edited).endswith('a cut off')
    assert l.rows(l.sheet(tmp_path, catalog, set(), {}, edited))['a']['verdict'] == 'cut off'


def test_a_reformatted_table_is_read_and_a_lost_heading_stops_it(tmp_path):
    _, text, _ = one_row(tmp_path)
    assert set(l.rows(text.replace('|---|---|---|---|---|', '| :--- | --- | ---: | --- | --- |'))) == {'a'}
    with pytest.raises(SystemExit, match='heading'):
        l.rows(text.replace('|---|---|---|---|---|', ''))


def with_audio(folder, packs):
    """Like publish, with a recording and a transcript for each id."""
    for pack, ids in packs.items():
        with zipfile.ZipFile(folder / f'{pack}-v1.zip', 'w') as z:
            z.writestr('clips.txt', ''.join(f'# {i} | 3 | Travel | Lucknow | Man, 18-30 | 75.4\n@ Q <b> | Ask & tell\n= 0 | 2 | سلام دوستو | नमस्ते\n' for i in ids))
            for i in ids:
                z.writestr(f'{i}.ogg', b'OggS' + i.encode())
    return {'packs': [{'id': p, 'version': 1} for p in packs]}


def test_page_writes_html_and_audio_and_hides_what_is_flagged(tmp_path):
    packs, out = tmp_path / 'packs', tmp_path / 'out'
    packs.mkdir()
    catalog = with_audio(packs, {'x-6': ['a', 'b'], 'x': ['s']})
    text = fill(l.sheet(packs, catalog, {'s'}, {}), {'a': 'Cut off'})
    assert '<!--flagged-->' in text
    l.page(packs, out, text)
    page = (out / 'index.html').read_text(encoding='utf8')
    assert sorted(p.name for p in (out / 'audio').iterdir()) == ['a.ogg', 'b.ogg', 's.ogg']
    assert (out / 'audio/a.ogg').read_bytes() == b'OggSa'
    assert [page.index(f'<article id="{i}"') for i in l.rows(text)] == sorted(page.index(f'<article id="{i}"') for i in l.rows(text)), 'sheet order'
    for word in ('flag', 'doubt', 'suspect', 'read-aloud'):
        assert word not in page.lower()
    assert page.count('type="radio"') == 3 * len(l.VERDICTS)
    assert page.count(' checked') == 1 and f'name="a" value="cut off" checked' in page, 'the verdict already given'
    assert 'localStorage' in page and 'Export decisions' in page and "' | '" in page
    assert 'سلام دوستو' in page and 'नमस्ते' in page and 'Q &lt;b&gt;' in page and 'Ask &amp; tell' in page, 'the transcript, escaped'
    assert page.index('<details>') < page.index('سلام دوستو') < page.index('</details>')
    assert 'Travel' in page and 'x-6' in page and '1:15' in page and 'src="audio/a.ogg"' in page


# Just enough of a browser for the page's script: its articles, their radios, localStorage and the export.
BROWSER = r"""
const {script, sheet, stored, pick, verdicts} = JSON.parse(require('fs').readFileSync(0, 'utf8'))
const store = {listening: JSON.stringify(stored)}, els = {count: {}, export: {}}
const articles = Object.entries(sheet).map(([id, given]) => {
  const inputs = verdicts.map(value => ({value, checked: value === given}))
  return {id, querySelectorAll: () => inputs, querySelector: () => inputs.find(i => i.checked) || null}
})
let lines = []
const document = {querySelectorAll: () => articles, getElementById: id => els[id], createElement: () => ({click() {}})}
const localStorage = {getItem: k => store[k], setItem: (k, v) => store[k] = v}
new Function('document', 'localStorage', 'Blob', 'URL', script)(document, localStorage, function (l) { lines = l }, {createObjectURL: () => ''})
for (const [id, v] of Object.entries(pick)) {
  const a = articles.find(a => a.id === id)
  a.querySelectorAll().forEach(i => i.checked = i.value === v)
  a.oninput()
}
els.export.onclick()
console.log(JSON.stringify({stored: JSON.parse(store.listening), exported: lines.join('')}))
"""


@pytest.mark.skipif(not shutil.which('node'), reason='needs node')
def test_page_restores_a_saved_choice_only_while_the_sheet_says_the_same(tmp_path):
    script = re.search(r'<script>(.*)</script>', l.PAGE, re.S)[1]

    def visit(sheet, stored, pick={}):
        given = json.dumps({'script': script, 'sheet': sheet, 'stored': stored, 'pick': pick, 'verdicts': l.VERDICTS})
        return json.loads(subprocess.run(['node', '-e', BROWSER], input=given, capture_output=True, text=True, check=True).stdout)

    first = visit({'a': '', 'b': 'fine'}, {}, {'a': 'cut off', 'b': 'bad sound'})
    assert first['exported'] == 'a | cut off\nb | bad sound\n'
    assert visit({'a': '', 'b': 'fine'}, first['stored'])['exported'] == first['exported'], 'carries on where it stopped'
    later = visit({'a': 'fine', 'b': 'not suitable'}, first['stored'])
    assert later['exported'] == 'a | fine\nb | not suitable\n', 'a newer verdict on the sheet wins'
    odd = {'a': 'cut off', 'b': None, 'c': {'was': 'fine'}, 'd': 7}
    assert visit({'a': '', 'b': '', 'c': 'fine', 'd': ''}, odd)['exported'] == 'c | fine\n'


def test_page_leaves_out_what_is_not_in_the_packs(tmp_path):
    packs, out = tmp_path / 'packs', tmp_path / 'out'
    packs.mkdir()
    text = l.sheet(packs, with_audio(packs, {'x-6': ['a', 'b']}), set(), {})
    with_audio(packs, {'x-6': ['a']})
    l.page(packs, out, text)
    assert 'id="a"' in (out / 'index.html').read_text(encoding='utf8') and 'id="b"' not in (out / 'index.html').read_text(encoding='utf8')


def sheet_of(tmp_path):
    return l.sheet(tmp_path, publish(tmp_path, {'x-6': ['a', 'b', 'c'], 'x': ['s']}), {'s'}, {})


def test_apply_merges_a_partial_batch_and_keeps_the_rest(tmp_path):
    text = fill(sheet_of(tmp_path), {'c': 'fine'})
    new = l.apply(text, '# a batch\n\na | Cut Off\ns|sounds read aloud\n')
    before, after = l.rows(text), l.rows(new)
    assert (after['a']['verdict'], after['s']['verdict'], after['b']['verdict'], after['c']['verdict']) == ('cut off', 'sounds read aloud', '', 'fine')
    assert {i: {k: v for k, v in r.items() if k != 'verdict'} for i, r in after.items()} == {i: {k: v for k, v in r.items() if k != 'verdict'} for i, r in before.items()}
    assert after['s']['flagged'] == 'yes' and new.count('<!--flagged-->') == 1
    assert [line for line in new.splitlines() if '[b]' in line] == [line for line in text.splitlines() if '[b]' in line]
    assert new.splitlines()[:8] == text.splitlines()[:8]
    assert l.rows(l.apply(new, 'a | fine\n'))['a']['verdict'] == 'fine', 'a later batch may change a verdict'


@pytest.mark.parametrize('decisions, match', [
    ('a | fnie\n', 'a: "fnie"'),
    ('a | fine\nzzz | fine\n', 'zzz: no such'),
    ('a | fine\nb | fine\na | cut off\n', 'a: twice'),
    ('a fine\n', 'line 1'),
    ('a |\n', 'a: ""'),
])
def test_apply_rejects_a_fault_and_changes_nothing(tmp_path, decisions, match):
    text = sheet_of(tmp_path)
    with pytest.raises(SystemExit, match=match) as e:
        l.apply(text, decisions)
    assert 'Nothing was changed' in str(e.value)


def test_apply_command_leaves_the_sheet_alone_on_a_fault(tmp_path, monkeypatch):
    sheet = tmp_path / 'sheet.md'
    sheet.write_text(sheet_of(tmp_path), encoding='utf8')
    decisions = tmp_path / 'decisions.txt'
    monkeypatch.setattr(l, 'SHEET', str(sheet))
    before = sheet.read_text(encoding='utf8')
    decisions.write_text('a | fine\nb | nope\n', encoding='utf8')
    monkeypatch.setattr('sys.argv', ['listening.py', 'apply', str(decisions)])
    with pytest.raises(SystemExit):
        l.main()
    assert sheet.read_text(encoding='utf8') == before
    decisions.write_text('a | fine\n', encoding='utf8')
    l.main()
    assert l.rows(sheet.read_text(encoding='utf8'))['a']['verdict'] == 'fine'
