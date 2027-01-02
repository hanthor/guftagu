# Phase 2: building stories together

**Where the learner starts:** talks in short, broken pieces about what is in front of them. **Where they end:** follows a simple story told in the past tense, and can tell one back.

The phase guide gives it about 150 hours: 50 with the learner leading, 75 with the guide leading, 25 on the learner's own life. Every activity leaves a recording to hear again.

## 2A: the learner tells, the guide helps

### P2-01 · A story made from wordless pictures
Page by page, the learner says what is happening now, however roughly, and the two of them work out how to say it.
- Must: at least 20 wordless stories of six pictures or more, with settings a South Asian speaker knows.
- Must: the guide gets questions to ask on each page, not a script to read.
- Must: new words are kept as the pair goes, with the page they came from.
- Status: built
- Owner: content
- Have: core/src/commonMain/kotlin/app/guftagu/Wordless.kt#val STORIES, core/src/texts/sittings.txt, tools/art/wordless/stories.py, core/src/commonTest/kotlin/app/guftagu/TogetherTest.kt#ourOwnStoriesHaveAQuestionForEachPicture, ui/src/commonMain/kotlin/app/guftagu/TogetherScreen.kt, core/src/commonMain/kotlin/app/guftagu/NewWords.kt#data class WordMark
- Check: wordless_stories >= 20
- Audit: wordless_story_2a
- Source: Phase 2 guide, 2A

### P2-02 · The same story in the past, three times
When the book is finished the guide records it: in detail page by page, then flowing with the pictures, then from memory.
- Must: a guide records all three on one phone or two: the first two with the pictures in front of them, the third with the pictures put away.
- Must: the recordings join the learner's shelf, tied to the story's pictures.
- Must: the learner then tells it back.
- Status: built
- Owner: code
- Needs: P2-01
- Have: core/src/commonMain/kotlin/app/guftagu/Retellings.kt#object Retellings, ui/src/commonMain/kotlin/app/guftagu/RetoldScreen.kt#fun RecordRetelling, ui/src/commonMain/kotlin/app/guftagu/TellScreen.kt#Retellings.pages, core/src/commonTest/kotlin/app/guftagu/RetellingsTest.kt, ui/src/jvmTest/kotlin/app/guftagu/StripAndRecapScreensTest.kt#aFinishedStoryIsToldThreeTimesHeardAndToldBack
- Audit: wordless_story_2a
- Source: Phase 2 guide, 2A, end of the book

### P2-03 · New words, numbered, to hear again
- Must: at the end of a session the guide records each new word in a sentence that shows its meaning.
- Must: the learner listens and points at the page each belongs to.
- Must: these recordings join the shelf.
- Status: built
- Owner: code
- Needs: P2-01, X-05
- Have: core/src/commonMain/kotlin/app/guftagu/NewWords.kt#object NewWords, core/src/commonMain/kotlin/app/guftagu/Shelf.kt#NewWords.mine, ui/src/commonMain/kotlin/app/guftagu/NewWordsScreen.kt#fun RecordNewWords, core/src/commonTest/kotlin/app/guftagu/NewWordsTest.kt, ui/src/jvmTest/kotlin/app/guftagu/StripAndRecapScreensTest.kt#newWordsAreNumberedRecordedAndFoundAgain
- Source: Phase 2 guide, 2A, after each part

### P2-04 · Small talk to begin
Each meeting opens with a few minutes in which each learns one new thing about the other.
- Must: a guide session opens with a question that hasn't been used before.
- Must: the learner can note the answer in a few words or a drawing, and is asked about it later.
- Status: built
- Owner: code
- Needs: X-14
- Have: core/src/commonMain/kotlin/app/guftagu/SmallTalk.kt#val QUESTIONS, ui/src/commonMain/kotlin/app/guftagu/SmallTalkScreen.kt, core/src/commonTest/kotlin/app/guftagu/SmallTalkTest.kt#noQuestionComesTwice, ui/src/jvmTest/kotlin/app/guftagu/SmallTalkScreensTest.kt#aNoteIsMadeAndAskedAboutAnotherDay, web/test/smalltalk.test.mjs
- Source: Phase 2 guide, start of each meeting

### P2-05 · A short look back
- Must: a session ends with up to five minutes in which either language may be used, about what went well and what to do next.
- Must: a one-minute recording of the learner is kept every few sessions, to compare months later.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/LookBack.kt#object LookBack, core/src/texts/sittings.txt, core/src/commonTest/kotlin/app/guftagu/LookBackTest.kt#aMinuteIsDueAtOnceAndThenEveryFewSessions, ui/src/commonMain/kotlin/app/guftagu/LookBackScreen.kt, ui/src/jvmTest/kotlin/app/guftagu/LookBackScreensTest.kt, web/src/lookback.js, web/test/lookback.test.mjs, docs/practise-with-someone.md
- Source: Phase 2 guide, 2A, debrief

## 2B: the guide tells, the learner clears it up

### P2-06 · Clearing up a recording together
The most used activity from here to the end. Play a little, stop where it isn't clear, talk until it is, go on.
- Must: stop, go back a phrase, and mark what isn't clear, with one tap each.
- Must: the learner keeps the talk about each word: the word, the sentence, the word again.
- Must: works with a guide beside the learner, on another phone, or alone with the text as a last resort.
- Status: built
- Owner: code
- Have: ui/src/commonMain/kotlin/app/guftagu/StoryStudioScreen.kt, ui/src/commonMain/kotlin/app/guftagu/ClipScreen.kt
- Audit: clarifying_recording_2b
- Source: Phase 2 guide, 2B

