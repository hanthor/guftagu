#!/usr/bin/env python3
"""Turns a speech dataset into Guftagu packs: picks good recordings, trims and compresses them, and writes one zip per pack.

  harvest.py indicvoices <folder> --model m.pickle --pack lucknow --title Lucknow --state "Uttar Pradesh" --district Lucknow --out dist
  harvest.py retext <model.pickle> <pack.zip>...     harvest.py catalog <folder of packs> [<catalog.json> <base address>]
  harvest.py fetch <archive> | harvest.py survey found.tsv
  harvest.py fetch https://iv-release.objectstore.e2enetworks.net/dmu_release/v4_Urdu_train.tgz | harvest.py indicvoices - ...

With "-" the archive is read as a stream and only chosen recordings touch the disk, so size is no obstacle.
To add a dataset, write a reader like indicvoices() that yields Recording objects. The rest is shared.
"""
import argparse, collections, hashlib, http.client, io, json, os, re, subprocess, sys, tarfile, tempfile, time, unicodedata, urllib.request, wave, zipfile
from concurrent.futures import ThreadPoolExecutor
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import caf, coverage, devanagari, nastaliq, titles

FORMAT = 1
MAX_BYTES = 45_000_000
Recording = collections.namedtuple('Recording', 'id wavs seconds segments topic prompt state district gender age roles')
# segments: [(start, end, side, urdu, devanagari)], in seconds; devanagari is blank where it has to be made. wavs: one file, or one per side of a call.

# IndicVoices tasks that make good listening. Left out: self-introductions, lists of numbers and names, bank and ID services,
# and religion, law, government and news, which deserve a person's judgement before they go in a teaching app.
TOPICS = {'KYP - Cooking':'Cooking','KYP - Traveling':'Travel','DOI - Tourism':'Travel','KYP - Hiking/Trekking':'Travel','Daily Life':'Daily life','District Specific':'My district',
          'Product Review':'Things people bought','Language Specific':'The Urdu language','GK Questions':'General knowledge','Swiggy Prompts':'Ordering food','Ola/Uber Prompts':'Booking a cab',
          'DOI - Health':'Health','Health Services':'Health','KYP - Yoga':'Health','KYP - Running':'Sport and games','KYP - Games':'Sport and games','DOI - Sports':'Sport and games','KYP - Swimming':'Sport and games',
          'KYP - Biking':'Sport and games','KYP - Martial arts':'Sport and games','KYP - Rock climbing':'Sport and games','DOI - Entertainment':'Music and film','KYP - Singing':'Music and film','KYP - Dancing':'Music and film',
          'DOI - Art & Craft':'Art and craft','KYP - Drawing':'Art and craft','KYP - Painting':'Art and craft','KYP - Knitting and Stitchings':'Art and craft','KYP - Photography':'Art and craft','KYP - Sculpting (creating 3D art)':'Art and craft',
          'DOI - Culture':'Culture and history','DOI - History':'Culture and history','KYP - Reading':'Books and learning','KYP - Writing':'Books and learning','DOI - Education':'Books and learning',
          'DOI - Technology':'Technology','KYP - Technology':'Technology','DOI - Stem':'Technology','DOI - Business':'Work','DOI - Agriculture':'Nature and farming','DOI - Animal Husbandry':'Nature and farming','KYP - Gardening':'Nature and farming',
          'KYP - Fishing':'Nature and farming','KYP - Birdwatching':'Nature and farming','KYP - Astronomy':'Nature and farming','KYP - Star gazing':'Nature and farming'}
NUMBERS = set('زیرو صفر ایک دو تین چار پانچ چھ چھے سات آٹھ نو ڈبل'.split())
SENSITIVE = re.compile('آدھار|او ٹی پی|پین کارڈ|اکاؤنٹ نمبر|کھاتہ نمبر|پاس ورڈ|پن کوڈ|جی میل|ایٹ دا ریٹ|خودکشی|زنا|ریپ|قتل|بی جے پی|کانگریس|مودی|یوگی|چناو|ہتیا|بلاتکار|مندر|بھگوان|پاکستان|ہندو|طلاق|شراب|گالی')

DANGLING = set('اور کہ کے کی کا کو سے میں نے پر جو تو لیکن یا اگر جب بہت ایک ہم وہ یہ اس ان'.split())

def tidy(t):
    t = re.sub(r'\[[^\]]*\]|<[^>]*>', ' ', t)
    return re.sub(r'\s+', ' ', devanagari.clean(t)).strip(' ۔،')

