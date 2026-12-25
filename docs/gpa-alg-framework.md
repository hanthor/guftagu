# GPA × ALG curriculum framework and content audit system

**Status:** Active framework specification backed by the runnable audit and content-fitting CLI in [`tools/library/ramp_audit.py`](../tools/library/ramp_audit.py).

Related docs: [Research & product rules](approaches.md) · [Phases, placement and the learning ramp](curriculum-ramp.md) · [Phase 1 & 2 content spec](phase1-phase2-content.md) · [Practise with someone](practise-with-someone.md) · [Nurturer pairing & private life stories](nurturer-pairing.md) · [Visual Lexicon spec](visual-lexicon-spec.md) · [Multi-language expansion](multi-language.md).

> **Sources & Rule P1 note:** Every principle, sub-phase, and activity description here is written in our own words as a synthesis of public Growing Participator Approach (GPA) concepts and Automatic Language Growth (ALG) / mainstream SLA mechanisms (linked in [approaches.md](approaches.md)). No copyrighted guide text or drawings belong in this repository. All hour blocks and vocabulary bands below are **internal curriculum-authoring and audit benchmarks only** — under Rule P1, learner-facing UI never displays hour countdowns or promises fluency.

---

## 1. The 10-stage sub-phase spine (`1A`–`6` and `un-6`)

Guftagu shows learners **six plain-language phases** ([curriculum-ramp.md](curriculum-ramp.md)). Internally, our framework and audit tool split Phases 1–3 into sub-phases and distinguish ongoing **Phase 6** from stalled **Phase un-6**, so content is placed precisely by comprehension anchor rather than coarse vocabulary guesses.

