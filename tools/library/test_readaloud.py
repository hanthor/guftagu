import readaloud as r

TALK = 'تو میں کہہ رہا تھا کہ مطلب ہم لوگ وہاں جاتے تھے تو وہ وہ بولے ہاں آ جائیے بس پھر ہم بیٹھ گئے جی'
READ = 'سفر کے دوران مختلف ثقافتی پہلوؤں پر توجہ دینا ایک اہم عمل ہے جس سے بہترین تجربات حاصل ہوتے ہیں اور نہ صرف صلاحیت'


def clip(id, text, times=4, pace=2.2, roles='', seconds=None):
    n = len(text.split()) / pace
    lines = [f'= {i * n:.2f} | {i * n + n:.2f} | {text} | - | | ' for i in range(times)]
    return '\n'.join([f'# {id} | 3 | Travel | Lucknow | Man, 18-30 | {seconds or times * n:.1f}{roles}'] + lines)


def test_reading_stands_out_from_talk():
    text = '\n'.join([clip(f't{i}', TALK) for i in range(30)] + [clip('read', READ), clip('fast', READ, pace=4), clip('short', READ, 1, seconds=10), clip('call', READ, roles=' | First | Second')])
    rows = r.judge(r.clips('lucknow', text))
    assert [x[1].id for x in rows if r.doubtful(x)] == ['read']
    assert not {'short', 'call'} & {x[1].id for x in rows}, 'not judged at all'


def test_tidied_transcripts_are_left_alone():
    assert r.judge(r.clips('lucknow-hindi-v2', clip('a', READ))) == []


def test_meant_repeats_are_no_slip():
    assert r.restarts('دھیرے دھیرے کبھی کبھی سب ہو گیا'.split()) == 0
    assert r.restarts('میں میں گیا تھا وہاں پر وہاں پر'.split()) == 2
    assert r.fillers('ٹھیک ہے تو چلیں'.split()) == 2
