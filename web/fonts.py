#!/usr/bin/env python3
"""Cuts the app's fonts down to what the web version shows, as fonts/*.woff2. Run it when test/fonts.test.mjs finds a letter that is missing or drawn differently.

  pip install fonttools brotli uharfbuzz && python3 fonts.py [folder of unpacked packs]

Letters are kept with every shape they take when joined, so text looks the same as with the whole font (the test compares them).
"""
import glob, os, sys
import uharfbuzz as hb
from fontTools import subset
HERE = os.path.dirname(os.path.abspath(__file__)); APP = os.path.join(HERE, '../app/src/main')
texts = glob.glob(f'{APP}/assets/languages/ur/*.txt') + [f'{HERE}/../library/titles.txt', f'{HERE}/../library/catalog.json'] + glob.glob(os.path.join(sys.argv[1], '*/clips.txt') if len(sys.argv) > 1 else '')
used = {ord(c) for f in texts for c in open(f, encoding='utf8').read()}
arabic = {c for c in used if 0x600 <= c <= 0x6ff} | {ord(c) for c in 'ءآأؤئابپتٹثجچحخدڈذرڑزژسشصضطظعغفقکگلمنںوہھۂۃیےۓ۔،؛؟۰۱۲۳۴۵۶۷۸۹ًٌٍَُِّْٰٓٔ'}
latin = set(range(0x20, 0x7f)) | {ord(c) for c in ' ·–—‘’“”„…«»×°éèāīūñṭḍṛṇśṣ≈→←✓'} | {c for c in used if 0xa0 <= c < 0x250 or 0x2000 <= c < 0x2070}
deva = set(range(0x900, 0x980)) | {0x25cc, 0x200c, 0x200d}
marks = {0x20, 0x200c, 0x200d, 0x200e, 0x200f, 0x25cc, 0x2066, 0x2069, 0xa0} | set(map(ord, '.,:!()«»“”‘’…0123456789-–?/"\''))

def cut(source, name, chars):
    o = subset.Options(); o.flavor = 'woff2'; o.hinting = False; o.layout_features = ['*']; o.notdef_outline = True; o.name_IDs = [0, 1, 2, 3, 4, 5, 6, 13, 14]
    f = subset.load_font(f'{APP}/res/font/{source}.ttf', o); s = subset.Subsetter(o); s.populate(unicodes=chars); s.subset(f)
    out = f'{HERE}/fonts/{name}.woff2'; subset.save_font(f, out, o); print(name, os.path.getsize(out))
cut('noto_nastaliq', 'nastaliq', arabic | marks)
# The few words everybody meets on the first pages, with only the letters in them, so that the whole font is fetched only by those who read Urdu.
def hello(words):
    path = f'{APP}/res/font/noto_nastaliq.ttf'; o = subset.Options(); o.flavor = 'woff2'; o.hinting = False; o.layout_features = ['*']; o.layout_closure = False; o.name_IDs = [0, 13, 14]
    f = subset.load_font(path, o); order = f.getGlyphOrder(); font = hb.Font(hb.Face(hb.Blob.from_file_path(path))); seen = {'.notdef'}
    for w in words:
        b = hb.Buffer(); b.add_str(w); b.guess_segment_properties()
        b.set_message_func(lambda _: seen.update(order[g.codepoint] for g in b.glyph_infos if g.codepoint < len(order)) or True); hb.shape(font, b)
    # A letter goes through several of its shapes on the way to the last one, and not all of them are told of.
    letters = {g.split('.')[0] for g in seen}; s = subset.Subsetter(o); s.populate(glyphs=[g for g in order if g and g.split('.')[0] in letters], unicodes=set(map(ord, ''.join(words)))); s.subset(f)
    out = f'{HERE}/fonts/nastaliq-hello.woff2'; subset.save_font(f, out, o); print('nastaliq-hello', os.path.getsize(out))
hello(['گفتگو', 'اردو', 'آپ کیسے ہیں؟'])
for source, name in ('mukta', 'mukta'), ('mukta_bold', 'mukta-bold'): cut(source, name, latin); os.replace(f'{HERE}/fonts/{name}.woff2', f'{HERE}/fonts/{name}-latin.woff2'); cut(source, name + '-deva', deva | {0x20})
