"""Devanagari to Urdu script, for transcripts of recordings filed as Hindi.

One Devanagari word nearly always has one Urdu spelling; what has to be known is which s, z, t or h it takes. Spellings
come from the model of devanagari.py read backwards, and how common each is in real Urdu transcripts settles ties.
A word with no known Urdu spelling is written by sound and counted: speech full of such words is formal Hindi, not everyday Hindustani.

  nastaliq.py build <devanagari model> <packs folder> <model.pickle>
  nastaliq.py score <model.pickle> <pairs file>...        word accuracy on "Urdu | Devanagari" lines
"""
import collections, glob, os, pickle, re, sys, unicodedata, zipfile
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from devanagari import CONS, FIXED, HAND, MARKLESS, clean, hi_key, load as load_devanagari, plain, ur_keys

WORD = re.compile('[\u0900-\u0963\u0970-\u097f]+')
# Everyday words whose spelling the dictionaries leave open.
SURE = {'कि':'کہ','न':'نہ','ना':'نا','यह':'یہ','ये':'یہ','वह':'وہ','वो':'وہ','वे':'وہ','है':'ہے','हैं':'ہیں','हूँ':'ہوں','हों':'ہوں','हो':'ہو','में':'میں','मैं':'میں','से':'سے','तो':'تو','भी':'بھی','ही':'ہی','और':'اور','को':'کو',
        'का':'کا','के':'کے','की':'کی','ने':'نے','पर':'پر','छह':'چھ','छः':'چھ','पे':'پہ','इन्हों':'انہوں','उन्हों':'انہوں','जिन्हों':'جنہوں','रुपए':'روپے','रुपये':'روپے','उन्हें':'انہیں','इन्हें':'انہیں','दें':'دیں','फ़ायदा':'فائدہ','आजकल':'آج کل','होगा':'ہوگا','होगी':'ہوگی','होंगे':'ہوں گے','होंगी':'ہوں گی','लीजिए':'لیجیے','दीजिए':'دیجیے','कीजिए':'کیجیے','पीजिए':'پیجیے','कहिए':'کہیے','रहिए':'رہیے','बताईए':'بتائیے','आईए':'آئیے','जाईए':'جائیے','हलो':'ہیلو','हं':'ہوں','ह्म्म':'ہوں','रुपैया':'روپیہ','इसमे':'اس میں','यानि':'یعنی','लगभग':'لگ بھگ','आसपास':'آس پاس','देखभाल':'دیکھ بھال','बेचैन':'بے چین','बेहद':'بے حد','एकदम':'ایک دم','सही':'صحیح','पता':'پتا','सिनेमा':'سنیما','स्टेशन':'اسٹیشن','कहकर':'کہہ کر','ज़्यादा':'زیادہ','जगह':'جگہ','तरह':'طرح','वजह':'وجہ','हाँ':'ہاں','जी':'جی','गए':'گئے','गई':'گئی','लिए':'لیے','चाहिए':'چاہیے','कोई':'کوئی','हुए':'ہوئے','हुई':'ہوئی'}
