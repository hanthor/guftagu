# Votes on the recordings

A small Cloudflare Worker and one D1 database. Anonymous recording answers are opt-out during onboarding and can be turned off or deleted anytime under Progress. Everyone who takes part gets back the totals, and a list of recordings to set aside.

**The app doesn't need it.** Until the address is filled in, the app never mentions votes. If the service is down, the app carries on and tries again later.

## What it keeps

| | |
|---|---|
| For each vote | Recording, how hard, how they sounded, what was wrong, first answers right and asked, finished or not, plays (up to 9), level from 1 to 4, day, and in how many days they want to hear it again if they said |
| For each feedback note | Content kind and public ID (never `private_*`), up to 4 quick tags, optional free-form text (up to 1,000 characters), phase (1–6), spectrum stop (0–4), app language (`en`/`hi`/`ur`), surface (`android`/`ios`/`web`), hashed random number, and day |
| For each vote on an activity | The activity's name, keep, improve or drop, reasons from a fixed list, how often it had been done (up to 9), hashed random number, and day |
| For each phone | A hash of its random number, the day it first voted, its last day, and that day's count |
| Never | Internet addresses, times, names, accounts, phone models |

- A phone has one vote for each recording. A new one replaces the old one.
- Cloudflare sees the internet address, as any host does. The Worker passes it to Cloudflare's rate limiter and doesn't store or log it. `wrangler.jsonc` turns off request logs and traces, which would record it. **Leave them off:** the privacy policy promises it.
- Deleting is immediate. Cloudflare can restore the database to any minute of the last 7 days (30 on a paid plan), so a deleted vote can be recovered by the account's owner for that long.

## Put it online

You need Node 22 and a free Cloudflare account. All of this is typed in this folder.

1. `npm ci && npm test`
2. `npx wrangler login`
3. `npx wrangler d1 create guftagu-votes`. If it offers to change the settings file, say no. Copy the id it prints into `database_id` in `wrangler.jsonc`. It isn't a secret.
4. Fill the database:
   ```
   npx wrangler d1 execute guftagu-votes --remote --file=schema.sql
   npx wrangler d1 execute guftagu-votes --remote --file=known.sql
   ```
5. `npx wrangler deploy`. It prints the address, like `https://guftagu-votes.<your name>.workers.dev`.
6. Try it. The answers should be `{"format":1,"hidden":[],"said":{}}`, `{"saved":1}` and `{"deleted":true}`:
   ```
   A=https://guftagu-votes.<your name>.workers.dev; P=$(openssl rand -hex 16); J='content-type: application/json'
   curl $A/summary
   curl -H "$J" $A/votes -d "{\"phone\":\"$P\",\"votes\":[{\"id\":\"dar\",\"right\":1,\"asked\":2,\"done\":true,\"plays\":1,\"level\":3}]}"
   curl -H "$J" $A/delete -d "{\"phone\":\"$P\"}"
   ```
7. In the Cloudflare dashboard, open the Worker's settings and check that invocation logs and traces are off.
8. Before a version of the app with votes goes out, check [the privacy policy](../docs/privacy.md) and the [Play Store answers](../store/README.md).
9. Put the address in `VOTES` at the top of `core/src/phoneMain/kotlin/app/guftagu/Posting.kt`, which both phones use, and release.

**After that it updates itself.** When something here changes on `main`, Cloudflare runs `cloudflare.sh`: it tests, loads both files and deploys. For new packs, run `python3 known.py <folder of all packs>` and commit `known.sql` with them. Until it is loaded, votes on new recordings are ignored.

**To stop everything:** `npx wrangler delete`. Phones keep working and try again now and then. The database stays until `npx wrangler d1 delete guftagu-votes`.

## How hard each recording is