| UI Phase | Sub-phase | Comprehension anchor | Internal guide *(authors only)* | Productive shift | Helper / mode shift | Literacy & diglossia rule | Qualitative readiness signal to move on |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **1 — Here and now** | **1A** | Visible objects, physical actions, illustrated scenes | Silent comprehension start (~300+ concrete words) | Silent period / pointing & doing; zero forced output | Trained nurturer (1-phone) or solo visual CI | Pure ear-before-eye; `noReading` default when `listenOnly = true`; zero unscripted native clips | Follows basic object/action commands cleanly across varied orders without peeking |
| **1 — Here and now** | **1B** | Shared pictures, personal photos, barrier grids, structured input | Expanding concrete base (~800–1,000+ words) | Constrained two-way talking, rescue phrases, Ladder of Success (≤3 tries) | Nurturer (1-phone & 2-phone barrier games) + daily 10-min phonemic acuity | Sound contrasts before spelling; ear-to-script dictation only after ear discrimination | Handles simple info-gap tasks, repairs breakdowns in-language, hears key sound contrasts |
| **2 — Building stories** | **2A** | Sequential wordless picture books & 4-panel everyday strips | Simple narrative (~+400–600 words) | Learner describes pages in present tense; nurturer records past-tense story (Step 6) | 1-phone / 2-phone story building + Listening Library seeding | Keep book text covered; sequential Talking Picture Dictionary numbering continues from Phase 1 | Follows simple past-tense retelling of a just-built picture story by ear |
| **2 — Building stories** | **2B** | Nurturer-led picture descriptions & whole short stories first | Richer narration + contextual clips | Listening & negotiating meaning while clarifying recordings | Nurturer leads; **Clarifying the Recording** + Word→Sentence→Word clips | Optional visual-learner transcript strictly *after* listening (never synchronous crutch) | Clarifies short unknown stretches using target-language steering; follows everyday routines |
| **2 — Building stories** | **2C** | Sketch-anchored personal life stories, routines, fables, ultra-short clips | ~1,800–2,000 total understood words | Simple personal recounts & procedural routines; observing native pairs | Nurturer life sketches + solo fables / `make.txt` / ≤20 s `-easy-4` clips | Oral spoken register only; flag literary fables (`p90 > 4000`) for spoken retellings | Follows short connected stories and routines without continuous pointing cues |
| **3 — Shared stories & everyday talk** | **3A** | Shared plot/routine schemas: known world tales, observed routines, outings | Early shared-schema narratives | Reverse-then-normal role-plays; grammar input/output flooding on real struggles | Trained nurturer + solo `dialogues.txt` & `real.txt` (`# form`, `# talk`) | Never do Scripts of Life for unobserved routines; keep transcripts hidden on first listen | Clarifies familiar-plot audio smoothly (roughly ≤30 min per min of audio; ~5–10 new words/min) |
| **3 — Shared stories & everyday talk** | **3B** | Pre-learned local stories (multi-day gist preview before host audio) | Expanding cultural narrative base | Simple storytelling & wider everyday conversation | Solo `stories.txt` / Pratham `tales.txt` + nurturer **plus new non-nurturer friends** | Where written prose diverges from speech, retell orally first before reading aloud | **Relational gate (3B→3C):** has started friendships outside a single paid helper |
| **3 — Shared stories & everyday talk** | **3C** | Familiar expository topics, movie/book summaries, news, narrow rounds | ~4,000–5,000 understood words | Explaining known topics; early native-speed listening bridge | Solo `rounds.txt`, concrete `topics.txt`, P3 `voices.txt`, `Shelf` | Solo extensive reading of *already-clarified* stories begins; never read aloud on helper time | Understands complex familiar stories & plain explanations without visuals; ready to try Phase 4 |
| **4 — Deep life sharing** | **4** | Unfamiliar host biographies, walks of life, observed social scenes | Pushing past ~4,000 toward 10,000 listening words | Rich stories, summaries, multi-listener retells, viewpoints; optional dialogue journal | Shift from trained nurturer → untrained **mentors** across varied voices + AI rehearsal | **1–2 week litmus test** on real life-story talks; flag `<8 new words/hr` stretches for Day-5 infusions | Follows multiple distinct host speakers; moving from outsider "they stories" toward insider meanings |
| **5 — Native to native** | **5** | Unaccommodated host-to-host recordings (stranger explicit → intimate elliptical) | Pushing past 10,000+ rapid listening words | Supercharged talking: hole-finding, ongoing debate topics, epic stories, presentations | Solo massaging (`ClipScreen`, `Shelf`, `Track`, 2-speaker calls) + mentor clarification + host groups | Avoid formal-broadcast overload when everyday speech is the goal; heavy **solo** reading + mentor read-aloud | **Café Booth Test:** sits beside multi-speaker unadapted talk without hitting a wall of noise |
| **6 — Out in the world** | **6 / un-6** | Ordinary host life, upper-edge multi-party media, targeted high-stakes domains | Self-sustaining growth (vs. plateaued *un-6*) | Stage A→B domain sprints (`Freq + Imp − Skill`); live community belonging | Real-world host communities of practice + `shows.txt`, `VideoScreen`, `Shelf` | Balance challenging audio/reading with live speaking; watch for "home-world" creep (<10% waking hrs) | **4 checks:** (1) Two-Condition (comprehension + host-life hours), (2) Five-Year Video / 3-month comparison, (3) Small-Pool Fluency, (4) Tent-Peg lexical holes |

### Transition guardrails built into Guftagu
- **Comprehension ahead of speech (Rule R3):** `listenPhase` and `speakPhase` track separately; `speakPhase` never exceeds `listenPhase`.
- **Two-day hysteresis & no silent demotions:** Readiness signals hold across multiple active days before Today offers a gentle move-up card; tough weeks lower intra-phase load instead of pushing learners backward.
- **No learner-facing hour meters:** Internal GPA benchmarks (100 / 150 / 250 / 500 / 500 blocks, ~8 new words/hr, ~5–10 new words/min) guide *authors, audio selection, and Day-5 infusion warnings* — never learner countdowns.

---

## 2. Multi-axis placement model

Every Guftagu asset, interactive activity, prompt, or future pack sits on **four language-agnostic axes** plus **two language-parameterized axes** (designed for [multi-language.md](multi-language.md)):

