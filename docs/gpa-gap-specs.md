# GPA × ALG Gap Specifications

Implementation-ready specifications for every gap reported by
`python3 tools/library/ramp_audit.py --gaps` (as of `v1.35`: **18 built / 10 partial / 0 spec / 0 missing**, `error=0, warn=40, info=0`).

The whole specification, phase by phase, is in [`docs/spec/`](spec/README.md). This page has
the detail for some of its pieces.

This document complements [`docs/gpa-alg-framework.md`](gpa-alg-framework.md),
[`docs/phase1-phase2-content.md`](phase1-phase2-content.md), and
[`docs/nurturer-pairing.md`](nurturer-pairing.md) by turning each open gap into a
concrete data contract, UI flow, acceptance test, and ownership label
(`code` = autonomous app/web work, `content` = authoring/audio, `operator` = needs
datasets/tokens or native speaker review).

---

## Priority Overview

| Priority | Archetype / Lint | Phase | Current Status | Owner | Target Milestone |
| --- | --- | --- | --- | --- | --- |
| P0 | `phonemic_acuity` | 1B | Built (PR #215, 6 packs / 48 pairs) | `code` + `content` | Wave 5 |
| P0 | `photos_pronouns_si` | 1B | Built (PR #216, 5 sets / 40 items) | `code` + `content` | Wave 5B |
| P0 | `clarifying_recording_2b` | 2B | Built (PR #223, W-S-W + Web `/studio`) | `code` | Wave 6B |
| P1 | `bridge_stories_3a` | 3A | Built (PR #220, 8 stories) | `content` + `code` | Wave 6A |
| P1 | `silent_cartoon_3a` | 3A | Built (PR #220, 7 CC-BY shorts) | `content` + `code` | Wave 6A |
| P1 | `barrier_info_gap` | 1B | Built (PR #218, Iroh live sync + `/partner` QR) | `code` | Wave 5C |
| P1 | `personal_sketches_2c` | 2C | Built (PR #224, 12 prompts + Web `/sketches`) | `code` + `content` | Wave 7A |
| P1 | `scripts_and_reminiscing_3a`, `walk_of_life_tours_4`, `observation_and_holes_4` | 3A–4 | Built (PR #227, 12 `interviews.txt` guides) | `code` + `content` | Wave 7B |
| P1 | Phase 1–2 volume (`L12_PHASE_CURVE_CLIFF`) | 1A–2C | Partial (9.6 min offline book audio; `make.txt` & `dialogues.txt` resolved in Wave 8) | `content` + `operator` | Ongoing |
| P2 | Phase 3B plot previews (`L08`) | 3B | Built (PR #214 / PR #228 — 47/47) | `code` + `content` | PR #214 / Wave 8 |
| P2 | `phase6_sprints_media_lifestyle` | 6 | Built (PR #227, `Sprints.kt` + Web `/sprints`) | `code` | Wave 7B |
| P3 | Audio/lexicon lints (`L02`, `L03`, `L07`, `L09`) | 1A–5 | Warn (`40`, incl. 1 `L02`, 6 `L03`, 28 `L07`, 4 `L09`, 1 `L12`) | `operator` + `content` | Ongoing |

---

## 1. Missing Phase 1–3A Core Archetypes

### 1.1 `phonemic_acuity` — Daily 10-min Phonemic Acuity Suite (Phase 1B)

**Goal:** Train the learner's ear on the exact Hindustani/Urdu phonemic contrasts
that English speakers miss before relying on spelling.

**Target Contrasts (pack order):**
1. **Retroflex vs. dental stops:** `ट/ت` vs. `त/ٹ`, `ड/ڈ` vs. `द/د`, `ण/ن` vs. `न/ن` (e.g. `टाना/ताना`, `डाल/दाल`).
2. **Unaspirated vs. aspirated voiceless stops:** `क/ک` vs. `ख/کھ`, `प/پ` vs. `फ/پھ`, `त/ت` vs. `थ/تھ`, `ट/ٹ` vs. `ठ/ٹھ`, `च/چ` vs. `छ/چھ`.
3. **Unaspirated vs. aspirated voiced stops & breathy voice:** `ग/گ` vs. `घ/گھ`, `ब/ب` vs. `भ/بھ`, `द/د` vs. `ध/دھ`, `ड/ڈ` vs. `ढ/ڈھ`, `ज/ج` vs. `झ/جھ`.
4. **Oral vs. nasalized vowels:** `हैं/ہیں` vs. `है/ہے`, `साँस` vs. `सास`, `काँटा` vs. `काटा`.
5. **Urdu/register contrasts (R2–R4 only):** `क़/ق` vs. `क/ک`, `ख़/خ` vs. `ख/کھ`, `ग़/غ` vs. `ग/گ`, `ज़/ز` vs. `ज/ج`, `फ़/ف` vs. `फ/پھ`.
6. **Geminate (double) vs. single consonants & vowel length:** `पता` vs. `पत्ता`, `दिन` vs. `दीन`, `कम` vs. `काम`.

**Data Format:** `app/src/main/assets/languages/ur/phonemes.txt`
```text
# contrast_id | Title | min_register..max_register | phase
retro_dental | Retroflex vs. dental | 0..4 | 1
= टाल | ٹال | taal | डाल | ڈال | daal | त/ट pair
```
*(Optional per-pair audio override: `voices/ph-<contrast_id>-<n>.ogg`; fallback is TTS in `Sound.kt` / Web Speech.)*

**Four Mini-Modes (shared `core/src/commonMain/kotlin/app/guftagu/Phonemes.kt`):**
1. **Hear the Difference (AB / ABX):** Play 2 or 3 minimal-pair tokens; learner taps *Same* / *Different* or *Matches A* / *Matches B*. No text shown until after answering.
2. **Sort into Columns:** 2 labeled buckets (e.g. `ت (soft teeth)` vs. `ٹ (curled tongue)` or `By ear` icon-only in `listenOnly`). Learner hears 8 items and drags/taps into the right column.
3. **Spot That Sound:** Given a short everyday sentence, tap whenever the target sound occurs (counts hits/misses).
4. **Ear → Script (optional, Phase 2+):** After 80% accuracy on modes 1–2, unlock spelling choice between the two written forms.

**Scoring & Scheduling:**
- Stored in `Store.finished["phonemes:<contrast_id>"]` and accuracy map `Store.phonemeScore` (kept optional/backwards-compatible in `docs/backup-format.md`).
- Session cap: 10 minutes / 12 items; surfaces on **Today** for Phase 1B–2A learners before reading lessons.

**Acceptance Criteria:**
- Zero Latin text in `No English` mode.
- At least **6 contrast packs** × **8 minimal pairs** = **48 pairs** with verified Devanagari/Urdu/Roman alignment (`L14` clean).
- Pure Kotlin unit tests in `core/src/commonTest/` covering shuffle fairness, ABX grading, and register filtering (R0–R1 skips `q/kh/gh` unless enabled).

---

### 1.2 `photos_pronouns_si` — Photos of Us in Action & Structured Input (Phase 1B)

**Goal:** Build comprehension of **who is doing what to whom**, **negation**,
**tense/aspect**, and **spatial/postposition relations** purely from audio +
pictures—no grammar tables required.

**Data Format:** `app/src/main/assets/languages/ur/structured_input.txt`
```text
# set_id | Title | category (pronoun|negation|spatial|postposition|question|ifthen) | register | phase
pronoun_actions | Who is doing it? | pronoun | 0..4 | 1
= ur | hi | ro | en | image_id | distractor_ids
```

**Five Required Sets (Phase 1B–2A):**
1. **`pronoun_actions`:** `मैं / तुम / आप / वह / वे` + pro-drop verb endings (e.g. `खा रहा है` vs. `खा रही है` vs. `खा रहे हैं`).
2. **`negation_pairs`:** `पी रहा है` vs. `नहीं पी रहा है`; `दरवाज़ा खुला है` vs. `बंद है`.
3. **`to_from_spatial`:** `मेज़ पर / के नीचे / के पास / के अंदर` and `घर से / घर की ओर`.
4. **`question_words`:** `कहाँ / कौन / कब / क्या / कैसे` matched against 4 visual scene tiles.
5. **`ifthen_choices`:** Simple conditional instructions (*"If it's raining, tap the umbrella; otherwise tap the sun"*).

**UI Contract (Android + Web):**
- Shared state machine `StructuredInput.kt` in `:core` returning rounds with `{ promptLine, targetTileId, choices[4], category }`.
- Strictly **comprehension-first**: audio plays immediately; no text until revealed or after answering.
- Works both **solo** and in **Together** mode (helper reads the prompt aloud and taps whether the learner pointed correctly).

**Acceptance Criteria:**
- At least **5 sets × 8 items = 40 items**, art mapped in `Art.kt` or `strips/`/`si/`.
- `Curriculum.kt` places sets in Phase `1..2`, register `0..4`.
- Tested in `:core` and Web Playwright with `No English` clean.

---

### 1.3 `bridge_stories_3a` — Universally Known Bridge Stories (Phase 3A)

**Goal:** Reduce cognitive load when moving from picture-bound Phase 2 to
audio-first Phase 3 by using plots the learner **already knows in their first
language**.

**Content Plan (`8 stories`, ~150–350 words each, dual-register R0–R1 and R2–R4 where wording diverges):**
1. The Tortoise and the Hare (`कछुआ और खरगोश` / `کچھوا اور خرگوش`)
2. The Boy Who Cried Wolf
3. The Lion and the Mouse
4. The Fox and the Grapes
5. The Crow and the Pitcher
6. Goldilocks and the Three Bears
7. The Ant and the Grasshopper
8. Cinderella (short spoken retelling)

**Data Format:** Add optional `bridge: true` and `preview:` block to story
headers in `tales.txt` (or a dedicated `bridge.txt`), plus **optional** bundled
human narration (`voices/bridge-<id>.ogg`).
```text
# bridge_lion_mouse | The lion and the mouse | شیر اور چوہا | bridge | 0..4 | 3
~ A tiny mouse saves a trapped lion by chewing through a hunter's net.
```

**UX:**
- Before the first listen, show a 2-sentence plot reminder (`preview:`) in the
  learner's app language (`en` / `hi` / `ur`).
- Audio plays straight through without pausing; comprehension questions only ask
  about plot twists/details after listening.

**Acceptance Criteria:**
- 8 universally known stories with aligned `ur | hi | ro | en` lines.
- `ramp_audit.py` counts `bridge_stories_3a` from actual file content (removes `L08` info gap for `bridge_stories_3a`).

---

### 1.4 `silent_cartoon_3a` — Wordless Short-Video Live Narration (Phase 3A)

**Goal:** Pair short silent/wordless animated videos with live nurturer
narration (or self-recording) and an information-gap retell.

**Data Format:** `app/src/main/assets/languages/ur/silent_videos.txt`
```text
# id | Title | youtube_id | duration_s | cue_timestamps (comma-separated sec)
```
*(Uses the existing privacy-preserving YouTube embed rules from `YouTube.kt`: nothing loads until the learner taps.)*

**Workflow (Solo + Nurturer):**
1. **Watch silently** (or with muted audio) to understand the action arc.
2. **Nurturer live narration** (Together / 2-phone): Nurturer narrates into a local recording while watching; playback beats align loosely to `cue_timestamps`.
3. **Retell info-gap:** Learner retells the clip in 30–90 seconds using the existing `recorder` component, then compares against the nurturer's take.

**Acceptance Criteria:**
- At least **6 curated wordless short clips** verified embeddable & CC/public-YouTube-safe.
- Reuses `YouTube.kt` consent screen and `recorder` with zero network upload of learner/nurturer audio.

---

## 2. Spec-Only Nurturer Workflows (`docs/nurturer-pairing.md`)

### 2.1 `barrier_info_gap` — Two-Phone Barrier Information-Gap Games (Phase 1B)

**Dual-Tier Architecture:**
- **Primary (2 Android phones):** Live bidirectional sync and live voice hints over native **Iroh QUIC** (`guftagu/nurturer/1`, `BarrierStart` / `BarrierPick` / `BarrierRound` + `PanelRecording` in `PairProtocol.kt` / `IrohTransport.kt`).
- **Zero-install browser fallback (iPhone / desktop helpers):** Stateless RFC 3986 `#hash` Web companion at `/partner#g=<game>&s=<seed>&r=<helper|learner|peerA|peerB>&l=<hi|ur>&e=<0|1>&n=<round>`. Because URL fragments are never sent in HTTP requests, zero helper metadata touches server logs. Includes a deterministic **round-check badge** (`1 · आम / ۱ · آم`, advancing via `seed + round * 7919`), user-gesture audio unlock (`▶ सुनिए / سنیے` with `hi-IN` fallback when `ur-*` is absent on iOS Safari), and a **1-phone Pass-the-Phone** toggle.

**Three Games (Asymmetric Helper + Symmetric Two-Way Peer 50/50):**
1. **Sixteen pictures, secret path (`grid16`):** 16 shuffled `Together.THINGS` tiles in a 4×4 grid; partner describes a 4-tile path in order.
2. **Two stalls in the bazaar (`bazaar`):** 4 food/market items with rupee prices across Stall A and Stall B; compare prices aloud to pick the cheaper stall.
3. **At the railway station (`train`):** 3 city trains with platform numbers (1–6) and departure times; ask partner for missing platform numbers.

**Three More (P1-18), made from `halves.txt` and the boards of `places.txt` by `Halves.kt`:**
4. **What goes where (`place`):** four things in a room, a market or a town; the other side puts them there.
5. **Draw what you hear (`draw`):** one side describes a drawing of four things, the other draws it, is told what to change, and compares. Between two paired phones the drawing travels as a `BarrierPick`.
6. **Find the three differences (`differ`):** each side has its own picture of one board; a colour, a thing and a gap differ.

**State Model:** `core/src/commonMain/kotlin/app/guftagu/Barrier.kt`
- Deterministic seed exchanged in either Iroh `BarrierStart` or `#hash` fragment so both screens render the exact same board with zero image bytes transferred.
- Supports both **one-way Helper/Learner** and **two-way symmetric `peerA` / `peerB`** (50/50 complementary known/missing slots).
- Completion records `store.finish("barrier:<game>")` and `store.finish(TOGETHER)`.

---

### 2.2 `clarifying_recording_2b` — 1-Tap *Clarifying the Recording* & Word-Sentence-Word (Phase 2B) — Built (Wave 6B)

**Goal:** Turn any raw nurturer audio recording into comprehensible,
lexicon-linked Phase 2B study material **locally on device**.

**Implemented:**
- `WordClarification` persisted on `PrivateStory.clarifications` and stored under `noBackupFilesDir/nurturer/stories/<id>/clarifications/` (`AndroidPrivateLibrary.kt`).
- Sent peer-to-peer after `STORY_ACK` via Iroh `CLARIFICATION_CLIP` frames (`PairProtocol.kt`, `IrohTransport.kt`).
- Recorded, previewed, and deleted inside `StoryStudioScreen.kt`, and played inline from `●` dot chips on private recordings in `ClipScreen.kt` (with `"Clarify a word"` opening `studio:edit:<id>`).
- Web `/studio` (`web/src/studio.js`) stores private recordings and W-S-W clarification blobs strictly locally in IndexedDB (`guftagu-private-studio`) with zero network uploads.

**Flow:**
1. After a nurturer records a 30–120s story or explanation (`VoiceNote`), they tap **Clarify this recording**.
2. App steps through each detected pause/segment (`segments[]`):
   - Play segment.
   - Nurturer taps a **hard word** (or Learner taps it later while listening).
   - Nurturer records a 5–10s **Word → Self-Clarifying Sentence → Word** clip (e.g. *"चाबी — घर का दरवाज़ा खोलने वाली चीज़ — चाबी"*).
3. Segments + W-S-W attachments stay **strictly local** (never uploaded to any server; excluded from cloud backups unless user explicitly exports a local archive).

**Storage:**
- Extension on local recording metadata JSON: `clarifications: [{ word, startMs, endMs, audioFile }]`.
- In the listening library, words with an attached clarification show a subtle dot; tapping plays the local W-S-W audio inline.

---

### 2.3 `personal_sketches_2c` — Sketch-Anchored Personal Life Stories (Phase 2C) — Built (Wave 7A)

**Goal:** Help a nurturer tell a real, memorable personal story using simple
hand-drawn anchors instead of reading from a script.

**Implemented:**
- `life_prompts.txt` (12 Phase 2C mini-life-story prompts + cues) and `prompt:*` metadata entries.
- `Sketches.kt` (`SketchData` JSON codec, `visibleStrokesAt`, `activePinAt`, `MAP_TEMPLATES`), `PrivateStory.sketch`, `PrivateLibrary.saveSketch`, and Iroh `SKETCH_BUNDLE` transport.
- Android `SketchScreen.kt` (live drawing, 4/6 story frames, setting map with timestamped pins, synced playback in `ClipScreen.kt`, entry cards in `Library.kt` and zero-English `NurturerScreen.kt`).
- Web `/sketches` (`web/src/sketches.js`) with local-only IndexedDB persistence (`guftagu-private-sketches`), synced `<audio>` playback, and zero network uploads.

**Three Sketch Modes:**
1. **Draw-as-you-go:** Blank canvas (pen + undo + clear, 3 stroke colors) paired with audio recording; stroke timestamps play back synced to the story audio.
2. **Pre-drawn 4–6 frames:** Simple numbered story boxes (like comic panels); nurturer draws one quick stick-figure frame per scene beat, then records.
3. **Setting map:** Simple top-down layout (home/village/route) with labeled pins; nurturer taps pins as they mention places during recording.

**Prompt Deck:** 12 Phase 2 mini-life-story prompts stored in `life_prompts.txt`
(e.g., *a childhood festival*, *learning to ride a bicycle*, *first train trip*,
*a favorite neighbor*, *a sudden monsoon*).

---

## 3. Phase 1–2 Volume Cliff (`L12_PHASE_CURVE_CLIFF`)

Current bundled offline Phase 1–2 picture-book audio is **9.6 min** (audit target: **≥ 15 min**).

**Concrete Targets (Wave 8 progress):**
- **Hindi-voiced Phase 1 books (`#191`):** Record/bundle `voices/book-{read,count,fire,tall,croc}-hi.ogg` so R0–R1 learners hear natural everyday Hindi matching `Leaf.hiLine` (removes fallback to TTS on variant leaves).
- **Scale `Together.THINGS`:** 19 → **48** (**done in Wave 8**, 29 new vector drawings in `art.txt`).
- **Scale `Together.COMMANDS`:** 14 → **32** (**done in Wave 8**, including negative commands and two-step sequences); `Together.RESCUE` 4 → **16**.
- **Scale `STRIPS` / `strips.txt`:** 12 → **24** → **36** South-Asia-native 4-panel everyday situations (doctor's queue, train platform, wedding greeting, tailor, vegetable cart, gas cylinder delivery, exam day, cricket gully).
- **Scale `make.txt`:** 4 → **8** procedural routines (`roti`, `table`, `sabzi`, `kitchen` — **done in Wave 8**).
- **Real-world expansion (Wave 8):** `tales.txt` 25 → **30** (+5 CC BY 4.0 Pratham Books), `watch.txt` 50 → **64** (+6 Hindi, +8 Urdu verified IDs), `shows.txt` 24 → **30** (+3 Hindi, +3 Urdu/Pakistani).
- **Dual-voice graded P2 stories:** Add 12 short (150–300 word) stories with `load <= 1200` and R0–R1 + R2–R4 variants.

---

## 4. Phase 3B Plot Previews & Phase 6 Needs-Driven Sprints

### 4.1 Phase 3B Plot Previews (`L08_PHASE3_SHARED_STORY_GAP`)
- Add optional `preview: <1-2 sentence gist>` line to all 37 Phase 3B stories/tales in `stories.txt` and `tales.txt`.
- Show a collapsible **"Before you listen (the gist)"** card on the pre-listen screen in Android and Web so unfamiliar local stories behave like GPA *shared stories*.
- Update `ramp_audit.py` so `L08` clears each item that includes a non-empty `preview`.

### 4.2 Phase 6 Needs Matrix & Stage A→B Sprints — Built (Wave 7B)
- **Since then:** the two stages to tick off gave way to `Weeks.kt` (P6-03), whose steps open the activities themselves.
- **Implemented:** `Sprints.kt` (`SprintDomain`, `DomainRating`, `SprintState`, `Sprints`), `Store.sprint` (backwards-compatible optional JSON key in `export()`/`load()`/`merge()`), `SprintScreen.kt`, Web `/sprints`, plus Phase 3A–4 `interviews.txt` (12 structured guides), `Interviews.kt`, `InterviewScreen.kt`, and Web `/interviews`.
- **Needs Matrix ("What do you need most?"):** Simple interactive card rating 6–10 real-life domains (work meetings, healthcare, family banter, literature, news, bureaucracy, humor) on:
  - `Frequency` (1–5)
  - `Importance` (1–5)
  - `Current skill` (1–5)
  - Priority score = `Frequency + Importance - Skill`
- **Stage A → B Sprint Tracker:** Pick top 1 domain for a 2-week sprint:
  - *Stage A (Input):* Collect 3 real recordings/YouTube clips + 1 native debrief into the sprint list.
  - *Stage B (Output & Feedback):* Record 2 retells (`Telling.kt`) and note recurring gaps.
- **Phase un-6 / 100-waking-hours check-in:** Optional self-reflection card in Settings/Progress prompting the learner to log an immersion goal and re-check comfort every 90 days.

---

## 5. Audio & Lexicon Lints (`warn=31`)

| Lint | Current Count | Remediation |
| --- | --- | --- |
| `L02_REGISTER_ZERO_HOLE` | 1 (`voices`: 7 R3–R4, 0 R0–R1) | Harvest & check Hindi/lingua-franca clips (Mumbai/Delhi/Jaipur) from Project Vaani (`#196`, needs `HF_TOKEN`). |
| `L03_P1_P2_LEXICAL_SPIKE` | 6 (`دروازہ`, `پتنگ`, `تالی`, `کان`, `ہنسنا`) | Confirm whether these words belong in `common.txt` frequency table or swap rare drawings for top-500 items. |
| `L07_DIGLOSSIA_REGISTER_ALERT` | 19 P2–P3 stories/tales (`p90 > 4000`) | Review whether literary words should be glossed in `urdu.txt`/`hindi.txt`, simplified, or promoted from P2→P3 / P3→P4. |
| `L09_UNIT_CONTENT_HOLES` | 4 units (`home`, `friends`, `language`, `farewell`) | Add ≥ 1 checked `voices.txt` clip to each of those 4 units. |
| `L12_PHASE_CURVE_CLIFF` | 1 (`9.6 min < 15 min`) | Add Hindi-voiced Phase 1 book audio + 2–3 new mini-books. |

---

## 6. SLA Synthesis Refinements & Tight Loops (Wave 5C)

### 6.1 Dual-Cadence Spacing (`Track.kt`, `Store.kt`, `Telling.kt`, `Guide.kt`)
- **Three-tier retirement for *Words that shrink away*:** `easy:<id>` (+21 days) → `easy2:<id>` (+45 days) → `easy3:<id>` (+120 days rolling maintenance), stored inside existing `Store.finished` for full backup backwards-compatibility.
- **Distinct-speaker generalization:** On resurfacing, `Track.fill` routes through `Examples.elsewhere` (`clip.id != kept.clip`) first, setting `sameSpeakerFallback = true` only when no second speaker exists. Tapping `"Show the word"` or `"Put it back"` clears all three tiers and returns the word to active rotation.
- **Short-lag fluency retells:** `Telling.again` prioritizes unrepeated tellings within 1–3 days before falling back to 4–7 days, weighted `5.2f` (vs `4.2f`) in `Guide.kt`.

### 6.2 Construction Frame Proceduralization (Phase 3+ Only)
- **Strict ALG Phase 1–2 gate:** Declarative notices and contrast checks never appear in Phases 1–2 (`StructuredInput.kt` remains purely referential).
- **`Frames.kt` and `frames.txt` (8 Hindustani frames):** `ne`, `need`, `can`, `do`, `used`, `if`, `you`, `hum`, each with **4 meaning-forced audio-first discrimination items** (no textbook fill-in-the-blank clozes).
- **Diagnostic breakdown:** Adds `Stop.FRAME` (*"How the sentence was put"*) in `ClipScreen` (`What stopped you?`), marks `need-frame:<id>` for a `+1.2f` Today boost on `Act.REAL`, and renders a collapsible `"Why this form?"` card on Stage 5 for Phase 3+ learners.
- **Interleaved contrast in `FormScreen`:** After 10 flooded audio lines, plays 4 mixed audio-first meaning/intent contrast cards before free speaking.

### 6.3 Phase-Gated Rotating Weekly Speaking Lenses & Web Report Parity
- **Rule R8 phase gating:** `Report.lensFor` assigns `SURVIVAL_AND_GENDER` to Phase 1–2 learners with no past-transitive `ne` in their transcript; Phase 3+ rotates weekly through `ERGATIVE_AGREEMENT`, `POSTPOSITIONS_OBLIQUE`, `ASPECT_VECTORS`, and `POLITENESS_FLOW`.
- **Meaning-first override:** Instructs external assistants to fix meaning-breaking errors before applying the weekly lens.
- **Zero-BYOK privacy boundary:** Web `/speaking` adds a zero-network feedback prompt generator drawer with lens chips and links to the zero-login `hindustani-sla-mcp` bridge (`agent/README.md`). Voice recordings never leave the device.

### 6.4 Multi-Token `"Key words first"` & Bone-Aligned Dual-Script Bridging
- **`Anchors.kt` (Stage 2 & Stage 5 only, never Stage 0):** Bundles `[content noun + postposition/clitic]` (`के बाहर`, `के बाद`, `को`, `से`) and `[negation? + verb + light vector]` (`नहीं आया`, `लिख दिया`) into contiguous spans cut via `Follow.cut` consonant-bone DP alignment (zero English).
- **1.8s `Devanagari ↔ Nastaliq` tap-flash:** When reading a single Indic script inside real speech (`LocalSaid` active), tapping a word flashes its bone-aligned twin-script spelling for 1.8s and replays that word's audio slice.

### 6.5 Iroh Transport Roadmap (`guftagu/nurturer/1`)
- Reuses `IrohTransport.kt` and `PairProtocol.kt` beyond Wave 5C barrier sync to transfer:
  - **Wave 6A:** Silent-cartoon helper narrations (`silent_cartoon_3a`).
  - **Wave 6B:** Private stories bundled with W-S-W word clarification clips (`clarifying_recording_2b`).
  - **Wave 7A:** Sketch stroke timelines + synced audio (`personal_sketches_2c`).

---

## Verification Checklist for Every Gap PR

- `python3 tools/library/ramp_audit.py --lint --strict` → `error=0`
- `/opt/pipx/bin/pytest -q tools/library/test_*.py` (skipping `numpy`/`mcp`-only tests locally if absent; CI runs all)
- `gradle :core:jvmTest :ui:jvmTest :core:compileProductionExecutableKotlinJs :app:testDebugUnitTest`
- `node web/build.mjs --few` + Playwright suite with zero Latin leakage in `No English` mode
- Update the matching entry's `status` / `built_in` in `tools/library/ramp_audit.py` so the audit reflects real shipped progress.
