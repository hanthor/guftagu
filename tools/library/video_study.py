#!/usr/bin/env python3
"""Offline authoring, validation, and batch-command helper for Guftagu video study guides.

Reads caption/transcript files (.srt, .vtt, Whisper .json) offline and drafts extended
video-questions.txt blocks (= transcript lines, * problem words, @ tricky spots).
Never fetches videos or fabricates answers; every entry must be reviewed by a human
who watched the video before committing to app/src/main/assets/languages/ur/video-questions.txt.

Usage:
  python3 tools/library/video_study.py draft <id> --url <youtube-url> --captions <file>
      [--title "..."] [--reviewer "..."] [--from M:SS] [--to M:SS] [--out <path>]
  python3 tools/library/video_study.py validate [<path>]
  python3 tools/library/video_study.py batch-cmd [--phase 1..6] [--source watch|shows|all]
"""
import argparse
import json
import os
import re
import sys
import unicodedata

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '../..')
ASSETS = os.path.join(ROOT, 'app/src/main/assets/languages/ur')
DEFAULT_QUESTIONS = os.path.join(ASSETS, 'video-questions.txt')

sys.path.insert(0, HERE)
import devanagari  # noqa: E402
import nastaliq  # noqa: E402

YT_ID_RE = re.compile(r'^[A-Za-z0-9_-]{11}$')
YT_PLACE_RE = re.compile(r'(?:youtube\.com|youtube-nocookie\.com|youtu\.be)/(\S+)', re.I)
YT_PATH_RE = re.compile(r'(?:embed|shorts|live|v)/([^/?&#]+).*')
TIME_RE = re.compile(r'^(\d+):([0-5]\d(?:\.\d)?)$')
SRT_TIME_RE = re.compile(r'(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})')
VTT_TIME_RE = re.compile(r'(?:(\d{1,2}):)?(\d{2}):(\d{2})\.(\d{1,3})')
DEVA_WORD_RE = re.compile(r'[\u0900-\u0963\u0970-\u097f]+')
UR_WORD_RE = re.compile(r'[\u0600-\u06ff]+')

# "name, YYYY-MM-DD": who watched the video, and when
REVIEWED_RE = re.compile(r'^(?!Draft\b).*[^\W\d_].*,\s*\d{4}-\d{2}-\d{2}$')
SPOT_KINDS = {'fast', 'idiom', 'register', 'grammar', 'local', 'note'}

# Mirror of core/src/commonMain/kotlin/app/guftagu/Roman.kt
_R_CON = dict(zip(
    'कखगघङचछजझञटठडढणतथदधनपफबभमयरलवशषसह',
    'k kh g gh n ch chh j jh n t th d dh n t th d dh n p ph b bh m y r l v sh sh s h'.split(' '),
))
_R_DOT = {'क': 'q', 'ख': 'kh', 'ग': 'gh', 'ज': 'z', 'फ': 'f', 'ड': 'd', 'ढ': 'dh'}
_R_VOW = dict(zip(
    'अआइईउऊऋएऐओऔऑािीुूृेैोौॉ',
    'a aa i ee u oo ri e ai o au o aa i ee u oo ri e ai o au o'.split(' '),
))
_R_USUAL = {
    'वह': 'woh', 'यह': 'yeh', 'में': 'mein', 'मैं': 'main', 'नहीं': 'nahin',
    'कि': 'ki', 'और': 'aur', 'हूँ': 'hoon', 'हूं': 'hoon', 'न': 'na',
    'ये': 'ye', 'वो': 'vo', 'मैंने': 'maine', 'पहले': 'pehle', 'बहुत': 'bahut',
    'कह': 'keh', 'रह': 'reh', 'शहर': 'shehar',
}
_R_BUILT = dict(zip('\u0958\u0959\u095A\u095B\u095C\u095D\u095E', 'कखगजडढफ'))