### Language-agnostic axes (shared across every language)
1. **Sub-phase (`1A`–`6`):** Primary entry stage (`1A, 1B, 2A, 2B, 2C, 3A, 3B, 3C, 4, 5, 6`), mapped onto UI phases `1..6`.
2. **Interaction mode (`6` modes):**
   - `solo_input` — listening, viewing, reading, or massaging alone
   - `solo_active` — comprehension taps, recall, sequencing, procedural steps, solo recording
   - `nurturer_1phone` — learner and helper sharing one phone (zero-English helper cues)
   - `nurturer_2phone` — paired phones via QR + `iroh` ([nurturer-pairing.md](nurturer-pairing.md)) enabling barrier info-gap games & private recordings
   - `ai_rehearsal` — goal-bounded structured rehearsal with feedback (`agent/activities.json`, Rule R12)
   - `world_bridge` — real-world media, outings, life-story interviews, and communities of practice
3. **Activity archetype (`28` canonical IDs):** One exact GPA × ALG technique family (§3 below).
4. **Discourse demand & `listenOnly` policy:**
   - `full` — works unchanged when `listenOnly = true` (pure comprehension)
   - `adapted` — suppresses speaking/output rounds while preserving listening/doing/tapping
   - `output_only` — held off Today when `listenOnly = true` (still open in the Library per Rule R4)

### Language-parameterized axes (configured per `assets/languages/<code>/`)
5. **Register range (`0..4` on Hindi–Urdu spectrum) & diglossia flag:** Default `0..4` for shared everyday content; narrower ranges (e.g., `watch.txt` `0..2`, `poetry`/`register` `3..4`, `duniya`/`vivechana` `0..2`, `urdunama`/`urdubagh` `3..4`) prevent register mismatch. Future single-register languages map to a single stop `0..0`. The diglossia check (`L07`) flags spoken-phase items whose vocabulary diverges into literary register (`p90 > 4000`).
6. **Semantic / pragmatic domain:** Concrete Phase 1 domains (home objects, food/drink, people/social, transport/places, body/actions, spatial/numbers, weather/nature/health), 13 thematic units in [`course.txt`](../app/src/main/assets/languages/ur/course.txt), and everyday pragmatic strip arcs (12 → 36 → 57 situations).

---

## 3. Complete 28-archetype GPA × ALG activity registry

IDs below match `ARCHETYPES` in [`tools/library/ramp_audit.py`](../tools/library/ramp_audit.py) **1:1**. Counts (`n=`) reflect primary non-double-counted assignments from the live audit run on 25 December 2026 (`built=4, partial=17, spec=3, missing=4`).

