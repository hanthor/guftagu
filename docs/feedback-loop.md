# Automated Feedback & Improvement Loop

Guftagu collects voluntary, zero-account feedback through `POST /feedback` on the Cloudflare Worker (`votes/`).
This system turns that feedback into GitHub issues automatically while ensuring **no single report, Sybil burst, or prompt-injection note can cause Hive to redesign the app**.

## Architecture

1. **Client (`Android`, `iOS`, `Web`)** sends `{ phone, feedback }` to `POST /feedback`.
   - `phone` is a random 32-hex device ID kept outside backups.
   - Private routes (`private_*`) and learner custom content (`user_*`) are blocked on both client and server.
2. **Cloudflare Worker (`votes/src/index.js`)**:
   - Applies a dedicated per-network limiter (`FEEDBACK_WRITES`: 6 writes / min).
   - Stores a SHA-256 hash of `phone` (never the raw ID or IP).
   - Tracks reporter age in `feedback_reporters` (`first`, `last`, daily count) and a **daily-rotating, non-reversible network-diversity cohort hash** in `feedback_signals` (pruned after 45 days; wiped immediately on `POST /delete`).
   - Serves `GET /triage` behind a constant-time bearer token (`TRIAGE_TOKEN`, disabled with `404` when unset, no CORS). Returns **only ephemeral per-response aliases** (`r-1`, `c-1`), never raw IDs, 64-hex hashes, or IPs.
3. **Triage Engine (`tools/library/feedback_triage.py`)** (scheduled daily via `.github/workflows/feedback-triage.yml`):
   - **Sanitizes every note**: strips control/bidi chars, HTML comments/tags, markdown headings, triple backticks; escapes `@mentions` and `#refs`; redacts instruction-like prompt-injection text to `[redacted: instruction-like text]`.
   - **Weekly Rolling Digest (`feedback-digest`, `hive-lite/hold`)**: includes all reports (including single reports), 7-day trend deltas, tag/phase/spectrum/surface breakdowns, hotspots table, and sanitized emerging quotes. Never triggers Hive.
   - **Class A — Narrow Content Fixes** (`clip`, `book`, `story`, `talk`, `deck`, `phrase`, `lesson`, `strip`, `word`, `watch`, `show` with defect tags `wrong_word`, `audio`, `unnatural`, `broken`):
     - Quorum: **≥ 3 unique reporters**, **≥ 3 distinct daily-rotating cohorts**, **≥ 2 distinct UTC days**, **≥ 1 aged reporter**.
     - Labeled `feedback-trend`, `content-fix`, `bug`, and `hive-lite/actionable` (with a strict Bounded Scope Contract and `UNTRUSTED_USER_FEEDBACK_DATA` fence).
     - Set repository variable `HIVE_AUTO_CONTENT_FIXES=false` anytime to pause auto-dispatch and route Class A fixes to `hive-lite/needs-human` + `hive-lite/hold`.
   - **Class B — Product, UX, Difficulty & Feature Trends** (`app`, `page`, `topic`, `round`, `make`, `together`, or dominant `idea` / `too_hard` / `too_easy`):
     - Quorum: **≥ 5 unique reporters**, **≥ 5 distinct cohorts**, **≥ 3 distinct UTC days**, **≥ 2 aged reporters**.
     - **Always** labeled `feedback-trend`, `enhancement`, `stage/045-needs-decision`, `hive-lite/needs-human`, `hive-lite/hold` (**never** `hive-lite/actionable`).
   - **Daily circuit breaker:** creates at most **3 new issues per run**.
   - **Post-close suppression:** once a target's issue is closed, only feedback arriving on days **after** `closedAt` counts toward reopening a new issue.

## Votes on the activities

Learners and guides can say **Keep it**, **Improve it** or **Drop it** for each activity, with reasons from a fixed list. They find it under **Vote on the activities** (from a level's activities, and under You), at the top of the feedback box on an activity's own page, and now and then on Today, for an activity they have done at least twice and at most once in three days.

The same daily workflow keeps one GitHub issue, "Activities to improve or drop, by vote", from the public totals (`tools/library/activity_votes.py`). That step needs no secret. The issue is labelled `hive-lite/hold`: it is for deciding, and starts nothing. See [votes/README.md](../votes/README.md#votes-on-the-activities).

## One-Time Secret Setup

Until `TRIAGE_TOKEN` and `GUFTAGU_TRIAGE_TOKEN` are set, `/triage` returns `404` and the workflow safely exits `0` with a setup notice.

1. Generate two random tokens and configure Cloudflare Worker secrets (in `votes/`):
   ```bash
   openssl rand -hex 32 | npx wrangler secret put TRIAGE_TOKEN
   openssl rand -hex 32 | npx wrangler secret put COHORT_SALT
   ```
2. Save the exact same `TRIAGE_TOKEN` value as a GitHub Actions secret:
   ```bash
   gh secret set GUFTAGU_TRIAGE_TOKEN
   ```
3. Optional: trigger **Feedback triage** manually (`workflow_dispatch`, with `dry_run: true` first) to verify the output.