def tidy_hindi(t):
    # Fillers and noises are tagged, and English words follow in brackets.
    t = re.sub(r'\[[^\]]*\]|<[^>]*>|\([^)]*\)|[A-Za-z<>]+', ' ', t)
    return re.sub(r'\s+', ' ', unicodedata.normalize('NFC', re.sub('[\u200b-\u200f]', '', t))).strip(' ।,')

NASTALIQ = None   # set by --nastaliq; needed only for recordings filed as Hindi

def indicvoices(src, sound=True):
    """Yields recordings from an unpacked folder or, for '-', a .tgz on standard input. Without [sound] the recordings themselves are skipped."""
    def make(metas, wavs, name):
        d = metas[0]
        if d['scenario'] == 'Conversation': topic, roles = 'Phone call', ['First speaker', 'Second speaker']
        else: topic, roles = TOPICS.get(d['task_name']), []
        if d['scenario'] == 'Read' or topic is None: return None
        if any((m.get('verification_report') or {}).get(k) for m in metas for k in
               ('unclear_audio','echo_present','chatter_persistent','wrong_language','book_read','objectionable_content','mispronunciation','long_pauses','reading_prompt')): return None
        raw = ' '.join(x['text'] for m in metas for x in m['verbatim'])
        if len(re.findall('unintelligible|child|horn|stammer|yelling|static', raw)) > 2 + d['audio_raw_duration'] / 40: return None
        p = d.get('prompt') or ''
        if d['language'] == 'Hindi':
            if not NASTALIQ: raise SystemExit('Hindi recordings need --nastaliq.')
            # The corrected transcript; the other spells words as they sounded.
            seg = sorted((x['start'], x['end'], i, NASTALIQ.text(h)[0], h) for i, m in enumerate(metas) for x in m['normalized'] for h in [tidy_hindi(x['text'])])
            # Speech full of words Urdu doesn't know is formal Hindi or a regional language, not everyday Hindustani.
            if NASTALIQ.text(' '.join(s[4] for s in seg))[1] > 0.06: return None
            if topic == 'The Urdu language': return None   # here they talk about Hindi
            p = ''
        else: seg = sorted((x['start'], x['end'], i, tidy(x['text']), '') for i, m in enumerate(metas) for x in m['verbatim'])
        return Recording(name, wavs, d['audio_raw_duration'], [s for s in seg if s[3]], topic, p if re.search('[\u0600-\u06ff]', p) and len(p) < 170 else '',
                         d['state'], d['district'], {'Male':'Man','Female':'Woman'}.get(d['gender'], ''), d['age_group'], roles)
    waiting = {}
    def pair(name, meta, wav):
        """Calls come as two files, one per side; hold the first until the second turns up."""
        if meta['scenario'] != 'Conversation': return make([meta], [wav], name)
        base, side = name[:-2], int(name[-1])
        waiting.setdefault(base, {})[side] = (meta, wav)
        if len(waiting[base]) < 2: return None
        got = waiting.pop(base)
        return make([got[0][0], got[1][0]], [got[0][1], got[1][1]], base)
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
                if sound:
                    with open(path, 'wb') as o: o.write(tar.extractfile(m).read())
            if len(half[name]) == 2:
                h = half.pop(name); r = pair(name, h['meta'], h['wav'])
                if r: yield r
                elif sound and h['meta']['scenario'] != 'Conversation': os.remove(h['wav'])

