#!/usr/bin/env python3
"""Turns a speech dataset into Guftagu packs: picks good recordings, trims and compresses them, and writes one zip per pack.

  harvest.py indicvoices <folder> --model m.pickle --pack lucknow --title Lucknow --state "Uttar Pradesh" --district Lucknow --out dist
  harvest.py vaani <parquet file or folder> --nastaliq n.pickle ...   the same for Project Vaani's Hindi set, downloaded first (needs pyarrow)
  harvest.py retext <model.pickle> <pack.zip>...     harvest.py catalog <folder of packs> [<catalog.json> <base address>]
  harvest.py fetch <archive> | harvest.py survey found.tsv
  harvest.py fetch https://iv-release.objectstore.e2enetworks.net/dmu_release/v4_Urdu_train.tgz | harvest.py indicvoices - ...
  harvest.py common <common.txt> <pack.zip>...   the word list of Bengali packs, most frequent first
  harvest.py language <out folder> <pack.zip>...   the folder of a recordings-only Bengali language, from Bengali packs

Bengali recordings in IndicVoices need no model: their lines are in Bengali script, with the Devanagari left blank.
With "-" the archive is read as a stream and only chosen recordings touch the disk, so size is no obstacle.
To add a dataset, write a reader like indicvoices() that yields Recording objects. The rest is shared.
"""
import argparse, collections, glob, hashlib, http.client, io, json, os, re, shutil, subprocess, sys, tarfile, tempfile, time, unicodedata, urllib.request, wave, zipfile
from concurrent.futures import ThreadPoolExecutor
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bengali, caf, coverage, devanagari, nastaliq, titles

FORMAT = 1
MAX_BYTES = 45_000_000
CREDITS = {'indicvoices': ('IndicVoices by AI4Bharat', 'https://huggingface.co/datasets/ai4bharat/IndicVoices'),
           'vaani': ('Project Vaani by IISc and ARTPARK', 'https://huggingface.co/datasets/ARTPARK-IISc/Vaani')}
VAANI_GAP = 6400   # samples at 16 kHz: .4 s, over the .25 s that excerpt() takes for a pause
VAANI_COLUMNS = ['audio', 'language', 'speakerID', 'gender', 'state', 'district', 'transcript', 'referenceImage', 'UtteranceSequenceID']
Recording = collections.namedtuple('Recording', 'id wavs seconds segments topic prompt state district gender age roles gaps language heard', defaults=[(), '', ()])
# language: 'Bengali', or blank for Urdu and Hindi. heard: in Bengali, both transcripts as they came, for the filters.
# segments: [(start, end, side, urdu, devanagari)], in seconds; devanagari is blank where it has to be made. In Bengali, the text is where Urdu is
# and devanagari stays blank. wavs: one file, or one per side of a call.
# gaps: [(start, end)] of silence the reader put into the sound, which says nothing about how noisy the recording is.

# IndicVoices tasks that make good listening. Left out: self-introductions, lists of numbers and names, bank and ID services,
# and religion, law, government and news, which deserve a person's judgement before they go in a teaching app.
TOPICS = {'KYP - Cooking':'Cooking','KYP - Traveling':'Travel','DOI - Tourism':'Travel','KYP - Hiking/Trekking':'Travel','Daily Life':'Daily life','District Specific':'My district',
          'Product Review':'Things people bought','Language Specific':'The Urdu language','GK Questions':'General knowledge','Swiggy Prompts':'Ordering food','Ola/Uber Prompts':'Booking a cab',
          'DOI - Health':'Health','Health Services':'Health','KYP - Yoga':'Health','KYP - Running':'Sport and games','KYP - Games':'Sport and games','DOI - Sports':'Sport and games','KYP - Swimming':'Sport and games',
          'KYP - Biking':'Sport and games','KYP - Martial arts':'Sport and games','KYP - Rock climbing':'Sport and games','DOI - Entertainment':'Music and film','KYP - Singing':'Music and film','KYP - Dancing':'Music and film',
          'DOI - Art & Craft':'Art and craft','KYP - Drawing':'Art and craft','KYP - Painting':'Art and craft','KYP - Knitting and Stitchings':'Art and craft','KYP - Photography':'Art and craft','KYP - Sculpting (creating 3D art)':'Art and craft',
          'DOI - Culture':'Culture and history','DOI - History':'Culture and history','KYP - Reading':'Books and learning','KYP - Writing':'Books and learning','DOI - Education':'Books and learning',
          'DOI - Technology':'Technology','KYP - Technology':'Technology','DOI - Stem':'Technology','DOI - Business':'Work','DOI - Agriculture':'Nature and farming','DOI - Animal Husbandry':'Nature and farming','KYP - Gardening':'Nature and farming',
          'Cloth Shopping':'Things people bought','Electronic Shopping':'Things people bought','Movie and Show Booking':'Music and film','Railway Booking':'Travel','Flight Booking':'Travel','Gas Booking':'Daily life','KYP - Basic':'Daily life',
          'DOI - Geography':'My district','DOI - Poultry':'Nature and farming','KYP - Fishing':'Nature and farming','KYP - Birdwatching':'Nature and farming','KYP - Astronomy':'Nature and farming','KYP - Star gazing':'Nature and farming'}
