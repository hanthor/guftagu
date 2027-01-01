#!/usr/bin/env python3
"""Audit Guftagu content across the GPA × ALG framework (1A..6), modes, archetypes, and registers 0-4.

Mirrors the rules in core/src/commonMain/kotlin/app/guftagu/Curriculum.kt and extends them
with sub-phase placement, 6 interaction modes, 28 canonical GPA × ALG activity archetypes,
automated anti-pattern lints (L01-L13), and a candidate content-fitting engine (--fit).

Usage:
  python3 tools/library/ramp_audit.py
  python3 tools/library/ramp_audit.py --full
  python3 tools/library/ramp_audit.py --gaps
  python3 tools/library/ramp_audit.py --lint --strict
  python3 tools/library/ramp_audit.py --catalog
  python3 tools/library/ramp_audit.py --markdown
  python3 tools/library/ramp_audit.py --json
  python3 tools/library/ramp_audit.py --fit --kind story --title "Sample" --text "ایک لڑکا بازار گیا۔"
"""
import argparse
import collections
import json
import math
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../..')
ASSETS = os.path.join(ROOT, 'app/src/main/assets/languages/ur')

SHARED_VOICES = {'order', 'khana', 'machhli', 'chulha', 'pani', 'pahaad', 'sehat'}
DIALOGUE_IDS = {'makaan', 'bazaar', 'train', 'doctor', 'mehmaan', 'dost', 'rukhsat', 'chai_shop', 'parichay', 'tyohar', 'upi_shop', 'cab_delivery', 'office_flat', 'karachi_chai', 'lahore_riksha'}
PUNCT_DROP = set('۔،؟')

SUBPHASES = ['1A', '1B', '2A', '2B', '2C', '3A', '3B', '3C', '4', '5', '6']
MODES = [
    'solo_input',
    'solo_active',
    'nurturer_1phone',
    'nurturer_2phone',
    'ai_rehearsal',
    'world_bridge',
]

# Exact 28 canonical GPA × ALG activity archetypes mirrored in docs/gpa-alg-framework.md.
ARCHETYPES = [
    {
        'id': 'dirty_dozen',
        'name': 'Rough-and-Ready Dozen picture pointing',
        'phase': 1,
        'subphase': '1A',
        'target_modes': ['solo_input', 'nurturer_1phone', 'nurturer_2phone'],
        'status': 'partial',
        'built_in': 'Together.THINGS (48 drawings + nouns), pointing.txt (60 packs, 627 items, with colours, sizes, numbers to a hundred and prices), PointScreen, Web /point; places.txt (3 boards, a room, a market and a town), PlacesScreen, Web /put; maps.txt (3 maps to find the way on), WayScreen, Web /way',
        'gap_note': 'Have a native speaker check the names, and record them.',
    },
    {
        'id': 'tpr_listen_do',
        'name': 'Listen & Do (TPR)',
        'phase': 1,
        'subphase': '1A',
        'target_modes': ['solo_input', 'nurturer_1phone'],
        'status': 'built',
        'built_in': 'commands.txt (6 solo routines, 44 commands incl. and then, before, after & negative; the last day\'s come back first), CommandScreen, Web /do; Together.COMMANDS (32 commands)',
        'gap_note': '',
    },
    {
        'id': 'visual_ci_input',
        'name': 'Visual comprehensible input (CI videos & picture books)',
        'phase': 1,
        'subphase': '1A',
        'target_modes': ['solo_input'],
        'status': 'partial',
        'built_in': 'watch.txt P1–2: 195 videos (95 P1 + 100 P2; plus 112 P3), books.txt (11 books)',
        'gap_note': '0 Hindi-voiced Phase 1 book audio tracks (R0-R1); add South-Asia-native mini-books.',
    },
    {
        'id': 'power_tools_rescue',
        'name': 'Power tools, greetings & rescue phrases',
        'phase': 1,
        'subphase': '1B',
        'target_modes': ['solo_active', 'nurturer_1phone'],
        'status': 'built',
        'built_in': 'Together.RESCUE (16), Together.HELLOS (2)',
        'gap_note': '',
    },
    {
        'id': 'phonemic_acuity',
        'name': 'Daily 10-min phonemic acuity suite',
        'phase': 1,
        'subphase': '1B',
        'target_modes': ['solo_input', 'nurturer_1phone'],
        'status': 'built',
        'built_in': 'phonemes.txt (6 contrast packs, 48 minimal pairs), PhonemesScreen, Web /phonemes',
        'gap_note': 'Spot That Sound sentence tap and optional Ear->Script dictation remain future enhancements.',
    },
    {
        'id': 'photos_pronouns_si',
        'name': 'Photos of Us in Action & P1-2 Structured Input',
        'phase': 1,
        'subphase': '1B',
        'target_modes': ['solo_input', 'nurturer_1phone', 'nurturer_2phone'],
        'status': 'built',
        'built_in': 'structured_input.txt (27 sets, 216 items, 189 vector scenes), StructuredInputScreen, Web /si',
        'gap_note': '2-phone paired photo-deck sync remains a future enhancement.',
    },
    {
        'id': 'barrier_info_gap',
        'name': 'Barrier information-gap games',
        'phase': 1,
        'subphase': '1B',
        'target_modes': ['nurturer_2phone', 'ai_rehearsal'],
        'status': 'built',
        'built_in': 'Barrier.kt (grid16, bazaar, train), Halves.kt and halves.txt (place, draw, differ; 1-way & 2-way peer), Iroh live sync (PairProtocol/IrohTransport), BarrierScreen, stateless QR Web /partner',
        'gap_note': 'Drawings and boards are generated; none of the six games has been tried by a real pair yet.',
    },
    {
        'id': 'constrained_talk_scenes',
        'name': 'Constrained speaking, Ladder of Success & busy scenes',
        'phase': 1,
        'subphase': '1B',
        'target_modes': ['nurturer_1phone', 'solo_active'],
        'status': 'built',
        'built_in': 'Busy.PICTURES (16, eight questions each from where to why), NAME step with at most three tries (Tries.kt), SayScreen, Web /say; Bingo and prices; places.txt (3 boards)',
        'gap_note': '',
    },
    {
        'id': 'wordless_story_2a',
        'name': '2A GP-led wordless stories -> Step 6 past-tense recording',
        'phase': 2,
        'subphase': '2A',
        'target_modes': ['nurturer_1phone', 'nurturer_2phone', 'solo_input'],
        'status': 'built',
        'built_in': 'Together.TALES (20 of our own + 6 books + 8 covers), RetoldScreen (the story in the past, three times, and told back)',
        'gap_note': '',
    },
    {
        'id': 'pragmatic_strips',
        'name': 'Wordless everyday situation strips (Lexicarry-style)',
        'phase': 2,
        'subphase': '2A',
        'target_modes': ['solo_input', 'solo_active', 'nurturer_1phone', 'nurturer_2phone'],
        'status': 'built',
        'built_in': 'Together.STRIPS (57) + strips.txt (57 to listen to, say and tell alone)',
        'gap_note': 'Hindi and Urdu lines are drafts for a native speaker to read.',
    },
    {
        'id': 'clarifying_recording_2b',
        'name': '2B nurturer-led recording, Clarifying & Word-Sentence-Word',
        'phase': 2,
        'subphase': '2B',
        'target_modes': ['nurturer_1phone', 'nurturer_2phone', 'solo_input'],
        'status': 'built',
        'built_in': 'Android StoryStudioScreen.kt + ClipScreen.kt + AndroidPrivateLibrary.kt + Iroh CLARIFICATION_CLIP + Web /studio IndexedDB (local-only W-S-W clips)',
        'gap_note': '',
    },
    {
        'id': 'personal_sketches_2c',
        'name': '2C sketch-anchored personal life stories & pair observation',
        'phase': 2,
        'subphase': '2C',
        'target_modes': ['nurturer_1phone', 'nurturer_2phone', 'solo_input'],
        'status': 'built',
        'built_in': 'life_prompts.txt (12 prompts) + Sketches.kt + SketchScreen.kt + Iroh SKETCH_BUNDLE + Web /sketches IndexedDB (live/frames/map modes)',
        'gap_note': '',
    },
    {
        'id': 'procedural_routines',
        'name': 'Everyday procedural routines (Make & Do)',
        'phase': 2,
        'subphase': '2C',
        'target_modes': ['solo_active', 'nurturer_1phone'],
        'status': 'built',
        'built_in': 'make.txt (8 routines: chai, nimbu, pack, morning, roti, table, sabzi, kitchen)',
        'gap_note': '',
    },
    {
        'id': 'graded_bridge_stories',
        'name': 'Graded Phase 2 stories, ultra-short clips & survival basics',
        'phase': 2,
        'subphase': '2C',
        'target_modes': ['solo_input', 'solo_active'],
        'status': 'partial',
        'built_in': '8 Panchatantra fables, voices:order, 53 P2 phrases (incl. e01-e32), 2 P2 dialogues',
        'gap_note': 'Add 12-16 dual-voice South Asian graded stories (150-300w), 6-8 checked -easy-4 clips, and more Phase 2 beginner dialogues.',
    },
    {
        'id': 'bridge_stories_3a',
        'name': '3A universally known bridge stories',
        'phase': 3,
        'subphase': '3A',
        'target_modes': ['solo_input', 'nurturer_1phone'],
        'status': 'built',
        'built_in': 'bridge.txt (8 public-domain Phase 3A stories with previews, Android Library + Web /stories)',
        'gap_note': 'Future enhancement: add recorded human audio narrations alongside TTS.',
    },
    {
        'id': 'scripts_and_reminiscing_3a',
        'name': '3A Scripts of Life & shared-experience reminiscing',
        'phase': 3,
        'subphase': '3A',
        'target_modes': ['nurturer_1phone', 'solo_input', 'world_bridge'],
        'status': 'built',
        'built_in': 'interviews.txt (40 everyday events, 15 places, 12 things, 2 reminisce guides), EventScreen (six steps), InterviewScreen, Web /interviews, make:chai, rounds.txt',
        'gap_note': '',
    },
    {
        'id': 'silent_cartoon_3a',
        'name': '3A action cartoon / silent-video live narration',
        'phase': 3,
        'subphase': '3A',
        'target_modes': ['nurturer_1phone', 'nurturer_2phone', 'solo_input'],
        'status': 'built',
        'built_in': 'silent_videos.txt (7 CC-BY Blender Studio shorts), SilentVideoScreen (YouTube consent + local narration + Iroh send), Web /silent',
        'gap_note': 'Future enhancement: add optional helper live-transcription cues.',
    },
    {
        'id': 'role_plays_3a',
        'name': 'Reverse & ordinary role-plays and branching dialogues',
        'phase': 3,
        'subphase': '3A',
        'target_modes': ['solo_active', 'ai_rehearsal', 'nurturer_1phone'],
        'status': 'built',
        'built_in': 'dialogues.txt (10), role_plays.txt (12 for two people), RolePlayScreen, SwapScreen (helper first, both rounds recorded), Web /roles and /swaps, AI sla_you_play_me',
        'gap_note': '',
    },
    {
        'id': 'input_output_flooding_3a',
        'name': 'Input/Output Flooding & discourse repair phrases',
        'phase': 3,
        'subphase': '3A',
        'target_modes': ['solo_input', 'solo_active'],
        'status': 'built',
        'built_in': 'real.txt (# form 14 sets, # talk 7 sets, # act 5 sets said by different people); Reach.kt offers the forms a learner tries and misses',
        'gap_note': 'Have a native speaker hear the newest sets.',
    },
    {
        'id': 'host_stories_3b',
        'name': '3B host stories as shared stories',
        'phase': 3,
        'subphase': '3B',
        'target_modes': ['solo_input'],
        'status': 'partial',
        'built_in': 'stories.txt (9), Pratham tales.txt (22), watch.txt P3 (112 videos)',
        'gap_note': 'Add optional multi-day English plot-preview mode before first audio listen so unfamiliar local stories act as true shared stories.',
    },
    {
        'id': 'expository_and_speed_3c',
        'name': '3C familiar expository topics, rounds & native-speed bridge',
        'phase': 3,
        'subphase': '3C',
        'target_modes': ['solo_input', 'solo_active'],
        'status': 'built',
        'built_in': 'rounds.txt (61 prompts), voices.txt P3, topics.txt (5 concrete)',
        'gap_note': 'Add curated 3C expository/news/movie-plot summary prompts and earlier-story native-to-native retell templates.',
    },
    {
        'id': 'life_story_conversations_4',
        'name': '4 Life-story conversations & recursive expansion',
        'phase': 4,
        'subphase': '4',
        'target_modes': ['world_bridge', 'nurturer_1phone', 'ai_rehearsal'],
        'status': 'partial',
        'built_in': 'Life.kt (Asking + 3 stories), LifeTalk.kt (seven guided steps from the question to telling it back, and a growing list of what to ask more about), AI sla_prepare_for_real',
        'gap_note': 'Ship Together Stage 4 per docs/nurturer-pairing.md.',
    },
    {
        'id': 'walk_of_life_tours_4',
        'name': '4 Walk-of-Life Grand/Mini-Tour interviews & Lists of Life',
        'phase': 4,
        'subphase': '4',
        'target_modes': ['world_bridge', 'solo_input', 'nurturer_1phone'],
        'status': 'built',
        'built_in': 'interviews.txt (14 walks of life and one for any other work, 3 Grand/Mini-Tour & 2 Lists guides), InterviewScreen, Web /interviews, shows.txt, voices.txt P4 (6)',
        'gap_note': 'Checked clips for home, friends, language, and farewell units remain future audio additions.',
    },
    {
        'id': 'observation_and_holes_4',
        'name': '4 Detailed observation & lexical hole-finding',
        'phase': 4,
        'subphase': '4',
        'target_modes': ['solo_active', 'ai_rehearsal', 'world_bridge'],
        'status': 'built',
        'built_in': 'interviews.txt (2 observation & triangulation guides), InterviewScreen, Web /interviews, AI sla_find_the_holes, topics.txt (7)',
        'gap_note': '',
    },
    {
        'id': 'record_for_feedback_4',
        'name': '4 Record-yourself-for-feedback, 3-month benchmarks & retells',
        'phase': 4,
        'subphase': '4',
        'target_modes': ['solo_active', 'ai_rehearsal'],
        'status': 'built',
        'built_in': 'Telling.kt, Life.kt (3 stories/90d), AI sla_say_it_better',
        'gap_note': 'Replace single daily prompt with rotated R7 prompt bank in Today and optionally add mentor 3-column feedback table.',
    },
    {
        'id': 'native_massaging_and_words_5',
        'name': '5 Native-to-native massaging, listening library & shrinking words',
        'phase': 5,
        'subphase': '5',
        'target_modes': ['solo_input', 'solo_active', 'ai_rehearsal'],
        'status': 'built',
        'built_in': 'voices.txt P5 (5), 620 calls, ClipScreen, Shelf, Track, AI sla_talk_it_through',
        'gap_note': 'Tag stranger-vs-intimate explicitness; add cultural-expansion "ask a friend later" flag and learner audio import.',
    },
    {
        'id': 'cultural_talk_and_reading_5',
        'name': '5 Cultural discourse, proverbs, supercharged talk & solo reading',
        'phase': 5,
        'subphase': '5',
        'target_modes': ['solo_input', 'solo_active', 'world_bridge'],
        'status': 'partial',
        'built_in': 'real.txt (# say 6 proverbs), shows.txt P5 (9), phrases.txt (register/poetry/hindi_register/dohe), reads.txt (54 graded texts for adults), Reading/Dictionary',
        'gap_note': 'Add post-clip 5-lens cultural discussion prompts, humor/allusion pack, and serialized epic storytelling.',
    },
    {
        'id': 'phase6_sprints_media_lifestyle',
        'name': '6 Needs matrix, Stage A->B sprints, upper-edge media & un-6 check',
        'phase': 6,
        'subphase': '6',
        'target_modes': ['world_bridge', 'solo_input', 'solo_active'],
        'status': 'built',
        'built_in': 'Sprints.kt + SprintScreen.kt + Web /sprints (Needs Matrix, Stage A->B sprint tracker, 90-day check-in), shows.txt P6 (7), VideoScreen, Shelf',
        'gap_note': '',
    },
]

