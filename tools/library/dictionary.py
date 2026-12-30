#!/usr/bin/env python3
"""Makes the app's dictionary from Wiktionary's Hindi and Urdu entries.

  dictionary.py build <Hindi.jsonl> <Urdu.jsonl> <folder of packs> <out.tsv>
  dictionary.py check <out.tsv> <folder of packs>      how much it covers of the recordings and of each of the app's own texts
  dictionary.py finds <out.tsv> <folder of packs>      words and their headwords, for DictionaryTest: the app must find the same ones
  dictionary.py sample <out.tsv> <folder of packs> 50  random words from the recordings, to read by eye
  dictionary.py export-ours <words.tsv> <sheet.tsv> [folder of packs]   the unchecked (*) entries, with up to 2 sentences from the recordings
  dictionary.py import-ours <words.tsv> <sheet.tsv>   takes the * off the entries the sheet marks ok, here and in dictionary.txt

The two .jsonl files are the extracts at https://kaikki.org/dictionary/Hindi/ and /Urdu/ (made with wiktextract from the English Wiktionary, CC BY-SA 4.0).
Apart from the small words of grammar, which dictionary.txt puts plainly, and the words Wiktionary lacks, which dictionary.txt
adds and the file marks * until a fluent speaker has checked them, every meaning, label and synonym is Wiktionary's, cut to length. What is worked out here is which spelling in one script answers
to which in the other, which form belongs to which headword, and the order. The folder of packs holds the published packs unpacked, or their zips; it and the app's own texts
(stories, phrases, exercises) say which words matter.
"""
import collections, functools, glob, json, os, random, re, sys, unicodedata, zipfile
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from nastaliq import SURE, by_rule

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../app/src/main/assets/languages/ur')
HERE = os.path.dirname(os.path.abspath(__file__))

# ---- Spelling. The same rules as Dictionary.kt: a change here needs one there.
UR = str.maketrans({'ي':'ی','ى':'ی','ك':'ک','ه':'ہ','ة':'ہ','ۂ':'ہ','ۀ':'ہ','ۓ':'ے','ئ':'ی','ؤ':'و','أ':'ا','إ':'ا'})
def ur_key(s):
    s = unicodedata.normalize('NFC', s).translate(UR)
    return re.sub('[\u064b-\u0670]|[^\u0621-\u06d3 ]', '', s).strip()
HALF = re.compile('[ङञणनम]्(?=[कखगघचछजझटठडढतथदधपफबभ])')
def hi_key(s, dots=True):
    s = unicodedata.normalize('NFD', s).replace('ँ', 'ं').replace('-', ' ')
    s = HALF.sub('ं', s)
    s = re.sub('ये$', 'ए', re.sub('यी$', 'ई', re.sub('यें$', 'एं', s)))
    if not dots: s = s.replace('़', '')
    return re.sub('[^\u0900-\u0963 ]', '', s).strip()

# ---- What people say.
OWN = ('voices', 'phrases', 'dialogues', 'stories', 'topics', 'teacher', 'tales', 'make', 'real', 'rounds')
def lines(folder):
    """(Urdu, Devanagari) of every line in the packs, then in the app's own texts, whose lines count twice: once for a man and once for a woman speaking."""
    texts = [open(f, encoding='utf8').read() for f in sorted(glob.glob(f'{folder}/installed/*/clips.txt') or glob.glob(f'{folder}/*/clips.txt'))]
    texts = texts or [zipfile.ZipFile(f).read('clips.txt').decode() for f in sorted(glob.glob(f'{folder}/*.zip'))]
    for t in texts:
        for l in t.splitlines():
            if l.startswith('='): c = [re.sub('^[AB]: ', '', x.strip()) for x in l.split('|')]; yield 'pack', c[2], c[3]
    pair = re.compile('[\u0600-\u06ff]')
    for name in OWN:
        for l in open(f'{ASSETS}/{name}.txt', encoding='utf8'):
            c = [x.strip() for x in l.lstrip('=?*>+-~@<!.').split('|')]
            i = next((i for i, x in enumerate(c) if pair.search(x)), None)
            if l[0] == '#' or i is None or i + 1 >= len(c): continue
            for g in (1, 2): yield name, *(re.sub(r'\{([^/}]*)/([^}]*)\}', rf'\{g}', re.sub('^[AB]: ', '', x)) for x in (c[i], c[i + 1]))
def ur_words(s): return [w for w in (ur_key(x) for x in re.findall('[\u0600-\u06ff]+', re.sub('[۔،؟]', ' ', unicodedata.normalize('NFC', s)))) if w]
def hi_words(s): return [w for w in (hi_key(x) for x in re.findall('[\u0900-\u0963]+', s)) if w]
@functools.lru_cache(None)
def bones(s):
    """Consonants, alike in both scripts, to set the words of a line side by side."""
    out = ''
    for g, c in (('کखخकق', 'k'), ('گगغघ', 'g'), ('چचछ', 'c'), ('جजझذزضظژ', 'j'), ('تथतطٹटठ', 't'), ('دधदڈडढ', 'd'), ('ڑ', 'd'), ('نनणںंञङ', 'n'), ('پفपफ', 'p'), ('بबभ', 'b'), ('مम', 'm'), ('رर', 'r'), ('لल', 'l'), ('سصثशषسसش', 's')):
        for x in g: BONES[x] = c
    return ''.join(BONES.get(c, '') for c in s)
BONES = {}; bones('')
@functools.lru_cache(None)
def apart(a, b):
    row = list(range(len(b) + 1))
    for i, x in enumerate(a):
        new = [i + 1]
        for j, y in enumerate(b): new.append(min(new[j] + 1, row[j + 1] + 1, row[j] + (x != y)))
        row = new
    return row[-1]
def match(ur, hi):
    """Pairs of (Urdu word, Devanagari word) that stand for each other one to one."""
    if len(ur) == len(hi): return list(zip(ur, hi))
    x = [bones(w) for w in ur]; y = [bones(w) for w in hi]; cost = {(0, 0): (0, None)}
    for i in range(len(x) + 1):
        for j in range(len(y) + 1):
            for p, q in ((1, 1), (1, 2), (2, 1), (1, 3), (3, 1), (1, 0), (0, 1)):
                if (i - p, j - q) in cost:
                    c = cost[i - p, j - q][0] + apart(''.join(x[i - p:i]), ''.join(y[j - q:j])) + (2 if not p or not q else .4 * (p + q - 2))
                    if (i, j) not in cost or c < cost[i, j][0]: cost[i, j] = (c, (p, q))
    i, j = len(x), len(y); out = []
    while i or j:
        p, q = cost[i, j][1]
        out.append((' '.join(ur[i - p:i]), ' '.join(hi[j - q:j]))); i -= p; j -= q
    return out[::-1]
