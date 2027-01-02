"""python3 -m pytest tools/library   (needs numpy)"""
import collections, json, os, shutil, subprocess, sys, zipfile
import pytest
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cuts

needs_ffmpeg = pytest.mark.skipif(not shutil.which('ffmpeg'), reason='needs ffmpeg')

EASY = 'روز میں صبح چائے پیتی ہوں اور کام کرتی ہوں'
COMMON = {w: i for i, w in enumerate(EASY.split())}


@pytest.fixture(autouse=True)
def marks(tmp_path_factory, monkeypatch):
    """Empty lists of held and doubted recordings in place of the real ones."""
    folder = tmp_path_factory.mktemp('marks')
    (folder / 'titles.txt').write_text('# version 1\n', encoding='utf8')
    (folder / 'doubts.txt').write_text('', encoding='utf8')
    monkeypatch.setattr(cuts.titles, 'FILE', str(folder / 'titles.txt'))
    monkeypatch.setattr(cuts.coverage, 'ASSETS', str(folder))
    return folder


def pack(folder, name, *clips):
    """Each clip is (id, roles, lines); a line is (start, end, speaker)."""
    text = ''
    for ident, roles, lines in clips:
        text += f'# {ident} | 5 | Food | Delhi | Woman | {lines[-1][1]}' + ''.join(f' | {r}' for r in roles) + '\n@ کیا؟ | क्या?\n'
        text += ''.join(f'= {s} | {e} | {"ABAB"[who] + ": " if roles else ""}{EASY} | x | | \n' for s, e, who in lines)
    with zipfile.ZipFile(folder / f'{name}.zip', 'w') as z:
        z.writestr('clips.txt', text)


def spoken(n, long, gap, speakers=1):
    return [(i * (long + gap), i * (long + gap) + long, i % speakers) for i in range(n)]


def measure(folder, **how):
    return cuts.measure(cuts.clips(str(folder)), COMMON, {}, **how)


def test_a_long_recording_moves_down(tmp_path):
    pack(tmp_path, 'delhi-6', ('x1', (), spoken(8, 14, 1)))   # 119 seconds
    before, after = measure(tmp_path)['over 90 seconds']
    assert before == {5: 119}
    assert after == {2: 119}


def test_without_a_usable_pause_nothing_moves(tmp_path):
    pack(tmp_path, 'delhi-6', ('x1', (), spoken(8, 14, 0.05)))
    before, after = measure(tmp_path)['over 90 seconds']
    assert before == after and set(after) == {5}


def test_a_two_speaker_call_is_counted_apart_and_stays(tmp_path):
    pack(tmp_path, 'delhi-calls-5', ('x1', ('a', 'b'), spoken(8, 14, 1, speakers=2)))
    got = measure(tmp_path)
    assert got['two speakers'] == ({5: 119}, {5: 119})
    assert got['over 90 seconds'] == ({}, {})


def test_no_second_is_counted_twice(tmp_path):
    pack(tmp_path, 'delhi-6', ('x1', (), spoken(8, 14, 1)), ('x2', (), [(0, 8, 0)]))
    pack(tmp_path, 'delhi-7', ('x1', (), spoken(8, 14, 1)))   # the same recording in another pack
    got = measure(tmp_path)
    for side in (0, 1):
        assert abs(sum(sum(g[side].values()) for g in got.values()) - 127) < 1e-6


def test_a_stretch_does_not_start_on_a_word_that_leans_back(tmp_path):
    lines = spoken(8, 14, 1)
    pack(tmp_path, 'delhi-6', ('x1', (), lines))
    text = zipfile.ZipFile(tmp_path / 'delhi-6.zip').read('clips.txt').decode().replace(EASY, 'اور ' + EASY)
    with zipfile.ZipFile(tmp_path / 'delhi-6.zip', 'w') as z:
        z.writestr('clips.txt', text)
    before, after = measure(tmp_path)['over 90 seconds']
    assert before == after


