# Unified Content Metadata (`metadata.txt`)

[`app/src/main/assets/languages/ur/metadata.txt`](../app/src/main/assets/languages/ur/metadata.txt) is the single source of truth for placement, regional variety tags, GPA archetype mapping, interaction modes, review status, and Phase 3B plot previews across all **172** authored and curated items in the Hindustani track.

Both Kotlin Multiplatform ([`Metadata.kt`](../core/src/commonMain/kotlin/app/guftagu/Metadata.kt) → [`Curriculum.kt`](../core/src/commonMain/kotlin/app/guftagu/Curriculum.kt) → [`Guide.kt`](../core/src/commonMain/kotlin/app/guftagu/Guide.kt), Android, iOS, and Web) and Python ([`tools/library/ramp_audit.py`](../tools/library/ramp_audit.py)) read this file directly so placement never drifts between app runtime and curriculum auditing.

---

## Schema

Pipe-delimited (`|`), 9 columns. Blank lines and lines starting with `#` are ignored.

```text
key | phase | subphase | register | variety | archetype | modes | status | preview
```

| Column | Accepted Values | Notes |
| --- | --- | --- |
| `key` | `<kind>:<id>` | Families: `book`, `strip`, `make`, `story`, `tale`, `talk`, `deck`, `real:<subtype>`, `topic:<0..11>`, `show`, `unit`, `voice`. Optional `watch:<video>` overrides are also accepted. |
| `phase` | `1..6` or `0` | Use `0` when placement is computed dynamically from word rank, story load, or clip pace/roles (`tale:*`, dynamic `deck:*`, `voice:*`). |
| `subphase` | `1A`, `1B`, `2A`, `2B`, `2C`, `3A`, `3B`, `3C`, `4`, `5`, `6`, or empty | Empty when derived dynamically from `phase`. |
| `register` | `min..max` in `0..4`, or single digit `N` | `0` = Pure Hindi, `2` = Shared Everyday Hindustani, `4` = Pure Urdu. |
| `variety` | Comma-separated tags | e.g. `Shared`, `Lucknow`, `Pakistan`, `Delhi`, `Mumbai`, `Hyderabad`, `NorthIndia`. |
| `archetype` | Canonical ID from `ARCHETYPES` in `ramp_audit.py`, or empty | Empty when derived dynamically (`tale:*`, `voice:*`). |
| `modes` | Comma-separated subset | `solo_input`, `solo_active`, `nurturer_1phone`, `nurturer_2phone`, `ai_rehearsal`, `world_bridge`. |
| `status` | `reviewed` \| `native_checked` \| `draft` \| `external` | Provenance/review state per item. |
| `preview` | 1-sentence English plot gist (optional) | Shown as **Before you listen** on Phase 3B story/tale pre-listen screens when `No English` is off. Must obey Rule P1 (no hour counts or fluency promises). |

---

## How Consumers Use It

- **Kotlin Multiplatform (`:core`, `:ui`, `:app`, Web):**
  - [`Content.metadata`](../core/src/commonMain/kotlin/app/guftagu/Content.kt) parses `metadata.txt` using `tryTaught("metadata.txt")`, so languages without a `metadata.txt` (e.g. Bengali `RecordingsOnlyTest`) fall back cleanly to `ContentMetadata.EMPTY`.
  - [`Curriculum.kt`](../core/src/commonMain/kotlin/app/guftagu/Curriculum.kt) checks `meta` first for `phase`, `register`, and `varietyMatch(...)`, keeping legacy fallback rules intact for callers passing `ContentMetadata.EMPTY`.
  - [`Guide.kt`](../core/src/commonMain/kotlin/app/guftagu/Guide.kt) boosts unfinished `talk`, `story`/`tale`, and `show` items whose `variety` explicitly matches `Settings.place` (leaving pools unchanged when `place` is blank, and never hiding items from the Library per Rule R4).
  - [`Library.kt`](../ui/src/commonMain/kotlin/app/guftagu/Library.kt) sorts shows in each phase by explicit variety match, then register match.
  - [`Practice.kt`](../ui/src/commonMain/kotlin/app/guftagu/Practice.kt) (`StoryScreen`) and [`web/src/app.js`](../web/src/app.js) (`story()`) show **Before you listen** when `preview` is non-blank and `No English` is off.
  - [`Web.kt`](../core/src/jsMain/kotlin/app/guftagu/Web.kt) exposes `web.meta(kind, id)` and `story(id).preview` (suppressed in `No English` mode).
- **Python (`tools/library/ramp_audit.py`):**
  - `parse_metadata()` reads `metadata.txt` as the primary source for all 12 families.
  - `L15_METADATA_COVERAGE` (`error`) verifies every authored item has a valid row and rejects orphan keys, duplicate keys, or invalid enum/range values.
  - `L08_PHASE3_SHARED_STORY_GAP` (`info`) only flags Phase 3B stories/tales whose `preview` column is blank.

---

## Adding a New Content Item

1. Add the item to its content file (`dialogues.txt`, `stories.txt`, `tales.txt`, `books.txt`, `strips.txt`, `shows.txt`, `voices.txt`, etc.).
2. Add its matching row to [`app/src/main/assets/languages/ur/metadata.txt`](../app/src/main/assets/languages/ur/metadata.txt).
   - For stories and tales, always include a concise 1-sentence `preview`.
   - For `strip:*`, keep `modes` set to `solo_input` because `Together.STRIPS` already counts `nurturer_1phone`.
3. Run:
   - `python3 tools/library/ramp_audit.py --lint --strict` (checks `L15_METADATA_COVERAGE`, `L08`, and Rule P1)
   - `/opt/pipx/bin/pytest -q tools/library/test_ramp_audit.py`
   - `/home/antigravity/.local/gradle-8.14.3/bin/gradle :core:jvmTest` (runs `MetadataTest`)