| # | Sub-phase | Archetype ID | Target modes | Live `n` | Status | Built today | Top gap |
| --- | --- | --- | --- | ---: | --- | --- | --- |
| 1 | `1A` | `dirty_dozen` | `solo_input`, `nurturer_1phone`, `nurturer_2phone` | 19 | Partial | `Together.THINGS` (19 drawings) | Scale to 12 packs (~360–450 items), 2-then-+1 cadence, Talking Picture Dictionary, solo `PointScreen` |
| 2 | `1A` | `tpr_listen_do` | `solo_input`, `nurturer_1phone` | 14 | Partial | `Together.COMMANDS` (14 commands) | 4 solo audio-guided TPR routines, temporal/negative commands, next-day verb refresh |
| 3 | `1A` | `visual_ci_input` | `solo_input` | 39 | Partial | `watch.txt` (28), `books.txt` (11) | 0 Urdu-register CI videos (`R3–R4`), 0 Hindi Phase 1 book audio (`R0–R1`), South-Asia-native mini-books |
| 4 | `1B` | `power_tools_rescue` | `solo_active`, `nurturer_1phone` | 6 | Partial | `Together.RESCUE` (4), `HELLOS` (2) | Add steering power tools (*"what happened?"*, *"how do you say…?"*) and solo audio cards |
| 5 | `1B` | `phonemic_acuity` | `solo_input`, `nurturer_1phone` | 0 | Missing | None | Daily 10-min suite: *Hear the Difference*, *Sort into Columns*, *Spot That Sound*, optional *Ear→Script* |
| 6 | `1B` | `photos_pronouns_si` | `solo_input`, `nurturer_1phone`, `nurturer_2phone` | 0 | Missing | None | *Photos of Us in Action* (pronouns/pro-drop) + P1–2 Structured Input (negation, to/from, spatial, question/if-then matrices) |
| 7 | `1B` | `barrier_info_gap` | `nurturer_2phone`, `ai_rehearsal` | 1 | Spec | AI `sla_half_the_facts` (Phase 3 text) | 2-phone 16-Pictures 4×4 grid, Town/Room placement, Draw-and-Fix, Spot-the-Difference ([nurturer-pairing.md](nurturer-pairing.md)) |
| 8 | `1B` | `constrained_talk_scenes` | `nurturer_1phone`, `solo_active` | 8 | Partial | `Together.SCENES` (8), `NAME` step | Numbers Bingo/currency, Ladder of Success (≤3 tries), 4 tabletop spatial boards |
| 9 | `2A` | `wordless_story_2a` | `nurturer_1phone`, `nurturer_2phone`, `solo_input` | 14 | Partial | `Together.TALES` (6 books + 8 covers) | Step 6 past-tense nurturer recording → `Personal recordings` + 8 original 6–8 panel story arcs |
| 10 | `2A` | `pragmatic_strips` | `solo_input`, `solo_active`, `nurturer_1phone`, `nurturer_2phone` | 12 | Partial | `Together.STRIPS` (12 × 4-panel JPG) | Solo listening & panel-sequencing mode; expand 12 → 36 → 57 pragmatic situations |
| 11 | `2B` | `clarifying_recording_2b` | `nurturer_1phone`, `nurturer_2phone`, `solo_input` | 0 | Spec | Spec'd in [nurturer-pairing.md](nurturer-pairing.md) | 1-tap *Clarifying the Recording* flow + Word→Self-Clarifying-Sentence→Word clips |
| 12 | `2C` | `personal_sketches_2c` | `nurturer_1phone`, `nurturer_2phone`, `solo_input` | 0 | Spec | Spec'd in [nurturer-pairing.md](nurturer-pairing.md) | 3 sketch modes (live draw, frames, setting map) + 12 mini-life-story prompts + native-pair observation |
| 13 | `2C` | `procedural_routines` | `solo_active`, `nurturer_1phone` | 1 | Partial | `make.txt` (`chai`) | Expand 1 → 8 South Asian routines with `listenOnly` Stage 1 |
| 14 | `2C` | `graded_bridge_stories` | `solo_input`, `solo_active` | 62 | Partial | 8 Panchatantra fables, `voices:order`, 53 P2 phrases (incl. `e01–e32`) | 12–16 dual-voice South Asian graded stories (150–300w), 6–8 checked `-easy-4` clips, 3–4 P2 dialogues |
| 15 | `3A` | `bridge_stories_3a` | `solo_input`, `nurturer_1phone` | 0 | Missing | None (local tales only) | Familiar world-story audio packs or pre-listening plot summaries to anchor complex audio |
| 16 | `3A` | `scripts_and_reminiscing_3a` | `nurturer_1phone`, `solo_input`, `world_bridge` | 0 | Partial | Uses `make:chai` & `rounds.txt` *(counted above/below)* | Nurturer templates for firsthand routine scripts & shared-outing reminiscences |
| 17 | `3A` | `silent_cartoon_3a` | `nurturer_1phone`, `nurturer_2phone`, `solo_input` | 0 | Missing | None | Wordless short-video live-narration + smooth retelling info-gap flow |
| 18 | `3A` | `role_plays_3a` | `solo_active`, `ai_rehearsal`, `nurturer_1phone` | 8 | Partial | `dialogues.txt` (7), AI `sla_you_play_me` | Live unscripted reverse-then-normal role-play recording + Hindi-leaning everyday dialogues |
| 19 | `3A` | `input_output_flooding_3a` | `solo_input`, `solo_active` | 12 | **Built** | `real.txt` (`# form` 6, `# talk` 6) | Add 4–6 more high-friction forms (*kar ke*, *wala*, *lagna*, *milna*, *hone laga*) |
| 20 | `3B` | `host_stories_3b` | `solo_input` | 23 | Partial | `stories.txt` (6), Pratham `tales.txt` (17) | Optional multi-day English plot-preview mode before first audio listen |
| 21 | `3C` | `expository_and_speed_3c` | `solo_input`, `solo_active` | 68 | **Built** | `rounds.txt` (61), P3 `voices.txt` (2), concrete `topics.txt` (5) | Curated 3C expository/news/movie-plot summary prompts & native-speed retell templates |
| 22 | `4` | `life_story_conversations_4` | `world_bridge`, `nurturer_1phone`, `ai_rehearsal` | 1 | Partial | `Life.kt` (Asking + 3 stories), AI `sla_prepare_for_real` | `Together` Stage 4 + `Personal recordings` expansion-topic queue (Stories-to-Record chain) |
| 23 | `4` | `walk_of_life_tours_4` | `world_bridge`, `solo_input`, `nurturer_1phone` | 11 | Partial | `shows.txt` (`taxi`, `qalai`, `jyoti`), P4 `voices.txt` (6) | Grand/Mini-Tour & Lists-of-Life cue cards + checked clips for 4 missing units |
| 24 | `4` | `observation_and_holes_4` | `solo_active`, `ai_rehearsal`, `world_bridge` | 8 | Partial | AI `sla_find_the_holes`, reflective `topics.txt` (7) | Discreet field-observation debrief checklist, 2–3 speaker triangulation prompt, wordless-film hole-finding |
| 25 | `4` | `record_for_feedback_4` | `solo_active`, `ai_rehearsal` | 1 | **Built** | `Telling.kt`, `Life.kt`, AI `sla_say_it_better` | Replace single daily prompt with rotated R7 prompt bank on Today; optional 3-column mentor feedback log |
| 26 | `5` | `native_massaging_and_words_5` | `solo_input`, `solo_active`, `ai_rehearsal` | 121\* | **Built** | P5 `voices.txt` (5), 620 calls (`catalog.json`), `ClipScreen`, `Shelf`, `Track`, AI `sla_talk_it_through` | Tag stranger-vs-intimate explicitness; "ask a host friend later" cultural flag; personal audio import |
| 27 | `5` | `cultural_talk_and_reading_5` | `solo_input`, `solo_active`, `world_bridge` | 31 | Partial | `# say` proverbs (6), P5 `shows.txt` (5), `register`/`poetry` phrases (20), `Reading`/`Dictionary` | Post-clip 5-lens cultural discussion prompts, humor/allusion pack, epic stories, adult P5 reading corpus |
| 28 | `6` | `phase6_sprints_media_lifestyle` | `world_bridge`, `solo_input`, `solo_active` | 6 | Partial | P6 `shows.txt` (6), YouTube `VideoScreen` clipping, `Shelf` | Build *"What do you need most?"* (`Freq + Imp − Skill`), Stage A→B domain sprint workflow, *Phase un-6* / 100-waking-hours reflection |