### P2-07 · Hear the story first, then see it
- Must: the guide tells a picture story the learner hasn't seen, first page by page in the present, later whole and in the past.
- Must: the learner points at the picture each part belongs to, then tells it.
- Status: built
- Owner: code
- Needs: P2-02
- Have: core/src/commonMain/kotlin/app/guftagu/Unseen.kt#class UnseenRun, core/src/texts/unseen.txt#then mangoes, ui/src/commonMain/kotlin/app/guftagu/UnseenScreen.kt, web/src/unseen.js, core/src/commonTest/kotlin/app/guftagu/UnseenTest.kt, ui/src/jvmTest/kotlin/app/guftagu/UnseenScreensTest.kt, web/test/unseen.test.mjs
- Source: Phase 2 guide, 2B

### P2-08 · Easy stories with a voice
For learners alone: short stories pitched at this phase.
- Must: at least 16 stories of 150 to 300 words, in a Hindi and an Urdu telling.
- Must: a person's voice on each.
- Status: partial
- Owner: people
- Have: app/src/main/assets/languages/ur/stories.txt, app/src/main/assets/languages/ur/tales.txt
- Gap: Eight fables at this level; few recordings by people.
- Audit: graded_bridge_stories
- Source: Phase 2 guide, listening library

### P2-09 · How things are done
Making tea, packing a bag, a morning: a chain of steps to do, then to say, then to teach.
- Must: at least eight routines in three rounds: do it as told, say what you're doing, teach it.
- Status: built
- Owner: code
- Have: app/src/main/assets/languages/ur/make.txt, ui/src/commonMain/kotlin/app/guftagu/MakeScreen.kt
- Check: make_routines >= 8
- Audit: procedural_routines
- Source: Phase 2 guide, picture sequences and acting out

### P2-10 · Role-plays with a guide
- Must: at least ten situations from daily life, each in two parts that can be swapped.
- Must: prompts say what each person wants, never the words to say.
- Status: built
- Owner: content
- Have: app/src/main/assets/languages/ur/role_plays.txt, core/src/commonMain/kotlin/app/guftagu/RolePlays.kt, core/src/commonTest/kotlin/app/guftagu/RolePlaysTest.kt#cardsNeverGiveTheWordsToSay, ui/src/commonMain/kotlin/app/guftagu/RolePlayScreen.kt, web/test/roles.test.mjs
- Check: role_plays >= 10
- Source: Phase 2 guide, extra activities

### P2-11 · Sounds and grammar that give trouble
- Must: the sounds and forms a learner misses most come back by themselves in games.
- Status: built
- Owner: code
- Needs: P1-15, P1-25
- Have: core/src/commonMain/kotlin/app/guftagu/Snags.kt, core/src/commonTest/kotlin/app/guftagu/SnagsTest.kt, core/src/commonMain/kotlin/app/guftagu/Frames.kt, core/src/commonMain/kotlin/app/guftagu/Phonemes.kt, ui/src/commonMain/kotlin/app/guftagu/SnagsScreen.kt, web/src/snags.js, web/test/snags.test.mjs
- Source: Phase 2 guide, extra activities

## 2C: the learner's own life

### P2-12 · My story, in drawings
The learner tells something from their life with simple drawings. The guide tells it back in the past tense, and that recording is kept.
- Must: draw while telling, prepared frames, or one map of a place where it all happened.
- Must: the guide's retelling is kept with the drawings.
- Status: built
- Owner: code
- Have: app/src/main/assets/languages/ur/life_prompts.txt, core/src/commonMain/kotlin/app/guftagu/Sketches.kt, ui/src/commonMain/kotlin/app/guftagu/SketchScreen.kt
- Check: life_prompts >= 12
- Audit: personal_sketches_2c
- Source: Phase 2 guide, 2C

### P2-13 · The guide's story too
- Must: the guide can draw and tell in the same way, and the learner tells it back.
- Status: built
- Owner: code
- Needs: P2-12
- Have: core/src/commonMain/kotlin/app/guftagu/GuideStories.kt#object GuideStories, core/src/commonTest/kotlin/app/guftagu/GuideStoriesTest.kt#tellingItBackFinishesIt, ui/src/commonMain/kotlin/app/guftagu/GuideStoriesScreen.kt, ui/src/jvmTest/kotlin/app/guftagu/GuideStoriesScreensTest.kt#theGuideDrawsAndTellsAndTheLearnerTellsItBack, web/src/theirs.js, web/test/theirs.test.mjs, docs/practise-with-someone.md#in drawings
- Source: Phase 2 guide, 2C

### P2-14 · How listeners listen
Watch two people talk. What do they do and say while they listen?
- Must: short films or recordings of two people, with attention on nods and small words.
- Must: the learner practises giving them back.
- Status: partial
- Owner: people
- Have: app/src/main/assets/languages/ur/real.txt, core/src/commonMain/kotlin/app/guftagu/Videos.kt#object ListenerCues, ui/src/commonMain/kotlin/app/guftagu/RealScreen.kt#fun ListeningScreen, core/src/commonTest/kotlin/app/guftagu/VideosTest.kt#listenerCuesAreReadOnlyWhenSigned, docs/listener-cues-sheet.md
- Gap: Small words from phone calls are there, and the cue cards with a give-back are built; no reviewed two-person clip is in listener_cues.txt yet.
- Source: Phase 2 guide, 2C, watching conversations