# Phase 1 concrete domain keywords checked against Together.THINGS + COMMANDS.
P1_CONCRETE_DOMAINS = {
    'home_objects': {'home', 'leaving', 'stories', 'words', 'calls', 'world', 'letter', 'table', 'chair', 'bed', 'bag', 'glasses', 'pen'},
    'food_drink': {'chai', 'food', 'water', 'milk', 'bread', 'rice', 'fruit', 'mango', 'apple', 'potato', 'onion', 'egg', 'plate', 'spoon', 'pot'},
    'people_social': {'friends', 'salaam', 'naam'},
    'transport_places': {'taxi', 'bazaar', 'farewell', 'nature', 'tale', 'bus', 'bike', 'river', 'school'},
    'body_actions': {'stand', 'sit', 'hand', 'eyes', 'clap', 'head', 'ear', 'laugh', 'phone', 'walk', 'stop', 'come', 'go', 'take', 'keep', 'drink', 'eat', 'write', 'sleep'},
    'spatial_numbers': {'above', 'below', 'right', 'three', 'door', 'left', 'two', 'five', 'ten', 'front', 'back', 'inside', 'outside'},
    'weather_nature_health': {'rain', 'poetry', 'health', 'other', 'sun', 'moon', 'bird', 'fish', 'cat', 'cow'},
}

INTENTIONAL_EMPTY_FILES = {'video-questions.txt'}

AGENT_CANONICAL_PHASE = {
    'sla_you_play_me': ('3A', 'role_plays_3a'),
    'sla_say_it_better': ('4', 'record_for_feedback_4'),
    'sla_half_the_facts': ('3A', 'barrier_info_gap'),
    'sla_find_the_holes': ('4', 'observation_and_holes_4'),
    'sla_prepare_for_real': ('4', 'life_story_conversations_4'),
    'sla_talk_it_through': ('5', 'native_massaging_and_words_5'),
}


def assets_dir(lang='ur'):
    return os.path.join(ROOT, 'app/src/main/assets/languages', lang)


def read(name, lang='ur'):
    with open(os.path.join(assets_dir(lang), name), encoding='utf8') as f:
        return f.read()


def read_optional(name, lang='ur'):
    path = os.path.join(assets_dir(lang), name)
    if not os.path.isfile(path):
        return None
    with open(path, encoding='utf8') as f:
        return f.read()


def cells(line):
    return [x.strip() for x in line.split('|')]


def blocks(text):
    out = []
    for raw in text.splitlines():
        if not raw.strip():
            continue
        if raw.startswith('#'):
            out.append((cells(raw[1:]), []))
        elif out:
            out[-1][1].append(raw)
    return out


def words_ur(text):
    """Exact mirror of Content.words() for Urdu script."""
    out = []
    word = []
    for c in text:
        code = ord(c)
        if 0x064B <= code <= 0x0655 or code in (0x0670, 0x0640):
            continue
        if c in ('\u200c', '\u200d'):
            if word:
                out.append(''.join(word))
                word = []
        elif c in PUNCT_DROP or not (0x0600 <= code <= 0x06FF):
            if word:
                out.append(''.join(word))
                word = []
        elif c == 'ي':
            word.append('ی')
        elif c == 'ك':
            word.append('ک')
        elif c == 'ۂ':
            word.append('ہ')
        elif c == 'ۓ':
            word.append('ے')
        else:
            word.append(c)
    if word:
        out.append(''.join(word))
    return out


def words_deva(text):
    """Tokenize Devanagari text (for graceful fallback in --fit)."""
    out = []
    word = []
    for c in text:
        code = ord(c)
        if 0x0900 <= code <= 0x097F and c not in ('।', '॥'):
            word.append(c)
        elif word:
            out.append(''.join(word))
            word = []
    if word:
        out.append(''.join(word))
    return out


