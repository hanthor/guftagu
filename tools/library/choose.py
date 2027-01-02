#!/usr/bin/env python3
"""Chooses from what harvest.py collect kept, and writes packs.

  choose.py <folder of published packs> --model m.pickle [--nastaliq n.pickle] --out dist <collected folder>...
  choose.py ... --list picks.tsv        only lists the choice, without touching any sound

It prefers, in this order: short stretches in very common words, the units and interests that are thin, calls about everyday
errands, and then variety of topic and speaker. Packs are named <place>-<round>, with -easy for the first kind and -hindi for
recordings filed as Hindi; -hindi-formal ones lean to Hindi vocabulary. The app tells a Hindi pack by "-hindi" in its id.
"""
import argparse, collections, concurrent.futures, glob, hashlib, json, os, re, subprocess, sys, tempfile, zipfile
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import coverage, devanagari, harvest, nastaliq

EASY = 900                                             # an easy recording needs no more of the commonest words than this
AWADH = {'Ayodhya','Hardoi','Sitapur','Barabanki','Ambedkar Nagar','Sultanpur','Amethi','Raebareli','Rae Bareli','Unnao','Lakhimpur Kheri','Kheri','Gonda','Bahraich','Shravasti','Balrampur','Pratapgarh','Kanpur Nagar','Kanpur'}
PLACES = ('Lucknow', 'Delhi', 'Hyderabad', 'Uttar Pradesh', 'Bihar')   # already have packs
SPEECH = {'Uttar Pradesh': 750, 'Bihar': 200, 'Bihar Hindi': 80, 'Madhya Pradesh Hindi': 320, 'Rajasthan Hindi': 250, 'Uttar Pradesh Hindi': 700}          # most new recordings from a wide area, on each side; cities take all that's good

# What a call is about, from the parts the two people were given. The rest stay "Phone call".
ERRANDS = [('Health', 'doctor|patient|nurse|dentist|medical shop|optom|yoga instr|healthcare'),
           ('Work', 'hr|job seeker|placement|supervisor|team member|sales executive|it manager|candidate|employer|manager.*security|accountant|work provider|store manager'),
           ('Daily life', 'plumber|carpenter|electrician|painter|gardn|landscap|tailor|milk|water supplier|newspaper boy|house owner|housecook|repair|mechanic'),
           ('Booking a cab', 'auto|cab driver|conductor|bus driver'), ('Travel', 'tourist|travel|guide|museum'),
           ('Ordering food', 'restaurant|waiter|cook|tea/coffee|sweet stall|hotel staff'), ('Books and learning', 'teacher|student|principal|librarian|professor'),
           ('Nature and farming', 'farm|agri|dairy|paddy|nursery'), ('Things people bought', 'customer|shopper|buyer|wholesel|seller')]