NUMBERS = set('زیرو صفر ایک دو تین چار پانچ چھ چھے سات آٹھ نو ڈبل'.split())
SENSITIVE = re.compile('آدھار|او ٹی پی|پین کارڈ|اکاؤنٹ نمبر|کھاتہ نمبر|پاس ورڈ|پن کوڈ|جی میل|ایٹ دا ریٹ|خودکشی|زنا|ریپ|قتل|بی جے پی|کانگریس|مودی|یوگی|چناو|ہتیا|بلاتکار|مندر|بھگوان|پاکستان|ہندو|طلاق|شراب|گالی')

DANGLING = set('اور کہ کے کی کا کو سے میں نے پر جو تو لیکن یا اگر جب بہت ایک ہم وہ یہ اس ان'.split())

def tidy(t):
    t = re.sub(r'\[[^\]]*\]|<[^>]*>|[<>\[\]{}|]', ' ', t)
    return re.sub(r'\s+', ' ', devanagari.clean(t)).strip(' ۔،')

def tidy_hindi(t):
    # Fillers and noises are tagged, and English words follow in brackets.
    t = re.sub(r'\[[^\]]*\]|<[^>]*>|\([^)]*\)|[A-Za-z<>\[\]{}()|]+', ' ', t)
    return re.sub(r'\s+', ' ', unicodedata.normalize('NFC', re.sub('[\u200b-\u200f]', '', t))).strip(' ।,')

# Devanagari letters and digits, not the marks, dandas and signs. A line without one has no words, whatever else it shows.
LETTERS = '\u0904-\u0939\u0958-\u0961\u0972-\u097f'
WORDS = re.compile(f'[{LETTERS}\u0966-\u096f0-9]')

NASTALIQ = None   # set by --nastaliq; needed only for recordings filed as Hindi
FAULTS = ('unclear_audio','echo_present','chatter_persistent','wrong_language','book_read','objectionable_content','mispronunciation','long_pauses','reading_prompt','bad_extempore_quality','skipping_words')

def make(metas, wavs, name, foreign=0.06):
    """A Recording from the dataset's own description, or None if it isn't free speech on a topic we take. [foreign]: how many of its Hindi words may be unknown to Urdu."""
    d = metas[0]
    if d['scenario'] == 'Conversation': topic, roles = 'Phone call', ['First speaker', 'Second speaker']
    else: topic, roles = TOPICS.get(d['task_name']), []
    if d['scenario'] == 'Read' or topic is None: return None
    if any((m.get('verification_report') or {}).get(k) for m in metas for k in FAULTS): return None
    raw = ' '.join(x['text'] for m in metas for x in m['verbatim'])
    if len(re.findall('unintelligible|child|horn|stammer|yelling|static', raw)) > 2 + d['audio_raw_duration'] / 40: return None
    p = d.get('prompt') or ''; language = ''; heard = ()
    if len({m['language'] == 'Bengali' for m in metas}) > 1: return None   # one side of a call in Bengali, the other not
    if d['language'] == 'Bengali':
        language = 'Bengali'
        heard = tuple(' '.join(x['text'] for x in sorted((x for m in metas for x in m[k]), key=lambda x: x['start'])) for k in ('normalized', 'verbatim'))
        if d['task_name'] == 'Language Specific': topic = 'The Bengali language'
        # The corrected transcript, so that a word is spelled the same way each time.
        seg = sorted((x['start'], x['end'], i, t, '') for i, m in enumerate(metas) for x in m['normalized'] for t in [bengali.tidy(x['text'])] if bengali.LETTERS.search(t))
    elif d['language'] == 'Hindi':
        if not NASTALIQ: raise SystemExit('Hindi recordings need --nastaliq.')
        # The corrected transcript; the other spells words as they sounded.
        seg = sorted((x['start'], x['end'], i, NASTALIQ.text(h)[0], h) for i, m in enumerate(metas) for x in m['normalized'] for h in [tidy_hindi(x['text'])] if WORDS.search(h))
        # Speech full of words Urdu doesn't know is formal Hindi or a regional language, not everyday Hindustani.
        if NASTALIQ.text(' '.join(s[4] for s in seg))[1] > foreign: return None
        if topic == 'The Urdu language': return None   # here they talk about Hindi
        p = ''
    else: seg = sorted((x['start'], x['end'], i, tidy(x['text']), '') for i, m in enumerate(metas) for x in m['verbatim'])
    script = bengali.ANY if language else re.compile('[\u0600-\u06ff]')
    return Recording(name, wavs, d['audio_raw_duration'], [s for s in seg if s[3]], topic, p if script.search(p) and len(p) < 170 else '',
                     d['state'], d['district'], {'Male':'Man','Female':'Woman'}.get(d['gender'], ''), d['age_group'], roles, language=language, heard=heard)

