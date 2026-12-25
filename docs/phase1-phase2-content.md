# GPA & ALG Phase 1 and Phase 2 content spec & roadmap

**Status:** Draft content spec & roadmap — covers solo and nurturer-led learning across all five Hindi–Urdu spectrum stops (`0..4`).

Related specs: [GPA × ALG framework & audit](gpa-alg-framework.md) · [Curriculum ramp](curriculum-ramp.md) · [Practise with someone](practise-with-someone.md) · [Nurturer pairing & private life stories](nurturer-pairing.md) · [Visual Lexicon spec](visual-lexicon-spec.md) · [Multi-language expansion](multi-language.md).

This document audits what Guftagu currently ships for **Phase 1 (*Here and now*)** and **Phase 2 (*Building stories*)**, defines the complete solo and nurturer-led activity sets needed for both phases, and sequences content production into five practical milestones.

---

## 1. Current Phase 1 & Phase 2 audit (verified baseline)

Measured with `tools/library/ramp_audit.py`, `books.txt`, `watch.txt`, `make.txt`, and `Together.kt`:

| Phase | Mode | What ships today | Key gaps |
| --- | --- | --- | --- |
| **Phase 1** (*Here and now*, ~0–600 understood words) | **Solo** | • **17** YouTube CI videos (`watch.txt` level 1, Hindi-only; **0** for spectrum `R3–R4`)<br>• **5** African Storybook picture books (`read`, `count`, `fire`, `tall`, `croc`, ~2.5 min total audio, Urdu-voiced only)<br>• **0** solo pointing or TPR comprehension games | • No solo Dirty Dozen / picture-pointing games<br>• No solo audio-guided TPR<br>• **0** Urdu-register beginner CI videos<br>• No South-Asia-native mini-books with dual Hindi/Urdu audio |
| **Phase 1** | **With a nurturer** | • **19** drawings (`Together.THINGS`)<br>• **14** commands (`Together.COMMANDS`)<br>• **8** picture scenes (`Together.SCENES`)<br>• **4** rescue phrases (`Together.RESCUE`) & **2** greetings (`HELLOS`)<br>• 1-phone only | • Fixed tiny pool (no progressive packs or attribute/spatial layering)<br>• No tabletop/map scene boards<br>• No end-of-session recap recording saved to the learner's library |
| **Phase 2** (*Building stories*, ~600–1,400 understood words) | **Solo** | • **11** YouTube CI videos (`watch.txt` level 2, Hindi-only; **0** for spectrum `R3–R4`)<br>• **6** longer African Storybook books (`tom`, `fruit`, `tingi`, `goat`, `wax`, `hippo`, Urdu-voiced)<br>• **1** procedural routine (`make:chai`)<br>• **1** checked voice clip (`order`, 7.9 s, `load=1187`, `reg=2`)<br>• **8** Panchatantra fables<br>• **53** phrases (incl. 32-phrase `survival` deck `e01`–`e32`) | • **0** Urdu-register level-2 CI videos<br>• Existing 12 `strips/*.jpg` have no solo listening/sequencing mode<br>• Only 1 `make.txt` routine<br>• No Spot-the-Difference listening puzzles<br>• Big jump from picture books to real `voices.txt` clips |
| **Phase 2** | **With a nurturer** | • **6** wordless picture-book tellings (`croc`, `read`, `tall`, `fruit`, `tom`, `hippo`)<br>• **8** single-cover old tales (`kachhua`–`oont`)<br>• **12** four-panel `"Everyday situations"` strips (`strips/*.jpg`)<br>• Optional on-device cache recording | • Only 12 everyday strips (want 36 across daily life)<br>• No 6–8 panel connected story arcs<br>• No 2-phone information-gap / Spot-the-Difference<br>• No structured retell / mini-life-story capture into **Personal recordings** |