`src/scale.js` works this out once a day with item response theory: Andrich's rating scale model for how it felt, the Rasch model for the questions, and gentler signs for replays and for wanting to hear it again. A strong learner who struggles counts for much, and so does a struggling one who finds it easy. Each recording starts from what its words, speed and clearness measure (`known.py`), and moves only as far as the answers justify. The totals carry how far each has moved, in hundredths, and how many heard it.

`npm test` checks it on made-up learners whose ability is known. They answer just as the model assumes, so real answers will do less well. The steps of the scale and the weights are set by hand; once there are some thousands of votes, estimate them (below).

Recordings whose answers don't follow ability (at least 8 ratings of how it felt, still out of line with the single furthest one left out) keep the difficulty they were measured at, and are named in the Worker's log. Listen to those: they are more likely faulty or confusing than hard.

## Estimating the weights

`estimate.js` reads exported votes and estimates `STEP`, `HELP` and `SLOPE`, and the two starting points of the gentle signs, each beside its current value with how sure it is. It also checks whether another cut-off than `AGAIN` would say more, and how often chance alone puts a recording above the 1.8 at which it counts as odd. It recommends nothing from fewer than 1,000 votes. Each value also needs 1,000 answers of the kind it rests on (for the replay start and `AGAIN`, finished votes; for the wish start, wishes), and the script says what it left out. It changes nothing. Export outside this folder, then run it:

```
mkdir -p ~/guftagu-export
for t in votes phones wishes measured; do npx wrangler d1 execute guftagu-votes --remote --json --command "SELECT * FROM $t" > ~/guftagu-export/$t.json; done
node estimate.js ~/guftagu-export
rm -r ~/guftagu-export
```

**Never commit the export or paste its rows anywhere:** it holds what each phone answered. Only the totals that the script prints are for sharing. Change `src/scale.js` by hand, if the estimates are clearly apart from today's values and `rhat` is below 1.1.

## Checking what people reported

Run these with `npx wrangler d1 execute guftagu-votes --remote --command "…"`.

- **What is reported most:** `SELECT recording, fault, COUNT(*) AS n FROM votes WHERE fault IS NOT NULL GROUP BY recording, fault HAVING n > 1 ORDER BY n DESC LIMIT 50`
- **It was fine,** and votes can't hide it again: `INSERT OR REPLACE INTO checked VALUES ('x123', 'keep')`
- **It really is bad,** hide it whatever the votes say: `INSERT OR REPLACE INTO checked VALUES ('x123', 'hide')`. Then drop it from the next pack with `--skip`.
- **Undo either:** `DELETE FROM checked WHERE recording = 'x123'`

The totals are worked out again once an hour, and phones fetch them at most once a day. To see a change at once: `DELETE FROM summary`.

There is no admin page, so there is no password to steal.

## Voluntary content feedback

`POST /feedback` accepts voluntary tags and optional free-form text (up to 1,000 characters) independently of whether automatic recording votes are turned on:

```json
{
  "phone": "<32 lowercase hex digits>",
  "feedback": {
    "kind": "clip",
    "target": "dar",
    "tags": ["audio", "too_hard"],
    "note": "Hard to catch the ending.",
    "phase": 2,
    "spectrum": 1,
    "app": "hi",
    "surface": "android"
  }
}
```

- `POST /feedback` and `POST /delete` accept CORS requests from `https://guftagu.org`, `https://guftagu-web(.<subd>).workers.dev` and `http://localhost` / `http://127.0.0.1`. `/votes` and `/triage` remain non-CORS.
- Target IDs containing `private_` or `user_` are rejected with `400`.
- Daily limits: 20 feedback submissions per hashed device ID and 500 across all devices per UTC day, plus 6 feedback writes/minute per network (`FEEDBACK_WRITES`).
- `feedback_reporters` tracks anonymous first/last seen day per hashed device ID, and `feedback_signals` stores a daily-rotating non-reversible cohort hash (salted with `COHORT_SALT`, auto-pruned after 45 days). Neither stores raw IPs.
- `POST /delete` deletes all feedback, `feedback_reporters`, and `feedback_signals` rows matching the hashed device ID alongside votes and wishes.
- `GET /triage` requires `Authorization: Bearer <TRIAGE_TOKEN>` (disabled with `404` when unset) and returns ephemeral per-response aliases (`r-*`, `c-*`) with zero raw IDs, hashes, or IPs. See [`docs/feedback-loop.md`](../docs/feedback-loop.md).

