"""Loads the app's recordings, phrases and conversations into SQLite for the agent server."""
import collections, glob, hashlib, json, os, re, sqlite3, time, unicodedata, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'app/src/main/assets/languages/ur')
SCHEMA = """
CREATE TABLE IF NOT EXISTS clips (clip_id TEXT PRIMARY KEY, register TEXT NOT NULL, region TEXT NOT NULL, cefr_band TEXT NOT NULL, topic_tags_json TEXT NOT NULL,
  audio_uri TEXT NOT NULL, audio_mime TEXT NOT NULL, duration_ms INTEGER NOT NULL, gist_hint TEXT NOT NULL, created_at TEXT NOT NULL,
  place TEXT NOT NULL, speakers INTEGER NOT NULL, tags_checked INTEGER NOT NULL, text_checked INTEGER NOT NULL, audio_file TEXT NOT NULL, audio_member TEXT, credit TEXT NOT NULL, licence TEXT NOT NULL, from_hindi INTEGER NOT NULL DEFAULT 0);
CREATE TABLE IF NOT EXISTS clip_segments (clip_id TEXT NOT NULL REFERENCES clips(clip_id), seq INTEGER NOT NULL, start_ms INTEGER NOT NULL, end_ms INTEGER NOT NULL, speaker TEXT NOT NULL,
  spoken_roman TEXT NOT NULL, devanagari TEXT NOT NULL, nastaliq TEXT NOT NULL, english_idiomatic TEXT, english_literal TEXT, lemmas_json TEXT NOT NULL, cultural_notes_json TEXT NOT NULL, PRIMARY KEY (clip_id, seq));
CREATE TABLE IF NOT EXISTS tasks (task_id TEXT PRIMARY KEY, title TEXT NOT NULL, register TEXT NOT NULL, cefr_band TEXT NOT NULL, scenario_brief TEXT NOT NULL, success_criteria TEXT NOT NULL,
  persona_prompt TEXT NOT NULL, turns_json TEXT NOT NULL);
CREATE TABLE IF NOT EXISTS phrases (phrase_id TEXT PRIMARY KEY, nastaliq TEXT NOT NULL, devanagari TEXT NOT NULL, roman TEXT NOT NULL, english TEXT NOT NULL, note TEXT NOT NULL, plain_nastaliq TEXT, plain_devanagari TEXT);
CREATE TABLE IF NOT EXISTS learners (learner_handle TEXT PRIMARY KEY, preferred_register TEXT NOT NULL DEFAULT 'lakhnawi_polite', preferred_scripts TEXT NOT NULL DEFAULT '["roman","nastaliq","devanagari"]',
  scaffolding_level TEXT NOT NULL DEFAULT 'medium', band_shift INTEGER NOT NULL DEFAULT 0, updated_at TEXT NOT NULL);
CREATE TABLE IF NOT EXISTS learner_lexicon (learner_handle TEXT NOT NULL REFERENCES learners(learner_handle), lemma TEXT NOT NULL, mastery_score REAL NOT NULL DEFAULT 0.0, exposures INTEGER NOT NULL DEFAULT 0,
  struggles INTEGER NOT NULL DEFAULT 0, last_seen_at TEXT NOT NULL, PRIMARY KEY (learner_handle, lemma));
CREATE TABLE IF NOT EXISTS turn_states (turn_id TEXT PRIMARY KEY, learner_handle TEXT NOT NULL REFERENCES learners(learner_handle), clip_id TEXT NOT NULL REFERENCES clips(clip_id), stage TEXT NOT NULL,
  listen_count INTEGER NOT NULL DEFAULT 0, created_at TEXT NOT NULL, part INTEGER NOT NULL DEFAULT -1, at_seq INTEGER NOT NULL DEFAULT 0);
CREATE TABLE IF NOT EXISTS affect (id INTEGER PRIMARY KEY, learner_handle TEXT NOT NULL, signal TEXT NOT NULL, at TEXT NOT NULL);
CREATE TABLE IF NOT EXISTS loaded (source TEXT PRIMARY KEY);
"""
def now(): return time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime())

