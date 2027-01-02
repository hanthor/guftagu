"""python3 -m unittest tools/library/test_review_sheet.py"""
import os, sys, tempfile, unittest
from unittest import mock
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import review_sheet


def read(name):
    with open(os.path.join(review_sheet.ROOT, name), encoding='utf8') as f:
        return f.read().split('\n')


class ReviewSheet(unittest.TestCase):
    def test_every_text_on_screen_is_in_the_sheet(self):
        wanted = [(n, [x.strip() for x in l.split('|')]) for n, l in enumerate(read(review_sheet.URDU), 1)
                  if l.strip() and not l.startswith('#')]
        got = {r.line: r for r in review_sheet.rows() if r.file == review_sheet.URDU}
        self.assertEqual([n for n, _ in wanted], sorted(got))
        for n, (key, ur, hi) in wanted:
            self.assertEqual((key, ur, hi), (got[n].id, got[n].ur, got[n].hi))

    def test_every_urdu_and_devanagari_line_of_the_talks_and_stories_is_in_the_sheet(self):
        rows = review_sheet.rows()
        for name in (review_sheet.DIALOGUES, review_sheet.STORIES, review_sheet.TALES):
            got = {r.line for r in rows if r.file == name}
            # "?" in a dialogue is a goal in English and "@" in a tale is a credit; neither has a line to read.
            skip = ('@', '?') if name == review_sheet.DIALOGUES else ('@',)
            wanted = {n for n, l in enumerate(read(name), 1) if l.strip() and not l.startswith(skip)}
            self.assertTrue(wanted)
            self.assertEqual(wanted, got, name)

    def test_the_title_sample_is_200_spread_out_and_the_same_each_run(self):
        titles = lambda: [r.line for r in review_sheet.rows() if r.file == review_sheet.TITLES]
        first = titles()
        self.assertEqual(first, titles())
        self.assertEqual(200, len(set(first)))
        total = len(read(review_sheet.TITLES))
        self.assertLess(first[0], total // 100)
        self.assertGreater(first[-1], total - total // 100)

    def test_every_line_of_the_bridge_stories_is_in_the_sheet(self):
        got = {r.line for r in review_sheet.rows() if r.file == review_sheet.BRIDGE}
        wanted = {n for n, l in enumerate(read(review_sheet.BRIDGE), 1) if l.strip()}
        self.assertTrue(wanted)
        self.assertEqual(wanted, got)

    def test_every_reading_is_in_the_sheet_without_its_wiring(self):
        got = {r.line: r for r in review_sheet.rows() if r.file == review_sheet.READS}
        wanted = {n: l for n, l in enumerate(read(review_sheet.READS), 1)
                  if l.strip() and not l.startswith(('//', '# piece', 'about |'))}
        self.assertEqual(sorted(wanted), sorted(got))
        for n, r in got.items():
            self.assertTrue(r.ur and r.hi and r.en, n)
            self.assertNotIn('|', r.ur + r.hi + r.en)
            self.assertFalse(r.ur.startswith(('about', 'title', 'from')))
        self.assertEqual(54, len({r.id for r in got.values()}))

    def test_the_sheet_has_a_filter_with_a_count_per_section(self):
        rows = review_sheet.rows()
        page = review_sheet.page(rows)
        self.assertIn('<select id="section">', page)
        for heading, files in review_sheet.SECTIONS:
            self.assertIn(f'{heading} ({sum(r.file in files for r in rows)})</option>', page)
        self.assertEqual(len(review_sheet.SECTIONS), page.count('<section data-section='))

    def test_keys_are_unique_across_the_whole_sheet(self):
        rows = review_sheet.rows()
        page = review_sheet.page(rows)
        keys = [p.split('"')[0] for p in page.split('<tr data-key="')[1:]]
        self.assertEqual(len(rows), len(set(keys)))

    def test_text_is_escaped(self):
        row = review_sheet.Row('a"<.txt', 1, '<id>', '<b>&', '"x"', '</textarea><script>')
        page = review_sheet.page([row])
        for raw in ('a"<.txt', '<id>', '<b>&', '</textarea><script>'):
            self.assertNotIn(raw, page)
        self.assertIn('&lt;b&gt;&amp;', page)
        odd = review_sheet.page([row], review_sheet.Sheet('t', 'a', 's', 'c', (('<h&>', ('a"<.txt',)),), False))
        self.assertNotIn('<h&>', odd)
        self.assertIn('&lt;h&amp;&gt; (1)</option>', odd)

    def test_the_command_writes_the_sheet(self):
        with tempfile.TemporaryDirectory() as d:
            out = os.path.join(d, 'sheet.html')
            review_sheet.main([out])
            with open(out, encoding='utf8') as f:
                page = f.read()
        self.assertEqual(len(review_sheet.rows()), page.count('<tr data-key='))
        self.assertEqual(len(review_sheet.rows()), len({p.split('"')[0] for p in page.split('<tr data-key="')[1:]}))
        self.assertIn('<meta charset="utf-8">', page)


class DictionarySheet(unittest.TestCase):
    def own(self):
        """line number -> fields, for every loan and gap line of dictionary.txt."""
        return {n: [x.strip() for x in l.split('|')] for n, l in enumerate(read(review_sheet.OWN), 1)
                if l.startswith(('loan', 'gap'))}

    def test_every_unchecked_entry_of_our_own_is_in_the_sheet(self):
        wanted = {n: c for n, c in self.own().items() if c[-1] != 'checked'}
        got = {r.line: r for r in review_sheet.dictionary_rows() if r.file == review_sheet.OWN}
        self.assertEqual(sorted(wanted), sorted(got))
        for n, c in wanted.items():
            self.assertEqual((c[0], c[1], c[2]), (got[n].id, got[n].ur, got[n].hi))
            self.assertEqual(c[3] if c[0] == 'loan' else f'{c[4]} (part of speech: {c[3]})', got[n].en)

    def test_a_checked_entry_is_left_out(self):
        text = ('# loan | a comment\nloan | کیش | कैश | cash\nloan | ڈیل | डील | deal | checked\n'
                'gap | دھم | धम | intj | thud\ngap | مو | मू | intj | moo | checked\n')
        with tempfile.TemporaryDirectory() as d:
            path = os.path.join(d, 'dictionary.txt')
            with open(path, 'w', encoding='utf8') as f:
                f.write(text)
            with mock.patch.object(review_sheet, 'OWN', path):
                self.assertEqual([(2, 'कैश'), (4, 'धम')], [(r.line, r.hi) for r in review_sheet.own_entries()])

    def test_the_sample_of_common_words_is_200_readable_and_the_same_each_run(self):
        sample = lambda: [r for r in review_sheet.dictionary_rows() if r.file == review_sheet.WORDS]
        first = sample()
        self.assertEqual(first, sample())
        self.assertEqual(200, len({r.line for r in first}))
        data = [n for n, l in enumerate(read(review_sheet.WORDS), 1) if l and not l.startswith('#')]
        self.assertLessEqual(max(r.line for r in first), data[999])
        lines = read(review_sheet.WORDS)
        for r in first:
            ur, hi, _, parts = lines[r.line - 1].split('\t')[:4]
            self.assertEqual((ur, hi), (r.ur, r.hi))
            self.assertNotIn('*', parts)
            self.assertTrue(r.en)
            for mark in '~#|[]':
                self.assertNotIn(mark, r.en)

    def test_meanings_are_written_to_be_read(self):
        self.assertEqual('n m: cart; (old) wagon / v: to push',
                         review_sheet.readable([['n m', 'cart', '[old]wagon'], ['v', 'to push']]))

    def test_the_command_writes_a_sheet_of_its_own(self):
        with tempfile.TemporaryDirectory() as d:
            out = os.path.join(d, 'sheet.html')
            review_sheet.main(['--dictionary', out])
            with open(out, encoding='utf8') as f:
                page = f.read()
        self.assertEqual(len(review_sheet.dictionary_rows()), page.count('<tr data-key='))
        for text in ('<title>Guftagu: dictionary reading sheet</title>', "'guftagu-dictionary-review'",
                     "'guftagu-dictionary-corrections.csv'", 'meaning right for the word as people say it', "'meaning'"):
            self.assertIn(text, page)
        self.assertNotIn("'guftagu-review'", page)
        self.assertNotIn("'guftagu-corrections.csv'", page)

    def test_a_mark_does_not_move_to_a_changed_meaning(self):
        key = lambda en: review_sheet.dictionary_page([review_sheet.Row(review_sheet.OWN, 1, 'loan', 'a', 'b', en)]).split('data-key="')[1].split('"')[0]
        self.assertNotEqual(key('cash'), key('cache'))

    def test_the_default_sheet_is_as_it_was(self):
        self.assertFalse({review_sheet.OWN, review_sheet.WORDS} & {r.file for r in review_sheet.rows()})
        page = review_sheet.page(review_sheet.rows())
        for text in ('<title>Guftagu: Urdu and Hindi reading sheet</title>', "const STORE = 'guftagu-review',",
                     "a.download = 'guftagu-corrections.csv';", 'Tick <b>OK</b> if a row reads well.',
                     "[['file', 'line', 'id', 'ok', 'urdu', 'devanagari', 'correction', 'note']]"):
            self.assertIn(text, page)
        for mark in ('class="en"', "text('en')"):
            self.assertNotIn(mark, page)


if __name__ == '__main__':
    unittest.main()
