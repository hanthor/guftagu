# Nurturer pairing and private life stories

**Status:** Phase 1 & Phase 2 implemented (Android); a nurturer can also send stories [from a computer](#from-a-computer); iOS paused cleanly behind shared interfaces.

This extends Stage 4 of [Practise with someone](practise-with-someone.md) ("Stories from the helper's own life") and adds a two-phone live mode. A learner and a native speaker (a nurturer — tutor, partner, friend, or relative) pair their phones once with a QR code over `iroh` P2P. The nurturer can record personal stories on their own phone, have them transcribed completely offline with `sherpa-onnx` and linked to Guftagu's dictionary, edit any misheard words, and send them directly to the learner's private listening library. Learners can also import existing audio recordings already on their own phone (for example, WhatsApp voice notes or voice recorder files) through the exact same offline transcription, script-bridging, and dictionary-linking pipeline. In Phase 2, the same paired connection drives split-role live activities so each phone shows only its own side.

## Goals & non-goals

**Goals**
- **One Android app, two roles:** Add a zero-English Nurturer entry on Welcome page 0 and inside `Practise with someone`. Both roles live in the same app with a 1-tap switch.
- **QR-code first pairing + remembered peer:** First pairing scans a QR code carrying an `EndpointTicket` and a one-time pairing token. Subsequent sessions reconnect with 1 tap using the saved `EndpointId`, alias, and script over `iroh` P2P (`preset_n0()`: direct LAN UDP on the same Wi-Fi, automatic E2E-encrypted QUIC/TLS 1.3 relay fallback when apart — never touching a Guftagu server).
- **Offline transcription & dictionary linking:** Record life stories — or import existing recordings on the learner's phone — and transcribe them 100% locally via `sherpa-onnx` (on-demand downloadable AI4Bharat IndicConformer int8 models for Hindi and Urdu plus Silero VAD). Emit segment and word timestamps (`Segment.beats`), convert Devanagari ↔ Nastaliq ↔ Roman locally, and link every token to Guftagu's `Dictionary` headwords with a new-word breakdown.
- **Review before sending or saving:** Nurturers can play back and edit any segment before sending, and learners can do the same after importing a recording. Stories and imports land in a private **"Personal recordings"** section in the learner's listening library (each labeled with its source/speaker) and work seamlessly inside `ClipScreen`, `WordPage` examples, and the hands-free `Shelf`.
- **Phase 2 live activities:** Drive 2-phone split-role `Together` sessions over the same `iroh` ALPN — Point/Do/Name with live learner taps visible to the nurturer without peeking, plus synced Lexicarry `"Everyday situations"` strips and picture stories with 1-tap panel narration recording and beaming.

**Non-goals**
- **No iOS work right now:** Keep `:core` and `:ui` platform-agnostic with no-op defaults so JVM, JS, and Android tests stay green while iOS is paused.
- **No Guftagu backend or public sharing:** No user accounts, no cloud storage, no public upload, and no crowd distribution of private stories or imported recordings.

## Privacy & trust invariants

- **Zero cloud storage and zero phone backup leakage:** Store the device `SecretKey` (`device.key`), `peers.json`, and all recorded, received, or imported private audio under `context.noBackupFilesDir/nurturer/` — never in `filesDir/packs/` or `progress.json`. Imported recordings never leave the learner's phone. This keeps all personal audio out of Android cloud backups and Guftagu JSON backups.
- **Cryptographic peer allowlist:** Each device keeps a persistent 32-byte Ed25519 `SecretKey`; its `EndpointId` is its cryptographic identity. A first-time QR code carries a one-time random pairing token (`c`). Incoming connections from unknown `EndpointId`s without the active pairing token are rejected immediately.
- **Strict isolation from crowd telemetry:** Private clips (both nurturer-sent stories and learner-imported recordings) carry `private = true`, a `source` field (`"nurturer" | "import"`) in `story.json`, and an `id` prefix of `"private_"`, enforced by code and unit tests:
  - `Votes.add(...)` ignores `private_*` IDs so nothing about personal audio ever reaches Cloudflare votes.
  - `Quality.ask(...)` returns `false` so the learner is never asked whether a nurturer or personal recording sounded read aloud.
  - `ClipScreen` hides crowd fault reporting on private clips and provides a direct delete action.
  - `"Share how it's going"` excludes `private_*` clips.
- **Offline transcription:** Voice recordings stay strictly on the device where they are transcribed. `sherpa-onnx` runs entirely on-device after the one-time, SHA-256-verified model download. [`docs/privacy.md`](privacy.md) will be updated when Phase 1 lands to document peer-to-peer transfer, camera permission for QR scanning, audio import, and local ASR model storage.

## Transport & QR pairing (`iroh` + FOSS QR)

### Android dependencies
- `computer.iroh:iroh-android:2.0.0` (Maven Central AAR; bundles per-ABI `libiroh_ffi.so`, `IrohAndroid.installAndroidContext(context)`, and 16 KiB-aligned JNA `5.17.0`).
- `com.google.zxing:core` (QR bitmap generation and luminance decoding from CameraX frames) + AndroidX CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`). Zero Google Play Services or ML Kit dependencies.

### Lifecycle
- Call `IrohAndroid.installAndroidContext(app)` lazily on first pairing use so cold startup and users who never pair pay zero cost.
- Bind the `iroh` `Endpoint` only while the Pairing screen, Nurturer Home, or an active live session is open, and call `shutdown()` cleanly on leave.
- Use a short-lived foreground service only during an active audio transfer or live session if background survival is needed; otherwise keep sockets bound strictly to the foreground screen lifecycle.

### QR URI format
```text
guftagu://pair/v1?t=<EndpointTicket>&n=<alias>&r=<nurturer|learner>&s=<hi|ur|ro>&c=<nonce>
```
- `t`: `EndpointTicket` containing the peer's `EndpointId`, direct addresses, and relay hint.
- `n`: short user-chosen nickname (URL-encoded).
- `r`: role of the peer displaying the QR code (`nurturer` or `learner`).
- `s`: script preference (`hi`, `ur`, or `ro`).
- `c`: single-use random pairing nonce checked during the first handshake.

### Connection status UI
- Surface a subtle path badge driven by `PathSnapshot`:
  - `"Direct on Wi-Fi"` when connected directly over LAN UDP.
  - `"Encrypted peer-to-peer"` when connected over an E2E-encrypted relay path.

### Wire protocol (`ALPN = "guftagu/nurturer/1"`)
Length-prefixed JSON control frames paired with raw binary chunked audio streams over a QUIC `BiStream`:

| Stage | Frames | Purpose |
| --- | --- | --- |
| Handshake | `HELLO` / `HELLO_ACK` | Protocol version, role, alias, script, optional pairing nonce `c`, learner `effectivePhase` and `effectiveSpectrum`. Rejects unknown peers lacking a valid active nonce. |
| Phase 1: Story transfer | `STORY_OFFER` → `STORY_ACCEPT` → `.m4a` stream (SHA-256 verified) + `story.json` → `STORY_ACK` | Offers story metadata/size, streams audio bytes with integrity check, writes atomically into `noBackupFilesDir/nurturer/stories/<id>/`, confirms receipt. |
| Phase 2: Live session | `SESSION_START`, `STEP_ADVANCE`, `LEARNER_TAP`, `PANEL_RECORDING`, `SESSION_END` | Additive frames on the same ALPN for split-role `Together` play and 1-tap panel narration beaming. |

## On-device transcription, script bridging & dictionary linking

### Recording & importing audio
- **Live nurturer recording:** Capture 16 kHz mono PCM WAV during recording so `sherpa-onnx` can consume samples directly without re-decoding. Encode locally to `.m4a` AAC (~96 kbps, roughly 12 KB/s — about 1.4 MB for a 2-minute story) for compact storage and fast peer transfer, then discard the temporary WAV.
- **Learner audio import:** Support standard Android audio formats (`.m4a`, `.mp3`, `.wav`, `.ogg`/`.opus` such as WhatsApp voice notes, `.aac`, `.3gp`). Decode on-device to 16 kHz mono PCM via Android's built-in `MediaExtractor` + `MediaCodec` (zero `ffmpeg` bloat). Copy the original audio file intact into `noBackupFilesDir/nurturer/stories/<id>/audio.<ext>`, capped at 50 MB / 30 min to keep budget phones safe.
  - **File picker entry point:** `"Import a recording"` button inside **"Personal recordings"** using Android `OpenDocument` (`audio/*`, `application/ogg`).
  - **Share Sheet entry point:** Android `ACTION_SEND` intent filter for `audio/*` so learners can share a voice note directly from WhatsApp or a voice recorder into Guftagu.

### Offline ASR (`sherpa-onnx` `v2.0.4` Android AAR, 16 KiB aligned)
Models are downloaded once on demand into `noBackupFilesDir/asr/` with SHA-256 verification and a Wi-Fi notice before download:

| Component | Model | Size | Purpose |
| --- | --- | --- | --- |
| Voice activity detection | `silero_vad.onnx` | ~2 MB | Splits long stories into natural 4–12 s spoken segments (`Segment.start..end`). |
| Hindi ASR | AI4Bharat IndicConformer CTC int8 (`hi/model.int8.onnx` + shared `tokens.txt`, MIT) | ~190 MB | Transcribes to Devanagari with CTC per-token timestamps (`OfflineRecognizer` + `OfflineNemoEncDecCtcModelConfig`). |
| Urdu ASR | AI4Bharat IndicConformer CTC int8 (`ur/model.int8.onnx` + shared `tokens.txt`, MIT) | ~190 MB | Transcribes to Perso-Arabic with CTC per-token timestamps. |

- Model source: `parismitaglobalsolutions/indicconformer-sherpa-onnx`.
- Pick Hindi or Urdu to match the speaker's script (defaulting from the Hindi–Urdu spectrum slider, or downloading either on demand).
- Per-token CTC timestamps collapse into word start offsets and pack into `Segment.beats` via a new `Times.pack(starts: List<Float>): String` helper in `Times.kt` (inverse of `Times.read`).
- **Graceful fallback:** If the ASR model is not downloaded yet, offer a 1-tap download prompt **and** a manual segment typing/pasting path so recording, importing, and saving/sending are never blocked.

### Pure-Kotlin `ScriptLink` (`core/src/commonMain/kotlin/app/guftagu/ScriptLink.kt`)
- Converts Devanagari → Urdu or Urdu → Devanagari on-device using Guftagu's 12,425-headword `Dictionary` (80k Devanagari + 60k Urdu inflected forms) plus a compact `SURE`/rule fallback ported from `tools/library/nastaliq.py` and `tools/library/devanagari.py`.
- Generates romanization via `Roman.of(hi)`.
- Links every token through `Dictionary.find(...)`, recording matched `Headword`s, `common.txt` frequency ranks, and words above the learner's `Aim.words` threshold for the story's vocabulary panel.

### Review & edit screen (shared by Nurturer & Learner import)
- Reused both by the nurturer before sending and by the learner after importing an existing file.
- Pick Hindi or Urdu ASR (defaulting from the Hindi–Urdu spectrum slider), play any segment, and tap to edit misheard words; edits re-run `ScriptLink` and dictionary linking live.
- Set or edit the title and speaker label, or optionally paste/type a transcript if the offline ASR model isn't downloaded yet.
- Nurturers tap **Send to \<Learner\>** (or save locally in the outbox to send automatically on the next reconnect); learners tap **Save to Personal recordings**.

## UX flow

### Nurturer entry (zero-English)
- Secondary button on Welcome page 0 (`"I'm helping someone learn"`, alongside Hindi/Urdu labels) and inside `Library → Speaking → Practise with someone`.
- First visit asks only for script (`हिन्दी` / `اردو` / `Roman`) and a short nickname. All subsequent prompts, controls, and tips stay in the nurturer's chosen script with no English required.

### Nurturer Home
- **Paired learner card:** 1-tap reconnect, connection badge, **Show QR**, and **Scan QR**.
- **Tell a story from your life:** Optional GPA Phase 3–4 prompts in Hindi/Urdu, free-topic recording, and saved drafts/outbox.
- **Practise together (2 phones):** Launches Phase 2 split-role live activities.
- **Switch to Learner mode:** 1-tap return to the learner experience.

### Learner library (`"Personal recordings"`)
- Has a page of its own, **"Recordings and stories"**, a card on Today and a tile in the Library: record a story, sketch one, import a recording, pair, help someone learn, and everything kept so far. It says that all of it stays on the phone, and it's left out where the app can do none of this (the iPhone app, for now). `RecordingsScreen.kt`; on the web, `/recordings`.
- Also lives in `Library → Real voices` with an always-accessible **"Import a recording"** action (plus nurturer-received stories, and a subtle `"Pair with a nurturer"` entry inside `Practise with someone`).
- Both nurturer-sent stories (`source = "nurturer"`) and learner-imported recordings (`source = "import"`) are first-class `Clip`s (`private = true`), each showing its source/speaker label:
  - Opens in `ClipScreen`: listen unseen → build up piece by piece → tap where you got stuck → read along with word-time highlighting → long-press any word for `WordPage`.
  - Adds a **"Words in this story"** linked vocabulary section built from `ScriptLink` results and offers a direct 1-tap delete button (hiding crowd fault reporting).
  - Included in `WordPage` examples (`Examples.of`) so learners hear personal voices when looking up words, and eligible for the hands-free `Shelf` once finished.

## From a computer

A nurturer who prefers a laptop opens `guftagu.org/pair` (`web/src/pair.js`), and needs no app. It is the nurturer's side of Phase 1 and nothing more: record or bring in a story, send it with its word clips, and see that it arrived. Several learners' phones can be on the line at once.

- **The same connection.** iroh 1.7.0, the version inside `iroh-android` 2.0.0, is compiled to WebAssembly from `web/pair/`. The code, the handshake, the frames and the rules for who gets in are the ones above, so phones needed no new protocol. `pair-web.json` in the core's tests holds what the page sends, and both sides are tested against it.
- **The phone always calls.** The page shows a code, and the learner scans it under **Pair with a nurturer → Scan QR**, or pastes the link. A code works once. Later they tap **Reconnect** while the page is open.
- **Always through a relay.** A browser can't open a direct connection to a phone, not even on the same Wi-Fi, so every story passes one of iroh's public relays, encrypted from end to end. Those relays are free and limit how fast they pass things on, and [iroh's makers](https://docs.iroh.computer/iroh-services/relays/public) mean them for development and hobby use. If pairing from computers catches on, plan for a relay of our own or a paid one.
- **Sound is made ready in the browser.** What browsers record can't be started from the middle on a phone, so `web/src/opus.js` turns every recording into Ogg Opus at 32 kbit/s, about 240 KB a minute, or into WAV where the browser can't make Opus.
- **The phone does the language work.** The page sends what was typed, in one script. `ScriptLink.complete` on the phone adds the other script, the roman and the linked words.
- **Only this page may reach the relays.** `web/src/_headers` lets `/pair`, and no other page, contact them, so moving to or from it loads the page anew. Nothing is contacted before someone taps **Connect**. The browser's key and the phones it knows are in its `localStorage`, under `guftagu-pair`.
- **Left out:** two-phone activities (the page ends them at once and says why), sketches, taking in stories from a phone, and learners who use the web version.

## Phased delivery & verification plan

### Phase 1 — QR + `iroh` pairing, Nurturer life stories & Learner audio import
- **`core/`**
  - `ScriptLink.kt` (Devanagari ↔ Urdu ↔ Roman + `Dictionary` headword linking & new-word breakdown).
  - `Times.pack(starts: List<Float>): String` in `Times.kt`.
  - `NurturerStory.kt`, `PairProtocol.kt`, `PrivateLibrary` interface (with no-op defaults so JS/iOS stay green).
  - `Clip.private: Boolean = false` flag and `private_*` privacy guards in `Votes.kt`, `Quality.kt`, and `"Share how it's going"`.
- **`ui/`**
  - `NurturerScreen.kt`, `PairScreen.kt`, `StoryStudioScreen.kt` (shared review/edit flow for live stories and imported audio).
  - `ClipScreen.kt` private-story vocabulary section, delete button, and hidden crowd fault controls.
  - `LibraryScreen.kt` `"Personal recordings"` section with **"Import a recording"**; Welcome page 0 and `TogetherScreen.kt` entry points.
  - Matching keys in `urdu.txt` and `hindi.txt` (zero Latin, script-pure).
- **`app/`**
  - `IrohTransport.kt` (`computer.iroh:iroh-android:2.0.0`).
  - `QrCode.kt` (ZXing + CameraX scanner and QR renderer).
  - `SherpaTranscriber.kt` (`sherpa-onnx` `v2.0.4` AAR + on-demand model downloader).
  - `StoryRecorder.kt` (16 kHz PCM WAV capture + local AAC `.m4a` encoding).
  - `AudioDecoder.kt` (`MediaExtractor` + `MediaCodec` → 16 kHz mono PCM resampler for imported audio).
  - `Phone.audioPicker` (`OpenDocument` for `audio/*`, `application/ogg`) and `MainActivity` `ACTION_SEND` (`audio/*`) handler.
  - `AndroidPrivateLibrary.kt` (`noBackupFilesDir/nurturer/`).
- **Verification**
  - Unit tests: `ScriptLink` (Devanagari ↔ Urdu ↔ Roman + `Dictionary` linking), `Times.pack`/`read` round-trip, `PairProtocol` serialization and pairing-nonce rejection, `AudioDecoder` / import flow (size/duration caps, format handling, and saving as `private_*`), and `Votes`/`Quality`/report exclusion for `private_*`.
  - UI tests using a fake `PeerTransport` and fake `StoryTranscriber`.
  - Full gate: `:app:assembleDebug :core:jvmTest :core:jsNodeTest :ui:jvmTest :app:testDebugUnitTest`.

### Phase 2 — 2-phone live paired `Together` activities
- Split-role `TogetherScreen` over the same `iroh` ALPN using `SESSION_START`, `STEP_ADVANCE`, `LEARNER_TAP`, `PANEL_RECORDING`, and `SESSION_END`.
- **Nurturer phone:** Shows only nurturer prompts, tips, and controls, plus a live mirror of which picture the learner tapped on `POINT` (no peeking over the phone).
- **Learner phone:** Shows only learner prompts, the 4-picture grid, and synced strip/story panels.
- **1-tap panel narration:** Nurturer records a line on a strip or story panel and beams it directly to the learner phone (ephemeral playback or saved straight to `"Personal recordings"`).
- **Verification:** Dual-session protocol sync state-machine tests and Compose UI tests for both Nurturer and Learner views.