### The four core gaps
1. **Zero solo Phase 1 visual comprehension games:** A beginner without a helper right now can only watch YouTube links or listen to 5 short African Storybook books.
2. **Register & cultural imbalance:** All 28 `watch.txt` videos are Hindi-leaning (`R0–R2`, zero for `R3–R4`), while all 11 `books.txt` audio tracks are Urdu-voiced and adapted from African Storybook rather than South Asian everyday life.
3. **Under-leveraged existing assets:** The 12 original 4-panel `strips/*.jpg` and `make.txt` format already exist, yet neither offers a solo listening/sequencing path for Phase 2.
4. **Missing GPA Phase 1–2 nurturer staples:** Progressive Dirty Dozen packs, spatial tabletop boards, end-of-session recap recordings, 36-strip Lexicarry breadth, 6–8 panel stories, and 2-phone Spot-the-Difference.

---

## 2. Pedagogical principles (ALG + GPA alignment)

All Phase 1 and Phase 2 content follows Guftagu's product rules in [approaches.md](approaches.md):
- **One new demand at a time (`R1`):** Introduce concrete sound + meaning before scripts, and combine known nouns with known adjectives/prepositions rather than dumping both at once.
- **Text hidden on first listen (`R2`):** Solo comprehension tasks play audio with images only; scripts and `WordPage` lookups open after listening or on request.
- **Understanding before speaking (`R3`) & never forced (`R4`):** Every Phase 1 and Phase 2 activity — solo and nurturer-led — ships a first-class **`listenOnly` (ALG input-only)** path with zero forced production, while keeping the Library open.
- **No hour targets or fluency promises (`P1`, `P6`):** Track qualitative milestones (packs met, stories heard, everyday situations walked through), never hour countdowns.
- **Five-stop spectrum parity (`0..4`):** Core Phase 1–2 speech uses natural everyday Hindustani shared across India and Pakistan, voiced in dual registers (Hindi-leaning `0–1` / neutral `2` and Urdu-leaning `3–4`) — avoiding both stiff Sanskritized Hindi and stiff literary Urdu.
- **Solo ↔ Nurturer loop:** Nurturer sessions produce personal audio recaps and story retellings via [nurturer pairing](nurturer-pairing.md) (offline `sherpa-onnx` + `ScriptLink` + `Dictionary`) that land directly in the learner's **Personal recordings** and hands-free `Shelf` for repeated solo listening.

### 2.1 Practitioner takeaways from Launch India (`https://www.launchin.in/resources`)

- **Window of tolerance (~8–10 new/review words per hour):** keep Phase 1–2 sessions low-stress and playful; plan an Emotion Wheel visual pack for feelings vocabulary.
- **9 target-language meaning-negotiation tactics (no English):** act it out, point to picture, same-context example, different-context example, personal-to-learner example, opposite word, learner sample sentence, hold off English, park for end-of-session debrief — directly usable as Nurturer tip cards in `TogetherScreen` / `PairedTogetherScreen`.
- **Phase 2B Input→Output Grammar Workshops (5 themes):** nouns/pronouns/adjectives, verbs, sentence structure, colloquialisms, numbers/dates — hear many natural examples first, then produce with immediate Nurturer recast, then notice back in stories.
- **100%-comprehensible re-listening + Phase 4–5 Record-for-Feedback:** re-listening to old fully-understood Phase 1–2 recaps ("let them wash over you") directly motivates M1.4 recap recordings into Personal recordings + `Shelf`.

---

## 3. Phase 1 — *Here and now* (GPA 1A–1B · ALG Superbeginner)

*Target feel: ~0–600 understood words anchored strictly to things you can see, touch, or do.*

### 3.1 Shared lexical spine: 12 progressive "Dirty Dozen" visual packs (~360–450 items)

Both solo and nurturer activities pull from the same 12 wordless icon/illustration packs (~30–35 concrete items per pack), introduced in order and mixed with earlier items for massed comprehension:

