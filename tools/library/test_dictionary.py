import os, re

import pytest

import dictionary as d

FILE = os.path.join(d.ASSETS, 'dictionary/words.tsv')
BOOK = d.Book(FILE)


def meaning(u, h):
    r = BOOK.find(d.ur_key(u), d.hi_key(h))
    return r and (r[0][1], ' '.join(r[0][3][r[1]][1:]))


def test_every_row_is_whole():
    ids = set()
    for l in open(FILE, encoding='utf8'):
        if l[0] == '#': continue
        c = l.rstrip('\n').split('\t')
        assert len(c) == 6 and c[1], l
        assert all(p.count('~') == 2 and p.split('~')[0].count('#') >= 1 for p in c[3].split('|')), l
        assert not re.search('[يك]', c[0]), l
        ids.add(c[1])
    assert len(ids) > 10000


def test_the_licence_is_in_the_file():
    assert 'CC BY-SA 4.0' in open(FILE, encoding='utf8').readline()
    assert 'Wiktionary' in open(os.path.join(os.path.dirname(FILE), 'LICENSE.txt'), encoding='utf8').read()


def test_forms_lead_to_their_word():
    assert meaning('لڑکیوں', 'लड़कियों')[0] == 'लड़की'
    assert meaning('جائیں گے', 'जाएंगे')[0] == 'जाना'
    assert meaning('خوشیاں', 'ख़ुशियाँ')[0] == 'ख़ुशी'


def test_two_scripts_tell_words_apart():
    assert 'mango' in meaning('آم', 'आम')[1]
    assert 'common' in meaning('عام', 'आम')[1]


def test_words_chosen_by_hand():
    assert meaning('اس کی', 'इसकी')[1].startswith('his, her')
    assert meaning('تر', 'तर')[0] == 'तर'
    assert meaning('سر', 'सर')[1].startswith('sir')
    assert meaning('ماشاء', 'माशा')[1] == 'mashallah'


def test_rude_meanings_are_labelled():
    for row in BOOK.rows:
        for kind, *senses in row[3]:
            for s in senses: assert s.startswith('[') or not d.RUDE.search(s), row


def test_own_entries_are_few_and_marked():
    own = [r for r in BOOK.rows if r[3][0][0][0] == '*']
    assert len(own) < 480     # none once a fluent speaker has checked them all


def test_the_apps_own_texts_are_covered(tmp_path):
    """Whoever taps a word in a story should find it. What is left in the longer stories is names."""
    texts = d.texts(str(tmp_path))
    assert set(texts) == set(d.OWN)
    for name, words in texts.items():
        found = sum(n for w, n in words.items() if BOOK.find(*w)) / sum(words.values())
        assert found >= (.97 if name == 'tales' else .99), (name, found, [w for w in words if not BOOK.find(*w)])


def test_words_of_the_stories_mean_what_they_mean_there():
    for u, h, head, english in (('ٹھیلے', 'ठेले', 'ठेला', 'cart'), ('چھاتے', 'छाते', 'छाता', 'umbrella'), ('چارہ', 'चारा', 'चारा', 'fodder'), ('غائب', 'ग़ायब', 'ग़ायब', 'gone'), ('گلابی', 'गुलाबी', 'गुलाबी', 'pink'),
                                ('شاہی', 'शाही', 'शाही', 'royal'), ('ٹوٹی', 'टूटी', 'टूटना', 'break'), ('چڑیاں', 'चिड़ियाँ', 'चिड़िया', 'bird'), ('رائے', 'राय', 'राय', 'opinion'), ('کس نے', 'किसने', 'कौन', 'who')):
        got = meaning(u, h); assert got[0] == head and english in got[1], (h, got)


def test_headwords_are_written_with_their_hamza():
    heads = {r[1]: r[0] for r in BOOK.rows}
    assert heads['ड्राइवर'] == 'ڈرائیور' and heads['लाइन'] == 'لائن'


