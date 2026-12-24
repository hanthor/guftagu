"""python3 -m pytest tools/library   (needs numpy)"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import choose
from harvest import Recording, solid


def rec(*lines, roles=(), gap=1.0):
    seg, at = [], 0.5
    for side, text in lines:
        long = len(text.split()) / 2.5
        seg.append((at, at + long, side, text, ''))
        at += long + gap
    return Recording('r', ['r.opus'], at, seg, 'Daily life', '', 'Uttar Pradesh', 'Lucknow', 'Woman', '18-30', list(roles))


def test_private_people_are_left_out():
    for t in ('میرا نام محمد عاطف ہے', 'میں کاشف عالم بول رہا ہوں', 'میرا نمبر نو آٹھ سات چھ ہے', 'مکان نمبر بارہ میں آئیے', 'ڈاکٹر پروین خان سے بات ہو رہی ہے'):
        assert choose.private(t), t
    for t in ('جی میں دکان سے بول رہا ہوں', 'میرا نام راشد ہے', 'دو ہزار پانچ سو روپے کا ہے', 'آپ کا نام کیا ہے'):
        assert not choose.private(t), t


def test_easy_takes_whole_lines_that_stand_alone():
    r = rec((0, 'جی ہاں مجھے چائے بہت اچھی لگتی ہے'), (0, 'میں روز صبح چائے پیتی ہوں اور پھر کام پر جاتی ہوں'), (0, 'خصوصی منصوبہ بندی ماحولیاتی تحفظ مذاکرات'))
    e = choose.easy(r)
    assert e and e.segments == r.segments[:2] and choose.need(e.segments) <= choose.EASY
    assert choose.easy(rec((0, 'خصوصی منصوبہ بندی ماحولیاتی تحفظ مذاکرات کی اہمیت'), (0, 'نظریاتی اختلافات اور تدریسی حکمت عملی کا جائزہ'))) is None


def test_an_easy_call_has_both_people():
    one = 'جی ہاں ٹھیک ہے میں کل صبح آپ کے گھر آ جاؤں گا آپ وہاں رہیے گا'
    assert choose.easy(rec((0, one), (0, 'اچھا ٹھیک ہے آپ مجھے فون کر دیجیے گا'), roles=('a', 'b'))) is None
    assert choose.easy(rec((0, one), (1, 'اچھا ٹھیک ہے آپ مجھے فون کر دیجیے گا'), roles=('a', 'b')))


def test_solid_drops_what_lies_beyond_a_long_silence():
    r = rec((0, 'ایک دو تین'), (0, 'چار پانچ چھ سات'), gap=9)
    assert solid(r).segments == r.segments[1:]