SURE.update({'हमलोग':'ہم لوگ','सादी':'شادی','स्टेज':'اسٹیج','टेन्सन':'ٹینشن','टेंसन':'ٹینشن','फोटोग्राफर':'فوٹوگرافر','फ़ोटोग्राफ़र':'فوٹوگرافر','फ़ोटोग्राफर':'فوٹوگرافر','फोटू':'فوٹو','फ़ोटू':'فوٹو','इलाहाबाद':'الہ آباد','ब्लड':'بلڈ','बातचीत':'بات چیت','सौख':'شوق','सोसल':'سوشل','भईया':'بھیا','भइय्या':'بھیا','किए':'کیے','मबाइल':'موبائل','बायकॉट':'بائیکاٹ','तख़ती':'تختی','तखती':'تختی','हमलोगों':'ہم لوگوں','ज़्यादातर':'زیادہ تر','ली':'لی','इच्छा':'اِچھّا','बनने':'بننے','क':'ک','कै':'کَے','आदि':'آدی','उड़':'اڑ','दिए':'دیے','होए':'ہوئے','चहिए':'چاہیے','आच्छा':'اچھا','इसीलिए':'اسی لیے','ऑनलाइन':'آن لائن','फ़ेसबुक':'فیس بک','बाइस':'بائیس','अट्ठारह':'اٹھارہ','ज़रुरत':'ضرورت','खरीदा':'خریدا','खरीदना':'خریدنا','खरीदने':'خریدنے','खरीदी':'خریدی','खरीद':'خرید','मोहल्ले':'محلے','फ़ायदेमंद':'فائدہ مند','सबकुछ':'سب کچھ','जबसे':'جب سے','उसपे':'اس پہ','जिसपे':'جس پہ','होके':'ہو کے','देके':'دے کے','लेके':'لے کے','आके':'آ کے','चिड़ियाघर':'چڑیا گھر','देखरेख':'دیکھ ریکھ','रखाव':'رکھاؤ','गढ्ढे':'گڈھے','गौरैया':'گوریّا','गोरैया':'گوریّا','हलुआ':'حلوہ','सुनाईए':'سنائیے','बहुतै':'بہوتے','जऊन':'جَون','भइया':'بھیا','बैलगाड़ी':'بیل گاڑی','पंजाबी':'پنجابی','टेक्नोलॉजी':'ٹیکنالوجی','टेक्नोलोजी':'ٹیکنالوجی','वीडियोग्राफी':'ویڈیوگرافی','ऑटोग्राफ':'آٹوگراف','टेलीफोन':'ٹیلیفون','प्लेटफ़ॉम':'پلیٹ فارم','यूटूब':'یوٹیوب','यूज़लेस':'یوزلیس','मोबाईल':'موبائل','टाएम':'ٹائم','स्टार्ट':'اسٹارٹ','स्पीड':'اسپیڈ','स्क्वायर':'اسکوائر','वैलू':'ویلیو','विवो':'ویوو','फ्रेस':'فریش','इंश्टा':'انسٹا','पेन्सन':'پینشن','प्राइवेसी':'پرائیویسی','डायरेक्ट':'ڈائریکٹ','लॉकडाउन':'لاک ڈاؤن','पेमेंट':'پیمنٹ','रिटायरमेन्ट':'ریٹائرمنٹ','गोरमेंट':'گورنمنٹ','गोवरमेंट':'گورنمنٹ','एडमिशन':'ایڈمیشن','डिलिवरी':'ڈلیوری','कागज':'کاغذ','कागज़':'کاغذ'})
# Hindi words that the rules below spell badly. They still count as unknown to Urdu.
FORMAL = {'समय':'سمے','सुविधाएँ':'سویدھائیں','व्यवसाय':'ویوسائے','स्थानीय':'ستھانیہ','राष्ट्रीय':'راشٹریہ','अन्य':'انیہ','दृश्य':'درشیہ','विषय':'وشے','प्रकृति':'پرکرتی','पूर्णागिरि':'پورناگری','इत्यादि':'اتیادی','सहानुभूति':'سہانوبھوتی','व्यक्ति':'ویکتی','सुझाव':'سجھاؤ','प्रसिद्ध':'پرسدھ'}
# Hindi writes these as one word, Urdu as two.
SPLIT = re.compile('^(आप|इस|उस|इन|उन|हम|तुम|मुझ|तुझ|किस|किन|जिस|जिन|सब|मैं|इन्हों|उन्हों|जिन्हों)(को|से|का|के|की|में|ने|लिए)$')
FUTURE = re.compile('^(.+(?:[ेोूएओऊ]|[ेाूएऊ][ंँ]|एँ|एं|इए|िए))(गा|गे|गी)$')

L = {'क':'ک','ख':'کھ','ग':'گ','घ':'گھ','ङ':'ن','च':'چ','छ':'چھ','ज':'ج','झ':'جھ','ञ':'ن','ट':'ٹ','ठ':'ٹھ','ड':'ڈ','ढ':'ڈھ','ण':'ن','त':'ت','थ':'تھ','द':'د','ध':'دھ','न':'ن','प':'پ','फ':'پھ','ब':'ب','भ':'بھ',
     'म':'م','य':'ی','र':'ر','ल':'ل','ळ':'ل','व':'و','श':'ش','ष':'ش','स':'س','ह':'ہ'}
N = {'क':'ق','ख':'خ','ग':'غ','ज':'ز','फ':'ف','ड':'ڑ','ढ':'ڑھ'}
def by_rule(w):
    w = unicodedata.normalize('NFD', w); o = ''
    for i, c in enumerate(w):
        n = w[i+1:i+2]; last = i == len(w) - 1; after = i and w[i-1] in 'ािीुूेैोौआईऊएऐओऔअइउ'
        if c in L: o += N[c] if n == '़' and c in N else L[c]
        elif c in 'अ': o += 'ا'
        elif c == 'आ': o += 'آ' if i == 0 else 'ا'
        elif c in 'इउ': o += 'ا' if i == 0 else 'ئ' if c == 'इ' else 'ؤ'
        elif c == 'ई': o += 'ای' if i == 0 else 'ئی'
        elif c in 'एऐ': o += 'ای' if i == 0 and not last else 'اے' if i == 0 else 'ئے' if last else 'ئی'
        elif c in 'ऊओऔ': o += 'او' if i == 0 else 'ؤ'
        elif c in 'ाॉ': o += 'ا'
        elif c == 'ऑ': o += 'آ'
        elif c == 'ी': o += 'ی'
        elif c in 'ेै': o += 'ے' if last or n in 'ंँ' and i == len(w) - 2 and False else 'ی'
        elif c in 'ोौू': o += 'و'
        elif c == 'ृ': o += 'ر'
        elif c in 'ंँ': o += 'ں' if last else 'ن'
    return o

def words(ur): return re.findall('[\u0621-\u06d3]+', clean(ur))

