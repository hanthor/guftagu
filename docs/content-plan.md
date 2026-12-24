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
shows: …                    from shows.txt, optional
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

On 22 December 2026 the 15 packs hold 1,253 recordings, 24.3 hours. The thinnest units:

| Unit | Checked | Library | Left in the archives, before the sound check |
|---|---|---|---|
| Come in, sit down | 1 | 0 | 0 |
| Hearts and quarrels | 0 | 0 | 0 |
| How are you feeling? | 1 | 33 | 58 |
| Leaving, slowly | 0 | 42 | 88 |
| With respect, I disagree | 1 | 80 | 136 |

The first two can't be filled from the datasets we know: nobody in them receives a guest or argues with a friend. Every other unit now has over 30 library recordings, so checked recordings are the next gap.

## Where more comes from

Part of IndicVoices has been surveyed: archives `v1`, `v2`, `v4` and `v5`, not all to the end. Beyond the packs they hold about 2,800 recordings that pass the filter on their transcripts, 56 hours. Many of those will fail on noise, which is only judged at harvest. By far the largest archive, `v3` (61 GB), hasn't been surveyed.

**The Hindi archives** hold everyday Hindustani too, filed as Hindi. The packs with `-hindi` in their id came from `v5` and `v6`, keeping people from Lucknow, Hardoi, Sitapur, Ayodhya and New Delhi: 136 recordings passed. Both archives are now used up for those places; they also hold many people from Azamgarh, Mau, Pratapgarh, Bihar, Madhya Pradesh and Rajasthan. The filter drops formal Hindi, by the share of words Urdu doesn't know. Hindi `v1` to `v4` haven't been harvested.