*\*`native_massaging_and_words_5` counts 5 P5 checked clips + 115 P3/P4 `phrases.txt` items + 1 AI activity (`sla_talk_it_through`); the 620 downloadable two-speaker calls in `catalog.json` (total 49 packs / 2,847 clips: 902 Hindi-filed, 1,945 Urdu-filed) are tracked separately.*

---

## 4. The 6-dimension curriculum audit system

Running `python3 tools/library/ramp_audit.py --full` audits the live repo across six dimensions.

### Dimension 1 — Sub-phase × mode coverage matrix (live, 25 Dec 2026)

| Sub-phase | `solo_input` | `solo_active` | `nurturer_1phone` | `nurturer_2phone` | `ai_rehearsal` | `world_bridge` |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| **1A** | 22 | 5 | 33 | 0 | 0 | 0 |
| **1B** | 0 | 0 | 14 | 0 | 0 | 0 |
| **2A** | 6 | 6 | 26 | 0 | 0 | 0 |
| **2B** | 11 | 0 | 0 | 0 | 0 | 0 |
| **2C** | 9 | 54 | 1 | 0 | 0 | 0 |
| **3A** | 9 | 72 | 0 | 0 | 2 | 0 |
| **3B** | 15 | 0 | 0 | 0 | 0 | 0 |
| **3C** | 63 | 66 | 0 | 0 | 0 | 0 |
| **4** | 28 | 63 | 0 | 0 | 3 | 5 |
| **5** | 10 | 20 | 0 | 0 | 1 | 5 |
| **6** | 6 | 0 | 0 | 0 | 0 | 6 |