| # | Pack | ~Items | Core concrete focus |
| --- | --- | --- | --- |
| 1 | First 12 everyday anchors | 30 | Water, tea, food, house, door, book, phone, bag, money, key, cup, spoon |
| 2 | Body & basic actions | 35 | Head, hand, eye, ear, nose, mouth, foot; sit, stand, look, clap, laugh, open, close |
| 3 | Family & people | 30 | Mother, father, sister, brother, grandparents, child, friend, teacher, shopkeeper, doctor |
| 4 | Food & kitchen | 38 | Roti, rice, dal, fruit, mango, banana, milk, sugar, salt, onion, potato, pot, stove, plate |
| 5 | Home & rooms | 35 | Room, bed, chair, table, fan, light, window, floor, wall, bathroom, soap, towel, broom |
| 6 | Numbers, colors & sizes | 36 | 1–20, big/small, long/short, hot/cold, clean/dirty, full/empty, common colors |
| 7 | Street, market & transport | 35 | Auto, bus, train, bike, car, road, shop, bazaar, pharmacy, ticket, corner, bridge |
| 8 | Nature, weather & animals | 35 | Sun, moon, cloud, rain, wind, tree, flower, river, mountain; dog, cat, cow, goat, bird, fish |
| 9 | Spatial relations & containers | 30 | On, in, under, above, beside, behind, in front of, inside/outside, near/far, between |
| 10 | Time, daily routine & feelings | 32 | Morning, afternoon, evening, night, today/tomorrow/yesterday, hungry, thirsty, sleepy, happy, worried |
| 11 | Power verbs & everyday tools | 35 | Give, take, bring, put, wash, cut, pour, wait, go, come, run, stop, buy, hold + action art |
| 12 | Social glue & rescue phrases | 24 | Greetings, thanks, sorry, please, "say it again", "slower", "what is this?", "I don't know" |

### 3.2 Sub-phase 1A (*Silent Here-and-Now* · pure comprehension)

*Goal: ~300+ concrete understood words via listening, pointing, and physical action with ear-before-eye purity (`noReading` default when `listenOnly = true`).*

