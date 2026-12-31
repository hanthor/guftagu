# Original 7-section Visual Lexicon spec & asset schema

**Status:** Design specification — Wave 1 builds on the 12 original South Asian wordless strips already shipped under [`app/src/main/assets/languages/ur/strips/`](../app/src/main/assets/languages/ur/strips/).

Related docs: [GPA × ALG framework & audit](gpa-alg-framework.md) · [Phase 1 & 2 content spec](phase1-phase2-content.md) · [Practise with someone](practise-with-someone.md) · [Nurturer pairing & private life stories](nurturer-pairing.md) · [Multi-language expansion](multi-language.md).

> **Copyright & originality rule:** All illustrations, layouts, prompts, and word lists built under this spec are **100% original, open-art, culturally native South Asian scenes** reusable across languages. Zero images, scans, page crops, or verbatim text from *Lexicarry* (Pro Lingua Associates) or any other copyrighted picture book may be copied or traced into this repository. Only the high-level 7-category pedagogical taxonomy inspires our structure.

---

## 1. Core design goals

- **Zero baked-in text or numbers:** Every panel, grid tile, operation frame, and scene spread is completely wordless so one illustration bundle serves all five Hindi–Urdu spectrum stops (`0..4`) and every future language (`docs/multi-language.md`).
- **Culturally native South Asian everyday life:** Chai stalls, courtyards, kitchens, auto-rickshaws, bazaars, pharmacies, monsoon streets, weddings, train platforms, and village/city homes — never generic North American stock scenes or 1980s props (no rotary phones, cassette decks, or vending machines).
- **Interactive app mechanics over static printed pages:**
  - **Empty speech bubbles** on *Functions* panels signal who speaks and in what turn order without baking any text into the art.
  - **Normalized `(x, y)` tap hotspots** on *Places* spreads replace baked-in numbered labels, unlocking live Phase 1–2 pointing, naming, barrier placement, and `LearnerTap` mirroring across two paired phones.
  - **Dual-role reuse:** One shared asset pack drives solo listening/sequencing (`listenOnly`-safe), 1-phone `Together`, and Phase 2 2-phone split-role `PairedTogetherScreen` with 1-tap `PanelRecording` narration beaming into **Personal recordings**.

---

## 2. The 7 sections mapped to Guftagu & GPA × ALG