def loudness(path):
    """(signal-to-noise estimate in dB, share of clipped samples)"""
    with wave.open(path) as w:
        if w.getsampwidth() != 2: return 0, 1
        a = np.frombuffer(w.readframes(w.getnframes()), np.int16)[::w.getnchannels()].astype(float); h = w.getframerate() // 50
    if len(a) < h * 50: return 0, 1
    e = 20 * np.log10(np.sqrt((a[:len(a) // h * h].reshape(-1, h) ** 2).mean(1)) + 1)
    return np.percentile(e, 85) - np.percentile(e, 8), float((np.abs(a) > 32700).mean())

def good(r, sound=True):
    words = ' '.join(s[3] for s in r.segments).split()
    if len(r.segments) < 2 or len(words) < 12: return 'too little speech'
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
        snr, clip = loudness(w)
        if snr < 24 or clip > 0.0005: return 'noisy'
    return ''

def excerpt(r, limit):
    """The opening of a recording, up to the last pause before [limit] seconds."""
    n = 0
    for i, s in enumerate(r.segments):
        if s[1] - r.segments[0][0] <= limit and (i + 1 == len(r.segments) or r.segments[i + 1][0] - s[1] > 0.25) and s[3].split()[-1] not in DANGLING: n = i + 1
    return r._replace(segments=r.segments[:n]) if n else r

def encode(r, out):
    a = max(r.segments[0][0] - .35, 0); z = min(r.segments[-1][1] + .35, r.seconds)
    trim = f'atrim={a}:{z},asetpts=PTS-STARTPTS'; clean = 'highpass=f=80,afftdn=nr=10:nf=-40,loudnorm=I=-18:TP=-2:LRA=9,aresample=24000'
    g = f'[0:a]{trim},{clean}[o]' if len(r.wavs) == 1 else (f'[0:a]{trim}[x];[1:a]{trim}[y];[x]loudnorm=I=-18:TP=-2[p];[y]loudnorm=I=-18:TP=-2[q];'
        f'[p][q]amix=inputs=2:normalize=0,{clean}[o]')
    cmd = ['ffmpeg', '-nostdin', '-v', 'error', '-threads', '1', '-y'] + sum((['-i', w] for w in r.wavs), []) + ['-filter_complex', g, '-map', '[o]', '-ac', '1',
           '-map_metadata', '-1', '-c:a', 'libopus', '-b:a', '24k', '-page_duration', '60000', out]
    subprocess.run(cmd, check=True)
    return a, z

def step(sec): return 1 if sec < 15 else 2 if sec < 35 else 3 if sec < 70 else 4 if sec < 100 else 5 if sec < 125 else 6

def block(r, a, z, model):
    who = f'{r.gender}, {r.age}' if len(r.wavs) == 1 else 'Two people'
    ident = 'x' + hashlib.sha1(r.id.encode()).hexdigest()[:10]
    lines = [f'# {ident} | {step(z - a)} | {r.topic} | {r.district} | {who} | {z - a:.1f}' + ''.join(f' | {x}' for x in r.roles)]
    unknown = 0
    if r.prompt:
        p = tidy(r.prompt).replace('|', '/') ; q = '؟' if re.search('؟|\\?', r.prompt) else ''
        lines.append(f'@ {p.rstrip("؟?") + q} | {model.text(p.rstrip("؟?") + q)[0]}')
    for s, e, side, ur, dev in r.segments:
        if s >= z - .2: continue
        tag = 'AB'[side] + ': ' if r.roles else ''
        hi, u = (dev, 0) if dev else model.text(ur); unknown += u * (e - s)
        lines.append(f'= {max(0, s - a - .1):.2f} | {min(e - a + .1, round(z - a, 1)):.2f} | {tag}{ur} | {tag}{hi} | | ')
    return ident, '\n'.join(lines), unknown / sum(e - s for s, e, *_ in r.segments)

def retext(paths, model):
    """Writes the Devanagari of finished packs afresh, after spellings.txt or the model has changed. The sound is not touched."""
    for path in paths:
        with zipfile.ZipFile(path) as z: files = {n: z.read(n) for n in z.namelist()}
        if b'Urdu script made' in files['pack.json']: print(path, 'has its own Devanagari; left alone'); continue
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
    for f in sorted(os.listdir(folder)):
        if not f.endswith('.zip'): continue
        b = open(os.path.join(folder, f), 'rb').read(); z = zipfile.ZipFile(io.BytesIO(b)); i = json.loads(z.read('pack.json'))
        places = collections.Counter(l.split('|')[3].strip() for l in z.read('clips.txt').decode('utf8').splitlines() if l.startswith('#'))
        name = f"{i['id']}-v{i['version']}.zip" if base else f   # a published name never changes its contents
        packs.append({k: i[k] for k in ('id', 'title', 'version', 'clips', 'minutes')} | {'bytes': len(b), 'url': base + name, 'sha256': hashlib.sha256(b).hexdigest(), 'from': dict(places.most_common())})
    json.dump({'packs': packs} | titles.entry(out), open(out, 'w'), ensure_ascii=False, indent=1); print(len(packs), 'packs listed')

def fetch(url):
    """Copies a download to standard output, carrying on from the same byte whenever the connection drops."""
    at = 0; size = None; tries = 0
    while size is None or at < size:
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={'Range': f'bytes={at}-'}), timeout=60) as r:
                if r.status != 206: raise SystemExit('This server cannot resume a download.')
                size = int(r.headers['Content-Range'].rsplit('/', 1)[1])
                while b := r.read(1 << 20): sys.stdout.buffer.write(b); at += len(b); tries = 0
        except BrokenPipeError: return
        except (OSError, http.client.HTTPException) as e:
            tries += 1; print(f'dropped at {at} of {size}: {e}', file=sys.stderr, flush=True)
            if tries > 30: raise SystemExit('Gave up.')
            time.sleep(min(2 * tries, 30))

def survey(out):
    """Reads only the transcripts of an archive on standard input and lists every recording fit to use, sound quality aside. One line each:
    id, topic, state, district, seconds, who, sides, reason it was passed over (blank if fit)."""
    with open(out, 'w', encoding='utf8') as f:
        for r in indicvoices('-', False):
            print(r.id, r.topic, r.state, r.district, round(r.seconds, 1), f'{r.gender}, {r.age}', len(r.wavs), good(r, False), sep='\t', file=f, flush=True)

def main():
    if sys.argv[1:2] == ['fetch']: return fetch(sys.argv[2])
    if sys.argv[1:2] == ['survey']: return survey(sys.argv[2])
    if sys.argv[1:2] == ['retext']: return retext(sys.argv[3:], devanagari.load(sys.argv[2]))
    if sys.argv[1:2] == ['catalog']: return catalog(*sys.argv[2:5])
    ap = argparse.ArgumentParser(); add = ap.add_argument
    add('dataset', choices=['indicvoices']); add('source'); add('--model', required=True); add('--pack', required=True); add('--title', required=True)
    add('--state', action='append'); add('--district', action='append'); add('--not-district', action='append', default=[]); add('--unit', action='append', help='only topics of this unit of the course; repeat for more'); add('--limit', type=int, default=200); add('--per-topic', type=int, default=40); add('--out', default='dist')
    add('--nastaliq', help='model from nastaliq.py, for recordings filed as Hindi')
    add('--skip', default='', help='file of recording ids to leave out, one per line')
    add('--format', choices=['ogg', 'caf'], default='ogg', help='container for the Opus sound; the apps read only ogg so far')
    o = ap.parse_args(); model = devanagari.load(o.model); why = collections.Counter(); topics = collections.Counter(); chosen = []
    if o.nastaliq: globals()['NASTALIQ'] = nastaliq.load(o.nastaliq)
    want = {t for u in coverage.units() if u['id'] in o.unit for t in u['topics']} if o.unit else None
    skip = set(open(o.skip).read().split()) if o.skip else set()
    lengths = [14, 30, 0, 0, 30, 0]   # a ladder needs short rungs, so some recordings give only their opening
    for r in indicvoices(o.source):
        if len(chosen) >= o.limit: break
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
    clips.sort(); parts = [[]]; size = 0
    for c in clips:
        n = os.path.getsize(c[3])
        if size + n > MAX_BYTES: parts.append([]); size = 0
        parts[-1].append(c); size += n
    os.makedirs(o.out, exist_ok=True)
    for i, part in enumerate(parts):
        ident = o.pack + (f'-{i+1}' if len(parts) > 1 else ''); path = f'{o.out}/{ident}.zip'
        info = {'format': FORMAT, 'id': ident, 'version': 1, 'title': o.title, 'clips': len(part), 'minutes': round(sum(c[0] for c in part) / 60),
                'credit': 'IndicVoices by AI4Bharat', 'source': 'https://huggingface.co/datasets/ai4bharat/IndicVoices', 'licence': 'CC BY 4.0', 'licenceUrl': 'https://creativecommons.org/licenses/by/4.0/',
                'changes': 'Shortened, cleaned of noise and compressed. ' + ('Urdu script' if o.nastaliq else 'Devanagari') + ' made by machine.'}
        with zipfile.ZipFile(path, 'w', zipfile.ZIP_STORED) as zf:
            zf.writestr('pack.json', json.dumps(info, ensure_ascii=False, indent=1)); zf.writestr('clips.txt', '\n'.join(c[2] for c in part) + '\n')
            for c in part: zf.write(c[3], f'{c[1]}.{o.format}')
        print(path, info['clips'], 'clips', info['minutes'], 'min', os.path.getsize(path) // 1000, 'KB')
    print('topics', dict(topics)); print('passed over', dict(why))

if __name__ == '__main__': main()
