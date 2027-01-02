# Phases, placement and the learning ramp

A design specification and empirical content audit for placing every Guftagu activity, recording, book, video, story, dialogue, phrase, and prompt into a six-phase progression grounded in the Growing Participator Approach (GPA) and Automatic Language Growth (ALG), while keeping Guftagu's existing 13 thematic units and honest evidence rules.

- **Research and product rules:** [The Growing Participator Approach and its relatives](approaches.md) (rules R1–R12 and P1–P6).
- **Short plan:** [Learning from people](learning-from-people.md).
- **Thematic units and pack harvesting:** [The course, and how to grow it](content-plan.md).
- **Spaced review, word tracking and listening research:** [Does Guftagu teach the way people learn?](learning-review.md).
- **Beginner visual input:** [Input a beginner can follow](comprehensible-input.md).
- **Backup compatibility:** [Backup format](backup-format.md).
- **Framework, content & expansion specs:** [GPA × ALG curriculum framework & audit](gpa-alg-framework.md) · [Phase 1 & 2 content spec](phase1-phase2-content.md) · [Nurturer pairing & private life stories](nurturer-pairing.md) · [Multi-language expansion](multi-language.md).

**Status:** Implemented across core, Android/iOS UI, web, MCP agent, Phase 2 survival phrase deck (`e01`..`e32`), and 57 original 4-panel `"Everyday situations"` picture strips.