| # | Section | Visual mechanic & art rules | GPA × ALG sub-phases | Canonical archetypes | Solo / 1-phone / 2-phone modes | `listenOnly` behavior |
| --- | --- | --- | --- | --- | --- | --- |
| **1** | **Functions** *(everyday conversational turns)* | 2–4 panel comic strips (`480×480` JPEG per panel) with **empty rounded speech bubbles** (no text) showing speaker turns, posture, and emotion. | `2A`, `2B`, `3A` | `pragmatic_strips`, `power_tools_rescue` | **Solo:** listen unseen → sequence shuffled panels → read along with `Times`.<br>**1-phone:** talk through turns & ask *"how else?"*<br>**2-phone:** synced panels + 1-tap `PanelRecording` beaming. | Audio-only comprehension & panel ordering; zero forced speaking. |
| **2** | **Sequences** *(action chains & everyday mishaps)* | 3–6 panel cause-and-effect stories with no speech bubbles (e.g., searching for lost keys, slipping in rain, power cut, phone battery dying, preparing for guests). | `1B`, `2A`, `2C` | `wordless_story_2a`, `clarifying_recording_2b` | **Solo:** listen to past-tense narration → drag panels into order.<br>**1-phone / 2-phone:** present-tense page build → Step 6 nurturer past-tense recap beamed to **Personal recordings**. | Listens to helper/audio sequence and orders panels without speaking. |
| **3** | **Related Actions** *(fine-verb contrast grids)* | 6–12 square tiles showing subtle variations of a single action family in identical framing (e.g., *cut/slice/chop/peel/tear*, *wash/rinse/wipe/scrub/sweep/mop*, *carry/hold/lift/drag/hand over*, *walk/stroll/hurry/limp/tiptoe*). | `1B`, `2A`, `2B` | `dirty_dozen`, `photos_pronouns_si` | **Solo:** hear verb → tap matching tile (4-choice grid).<br>**1-phone / 2-phone:** live `LearnerTap` mirror on nurturer phone + quick TPR miming. | Pure ear-to-image pointing; no output required. |
| **4** | **Operations** *(step-by-step routines)* | 6–10 numbered-by-slot frames matching existing `make.txt` procedural routines (*making chai*, *nimbu pani*, *aloo paratha*, *packing for a train*, *buying vegetables*, *changing a bulb*, *washing pans*, *morning routine*). | `2A`, `2C` | `procedural_routines` | **Solo:** hear step → tap next frame / assemble routine.<br>**1-phone / 2-phone:** step-by-step narration with `PanelRecording` beaming per step. | Runs Stage 1 (listen & order check) without forcing speaking. |
| **5** | **Topics** *(concrete semantic spreads & Dirty Dozen packs)* | Wordless icon/tile sets across concrete domains (kitchen tools, spices/food, clothing, body, vehicles, animals, weather, colors/textures, shapes/numbers, relations) plus minimal-pair contrast cards. | `1A`, `1B` | `dirty_dozen`, `phonemic_acuity` | **Solo:** `PointScreen` ("Look & Listen") with dual Hindi/Urdu audio.<br>**1-phone / 2-phone:** Rough-and-Ready Dozen 2-then-+1 cadence + `LearnerTap` barrier games. | Core silent input spine (`noReading` default). |
| **6** | **Places** *(wide interactive scene boards)* | Full-width South Asian cutaway/street spreads (`1280×960` WebP/JPEG) with **normalized `(x, y, r)` interactive hotspot coordinates** stored in JSON — never baked-in numbers (*Kitchen*, *Courtyard / Living Room*, *Bazaar Stall*, *Street Corner / Auto Stand*, *Train Platform*, *Pharmacy*, *Terrace*, *Office / Study*). | `1A`, `1B`, `2B`, `3A` | `dirty_dozen`, `barrier_info_gap` | **Solo:** tap objects to hear name/sentence or find-by-ear.<br>**2-phone:** barrier *Town/Room placement* & *Spot-the-Difference* using `LearnerTap` coordinate mirroring. | Tap-to-listen and find-by-ear without speaking. |
| **7** | **Proverbs & Sayings** *(South Asian idioms)* | Single-frame whimsical/literal visual vignettes (`640×480` JPEG) illustrating **authentic Hindi–Urdu *muhaavre* and *kahaavatein*** (linked to `SayingsScreen` and cultural discussions — *not* translations of Western English idioms). | `3B`, `3C`, `4` | `graded_bridge_stories`, `cultural_idioms` | **Solo:** inspect picture → hear literal story + idiomatic meaning → read both registers.<br>**1-phone / 2-phone:** nurturer shares a real-life story where the saying fits (`PanelRecording` → **Personal recordings**). | Listen to idiom + origin story; discussion optional. |

---

## 3. Art craft rules (strict checklist)

