# Video Study Guides

Guftagu attaches optional **study guides** — comprehension questions, key problem words, tricky spots, and hidden-by-default transcripts — to YouTube videos in [`watch.txt`](../app/src/main/assets/languages/ur/watch.txt) (Phases 1–3) and [`shows.txt`](../app/src/main/assets/languages/ur/shows.txt) (Phases 3–6).

Feature films and serials work differently: see [Films and serials, scene by scene](film-guides.md).

## Phase sorting rules

- **Phase 1 (`watch.txt`, `1`)** — Here and now: concrete visual vocabulary, first words, family, home, animals, and very short picture-led stories (`22` videos: `12` Hindi, `10` BookBox Urdu).
- **Phase 2 (`watch.txt`, `2`)** — Building stories: simple daily-life narratives, comparisons, and short fables (`17` videos: `10` Hindi, `7` BookBox Urdu).
- **Phase 3 (`watch.txt`, `3`)** — Shared stories & everyday talk: longer narrations, clinic tours, and multi-step folktales (`11` videos: `6` Hindi, `5` BookBox Urdu).
- **Phase 3 (`shows.txt`)** — NCERT Class 2 paired audiobooks (`sarangi` / `ibtedai`).
- **Phase 4 (`shows.txt`)** — Deep life sharing: short interviews, local stories, and NCERT Class 5 paired audiobooks (`veena` / `sitaar`).
- **Phase 5 (`shows.txt`)** — Native to native: longer talks, news podcasts, discussions, and NCERT Class 7–8 paired readers (`malhar` / `khayal`).
- **Phase 6 (`shows.txt`)** — Out in the world: unadapted dramas, full-length interviews, literary shows, and classic storytelling.

Both [`WatchingScreen`](../ui/src/commonMain/kotlin/app/guftagu/BookScreen.kt) and the web app group videos by these phases and sort spectrum-matching items first without hiding the other end (Rule R4).

## File format (`video-questions.txt`)

Entries live in [`app/src/main/assets/languages/ur/video-questions.txt`](../app/src/main/assets/languages/ur/video-questions.txt), parsed by `Quiz.read` in [`Videos.kt`](../core/src/commonMain/kotlin/app/guftagu/Videos.kt):

```text
# id | https://youtu.be/VIDEO_ID_11 | 0:05 | 1:12.5 | Study guide title | Reviewer name, date
? question Urdu | Devanagari | roman | English
+ right answer Urdu | Devanagari | roman | English
- wrong answer Urdu | Devanagari | roman | English
= 0:05 | 0:09.5 | transcript Urdu | Devanagari | roman | English
* word Urdu | Devanagari | roman | English | optional learner note
@ 0:12 | 0:16 | fast | spot Urdu | Devanagari | roman | English | note explaining why it is tricky
```

- Valid `@` spot kinds: `fast`, `idiom`, `register`, `grammar`, `local`, `note`.
- Transcripts (`=`), key words (`*`), and tricky spots (`@`) appear inside `Quizzes(...)` in [`VideoScreen.kt`](../ui/src/commonMain/kotlin/app/guftagu/VideoScreen.kt) on both `WatchScreen` and `ShowScreen`. Transcripts stay **hidden by default** so learners listen first.
- Every block title and spot label must exist in [`urdu.txt`](../app/src/main/assets/languages/ur/urdu.txt) (and [`hindi.txt`](../app/src/main/assets/languages/ur/hindi.txt) when a natural Hindi wording differs).

## Copyright & honesty rules

- **Never bundle** third-party YouTube audio, video, or unreviewed NCERT text inside the app. Only link/embed official players and write original questions or short learner notes.
- **Never ship unreviewed machine drafts.** Keep `video-questions.txt` empty until a speaker/reviewer watches the video, checks timestamps and script alignment, and writes real comprehension questions.

## Authoring workflow

[The video study sheet](video-study-sheet.md) lists the first 20 videos to review.

Use [`tools/library/video_study.py`](../tools/library/video_study.py) offline with captions you export locally:

1. **Print `yt-dlp` subtitle commands by phase:**
   ```bash
   python3 tools/library/video_study.py batch-cmd --phase 1 --source watch
   ```
2. **Draft a block from `.srt`, `.vtt`, or Whisper `.json`:**
   ```bash
   python3 tools/library/video_study.py draft demo_01 \
     --url https://www.youtube.com/watch?v=Rl_7Mc_i5rM \
     --captions scratch/subs/p1_Rl_7Mc_i5rM.hi.vtt \
     --title "First words check" \
     --reviewer "Your name, 2026-12-25" \
     --out scratch/demo_01.txt
   ```
3. **Review carefully:** watch the clip, fix script/roman transliteration, replace `(TODO: English)`, refine `*` words and `@` spots, and add `?` / `+` / `-` comprehension questions.
4. **Validate before committing** (`validate` rejects a block that still has a `(TODO` cell, or whose last header field is not `name, YYYY-MM-DD`):
   ```bash
   python3 tools/library/video_study.py validate
   python3 tools/library/ramp_audit.py --full --lint --strict
   ```
