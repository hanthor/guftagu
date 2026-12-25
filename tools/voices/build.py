#!/usr/bin/env python3
"""Cuts the 'Real voices' clips and writes app/src/main/assets/languages/ur/voices.txt.

Needs ffmpeg and the IndicVoices Urdu archives (CC BY 4.0, AI4Bharat) unpacked somewhere:
  https://iv-release.objectstore.e2enetworks.net/dmu_release/v1_Urdu_{train,valid}.tgz
Usage: build.py <folder that holds v1/>
"""
import os, subprocess, sys
here = os.path.dirname(os.path.abspath(__file__))
assets = os.path.join(here, '../../app/src/main/assets/languages/ur')
src = sys.argv[1]
os.makedirs(assets + '/voices', exist_ok=True)
PAD = 0.35
blocks = open(here + '/voices.src.txt', encoding='utf8').read().strip().split('\n# ')
out = []
for b in blocks:
    head, *body = b.lstrip('# ').split('\n')
    id_, step, title, sub, who, path, *roles = [x.strip() for x in head.split('|')]
    seg = [[x.strip() for x in l[1:].split('|')] for l in body if l[0] == '=']
    a, z = float(seg[0][0]) - PAD, float(seg[-1][1]) + PAD
    a = max(a, 0)
    f = f'{src}/{path}'
    # Phone calls have one file per side.
    inputs = [f + '.wav'] if os.path.exists(f + '.wav') else [f + '_0.wav', f + '_1.wav']
    clean = 'highpass=f=80,afftdn=nr=10:nf=-40,loudnorm=I=-18:TP=-2:LRA=9,aresample=24000'
    trim = f'atrim={a}:{z},asetpts=PTS-STARTPTS'
    g = (f'[0:a]{trim},{clean}[o]' if len(inputs) == 1 else
         f'[0:a]{trim}[x];[1:a]{trim}[y];[x]loudnorm=I=-18:TP=-2[p];[y]loudnorm=I=-18:TP=-2[q];[p][q]amix=inputs=2:normalize=0,{clean}[o]')
    cmd = ['ffmpeg', '-nostdin', '-v', 'error', '-y'] + sum((['-i', i] for i in inputs), []) + ['-filter_complex', g, '-map', '[o]', '-ac', '1',
           '-map_metadata', '-1', '-c:a', 'libopus', '-b:a', '32k', '-page_duration', '60000',  # short pages keep seeking accurate
           f'{assets}/voices/{id_}.ogg']
    subprocess.run(cmd, check=True)
    out.append(f'# {id_} | {step} | {title} | {sub} | {who} | {z - a:.1f}' + ''.join(f' | {r}' for r in roles))
    for s in seg:
        out.append(f'= {max(0, float(s[0]) - a - 0.1):.2f} | {float(s[1]) - a + 0.1:.2f} | ' + ' | '.join(s[2:]))
    out += [l for l in body if l[0] in '?*']
open(assets + '/voices.txt', 'w', encoding='utf8').write('\n'.join(out) + '\n')
