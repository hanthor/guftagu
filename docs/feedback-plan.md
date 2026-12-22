# Learning from learners

The app should notice what is too easy, too hard or simply bad, and use that to choose what comes next. First for the person holding the phone, and later, only if they choose to share, for everyone.

## What happens today

From 1.6, the app keeps the tap at the end, first-try answers and reported faults for each recording. They set how long the next one is, bring a hard one back after ten days or more, and hide faulty ones. **Share how it's going** and `tools/library/reports.py` are there too.

- Length is still the only measure of difficulty. Speed, new words and voices don't count yet.
- Replays, skips and lines opened are forgotten.
- Outside shows are always the same six, in the same order.

## What to notice

| Signal | What it says | Trust |
|---|---|---|
| "Too easy / Just right / Too hard", one tap at the end | How it felt | High |
| Questions right on the first try | Whether it was understood | High, though three questions is a small test |
| Left before the end, twice | Too hard, dull or badly recorded | Medium; it doesn't say which |
| Lines opened to read, "Slower" used | Which lines were hard | Medium |
| Played again | Hard, or liked | Low alone. Never lowers a recording's place by itself |
| "Something's wrong with this one": bad sound, wrong words, not suitable | A fault, not a difficulty | High; hides it at once on this phone |

The tap is optional and never blocks "Finish". The teacher asks it aloud: "kaisa laga?"

## How it changes the order

Every recording gets a **difficulty** before anyone hears it, from things already known: length, words per second, share of words the course hasn't taught, and one speaker or two. Each learner has a **level**.

1. Pick from the unit's recordings the one just above the learner's level, with some variety of voices and places.
2. Easy and understood: raise the level. Hard and not understood: lower it a little, and offer an easier one next. When the tap and the answers disagree, move half as far.
3. After "too hard", bring the same recording back in a week or two. Understanding it then is the best sign of progress there is, and worth showing.
4. Every tenth pick or so ignores the level, so one wrong early guess can't trap anyone.

The course's order stays: units don't move. Only recordings within a unit, and the shows, are reordered. The starting numbers are guesses, to be tuned on real use.

Phrases already have this. Their spaced repetition learns from every answer, so nothing changes there.

## Outside shows

- **Both kinds:** dramas for quick back-and-forth and feeling, talk for longer stretches.
- **Point at a moment, not a series.** Choose an episode and a start time, three to five minutes, with four questions about that part. "Any episode" stays as the fallback.
- **Climb:** read-aloud story, then one clear speaker, then an interview, then drama.
- **Same tap at the end,** plus "the link is dead".
- **Only links.** Nothing is copied. Someone has to watch each part and write its questions; a machine can't be trusted to describe a show it hasn't heard. Start with 12, two for each show.

## Improving the library for everyone

**The app has no server and no accounts, and this plan keeps it that way.**

1. Everything above works on the phone alone, and is part of the normal backup file.
2. Settings gets **Share how it's going**. It shows the exact text first, then opens the phone's share sheet. It holds recording ids, ratings, first-try scores and faults: no name, voice, dates or free text.
3. **Send to the makers (from 1.6.4)** opens a GitHub issue with the text filled in, up to 120 recordings, faults first. The person submits it themselves. It needs a GitHub account, so an email address should join it before the Play Store. Collect them with `gh api --paginate "repos/hanthor/guftagu/issues?state=all" > issues.json`, then `python3 tools/library/reports.py issues.json`.
4. A script in `tools/library` joins these files into a list: recordings to drop, recordings that are harder or easier than guessed, units that lose people.
5. Packs then carry the corrected difficulty, and `--skip` drops the faulty ones.

With few learners the numbers mean little. Until about ten people have rated a recording, use reports only to find faults, not to rank.

Automatic collection would need a server, a consent screen and a changed privacy policy. It isn't worth it before there are many learners.

## Order of work

1. **Record it (done in 1.6).** Keep first-try answers, the tap and faults for each recording, in the store and backups. Hide faulty ones.
2. **Use it (length only, in 1.6).** Difficulty for every recording, a level for the learner, and the new choice in `Course.kt`, with tests that simulate a weak, a steady and a fast learner.
3. **Show it.** "You found this hard three weeks ago" on Progress.
4. **Shows by moment,** the first 12.
5. **Share file (done in 1.6)** and the script that joins them.

Steps 1 and 2 go in `core`, so an iPhone app gets them too.

## How we'll know it works

- Most recordings are rated "just right", and fewer are left unfinished.
- Recordings once too hard are understood the second time.
- People come back the next week. Time spent in the app is not a goal.