def published(folder, name, *clips, title='Delhi', sound=False):
    """A pack as pack() makes it, with its pack.json and, if asked, a tone for each recording's sound."""
    pack(folder, name, *clips)
    info = {'format': 1, 'id': name, 'version': 1, 'title': title, 'credit': 'Someone', 'source': 'https://example.org', 'licence': 'CC BY 4.0',
            'licenceUrl': 'https://example.org/by', 'changes': 'Shortened.'}
    with zipfile.ZipFile(folder / f'{name}.zip', 'a') as z:
        z.writestr('pack.json', json.dumps(info))
        for ident, _, lines in clips if sound else ():
            tone = folder / f'{ident}.ogg'
            subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'lavfi', '-i', f'sine=duration={lines[-1][1]}', '-c:a', 'libopus', str(tone)], check=True)
            z.write(tone, f'{ident}.ogg')


def chosen(folder, round_='9'):
    return cuts.stretches(str(folder), round_, COMMON, {})


def test_stretches_get_new_stable_ids_and_times_from_their_own_start(tmp_path):
    published(tmp_path, 'delhi-6', ('x1', (), spoken(16, 14, 1)))   # 239 seconds
    got = chosen(tmp_path)
    assert len(got) > 1 and [g['id'] for g in got] == [g['id'] for g in chosen(tmp_path, '10')]
    assert len({g['id'] for g in got} | {'x1'}) == len(got) + 1
    for g in got:
        head, question, source, *lines = g['block'].split('\n')
        assert source == '< x1'
        assert head.startswith(f"# {g['id']} | ") and head.endswith(f"| Food | Delhi | Woman | {g['end'] - g['start']:.1f}")
        assert question == '@ کیا؟ | क्या?'
        assert float(lines[0].split('|')[0][1:]) <= 0.5
        assert all(float(l.split('|')[1]) <= g['end'] - g['start'] + 0.05 for l in lines)


def test_no_sound_is_used_twice(tmp_path):
    for name in ('delhi-6', 'delhi-7'):   # the same recording in two packs
        published(tmp_path, name, ('x1', (), spoken(16, 14, 1)))
    got = sorted(chosen(tmp_path), key=lambda g: g['start'])
    assert got and all(a['end'] <= b['start'] + 1e-6 for a, b in zip(got, got[1:]))
    assert {g['pack'] for g in got} == {'delhi-6'}


def test_two_speakers_and_recordings_below_level_5_are_not_cut(tmp_path):
    published(tmp_path, 'delhi-calls-5', ('x1', ('a', 'b'), spoken(8, 14, 1, speakers=2)))
    published(tmp_path, 'delhi-6', ('x2', (), spoken(2, 14, 1)))
    assert chosen(tmp_path) == []


def test_held_and_doubted_recordings_are_not_cut(tmp_path, marks):
    published(tmp_path, 'delhi-6', *[(i, (), spoken(8, 14, 1)) for i in ('x1', 'x2', 'x3', 'x4')])
    (marks / 'titles.txt').write_text('# version 1\nx1 | art, faith! | A held one | ا | अ\nx3 | art | An ordinary one | ا | अ\n', encoding='utf8')
    (marks / 'doubts.txt').write_text('x2\n', encoding='utf8')
    skipped = {}
    got = cuts.stretches(str(tmp_path), '9', COMMON, {}, skipped=skipped)
    assert {g['source'] for g in got} == {'x3', 'x4'}   # x4 has no title line
    assert skipped == {'held': {'x1'}, 'doubted': {'x2'}}


def test_an_unfit_stretch_is_left_out(tmp_path):
    published(tmp_path, 'delhi-6', ('x1', (), spoken(16, 14, 1)))
    every = chosen(tmp_path)
    text = zipfile.ZipFile(tmp_path / 'delhi-6.zip').read('clips.txt').decode().replace(EASY, 'پولیس ' + EASY, 1)
    info = zipfile.ZipFile(tmp_path / 'delhi-6.zip').read('pack.json')
    with zipfile.ZipFile(tmp_path / 'delhi-6.zip', 'w') as z:
        z.writestr('clips.txt', text); z.writestr('pack.json', info)
    assert [g['start'] for g in chosen(tmp_path)] == [g['start'] for g in every[1:]]


