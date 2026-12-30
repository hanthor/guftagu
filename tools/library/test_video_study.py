import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import video_study


SAMPLE_SRT = """1
00:00:01,000 --> 00:00:04,000
नमस्ते दोस्त, आप कैसे हैं?

2
00:00:04,500 --> 00:00:06,000
आज हमने एक बहुत बड़ी समस्या हल करके सबको प्रसन्न कर दिया।

3
00:00:07,000 --> 00:00:10,500
अब हमें घर जाना चाहिए।
"""

SAMPLE_VTT = """WEBVTT

NOTE header comment

00:00:01.000 --> 00:00:03.500
<i>यह एक मिसाल है।</i>

00:00:04.000 --> 00:00:06.500
आपका बहुत-बहुत धन्यवाद।
"""

SAMPLE_WHISPER = json.dumps({
    'segments': [
        {'start': 0.5, 'end': 3.2, 'text': 'یہ ایک مثال ہے'},
        {'start': 3.5, 'end': 6.0, 'text': 'برائے مہربانی انتظار کیجیے'},
    ]
})


def test_parsers_handle_srt_vtt_and_whisper_json():
    srt_cues = video_study.parse_srt(SAMPLE_SRT)
    assert len(srt_cues) == 3
    assert srt_cues[0]['from'] == 1.0 and srt_cues[0]['to'] == 4.0
    assert 'नमस्ते' in srt_cues[0]['text']

    vtt_cues = video_study.parse_vtt(SAMPLE_VTT)
    assert len(vtt_cues) == 2
    assert '<i>' not in vtt_cues[0]['text']
    assert vtt_cues[1]['text'] == 'आपका बहुत-बहुत धन्यवाद।'

    wh_cues = video_study.parse_whisper_json(SAMPLE_WHISPER)
    assert len(wh_cues) == 2
    assert wh_cues[0]['from'] == 0.5 and wh_cues[1]['to'] == 6.0


def test_detectors_find_problem_words_fast_register_and_grammar():
    common = video_study.load_common('ur')
    cues = video_study.parse_srt(SAMPLE_SRT)
    words = video_study.detect_problem_words(cues, common)
    assert len(words) > 0
    assert all(w['ur'] and w['hi'] and w['ro'] for w in words)

    spots = video_study.detect_tricky_spots(cues, fast_wps=4.0)
    kinds = {s['kind'] for s in spots}
    assert 'fast' in kinds, f'Expected fast spot in {spots}'
    assert 'grammar' in kinds, f'Expected grammar spot in {spots}'

    # Register check on a slower cue with high-register marker
    reg_cues = [{'from': 1.0, 'to': 5.0, 'text': 'आपका हार्दिक स्वागत है और धन्यवाद।'}]
    reg_spots = video_study.detect_tricky_spots(reg_cues, fast_wps=10.0)
    assert any(s['kind'] == 'register' for s in reg_spots)


def test_draft_and_validate_round_trip():
    common = video_study.load_common('ur')
    cues = video_study.parse_srt(SAMPLE_SRT)
    url = 'https://www.youtube.com/watch?v=Rl_7Mc_i5rM'
    text = video_study.draft_block('demo_guide', url, cues, common, title='Demo', reviewer='Tester, 2026-12-25')
    assert '# demo_guide |' in text
    assert '\n= ' in text
    assert '\n* ' in text
    assert '\n@ ' in text
    finished = text.replace('(TODO: English)', 'English')
    errs = video_study.validate_text(finished, allowed_videos={'Rl_7Mc_i5rM'})
    assert errs == [], f'Draft failed validation: {errs}'


def test_validate_rejects_unreviewed_drafts():
    cues = video_study.parse_srt(SAMPLE_SRT)
    url = 'https://www.youtube.com/watch?v=Rl_7Mc_i5rM'
    draft = video_study.draft_block('demo_guide', url, cues, video_study.load_common('ur'))
    errs = video_study.validate_text(draft)
    assert any('TODO' in e for e in errs)
    assert any('name, YYYY-MM-DD' in e for e in errs)
    base = '# s | https://youtu.be/Rl_7Mc_i5rM | 0:05 | 1:10 | Demo | {}\n* مثال | मिसाल | misaal | An example\n'
    assert video_study.validate_text(base.format('Tester, 2026-12-25')) == []
    for who in ('Tester', '2026-12-25', 'Draft — human review needed, 2026-12-25'):
        assert video_study.validate_text(base.format(who)), who


def test_validate_catches_bad_entries():
    base = (
        '# s | https://youtu.be/Rl_7Mc_i5rM | 0:05 | 1:10 | Demo | Reviewer, 2026-12-25\n'
        '? یہ کیا ہے؟ | यह क्या है? | yeh kya hai? | What is this?\n'
        '+ مثال | मिसाल | misaal | An example\n'
        '- کہانی | कहानी | kahaani | A story\n'
    )
    assert video_study.validate_text(base, {'Rl_7Mc_i5rM'}) == []
    assert video_study.validate_text(base.replace('? یہ', '! یہ'), {'Rl_7Mc_i5rM'})
    assert video_study.validate_text(base.replace('1:10', '0:04'), {'Rl_7Mc_i5rM'})
    assert video_study.validate_text(base + '\n' + base, {'Rl_7Mc_i5rM'})
    assert video_study.validate_text(base, {'00000000000'})
    bad_spot = base + '@ 0:10 | 0:08 | fast | یہ | यह | yeh | this | note\n'
    assert video_study.validate_text(bad_spot, {'Rl_7Mc_i5rM'})
    bad_kind = base + '@ 0:08 | 0:10 | bogustag | یہ | यह | yeh | this | note\n'
    assert video_study.validate_text(bad_kind, {'Rl_7Mc_i5rM'})


def test_batch_cmd_filters_by_phase():
    p1 = video_study.batch_commands(phase=1, source='watch')
    assert '# Phase 1' in p1
    assert 'Rl_7Mc_i5rM' in p1
    assert 'yt-dlp' in p1
    p4 = video_study.batch_commands(phase=4, source='shows')
    assert '# Phase 4' in p4
    assert '6tOKy90Udv0' in p4
    assert '# Phase 1' not in p4


def test_study_sheet_lists_20_distinct_known_videos():
    path = os.path.join(video_study.ROOT, 'docs/video-study-sheet.md')
    with open(path, encoding='utf8') as f:
        rows = [line for line in f if re.match(r'\| \d \|', line)]
    assert len(rows) == 20
    ids = [video_study.extract_youtube_id(re.search(r'\((https://[^)]+)\)', r).group(1)) for r in rows]
    assert len(set(ids)) == 20
    assert set(ids) <= video_study.known_video_ids()