**Contents:** [In short](#in-short) · [1. What is disconnected today](#1-what-is-disconnected-today) · [2. The six phases (ALG × GPA)](#2-the-six-phases-alg--gpa) · [3. The Hindi–Urdu slider, scripts, and instructor language](#3-the-hindiurdu-slider-scripts-and-instructor-language) · [4. How the 6 phases and 13 thematic units work together](#4-how-the-6-phases-and-13-thematic-units-work-together) · [5. Content placement system](#5-content-placement-system) · [6. Learner placement and dynamic phase progression](#6-learner-placement-and-dynamic-phase-progression) · [7. The learning ramp and curve](#7-the-learning-ramp-and-curve) · [8. Empirical content audit and gap analysis](#8-empirical-content-audit-and-gap-analysis) · [9. Architecture and phased implementation roadmap](#9-architecture-and-phased-implementation-roadmap) · [Settled decisions](#settled-decisions)

---

## In short

1. **Make Phases 1–6 visible as a plain-language roadmap** ("where you are now"), while keeping the 13 thematic units in [`course.txt`](../app/src/main/assets/languages/ur/course.txt) as horizontal threads feeding content into the right phases. Under Rule P1, phases name the kind of input and interaction that fits today — never an hour target, never a promise of fluency, and never claiming the app replaces live people.
2. **Place learners gently and update automatically.** Onboarding offers six plain-language can-do choices plus an optional check by ear, with the same checks that learners take on the way up. Multi-signal progression advances phases smoothly as real evidence builds, with manual override anytime.
3. **Default to listening-first in Phase 1, with an optional ALG "Listening-only start" toggle.** Strict ALG learners can turn off speaking and production prompts on Today while keeping the entire Library open (Rule R4).
4. **Fix clip difficulty before placing clips.** Raw 95th-percentile rank in [`Clip.need()`](../core/src/commonMain/kotlin/app/guftagu/Content.kt#L57-L60) over-scores tiny clips (e.g., 7.2s `pahaad` scores harder than 152.6s two-speaker `mol`) and ignores multi-speaker overlap. Smoothing short clips and adding a multi-speaker multiplier fixes the ranking.
5. **Bring all built activities onto the ramp.** Nine built activities (`Watch`, `Together`, `Make`, `Track`, `Real`, `Tell`, `Life` starts, `Show`, `Shelf`) are currently absent from Today's [`Guide.kt`](../core/src/commonMain/kotlin/app/guftagu/Guide.kt).
6. **De-center Urdu with a 5-stop Hindi–Urdu slider (`Pure Hindi` ↔ `Everyday Hindustani` ↔ `Pure Urdu`).** Most learners outside Pakistan want Devanagari first, and pure Hindi learners never have Nastaliq forced on them (in Today, Reading, or Library tiles). The instructor (`teacher.txt`), immersion UI, greetings, script order, speech voice/recogniser, and content selection all follow the slider.

---

## 1. What is disconnected today

Inspecting the codebase in December 2026 turns up six structural gaps that prevent a smooth, balanced learning curve:

1. **Static `Settings.level` (1–4) never advances.** It is stored once at onboarding (`Telling.kt`) and branched ad hoc across eight files (`Guide.kt`, `Course.kt`, `Queue.kt`, `Library.kt`, `HomeTabs.kt`, `BookScreen.kt`, `Web.kt`, `Telling.kt`). It is disconnected from [`Ability`](../core/src/commonMain/kotlin/app/guftagu/Ability.kt) and [`Lexicon`](../core/src/commonMain/kotlin/app/guftagu/Lexicon.kt), so a learner who starts at level 1 and finishes ten books, five dialogues, and thirty recordings stays at level 1 forever until they open Settings.
2. **Wrong activities at the wrong phase (breaks R1, R3, R8).** In [`Guide.kt`](../core/src/commonMain/kotlin/app/guftagu/Guide.kt#L154-L157), Today forces `Act.HEAR` (real native voices) every day (line 154) and forces a `Skill.SPEAK` item every day (line 157). Even for a `level == 1` beginner on Day 1, Today puts 4–5 activity types on screen at once — including `RECALL` of `welcome` unit's formal *tehzeeb* phrases (median max-word rank 6,000), a real native clip (`HEAR`), a `BOOK`, a `CONVERSE`, and `READ`.
3. **Nine built activities are orphaned from Today.** Today's `Act` enum (`Guide.kt:7`) holds 12 kinds: `RECALL`, `READ`, `AGAIN`, `HEAR`, `VOICES`, `BOOK`, `STORY`, `CONVERSE`, `SPEAK`, `RETELL`, `LIFE`, `ASK`. Nine built activities cannot be scheduled by Today:
   - `Watch` (28 beginner CI videos, 181.5 min in [`watch.txt`](../app/src/main/assets/languages/ur/watch.txt))
   - `Together` (Stages 1–3 in [`Together.kt`](../core/src/commonMain/kotlin/app/guftagu/Together.kt); currently only a static footer link for levels 1–2 in `HomeTabs.kt:297`)
   - `Make` (*Make chai* in [`make.txt`](../app/src/main/assets/languages/ur/make.txt))
   - `Track` (*Words that shrink away* in [`Track.kt`](../core/src/commonMain/kotlin/app/guftagu/Track.kt))
   - `Real` (*Ten real lines*, *Keep the talk going*, *Proverbs* in [`real.txt`](../app/src/main/assets/languages/ur/real.txt))
   - `Tell` (starting a first telling; `Guide.kt` only schedules `RETELL` once one exists)
   - `Life` (starting the three benchmark stories; `Guide.kt` only schedules `LIFE` 90 days after a first telling)
   - `Show` (16 real podcasts, dramas, and interviews in [`shows.txt`](../app/src/main/assets/languages/ur/shows.txt))
   - `Shelf` (hands-free *Your listening shelf* in [`Shelf.kt`](../core/src/commonMain/kotlin/app/guftagu/Shelf.kt); only shown after Today is finished, `HomeTabs.kt:298`)
4. **Clip difficulty distortion and unplaced non-clip content.** [`Clip.need()`](../core/src/commonMain/kotlin/app/guftagu/Content.kt#L57-L60) computes the raw 95th-percentile rank against [`common.txt`](../app/src/main/assets/languages/ur/common.txt) (6,000 adult speech forms) with no smoothing for very short clips and no structural factor for multi-speaker calls:
   - `pahaad` (Step 1, 7.2s, 16 words) gets `need = 5,869`, `strain = 0.79`, **`load = 4,616`** because a single rare word sits at the 95th percentile.
   - `mol` (Step 6, 152.6s, 359 words, two-speaker overlapping fish-haggling phone call) gets `need = 979`, `strain = 1.31`, **`load = 1,282`** — scored *easier* than 7.9s single-speaker `order` (`load = 1,766`).
   - Meanwhile, non-clip items (`books.txt`, `stories.txt`, `tales.txt`, `dialogues.txt`, `phrases.txt`, `topics.txt`, `real.txt`, `shows.txt`) have no unified phase or ramp model. Even the easiest picture books score `p95 = 6,001` against adult `common.txt`, ignoring that pictures carry their meaning.
5. **`Ability` only learns from `Real voices` (`store.heard`).** In [`Ladder.kt`](../core/src/commonMain/kotlin/app/guftagu/Ladder.kt#L82), only ratings from `store.heard` move [`Ability`](../core/src/commonMain/kotlin/app/guftagu/Ability.kt). Learners in Phases 1–3 doing picture books, beginner videos, helper sessions, stories, dialogues, and recall never move their ability estimate.
6. **Urdu-centric defaults and single-register instructor/UI.**
   - [`teacher.txt`](../app/src/main/assets/languages/ur/teacher.txt) has one Urdu register merely transliterated into Devanagari (*आदाब! ख़ुश-आमदीद… आज की मश्क़… मौज़ू… हर्फ़… हिज्जे… सबक़… सतर*), and `# say` literally asks *"सामने लिखी बात उर्दू में कैसे कहेंगे?"* even for pure Hindi learners.
   - [`urdu.txt`](../app/src/main/assets/languages/ur/urdu.txt) (No-English mode) similarly transliterates Urdu vocabulary into Devanagari (*कुतुबख़ाना* for Library, *सफ़हा* for Page, *मश्क़* for Practice, *तरक़्क़ी* for Progress, *जुमले* for Phrases).
   - [`HomeTabs.kt`](../ui/src/commonMain/kotlin/app/guftagu/HomeTabs.kt#L254-L258) hardcodes `Aadaab! / آداب` as Today's greeting; [`Library.kt`](../ui/src/commonMain/kotlin/app/guftagu/Library.kt#L134) (and line 169) and [`Practice.kt`](../ui/src/commonMain/kotlin/app/guftagu/Practice.kt#L247) render Nastaliq badges unconditionally even when `showUr = false`; [`Ui.kt`](../ui/src/commonMain/kotlin/app/guftagu/Ui.kt#L200-L201) always draws Nastaliq above Devanagari.
   - [`Store.kt:58`](../core/src/commonMain/kotlin/app/guftagu/Store.kt#L58) (`learning = Script.entries.filterNot(::reads)`) forces **both** scripts onto any learner who doesn't read them: a pure Hindi learner gets Nastaliq pushed onto Today the moment they finish Devanagari, and a "Both" learner gets Devanagari and Nastaliq alternated every 2 days simultaneously (`Reading.today()`, breaking Rule R1).
   - [`Sound.kt:27`](../core/src/commonMain/kotlin/app/guftagu/Sound.kt#L27) hardcodes `ur-IN` speech recognition ahead of `hi-IN`.
   - [`Ladder.kt:43-44`](../core/src/commonMain/kotlin/app/guftagu/Ladder.kt#L43-L44) only applies a flat `±20s` penalty based on whether `clip.file` contains `"-hindi"`.

---

## 2. The six phases (ALG × GPA)

The roadmap maps Guftagu's content onto six plain-language phases adapted from GPA's six phases and ALG's input-first progression. Vocabulary bands are rough receptive guides for placement and audit — never targets shown as scores or proof of fluency.

| Phase | Plain name | GPA / ALG anchor | Typical receptive band | Primary input | Speaking role (default) | Speaking role (`listenOnly = true`) | Reading lessons |
|---|---|---|---|---|---|---|---|
| **1** | **Here and now** | GPA 1A–1B · ALG Superbeginner | ~0–500 visual-carried words | Level 1 CI videos, easiest picture books (`read`–`croc`), `Together` 1A/1B (meet, point, TPR) | Optional naming and greetings with a helper only; zero forced speaking, no phrase decks, no native clips, no dialogues, no monologues | Input-only on Today (videos, picture books, helper point-and-do) | Optional (`noReading = true` by default when `listenOnly` is on; one tap to turn on) |
| **2** | **Building stories** | GPA 2 · ALG Beginner | ~500–1,200 words | Level 2 CI videos, longer picture books (`tom`–`hippo`), `Together` 2–3 (scenes & wordless stories), 8 Panchatantra fables, shortest/clearest `-easy-4` clips (≤20s) | `Make` routines (*Make chai*), `Together` story building, simplest everyday phrases (`max_rank < 1,000`), shrinking word `Track` | Input-only on Today (videos, picture books, fables, ultra-easy short clips, `Track` listening) | Opt-in / gentle start once learner can read or chooses to learn |
| **3** | **Shared stories & everyday talk** | GPA 3 · ALG Early Intermediate | ~1,200–2,500 words | 6 app short stories, easier Pratham Books (`load ≤ 650`), clear clips (<60s: `order`, `machhli`, `khana`, `-easy-4`), narrow listening (`Rounds`), `Ten real lines` | Everyday dialogues (`makaan`, `bazaar`, `train`, `doctor`), *Keep the talk going*, first `Tell` + next-day `Retell`, core phrases (`connect`, `grammar`, `shehar`, `feelings`), AI `sla_you_play_me` & `sla_half_the_facts` | Suppresses dialogues, `Tell`/`Retell` and `:P` speak cards on Today; keeps input, `Rounds`, `Ten real lines` | Active if not already reading target script(s) |
| **4** | **Deep life sharing** | GPA 4 · ALG Intermediate | ~2,200–3,800 words | Medium real monologues (30–90s, `base` packs, `chadhna`, `chulha`, `pani`, `sehat`, `dastkari`), longer Pratham Books (`load > 650`), gentle shows (`qissa`, `taxi`, `hyderabadi`, `qalai`) | `Life` (Three stories every 90 days), `Asking`, `Together` Stage 4 (backlog), `Topics` (4/3/2 speaking), nuanced dialogues (`mehmaan`, `dost`, `rukhsat`), `tehzeeb`/`opinion`/`idioms` phrases, `Proverbs`, `Shelf`, AI `sla_say_it_better` / `sla_find_the_holes` / `sla_prepare_for_real` | Gentle reminder that speaking is available when ready; still suppresses forced production on Today | Active / mixed reading review |
| **5** | **Native to native** | GPA 5 · ALG Advanced | ~3,500–5,500 words | Unscripted two-speaker phone calls (`mol`, `-calls-5`, 620 calls total), long monologues (`-6`, `salan`, `shumal`, `cinema`, `dar`, >90s), formal Hindi/Urdu (`-formal-6`), medium-long shows (`karachi`, `jyoti`, `nawab`, `urdunama`, `duniya`) | `Again` + *What stopped you?* massaging, `Shelf`, `Track`, `register`/`poetry` phrases, abstract/persuasive speaking topics, AI `sla_talk_it_through` & `sla_real_call` | Same optional override if user prefers listening focus | Fluency reading review |
| **6** | **Out in the world** | GPA 6 | 5,000+ words | Full native media (`humtv`, `vivechana`, `urdubagh`, `teacher`, `lyricist`, `shabana`), learner-clipped YouTube `Scene`s, rapid/regional calls | `Asking`, `Life` benchmarks, life-situation priority card ("What do you need most?" — backlog), `Shelf` maintenance | User-steered real-world listening | Maintenance / native text |

### Key design rules across the six phases

- **Comprehension vs. speaking asymmetry:** Track separate internal `listenPhase` (1–6) and `speakPhase` (1–6). This serves two real groups without special-casing: (a) ALG learners whose comprehension runs ahead of output, and (b) heritage learners who follow Phase 4–5 talk comfortably but speak closer to Phase 2–3. By Rule R3 (*understanding before speaking*), `speakPhase` is never pushed above `listenPhase`.
- **ALG "Listening-only start" toggle (`listenOnly`):** Offered in Welcome when choosing Phases 1–2 and editable anytime in Progress. When `listenOnly = true`, Today suppresses speaking/production activities (`CONVERSE`, `SPEAK`, `TELL`, `RETELL`, `LIFE`, `ASK`, `MAKE` teaching round) and `:P` speak cards — replacing them with input activities from the learner's `listenPhase` — while leaving the entire Library unlocked so nobody is ever held back (Rule R4). Around the Phase 2→3 transition, the app offers one gentle, dismissible note that speaking practice is ready whenever they want it.
- **Reading lessons and scripts:** Governed by the Hindi–Urdu slider and explicit `learnHi` / `learnUr` flags (§3.2), plus existing `readsHi` / `readsUr` / `noReading`. When a learner picks Phase 1 **and** `listenOnly = true`, `noReading` defaults to `true` (one tap to turn back on) to honor Rule R1 (one new demand at a time: sound and meaning before a new script).
- **Honesty under Rule P1:** Phase cards, Welcome text, and Progress text describe *what kinds of practice suit you right now* and *what is becoming possible* (Rule P6). They never print GPA hour counts (100h, 150h, 500h, 1,500h), never say "you are fluent at Phase 6", and always state plainly that time with live speakers matters most (Rule P1).

---

## 3. The Hindi–Urdu slider, scripts, and instructor language

Guftagu is framed around **Everyday Hindi and Urdu** — with Lucknow highlighted as one regional voice toward the Urdu end, rather than the default identity for all learners. Most learners outside Pakistan want **Devanagari first**, and pure Hindi learners do not need Nastaliq at all. One 5-stop discrete slider controls scripts, reading lessons, instructor register, UI wording in immersion mode, speech recognition/voice defaults, and content selection together.

### 3.1 The 5-stop spectrum slider (`Settings.spectrum`, `0..4`)

Default for new learners: **`2` — Everyday Hindustani** (neutral spoken middle, Devanagari first). Backward-compatible mapping from legacy `Settings.lean`: `"hi" → 1`, `"" → 2`, `"ur" → 3`. Keep writing `lean` alongside `spectrum` (`0..1 → "hi"`, `2 → ""`, `3..4 → "ur"`) so older builds and backups stay valid.

| Stop | Label | Scripts shown (default) | Script taught (`learnHi` / `learnUr`) | Instructor & greeting | Immersion ("No English") UI | Voice & ASR default | Content favored / held back on Today *(Library stays open per R4)* |
|---|---|---|---|---|---|---|---|
| **0** | **Pure Hindi** | Devanagari only (+ roman while learning it); **Nastaliq off everywhere** (no badges on tiles, stories, or greetings) | **Devanagari only** (`learnHi = true`, `learnUr = false`). Never queues Nastaliq unless opted in | **Hindi instructor** (*Namaste!*, *abhyaas, vishay, paath, vaakya, akshar, shabd*, *"Hindi mein kaise kahenge?"*) | Clean Hindi UI (*अभ्यास, पाठ, वाक्य, प्रगति, किताबें/लाइब्रेरी*) | `hi-IN` TTS & `hi-IN` ASR | Strongly favors Hindi & `-hindi-formal` packs, `watch.txt`, Pratham Books, `duniya`, `vivechana`, `storyjam`; holds back `poetry`, Urdu `register`, heavy `tehzeeb`, `urdubagh`, `urdunama` |
| **1** | **Mostly Hindi** | Devanagari primary (top); Nastaliq off by default | **Devanagari only** by default (optional Nastaliq opt-in chip) | **Everyday Hindi instructor** (*Namaste!*) | Everyday Hindi UI | `hi-IN` TTS & `hi-IN` ASR | Favors Hindi packs + shared everyday clips; avoids heavy formal Urdu on Today |
| **2** | **Everyday Hindustani** *(default)* | Devanagari first (top); Nastaliq optional/second | **Devanagari first** (`learnHi = true`, `learnUr = false` by default). Optional *"Also learn Nastaliq"* runs **sequentially after Devanagari**, never alternating every 2 days (R1) | **Shared Hindustani instructor** (*Namaste!*, *baatcheet, kahaani, shabd*, *"ise kaise kahenge?"* — avoids both *khush-aamdeed/mashq/satar/kutubkhana* and stiff *shuddh Hindi*) | Everyday Hindustani UI (shared words first) | `hi-IN` TTS & `hi-IN` ASR | Balanced Hindi + Urdu everyday clips, books, stories, and shows |
| **3** | **Mostly Urdu** | Nastaliq primary (top), or Devanagari if that's what they read | **Nastaliq first** (`learnUr = true`, `learnHi = false` by default; optional Devanagari sequentially after) | **Everyday Urdu instructor** (*Aadaab!*) | Everyday Urdu UI | `hi-IN` or `ur` TTS (existing toggle); `ur-IN` ASR first | Favors Urdu packs, Lucknow/Delhi/Hyderabad speech, idioms, *tehzeeb*, `urdunama`, `qissa`, `karachi` |
| **4** | **Pure / Polished Urdu** | Nastaliq only (+ roman while learning it); Devanagari off by default | **Nastaliq only** (`learnUr = true`, `learnHi = false`). Never queues Devanagari unless opted in | **Polished Urdu instructor** (existing `teacher.txt` register: *आदाब/آداب, ख़ुश-आमदीद, मश्क़, सबक़, सतर*) | Polished Urdu UI (existing `urdu.txt` register) | `ur` voice option & `ur-IN` ASR | Strongly favors Urdu packs, Lucknow speech, `tehzeeb`, `register`, `poetry`, `urdubagh`, `urdunama`, `nawab`; avoids `-hindi-formal` packs on Today |

### 3.2 Explicit script learning flags and Devanagari-first rendering

1. **Replace implicit dual-script learning:** [`Store.kt:58`](../core/src/commonMain/kotlin/app/guftagu/Store.kt#L58) currently computes `learning = Script.entries.filterNot(::reads)`, which forces Nastaliq onto pure Hindi learners once they finish Devanagari and alternates both scripts every 2 days for learners who read neither. Replace with explicit `learnHi: Boolean` and `learnUr: Boolean` initialized from the slider (with one-tap opt-in to add the second script later).
2. **One unfamiliar script at a time (Rule R1):** `Course.scripts()` teaches only one script until it is finished or turned off — **Devanagari first** when `spectrum <= 2`, **Nastaliq first** when `spectrum >= 3`.
3. **Display order follows the slider:** Fix `Scripts()` ([`Ui.kt:200-201`](../ui/src/commonMain/kotlin/app/guftagu/Ui.kt#L200-L201)) to draw **Devanagari above Nastaliq** when `spectrum <= 2`, and **Nastaliq above Devanagari** when `spectrum >= 3`.
4. **No leaked Nastaliq badges:** Audit and fix [`HomeTabs.kt:254-258`](../ui/src/commonMain/kotlin/app/guftagu/HomeTabs.kt#L254-L258) (`Aadaab! / آداب`), [`Library.kt:134,169`](../ui/src/commonMain/kotlin/app/guftagu/Library.kt#L134), [`Practice.kt:247`](../ui/src/commonMain/kotlin/app/guftagu/Practice.kt#L247), and `WordPage.kt` so Nastaliq (`d.ur`, `st.ur`, `آداب`) is **never** shown when `showUr = false` — hide the badge or substitute Devanagari cleanly.

### 3.3 Three-register instructor (`teacher.txt`) and immersion UI

The instructor should sound like the part of the spectrum the learner chose. Extend [`teacher.txt`](../app/src/main/assets/languages/ur/teacher.txt) into three spoken registers mapped by `spectrum`: **`hi` (`0..1`)**, **`both` (`2`)**, and **`ur` (`3..4`)**.

Example lines showing the intended tone difference:

| Moment | `0..1` Hindi (`hi`) | `2` Everyday Hindustani (`both`) | `3..4` Urdu (`ur`, existing) |
|---|---|---|---|
| `# welcome` | *नमस्ते! गुफ़्तगू में आपका स्वागत है। पहले थोड़ा अपने बारे में बता दीजिए, फिर शुरू करते हैं।* | *नमस्ते! गुफ़्तगू में आइए। पहले थोड़ा अपने बारे में बता दीजिए, फिर शुरू करते हैं।* | *آداب! گفتگو میں خوش آمدید۔ پہلے ذرا اپنے بارے میں بتا دیجیے، پھر شروع کرتے ہیں۔* |
| `# today` | *नमस्ते! कैसे हैं? आइए, आज का अभ्यास शुरू करते हैं।* | *नमस्ते! कैसे हैं? चलिए, आज की बातचीत शुरू करते हैं।* | *آداب! کیسے مزاج ہیں؟ آئیے، آج کی مشق شروع کرتے ہیں۔* |
| `# say` | *सामने लिखी बात हिंदी में कैसे कहेंगे? ज़ोर से बोलिए।* | *सामने लिखी बात कैसे कहेंगे? ज़ोर से बोलिए।* | *سامنے لکھی بات اردو میں کیسے کہیں گے؟ زور سے بولیے۔* |
| `# new` | *यह नया वाक्य है। ध्यान से सुनिए, और सोचिए इसका क्या मतलब होगा।* | *यह नई बात है। ध्यान से सुनिए, और सोचिए इसका क्या मतलब होगा।* | *یہ نیا جملہ ہے۔ غور سے سنیے، اور سوچیے کہ اس کا مطلب کیا ہوگا۔* |
| `# letters` | *ये रहे आज के नए अक्षर। हर एक को छूकर सुनिए, फिर शुरू कीजिए।* | *ये हैं आज के नए अक्षर / हर्फ़ — छूकर सुनिए, फिर शुरू कीजिए।* *(uses active script's term)* | *یہ رہے آج کے نئے حرف۔ ہر ایک کو چھو کر سنیے، پھر شروع کیجیے۔* |
| `# lesson-end` | *शाबाश! पाठ पूरा हुआ।* | *शाबाश! आज का हो गया।* | *شاباش! سبق پورا ہوا۔* |

Additional register-aware touchpoints:
- **Rename "Urdu-only mode" → "No English" (immersion) mode** in docs and code comments, and split Devanagari UI strings in `urdu.txt` (or add a companion `hindi.txt` / fourth column) so `spectrum <= 2` renders natural Hindi/Hindustani UI words (*लाइब्रेरी / किताबें, अभ्यास, पाठ, वाक्य, प्रगति*) rather than transliterated Urdu (*कुतुबख़ाना, मश्क़, सबक़, जुमला, तरक़्क़ी*).
- **`Sound.kt`:** `hearing()` selects `hi-IN` ahead of `ur-IN` when `spectrum <= 2`, and `ur-IN` ahead of `hi-IN` when `spectrum >= 3`. (Keep the existing note that Android/iOS Hindi TTS often pronounces clearer than Urdu TTS even for Urdu text, while letting `spectrum == 4` default to Urdu voice when present.)
- **`TogetherScreen.kt`:** Default the helper greeting and script chip from `spectrum` (*Namaste!* + Devanagari for `0..2`; *Assalaam alaikum / Aadaab!* + Nastaliq for `3..4`).
- **`Telling.kt` (`Report.of`):** Emit AI-feedback language and script rules matching `spectrum` (e.g., *"simple, everyday Hindi in Devanagari"* at `0..1`, *"shared everyday Hindustani in Devanagari"* at `2`, *"simple, everyday Urdu in Nastaliq"* at `3..4`).
- **`Dictionary` & `agent/`:** *(Twins built — see [word-twins.md](word-twins.md).)* `"Also said"` orders five-stop Hindi–Urdu spectrum twins toward the learner's slider end via `twins.tsv`. Next: pass `spectrum`, `learnHi`/`learnUr` to the AI assistant prompt so it matches the learner's chosen register.

### 3.4 Content and clip weighting along the slider

- **Smooth register cost in `Aim.miss()`:** Replace [`Ladder.kt:43-44`](../core/src/commonMain/kotlin/app/guftagu/Ladder.kt#L43-L44)'s binary `±20s` penalty with a smooth register distance penalty computed from pack tags (`-hindi-formal` ≈ 0, `-hindi` ≈ 1, shared everyday ≈ 2, Urdu archive ≈ 3, Lucknow *tehzeeb*/literary ≈ 4) — plus an optional lexical tilt score for future accuracy.
- **Curated `register: IntRange` metadata (default `0..4`):** Tag decks, units, dialogues, stories, and shows with the slider range where they belong on Today (e.g., `poetry` and Urdu `register` → `3..4`, `tehzeeb` → `2..4`, `duniya`/`vivechana` → `0..2`, `urdubagh`/`urdunama` → `3..4`). Items outside a learner's slider range are held off Today, never hidden from the Library (Rule R4).

---

## 4. How the 6 phases and 13 thematic units work together

The 13 thematic units in [`course.txt`](../app/src/main/assets/languages/ur/course.txt) stay intact. They become the **horizontal threads** cutting across the **vertical spine** of Phases 1–6:

- **Today in Phases 1–2** leads with the visual and story ramp (`Watch`, `Book`, `Together`, `Make`, fables, ultra-easy short clips). It does **not** show `UnitCard` or pull `welcome` unit's formal *tehzeeb* phrases, because `welcome` has a median phrase max-word rank of 6,000 (only 3 of 13 phrases below rank 1,500) and zero library clips.
- **Today from Phase 3 onward** pairs the **"Where you are"** phase card with the active thematic unit. Units contribute items matching the learner's phase **and** `register` range (with `speakPhase` gating output items like dialogues and speaking topics).

### Mapping the 13 thematic units onto the phases

Based on the measured phrase ranks, checked clips, dialogues, stories, topics, and shows in [`course.txt`](../app/src/main/assets/languages/ur/course.txt):

| Unit (`course.txt`) | Entry phase | Active span | Register range | Phrases (<1,500 / total, med max-rank) | Checked clips | Library clips (from `content-plan.md`) | Role across the ramp |
|---|---|---|---|---|---|---|---|
| `food` — What's cooking | **Phase 2** | 2–5 | `0..4` | 2 / 11 (med 2,347) | 3 (`chulha`, `khana`, `salan`) | 324 | Concrete everyday anchor; `khana` & `make:chai` enter early, `chulha` in 4, `salan` in 5 |
| `city` — Out in the city | **Phase 2** | 2–5 | `0..4` | 5 / 12 (med 1,910) | 1 (`cinema`) | 353 | Most accessible phrases early; `bhool` in 3; `taxi`/`karachi` in 4–5 |
| `home` — House and home | **Phase 2** | 2–5 | `0..4` | 3 / 11 (med 2,427) | **0** | 286 | Concrete daily-life clips & `makaan` dialogue (3), `jyoti` (5), `topic:9` (4–5) |
| `bazaar` — In the bazaar | **Phase 3** | 3–5 | `0..4` | 4 / 12 (med 6,000) | 1 (`dastkari`) | 398 | Huge clip pool; `bazaar` dialogue (3), `dastkari` & `qalai` (4) |
| `health` — How are you feeling? | **Phase 3** | 3–5 | `0..4` | 3 / 11 (med 3,179) | 1 (`sehat`) | 161 | `doctor` dialogue (3), `sehat` (4); useful real-world vocabulary |
| `tale` — And then what happened | **Phase 3** | 2–5 | `0..4` | 4 / 13 (med 3,050) | 3 (`pahaad`, `dar`, `chadhna`) | 299 | Narrative core; `barish` & `train` (3), `chadhna` (4), `dar` (5), `qissa` (4), `storyjam` (5) |
| `nature` — Rivers, weather, seasons | **Phase 3** | 3–4 | `0..4` | 2 / 10 (med 4,385) | 2 (`machhli`, `pani`) | 151 | `machhli` (3), `pani` (4); thin on talk/story/speak |
| `welcome` — Come in, sit down | **Phase 3** | 3–4 | `2..4` | 3 / 13 (med 6,000) | 1 (`order`) | **0** | Formal Lucknow *tehzeeb*; `order` clip is easy (3, `0..4`), `mehmaan` dialogue belongs in 4 (`2..4`) — **must not** be a Phase 1 entry unit |
| `friends` — Hearts and quarrels | **Phase 4** | 4–5 | `1..4` | 5 / 15 (med 3,164) | **0** | **0** | Emotional nuance (`dost` dialogue, `tum` register), `humtv` (6), `hyderabadi` (4) |
| `opinion` — With respect, I disagree | **Phase 4** | 4–6 | `0..4` | 1 / 16 (med 5,448) | 1 (`shumal`) | 189 | Debate/hedging phrases, `shumal` (5), `duniya` (5, `0..2`), `shabana` (6) |
| `language` — A more beautiful Urdu *(reframe/pair with Hindi register)* | **Phase 4** | 4–6 | `2..4` *(Hindi complement needed)* | 4 / 12 (med 2,956) | **0** | 397 | `zaban` (3–4, `0..4`), register polish, `urdunama` (5, `3..4`), `lyricist` (6) |
| `farewell` — Leaving, slowly | **Phase 4** | 4–6 | `2..4` *(couplets `3..4`)* | 3 / 20 (med 6,000) | **0** | 105 | `rukhsat` (4), `khat` (3–4), poetry couplets (5, `3..4`), `urdubagh` (6, `3..4`) |
| `calls` — Whole conversations | **Phase 5** | 5–6 | `0..4` | 0 / 0 | 1 (`mol`) | 184 | Two-speaker unscripted phone calls (`mol` + `-calls-5`); `vivechana` (6, `0..2`) |

*Note on `course.txt` order:* The existing unit order can stay unchanged for backward compatibility (saved `Settings.unit` ids and test invariants stay valid). On Today and the Roadmap, `Course.now()` simply filters or scores units whose entry phase is `<= listenPhase` and whose `register` overlaps `spectrum`.

### Roadmap & Today UX

- **Today (`HomeTabs.kt`):** Shows a compact **"Where you are"** card right below the greeting/week strip: current phase number and plain name, one line on what you are working on now, and a tap target opening `PhaseScreen`. (In Phases 1–2, this replaces `UnitCard`; in Phases 3–6, `UnitCard` appears alongside or right below it.)
- **Roadmap (`PhaseScreen.kt`):** Reached from Today's card and from `CourseScreen` / `ProgressTab`. Lists all six phases in plain language:
  - What input and interaction belong in each phase (zero hour counts or fluency promises).
  - What has become possible in your own record (Rule P6: e.g., books heard by ear, stories told, longest comfortable real clip).
  - Current phase badge, optional ALG **"Listening-only start"** toggle (for Phases 1–2 or anytime), and a clear **"Jump to this phase"** manual override (`phasePinned`).
  - A link to the 13 thematic units (tagged with their entry phase) so learners who want a specific topic can jump straight in.

---

## 5. Content placement system

Every item — existing or added later in a pack — gets a deterministic phase in one of two ways: **computed automatically** (for large/growing corpora like library recordings, phrases, tales, and rounds) or **declared explicitly** (for small curated files). A single automated test (`CurriculumTest`) fails if any item in any file lacks a phase.

### 5.1 Fixing clip difficulty (`Clip.need()` and `Aim.load()`)

Two targeted fixes resolve the distortions found in the audit:

1. **Short-clip outlier smoothing.** Raw 95th percentile on 16–30 word clips lets one rare word (or a proper noun / transcript slip) dictate the whole difficulty.
   - *Rule:* Compute the index using `skip = max(1, (size * 5) / 100) + (if (size < 35) 1 else 0)` rarest tokens dropped, i.e. `idx = (size - 1 - skip).coerceAtLeast(0)` (so clips ≥35 words drop the rarest ~5% just as today, and clips <35 words tolerate one extra outlier word/slip/name).
   - *Alternative to verify in Milestone 1 tests:* Compute expected word comprehension from `Lexicon.chance()` across the clip tokens (finding the vocabulary size `W` where mean chance ≥ 0.92–0.95). Compare both against all 14 checked clips and a 50-clip random library sample in `CurriculumTest`.
   - *Expected impact on built-in outliers:*
     - `pahaad` (16w, 1 rare word): drops from `need = 5,869 / load = 4,616` down near `p85–p90` (~1,500–2,200, strain 0.79 → ~1,200–1,700), fitting Phase 2–3 where a 7.2s clear clip belongs.
     - `order` (22w), `machhli` (35w), `khana` (165w): stay in the ~900–1,700 band (Phase 2–3).
     - `cinema` (138w), `shumal` (248w): remain genuinely high-load (Phase 4–5) because their rare words repeat past the 5% cap.
2. **Multi-speaker structural multiplier.** Two-speaker unscripted phone calls demand turn-tracking, speaker switching, background noise handling, and overlapping speech (FSI's "talk among several native speakers" lesson; GPA Phase 5).
   - *Rule:* Multiply `hard(...)` in [`Ladder.kt:59`](../core/src/commonMain/kotlin/app/guftagu/Ladder.kt#L59) by **`1.45f`** when `clip.roles.size >= 2`.
   - *Expected impact on `mol`:* Moves from `load = 1,282` (misranked easier than 7.9s `order`) up to `~1,859`, and combined with its 152.6s length, low clarity (`clear = 65`), and `roles.size == 2` rule below, places `mol` firmly in **Phase 5**.

### 5.2 Automatic placement for large/growing corpora

#### Clips (`Curriculum.clipPhase(clip, common, pace)`)
Works automatically on all 14 built-in clips, all 2,847 published pack clips, and any future packs without an app update. Evaluated top-down from highest demand to lowest (so a hard multi-speaker or formal clip never slips into Phase 2 just because it is short):

| Assigned Phase | Rule (evaluated after smoothing + 1.45× call factor) |
|---|---|
| **Phase 5** | `clip.roles.size >= 2` (two-speaker unscripted calls), OR `clip.seconds > 90f`, OR `smoothedLoad > 3,500`, OR (`clip.file` contains `"-formal"` AND `smoothedLoad > 2,500`) |
| **Phase 4** | `clip.seconds > 45f`, OR `smoothedLoad > 2,200`, OR `pace.rate >= 3.7f`, OR `pace.clear < 70` |
| **Phase 3** | `clip.seconds > 20f`, OR `smoothedLoad > 1,200` |
| **Phase 2** | Otherwise: single speaker, `seconds <= 20f`, `smoothedLoad <= 1,200`, `rate < 3.7`, `clear >= 70` (primarily `-easy-4` clips) |
| *(Phase 1)* | **No unscripted native clips placed in Phase 1.** Visual-carried input only (`Watch`, `Book`, `Together`). |

*(Note: Phase 6 clips are not auto-assigned from IndicVoices alone unless flagged by future dialect/native-media packs; Phase 6 draws primarily from `shows.txt`, YouTube `Scene`s, and the hardest Phase 5 calls.)*

#### Phrases (`Curriculum.phrasePhase(phrase, common)`)
Determined by deck plus `maxWordRank` (the highest rank in `common.txt` among words in the masculine form; matching `Queue.kt:45`):

- **Phase 1:** None on Today. (Formulaic greetings happen live with a helper in `Together.HELLOS`.)
- **Phase 2:** Any phrase from everyday decks (`shehar`, `connect`, `grammar`, `feelings`) with `maxWordRank < 1,000` (currently a tiny pool — see §8 gap).
- **Phase 3:** `connect`, `grammar`, `shehar`, `feelings` (remaining phrases with `maxWordRank >= 1,000`), plus `tehzeeb` / `opinion` phrases with `maxWordRank < 1,500`.
- **Phase 4:** `tehzeeb` (`2..4`), `opinion` (`0..4`), `idioms` (`1..4`, remaining phrases).
- **Phase 5:** `register` (`3..4`, Urdu ↔ Hindi register lifting) and `poetry` (`3..4`, *sher-o-shayari* couplets).

#### Stories and Tales (`stories.txt`, `tales.txt`)
Using the existing `Story.load(common)` metric (`totalWords + 4 * uniqueWordsWithRank >= 2000`):
- **Phase 2:** 8 old Panchatantra fables (`credit.old == true`; 159–243 words, `load` 263–375, simple plot and familiar morals).
- **Phase 3:** 6 app short stories (`stories.txt`; 74–83 words, culturally rich) and the 9 easier Pratham Books (`credit.old == false`, `load <= 650`).
- **Phase 4:** The 8 longer Pratham Books (`credit.old == false`, `load > 650`: `munni`, `thoda`, `bazaar`, `moonchh`, `balla`, `chitthi`, `lunch`, `raza`).

#### Narrow Listening (`rounds.txt`)
Inherits the phase of its matched clips via `Rounds.all()` (already filtered by `aim.suits()`). Eligible on Today starting in **Phase 3** whenever at least `Rounds.FEWEST` (3) clips fit the learner's phase band.

### 5.3 Declarative phase metadata for curated files

Small curated files should carry an explicit phase tag (and optional `register: IntRange`, default `0..4`) rather than guessing from word frequencies (because pictures, gestures, and cultural context change real difficulty).

**Schema recommendation:** Add an optional backward-compatible phase column/tag where files already carry metadata, **or** keep a single concise `app/src/main/assets/languages/ur/phases.txt` lookup table if we want zero parser churn on existing text formats. On balance, **optional inline tags** are easier to keep accurate when editing `shows.txt`, `dialogues.txt`, or `books.txt`, and `CurriculumTest` enforces that every single id in every file resolves to a phase in `1..6`.

| File / Module | Placement | Basis |
|---|---|---|
| `watch.txt` | Level `1` → **Phase 1** (17 videos); Level `2` → **Phase 2** (11 videos); `register = 0..2` | Already carries maker's level; Hindi-leaning |
| `books.txt` | Books 1–5 (`read`, `count`, `fire`, `tall`, `croc`) → **Phase 1**; Books 6–11 (`tom`, `fruit`, `tingi`, `goat`, `wax`, `hippo`) → **Phase 2**; Urdu-voiced audio (`1..4` register; Hindi audio gap noted in §8) | Word count (26–93w vs. 97–288w), repetition, story arc |
| `Together` (`Together.kt`) | Zero-beginner (`none`) + Stage 1A/1B (meet, point, do, hello) → **Phase 1**; Stage 2 (name, picture scenes) → **Phase 1–2**; Stage 3 (wordless book/tale stories) → **Phase 2**; Stage 4 (helper's life stories, backlog) → **Phase 4** | Matches GPA Phases 1–4 directly; helper script follows `spectrum` |
| `make.txt` | `chai` → **Phase 2** (future routines tagged 2–3, `0..4`) | Procedural action-and-speech routine (GPA 2) |
| `dialogues.txt` | `makaan`, `bazaar`, `train`, `doctor` → **Phase 3** (`0..4`); `mehmaan` (`2..4`), `dost` (`1..4`), `rukhsat` (`2..4`) → **Phase 4** | Everyday errands vs. *tehzeeb*, *tum* intimacy, and three-round farewells |
| `real.txt` | `form` (`ne`, `need`, `can`, `do`, `used`, `if`, `karke`, `waala`, `lagna`, `milna`, `jo`, `karwaana`) → **Phase 3** (`0..4`); `talk` (`greet`, `on`, `again`, `wait`, `no`, `end`) → **Phase 3–4** (`1..4`); `say` (100 proverbs, couplets and cultural references) → **Phase 4–5** (`2..4`) | Grammar flooding (GPA 3), discourse repair, cultural idioms |
| `topics.txt` | Concrete personal (`0`, `2`, `6`, `10`, `11`) → **Phase 3** (`0..4`); reflective/abstract/persuasive (`1`, `3`, `4`, `5`, `7`, `8`, `9`) → **Phase 4–5** (`0..4`) | Concrete narration vs. counterfactuals, explanation, and debate |
| `shows.txt` | `sarangi`, `ibtedai` → **Phase 3**; `qissa`, `taxi`, `hyderabadi`, `qalai` → **Phase 4**; `storyjam`, `karachi`, `jyoti`, `nawab`, `urdunama`, `duniya` → **Phase 5**; `humtv`, `vivechana`, `urdubagh`, `teacher`, `lyricist`, `shabana` → **Phase 6** *(with `register`: `duniya`/`vivechana`/`jyoti` `0..2`, `urdunama`/`urdubagh`/`nawab` `3..4`, rest `0..4`/`1..4`)* | Length, dialect speed, register, and literacy density |
| `agent/activities.json` | `sla_you_play_me`, `sla_half_the_facts` → **Phase 3**; `sla_say_it_better`, `sla_find_the_holes`, `sla_prepare_for_real` → **Phase 4**; `sla_talk_it_through`, `sla_real_call` → **Phase 5** | Rehearsal/info-gap → deep story/gap finding → massaging native speech |

---

## 6. Learner placement and dynamic phase progression

### 6.1 Onboarding (`Welcome`)

Order the opening questions so the **Hindi–Urdu slider comes first** (or right after the greeting), because it sets smart defaults for the scripts, reading lessons, and the instructor's own language immediately:

1. **Where on the Hindi–Urdu spectrum?** The 5-stop slider (§3.1, default **`2` — Everyday Hindustani**). Sets `showHi`, `showUr`, `learnHi`, `learnUr`, script order, greeting, voice/ASR preference, and `teacher.txt` register on the spot.
2. **Can you read these?** `readsHi` / `readsUr` plus explicit confirmation of what to learn (`learnHi`, `learnUr`), with **Devanagari first** for `0..2` and **Nastaliq off by default** for `0..1`.
3. **Plain-language can-do placement (Phases 1–6):** Six plain-language choices (no jargon, no GPA/ALG names required inside the button labels):
   - **Phase 1 — Starting out:** "I'm new, or I only recognize a few greetings and words."
   - **Phase 2 — Pictures and simple stories:** "I catch slow, clear talk about what I can see, and simple stories."
   - **Phase 3 — Everyday talk:** "I handle simple everyday conversations and short stories on familiar topics."
   - **Phase 4 — Longer stories and life:** "I talk about my life, past events, and everyday work, though fast talk loses me."
   - **Phase 5 — Real unscripted talk:** "I follow most everyday talk between native speakers, including calls, with some gaps."
   - **Phase 6 — Out in the world:** "I follow fast speech, jokes, podcasts, and shows, and want to keep growing."
4. **Follow-up options (only when relevant):**
   - **If Phase 1 or 2:** Optional **"Listening-only start"** toggle (`listenOnly`): *"Just listen and understand at first, with no speaking or flashcard drills on Today. (Everything stays open in the Library.)"*
   - **If Phase 3–6:** Optional question: *"Do you understand much more than you can say?"* If yes, start `speakPhase` 1 phase below `listenPhase` (minimum 2).

**Backward compatibility with `Settings.level`, `Settings.lean`, and backups** (following [`backup-format.md`](backup-format.md)):
- Add **optional** fields to `Settings` in [`Store.kt`](../core/src/commonMain/kotlin/app/guftagu/Store.kt):
  - `phase: Int = 0` (`1..6`, or `0` if unset — falls back to legacy `level`: `1→1`, `2→3`, `3→4`, `4→5`, `0→0`)
  - `speakPhase: Int = 0` (`1..6`, clamped `<= phase`; `0` defaults to `phase`, or `1` when `listenOnly = true`)
  - `listenOnly: Boolean = false`
  - `phasePinned: Boolean = false` (true when user manually chooses a phase on `PhaseScreen` so automatic progression waits until they unpin)
  - `placed: Boolean = false` (true once they finish or skip the audio check)
  - `spectrum: Int = 2` (`0..4`, or derived on missing field from legacy `lean`: `"hi" → 1`, `"" → 2`, `"ur" → 3`)
  - `learnHi: Boolean = true`, `learnUr: Boolean = false` (derived on missing field from `spectrum` and `readsHi`/`readsUr`)
- Keep `Settings.level` written alongside `phase` (`1→1`, `2→1`, `3→2`, `4→3`, `5→4`, `6→4`) and `Settings.lean` written alongside `spectrum` (`0..1→"hi"`, `2→""`, `3..4→"ur"`) so older builds, `Votes.kt`, and backups stay valid.

### 6.2 Onboarding Step 2: an optional check by ear

Offered right after the can-do question, as **"Check by ear"**, with a **"Skip — start here"** button on every page. It uses recordings that come with the app, and shows no words until something has been heard whole (Rule R2). `PlacementCheck` gives a newcomer the same checks that `LevelCheck` gives someone moving up:

| To start at | They show that they can | With |
|---|---|---|
| **Level 2** | point at what they hear | 5 everyday words in the phone's voice, or pages of the level 1 picture books; 4 right |
| **Level 3** | point at what they hear | 5 pages of the level 2 picture books; 4 right |
| **Level 4** | follow a story after a little clarifying, and tell it back | `voices:chulha` or `voices:chadhna` |
| **Level 5** | follow two speakers after a little clarifying | `voices:mol`, or a downloaded call |

**The order:** start with the check for the level they picked (level 2 for *I'm new*, level 5 for the last two). Go up while they pass and down while they don't, and stop when it turns, or after three. They start at the highest level whose check they passed, or at level 1. Level 6 is always earned or chosen by hand.

*(All bundled recordings are from the Urdu archive, though much of their speech is shared. Checked Hindi recordings are flagged in §8.2.)*

- **Clean state:** Seed `Ability.at` to the gentle bottom of that phase's word band (e.g., Phase 1: 350, Phase 2: 750, Phase 3: 1,400, Phase 4: 2,400, Phase 5: 3,800, Phase 6: 5,200) **without** writing fake entries into `store.finished` or `store.heard`.

### 6.3 Multi-signal dynamic phase progression (`PhaseEngine`)

`Ability` should no longer depend solely on `store.heard`. Every meaningful comprehension completion feeds a small weighted signal into `Ability` (and `Lexicon`):
- Picture book round accuracy (`Book.keep()` already updates `Lexicon`; also nudge `Ability` gently within Phases 1–2).
- Beginner CI videos marked watched (light upward nudge in Phases 1–2).
- `Together` session results (helper-verified, strong signal within Phases 1–2).
- Stories/tales comprehension questions (`StoryScreen` first-try answers).
- Real voice ratings (`store.heard`, with smoothed short-clip load and 1.45× call factor).

**Advancement rules (requires sustained evidence — no single-day spikes, no hidden hour counters):**

| Transition | Readiness criteria (any primary path **plus** no recent `HARD` streak) |
|---|---|
| **1 → 2** | ≥ 4 Phase 1 `Book`s finished (≥ 70% ear match avg) **AND** (≥ 5 Level 1 `Watch` videos **OR** ≥ 3 `Together` Stage 1 sessions) — *OR* learner handles Phase 2 placement/preview clip comfortably |
| **2 → 3** | ≥ 3 Phase 2 `Book`s **OR** ≥ 3 Panchatantra fables **AND** ≥ 5 Phase 2 short clips rated `EASY`/`RIGHT` **AND** `Ability.words >= 1,100` *(speaking signal optional when `listenOnly = true`)* |
| **3 → 4** | ≥ 10 Phase 3 clips rated `EASY`/`RIGHT` (≥ 20s comfortable length) **AND** ≥ 3 Phase 3 stories/tales **AND** `Ability.words >= 2,100` **AND** (if not `listenOnly`: ≥ 2 dialogues or ≥ 1 `Tell`+`Retell`) |
| **4 → 5** | ≥ 15 Phase 4 clips rated `EASY`/`RIGHT` (≥ 45s comfortable length) **AND** `Ability.words >= 3,400` **AND** ≥ 2 `Round`s or ≥ 3 `Real` sets *(plus ≥ 1 `Life` telling or `Asking` encouraged, not blocking)* |
| **5 → 6** | ≥ 10 two-speaker calls / Phase 5 clips rated `EASY`/`RIGHT` (≥ 90s comfortable length) **AND** `Ability.words >= 4,800` **AND** ≥ 2 `Show`s completed |

**The first two moves up are earned by ear.** Level 2 is offered only after 20 hours of videos and *Keep listening* (never shown as a count), and at about ten minutes a day that is four months. Videos watched again on a later day count, so a learner who runs out of new ones can still get there ([goals.md](goals.md) shows how much there is). Leaving level 1 or 2 then takes a short check, `LevelCheck`: ten things heard and pointed at, eight right. Level 1 asks everyday words in the phone's voice, or picture-book pages without one; level 2 asks picture-book pages read by a person. Missing it holds the offer for a week. The learner can still change level by hand.

**The later moves are earned by the signs the guides name.** Leaving level 3 takes following a story after a little clarifying, and telling it back: hear it whole, go over it a line at a time with the words opened for no more than half the lines, hear it again, answer every question, then tell it aloud and tick the parts told, two in three. Someone who only listens, or speaks below level 3, isn't asked to tell. Leaving level 4 takes following two speakers in the same way. Leaving level 5 takes following them at once, with nothing to go over. Today offers these after the criteria above, and *Where you are* offers them at any time from level 3, since someone may be ready long before their record shows it. A recording used in one check isn't used in the next if there is another.

**Listening before reading.** The Growing Participator Approach takes up [reading in earnest in its third phase](https://growingparticipatorapproach.wordpress.com/an-idealized-program-six-phases-of-super-charged-activities/), and Brown's Automatic Language Growth began it [after about 400 hours](https://bradonomics.com/brown-autobiography/). So at levels 1 and 2 (`Settings.earFirst`) Today offers no letter lessons, a picture book ends without putting its words up, and videos without words on the screen are chosen first. Words can still be asked for with a tap, lessons stay open in the Library, and *Show me reading now* turns this off. Subtitles that are part of a video can't be hidden.

**Hysteresis and humane pacing:**
- **No flip-flopping:** Criteria must hold across at least 2 distinct active days before proposing advancement.
- **Warm phase-up card:** When ready, Today shows a celebratory card: *"You're ready for Phase N: [name]"* with two actions: **"Move up"** and **"Stay here a bit longer"** (snoozes prompt for 7 days). If `phasePinned = true`, Today never prompts automatically.
- **No silent demotions:** A rough week never knocks a learner back down a phase on their Roadmap. Instead, `Ladder` dials back intra-phase load (−15–20% words/length) after `HARD` ratings until things feel comfortable again. The learner can always step back manually on `PhaseScreen`.

---

## 7. The learning ramp and curve

The ramp operates on three timescales: **Days 1–7 onboarding**, **across Phases 1–6**, and **within each session / phase**.

### 7.1 Onboarding ramp (Days 1–7, Rule R1)

Introduce **at most one new activity kind per active day** for the first 5–7 active days, instead of throwing 4–5 kinds at the learner on Day 1:

| Active day | Phase 1 (default) | Phase 1 (`listenOnly`) | Phase 2 | Phase 3 | Phase 4 | Phase 5–6 |
|---|---|---|---|---|---|---|
| **Day 1** | `WATCH` (L1) or `BOOK` | `WATCH` (L1) or `BOOK` | `BOOK` or `WATCH` (L2) | `HEAR` (short clear clip) | `HEAR` (medium clip) | `HEAR` (long clip or call) |
| **Day 2** | + `BOOK` or `WATCH` | + `BOOK` or `WATCH` | + `TOGETHER` (Stage 2/3) or `STORY` (fable) | + `RECALL` (core phrases) | + `RECALL` (phrases/kept words) | + `RECALL` (kept words) |
| **Day 3** | + `TOGETHER` (Stage 1A/1B) | + `TOGETHER` (Stage 1 point/do) | + `HEAR` (ultra-easy ≤20s) | + `CONVERSE` (everyday) | + `STORY` (Pratham) or `VOICES` | + `VOICES` or `AGAIN` |
| **Day 4** | (+ `READ` if opted in) | + second `WATCH` / `BOOK` | + `MAKE` (chai) or `TRACK` | + `STORY` (app story) | + `CONVERSE` or `TELL` | + `TELL` / `SHOW` |
| **Day 5+** | Full Phase 1 rotation | Full Phase 1 input rotation | Full Phase 2 rotation | + `VOICES`, `REAL`, `TELL` | + `REAL`, `LIFE`, `ASK`, `SHELF` | + `LIFE`, `ASK`, `SHELF`, `REAL` (proverbs) |

*(At `spectrum = 0..1` without Hindi book audio yet, Day 1 favors `WATCH` Level 1 videos over Urdu-voiced `books.txt`.)*

### 7.2 Phase × Activity eligibility matrix and Nation's Four Strands

Covers all 20 activity kinds (the 12 existing in `Guide.kt` plus the 8 newly scheduled):

Legend: **Core** = regular Today pick · **Ramp** = occasional / late-phase preview · **Maint** = kept available in rotation for fluency/review · **—** = held back on Today (still open in Library per R4) · **(L)** = suppressed when `listenOnly = true`.

| Activity (`Act`) | Strand | Status today | Ph 1 | Ph 2 | Ph 3 | Ph 4 | Ph 5 | Ph 6 |
|---|---|---|---|---|---|---|---|---|
| `WATCH` (CI videos) | Input | **New in Guide** | Core | Core | — | — | — | — |
| `BOOK` (Picture books) | Input | Existing | Core | Core | — | — | — | — |
| `TOGETHER` (Helper 1–3, +4) | Input / Interact | **New in Guide** | Core *(1A–1B; point/do only if L)* | Core *(2–3; L skips narrate)* | — | Ramp *(Stage 4, backlog)* | — | — |
| `MAKE` (*Make chai*) | Input / Output | **New in Guide** | — | Core **(L→do only)** | Maint **(L→do only)** | — | — | — |
| `HEAR` (Real voices) | Input | Existing | — | Ramp *(≤20s easy-4)* | Core | Core | Core *(incl. calls)* | Core *(calls/hard)* |
| `AGAIN` (2nd listen / massage) | Input / Fluency | Existing | — | Ramp | Core | Core | Core | Maint |
| `VOICES` (Narrow listening) | Input | Existing | — | — | Core | Core | Core | Maint |
| `STORY` (Fables / Stories / Tales) | Input / Read | Existing | — | Core *(fables)* | Core *(short + easy PB)* | Core *(longer PB)* | Maint | — |
| `SHELF` (Listening shelf) | Fluency | **New in Guide** | — | — | Ramp | Core | Core | Core |
| `SHOW` (Podcasts / dramas) | Input | **New in Guide** | — | — | — | Ramp *(gentle)* | Core *(med-long)* | Core *(native)* |
| `TRACK` (Words shrink away) | Input / Study | **New in Guide** | — | Core *(once kept ≥3)* | Core | Core | Core | Maint |
| `RECALL` (Phrases & words) | Study | Existing | — | Ramp *(max_rank<1000; L→`:L` only)* | Core *(L→`:L`/`:W` only)* | Core *(L→no `:P`)* | Core | Maint |
| `READ` (Target script only; §3.2) | Study / Read | Existing | Ramp *(opt-in)* | Core *(opt-in)* | Core | Core | Maint | Maint |
| `REAL` (`form`, `talk`, `say`) | Study / Input | **New in Guide** | — | — | Core *(`form`/`talk`)* | Core *(`talk`/`say`)* | Core *(`say`)* | Maint |
| `CONVERSE` (Branching talks) | Output | Existing | — | — | Core **(L)** | Core **(L)** | Maint **(L)** | — |
| `TELL` (New telling, varied prompt) | Output | **New in Guide** | — | — | Core **(L)** | Core **(L)** | Core **(L)** | Maint **(L)** |
| `RETELL` (Say it again + fix) | Output / Fluency | Existing | — | — | Core **(L)** | Core **(L)** | Core **(L)** | Maint **(L)** |
| `SPEAK` (4/3/2 topics) | Output / Fluency | Existing | — | — | — | Core **(L)** | Core **(L)** | Maint **(L)** |
| `LIFE` (Three stories / 90d) | Output / Fluency | **New in Guide** | — | — | — | Core **(L)** | Core **(L)** | Core **(L)** |
| `ASK` (Ask someone's life) | Live Interact | Existing | — | — | — | Core **(L)** | Core **(L)** | Core **(L)** |

*Rule R7 guard on `TELL`:* Before adding `TELL` to Today, replace the single hardcoded `Telling.DAY` ("How was your day?") with a rotating bank of varied prompts (an odd moment, a person, a place, how something is made, an errand, a childhood memory), matching Thomson's warning in `docs/approaches.md:74`.

**Target strand balance (Nation's Four Strands, time share on Today):**
- **Phase 1:** ~85% visual CI input / ~15% optional helper TPR or script (0% forced output; 100% input if `listenOnly`).
- **Phase 2:** ~65% input / ~20% guided output & routines / ~15% light study (`Track`, simplest `:L` phrases, opt-in `READ`).
- **Phases 3–5:** Balanced ~25% meaning-focused input / ~25% meaning-focused output / ~25% form & recall study / ~25% fluency (`AGAIN`, `SHELF`, `RETELL`, `LIFE`, easy stories).
- **Phase 6:** ~50% real-world input & media / ~25% live interaction & long benchmark output / ~25% fluency & kept-word maintenance.

### 7.3 Micro daily curve and intra-phase i+1 slope

- **Within each session (order):**
  1. **Warm-up:** Light spaced recall (`RECALL` or `TRACK`) or a familiar `AGAIN` listen.
  2. **Peak new input:** Core comprehension item (`WATCH`, `BOOK`, `HEAR`, `VOICES`, or `STORY`) — always hidden text first (Rule R2).
  3. **Active use / output:** Hearing precedes speaking on the same theme (Rule R3): `CONVERSE`, `TELL`, `RETELL`, `SPEAK`, or `MAKE`.
  4. **Cool-down / world bridge:** Low-pressure `SHELF`, `SHOW`, or live-person prompt (`TOGETHER`, `ASK`).
- **Intra-phase i+1 slope:**
  - Target 90–95% known words on standard days (no overload).
  - **Labelled stretch:** 1 in 7–8 sessions (never two in a row). In the final ~20% of a phase, a stretch day may serve as a gentle preview of a next-phase activity (e.g., an ultra-short Phase 2 clip late in Phase 1, or a short clear Phase 5 call late in Phase 4).
  - **Automatic bounce-back:** After any `HARD` rating, drop target load by 15–20% on the next listening item and trigger the existing gentle-climb window in `Ladder.kt:96-103`.
  - **Lexical iceberg recycling (Rule R6):** Words met in `Book`s, `Together`, `Watch`, or kept from clips flow into `Lexicon` → `Track` → boosted in `Course.pick()` (`Why.WORDS`) so the learner hears the same word from multiple real voices before ever being asked to produce it.

---

## 8. Empirical content audit and gap analysis

All figures below were measured directly from `app/src/main/assets/languages/ur/` and `library/catalog.json` on 25 December 2026.

### 8.1 Measured inventory across Phases 1–6

| Phase | Content available right now | Measured volume & difficulty | Verdict |
|---|---|---|---|
| **1 — Here and now** | • `watch.txt` Level 1<br>• `books.txt` Books 1–5 (`read`, `count`, `fire`, `tall`, `croc`)<br>• `Together` Stage 1A/1B (`THINGS`, `COMMANDS`, `HELLOS`, `RESCUE`)<br>• Reading (`devanagari.txt`, `script.txt`) | • 17 videos (**87.7 min**; unreviewed for Hindi/Urdu fit)<br>• 5 books (**~2.5 min** total audio; 26–93 words, 13–47 unique)<br>• 19 objects, 14 commands, 2 greetings (5 words missing from `common.txt`: دروازہ، پتنگ، تالی، کان، ہنسنا)<br>• 12 Devanagari / 11 Nastaliq lessons | **Thin audio/picture depth.** Relies heavily on external YouTube (`watch.txt`) for volume; only ~2.5 min of offline Phase 1 book audio. |
| **2 — Building stories** | • `watch.txt` Level 2<br>• `books.txt` Books 6–11 (`tom`, `fruit`, `tingi`, `goat`, `wax`, `hippo`)<br>• `Together` Stage 2–3 (`Busy.PICTURES`, 6 books + 8 old tales)<br>• `make.txt` (`chai`)<br>• `tales.txt` 8 old Panchatantra fables<br>• `-easy-4` clips (≤20s, slow/clear subset)<br>• `phrases.txt` (`max_rank < 1,000`) | • 11 videos (**93.8 min**)<br>• 6 books (**~7.0 min** total audio; 97–288 words, 62–134 unique)<br>• 16 busy pictures, 14 story-build sets<br>• 1 routine (`chai`: 8 steps, 6 mistakes)<br>• 8 fables (159–243w, `load` 263–375)<br>• Subset of 1,010 `-easy-4` clips (226 min total)<br>• **Only 26 of 156 phrases** below max-rank 1,000 (6 in `[0,500)`, 20 in `[500,1000)`) | **Biggest cliff in the app.** Zero beginner dialogues, only 1 `Make` routine, only 26 simple phrases, no checked built-in clips with English & quiz designed specifically as Phase 2 bridges. |
| **3 — Shared stories & everyday talk** | • `stories.txt` (6 short stories)<br>• `tales.txt` easy Pratham Books (`load ≤ 650`)<br>• `dialogues.txt` (`makaan`, `bazaar`, `train`, `doctor`)<br>• `real.txt` `form` (6 sets) & `talk` (6 sets)<br>• `voices.txt` + `base` / `-easy-4` short-medium clips<br>• `rounds.txt` (61 prompts; ~40 with ≥3 speakers)<br>• `phrases.txt` (`connect`, `grammar`, `shehar`, `feelings`) | • 6 stories (74–83w each)<br>• 9 Pratham Books (254–433w, `load` 358–613)<br>• 4 dialogues (66–96w; p90 word ranks 2,135–4,556)<br>• 58 `form` lines, 21 `talk` lines (unchecked by ear)<br>• 19 phrases in `[1000,2000)`, 37 in `[2000,4000)`<br>• `topics.txt` concrete subset (5 topics) | **Strong core.** Good variety once `Guide.kt` schedules `Real`, `Tell`, and `Track`. Main gap: `Telling` lacks varied prompt bank (R7) and several dialogues use high-rank words. |
| **4 — Deep life sharing** | • `tales.txt` longer Pratham Books (`load > 650`)<br>• `voices.txt` + `base` packs (medium 45–90s)<br>• `dialogues.txt` (`mehmaan`, `dost`, `rukhsat`)<br>• `shows.txt` gentle subset (5 shows)<br>• `Life` (3 benchmark stories) + `Asking` (7 openers)<br>• `real.txt` `say` (100 proverbs and couplets)<br>• `topics.txt` reflective/abstract (7 topics) | • 8 Pratham Books (440–1,165w, `load` 752–2,001)<br>• 1,253 `base` clips (24.3 hrs; bulk sit in Phases 3–4)<br>• 3 dialogues (71–94w; p90 ranks 4,790–5,791)<br>• 5 gentle shows (3–23 min)<br>• 74 phrases in `[4000,6001)` across decks<br>• `Together` Stage 4: **not built** | **Very strong for solo listening.** Main gaps: `Together` Stage 4 (helper's own stories) and 4 units still lacking checked recordings (`home`, `friends`, `language`, `farewell`). |
| **5 — Native to native** | • `-calls-5` + `mol` + other 2-speaker calls<br>• `-6` longer monologues<br>• `-formal-6` formal Hindi/Urdu<br>• `shows.txt` medium-long subset (5 shows)<br>• `phrases.txt` `register` & `poetry`<br>• `Shelf` + `Again` / *What stopped you?* | • **620 two-speaker calls** across all packs (`-calls-5`: 152 clips, 3.9 hrs)<br>• `-6` long monologues: 389 clips (6.8 hrs)<br>• `-formal-6`: 43 clips (0.8 hrs)<br>• 5 shows (16–58 min / podcasts)<br>• `pace.txt`: 447 slow (`<2.6 wps`), 1,959 med, 463 fast (`≥3.7 wps`), 401 dim (`<70`) | **Deepest part of the library.** 39.5 hrs total across 49 packs (`2,847` clips). Needs ear-checking (`content-plan.md`), plus the 1.45× call factor so calls rank properly above monologues. |
| **6 — Out in the world** | • `shows.txt` full native subset (6 shows)<br>• YouTube `Scene` clipping<br>• Hardest Phase 5 calls & dialects<br>• `Asking` + `Life` benchmarks + `Shelf` | • 6 native shows (incl. BBC Hindi, HUM TV, Urdu Bagh, UT Austin interviews)<br>• "What do you need most?" priority card: **not built** | **Good external anchors.** Missing the GPA Phase 6 situation-scoring card (`approaches.md:359`). |

**Hindi vs. Urdu balance across the repo (verified):**

| Surface | Hindi-leaning | Urdu-leaning / shared | Balance verdict |
|---|---|---|---|
| `watch.txt` | **28 / 28** (181.5 min, *Comprehensible Hindi* + *bonsaipropaganda*) | 0 Urdu-specific videos | Gap on Urdu `3..4` end |
| `books.txt` | **0 Hindi audio** | **11 / 11 Urdu audio** (Storybooks Pakistan, 9.5 min; words like *waalid, waalida, masroof*) | **Major gap on Pure Hindi `0..1` end** for offline Phase 1 audio |
| `tales.txt` | 17 Pratham Books originated in Hindi | 8 shared Panchatantra fables | Strong for `0..3` |
| `voices.txt` | **0 checked Hindi-archive clips** | **14 / 14** Lucknow Urdu archive | Gap on checked `0..1` clips & placement probes |
| `library/catalog.json` | 902 Hindi-filed clips (incl. 43 `-hindi-formal-6`) | 1,945 Urdu-filed clips (many shared everyday speech) | Good raw volume on both sides |
| `phrases.txt` / `dialogues.txt` / `stories.txt` | Shared everyday core inside several decks | Skew Lucknow Urdu (`tehzeeb`, `register`, `poetry`, `nawab`, `mehmaan`) | Gap on Hindi-leaning politeness/register & everyday dialogues |
| `teacher.txt` / `urdu.txt` | Devanagari is transliterated Urdu | Written for Lucknow Urdu | **Top UX gap** for `0..2` learners (§3.3) |

**Totals verified across the repo:** `common.txt` 6,000 forms · `watch.txt` 28 videos (181.5 min) · `books.txt` 11 books (9.5 min) · `stories.txt` 6 · `tales.txt` 25 (8 old + 17 Pratham) · `dialogues.txt` 7 · `phrases.txt` 156 (9 decks) · `topics.txt` 12 · `real.txt` 18 blocks (6 talk, 6 form, 6 say) · `rounds.txt` 61 prompts · `shows.txt` 16 · `voices.txt` 14 checked clips · `library/catalog.json` 49 packs / 2,847 clips / 39.5 hrs · `pace.txt` 2,869 entries · `agent/activities.json` 6 activities.

### 8.2 Prioritized content gaps (in order of learner impact)

1. **Hindi–Urdu parity for instructor, UI, and audio:**
   - Write the 3-register `teacher.txt` (`hi` / `both` / `ur`) and add a natural Hindi/Hindustani Devanagari UI column for No-English mode so `spectrum = 0..2` learners stop hearing/seeing transliterated Urdu (*कुतुबख़ाना, मश्क़, मौज़ू*).
   - Add Hindi audio for Phase 1 picture books or slow Hindi picture descriptions (`0..1` offline Phase 1 audio), and add Urdu CI videos to `watch.txt` for `3..4`.
   - Promote checked Hindi-archive clips into `voices.txt` (including Phase 2–4 placement probes).
   - Add Hindi-friendly everyday dialogues and a Phase 2–4 Hindi register/idioms complement alongside Urdu `tehzeeb`, `register`, and `poetry`.
2. **Phase 1 visual/audio depth:**
   - Package the 9 CC BY-NC beginner books already identified in [`comprehensible-input.md`](comprehensible-input.md) as a separate clearly labelled pack.
   - Expand `Together.THINGS` and `COMMANDS` from 19 objects / 14 commands to ~60–80 in GPA "Dirty Dozen" sets, and add or alias the 5 words missing from `common.txt` (دروازہ، پتنگ، تالی، کان، ہنسنا).
   - Record 15–20 slow, clear picture-description audio clips of our own (shared everyday speech, no studio stiffness).
   - Have a Hindi/Urdu speaker watch and prune `watch.txt` (28 videos) to verify suitability and accurate Level 1 vs. Level 2 order.
3. **Phase 2 bridge (biggest current cliff):**
   - Add 4–5 more `Make` routines (e.g., making roti/dal, packing a bag, getting ready to go out, setting a table for a guest).
   - Write 3–4 simple Phase 2 dialogues restricted mostly to the top ~800–1,000 words (greeting a shopkeeper, asking directions, ordering water/chai, saying how you feel).
   - Add a small Phase 2 everyday phrase deck (30–40 high-frequency survival phrases) so `RECALL` doesn't jump straight into rank-6,000 *tehzeeb*.
   - Promote 6–8 ultra-clear short `-easy-4` recordings into `voices.txt` with checked English, roman, and gist questions.
4. **Phase 3–4 structural gaps:**
   - Create a varied prompt bank for `TELL` (Rule R7) covering odd moments, people, places, processes, and errands.
   - Build `Together` Stage 4 (the helper's own stories, per [`practise-with-someone.md`](practise-with-someone.md)).
   - *Done:* six more `Ten real lines` forms (*karke*, *waala*, *lagna*, *milna*, *jo*, *karwaana*).
   - Add checked recordings for the 4 units that currently have zero (`home`, `friends`, `language`, `farewell`) and native recordings for `welcome` and `friends`.
5. **Phase 6:**
   - Build **"What do you need most?"** situation-priority card (`approaches.md:359`) so advanced learners can tilt Today toward the situations that matter most and go worst.

---

## 9. Architecture and phased implementation roadmap

Once this specification is reviewed and approved, implementation splits cleanly into four incremental milestones (each independently testable and shippable):

### Milestone 1 — Core curriculum, spectrum & difficulty model (`core/` + audit tool)
- Add `Phase.kt` (Phases 1–6 with plain names, descriptions, vocabulary bands, legacy `Settings.level` mapping).
- Add `Curriculum.kt` (clip phase classifier, phrase phase classifier, story/tale phase classifier, declarative lookup for curated items, unit entry-phase and `register: IntRange` lookup).
- Benchmark both the short-clip token-skip formula and `Lexicon.chance()` expected coverage on all 14 checked clips + 50 library clips, adopt whichever ranks cleaner in `Clip.need()` (`Content.kt`), and add the `1.45×` multiplier in `hard()` (`Ladder.kt`) when `roles.size >= 2`. Replace `Ladder.kt:43-44`'s binary `±20s` register penalty with smooth `spectrum` distance cost.
- Add optional backward-compatible fields to `Settings` in `Store.kt` (`phase`, `speakPhase`, `listenOnly`, `phasePinned`, `placed`, `spectrum`, `learnHi`, `learnUr`) and update [`backup-format.md`](backup-format.md) + `backup-1.11.json` compatibility test.
- Add `tools/library/ramp_audit.py` (or `--phases` mode in [`coverage.py`](../tools/library/coverage.py)) printing phase × register × content counts for every pack and asset file.
- Add `CurriculumTest.kt` verifying 100% of items across every content file have a valid phase `1..6` and register range `0..4`, and asserting sanity invariants (`mol` ranks harder than `order`, `pahaad` no longer scores harder than `shumal`, no native clip is placed in Phase 1).

### Milestone 2 — Phase-aware & slider-aware Today (`core/`)
- Add `PhaseEngine.kt` (multi-signal `Ability` updates from books, videos, `Together`, stories, and clips; phase-readiness evaluator with 2-day hysteresis and snooze; no silent demotions).
- Expand `Guide.kt` with the 8 newly scheduled `Act` values (`WATCH`, `TOGETHER`, `MAKE`, `REAL`, `TRACK`, `TELL`, `SHOW`, `SHELF`), the Phase × Act eligibility matrix, `listenOnly` suppression, `spectrum` register filtering, Days 1–7 onboarding ramp, session ordering (Warm-up → Peak input → Active output → Cool-down), and rotated `TELL` prompt bank (Rule R7).
- Update `Course.scripts()` (`learnHi` / `learnUr`, one script at a time, Devanagari first for `0..2`), `Sound.kt` (`hearing()` selects `hi-IN` first for `0..2`, `ur-IN` first for `3..4`), and `Telling.kt` (`Report.of` matches `spectrum`).
- Gate `Course.now()`, `Course.pick()`, and `Queue.build()` by `listenPhase` / `speakPhase` / `listenOnly` / `spectrum` (keeping the Library completely open per Rule R4).
- Add 60-day simulated learner tests in `GuideTest.kt` / `PhaseEngineTest.kt` across five archetypes: Phase 1 Pure Hindi (`spectrum = 0`, `listenOnly`), Phase 1 default (`spectrum = 2`), Phase 3 heritage listener (`listenPhase = 4`, `speakPhase = 2`), Phase 4 Urdu-leaning (`spectrum = 3..4`), and Phase 5 caller.

### Milestone 3 — Slider, placement check, instructor registers & Roadmap UI (`core/` + `ui/` + assets)
- Add 3-register `teacher.txt` (`hi` / `both` / `ur`) and add natural Hindi/Hindustani Devanagari UI strings for No-English mode (verified by `UrduTextTest` and no-English mode tests).
- Reframe app-facing copy around **"Everyday Hindi and Urdu"** with Lucknow highlighted as one regional voice toward the Urdu end (updating Welcome, README/store strings when ready).
- Update `Scripts()` (`Ui.kt:200-201`) to render Devanagari above Nastaliq when `spectrum <= 2`, and remove unconditional Nastaliq badges in `HomeTabs.kt`, `Library.kt`, `Practice.kt`, and `WordPage.kt` when `showUr = false`.
- Add `PlacementCheck.kt` (3–4 probe adaptive offline staircase using bundled `books/` + `voices/`, placing one step below ceiling without polluting `finished` or `heard`).
- Update `Welcome` (`HomeTabs.kt`) to lead with the 5-stop discrete Hindi–Urdu slider, explicit script learning picker (no forced Nastaliq), 6 plain-language can-do phases, optional ALG **"Listening-only start"** toggle, optional listening-vs-speaking question, and optional **"Check by ear"** flow.
- Add `PhaseScreen.kt` (6-phase Roadmap, plain-language "what's becoming possible" progress per Rule P6, `listenOnly` toggle, manual `phasePinned` switch, link to the 13 thematic units).
- Integrate the compact **"Where you are"** card near the top of `Today` (opening `PhaseScreen`) while keeping **"The whole course"** at the bottom, plus the warm phase-up milestone card on `Today`, phase badges on `Library` / `CourseScreen`, and slider + phase controls in `ProgressTab` and `TogetherScreen`.
- Update `NavigationTest`, `SharedScreensTest`, and verify recordings-only languages still open cleanly (`RecordingsOnlyScreensTest`).

### Milestone 4 — Content gap closure & Web / Agent sync
- Close top Hindi–Urdu parity and Phase 1–2 content gaps (§8.2): Hindi offline beginner audio / books, Urdu CI videos in `watch.txt`, checked Hindi clips in `voices.txt`, CC BY-NC beginner book pack, more `Make` routines, simple Phase 2 dialogues, Phase 2 survival phrase deck (30–40 phrases), varied `TELL` prompts, and Hindi register/idioms complement.
- Sync `web/` (`Web.kt` + `web/src/app.js`) with the 6 phases, 5-stop slider, `learnHi`/`learnUr`, `listenOnly`, and placement check.
- Sync `agent/` (`server.py`, `agent/remote/src/talk.js`, `agent/activities.json`) so the AI assistant reads and writes phase + slider metadata (`phase`, `speakPhase`, `listenOnly`, `spectrum`) and adapts its own language register and picks.

---

## Settled decisions

All six review questions were resolved on 25 December 2026:

1. **Six phase names:** Keep *Here and now · Building stories · Shared stories & everyday talk · Deep life sharing · Native to native · Out in the world*.
2. **Phase 2 survival phrase deck:** Ship Milestone 1 with the 26 existing simple phrases (`max_rank < 1,000`), then write the 30–40 phrase Phase 2 survival deck in Milestone 4.
3. **Roadmap placement on Today:** Show a compact **"Where you are"** phase card near the top of Today (opening `PhaseScreen` with links to all 13 units) and keep **"The whole course"** at the bottom.
4. **Clip difficulty smoothing (`Clip.need()`):** Benchmark both the token-skip formula and `Lexicon.chance()` expected coverage on all 14 checked clips + 50 library clips in Milestone 1 and adopt whichever ranks cleaner.
5. **Hindi–Urdu slider control:** Five labeled discrete stops (`0..4`: *Pure Hindi · Mostly Hindi · Everyday Hindustani · Mostly Urdu · Pure Urdu*).
6. **App identity & Lucknow's role:** Reframe the app around **"Everyday Hindi and Urdu"** with Lucknow highlighted as one regional voice toward the Urdu end.