def items(src, sound=True):
    """Yields (descriptions, sound files, name) from an unpacked folder or, for '-', a .tgz on standard input; a call has two of each, one per side."""
    waiting = {}
    def pair(name, meta, wav):
        """Calls come as two files, one per side; hold the first until the second turns up."""
        if meta['scenario'] != 'Conversation': return [meta], [wav], name
        base, side = name[:-2], int(name[-1])
        waiting.setdefault(base, {})[side] = (meta, wav)
        if len(waiting[base]) < 2:
            # Sides come close together. Many calls have only one in an archive, and those would fill the disk.
            if src == '-' and len(waiting) > 150: forget(w for _, w in waiting.pop(next(iter(waiting))).values())
            return None
        got = waiting.pop(base)
        return [got[0][0], got[1][0]], [got[0][1], got[1][1]], base
    if src != '-':
        for root, _, files in sorted(os.walk(src)):
            for f in sorted(files):
                if f.endswith('.json') and f[:-4] + 'wav' in files:
                    try: meta = json.load(open(os.path.join(root, f), encoding='utf8'))
                    except ValueError: continue
                    r = pair(f[:-5], meta, os.path.join(root, f[:-4] + 'wav'))
                    if r: yield r
        return
    tmp = tempfile.mkdtemp(); half = {}
    with tarfile.open(fileobj=sys.stdin.buffer, mode='r|gz') as tar:
        for m in tar:
            name, ext = os.path.splitext(os.path.basename(m.name))
            if not m.isfile() or ext not in ('.json', '.wav') or not re.fullmatch(r'[\w-]+', name): continue
            if ext == '.json': half.setdefault(name, {})['meta'] = json.load(tar.extractfile(m))
            else:
                path = os.path.join(tmp, name + '.wav'); half.setdefault(name, {})['wav'] = path
                # Nothing read aloud is wanted, so its sound needn't touch the disk.
                if sound and half[name].get('meta', {}).get('scenario') != 'Read':
                    with open(path, 'wb') as o: o.write(tar.extractfile(m).read())
            if len(half[name]) == 2:
                h = half.pop(name); r = pair(name, h['meta'], h['wav'])
                if r: yield r
            tar.members = []   # or every header stays in memory

def forget(wavs):
    for w in wavs:
        if os.path.exists(w): os.remove(w)

def indicvoices(src, sound=True):
    """Yields recordings from an unpacked folder or, for '-', a .tgz on standard input. Without [sound] the recordings themselves are skipped."""
    for metas, wavs, name in items(src, sound):
        r = make(metas, wavs, name)
        if r: yield r
        elif src == '-' and sound: forget(wavs)

def tidy_vaani(t):
    # "word {correction}" takes the correction; braces in Latin letters only gloss an English word. A dash marks a broken-off sentence.
    t = re.sub(r'[^\s{}]+\s*\{([^{}]*[%s][^{}]*)\}' % LETTERS, r'\1', t)
    t = re.sub(r'\{[^{}]*\}', ' ', t)   # whole, or a gloss's digits and punctuation would stay
    return tidy_hindi(re.sub('[–—]', ' ', t))

def pcm(sound):
    """The samples of one utterance as 16-bit mono at 16 kHz; ffmpeg converts whatever isn't so already."""
    try:
        with wave.open(io.BytesIO(sound)) as w:
            if (w.getnchannels(), w.getsampwidth(), w.getframerate()) == (1, 2, 16000): return w.readframes(w.getnframes())
    except (wave.Error, EOFError): pass
    return subprocess.run(FFMPEG + ['-i', 'pipe:0', '-ac', '1', '-ar', '16000', '-f', 's16le', 'pipe:1'], input=sound, capture_output=True, check=True).stdout

def vaani_rows(src):
    """The rows of a downloaded parquet file, or of every one under a folder."""
    import pyarrow.parquet   # only needed here
    files = sorted(glob.glob(os.path.join(src, '**', '*.parquet'), recursive=True)) if os.path.isdir(src) else [src]
    for f in files:
        for batch in pyarrow.parquet.ParquetFile(f).iter_batches(batch_size=64, columns=VAANI_COLUMNS): yield from batch.to_pylist()