| Activity | Format & mode | Target volume & craft rules |
| --- | --- | --- |
| **A. Solo "Look & Listen" (`PointScreen`)** | Solo input (`dirty_dozen`) using the 12 progressive packs. Play audio with pictures only (no text first); tap among 4–6 pictures; Packs 6 & 9 unlock multi-word commands. | 12 packs (~360–450 items), dual Hindi/Urdu audio; updates `Store.words` (`Lexicon`) |
| **B. Audio-guided TPR ("Listen & Do")** | Solo input (`tpr_listen_do`). Real-voice physical command sequences with optional icon hint and adjustable pause. | 4 routines (body/movement, room objects, kitchen props, getting ready) + negative/temporal commands (*before/after/while*) & next-day verb refresh |
| **C. South-Asia-native mini-books** | Solo input (`visual_ci_input`). 8–10 illustrated pages, ~40–90 words each, heavy repetition, dual Hindi & Urdu voices + `Times`. | 10–12 mini-books (*A Cup of Chai*, *Where Are My Keys?*, *Rain on the Roof*, *Counting Mangoes*, *At Nani's House*, *Going by Auto*, etc.) |
| **D. Beginner CI videos (`watch.txt` L1)** | Solo input (`visual_ci_input`). Urdu / Pakistani & North Indian Hindustani CI videos closing the `R3–R4` zero-video gap. | +15–20 videos (matching the 17 Hindi-leaning ones) |
| **E. Nurturer Rough-and-Ready Dozen & Talking Picture Dictionary** | 1-phone / 2-phone (`dirty_dozen`). Exact **2-then-+1 cadence** (introduce 2 items, mix unpredictably, add +1 once comfortable, delayed individual nomination). End with 1–2 min audio sample + cumulative sequential **Talking Picture Dictionary** numbering saved into **Personal recordings**. | Scales `Together.THINGS` / `COMMANDS` from 19/14 to ~360–450 items across the 12 packs |

### 3.3 Sub-phase 1B (*Constrained Interaction* · ear tuning & info-gap)

*Goal: ~800–1,000+ understood words while introducing optional two-way interaction, daily sound discrimination, and barrier games.*

| Activity | Format & mode | What's new over today |
| --- | --- | --- |
| **A. Power tools, greetings & rescue phrases** | 1-phone / solo (`power_tools_rescue`). Expand `Together.RESCUE` (4) and `HELLOS` (2) with learner-steering expressions (*"what happened?"*, *"what is this for?"*, *"how do you say…?"*) in friendly register. | Gives learners control without falling back to English |
| **B. Daily 10-min Phonemic Acuity Suite** | Solo / 1-phone (`phonemic_acuity`). *Hear the Difference* (minimal pairs: retroflex/dental, aspirated/unaspirated, nasalization), *Sort into Columns*, *Spot That Sound*, and optional *Ear→Script Dictation* (only after sound discrimination works). | New dedicated ear-tuning habit for Hindi–Urdu sound contrasts |
| **C. Photos of Us in Action & Structured Input** | Solo / 1-phone / 2-phone (`photos_pronouns_si`). Action photos covering pronouns & pro-drop, plus Structured Input grammar games (True/False negation, spatial *to/from* without redundant verbs, Map Matrix, Question-Word Matrix, *if/then*, *can/can't/because*, simple relative clauses). | Replaces premature grammar explanations with meaning-forced input |
| **D. 2-Phone Barrier Information-Gap Games** | 2-phone paired via QR + `iroh` (`barrier_info_gap`, [nurturer-pairing.md](nurturer-pairing.md)). **16 Pictures (4×4 grid)**, **Town/Room placement** on 4 wordless South Asian boards (**Kitchen Table**, **Living Room**, **Bazaar Stall**, **Street Corner**), and **Draw-and-Fix**. | Unlocks true barrier games without peeking across a single screen |
| **E. Constrained Speaking, Ladder of Success & Numbers** | 1-phone / solo active (`constrained_talk_scenes`). Speaking launchpad capping pronunciation coaching at **max 3 tries**, **Numbers Bingo & currency**, expanded `SCENES`, and end-of-session 60–90 s nurturer recap beamed to **Personal recordings**. | Gentle optional speaking ramp (`listenOnly` skips output steps cleanly) |

---

## 4. Phase 2 — *Building stories* (GPA 2A–2C · ALG Beginner)

*Target feel: ~1,000–2,000 understood words — moving from present-tense picture building into past-tense stories, clarified nurturer audio, and personal sketches.*

### 4.1 Sub-phase 2A (*GP-led wordless stories → Step 6 past-tense shift*)

| Activity | Format & mode | Target volume & craft rules |
| --- | --- | --- |
| **A. 7-step wordless picture-book cycle** | 1-phone / 2-phone (`wordless_story_2a`). Keep book text covered. GP describes pages in present tense → sequential word numbers continue from Phase 1 → brief breakdown-only debrief → Listen & Point / charades → **Step 6: nurturer records the complete past-tense story** (natural present→past contrast!) beamed to **Personal recordings** → GP retells. | Existing 6 books + 8 cover tales, plus **8 new 6–8 panel South Asian story arcs** (*The Runaway Kite*, *Grandfather's Lost Spectacles*, *The Wedding Sweet Box*, *A Day Without Electricity*, etc.) |
| **B. Everyday situation strips (solo & nurturer)** | Solo input/active + 1-phone/2-phone (`pragmatic_strips`). Reuses 100% wordless `strips/*.jpg`: Stage 1 listen unseen (2 speaker/register variants); Stage 2 hear re-worded telling and sequence shuffled panels; Stage 3 read along with `Times`. Nurturer mode explores *"what else could they say?"* | 12 shipped → **36** (4 thematic arcs: core daily life, home/hospitality, travel/errands, social/work/health) → **57** pragmatic domains over time in original South Asian art |
| **C. Longer Phase 2 books (`books.txt`)** | Solo input (`visual_ci_input`). Keep existing 6 books (`tom`–`hippo`) and add dual Hindi/Urdu audio parity. | Add Hindi-voiced tracks to balance current Urdu-only recordings |

### 4.2 Sub-phase 2B (*Nurturer-led + Clarifying the Recording*)

| Activity | Format & mode | Target volume & craft rules |
| --- | --- | --- |
| **A. Clarifying the Recording (Early → Late 2B)** | 1-phone / 2-phone (`clarifying_recording_2b`, [nurturer-pairing.md](nurturer-pairing.md)). Early 2B: nurturer describes pages first; Late 2B: nurturer records a whole short story in past tense first. Together, learner pauses to clarify opaque stretches strictly in target language. Optional transcript stays **strictly additive after listening**. | Runs inside **Personal recordings** with offline `sherpa-onnx` + `ScriptLink` + `Dictionary` |
| **B. Word → Self-Clarifying Sentence → Word clips** | Paired / solo review (`clarifying_recording_2b`). Capture unfamiliar words in a short natural sentence that clarifies meaning by context, feeding the hands-free `Shelf` listening loop. | Replaces bare isolated glosses with rich context |
| **C. Level-2 CI videos & 2-phone Spot-the-Difference** | Solo (`watch.txt` L2) + 2-phone (`barrier_info_gap`). Add **+10–15 Urdu L2 CI videos** (`R3–R4`) and **12 detailed South Asian scene pairs** (train platform, family courtyard, chai dhaba, monsoon street) for solo listening or 2-phone info-gap. | 12 scene pairs shared between solo and 2-phone modes |

### 4.3 Sub-phase 2C (*Sketch personal life stories, routines & bridge stories*)

| Activity | Format & mode | Target volume & craft rules |
| --- | --- | --- |
| **A. Personal life stories (3 sketch modes)** | 1-phone / 2-phone (`personal_sketches_2c`). Simple stick-figure / setting-map anchoring across **draw-as-you-go**, **pre-drawn frames**, and **all-in-one setting map**, plus observing natural native-pair conversation pragmatics. | **12 Phase 2 mini-life-story prompts** (30–60 s) + unlimited retells beamed to **Personal recordings** |
| **B. Expanded procedural "Make & Do" (`make.txt`)** | Solo active / 1-phone (`procedural_routines`). *Making chai* (shipped), *Nimbu pani*, *Aloo paratha / roti*, *Packing for a train trip*, *Setting the table for guests*, *Buying vegetables*, *Morning routine*, *Tidying the kitchen*. **`listenOnly` runs Stage 1 (listen & do + order check) without forcing speaking.** | 1 → **8** routines |
| **C. Graded South Asian stories, short real clips & survival deck** | Solo input/active (`graded_bridge_stories`). 150–300 word stories (60–120 s) near `common.txt` rank `< 1,500`, 6–8 checked `-easy-4` clips (≤20 s), 3–4 beginner Phase 2 dialogues, and the shipped 32-phrase `survival` deck (`e01`–`e32`). | **12–16** dual-voice graded stories + **3–4** P2 dialogues + 32 survival phrases (done) |

### 4.4 Ongoing Phase 1–2 CUTE self-check (author & helper guide)
Before advancing a learner from Phase 2 to Phase 3, check all four qualitative signals (no hour countdowns shown to learners under Rule P1):
- **C**ommuning — real relational moments with a helper or live speakers, not just isolated drills.
- **U**nderstanding — steady intake of new understood words in context (internal benchmark: roughly 7–8+ new words/hr during live sessions).
- **T**alking — emerging simple narration/questions *when the learner opts in* (respecting `listenOnly` per Rule R4).
- **E**volving — moving steadily from pointing → present-tense page descriptions → past-tense stories → personal sketches without stalling in one routine.

---

## 5. Content data format, art/audio production & quality gates

- **Asset-driven files, not hardcoded Kotlin:** Define new Dirty Dozen packs, TPR sequences, tabletop boards, Spot-the-Difference pairs, and expanded strips/stories as data files under `assets/languages/<code>/` (see [multi-language.md](multi-language.md)) so adding packs or languages requires zero code edits.
- **Lean base APK via `Packs`:** Keep small metadata and low-res starter art in the APK; ship larger audio sets and expanded illustration bundles as SHA-256-verified downloadable packs through the existing `Packs` / `catalog.json` mechanism.
- **100% wordless art:** Every Dirty Dozen card, tabletop board, Lexicarry panel (`480×480` JPEG), Spot-the-Difference pair, and wordless story frame contains zero embedded text or speech bubbles so one illustration serves all 5 Hindi–Urdu stops and every future language.
- **Real voices first:** Record natural conversational Hindi (`R0–R2`) and Urdu (`R2–R4`) speakers for all solo Phase 1–2 audio with `Times` word timings; keep device TTS strictly as a fallback.
- **Automated checks:** Use `tools/library/ramp_audit.py --full`, `--lint --strict`, and `--fit` (see [gpa-alg-framework.md](gpa-alg-framework.md)) alongside `CurriculumTest` to verify sub-phase × mode coverage, 28-archetype gaps, vocab spikes (`L03`), diglossia alerts (`L07`), register balance across `R0..R4` (`L02`), strip completeness (`L05`), instructor parity (`L11`), and Rule P1 compliance (`L13`).

---

## 6. Phased content roadmap

| Milestone | Scope | Unlocks | Depends on |
| --- | --- | --- | --- |
| **M1 — Quick wins** | • Solo listening & panel-sequencing mode for the **12 existing `strips/*.jpg`**<br>• **+15–20 Urdu L1** and **+10–15 Urdu L2** CI videos in `watch.txt`<br>• **+3 `make.txt` routines** (*Nimbu pani*, *Packing*, *Morning routine*) with `listenOnly` Stage 1<br>• End-of-session **Nurturer recap recording** prompt | Immediate Phase 1–2 Urdu video parity & solo strip practice with zero new art | [nurturer-pairing.md](nurturer-pairing.md) Phase 1 for recap beaming |
| **M2 — Dirty Dozen & solo Phase 1** | • **12 Dirty Dozen packs** (~360–450 wordless illustrations + dual Hindi/Urdu audio)<br>• Solo **`PointScreen`** ("Look & Listen") + **4 audio-guided TPR routines**<br>• **4 tabletop spatial boards** (1-phone + 2-phone live taps) | First complete solo + nurturer Phase 1 comprehension spine | Asset-driven `dirty-dozen.txt` schema |
| **M3 — South Asian graded stories** | • **10 Phase 1 mini-books** (8–10 pages, ~40–90 words, dual voices + `Times`)<br>• **10 Phase 2 graded stories** (150–300 words, dual voices + `Times`)<br>• **+4 `make.txt` routines** (total 8) | Smooth South-Asia-native reading/listening bridge into real clips | Voice recording & `wordtimes.py` alignment |
| **M4 — Breadth & 2-phone puzzles** | • Expand Lexicarry strips **12 → 36** (Arcs 2–4)<br>• **8** wordless 6–8 panel story arcs<br>• **12** Spot-the-Difference scene pairs (solo listening + 2-phone info-gap)<br>• **12** Phase 2 mini-life-story nurturer prompts | Full GPA Phase 2 story & interaction breadth | [nurturer-pairing.md](nurturer-pairing.md) Phase 2 for live 2-phone mode |
| **M5 — Native review & pack shipping** | • Native speaker review across North Indian Hindi, shared Hindustani, and Pakistani/Lucknow Urdu registers<br>• Measure & tune `ramp_audit.py` coverage across `R0..R4`<br>• Publish large audio/art bundles via `catalog.json` / `Packs` | Production-quality, lean APK, balanced Phase 1–2 ramp | M2–M4 assets |