def need_index(size):
    if size < 8:
        return max(0, size - 1)
    skip = max(1, (size * 5) // 100) + (1 if size < 35 else 0)
    return max(0, size - 1 - skip)


def clip_need(tokens, common):
    if not tokens:
        return 1
    ranks = sorted(common.get(t, len(common)) for t in tokens)
    return ranks[need_index(len(ranks))] + 1


def p90_rank(tokens, common):
    if not tokens:
        return 0
    ranks = sorted(common.get(t, len(common)) for t in tokens)
    idx = min(len(ranks) - 1, max(0, int((len(ranks) - 1) * 0.9)))
    return ranks[idx] + 1


def strain(rate, clear):
    val = math.exp(0.35 * (rate - 3.0) + (85 - clear) / 100.0)
    return max(0.6, min(2.0, val))


def smoothed_load(tokens, common, pace_entry, roles_count):
    mult = strain(pace_entry[0], pace_entry[1]) if pace_entry else 1.0
    call = 1.45 if roles_count >= 2 else 1.0
    return int(clip_need(tokens, common) * mult * call)


def clip_phase(seconds, load, roles_count, pace_entry, file_name=''):
    if roles_count >= 2 or seconds > 90.0 or load > 3500 or ('-formal' in file_name and load > 2500):
        return 5
    if seconds > 45.0 or load > 2200 or (pace_entry and (pace_entry[0] >= 3.7 or pace_entry[1] < 70)):
        return 4
    if seconds > 20.0 or load > 1200:
        return 3
    return 2


def clip_register(clip_id, file_name=''):
    low = (file_name or '').lower()
    if '-hindi-formal' in low:
        return 0
    if '-hindi' in low:
        return 1
    if '-urdu-formal' in low:
        return 4
    if file_name and ('lucknow' in low or 'urdu' in low):
        return 3
    if not file_name and clip_id in SHARED_VOICES:
        return 2
    if not file_name:
        return 3
    return 2


def unmark_masc(s):
    return re.sub(r'\{([^/}]*)/[^}]*\}', r'\1', s)


def phrase_phase(deck, ur_text, common):
    tokens = words_ur(unmark_masc(ur_text))
    max_rank = max((common.get(t, len(common)) for t in tokens), default=0)
    if deck in ('register', 'poetry', 'hindi_register', 'dohe'):
        return 5
    if deck in ('survival', 'daily', 'kitchen', 'shopping', 'travel', 'health_care'):
        return 2
    if deck in ('work_tech', 'storytelling', 'verbs_flow', 'fillers', 'family_life', 'pak_daily', 'hindi_daily'):
        return 3
    if deck == 'society':
        return 4
    if deck in ('tehzeeb', 'shishtachar', 'opinion'):
        return 3 if max_rank < 1500 else 4
    if deck == 'idioms':
        return 4
    if deck in ('shehar', 'connect', 'grammar', 'feelings'):
        return 2 if max_rank < 1000 else 3
    return 3


def phrase_register(deck):
    if deck in ('poetry', 'register'):
        return range(3, 5)
    if deck in ('dohe', 'hindi_register'):
        return range(0, 2)
    if deck in ('tehzeeb', 'pak_daily'):
        return range(2, 5)
    if deck in ('shishtachar', 'hindi_daily'):
        return range(0, 3)
    return range(0, 5)


def story_register(sid):
    if sid in ('nawab', 'bhool', 'khat'):
        return range(2, 5)
    if sid in ('banaras', 'patr', 'birbal'):
        return range(0, 3)
    return range(0, 5)


def story_load(lines_ur, common):
    all_w = [w for line in lines_ur for w in words_ur(line)]
    return len(all_w) + 4 * sum(1 for w in set(all_w) if common.get(w, len(common)) >= 2000)


def book_phase(book_id):
    return 1 if book_id in ('read', 'count', 'fire', 'tall', 'croc') else 2


def dialogue_phase(did):
    if did in ('chai_shop', 'parichay'):
        return 2
    return 3 if did in ('makaan', 'bazaar', 'train', 'doctor') else 4


def dialogue_register(did):
    if did in ('mehmaan', 'rukhsat'):
        return range(2, 5)
    if did in ('parichay', 'tyohar'):
        return range(0, 3)
    return range(0, 5)


def topic_phase(idx):
    return 3 if idx in (0, 2, 6, 10, 11) else 4


def show_phase(sid):
    if sid in ('sarangi', 'ibtedai'):
        return 3
    if sid in ('qissa', 'taxi', 'hyderabadi', 'qalai', 'neelesh', 'veena', 'sitaar'):
        return 4
    if sid in ('storyjam', 'karachi', 'jyoti', 'nawab', 'urdunama', 'duniya', 'dinbhar', 'puliyabaazi', 'malhar', 'khayal', 'lallantop', 'bbcurdu'):
        return 5
    return 6


def show_register(sid):
    if sid in ('duniya', 'vivechana', 'dinbhar', 'puliyabaazi', 'neelesh', 'kahanisuno', 'veena', 'malhar', 'sarangi', 'lallantop', 'abhivyakti', 'jyoti'):
        return range(0, 3)
    if sid in ('urdunama', 'urdubagh', 'nawab', 'rekhtaroom'):
        return range(3, 5)
    if sid in ('qissa', 'hyderabadi', 'karachi', 'sitaar', 'khayal', 'ibtedai', 'bbcurdu'):
        return range(2, 5)
    return range(0, 5)


def real_phase(kind, rid):
    if kind == 'form':
        return 3
    if kind == 'talk':
        return 3 if rid in ('greet', 'on', 'again') else 4
    return 4


def real_register(kind):
    return range(0, 5)


def unit_entry_phase(uid):
    if uid in ('food', 'city', 'home'):
        return 2
    if uid in ('bazaar', 'health', 'tale', 'nature', 'welcome'):
        return 3
    if uid in ('friends', 'opinion', 'language', 'farewell'):
        return 4
    if uid == 'calls':
        return 5
    return 3


def phase_to_subphase(kind, phase, subtype=''):
    if kind == 'watch':
        if phase == 1:
            return '1A'
        if phase == 2:
            return '2B'
        return '3B'
    if kind == 'book':
        return '1A' if phase == 1 else '2A'
    if kind == 'together':
        if subtype in ('things', 'commands'):
            return '1A'
        if subtype in ('hellos', 'rescue', 'scenes'):
            return '1B'
        return '2A'
    if kind == 'strip':
        return '2A'
    if kind == 'make':
        return '2C'
    if kind == 'tale':
        if phase == 2:
            return '2C'
        if phase == 3:
            return '3B'
        return '4'
    if kind == 'story':
        return '3B'
    if kind == 'dialogue':
        if phase == 2:
            return '2C'
        return '3A' if phase == 3 else '4'
    if kind == 'phrase':
        if phase == 2:
            return '2C'
        if phase == 3:
            return '3A'
        return str(phase)
    if kind == 'real':
        if subtype == 'form':
            return '3A'
        if subtype == 'talk':
            return '3A' if phase == 3 else '4'
        return '4'
    if kind == 'round':
        return '3C'
    if kind == 'topic':
        return '3C' if phase == 3 else '4'
    if kind == 'clip':
        if phase == 2:
            return '2C'
        if phase == 3:
            return '3C'
        return str(phase)
    if kind == 'show':
        return str(phase)
    return str(phase)


def held_texts(name):
    """One of the files in core/src/texts: each part's lines, split at the bars."""
    parts = {}
    for l in open(os.path.join(ROOT, 'core/src/texts', name), encoding='utf8').read().splitlines():
        if l.startswith('# '):
            here = parts[l[2:].strip()] = []
        elif l.strip() and not l.startswith('//'):
            here.append([x.strip() for x in l.split('|')])
    return parts


def parse_together(lang='ur'):
    """Parse Together.kt and the texts of helper sessions, and check strips/ asset files."""
    path = os.path.join(ROOT, 'core/src/commonMain/kotlin/app/guftagu/Together.kt')
    out = {
        'things': [],
        'commands': [],
        'scenes': [],
        'hellos': [],
        'rescue_count': 0,
        'strips': [],
        'tales_books': [],
        'tales_covers': [],
        'tales_own': [],
        'wordless_file_errors': [],
        'busy_file_errors': [],
        'missing_strip_files': [],
        'zero_strip_files': [],
        'orphan_strip_files': [],
    }
    if not os.path.isfile(path):
        return out
    src = open(path, encoding='utf8').read()

    texts = held_texts('sittings.txt')
    out['things'] = [{'id': l[0], 'ur': l[1]} for l in texts['things']]
    out['commands'] = [{'id': l[0], 'ur': l[1]} for l in texts['commands']]
    # The busy pictures: one file each.
    out['scenes'] = [p.split()[1] for p in texts if p.startswith('busy ')]
    busy_dir = os.path.join(assets_dir(lang), 'busy')
    drawn, asked = {f for f in os.listdir(busy_dir) if os.path.getsize(os.path.join(busy_dir, f))} if os.path.isdir(busy_dir) else set(), {f'{b}.jpg' for b in out['scenes']}
    out['busy_file_errors'] = [(f, 'Missing or empty') for f in sorted(asked - drawn)] + [(f, 'Orphan') for f in sorted(drawn - asked)]
    m = re.search(r'val HELLOS = listOf\((.*?)\n\s*private fun meet', src, re.S)
    if m:
        out['hellos'] = re.findall(r'"([a-z_]+)"\s+to\s+Line\(', m.group(1))
    m = re.search(r'val RESCUE = listOf\((.*?)\)\s*\n\s*/\*\*', src, re.S)
    if m:
        out['rescue_count'] = len(re.findall(r'line\(', m.group(1)))
    out['strips'] = [{'id': l[0], 'title': l[1]} for l in texts['strips']]
    m = re.search(r'val TALES = listOf\((.*?)\)\.map', src, re.S)
    if m:
        out['tales_books'] = re.findall(r'"([a-z]+)"\s+to\s+"', m.group(1))
    m = re.search(r'val one = listOf\((.*?)\)', src, re.S)
    if m:
        out['tales_covers'] = re.findall(r'"([a-z]+)"', m.group(1))

    # Our own wordless stories: one question, and so one picture, for each page.
    wanted = set()
    for part, lines in texts.items():
        if part.startswith('wordless '):
            sid = part.split()[1]
            out['tales_own'].append(sid)
            wanted |= {f'{sid}-{k:02}.jpg' for k in range(1, len(lines) + 1)}
    wordless_dir = os.path.join(assets_dir(lang), 'wordless')
    there = {f for f in os.listdir(wordless_dir) if os.path.getsize(os.path.join(wordless_dir, f))} if os.path.isdir(wordless_dir) else set()
    out['wordless_file_errors'] = [(f, 'Missing or empty') for f in sorted(wanted - there)] + [(f, 'Orphan') for f in sorted(there - wanted)]

    strips_dir = os.path.join(assets_dir(lang), 'strips')
    expected = set()
    for st in out['strips']:
        for idx in range(1, 5):
            fn = f"{st['id']}-0{idx}.jpg"
            expected.add(fn)
            fp = os.path.join(strips_dir, fn)
            if not os.path.isfile(fp):
                out['missing_strip_files'].append(fn)
            elif os.path.getsize(fp) == 0:
                out['zero_strip_files'].append(fn)
    if os.path.isdir(strips_dir):
        actual = {f for f in os.listdir(strips_dir) if f.endswith('.jpg')}
        out['orphan_strip_files'] = sorted(actual - expected)
    return out


VALID_META_STATUSES = {'reviewed', 'native_checked', 'draft', 'external'}
ARCHETYPE_IDS = {a['id'] for a in ARCHETYPES}


def _parse_meta_register(raw):
    s = raw.strip()
    if '..' in s:
        a, b = s.split('..', 1)
        lo, hi = int(a.strip()), int(b.strip())
    else:
        lo = hi = int(s)
    if not (0 <= lo <= hi <= 4):
        raise ValueError(f'register out of range 0..4: {raw!r}')
    return range(lo, hi + 1)


def parse_metadata(lang='ur'):
    """Parse metadata.txt single source of truth and collect row validation errors."""
    text = read_optional('metadata.txt', lang)
    if text is None:
        return False, {}, []
    entries = {}
    errors = []
    for line_no, raw in enumerate(text.splitlines(), 1):
        line = raw.strip()
        if not line or line.startswith('#'):
            continue
        cols = [c.strip() for c in line.split('|')]
        if len(cols) < 8:
            errors.append((f'metadata.txt:{line_no}', f'Expected >=8 pipe columns, got {len(cols)}.'))
            continue
        key, ph_raw, sp, reg_raw, var_raw, arch, modes_raw, status = cols[:8]
        preview = cols[8] if len(cols) > 8 else ''
        if not key or ':' not in key:
            errors.append((f'metadata.txt:{line_no}', f'Invalid metadata key: {key!r}'))
            continue
        if key in entries:
            errors.append((key, f'Duplicate metadata key on line {line_no}.'))
            continue
        try:
            ph = int(ph_raw)
            if ph not in range(0, 7):
                raise ValueError(f'phase {ph} not in 0..6')
        except ValueError as exc:
            errors.append((key, f'Invalid phase: {exc}'))
            continue
        if sp and sp not in SUBPHASES:
            errors.append((key, f'Invalid subphase: {sp!r}'))
            continue
        try:
            reg = _parse_meta_register(reg_raw)
        except ValueError as exc:
            errors.append((key, f'Invalid register: {exc}'))
            continue
        if arch and arch not in ARCHETYPE_IDS:
            errors.append((key, f'Unknown archetype: {arch!r}'))
            continue
        modes = [m.strip() for m in modes_raw.split(',') if m.strip()]
        bad_modes = [m for m in modes if m not in MODES]
        if bad_modes:
            errors.append((key, f'Invalid mode(s): {bad_modes}'))
            continue
        if status not in VALID_META_STATUSES:
            errors.append((key, f'Invalid status: {status!r}'))
            continue
        varieties = [v.strip() for v in var_raw.split(',') if v.strip()]
        entries[key] = {
            'key': key,
            'phase': ph,
            'subphase': sp,
            'register': reg,
            'varieties': varieties,
            'archetype': arch,
            'modes': modes,
            'status': status,
            'preview': preview,
        }
    return True, entries, errors


def parse_course(text, meta=None):
    """Parse course.txt into full unit dictionaries."""
    meta = meta or {}
    units = []
    for h, body in blocks(text):
        m = meta.get(f'unit:{h[0]}')
        ep = m['phase'] if (m and m['phase'] in range(1, 7)) else unit_entry_phase(h[0])
        u = {
            'id': h[0],
            'title': h[1] if len(h) > 1 else h[0],
            'entry_phase': ep,
            'phrases': [],
            'clips': [],
            'talk': [],
            'story': [],
            'speak': [],
            'topics': [],
            'shows': [],
        }
        for line in body:
            if ':' not in line:
                continue
            k, v = line.split(':', 1)
            k = k.strip()
            v = v.strip()
            if k in ('phrases', 'clips', 'talk', 'story', 'speak', 'shows'):
                u[k].extend(v.split())
            elif k == 'topics':
                u['topics'].extend(x.strip() for x in v.split(',') if x.strip())
        units.append(u)
    return units


def parse_timing_headers(text):
    if not text:
        return set()
    return {l[1:].strip() for l in text.splitlines() if l.startswith('#')}


def parse_teacher_sections(text):
    if not text:
        return set()
    return {l[1:].strip() for l in text.splitlines() if l.startswith('#')}


def parse_agent_activities():
    path = os.path.join(ROOT, 'agent/activities.json')
    if not os.path.isfile(path):
        return []
    with open(path, encoding='utf8') as f:
        data = json.load(f)
    return [{'name': a.get('name', ''), 'phase': a.get('phase'), 'title': a.get('title', '')} for a in data]


def run_lints(ctx):
    """Evaluate automated anti-pattern lint rules L01-L13."""
    lints = []

    def add_lint(code, severity, phase, item, message):
        lints.append({
            'code': code,
            'severity': severity,
            'phase': phase,
            'item': item,
            'message': message,
        })

    # L01: No unscripted native clips in Phase 1
    for c in ctx['voices']:
        if c['phase'] <= 1:
            add_lint('L01_NO_NATIVE_IN_P1', 'error', '1A', c['id'],
                     f"Native clip '{c['id']}' was classified into Phase {c['phase']}.")

    # L02: Register zero-holes (R0..R2 vs R3..R4)
    by_reg = ctx['by_register']
    all_kinds = sorted({k for r in range(5) for k in by_reg[str(r)].keys()})
    for kind in all_kinds:
        low_sum = sum(by_reg[str(r)].get(kind, 0) for r in (0, 1, 2))
        high_sum = sum(by_reg[str(r)].get(kind, 0) for r in (3, 4))
        hi_end = sum(by_reg[str(r)].get(kind, 0) for r in (0, 1))
        if low_sum > 0 and high_sum == 0:
            add_lint('L02_REGISTER_ZERO_HOLE', 'warn', '1A-2B', kind,
                     f"'{kind}' has {low_sum} items in R0-R2 and 0 in R3-R4 (Urdu end).")
        elif high_sum > 0 and hi_end == 0:
            add_lint('L02_REGISTER_ZERO_HOLE', 'warn', '2C-5', kind,
                     f"'{kind}' has {high_sum} items in R3-R4 and 0 in R0-R1 (Hindi end).")

    # L03: Phase 1-2 lexical spikes
    common = ctx['common']
    for item in ctx['together']['things'] + ctx['together']['commands']:
        toks = words_ur(item['ur'])
        missing = [t for t in toks if t not in common]
        if missing:
            add_lint('L03_P1_P2_LEXICAL_SPIKE', 'warn', '1A', f"together:{item['id']}",
                     f"Phase 1 word(s) absent from common.txt: {', '.join(missing)}")
    for ph in ctx['survival_spikes']:
        add_lint('L03_P1_P2_LEXICAL_SPIKE', 'warn', '2C', ph['id'],
                 f"Survival phrase '{ph['id']}' has max_rank={ph['max_rank']} (>=3000).")

    # L04: Timing & pace coverage for books and voices
    if ctx['has_books']:
        for bid in ctx['book_ids']:
            if f'book-{bid}' not in ctx['book_times']:
                add_lint('L04_TIMING_COVERAGE', 'error', '1A-2A', f'book:{bid}',
                         f"Book '{bid}' missing '#book-{bid}' in book-times.txt.")
    if ctx['has_voices']:
        for c in ctx['voices']:
            if c['id'] not in ctx['voice_times']:
                add_lint('L04_TIMING_COVERAGE', 'error', f"P{c['phase']}", f"voice:{c['id']}",
                         f"Voice '{c['id']}' missing '#{c['id']}' in times.txt.")
            if c['id'] not in ctx['pace']:
                add_lint('L04_TIMING_COVERAGE', 'error', f"P{c['phase']}", f"voice:{c['id']}",
                         f"Voice '{c['id']}' missing entry in pace.txt.")

    # L05: Strip asset completeness & orphans
    if ctx['has_together']:
        for fn in ctx['together']['missing_strip_files']:
            add_lint('L05_STRIP_ASSETS_COMPLETE', 'error', '2A', fn,
                     f"Missing strip panel file: strips/{fn}")
        for fn in ctx['together']['zero_strip_files']:
            add_lint('L05_STRIP_ASSETS_COMPLETE', 'error', '2A', fn,
                     f"Empty (0-byte) strip panel file: strips/{fn}")
        for fn in ctx['together']['orphan_strip_files']:
            add_lint('L05_STRIP_ASSETS_COMPLETE', 'error', '2A', fn,
                     f"Orphan strip panel file not listed in Together.STRIPS: strips/{fn}")

        for fn, what in ctx['together']['wordless_file_errors']:
            add_lint('L05_STRIP_ASSETS_COMPLETE', 'error', '2A', fn,
                     f"{what} wordless story picture: wordless/{fn}")
        for fn, what in ctx['together']['busy_file_errors']:
            add_lint('L05_STRIP_ASSETS_COMPLETE', 'error', '1B', fn, f"{what} busy picture: busy/{fn}")

    # L06: Empty .txt asset files
    ldir = assets_dir(ctx['lang'])
    if os.path.isdir(ldir):
        for fn in sorted(os.listdir(ldir)):
            fp = os.path.join(ldir, fn)
            if fn.endswith('.txt') and fn not in INTENTIONAL_EMPTY_FILES and os.path.isfile(fp) and os.path.getsize(fp) == 0:
                add_lint('L06_EMPTY_ASSET_FILE', 'warn', '5-6', fn,
                         f"Asset file '{fn}' is empty (0 bytes).")

    # L07: Diglossia / formal-register overload alert (p90 > 4000 in P2-P3)
    for row in ctx['spoken_p90']:
        if row['phase'] in (2, 3) and row['p90'] > 4000:
            add_lint('L07_DIGLOSSIA_REGISTER_ALERT', 'warn', f"P{row['phase']}", f"{row['kind']}:{row['id']}",
                     f"{row['kind']} '{row['id']}' (P{row['phase']}) has p90 rank {row['p90']} (>4000); check spoken vs literary register.")

    # L08: Phase 3 shared-story gap
    arch_counts = ctx['arch_counts']
    if arch_counts.get('bridge_stories_3a', 0) == 0:
        add_lint('L08_PHASE3_SHARED_STORY_GAP', 'info', '3A', 'bridge_stories_3a',
                 'Phase 3A has 0 universally known bridge stories with pre-learned plot support.')
    p3b_missing = ctx.get('p3b_missing_preview', arch_counts.get('host_stories_3b', 0))
    if p3b_missing > 0:
        add_lint('L08_PHASE3_SHARED_STORY_GAP', 'info', '3B', 'host_stories_3b',
                 f"{p3b_missing} Phase 3B local stories/tales lack optional plot-preview metadata for first listen.")

    # L09: Course unit content holes
    for u in ctx['units']:
        if not u['clips']:
            add_lint('L09_UNIT_CONTENT_HOLES', 'warn', f"P{u['entry_phase']}", f"unit:{u['id']}",
                     f"Unit '{u['id']}' has 0 checked clips.")
        if u['id'] != 'calls' and not u['phrases']:
            add_lint('L09_UNIT_CONTENT_HOLES', 'warn', f"P{u['entry_phase']}", f"unit:{u['id']}",
                     f"Unit '{u['id']}' has 0 phrases.")

    # L10: Agent phase drift & Rule R7 speaking prompt checks
    for a in ctx['agent']:
        ph = a['phase']
        if not isinstance(ph, int) or ph not in range(1, 7):
            add_lint('L10_AGENT_PHASE_DRIFT', 'warn', 'agent', a['name'],
                     f"Agent activity '{a['name']}' has invalid phase: {ph!r}.")
        elif a['name'] in AGENT_CANONICAL_PHASE:
            canon_sub, _ = AGENT_CANONICAL_PHASE[a['name']]
            canon_ph = int(canon_sub[0])
            if ph != canon_ph:
                add_lint('L10_AGENT_PHASE_DRIFT', 'warn', f"P{ph}->{canon_sub}", a['name'],
                         f"Agent '{a['name']}' is tagged phase {ph} in activities.json; canonical GPA archetype starts at {canon_sub}.")
    if ctx['has_topics'] and not ctx['topic_lines']:
        add_lint('L10_AGENT_PHASE_DRIFT', 'warn', '3C-4', 'topics.txt',
                 'topics.txt is empty; speaking prompts missing (Rule R7).')
    else:
        yest_hits = sum(
            1 for l in ctx['topic_lines']
            if re.search(r'\byesterday\b|\bکل\b|\bकल\b', l, re.I)
        )
        if yest_hits > 1:
            add_lint('L10_AGENT_PHASE_DRIFT', 'warn', '3C-4', 'topics.txt',
                     f"{yest_hits} prompts in topics.txt mention 'yesterday'; vary prompts per Rule R7.")

    # L11: Instructor register parity & no Arabic script in hindi.txt
    if ctx['teacher_sets']:
        base_name = 'teacher.txt'
        base_keys = ctx['teacher_sets'].get(base_name, set())
        for fn, keys in ctx['teacher_sets'].items():
            if fn == base_name:
                continue
            missing = sorted(base_keys - keys)
            extra = sorted(keys - base_keys)
            if missing or extra:
                add_lint('L11_INSTRUCTOR_REGISTER_PARITY', 'error', 'all', fn,
                         f"{fn} section mismatch vs {base_name}: missing={missing}, extra={extra}.")
    if ctx['hindi_arabic_lines']:
        add_lint('L11_INSTRUCTOR_REGISTER_PARITY', 'error', 'all', 'hindi.txt',
                 f"hindi.txt has {len(ctx['hindi_arabic_lines'])} line(s) containing Arabic script (first: line {ctx['hindi_arabic_lines'][0]}).")

    # L12: Phase 1-2 curve cliff checks
    if ctx['has_make'] and ctx['make_count'] < 3:
        add_lint('L12_PHASE_CURVE_CLIFF', 'warn', '2C', 'make.txt',
                 f"Only {ctx['make_count']} procedural routine(s) in make.txt (target >= 3 for Phase 2 bridge).")
    if ctx['has_dialogues'] and ctx['p2_dialogues'] == 0:
        add_lint('L12_PHASE_CURVE_CLIFF', 'warn', '2C', 'dialogues.txt',
                 '0 Phase 2 beginner dialogues (cliff between picture books and Phase 3 dialogues).')
    p12_audio_min = ctx['books_audio_minutes']['p1'] + ctx['books_audio_minutes']['p2']
    if ctx['has_books'] and p12_audio_min < 15.0:
        add_lint('L12_PHASE_CURVE_CLIFF', 'warn', '1A-2A', 'books.txt',
                 f"Phase 1-2 bundled offline book audio is {p12_audio_min:.1f} min (< 15.0 min).")

    # L13: Rule P1 — no hour targets or fluency promises in instructor/UI copy
    p1_pat = re.compile(r'\b\d+\s*hours?\b|\bfluent\b|\bfluency\b', re.I)
    for fn, txt in ctx['p1_scan_files'].items():
        for idx, line in enumerate(txt.splitlines(), 1):
            if line.lstrip().startswith('#'):
                continue
            if p1_pat.search(line):
                add_lint('L13_P1_NO_HOURS_OR_FLUENCY_PROMISE', 'error', 'all', f'{fn}:{idx}',
                         f"Rule P1 violation candidate in {fn}:{idx}: '{line.strip()[:80]}'")

    # L14: Devanagari / Roman lexical alignment (flags high-Hindi words paired with Urdu Roman)
    hi_ro_splits = (
        ('यात्री', 'musaafir'), ('व्यक्ति', 'shakhs'), ('धन्यवाद', 'shukriya'),
        ('वाक्य', 'juml'), ('परिचय', 'taaruf'), ('कहानी', 'qiss'),
        ('सहमत', 'muttafiq'), ('अनुरोध', 'darkhwaast'), ('समय', 'waqt'),
        ('रसोई', 'baawarchi'), ('माफ़ी', 'maazarat'), ('दोष', 'qusoor'),
        ('शब्द', 'lafz'), ('प्रतीक्षा', 'intezaar'), ('मित्र', 'dost'),
        ('कठिन', 'mushkil'), ('पुस्तक', 'kitaab'), ('सहायता', 'madad'),
        ('आवश्यक', 'zaroor'), ('उचित', 'munaasib'), ('भेंट', 'mulaaqaat'),
        ('स्वास्थ्य', 'sehat'), ('चिकित्सक', 'doctor'), ('दवाइयाँ', 'adwiyaat'),
        ('क्रिया', 'fel'),
    )
    for fn in ('strips.txt', 'pointing.txt', 'commands.txt', 'places.txt', 'maps.txt', 'halves.txt', 'phonemes.txt', 'structured_input.txt', 'shows.txt', 'real.txt', 'books.txt', 'dialogues.txt', 'stories.txt', 'bridge.txt', 'silent_videos.txt', 'life_prompts.txt', 'interviews.txt', 'make.txt', 'role_plays.txt'):
        txt = read_optional(fn) or ''
        for idx, line in enumerate(txt.splitlines(), 1):
            if '|' not in line or (line.startswith('#') and fn != 'role_plays.txt') or (fn not in ('interviews.txt', 'role_plays.txt') and line.startswith('@')):
                continue
            cleaned = line[1:] if (fn == 'interviews.txt' and line[:1] in ('@', '*')) or fn == 'role_plays.txt' else line
            parts = [c.strip() for c in cleaned.split('|')]
            for i in range(len(parts) - 2):
                hi_col, ro_col = parts[i + 1], parts[i + 2].lower()
                if any('\u0900' <= ch <= '\u097f' for ch in hi_col) and any('a' <= ch <= 'z' for ch in ro_col):
                    diffs = [f'{h}!={r}' for h, r in hi_ro_splits if h in hi_col and r in ro_col]
                    if diffs:
                        add_lint('L14_SCRIPT_ROMAN_SPLIT', 'error', 'all', f'{fn}:{idx}',
                                 f"Devanagari/Roman lexical split in {fn}:{idx} ({', '.join(diffs)})")
                    break

    # L15: Unified metadata.txt completeness & schema validity
    if ctx.get('has_metadata'):
        meta_entries = ctx['meta_entries']
        expected_keys = ctx['expected_meta_keys']
        for item, msg in ctx['meta_errors']:
            add_lint('L15_METADATA_COVERAGE', 'error', 'all', item, msg)
        for key in sorted(expected_keys - set(meta_entries.keys())):
            add_lint('L15_METADATA_COVERAGE', 'error', 'all', key,
                     f"Missing entry '{key}' in metadata.txt.")
        for key in sorted(set(meta_entries.keys()) - expected_keys):
            if not key.startswith('watch:'):
                add_lint('L15_METADATA_COVERAGE', 'error', 'all', key,
                         f"Orphan metadata.txt entry '{key}' has no matching content item.")

    return lints


def audit(lang='ur'):
    common_txt = read_optional('common.txt', lang) or ''
    common = {}
    for i, w in enumerate([l.strip() for l in common_txt.splitlines() if l.strip()]):
        if w not in common:
            common[w] = i

    pace = {}
    pace_txt = read_optional('pace.txt', lang) or ''
    for l in pace_txt.splitlines():
        if l.strip():
            parts = l.split()
            pace[parts[0]] = (float(parts[1]), int(parts[2]))

    has_metadata, meta_entries, meta_errors = parse_metadata(lang)
    expected_meta_keys = set()
    p3b_missing_preview = 0
    stories_total = 0
    stories_with_preview = 0

    by_phase = collections.defaultdict(collections.Counter)
    by_reg = collections.defaultdict(collections.Counter)
    by_subphase = collections.defaultdict(collections.Counter)
    by_mode = collections.defaultdict(collections.Counter)
    by_subphase_mode = {sp: {m: 0 for m in MODES} for sp in SUBPHASES}
    arch_counts = collections.Counter()
    clips = []
    spoken_p90 = []
    survival_spikes = []
    book_ids = []
    books_audio_minutes = {'p1': 0.0, 'p2': 0.0}
    make_count = 0
    p2_dialogues = 0
    topic_lines = []

    def add(kind, phase, reg_range, subphase=None, modes=None, archetype=None):
        by_phase[phase][kind] += 1
        for r in reg_range:
            by_reg[r][kind] += 1
        sp = subphase or str(phase)
        if sp in by_subphase_mode:
            by_subphase[sp][kind] += 1
        for m in (modes or ['solo_input']):
            by_mode[m][kind] += 1
            if sp in by_subphase_mode and m in by_subphase_mode[sp]:
                by_subphase_mode[sp][m] += 1
        if archetype:
            arch_counts[archetype] += 1

    # watch.txt
    watch_txt = read_optional('watch.txt', lang)
    if watch_txt:
        for l in watch_txt.splitlines():
            if l.strip():
                p = cells(l)
                vid = p[1]
                lvl = int(p[0])
                reg = p[5].strip().lower() if len(p) > 5 and p[5].strip() else 'hi'
                m = meta_entries.get(f'watch:{vid}')
                reg_range = m['register'] if m else (range(2, 5) if reg == 'ur' else (range(0, 5) if reg == 'both' else range(0, 3)))
                ph = m['phase'] if (m and m['phase'] in range(1, 7)) else max(1, min(3, lvl))
                sp = (m['subphase'] or phase_to_subphase('watch', ph)) if m else phase_to_subphase('watch', ph)
                modes = (m['modes'] or ['solo_input']) if m else ['solo_input']
                arch = (m['archetype'] or ('visual_ci_input' if ph <= 2 else 'host_stories_3b')) if m else ('visual_ci_input' if ph <= 2 else 'host_stories_3b')
                add('watch', ph, reg_range, sp, modes, arch)

    # books.txt
    books_txt = read_optional('books.txt', lang)
    if books_txt:
        for h, body in blocks(books_txt):
            bid = h[0]
            expected_meta_keys.add(f'book:{bid}')
            m = meta_entries.get(f'book:{bid}')
            book_ids.append(bid)
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else book_phase(bid)
            reg_range = m['register'] if m else range(0, 5)
            sp = (m['subphase'] or phase_to_subphase('book', ph)) if m else phase_to_subphase('book', ph)
            modes = (m['modes'] or ['solo_input', 'solo_active']) if m else ['solo_input', 'solo_active']
            arch = (m['archetype'] or 'visual_ci_input') if m else 'visual_ci_input'
            max_end = 0.0
            for l in body:
                if l.startswith('='):
                    p = cells(l[1:])
                    if len(p) >= 2:
                        try:
                            max_end = max(max_end, float(p[1]))
                        except ValueError:
                            pass
            books_audio_minutes['p1' if ph == 1 else 'p2'] += max_end / 60.0
            add('books', ph, reg_range, sp, modes, arch)
    books_audio_minutes = {k: round(v, 2) for k, v in books_audio_minutes.items()}

    # make.txt
    make_txt = read_optional('make.txt', lang)
    if make_txt:
        for h, _ in blocks(make_txt):
            mid = h[0]
            expected_meta_keys.add(f'make:{mid}')
            m = meta_entries.get(f'make:{mid}')
            make_count += 1
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else 2
            reg_range = m['register'] if m else range(0, 5)
            sp = (m['subphase'] or phase_to_subphase('make', ph)) if m else phase_to_subphase('make', ph)
            modes = (m['modes'] or ['solo_active', 'nurturer_1phone']) if m else ['solo_active', 'nurturer_1phone']
            arch = (m['archetype'] or 'procedural_routines') if m else 'procedural_routines'
            add('make', ph, reg_range, sp, modes, arch)

    # strips.txt (solo listening & sequencing)
    strips_txt = read_optional('strips.txt', lang)
    if strips_txt:
        for h, _ in blocks(strips_txt):
            sid = h[0]
            expected_meta_keys.add(f'strip:{sid}')
            m = meta_entries.get(f'strip:{sid}')
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else 2
            reg_range = m['register'] if m else range(0, 5)
            sp = (m['subphase'] or '2A') if m else '2A'
            modes = (m['modes'] or ['solo_input']) if m else ['solo_input']
            arch = (m['archetype'] or 'pragmatic_strips') if m else 'pragmatic_strips'
            add('strips_solo', ph, reg_range, sp, modes, arch)

    # phonemes.txt (Phase 1B daily phonemic acuity packs)
    phonemes_txt = read_optional('phonemes.txt', lang)
    if phonemes_txt:
        for h, _ in blocks(phonemes_txt):
            pid = h[0]
            expected_meta_keys.add(f'phoneme:{pid}')
            m = meta_entries.get(f'phoneme:{pid}')
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else 1
            reg_range = m['register'] if m else (_parse_meta_register(h[8]) if len(h) > 8 else range(0, 5))
            sp = (m['subphase'] or '1B') if m else '1B'
            modes = (m['modes'] or ['solo_input', 'nurturer_1phone']) if m else ['solo_input', 'nurturer_1phone']
            arch = (m['archetype'] or 'phonemic_acuity') if m else 'phonemic_acuity'
            add('phonemes', ph, reg_range, sp, modes, arch)

    # pointing.txt (Phase 1A first words, alone or with a helper)
    pointing_txt = read_optional('pointing.txt', lang)
    if pointing_txt:
        # Lines that start with // say how it is written.
        for h, _ in blocks(re.sub(r'(?m)^//.*\n', '', pointing_txt)):
            expected_meta_keys.add(f'point:{h[0]}')
            m = meta_entries.get(f'point:{h[0]}')
            add('pointing', 1, m['register'] if m else range(0, 5), '1A', ['solo_input', 'nurturer_1phone'], 'dirty_dozen')

    # commands.txt (Phase 1A commands done alone). Lines that start with // say how it is written.
    commands_txt = read_optional('commands.txt', lang)
    if commands_txt:
        commands_txt = ''.join(l for l in commands_txt.splitlines(True) if not l.startswith('//'))
        for h, _ in blocks(commands_txt):
            expected_meta_keys.add(f'do:{h[0]}')
            m = meta_entries.get(f'do:{h[0]}')
            add('commands', 1, m['register'] if m else range(0, 5), '1A', ['solo_input'], 'tpr_listen_do')

    # places.txt (Phase 1A boards to put things on, alone or with a helper)
    places_txt = read_optional('places.txt', lang)
    if places_txt:
        places_txt = ''.join(l for l in places_txt.splitlines(True) if not l.startswith('//'))
        for h, _ in blocks(places_txt):
            expected_meta_keys.add(f'put:{h[0]}')
            m = meta_entries.get(f'put:{h[0]}')
            add('places', 1, m['register'] if m else range(0, 5), '1A', ['solo_input', 'nurturer_1phone'], 'dirty_dozen')

    # maps.txt (Phase 1B maps to find the way on, alone or with a guide)
    maps_txt = read_optional('maps.txt', lang)
    if maps_txt:
        # The lines above the first map are what is said on every map.
        maps_txt = ''.join(l for l in maps_txt.splitlines(True) if not l.startswith('//'))
        for h, _ in blocks(maps_txt[maps_txt.index('# '):]):
            expected_meta_keys.add(f'way:{h[0]}')
            m = meta_entries.get(f'way:{h[0]}')
            add('maps', 1, m['register'] if m else range(0, 5), '1B', ['solo_input', 'nurturer_1phone'], 'dirty_dozen')

    # structured_input.txt (Phase 1B-2A Listen and point sets)
    si_txt = read_optional('structured_input.txt', lang)
    if si_txt:
        for h, _ in blocks(si_txt):
            sid = h[0]
            expected_meta_keys.add(f'si:{sid}')
            m = meta_entries.get(f'si:{sid}')
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else (int(h[5]) if len(h) > 5 and h[5].isdigit() else 1)
            reg_range = m['register'] if m else (_parse_meta_register(h[4]) if len(h) > 4 else range(0, 5))
            sp = (m['subphase'] or ('1B' if ph == 1 else '2A')) if m else ('1B' if ph == 1 else '2A')
            modes = (m['modes'] or ['solo_input', 'nurturer_1phone']) if m else ['solo_input', 'nurturer_1phone']
            arch = (m['archetype'] or 'photos_pronouns_si') if m else 'photos_pronouns_si'
            add('structured_input', ph, reg_range, sp, modes, arch)

    # stories.txt
    stories_txt = read_optional('stories.txt', lang)
    if stories_txt:
        for h, body in blocks(stories_txt):
            sid = h[0]
            expected_meta_keys.add(f'story:{sid}')
            m = meta_entries.get(f'story:{sid}')
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else 3
            reg_range = m['register'] if m else story_register(sid)
            sp = (m['subphase'] or phase_to_subphase('story', ph)) if m else phase_to_subphase('story', ph)
            modes = (m['modes'] or ['solo_input']) if m else ['solo_input']
            arch = (m['archetype'] or 'host_stories_3b') if m else 'host_stories_3b'
            stories_total += 1
            if m and m['preview']:
                stories_with_preview += 1
            elif sp == '3B':
                p3b_missing_preview += 1
            lines_ur = [cells(l[1:])[0] for l in body if l.startswith('=')]
            toks = [w for line in lines_ur for w in words_ur(line)]
            spoken_p90.append({'kind': 'story', 'id': sid, 'phase': ph, 'p90': p90_rank(toks, common)})
            add('stories', ph, reg_range, sp, modes, arch)

    # bridge.txt (Phase 3A universally known bridge stories)
    bridge_txt = read_optional('bridge.txt', lang)
    if bridge_txt:
        for h, body in blocks(bridge_txt):
            sid = h[0]
            expected_meta_keys.add(f'story:{sid}')
            m = meta_entries.get(f'story:{sid}')
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else 3
            reg_range = m['register'] if m else range(0, 5)
            sp = (m['subphase'] or '3A') if m else '3A'
            modes = (m['modes'] or ['solo_input', 'nurturer_1phone']) if m else ['solo_input', 'nurturer_1phone']
            arch = (m['archetype'] or 'bridge_stories_3a') if m else 'bridge_stories_3a'
            stories_total += 1
            if m and m['preview']:
                stories_with_preview += 1
            lines_ur = [cells(l[1:])[0] for l in body if l.startswith('=')]
            toks = [w for line in lines_ur for w in words_ur(line)]
            spoken_p90.append({'kind': 'story', 'id': sid, 'phase': ph, 'p90': p90_rank(toks, common)})
            add('stories', ph, reg_range, sp, modes, arch)

    # silent_videos.txt (Phase 3A CC-BY wordless animated shorts)
    silent_txt = read_optional('silent_videos.txt', lang)
    if silent_txt:
        for h, _body in blocks(silent_txt):
            vid = h[0]
            expected_meta_keys.add(f'silent:{vid}')
            m = meta_entries.get(f'silent:{vid}')
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else 3
            reg_range = m['register'] if m else range(0, 5)
            sp = (m['subphase'] or '3A') if m else '3A'
            modes = (m['modes'] or ['solo_input', 'nurturer_1phone', 'nurturer_2phone']) if m else ['solo_input', 'nurturer_1phone', 'nurturer_2phone']
            arch = (m['archetype'] or 'silent_cartoon_3a') if m else 'silent_cartoon_3a'
            add('silent_videos', ph, reg_range, sp, modes, arch)

    # life_prompts.txt (Phase 2C sketch-anchored personal life stories)
    prompts_txt = read_optional('life_prompts.txt', lang)
    if prompts_txt:
        for h, _body in blocks(prompts_txt):
            pid = h[0]
            expected_meta_keys.add(f'prompt:{pid}')
            m = meta_entries.get(f'prompt:{pid}')
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else 2
            reg_range = m['register'] if m else range(0, 5)
            sp = (m['subphase'] or '2C') if m else '2C'
            modes = (m['modes'] or ['solo_input', 'nurturer_1phone', 'nurturer_2phone']) if m else ['solo_input', 'nurturer_1phone', 'nurturer_2phone']
            arch = (m['archetype'] or 'personal_sketches_2c') if m else 'personal_sketches_2c'
            add('life_prompts', ph, reg_range, sp, modes, arch)

    # interviews.txt (Phase 3A-4 routines, reminiscing, tours, lists, observation guides)
    interviews_txt = read_optional('interviews.txt', lang)
    if interviews_txt:
        for h, _body in blocks(interviews_txt):
            iid = h[0]
            expected_meta_keys.add(f'interview:{iid}')
            m = meta_entries.get(f'interview:{iid}')
            default_ph = int(h[2]) if len(h) > 2 and h[2].isdigit() else 4
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else default_ph
            reg_range = m['register'] if m else range(0, 5)
            sp = (m['subphase'] or ('3A' if ph == 3 else '4')) if m else ('3A' if ph == 3 else '4')
            modes = (m['modes'] or ['nurturer_1phone', 'world_bridge']) if m else ['nurturer_1phone', 'world_bridge']
            default_arch = 'scripts_and_reminiscing_3a' if ph == 3 else (
                'observation_and_holes_4' if len(h) > 1 and h[1] == 'observe' else 'walk_of_life_tours_4'
            )
            arch = (m['archetype'] or default_arch) if m else default_arch
            add('interviews', ph, reg_range, sp, modes, arch)

    # role_plays.txt (situations for two people, each card saying what one of them wants)
    roles_txt = read_optional('role_plays.txt', lang)
    if roles_txt:
        for h, _body in blocks(re.sub(r'(?m)^//.*\n', '', roles_txt)):
            expected_meta_keys.add(f'role:{h[0]}')
            m = meta_entries.get(f'role:{h[0]}')
            add('role_plays', m['phase'] if m else int(h[1]), m['register'] if m else range(0, 5), (m and m['subphase']) or '2C', (m and m['modes']) or ['nurturer_1phone'], 'role_plays_3a')

    # tales.txt
    tales_txt = read_optional('tales.txt', lang)
    if tales_txt:
        for h, body in blocks(tales_txt):
            tid = h[0]
            expected_meta_keys.add(f'tale:{tid}')
            m = meta_entries.get(f'tale:{tid}')
            credit = next((cells(l[1:]) for l in body if l.startswith('@')), None)
            old = credit is not None and credit[0] == ''
            lines_ur = [cells(l[1:])[0] for l in body if l.startswith('=')]
            dyn_ph = 2 if old else (3 if story_load(lines_ur, common) <= 650 else 4)
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else dyn_ph
            reg_range = m['register'] if m else range(0, 5)
            sp = (m['subphase'] or phase_to_subphase('tale', ph)) if m else phase_to_subphase('tale', ph)
            modes = (m['modes'] or ['solo_input']) if m else ['solo_input']
            default_arch = 'graded_bridge_stories' if ph == 2 else 'host_stories_3b'
            arch = (m['archetype'] or default_arch) if m else default_arch
            stories_total += 1
            if m and m['preview']:
                stories_with_preview += 1
            elif sp == '3B':
                p3b_missing_preview += 1
            toks = [w for line in lines_ur for w in words_ur(line)]
            spoken_p90.append({'kind': 'tale', 'id': tid, 'phase': ph, 'p90': p90_rank(toks, common)})
            add('tales', ph, reg_range, sp, modes, arch)

    # dialogues.txt
    dialogues_txt = read_optional('dialogues.txt', lang)
    if dialogues_txt:
        for h, body in blocks(dialogues_txt):
            did = h[0]
            expected_meta_keys.add(f'talk:{did}')
            m = meta_entries.get(f'talk:{did}')
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else dialogue_phase(did)
            reg_range = m['register'] if m else dialogue_register(did)
            sp = (m['subphase'] or phase_to_subphase('dialogue', ph)) if m else phase_to_subphase('dialogue', ph)
            modes = (m['modes'] or ['solo_active']) if m else ['solo_active']
            arch = (m['archetype'] or 'role_plays_3a') if m else 'role_plays_3a'
            if ph == 2:
                p2_dialogues += 1
            toks = []
            for l in body:
                if l[0] in ('=', '>', '?'):
                    p = cells(l[1:])
                    for seg in p:
                        toks.extend(words_ur(unmark_masc(seg)))
            if toks:
                spoken_p90.append({'kind': 'dialogue', 'id': did, 'phase': ph, 'p90': p90_rank(toks, common)})
            add('dialogues', ph, reg_range, sp, modes, arch)

    # phrases.txt
    phrases_txt = read_optional('phrases.txt', lang)
    if phrases_txt:
        for h, body in blocks(phrases_txt):
            deck = h[0]
            expected_meta_keys.add(f'deck:{deck}')
            m = meta_entries.get(f'deck:{deck}')
            reg_range = m['register'] if m else phrase_register(deck)
            modes = (m['modes'] or ['solo_active']) if m else ['solo_active']
            for l in body:
                p = cells(l)
                if len(p) < 2:
                    continue
                ph = m['phase'] if (m and m['phase'] in range(1, 7)) else phrase_phase(deck, p[1], common)
                sp = (m['subphase'] or phase_to_subphase('phrase', ph)) if m else phase_to_subphase('phrase', ph)
                if deck == 'survival':
                    toks = words_ur(unmark_masc(p[1]))
                    mr = max((common.get(t, len(common)) for t in toks), default=0)
                    if mr >= 3000:
                        survival_spikes.append({'id': p[0], 'max_rank': mr})
                default_arch = 'graded_bridge_stories' if ph == 2 else (
                    'cultural_talk_and_reading_5' if ph == 5 else 'native_massaging_and_words_5'
                )
                arch = (m['archetype'] or default_arch) if m else default_arch
                add('phrases', ph, reg_range, sp, modes, arch)

    # topics.txt
    topics_raw = read_optional('topics.txt', lang)
    if topics_raw is not None:
        topic_lines = [l for l in topics_raw.splitlines() if l.strip()]
        for i, _ in enumerate(topic_lines):
            expected_meta_keys.add(f'topic:{i}')
            m = meta_entries.get(f'topic:{i}')
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else topic_phase(i)
            reg_range = m['register'] if m else range(0, 5)
            sp = (m['subphase'] or phase_to_subphase('topic', ph)) if m else phase_to_subphase('topic', ph)
            modes = (m['modes'] or ['solo_active']) if m else ['solo_active']
            default_arch = 'expository_and_speed_3c' if ph == 3 else 'observation_and_holes_4'
            arch = (m['archetype'] or default_arch) if m else default_arch
            add('topics', ph, reg_range, sp, modes, arch)

    # real.txt
    real_txt = read_optional('real.txt', lang)
    if real_txt:
        for h, _ in blocks(real_txt):
            kind_r = h[0]
            rid = h[1] if len(h) > 1 else ''
            expected_meta_keys.add(f'real:{kind_r}:{rid}')
            m = meta_entries.get(f'real:{kind_r}:{rid}')
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else real_phase(kind_r, rid)
            reg_range = m['register'] if m else real_register(kind_r)
            sp = (m['subphase'] or phase_to_subphase('real', ph, kind_r)) if m else phase_to_subphase('real', ph, kind_r)
            default_arch = 'cultural_talk_and_reading_5' if kind_r == 'say' else 'input_output_flooding_3a'
            arch = (m['archetype'] or default_arch) if m else default_arch
            default_modes = ['solo_input', 'solo_active'] if kind_r == 'form' else ['solo_input']
            modes_r = (m['modes'] or default_modes) if m else default_modes
            add('real', ph, reg_range, sp, modes_r, arch)

    # shows.txt
    shows_txt = read_optional('shows.txt', lang)
    if shows_txt:
        for l in shows_txt.splitlines():
            if l.startswith('#'):
                sid = cells(l[1:])[0]
                expected_meta_keys.add(f'show:{sid}')
                m = meta_entries.get(f'show:{sid}')
                ph = m['phase'] if (m and m['phase'] in range(1, 7)) else show_phase(sid)
                reg_range = m['register'] if m else show_register(sid)
                sp = (m['subphase'] or phase_to_subphase('show', ph)) if m else phase_to_subphase('show', ph)
                modes = (m['modes'] or ['solo_input', 'world_bridge']) if m else ['solo_input', 'world_bridge']
                default_arch = {
                    3: 'walk_of_life_tours_4',
                    4: 'walk_of_life_tours_4',
                    5: 'cultural_talk_and_reading_5',
                    6: 'phase6_sprints_media_lifestyle',
                }.get(ph, 'native_massaging_and_words_5')
                arch = (m['archetype'] or default_arch) if m else default_arch
                add('shows', ph, reg_range, sp, modes, arch)

    # rounds.txt (counted in subphase/mode/archetype matrices; kept separate from legacy by_phase keys)
    rounds_txt = read_optional('rounds.txt', lang)
    rounds_count = 0
    if rounds_txt:
        for h, _ in blocks(rounds_txt):
            rounds_count += 1
            by_subphase['3C']['rounds'] += 1
            for m in ('solo_input', 'solo_active'):
                by_mode[m]['rounds'] += 1
                by_subphase_mode['3C'][m] += 1
            arch_counts['expository_and_speed_3c'] += 1

    # voices.txt
    voices_txt = read_optional('voices.txt', lang)
    if voices_txt:
        for h, body in blocks(voices_txt):
            cid = h[0]
            expected_meta_keys.add(f'voice:{cid}')
            m = meta_entries.get(f'voice:{cid}')
            sec = float(h[5])
            roles = h[6:]
            toks = []
            for l in body:
                if l.startswith('='):
                    ur = cells(l[1:])[2]
                    if roles:
                        ur = ur[3:]
                    toks.extend(words_ur(ur))
            pe = pace.get(cid)
            ld = smoothed_load(toks, common, pe, len(roles))
            dyn_ph = clip_phase(sec, ld, len(roles), pe, '')
            ph = m['phase'] if (m and m['phase'] in range(1, 7)) else dyn_ph
            reg = m['register'].start if m else clip_register(cid, '')
            sp = (m['subphase'] or phase_to_subphase('clip', ph)) if m else phase_to_subphase('clip', ph)
            modes = (m['modes'] or ['solo_input']) if m else ['solo_input']
            default_arch = {
                2: 'graded_bridge_stories',
                3: 'expository_and_speed_3c',
                4: 'walk_of_life_tours_4',
                5: 'native_massaging_and_words_5',
            }.get(ph, 'native_massaging_and_words_5')
            arch = (m['archetype'] or default_arch) if m else default_arch
            add('voices', ph, [reg], sp, modes, arch)
            clips.append({
                'id': cid,
                'seconds': sec,
                'tokens': len(toks),
                'roles': len(roles),
                'load': ld,
                'phase': ph,
                'subphase': sp,
                'register': reg,
            })

    # Together.kt (only for the primary Hindi-Urdu track where Together.kt applies)
    has_together = (lang == 'ur')
    together = parse_together(lang) if has_together else {
        'things': [], 'commands': [], 'scenes': [], 'hellos': [], 'rescue_count': 0,
        'strips': [], 'tales_books': [], 'tales_covers': [], 'tales_own': [],
        'missing_strip_files': [], 'zero_strip_files': [], 'orphan_strip_files': [],
    }
    if has_together:
        for _ in together['things']:
            by_subphase['1A']['together_things'] += 1
            by_mode['nurturer_1phone']['together_things'] += 1
            by_subphase_mode['1A']['nurturer_1phone'] += 1
            arch_counts['dirty_dozen'] += 1
        for _ in together['commands']:
            by_subphase['1A']['together_commands'] += 1
            by_mode['nurturer_1phone']['together_commands'] += 1
            by_subphase_mode['1A']['nurturer_1phone'] += 1
            arch_counts['tpr_listen_do'] += 1
        for _ in range(len(together['hellos']) + together['rescue_count']):
            by_subphase['1B']['together_rescue'] += 1
            by_mode['nurturer_1phone']['together_rescue'] += 1
            by_subphase_mode['1B']['nurturer_1phone'] += 1
            arch_counts['power_tools_rescue'] += 1
        for _ in together['scenes']:
            by_subphase['1B']['together_scenes'] += 1
            by_mode['nurturer_1phone']['together_scenes'] += 1
            by_subphase_mode['1B']['nurturer_1phone'] += 1
            arch_counts['constrained_talk_scenes'] += 1
        for _ in together['strips']:
            by_subphase['2A']['strips'] += 1
            by_mode['nurturer_1phone']['strips'] += 1
            by_subphase_mode['2A']['nurturer_1phone'] += 1
            arch_counts['pragmatic_strips'] += 1
        for _ in together['tales_own'] + together['tales_books'] + together['tales_covers']:
            by_subphase['2A']['together_tales'] += 1
            by_mode['nurturer_1phone']['together_tales'] += 1
            by_subphase_mode['2A']['nurturer_1phone'] += 1
            arch_counts['wordless_story_2a'] += 1

    # agent/activities.json
    agent = parse_agent_activities() if lang == 'ur' else []
    for a in agent:
        canon = AGENT_CANONICAL_PHASE.get(a['name'])
        sp = canon[0] if canon else str(a['phase'] or 4)
        arch = canon[1] if canon else 'life_story_conversations_4'
        if sp in by_subphase_mode:
            by_subphase[sp]['agent'] += 1
            by_subphase_mode[sp]['ai_rehearsal'] += 1
        by_mode['ai_rehearsal']['agent'] += 1
        arch_counts[arch] += 1

    # course.txt
    course_txt = read_optional('course.txt', lang) or ''
    units = parse_course(course_txt, meta_entries) if course_txt else []
    for u in units:
        expected_meta_keys.add(f"unit:{u['id']}")

    # catalog.json summary
    cat_path = os.path.join(ROOT, 'library/catalog.json')
    catalog = {'packs': 0, 'clips': 0, 'hindi_clips': 0, 'urdu_clips': 0}
    if os.path.exists(cat_path) and lang == 'ur':
        data = json.load(open(cat_path, encoding='utf8'))
        packs = data.get('packs', [])
        catalog['packs'] = len(packs)
        for p in packs:
            n = p.get('clips', 0)
            catalog['clips'] += n
            if 'hindi' in p.get('id', '').lower():
                catalog['hindi_clips'] += n
            else:
                catalog['urdu_clips'] += n

    # Archetype scorecard
    archetypes = []
    for a in ARCHETYPES:
        entry = dict(a)
        entry['item_count'] = arch_counts.get(a['id'], 0)
        archetypes.append(entry)

    # P1 concrete domain coverage
    present_together_ids = (
        {x['id'] for x in together['things']}
        | {x['id'] for x in together['commands']}
        | set(together['hellos'])
    )
    domains = {
        dom: {
            'present': sorted(ids & present_together_ids),
            'count': len(ids & present_together_ids),
        }
        for dom, ids in P1_CONCRETE_DOMAINS.items()
    }

    # Teacher & hindi.txt integrity checks
    teacher_sets = {}
    p1_scan_files = {}
    for fn in ('teacher.txt', 'teacher_both.txt', 'teacher_hi.txt'):
        txt = read_optional(fn, lang)
        if txt is not None:
            teacher_sets[fn] = parse_teacher_sections(txt)
            p1_scan_files[fn] = txt
    hindi_txt = read_optional('hindi.txt', lang)
    hindi_arabic_lines = []
    if hindi_txt is not None:
        p1_scan_files['hindi.txt'] = hindi_txt
        for idx, line in enumerate(hindi_txt.splitlines(), 1):
            if line.strip() and not line.lstrip().startswith('#'):
                if any('\u0600' <= c <= '\u06FF' for c in line):
                    hindi_arabic_lines.append(idx)

    metadata_raw = read_optional('metadata.txt', lang)
    if metadata_raw is not None:
        p1_scan_files['metadata.txt'] = metadata_raw
    if phonemes_txt is not None:
        p1_scan_files['phonemes.txt'] = phonemes_txt
    if si_txt is not None:
        p1_scan_files['structured_input.txt'] = si_txt
    if pointing_txt is not None:
        p1_scan_files['pointing.txt'] = pointing_txt
    if roles_txt is not None:
        p1_scan_files['role_plays.txt'] = roles_txt
    if commands_txt:
        p1_scan_files['commands.txt'] = commands_txt
    if places_txt:
        p1_scan_files['places.txt'] = places_txt
    if maps_txt:
        p1_scan_files['maps.txt'] = maps_txt
    if interviews_txt is not None:
        p1_scan_files['interviews.txt'] = interviews_txt

    by_reg_dict = {str(k): dict(by_reg[k]) for k in range(0, 5)}
    lint_ctx = {
        'lang': lang,
        'common': common,
        'pace': pace,
        'voices': clips,
        'by_register': by_reg_dict,
        'together': together,
        'has_together': has_together,
        'survival_spikes': survival_spikes,
        'has_books': bool(books_txt),
        'book_ids': book_ids,
        'book_times': parse_timing_headers(read_optional('book-times.txt', lang)),
        'has_voices': bool(voices_txt),
        'voice_times': parse_timing_headers(read_optional('times.txt', lang)),
        'spoken_p90': spoken_p90,
        'arch_counts': arch_counts,
        'p3b_missing_preview': p3b_missing_preview,
        'units': units,
        'agent': agent,
        'has_topics': topics_raw is not None,
        'topic_lines': topic_lines,
        'teacher_sets': teacher_sets,
        'hindi_arabic_lines': hindi_arabic_lines,
        'has_make': make_txt is not None,
        'make_count': make_count,
        'has_dialogues': dialogues_txt is not None,
        'p2_dialogues': p2_dialogues,
        'books_audio_minutes': books_audio_minutes,
        'p1_scan_files': p1_scan_files,
        'has_metadata': has_metadata,
        'meta_entries': meta_entries,
        'meta_errors': meta_errors,
        'expected_meta_keys': expected_meta_keys,
    }
    lints = run_lints(lint_ctx)

    meta_by_status = collections.Counter(m['status'] for m in meta_entries.values())
    meta_by_variety = collections.Counter(v for m in meta_entries.values() for v in m['varieties'])
    metadata_summary = {
        'entries': len(meta_entries),
        'by_status': dict(meta_by_status),
        'by_variety': dict(meta_by_variety),
        'stories_with_preview': stories_with_preview,
        'stories_total': stories_total,
    }

    status_counts = collections.Counter(a['status'] for a in archetypes)
    lint_counts = collections.Counter(l['severity'] for l in lints)
    vq_txt = read_optional('video-questions.txt', lang) or ''
    video_guides_count = sum(1 for l in vq_txt.splitlines() if l.startswith('#'))
    summary = {
        'archetypes_total': len(archetypes),
        'archetypes_by_status': dict(status_counts),
        'rounds_count': rounds_count,
        'strips_count': len(together['strips']),
        'video_guides_count': video_guides_count,
        'lints_by_severity': dict(lint_counts),
        'books_audio_minutes': books_audio_minutes,
    }

    return {
        'lang': lang,
        'by_phase': {str(k): dict(by_phase[k]) for k in range(1, 7)},
        'by_register': by_reg_dict,
        'voices': clips,
        'units': units,
        'catalog': catalog,
        'subphases': list(SUBPHASES),
        'modes': list(MODES),
        'by_subphase': {sp: dict(by_subphase[sp]) for sp in SUBPHASES},
        'by_mode': {m: dict(by_mode[m]) for m in MODES},
        'by_subphase_mode': by_subphase_mode,
        'archetypes': archetypes,
        'domains': domains,
        'lints': lints,
        'summary': summary,
        'metadata': metadata_summary,
        'together': together,
        'agent': agent,
        'books_audio_minutes': books_audio_minutes,
    }


def _parse_register_arg(reg_str, kind, deck):
    if reg_str:
        s = reg_str.strip()
        if '..' in s:
            a, b = s.split('..', 1)
            return f'{int(a)}..{int(b)}'
        if '-' in s:
            a, b = s.split('-', 1)
            return f'{int(a)}..{int(b)}'
        val = int(s)
        return f'{val}..{val}'
    if kind == 'watch':
        return '0..2'
    if kind == 'phrase':
        rr = phrase_register(deck)
        return f'{rr.start}..{rr.stop - 1}'
    if kind == 'real':
        rr = real_register(deck if deck in ('form', 'talk', 'act', 'say') else 'form')
        return f'{rr.start}..{rr.stop - 1}'
    return '0..4'


def fit_candidate(
    kind,
    text='',
    title='',
    seconds=None,
    roles=0,
    rate=None,
    clear=None,
    visual=False,
    shared_plot=False,
    register=None,
    deck='survival',
    lang='ur',
):
    """Deterministically place a candidate content item into the GPA × ALG framework."""
    common_txt = read_optional('common.txt', lang) or ''
    common = {}
    for i, w in enumerate([l.strip() for l in common_txt.splitlines() if l.strip()]):
        if w not in common:
            common[w] = i

    ur_toks = words_ur(unmark_masc(text or ''))
    deva_toks = words_deva(text or '') if not ur_toks else []
    tokens = ur_toks
    note = None
    if not ur_toks and deva_toks:
        note = (
            'Input appears Devanagari-only; common.txt lexical rank scoring currently indexes Urdu script only. '
            'Structural placement applied; supply Urdu script for exact word-rank & unknown-word scoring.'
        )

    unique_tokens = len(set(tokens))
    ranks = [common.get(t, len(common)) for t in tokens]
    max_r = (max(ranks) + 1) if ranks else 0
    p90_r = p90_rank(tokens, common) if tokens else 0
    unknown = []
    seen_unk = set()
    for t in tokens:
        if t not in common and t not in seen_unk:
            seen_unk.add(t)
            unknown.append(t)
    unknown_ratio = round((sum(1 for t in tokens if t not in common) / len(tokens)), 3) if tokens else 0.0

    sec = float(seconds) if seconds is not None else 0.0
    pe = (float(rate), int(clear)) if (rate is not None and clear is not None) else None
    warnings = []
    load_val = None
    modes = ['solo_input']
    listen_only = 'full'
    archetype = 'visual_ci_input'

    if kind == 'watch':
        if (sec == 0 or sec <= 420) and max_r <= 1200:
            phase, subphase, archetype = 1, '1A', 'visual_ci_input'
        elif sec <= 600 and max_r <= 2500:
            phase, subphase, archetype = 2, '2B', 'visual_ci_input'
        else:
            phase, subphase, archetype = 3, '3B', 'host_stories_3b'
        modes = ['solo_input']
        listen_only = 'full'
    elif kind == 'book':
        if visual and (len(tokens) <= 100 or not tokens):
            phase, subphase = 1, '1A'
        else:
            phase, subphase = 2, '2A'
        archetype = 'visual_ci_input'
        modes = ['solo_input', 'solo_active']
        listen_only = 'full'
    elif kind == 'strip':
        phase, subphase = 2, '2A'
        archetype = 'pragmatic_strips'
        modes = ['solo_input', 'solo_active', 'nurturer_1phone', 'nurturer_2phone']
        listen_only = 'adapted'
    elif kind == 'make':
        phase, subphase = 2, '2C'
        archetype = 'procedural_routines'
        modes = ['solo_active', 'nurturer_1phone']
        listen_only = 'adapted'
    elif kind == 'clip':
        load_val = smoothed_load(tokens, common, pe, int(roles))
        phase = clip_phase(sec or 15.0, load_val, int(roles), pe, '')
        subphase = phase_to_subphase('clip', phase)
        archetype = {
            2: 'graded_bridge_stories',
            3: 'expository_and_speed_3c',
            4: 'walk_of_life_tours_4',
            5: 'native_massaging_and_words_5',
        }.get(phase, 'native_massaging_and_words_5')
        modes = ['solo_input']
        listen_only = 'full'
        if visual:
            warnings.append('Real clips do not enter Phase 1 even with visuals; Phase 1 holds visual-carried scripted CI only.')
        if tokens and unknown_ratio > 0.15:
            warnings.append(
                f'High unknown-word ratio ({unknown_ratio:.0%}); likely above the GPA ~5-10 new words/min comfort zone.'
            )
    elif kind in ('story', 'tale'):
        lines = [l for l in (text or '').splitlines() if l.strip()] or ([text] if text else [])
        load_val = story_load(lines, common)
        if shared_plot and len(tokens) <= 260 and load_val <= 380:
            phase, subphase, archetype = 2, '2C', 'graded_bridge_stories'
        elif shared_plot and load_val <= 650:
            phase, subphase, archetype = 3, '3A', 'bridge_stories_3a'
        elif load_val <= 650:
            phase, subphase, archetype = 3, '3B', 'host_stories_3b'
        else:
            phase, subphase, archetype = 4, '4', 'host_stories_3b'
        modes = ['solo_input']
        listen_only = 'full'
        if phase == 3 and not shared_plot:
            warnings.append('Add a short pre-listening English gist/plot preview so unfamiliar local details act as a Shared Story.')
        if phase in (2, 3) and p90_r > 4000:
            warnings.append(f'Diglossia/register alert: p90 rank is {p90_r} (>4000) for a Phase {phase} story.')
    elif kind == 'phrase':
        phase = phrase_phase(deck, text or '', common)
        subphase = phase_to_subphase('phrase', phase)
        archetype = 'graded_bridge_stories' if phase == 2 else (
            'cultural_talk_and_reading_5' if phase == 5 else 'native_massaging_and_words_5'
        )
        modes = ['solo_active']
        listen_only = 'adapted'
        if phase == 2 and max_r >= 3000:
            warnings.append(f'Lexical spike: Phase 2 phrase has max_rank={max_r} (>=3000).')
    elif kind == 'dialogue':
        if p90_r and p90_r <= 1500 and len(tokens) <= 80:
            phase, subphase = 2, '2C'
        elif p90_r <= 4200:
            phase, subphase = 3, '3A'
        else:
            phase, subphase = 4, '4'
        archetype = 'role_plays_3a'
        modes = ['solo_active', 'nurturer_1phone']
        listen_only = 'output_only'
        if phase in (2, 3) and p90_r > 4000:
            warnings.append(f'Diglossia/register alert: p90 rank is {p90_r} (>4000) for a Phase {phase} dialogue.')
    elif kind == 'real':
        rk = deck if deck in ('form', 'talk', 'act', 'say') else 'form'
        phase = real_phase(rk, '')
        subphase = phase_to_subphase('real', phase, rk)
        archetype = 'cultural_talk_and_reading_5' if rk == 'say' else 'input_output_flooding_3a'
        modes = ['solo_input', 'solo_active'] if rk == 'form' else ['solo_input']
        listen_only = 'adapted' if rk == 'form' else 'full'
    elif kind == 'topic':
        phase = 3 if p90_r <= 2500 else 4
        subphase = '3C' if phase == 3 else '4'
        archetype = 'expository_and_speed_3c' if phase == 3 else 'observation_and_holes_4'
        modes = ['solo_active']
        listen_only = 'output_only'
    elif kind == 'show':
        if sec and sec <= 600:
            phase, subphase, archetype = 4, '4', 'walk_of_life_tours_4'
        elif sec and sec <= 2400:
            phase, subphase, archetype = 5, '5', 'cultural_talk_and_reading_5'
        else:
            phase, subphase, archetype = 6, '6', 'phase6_sprints_media_lifestyle'
        modes = ['solo_input', 'world_bridge']
        listen_only = 'full'
    else:
        phase, subphase = 3, '3A'

    if note:
        warnings.append(note)

    return {
        'kind': kind,
        'title': title,
        'phase': phase,
        'subphase': subphase,
        'modes': modes,
        'archetype': archetype,
        'register_range': _parse_register_arg(register, kind, deck),
        'listen_only': listen_only,
        'metrics': {
            'tokens': len(ur_toks) if ur_toks else len(deva_toks),
            'script': 'ur' if ur_toks else ('deva' if deva_toks else 'none'),
            'unique_tokens': unique_tokens,
            'p90_rank': p90_r,
            'max_rank': max_r,
            'load': load_val,
            'unknown_words': unknown[:15],
            'unknown_ratio': unknown_ratio,
        },
        'warnings': warnings,
    }


def _fmt_subphase_mode(data):
    lines = ['Sub-Phase × Mode Coverage Matrix:']
    hdr = f'{"SubPh":<7}' + ''.join(f'{m[:11]:>12}' for m in data['modes'])
    lines.append(hdr)
    for sp in data['subphases']:
        row = data['by_subphase_mode'][sp]
        lines.append(f'{sp:<7}' + ''.join(f'{row.get(m, 0):>12}' for m in data['modes']))
    return '\n'.join(lines)


def _fmt_archetypes(data, only_gaps=False):
    lines = ['28 Canonical GPA × ALG Activity Archetypes:']
    for a in data['archetypes']:
        if only_gaps and a['status'] == 'built':
            continue
        lines.append(
            f"  [{a['status'].upper():<7}] {a['subphase']:<3} {a['id']:<30} n={a['item_count']:<4} {a['name']}"
        )
        if only_gaps or a['status'] != 'built':
            lines.append(f"           gap: {a['gap_note']}")
    return '\n'.join(lines)


def _fmt_lints(data):
    lints = data['lints']
    counts = data['summary']['lints_by_severity']
    lines = [
        f"Automated Anti-Pattern Lints (error={counts.get('error', 0)}, warn={counts.get('warn', 0)}, info={counts.get('info', 0)}):"
    ]
    for l in lints:
        lines.append(f"  [{l['severity'].upper():<5}] {l['code']:<34} ({l['phase']}) {l['item']}: {l['message']}")
    return '\n'.join(lines)


def _fmt_markdown(data):
    lines = [
        f"# Guftagu Curriculum Audit (`lang={data['lang']}`)",
        '',
        '## Sub-Phase × Mode Coverage Matrix',
        '',
        '| Sub-Phase | ' + ' | '.join(data['modes']) + ' |',
        '| --- | ' + ' | '.join('---:' for _ in data['modes']) + ' |',
    ]
    for sp in data['subphases']:
        row = data['by_subphase_mode'][sp]
        lines.append(f'| **{sp}** | ' + ' | '.join(str(row.get(m, 0)) for m in data['modes']) + ' |')

    lines += [
        '',
        '## 28-Archetype Scorecard',
        '',
        '| Sub-Phase | Archetype ID | Status | Items | Built Today | Top Gap |',
        '| --- | --- | --- | ---: | --- | --- |',
    ]
    for a in data['archetypes']:
        lines.append(
            f"| {a['subphase']} | `{a['id']}` | {a['status']} | {a['item_count']} | {a['built_in']} | {a['gap_note']} |"
        )

    lines += [
        '',
        '## Automated Anti-Pattern Lints',
        '',
        '| Severity | Rule | Phase | Item | Detail |',
        '| --- | --- | --- | --- | --- |',
    ]
    for l in data['lints']:
        lines.append(
            f"| {l['severity']} | `{l['code']}` | {l['phase']} | `{l['item']}` | {l['message']} |"
        )
    return '\n'.join(lines)


def _fmt_fit(res):
    m = res['metrics']
    lines = [
        f"Placement for {res['kind']}" + (f" ({res['title']})" if res['title'] else '') + ':',
        f"  Phase:         P{res['phase']} (sub-phase {res['subphase']})",
        f"  Archetype:     {res['archetype']}",
        f"  Modes:         {', '.join(res['modes'])}",
        f"  Register:      {res['register_range']}",
        f"  Listen-only:   {res['listen_only']}",
        f"  Metrics:       tokens={m['tokens']} ({m['script']}), unique={m['unique_tokens']}, p90_rank={m['p90_rank']}, max_rank={m['max_rank']}, unknown={m['unknown_ratio']:.1%}",
    ]
    if m['load'] is not None:
        lines.append(f"  Load:          {m['load']}")
    if m['unknown_words']:
        lines.append(f"  Unknown words: {', '.join(m['unknown_words'])}")
    if res['warnings']:
        lines.append('  Warnings:')
        for w in res['warnings']:
            lines.append(f'    - {w}')
    return '\n'.join(lines)


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('--lang', default='ur', help='Language directory under assets/languages/ (default: ur)')
    ap.add_argument('--json', action='store_true', help='Print JSON report')
    ap.add_argument('--full', action='store_true', help='Print full 6-dimension audit report')
    ap.add_argument('--gaps', action='store_true', help='Print prioritized archetype gaps & missing domains')
    ap.add_argument('--lint', action='store_true', help='Print automated anti-pattern lints (L01-L13)')
    ap.add_argument('--strict', action='store_true', help='Exit 1 if any error-severity lint fires')
    ap.add_argument('--catalog', action='store_true', help='Print published catalog.json summary')
    ap.add_argument('--markdown', action='store_true', help='Print Markdown tables for docs')

    ap.add_argument('--fit', action='store_true', help='Fit a candidate content item into the framework')
    ap.add_argument(
        '--kind',
        choices=['watch', 'book', 'make', 'clip', 'tale', 'story', 'phrase', 'dialogue', 'real', 'topic', 'show', 'strip'],
        default='story',
        help='Candidate content kind for --fit',
    )
    ap.add_argument('--text', default='', help='Candidate text (Urdu script preferred for rank scoring)')
    ap.add_argument('--file', dest='text_file', default='', help='Read candidate text from file path')
    ap.add_argument('--title', default='', help='Candidate title for --fit')
    ap.add_argument('--seconds', type=float, default=None, help='Audio/video duration in seconds')
    ap.add_argument('--roles', type=int, default=0, help='Speaker role count (2+ triggers call factor)')
    ap.add_argument('--rate', type=float, default=None, help='Speaking rate in words/sec')
    ap.add_argument('--clear', type=int, default=None, help='Audio clarity score (0-100)')
    ap.add_argument('--visual', action='store_true', help='Item carries visual/picture scaffolding')
    ap.add_argument('--shared-plot', action='store_true', help='Learner already knows the plot beforehand')
    ap.add_argument('--register', default=None, help='Explicit register or range, e.g. 0..2 or 3')
    ap.add_argument('--deck', default='survival', help='Deck/subtype for phrase or real candidate')
    args = ap.parse_args()

    if args.fit:
        text = args.text
        if args.text_file:
            with open(args.text_file, encoding='utf8') as f:
                text = f.read()
        res = fit_candidate(
            kind=args.kind,
            text=text,
            title=args.title,
            seconds=args.seconds,
            roles=args.roles,
            rate=args.rate,
            clear=args.clear,
            visual=args.visual,
            shared_plot=args.shared_plot,
            register=args.register,
            deck=args.deck,
            lang=args.lang,
        )
        print(json.dumps(res, indent=2, ensure_ascii=False) if args.json else _fmt_fit(res))
        return

    data = audit(lang=args.lang)
    has_errors = any(l['severity'] == 'error' for l in data['lints'])

    if args.json:
        print(json.dumps(data, indent=2, ensure_ascii=False))
        if args.strict and has_errors:
            sys.exit(1)
        return

    if args.markdown:
        print(_fmt_markdown(data))
        if args.strict and has_errors:
            sys.exit(1)
        return

    if args.gaps:
        print(_fmt_archetypes(data, only_gaps=True))
        print('\nPhase 1 Concrete Domain Coverage:')
        for dom, info in data['domains'].items():
            print(f"  {dom:<24} {info['count']:>2}  {', '.join(info['present'])}")
        print('\n' + _fmt_lints(data))
        if args.strict and has_errors:
            sys.exit(1)
        return

    if args.lint:
        print(_fmt_lints(data))
        if args.strict and has_errors:
            sys.exit(1)
        return

    if args.catalog:
        cat = data['catalog']
        print(f"Catalog: {cat['packs']} packs, {cat['clips']} clips ({cat['hindi_clips']} Hindi-filed, {cat['urdu_clips']} Urdu-filed)")
        print(f"Bundled book audio: P1={data['books_audio_minutes']['p1']:.2f} min, P2={data['books_audio_minutes']['p2']:.2f} min")
        if args.strict and has_errors:
            sys.exit(1)
        return

    kinds = ['watch', 'books', 'make', 'voices', 'tales', 'stories', 'phrases', 'dialogues', 'real', 'topics', 'shows']
    print('Phase × Content Matrix:')
    print(f'{"Phase":<7}' + ''.join(f'{k[:7]:>8}' for k in kinds))
    for p in range(1, 7):
        row = data['by_phase'][str(p)]
        print(f'P{p:<6}' + ''.join(f'{row.get(k, 0):>8}' for k in kinds))

    print('\nChecked Clips (voices.txt):')
    for c in sorted(data['voices'], key=lambda x: (x['phase'], x['load'])):
        print(f"  P{c['phase']}  load={c['load']:>5}  {c['seconds']:>5.1f}s  roles={c['roles']}  reg={c['register']}  {c['id']}")

    print('\nRegister Coverage (0=Pure Hindi .. 4=Pure Urdu):')
    for r in range(0, 5):
        print(f"  R{r}: {sum(data['by_register'][str(r)].values()):>4} items  {data['by_register'][str(r)]}")

    cat = data['catalog']
    print(f"\nCatalog: {cat['packs']} packs, {cat['clips']} clips ({cat['hindi_clips']} Hindi-filed, {cat['urdu_clips']} Urdu-filed)")

    if args.full:
        print('\n' + _fmt_subphase_mode(data))
        sc = data['summary']['archetypes_by_status']
        print(
            f"\nArchetype Summary ({data['summary']['archetypes_total']} total): "
            f"built={sc.get('built', 0)}, partial={sc.get('partial', 0)}, "
            f"spec={sc.get('spec', 0)}, missing={sc.get('missing', 0)}"
        )
        print(_fmt_archetypes(data))
        print('\nPhase 1 Concrete Domain Coverage:')
        for dom, info in data['domains'].items():
            print(f"  {dom:<24} {info['count']:>2}  {', '.join(info['present'])}")
        print(f"\nBundled Book Audio: P1={data['books_audio_minutes']['p1']:.2f} min, P2={data['books_audio_minutes']['p2']:.2f} min")
        print(f"Rounds prompts: {data['summary']['rounds_count']} | Everyday strips: {data['summary']['strips_count']} | Agent activities: {len(data['agent'])}")
        md = data['metadata']
        print(f"Metadata entries: {md['entries']} | Story/tale previews: {md['stories_with_preview']}/{md['stories_total']} | Status: {md['by_status']}")
        print('\n' + _fmt_lints(data))

    if args.strict and has_errors:
        sys.exit(1)


if __name__ == '__main__':
    main()