def texts(folder):
    """How often each pair of spellings stands in each text; all the packs are one."""
    out = collections.defaultdict(collections.Counter)
    for kind, u, h in lines(folder): out[kind].update(match(ur_words(u), hi_words(h)))
    return out
def as_written(folder):
    """The way each Urdu spelling is mostly written, since ur_key takes دکھائی and دکھایی for one: by that key, where hamzas are used."""
    seen = collections.Counter(w for _, u, _ in lines(folder) for w in re.findall('[\u0621-\u06d3]+', unicodedata.normalize('NFC', u).replace('ي', 'ی').replace('ك', 'ک')))
    best = {}
    for w, _ in seen.most_common(): best.setdefault(ur_key(w), w)
    return {k: w for k, w in best.items() if re.search('[ئؤ]', w)}
def corpus(folder):
    """How often each pair of spellings is said: in recordings, and altogether."""
    of = texts(folder)
    return of['pack'] + of['voices'], sum(of.values(), collections.Counter())

# ---- Wiktionary.
KINDS = {'noun':'n', 'name':'name', 'verb':'v', 'adj':'adj', 'adv':'adv', 'pron':'pron', 'num':'num', 'det':'det', 'postp':'post', 'prep':'post', 'conj':'conj', 'particle':'part', 'intj':'intj', 'phrase':'phrase', 'prep_phrase':'phrase', 'suffix':'suf', 'contraction':'phrase'}
NOT_FORMS = {'romanization', 'table-tags', 'inflection-template', 'class', 'canonical', 'Urdu', 'Hindi', 'Devanagari', 'error-unknown-tag', 'comparative', 'superlative', 'misspelling', 'transliteration'}
class Lexeme:
    def __init__(self, lang, e):
        self.lang, self.kind = lang, KINDS[e['pos']]
        self.ur, self.hi, self.ro, self.gender = [], [], '', ''
        self.senses, self.points, self.same, self.near = [], [], [], []     # points: headwords this is only a form or another spelling of
        self.forms = set()                                                   # (script, spelling, roman)
        self.table = False
    def __repr__(self): return f'<{self.lang} {self.hi[:1]} {self.ur[:1]} {self.kind} {self.senses[:1]}>'

def gender(e, senses):
    x = ' '.join(h.get('expansion', '') for h in e.get('head_templates', []))
    m = re.search(r'\)\s+(m|f)\b(?:\s*(?:or|by sense|,)?\s*(m|f)\b)?', x)
    got = {g for g in (m.groups() if m else ()) if g}
    if not got: got = {'masculine':'m', 'feminine':'f'}.keys() & {t for s in senses[:1] for t in s.get('tags', [])}; got = {t[0] for t in got}
    return 'mf' if len(got) == 2 else next(iter(got), '')

# Glosses that only point at another entry: "nuqtaless form of ख़ुश (xuś)", "synonym of अगर (agar, “if”)", "plural of ادب (adab);: greetings".
POINTS = re.compile(r'^(?:an? )?(?P<how>[\w /-]*?(?:form|spelling|synonym|inflection|plural|singular|genitive|imperative|indicative|variant|emphatic|ellipsis|participle|stem|hyperforeignism)[\w /-]*) of (?P<to>[\u0600-\u06ff\u0900-\u097f\u064b-\u0670 -]+?)\s*(?:\((?P<said>[^)]*)\))?(?P<rest>\s*[;:,].*|\s+-\s.*)?$')
GRAMMAR = re.compile(r'\b(stem|singular|plural|participle|infinitive|indicative|imperative|subjunctive|oblique|vocative|perfective|perfect|conjunctive|genitive|masculine|feminine|person)\b')
def pointed(gloss):
    """(kind, headword, meaning given on the spot) if a gloss only points elsewhere."""
    m = POINTS.match(gloss)
    if not m: return None
    quoted = re.search('“([^”]+)”', m['said'] or '')
    rest = (m['rest'] or '').strip(' ;:,-')
    if GRAMMAR.search(rest): rest = ''
    return 'same' if 'synonym' in m['how'] else 'alt', m['to'].strip(), rest or (quoted[1] if quoted and 'synonym' in m['how'] else '')

def spellings_of(form):
    for x in re.split('[،,/]', form):
        x = x.strip()
        if x: yield x

def read(path, lang):
    out = []
    own, other = (('hi', 'ur') if lang == 'Hindi' else ('ur', 'hi'))
    key = {'hi': hi_key, 'ur': ur_key}
    for l in open(path, encoding='utf8'):
        e = json.loads(l)
        if e['pos'] not in KINDS: continue
        x = Lexeme(lang, e); w = unicodedata.normalize('NFC', e['word'])
        getattr(x, own).append(w); x.forms.add((own, key[own](w), ''))
        for s in e['senses']:
            tags = set(s.get('tags', [])); to = [f['word'] for f in s.get('form_of', []) + s.get('alt_of', [])]
            text = ': '.join(g.strip(' :') for g in s.get('glosses', [])); at = pointed(text) if not tags & {'no-gloss', 'empty-gloss'} else None
            if to: x.points += [(key[own](t), 'alt' if 'alt_of' in s else 'form') for t in to]
            elif at and at[0] == 'alt' and not at[2]: x.points.append((key['ur' if re.search('[\u0600-\u06ff]', at[1]) else 'hi'](at[1]), 'alt'))
            if at and at[0] == 'same': x.same.append(at[1]); text = at[2] or '=' + at[1]   # filled in from that entry later
            elif at: text = at[2]
            if text and (not to or at and at[2]) and not tags & {'no-gloss', 'empty-gloss', 'morpheme'}:
                x.senses.append((text, frozenset(tags) - {'formal', 'imperative'} if at else frozenset(tags), s.get('qualifier', ''), tuple(s.get('topics', []))))
                x.same += [y['word'] for y in s.get('synonyms', [])]; x.near += [y['word'] for y in s.get('related', []) + s.get('derived', [])]
        x.senses = [t for t in x.senses if not (x.kind == 'name' and re.search('given name|surname', t[0]))]
        x.same += [y['word'] for y in e.get('synonyms', [])]; x.near += [y['word'] for y in e.get('related', []) + e.get('derived', [])]
        x.gender = gender(e, e['senses']) if x.kind == 'n' else ''
        for f in e.get('forms', []):
            tags = set(f.get('tags', []))
            if 'romanization' in tags and not x.ro: x.ro = f['form']
            if tags & {'Urdu', 'Hindi', 'Devanagari'} and not tags & {'table-tags'}:
                for s in spellings_of(f['form']):
                    script = 'ur' if re.search('[\u0600-\u06ff]', s) else 'hi' if re.search('[\u0900-\u0963]', s) else ''
                    if script and script == other: getattr(x, other).append(re.sub('[\u064b-\u0655\u0670\u0640]', '', unicodedata.normalize('NFC', s))); x.forms.add((other, key[other](s), ''))
            if tags & NOT_FORMS or x.kind == 'n' and 'source' not in f and tags & {'feminine', 'masculine'} and not tags & {'plural'}: continue
            if 'source' in f: x.table = True
            ro = f.get('roman', '').split(',')
            for i, s in enumerate(spellings_of(f['form'])):
                if ' ' in s or '-' in s or f['form'] in ('no-table-tags', '-', '—'): continue
                k = key[own](s)
                if k: x.forms.add((own, k, ro[i].strip() if i < len(ro) else ''))
        if x.kind == 'suf' and not x.senses: continue
        x.forms = {f for f in x.forms if not f[1].startswith('ख़ोशि')}   # a slip on the Urdu pages for خوشیاں
        out.append(x)
    # Wiktionary has the forms of ख़ुशी only at the name Khushi: they are those of the noun "happiness" too.
    word = lambda x: ((x.hi if lang == 'Hindi' else x.ur) or [''])[0]
    tables = {word(x): x for x in out if x.kind == 'name' and x.table}
    for x in out:
        if x.kind == 'n' and not x.table and word(x) in tables: x.forms |= tables[word(x)].forms
    return out

