import json, os, sys, zipfile
import pytest
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import harvest

def pack(folder, version, text):
    with zipfile.ZipFile(folder / 'a.zip', 'w') as z:
        z.writestr('pack.json', json.dumps({'id': 'a', 'title': 'A', 'version': version, 'clips': 1, 'minutes': 1})); z.writestr('clips.txt', text)

def test_a_published_version_never_changes(tmp_path):
    packs = tmp_path / 'packs'; packs.mkdir(); out = tmp_path / 'catalog.json'; base = 'https://example.org/'
    pack(packs, 1, '# x | 1 | Food | Delhi | Woman | 9\n'); harvest.catalog(str(packs), str(out), base); harvest.catalog(str(packs), str(out), base)
    pack(packs, 1, '# x | 1 | Food | Delhi | Man | 9\n')
    with pytest.raises(SystemExit): harvest.catalog(str(packs), str(out), base)
    pack(packs, 2, '# x | 1 | Food | Delhi | Man | 9\n'); harvest.catalog(str(packs), str(out), base)
    assert json.loads(out.read_text())['packs'][0]['url'] == base + 'a-v2.zip'
