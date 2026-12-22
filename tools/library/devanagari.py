"""Urdu script to Devanagari, for transcripts nobody has written out by hand.

Candidates for each word come from Wiktionary spellings and from every Hindi word that would be spelt the same way in
Urdu; a bigram model of Hindi then picks the likeliest sequence. That is what separates men/main and is/us.

  devanagari.py build <Hindi.jsonl> <Urdu.jsonl> <sentences.txt>... <model.pickle>   build the model
  devanagari.py score <model.pickle> <pairs file>...                                 word accuracy on "Urdu | Devanagari" lines
Dictionaries: kaikki.org (Wiktionary, CC BY-SA). Sentences: OPUS (OpenSubtitles, QED, WikiMatrix) and Tatoeba.
"""
import os, collections, itertools, json, math, pickle, re, sys, unicodedata

CONS = {'ب':'b','پ':'p','ت':'t','ط':'t','ٹ':'T','ث':'s','س':'s','ص':'s','ج':'j','چ':'c','خ':'x','ک':'k','ق':'q','گ':'g','غ':'G','د':'d','ڈ':'D',
        'ر':'r','ڑ':'R','ز':'z','ذ':'z','ض':'z','ظ':'z','ژ':'z','ش':'S','ف':'f','ل':'l','م':'m','ن':'N','ں':'N','ہ':'h','ھ':'h','ح':'h','ۃ':'t'}
DEV = {'क':'k','ख':'kh','ग':'g','घ':'gh','ङ':'N','च':'c','छ':'ch','ज':'j','झ':'jh','ञ':'N','ट':'T','ठ':'Th','ड':'D','ढ':'Dh','ण':'N','त':'t','थ':'th',
       'द':'d','ध':'dh','न':'N','प':'p','फ':'ph','ब':'b','भ':'bh','म':'m','य':'Y','र':'r','ल':'l','ळ':'l','व':'W','श':'S','ष':'S','स':'s','ह':'h'}
NUKTA = {'ज':('z','ज़'),'फ':('f','फ़'),'ख':('x','ख़'),'क':('q','क़'),'ग':('G','ग़'),'ड':('R','ड़'),'ढ':('Rh','ढ़')}
PLAIN = str.maketrans({'z':'j','f':'F','x':'X','q':'k','G':'g'})
MARK = '़'

def clean(ur):
    ur = unicodedata.normalize('NFC', ur).translate(str.maketrans({'ي':'ی','ى':'ی','ك':'ک','ه':'ہ','ة':'ہ','ۓ':'ے'}))
    return re.sub(r'[\u064b-\u065f\u0670\u200b-\u200f\u0640]', '', ur)

def dedupe(k): return re.sub(r'([a-zA-Z])\1+', r'\1', k)

def ur_keys(w):
    """All keys an Urdu spelling may stand for."""
    w = clean(w)
    k = ''
    for i, c in enumerate(w):
        if c in CONS: k += CONS[c]
        elif c in 'اآأ': k += 'A'
        elif c in 'وؤ': k += 'W'
        elif c == 'ے': k += '8' if i == len(w) - 1 else 'Y'                              # final e/ai
        elif c == 'ی': k += '9' if i == len(w) - 1 else 'Y'  # final ee
        elif c == 'ع': k += 'E'
    base = {k}
    if k.endswith('h') and len(k) > 1 and not w.endswith('ھ'): base |= {k[:-1] + 'A', k[:-1]}
    out = set()
    for b in base:
        for e in ('', 'A') if 'E' in b else ('',):
            x = dedupe(b.replace('E', e)); out |= {x, plain(x)}
    return out

def plain(k): return k.replace('z','j').replace('f','ph').replace('x','kh').replace('q','k').replace('G','g').replace('R','D')

def hi_key(w, nukta=True):
    w = unicodedata.normalize('NFD', w)
    k = ''
    for i, c in enumerate(w):
        n = w[i+1:i+2] == MARK
        if i and i == len(w) - 1 and c in 'ीई': k += '9'; continue
        if i and i == len(w) - 1 and c in 'ेैएऐ': k += '8'; continue
        if c in DEV: k += NUKTA[c][0] if n and c in NUKTA and nukta else DEV[c]
        elif c in 'ाऑॉ' : k += 'A'
        elif c in 'ीेै': k += 'Y'
        elif c in 'ोौू': k += 'W'
        elif c == 'ृ': k += 'r'
        elif c in 'अआइउ': k += 'A' if i == 0 else {'अ':'','आ':'A','इ':'Y','उ':'W'}[c]
        elif c in 'ईएऐ': k += 'AY' if i == 0 else 'Y'
        elif c in 'ऊओऔ': k += 'AW' if i == 0 else 'W'
        elif c == 'ऋ': k += 'r'
        elif c in 'ंँ': k += 'm' if w[i+1:i+2] in tuple('पफबभम') else 'N'
    return dedupe(k)