# Reverse map for basic offline Urdu -> Devanagari fallback when no pickle model is loaded.
_UR_TO_DEVA = {
    'ا': 'अ', 'آ': 'आ', 'ب': 'ब', 'پ': 'प', 'ت': 'त', 'ط': 'त', 'ٹ': 'ट',
    'ث': 'स', 'س': 'स', 'ص': 'स', 'ج': 'ज', 'چ': 'च', 'خ': 'ख़', 'ک': 'क',
    'ق': 'क़', 'گ': 'ग', 'غ': 'ग़', 'د': 'द', 'ڈ': 'ड', 'ر': 'र', 'ڑ': 'ड़',
    'ز': 'ज़', 'ذ': 'ज़', 'ض': 'ज़', 'ظ': 'ज़', 'ژ': 'ज़', 'ش': 'श', 'ف': 'फ़',
    'ل': 'ल', 'م': 'म', 'ن': 'न', 'ں': 'ं', 'ہ': 'ह', 'ھ': 'ह', 'ح': 'ह',
    'و': 'व', 'ی': 'ी', 'ے': 'े', 'ئ': 'य', 'ؤ': 'ओ', 'ع': 'अ',
}
_UR_HAND_REV = {devanagari.clean(u): h for u, h in devanagari.HAND.items()}

# High-register Urdu & Hindi lexical markers for register-pair spotting.
UR_HIGH_MARKERS = {
    'تکلف', 'تکلیف', 'انتظار', 'معذرت', 'درخواست', 'تشریف', 'اجازت', 'عزت',
    'مہربانی', 'شرمندگی', 'مصروف', 'مسئلہ', 'ضرورت', 'استقبال', 'خاطر', 'رخصت',
    'ملاقات', 'تعارف', 'متفق', 'الفاظ', 'زبان', 'مضمون', 'ترجمہ', 'قواعد',
}
HI_HIGH_MARKERS = {
    'स्वागत', 'प्रसन्नता', 'प्रसन्न', 'अनुरोध', 'आज्ञा', 'धन्यवाद', 'निमंत्रण',
    'पधारिए', 'शुभकामनाएँ', 'स्वास्थ्य', 'कठिनाई', 'प्रणाम', 'परिचय', 'सहमत',
    'शब्द', 'वाक्य', 'भाषा', 'अनुवाद', 'व्याकरण', 'विदा', 'आदर', 'भोजन',
}
# Grammar friction markers matching GPA/ALG flooding notes.
GRAMMAR_MARKERS = {
    'نے': 'Ergative نے / ने marks the doer with transitive past verbs.',
    'ने': 'Ergative ने / ने marks the doer with transitive past verbs.',
    'کرکے': 'Conjunctive participle کر کے / करके ("having done").',
    'करके': 'Conjunctive participle कर के / करके ("having done").',
    'چاہیے': 'Obligation with چاہیے / चाहिए ("should / need to").',
    'चाहिए': 'Obligation with चाहिए / चाहिए ("should / need to").',
}
GRAMMAR_RE_UR = re.compile(r'(?:وال[اےی]|لگ[اےی]|کر\s+کے)')
GRAMMAR_RE_HI = re.compile(r'(?:वाल[ाेी]|लग[ाेी]|करके|कर\s+के)')


def load_common(lang='ur'):
    path = os.path.join(ROOT, 'app/src/main/assets/languages', lang, 'common.txt')
    if not os.path.isfile(path):
        return {}
    common = {}
    with open(path, encoding='utf8') as f:
        for i, line in enumerate(line.strip() for line in f if line.strip()):
            common.setdefault(line, i)
    return common


def extract_youtube_id(url_or_text):
    m = YT_PLACE_RE.search(url_or_text or '')
    if not m:
        return None
    rest = m.group(1)
    query = rest.split('?', 1)[1].split('#', 1)[0] if '?' in rest else ''
    params = {p.split('=', 1)[0]: (p.split('=', 1)[1] if '=' in p else '') for p in query.split('&') if p}
    if m.group(0).lower().startswith('youtu.be'):
        vid = rest.split('?', 1)[0].split('/', 1)[0].split('#', 1)[0]
    elif rest.split('?', 1)[0].rstrip('/') == 'watch':
        vid = params.get('v', '')
    else:
        pm = YT_PATH_RE.match(rest)
        vid = pm.group(1) if pm else ''
    return vid if YT_ID_RE.match(vid) else None


def fmt_time(sec):
    sec = max(0.0, float(sec))
    tenths = int(round(sec * 10))
    whole = tenths // 10
    frac = tenths % 10
    mins, s = divmod(whole, 60)
    if frac:
        return f'{mins}:{s:02d}.{frac}'
    return f'{mins}:{s:02d}'


