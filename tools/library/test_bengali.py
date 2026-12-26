"""Bengali recordings through harvest.py. Every line here is invented, and no network, model or real data is needed."""
import json, os, sys, unicodedata, wave, zipfile

import pytest

np = pytest.importorskip('numpy')
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import choose, harvest

FIRST = 'আমি আজ সকালে বাজারে গিয়ে অনেক টাটকা সবজি কিনেছি'
SECOND = 'তারপর বাড়ি ফিরে মায়ের সঙ্গে সবাই মিলে রান্না করলাম'


def meta(lines=(FIRST, SECOND), task='KYP - Cooking', **more):
    return {'scenario': 'Extempore', 'task_name': task, 'language': 'Bengali', 'audio_raw_duration': 11, 'verbatim': [],
            'normalized': [{'start': n * 5.5, 'end': n * 5.5 + 5, 'text': t} for n, t in enumerate(lines)],
            'state': 'West Bengal', 'district': 'Kolkata', 'gender': 'Female', 'age_group': '18-30'} | more


def make(*lines, **more):
    return harvest.make([meta(lines or (FIRST, SECOND), **more)], ['one.wav'], 'one')


def forbid(monkeypatch):
    def no(*a): raise AssertionError('a Bengali recording needs no model')
    monkeypatch.setattr(harvest.devanagari, 'load', no)
    monkeypatch.setattr(harvest.nastaliq, 'load', no)
    monkeypatch.setattr(harvest, 'NASTALIQ', None)


