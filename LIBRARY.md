# Growing the recordings library

The app ships with 14 hand-checked recordings. Everything beyond that comes in **packs**: zip files the app can install from the phone or download. A pack never needs an app update, so the library can grow as far as open speech data allows.

## Where the recordings can come from

Figures are from the sources linked, looked up in December 2026.

| Source | What it holds | Licence | Verdict |
|---|---|---|---|
| [IndicVoices](https://huggingface.co/datasets/ai4bharat/IndicVoices) (AI4Bharat), Urdu | Unscripted answers and two-sided phone calls, transcribed, tagged by district. About 128 GB of Urdu archives, freely downloadable | CC BY 4.0 | **In use.** Lucknow, the rest of UP, Delhi, Hyderabad and Bihar are covered; Hindi archives add Madhya Pradesh and Rajasthan; no Mumbai speakers in any archive read so far |
| [Project Vaani](https://huggingface.co/datasets/ARTPARK-IISc/Vaani) (IISc, ARTPARK, Google) | About 31,000 hours of people describing pictures, 165 districts, about 2,100 hours transcribed ([paper](https://arxiv.org/html/2603.28714v3)) | CC BY 4.0 | **Best next step.** You must accept its terms on Hugging Face with your own account first |
| [Common Voice](https://mozilladatacollective.com/datasets/cmu5x1w3400cyo107st8cgsoq) Urdu | About 295 hours, 80 validated; single sentences read aloud | CC0 | Good for short drills, not for listening practice |
| FLEURS Urdu | Short read sentences | CC BY 4.0 | As above |
| LibriVox | Ghalib's ghazals read aloud | Public domain | A nice small poetry pack; needs text aligned by hand |
| [UrduSpeech](https://arxiv.org/pdf/2605.17846) | 156 hours from YouTube and television | Stated differently in different places | Leave until the licence is clear |

## Making packs

You need Python 3 with numpy, and ffmpeg.

1. **Build the Devanagari model** (once). It uses [Wiktionary extracts](https://kaikki.org) for Hindi and Urdu, plus any Hindi text with one sentence per line, such as [OPUS](https://opus.nlpl.eu) or [Tatoeba](https://tatoeba.org).
   `python3 tools/library/devanagari.py build Hindi.jsonl Urdu.jsonl sentences*.txt app/src/main/assets/languages/ur/{voices,stories,phrases,urdu,topics,dialogues}.txt model.pickle`
2. **Harvest.** An archive can be read as it downloads, so nothing big has to fit on disk:
   `python3 tools/library/harvest.py fetch https://iv-release.objectstore.e2enetworks.net/dmu_release/v4_Urdu_train.tgz | python3 tools/library/harvest.py indicvoices - --model model.pickle --pack lucknow --title Lucknow --district Lucknow`
   There are five archives, `v1` to `v5`. `--skip` takes a list of recording ids to leave out.
   Add `--unit health` to take only what one unit of the course needs.
   To see what an archive holds before harvesting, `python3 tools/library/harvest.py fetch <archive> | python3 tools/library/harvest.py survey found.tsv`, then `python3 tools/library/coverage.py <folder of packs> found.tsv`. [The content plan](docs/content-plan.md) explains how to choose.
   `--title` is the place the speakers are from. The app gives each place its own on/off switch, so don't mix places in one pack.
   `--format caf` packs the same sound as CAF instead of Ogg, in case the iPhone app needs it. Don't publish such a pack yet: the apps accept only `.ogg`. [Why it's there](docs/iphone-recordings.md).
   **Recordings filed as Hindi** work too (`v1_Hindi_train.tgz` to `v6`). They come with Devanagari, so the Urdu script is made instead: build its model once with `nastaliq.py build model.pickle <folder of packs> nastaliq.pickle`, then add `--nastaliq nastaliq.pickle`. Recordings where over 6% of the words have no known Urdu spelling are skipped, which leaves out formal Hindi and regional languages.
   **For a whole archive,** `harvest.py collect` keeps everything worth choosing from in one pass, and `choose.py` then makes the packs: easy stretches for beginners, thin units and calls first, no one speaker too often, and nothing that seems to name a private person. [The content plan](docs/content-plan.md#the-routine-for-each-round) has the commands. `python3 -m pytest tools/library` checks its rules.
3. **Correct words.** Add wrong spellings to `tools/library/spellings.txt`, then `harvest.py retext model.pickle dist/*.zip`.
   Urdu script doesn't show whether سر is सर or सिर, or اس is इस or उस, so `hearwords.py find` listens and picks. It needs the speech model from step 6. Read a sample of what it wants to change, then `hearwords.py apply`. If the pack is already published, raise its `version` as well.
4. **Publish.** Copy each new pack to the `packs` branch as `<id>-v<version>.zip` and push it. Then list the packs and push the list to `main`:
   `python3 tools/library/harvest.py catalog dist library/catalog.json https://github.com/hanthor/guftagu/releases/download/library/`
   GitHub Actions checks each file and adds it to the "Recording packs" release. The app reads the list from `main`, so new packs show up without an app update. Raise `version` in `pack.json` (as `retext` does) for people to be offered a corrected pack.
   Then list the ones that look read aloud, so the app offers them later: `python3 tools/library/readaloud.py <folder of all packs> --out app/src/main/assets/languages/ur/doubts.txt`. If votes are online, [tell the service](votes/README.md) about the new recordings too.
   To use another host, build with `-Pguftagu.catalog=https://…/catalog.json`. An empty value hides downloads.

5. **Title them.** Write a title and tags for each new recording, as below. Without them a recording goes by its topic, and is tagged by it.

6. **Time the words** (optional). Without this, a line lights up as a whole while it plays. With it, each word does.
   Unpack the packs into folders, fetch the model named at the top of `wordtimes.py`, then:
   `python3 tools/library/wordtimes.py align <model> found.jsonl app/src/main/assets/languages/ur <folder of each pack>…` (about 4 hours for 24 hours of sound on two busy cores; it carries on where it stopped)
   `python3 tools/library/wordtimes.py pack found.jsonl app/src/main/assets/languages/ur app/src/main/assets/languages/ur <folder of each pack>…`
   This writes `times.txt` for the built-in recordings and `times/<pack id>.txt` for each pack. They ship inside the app, so packs already published, and already on phones, gain word times without being downloaded again. A line is left out if the number of its words has changed since, so `retext` does no harm; run `pack` again if it did.

**Project Vaani** (Hindi set only). Accept the terms on [its page](https://huggingface.co/datasets/ARTPARK-IISc/Vaani) and make a read token. You also need `pyarrow`. The whole set is about 1.7 TB, so download a few files of it (`hf download ARTPARK-IISc/Vaani --repo-type dataset --include 'audio/Hindi/train-00000-*' --local-dir vaani`), then:

`python3 tools/library/harvest.py vaani vaani --model model.pickle --nastaliq nastaliq.pickle --district Lucknow --pack lucknow-vaani-hindi --title Lucknow --per-topic 200`

What one speaker said about one picture becomes one recording, with a short silence between utterances, under the topic "Describing pictures", so `--per-topic` caps the whole pack. The pack credits Project Vaani (CC BY 4.0). **This has not yet been run on real data:** it was written from the public column list and the paper's transcription rules. On the first run, check the district names, that rows of one speaker and picture belong together, how the transcripts look, and listen to some recordings. Before publishing, the app's About text, the store listing and `agent/`, which name only IndicVoices, need Vaani's credit too.

### Bengali recordings

`harvest.py indicvoices` also takes recordings whose description says they are Bengali. It needs no model, so leave out `--model`:

`python3 tools/library/harvest.py indicvoices <folder or -> --pack kolkata --title Kolkata --district Kolkata --out dist-bn`

Each line holds the corrected Bengali transcript, without tags, glosses or Latin letters, and a blank Devanagari place. Sensitive subjects, personal details and numbers said or written out are judged by the lists in `tools/library/bengali.py`, on both transcripts as they came too, since the sound keeps the English words, glosses and figures that cleaning takes out. Openings that end mid-phrase are judged by the same file. A run with `--model` is for Urdu and Hindi and passes Bengali recordings over, so languages don't share a pack; a call whose sides differ in this is left out. `catalog` doesn't list Bengali packs. Then `python3 tools/library/harvest.py common common.txt dist-bn/*.zip` writes the words of those packs, most frequent first.

`python3 tools/library/harvest.py language bn dist-bn/*.zip` writes the folder of a recordings-only Bengali language from such packs: `language.txt` (its places are the districts of the recordings, and it credits IndicVoices), `common.txt`, `dictionary/words.tsv` with only a heading, and empty `voices.txt`, `times.txt`, `pace.txt` and `doubts.txt`. The recordings themselves stay in the packs. It writes nothing if a pack isn't Bengali or there are no words. Run again, it rewrites the other files but keeps the `dictionary/words.tsv` that is there.

**No real Bengali recording has been harvested, downloaded or checked:** this was written for the dataset's format and tested on invented rows only. **Word help is still to be written**, and **the word lists and word help need a Bengali speaker's review.** The web version doesn't open such a folder, and there is no way to choose a language yet. Don't publish Bengali packs: the app can't open them yet, and its list of packs is for Urdu. `choose.py` passes Bengali recordings over, as its checks read Urdu and Hindi only.

For another dataset, write a reader like `indicvoices()` in `harvest.py`; the rest is shared. New districts and topics also need a line in `app/src/main/assets/languages/ur/urdu.txt`.

## Listening to what is published

[The listening sheet](docs/listening-sheet.md) has ten recordings from each newer pack (all of a smaller one) and every one in `doubts.txt`, each with a link to play it in the web version. It needs someone who understands spoken Hindi and Urdu.

1. Fetch the published packs, as below. Then run `python3 tools/library/listening.py page <folder of packs> <out folder>`. It copies the recordings on the sheet into `<out folder>/audio` and writes `<out folder>/index.html`, with the recordings in the sheet's order, each with its transcript and the six verdicts. The page does not say which recordings the check flagged. The out folder is local only: never commit it.
2. Open `index.html` in Firefox or Chrome. It works offline. Play a recording right through and choose its verdict: `fine`, `sounds read aloud`, `bad sound`, `words don't match`, `cut off` or `not suitable`. Choices are saved in the browser, and a verdict already on the sheet is already chosen.
3. Choose **Export decisions** whenever you like, in as many batches as you like. It saves `decisions.txt`, one `id | verdict` line for each recording you chose. Run `python3 tools/library/listening.py apply decisions.txt` to write them into the sheet, then commit the sheet. `apply` changes nothing and names the line if an id is not on the sheet, appears twice or has no valid verdict. You can also type a verdict in the last column of [the sheet](docs/listening-sheet.md) by hand. If an edit leaves a line that cannot be read, every command stops and names it, and changes nothing.
4. `python3 tools/library/listening.py sum` says how many flagged recordings were heard, what share of them sound read aloud, the same share for the others, and which are bad and should be removed. Calls and the Hindi archives are never judged by the check, so the others are only a rough comparison.

To renew the sheet after packs or `doubts.txt` change, fetch the published packs and run `write`. Verdicts already filled in stay.

`git fetch origin packs && mkdir -p dist && git archive FETCH_HEAD | tar -x -C dist && python3 tools/library/listening.py write dist`

## Titles and tags

A published pack never changes, so titles are kept apart from the packs, in [`library/titles.txt`](library/titles.txt), one line for each recording:

`id | tags | English | Urdu | Devanagari`

The file ships inside the app and also sits beside `catalog.json` on `main`. When the app checks for new recordings and finds a higher version there, it fetches the file and checks it against the checksum in `catalog.json`. So better titles reach everyone without new packs or an app update.

To add or correct some:

1. `python3 tools/library/titles.py show <folder of packs>` prints the recordings that have no title yet, with their words. Read each one and write its line.
   - **A title** is two to six words saying what this recording is about, in everyday language. If the transcript is unclear, keep it general. Never use a private person's name, number or address.
   - **Tags** can be several: `food home shopping family love work study health music film art travel city history language nature farming animals sport technology people faith politics caste law`. The interests in `Course.kt` are made of them.
   - **Faith, politics, caste and law get a `!`** (`faith!`). Such a recording is listed and can be searched for, but never picked or suggested. [These are waiting](docs/recordings-to-check.md). A person listens before the `!` comes off:
     1. `python3 tools/library/titles.py listen <folder of packs> <out folder>` makes an offline page (`index.html`, for Firefox or Chrome) with each waiting recording's audio, transcript, title and tags. The listener chooses clear, or keep with a reason, and exports the decisions. Batches are fine.
     2. `python3 tools/library/titles.py apply decisions.txt` removes the `!` from the cleared ones only, saves the reasons for the kept ones in `library/kept.txt`, raises the version if anything was cleared, and stamps `catalog.json`. A file with an unknown id, or a keep without a reason, changes nothing.
     3. Run `titles.py waiting` as below, and commit the changed files.
2. Raise the number in the first line of `titles.txt`.
3. `python3 tools/library/titles.py check <folder of packs>` finds missing and badly formed lines.
4. `python3 tools/library/titles.py stamp library/catalog.json` writes the new version and checksum into the list, and `titles.py waiting <folder of packs> docs/recordings-to-check.md` renews the list of those to check.
5. Push `titles.txt` and `catalog.json` to `main` together. The `catalog` step above stamps the list too.

`catalog.json` also says how many recordings each pack has `from` each district, so that the app can offer a place before anything from it is downloaded.

## How word times are made, and when they're not trusted

A Hindi speech model ([hindi_large_wav2vec2](https://huggingface.co/Harveenchadha/hindi_large_wav2vec2), Apache 2.0) hears how likely each letter is at each fiftieth of a second. Lining our Devanagari up with that gives each word a time. Urdu recordings work as well as Hindi ones, because every line has Devanagari. The model and its software are only needed on the computer that makes the files.

A line keeps no word times, and lights up whole as before, if:

- fewer than 60% of its words were recognised (a score of at least 0.5),
- a stretch of over 1.5 seconds holds two or more unrecognised words and no recognised one,
- there is over 1.5 seconds of loud sound between two words, which suggests the text has left something out, or
- unrecognised words fall in silence.

**Nobody has checked the times by ear.** [The content plan](docs/content-plan.md#marking-each-word) has the figures.

## What gets left out

Read-aloud items, noisy or clipped sound, long silences, recordings that spell out numbers, bank and ID services, and anything touching religion, law, government, news or a list of sensitive words. `choose.py` also leaves out full names, phone numbers, addresses, and answers that sound read or learnt. The filter is automatic: **nobody has listened to every pack recording**.

## Questions about a video

Questions about a stretch of a YouTube video go in `app/src/main/assets/languages/ur/video-questions.txt`, which is empty until someone has written some. **Only write about what you watched yourself,** to the end of the stretch and with the sound on. Don't work from a title, a description, captions or a machine's summary.

    # id | link | start | end | title | who watched it, and when
    ? question in Urdu script | Devanagari | roman | English
    + the right answer, in the same four
    - a wrong one
    - another wrong one

- **Id:** short, and never used before. Progress is saved under it.
- **Link:** a video that is also in `shows.txt`, or people will only find the questions by pasting its link.
- **Start and end:** minutes and seconds, such as `1:05` or `1:05.5`. Take them from the player, and play the clip once more to check them.
- **Title:** in English, with a line for it in `urdu.txt`. The learner sees it with the questions, after the video opens.
- **Who watched it:** a public name and a date. It stays in the file and isn't shown.
- **Answers:** one right and at least one wrong. The app shuffles them. The answer has to be in what's said in the clip, not only in the picture.

Never copy what's said word for word beyond the few words a question needs. `gradle :core:jvmTest` reads the file and says which entry is wrong, if one is. The web version doesn't show these questions yet.

## Pack format

`<id>.zip`, stored flat:

- `pack.json`: `format` (1), `id`, `version`, `title`, `credit`, `source`, `licence`, `licenceUrl`, `changes`
- `clips.txt`: for each recording
  - `# id | step 1-6 | topic | place | who | seconds` and, for calls, `| first role | second role`
  - `@ question they were asked | Devanagari` (optional)
  - `= start | end | Urdu | Devanagari | roman | English`; the last two may be blank. On calls each text starts with `A: ` or `B: `
  - optional `?` questions and `*` vocabulary, as in `app/src/main/assets/languages/ur/voices.txt`
- `<clip id>.ogg`: Opus, mono
- `times.txt`: when each word is said (optional, and only from the version of the app that has word times; older ones refuse a pack with a file they don't know)

With no written questions, the app asks which lines the learner heard. Lengths climb by themselves: about half a minute first, five seconds more after each recording finished.
