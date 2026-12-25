# Learning from learners

The app should notice what is too easy, too hard or simply bad, and use that to choose what comes next. First for the person holding the phone, and later, only if they choose to share, for everyone.

## What happens today

From 1.6, the app keeps the tap at the end, first-try answers and reported faults for each recording. They move your level and the length Today picks, can bring a hard one back after a few days, and hide faulty ones. From 1.26 you can also say when to hear one again: in 2 days, next week or not at all. **Share how it's going** and `tools/library/reports.py` are there too.

- **Difficulty** is how rare the words are, how fast the person speaks and how clearly (from 1.25). From 1.26 it also goes by which words *you* know, one by one (judged from what you follow, what stops you, what you look up and what you remember), and, with votes on, by how hard other learners found the recording. A long one isn't harder for being long, though length still limits what Today picks.
- **Your level** follows from your answers by item response theory (from 1.26).
- How a speaker sounded moves a recording later if it was stiff or read aloud.
- From 1.13 the app asks what stopped you. If it's often speed, fast speech counts as harder for you. A line you read before catching it doesn't count as understood.
- A suggestion you turn down on Today isn't offered again for three weeks (from 1.25); phrase cards and reading lessons are back the next day. Skips are forgotten. Plays are counted, but only used in votes.
- Outside shows come in a fixed order, listed by each unit.

## What to notice

| Signal | What it says | Trust |
|---|---|---|
| "Too easy / Just right / Too hard", one tap at the end | How it felt | High |
| Questions right on the first try | Whether it was understood | High, though three questions is a small test |
| "How did they sound?", after about one recording in four | Whether it's real talk. Never difficulty | High from fluent speakers, unknown from learners |
| Left before the end, twice | Too hard, dull or badly recorded | Medium; it doesn't say which |
| Lines opened to read, "Slower" used | Which lines were hard | Medium |
| Played again | Hard, or liked | Low alone. Never lowers a recording's place by itself |
| "Something's wrong with this one": read out, too slow or clear, bad sound, words don't match, cut off, not suitable | A fault, not a difficulty | High; hides it at once on this phone |

The tap is optional and never blocks "Finish". The teacher asks it aloud: "kaisa laga?"

## How it changes the order

This was the plan. Where it differs from what happens today, above, the app does the latter. For example, every eighth day reaches further, not every tenth pick.

Every recording gets a **difficulty** before anyone hears it, from things already known: length, words per second, share of words the course hasn't taught, and one speaker or two. Each learner has a **level**.

1. Pick from the unit's recordings the one just above the learner's level, with some variety of voices and places.
2. Easy and understood: raise the level. Hard and not understood: lower it a little, and offer an easier one next. When the tap and the answers disagree, move half as far.
3. After "too hard", bring the same recording back in a week or two. Understanding it then is the best sign of progress there is, and worth showing.
4. Every tenth pick or so ignores the level, so one wrong early guess can't trap anyone.

The course's order stays: units don't move. Only recordings within a unit, and the shows, are reordered. The starting numbers are guesses, to be tuned on real use.

Phrases already have this. Their spaced repetition learns from every answer, so nothing changes there. They send no votes and get no estimate of difficulty, for now: that would mean collecting new data.

## Outside shows

- **Both kinds:** dramas for quick back-and-forth and feeling, talk for longer stretches.
- **Point at a moment, not a series.** Choose an episode and a start time, three to five minutes, with four questions about that part. "Any episode" stays as the fallback.
- **Climb:** read-aloud story, then one clear speaker, then an interview, then drama.
- **Same tap at the end,** plus "the link is dead".
- **Only links.** Nothing is copied. Someone has to watch each part and write its questions; a machine can't be trusted to describe a show it hasn't heard. Start with 12, two for each show.

## Improving the library for everyone

**The app has no accounts, and works fully without a server.**

1. Everything above works on the phone alone, and is part of the normal backup file.
2. Settings gets **Share how it's going**. It shows the exact text first, then opens the phone's share sheet. It holds recording ids, ratings, first-try scores and faults: no name, voice, dates or free text.
3. **Send to the makers (from 1.6.4)** opens a GitHub issue with the text filled in, up to 120 recordings, faults first. The person submits it themselves. It needs a GitHub account, so an email address should join it before the Play Store. Collect them with `gh api --paginate "repos/hanthor/guftagu/issues?state=all" > issues.json`, then `python3 tools/library/reports.py issues.json`.
4. A script in `tools/library` joins these files into a list: recordings to drop, recordings that are harder or easier than guessed, units that lose people.
5. `--skip` drops the faulty ones from the next packs. The corrected difficulty doesn't need new packs: with votes on, it reaches phones along with the totals (from 1.26).

With few learners the numbers mean little. Until about ten people have rated a recording, use reports only to find faults, not to rank. The voting service works out a difficulty from three votes up, but moves it from the measured one only as far as the answers justify.

**Votes** (switched on from 1.9.1) do the same without GitHub, for people who say yes. [votes/README.md](../votes/README.md) covers the service, how to put it online and how it can be cheated. In the app:

- Three phones giving the same reason set a recording aside until the owner has listened.
- With votes on, recordings three or more people called "just talking" come first. After two weeks of practice, one day in five goes to a recording nobody has judged.
- From 1.26 everyone's answers also change how hard a recording counts as.
- Without votes, only your own answers, the measurements and the check below count.

**The check by machine.** `tools/library/readaloud.py` looks for recordings that are slow, with hardly any fillers or restarts and many written-language words. It lists 73 of the 1,240 it can judge. They come later in the order and are asked about more often, but are never hidden. **Nobody has listened to them to see whether it is right.**

## Order of work

1. **Record it (done in 1.6).** Keep first-try answers, the tap and faults for each recording, in the store and backups. Hide faulty ones.
2. **Use it (done: length only in 1.6, words, speed and clearness from 1.25, other learners' answers from 1.26).** Difficulty for every recording, a level for the learner, and the new choice in `Course.kt`, with tests that simulate a weak, a steady and a fast learner.
3. **Show it.** "You found this hard three weeks ago" on Progress.
4. **Shows by moment,** the first 12.
5. **Share file (done in 1.6)** and the script that joins them.
6. **Poor recordings:** reasons, how they sounded, and the machine check (done). Votes (built, and online from 1.9.1).

Steps 1 and 2 go in `core`, so an iPhone app gets them too.

## How we'll know it works

- Most recordings are rated "just right", and fewer are left unfinished.
- Recordings once too hard are understood the second time.
- People come back the next week. Time spent in the app is not a goal.
