# Backup format

A backup is how someone moves to another phone: they save it on one and restore it on the other. There is one format, and one piece of shared code that reads and writes it: `export()` and `restore()` in [`Store.kt`](../core/src/commonMain/kotlin/app/guftagu/Store.kt). The Android app and the [web version](../web/README.md) save and restore backups with it, and keep their own progress in the same form.

The iPhone app does the same and sets its reminders again after a restore, but **saving and restoring haven't been tried on an iPhone yet**. Trying it is among the checks under [A2.2 of the epic](iphone-epic.md#milestone-2-practice-without-reminders).

[`backup-1.11.json`](../core/src/commonTest/data/backup-1.11.json) is a complete example. `BackupTest` checks the shared code against it on the JVM and in JavaScript. [`BackupMoveTest`](../core/src/phoneTest/kotlin/app/guftagu/BackupMoveTest.kt) moves it from Android to iPhone and back on the JVM, through the shared code and files, not through either app's buttons. Both can run on an iPhone simulator too, but the iPhone CI job is turned off for now. `SharedTest` checks a real one from version 1.4.

## Version 1

A backup is one JSON object in UTF-8. The order of keys doesn't matter. A **day** is a whole number: days since 1 January 1970, by the phone's own calendar.

| Field | Needed | Holds |
|---|---|---|
| `version` | | `1`. Written, but not read yet |
| `memory` | yes | Card key to `[stability, difficulty, last, due, reps, lapses]`. `last` and `due` are days |
| `days` | yes | Day, as a string, to what was done on it: `r` reviews, `p` of them passed, `n` new cards, `s` seconds, `d` ids of the activities finished |
| `finished` | yes | Activity id, such as `talk:mehmaan`, to the day it was last finished. From 1.29 also `book:` for picture books and `watch:` for videos for beginners. From 1.30 also `together:` and a book or tale, for the day a story was made up from its pictures. From 1.15 also `easy:` and the id of a kept word, to the day it was called easy |
| `misses` | yes | Word in a reading lesson to how much it still needs practice |
| `heard` | | Recording id to `felt`, `right`, `asked`, `fault`, and optionally `sounded`, `plays`, `again` (days until they want to hear it again, 0 for never; from 1.26) and `stops` (how often a new word, the speed or the meaning stopped them: `WORD`, `FAST`, `MEANING`) |
| `kept` | | Kept word's id to `word`, `line`, `day`, `clip`, `at` (seconds), `meaning` and `own`: `{text, voice, day}`, or `{}` if there is no sentence. `word` and `line` are `[Urdu, Hindi, roman, English]` |
| `told` | | List of tellings: `id`, `day`, `seconds`, `topic`, `text`, `phone`, `first`, `rest`, `marks`, a list of `{at, slip}`, and optionally `round`, the id of the question it answers, and `fixes`, a list of what the learner wants to say better, from 1.15. If they went through it sentence by sentence (after 1.36): `far`, how many seconds they've gone through, and `said`, a list of sentences a speaker would put another way: `{n, from, to, day, mine, theirs, why, voice, next}`. `voice` is how long the guide's recording of it is, 0 for none; the recording itself isn't in the backup |
| `looked` | | Ids of words looked up, the latest first |
| `sought` | | The last few searches, the latest first, from 1.22. Absent when there are none |
| `scenes` | | List of clips kept from YouTube, from 1.13: `video` (YouTube's 11-letter id), `from` and `to` (seconds), `title`, `day`, `ask` and `note` (the learner's own words, or blank). One without a real id is left out |
| `talks` | | List of talks with real people, from 1.16: `id`, `day`, `ask` (the id of the question), `fresh` and `next` (the learner's own words, or blank). Absent when there are none |
| `lives` | | List of stories from people's lives being worked through: `id`, `day`, `ask` (the id of the question, or blank for one that began with a recording), `step`, `story` (the recording's id on this phone, `elsewhere`, or blank), `far` (whether they send recordings from another phone), `unclear` and `more` (lists of marked places: `n`, `at` in seconds or below 0, `note`, `done`, `story`, and where there is any: `from`, the recording it was marked in if that isn't the first, and `did`, what has been done with its own recording, from `CLEARED`, `WORDS`, `LOOKED` and `HEARD`), `pick` (the `n` in `more` being asked about, or 0), `sum` (the learner's own words) and `talk` (the id in `talks`, or 0). The recordings themselves aren't in the backup. Absent when there are none |
| `offer` | | What Today offers, from 1.25: `day`, `sign` (the answers it was made for) and `items`, a list of `[kind, key, cause, note]`. Absent until Today was opened |
| `tastes` | | Kind of practice to `[times offered, times done, day last offered]`, from 1.25 |
| `passed` | | What was turned down, to the day, from 1.25. Forgotten after 90 days |
| `words` | | Word, as written in `common.txt`, to `[signs for or against it being known, from -4 to 4; times met; day last met]`, from 1.26 |
| `restart` | | For somebody who came back after a long break: `day` and `level` they started again from, `at` (the session they are at, 7 after the last), `did` (what is done of it) and `opened`. Absent unless they did |
| `settings` | yes | See below |

A card key is an id and a letter: `:L` listen, `:P` speak, `:W` kept word, `:V` clip from a video, `:R` reading. `felt`, `fault`, `sounded` and `slip` are the names of the enum values in the code, so those names must not change. Except for `slip`, blank means none.

### Settings

Needed: `ur`, `hi`, `ro` (scripts shown), `f` (feminine forms), `new` (new cards a day), `voice`, `hour` (see below), `welcomed`.

Optional: `only` (No English), `readsHi`, `readsUr`, `unit`, `teacher`, `taught`, `placesOff`, `keepUp`, `askedMore`, `answered` (written when true), `level`, `lean`, `interests`, `noReading`, `place`, `nudges`, and (written when non-default) `phase` (1–6), `speakPhase` (1–6), `listenOnly`, `phasePinned`, `placed`, `spectrum` (0–4), `learnHi`, `learnUr`. One that is missing gets its default from `Settings`.

`nudges` holds the reminders. If it is there, all of these must be:

| Field | Holds |
|---|---|
| `practice` | Minutes after midnight of the daily reminder, or -1 for none |
| `days` | Practice days, from 1 (Monday) to 7. None is read as all seven |
| `streak`, `message`, `weekly` | Whether each of these is on |
| `phrases` | Cards a day in notifications, 0 to 6 |
| `from`, `to` | Hours between which anything but the daily reminder may come. `from` is 5 to 19, and `to` is at least 4 later and at most 23 |
| `offered` | Whether the app has offered reminders |

`hour` is the hour of the daily reminder, or -1, for versions up to 1.3. It is only read when `nudges` is missing.

## What must survive a move

- **Card dates** are `last` and `due` in `memory`. Stability and difficulty decide the dates after that.
- **Reminders** are `settings.nudges`. The phone's own schedule isn't in the backup, so an app must schedule them again after a restore. The new phone also has to be allowed to show notifications.
- **The streak** isn't stored. It is counted from `days`, where a day counts if `r` is above 0 or `d` isn't empty, and from `settings.nudges.days`, since days off don't break it.

Left out: the learner's voice recordings, downloaded packs, and the random number used for votes.

## Changing it

- Add fields, with a default for backups that lack them. Older versions of the app pass over fields they don't know, and drop them when they next save.
- Don't rename, remove or give a new meaning to a field, and don't add one that must be there. No released app checks `version`, so a higher number wouldn't stop it from misreading the file.
- Add the field here and to the example.

A file that can't be read, or lacks a needed field, is refused and the progress on the phone stays as it was.