def with_nukta(hi, ur):
    """Hindi typists drop the dots; the Urdu spelling says where they belong."""
    hi = unicodedata.normalize('NFD', hi)
    want = [c for c in ''.join(CONS.get(c, '') for c in clean(ur)) if c not in 'hN']
    out = []; at = 0
    for i, c in enumerate(hi):
        out.append(c)
        if c in NUKTA and hi[i+1:i+2] != MARK:
            z = NUKTA[c][0][0]; p = DEV[c][0]
            j = next((j for j in range(at, len(want)) if want[j] in (z, p)), None)
            if j is not None:
                if want[j] == z and z != p: out.append(MARK)
                at = j + 1
        elif c in DEV and DEV[c][0] in want[at:at+2]: at = want.index(DEV[c][0], at) + 1
    return unicodedata.normalize('NFC', ''.join(out))

RULE = {'ب':'ब','پ':'प','ت':'त','ط':'त','ٹ':'ट','ث':'स','س':'स','ص':'स','ج':'ज','چ':'च','ح':'ह','خ':'ख़','د':'द','ڈ':'ड','ذ':'ज़','ر':'र','ڑ':'ड़','ز':'ज़','ژ':'ज़','ش':'श',
        'ض':'ज़','ظ':'ज़','ع':'','غ':'ग़','ف':'फ़','ق':'क़','ک':'क','گ':'ग','ل':'ल','م':'म','ن':'न','ں':'ं','ہ':'ह'}
ASP = {'ب':'भ','پ':'फ','ت':'थ','ٹ':'ठ','ج':'झ','چ':'छ','د':'ध','ڈ':'ढ','ک':'ख','گ':'घ','ڑ':'ढ़'}
def by_rule(w):
    w = clean(w); o = ''; i = 0
    while i < len(w):
        c = w[i]
        if w[i+1:i+2] == 'ھ' and c in ASP: o += ASP[c]; i += 2; continue
        if c in 'اآ': o += ('आ' if c == 'آ' else 'अ') if i == 0 else 'ा'
        elif c in 'وؤ': o += 'व' if i == 0 else ('ओ' if c == 'ؤ' or o[-1:] in 'ाीे' else 'ो')
        elif c == 'ی': o += 'य' if i == 0 else 'ई' if o[-1:] in 'ाोेअ' else 'ी'
        elif c == 'ے': o += 'ए' if o[-1:] in 'ाोीअ' else 'े'
        else: o += RULE.get(c, '')
        i += 1
    for a, b in (('^अो', 'ओ'), ('^अ[ीई]', 'ए'), ('ीा', 'िया'), ('ोा', 'वा'), ('([ािीेो])ो', r'\1व'), ('ाी', 'ाई'), ('([आईऊएओ])े', r'\1ए'), ('([आएओ])ी', r'\1ई'), ('अस(?=[क-ह])', 'स्')):
        o = re.sub(a, b, o)
    return o

FIXED = {'کہ':['कि'],'نہ':['न','ना'],'یہ':['यह','ये'],'وہ':['वह','वो','वे'],'میں':['में','मैं'],'اس':['इस','उस'],'ان':['इन','उन'],'کے':['के'],'کی':['की'],'پہ':['पे'],'فر':['फिर'],'نا':['ना'],'ہے':['है'],'ہیں':['हैं'],
         'ہوں':['हूँ','हों'],'جی':['जी'],'صحت':['सेहत'],'تعلیمی':['तालीमी'],'ضلع':['ज़िला'],'کچھ':['कुछ'],'بیداری':['बेदारी'],'سے':['से'],'نے':['ने'],'کو':['को'],'کا':['का'],'تو':['तो','तू'],'بہ':['ब'],'اسے':['इसे','उसे'],'انہیں':['इन्हें','उन्हें'],'انھیں':['इन्हें','उन्हें'],'انہوں':['इन्होंने','उन्हों']}