# ---- Entries: one spelling of a word, with everything it can be.
class Part:
    """What a headword is as one part of speech."""
    def __init__(self, kind, gender): self.kind, self.gender, self.senses, self.forms, self.weight, self.table = kind, gender, [], set(), 1.0, False
class Entry:
    def __init__(self): self.heard = False; self.hi, self.ur, self.ro, self.parts, self.same, self.near, self.alts = collections.Counter(), collections.Counter(), {}, {}, [], [], set()
    def head(self, script):
        c = getattr(self, script); return max(c, key=c.get) if c else ''

OLD = {'archaic', 'obsolete', 'dated'}; RARE = {'rare', 'uncommon', 'nonce-word'}
# Wiktionary's labels, in the plain words the app shows. The first that fits is used; the rude ones come first so that none is ever lost.
LABELS = [('slur', {'slur', 'ethnic slur'}), ('vulgar', {'vulgar'}), ('insult', {'derogatory', 'offensive'}), ('old', OLD), ('rare', RARE), ('slang', {'slang', 'Internet'}), ('bookish', {'literary', 'poetic', 'formal'}), ('casual', {'colloquial', 'informal'}),
          ('local', {'regional', 'dialectal', 'Bombay', 'Delhi'}), ('image', {'figuratively', 'metonymically', 'metaphoric'}), ('polite', {'polite', 'honorific', 'euphemistic'})]
# Meanings that Wiktionary doesn't always label as rude.
# English words that are rude in themselves, for meanings that Wiktionary gives without a label.
RUDE = re.compile(r'\b(fuck\w*|cunt|whore|slut|bitch|bastard|motherfucker|sisterfucker|dick|pussy|arse|asshole|smart-arse|shit|faggot|fag|nigger|negro|goddamn)\b', re.I)
def label(sense):
    text, tags, qualifier, _ = sense; tags = set(tags) | {t.strip() for t in qualifier.split(',')}
    got = next((n for n, w in LABELS if tags & w), '')
    if got in ('slur', 'vulgar', 'insult'): return got
    return 'vulgar' if RUDE.search(text) else got
def tidy(text):
    text = re.sub(r'\s+', ' ', text.replace('#', '').replace('|', '/').replace('[', '(').replace(']', ')').replace('\t', ' ')).strip(' .:;')
    text = re.sub(r'^marks a recipient or beneficiary: for\b.*', 'for', text)
    text = re.sub(r'^\(?(an? )?auxiliary verb\)?: ', 'helping verb: ', text)
    text = re.sub(r'^ye, (?=you)|(?<=^you), ye\b', '', text).replace('mid-level formality and grammatically plural', 'to friends and equals; the verb is plural').replace('formal, polite and grammatically plural', 'polite; the verb is plural')
    text = re.sub(r'^third-person subjective or objective personal pronoun, exclusively used for the Islamic prophet Muhammad: he$', 'he, of the Prophet Muhammad', text)
    if len(text) > 110:   # cut at the last comma or bracket that leaves a whole thought
        cut = max(text[:110].rfind(c) for c in (', ', '; ', ' (')); text = text[:cut if cut > 30 else 107].rstrip(' ,;') + '…'
    return text
def content(text): return {w[:5] for w in re.findall('[a-z]{3,}', re.sub(r'\([^)]*\)', '', text.lower()))} - {'the', 'and', 'for', 'with', 'one', 'someb', 'somet', 'someo'}