def parse_short_time(text):
    m = TIME_RE.match((text or '').strip())
    if not m:
        return None
    return int(m.group(1)) * 60 + float(m.group(2))


def _hms_to_sec(h, m, s, ms_str):
    ms = int(ms_str.ljust(3, '0')[:3])
    return int(h or 0) * 3600 + int(m) * 60 + int(s) + ms / 1000.0


def parse_srt(text):
    cues = []
    for block in re.split(r'\r?\n\s*\r?\n', text.strip()):
        lines = [l.strip() for l in block.splitlines() if l.strip()]
        if not lines:
            continue
        t_idx = next((i for i, l in enumerate(lines) if '-->' in l), None)
        if t_idx is None:
            continue
        left, right = lines[t_idx].split('-->', 1)
        m1, m2 = SRT_TIME_RE.search(left), SRT_TIME_RE.search(right)
        if not m1 or not m2:
            continue
        start = _hms_to_sec(*m1.groups())
        end = _hms_to_sec(*m2.groups())
        body = ' '.join(lines[t_idx + 1:])
        body = re.sub(r'<[^>]+>', '', body).strip()
        if body and end > start:
            cues.append({'from': round(start, 1), 'to': round(end, 1), 'text': body})
    return cues


def parse_vtt(text):
    cleaned = re.sub(r'^\ufeff?WEBVTT[^\n]*\n', '', text.strip())
    cues = []
    for block in re.split(r'\r?\n\s*\r?\n', cleaned):
        lines = [l.strip() for l in block.splitlines() if l.strip()]
        if not lines or lines[0].startswith(('NOTE', 'STYLE', 'REGION')):
            continue
        t_idx = next((i for i, l in enumerate(lines) if '-->' in l), None)
        if t_idx is None:
            continue
        left, right = lines[t_idx].split('-->', 1)
        m1, m2 = VTT_TIME_RE.search(left), VTT_TIME_RE.search(right)
        if not m1 or not m2:
            continue
        start = _hms_to_sec(*m1.groups())
        end = _hms_to_sec(*m2.groups())
        body = ' '.join(lines[t_idx + 1:])
        body = re.sub(r'<[^>]+>', '', body).strip()
        if body and end > start:
            cues.append({'from': round(start, 1), 'to': round(end, 1), 'text': body})
    return cues


def parse_whisper_json(text):
    data = json.loads(text)
    segs = data.get('segments', data if isinstance(data, list) else [])
    cues = []
    for seg in segs:
        start = float(seg.get('start', 0.0))
        end = float(seg.get('end', start))
        body = re.sub(r'\s+', ' ', str(seg.get('text', ''))).strip()
        if body and end > start:
            cues.append({'from': round(start, 1), 'to': round(end, 1), 'text': body})
    return cues


def parse_transcript(path):
    with open(path, encoding='utf8') as f:
        raw = f.read()
    low = path.lower()
    if low.endswith('.json'):
        return parse_whisper_json(raw)
    if low.endswith('.vtt') or raw.lstrip('\ufeff').startswith('WEBVTT'):
        return parse_vtt(raw)
    return parse_srt(raw)


def _roman_word(w):
    if w in _R_USUAL:
        return _R_USUAL[w]
    d = ''.join(_R_BUILT.get(c, c) for c in w)
    out = []
    for i, c in enumerate(d):
        nxt = d[i + 1] if i + 1 < len(d) else None
        if c in _R_CON:
            cons = _R_DOT.get(c, _R_CON[c]) if nxt == '\u093C' else _R_CON[c]
            out.append((cons, False, False))
            out.append(('a', True, True))
        elif c in _R_VOW:
            if c >= '\u093E' and out:
                out.pop()
            out.append((_R_VOW[c], True, False))
        elif c == '\u094D':
            if out:
                out.pop()
        elif c in ('\u0902', '\u0901'):
            out.append(('m' if nxt and nxt in 'पफबभ' else 'n', False, False))
        elif c == '\u0903':
            out.append(('h', False, False))
    if len(out) > 2 and out[-1][2]:
        out.pop()
    for i in range(len(out) - 3, 1, -1):
        if out[i][2] and not out[i - 1][1] and not out[i + 1][1] and out[i - 2][1] and out[i + 2][1]:
            out.pop(i)
    s = ''.join(x[0] for x in out).replace('ie', 'iye')
    if len(s) > 2:
        s = re.sub(r'aa$', 'a', s)
        s = re.sub(r'ee$', 'i', s)
    return s