def test_a_verb_of_our_own_has_its_forms():
    ur, hi = d.conjugate('منڈرانا', 'मंडराना')
    assert 'मंडराता' in hi and 'मंडराए' in hi and 'منڈراتا' in ur
    assert meaning('منڈراتے', 'मंडराते')[0] == 'मंडराना'


def test_only_checked_entries_of_our_own_lose_their_mark(tmp_path, monkeypatch):
    (tmp_path / 'dictionary.txt').write_text('loan | کیش | कैश | cash\nloan | ڈیل | डील | deal | checked\n'
                                             'gap | دھم | धम | intj | thud\ngap | مو | मू | intj | moo | checked\n', encoding='utf8')
    monkeypatch.setattr(d, 'HERE', str(tmp_path))
    chosen = d.choices(); entries = []
    d.add_ours(entries, {}, chosen)
    best = d.weigh(entries, {})[1]
    d.write(entries, best, {}, chosen, {}, str(tmp_path / 'words.tsv'))
    got = {r[1]: (r[3][0][0], r[3][0][1]) for r in d.Book(str(tmp_path / 'words.tsv')).rows}
    assert got == {'कैश': ('*loan', 'cash'), 'डील': ('loan', 'deal'), 'धम': ('*intj', 'thud'), 'मू': ('intj', 'moo')}


def test_a_mistyped_mark_stops_the_build(tmp_path):
    for row in (['کیش', 'कैश', 'cash', 'cheked'], ['کیش', 'कैश', 'cash', 'checked', 'checked']):
        with pytest.raises(SystemExit):
            d.add_ours([], {}, {**{k: [] for k in ('drop', 'mean', 'not', 'form', 'gap')}, 'loan': [row]})


def sheet_examples(tmp_path, rows, said):
    """The examples export-ours finds for these rows of words.tsv among these (Urdu, Devanagari) lines, by headword."""
    words = tmp_path / 'words.tsv'
    words.write_text('# t\n' + ''.join(f'{u}\t{h}\t\t{kind}#x~{hi}~{ur}\t\t\n' for u, h, kind, hi, ur in rows), encoding='utf8')
    (tmp_path / 'pack').mkdir()
    (tmp_path / 'pack/clips.txt').write_text(''.join(f'= a.opus | en | {u} | {h}\n' for u, h in said), encoding='utf8')
    d.export_ours(words, tmp_path / 'sheet.tsv', tmp_path)
    got = (l.split('\t') for l in (tmp_path / 'sheet.tsv').read_text(encoding='utf8').splitlines()[2:])
    return {c[1]: [x.split(' / ')[0] for x in c[6:] if x] for c in got}


def test_the_review_sheet_shows_two_sentences_from_the_recordings(tmp_path):
    got = sheet_examples(tmp_path, [('آرڈر', 'ऑर्डर', '*loan', 'ऑर्डर आर्डर', '')], [
        ('میرا آرڈر ابھی تک نہیں آیا', 'मेरा आर्डर अभी तक नहीं आया'), ('آرڈر کر دو ذرا', 'ऑर्डर कर दो ज़रा'),
        ('یہ آرڈر میرا نہیں ہے بھائی', 'यह ऑर्डर मेरा नहीं है भाई'), ('کچھ اور بات', 'कुछ और बात')])
    assert got == {'ऑर्डर': ['ऑर्डर कर दो ज़रा', 'मेरा आर्डर अभी तक नहीं आया']}


