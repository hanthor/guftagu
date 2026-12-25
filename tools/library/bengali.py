"""What harvest.py needs to read Bengali: how it is cleaned and split into words, and the lists its quality filters go by.
No Bengali speaker has checked the lists."""
import re, unicodedata

# Its letters, marks and digits, as Bengali.has in core's Language.kt. LETTERS leaves out the marks: a line without one of these has no words.
HAS = '\u0980-\u09e3\u09e6-\u09f1'
ANY = re.compile(f'[{HAS}]')
LETTERS = re.compile('[\u0985-\u09b9\u09ce\u09dc-\u09e1\u09e6-\u09f1]')

def spell(t):
    """NFC, as Bengali.spell: ড়, ঢ় and য় as a letter and a dot, the vowels o and au as one sign."""
    return unicodedata.normalize('NFC', t)

def tidy(t):
    t = re.sub(r'\[[^\]]*\]|<[^>]*>|\([^)]*\)|\{[^}]*\}|[A-Za-z<>\[\]{}()|]+', ' ', t)
    # A joiner stays only inside a word, where it shapes the letters.
    t = re.sub(f'[\u200b\u200e\u200f]|(?<![{HAS}])[\u200c\u200d]|[\u200c\u200d](?![{HAS}])', '', t)
    return re.sub(r'\s+', ' ', spell(t)).strip(' ।,')

def readings(t):
    """A transcript as said, Latin words, glosses and figures included, since the sound keeps what tidy takes out. Twice: as written,
    so that a gloss is judged, and without tags and glosses, so that one doesn't part the words around it."""
    t = re.sub('[\u200b-\u200f]', '', spell(t))
    return [t, re.sub(r'<[^>]*>|\[[^\]]*\]|\([^)]*\)|\{[^}]*\}', ' ', t)]

def words(t):
    """The Bengali words of a line, split as Content.words splits them."""
    return re.findall(f'[{HAS}]+', re.sub(f'(?<=[{HAS}])[\u200c\u200d]+', '', spell(t)))

# The subjects and personal details that harvest.SENSITIVE has for Urdu. Each must begin a word, and may go on into its endings;
# মদ (alcohol) begins too many other words, so it takes only its own.
BENGALI_SENSITIVE = f'(?<![{HAS}\u200c\u200d])(?:' + spell('|'.join([
    r'আধার', r'ও[\s.-]*টি[\s.-]*পি', r'প্যান[\s.-]*কার্ড', r'(?:অ্যা|এ)কাউন্ট[\s.-]*(?:নম্বর|নাম্বার)', r'খাতা[\s.-]*(?:নম্বর|নাম্বার)', r'পাস[\s.-]*ওয়ার্ড', r'পিন[\s.-]*কোড',
    r'জি[\s.-]*মেই?ল', r'(?:অ্যাট|এট)[\s.-]*(?:দ্য|দা|দি)[\s.-]*রেট', 'আত্মহত্যা', 'ব্যভিচার', 'ধর্ষ', 'বলাৎকার', 'রেপ', 'খুন', 'হত্যা', 'বিজেপি', 'কংগ্রেস',
    'তৃণমূল', 'মোদী', 'মোদি', 'যোগী', 'নির্বাচন', 'ভোট', 'মন্দির', 'ভগবান', 'পাকিস্তান', 'হিন্দু', 'তালাক', 'ডিভোর্স', f'মদ(?:ে|ের)?(?![{HAS}])', 'শরাব', 'গালি'])) + ')'
# The same in Latin letters, for English words in a transcript. PAN only in capitals, or before "card": a pan is for cooking.
LATIN_SENSITIVE = '(?<![A-Za-z])(?:(?-i:P[. ]?A[. ]?N(?![A-Za-z]))|(?:' + '|'.join([
    r'aa?dh?aa?r', r'o[\s.-]*t[\s.-]*p', r'pan[\s-]*card', r'account[\s-]*(?:number|no)', r'pass[\s-]*word', r'pin[\s-]*code', r'g[\s-]*mail', r'e[\s-]*mail',
    r'at[\s-]*the[\s-]*rate', 'suicide', 'adultery', 'rap(?:e|ed|ist)', 'murder(?:ed|er)?', 'kill(?:ed|er)?', 'bjp', 'congress', 'tmc', 'trinamool', 'modi', 'yogi',
    'election', 'vote(?:r|d)?', 'temple', 'bhagwan', 'pakistan', 'hindu', 'tala(?:q|k)', 'divorce(?:d)?', 'alcohol', 'liquor', 'wine', 'sharab', 'abuse']) + r')s?(?![A-Za-z]))|@'
SENSITIVE = re.compile(f'{BENGALI_SENSITIVE}|{LATIN_SENSITIVE}', re.I)

# Digits said one by one, in Bengali or English.
NUMBERS = set(spell('জিরো শূন্য এক দুই তিন চার পাঁচ ছয় সাত আট নয় ডাবল ডবল ওয়ান টু থ্রি ফোর ফাইভ সিক্স সেভেন এইট নাইন').split())
NUMBERS |= set('zero one two three four five six seven eight nine double'.split())
# A number may carry an ending: দুইটা, তিনের, ৯৮টা.
ENDING = spell('(?:টা|টি)(?:য়|ই|ও|র|তে|কে)?|য়ের|য়ে|ের|ে|র|তে|এ|ই|ও')
NUMBER = re.compile('(?:' + '|'.join(sorted(NUMBERS)) + f')(?:{ENDING})?')

# Words an opening shouldn't end on, as harvest.DANGLING.
DANGLING = set(spell('এবং আর ও যে এর থেকে তে মধ্যে উপর ওপর যা তো কিন্তু বা অথবা যদি যখন খুব একটা এক আমরা সে এই ওই সেই').split())

def spells_a_number(t):
    """Whether five digits come in a row, said as words or written as figures, with or without endings."""
    run = 0
    # Figures are apart from the letters beside them, so an ending or a word stuck to them hides none.
    t = re.sub(f'(?<=[A-Za-z\\d])(?:{ENDING})(?![{HAS}])', '', spell(t))   # an ending on figures or English is no word of its own
    for w in re.findall(r'\d+|[\u0980-\u09e3\u09f0\u09f1]+|[A-Za-z]+', t):
        run = run + len(w) if w.isdecimal() else run + 1 if NUMBER.fullmatch(w.lower()) else 0
        if run >= 5: return True
    return False
