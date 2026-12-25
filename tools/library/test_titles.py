import json, os, sys, zipfile
import pytest
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import titles

@pytest.fixture
def lib(tmp_path, monkeypatch):
    """A small library: two recordings that wait, one that doesn't, and their pack."""
    (tmp_path / 'titles.txt').write_text('# version 5\n# a tag ending in "!" waits\nx1 | food, faith! | Food for Eid | عید | ईद\nx2 | politics!, law! | Votes <and> courts | ووٹ | वोट\nx3 | food | Making tea | چائے | चाय\n', encoding='utf8')
    (tmp_path / 'catalog.json').write_text('{"packs": []}', encoding='utf8')
    packs = tmp_path / 'packs'; packs.mkdir()
    with zipfile.ZipFile(packs / 'a.zip', 'w') as z:
        z.writestr('clips.txt', ''.join(f'# {i} | 1 | Food | Delhi | Woman | 75\n@ کیا؟ | क्या?\n= 0 | 75 | متن {i} | पाठ | paath | words\n' for i in ('x1', 'x2', 'x3')))
        for i in ('x1', 'x2', 'x3'): z.writestr(i + '.ogg', 'sound of ' + i)
    monkeypatch.setattr(titles, 'FILE', str(tmp_path / 'titles.txt'))
    return tmp_path

def run(monkeypatch, *args):
    monkeypatch.setattr(sys, 'argv', ['titles.py', *map(str, args)]); titles.main()

def test_the_listening_page_holds_each_waiting_recording(lib, monkeypatch):
    run(monkeypatch, 'listen', lib / 'packs', lib / 'sheet'); page = (lib / 'sheet' / 'index.html').read_text(encoding='utf8')
    assert sorted(os.listdir(lib / 'sheet' / 'audio')) == ['x1.ogg', 'x2.ogg'] and (lib / 'sheet' / 'audio' / 'x1.ogg').read_bytes() == b'sound of x1'
    for text in ('audio/x1.ogg', 'متن x2', 'पाठ', 'words', 'Food for Eid', 'politics!, law!', 'Votes &lt;and&gt; courts'): assert text in page
    assert 'Making tea' not in page and 'http' not in page

def test_only_cleared_recordings_lose_the_mark(lib, monkeypatch):
    (lib / 'decisions.txt').write_text('# from the page\nx1 | clear\nx2 | keep | Takes a side | on a vote\n', encoding='utf8')
    run(monkeypatch, 'apply', lib / 'decisions.txt')
    text = (lib / 'titles.txt').read_text(encoding='utf8')
    assert text.startswith('# version 6\n# a tag ending in "!" waits\n') and 'x1 | food, faith | Food for Eid' in text and 'x2 | politics!, law! |' in text
    assert titles.kept() == {'x2': 'Takes a side | on a vote'}
    assert json.loads((lib / 'catalog.json').read_text())['titles'] == titles.entry(str(lib / 'catalog.json'))['titles']
    run(monkeypatch, 'waiting', lib / 'packs', lib / 'out.md'); out = (lib / 'out.md').read_text(encoding='utf8')
    assert 'Takes a side \\| on a vote' in out and 'titles.py listen' in out and 'titles.py apply' in out and 'Food for Eid' not in out
    # A later batch may repeat what was already cleared, and may clear what was kept.
    (lib / 'decisions.txt').write_text('x1 | clear\nx2 | clear\n', encoding='utf8'); run(monkeypatch, 'apply', lib / 'decisions.txt')
    assert (lib / 'titles.txt').read_text(encoding='utf8').startswith('# version 7\n') and titles.kept() == {}

@pytest.mark.parametrize('bad', ['nope | clear', 'x2 | keep', 'x2 | keep |  ', 'x3 | keep | why', 'x2 | maybe', 'x1 | keep | why'])
def test_a_faulty_file_changes_nothing(lib, monkeypatch, bad):
    before = (lib / 'titles.txt').read_bytes(), (lib / 'catalog.json').read_bytes()
    (lib / 'decisions.txt').write_text('x1 | clear\n' + bad + '\n', encoding='utf8')
    with pytest.raises(SystemExit) as stop: run(monkeypatch, 'apply', lib / 'decisions.txt')
    assert bad.split()[0] in str(stop.value)
    assert ((lib / 'titles.txt').read_bytes(), (lib / 'catalog.json').read_bytes()) == before and not (lib / 'kept.txt').exists()