WHO = set('میں تو تم آپ ہم وہ یہ وے یے मैं तू तुम आप हम वह यह वे ये'.split())
def merge(H, U, every):
    """Puts the Hindi and Urdu entries for one word together, and gives each form to its headword."""
    pairs = collections.defaultdict(collections.Counter)
    for (u, h), n in every.items():
        if ' ' not in u and ' ' not in h: pairs[h][u] += n; pairs['ur', u][h] += n
    entries = []; by = collections.defaultdict(list)
    def add(x):
        if not x.hi:   # an Urdu entry that gives no Devanagari: take what the recordings have, if they are clear about it
            c = pairs['ur', ur_key(x.ur[0])].most_common(1)
            if not c or c[0][1] < 2: return
            x.hi = [c[0][0]]
        if not x.ur:
            c = pairs[hi_key(x.hi[0])].most_common(1)
            if c and c[0][1] >= 2: x.ur = [c[0][0]]; x.heard = True
        urs = {ur_key(u) for u in x.ur}
        for k in dict.fromkeys(hi_key(h) for h in x.hi):
            e = next((e for e in by[k] if not urs or not e.ur or urs & {ur_key(u) for u in e.ur}), None)
            if e: break
        else: e = Entry(); e.heard = getattr(x, 'heard', False); entries.append(e)
        first = 3 if x.lang == 'Hindi' else 2
        for i, h in enumerate(x.hi):
            if x.lang == 'Hindi' or not e.hi or hi_key(h) in {hi_key(y) for y in e.hi}: e.hi[h] += first if i == 0 else 1
            if e not in by[hi_key(h)]: by[hi_key(h)].append(e)
        for i, u in enumerate(x.ur): e.ur[u] += (3 if x.lang == 'Urdu' else 2) if i == 0 else 1
        if x.ro: e.ro.setdefault(x.lang, x.ro)
        e.same += x.same; e.near += x.near
        # Two Hindi entries stay apart unless they are said alike and have one gender: चीनी is sugar, and also someone from China.
        name = x.kind + x.gender + x.ro; mine = set().union(*(content(t[0]) for t in x.senses))
        like = [q for q in e.parts.values() if q.kind == x.kind and q.lang != x.lang and (not q.gender or not x.gender or set(q.gender) & set(x.gender))]
        if x.kind == 'v': x.forms = {t for t in x.forms if t[1] not in WHO}   # the row headings of Wiktionary's tables
        p = max(like, key=lambda q: (len(mine & set().union(*(content(t[0]) for t in q.senses))), q.ro == x.ro, q.gender == x.gender), default=None)
        if p and len(like) > 1 and p.ro != x.ro and not mine & set().union(*(content(t[0]) for t in p.senses)): p = None
        p = p or e.parts.get(name)
        if not p: p = e.parts[name] = Part(x.kind, x.gender); p.ro = x.ro; p.lang = x.lang
        p.gender = p.gender or x.gender; p.forms |= x.forms | {('hi', hi_key(h), x.ro) for h in x.hi} | {('ur', ur_key(u), x.ro) for u in x.ur}; p.table |= x.table
        for s in x.senses:
            if not any(content(s[0]) & content(t[0]) or s[0] == t[0] for t in p.senses) or x.lang == p.lang and s not in p.senses: p.senses.append(s)
    for x in H + U:
        if x.senses: add(x)
    # Spellings and forms that have entries of their own only to say what they belong to.
    heads = collections.defaultdict(list)
    for e in entries:
        for h in e.hi: heads['hi', hi_key(h)].append(e)
        for u in e.ur: heads['ur', ur_key(u)].append(e)
    left = [x for x in H + U if x.points]
    for _ in range(3):
        for x in left:
            own = 'hi' if x.lang == 'Hindi' else 'ur'
            for to, how in set(x.points):
                for e in heads[own, to]:
                    p = next((p for p in e.parts.values() if p.kind == x.kind), None) or (next(iter(e.parts.values())) if how == 'alt' or len(e.parts) == 1 else None)
                    if not p: continue
                    p.forms |= {(s, k, r) for s, k, r in x.forms}
                    if how == 'alt':
                        e.alts |= {k for _, k, _ in x.forms}
                        for h in x.hi: heads['hi', hi_key(h)].append(e) if e not in heads['hi', hi_key(h)] else None
                        for u in x.ur: heads['ur', ur_key(u)].append(e) if e not in heads['ur', ur_key(u)] else None
                        for u in x.ur:
                            if not e.ur: e.ur[u] += 1
    for e in entries:   # "the same as X": X's own first meanings
        for p in e.parts.values():
            for i, t in enumerate(p.senses):
                if t[0].startswith('='):
                    to = next((o for o in heads['ur' if re.search('[\u0600-\u06ff]', t[0]) else 'hi', (ur_key if re.search('[\u0600-\u06ff]', t[0]) else hi_key)(t[0][1:])] if o is not e), None)
                    got = next((x for q in to.parts.values() for x in q.senses if q.kind == p.kind and x[0][0] != '='), None) if to else None
                    p.senses[i] = got and (got[0], got[1] | t[1], *got[2:])
            p.senses = [t for t in p.senses if t]
        e.parts = {k: p for k, p in e.parts.items() if p.senses}
    return [e for e in entries if e.parts], heads

def choices():
    """dictionary.txt: what a person decided where Wiktionary leaves it open."""
    out = collections.defaultdict(list)
    for l in open(os.path.join(HERE, 'dictionary.txt'), encoding='utf8'):
        if l.strip() and l[0] != '#': c = [x.strip() for x in l.split('|')]; out[c[0]].append(c[1:])
    return out
def conjugate(ur, hi):
    """The spellings of a verb of our own, given as بگاڑنا and बिगाड़ना, the headword first."""
    u, h = ur[:-2], hi[:-2]; long = h.endswith('ा')
    ends = [('نا', 'ना'), ('نے', 'ने'), ('نی', 'नी'), ('تا', 'ता'), ('تے', 'ते'), ('تی', 'ती'), ('تیں', 'तीं'), ('', ''), ('کر', 'कर'), ('کے', 'के')] + (
        [('یا', 'या'), ('ئے', 'ए'), ('ئی', 'ई'), ('ئیں', 'ईं'), ('ؤ', 'ओ'), ('ؤں', 'ऊं'), ('ئیں', 'एं'), ('ئیے', 'इए'), ('ئے', 'एगा'), ('ئے', 'एगी'), ('ئیں', 'एंगे'), ('ئیں', 'एंगी')] if long else
        [('ا', 'ा'), ('ے', 'े'), ('ی', 'ी'), ('یں', 'ीं'), ('و', 'ो'), ('وں', 'ूं'), ('یں', 'ें'), ('یے', 'िए'), ('ے', 'ेगा'), ('ے', 'ेगी'), ('یں', 'ेंगे'), ('یں', 'ेंगी')])
    return list(dict.fromkeys(u + a for a, _ in ends)), list(dict.fromkeys(h + b for _, b in ends))
def add_ours(entries, heads, chosen):
    """Our own additions: spellings that belong to a headword, and the few words marked as unchecked."""
    for e in entries:
        for h, kind in chosen['drop']:   # "adj raw": only the adjective with "raw" among its meanings
            kind, _, word = kind.partition(' ')
            if h in e.hi: e.parts = {k: p for k, p in e.parts.items() if p.kind != kind or word and not any(word in t[0] for t in p.senses)}
    entries[:] = [e for e in entries if e.parts]
    for h, kind, meanings, *only in chosen['mean']:
        got = [(e, k, p) for e in entries if h in e.hi for k, p in e.parts.items() if p.kind == kind]
        if not got: print('nothing to reword', h, kind); continue
        e, key, p = got[0]; p.senses = [(m.strip(), frozenset(), '', ()) for m in re.split(r';(?![^(]*\))', meanings)]
        for k in [k for k, q in e.parts.items() if q is not p and (only or q.kind == kind)]: p.forms |= e.parts.pop(k).forms
    for words, of in chosen['not']:   # headings of Wiktionary's tables that its extract takes for forms, and forms of other words
        bad = {f(w) for w in words.split(',') for f in (ur_key, hi_key)} - {''}
        for e in entries:
            if of in e.hi or of == '*' and 'ख़बर' not in e.hi and not bad & {f(w) for w in (*e.hi, *e.ur) for f in (ur_key, hi_key)}:
                for p in e.parts.values(): p.forms = {f for f in p.forms if f[1] not in bad}
    for ur, hi, to in chosen['form']:
        e = next((e for e in heads['hi', hi_key(to)] if e.parts), None)
        if not e: print('no headword', to); continue
        p = next(iter(e.parts.values()))
        p.forms |= {('ur', ur_key(u), '') for u in ur.split(',')} | {('hi', hi_key(h), '') for h in hi.split(',')}
    for row, size in [(r, 3) for r in chosen['loan']] + [(r, 4) for r in chosen['gap']]:
        if row[size:] not in ([], ['checked']): sys.exit(f'after the meaning only "checked" may follow: {" | ".join(row)}')
        ur, hi, *kind, meaning = row[:size]
        e = Entry(); e.ours = e.heard = True; e.checked = len(row) > size; us, hs = ur.split(','), hi.split(','); kind = (kind[0].split() if kind else ['loan']) + ['']
        if kind[0] == 'v' and len(hs) == 1: us, hs = conjugate(ur, hi)
        for i, u in enumerate(us): e.ur[u] = len(us) - i
        for i, h in enumerate(hs): e.hi[h] = len(hs) - i
        p = e.parts['ours'] = Part(kind[0], kind[1]); p.senses = [(meaning, frozenset(), '', ())]; p.forms = {('ur', ur_key(u), '') for u in us} | {('hi', hi_key(h), '') for h in hs}
        entries.append(e)