CON = dict(zip('कखगघङचछजझञटठडढणतथदधनपफबभमयरलवशषसह', 'k kh g gh n ch chh j jh n t th d dh n t th d dh n p ph b bh m y r l v sh sh s h'.split()))
DOT = {'क':'q','ख':'kh','ग':'gh','ज':'z','फ':'f','ड':'d','ढ':'dh'}
VOW = {'अ':'a','आ':'aa','इ':'i','ई':'ee','उ':'u','ऊ':'oo','ऋ':'ri','ए':'e','ऐ':'ai','ओ':'o','औ':'au','ऑ':'o','ा':'aa','ि':'i','ी':'ee','ु':'u','ू':'oo','ृ':'ri','े':'e','ै':'ai','ो':'o','ौ':'au','ॉ':'o'}
USUAL = {'वह':'woh','यह':'yeh','में':'mein','मैं':'main','नहीं':'nahin','कि':'ki','और':'aur','हूँ':'hoon','हूं':'hoon','न':'na','ये':'ye','वो':'vo','मैंने':'maine','पहले':'pehle','बहुत':'bahut','कह':'keh','रह':'reh','शहर':'shehar'}
def roman(text):
    """Everyday roman spelling of Devanagari, made by rule."""
    def word(m):
        w = m[0]
        if w in USUAL: return USUAL[w]
        d = unicodedata.normalize('NFD', w); out = []   # [sound, is_vowel, is_inherent]
        for i, c in enumerate(d):
            if c in CON:
                out += [[DOT.get(c, CON[c]) if d[i+1:i+2] == '़' else CON[c], 0, 0], ['a', 1, 1]]
            elif c in VOW:
                if c >= 'ा' and out: out.pop()
                out.append([VOW[c], 1, 0])
            elif c == '्' and out: out.pop()
            elif c in 'ंँ': out.append(['m' if d[i+1:i+2] in tuple('पफबभ') else 'n', 0, 0])
            elif c == 'ः': out.append(['h', 0, 0])
        if len(out) > 2 and out[-1][2]: out.pop()
        for i in range(len(out) - 3, 1, -1):   # Hindi drops an unstressed inner "a": samajhna, not samajhana
            if out[i][2] and not out[i-1][1] and out[i-2][1] and not out[i+1][1] and out[i+2][1]: del out[i]
        s = ''.join(x[0] for x in out).replace('ie', 'iye')
        return re.sub('ee$', 'i', re.sub('aa$', 'a', s)) if len(s) > 2 else s
    return re.sub('[\u0900-\u0963]+', word, text).replace('।', '.')

STOP = set('''का के की को से में ने पर है हैं था थी थे हो हूँ हूं और कि तो ही भी न ना नहीं यह ये वह वो वे इस उस इन उन जो जी हाँ हां मैं हम आप तुम मुझे हमें मेरा मेरी मेरे अपना अपनी अपने एक या कर करके रहा रही रहे गया गई गए
जा जाता जाती जाते लिए इसके उसके इसमें उसमें इसको उसको आपको आपका आपकी आपके हमारे हमारा हमारी उनके उनका उनकी कुछ बहुत क्या होता होती होते करते करता करती कोई सब जैसे फिर अगर वहाँ यहाँ तक साथ बाद अब तब जब हुआ हुई हुए मैंने'''.split())
def lemmas(devanagari):
    """Content words, trimmed of common endings. A rough stand-in for a real lemmatiser."""
    out = []
    for w in re.findall('[\u0900-\u0963]+', devanagari):
        if w in STOP or len(w) < 3: continue
        s = re.sub('(ियाँ|ियों|ियां|ाओं|ता|ती|ते|ना|नी|ने|कर|ूँगा|ूँगी|ेंगे|ेगा|ेगी|ों|ें|ा|ी|े)$', '', w)
        s = s if len(s) >= 2 else w
        if s not in out: out.append(s)
    return out

