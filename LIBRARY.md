# Growing the recordings library

The app ships with 14 hand-checked recordings. Everything beyond that comes in **packs**: zip files the app can install from the phone or download. A pack never needs an app update, so the library can grow as far as open speech data allows.

## Where the recordings can come from

Figures are from the sources linked, looked up in December 2026.

| Source | What it holds | Licence | Verdict |
|---|---|---|---|
| [IndicVoices](https://huggingface.co/datasets/ai4bharat/IndicVoices) (AI4Bharat), Urdu | Unscripted answers and two-sided phone calls, transcribed, tagged by district. About 128 GB of Urdu archives, freely downloadable | CC BY 4.0 | **In use.** Lucknow and the rest of UP are well covered |
| [Project Vaani](https://huggingface.co/datasets/ARTPARK-IISc/Vaani) (IISc, ARTPARK, Google) | About 31,000 hours of people describing pictures, 165 districts, about 2,100 hours transcribed ([paper](https://arxiv.org/html/2603.28714v3)) | CC BY 4.0 | **Best next step.** You must accept its terms on Hugging Face with your own account first |
| [Common Voice](https://mozilladatacollective.com/datasets/cmu5x1w3400cyo107st8cgsoq) Urdu | About 295 hours, 80 validated; single sentences read aloud | CC0 | Good for short drills, not for listening practice |
| FLEURS Urdu | Short read sentences | CC BY 4.0 | As above |
| LibriVox | Ghalib's ghazals read aloud | Public domain | A nice small poetry pack; needs text aligned by hand |
| [UrduSpeech](https://arxiv.org/pdf/2605.17846) | 156 hours from YouTube and television | Stated differently in different places | Leave until the licence is clear |

## Making packs

You need Python 3 with numpy, and ffmpeg.

1. **Build the Devanagari model** (once). It uses [Wiktionary extracts](https://kaikki.org) for Hindi and Urdu, plus any Hindi text with one sentence per line, such as [OPUS](https://opus.nlpl.eu) or [Tatoeba](https://tatoeba.org).
   `python3 tools/library/devanagari.py build Hindi.jsonl Urdu.jsonl sentences*.txt app/src/main/assets/{voices,stories,phrases,urdu,topics,dialogues}.txt model.pickle`
2. **Harvest.** An archive can be read as it downloads, so nothing big has to fit on disk:
   `curl -s https://iv-release.objectstore.e2enetworks.net/dmu_release/v4_Urdu_train.tgz | python3 tools/library/harvest.py indicvoices - --model model.pickle --pack lucknow --title Lucknow --district Lucknow`
   There are five archives, `v1` to `v5`. `--skip` takes a list of recording ids to leave out.
3. **Correct words.** Add wrong spellings to `tools/library/spellings.txt`, then `harvest.py retext model.pickle dist/*.zip`.
4. **Publish.** Attach the packs to a GitHub release, then point the catalogue at them and push it to `main`:
   `python3 tools/library/harvest.py catalog dist library/catalog.json https://github.com/hanthor/guftagu/releases/download/<tag>/`
   The app reads `library/catalog.json` from `main`, so new packs show up without an app update. Upload the packs before pushing the catalogue. Raise a pack's `version` (as `retext` does) for installed copies to be offered the new one, and never replace a published file: each download is checked against its SHA-256.
   To use another host, build with `-Pguftagu.catalog=https://…/catalog.json`. An empty value hides downloads.

For another dataset, write a reader like `indicvoices()` in `harvest.py`; the rest is shared. New districts and topics also need a line in `app/src/main/assets/urdu.txt`.

## What gets left out

Read-aloud items, noisy or clipped sound, long silences, recordings that spell out numbers, bank and ID services, and anything touching religion, law, government, news or a list of sensitive words. The filter is automatic: **nobody has listened to every pack recording**.

## Pack format

`<id>.zip`, stored flat:

- `pack.json`: `format` (1), `id`, `version`, `title`, `credit`, `source`, `licence`, `licenceUrl`, `changes`
- `clips.txt`: for each recording
  - `# id | step 1-6 | topic | place | who | seconds` and, for calls, `| first role | second role`
  - `@ question they were asked | Devanagari` (optional)
  - `= start | end | Urdu | Devanagari | roman | English`; the last two may be blank. On calls each text starts with `A: ` or `B: `
  - optional `?` questions and `*` vocabulary, as in `app/src/main/assets/voices.txt`
- `<clip id>.ogg`: Opus, mono

With no written questions, the app asks which lines the learner heard. Lengths climb by themselves: about half a minute first, five seconds more after each recording finished.
