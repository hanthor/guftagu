# Phase 4: deep into people's lives

**Where the learner starts:** follows a story after some clearing up. **Where they end:** knows a few people well, understands how their lives work from the inside, and can explain and discuss in turn.

The phase guide gives it 500 hours, a third of the whole. Three activities fill most of it: life stories, everyday work, and things seen. All three make people the source, so the app's part is to prepare, record, organise and bring things back.

### P4-01 · The story of a life
Ask one open question and listen. Whatever they choose to tell is right.
- Must: leads the learner through all the steps: record, listen alone, clear up, find what to ask more about, record that, listen again, sum up.
- Must: reminds them to listen, and gives ways to show it in Hindi and Urdu.
- Must: works with a guide beside them, or with recordings sent from another phone.
- Status: built
- Owner: code
- Needs: P2-06
- Have: core/src/commonMain/kotlin/app/guftagu/LifeTalk.kt#enum class LifeStep, core/src/commonMain/kotlin/app/guftagu/Life.kt#val HEARING, ui/src/commonMain/kotlin/app/guftagu/LifeTalkScreen.kt, core/src/commonTest/kotlin/app/guftagu/LifeTalkTest.kt#everyStepInOrder, ui/src/jvmTest/kotlin/app/guftagu/LifeTalkScreensTest.kt#fromAnotherPhone
- Audit: life_story_conversations_4
- Source: Phase 4 guide, activity 1

### P4-02 · One story opens ten more
Each recording mentions things worth asking about. They go on a list that grows, and it's the plan for the weeks ahead.
- Must: while listening, one tap adds a moment to the list "ask more about this".
- Must: each line shows its state: recorded, cleared up, new words, looked over for more, heard again.
- Must: a recording made from a line is tied to the one it came from.
- Must: the learner is reminded to ask only about what the person brought up.
- Status: built
- Owner: code
- Needs: P4-01
- Have: core/src/commonMain/kotlin/app/guftagu/LifeTalk.kt#object AskMore, ui/src/commonMain/kotlin/app/guftagu/AskMoreScreen.kt, core/src/commonTest/kotlin/app/guftagu/LifeTalkTest.kt#aListThatGrows, ui/src/jvmTest/kotlin/app/guftagu/LifeTalkScreensTest.kt#oneStoryOpensMore
- Audit: life_story_conversations_4
- Source: Phase 4 guide, activity 1, steps 4 and 5

### P4-03 · Recording the talk about the recording
Clearing up a life story turns into a conversation that is worth keeping too.
- Must: a second recording runs while the first is played and discussed.
- Must: stories that come up inside it can be marked and heard by themselves.
- Must: whoever told it can have it erased, with every talk that has pieces of it.
- Status: built
- Owner: code
- Needs: P4-01
- Have: core/src/commonMain/kotlin/app/guftagu/Discussions.kt#object Discussions, ui/src/commonMain/kotlin/app/guftagu/DiscussScreen.kt, core/src/commonTest/kotlin/app/guftagu/DiscussionsTest.kt#noTwoOverlap, ui/src/jvmTest/kotlin/app/guftagu/DiscussScreensTest.kt#theTalkIsRecordedWhileTheStoryPlays, web/src/discuss.js, web/test/discuss.test.mjs
- Source: Phase 4 guide, two recorders

### P4-04 · A day in someone's work
A driver, a nurse, a shopkeeper: "tell me about a normal day". Then smaller and smaller parts of it.
- Must: sets of questions: the wide one, the small one, a particular day, being shown round, and memorable times.
- Must: at least twelve walks of life to begin from.
- Status: built
- Owner: content
- Have: app/src/main/assets/languages/ur/interviews.txt#work_rickshaw, core/src/commonMain/kotlin/app/guftagu/Interviews.kt#enum class WorkAsk, ui/src/commonMain/kotlin/app/guftagu/InterviewScreen.kt#byAsk, core/src/commonTest/kotlin/app/guftagu/Wave7BTest.kt#aDayInSomeonesWorkIsAskedAboutFromTheWholeToItsParts, web/test/wave7b.test.mjs#work_nurse
- Check: walks_of_life >= 12
- Audit: walk_of_life_tours_4
- Source: Phase 4 guide, activity 2

### P4-05 · Lists that show how life is divided up
"What else do people do after supper?" "What do you call all of these?"
- Must: a learner can start a list from something heard, add to it with several people, and ask for its name.
- Must: ways in which things belong together: kinds, parts, steps, reasons, uses, causes, places.
- Status: built
- Owner: code
- Needs: P4-02
- Have: core/src/commonMain/kotlin/app/guftagu/LifeLists.kt#class LifeList, core/src/texts/lifelists.txt#more place, core/src/commonTest/kotlin/app/guftagu/LifeListsTest.kt#severalPeopleAddToItAndThenNameIt, ui/src/commonMain/kotlin/app/guftagu/LifeListsScreen.kt, ui/src/jvmTest/kotlin/app/guftagu/LifeListsScreensTest.kt#fromSomethingHeardToItsName, web/src/lifelists.js, web/test/lifelists.test.mjs
- Source: Phase 4 guide, lists of life

