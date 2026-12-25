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

def words(t):
    """The Bengali words of a line, split as Content.words splits them."""
    return re.findall(f'[{HAS}]+', re.sub(f'(?<=[{HAS}])[\u200c\u200d]+', '', spell(t)))

# The subjects and personal details that harvest.SENSITIVE has for Urdu. Each must begin a word, and may go on into its endings;
# মদ (alcohol) begins too many other words, so it takes only its own.
SENSITIVE = re.compile(f'(?<![{HAS}\u200c\u200d])(?:' + spell('|'.join([
    r'আধার', r'ও\s*টি\s*পি', r'প্যান\s*কার্ড', r'(?:অ্যা|এ)কাউন্ট\s*(?:নম্বর|নাম্বার)', r'খাতা\s*(?:নম্বর|নাম্বার)', r'পাস\s*ওয়ার্ড', r'পিন\s*কোড',
    r'জি\s*মেই?ল', r'(?:অ্যাট|এট)\s*(?:দ্য|দা|দি)\s*রেট', 'আত্মহত্যা', 'ব্যভিচার', 'ধর্ষ', 'বলাৎকার', 'রেপ', 'খুন', 'হত্যা', 'বিজেপি', 'কংগ্রেস',
    'তৃণমূল', 'মোদী', 'মোদি', 'যোগী', 'নির্বাচন', 'ভোট', 'মন্দির', 'ভগবান', 'পাকিস্তান', 'হিন্দু', 'তালাক', 'ডিভোর্স', f'মদ(?:ে|ের)?(?![{HAS}])', 'শরাব', 'গালি'])) + ')')

# Digits said one by one, in Bengali or English.
NUMBERS = set(spell('জিরো শূন্য এক দুই তিন চার পাঁচ ছয় সাত আট নয় ডাবল ডবল ওয়ান টু থ্রি ফোর ফাইভ সিক্স সেভেন এইট নাইন').split())

# Words an opening shouldn't end on, as harvest.DANGLING.
DANGLING = set(spell('এবং আর ও যে এর থেকে তে মধ্যে উপর ওপর যা তো কিন্তু বা অথবা যদি যখন খুব একটা এক আমরা সে এই ওই সেই').split())

def spells_a_number(t):
    """Whether five digits come in a row, said as words or written as figures."""
    run = 0
    for w in re.findall(f'[{HAS}]+|[0-9]+', spell(t)):
        run = run + len(w) if w.isdecimal() else run + 1 if w in NUMBERS else 0
        if run >= 5: return True
    return False
