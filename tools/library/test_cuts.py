"""python3 -m pytest tools/library   (needs numpy)"""
import os, sys, zipfile
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cuts

EASY = 'روز میں صبح چائے پیتی ہوں اور کام کرتی ہوں'
COMMON = {w: i for i, w in enumerate(EASY.split())}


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