def deva_to_roman(text):
    return DEVA_WORD_RE.sub(lambda m: _roman_word(m.group(0)), text).replace('।', '.')


def _hi_word_to_ur(w):
    norm = devanagari.MARKLESS(w)
    if norm in _SURE_MARKLESS:
        return _SURE_MARKLESS[norm]
    if norm in _FORMAL_MARKLESS:
        return _FORMAL_MARKLESS[norm]
    return nastaliq.by_rule(w) or w


def _ur_word_to_deva(w):
    cl = devanagari.clean(w)
    if cl in _UR_HAND_REV:
        return _UR_HAND_REV[cl]
    out = ''.join(_UR_TO_DEVA.get(c, c) for c in cl)
    return unicodedata.normalize('NFC', out)


_SURE_MARKLESS = {devanagari.MARKLESS(k): v for k, v in nastaliq.SURE.items()}
_FORMAL_MARKLESS = {devanagari.MARKLESS(k): v for k, v in nastaliq.FORMAL.items()}


def bridge_scripts(text):
    """Return (ur, hi, ro) drafted offline from Devanagari or Urdu text."""
    has_deva = bool(DEVA_WORD_RE.search(text))
    has_ur = bool(UR_WORD_RE.search(text))
    if has_deva:
        hi = text.strip()
        ur = DEVA_WORD_RE.sub(lambda m: _hi_word_to_ur(m.group(0)), hi)
        ur = ur.replace('।', '۔').replace('?', '؟').replace(',', '،')
        ro = deva_to_roman(hi)
        return ur, hi, ro
    if has_ur:
        ur = text.strip()
        hi = UR_WORD_RE.sub(lambda m: _ur_word_to_deva(m.group(0)), ur)
        hi = hi.replace('۔', '।').replace('؟', '?').replace('،', ',')
        ro = deva_to_roman(hi)
        return ur, hi, ro
    t = text.strip()
    return t, t, t


def detect_problem_words(cues, common, min_rank=1500, limit=12):
    """Return ordered list of rare/unknown word dicts found across cues."""
    seen = set()
    out = []
    for cue in cues:
        ur, hi, ro = bridge_scripts(cue['text'])
        ur_tokens = [devanagari.clean(w) for w in UR_WORD_RE.findall(ur)]
        hi_tokens = DEVA_WORD_RE.findall(hi)
        ro_tokens = ro.replace('.', '').replace('?', '').replace(',', '').split()
        for i, uw in enumerate(ur_tokens):
            if not uw or uw in seen:
                continue
            rank = common.get(uw, len(common))
            if rank >= min_rank:
                seen.add(uw)
                hw = hi_tokens[i] if i < len(hi_tokens) else _ur_word_to_deva(uw)
                rw = ro_tokens[i] if i < len(ro_tokens) else _roman_word(hw)
                note = f'rank {rank + 1}' if uw in common else 'uncommon / not in common.txt'
                out.append({'ur': uw, 'hi': hw, 'ro': rw, 'en': '(TODO: English)', 'note': note, 'rank': rank})
    out.sort(key=lambda x: -x['rank'])
    return out[:limit]


