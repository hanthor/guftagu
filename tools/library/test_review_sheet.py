"""python3 -m unittest tools/library/test_review_sheet.py"""
import os, sys, tempfile, unittest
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

    def test_text_is_escaped(self):
        row = review_sheet.Row('a"<.txt', 1, '<id>', '<b>&', '"x"', '</textarea><script>')
        page = review_sheet.page([row])
        for raw in ('a"<.txt', '<id>', '<b>&', '</textarea><script>'):
            self.assertNotIn(raw, page)
        self.assertIn('&lt;b&gt;&amp;', page)

    def test_the_command_writes_the_sheet(self):
        with tempfile.TemporaryDirectory() as d:
            out = os.path.join(d, 'sheet.html')
            review_sheet.main([out])
            with open(out, encoding='utf8') as f:
                page = f.read()
        self.assertEqual(len(review_sheet.rows()), page.count('<tr data-key='))
        self.assertEqual(len(review_sheet.rows()), len({p.split('"')[0] for p in page.split('<tr data-key="')[1:]}))
        self.assertIn('<meta charset="utf-8">', page)


if __name__ == '__main__':
    unittest.main()
