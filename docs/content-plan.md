# The course, and how to grow it

The aim is a library big enough that you never run out of real people to listen to, arranged so that every new recording lands where it's useful.

How units, the Hindi–Urdu slider and every other kind of content sit across the six learning phases, and where the curve is thin: [Phases, placement and the learning ramp](curriculum-ramp.md).

## How the course is put together

[`course.txt`](../app/src/main/assets/languages/ur/course.txt) lists 13 units. Each has one theme and one thing you'll be able to do:

```
# food | What's cooking | Order, praise and explain food
phrases: t07 g04 …          ids from phrases.txt
clips: chulha khana salan   checked recordings from voices.txt
talk: …                     from dialogues.txt
story: chaay                from stories.txt; the longer ones in tales.txt need no place
speak: 2                    line in topics.txt, counting from 0
topics: Cooking, Ordering food
shows: …                    from shows.txt, optional
```

`topics` does the growing. A recording in a pack joins the unit that claims its topic, with no app update. A theme's page lists all its recordings, the shortest first.

Today chooses its recording from everything that suits the learner, going by how hard its words are, how fast and clearly it's spoken and how long it is. The unit is one pull among several, beside words being learnt, the chosen place and interests. The app's own recordings from units reached so far get a bonus. `Course.pick` in [`Course.kt`](../core/src/commonMain/kotlin/app/guftagu/Course.kt) has the rules.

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

`just count` counts what there is at each level and on each topic, and `just goals` shows the scorecard. [goals.md](goals.md) shows which units, and which levels, meet their goals. For what's missing by length of recording:

`python3 tools/library/coverage.py <folder of packs>`

On 25 December 2026 [`catalog.json`](../library/catalog.json) lists 49 packs, all published. **Nobody has listened to them all.**

| | In the 49 packs |
|---|---|
| Recordings | 2,847 |
| Hours | 39.5 |
| Two people talking | 620 |
| Filed as Hindi | 902 |
| Size | 491 MB |

Library recordings in each unit, from `coverage.py`:

| Unit | Checked | Library |
|---|---|---|
| Come in, sit down | 1 | 0 |
| And then what happened | 3 | 299 |
| Rivers, weather, seasons | 2 | 151 |
| Out in the city | 1 | 353 |
| What's cooking | 3 | 324 |
| In the bazaar | 1 | 398 |
| How are you feeling? | 1 | 161 |
| House and home | 0 | 286 |
| Hearts and quarrels | 0 | 0 |
| With respect, I disagree | 1 | 189 |
| A more beautiful Urdu | 0 | 397 |
| Leaving, slowly | 0 | 105 |
| Whole conversations | 1 | 184 |

**How they went out:** 1,253 recordings were published first. The 1,010 easy ones followed in 1.13.1, 152 calls in 1.21 (packs ending in `-calls-5`) and 432 longer ones in 1.23 (ending in `-6`). An AI assistant read the calls and the longer ones first. Of the calls, it dropped 14 and corrected wrong words in 25, such as `عام` for `آم` in three calls about mangoes. Of 720 longer ones it read, 432 were kept. About 1,400 more longer recordings of one person talking are still unpublished, unread and without titles.

Hearts and quarrels, and Come in, sit down, can't be filled from the datasets we know: nobody in them receives a guest or argues with a friend. Checked recordings are the next gap everywhere else.

## Where more comes from

Each archive below was read to its end on 23 and 24 December 2026, without keeping it. "Kept" passed the filters on words and sound.

| Archive | Size | Unscripted | Kept | Who is in it |
|---|---|---|---|---|
| Urdu `v3` | 61 GB | 11,693, 210 hours | 3,252, 75 hours | Delhi, Hyderabad, western and eastern UP, Purnia and Saharsa, Nashik, 226 from Lucknow |
| Hindi `v1` | 14 GB | 4,072, 62 hours | 1,004, 21 hours | Jaipur, Jodhpur, Karauli, Sonbhadra |
| Hindi `v2` | 18 GB | 4,480, 71 hours | 994, 20 hours | Bhopal, Jodhpur, Sonbhadra, Mirzapur |
| Hindi `v3` | 55 GB | 8,952, 221 hours | 2,596, 79 hours | Jabalpur, Ujjain, Betul, Gwalior, Prayagraj, Jaunpur, Varanasi |
| Hindi `v4` | 42 GB | 4,812, 181 hours | 1,416, 58 hours | Hoshangabad, Ghazipur, Chandauli, Begusarai, Samastipur, 54 from Lucknow |

