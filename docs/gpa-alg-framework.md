# GPA × ALG curriculum framework and content audit system

**Status:** Active framework specification backed by the runnable audit and content-fitting CLI in [`tools/library/ramp_audit.py`](../tools/library/ramp_audit.py).

**Where the content stands against its goals:** [goals.md](goals.md), measured from the content and checked by the tests. The counts and statuses further down were written by hand and go stale.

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
- **Three-step `Today`, six levels:** `Today` is Remember (due cards), Take in (one Library format, least recently seen first) and Use it (saying, hearing and reading take turns), chosen per level, spectrum and estimated ability, with no competing default unit card. The six phases are called levels on screen. Every activity stays in its one place in the Library or Practise, so earlier ones stay open as you grow; the 13 `course.txt` topics remain available as optional `"By theme"` bundles.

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

IDs below match `ARCHETYPES` in [`tools/library/ramp_audit.py`](../tools/library/ramp_audit.py) **1:1**. Counts (`n=`) reflect primary non-double-counted assignments from the live audit run for `v1.35` (`built=18, partial=10, spec=0, missing=0`).

| # | Sub-phase | Archetype ID | Target modes | Live `n` | Status | Built today | Top gap |
| --- | --- | --- | --- | ---: | --- | --- | --- |
| 1 | `1A` | `dirty_dozen` | `solo_input`, `nurturer_1phone`, `nurturer_2phone` | 114 | Partial | `Together.THINGS` (48 drawings + nouns), `pointing.txt` (60 packs, 627 items, two then one more, with colours, sizes, numbers to a hundred and prices), `Bingo` number game, `PointScreen`, Web `/point`; `places.txt` (3 boards to put things on), `PlacesScreen`, Web `/put`; `maps.txt` (3 maps to find the way on), `WayScreen`, Web `/way` | Have a native speaker check the names, and record them |
| 2 | `1A` | `tpr_listen_do` | `solo_input`, `nurturer_1phone` | 38 | **Built** | `commands.txt` (6 solo routines, 44 commands incl. *and then*, *before*, *after* & negative; the last day's come back first), `CommandScreen`, Web `/do`; `Together.COMMANDS` (32 commands) | Native check of the new lines |
| 3 | `1A` | `visual_ci_input` | `solo_input` | 60 | Partial | `watch.txt` P1–2: 295 videos (147 P1 + 148 P2; plus 142 P3), `books.txt` (11 books) | 0 Hindi-voiced Phase 1 book audio tracks (`R0–R1`); add South-Asia-native mini-books |
| 4 | `1B` | `power_tools_rescue` | `solo_active`, `nurturer_1phone` | 18 | **Built** | `Together.RESCUE` (16), `Together.HELLOS` (2) | — |
| 5 | `1B` | `phonemic_acuity` | `solo_input`, `nurturer_1phone` | 6 | **Built** | `phonemes.txt` (6 contrast packs, 48 minimal pairs), `PhonemesScreen`, Web `/phonemes` | Optional *Spot That Sound* sentence tap & *Ear→Script* dictation |
| 6 | `1B` | `photos_pronouns_si` | `solo_input`, `nurturer_1phone`, `nurturer_2phone` | 5 | **Built** | `structured_input.txt` (27 sets, 216 items, 189 vector scenes), `StructuredInputScreen`, Web `/si` | Optional 2-phone paired photo-deck sync |
| 7 | `1B` | `barrier_info_gap` | `nurturer_2phone`, `ai_rehearsal` | 1 | **Built** | `Barrier.kt` (`grid16`, `bazaar`, `train`, `place`, `draw`, `differ`; 1-way & 2-way peer), Iroh live sync (`PairProtocol`/`IrohTransport`), `BarrierScreen`, stateless QR Web `/partner` | None of the six games has been tried by a real pair yet |
| 8 | `1B` | `constrained_talk_scenes` | `nurturer_1phone`, `solo_active` | 8 | **Built** | `Busy.PICTURES` (16), `NAME` step with at most three tries (`Tries.kt`), `SayScreen`, Web `/say`; `Bingo` and prices; `places.txt` (3 boards) | Native check of the new lines |
| 9 | `2A` | `wordless_story_2a` | `nurturer_1phone`, `nurturer_2phone`, `solo_input` | 34 | **Built** | `Together.TALES` (20 of our own in `sittings.txt`, 6 books, 8 covers), `RetoldScreen` (the story in the past, three times, and told back) | — |
| 10 | `2A` | `pragmatic_strips` | `solo_input`, `solo_active`, `nurturer_1phone`, `nurturer_2phone` | 114 | Built | `Together.STRIPS` (57) + `strips.txt` (57 to listen to, say and tell alone) | Hindi and Urdu lines are drafts for a native speaker to read |
| 11 | `2B` | `clarifying_recording_2b` | `nurturer_1phone`, `nurturer_2phone`, `solo_input` | 0 | **Built** | `StoryStudioScreen.kt` + `ClipScreen.kt` + `AndroidPrivateLibrary.kt` + Iroh `CLARIFICATION_CLIP` + Web `/studio` IndexedDB (local-only W-S-W clips) | — |
| 12 | `2C` | `personal_sketches_2c` | `nurturer_1phone`, `nurturer_2phone`, `solo_input` | 12 | **Built** | `life_prompts.txt` (12 prompts) + `Sketches.kt` + `SketchScreen.kt` + Iroh `SKETCH_BUNDLE` + Web `/sketches` IndexedDB (`live`/`frames`/`map`) | — |
| 13 | `2C` | `procedural_routines` | `solo_active`, `nurturer_1phone` | 8 | **Built** | `make.txt` (8 routines: `chai`, `nimbu`, `pack`, `morning`, `roti`, `table`, `sabzi`, `kitchen`) | — |
| 14 | `2C` | `graded_bridge_stories` | `solo_input`, `solo_active` | 197 | Partial | 8 Panchatantra fables, `voices:order`, 53 P2 phrases (incl. `e01–e32`), 2 P2 dialogues | 12–16 dual-voice South Asian graded stories (150–300w), 6–8 checked `-easy-4` clips, more P2 dialogues |
| 15 | `3A` | `bridge_stories_3a` | `solo_input`, `nurturer_1phone` | 8 | **Built** | `bridge.txt` (8 public-domain Phase 3A stories with previews, Android Library + Web `/stories`) | Optional recorded human audio narrations alongside TTS |
| 16 | `3A` | `scripts_and_reminiscing_3a` | `nurturer_1phone`, `solo_input`, `world_bridge` | 42 | **Built** | `interviews.txt` (43 everyday events, 15 places, 12 things, 2 reminisce guides), `EventScreen` (six steps), `InterviewScreen`, Web `/interviews`, `make:chai`, `rounds.txt` | — |
| 17 | `3A` | `silent_cartoon_3a` | `nurturer_1phone`, `nurturer_2phone`, `solo_input` | 7 | **Built** | `silent_videos.txt` (7 CC-BY Blender Studio shorts), `SilentVideoScreen` (YouTube consent + local narration + Iroh send), Web `/silent` | Optional helper live-transcription cues |
| 18 | `3A` | `role_plays_3a` | `solo_active`, `ai_rehearsal`, `nurturer_1phone` | 16 | **Built** | `dialogues.txt` (10), `role_plays.txt` (18), `SwapScreen` (helper first, both rounds recorded), Web `/roles` and `/swaps`, AI `sla_you_play_me` | — |
| 19 | `3A` | `input_output_flooding_3a` | `solo_input`, `solo_active` | 15 | **Built** | `real.txt` (`# form` 14 sets, `# talk` 7 sets, `# act` 5 sets); `Reach.kt` offers the forms a learner tries and misses | Have a native speaker hear the six newest sets |
| 20 | `3B` | `host_stories_3b` | `solo_input` | 46 | Built | `stories.txt` (9), `tales.txt` (30), `watch.txt` P3 (142 videos), `core/src/texts/plots.txt` (39 plots) | Each local story's plot can be read in English, a part a day, before the story is heard |
| 21 | `3C` | `expository_and_speed_3c` | `solo_input`, `solo_active` | 68 | **Built** | `rounds.txt` (61 prompts), P3 `voices.txt`, concrete `topics.txt` (5) | Curated 3C expository/news/movie-plot summary prompts & native-speed retell templates |
| 22 | `4` | `life_story_conversations_4` | `world_bridge`, `nurturer_1phone`, `ai_rehearsal` | 1 | Partial | `Life.kt` (Asking + 3 stories), `LifeTalk.kt` (guided steps, and a growing list of what to ask more about), AI `sla_prepare_for_real` | `Together` Stage 4 |
| 23 | `4` | `walk_of_life_tours_4` | `world_bridge`, `solo_input`, `nurturer_1phone` | 35 | **Built** | `interviews.txt` (14 walks of life and one for any other work, 3 Grand/Mini-Tour & 2 Lists guides), `InterviewScreen`, Web `/interviews`, `shows.txt`, P4 `voices.txt` (6) | Checked clips for `home`, `friends`, `language`, and `farewell` units |
| 24 | `4` | `observation_and_holes_4` | `solo_active`, `ai_rehearsal`, `world_bridge` | 10 | **Built** | `interviews.txt` (2 observation & triangulation guides), `InterviewScreen`, Web `/interviews`, AI `sla_find_the_holes`, `topics.txt` (7) | — |
| 25 | `4` | `record_for_feedback_4` | `solo_active`, `ai_rehearsal` | 1 | **Built** | `Telling.kt`, `Life.kt` (3 stories/90d), AI `sla_say_it_better` | Rotated R7 prompt bank in Today & optional mentor 3-column feedback table |
| 26 | `5` | `native_massaging_and_words_5` | `solo_input`, `solo_active`, `ai_rehearsal` | 388\* | **Built** | P5 `voices.txt` (5), 620 calls, `ClipScreen`, `Shelf`, `Track`, AI `sla_talk_it_through` | Stranger-vs-intimate explicitness tags; cultural "ask a friend later" flag; learner audio import |
| 27 | `5` | `cultural_talk_and_reading_5` | `solo_input`, `solo_active`, `world_bridge` | 57 | Partial | `# say` proverbs (100), P5 `shows.txt` (9), `phrases.txt` (`register`/`poetry`/`hindi_register`/`dohe`), `Reading`/`Dictionary` | Post-clip 5-lens cultural discussion prompts, humor/allusion pack, epic stories, adult P5 reading corpus |
| 28 | `6` | `phase6_sprints_media_lifestyle` | `world_bridge`, `solo_input`, `solo_active` | 9 | **Built** | `Sprints.kt` + `SprintScreen.kt` + Web `/sprints` (Needs Matrix, `Weeks.kt`: a few weeks on one situation, 90-day check-in), P6 `shows.txt` (7), `VideoScreen`, `Shelf` | — |

*\*`native_massaging_and_words_5` includes P5 checked clips, P3/P4 `phrases.txt` items (654 total curriculum phrases), and `sla_talk_it_through`; downloadable two-speaker calls in `catalog.json` (total 49 packs / 2,847 clips: 902 Hindi-filed, 1,945 Urdu-filed) are tracked separately.*

---

## 4. The 6-dimension curriculum audit system

Running `python3 tools/library/ramp_audit.py --full` audits the live repo across six dimensions.

### Dimension 1 — Sub-phase × mode coverage matrix (live, `v1.35`)

| Sub-phase | `solo_input` | `solo_active` | `nurturer_1phone` | `nurturer_2phone` | `ai_rehearsal` | `world_bridge` |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| **1A** | 32 | 5 | 80 | 0 | 0 | 0 |
| **1B** | 9 | 0 | 35 | 0 | 0 | 0 |
| **2A** | 20 | 6 | 28 | 0 | 0 | 0 |
| **2B** | 22 | 0 | 0 | 0 | 0 | 0 |
| **2C** | 21 | 221 | 20 | 12 | 0 | 0 |
| **3A** | 26 | 77 | 19 | 11 | 2 | 4 |
| **3B** | 38 | 194 | 0 | 0 | 0 | 0 |
| **3C** | 63 | 66 | 0 | 0 | 0 | 0 |
| **4** | 40 | 118 | 6 | 0 | 3 | 18 |
| **5** | 16 | 40 | 0 | 0 | 1 | 11 |
| **6** | 9 | 0 | 0 | 0 | 0 | 9 |

*(Interactive runtime tools such as `BarrierScreen` / Web `/partner` and `StoryStudioScreen` / Web `/studio` operate across `nurturer_2phone` and `1B`/`2B` independently of static text-item counts above.)*

### Dimension 2 — 28-archetype scorecard
**Summary (`28` total):** `built=23` · `partial=5` · `spec=0` · `missing=0`.

### Dimension 3 — Lexical, structural, pragmatic & unit coverage
- **Phase 1 concrete domains (`Together.kt`):** `body_actions` (19), `food_drink` (15), `home_objects` (13), `spatial_numbers` (13), `weather_nature_health` (10), `transport_places` (9), `people_social` (3). Total: **48** drawings + **32** commands + **2** greetings + **16** rescue lines.
- **Missing from `common.txt` (6,000 adult speech forms):** 5 unique Phase 1 words — دروازہ (`leaving`/`door`), پتنگ (`other`), تالی (`clap`), کان (`ear`), ہنسنا (`laugh`). Zero new `L03` spikes added by the 29 new `THINGS` and 18 new `COMMANDS`.
- **Structural flooding (`real.txt` `# form`):** 14 sets plus 7 `# talk` repair sets, 5 `# act` sets (asking, agreeing, refusing, apologising, promising) and 100 `# say` proverbs, couplets and cultural references; **8** `make.txt` procedural routines (`chai`, `nimbu`, `pack`, `morning`, `roti`, `table`, `sabzi`, `kitchen`).
- **Metadata & plot previews (`metadata.txt`):** **394** entries; **47 / 47** stories & tales carry plot previews.
- **Pragmatic strips (`Together.STRIPS` + `strips.txt`):** 57 × 4-panel JPGs (228 files verified non-empty, 0 orphans) plus 57 solo guides to listen to, say and tell.
- **13 thematic units (`course.txt`):** 4 units still have **0 checked clips** (`home`, `friends`, `language`, `farewell`); all 30 `shows.txt` entries are mapped to units.
- **Offline Phase 1–2 book audio:** P1 = **2.55 min**, P2 = **7.00 min** (**9.55 min** combined — below the 15 min offline floor flagged by `L12`).

### Dimension 4 — Hindi–Urdu spectrum (`R0..R4`), script & diglossia parity
- **Register stop totals** *(each multi-stop item counts in every stop it covers)*: `R0=765`, `R1=765`, `R2=835`, `R3=771`, `R4=764`.
- **Watch parity resolved; checked `voices.txt` hole remains (`L02`):** `watch.txt` now has **64** videos (`R0–R1=34`, `R2=64`, `R3–R4=30`); checked `voices.txt` has 7 clips in `R2` and 7 in `R3` (**0** in `R0–R1`, **0** in `R4`).
- **Instructor & immersion UI parity (`L11`):** `teacher.txt`, `teacher_both.txt`, and `teacher_hi.txt` match across all `# section` keys; `hindi.txt` has **0** Arabic-script lines.
- **Diglossia / literary-register alerts (`L07`):** **28** Phase 2–3 `stories.txt` / `tales.txt` items exceed `p90 > 4000` (incl. 7 `bridge.txt` stories and Pratham/Panchatantra tales flagged against the Urdu-news frequency list). Review for spoken vs. literary phrasing when recording human retellings.

### Dimension 5 — Automated anti-pattern lints (`L01`–`L15`) + human review checklist

**Automated lints** (live `v1.35` run: **`error=0`, `warn=40`, `info=0`**; `--lint --strict` exits `0`):

| Rule | Severity | What it enforces | Current repo hits |
| --- | --- | --- | --- |
| `L01_NO_NATIVE_IN_P1` | `error` | Never place unscripted native clips in Phase 1 | 0 |
| `L02_REGISTER_ZERO_HOLE` | `warn` | Flag any content kind missing `R0–R1` or `R3–R4` | 1 (`voices`) |
| `L03_P1_P2_LEXICAL_SPIKE` | `warn` | Flag P1 `Together` words absent from `common.txt` and P2 `survival` phrases `>= 3000` | 6 (5 unique words) |
| `L04_TIMING_COVERAGE` | `error` | Every `books.txt` and `voices.txt` entry must exist in `book-times.txt` / `times.txt` / `pace.txt` | 0 |
| `L05_STRIP_ASSETS_COMPLETE` | `error` | Every `Together.STRIPS` entry has non-empty `-01..04.jpg`; zero orphan JPGs | 0 |
| `L06_EMPTY_ASSET_FILE` | `warn` | Catch 0-byte `.txt` files in `assets/languages/<lang>/` (excluding documented placeholders) | 0 (`video-questions.txt` allowlisted) |
| `L07_DIGLOSSIA_REGISTER_ALERT` | `warn` | Flag Phase 2–3 stories/tales/dialogues with `p90 > 4000` | 28 |
| `L08_PHASE3_SHARED_STORY_GAP` | `info` | Note missing 3A bridge stories & 3B plot-preview metadata | 0 (47/47 previews, 8 bridge stories) |
| `L09_UNIT_CONTENT_HOLES` | `warn` | Flag `course.txt` units missing checked clips or phrases | 4 (`home`, `friends`, `language`, `farewell`) |
| `L10_AGENT_PHASE_DRIFT` | `warn` | Validate `agent/activities.json` phase tags & Rule R7 prompt variety | 0 |
| `L11_INSTRUCTOR_REGISTER_PARITY` | `error` | Equal `# section` keys across `teacher*.txt`; zero Arabic script in `hindi.txt` | 0 |
| `L12_PHASE_CURVE_CLIFF` | `warn` | Flag `<3` `make.txt` routines, `0` P2 dialogues, `<15` min P1–2 offline book audio | 1 (`books.txt` 9.6 min) |
| `L13_P1_NO_HOURS_OR_FLUENCY_PROMISE` | `error` | Scan `teacher*.txt` and `hindi.txt` for Rule P1 hour targets or fluency promises | 0 |
| `L14_SCRIPT_ROMAN_SPLIT` | `error` | Catch mismatched formal Hindi Devanagari paired with Urdu Roman on the same line | 0 |
| `L15_METADATA_COVERAGE` | `error` | Verify `metadata.txt` covers all cataloged content items and story previews | 0 (`394` entries) |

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

**Declarative metadata convention:** Existing repo text files stay backward-compatible without parser churn, and `metadata.txt` (`394` entries) provides unified phase, register, variety, and plot-preview metadata. Future languages pass `--lang <code>`.

**Copy-pasteable CLI commands:**
```bash
# Full 6-dimension live audit (default ur; pass --lang <code> for future languages)
python3 tools/library/ramp_audit.py --full

# Archetype gaps + Phase 1 domain coverage + lints only
python3 tools/library/ramp_audit.py --gaps

# CI/PR gate: exits 1 only on error-severity lints (L01, L04, L05, L11, L13, L14, L15)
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

## 5. Status & remaining operator/human audio items (`v1.35`)

**Completed across Waves 4–8 (autonomous app, web & content milestones):**
- ✅ **Phase 1B–2A ear-first & pairing:** `phonemic_acuity` (PR #215), `photos_pronouns_si` (PR #216), `barrier_info_gap` via QR + Iroh & stateless Web `/partner` (PR #218), `power_tools_rescue` (16 rescue lines, PR #228).
- ✅ **SLA upgrades & curriculum depth:** `Frames`, `Anchors`, `Track`, `Report` weekly lenses (PR #218), tap-any-word playback & 654 phrases (PR #221), `metadata.txt` (`394` entries, 47/47 previews, PR #214 / PR #228).
- ✅ **Phase 2B–3A workflows:** `clarifying_recording_2b` + Web `/studio` (PR #223), `personal_sketches_2c` + Web `/sketches` (PR #224), `procedural_routines` (8 `make.txt` routines, PR #228), `bridge_stories_3a` & `silent_cartoon_3a` (PR #220).
- ✅ **Phase 3A–6 autonomy & real-world scaling:** `scripts_and_reminiscing_3a`, `walk_of_life_tours_4`, `observation_and_holes_4` (`12` `interviews.txt` guides), `phase6_sprints_media_lifestyle` (`Sprints.kt` + Web `/sprints`, PR #227), `+5` Pratham Books tales (`30`), `+14` YouTube CI videos (`64`, resolving `watch.txt` `L02`), `+6` real-world shows (`30`, PR #228).

**Remaining operator / native-speaker audio & expansion items (not blockers to using the full framework):**
1. **Offline audio & unit clips (`L02`, `L09`, `L12`):** Record Hindi-voiced Phase 1 mini-books (`R0–R1`) to raise offline P1–2 audio above 15 min, and record checked native clips for `home`, `friends`, `language`, `farewell`, and `R0–R1`/`R4` ends of `voices.txt`.
2. **Long-term content expansion:** Scale `dirty_dozen` beyond 48 items, author `video-questions.txt` study guides, harvest Project Vaani voices, and native-review the 327 unchecked dictionary entries (`docs/dictionary-ours-review.tsv`) and `L07` stories/tales.
3. **Additional workflow polish:** `Together` Stage 4 expansion queue, live reverse-then-normal role-play recording, and post-clip 5-lens cultural prompts.
