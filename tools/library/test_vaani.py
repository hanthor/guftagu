import io, json, os, sys, wave, zipfile

import pytest

np = pytest.importorskip('numpy')
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import harvest, nastaliq


class AllKnown(nastaliq.Model):
    """The real writer of Urdu, which turns some punctuation into spaces, but with no word counted as unknown."""
    def __init__(self): super().__init__({}, {})
    def text(self, hi): return super().text(hi)[0], 0


class Nastaliq:
    """Stands in for the model from nastaliq.py: the Devanagari comes back unchanged."""
    def text(self, hi): return hi, 0


def sound(seconds):
    b = io.BytesIO()
    with wave.open(b, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(16000); w.writeframes(bytes(int(seconds * 16000) * 2))
    return b.getvalue()


def row(order, text, speaker='s1', picture='a.jpg', **more):
    return {'audio': {'bytes': sound(5), 'path': 'x.wav'}, 'language': 'Hindi', 'speakerID': speaker, 'gender': 'Female', 'state': 'UttarPradesh',
            'district': 'Lucknow', 'transcript': text, 'referenceImage': picture, 'UtteranceSequenceID': order} | more


FIRST = 'यह एक बड़ा बाज़ार है <PAUSE> यहाँ बहुत सारे लोग हैं।'
SECOND = 'एक आदमी सब्ज़ी बेच रहा {रहा} है और औरत ख़रीद {ख़रीद} रही है {market} –'


def read(monkeypatch, rows, keep=lambda state, district: True):
    monkeypatch.setattr(harvest, 'NASTALIQ', Nastaliq())
    return list(harvest.vaani(rows, keep))


def test_one_speakers_utterances_about_one_picture_make_one_recording(monkeypatch):
    rows = [row(2, SECOND), row(1, FIRST, speaker='s2', gender='Male'), row(1, FIRST), row(1, FIRST, picture='b.jpg')]
    got = read(monkeypatch, rows)
    assert [(r.gender, len(r.segments)) for r in got] == [('Woman', 2), ('Man', 1), ('Woman', 1)]
    r = got[0]
    assert (r.topic, r.state, r.district, r.age, r.roles, r.prompt) == ('Describing pictures', 'Uttar Pradesh', 'Lucknow', '', [], '')
    assert [s[4] for s in r.segments] == ['यह एक बड़ा बाज़ार है यहाँ बहुत सारे लोग हैं', 'एक आदमी सब्ज़ी बेच रहा है और औरत ख़रीद रही है']
    # In UtteranceSequenceID order, in one file, with a short silence between.
    assert [(s[0], s[1]) for s in r.segments] == [(0, 5), (5.4, 10.4)] and r.seconds == 10.4
    with wave.open(r.wavs[0]) as w: assert len(r.wavs) == 1 and w.getnframes() == 166400
    assert len({r.id for r in got}) == 3


def test_a_correction_replaces_the_word_before_it(monkeypatch):
    r, = read(monkeypatch, [row(1, 'हम इस्कूल {स्कूल} जाते हैं')])
    assert r.segments[0][4] == 'हम स्कूल जाते हैं'


@pytest.mark.parametrize('said', ['टीशर्ट {T-shirt} है', 'टीशर्ट {shopping mall.} है', 'टीशर्ट {3G} है', "टीशर्ट {it's good} है", 'टीशर्ट {T-shirt, 2} है'])
def test_a_gloss_in_latin_letters_goes_whole(monkeypatch, said):
    r, = read(monkeypatch, [row(1, said)])
    assert r.segments[0][4] == 'टीशर्ट है'


def test_a_long_recording_can_be_cut_between_utterances(monkeypatch):
    r, = read(monkeypatch, [row(n, FIRST) for n in range(12)])
    for limit, n in ((14, 2), (30, 5)):
        short = harvest.excerpt(r, limit)
        assert len(short.segments) == n
        # What encode() takes, .35 s either side, stops before the next utterance.
        assert short.segments[-1][1] + .35 < r.segments[n][0]


def test_the_silence_between_utterances_does_not_hide_noise(monkeypatch):
    # Speech only some 14 dB over a steady noise, in utterances short enough that the silences are over 8% of the whole.
    rng = np.random.default_rng(1)
    loud = np.where(np.arange(64000) // 8000 % 2, 5000, 1000)
    b = io.BytesIO()
    with wave.open(b, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(16000); w.writeframes((rng.standard_normal(64000) * loud).astype(np.int16).tobytes())
    r, = read(monkeypatch, [row(n, FIRST, audio={'bytes': b.getvalue()}) for n in range(8)])
    assert harvest.good(r) == 'noisy'


def test_what_cannot_be_used_is_left_out(monkeypatch):
    assert read(monkeypatch, [row(1, FIRST), row(2, '')]) == []   # sound without its words
    assert read(monkeypatch, [row(1, FIRST + ' [unintelligible]' * 2 + ' [inaudible] <UNKNOWN_SEGMENT>')]) == []
    assert len(read(monkeypatch, [row(1, FIRST + ' [unintelligible]')])) == 1
    assert read(monkeypatch, [row(1, FIRST, gender='')]) == []   # the app names every speaker
    assert read(monkeypatch, [row(1, FIRST, language='Urdu')]) == []
    assert read(monkeypatch, [row(1, FIRST)], keep=lambda state, district: district == 'Patna') == []


# Punctuation or a lone vowel sign is no word: the utterance is sound without its words.
@pytest.mark.parametrize('said', ['<PAUSE> -', '{T-shirt}.', '<UNKNOWN_SEGMENT> .', '?', '॥', 'ा', '् ...'])
def test_an_utterance_without_a_word_is_left_out(monkeypatch, said):
    monkeypatch.setattr(harvest, 'NASTALIQ', AllKnown())
    assert len(list(harvest.vaani([row(1, FIRST), row(3, FIRST)], lambda state, district: True))) == 1
    assert list(harvest.vaani([row(1, FIRST), row(2, said), row(3, FIRST)], lambda state, district: True)) == []


def test_a_correction_without_a_word_leaves_the_word(monkeypatch):
    r, = read(monkeypatch, [row(1, 'हम घर {।} जाते हैं')])
    assert r.segments[0][4] == 'हम घर जाते हैं'


def test_a_hindi_line_without_a_word_is_dropped_from_indicvoices_too(monkeypatch):
    monkeypatch.setattr(harvest, 'NASTALIQ', AllKnown())
    said = ['यह घर है', '-', '.', '<noise> ?', '5']
    meta = {'scenario': 'Extempore', 'task_name': 'KYP - Cooking', 'language': 'Hindi', 'audio_raw_duration': 30, 'verbatim': [],
            'normalized': [{'start': n, 'end': n + 1, 'text': t} for n, t in enumerate(said)],
            'state': 'Uttar Pradesh', 'district': 'Lucknow', 'gender': 'Female', 'age_group': '18-30'}
    r = harvest.make([meta], ['one.wav'], 'one', foreign=1)
    assert [s[4] for s in r.segments] == ['यह घर है', '5']


@pytest.mark.parametrize('dataset,credit,source', [
    ('vaani', 'Project Vaani by IISc and ARTPARK', 'https://huggingface.co/datasets/ARTPARK-IISc/Vaani'),
    ('indicvoices', 'IndicVoices by AI4Bharat', 'https://huggingface.co/datasets/ai4bharat/IndicVoices')])
def test_each_pack_credits_its_dataset(tmp_path, monkeypatch, dataset, credit, source):
    monkeypatch.setattr(harvest, 'NASTALIQ', Nastaliq())
    if dataset == 'vaani': monkeypatch.setattr(harvest, 'vaani_rows', lambda src: [row(1, FIRST), row(2, SECOND)])
    else: monkeypatch.setattr(harvest, 'indicvoices', lambda src: [harvest.Recording('one', ['one.wav'], 30, [(0, 29, 0, 'यह एक बात है', 'यह एक बात है')], 'Cooking', '', 'Uttar Pradesh', 'Lucknow', 'Woman', '18-30', [])])
    monkeypatch.setattr(harvest, 'good', lambda r: '')
    monkeypatch.setattr(harvest.devanagari, 'load', lambda path: None)
    monkeypatch.setattr(harvest.nastaliq, 'load', lambda path: Nastaliq())
    def encode(r, out):
        with open(out, 'wb') as f: f.write(b'sound')
        return 0, r.seconds
    monkeypatch.setattr(harvest, 'encode', encode)
    monkeypatch.setattr(sys, 'argv', ['harvest.py', dataset, 'x', '--model', 'm', '--nastaliq', 'n', '--district', 'Lucknow', '--pack', 'p', '--title', 'Lucknow', '--out', str(tmp_path)])
    harvest.main()
    with zipfile.ZipFile(tmp_path / 'p.zip') as z:
        info = json.loads(z.read('pack.json')); head = z.read('clips.txt').decode().split('\n')[0].split(' | ')
    assert (info['credit'], info['source'], info['licence']) == (credit, source, 'CC BY 4.0')
    assert head[4] == ('Woman' if dataset == 'vaani' else 'Woman, 18-30')
