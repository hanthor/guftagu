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
