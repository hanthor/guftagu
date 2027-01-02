"""python3 -m unittest tools/library/test_review_sheet.py"""
import os, re, sys, tempfile, unittest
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

    def test_every_urdu_and_devanagari_text_of_the_activities_is_in_the_sheet_without_its_wiring(self):
        rows = review_sheet.rows()
        for name in review_sheet.ACTIVITIES:
            got = [r for r in rows if r.file == name]
            text = read(name)
            urdu = [c.strip() for l in text if not l.startswith(('//', '#')) for c in l.split('|') if review_sheet.ARABIC.search(c)]
            hindi = [c.strip() for l in text if not l.startswith(('//', '#')) for c in l.split('|') if review_sheet.DEVANAGARI.search(c)]
            self.assertTrue(urdu, name)
            self.assertEqual(urdu, [r.ur for r in got], name)
            self.assertEqual(hindi, [r.hi for r in got], name)
            # A line with no Urdu (a clip, a picture, a session's numbers, a "situations" line) never gets a row.
            self.assertEqual({n for n, l in enumerate(text, 1) if review_sheet.ARABIC.search(l) and not l.startswith(('//', '#'))},
                             {r.line for r in got}, name)
            for r in got:
                self.assertTrue(r.id, (name, r.line))
                for field in (r.ur, r.hi, r.en):
                    self.assertNotIn('|', field)
                    self.assertFalse(field.startswith(('//', 'http')), (name, r.line))
                self.assertFalse(review_sheet.ARABIC.search(r.en) or review_sheet.DEVANAGARI.search(r.en), (name, r.line))

    def test_every_text_file_is_read_or_left_out_on_purpose(self):
        names = {f'{review_sheet.ACTIVITIES_DIR}/{n}' for n in os.listdir(os.path.join(review_sheet.ROOT, review_sheet.ACTIVITIES_DIR))}
        self.assertEqual(names, {*review_sheet.ACTIVITIES, *review_sheet.NOT_READ})
        self.assertIn(review_sheet.READS, review_sheet.NOT_READ)
        files = {r.file for r in review_sheet.rows()}
        self.assertFalse(files & {*review_sheet.NOT_READ} - {review_sheet.READS})
        # plots.txt and comeback.txt have no Urdu at all, so leaving them out loses nothing.
        for name in review_sheet.NOT_READ[1:]:
            self.assertFalse(any(review_sheet.ARABIC.search(l) for l in read(name)), name)

    def test_lines_of_several_texts_and_texts_without_english_are_read_whole(self):
        rows = [r for r in review_sheet.rows() if r.file.endswith('/when.txt')]
        day = lambda n: [r for r in rows if r.line == n]
        self.assertEqual(['پیر', 'سوموار'], [r.ur for r in day(79)])
        self.assertEqual(['days', 'days #2'], [r.id for r in day(79)])
        self.assertEqual(['Monday', 'Monday'], [r.en for r in day(79)])
        self.assertEqual(['Thursday', 'Thursday'], [r.en for r in day(82)])
        # "کتنے | कितने | kitne | کے | के | ke": the second text has no English, and the first must not take it for its own.
        kitne = [r for r in review_sheet.rows() if r.file.endswith('/questions.txt') and r.hi in ('कितने', 'के')]
        self.assertEqual([('कितने', ''), ('के', '')], [(r.hi, r.en) for r in kitne])

    def test_a_made_up_text_file_is_read_as_the_readers_read_it(self):
        text = ('// a comment | ignored\n\n# one part\nkey | \u0627\u0631\u062f\u0648 | \u0939\u093f\u0902\u0926\u0940 | roman | English\n'
                'where | \u06cc\u0648\u0679\u06cc\u0648\u0628 | \u092f\u0942\u091f\u094d\u092f\u0942\u092c | YouTube | https://x.y/z | free\n'
                'clip | 12 | 34\n'
                '\u0627\u0631\u062f\u0648 | \u0939\u093f\u0902\u0926\u0940 | roman | English | \u0627\u0631\u062f\u0648 | \u0939\u093f\u0902\u0926\u0940 | roman | Again\n'
                '\u0627\u0631\u062f\u0648 | \u0939\u093f\u0902\u0926\u0940 | roman | English | \u0627\u0631\u062f\u0648 | \u0939\u093f\u0902\u0926\u0940 | roman | Again\n')
        with tempfile.TemporaryDirectory() as d:
            path = os.path.join(d, 'made.txt')
            with open(path, 'w', encoding='utf8') as f:
                f.write(text)
            with mock.patch.object(review_sheet, 'ROOT', '/'), mock.patch.object(review_sheet, 'ACTIVITIES', (path,)):
                rows = list(review_sheet.activities())
                page = review_sheet.page(rows, review_sheet.Sheet('t', 'a', 's', 'c', (('all', (path,)),), False))
        self.assertEqual([4, 5, 7, 7, 8, 8], [r.line for r in rows])
        self.assertEqual(['one part / key', 'one part / where', 'one part', 'one part #2', 'one part', 'one part #2'], [r.id for r in rows])
        self.assertEqual(['English', '', 'English', 'Again', 'English', 'Again'], [r.en for r in rows])
        self.assertNotIn('https://x.y/z', page)
        keys = [p.split('"')[0] for p in page.split('<tr data-key="')[1:]]
        self.assertEqual(6, len(set(keys)))

    def test_every_activity_section_is_in_the_filter_with_its_count(self):
        rows = review_sheet.rows()
        page = review_sheet.page(rows)
        for name in review_sheet.ACTIVITIES:
            count = sum(r.file == name for r in rows)
            self.assertGreater(count, 0, name)
            self.assertIn(f'Activity texts: {os.path.basename(name)} ({count})</option>', page)
        self.assertNotIn('<h2>Other</h2>', page)
        self.assertIn(f'All sections ({len(rows)})', page)

    def test_every_top_level_text_of_languages_ur_is_read_or_left_out_on_purpose(self):
        names = {f'{review_sheet.UR_DIR}/{n}' for n in os.listdir(os.path.join(review_sheet.ROOT, review_sheet.UR_DIR)) if n.endswith('.txt')}
        read_here = {review_sheet.URDU, review_sheet.DIALOGUES, review_sheet.STORIES, review_sheet.TALES, review_sheet.BRIDGE,
                     *review_sheet.UR_TEXTS, *review_sheet.UR_LETTERS, review_sheet.HINDI}
        self.assertEqual(names, {*read_here, *review_sheet.NOT_READ_UR})
        self.assertFalse(read_here & {*review_sheet.NOT_READ_UR})
        self.assertFalse({r.file for r in review_sheet.rows()} & {*review_sheet.NOT_READ_UR})

    def test_the_authored_texts_of_languages_ur_are_in_the_sheet_without_corpus_clips_or_wiring(self):
        rows = review_sheet.rows()
        for name in review_sheet.UR_TEXTS:
            got = [r for r in rows if r.file == name]
            self.assertTrue(got, name)
            for r in got:
                self.assertTrue(r.ur, (name, r.line))
                for field in (r.id, r.ur, r.hi, r.en):
                    self.assertNotIn('|', field)
                    self.assertFalse(field.startswith(('//', 'http')), (name, r.line))
                self.assertFalse(review_sheet.ARABIC.search(r.en) or review_sheet.DEVANAGARI.search(r.en), (name, r.line))
        # The mark that starts a line is stripped from its first text, and "@" and "*" stay only where a text has them as its own slot.
        for r in rows:
            if r.file in review_sheet.UR_TEXTS:
                for field in (r.ur, r.hi, r.en):
                    self.assertIsNone(re.match(r'[#=~+?!<>^.-] ', field), (r.file, r.line, field[:20]))
        make = review_sheet.UR_DIR + '/make.txt'
        closing = {n for n, l in enumerate(read(make), 1) if l.startswith('. ')}
        self.assertTrue(closing and closing <= {r.line for r in rows if r.file == make})
        lines = lambda name: [(n, l) for n, l in enumerate(read(name), 1) if l.strip() and not l.startswith('//')]
        for name, skipped in ((review_sheet.UR_DIR + '/books.txt', '@'), (review_sheet.UR_DIR + '/rounds.txt', '@'),
                              (review_sheet.UR_DIR + '/voices.txt', '=#'), (review_sheet.UR_DIR + '/shows.txt', '#')):
            lined = {r.line for r in rows if r.file == name}
            self.assertFalse({n for n, l in lines(name) if l.startswith(skipped)} & lined - {n for n, l in lines(name) if l.startswith('#')}, name)
        # The clip lines of real.txt are cited from the corpus already. Only "=" under "# say" is a proverb.
        real = review_sheet.UR_DIR + '/real.txt'
        block, proverbs, kept = '', set(), {r.line for r in rows if r.file == real}
        for n, l in lines(real):
            if l.startswith('#'): block = l[2:].split('|')[0].strip()
            if l.startswith('=') and block == 'say': proverbs.add(n)
            elif l.startswith(('=', '<')): self.assertNotIn(n, kept, (real, n))
            else: self.assertEqual(review_sheet.ARABIC.search(l) is not None, n in kept, (real, n))
        self.assertTrue(proverbs and proverbs <= kept)
        # Each "?" of voices.txt brings its answers, and each "*" its gloss.
        ask = [r for r in rows if r.file == review_sheet.UR_DIR + '/voices.txt' and ' Answers: ' in r.en]
        self.assertEqual(sum(l.startswith('?') for _, l in lines(review_sheet.UR_DIR + '/voices.txt')), len(ask))
        # A contrast of phonemes.txt has its two sides, and its minimal pairs two texts each.
        pairs = [r for r in rows if r.file == review_sheet.UR_DIR + '/phonemes.txt']
        self.assertEqual(2 * sum(l.startswith(('#', '=')) for _, l in lines(review_sheet.UR_DIR + '/phonemes.txt')), len(pairs))

    def test_letters_and_words_are_read_in_the_order_each_file_gives_them(self):
        rows = review_sheet.rows()
        dev = [r for r in rows if r.file == review_sheet.UR_DIR + '/devanagari.txt']
        script = [r for r in rows if r.file == review_sheet.UR_DIR + '/script.txt']
        self.assertIn(('ک', 'क', 'k'), [(r.ur, r.hi, r.en) for r in dev])
        self.assertIn(('کام', 'काम', 'kaam'), [(r.ur, r.hi, r.en) for r in dev])
        self.assertIn(('آپ', 'आप', 'aap'), [(r.ur, r.hi, r.en) for r in script])
        self.assertTrue(all(review_sheet.ARABIC.search(r.ur) and review_sheet.DEVANAGARI.search(r.hi) for r in dev + script))
        for name, found in ((review_sheet.UR_DIR + '/devanagari.txt', dev), (review_sheet.UR_DIR + '/script.txt', script)):
            cells = sum(len(l.split(' | ')) for l in read(name) if l.strip() and not l.startswith('#'))
            self.assertEqual(cells, len(found), name)
        hindi = [r for r in rows if r.file == review_sheet.HINDI]
        self.assertEqual(sum(1 for l in read(review_sheet.HINDI) if l.strip() and not l.startswith('#')), len(hindi))
        self.assertTrue(all(not r.ur and review_sheet.DEVANAGARI.search(r.hi) and r.en == '' and r.id for r in hindi))

    def test_a_made_up_real_text_leaves_out_the_clips(self):
        text = ('# talk | greet\n> \u0633\u0644\u0627\u0645 | \u0938\u0932\u093e\u092e | salaam | Hello\n'
                '= xabc | 1.0 | 2.0 | delhi | \u0627\u0686\u06be\u0627 | \u0905\u091a\u094d\u091b\u093e | achha | Good\n'
                '< 3.0 | 4.0 | \u0679\u06be\u06cc\u06a9 | \u0920\u0940\u0915 | theek | Fine\n'
                '# say | river\n= \u0646\u06cc\u06a9\u06cc | \u0928\u0947\u0915\u0940 | neki | A good turn\n')
        with tempfile.TemporaryDirectory() as d:
            path = os.path.join(d, 'real.txt')
            with open(path, 'w', encoding='utf8') as f:
                f.write(text)
            with mock.patch.object(review_sheet, 'ROOT', '/'):
                rows = list(review_sheet.authored(path))
        self.assertEqual([(2, 'talk / greet'), (6, 'say / river')], [(r.line, r.id) for r in rows])
        self.assertEqual(['Hello', 'A good turn'], [r.en for r in rows])

    def test_every_language_section_is_in_the_filter_with_its_count(self):
        rows = review_sheet.rows()
        page = review_sheet.page(rows)
        for name in (*review_sheet.UR_TEXTS, *review_sheet.UR_LETTERS, review_sheet.HINDI):
            count = sum(r.file == name for r in rows)
            self.assertGreater(count, 0, name)
            self.assertIn(f'Lessons and phrases: {os.path.basename(name)} ({count})</option>', page)
        self.assertNotIn('<h2>Other</h2>', page)
        self.assertEqual(len(rows), sum(len([r for r in rows if r.file in files]) for _, files in review_sheet.SECTIONS))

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