def split_off(a, b):
    n = 0
    while n < min(len(a), len(b)) and a[n] == b[n]: n += 1
    return a[n:], b[n:]
def teach_endings(entries):
    """How the ending of a form in Devanagari is written in Urdu, learnt from words whose forms Wiktionary has in both."""
    seen = collections.defaultdict(collections.Counter); right = total = 0
    for e in entries:
        H, U = hi_key(e.head('hi')), ur_key(e.head('ur'))
        for p in e.parts.values():
            ur = collections.defaultdict(set)
            for s, k, r in p.forms:
                if s == 'ur' and r: ur[r].add(k)
            for s, k, r in p.forms:
                if s == 'hi' and r and len(ur.get(r, ())) == 1: seen[p.kind, split_off(H, k)][split_off(U, next(iter(ur[r])))] += 1
    return {k: c.most_common(1)[0][0] for k, c in seen.items() if c.most_common(1)[0][1] >= 2}
def spell(e, p, k, endings):
    """The Urdu spelling of a form that is known only in Devanagari, or None."""
    H, U = hi_key(e.head('hi')), ur_key(e.head('ur')); t = endings.get((p.kind, split_off(H, k)))
    return None if not t or not U.endswith(t[0]) else U[:len(U) - len(t[0])] + t[1]

class Finder:
    """Which entries a word may belong to; the same steps as Dictionary.find in the app."""
    def __init__(self, entries):
        self.hi, self.bare, self.ur = (collections.defaultdict(dict) for _ in range(3))
        for e in entries:
            for p in e.parts.values():
                for s, k, _ in p.forms:
                    if s == 'hi': self.hi[k][e, p] = 1; self.bare[k.replace('़', '')][e, p] = 1
                    else: self.ur[k][e, p] = 1
    def parts(self, u, h):
        a = self.hi.get(h) or self.bare.get(h.replace('़', '')) or {}; b = self.ur.get(u) or {}
        both = [x for x in a if x in b]
        if both or a or b: return both or list(a) or list(b)
        # Urdu writes the postposition or the ending apart: آپ کو, کریں گے.
        return self.parts(u.split()[0], h.split()[0]) if ' ' in u or ' ' in h else []

# Little words are said far more than the rare nouns spelt like them: میں is "in", not a bleat.
LIKELY = {'post': 6, 'conj': 6, 'pron': 6, 'det': 4, 'part': 6, 'num': 3, 'adv': 1.5, 'intj': .5, 'suf': .3, 'name': .1}
def weigh(entries, every, rounds=25):
    """Shares out every word said among the headwords it may belong to. Each headword is weighed by its forms that can't be mistaken for another's, and each
    form by how often words of its kind take it: کھانا is far more often food than "to eat", though کھانا "to eat" is said more in all."""
    f = Finder(entries); uses = [(n, w, f.parts(*w)) for w, n in every.items()]; uses = [x for x in uses if x[2]]
    head = {e: hi_key(e.head('hi')) for e in entries}
    def shape(e, p, h): return p.kind, split_off(head[e], (h.split() or ['-'])[0])[1]
    def fair(p):
        lab = [label(s) for s in p.senses]
        return (.05 if lab and all(l in ('old', 'rare', 'vulgar', 'slur', 'insult') for l in lab) else 1) * LIKELY.get(p.kind, 1)
    prior = {p: fair(p) for e in entries for p in e.parts.values()}
    kinds = collections.Counter(); shapes = collections.Counter()
    for n, (_, h), c in uses:
        if len(c) == 1: kinds[c[0][1].kind] += n; shapes[shape(*c[0], h)] += n
    def takes(e, p, h): return (shapes[shape(e, p, h)] + 1) / (kinds[p.kind] + 50)
    w = collections.defaultdict(lambda: 1.0)
    for _ in range(rounds):
        new = collections.defaultdict(float); k2 = collections.Counter(); s2 = collections.Counter()
        for n, (_, h), c in uses:
            q = [(w[p] + .5) * prior[p] * takes(e, p, h) for e, p in c]; total = sum(q)
            for (e, p), x in zip(c, q): x *= n / total; new[p] += x; k2[p.kind] += x; s2[shape(e, p, h)] += x
        w, kinds, shapes = new, k2, s2
    for e in entries:
        for p in e.parts.values(): p.weight = w[p]; p.first = (w[p] + .5) * prior[p] * takes(e, p, head[e])
        e.weight = sum(p.weight for p in e.parts.values())
    best = {}
    for n, word, c in uses: best[word] = max(c, key=lambda x: (w[x[1]] + .5) * prior[x[1]] * takes(*x, word[1]))
    return f, best

def pick(best, entries, chosen):
    """A person's choice of word for a spelling wins over the count."""
    want = {hi_key(f): re.fullmatch(r'([^a-z]+) (\w+) ?(.*)', to).groups() for f, to in chosen['pick']}; by = collections.defaultdict(list)
    for e in entries:
        for h in e.hi: by[hi_key(h)].append(e)
    found = {}
    for f, (h, kind, word) in want.items():
        found[f] = next(((e, p) for e in by[hi_key(h)] for p in e.parts.values() if p.kind == kind and (not word or any(re.search(rf'\b{word}\b', s[0]) for s in p.senses))), None)
        if not found[f]: sys.exit(f'no such word for "pick | {f} | {h} {kind} {word}"; there is ' + str([(p.kind, [s[0] for s in p.senses]) for e in by[hi_key(h)] for p in e.parts.values()]))
        e, p = found[f]
        if word: p.senses.sort(key=lambda s: not re.search(rf'\b{word}\b', s[0]))   # the meaning that was chosen goes first
        if word: t, tags, *rest = p.senses[0]; p.senses[0] = (t, frozenset(tags) - {'figuratively'}, *rest)   # everyday, so not worth calling an image
        for g, _ in ((g, 0) for s, g, _ in p.forms if s == 'hi' and g == f): break
        else: p.forms.add(('hi', f, ''))
    return found