1. **Zero text inside pixels:** No Latin, Devanagari, Nastaliq, street signs, labels, menu text, or numerals baked into any image. The one exception is the number packs, where the figure on a card, a note or a price tag is what is being learnt; `Drawings.kt` writes it. Speech bubbles in *Functions* are blank white rounded ovals with a clear tail pointing at the active speaker.
2. **Consistent character & linework style:** Clean ink-and-watercolor / warm flat-gouache South Asian editorial style matching our existing 12 `strips/*.jpg` so packs feel cohesive across all 7 sections.
3. **High-contrast silhouettes:** Clear figure-ground separation so 4-up grids and 2×2 `POINT` screens remain instantly readable on 360 dp budget Android screens and at 1.5× font scale.
4. **Inclusive, regionally natural details:** Diverse ages, attire (kurta-pajama, salwar-kameez, sari, shirt-trousers), everyday Indian & Pakistani settings, avoiding stereotypes or region-exclusive religious/political symbols unless a specific festival pack requests them.
5. **Pack-ready file budgets:**
   - Panel / tile / card: `480×480` WebP/JPEG (~25–50 KB each).
   - Wide *Places* spread: `1280×960` WebP/JPEG (~90–140 KB each).
   - Proverb vignette: `640×480` WebP/JPEG (~45–70 KB each).
   - Keep starter art light inside the base APK; ship Waves 2–3 through the existing SHA-256-verified `Packs` / `catalog.json` pipeline.

---

## 4. Language-agnostic asset schema

Aligned with [multi-language.md](multi-language.md), artwork metadata lives **outside** `assets/languages/<code>/` so adding a new language requires zero duplicate image bytes or Kotlin edits.

### 4.1 Shared visual catalog (`assets/visual_lexicon/catalog.json`)

```json
{
  "version": 1,
  "items": [
    {
      "id": "fn_guest",
      "section": "functions",
      "subPhase": "2A",
      "panels": [
        { "path": "strips/guest-01.jpg", "bubbles": [{ "speaker": 0, "x": 0.62, "y": 0.22 }] },
        { "path": "strips/guest-02.jpg", "bubbles": [{ "speaker": 1, "x": 0.35, "y": 0.20 }] },
        { "path": "strips/guest-03.jpg", "bubbles": [{ "speaker": 0, "x": 0.60, "y": 0.22 }] },
        { "path": "strips/guest-04.jpg", "bubbles": [{ "speaker": 1, "x": 0.38, "y": 0.22 }] }
      ],
      "tags": ["hospitality", "greeting"]
    },
    {
      "id": "pl_kitchen",
      "section": "places",
      "subPhase": "1A",
      "image": "places/kitchen.webp",
      "hotspots": [
        { "id": "stove", "x": 0.28, "y": 0.56, "r": 0.08 },
        { "id": "pot", "x": 0.31, "y": 0.44, "r": 0.06 },
        { "id": "tap", "x": 0.72, "y": 0.50, "r": 0.07 },
        { "id": "fridge", "x": 0.86, "y": 0.42, "r": 0.11 }
      ],
      "tags": ["home", "kitchen"]
    },
    {
      "id": "ra_clean",
      "section": "related_actions",
      "subPhase": "2A",
      "tiles": [
        { "id": "sweep", "path": "actions/clean-01.webp" },
        { "id": "mop", "path": "actions/clean-02.webp" },
        { "id": "wipe", "path": "actions/clean-03.webp" },
        { "id": "scrub", "path": "actions/clean-04.webp" },
        { "id": "rinse", "path": "actions/clean-05.webp" },
        { "id": "dust", "path": "actions/clean-06.webp" }
      ],
      "tags": ["verbs", "home"]
    }
  ]
}
```

### 4.2 Per-language text & prompt overlay (`assets/languages/<code>/visual_lexicon.txt`)

Pipe-delimited plain text matching Guftagu's existing asset conventions (`urdu.txt`, `course.txt`, `make.txt`), keeping zero English dependency for nurturers:

```text
# section | id | slot | ur | hi | ro | en | register_tag
functions | fn_guest | title | مہمان کا استقبال | मेहमान का स्वागत | mehmaan ka swaagat | Welcoming a guest | shared
functions | fn_guest | helper_0 | دروازے پر مہمان آیا ہے۔ میزبان کیا کہے گا؟ | दरवाज़े पर मेहमान आया है। मेज़बान क्या कहेगा? | darwaaze par mehmaan aaya hai. mezbaan kya kahega? | A guest has arrived at the door. What would the host say? | shared
places | pl_kitchen | stove | چولہا | चूल्हा | choolha | stove | shared
places | pl_kitchen | tap | نل | नल | nal | tap | shared
related_actions | ra_clean | sweep | جھاڑو لگانا | झाड़ू लगाना | jhaadoo lagaana | to sweep | shared
related_actions | ra_clean | mop | پونچھا لگانا | पोंछा लगाना | ponchha lagaana | to mop | shared
```