def test_an_example_is_not_another_word_that_sounds_the_same(tmp_path):
    rows = [('سہی', 'सही', '*part', '', ''), ('صحیح', 'सही', 'adj', '', ''),
            ('کہلانا', 'कहलाना', '*v', 'कहलाते', 'کہلاتے'), ('کھلانا', 'खिलाना', 'v', '', 'کھلاتے'),
            ('دہاڑنا', 'दहाड़ना', '*v', 'दहाड़', 'دہاڑ')]
    got = sheet_examples(tmp_path, rows, [
        ('نہیں صحیح ہے بس', 'नहीं सही है बस'), ('آپ آئیں تو سہی', 'आप आएं तो सही'),
        ('ڈبل کا میٹھا کھلاتے ہیں', 'डबल का मीठा कहलाते हैं'), ('بہت دھوم دھاڑ ہوتی ہے', 'बहुत धूम दहाड़ होती है')])
    assert got == {'सही': ['आप आएं तो सही'], 'कहलाना': [], 'दहाड़ना': []}


def test_an_example_may_spell_the_urdu_a_little_differently(tmp_path):
    rows = [('بلیو', 'ब्लू', '*adj', '', ''), ('فیس بک', 'फ़ेसबुक', '*name', '', '')]
    got = sheet_examples(tmp_path, rows, [
        ('بلو والا ہی دینا', 'ब्लू वाला ही देना'), ('مجھے تو بلیو چاہیے تھا بھائی', 'मुझे तो ब्लू चाहिए था भाई'), ('وہ فیس بک پر ہے', 'वह फ़ेसबुक पर है')])
    assert got == {'ब्लू': ['मुझे तो ब्लू चाहिए था भाई', 'ब्लू वाला ही देना'], 'फ़ेसबुक': ['वह फ़ेसबुक पर है']}   # the exact spelling first


def test_no_example_where_the_spellings_cannot_tell_the_words_apart(tmp_path):
    rows = [('کٹی', 'कट्टी', '*intj', 'किटी', ''), ('کٹی', 'कटी', 'adj', '', ''),
            ('بھلا', 'भला', '*part', '', ''), ('بھلا', 'भला', 'n', '', ''),
            ('حمل', 'हमल', '*n', '', ''), ('شوز', 'शोज़', '*n', '', '')]
    got = sheet_examples(tmp_path, rows, [
        ('آپ کٹی پارٹیز کر سکتے ہیں', 'आप किटी पार्टीज़ कर सकते हैं'), ('لوگوں کا بھلا کر سکتے ہیں', 'लोगों का भला कर सकते हैं'),
        ('ریاستی نقل و حمل کا معیار', 'रियासती नक़्ल व हमल का मेयार'), ('سینڈل یا شوز یا چپل', 'सैंडल या शोज़ या चप्पल'),
        ('اس کے ساتھ شوز بھی ہوتے ہیں', 'उसके साथ शोज़ भी होते हैं')])
    assert got == {'कट्टी': [], 'भला': [], 'हमल': [], 'शोज़': ['उसके साथ शोज़ भी होते हैं']}


def test_an_approved_entry_stays_checked_at_the_next_build(tmp_path, monkeypatch):
    for name, path in (('words.tsv', FILE), ('dictionary.txt', os.path.join(d.HERE, 'dictionary.txt'))):
        (tmp_path / name).write_text(open(path, encoding='utf8').read(), encoding='utf8')
    monkeypatch.setattr(d, 'HERE', str(tmp_path))
    d.export_ours(tmp_path / 'words.tsv', tmp_path / 'sheet.tsv')
    sheet = (tmp_path / 'sheet.tsv').read_text(encoding='utf8').splitlines()
    for i in range(1, len(sheet)):
        c = sheet[i].split('\t'); c[4] = 'ok'; sheet[i] = '\t'.join(c)
    (tmp_path / 'sheet.tsv').write_text('\n'.join(sheet) + '\n', encoding='utf8')
    d.import_ours(tmp_path / 'words.tsv', tmp_path / 'sheet.tsv')
    assert not any(r[3][0][0][0] == '*' for r in d.Book(tmp_path / 'words.tsv').rows)
    chosen = d.choices()
    assert [r for r in chosen['loan'] + chosen['gap'] if r[-1] != 'checked'] == []