class Model:
    def __init__(self, back, seen):
        self.back, self.seen = back, seen
        self.hand = {}
        for u, h in HAND.items():
            if ' ' not in h: self.hand.setdefault(MARKLESS(h), u)
        self.sure = {MARKLESS(k): v for k, v in SURE.items()}; self.formal = {MARKLESS(k): v for k, v in FORMAL.items()}
    def word(self, h):
        """(Urdu spelling, whether it is a known word)"""
        f = MARKLESS(h)
        if f in self.sure: return self.sure[f], True
        if f in self.formal: return self.formal[f], False
        m = SPLIT.match(h)
        if m: return ' '.join(self.word(x)[0] for x in m.groups()), True
        m = FUTURE.match(h)   # karega: Urdu writes the ending apart
        if m:
            u, ok = self.word(m[1])
            if ok or m[2] == 'गा' or m[1][-1] in 'ँंोओ': return u + ' ' + {'गा':'گا','गे':'گے','गी':'گی'}[m[2]], ok
        for end, u in (('इए', 'ئیے'), ('िए', 'یے'), ('िये', 'یے')):   # polite requests
            if h.endswith(end) and len(h) > len(end) + 1 and h not in ('के लिए', 'इसलिए'):
                stem = by_rule(h[:-len(end)]) if MARKLESS(h[:-len(end)]) not in self.back else self.word(h[:-len(end)])[0]
                return stem + u, True
        if h.endswith('कर') and len(h) > 3 and f not in self.back or h in ('आकर', 'जाकर', 'लेकर', 'देकर', 'होकर'):
            u, ok = self.word(h[:-2])
            if ok: return u + ' کر', True
        c = self.back.get(f)
        if c:
            r = by_rule(h)
            return max(c, key=lambda u: (self.seen.get(u, 0) * c[u], c[u], u == r)), True
        if f in self.hand: return self.hand[f], True
        for end, cut, add in (('ियों', 'ी', 'وں'), ('ियाँ', 'ी', 'اں'), ('ियां', 'ी', 'اں'), ('ों', '', 'وں'), ('ें', '', 'یں'), ('ों', 'ा', 'وں')):
            if h.endswith(end) and MARKLESS(h[:-len(end)] + cut) in self.back:
                u = self.word(h[:-len(end)] + cut)[0]
                return (u[:-1] if cut == 'ा' and u[-1:] in 'اہ' else u) + add, True
        r = by_rule(h)
        return r, self.seen.get(r, 0) > 1
    def text(self, hi):
        """Returns (Urdu, share of words with no known spelling)."""
        out = []; unknown = n = 0
        for p in re.findall('[\u0900-\u0963\u0970-\u097f]+|[^\u0900-\u0963\u0970-\u097f]+', unicodedata.normalize('NFC', hi)):
            if WORD.match(p): u, ok = self.word(p); n += 1; unknown += not ok; out.append(u)
            else: out.append(p.translate(str.maketrans({'-':' ','।':'۔',',':'،','?':'؟',';':'؛'})))
        return ''.join(out), unknown / max(n, 1)

def build(model, folder, out):
    m = load_devanagari(model); back = collections.defaultdict(collections.Counter); seen = collections.Counter()
    for f in glob.glob(folder + '/*.zip'):
        for l in zipfile.ZipFile(f).read('clips.txt').decode().splitlines():
            if l[0] != '=': continue
            c = [re.sub('^[AB]: ', '', x.strip()) for x in l.split('|')]; a, b = words(c[2]), WORD.findall(c[3]); seen.update(a)
            if len(a) == len(b):
                for u, h in zip(a, b):
                    if ur_keys(u) & {hi_key(h), hi_key(h, False)}: back[MARKLESS(h)][u] += 1
    for u, hs in m.lex.items():
        for h in hs: back[MARKLESS(h)][u] += 1
    for h, u in ((h, u) for u, hs in FIXED.items() for h in hs): back[MARKLESS(h)][u] += 50
    pickle.dump(({h: dict(c) for h, c in back.items()}, dict(seen)), open(out, 'wb')); print(len(back), 'words')

def load(p): return Model(*pickle.load(open(p, 'rb')))

if __name__ == '__main__':
    if sys.argv[1] == 'build': build(*sys.argv[2:5])
    else:
        m = load(sys.argv[2]); ok = tot = 0; miss = collections.Counter(); unk = []
        for f in sys.argv[3:]:
            for l in open(f, encoding='utf8'):
                p = [re.sub(r'\{([^/}]*)/[^}]*\}', r'\1', x.strip()) for x in l.split('|')]
                i = next((i for i in range(len(p) - 1) if re.search('[\u0600-\u06ff]', p[i]) and re.search('[\u0900-\u097f]', p[i+1])), None)
                if i is None or l[0] == '#': continue
                t, q = m.text(p[i+1]); unk.append(q); a = collections.Counter(words(p[i])); b = collections.Counter(words(t))
                ok += sum((a & b).values()); tot += sum(a.values()); miss.update(zip((a - b), (b - a)))
        print(f'{ok/tot:.3f} of {tot} words; unknown {sum(unk)/len(unk):.3f}; most missed: {miss.most_common(45)}')