Configure secrets once (see `docs/feedback-loop.md`):
```bash
openssl rand -hex 32 | npx wrangler secret put TRIAGE_TOKEN
openssl rand -hex 32 | npx wrangler secret put COHORT_SALT
```

Export and summarize outside the repository:

```bash
npx wrangler d1 execute guftagu-votes --remote --json \
  --command "SELECT id, kind, target, tags, note, phase, spectrum, app, surface, day FROM feedback ORDER BY day DESC" \
  > ~/guftagu-export/feedback.json
python3 ../tools/library/feedback_export.py ~/guftagu-export/feedback.json --markdown
```

## Votes on the activities

`POST /activities` takes up to 50 at once, whether or not votes on recordings are on. A later vote replaces an earlier one, and an `id` alone takes it back. `vote` is `keep`, `improve` or `drop`. The ids are `RoadItem.id` in `Road.kt`, and the reasons are in `Ratings.kt`.

```json
{ "phone": "<32 lowercase hex digits>", "activities": [{ "id": "P1-10:yesno", "vote": "improve", "why": ["too_long"], "done": 3 }] }
```

- `GET /activities` is public: counts for each activity from the first vote on, and `advice` once five people who first took part before today have voted. It says `drop` or `improve` when more than half of them want that (a wish to drop also counts as one to change). Totals are worked out at most every ten minutes.
- **To see them:** https://guftagu.org/rated, or the GitHub issue "Activities to improve or drop, by vote", which `tools/library/activity_votes.py` updates once a day. It needs no secret.
- **To drop an activity,** take its `RoadItem` out of `Road.kt` and name its entry in `ASIDE` with the reason. Votes on it are kept but no longer shown. Nothing is dropped by itself.
- Limits: 300 votes a day from one phone and 3,000 in all. Made-up phones can still sway a total, as below, so look at the reasons before acting on a sudden change.

## Can someone cheat?

**Yes.** There are no accounts, so nobody can prove that three votes are three people. The random number is made by the phone, and anyone can make up more. What the service does is make cheating slow, small and easy to undo:

- **Slow.** About 20 requests a minute from one network, 500 votes a day from one phone, 200 new phones a day in all, and a new phone's faults don't count until the next day.
- **Small.** Votes can set aside at most one recording in 50 (25 of 1,267). The 14 that come with the app are never hidden by votes. Sound ratings only change the order. The app also ignores a list of more than 100.
- **Easy to undo.** `keep` beats any number of votes. Nothing is deleted from packs or phones. To remove a burst, find its day with `SELECT first, COUNT(*) FROM phones GROUP BY first ORDER BY 2 DESC LIMIT 10`, then `DELETE FROM votes WHERE phone IN (SELECT id FROM phones WHERE first = <day>)`. That removes honest newcomers from that day too.

**What is left:**

- Three made-up phones and a day's wait can set aside a recording, and 25 in all, until the owner says `keep`.
- One person could use up the 200 new phones or the 20,000 votes a day. Honest votes then wait on the phone until the next day.
- Enough requests would use up the free plan's daily allowance. The service then stops until midnight UTC and costs nothing. On a paid plan it could cost money, so set a billing alert.
- Cloudflare's limiter is approximate and counts separately in each of its locations.

Proof that a vote comes from the real app would need Google Play's checks, which would shut out people who install from GitHub.

## Limits to know

The free plan allows 5 million rows read and 100,000 written a day. Working out the totals reads every vote up to 24 times a day, and working out the difficulties about 60 times in one go, so look again at that at around 50,000 votes.
