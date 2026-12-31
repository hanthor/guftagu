# Multi-language expansion architecture

**Status:** Forward-looking architecture spec — not implementing now. Defines low-cost design guardrails so upcoming work (Nurturer pairing, Phase 1–2 content, offline ASR) stays expansion-ready without slowing down Hindi and Urdu.

Related specs: [Curriculum ramp](curriculum-ramp.md) · [Phase 1–2 content](phase1-phase2-content.md) · [Nurturer pairing & private life stories](nurturer-pairing.md).

---

## 1. What Guftagu already supports (verified baseline)

Guftagu already has meaningful multi-language groundwork:
- **Per-language asset folders:** `assets/languages/<code>/` via `Language.folder(code)` (`core/src/commonMain/kotlin/app/guftagu/Language.kt`), enforced by `LanguageTest.everyContentFileIsInALanguagesFolder`.
- **`language.txt` manifest:** Declares `name`, `parts` (`recordings` | `course`), `scripts`, `voices`, and `places`.
- **Working recordings-only mode:** When `"course"` is absent from `parts` (`Language.course == false`), Guftagu hides course-only screens and runs cleanly on recordings + word help. This is verified end-to-end by `core/src/jvmTest/kotlin/app/guftagu/RecordingsOnlyTest.kt` against `core/src/jvmTest/resources/languages/bn/`.
- **Multi-script alignment foundation:** `Bengali` normalization in `Language.kt` and consonant-bone matching in `Follow.kt` already handle scripts beyond Urdu and Devanagari.

---

## 2. Audit of current Hindi–Urdu hardcodings

These are the concrete places coupled to Hindi and Urdu today. Knowing the exact surface keeps future refactoring surgical:

| File / symbol | Current coupling | Why it matters later |
| --- | --- | --- |
| `core/.../Content.kt` (`Line`) | Fixed `(ur, hi, ro, en)` field names | Other languages have 1 script (e.g., Spanish), or a different pair (e.g., Gurmukhi + Shahmukhi Punjabi, Arabic dialects) |
| `core/.../Reading.kt` (`Script`) | Fixed enum `{ DEVANAGARI, NASTALIQ }` | New languages need arbitrary script IDs, RTL flags, and font mappings |
| `core/.../Phase.kt` (`Spectrum`) & `Store.kt` (`Settings`) | 5-stop Hindi–Urdu slider, `hindiFirst`, `readsHi`/`readsUr`, `learnHi`/`learnUr`, `showHi`/`showUr`, `urduOnly` | Monocentric languages need 0 slider stops; diglossic pairs may want 2–5 custom stops |
| `core/.../Sound.kt` (`Voice`, `Cast`, `hearing`) & `app/.../Speech.kt` (`Speaker`, `Listener`) | Hardcoded `URDU`/`HINDI` and `hi-IN`/`ur-IN`/`ur-PK` | TTS/ASR locale lookup should come from `language.txt` |
| `core/.../Roman.kt` & planned `ScriptLink.kt` | Devanagari-only romanization & Hindi↔Urdu conversion | Single-script languages need a no-op converter; other scripts need their own rules |
| `core/.../Dictionary.kt` & `Content.words()` | Hardcoded Arabic, Devanagari, and Bengali Unicode ranges + `urKey`/`hiKey` | Tokenization and normalization must be pluggable per language |
| `core/.../Together.kt` & `ui/.../TogetherScreen.kt` | Hindi/Urdu `THINGS`, `COMMANDS`, `Busy.PICTURES` and `STRIPS`, in `core/src/texts/sittings.txt` but the same for every language, and hardcoded `TIPS` and `Say` | Moving these into asset files unlocks every new language with zero Kotlin edits |
| `ui/.../Ui.kt` (`Fonts`, `Urdu()`, RTL check) & `core/.../Words.kt` | Fixed `Nastaliq`/`Mukta` fonts and `urdu.txt` / `hindi.txt` filenames | Needs per-script font lookup and generic immersion string filenames |
| `core/.../Store.kt` & `app/.../MainActivity.kt` | Single `progress.json` and `filesDir/packs/` root | Multi-language learners need isolated progress, packs, peers, and stories per language |

---

## 3. Incremental language onboarding tiers

New languages do not need to launch with a 6-phase course on day one. Each tier builds additively on the last:

| Tier | What you add | What immediately works |
| --- | --- | --- |
| **Tier 0 — Shared visual library (`art/`)** | Wordless illustrations (Dirty Dozen, Lexicarry strips, tabletop boards, Spot-the-Difference, wordless story arcs) | Shared across **every** language with zero re-drawing |
| **Tier 1 — Recordings + dictionary + nurturer pack** *(minimum viable language)* | `language.txt`, `dictionary/words.tsv` (Wiktionary), `common.txt`, optional `voices.txt`/packs, optional `sherpa-onnx` ASR model ID (AI4Bharat IndicConformer covers all 22 Indian languages; Whisper covers 90+ world languages) | `ClipScreen`, `WordPage`, `Shelf`, **Learner Audio Import**, and **Nurturer Pairing + Life Stories** |
| **Tier 2 — Phase 1 & Phase 2 course pack** | `dirty-dozen.txt`, `together.txt`, `strips.txt`, `books.txt`, `watch.txt`, `make.txt`, immersion UI strings | Full solo + nurturer Phase 1–2 ramp using Tier 0 shared art |
| **Tier 3 — Full 6-phase course pack** | `course.txt`, `phrases.txt`, `dialogues.txt`, `stories.txt`, `tales.txt`, `real.txt`, `rounds.txt`, `shows.txt`, `teacher*.txt`, script reading lessons, optional register stops | Complete Phases 1–6 curriculum matching Hindi & Urdu |