def vaani(rows, keep):
    """Yields recordings from Project Vaani: what one speaker said about one picture. [keep] takes a state and a district."""
    if not NASTALIQ: raise SystemExit('Hindi recordings need --nastaliq.')
    tmp = tempfile.mkdtemp(); pictures = {}
    for i, d in enumerate(rows):
        state, district = (re.sub('(?<=[a-z])(?=[A-Z])', ' ', d[k] or '') for k in ('state', 'district'))
        if d['language'] != 'Hindi' or not keep(state, district): continue
        path = f'{tmp}/{i}'   # the sound waits on disk, as a picture's utterances may be far apart
        with open(path, 'wb') as o: o.write(d['audio']['bytes'])
        pictures.setdefault((d['speakerID'], d['referenceImage']), []).append((d['UtteranceSequenceID'], path, d['transcript'] or '', state, district, d['gender']))
    for n, ((speaker, picture), said) in enumerate(pictures.items()):
        said.sort()
        _, _, _, state, district, gender = said[0]; gender = {'Male':'Man', 'Female':'Woman'}.get(gender)
        hindi = [tidy_vaani(s[2]) for s in said]
        # Sound without its words would teach wrongly, and the app names every speaker.
        if not gender or not all(map(WORDS.search, hindi)) or NASTALIQ.text(' '.join(hindi))[1] > 0.06: continue
        # A short silence between utterances, so that excerpt() can cut there and words don't run together.
        sounds = []; segments = []; gaps = []; at = 0   # [at] counts samples
        for s, h in zip(said, hindi):
            if sounds: sounds.append(bytes(VAANI_GAP * 2)); gaps.append((at / 16000, (at + VAANI_GAP) / 16000)); at += VAANI_GAP
            with open(s[1], 'rb') as f: sounds.append(pcm(f.read()))
            end = at + len(sounds[-1]) // 2
            segments.append((at / 16000, end / 16000, 0, NASTALIQ.text(h)[0], h)); at = end
        if sum(len(re.findall('unintelligible|inaudible|UNKNOWN_SEGMENT', s[2])) for s in said) > 2 + sum(e - s for s, e, *_ in segments) / 40: continue
        path = f'{tmp}/{n}.wav'
        with wave.open(path, 'wb') as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(16000); w.writeframes(b''.join(sounds))
        yield Recording(f'vaani_{speaker}_{picture}', [path], at / 16000, segments, 'Describing pictures', '', state, district, gender, '', [], gaps)

