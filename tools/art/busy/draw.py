"""Draws the busy pictures: python3 tools/art/busy/draw.py writes app/src/main/assets/languages/ur/busy/<picture>.jpg.

The pictures are drawn by pictures.py, with the people and things of the wordless stories (tools/art/wordless/kit.py). This needs Chromium (set CHROMIUM if it isn't on the path) and Pillow.
Name some pictures to draw only those. --sheet FILE also saves them all on one page, four to a row, to look over.
"""
import argparse, os, shutil, subprocess, sys, tempfile
from pathlib import Path

sys.path[:0] = [str(Path(__file__).parent), str(Path(__file__).parent.parent / 'wordless')]
from pictures import PICTURES, W, H

OUT = Path(__file__).resolve().parents[3] / 'app/src/main/assets/languages/ur/busy'


def main():
    from PIL import Image
    ap = argparse.ArgumentParser(description=__doc__); ap.add_argument('only', nargs='*'); ap.add_argument('--sheet')
    o = ap.parse_args(); names = o.only or list(PICTURES); OUT.mkdir(exist_ok=True)
    browser = os.environ.get('CHROMIUM') or shutil.which('chromium') or shutil.which('google-chrome') or '/opt/pw-browsers/chromium'
    pics = []
    with tempfile.TemporaryDirectory() as tmp:
        for name in names:
            page, shot = Path(tmp) / 'one.html', Path(tmp) / 'one.png'
            page.write_text(f'<body style="margin:0;font-size:0"><style>svg{{stroke-linecap:round;stroke-linejoin:round}}</style><svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">{PICTURES[name]}</svg>')
            subprocess.run([browser, '--headless', '--no-sandbox', '--hide-scrollbars', '--force-device-scale-factor=2', f'--window-size={W},{H}', f'--screenshot={shot}', page.as_uri()], check=True, capture_output=True)
            pic = Image.open(shot).convert('RGB').resize((W, H), Image.LANCZOS); pics.append(pic)
            pic.save(OUT / f'{name}.jpg', quality=82, optimize=True, progressive=True)
    if o.sheet:
        w, h = W * 3 // 4, H * 3 // 4; across = min(4, len(pics)); sheet = Image.new('RGB', (w * across, h * ((len(pics) + across - 1) // across)))
        for i, p in enumerate(pics): sheet.paste(p.resize((w, h), Image.LANCZOS), (i % across * w, i // across * h))
        sheet.save(o.sheet)


if __name__ == '__main__': main()
