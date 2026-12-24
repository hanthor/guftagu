#!/usr/bin/env python3
"""Turns the app's recordings, phrases and scenes, and any packs, into files the Worker can read.

  python3 build.py [folder of pack zips]     default: dist/ at the top of the repository

Writes public/audio (served), public/text (read only by the Worker, never served) and src/data. Ids in leave-out.txt, one a line, are skipped.
"""
import collections, glob, json, os, re, shutil, sys, tempfile, zipfile
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, os.path.dirname(HERE))
import corpus
BANDS = ['A1', 'A2', 'B1', 'B2']

def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf8') as f: json.dump(data, f, ensure_ascii=False, separators=(',', ':'))

def main(packs):
    out, data = os.path.join(HERE, 'public'), os.path.join(HERE, 'src/data')
    for d in (out, data): shutil.rmtree(d, ignore_errors=True)
    os.makedirs(os.path.join(out, 'audio'))
    skip = os.path.join(HERE, 'leave-out.txt'); skip = {l.split('#')[0].strip() for l in open(skip)} if os.path.exists(skip) else set()
    with tempfile.TemporaryDirectory() as tmp:
        corpus.load(os.path.join(tmp, 'a.db'), packs); db = corpus.connect(os.path.join(tmp, 'a.db'))
        # Licence, source and what was changed travel with every recording.
        rights = [{'credit': 'IndicVoices by AI4Bharat', 'source': 'https://huggingface.co/datasets/ai4bharat/IndicVoices', 'licence': 'CC BY 4.0', 'licence_url': 'https://creativecommons.org/licenses/by/4.0/', 'changes': 'Shortened, cleaned of noise and compressed. Text checked by hand.'}]
        owner = {}
        for f in sorted(glob.glob(os.path.join(packs, '*.zip'))):
            with zipfile.ZipFile(f) as z:
                i = json.loads(z.read('pack.json')); r = {'credit': i['credit'], 'source': i['source'], 'licence': i['licence'], 'licence_url': i['licenceUrl'], 'changes': i.get('changes', '')}
            if r not in rights: rights.append(r)
            owner[os.path.abspath(f)] = rights.index(r)
        clips = [c for c in db.execute('SELECT * FROM clips ORDER BY clip_id').fetchall() if c['clip_id'] not in skip]
        seen = collections.Counter(w for (j,) in db.execute('SELECT lemmas_json FROM clip_segments') for w in set(json.loads(j)))
        index = []
        for c in clips:
            i = c['clip_id']; assert re.fullmatch(r'\w{1,40}', i, re.A), i
            segs = db.execute('SELECT * FROM clip_segments WHERE clip_id=? ORDER BY seq', (i,)).fetchall()
            words = {w for s in segs for w in json.loads(s['lemmas_json'])}
            notice = sorted((w for w in words if seen[w] >= 3), key=lambda w: (seen[w], w))[:2]
            write(f'{out}/text/{i}.json', {'notice': notice, 'segments': [[s['start_ms'], s['end_ms'], s['speaker'], s['spoken_roman'], s['devanagari'], s['nastaliq'], s['english_idiomatic'] or ''] for s in segs],
                'notes': [n for s in segs for n in json.loads(s['cultural_notes_json'])]})
            with open(f'{out}/audio/{i}.ogg', 'wb') as f: f.write(corpus.audio(c))
            index.append({'id': i, 'topic': json.loads(c['topic_tags_json'])[0], 'hint': c['gist_hint'], 'ms': c['duration_ms'], 'level': BANDS.index(c['cefr_band']), 'register': c['register'], 'lucknow': int(c['region'] == 'lucknow'),
                'call': int(c['speakers'] == 2), 'checked': c['text_checked'], 'rights': owner.get(c['audio_file'], 0)})
        write(f'{data}/index.json', {'rights': rights, 'clips': index})
        phrases = [{**{k: p[k] or '' for k in ('nastaliq', 'devanagari', 'roman', 'english', 'note', 'plain_nastaliq', 'plain_devanagari')}, 'plain_roman': corpus.roman(p['plain_devanagari'] or '')} for p in db.execute('SELECT * FROM phrases')]
        tasks = [{**{k: t[k] for k in ('task_id', 'title', 'register', 'scenario_brief', 'persona_prompt')}, 'success_criteria': json.loads(t['success_criteria']), 'turns': json.loads(t['turns_json'])} for t in db.execute('SELECT * FROM tasks')]
        write(f'{data}/talk.json', {'phrases': phrases, 'tasks': tasks}); db.close()
    size = sum(os.path.getsize(f) for f in glob.glob(f'{out}/audio/*'))
    print(f"{len(index)} recordings, {sum(c['ms'] for c in index) / 3.6e6:.1f} hours, {size / 1e6:.0f} MB of sound, {len(phrases)} phrases, {len(tasks)} scenes")

if __name__ == '__main__': main(os.path.abspath(sys.argv[1]) if len(sys.argv) > 1 else os.path.join(corpus.ROOT, 'dist'))