**Biggest structural holes visible immediately:** `nurturer_2phone` is `0` everywhere until [nurturer-pairing.md](nurturer-pairing.md) ships; `1B` has `0` solo input/active activities (no phonemic acuity or pronoun/SI games); `2B` has `0` nurturer clarification templates; `3A–3C` have `0` nurturer recording workflows; and `6` has `0` `solo_active` needs-analysis or sprint cards.

### Dimension 2 — 28-archetype scorecard
**Summary (`28` total):** `built=4` · `partial=17` · `spec=3` · `missing=4`.

### Dimension 3 — Lexical, structural, pragmatic & unit coverage
- **Phase 1 concrete domains (`Together.kt`):** `body_actions` (9), `home_objects` (7), `transport_places` (5), `spatial_numbers` (5), `weather_nature_health` (4), `people_social` (3), `food_drink` (2). Total: **19** drawings + **14** commands + **2** greetings + **4** rescue lines.
- **Missing from `common.txt` (6,000 adult speech forms):** 5 unique Phase 1 words — دروازہ (`leaving`/`door`), پتنگ (`other`), تالی (`clap`), کان (`ear`), ہنسنا (`laugh`).
- **Structural flooding (`real.txt` `# form`):** 6 sets (`ne`, `need`, `can`, `do`, `used`, `if`) plus 6 `# talk` repair sets and 6 `# say` proverbs.
- **Pragmatic strips (`Together.STRIPS`):** 12 × 4-panel JPGs (48 files verified non-empty, 0 orphans).
- **13 thematic units (`course.txt`):** 4 units have **0 checked clips** (`home`, `friends`, `language`, `farewell`).
- **Offline Phase 1–2 book audio:** P1 = **2.55 min**, P2 = **7.00 min** (**9.55 min** combined — below the 15 min offline floor flagged by `L12`).

### Dimension 4 — Hindi–Urdu spectrum (`R0..R4`), script & diglossia parity
- **Register stop totals** *(each multi-stop item counts in every stop it covers)*: `R0=229`, `R1=256`, `R2=296`, `R3=289`, `R4=282`.
- **Two zero-holes flagged (`L02`):** `watch.txt` has 28 videos in `R0–R2` (`84` stop-hits) and **0** in `R3–R4`; checked `voices.txt` has 7 clips in `R2` and 7 in `R3` (**0** in `R0–R1`, **0** in `R4`).
- **Instructor & immersion UI parity (`L11`):** `teacher.txt`, `teacher_both.txt`, and `teacher_hi.txt` match across all **55** `# section` keys; `hindi.txt` has **0** Arabic-script lines.
- **Diglossia / literary-register alerts (`L07`):** **17** Phase 2–3 `stories.txt` / `tales.txt` items exceed `p90 > 4000` (4 stories: `nawab`, `barish`, `chaay`, `bhool`; 13 tales incl. 7 Panchatantra fables and 6 Pratham tales). These should be reviewed for spoken vs. literary phrasing and paired with natural spoken audio retellings.

### Dimension 5 — Automated anti-pattern lints (`L01`–`L13`) + human review checklist

**Automated lints** (live run: **`error=0`, `warn=32`, `info=2`**; `--lint --strict` exits `0` today):