def detect_tricky_spots(cues, fast_wps=4.0, limit=10):
    """Detect fast speech, high-register lexical items, and key grammar patterns."""
    spots = []
    seen = set()
    for cue in cues:
        dur = max(0.1, cue['to'] - cue['from'])
        words = cue['text'].split()
        wps = len(words) / dur
        ur, hi, ro = bridge_scripts(cue['text'])
        added = False
        if len(words) >= 4 and wps >= fast_wps:
            key = (cue['from'], 'fast')
            if key not in seen:
                seen.add(key)
                spots.append({
                    'from': cue['from'], 'to': cue['to'], 'kind': 'fast',
                    'ur': ur, 'hi': hi, 'ro': ro, 'en': '(TODO: English)',
                    'note': f'{wps:.1f} words/sec ({len(words)} words in {dur:.1f}s)',
                })
                added = True
        if not added:
            ur_set = {devanagari.clean(w) for w in UR_WORD_RE.findall(ur)}
            hi_set = set(DEVA_WORD_RE.findall(hi))
            ur_hits = sorted(ur_set & UR_HIGH_MARKERS)
            hi_hits = sorted(hi_set & HI_HIGH_MARKERS)
            if ur_hits or hi_hits:
                key = (cue['from'], 'register')
                if key not in seen:
                    seen.add(key)
                    hits = ', '.join(ur_hits + hi_hits)
                    spots.append({
                        'from': cue['from'], 'to': cue['to'], 'kind': 'register',
                        'ur': ur, 'hi': hi, 'ro': ro, 'en': '(TODO: English)',
                        'note': f'Register marker: {hits}',
                    })
                    added = True
        if not added:
            note = None
            for tok in UR_WORD_RE.findall(ur) + DEVA_WORD_RE.findall(hi):
                if tok in GRAMMAR_MARKERS:
                    note = GRAMMAR_MARKERS[tok]
                    break
            if note is None and (GRAMMAR_RE_UR.search(ur) or GRAMMAR_RE_HI.search(hi)):
                note = 'High-friction pattern (wala / lagna / kar ke) — verify meaning.'
            if note:
                key = (cue['from'], 'grammar')
                if key not in seen:
                    seen.add(key)
                    spots.append({
                        'from': cue['from'], 'to': cue['to'], 'kind': 'grammar',
                        'ur': ur, 'hi': hi, 'ro': ro, 'en': '(TODO: English)',
                        'note': note,
                    })
        if len(spots) >= limit:
            break
    return spots


def draft_block(guide_id, url, cues, common, title='Draft study guide', reviewer='Draft — human review needed', t_from=None, t_to=None):
    if not extract_youtube_id(url):
        raise ValueError(f'Not a valid YouTube URL: {url}')
    if t_from is not None:
        cues = [c for c in cues if c['to'] > t_from]
    if t_to is not None:
        cues = [c for c in cues if c['from'] < t_to]
    if not cues:
        raise ValueError('No transcript cues in the requested range.')
    start = t_from if t_from is not None else cues[0]['from']
    end = t_to if t_to is not None else cues[-1]['to']
    if end - start < 1.0:
        end = start + 1.0

    lines = [f'# {guide_id} | {url} | {fmt_time(start)} | {fmt_time(end)} | {title} | {reviewer}']
    for c in cues:
        ur, hi, ro = bridge_scripts(c['text'])
        lines.append(f'= {fmt_time(c["from"])} | {fmt_time(c["to"])} | {ur} | {hi} | {ro} | (TODO: English)')
    for w in detect_problem_words(cues, common):
        lines.append(f'* {w["ur"]} | {w["hi"]} | {w["ro"]} | {w["en"]} | {w["note"]}')
    for sp in detect_tricky_spots(cues):
        lines.append(f'@ {fmt_time(sp["from"])} | {fmt_time(sp["to"])} | {sp["kind"]} | {sp["ur"]} | {sp["hi"]} | {sp["ro"]} | {sp["en"]} | {sp["note"]}')
    return '\n'.join(lines) + '\n'


def known_video_ids(lang='ur'):
    ldir = os.path.join(ROOT, 'app/src/main/assets/languages', lang)
    ids = set()
    watch_path = os.path.join(ldir, 'watch.txt')
    if os.path.isfile(watch_path):
        with open(watch_path, encoding='utf8') as f:
            for line in f:
                if line.strip():
                    parts = [p.strip() for p in line.split('|')]
                    if len(parts) >= 2 and YT_ID_RE.match(parts[1]):
                        ids.add(parts[1])
    shows_path = os.path.join(ldir, 'shows.txt')
    if os.path.isfile(shows_path):
        with open(shows_path, encoding='utf8') as f:
            for line in f:
                if line.startswith('#'):
                    parts = [p.strip() for p in line[1:].split('|')]
                    if len(parts) >= 5:
                        vid = extract_youtube_id(parts[4])
                        if vid:
                            ids.add(vid)
    return ids