A download runs at 12 to 16 MB a second, so `v3` took 77 minutes and the four Hindi archives nearly three hours.

**What these five don't have:** nobody from Mumbai, and nobody from Ayodhya or Sitapur. Balrampur and Pratapgarh are the only other Awadh districts with more than a few people. The published packs from Hindi `v5` and `v6` already use those archives' people from Lucknow, Hardoi, Sitapur, Ayodhya and New Delhi.

**What is still there:** archives `v1`, `v2`, `v4` and `v5` in Urdu hold about 2,800 recordings beyond the packs that pass on their transcripts, 56 hours; many will fail on noise, and those four archives weren't all read to the end. Of the 253 hours kept this time, a second round of packs took about 43, and only about 15 of those, 6% of what was kept, are published: the packs with `-easy-4`, `-calls-5` and `-6` in their names. Most of the other 28 are the unread longer recordings mentioned above. What never got into a pack was mostly passed over by the stricter word and privacy checks, or because its topic, place or speaker already had enough.

**Calls are the best find.** The dataset notes the two parts people were given, such as customer and tailor, or doctor and patient. `choose.py` puts each call in the unit it's about: plumbers and tailors in House and home, shops in the bazaar, doctors under health, job interviews under work. Calls about police, politics, law, loans and insurance are left out.