| Rule | Severity | What it enforces | Current repo hits |
| --- | --- | --- | --- |
| `L01_NO_NATIVE_IN_P1` | `error` | Never place unscripted native clips in Phase 1 | 0 |
| `L02_REGISTER_ZERO_HOLE` | `warn` | Flag any content kind missing `R0–R1` or `R3–R4` | 2 (`watch`, `voices`) |
| `L03_P1_P2_LEXICAL_SPIKE` | `warn` | Flag P1 `Together` words absent from `common.txt` and P2 `survival` phrases `>= 3000` | 6 (5 unique words) |
| `L04_TIMING_COVERAGE` | `error` | Every `books.txt` and `voices.txt` entry must exist in `book-times.txt` / `times.txt` / `pace.txt` | 0 |
| `L05_STRIP_ASSETS_COMPLETE` | `error` | Every `Together.STRIPS` entry has non-empty `-01..04.jpg`; zero orphan JPGs | 0 |
| `L06_EMPTY_ASSET_FILE` | `warn` | Catch 0-byte `.txt` files in `assets/languages/<lang>/` (excluding documented placeholders) | 0 (`video-questions.txt` allowlisted) |
| `L07_DIGLOSSIA_REGISTER_ALERT` | `warn` | Flag Phase 2–3 stories/tales/dialogues with `p90 > 4000` | 17 (4 stories, 13 tales) |
| `L08_PHASE3_SHARED_STORY_GAP` | `info` | Note missing 3A bridge stories & 3B plot-preview metadata | 2 |
| `L09_UNIT_CONTENT_HOLES` | `warn` | Flag `course.txt` units missing checked clips or phrases | 4 (`home`, `friends`, `language`, `farewell`) |
| `L10_AGENT_PHASE_DRIFT` | `warn` | Validate `agent/activities.json` phase tags & Rule R7 prompt variety | 0 |
| `L11_INSTRUCTOR_REGISTER_PARITY` | `error` | Equal `# section` keys across `teacher*.txt`; zero Arabic script in `hindi.txt` | 0 |
| `L12_PHASE_CURVE_CLIFF` | `warn` | Flag `<3` `make.txt` routines, `0` P2 dialogues, `<15` min P1–2 offline book audio | 3 |
| `L13_P1_NO_HOURS_OR_FLUENCY_PROMISE` | `error` | Scan `teacher*.txt` and `hindi.txt` for Rule P1 hour targets or fluency promises | 0 |

**Human-review GPA & CUTE checklist** *(for rules a script cannot check automatically)*:
- **Art purity:** Zero embedded text or speech bubbles on wordless cards, boards, strips, and story frames.
- **Phase 1A–1B craft:** 2-then-+1 Rough-and-Ready cadence (never predictable order), delayed individual checks, max 3 pronunciation attempts on Ladder of Success, friend register rather than stiff classroom forms, no eye-before-ear uncovered book text.
- **Phase 2–3 craft:** Keep transcripts hidden during first listen and clarification; verify pre-listening plot previews are multi-day familiarization rather than a single skim; reserve live helper time for listening/clarifying rather than learner read-aloud; keep CUTE balance alive (**C**ommuning, **U**nderstanding ~7–8+ new words/hr, **T**alking, **E**volving).
- **Phase 4 craft:** Non-directive opening prompt (no steering back on track), follow-up questions anchored strictly to what the mentor already mentioned, confidentiality/consent before recording, brief clarifications without derailing stories, triangulation across 2–3 speakers on cultural guesses, Day-5 vocabulary infusion if `<8 new words/hr`.
- **Phase 5–6 craft:** Record native-to-native clips *without* the learner in the room (preventing foreigner-talk accommodation); cap casual visiting credit so structured growth continues; verify Stage A upgrades the learner's own attempt before Stage B models fresh mentor instances; check local vs. dubbed media choice.

### Dimension 6 — Fitting existing & new content into the framework

**5-step placement decision tree (for any new video, book, clip, strip, story, routine, dialogue, or nurturer template):**
1. **Unscripted native audio?** If yes, **floor is Phase 2 (`2C`)** — never Phase 1. Two-speaker calls, `>90 s`, or `smoothedLoad > 3500` route to **Phase 5**.
2. **Visuals carry the core meaning?** If yes and short/simple (`<= 100` words, scripted CI), place in **1A** (`watch` L1, mini-books) or **2A–2B** (`strips`, L2 CI, wordless story arcs).
3. **Relies on a pre-known plot or observed routine?** Familiar world plots → **3A** (`bridge_stories_3a`); local tales with optional gist preview → **3B** (`host_stories_3b`); observed routines → **2C / 3A** (`procedural_routines`, `scripts_and_reminiscing_3a`); unshared biographies/occupations → **4**.
4. **Assign mode, archetype & `listenOnly` policy:** Pick primary mode(s) from the 6 modes, one exact ID from the 28 archetypes, and `full` / `adapted` / `output_only`.
5. **Tag register (`0..4`), run `--fit` & `--lint --strict`:** Check `p90_rank`, unknown words, diglossia alerts, and register balance before merging.

