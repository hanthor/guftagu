"""Draws the wordless stories and the everyday situations: python3 tools/art/wordless/draw.py writes app/src/main/assets/languages/ur/wordless/<story>-01.jpg and strips/<situation>-01.jpg, and so on.

The pictures are drawn by stories.py and situations.py with kit.py. This needs Chromium (set CHROMIUM if it isn't on the path) and Pillow.
Name some to draw only those. --sheet FILE also saves them all on one page, a row for each, to look over.
"""
import argparse, os, shutil, subprocess, sys, tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from situations import SITUATIONS
from stories import STORIES

SIZE = 480
OUT = Path(__file__).resolve().parents[3] / 'app/src/main/assets/languages/ur'
DRAWN = {**{n: ('wordless', p) for n, p in STORIES.items()}, **{n: ('strips', p) for n, p in SITUATIONS.items()}}


def main():
    from PIL import Image
    ap = argparse.ArgumentParser(description=__doc__); ap.add_argument('only', nargs='*'); ap.add_argument('--sheet')
    o = ap.parse_args(); names = o.only or list(DRAWN)
    browser = os.environ.get('CHROMIUM') or shutil.which('chromium') or shutil.which('google-chrome') or '/opt/pw-browsers/chromium'
    rows = []
    with tempfile.TemporaryDirectory() as tmp:
        for name in names:
            folder, pics = DRAWN[name]; (OUT / folder).mkdir(exist_ok=True); page, shot = Path(tmp) / 'row.html', Path(tmp) / 'row.png'
            page.write_text('<body style="margin:0;white-space:nowrap;font-size:0"><style>svg{stroke-linecap:round;stroke-linejoin:round}</style>' + ''.join(f'<svg xmlns="http://www.w3.org/2000/svg" width="{SIZE}" height="{SIZE}" viewBox="0 0 480 480">{p}</svg>' for p in pics))
            subprocess.run([browser, '--headless', '--no-sandbox', '--hide-scrollbars', '--force-device-scale-factor=2', f'--window-size={SIZE * len(pics)},{SIZE}', f'--screenshot={shot}', page.as_uri()], check=True, capture_output=True)
            row = Image.open(shot).convert('RGB').resize((SIZE * len(pics), SIZE), Image.LANCZOS); rows.append(row)
            for i in range(len(pics)): row.crop((i * SIZE, 0, (i + 1) * SIZE, SIZE)).save(OUT / folder / f'{name}-{i + 1:02}.jpg', quality=82, optimize=True, progressive=True)
    if o.sheet:
        sheet = Image.new('RGB', (max(r.width for r in rows), SIZE * len(rows)))
        for i, r in enumerate(rows): sheet.paste(r, (0, i * SIZE))
        sheet.save(o.sheet)


if __name__ == '__main__': main()