def validate_text(text, allowed_videos=None):
    """Mirror Quiz.read() validation rules. Returns list of error strings (empty = valid)."""
    errors = []
    if not text.strip():
        return errors
    blocks = [b for b in re.split(r'\n(?=#)', text) if b.strip()]
    seen_ids = set()
    for block in blocks:
        rows = [r for r in block.splitlines() if r.strip()]
        if not rows or not rows[0].startswith('#'):
            errors.append(f'Block does not start with "#": {rows[0] if rows else ""}')
            continue
        h = [x.strip() for x in rows[0][1:].split('|')]
        gid = h[0] if h else '<empty>'
        if len(h) != 6 or not all(h):
            errors.append(f'{gid}: header must be id | link | start | end | title | who watched it')
            continue
        if gid in seen_ids:
            errors.append(f'{gid}: duplicate id')
        seen_ids.add(gid)
        if not REVIEWED_RE.match(h[5]):
            errors.append(f'{gid}: who watched it must be "name, YYYY-MM-DD", not "{h[5]}"')
        if any('(TODO' in r for r in rows):
            errors.append(f'{gid}: unfinished draft, replace every (TODO ...) cell')
        vid = extract_youtube_id(h[1])
        if not vid:
            errors.append(f'{gid}: not a YouTube video link ({h[1]})')
        elif allowed_videos is not None and vid not in allowed_videos:
            errors.append(f'{gid}: video id {vid} not found in watch.txt or shows.txt')
        s0, e0 = parse_short_time(h[2]), parse_short_time(h[3])
        if s0 is None or e0 is None or (e0 - s0) < 1.0:
            errors.append(f'{gid}: invalid clip times ({h[2]}..{h[3]})')

        q_count = 0
        has_study = False
        pending = False
        right_n = 0
        wrong_n = 0

        def flush():
            nonlocal pending, right_n, wrong_n, q_count, has_study
            if pending:
                if right_n != 1 or wrong_n < 1:
                    errors.append(f'{gid}: question needs exactly 1 "+" and at least 1 "-"')
                q_count += 1
                has_study = True
            pending = False
            right_n = 0
            wrong_n = 0

        for r in rows[1:]:
            tag = r[0]
            c = [x.strip() for x in r[1:].split('|')]
            if tag == '?':
                if len(c) != 4 or not all(c):
                    errors.append(f'{gid}: expected 4 non-empty cells in "{r}"')
                flush()
                pending = True
            elif tag == '+':
                if len(c) != 4 or not all(c):
                    errors.append(f'{gid}: expected 4 non-empty cells in "{r}"')
                right_n += 1
            elif tag == '-':
                if len(c) != 4 or not all(c):
                    errors.append(f'{gid}: expected 4 non-empty cells in "{r}"')
                wrong_n += 1
            elif tag == '=':
                flush()
                if len(c) != 6 or not all(c):
                    errors.append(f'{gid}: expected 6 non-empty cells in "{r}"')
                else:
                    s, e = parse_short_time(c[0]), parse_short_time(c[1])
                    if s is None or e is None or e <= s:
                        errors.append(f'{gid}: invalid transcript times in "{r}"')
                has_study = True
            elif tag == '*':
                flush()
                if len(c) not in (4, 5) or not all(c[:4]):
                    errors.append(f'{gid}: expected 4-5 cells (first 4 non-empty) in "{r}"')
                has_study = True
            elif tag == '@':
                flush()
                if len(c) != 8 or not all(c[:7]):
                    errors.append(f'{gid}: expected 8 cells (first 7 non-empty) in "{r}"')
                else:
                    s, e = parse_short_time(c[0]), parse_short_time(c[1])
                    if s is None or e is None or e <= s:
                        errors.append(f'{gid}: invalid spot times in "{r}"')
                    if c[2].lower() not in SPOT_KINDS:
                        errors.append(f'{gid}: unknown spot kind "{c[2]}"')
                has_study = True
            else:
                errors.append(f'{gid}: invalid row prefix "{r}"')
        flush()
        if not has_study:
            errors.append(f'{gid}: block has no study items (?, =, *, or @)')
    return errors