- **`register_tag`** (`shared` | `hi` | `ur`): lets the 5-stop Hindi–Urdu spectrum slider (`0..4`) surface preferred phrasing without duplicating images.
- **Compatibility with existing `Together.STRIPS`:** The 12 existing strips (`guest`, `chai_stall`, `directions`, `bazaar`, `spill`, `borrow`, `auto`, `pharmacy`, `powercut`, `rain`, `wrong_order`, `farewell`) map directly to `functions` IDs `fn_<id>` with zero file renames required.
- **Future `ramp_audit.py` integration:** Audit checks verify every `catalog.json` item has valid image dimensions, zero missing language overlay lines, sub-phase coverage, and `register_tag` parity across `R0..R4`.

---

## 5. Phased content generation backlog

| Wave | Scope | Total new assets | Unlocks |
| --- | --- | --- | --- |
| **Wave 1 — Everyday breadth & interactive boards** | • **+24 Functions strips** (12 shipped → **36**, adding greetings by time of day, polite declines, phone calls, apologies, warnings, compliments, condolences, congratulations, asking for change, clarifying misunderstandings, asking permission, comforting)<br>• **4 Places spreads** with normalized hotspots (*Kitchen*, *Living Room / Courtyard*, *Bazaar Stall*, *Street Corner / Auto Stand*) | 96 strip panels + 4 spreads | Full Phase 1B–2A barrier info-gap & 36-domain pragmatic coverage |
| **Wave 2 — Action chains, verb contrasts & routines** | • **12 Sequences** (4–6 panels each: losing keys, slipping/falling, phone battery dead, power cut repair, preparing for guests, catching a train, getting caught in a storm, doctor visit)<br>• **6 Related Actions verb grids** (6–8 tiles each: *clean*, *cut/cook*, *carry/hold*, *move/walk*, *break/fix*, *look/listen*)<br>• **7 Operations** paired 1:1 with expanded `make.txt` routines (*nimbu pani*, *roti/paratha*, *train packing*, *table setting*, *vegetable shopping*, *morning routine*, *washing dishes*) | ~60 sequence panels + ~42 action tiles + ~48 operation frames | Full Phase 2A–2C story chains, fine-verb comprehension, and `listenOnly` `make.txt` visual mode |
| **Wave 3 — Topics & South Asian Proverbs** | • **12 Topics packs** aligned to `phase1-phase2-content.md` Dirty Dozen spine (expanding `Together.THINGS` from 19 to ~360–450 items)<br>• **+4 Places spreads** (*Train Platform*, *Pharmacy*, *Rooftop Terrace*, *Office / Classroom*)<br>• **24 illustrated South Asian Proverbs & Sayings** (*muhaavre* / *kahaavatein* linking to `SayingsScreen`) | ~360+ topic tiles + 4 spreads + 24 vignettes | Complete Phase 1A–4 original open-art Visual Lexicon distributed via downloadable `Packs` |

---

## 6. Next engineering step when Wave 1 art begins

1. Add a lightweight KMP parser (`VisualLexicon.kt`) in `:core` reading `catalog.json` + `visual_lexicon.txt`.
2. Add a reusable `HotspotBoard` composable in `:ui` that maps normalized `(x, y, r)` taps on *Places* spreads directly into `LearnerTap` (extending `PairedSession` from `Doing.POINT` picture IDs to hotspot IDs over the same `LEARNER_TAP` frame).
3. Add a solo listening/sequencing screen for *Functions*, *Sequences*, and *Operations* reusing `strips/*.jpg` and downloadable `Packs`.