POLITE = re.compile('आप|जनाब|हज़रत|तशरीफ़|शुक्रिया|मेहरबानी|माफ़|आदाब|अस्सलाम|इए(?= |$)|फ़रमा')
CASUAL = re.compile(r'(?<!\S)(तू|तुम|तुझे|तेरा|यार|अबे|भैया|भाई)(?!\S)')
URDU = re.compile('सक़ाफ़त|मुख़्तलिफ़|मुतअल्लिक़|ज़रिया|ख़िदमात|मसाइल|इक़दामात|हुकूमत|मुआशर|इज़ाफ़|अफ़राद|मक़ाम|तालीम')
HINDI = re.compile('सुविधा|उपलब्ध|समय|प्रयोग|द्वारा|जीवन|संस्कृति|विकास|आवश्यक|क्षेत्र')
def guess_register(hi, minutes):
    n = {'formal_urdu': len(URDU.findall(hi)) * 2, 'formal_hindi': len(HINDI.findall(hi)) * 2, 'street_hindustani': 1.5 * minutes + len(CASUAL.findall(hi)) * 2}
    n['lakhnawi_polite'] = len(POLITE.findall(hi))
    return max(n, key=n.get)

def region(place): return 'lucknow' if place == 'Lucknow' else 'delhi' if 'Delhi' in place else 'mumbai' if place == 'Mumbai' else 'pan_hindustani'
def cells(l): return [x.strip() for x in l.split('|')]
def read(name): return open(os.path.join(ASSETS, name), encoding='utf8').read()
def unmark(t): return re.sub(r'\{([^/}]*)/[^}]*\}', r'\1', t)

def add_clips(db, text, where, checked, credit, licence, from_hindi=False):
    for block in re.split(r'(?m)^# ', text)[1:]:
        L = block.strip().split('\n'); h = cells(L[0]); ident, seconds = h[0], float(h[5]); roles = h[6:]
        asked = next((cells(l[1:]) for l in L if l[0] == '@'), None)
        notes = [cells(l[1:]) for l in L if l[0] == '*']
        segs = []
        for l in L:
            if l[0] != '=': continue
            c = cells(l[1:]); side = 'AB'.index(c[2][0]) if roles else 0
            ur, hi, ro, en = [re.sub('^[AB]: ', '', x) if roles else x for x in c[2:6]]
            segs.append((float(c[0]), float(c[1]), roles[side] if roles else 'speaker', ro or roman(hi), hi, ur, en or None))
        if not segs: continue
        hi = ' '.join(s[4] for s in segs); talk = sum(s[1] - s[0] for s in segs)
        # Length and speed set the level; rarity of words then decides within it, through the learner's own lexicon.
        hard = seconds / 30 + len(hi.split()) / max(talk, 1) + (0.7 if roles else 0)
        band = 'A2' if hard < 2.6 else 'B1' if hard < 4.4 else 'B2'
        place = 'Lucknow' if checked else h[3]
        hint = h[3] if checked else f'{h[2]}: ' + ('two people talking' if roles else 'one person talking') + f', from {place}.' + (f' They were asked: {asked[1]} ({roman(asked[1])})' if asked else '')
        db.execute('INSERT OR REPLACE INTO clips VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)', (ident, guess_register(hi, seconds / 60), region(place), band, json.dumps([h[2]]), f'hindiurdu://dialogues/{ident}/audio',
            'audio/ogg', round(seconds * 1000), hint, now(), place, 2 if roles else 1, 0, int(checked), where, None if checked else ident + '.ogg', credit, licence, int(from_hindi)))
        for i, (a, z, who, ro, d, u, en) in enumerate(segs):
            culture = [{'term': n[2], 'note': n[3], 'register_alt': None} for n in notes if n[0].split()[0] in u]
            db.execute('INSERT OR REPLACE INTO clip_segments VALUES (?,?,?,?,?,?,?,?,?,?,?,?)', (ident, i, round(a * 1000), round(z * 1000), who, ro, d, u, en, None, json.dumps(lemmas(d), ensure_ascii=False), json.dumps(culture, ensure_ascii=False)))