# Hindi writes these as one word: us + ko = usko.
PRON = {'آپ':['आप'],'اس':['इस','उस'],'ان':['इन','उन'],'ہم':['हम'],'تم':['तुम'],'مجھ':['मुझ'],'تجھ':['तुझ'],'کس':['किस'],'کن':['किन'],'جس':['जिस'],'جن':['जिन'],'سب':['सब'],'میں':['मैं']}
POST = {'کو':'को','سے':'से','کا':'का','کے':'के','کی':'की','میں':'में','نے':'ने'}

CLAUSE = {'اور','کہ','تو','پھر','اگر','جب','لیکن','مگر','،','۔','جی','کیونکہ','ہاں'}

def spellings():
    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'spellings.txt'); out = {}
    for l in open(path, encoding='utf8'):
        if l[0] != '#': w = l.split(); out.update({clean(a): b.replace('_', ' ') for a, b in zip(w[::2], w[1::2])})
    return out
HAND = spellings()

class Model:
    def __init__(self, uni, bi, lex, index, checked=None):
        self.uni, self.bi, self.lex, self.index, self.checked = uni, bi, lex, index, checked or {}
        self.total = sum(uni.values())
    def candidates(self, w):
        w = clean(w)
        a, _, b = w.partition('+')
        if b: return {h + POST[b]: 0.0 for h in PRON[a]}
        if w == 'میں!': return {'मैं': 0.0}
        if w in HAND: return {HAND[w]: 0.0}
        if w in FIXED: return {h: 0.0 for h in FIXED[w]}
        c = {}
        for k in ur_keys(w):
            for h in self.index.get(k, ()): c[h] = -1.0
        for h in self.lex.get(w, ()): c[h] = 0.0
        for h in self.checked.get(w, ()): c[h] = 3.0
        if not c:
            # An unseen plural of a known word.
            for end, cut, add in (('یاں', 'ی', 'ियाँ'), ('یوں', 'ی', 'ियों'), ('یں', '', 'ें'), ('وں', '', 'ों')):
                if w.endswith(end) and len(w) > len(end) + 1:
                    for h in self.candidates(w[:-len(end)] + cut):
                        c[re.sub('[ीा]$', '', h) + add] = -1.0
                    if c: break
        return c
    def text(self, ur):
        """Returns (Devanagari, share of words with no known spelling)."""
        parts = re.findall(r'[\u0600-\u06ff\u200c]+|[^\u0600-\u06ff]+', re.sub(r'([،۔؟!؛])', r' \1 ', ur))
        words = [p for p in ' '.join(parts).split()]
        i = 0
        while i < len(words) - 1:
            a, b = clean(words[i]), clean(words[i+1])
            if a in PRON and b in POST and (a != 'میں' or b == 'نے'): words[i:i+2] = [a + '+' + b]
            elif b in ('گا', 'گے', 'گی') and re.search('[ںےاؤ]$', a): words[i:i+2] = [a + b]      # denge, jaaoonga
            elif (a in CLAUSE and b == 'میں' and clean(words[i+2:i+3] and words[i+2] or '') != 'نے') or i == 0 and a == 'میں': words[i + (a != 'میں')] = 'میں!'  # main, not men
            i += 1
        punct = {'،':',','۔':'।','؟':'?','؛':';','!':'!'}
        beams = {'<s>': (0.0, [])}; unknown = n = 0
        for w in words:
            if w in punct or not re.search(r'[\u0621-\u06d3]', w):
                beams = {p: (s, o + [punct.get(w, w)]) for p, (s, o) in beams.items()}; continue
            n += 1
            c = self.candidates(w)
            if not c: unknown += 1; c = {by_rule(w): 0.0}
            nxt = {}
            for h, bonus in c.items():
                f = MARKLESS(h); u = (self.uni.get(f, 0) + 0.05) / self.total
                best = max(((s + math.log(0.7 * self.bi.get((p, f), 0) / max(self.uni.get(p, 1), 1) + 0.3 * u) + bonus, o) for p, (s, o) in beams.items()), key=lambda x: x[0])
                v = (best[0], best[1] + [h if w in HAND else with_nukta(h, w)])
                if f not in nxt or nxt[f][0] < v[0]: nxt[f] = v
            beams = dict(sorted(nxt.items(), key=lambda x: -x[1][0])[:12])
        out = re.sub('(लि|दि|कि|ग)ये(?= |$)', r'\1ए', ' '.join(max(beams.values(), key=lambda x: x[0])[1]))
        return re.sub(r' ([,।?;!])', r'\1', out), unknown / max(n, 1)

