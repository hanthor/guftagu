"""python3 -m unittest tools/library/test_urdu_check.py"""
import os, sys, unittest
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import urdu_check


class UrduCheck(unittest.TestCase):
    def test_good_lines_pass(self):
        good = ['# text', '', 't01 | آپ {رہا/رہی} ہیں؟ | आप {रहा/रही} हैं?', '%d of %d | نمبر %d، کل %d | नंबर %d, कुल %d',
                'In this mix | «یاد» 100% | “याद” 100%',
                'A dot below | ड کے نیچے نقطہ | ड के नीचे ھ', 'Urdu | اردو | اردو']
        self.assertEqual([], urdu_check.check(good))

    def test_each_broken_line_is_listed(self):
        for line in ('a | ب', 'a | ب | ब | ब', 'a |  | ब', 'a | बा | ब', 'a | ب | ب',
                     'a | {رہا/رہی | {रहा/रही}', 'a | رہا} | रहा', 'a | {رہا} | {रहा}', 'a | {رہا/} | {रहा/रही}',
                     'a | {رہا/رہی} | रहा', '%d a | %d دن | दिन', '%s %d | %s ا %d | %d अ %s', '%d days | دن | दिन'):
            found = urdu_check.check(['# x', line])
            self.assertEqual([2], sorted({n for n, _, _ in found}), line)

    def test_a_second_line_for_the_same_text_is_listed(self):
        self.assertEqual([3], [n for n, _, _ in urdu_check.check(['a | ب | ब', 'b | ب | ब', 'a | پ | प'])])

    def test_the_app_texts_are_clean(self):
        with open(urdu_check.TEXTS, encoding='utf8') as f:
            self.assertEqual([], urdu_check.check(f))


if __name__ == '__main__':
    unittest.main()