def loudness(path, gaps=()):
    """(signal-to-noise estimate in dB, share of clipped samples, level of the speech in dB), leaving out the [gaps]."""
    with wave.open(path) as w:
        if w.getsampwidth() != 2: return 0, 1, 0
        a = np.frombuffer(w.readframes(w.getnframes()), np.int16)[::w.getnchannels()].astype(float); h = w.getframerate() // 50
        # Digital silence would pass for a very low noise floor.
        if gaps: a = np.delete(a, np.concatenate([np.arange(round(s * w.getframerate()), round(e * w.getframerate())) for s, e in gaps]))
    if len(a) < h * 50: return 0, 1, 0
    e = 20 * np.log10(np.sqrt((a[:len(a) // h * h].reshape(-1, h) ** 2).mean(1)) + 1)
    return np.percentile(e, 85) - np.percentile(e, 8), float((np.abs(a) > 32700).mean()), float(np.percentile(e, 85))

def good(r, sound=True):
    words = ' '.join(s[3] for s in r.segments).split()
    if len(r.segments) < 2 or len(words) < 12: return 'too little speech'
    if r.language:
        # Also what cleaning dropped, which the sound still says.
        texts = [' '.join(words)] + [t for h in r.heard for t in bengali.readings(h)]
        if any(map(bengali.SENSITIVE.search, texts)): return 'sensitive'
        if any(map(bengali.spells_a_number, texts)): return 'spells out a number'
    else:
        if SENSITIVE.search(' '.join(words)): return 'sensitive'
        run = 0
        for w in words:
            run = run + 1 if w in NUMBERS else 0
            if run >= 5: return 'spells out a number'
    talk = sum(e - s for s, e, *_ in r.segments)
    if not 1.2 < len(words) / talk < 4.2: return 'odd pace'
    if any(e - s > 25 for s, e, *_ in r.segments): return 'segment too long'
    if any(b[0] - a[1] > 8 for a, b in zip(r.segments, r.segments[1:])): return 'long gap'
    for w in r.wavs if sound else []:
        snr, clip, _ = loudness(w, r.gaps)
        if snr < 24 or clip > 0.0005: return 'noisy'
    return ''

def excerpt(r, limit):
    """The opening of a recording, up to the last pause before [limit] seconds."""
    n = 0
    for i, s in enumerate(r.segments):
        if s[1] - r.segments[0][0] <= limit and (i + 1 == len(r.segments) or r.segments[i + 1][0] - s[1] > 0.25) and (bengali.words(s[3])[-1] not in bengali.DANGLING if r.language else s[3].split()[-1] not in DANGLING): n = i + 1
    return r._replace(segments=r.segments[:n]) if n else r

FFMPEG = ['ffmpeg', '-nostdin', '-v', 'error', '-threads', '1', '-y']

def encode(r, out):
    a = max(r.segments[0][0] - .35, 0); z = min(r.segments[-1][1] + .35, r.seconds)
    trim = f'atrim={a}:{z},asetpts=PTS-STARTPTS'; clean = 'highpass=f=80,afftdn=nr=10:nf=-40,loudnorm=I=-18:TP=-2:LRA=9,aresample=24000'
    g = f'[0:a]{trim},{clean}[o]' if len(r.wavs) == 1 else (f'[0:a]{trim}[x];[1:a]{trim}[y];[x]loudnorm=I=-18:TP=-2[p];[y]loudnorm=I=-18:TP=-2[q];'
        f'[p][q]amix=inputs=2:normalize=0,{clean}[o]')
    cmd = FFMPEG + sum((['-i', w] for w in r.wavs), []) + ['-filter_complex', g, '-map', '[o]', '-ac', '1',
           '-map_metadata', '-1', '-c:a', 'libopus', '-b:a', '24k', '-page_duration', '60000', out]
    subprocess.run(cmd, check=True)
    return a, z

def step(sec): return 1 if sec < 15 else 2 if sec < 35 else 3 if sec < 70 else 4 if sec < 100 else 5 if sec < 125 else 6

def block(r, a, z, model):
    who = 'Two people' if r.roles else ', '.join(x for x in (r.gender, r.age) if x)
    ident = 'x' + hashlib.sha1(r.id.encode()).hexdigest()[:10]
    lines = [f'# {ident} | {step(z - a)} | {r.topic} | {r.district} | {who} | {z - a:.1f}' + ''.join(f' | {x}' for x in r.roles)]
    unknown = 0
    if r.prompt and r.language:
        p = bengali.tidy(r.prompt).rstrip('?')
        lines.append(f"@ {p}{'?' if '?' in r.prompt else ''} | ")
    elif r.prompt:
        p = tidy(r.prompt).replace('|', '/') ; q = '؟' if re.search('؟|\\?', r.prompt) else ''
        lines.append(f'@ {p.rstrip("؟?") + q} | {model.text(p.rstrip("؟?") + q)[0]}')
    for s, e, side, ur, dev in r.segments:
        if s >= z - .2: continue
        tag = 'AB'[side] + ': ' if r.roles else ''
        hi, u = (dev, 0) if dev or r.language else model.text(ur); unknown += u * (e - s)
        lines.append(f'= {max(0, s - a - .1):.2f} | {min(e - a + .1, round(z - a, 1)):.2f} | {tag}{ur} | {tag}{hi} | | ')
    return ident, '\n'.join(lines), unknown / sum(e - s for s, e, *_ in r.segments)

def retext(paths, model):
    """Writes the Devanagari of finished packs afresh, after spellings.txt or the model has changed. The sound is not touched."""
    for path in paths:
        with zipfile.ZipFile(path) as z: files = {n: z.read(n) for n in z.namelist()}
        if b'Urdu script made' in files['pack.json']: print(path, 'has its own Devanagari; left alone'); continue
        if bengali.ANY.search(files['clips.txt'].decode()): print(path, 'is Bengali, with no Devanagari to make; left alone'); continue
        out = []; long = 0
        for l in files['clips.txt'].decode().splitlines():
            c = [x.strip() for x in l[1:].split('|')]
            if l[0] == '#': long = float(c[5])
            if l[0] == '@': l = f'@ {c[0]} | {model.text(c[0])[0]}'
            if l[0] == '=':
                tag, ur = (c[2][:3], c[2][3:]) if re.match('[AB]: ', c[2]) else ('', c[2])
                if float(c[0]) >= long - .2: continue
                l = f'= {c[0]} | {min(float(c[1]), long):.2f} | {tag}{ur} | {tag}{model.text(ur)[0]} | | '
            out.append(l)
        info = json.loads(files['pack.json']); info['version'] += 1
        files['clips.txt'] = ('\n'.join(out) + '\n').encode(); files['pack.json'] = json.dumps(info, ensure_ascii=False, indent=1).encode()
        with zipfile.ZipFile(path + '.new', 'w', zipfile.ZIP_STORED) as z:
            for n, b in files.items(): z.writestr(n, b)
        os.replace(path + '.new', path); print(path, 'version', info['version'])

def catalog(folder, out=None, base=''):
    """Writes catalog.json, the list the app downloads. [base] is the address the packs are served from; empty means beside the list."""
    packs = []; out = out or os.path.join(folder, 'catalog.json')
    listed = {p['url']: p['sha256'] for p in json.load(open(out))['packs']} if base and os.path.exists(out) else {}
    for f in sorted(os.listdir(folder)):
        if not f.endswith('.zip'): continue
        b = open(os.path.join(folder, f), 'rb').read(); z = zipfile.ZipFile(io.BytesIO(b)); i = json.loads(z.read('pack.json'))
        if bengali.ANY.search(z.read('clips.txt').decode('utf8')): print(f, 'is Bengali; the list is for Urdu'); continue
        places = collections.Counter(l.split('|')[3].strip() for l in z.read('clips.txt').decode('utf8').splitlines() if l.startswith('#'))
        name = f"{i['id']}-v{i['version']}.zip" if base else f   # a published name never changes its contents
        if listed.get(base + name, hashlib.sha256(b).hexdigest()) != hashlib.sha256(b).hexdigest(): sys.exit(f'{name} is listed already with other contents: raise its version')
        packs.append({k: i[k] for k in ('id', 'title', 'version', 'clips', 'minutes')} | {'bytes': len(b), 'url': base + name, 'sha256': hashlib.sha256(b).hexdigest(), 'from': dict(places.most_common())})
    json.dump({'packs': packs} | titles.entry(out), open(out, 'w'), ensure_ascii=False, indent=1); print(len(packs), 'packs listed')

def common(out, packs):
    """Writes common.txt from the lines of Bengali packs: every word in them, the most frequent first."""
    count = collections.Counter()
    for path in packs:
        with zipfile.ZipFile(path) as z: lines = z.read('clips.txt').decode().splitlines()
        for l in lines:
            if l.startswith('='): count.update(bengali.words(re.sub('^[AB]: ', '', l[1:].split('|')[2].strip())))
    if not count: sys.exit('No Bengali words in these packs.')
    with open(out, 'w', encoding='utf8', newline='\n') as f: f.writelines(w + '\n' for w in sorted(count, key=lambda w: (-count[w], w)))
    print(out, len(count), 'words')

def language(out, packs):
    """Writes the folder of a recordings-only Bengali language from harvested packs. A dictionary/words.tsv already there is kept."""
    places = collections.Counter(); said = []
    for path in packs:
        with zipfile.ZipFile(path) as z: lines = z.read('clips.txt').decode().splitlines()
        places.update(l.split('|')[3].strip() for l in lines if l.startswith('#'))
        texts = [l[1:].split('|')[2] for l in lines if l.startswith('=')]
        if not all(map(bengali.ANY.search, texts)): sys.exit(f'{path} is not Bengali.')
        said += texts
    if not said: sys.exit('No Bengali words in these packs.')
    name, source = CREDITS['indicvoices']
    settings = ['name | Bengali', 'parts | recordings', 'scripts | beng', 'voices | bn-IN',
                ' | '.join(['places'] + sorted(places, key=lambda p: (-places[p], p))),
                f'recordings credit | {name}, CC BY 4.0. Shortened, cleaned of noise and compressed. | {source} | https://creativecommons.org/licenses/by/4.0/']
    files = {'language.txt': ''.join(l + '\n' for l in settings), 'voices.txt': '', 'times.txt': '', 'pace.txt': '', 'doubts.txt': ''}
    if not os.path.exists(f'{out}/dictionary/words.tsv'):
        files['dictionary/words.tsv'] = '# word\tDevanagari (blank)\troman\tparts\tsame\tnear\n'
    os.makedirs(f'{out}/dictionary', exist_ok=True)
    for f, text in files.items():
        with open(f'{out}/{f}', 'w', encoding='utf8', newline='\n') as o: o.write(text)
    common(f'{out}/common.txt', packs)

def fetch(url, at_once=4, chunk=32 << 20):
    """Copies a download to standard output in order, a few parts at a time, asking again for any part that drops."""
    def part(at, to):
        for tries in range(30):
            try:
                with urllib.request.urlopen(urllib.request.Request(url, headers={'Range': f'bytes={at}-{to - 1}'}), timeout=60) as r:
                    if r.status != 206: raise SystemExit('This server cannot resume a download.')
                    b = r.read(); size = int(r.headers['Content-Range'].rsplit('/', 1)[1])
                if len(b) == min(to, size) - at: return b, size
                raise OSError('cut short')
            except (OSError, http.client.HTTPException) as e:
                print(f'dropped at {at}: {e}', file=sys.stderr, flush=True); time.sleep(min(2 * tries + 1, 30))
        raise SystemExit('Gave up.')
    size = part(0, 1)[1]; ahead = collections.deque(); at = 0; began = time.time(); sent = 0
    with ThreadPoolExecutor(at_once) as ex:
        while at < size or ahead:
            while at < size and len(ahead) < at_once + 1: ahead.append(ex.submit(part, at, min(at + chunk, size))); at += chunk
            b = ahead.popleft().result()[0]
            try: sys.stdout.buffer.write(b); sys.stdout.buffer.flush()
            except BrokenPipeError: [f.cancel() for f in ahead]; return
            sent += len(b)
            if sent // chunk % 32 == 0: print(f'{sent / 1e9:.1f} of {size / 1e9:.1f} GB, {sent / 1e6 / (time.time() - began):.0f} MB/s', file=sys.stderr, flush=True)

def survey(out):
    """Reads only the transcripts of an archive on standard input and lists every recording fit to use, sound quality aside. One line each:
    id, topic, state, district, seconds, who, sides, reason it was passed over (blank if fit)."""
    with open(out, 'w', encoding='utf8') as f:
        for r in indicvoices('-', False):
            print(r.id, r.topic, r.state, r.district, round(r.seconds, 1), f'{r.gender}, {r.age}', len(r.wavs), good(r, False), sep='\t', file=f, flush=True)

def collect(folder, gigabytes=5.0, leave=5.5, crowd=40):
    """One pass over an archive on standard input that keeps everything worth choosing from: descriptions and compressed sound of what passes, in
    found.jsonl and *.opus, and a line on what doesn't in rest.tsv. At most [crowd] on one topic from one district.
    Stops saving sound at [gigabytes], or with [leave] free on the disk."""
    os.makedirs(folder, exist_ok=True); used = 0; why = collections.Counter(); full = False; have = collections.Counter()
    found = open(f'{folder}/found.jsonl', 'a', encoding='utf8'); rest = open(f'{folder}/rest.tsv', 'a', encoding='utf8')
    def judge(metas, wavs, name):
        d = metas[0]; r = make(metas, wavs, name, 0.15); bad = 'kind, faults or language' if r is None else ''; out = f'{folder}/{name}.opus'; size = 0
        if r: bad = good(solid(r), False)
        if not bad and (full or have[r.district, r.topic] >= crowd): bad = 'no room' if full else 'enough like it'
        if not bad:
            loud = [loudness(w) for w in wavs]
            if any(s < 24 or c > 0.0005 for s, c, _ in loud): bad = 'noisy'
        if not bad:
            have[r.district, r.topic] += 1
            graph = ['-ac', '1'] if len(wavs) == 1 else ['-filter_complex', ''.join(f'[{i}:a]volume={62 - l[2]:.1f}dB[s{i}];' for i, l in enumerate(loud)) + '[s0][s1]amix=inputs=2:normalize=0[o]', '-map', '[o]', '-ac', '1']
            subprocess.run(FFMPEG + sum((['-i', w] for w in wavs), []) + graph + ['-c:a', 'libopus', '-b:a', '32k' if r.roles else '64k', '-compression_level', '5', out], check=True); size = os.path.getsize(out)
        forget(wavs)
        return bad, size, json.dumps({'id': name, 'loud': None if bad else loud, 'metas': metas}, ensure_ascii=False), '\t'.join(map(str, (name, d['task_name'], d['state'], d['district'], round(d['audio_raw_duration'], 1), d['scenario'], bad)))
    jobs = collections.deque()
    def settle():
        nonlocal used, full
        bad, size, line, short = jobs.popleft().result(); why[bad or 'kept'] += 1; used += size
        print(line if not bad else short, file=rest if bad else found, flush=True)
        if not full and (used > gigabytes * 1e9 or shutil.disk_usage(folder).free < leave * 1e9): full = True; print('No more room; the rest is only listed.', flush=True)
        if sum(why.values()) % 500 == 0: print(dict(why), f'{used / 1e9:.2f} GB', flush=True)
    with ThreadPoolExecutor(3) as ex:
        archive = items('-')
        while True:
            try: metas, wavs, name = next(archive)
            except StopIteration: break
            except (tarfile.TarError, EOFError, OSError) as e: print('The archive broke off:', e, flush=True); break
            if metas[0]['scenario'] == 'Read': why['read aloud'] += 1; forget(wavs); continue
            jobs.append(ex.submit(judge, metas, wavs, name))
            while len(jobs) > 40: settle()
        while jobs: settle()
    print('done', dict(why), f'{used / 1e9:.2f} GB', flush=True)

def solid(r):
    """The longest stretch of [r] without a line over 25 seconds or a silence over 8."""
    runs = [[]]
    for s in r.segments:
        if s[1] - s[0] > 25: runs.append([]); continue
        if runs[-1] and s[0] - runs[-1][-1][1] > 8: runs.append([])
        runs[-1].append(s)
    return r._replace(segments=max(runs, key=lambda x: x[-1][1] - x[0][0] if x else 0))

def write(clips, pack, title, nastaliq_made, out, dataset='indicvoices', as_said=False, say={}):
    """Writes clips, each (seconds, id, text, sound file), as one pack, or several if it would be too big.
    [as_said]: the text is the dataset's own, with no second script made from it. [say]: what pack.json says instead, such as its credit."""
    clips.sort(); parts = [[]]; size = 0
    for c in clips:
        n = os.path.getsize(c[3])
        if size + n > MAX_BYTES: parts.append([]); size = 0
        parts[-1].append(c); size += n
    os.makedirs(out, exist_ok=True)
    credit, source = CREDITS[dataset]; joined = 'Utterances about one picture joined. ' if dataset == 'vaani' else ''
    made = '' if as_said else (' Urdu script' if nastaliq_made else ' Devanagari') + ' made by machine.'
    for i, part in enumerate(parts):
        ident = pack + (f'-{i+1}' if len(parts) > 1 else ''); path = f'{out}/{ident}.zip'
        info = {'format': FORMAT, 'id': ident, 'version': 1, 'title': title, 'clips': len(part), 'minutes': round(sum(c[0] for c in part) / 60),
                'credit': credit, 'source': source, 'licence': 'CC BY 4.0', 'licenceUrl': 'https://creativecommons.org/licenses/by/4.0/',
                'changes': joined + 'Shortened, cleaned of noise and compressed.' + made, **say}
        with zipfile.ZipFile(path, 'w', zipfile.ZIP_STORED) as zf:
            zf.writestr('pack.json', json.dumps(info, ensure_ascii=False, indent=1)); zf.writestr('clips.txt', '\n'.join(c[2] for c in part) + '\n')
            for c in part: zf.write(c[3], c[1] + os.path.splitext(c[3])[1])
        print(path, info['clips'], 'clips', info['minutes'], 'min', os.path.getsize(path) // 1000, 'KB')

def main():
    if sys.argv[1:2] == ['fetch']: return fetch(sys.argv[2])
    if sys.argv[1:2] == ['survey']: return survey(sys.argv[2])
    if sys.argv[1:2] == ['collect']:
        if len(sys.argv) > 3: globals()['NASTALIQ'] = nastaliq.load(sys.argv[3])
        return collect(sys.argv[2], crowd=int(sys.argv[4]) if len(sys.argv) > 4 else 40)
    if sys.argv[1:2] == ['retext']: return retext(sys.argv[3:], devanagari.load(sys.argv[2]))
    if sys.argv[1:2] == ['common']: return common(sys.argv[2], sys.argv[3:])
    if sys.argv[1:2] == ['language']: return language(sys.argv[2], sys.argv[3:])
    if sys.argv[1:2] == ['catalog']: return catalog(*sys.argv[2:5])
    ap = argparse.ArgumentParser(); add = ap.add_argument
    add('dataset', choices=list(CREDITS)); add('source'); add('--model', help='model from devanagari.py, for Urdu and Hindi recordings'); add('--pack', required=True); add('--title', required=True)
    add('--state', action='append'); add('--district', action='append'); add('--not-district', action='append', default=[]); add('--unit', action='append', help='only topics of this unit of the course; repeat for more'); add('--limit', type=int, default=200); add('--per-topic', type=int, default=40); add('--out', default='dist')
    add('--nastaliq', help='model from nastaliq.py, for recordings filed as Hindi')
    add('--skip', default='', help='file of recording ids to leave out, one per line')
    add('--format', choices=['ogg', 'caf'], default='ogg', help='container for the Opus sound; the apps read only ogg so far')
    o = ap.parse_args()
    if o.dataset == 'vaani' and not o.model: ap.error('Hindi recordings need --model.')
    model = devanagari.load(o.model) if o.model else None; why = collections.Counter(); topics = collections.Counter(); chosen = []
    if o.nastaliq: globals()['NASTALIQ'] = nastaliq.load(o.nastaliq)
    want = {t for u in coverage.units() if u['id'] in o.unit for t in u['topics']} if o.unit else None
    skip = set(open(o.skip).read().split()) if o.skip else set()
    lengths = [14, 30, 0, 0, 30, 0]   # a ladder needs short rungs, so some recordings give only their opening
    if o.dataset == 'vaani':
        found = vaani(vaani_rows(o.source), lambda state, district: (not o.state or state in o.state) and (not o.district or district in o.district) and district not in o.not_district)
    else: found = indicvoices(o.source)
    for r in found:
        if len(chosen) >= o.limit: break
        if not r.language and not o.model: raise SystemExit('Urdu and Hindi recordings need --model.')
        # Languages never share a pack. A model says the run is for Urdu and Hindi.
        if r.language and o.model:
            why[r.language] += 1
            if o.source == '-': forget(r.wavs)
            continue
        if o.state and r.state not in o.state or o.district and r.district not in o.district or r.district in o.not_district or r.id in skip or want is not None and r.topic not in want:
            if o.source == '-': [os.remove(w) for w in r.wavs]
            continue
        if topics[r.topic] >= o.per_topic:
            why['topic full'] += 1
            if o.source == '-': [os.remove(w) for w in r.wavs]
            continue
        bad = good(r)
        if bad:
            why[bad] += 1
            if o.source == '-': [os.remove(w) for w in r.wavs]
            continue
        cut = lengths[len(chosen) % 6]
        if cut and len(r.wavs) == 1:
            short = excerpt(r, cut)
            # Some speakers pause after a word or two; an opening like that isn't worth hearing alone.
            if short.segments[-1][1] - short.segments[0][0] >= 6 and sum(len(s[3].split()) for s in short.segments) >= 10: r = short
        topics[r.topic] += 1; chosen.append(r)
    work = tempfile.mkdtemp()
    def one(r):
        ident = 'x' + hashlib.sha1(r.id.encode()).hexdigest()[:10]; f = f'{work}/{ident}.ogg'
        a, z = encode(r, f)
        if o.format == 'caf':
            with open(f, 'rb') as i: b = caf.from_ogg(i.read())
            f = f'{work}/{ident}.caf'
            with open(f, 'wb') as i: i.write(b)
        return r, a, z, f
    with ThreadPoolExecutor(os.cpu_count()) as ex: done = list(ex.map(one, chosen))
    clips = []
    for r, a, z, f in done:
        ident, text, unknown = block(r, a, z, model)
        if unknown > 0.12: why['too many unknown words'] += 1; continue
        clips.append((z - a, ident, text, f))
    write(clips, o.pack, o.title, bool(o.nastaliq), o.out, o.dataset, as_said=not o.model)
    print('topics', dict(topics)); print('passed over', dict(why))

if __name__ == '__main__': main()