# Law, police, religion, politics and money services want a person's judgement, on a call as elsewhere.
UNFIT_CALL = re.compile('police|minist|misnist|public rep|advocate|insurance|bank|loan|government|wine|village|villager|ngo|massage|reporter|exchange|serviceman|psycholog|counsel', re.I)
UNFIT = re.compile(r'\b(سرکار|سرکاری|حکومت|وزیر|منتری|ووٹ|ووٹر|الیکشن|چناؤ|پارٹیاں|سیاست|سیاسی|عدالت|پولیس|تھانے|مقدمہ|جیل|قانون|دہشت|فساد|دنگا|دنگے|جنگ|بم|لڑائی|مذہب|مذہبی|دھرم|دھارمک|اسلام|مسلم|مسلمان|عیسائی|سکھوں|ہندو|ہندوؤں|قرآن|حدیث|نماز|نبی|رسول|پیغمبر|مسجد|مدرسہ|مدرسے|مندر|مندروں|پوجا|بھگوان|شیو|کرشن|گنگا جی|ذات|طلاق|کینسر|ایڈز|مر گئے|مر گیا|مر گئی|موت|لاش|خون|جنسی|سیکس|عصمت|شراب|دارو|نشہ|نشے|سگریٹ|جوا|بیڑی|گٹکا|جہیز|دھرنا|بیف|بڑے کا گوشت|آدھار|اکاؤنٹ|بینک|لون|حضرت|کلمہ|درگاہ|مزار|چرچ|ظالموں|ایم ایل اے|ایم پی|پردھان)\b')
ADDRESS = re.compile(r'(مکان|گلی|ہاؤس|فلیٹ|پلاٹ|بلڈنگ|روم|وارڈ|گھر|موبائل|فون|کانٹیکٹ|رول) نمبر|نمبر (ہے|میرا|نوٹ|لکھ)|پن کوڈ|ای میل|ڈاٹ کام|\d{5,}')
DIGITS = harvest.NUMBERS | set('دس گیارہ بارہ تیرہ چودہ پندرہ سولہ سترہ اٹھارہ انیس بیس اکیس بائیس تئیس چوبیس پچیس تیس چالیس پچاس ساٹھ ستر اسی نوے نائن ایٹ سیون سکس فائیو فور تھری ٹو ون'.split())
SURNAMES = set('خان شرما ورما سنگھ یادو کمار کماری دیوی گپتا مشرا تیواری تواری پانڈے پانڈیہ شکلا دوبے چوبے ترپاٹھی چودھری چوہدری انصاری صدیقی قریشی شیخ سید علی احمد حسین عالم خاتون بیگم رضا حیدر فاطمہ پٹیل پاٹل جوشی سکسینہ سریواستو شریواستو اگروال جین راٹھور چوہان ٹھاکر موریہ کشواہا پرساد جھا سنہا بانو پروین محمد مرزا بیگ ملک نقوی رضوی زیدی عثمانی فاروقی ہاشمی عباسی میینا مینا'.split())
# Regional languages filed as Hindi.
REGIONAL = re.compile(r'(?<!\S)(बा|बाटे|बानी|रहल|गइल|भइल|हई|हउवे|हमनी|रउवा|म्हारो|म्हारे|थारो|कोनी|छे|छै|घणो|घणी|सै|हमार|तोहार|कइसे|जइसे|एकर|ओकर|अउर|नइखे|होखे|करत|जात|रहत|देत|हव|वानी|मन्ने|सूं|करबे|जाबे|अथी|अथि|ऊ|ई|औ|पेहेले|खेलता सब)(?!\S)')
UNFIT_HINDI = re.compile(r'(?<!\S)(मंदिर|मन्दिर|तीर्थ|भगवान|भगवत|देवी|देवता|पूजा|आरती|पुलिस|सरकार|राजनीति|राजनैतिक|नेता|मंत्री|चुनाव|धर्म|धार्मिक|हिन्दू|हिंदू|मुस्लिम|मुसलमान|आदिवासी|जाति|जात-पात|मूर्ति|हनुमान|शिव|राम(?!\S)|कृष्ण|योजना|मृत्यु|मौत|हत्या|आत्महत्या|शराब|दारू|नशा|गुटखा|बैंक|लोन|दहेज|तलाक|कैंसर|आर्मी|सेना|युद्ध|गौ|गाय का मांस)')

# Everyday words of a speaker who leans to Hindi, where one who leans to Urdu would say waqt, kaarobaar, ilaaqa...
SANSKRIT = set('समय व्यवसाय व्यापार प्रकार क्षेत्र क्षेत्रों उपयोग प्रयोग स्थान प्रसिद्ध विशेष सुविधा सुविधाएँ प्राकृतिक पर्यावरण स्वास्थ्य स्वस्थ शिक्षा शिक्षक महत्वपूर्ण महत्व आवश्यक आवश्यकता अधिक अधिकतर संस्कृति परंपरा भोजन व्यक्ति समाज विकास माध्यम अनुभव भाषा पुस्तक पुस्तकें चित्र यात्रा मित्र मित्रों परिवार विद्यालय छात्र विद्यार्थी वर्ष कार्य सहायता स्वच्छ सुंदर सुन्दर आनंद आदि द्वारा तथा एवं अर्थात कृपया धन्यवाद नमस्कार अत्यंत निर्णय समस्या समस्याएँ समाधान सामग्री उत्पाद जीवन प्रेम विवाह वस्त्र चिकित्सा उपचार रोग संगीत नृत्य कला प्रश्न उत्तर विषय विचार प्रयास प्राप्त प्रारंभ प्रारम्भ उपलब्ध पशु पक्षी वृक्ष वर्षा ऋतु नदी वातावरण प्रदूषण स्थानीय प्रमुख विभिन्न केवल यदि परन्तु परंतु किन्तु लगभग सदैव प्रतिदिन अनेक अन्य प्रत्येक प्रसन्न रुचि कठिन सरल परिवर्तन'.split())