### P4-06 · Look closely, then talk it over
Sit at a tea stall and note everything. Describe it to someone, and find out what it meant.
- Must: quick notes in the field, by voice, text, drawing or photo.
- Must: describe first and explain nothing; then the other person says what was going on, recorded.
- Must: a reminder to ask a second and third person.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Noticing.kt#object Noticing, core/src/texts/noticing.txt, app/src/main/assets/languages/ur/interviews.txt#triangulate_topic, ui/src/commonMain/kotlin/app/guftagu/NoticingScreen.kt#SightScreen, web/src/noticing.js, core/src/commonTest/kotlin/app/guftagu/NoticingTest.kt#aSecondAndAThirdPersonAreRemindedOf, ui/src/jvmTest/kotlin/app/guftagu/NoticingScreensTest.kt#fourWaysToNoteAndGuessesKeptApart, ui/src/jvmTest/kotlin/app/guftagu/NoticingScreensTest.kt#describedFirstAndThenExplainedByOneAfterAnother, web/test/noticing.test.mjs
- Audit: observation_and_holes_4
- Source: Phase 4 guide, activity 3

### P4-07 · Finding what I can't say
- Must: a wordless film or a full picture to describe in every detail, marking each gap.
- Must: gaps become things to ask a person about.
- Status: built
- Owner: code
- Have: ui/src/commonMain/kotlin/app/guftagu/SilentVideoScreen.kt, agent
- Audit: observation_and_holes_4
- Source: Phase 4 guide, when words come too slowly

### P4-08 · Hear myself, sentence by sentence
Record a story, then stop at each sentence. What did I say, how would a speaker say it, and what's the difference?
- Must: a learner marks moments in their own recording, and tells it again.
- Must: a guide can put their own version beside a sentence.
- Must: what comes up often leads to P3-07.
- Status: built
- Owner: code
- Needs: P3-07
- Have: core/src/commonMain/kotlin/app/guftagu/Sentences.kt#fun often, core/src/commonTest/kotlin/app/guftagu/SentencesTest.kt, ui/src/commonMain/kotlin/app/guftagu/SentencesScreen.kt, ui/src/jvmTest/kotlin/app/guftagu/SentencesScreensTest.kt, core/src/commonMain/kotlin/app/guftagu/Reach.kt
- Source: Phase 4 guide, recording yourself

### P4-09 · Telling it to many people
The same story told to a fifth person is much better than to the first.
- Must: a story can be marked as told, to whom and when, and is suggested again.
- Must: other people's stories are suggested only with their names left out, and never if they're private.
- Status: built
- Owner: code
- Needs: P3-16
- Have: core/src/commonMain/kotlin/app/guftagu/PassOn.kt#class PassedOn, ui/src/commonMain/kotlin/app/guftagu/PassOnScreen.kt, core/src/commonTest/kotlin/app/guftagu/PassOnTest.kt#neverWithoutLeave, ui/src/jvmTest/kotlin/app/guftagu/PassOnScreensTest.kt#toldAndSuggestedAgain, web/src/passon.js, web/test/passon.test.mjs
- Source: Phase 4 guide, ways to talk a lot

### P4-10 · Writing to someone
- Must: a journal in either script, written to a real person, with room for their answer.
- Must: it stays on the device, out of every backup, and the learner decides who sees a page and how.
- Status: built
- Owner: code
- Needs: P3-17
- Have: core/src/commonMain/kotlin/app/guftagu/Writing.kt#class MyJournal, core/src/texts/writing.txt#reader, core/src/commonTest/kotlin/app/guftagu/WritingTest.kt#aPageIsWrittenToSomebodyAndAnswered, ui/src/commonMain/kotlin/app/guftagu/WritingScreen.kt, ui/src/jvmTest/kotlin/app/guftagu/WritingScreensTest.kt#aPageIsWrittenShownAndAnswered, web/src/writing.js, web/test/writing.test.mjs
- Source: Phase 4 guide, writing

### P4-11 · Sorry, please, would you mind
Asking, accepting, turning down, apologising, promising: how people here do things with words.
- Must: sets of real lines for each, with who says it to whom.
- Status: built
- Owner: content
- Have: app/src/main/assets/languages/ur/real.txt#act, core/src/commonMain/kotlin/app/guftagu/Real.kt#val acts, ui/src/commonMain/kotlin/app/guftagu/RealScreen.kt#ActsScreen, core/src/commonTest/kotlin/app/guftagu/RealTest.kt#eachActIsSaidByDifferentPeopleToDifferentPeople, docs/lines-to-check.md
- Check: acts >= 5
- Source: Phase 4 guide, looking ahead to Phase 5

### P4-12 · Recordings of lives, for learners alone
- Must: at least 100 hours of people talking about their lives and work, with checked text, across all thirteen units.
- Status: partial
- Owner: people
- Have: app/src/main/assets/languages/ur/voices.txt, docs/recordings-to-check.md
- Gap: About seven hours; four units have no checked recording at all.
- Source: Phase 4 guide, applied to learners on their own

### P4-13 · Time with people, not only with the app
- Must: a learner sees which parts of their week could be lived in the language: home, work, free time, friends, faith, media.
- Must: small changes to try, chosen by them, with no score.
- Must: what they note about their week stays on the device, out of every backup.
- Status: built
- Owner: code
- Needs: X-14
- Have: core/src/commonMain/kotlin/app/guftagu/Week.kt#class MyWeek, app/src/main/assets/languages/ur/week.txt#home-meal, ui/src/commonMain/kotlin/app/guftagu/WeekScreen.kt, core/src/commonTest/kotlin/app/guftagu/WeekTest.kt#theWeekShowsWhatIsLivedAndWhatCouldBe, ui/src/jvmTest/kotlin/app/guftagu/WeekScreensTest.kt#theyLookAtTheirWeekAndChooseWhatToTry, web/test/week.test.mjs
- Source: Phase 4 guide, home world and host world