**Some interests stay thin.** By the tags in [the learning review](learning-review.md#6-what-you-want-to-talk-about), love and marriage has only 29 recordings the app can offer, against 528 for work and study. Religion wasn't harvested, because it needs a person's check.

[LIBRARY.md](../LIBRARY.md#where-the-recordings-can-come-from) compares the other sources.

## Cutting long recordings

Measured on 30 December 2026 over all 2,847 recordings in the 49 packs of `catalog.json`, downloaded and checked against their hashes:

`python3 tools/library/cuts.py <folder of packs> --pause 0.1`

Without `--out` it only counts; no pack changes. The pause is 0.1 seconds between the timed lines, which is 0.3 seconds of silence, as lines are padded on both sides. A stretch is at least 6 seconds, and starts and ends on words `choose.py` allows.

| Hours, as published → after cutting | Level 2 | Level 3 | Level 4 | Level 5 |
|---|---|---|---|---|
| Two people (620 recordings) | 0 | 0 | 0 | 10.8 → 10.8 |
| One person, over 90 seconds (263) | 0 → 1.0 | 0 → 2.1 | 0 → 3.8 | 11.2 → 4.4 |
| One person, level 5 for its words (571) | 0 → 0.3 | 0 → 0.4 | 0 → 0.7 | 7.0 → 5.6 |
| Already level 2 to 4 | 1.8 | 1.6 | 7.0 | 0 |
| **All 39.5 hours** | **1.8 → 3.1** | **1.6 → 4.2** | **7.0 → 11.5** | **29.1 → 20.8** |

- **The starting figures match** the 39.5 hours, about 29 at level 5, 1.8 at level 2 and 1.6 at level 3 found before.
- **A longer pause gives less:** after cutting, level 5 holds 21.7 hours with `--pause 0.3` and 24.7 with `0.8`.
- **A longer shortest stretch** (`--shortest 12`) gives 2.5 hours at level 2, 4.2 at level 3 and 21.4 at level 5.
- **Calls don't move:** two speakers mean level 5 at any length.

**Recommendation: cut the one-person recordings**, starting with those over 90 seconds: they give most of the gain. Cutting all the one-person ones would take levels 2 and 3 together from 3.4 to about 7 hours. Listen to a sample before publishing. These figures are an upper limit: nobody has heard whether a stretch makes sense on its own, or whether its pauses and line times are right, and each keeps the speed and clearness of its whole recording. Published packs never change, so the stretches would go in new packs, and a phone with both would hold the same sound twice unless the app or the long pack is dealt with.

**The stretches can now be built as local packs**, for checking; nothing is published. This needs ffmpeg and a round name no pack has yet:

`python3 tools/library/cuts.py <folder of packs> --out <new folder> --round <name>`

It cuts only one-person level 5 recordings, leaving out any that is held for a person's check (a `!` tag in `library/titles.txt`) or listed in `doubts.txt` (may have been read aloud), as a stretch's new id would lose that mark. It keeps the stretches at level 2 to 4 that also pass `choose.fit`. Beside the packs it writes `cuts.tsv` (each stretch, its source, times, level and words) and `sample/`, about 30 stretches to listen to. Run on 30 December 2026 on the same 49 packs, it wrote 1,323 stretches, 7.0 hours. These, and the figures below, were counted before held and doubted recordings were left out:

| Hours | Level 2 | Level 3 | Level 4 |
|---|---|---|---|
| Written | 1.30 | 2.25 | 3.47 |
| Upper limit, from the table above | 1.26 | 2.57 | 4.48 |

A stretch is levelled as the app would see a new recording: with no `pace.txt` entry, so speed and clearness don't count. The source's pace is not copied, as it is an average over the whole recording. With it, 140 stretches would be a level higher and 142 a level lower, which is also why level 2 can pass the limit.

**Still to do, in order:**

1. Listen to the sample.
2. Publish. The new packs have no pace or word times yet, so measure them with `wordtimes.py` and `pace.py`, which may move levels. Build them with the current `cuts.py`, which makes no stretches from held or doubted recordings.
3. **Handled:** the same sound held in both a long pack and a cut pack. Each stretch names its source in `clips.txt` (`< <source id>`). Once a long recording has been finished or played through, its stretches aren't offered as new; once any stretch has, the long recording isn't, while its other stretches still are. In Keep listening, new stretches of a new recording wait at the end. The Library lists and search show everything. Older app versions ignore the line, so they can still offer both.
4. Add stretches from the unused IndicVoices recordings. Vaani stays under #172 and #196.

## Places and their Urdu

Every pack is titled with the place its speakers are from, and **Library → Real voices → Get more recordings** has a switch for each place. A place that's off leaves Today, the course and the list, but stays on the phone. A new place needs only a pack with a new title, a line in `urdu.txt` and its name in `language.txt`.

| Place | Where it stands |
|---|---|
| Lucknow | 437 recordings, 8.1 hours |
| Delhi | 471 recordings, 5.4 hours |
| Hyderabad | 174 recordings, 2.1 hours. Some clearly Hyderabadi ("wait kar ra hun", "mere ko") |
| Mumbai | **No source yet.** Nobody from Mumbai turned up in any archive read so far; four older Urdu ones weren't all read to the end. The only Maharashtra speakers are from Nashik, which isn't Mumbai's speech, so their packs say Maharashtra |
| Uttar Pradesh, Bihar | 1,114 recordings, 15.8 hours, and 248, 5.2 hours |
| Madhya Pradesh, Rajasthan, Maharashtra | 216, 160 and 27 recordings. The first two are filed as Hindi |

**Hindi or Urdu:** the app knows a Hindi pack by `-hindi` in its id. The new `-hindi-formal` packs hold speech with plenty of Hindi words (samay, vyavsaay, parivaar), for people who hear that around them. `-easy` packs hold only short stretches in very common words.

A place says where someone lives, not how they speak. IndicVoices speakers often answer formally, so a pack may hold little of what makes Hyderabadi or Bambaiya Hindi distinct. To teach a dialect properly each one also needs:

1. A native speaker to listen and pick the recordings that really show it.
2. Its own short list of words and forms beside their Lucknow equivalents.
3. Checked recordings and one conversation in it.

Lucknow stays the course's own voice. Other places are for listening, so nobody picks up a mixture by accident.

## Shows outside the app

[`shows.txt`](../app/src/main/assets/languages/ur/shows.txt) lists podcasts and dramas for advanced learners, and units point to them. The app links to them, or plays them in YouTube's own player, so nothing is copied. The learner picks an episode, listens for ten minutes, then answers four questions aloud and retells it. The questions suit any episode, because we can't know which one was chosen. Interviews (`life`) are single videos with questions about the person. The app doesn't judge the answers.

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

## Picture books and videos for beginners

What is there for people who know little or nothing yet, where it comes from and what to add next: [comprehensible-input.md](comprehensible-input.md).

## More sources, and more languages

**IndicVoices has given most of what it can** for these places. The next source is Vaani. UrduSpeech is no use to us even where it claims an open licence, because its sound was taken from YouTube and television. The commercial Hindi sets sold for speech recognition aren't open.

**NCERT: nothing is copied until it confirms that we may.** Two of its statements don't fit together:

- **The printed textbooks** carry a notice that forbids reuse without written permission.
- **Recordings of the same lessons** are on [DIKSHA](https://diksha.gov.in/about-us/), the government's site for school material. A search found 574 from the Urdu and Hindi textbooks: 428 marked CC BY-SA 4.0, one CC BY 4.0, 129 CC BY-NC-SA and 16 CC BY-NC-ND. They include Premchand's Gilli Danda and Manto's Naya Qanoon, about half an hour each. They start with an introduction to the book and end with its exercises.

The maker plans to ask NCERT whether the licence on the recordings holds.

**We don't link to DIKSHA either.** Eleven page addresses, six of them such lessons, were tried in December 2026 in a browser without an account. Each asked to sign in or went to the front page, and none played.

**Other videos on DIKSHA** carry their own licences too. A search found about 31,850 in Hindi and 2,990 in Urdu under CC BY or CC BY-SA, and about 12,500 and 600 more under non-commercial licences. Parts of twelve were played, about 70 seconds each: mostly teachers explaining a lesson.

[NROER](https://creativecommons.org/2013/08/14/india-launches-national-repository-of-open-educational-resources/), the older collection, was launched under CC BY-SA, but its site did not answer when tried.

**StoryWeaver gave the app 17 stories.** Pratham Books publishes [children's picture books under CC BY 4.0](https://storyweaver.org.in/open_content), about 5,200 in Hindi and 840 in Urdu. What we found:

- **Reading or saving the text there needs an account.** The search is open. We didn't go round the sign-in.
- **Some of it is open elsewhere.** [global-asp/pb-source](https://github.com/global-asp/pb-source) on GitHub has the text of 146 Hindi stories, 137 of them also in English, and none in Urdu. Ours come from there.
- **So the Urdu script is our own,** made from the Hindi and then read line by line. No native speaker has checked it, nor the changes to the Hindi. Ask one.
- **The Hindi was changed a little:** slips corrected, some formal words made everyday ones, long passages split into lines, quizzes and fact pages left out. Remarks on people's looks are gone from two stories. One boy's name was changed because it reads badly in Urdu script. The English is the published version, fitted to the Hindi.
- They are in `tales.txt`. A line that starts with `@` holds the writer, who put it into Hindi, who put it into English, the address and any special change. The app shows all of that with the story.
- **The Panchatantra:** we found no openly licensed set in everyday language to take. StoryWeaver has none in Urdu, and LibriVox's Hindi reading is of a very Sanskritised text from 1910. So eight tales are told in our own words, with [drawings from 1908](story-credits.md). That book has four more drawings.
- **Next:** the Urdu books on the site itself, if someone signs in with their own account and checks each licence line.

**Other public videos:** link to them, as we do with shows. Those on YouTube can also be watched in the app. Being free to watch doesn't make a video free to copy.

**Other Indian languages are realistic,** because IndicVoices covers 22 of them in the same format under the same licence. What each part would take:

| Part | Work |
|---|---|
| Recordings, downloads, reviews, difficulty | Little. They hardly depend on the language |
| Scripts | More. Every line has fixed places for Urdu, Devanagari and roman. That becomes a list of scripts for each language |
| Course, phrases, conversations, stories, instructions | Most of it. About 1,900 lines, written afresh by someone who speaks the language, not translated |
| Phone voices, men's and women's | Check for each language |

**Suggested way:** first keep each language's files in a folder of its own with a short settings file (name, scripts, voices, places), with Urdu as the only one, so nothing changes for learners. Then try one more language with recordings, word help and levels only, and no course. Punjabi or Bengali would show whether the split holds. Do this after the word help and levels in [the learning review](learning-review.md), so they are built once, for any language.

The code now opens a recordings-only language: its `language.txt` has a `parts` line without `course`, and then the shared content opens with only `voices.txt`, `times.txt`, `pace.txt`, `common.txt` and `doubts.txt` beside it, and its word help reads `dictionary/words.tsv`. The screens the phones share now open such a language too. They show its recordings, word help, kept words, Recall and progress, and leave out what needs a course, including reading lessons, the questions at the start, the teacher and reminders. Only made-up test data does so far. The web version's shared loader (`Web.kt`) now tolerates such a folder too, on invented data only: a missing course file or screen-word file doesn't throw, and `Web.opened()` reads the folder's screen words and `dictionary/words.tsv` as the phones do. Before a real Bengali or Punjabi one ships, it needs:

- IndicVoices recordings, harvested and checked. [The harvest tool](../LIBRARY.md#bengali-recordings) can now make Bengali packs, and a language folder from them, but it has only been run on invented test data: no real Bengali recording has been harvested, downloaded or checked. A Bengali speaker needs to review the word lists its filters go by.
- Word help. It is still to be written, and needs a Bengali speaker's review: `harvest.py language` writes a `dictionary/words.tsv` with only a heading.
- Levels.
- Its own script on screen. In the shared code, Bengali script now works: it goes in the first place of each line, where Urdu script is, and the Devanagari place may be blank. Its words are split and counted for levels, a tapped word finds its meaning, and the dictionary and search through recordings find it as typed. A dictionary for it has a blank Devanagari column, `harvest.py common` can write its `common.txt` from harvested packs, while `dictionary/words.tsv` is written by hand so far, since the tools that make Urdu's don't read Bengali. The screens draw it left to right in the phone's own Bengali typeface, at an ordinary line height, also where the app itself runs right to left. Where a line's Devanagari is blank, and there's no roman to show either, the screens that need no course show the Bengali in its place. Words don't light up one by one, because their times go by the Devanagari. Punjabi's Gurmukhi isn't read yet.
- Phone voices. A language whose `voices` in `language.txt` are Bengali is now read by the phone's Bengali voice, from the Bengali script, and never by a Hindi or Urdu one. The iPhone uses a man's or woman's voice where there is one. Android can only tell from a voice's name, and no Bengali names are known to the app: unless the name gives the gender, the usual voice is taken for a woman's, so it is only made deeper for a man's lines and reads women's lines unchanged. Settings says which voice is in use, or how to get one, also when a voice didn't play. No real phone's Bengali voice has been listened to, speech check doesn't listen in Bengali, and a Punjabi voice isn't chosen yet.
- A way for a learner to choose the language.
- Its own words on the screens. The questions at the start are still asked only with a course, but Today and Progress now take a learner's level, and a place where downloads offer towns. `language.txt` may give credits for the recordings and the word help (`recordings credit` and `words credit`, each with its text, source address and licence address), which Progress shows. A real language still needs its own credit lines written and checked. These screens' words are in English, or in Urdu and Hindi's with No English: none are in the language itself.
- The web loader, and choosing a language. The Android and iPhone apps now open a language's folder through one shared loader, which does without `urdu.txt` and `hindi.txt` when the language has no course. A language with a course still needs `urdu.txt`, and every language needs `dictionary/words.tsv`. Only tests have opened a recordings-only folder this way: both apps still open Urdu and Hindi's, carry no other, and have no way to choose one. The web version's loader has the same tolerance, proven on invented Bengali-style rows in `WebFolderTest`, but `web/build.mjs` still reads every Urdu course file and builds no other site. Serving a real Bengali site, harvesting real recordings, word help, the language chooser and listening to phone voices are still not done.

## Marking each word

The archives time whole lines, not words, so a speech model worked out when each word is said, once, on a computer. **Nobody has checked the result by ear.** Everything below was measured by machine. [LIBRARY.md](../LIBRARY.md#how-word-times-are-made-and-when-theyre-not-trusted) says how it's done.

On 24 December 2026 it was run over all 1,253 published recordings and the 14 built-in ones, 215,662 words:

| | Words that are marked | The rest light up as whole lines |
|---|---|---|
| All | 87% | 13% |
| One person talking | 95% | 5% |
| Phone calls | 62% | 38% |

By pack it runs from 72% (Lucknow's calls) to 97%.

The 152 calls added in 1.21 came out alike: 64% of their 37,885 words are marked.

How far to trust it:

- **Speech made by computer, where the true times are known:** 99% of 1,101 words were within a tenth of a second, and all within two tenths. It is much cleaner than real speech, so this is the best case.
- **The wrong text on purpose:** all 123 lines were refused. With five wrong words put into a good line, 28% of lines still got through, but the right words stayed in place.
- **A second, smaller model** on 45 recordings: 94% of trusted words within 0.3 seconds with one speaker, 84% on calls. Where they disagree, ours almost always starts on sound and the smaller one in silence.
- **Where it's weakest:** calls, English words and numbers, people talking over each other, and unclear endings. Within trusted lines about one word in nine wasn't recognised by itself and is only held in place by its neighbours, so its mark can be early or late.

**Then measure how it is spoken:** `python3 tools/library/pace.py app/src/main/assets/languages/ur/pace.txt found.jsonl` adds the speed and clearness of the new recordings, which the app counts into their difficulty.

**Check it by ear next:** listen to ten recordings, three of them calls, and watch the mark. If it's often wrong, raise the limits in `doubt()` in `wordtimes.py` and run `pack` again, which takes seconds. The slow part, about four hours, needn't be repeated if `found.jsonl` is kept.

All 49 packs now have word times, in `times/`. The figures above are from before the 432 recordings of 1.23. New packs need their word times made too. Until then their lines light up whole.

## The routine for each round

1. **Look for gaps.** Run `coverage.py` and pick the thinnest units.
2. **Collect from an archive** in one pass: `python3 tools/library/harvest.py fetch <archive> | python3 tools/library/harvest.py collect <folder> [<nastaliq model> <most of one kind>]`. It keeps the sound of whatever passes, a few gigabytes at most, and lists the rest.
3. **Choose:** `python3 tools/library/choose.py <published packs> <folder>... --model … --round 7 --list picks.tsv`, read the list, then run it again with `--out dist`. `coverage.py` on the result shows what each unit gained.
4. **Listen to a sample.** Play ten from each new pack. Put the ids of bad ones in a `--skip` file and choose again.
5. **Publish** as in [LIBRARY.md](../LIBRARY.md#making-packs). Phones see the new packs without an app update.
6. **Promote a few.** Take the best two or three into `voices.src.txt` with questions, vocabulary and English.

## Order of work

1. **Listen to the packs,** the `-easy` ones first, since beginners will meet them on their first day. A speech model heard a median of 92% of the words in 30 of the Urdu recordings built in the second round, and 61% at worst, so text and sound belong together there. That says nothing about whether they are pleasant or useful to hear.
2. **Give every unit checked recordings.** Four have none: House and home, Hearts and quarrels, A more beautiful Urdu, and Leaving, slowly.
3. **Let listeners report a bad recording** and rate how hard it was. *Built,* with optional votes. [The feedback plan](feedback-plan.md) says how that reorders the library. Nobody can listen to everything in advance, so this is how quality holds as the library grows.
4. **Add Vaani,** the biggest open source. `harvest.py vaani` can read its Hindi set, and puts the recordings under "Describing pictures" in Out in the city, but it hasn't been run on real data. [LIBRARY.md](../LIBRARY.md#making-packs) has the steps. Still to do:
   - Someone accepts its terms on Hugging Face with their own account.
   - Run it, check the district names, grouping and transcripts, and listen to some recordings.
   - Add Vaani's credit to the app's About text, the store listing and `agent/`.
   - Publish a pack.
5. **Record our own.** Open datasets have almost no arguments, apologies, gossip or poetry, and little from Lucknow. Friends there can fill exactly those gaps: two people, one situation from the unit, two or three minutes. This is the only source for Hearts and quarrels.

## Rules for anything new

- **Licence:** CC BY, CC0 or public domain, stated by the source itself, and not "found on YouTube". CC BY-SA too, if what we make from it stays under that licence.
- **Non-commercial material** (CC BY-NC, CC BY-NC-SA) may be used from December 2026, because the maker says the app is non-commercial. None is in it yet. The conditions:
  - It is marked with its licence and kept in packs of its own, never mixed into the app or other packs.
  - Nothing marked ND (no derivatives) is used if we would change it, and cutting or adding a script is a change.
  - It must come out if the app ever charges, carries ads or is otherwise used to earn money.
- **Consent for our own recordings:** keep each speaker's written consent, the licence they agreed to, their city and dialect. Store consent forms outside this repository, and no names in packs.
- **Synthetic voices** never go in unless marked `source: "tts_draft"`, and never count as real voices.
- **No sensitive topics by machine.** Religion, politics, law and news need a person's judgement.
- **Say where people are from.** Hyderabad and Bihar sound different from Lucknow. That's worth hearing, and worth labelling.