# ---- The app's roman, as in Roman.kt, and Wiktionary's put the same way, which knows better which short vowels are said.
sys.path.insert(0, os.path.join(HERE, '../../agent'))
from corpus import USUAL, roman as by_ear
def app_roman(hi, ro):
    if not ro or hi in USUAL or ' ' in hi: return ''
    r = unicodedata.normalize('NFC', re.split('[,/]', ro)[0]).replace('a͠i', 'aĩ').replace('a͠u', 'aũ')
    r = unicodedata.normalize('NFD', r)
    r = re.sub('([aeiou])(\u0304?)\u0303(?=[pb])', r'\1\2m', r); r = re.sub('([aeiou])(\u0304?)\u0303', r'\1\2n', r)
    r = r.replace('ch', 'CHH').replace('c', 'ch').replace('CHH', 'chh')
    for a, b in (('s\u0301', 'sh'), ('s\u030c', 'sh'), ('z\u030c', 'zh'), ('s\u0323', 'sh'), ('g\u0307', 'gh'), ('x', 'kh'), ('r\u0323', 'd'), ('r\u0325', 'ri'), ('r\u0301', 'ri'), ('a\u0304', 'aa'), ('i\u0304', 'ee'), ('u\u0304', 'oo')): r = r.replace(a, b)
    r = re.sub('[^a-z -]', '', r.lower()).replace('ie', 'iye')
    r = re.sub('[a-z]{3,}', lambda m: re.sub('ee$', 'i', re.sub('aa$', 'a', m[0])), r)
    return '' if r == by_ear(hi) else r

SHOWN = 5   # meanings kept for one part of speech
def order(senses):
    """Wiktionary's order, with what is rude, old or rare after the rest."""
    late = {'slur': 3, 'vulgar': 3, 'insult': 2, 'old': 2, 'rare': 1}
    once = {tidy(s[0]): s for s in reversed(senses)}   # the first of those that read the same once shortened
    return sorted((s for s in senses if once[tidy(s[0])] is s), key=lambda s: late.get(label(s), 0))[:SHOWN]
HEADER = """# Hindi and Urdu dictionary for Guftagu. NOT under the app's MIT licence: this file is under CC BY-SA 4.0, https://creativecommons.org/licenses/by-sa/4.0/ (see LICENSE.txt beside it).
# Adapted from Wiktionary, https://en.wiktionary.org, by its contributors: each word's page there lists them in its history. Taken from the extracts of 30 October 2026 at https://kaikki.org/dictionary/Hindi/ and /Urdu/.
# Changed: Hindi and Urdu entries joined, meanings shortened and limited to five, labels put in plain words, forms gathered under headwords, order by how often a word comes in Guftagu's recordings and its own texts. Entries marked * are Guftagu's own and unchecked.
# Made by tools/library/dictionary.py. Columns, by tab: Urdu, Devanagari, roman if it isn't by rule, parts, words with the same meaning, related words (the last two in Devanagari).
# A part: part of speech and gender # [label]meaning # … ~ its other forms in Devanagari ~ in Urdu. Parts are set apart by |. A form with ! belongs first to this word.
"""
def write(entries, best, every, chosen, asked, out):
    picked = pick(best, entries, chosen); saying = {h: collections.Counter() for h in ()}
    for e in entries:
        ps = list(e.parts.values()); H = hi_key(e.head('hi')); mine = picked.get(H)
        mine = mine[1] if mine and mine[0] is e else None
        if len(ps) > 1: ps = [p for p in ps if p is mine or p.kind != 'name' or 'language' in p.senses[0][0]] or ps   # a word that is also someone's name or a place
        e.list = sorted(ps, key=lambda p: (p is not mine, -getattr(p, 'first', 0)))
    # What a learner may look for: everything heard, and other words with both spellings that aren't only names, rarities or numerals.
    def wanted(e):
        if not e.ur and e.weight <= 0 and not any(e is x for x, _ in picked.values()) or not hi_key(e.head('hi')) or re.search('[०-९]', e.head('hi')): return False
        if getattr(e, 'ours', False) or e.weight > .5 or any(e is x for x, _ in picked.values()): return True
        good = [p for p in e.list if p.kind not in ('name', 'suf') and any(label(s) not in ('old', 'rare', 'vulgar', 'slur', 'insult') for s in p.senses)]
        return bool(good) and len(e.head('hi').split()) <= 3
    keep = sorted((e for e in entries if wanted(e)), key=lambda e: (-round(e.weight, 1), hi_key(e.head('hi'))))
    row = {}; 
    for e in keep:
        for h in e.hi: row.setdefault(hi_key(h), e)
        for u in e.ur: row.setdefault(('ur', ur_key(u)), e)
    # Many words share a spelling (شیر is a lion, a couplet and, in Persian, milk), so a synonym counts only if the two entries mean the same or each lists the other.
    def mean(e): return set().union(*(content(t[0]) for p in e.list[:2] for t in order(p.senses)[:3]), set())
    def alike(a, b): return bool(mean(a) & mean(b))
    def known(words, e): return list(dict.fromkeys(x for x in (row.get(('ur', ur_key(w)) if re.search('[\u0600-\u06ff]', w) else hi_key(w)) for w in words) if x and x is not e))
    for e in keep: e.told = known(e.same, e)
    for e in keep: e.like = [o for o in e.told if alike(e, o) or e in o.told]
    for e in keep:
        for o in list(e.like):
            if e not in o.like: o.like.append(e)
    used = {('ur', u.split()[0]) for u, _ in every if u} | {('hi', h.split()[0]) for _, h in every if h}
    said = {'ur': collections.Counter(), 'hi': collections.Counter()}
    for (u, h), n in every.items():
        for s, w in (('ur', u), ('hi', h)):
            for x in w.split()[:1]: said[s][x] += n
    # The forms met most stand first, which is how the app shows them.
    def often(s, forms): return sorted(forms, key=lambda k: (-said[s][k], len(k), k))
    written = {h: u for u, h in chosen['spell']}
    at = {e: i for i, e in enumerate(keep)}
    # The app takes the first headword in the file for a spelling; where that is the wrong one, the right one is marked.
    f = Finder(keep); marks = set()
    for w in every:
        c = [x for x in f.parts(*w) if x[1] in x[0].list]; h = w[1].split()[0] if w[1] else ''
        if len(c) < 2: continue
        right = picked.get(w[1]) or best.get(w)
        first = min(c, key=lambda x: (at[x[0]], x[0].list.index(x[1])))
        if right and right[0] in at and right in c and right != first: marks.add((right[1], w[1]))
    for h, right in picked.items():
        if right[0] in at: marks.add((right[1], h))
    with open(out, 'w', encoding='utf8') as o:
        o.write(HEADER)
        for e in keep:
            H = e.head('hi'); U = written.get(H) or e.ur and (asked.get(ur_key(e.head('ur')), e.head('ur')) if e.heard else e.head('ur')) or SURE.get(H) or next((u for (u, h), _ in every.most_common() if h == hi_key(H) and ' ' not in u and bones(u) == bones(h)), '') or by_rule(H)
            ro = next((r for r in (app_roman(H, e.ro.get(l, '')) for l in ('Hindi', 'Urdu')) if r), '') if 'Hindi' not in e.ro else app_roman(H, e.ro['Hindi'][:-1] if e.ro['Hindi'].endswith('a') and e.ro['Hindi'][:-1] == e.ro.get('Urdu', '').strip('’‘ʿ') else e.ro['Hindi'])
            parts = []
            for p in e.list:
                heard = lambda s, k: e.weight > .5 and not re.search('(वाल[ाीे]ं?|इयो|इयेगा|येगा|एंग|ीं|ो)$|(یو|ییگا)$', k) or (s, k) in used
                hi = often('hi', {k for s, k, _ in p.forms if s == 'hi' and k and ' ' not in k and heard(s, k)} - {hi_key(H)} | {k for q, k in marks if q is p}); ur = often('ur', {k for s, k, _ in p.forms if s == 'ur' and k and ' ' not in k and heard(s, k)} - {ur_key(U)})
                hi = [('!' if (p, k) in marks else '') + k for k in hi if ' ' not in k]
                name = ('*' if getattr(e, 'ours', False) and not e.checked else '') + p.kind + (' ' + p.gender if p.gender else '')
                parts.append('#'.join([name] + [(f'[{label(s)}]' if label(s) else '') + tidy(s[0]) for s in order(p.senses)]) + '~' + ' '.join(hi) + '~' + ' '.join(ur))
            like = sorted(e.like, key=lambda x: at[x])[:6]; near = [x for x in known(e.near, e) if x not in like][:6]
            o.write('\t'.join([U.replace('ي', 'ی').replace('ك', 'ک'), unicodedata.normalize('NFC', H).lstrip('-'), ro, '|'.join(parts), ','.join(x.head('hi') for x in like), ','.join(x.head('hi') for x in near)]) + '\n')
    return keep