COMMON = {w: i for i, w in enumerate(coverage.rows('common.txt'))}
def words(ur): return re.findall('[\u0600-\u06ff]+', re.sub('[۔،؟]', ' ', re.sub('[\u064b-\u0655\u0670\u0640]', '', ur)).replace('ي', 'ی').replace('ك', 'ک').replace('ۂ', 'ہ').replace('ۓ', 'ے'))
def need(segments):
    """How many of the commonest words catch 95% of this; the same sum as Clip.need in the app."""
    r = sorted(COMMON.get(w, len(COMMON)) for s in segments for w in words(s[3]))
    return r[(len(r) * 95 + 99) // 100 - 1] + 1 if r else 1

def private(text):
    """Whether this may give away a private person: a full name, a number or an address."""
    w = words(text); rare = lambda x: COMMON.get(x, 9999) > 2500
    if ADDRESS.search(text): return True
    run = 0
    for x in w:
        run = run + 1 if x in DIGITS else 0
        if run >= 4: return True
    for i, x in enumerate(w):
        if x in SURNAMES and i and (rare(w[i-1]) or w[i-1] in SURNAMES): return True
        if x == 'محمد' and i + 1 < len(w): return True
        if x == 'نام' and w[i-1:i] in (['میرا'], ['اپنا']) and w[i+1:i+2] != ['ہے'] and w[i+3:i+4] in (['ہے'], ['اور']): return True
        if x == 'نام' and any(rare(a) and rare(b) for a, b in zip(w[i+1:i+5], w[i+2:i+6])): return True
        if x in ('بول', 'بات') and w[i+1:i+2] and w[i+1][:2] in ('رہ', 'رئ', 'کر') and any(rare(a) and rare(b) for a, b in zip(w[max(0, i-5):i], w[max(0, i-4):i])): return True
    return False

def fit(segments):
    t = ' '.join(s[3] for s in segments)
    return not UNFIT.search(t) and not UNFIT_HINDI.search(' '.join(s[4] for s in segments)) and not harvest.SENSITIVE.search(t) and not private(t)

HANGS = harvest.DANGLING | set('پہلے جیسے جیسا سو کسی اپنے کچھ لوگ سبھی مگر کیونکہ کیوں پھر ایسے مطلب ہر کوئی جس جہاں بھی والے والی والا میرا میری میرے آپ مجھے ہمیں'.split())
SAID = set('تو مطلب ہاں نا جی اچھا بس میں مجھے میرے میری میرا ہم ہمارے ہمیں ہماری آپ'.split())
def recited(r, raw):
    """Whether an answer sounds read or learnt: long, in rare words, with no filler, no repeat and hardly a word of talk."""
    w = [x for s in r.segments for x in words(s[3])]
    if len(w) < 35 or r.roles or re.search('uh|um|hmm|stammer', raw) or any(a == b for a, b in zip(w, w[1:])): return False
    return sum(x in SAID for x in w) / len(w) < .045 and sum(x not in COMMON for x in w) / len(w) > .065

LEANS_BACK = set('اور تو لیکن پر مگر کیونکہ کیوں کہ جس جو جن اس اسی ان انہیں انہوں وہ یا پھر بلکہ تاکہ یعنی جیسے جیسا کے کی کا کو سے میں نے ہے ہیں تھا تھی تھے ہی بھی'.split())
def easy(r):
    """The best 6 to 30 seconds of a recording in very common words, whole lines that can stand alone, or None."""
    best = None; S = r.segments
    for i, s in enumerate(S):
        first = words(s[3])
        if i and (S[i][0] - S[i-1][1] < .3 or not first or first[0] in LEANS_BACK): continue
        for j in range(i, len(S)):
            long = S[j][1] - s[0]
            if long > 30: break
            part = S[i:j+1]; text = [w for x in part for w in words(x[3])]
            if long < 6 or len(text) < 14 or j == i and len(text) < 18 or not text or text[-1] in HANGS: continue
            if j + 1 < len(S) and S[j+1][0] - S[j][1] < .3: continue
            if r.roles and len({x[2] for x in part}) < 2 or len(set(text)) < len(text) * .5: continue
            if not r.roles and sum(text[k:k+2] in (text[k+1:k+3], text[k+2:k+4], text[k+3:k+5]) for k in range(len(text) - 3)) > 1: continue   # stumbling
            if sum(max(0, b[0] - a[1]) for a, b in zip(part, part[1:])) > long * .35: continue
            n = need(part)
            # The start of a recording makes most sense on its own, and 12 to 25 seconds is worth more than 6.
            score = n + (0 if i == 0 else 300) + (300 if long < 9 else 0)
            if n <= EASY and fit(part) and (best is None or score < best[0]): best = (score, part)
    return r._replace(segments=best[1]) if best else None

def title(r):
    if r.state == 'Delhi': return 'Delhi'
    if r.district in ('Lucknow', 'Hyderabad'): return r.district
    if r.district.startswith('Mumbai') or r.district in ('Thane', 'Palghar'): return 'Mumbai'
    return r.state

INTEREST = {'Work': set('آفس دفتر نوکری باس کمپنی سیلری تنخواہ جاب میٹنگ انٹرویو ملازمت مینیجر منیجر پروجیکٹ کلیگ کاروبار بزنس'.split()),
            'Love and marriage': set('شادی دولہا دلہن محبت پیار نکاح شوہر بیوی رشتہ منگنی بارات بیاہ ولیمہ مہندی سہاگ'.split()),
            'Festivals': set('عید دیوالی ہولی تہوار رمضان بقرعید محرم کرسمس سویاں رنگ دشہرہ'.split()),
            'Family': set('امی ابو ماں باپ بھائی بہن دادی دادا نانی نانا بیٹا بیٹی بچے پاپا ممی خاندان چاچا'.split())}
def about(r):
    """Interests a recording is really about: three telling words, two of them different."""
    w = [x for s in r.segments for x in words(s[3])]
    return [k for k, v in INTEREST.items() if sum(x in v for x in w) >= 3 and len({x for x in w if x in v}) > 1]

def sound(path, long, lines):
    """What's wrong with a finished recording, judged without listening: its length, or lines of text over silence. Transcripts are sometimes timed past the end of the sound."""
    a = np.frombuffer(subprocess.run(['ffmpeg', '-nostdin', '-v', 'error', '-i', path, '-ac', '1', '-ar', '8000', '-f', 's16le', '-'], capture_output=True).stdout, np.int16).astype(float)
    if abs(len(a) / 8000 - long) > .3 or long < 5: return 'length'
    level = lambda x: 20 * np.log10(np.sqrt((x ** 2).mean()) + 1) if len(x) else 0
    return 'lines without sound' if sum(level(a[int(s * 8000):int(e * 8000)]) < level(a) - 22 for s, e in lines) > .2 * len(lines) else ''

def main():
    ap = argparse.ArgumentParser(); add = ap.add_argument
    add('packs'); add('folders', nargs='+'); add('--model', required=True); add('--nastaliq'); add('--out', default='dist'); add('--list'); add('--round', default='4', help='goes in the pack names; must be new, as published packs never change')
    add('--skip', default=''); add('--minutes', type=int, default=1500, help='most new minutes, easy ones aside')
    o = ap.parse_args(); model = devanagari.load(o.model); why = collections.Counter()
    if o.nastaliq: harvest.NASTALIQ = nastaliq.load(o.nastaliq)
    old = {json.loads(zipfile.ZipFile(z).read('pack.json'))['id'] for z in glob.glob(o.packs + '/*.zip')}
    if any(re.search(rf'-{o.round}(-\d+)?$', x) for x in old): sys.exit(f'Packs of round {o.round} are published already; choose another --round.')
    seen = {i for i, _, _ in coverage.held(o.packs)} | set(open(o.skip).read().split() if o.skip else [])
    pool = []
    for folder in o.folders:
        for l in open(f'{folder}/found.jsonl', encoding='utf8'):
            f = json.loads(l); d = f['metas'][0]; ident = 'x' + hashlib.sha1(f['id'].encode()).hexdigest()[:10]
            if ident in seen or f['id'] in seen: why['had already'] += 1; continue
            seen.add(ident); hindi = d['language'] == 'Hindi'
            r = harvest.make(f['metas'], [f"{folder}/{f['id']}.opus"], f['id'], 0.12)
            if not r or not os.path.exists(r.wavs[0]): why['faults or language'] += 1; continue
            if r.language: why[r.language] += 1; continue   # the checks below read Urdu and Hindi only
            if hindi and len(REGIONAL.findall(' '.join(s[4] for s in r.segments))) > 1 + r.seconds / 60: why['a regional language'] += 1; continue
            if r.roles:
                p = d.get('prompt') or ''; parts = '|'.join(p.split('|')[:2]).lower()
                if UNFIT_CALL.search(parts): why['a subject for a person to judge'] += 1; continue
                r = r._replace(topic=next((t for t, w in ERRANDS if re.search(w, parts)), 'Phone call'))
            if recited(r, ' '.join(x['text'] for m in f['metas'] for x in m['verbatim'])): why['likely read or learnt'] += 1; continue
            # Hindi from Bihar often follows the grammar of its own languages: worth hearing, but not to begin with.
            r = harvest.solid(r); short = easy(r) if not (hindi and r.state == 'Bihar') else None; kind = 'easy' if short else ''
            if short: r = short
            else:
                bad = harvest.good(r, False)
                if bad: why[bad] += 1; continue
                i = int(ident[1:5], 16) % 5
                r = harvest.excerpt(r, (40, 75, 110, 150, 180)[i])
                if r.segments[-1][1] - r.segments[0][0] < 12: why['too short to follow'] += 1; continue
                if r.segments[-1][1] - r.segments[0][0] > 240: why['no pause to stop at'] += 1; continue
                if not fit(r.segments): why['private or sensitive'] += 1; continue
            formal = 0
            if hindi: formal = harvest.NASTALIQ.text(' '.join(s[4] for s in r.segments))[1]
            else:
                u = sum(model.text(s[3])[1] * (s[1] - s[0]) for s in r.segments) / sum(s[1] - s[0] for s in r.segments)
                if u > .12: why['too many unknown words'] += 1; continue
            if hindi:
                if formal > .12: why['too many unknown words'] += 1; continue
                w = [x for s in r.segments for x in s[4].split()]; lean = [x for x in w if x in SANSKRIT]
                if len(set(lean)) >= 3 and len(lean) / len(w) > .035: kind = kind or 'formal'
                elif formal > .06: why['unknown words that are not Hindi either'] += 1; continue
            t = title(r); long = r.segments[-1][1] - r.segments[0][0]
            pool.append(dict(r=r, id=ident, title=t, kind=kind, hindi=hindi, seconds=long, need=need(r.segments), about=about(r), who=[m.get('speaker_id') for m in f['metas']], formal=formal))
    print(len(pool), 'to choose from,', round(sum(c['seconds'] for c in pool) / 3600, 1), 'hours; passed over', dict(why))
    # A place needs enough speakers to be worth a switch of its own.
    n = collections.Counter(c['title'] for c in pool); n.update(t for t in PLACES for _ in range(40)); pool = [c for c in pool if n[c['title']] >= 40 and c['title'] != 'Jammu Kashmir']
    # Greedy: the most useful next, less so the more there is like it already.
    have = collections.Counter(t for _, t, _ in coverage.held(o.packs)); picked = []; speakers = collections.Counter(); like = collections.Counter(); places = collections.Counter(); minutes = 0
    def base(c):
        r = c['r']; v = 3.0 * (c['kind'] == 'easy') + 1.5 * bool({'Work', 'Love and marriage'} & set(c['about'])) + .8 * bool({'Festivals', 'Family'} & set(c['about'])) + 1.2 * bool(r.roles)
        v += 1.5 * (c['title'] in ('Lucknow', 'Mumbai', 'Hyderabad')) + 1.0 * (c['title'] == 'Delhi' or r.district in AWADH) + 1.0 * (r.topic in ('Health', 'Work', 'Culture and history', 'Daily life', 'Booking a cab')) + .4 * (c['need'] < 1800)
        return v
    for c in pool: c['base'] = base(c) + (.5 * (c['seconds'] > 10) + .5 * bool(c['r'].prompt) if c['kind'] == 'easy' else 0)
    pool.sort(key=lambda c: (-c['base'], c['id']))
    for c in pool:
        r = c['r']; side = 'hindi' if c['hindi'] else 'urdu'; key = (c['title'], side, c['kind'], r.topic)
        cap = (14 if c['hindi'] else 25) if c['kind'] == 'easy' else 30 if c['kind'] == 'formal' else 35
        if any(speakers[w] >= (30 if c['title'] in ('Lucknow', 'Mumbai') or r.district in AWADH else 12 if c['title'] in ('Hyderabad', 'Delhi') else 8) for w in c['who'] if w): why['speaker full'] += 1; continue
        if like[key] >= cap: why['topic full'] += 1; continue
        if places[c['title'], side] >= SPEECH.get(c['title'] + (' Hindi' if c['hindi'] else ''), 150 if c['title'] not in ('Lucknow', 'Delhi', 'Hyderabad', 'Mumbai') else 9999): why['place full'] += 1; continue
        if c['kind'] != 'easy' and minutes >= o.minutes: why['enough'] += 1; continue
        like[key] += 1; places[c['title'], side] += 1; speakers.update(w for w in c['who'] if w); picked.append(c)
        if c['kind'] != 'easy': minutes += c['seconds'] / 60
    print(len(picked), 'chosen,', round(sum(c['seconds'] for c in picked) / 3600, 1), 'hours; passed over', dict(why))
    print('hours by language', {side: round(sum(c['seconds'] for c in picked if c['hindi'] == (side == 'hindi')) / 3600, 2) for side in ('urdu', 'hindi')})
    for name, k in (('place', lambda c: [c['title'] + (' hi' if c['hindi'] else '')]), ('kind', lambda c: [c['kind'] or 'usual']), ('topic', lambda c: [c['r'].topic]), ('about', lambda c: c['about']), ('calls', lambda c: [str(bool(c['r'].roles))]), ('district', lambda c: [c['r'].district])):
        n = collections.Counter(x for c in picked for x in k(c)); print(name, dict(n.most_common()))
    if o.list:
        with open(o.list, 'w', encoding='utf8') as f:
            for c in picked: r = c['r']; print(c['id'], r.id, c['title'], r.district, c['kind'], 'hi' if c['hindi'] else 'ur', r.topic, round(c['seconds'], 1), c['need'], round(c['formal'], 3), ' / '.join(('AB'[s[2]] + ': ' if r.roles else '') + (s[4] or s[3]) for s in r.segments), sep='\t', file=f)
        return
    work = tempfile.mkdtemp()
    def one(c): c['file'] = f"{work}/{c['id']}.ogg"; c['cut'] = harvest.encode(c['r'], c['file']); return c
    with concurrent.futures.ThreadPoolExecutor(3) as ex: list(ex.map(one, picked))
    groups = collections.defaultdict(list)
    for c in picked:
        ident, text, unknown = harvest.block(c['r'], *c['cut'], model)
        bad = sound(c['file'], c['cut'][1] - c['cut'][0], [tuple(map(float, re.findall(r'[\d.]+', l)[:2])) for l in text.split('\n') if l[0] == '='])
        if bad: print('left out', ident, bad); continue
        name = c['title'].lower().replace(' ', '-') + ('-hindi' if c['hindi'] else '') + ('-' + c['kind'] if c['kind'] else '') + '-' + o.round
        groups[name, c['title'], c['hindi']].append((c['cut'][1] - c['cut'][0], ident, text, c['file']))
    for (name, place, hindi), clips in sorted(groups.items()): harvest.write(clips, name, place, hindi, o.out)

if __name__ == '__main__': main()