[LIBRARY.md](../LIBRARY.md#where-the-recordings-can-come-from) compares the other sources.

## Places and their Urdu

Every pack is titled with the place its speakers are from, and **Library → More recordings** has a switch for each place. A place that's off leaves Today, the course and the list, but stays on the phone. A new place needs only a pack with a new title and a line in `urdu.txt`.

| Place | Where it stands |
|---|---|
| Lucknow | 384 recordings, 7.4 hours |
| Delhi | 226 recordings, 3.5 hours |
| Hyderabad | 92 recordings, 1.4 hours. Some clearly Hyderabadi ("wait kar ra hun", "mere ko") |
| Mumbai | **No source yet.** The archives surveyed so far have Maharashtra speakers only from Nashik, which isn't Mumbai's speech, so they shouldn't carry its name. The biggest archive, `v3`, hasn't been surveyed |

A place says where someone lives, not how they speak. IndicVoices speakers often answer formally, so a pack may hold little of what makes Hyderabadi or Bambaiya Hindi distinct. To teach a dialect properly each one also needs:

1. A native speaker to listen and pick the recordings that really show it.
2. Its own short list of words and forms beside their Lucknow equivalents.
3. Checked recordings and one conversation in it.

Lucknow stays the course's own voice. Other places are for listening, so nobody picks up a mixture by accident.

## Shows outside the app

[`shows.txt`](../app/src/main/assets/shows.txt) lists podcasts and dramas for advanced learners, and units point to them. The app links to them, or plays them in YouTube's own player, so nothing is copied. The learner picks an episode, listens for ten minutes, then answers four questions aloud and retells it. The questions suit any episode, because we can't know which one was chosen. Interviews (`life`) are single videos with questions about the person. The app doesn't judge the answers.

To add a show, use its official page, check the link opens, and say honestly how hard it is and whether it leans to Hindi or Urdu. The next step is a set of episodes chosen by hand with their own questions, which needs someone to listen to each one.

## Video stories

**We only link to these, or play them in YouTube's own player.** Nothing is copied: no video, sound, captions or transcript. That settles the licence question, so nothing waits on permission. Nobody has watched them through yet.

- **[Interviews from the University of Texas](https://hindiurduflagship.org/):** four are in `shows.txt`, chosen for everyday speech over literary Hindi. Two open the university's own video files. The other two open pages whose videos are on Vimeo; Vimeo lists them, but wouldn't play them for our script, so try both on a phone. **Most of the others are gone:** their pages open, but say the video isn't available. Two more files work and aren't used: Susham Bedi (53 minutes, literary) and Prahlad Singh Tipanya (43 minutes, on Kabir). Putting clips inside the app would still need [the university's permission](drafts/university.md).
- **YouTube is the best source.** It has what the open datasets lack, Mumbai and Hyderabad speech above all. Six are in `shows.txt`, picked by title, maker and length: nobody has watched them yet. More to try:
  - The rest of [Dying Stories of Purani Dilli](https://www.youtube.com/watch?v=gwJFy8Qvy4c) (Hindustan Times): seven films of 7 to 9 minutes with Old Delhi craftspeople.
  - More [Qissagoi](https://www.youtube.com/watch?v=f0DXUN4El8I) with Himanshu Bajpai (The Lallantop), 4 to 5 minutes each.
  - [Small Spaces, Big Dreams](https://www.youtube.com/watch?v=8rc1QFXCkuY) (BBC Hindi), 21 to 25 minutes each.
  - [The Slow Interview](https://www.youtube.com/watch?v=8Jnb9xfjocA) with Neelesh Misra: unhurried, but over an hour each.
- **archive.org was thin.** Its Lucknow results are mostly newsreels, lectures and films, not people talking. Uploads there often don't say who owns them, so check before linking.
- **[The 1947 Partition Archive](https://www.1947partitionarchive.org):** life stories from people who saw Partition, some in Urdu and Hindi. Link only; most need permission. The stories can be distressing, so say so before opening one.
- **An "Easy Urdu" doesn't seem to exist.** Easy Languages films street interviews with subtitles in many languages, but no Hindi or Urdu series turned up. Friends in Lucknow with a phone could fill that gap.

## More sources, and more languages

**We have used a small part of IndicVoices.** The packs hold 24 hours. The Urdu archive `v3` (61 GB) and the Hindi archives `v1` to `v4` haven't been harvested, and need no permission or new code. That comes before any new source. After it, Vaani. UrduSpeech is no use to us even where it claims an open licence, because its sound was taken from YouTube and television. The commercial Hindi sets sold for speech recognition aren't open.

**NCERT textbooks and activities can't be imported.** The books forbid republication without written permission, and [DIKSHA](https://diksha.gov.in/about-us/), the government's site for them, puts textbooks under CC BY-NC-ND and most other material under CC BY-NC-SA. We take nothing non-commercial. Single videos on DIKSHA carry their own licence, and many in Hindi and Urdu say CC BY 4.0, so they could be used one at a time. A search found about 51,000 Hindi and 4,800 Urdu videos. They are mostly teachers explaining a lesson, which is not the talk we are short of, and nobody has listened to a sample yet. [NROER](https://creativecommons.org/2013/08/14/india-launches-national-repository-of-open-educational-resources/), the older collection, was launched under CC BY-SA, but its site did not answer when tried.

**StoryWeaver is the better find for beginners.** Pratham Books publishes [children's picture books under CC BY 4.0](https://storyweaver.org.in/open_content), about 5,200 in Hindi and 840 in Urdu, some without words. They suit beginners' stories, and "tell me what's happening in this picture". Check the licence line in each book.

**Other public videos:** link to them, as we do with shows. Those on YouTube can also be watched in the app. Being free to watch doesn't make a video free to copy.

**Other Indian languages are realistic,** because IndicVoices covers 22 of them in the same format under the same licence. What each part would take:

| Part | Work |
|---|---|
| Recordings, downloads, reviews, difficulty | Little. They hardly depend on the language |
| Scripts | More. Every line has fixed places for Urdu, Devanagari and roman. That becomes a list of scripts for each language |
| Course, phrases, conversations, stories, instructions | Most of it. About 1,900 lines, written afresh by someone who speaks the language, not translated |
| Phone voices, men's and women's | Check for each language |

**Suggested way:** first keep each language's files in a folder of its own with a short settings file (name, scripts, voices, places), with Urdu as the only one, so nothing changes for learners. Then try one more language with recordings, word help and levels only, and no course. Punjabi or Bengali would show whether the split holds. Do this after the word help and levels in [the learning review](learning-review.md), so they are built once, for any language.

## Marking each word

The archives time whole lines, not words, so a speech model worked out when each word is said, once, on a computer. **Nobody has checked the result by ear.** Everything below was measured by machine. [LIBRARY.md](../LIBRARY.md#how-word-times-are-made-and-when-theyre-not-trusted) says how it's done.

On 24 December 2026 it was run over all 1,253 published recordings and the 14 built-in ones, 215,662 words:

| | Words that are marked | The rest light up as whole lines |
|---|---|---|
| All | 87% | 13% |
| One person talking | 95% | 5% |
| Phone calls | 62% | 38% |

By pack it runs from 72% (Lucknow's calls) to 97%.

How far to trust it:

- **Speech made by computer, where the true times are known:** 99% of 1,101 words were within a tenth of a second, and all within two tenths. It is much cleaner than real speech, so this is the best case.
- **The wrong text on purpose:** all 123 lines were refused. With five wrong words put into a good line, 28% of lines still got through, but the right words stayed in place.
- **A second, smaller model** on 45 recordings: 94% of trusted words within 0.3 seconds with one speaker, 84% on calls. Where they disagree, ours almost always starts on sound and the smaller one in silence.
- **Where it's weakest:** calls, English words and numbers, people talking over each other, and unclear endings. Within trusted lines about one word in nine wasn't recognised by itself and is only held in place by its neighbours, so its mark can be early or late.

**Check it by ear next:** listen to ten recordings, three of them calls, and watch the mark. If it's often wrong, raise the limits in `doubt()` in `wordtimes.py` and run `pack` again, which takes seconds. The slow part, about four hours, needn't be repeated if `found.jsonl` is kept.

New packs need their word times made too. Until then their lines light up whole.

## The routine for each round

1. **Look for gaps.** Run `coverage.py` and pick the thinnest units.
2. **Survey an archive** without keeping it: `python3 tools/library/harvest.py fetch <archive> | python3 tools/library/harvest.py survey found.tsv`. Then `coverage.py packs found.tsv` shows what it could add to each unit.
3. **Harvest for those units:** `harvest.py indicvoices - … --unit nature --unit health`.
4. **Listen to a sample.** Play ten from each new pack. Put the ids of bad ones in a `--skip` file and harvest again.
5. **Publish** as in [LIBRARY.md](../LIBRARY.md#making-packs). Phones see the new packs without an app update.
6. **Promote a few.** Take the best two or three into `voices.src.txt` with questions, vocabulary and English.

## Order of work

1. **Survey `v3`** and harvest what it adds, including any Mumbai speakers. No new code or permission is needed.
2. **Give every unit checked recordings.** Four have none: House and home, Hearts and quarrels, A more beautiful Urdu, and Leaving, slowly.
3. **Let listeners report a bad recording** and rate how hard it was. [The feedback plan](feedback-plan.md) says how that reorders the library. Nobody can listen to everything in advance, so this is how quality holds as the library grows.
4. **Add Vaani,** the biggest open source. Someone must first accept its terms on Hugging Face with their own account. It needs a new reader in `harvest.py`, and a topic for each recording, because its speakers describe pictures.
5. **Record our own.** Open datasets have almost no arguments, apologies, gossip or poetry, and little from Lucknow. Friends there can fill exactly those gaps: two people, one situation from the unit, two or three minutes. This is the only source for Hearts and quarrels.

## Rules for anything new

- **Licence:** CC BY, CC0 or public domain, stated by the source itself. Not non-commercial, and not "found on YouTube".
- **Consent for our own recordings:** keep each speaker's written consent, the licence they agreed to, their city and dialect. Store consent forms outside this repository, and no names in packs.
- **Synthetic voices** never go in unless marked `source: "tts_draft"`, and never count as real voices.
- **No sensitive topics by machine.** Religion, politics, law and news need a person's judgement.
- **Say where people are from.** Hyderabad and Bihar sound different from Lucknow. That's worth hearing, and worth labelling.