def build(hindi, urdu, folder, out):
    said, every = corpus(folder); chosen = choices()
    entries, heads = merge(read(hindi, 'Hindi'), read(urdu, 'Urdu'), every)
    endings = teach_endings(entries)
    for e in entries:
        if e.ur:
            for p in e.parts.values(): p.forms |= {('ur', u, r) for s, k, r in p.forms if s == 'hi' for u in [spell(e, p, k, endings)] if u}
    add_ours(entries, heads, chosen)
    f, best = weigh(entries, every)
    print(len(write(entries, best, every, chosen, as_written(folder), out)), 'headwords,', round(os.path.getsize(out) / 1e6, 2), 'MB')

class Book:
    """The finished file, read the way the app reads it (Dictionary.kt)."""
    def __init__(self, path):
        self.rows = []; self.hi, self.bare, self.ur = (collections.defaultdict(list) for _ in range(3))
        for l in open(path, encoding='utf8'):
            if l[0] == '#': continue
            u, h, ro, parts, same, near = l.rstrip('\n').split('\t'); row = (u, h, ro, []); self.rows.append(row)
            for i, p in enumerate(parts.split('|')):
                g, hs, us = p.split('~'); row[3].append(g.split('#'))
                for k in [hi_key(h)] * bool(h) + hs.split():
                    first = k[0] == '!'; k = k.lstrip('!')
                    for m, key in ((self.hi, k), (self.bare, k.replace('़', ''))): m[key].insert(0, (row, i, True)) if first else m[key].append((row, i, False))
                for k in [ur_key(u)] * bool(u) + us.split(): self.ur[k].append((row, i, False))
    def find(self, u, h):
        a = self.hi.get(h) or self.bare.get(h.replace('़', '')) or []; b = self.ur.get(u) or []; at = {(id(r), i) for r, i, _ in b}
        got = next((x for x in a if x[2]), None) or next((x for x in a if (id(x[0]), x[1]) in at), None) or next(iter(a or b), None)
        return got or (self.find(u.split()[0], h.split()[0]) if (' ' in u or ' ' in h) and u and h else None)
def check(path, folder):
    book = Book(path); said, every = corpus(folder); total = sum(said.values()); order = [w for w, _ in said.most_common()]
    ours = lambda r: r[0][3][0][0][0] == '*'
    hit = {w: book.find(*w) for w in every}
    print(f'{len(book.rows)} headwords; {len(said)} different words in the recordings, said {total} times')
    print(f'with a meaning: {sum(n for w, n in said.items() if hit[w]) / total:.1%} of what is said ({sum(n for w, n in said.items() if hit[w] and ours(hit[w])) / total:.1%} from our own unchecked entries)')
    for a, b in ((0, 100), (100, 500), (500, 1000), (1000, 2000), (2000, 4000), (4000, 10**6)):
        band = order[a:b]; print(f'  words {a + 1}-{min(b, len(order))}: {sum(bool(hit[w]) for w in band) / len(band):.1%} of the words, {sum(said[w] for w in band if hit[w]) / sum(said[w] for w in band):.1%} of the times said')
    common = [l.strip() for l in open(os.path.join(ASSETS, 'common.txt'), encoding='utf8') if l.strip()]; ur = {u: w for w in every for u in w[0].split()[:1]}
    print(f'  common.txt: {sum(bool(book.ur.get(ur_key(w)) or ur.get(ur_key(w)) and hit[ur[ur_key(w)]]) for w in common) / len(common):.1%} of {len(common)} forms')
    for name, words in texts(folder).items():
        print(f'  {name}: {sum(n for w, n in words.items() if hit[w]) / sum(words.values()):.1%} of what is said, {sum(bool(hit[w]) for w in words) / len(words):.1%} of {len(words)} words')
    print('  most said without one:', ' '.join([w[1] or w[0] for w in order if not hit[w]][:40]))
def finds(path, folder):
    book = Book(path); said, _ = corpus(folder); words = [w for w, _ in said.most_common(6000)]
    for w in words[:300] + random.Random(3).sample(words[300:], 500):
        r = book.find(*w); print(w[0], w[1], f'{r[0][1]}|{r[1]}' if r else '|', sep='|')
def sample(path, folder, n, seed=7):
    """Any of the 2,000 most said words, each as likely as the next."""
    book = Book(path); said, _ = corpus(folder); words = [w for w, _ in said.most_common(2000)]
    for w in random.Random(seed).sample(words, n):
        r = book.find(*w); print(w[0], w[1], '→', f'{r[0][1]} | ' + ' '.join(r[0][3][r[1]][:1]) + ': ' + '; '.join(r[0][3][r[1]][1:4]) if r else 'NOTHING')