def test_hindi_and_places_stay_apart(tmp_path):
    published(tmp_path, 'bihar-hindi-formal-6', ('x1', (), spoken(8, 14, 1)), title='Bihar')
    published(tmp_path, 'delhi-6', ('x2', (), spoken(8, 14, 1)))
    assert {g['into'] for g in chosen(tmp_path)} == {'bihar-hindi-formal-cut-9', 'delhi-cut-9'}


def test_an_existing_round_is_refused(tmp_path):
    published(tmp_path, 'delhi-6-2', ('x1', (), spoken(8, 14, 1)))
    with pytest.raises(SystemExit, match='round 6'):
        chosen(tmp_path, '6')


def test_the_sample_is_spread_over_places_and_levels():
    many = [{'id': f'x{i}', 'title': 'AB'[i % 2], 'level': 2 + i % 3} for i in range(120)]
    got = cuts.sample(many)
    assert len(got) == 30 and {(g['title'], g['level']) for g in got} == {(t, p) for t in 'AB' for p in (2, 3, 4)}


def test_the_sample_and_the_hours_put_urdu_first():
    many = [{'id': f'x{i}', 'title': 'A', 'level': 2, 'start': 0, 'end': 3600, 'into': 'a-hindi-cut-9' if i % 2 else 'a-cut-9'} for i in range(60)]
    got = cuts.sample(many)
    assert [cuts.language(g) for g in got[:2]] == ['urdu', 'hindi'] and sum(cuts.language(g) == 'urdu' for g in got) == 15
    assert cuts.hours(many) == {'urdu': 30.0, 'hindi': 30.0}


def test_the_command_reports_the_hours_written_by_language(tmp_path, monkeypatch, capsys):
    made = [{'id': f'x{i}', 'level': 2, 'start': 0, 'end': 5400 * (1 + i), 'into': 'a-hindi-cut-9' if i else 'a-cut-9'} for i in range(2)]
    limit = collections.Counter({2: 3600, 3: 3600, 4: 3600})
    monkeypatch.setattr(cuts.coverage, 'rows', lambda name: [])
    monkeypatch.setattr(cuts, 'clips', lambda folder: [{'id': 'x0'}])
    monkeypatch.setattr(cuts, 'measure', lambda *a: {'over 90 seconds': (collections.Counter(), limit), 'other level 5': (collections.Counter(), collections.Counter())})

    def stretches(*args):
        args[-1].update(held=[], doubted=[])      # what it reports of the recordings it left out
        return made
    monkeypatch.setattr(cuts, 'stretches', stretches)
    monkeypatch.setattr(cuts, 'write', lambda folder, out, found: found)
    monkeypatch.setattr(sys, 'argv', ['cuts.py', str(tmp_path), '--out', str(tmp_path / 'out'), '--round', '9'])
    cuts.main()
    assert 'Hours written by language: Urdu 1.50, Hindi 3.00' in capsys.readouterr().out


@needs_ffmpeg
def test_packs_sound_and_lists_are_written(tmp_path):
    published(tmp_path, 'delhi-6', ('x1', (), spoken(8, 14, 1)), sound=True)
    out = tmp_path / 'out'
    got = cuts.write(str(tmp_path), str(out), chosen(tmp_path))
    with zipfile.ZipFile(out / 'delhi-cut-9.zip') as z:
        info = json.loads(z.read('pack.json'))
        assert (info['id'], info['title'], info['credit'], info['licence']) == ('delhi-cut-9', 'Delhi', 'Someone', 'CC BY 4.0')
        assert info['changes'] == 'Shortened. Cut from a longer recording.' and info['clips'] == len(got)
        for g in got:
            z.extract(f"{g['id']}.ogg", out)
            raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(out / f"{g['id']}.ogg"), '-ac', '1', '-ar', '8000', '-f', 's16le', '-'], capture_output=True, check=True).stdout
            assert abs(len(raw) / 16000 - (g['end'] - g['start'])) < 0.2
    rows = (out / 'cuts.tsv').read_text(encoding='utf8').splitlines()
    assert rows[0].split('\t') == ['id', 'source', 'source pack', 'start', 'end', 'level', 'words'] and len(rows) == len(got) + 1
    assert len(list((out / 'sample').glob('*.ogg'))) == min(30, len(got))
