import os, re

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
    assert 0 < len(own) < 200