---

## 4. Target generalization architecture (when we expand)

### 4.1 Extended `LanguageSpec` (`language.txt` or `language.json`)
- `code`: BCP-47 primary code (e.g., `ur`, `bn`, `pa`, `ar`, `es`).
- `scripts: List<ScriptSpec>`: each entry defines `id`, `nativeLabel`, `rtl: Boolean`, `fontKey`, and optional `lessonsFile`.
- `registerStops: List<RegisterStop>`: empty for monocentric languages (e.g., Spanish); 2–5 stops for pluricentric or diglossic pairs (e.g., Hindi–Urdu, Gurmukhi–Shahmukhi Punjabi, MSA/Levantine/Egyptian Arabic).
- `ttsLocales` / `asrLocales`: ordered BCP-47 lists per register stop.
- `sherpaModels: Map<String, AsrModelSpec>`: downloadable on-device ASR specs (model URL, SHA-256, tokens URL, architecture type such as `nemo_ctc` or `whisper`).
- `hasGenderedTemplates: Boolean`: enables/disables `{m/f}` substitution in `Line.forSpeaker(...)`.
- `catalogUrl`: optional remote pack catalog URL.

### 4.2 `TextLine` evolution
Generalize `Line(ur, hi, ro, en)` into `Line(primary, secondary, roman, gloss)` (keeping `ur`/`hi` extension aliases during transition so existing callers migrate gradually without a flag-day rewrite). Single-script languages simply leave `secondary` blank — exactly as `RecordingsOnlyTest` already does.

### 4.3 `LanguageEngine` pluggable contract
Encapsulate script-specific logic behind a small interface registered by `code`:
- `tokenize(text: String): List<String>`
- `normalizeKey(word: String, scriptId: String): String`
- `romanize(text: String): String` (identity/empty for Latin-script languages)
- `scriptConverter: ScriptConverter` (`NoOpScriptConverter` for single-script languages; `HindiUrduScriptConverter` for `ur`)
- `wordPieces(word: String): List<String>` (grapheme clusters / conjunct-safe pieces for reading drills)
- `consonantBones(word: String): String` (for `Follow` cross-script alignment)

### 4.4 Per-language storage & learner profiles
When multi-language switching is turned on, partition local storage cleanly by `langCode`:
- Learner progress & packs: `filesDir/languages/<code>/progress.json` and `filesDir/languages/<code>/packs/`
- Private nurturer data: `noBackupFilesDir/languages/<code>/nurturer/` (allowing a learner to pair with different nurturers for different languages)
- Offline ASR models: `noBackupFilesDir/asr/<code>/`
- **Migration invariant:** Existing `"ur"` installs map straight onto the current default paths (or migrate once atomically) with `backup-1.11.json` round-trip compatibility preserved.

### 4.5 Distribution without APK bloat
Keep the base APK small by distributing additional languages via either:
- **On-demand language bundles** (content + dictionary + script fonts + optional ASR models) using the existing SHA-256-verified `Packs` / `catalog.json` pipeline, or
- **Per-language flavored builds** from the same Kotlin Multiplatform codebase when a community wants a dedicated single-language app.

---

## 5. Design-now guardrails (for all upcoming work)

These seven rules add essentially zero overhead today while keeping Phase 1 pairing and Phase 1–2 content cleanly multi-language-ready:

1. **Tag every new persisted record and P2P frame with `lang: String = "ur"`:** Include `lang` in `PrivateStoryRecord`, `PairedPeer`, `PairQr` (`&l=ur`), and `PairMessage.Hello` so peers studying different languages never mix libraries.
2. **Use a registry map for offline ASR models:** Look up `sherpa-onnx` models from `Map<String, AsrModelSpec>` keyed by BCP-47 code (`"hi"`, `"ur"` today) rather than binary `if (hindi)` branches.
3. **Put script conversion behind a `ScriptConverter` interface:** Keep `ScriptLink`'s Devanagari↔Urdu logic behind a tiny interface with a `NoOpScriptConverter` default for future single-script languages.
4. **Keep all new illustrations 100% wordless in language-neutral paths:** Never bake text or speech bubbles into `strips/`, Dirty Dozen icons, tabletop boards, Spot-the-Difference scenes, or wordless stories.
5. **Author new Phase 1–2 content in asset files:** Put new Dirty Dozen packs, TPR routines, tabletop boards, and expanded Lexicarry/story metadata in `assets/languages/ur/*.txt` instead of adding new hardcoded Kotlin lists to `Together.kt`.
6. **Parameterize new storage roots by `langCode: String = "ur"`:** Pass `langCode` into `AndroidPrivateLibrary` and `SherpaTranscriber` constructors so moving to per-language folders later is a one-line path change.
7. **Avoid new hardcoded `"Hindi"` / `"Urdu"` strings in shared modules:** Use `content.language.name` or parameterized labels in new shared protocol and UI code where natural.