def MARKLESS(h): return unicodedata.normalize('NFC', unicodedata.normalize('NFD', h).replace(MARK, '') if not re.search('[ड़ढ़]|[डढ]़', h) else unicodedata.normalize('NFC', re.sub('([जफखकग])़', r'\1', unicodedata.normalize('NFD', h)))).replace('ँ','ं')

def pairs(path):
    """Word pairs from hand-checked 'Urdu | Devanagari' lines whose words line up one to one."""
    for l in open(path, encoding='utf8'):
        p = [re.sub(r'\{([^/}]*)/[^}]*\}', r'\1', x.strip()) for x in l.split('|')]
        for a, b in zip(p, p[1:]):
            x = re.findall('[\u0621-\u06d3\u064b]+', a); y = re.findall('[\u0900-\u0963\u0970-\u097f]+', b)
            if x and len(x) == len(y): yield from ((clean(u), h) for u, h in zip(x, y) if ur_keys(u) & {hi_key(h), hi_key(h, False)})

def build(hin, urd, sents, out):
    checked = [s for s in sents if 'assets' in s]; sents = [s for s in sents if s not in checked]
    uni = collections.Counter(); bi = collections.Counter(); lex = collections.defaultdict(set)
    for s in sents:
        for l in open(s, encoding='utf8'):
            p = '<s>'
            for w in re.findall(r'[\u0900-\u0963\u0970-\u097f]+', l):
                w = MARKLESS(w); uni[w] += 1; bi[p, w] += 1; p = w
            uni['<s>'] += 1
    dev = re.compile(r'[\u0900-\u097f]+$'); arab = re.compile(r'[\u0600-\u06ff]+$')
    vocab = {w for w, n in uni.items() if n >= 3}
    for path, own in ((hin, dev), (urd, arab)):
        for l in open(path, encoding='utf8'):
            d = json.loads(l); w = d['word']
            if not own.match(w): continue
            if own is dev: vocab.add(w)
            for f in d.get('forms', []):
                g = f['form'].strip()
                if own is dev and arab.match(g): lex[clean(g)].add(w)
                elif own is arab and dev.match(g): lex[clean(w)].add(g); vocab.add(g)
                elif own is dev and dev.match(g): vocab.add(g)
    sure = collections.defaultdict(set)
    for u, h in (x for f in checked for x in pairs(f)): sure[u].add(h); vocab.add(h); uni[MARKLESS(h)] += 5
    index = collections.defaultdict(set)
    for w in vocab:
        for k in {hi_key(w), hi_key(w, False)}: index[k].add(w)
    bi = {k: n for k, n in bi.items() if n > 1}
    pickle.dump((dict(uni), bi, dict(lex), dict(index), dict(sure)), open(out, 'wb'))
    print(len(uni), 'words', len(bi), 'pairs', len(lex), 'spellings')

def load(p): return Model(*pickle.load(open(p, 'rb')))

if __name__ == '__main__':
    if sys.argv[1] == 'build': build(sys.argv[2], sys.argv[3], sys.argv[4:-1], sys.argv[-1])
    else:
        m = load(sys.argv[2]); ok = tot = 0; miss = collections.Counter()
        norm = lambda s: [MARKLESS(w).replace('वो', 'वह').replace('यी', 'ई').replace('ये', 'ए') for w in re.findall(r'[\u0900-\u097f]+', s.replace('-', ' ').replace('।', ' '))]
        for l in itertools.chain(*(open(f, encoding='utf8') for f in sys.argv[3:])):
            p = [re.sub(r'\{([^/}]*)/[^}]*\}', r'\1', x.strip()) for x in l.split('|')]
            i = next((i for i in range(len(p) - 1) if re.search('[\u0600-\u06ff]', p[i]) and re.search('[\u0900-\u097f]', p[i+1])), None)
            if i is None or l[0] == '#': continue
            a, b = norm(p[i+1]), norm(m.text(p[i])[0])
            c = collections.Counter(a); d = collections.Counter(b); ok += sum((c & d).values()); tot += len(a)
            miss.update((c - d).keys())
        print(f'{ok/tot:.3f} of {tot} words; most missed: {miss.most_common(50)}')
