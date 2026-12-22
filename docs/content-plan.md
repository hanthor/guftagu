# The course, and how to grow it

The aim is a library big enough that you never run out of real people to listen to, arranged so that every new recording lands where it's useful.

## How the course is put together

[`course.txt`](../app/src/main/assets/course.txt) lists 13 units. Each has one theme and one thing you'll be able to do:

```
# food | What's cooking | Order, praise and explain food
phrases: t07 g04 …          ids from phrases.txt
clips: chulha khana salan   checked recordings from voices.txt
talk: …                     from dialogues.txt
story: chaay                from stories.txt
speak: 2                    line in topics.txt, counting from 0
topics: Cooking, Ordering food
```

`topics` does the growing. A recording in a pack joins the unit that claims its topic, with no app update. The unit offers its shortest checked recordings first, then library ones whose length suits how much you've already listened to.

To add a unit, add a block and put its title and goal in `urdu.txt`. A test fails if anything written for the app has no place in the course, or two.

## Two kinds of recording

| | Checked | Library |
|---|---|---|
| Comes with | the app | packs you download |
| Has | English, roman, questions, vocabulary, a corrected transcript | the dataset's own transcript, with Devanagari made by machine |
| Checked by | hand, against the transcript | an automatic filter |
| Costs | about an hour of care each | almost nothing |

The library gives quantity. Checked recordings give each unit its backbone. Promoting good library recordings to checked ones is the slow, valuable work.

## What each unit should have

At least 3 checked recordings that climb in length, 30 library recordings with 5 or more in each length band, a conversation, a story, a speaking topic and 10 phrases.

See what's missing at any time:

`python3 tools/library/coverage.py <folder of packs>`

@@TABLE@@

## Where more comes from

@@SUPPLY@@

## The routine for each round

1. **Look for gaps.** Run `coverage.py` and pick the thinnest units.
2. **Survey an archive** without keeping it: `curl -s <archive> | python3 tools/library/harvest.py survey found.tsv`. Then `coverage.py packs found.tsv` shows what it could add to each unit.
3. **Harvest for those units:** `harvest.py indicvoices - … --unit nature --unit health`.
4. **Listen to a sample.** Play ten from each new pack. Put the ids of bad ones in a `--skip` file and harvest again.
5. **Publish** as in [LIBRARY.md](../LIBRARY.md#making-packs). Phones see the new packs without an app update.
6. **Promote a few.** Take the best two or three into `voices.src.txt` with questions, vocabulary and English.

## Order of work

1. **Fill the thin units from IndicVoices.** No new code or permission is needed.
2. **Give every unit checked recordings.** Four have none: House and home, Hearts and quarrels, A more beautiful Urdu, and Leaving, slowly.
3. **Let listeners report a bad recording** from the app, kept on the phone and shared only if they choose. Nobody can listen to everything in advance, so this is how quality holds as the library grows.
4. **Add Vaani,** the biggest open source. Someone must first accept its terms on Hugging Face with their own account. It needs a new reader in `harvest.py`, and a topic for each recording, because its speakers describe pictures.
5. **Record our own.** Open datasets have almost no arguments, apologies, gossip or poetry, and little from Lucknow. Friends there can fill exactly those gaps: two people, one situation from the unit, two or three minutes. This is the only source for Hearts and quarrels.

## Rules for anything new

- **Licence:** CC BY, CC0 or public domain, stated by the source itself. Not non-commercial, and not "found on YouTube".
- **Consent for our own recordings:** keep each speaker's written consent, the licence they agreed to, their city and dialect. Store consent forms outside this repository, and no names in packs.
- **Synthetic voices** never go in unless marked `source: "tts_draft"`, and never count as real voices.
- **No sensitive topics by machine.** Religion, politics, law and news need a person's judgement.
- **Say where people are from.** Hyderabad and Bihar sound different from Lucknow. That's worth hearing, and worth labelling.
