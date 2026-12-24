#!/usr/bin/env python3
"""Draws the icon, wide banner and screenshots for Google Play, and the iPhone app's icon. Needs Gradle, Playwright for Python and Pillow."""
import base64
import os
import pathlib
import re
import shutil
import subprocess
import sys

from PIL import Image
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / 'store/en-US'
RES = ROOT / 'app/src/main/res'
IPHONE = ROOT / 'iosApp/iosApp/Assets.xcassets/AppIcon.appiconset'


def font(name):
    return 'data:font/ttf;base64,' + base64.b64encode(next((RES / 'font').glob(name + '.*')).read_bytes()).decode()


paths = re.findall(r'fillColor="(#\w+)" android:pathData="([^"]+)"', (RES / 'drawable/ic_fg.xml').read_text())
ground = re.search(r'name="indigo">(#\w+)<', ''.join(p.read_text() for p in (RES / 'values').glob('*.xml')))[1]
logo = ''.join(f'<path fill="{c}" d="{d}"/>' for c, d in paths)
STYLE = f'''<style>@font-face{{font-family:N;src:url({font("noto_nastaliq")})}}@font-face{{font-family:M;src:url({font("mukta_bold")})}}
*{{margin:0;box-sizing:border-box}}body{{background:{ground};color:#FAF6EE;overflow:hidden}}</style>'''
# An adaptive icon shows the middle 72 of its 108 units; Google Play and iOS round the corners themselves.
def icon(size):
    return f'{STYLE}<svg width="{size}" height="{size}" viewBox="18 18 72 72">{logo}</svg>'


banner = f'''{STYLE}<div style="width:1024px;height:500px;display:flex;align-items:center;gap:30px;padding:0 70px">
<svg width="300" height="300" viewBox="26 22 58 62">{logo}</svg>
<div><div style="font:120px/1.9 N;direction:rtl;text-align:left;color:#E9B44C">گفتگو</div>
<div style="font:700 44px/1.25 M">Follow real people,<br>speaking real zabaan</div></div></div>'''


def draw():
    with sync_playwright() as p:
        b = p.chromium.launch(executable_path=os.environ.get('CHROMIUM'))
        for path, html, w, h in ((OUT / 'icon.png', icon(512), 512, 512), (OUT / 'feature.png', banner, 1024, 500), (IPHONE / 'icon.png', icon(1024), 1024, 1024)):
            page = b.new_page(viewport={'width': w, 'height': h})
            page.set_content(html)
            page.evaluate('document.fonts.ready')
            page.screenshot(path=path)
        b.close()
    # Apple refuses an icon with transparency.
    Image.open(IPHONE / 'icon.png').convert('RGB').save(IPHONE / 'icon.png', optimize=True)


def main():
    draw()
    shots = ROOT / 'app/build/store'
    shutil.rmtree(shots, ignore_errors=True)
    subprocess.run(['gradle', *sys.argv[1:], ':app:testDebugUnitTest', '--rerun', '--tests', '*StoreShots*'], cwd=ROOT, env={**os.environ, 'GUFTAGU_SHOTS': '1'}, check=True)
    for old in OUT.glob('phone-*.png'):
        old.unlink()
    for f in sorted(shots.glob('*.png')):
        # Google Play refuses transparency and anything taller than twice its width.
        im = Image.open(f).convert('RGB')
        w = im.width
        im.crop((0, 0, w, min(im.height, w * 16 // 9))).resize((1080, 1920), Image.LANCZOS).save(OUT / f.name, optimize=True)


if __name__ == '__main__':
    main()
