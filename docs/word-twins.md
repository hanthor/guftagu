# Hindi–Urdu Spectrum Word Twins

Guftagu ships a CC BY-SA 4.0 Hindi–Urdu spectrum twin index at [`app/src/main/assets/languages/ur/dictionary/twins.tsv`](../app/src/main/assets/languages/ur/dictionary/twins.tsv), built by [`tools/library/twins.py`](../tools/library/twins.py) from Wiktionary (`kaikki.org`) Hindi and Urdu extracts plus Guftagu's curated anchor clusters in [`tools/library/twins_overrides.tsv`](../tools/library/twins_overrides.tsv).

## Five-stop register scale

| Stop | Band label (UI) | Typical profile |
|---:|---|---|
| `0` | More Hindi | Tatsama / formal Sanskritic Hindi (`पुस्तक`, `जल`, `प्रतीक्षा`, `आरोग्य`) |
| `1` | More Hindi | Common formal/standard Hindi (`समय`, `मित्र`, `धन्यवाद`, `कठिन`, `स्वास्थ्य`) |
| `2` | Everyday | Shared Hindustani core, inherited tadbhava, or everyday Perso-Arabic/English (`पानी`, `किताब`, `वक़्त`, `दोस्त`, `शुक्रिया`, `मुश्किल`) |
| `3` | More Urdu | Common Urdu / Perso-Arabic leaning (`तंदुरुस्ती`, `अरसा`, `रोज़`, `इंतिज़ार`) |
| `4` | More Urdu | Literary / poetic / high Perso-Arabic Urdu (`आब`, `सहीफ़ा`, `रफ़ीक़`, `दुश्वार`, `मुंतज़िर`) |

## Calibration

- **Etymology (`detect_origin`)**: parses Wiktionary `etymology_templates` (`inh`, `der`, `bor`, `lbor`, `slbor`, `etymon`, `root`) and etymology text into `sa` (Sanskrit), `ia` (inherited Indo-Aryan), `pa` (Perso-Arabic), `en` (English), or `mix`.
- **Stop scoring (`score_stop`)**: combines origin, orthographic markers (e.g. nuqta consonants / Urdu-only letters vs Sanskrit conjuncts), and frequency rank from `words.tsv`. Curated anchors in `twins_overrides.tsv` pin the highest-frequency concepts explicitly.
- **Graph construction**:
  1. Curated bidirectional anchor clusters (`twins_overrides.tsv`).
  2. Wiktionary `synonyms` (bidirectional/reverse edges across Hindi and Urdu extracts) and `words.tsv` `same` column.
  3. Tight cross-family primary-gloss matches (first sense, small cluster `2..4`, excluding English loans and bidirectional Wiktionary `antonyms`).
- **Roman & Urdu fallbacks**: extra Wiktionary twins absent from `words.tsv` use Guftagu's everyday Romanization (no IAST diacritics like `ā ī ū ṭ ḍ ṇ`) and token-aware Urdu fallback (`words.tsv` lookup per token before rule conversion).

## Compact TSV schema

One line per `words.tsv` headword keyed by Devanagari `hiKey` (sorted deterministically):

```text
<hi_key>\t<stop 0..4>\t<origin>\t<twins>
```

Each comma-separated twin entry uses either:
- `hi:stop` when the twin is already in `words.tsv` (core resolves its `Headword`, `Line`, and rank from `Dictionary`), or
- `hi:stop:ur:ro` for extra Wiktionary-only twins not present in `words.tsv`.

## Licensing boundary

- **`words.tsv` & `twins.tsv`**: **CC BY-SA 4.0** (Wiktionary contributors via `kaikki.org` / Wiktextract + Guftagu curated anchors). See [`LICENSE.txt`](../app/src/main/assets/languages/ur/dictionary/LICENSE.txt).
- **IndoWordNet (optional companion)**: IndoWordNet's lexicon is **GNU FDL**, which is incompatible with CC BY-SA 4.0 share-alike. `twins.py --indowordnet <dir> --iwn-export <path>` parses `synsets/all.hindi` and `all.urdu` into a strictly separate export file and never mixes GNU FDL data into `twins.tsv`. Note that `pyiwn`'s hosted Dropbox link returns an HTML interstitial page to automated clients, so IndoWordNet data must be supplied locally when desired.

## Current build stats

Generated from `kaikki.org` Hindi (39,513 entries) and Urdu (10,507 entries) dumps:

- **Shipped `twins.tsv`**: 10,964 rows · 7,398 with twins · 20,957 edges · 17,105 cross-register · 5,969 extra non-`words.tsv` twins · 785,891 bytes raw
- **Stop distribution**: `{0: 1843, 1: 1727, 2: 1891, 3: 1380, 4: 4123}`
- **Origin distribution**: `{'en': 276, 'ia': 2915, 'mix': 13, 'pa': 5666, 'sa': 2094}`
- **Optional `--full-export` (`full_twins.tsv`)**: 12,534 Wiktionary-wide rows · 1,286,954 bytes raw (kept outside git)

## Rebuilding

```bash
python3 tools/library/twins.py build \
  --hindi /tmp/guftagu-twins/Hindi.jsonl.gz \
  --urdu /tmp/guftagu-twins/Urdu.jsonl.gz \
  --words app/src/main/assets/languages/ur/dictionary/words.tsv \
  --overrides tools/library/twins_overrides.tsv \
  --out app/src/main/assets/languages/ur/dictionary/twins.tsv \
  --full-export /tmp/guftagu-twins/full_twins.tsv

python3 tools/library/twins.py stats app/src/main/assets/languages/ur/dictionary/twins.tsv
python3 tools/library/twins.py validate app/src/main/assets/languages/ur/dictionary/twins.tsv app/src/main/assets/languages/ur/dictionary/words.tsv
```

## App integration

- **Core**: [`Twins.kt`](../core/src/commonMain/kotlin/app/guftagu/Twins.kt) and [`Dictionary.kt`](../core/src/commonMain/kotlin/app/guftagu/Dictionary.kt) expose `Dictionary(file, twinsFile)`, `register(head)`, and `twinsOf(head, spectrum, limit)`. When a word is already at the learner's `spectrum`, cross-register counterparts sort first; otherwise twins closest to the learner's `spectrum` sort first.
- **Android / iOS**: `MainActivity.kt` and `iosApp/src/iosMain/kotlin/app/guftagu/Main.kt` load `dictionary/twins.tsv` optionally alongside `words.tsv`.
- **Word page (Compose)**: [`WordPage.kt`](../ui/src/commonMain/kotlin/app/guftagu/WordPage.kt) displays `"Across Hindi and Urdu"` twin chips inside the `"Also said"` panel (still gated by `steps.simple || steps.english`) with register band labels, script ordering from `hindiFirst`, and tap-to-open navigation.
- **Web**: [`web/build.mjs`](../web/build.mjs) joins `words.tsv + '\f' + twins.tsv` into `dict`; [`Web.kt`](../core/src/jsMain/kotlin/app/guftagu/Web.kt) splits it and returns `register` and `twins` in `entry(...)`; [`web/src/app.js`](../web/src/app.js) renders clickable `.twin` chips inside the word sheet.