def batch_commands(phase=None, source='all', lang='ur'):
    import ramp_audit  # local module for mirrored show_phase
    ldir = os.path.join(ROOT, 'app/src/main/assets/languages', lang)
    items = []
    if source in ('watch', 'all'):
        wp = os.path.join(ldir, 'watch.txt')
        if os.path.isfile(wp):
            with open(wp, encoding='utf8') as f:
                for line in f:
                    if line.strip():
                        p = [x.strip() for x in line.split('|')]
                        ph = max(1, min(3, int(p[0])))
                        reg = p[5] if len(p) > 5 else 'hi'
                        items.append((ph, p[1], p[3], f'https://www.youtube.com/watch?v={p[1]}', reg))
    if source in ('shows', 'all'):
        sp = os.path.join(ldir, 'shows.txt')
        if os.path.isfile(sp):
            with open(sp, encoding='utf8') as f:
                for line in f:
                    if line.startswith('#'):
                        p = [x.strip() for x in line[1:].split('|')]
                        vid = extract_youtube_id(p[4]) if len(p) >= 5 else None
                        if vid:
                            ph = ramp_audit.show_phase(p[0])
                            reg = 'hi' if ramp_audit.show_register(p[0]).stop <= 3 else 'ur'
                            items.append((ph, vid, p[1], p[4], reg))
    if phase is not None:
        items = [x for x in items if x[0] == phase]
    lines = []
    cur = None
    for ph, vid, title, url, reg in sorted(items, key=lambda x: (x[0], x[1])):
        if ph != cur:
            cur = ph
            lines.append(f'# Phase {ph}')
        lines.append(
            f'yt-dlp --write-auto-subs --write-subs --sub-lang hi,ur --skip-download '
            f'-o "scratch/subs/p{ph}_{vid}.%(ext)s" "{url}"  # {title}'
        )
    return '\n'.join(lines)


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    sub = ap.add_subparsers(dest='cmd', required=True)

    p_draft = sub.add_parser('draft', help='Draft a video-questions.txt block from SRT/VTT/Whisper JSON')
    p_draft.add_argument('id', help='Unique guide ID')
    p_draft.add_argument('--url', required=True, help='YouTube video URL')
    p_draft.add_argument('--captions', required=True, help='Path to .srt, .vtt, or Whisper .json file')
    p_draft.add_argument('--title', default='Draft study guide')
    p_draft.add_argument('--reviewer', default='Draft — human review needed')
    p_draft.add_argument('--from', dest='t_from', default=None)
    p_draft.add_argument('--to', dest='t_to', default=None)
    p_draft.add_argument('--out', default=None, help='Write draft block to file instead of stdout')
    p_draft.add_argument('--lang', default='ur')

    p_val = sub.add_parser('validate', help='Validate video-questions.txt against Quiz.read rules')
    p_val.add_argument('path', nargs='?', default=DEFAULT_QUESTIONS)
    p_val.add_argument('--lang', default='ur')
    p_val.add_argument('--allow-any-video', action='store_true', help='Skip watch.txt/shows.txt membership check')

    p_batch = sub.add_parser('batch-cmd', help='Print yt-dlp subtitle download commands grouped by Phase 1-6')
    p_batch.add_argument('--phase', type=int, choices=[1, 2, 3, 4, 5, 6], default=None)
    p_batch.add_argument('--source', choices=['watch', 'shows', 'all'], default='all')
    p_batch.add_argument('--lang', default='ur')

    args = ap.parse_args()
    if args.cmd == 'draft':
        cues = parse_transcript(args.captions)
        common = load_common(args.lang)
        t_from = parse_short_time(args.t_from) if args.t_from else None
        t_to = parse_short_time(args.t_to) if args.t_to else None
        out = draft_block(args.id, args.url, cues, common, args.title, args.reviewer, t_from, t_to)
        if args.out:
            with open(args.out, 'w', encoding='utf8') as f:
                f.write(out)
        else:
            sys.stdout.write(out)
        print('NOTE: Add human-reviewed ?/+/- questions and replace (TODO: English) before shipping.', file=sys.stderr)
    elif args.cmd == 'validate':
        if not os.path.isfile(args.path):
            print(f'File not found: {args.path}', file=sys.stderr)
            sys.exit(1)
        with open(args.path, encoding='utf8') as f:
            raw = f.read()
        allowed = None if args.allow_any_video else known_video_ids(args.lang)
        errs = validate_text(raw, allowed)
        if errs:
            for e in errs:
                print(f'ERROR: {e}', file=sys.stderr)
            sys.exit(1)
        n = len([b for b in re.split(r'\n(?=#)', raw) if b.strip()])
        print(f'OK: {n} video study guide(s) validated in {args.path}')
    elif args.cmd == 'batch-cmd':
        print(batch_commands(args.phase, args.source, args.lang))


if __name__ == '__main__':
    main()