# Read by eye: after these words of a headword, the phrases in which the recordings say another one, though no spelling shows it.
OTHER_WORD = {'साइड': ('वेब साइड',), 'शोज़': ('या शोज़ या चप्पल',), 'डील': ('डील कंपनी',), 'क्लिक': ('बर्ड क्लिक',), 'टाई': ('टाई टूल्स',), 'हमल': ('नक़्ल व हमल', 'हमल व नक़्ल')}
def examples(folder, rows, wanted):
    """For each of these rows of words.tsv, up to 2 sentences from the recordings that say it: the shortest of at least 4 words,
    those with its own Urdu spelling first. Devanagari alone is not enough: the transcripts are misspelt and words are spelt alike."""
    said = sorted({(len(hi_words(h)), h, u) for kind, u, h in lines(folder) if kind == 'pack'})
    spelt = []; claimed = collections.Counter(); heads = collections.Counter()
    for c in rows:
        parts = [p.split('~') for p in c[3].split('|')]
        head = ur_key(c[0]), hi_key(c[1]); heads[head] += 1
        us = {head[0], *(k for p in parts for k in p[2].split())} - {''}
        spelt.append((head, us, {head[1], *(k.lstrip('!') for p in parts for k in p[1].split())}))
        claimed.update({u.replace(' ', '') for u in us})
    exact, close = ([[] for _ in wanted] for _ in range(2)); want = collections.defaultdict(list)
    for i, n in enumerate(wanted):
        head, us, hs = spelt[n]
        if heads[head] > 1: continue   # another row is written the same in both scripts, so a sentence may say that one
        skip = [f' {" ".join(hi_words(x))} ' for x in OTHER_WORD.get(rows[n][1], ())]
        for k in hs: want[k].append((i, head[1], {u.replace(' ', '') for u in us}, skip))
    def variant(a, b): return bones(a) == bones(b) and apart(a, b) == 1 and a.count('ھ') == b.count('ھ')
    for n, h, u in said:
        if n < 4: continue
        found = {}; line = f' {" ".join(hi_words(h))} '
        for uw, hw in match(ur_words(u), hi_words(h)):
            uw = uw.replace(' ', '')
            for w in hw.split():
                for i, head, us, skip in want.get(w, ()):
                    if any(x in line for x in skip): continue
                    # An Urdu spelling that another row has too does not tell short vowels or doubled letters apart.
                    if uw in us and (w == head or claimed[uw] == 1): found[i] = exact
                    elif not claimed[uw] and any(variant(uw, x) for x in us): found.setdefault(i, close)
        for i, to in found.items():
            if len(to[i]) < 2: to[i].append(f'{h} / {u}')
    return [(a + b)[:2] for a, b in zip(exact, close)]

def export_ours(path, out_path, folder=None):
    """Export all unchecked ('*' / ours) entries from words.tsv to a reviewable TSV sheet."""
    rows = []; every = []; wanted = []
    with open(path, encoding='utf8') as fh:
        for line in fh:
            if not line.strip() or line.startswith('#'):
                continue
            cols = line.rstrip('\n').split('\t')
            if len(cols) < 4:
                continue
            every.append(cols)
            if any(p.split('~')[0].split('#')[0].startswith('*') for p in cols[3].split('|')):
                pos_gloss = cols[3].split('~')[0]
                rows.append([*cols[:3], pos_gloss, '', ''])
                wanted.append(len(every) - 1)
    count = len(rows)
    head = ['# ur', 'hi', 'ro', 'pos_and_glosses', 'status(ok/fix)', 'notes']
    if folder:
        head += ['example1', 'example2']
        for row, found in zip(rows, examples(folder, every, wanted)): row += found + [''] * (2 - len(found))
    note = '# Example sentences are from IndicVoices (AI4Bharat, CC BY 4.0).\n' if folder else ''
    with open(out_path, 'w', encoding='utf8') as out:
        out.write(note + ''.join('\t'.join(r) + '\n' for r in [head, *rows]))
    print(f'Exported {count} unchecked (*) entries to {out_path}')

def import_ours(words_path, review_path):
    """Strip '*' from words.tsv entries marked ok/verified in the review sheet, and mark their lines of dictionary.txt checked, so the next build keeps them so."""
    approved = set()
    with open(review_path, encoding='utf8') as rf:
        for line in rf:
            if not line.strip() or line.startswith('#'):
                continue
            cols = line.rstrip('\n').split('\t')
            if len(cols) >= 5 and cols[4].strip().lower() in ('ok', 'verified', 'yes', 'done'):
                approved.add((cols[0], cols[1]))
    changed = 0
    out_lines = []
    with open(words_path, encoding='utf8') as wf:
        for line in wf:
            if not line.strip() or line.startswith('#'):
                out_lines.append(line)
                continue
            cols = line.rstrip('\n').split('\t')
            if len(cols) >= 4 and (cols[0], cols[1]) in approved:
                new_parts = []
                was_ours = False
                for p in cols[3].split('|'):
                    if p.startswith('*'):
                        p = p[1:]
                        was_ours = True
                    new_parts.append(p)
                if was_ours:
                    cols[3] = '|'.join(new_parts)
                    changed += 1
                out_lines.append('\t'.join(cols) + '\n')
            else:
                out_lines.append(line)
    with open(words_path, 'w', encoding='utf8') as wf:
        wf.writelines(out_lines)
    print(f'Verified and stripped * from {changed} entries in {words_path}')
    mark_checked(approved)

def mark_checked(approved):
    """Adds "| checked" to the loan and gap lines of dictionary.txt for these (Urdu, Devanagari) headwords."""
    keys = [(ur_key(u), hi_key(h)) for u, h in approved]
    path = os.path.join(HERE, 'dictionary.txt'); out = []; marked = 0
    with open(path, encoding='utf8') as f:
        for line in f:
            c = [x.strip() for x in line.split('|')]
            if c[0] in ('loan', 'gap') and c[-1] != 'checked':
                ur, hi = ({key(x) for x in cell.split(',')} for key, cell in zip((ur_key, hi_key), c[1:3]))
                if any(u in ur and h in hi for u, h in keys): line = line.rstrip('\n') + ' | checked\n'; marked += 1
            out.append(line)
    with open(path, 'w', encoding='utf8') as f: f.writelines(out)
    print(f'Marked {marked} lines checked in {path}')

if __name__ == '__main__':
    what, *rest = sys.argv[1:] or ['']
    if what == 'build': build(*rest)
    elif what == 'check': check(*rest)
    elif what == 'finds': finds(*rest)
    elif what == 'sample': sample(rest[0], rest[1], *map(int, rest[2:]))
    elif what == 'export-ours': export_ours(*rest)
    elif what == 'import-ours': import_ours(*rest)
    else: sys.exit(__doc__)