**Declarative metadata convention:** Existing repo text files stay backward-compatible without parser churn. New data files under `assets/languages/<code>/` (e.g. `dirty-dozen.txt`, `tpr.txt`, `spot-diff.txt`) carry explicit `subphase`, `archetype`, `modes`, `register`, and `listen_only` fields. Future languages pass `--lang <code>`.

**Copy-pasteable CLI commands:**
```bash
# Full 6-dimension live audit (default ur; pass --lang <code> for future languages)
python3 tools/library/ramp_audit.py --full

# Archetype gaps + Phase 1 domain coverage + lints only
python3 tools/library/ramp_audit.py --gaps

# CI/PR gate: exits 1 only on error-severity lints (L01, L04, L05, L11, L13)
python3 tools/library/ramp_audit.py --lint --strict

# Export Markdown tables or machine-readable JSON
python3 tools/library/ramp_audit.py --markdown
python3 tools/library/ramp_audit.py --json

# Check published catalog.json & offline book audio minutes
python3 tools/library/ramp_audit.py --catalog

# Fit a candidate item (supports Urdu rank scoring; Devanagari-only falls back cleanly)
python3 tools/library/ramp_audit.py --fit --kind story --title "Sample" --text "ایک لڑکا بازار گیا اور اس نے آم خریدے۔"
python3 tools/library/ramp_audit.py --fit --kind clip --seconds 120 --roles 2 --text "یہ چائے بہت اچھی ہے"
python3 tools/library/ramp_audit.py --fit --kind book --visual --text "یہ ایک بلی ہے"
```

---

## 5. Prioritized framework-driven action list

1. **Close Phase 1–2 register & offline-audio cliff (`L02`, `L12`):** Add Urdu-leaning L1–L2 CI videos (`R3–R4`), Hindi-voiced Phase 1 mini-books (`R0–R1`), and bring P1–2 offline book audio above 15 min ([phase1-phase2-content.md](phase1-phase2-content.md)).
2. **Ship QR + `iroh` pairing, `Personal recordings` & audio import:** Lights up `nurturer_2phone` across `1B`, `2A`, `2B`, `2C`, `3A`, `4`, and `5`, unlocking Step 6 past-tense recordings, 2B *Clarifying the Recording*, 2C life sketches, and Phase 4 recursive expansion chains ([nurturer-pairing.md](nurturer-pairing.md)).
3. **Build Phase 1A–1B solo & structured-input spine:** Scale `THINGS`/`COMMANDS` into 12 Dirty Dozen packs (plus alias/add the 5 words flagged by `L03`), add solo `PointScreen`, daily 10-min `phonemic_acuity` suite, and `photos_pronouns_si` ([phase1-phase2-content.md](phase1-phase2-content.md)).
4. **Fix Phase 2 bridge (`L12`):** Add solo listening/sequencing for the 12 existing `strips/*.jpg` (expanding 12 → 36 → 57), grow `make.txt` 1 → 8 routines, and add 3–4 beginner Phase 2 dialogues + checked `-easy-4` clips.
5. **Address Phase 3 shared-story & diglossia gaps (`L07`, `L08`):** Audit the 17 flagged Phase 2–3 `stories`/`tales` for spoken register, add optional plot-preview mode for `host_stories_3b`, and add familiar `bridge_stories_3a` packs + `silent_cartoon_3a` templates.
6. **Close unit holes (`L09`):** Add checked clips for `home`, `friends`, `language`, and `farewell`. *(Phase tag drift `L10` and documented placeholder `video-questions.txt` `L06` are now clean.)*
7. **Complete Phase 4–5 depth:** Ship `Together` Stage 4 (helper's own stories), Walk-of-Life Grand/Mini-Tour & Lists-of-Life cue cards, post-clip 5-lens cultural prompts, and an adult Phase 5 reading corpus.
8. **Build Phase 6 self-direction (`phase6_sprints_media_lifestyle`):** Ship the *"What do you need most?"* (`Freq + Imp − Skill`) card ([approaches.md](approaches.md)), Stage A→B domain sprint template, and a gentle *Phase un-6* / host-world-hours check-in.