def add_talks(db):
    plain = {k: (u, h) for k, u, h in (cells(l) for l in read('urdu.txt').split('\n') if l.count('|') == 2)}
    for l in read('phrases.txt').split('\n'):
        c = cells(l)
        if l[:1] == '#' or len(c) < 6: continue
        ur, hi = (unmark(x) for x in plain.get(c[0], ('', '')))
        db.execute('INSERT OR REPLACE INTO phrases VALUES (?,?,?,?,?,?,?,?)', (c[0], *map(unmark, c[1:6]), ur or None, hi or None))
    for block in re.split(r'(?m)^# ', read('dialogues.txt'))[1:]:
        L = block.strip().split('\n'); h = cells(L[0]); turns = []
        for l in L[1:]:
            if not l.strip(): continue
            c = [unmark(x) for x in cells(l[1:])]
            if l[0] == '>': turns.append({'partner': dict(zip(('nastaliq', 'devanagari', 'roman', 'english'), c)), 'goal': None, 'replies': []})
            elif l[0] == '?': turns[-1]['goal'] = c[0]
            elif l[0] in '+~-': turns[-1]['replies'].append({'kind': {'+': 'best', '~': 'natural', '-': 'off'}[l[0]], **dict(zip(('nastaliq', 'devanagari', 'roman', 'english', 'why'), c))})
        goals = [t['goal'] for t in turns if t['goal']]
        friend = h[0] == 'dost'
        for i, t in enumerate(turns):
            for r in t['replies'][:1]:
                ur, hi = (unmark(x) for x in plain.get(f'{h[0]}{i}', ('', '')))
                db.execute('INSERT OR REPLACE INTO phrases VALUES (?,?,?,?,?,?,?,?)', (f'{h[0]}{i}', r['nastaliq'], r['devanagari'], r['roman'], r['english'], r.get('why', ''), ur or None, hi or None))
        db.execute('INSERT OR REPLACE INTO tasks VALUES (?,?,?,?,?,?,?,?)', (h[0], h[1], 'street_hindustani' if friend else 'lakhnawi_polite', 'B1', h[3], json.dumps(goals),
            f'Scene: {h[3]} You are the other person. Open with: "{turns[0]["partner"]["roman"]}" Speak only everyday Lucknow Hindustani, one or two sentences at a time, and let the learner lead towards the goals.', json.dumps(turns, ensure_ascii=False)))

def connect(path):
    db = sqlite3.connect(path, timeout=10); db.row_factory = sqlite3.Row; db.execute('PRAGMA journal_mode=WAL'); db.executescript(SCHEMA)
    # Databases made before this column existed keep their learners; the recordings are read in again.
    if not any(r['name'] == 'from_hindi' for r in db.execute('PRAGMA table_info(clips)')): db.execute('ALTER TABLE clips ADD COLUMN from_hindi INTEGER NOT NULL DEFAULT 0')
    return db

def load(path, packs):
    """Brings the corpus up to date with the app's assets and every pack in [packs]. Learner data is left alone."""
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    db = connect(path)
    files = [os.path.abspath(p) for p in sorted(glob.glob(os.path.join(packs, '*.zip')))]
    me = [os.path.join(ASSETS, n) for n in ('voices.txt', 'dialogues.txt', 'phrases.txt', 'urdu.txt')] + [os.path.abspath(__file__)]
    stamp = hashlib.sha1('|'.join(f'{f}:{os.path.getmtime(f)}:{os.path.getsize(f)}' for f in files + me).encode()).hexdigest()
    if not db.execute('SELECT 1 FROM loaded WHERE source=?', (stamp,)).fetchone():
        with db:
            for t in ('clip_segments', 'clips', 'tasks', 'phrases', 'loaded'): db.execute(f'DELETE FROM {t}')
            add_clips(db, read('voices.txt'), os.path.join(ASSETS, 'voices'), True, 'IndicVoices by AI4Bharat', 'CC BY 4.0')
            for f in files:
                with zipfile.ZipFile(f) as z: info = json.loads(z.read('pack.json')); add_clips(db, z.read('clips.txt').decode(), f, False, info['credit'], info['licence'], 'Urdu script made by machine' in info.get('changes', ''))
            add_talks(db); db.execute('INSERT INTO loaded VALUES (?)', (stamp,))
    db.close()

def audio(clip):
    if clip['audio_member'] is None: return open(os.path.join(clip['audio_file'], clip['clip_id'] + '.ogg'), 'rb').read()
    with zipfile.ZipFile(clip['audio_file']) as z: return z.read(clip['audio_member'])