def archive(folder, **metas):
    """An unpacked folder: each description beside 11 seconds of sound, loud and silent by turns so it doesn't count as noisy."""
    for name, m in metas.items():
        (folder / f'{name}.json').write_text(json.dumps(m, ensure_ascii=False), encoding='utf8')
        with wave.open(str(folder / f'{name}.wav'), 'wb') as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(16000)
            w.writeframes((np.where(np.arange(176000) // 8000 % 2, 0, 5000)).astype(np.int16).tobytes())


def run(monkeypatch, *args):
    monkeypatch.setattr(sys, 'argv', ['harvest.py', *map(str, args)])
    harvest.main()


def pack(tmp_path, monkeypatch, extra=(), **metas):
    src = tmp_path / 'src'; src.mkdir(); archive(src, **metas)
    def encode(r, out):
        with open(out, 'wb') as f: f.write(b'sound')
        return 0, r.seconds
    monkeypatch.setattr(harvest, 'encode', encode)
    run(monkeypatch, 'indicvoices', src, '--pack', 'p', '--title', 'Kolkata', '--out', tmp_path / 'dist', *extra)
    return tmp_path / 'dist' / 'p.zip'


def test_a_pack_is_made_from_bengali_descriptions_without_a_model(tmp_path, monkeypatch):
    forbid(monkeypatch)
    call = meta(scenario='Conversation', prompt='')
    path = pack(tmp_path, monkeypatch, one=meta(task='Language Specific', prompt='আপনার ভাষা নিয়ে বলুন?'), call_0=call, call_1=meta((), scenario='Conversation'))
    with zipfile.ZipFile(path) as z:
        info = json.loads(z.read('pack.json')); lines = z.read('clips.txt').decode().splitlines()
    assert info['changes'] == 'Shortened, cleaned of noise and compressed.'
    heads = [[c.strip() for c in l[1:].split('|')] for l in lines if l[0] == '#']
    assert sorted(h[2] for h in heads) == ['Phone call', 'The Bengali language']
    said = [[c.strip() for c in l[1:].split('|')] for l in lines if l[0] == '=']
    # Start, end, Bengali, and a blank Devanagari place; a call's lines keep their side.
    assert sorted((c[2], c[3]) for c in said) == sorted([(FIRST, ''), (SECOND, ''), ('A: ' + FIRST, 'A:'), ('A: ' + SECOND, 'A:')])
    assert [l for l in lines if l[0] == '@'] == ['@ আপনার ভাষা নিয়ে বলুন? | ']


@pytest.mark.parametrize('language', ['Urdu', 'Hindi'])
def test_urdu_and_hindi_still_need_the_devanagari_model(tmp_path, monkeypatch, language):
    monkeypatch.setattr(harvest, 'make', lambda *a: harvest.Recording('one', [], 30, [], 'Cooking', '', 'Delhi', 'Delhi', 'Woman', '18-30', []))
    with pytest.raises(SystemExit, match='--model'):
        pack(tmp_path, monkeypatch, one=meta(language=language))


def test_the_transcript_is_cleaned_and_spelled_one_way():
    # য় written as one character, and the vowel o as two signs: NFC makes each the other.
    said = '<noise> আমি [unintelligible] বাড়\u09bfতে (home) {house} যা\u09df, ভ\u09c7\u09be।'
    joined = 'র\u200d্যাব আর উদ\u09cd\u200cঘাটন'
    r = make(said, f'\u200c{joined}\u200d ok\u200b', 'hello <PAUSE> ।', '12 ?', '\u09cd', '৫')
    assert [s[3] for s in r.segments] == [unicodedata.normalize('NFC', 'আমি বাড়িতে যায়, ভো'), joined, '৫']
    assert all(s[4] == '' for s in r.segments)


# Each category harvest.SENSITIVE has for Urdu, with the endings Bengali puts on words.
@pytest.mark.parametrize('said', ['আধার', 'ওটিপি', 'ও টি পি', 'প্যান কার্ড', 'অ্যাকাউন্ট নম্বর', 'খাতা নম্বর', 'পাসওয়ার্ড', 'পিন কোড', 'জিমেইল', 'অ্যাট দ্য রেট',
                                  'আত্মহত্যা', 'ব্যভিচার', 'ধর্ষণের', 'রেপ', 'খুন', 'হত্যা', 'বিজেপি', 'কংগ্রেস', 'মোদীর', 'যোগী', 'নির্বাচনে', 'ভোট', 'মন্দিরে',
                                  'ভগবান', 'পাকিস্তান', 'হিন্দুদের', 'তালাক', 'ডিভোর্স', 'মদ', 'মদের', 'শরাব', 'গালি'])
def test_sensitive_subjects_and_personal_details_are_left_out(said):
    assert harvest.good(make(FIRST, f'{SECOND} {said}'), False) == 'sensitive'


# বাঙ্গালি holds গালি, এখুনি holds খুন, and মদত begins like মদ.
@pytest.mark.parametrize('said', ['বাঙ্গালি', 'এখুনি', 'মদত', 'আমদানি', 'আঁধার'])
def test_a_word_that_only_looks_sensitive_stays(said):
    assert harvest.good(make(FIRST, f'{SECOND} {said}'), False) == ''


@pytest.mark.parametrize('said', ['নয় আট তিন শূন্য দুই', 'ডাবল পাঁচ, ছয়, সাত। চার', 'নাইন এইট থ্রি জিরো টু', '৯৮৩০২', 'এক ৯৮৩০ দুই', '98302'])
def test_a_spelled_out_number_is_left_out(said):
    assert harvest.good(make(FIRST, f'{SECOND} {said}'), False) == 'spells out a number'


def test_a_year_or_a_few_numbers_stay():
    assert harvest.good(make(FIRST, f'{SECOND} ২০২৪ সালে দুই তিন'), False) == ''


@pytest.mark.parametrize('last', ['এবং', 'যে', 'কিন্তু,', 'খুব', 'আমরা'])
def test_an_opening_does_not_end_on_a_dangling_word(last):
    r = make(FIRST, f'{SECOND} {last}', SECOND)
    assert len(harvest.excerpt(r, 11).segments) == 1


def test_common_words_come_from_the_packs_most_frequent_first(tmp_path, monkeypatch):
    forbid(monkeypatch)
    for n, lines in enumerate([['= 0 | 1 | বাড়ি যা\u09df, বাড়ি। | | | ', '= 1 | 2 | A: বাড়ি যায় র\u200d্যাব 12 | A: | | '], ['@ প্রশ্ন | ', '= 0 | 1 | B: বাড়ি-ঘর ৫ | B: | | ']]):
        with zipfile.ZipFile(tmp_path / f'{n}.zip', 'w') as z: z.writestr('clips.txt', '# x | 1 | Food | Kolkata | Woman | 9\n' + '\n'.join(lines) + '\n')
    out = tmp_path / 'common.txt'
    run(monkeypatch, 'common', out, tmp_path / '0.zip', tmp_path / '1.zip')
    # As Content.words splits them: punctuation and Latin digits end a word, a joiner inside one is passed over.
    assert out.read_text(encoding='utf8') == unicodedata.normalize('NFC', 'বাড়ি\nযায়\nঘর\nর্যাব\n৫\n')


def test_retext_leaves_a_bengali_pack_alone(tmp_path):
    path = tmp_path / 'p.zip'
    with zipfile.ZipFile(path, 'w') as z:
        z.writestr('pack.json', '{"version": 1}'); z.writestr('clips.txt', f'# x | 1 | Food | Kolkata | Woman | 9\n= 0 | 1 | {FIRST} |  | | \n')
    before = path.read_bytes()
    harvest.retext([str(path)], None)
    assert path.read_bytes() == before


def test_choose_passes_over_bengali_since_its_checks_read_urdu(tmp_path, monkeypatch, capsys):
    (tmp_path / 'one.opus').write_bytes(b'sound')
    (tmp_path / 'found.jsonl').write_text(json.dumps({'id': 'one', 'metas': [meta()]}) + '\n', encoding='utf8')
    monkeypatch.setattr(choose.devanagari, 'load', lambda path: None)
    monkeypatch.setattr(sys, 'argv', ['choose.py', str(tmp_path / 'packs'), str(tmp_path), '--model', 'm', '--list', str(tmp_path / 'picks.tsv')])
    choose.main()
    assert "0 to choose from, 0.0 hours; passed over {'Bengali': 1}" in capsys.readouterr().out


# The sound keeps what cleaning takes out of the text: Latin words, glosses and lines of figures.
@pytest.mark.parametrize('said', ['আমার OTP বলো', 'আমার o.t.p. বলো', 'আমার ও.টি.পি বলো', 'আমার password দাও', 'ওই PAN দাও', 'আমার pan card দাও', 'BJP এল', 'আমার gmail দেখো', 'abc@example.com',
                                  'Aadhaar লাগবে', 'account number বলো', 'PIN code বলো', 'দুটো votes পেল', 'OTPটা বলো', 'আমার (ওটিপি) বলো', 'আমার [পাসওয়ার্ড] বলো', 'আমার {PAN} বলো', 'ও\u200cটি\u200cপি'])
def test_sensitive_words_that_cleaning_drops_still_count(said):
    assert harvest.good(make(FIRST, f'{SECOND} {said}'), False) == 'sensitive'


@pytest.mark.parametrize('said', ['frying pan আনো', 'Japan দেখেছি', 'একটা grape খেলাম', '(হাসি) মজা'])
def test_harmless_latin_words_stay(said):
    assert harvest.good(make(FIRST, f'{SECOND} {said}'), False) == ''


@pytest.mark.parametrize('lines', [['98300 12345'], ['nine eight three zero zero'], ['983', '00'], ['98 <noise> 30 (উম) 0'], ['(98300)']])
def test_a_number_in_a_line_that_is_dropped_still_counts(lines):
    assert harvest.good(make(FIRST, SECOND, *lines), False) == 'spells out a number'


def test_the_verbatim_transcript_is_judged_too():
    for said, why in [('OTP', 'sensitive'), ('নয় আট তিন শূন্য দুই', 'spells out a number')]:
        assert harvest.good(make(verbatim=[{'start': 0, 'end': 5, 'text': said}]), False) == why


@pytest.mark.parametrize('said', ['৯৮৩০০১২৩৪৫টা', '৯৮৩০০১২৩৪৫এ', '৭০০০৩২এ', '98300টা', 'নম্বর৯৮৩০০', '৯৮টা ৩০০', '983এ 00', 'nineটা eight three zero two', 'নয় আট তিন শূন্য দুইটা', 'পাঁচটা ছয়টা সাতটা আটটা নয়টা', 'এক দুই তিনের চার পাঁচে'])
def test_a_number_with_an_ending_attached_is_left_out(said):
    assert harvest.good(make(FIRST, f'{SECOND} {said}'), False) == 'spells out a number'


@pytest.mark.parametrize('first', ['Bengali', 'Urdu'])
def test_a_run_with_a_model_takes_no_bengali(tmp_path, monkeypatch, capsys, first):
    class Model:
        def text(self, t): return 'x', 0
    monkeypatch.setattr(harvest.devanagari, 'load', lambda path: Model())
    urdu = meta(language='Urdu', verbatim=[{'start': n * 5.5, 'end': n * 5.5 + 5, 'text': 'یہ صرف ایک بنایا ہوا جملہ ہے جس میں کچھ نہیں'} for n in range(2)])
    one, two = (meta(), urdu) if first == 'Bengali' else (urdu, meta())
    path = pack(tmp_path, monkeypatch, extra=['--model', 'm'], one=one, two=two)
    with zipfile.ZipFile(path) as z:
        info = json.loads(z.read('pack.json')); text = z.read('clips.txt').decode()
    assert info['clips'] == 1 and 'یہ' in text and not harvest.bengali.ANY.search(text)
    assert info['changes'].endswith('Devanagari made by machine.')
    assert "'Bengali': 1" in capsys.readouterr().out


@pytest.mark.parametrize('languages', [('Bengali', 'Urdu'), ('Urdu', 'Bengali')])
def test_a_call_whose_sides_differ_in_language_is_left_out(languages):
    sides = [meta(scenario='Conversation', language=x) for x in languages]
    assert harvest.make(sides, ['a.wav', 'b.wav'], 'one') is None


def test_the_catalog_for_the_app_does_not_list_bengali_packs(tmp_path, capsys):
    for name, said in [('bn', FIRST), ('ur', 'یہ')]:
        with zipfile.ZipFile(tmp_path / f'{name}.zip', 'w') as z:
            z.writestr('pack.json', json.dumps({'id': name, 'title': name, 'version': 1, 'clips': 1, 'minutes': 1}))
            z.writestr('clips.txt', f'# x | 1 | Food | Delhi | Woman | 9\n= 0 | 1 | {said} |  | | \n')
    harvest.catalog(str(tmp_path))
    assert [p['id'] for p in json.loads((tmp_path / 'catalog.json').read_text(encoding='utf8'))['packs']] == ['ur']


def lines_pack(path, *clips):
    """A pack of invented lines; each clip is its district, then what is said."""
    with zipfile.ZipFile(path, 'w') as z:
        z.writestr('clips.txt', ''.join(f'# x{n} | 1 | Food | {district} | Woman | 9\n' + ''.join(f'= 0 | 1 | {t} |  | | \n' for t in said) for n, (district, *said) in enumerate(clips)))
    return path


def test_a_language_folder_is_made_from_bengali_packs(tmp_path, monkeypatch):
    forbid(monkeypatch)
    one = lines_pack(tmp_path / 'one.zip', ('Test Town', 'বাড়ি যায়'), ('Other Town', 'A: বাড়ি'))
    two = lines_pack(tmp_path / 'two.zip', ('Test Town', 'বাড়ি'))
    out = tmp_path / 'bn'
    run(monkeypatch, 'language', out, one, two)
    read = lambda name: (out / name).read_text(encoding='utf8')
    name, url = harvest.CREDITS['indicvoices']
    assert [l for l in read('language.txt').splitlines() if not l.startswith('#')] == [
        'name | Bengali', 'parts | recordings', 'scripts | beng', 'voices | bn-IN', 'places | Test Town | Other Town',
        f'recordings credit | {name}, CC BY 4.0. Shortened, cleaned of noise and compressed. | {url} | https://creativecommons.org/licenses/by/4.0/']
    assert read('common.txt') == unicodedata.normalize('NFC', 'বাড়ি\nযায়\n')
    assert [read(f) for f in ('voices.txt', 'times.txt', 'pace.txt', 'doubts.txt')] == [''] * 4
    assert all(l.startswith('#') for l in read('dictionary/words.tsv').splitlines())


def test_a_second_run_keeps_the_dictionary_written_by_hand(tmp_path, monkeypatch):
    path = lines_pack(tmp_path / 'p.zip', ('Test Town', FIRST))
    out = tmp_path / 'bn'
    run(monkeypatch, 'language', out, path)
    (out / 'dictionary' / 'words.tsv').write_text('written by hand\n', encoding='utf8')
    (out / 'common.txt').unlink()
    run(monkeypatch, 'language', out, path)
    assert (out / 'dictionary' / 'words.tsv').read_text(encoding='utf8') == 'written by hand\n'
    assert (out / 'common.txt').exists()


@pytest.mark.parametrize('packs, why', [([[('Test Town', FIRST)], [('Delhi', 'یہ')]], 'not Bengali'),
                                        ([[('Test Town', FIRST), ('Delhi', 'یہ')]], 'not Bengali'), ([[('Test Town',)]], 'No Bengali words')])
def test_no_language_folder_from_other_packs(tmp_path, monkeypatch, packs, why):
    paths = [lines_pack(tmp_path / f'{n}.zip', *clips) for n, clips in enumerate(packs)]
    out = tmp_path / 'bn'
    with pytest.raises(SystemExit, match=why):
        run(monkeypatch, 'language', out, *paths)
    assert not out.exists()
