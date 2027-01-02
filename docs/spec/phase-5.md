# Phase 5: people talking to each other

**Where the learner starts:** understands people who make allowances for them. **Where they end:** understands most of what speakers say to one another, and can join in.

The phase guide gives it another 500 hours, two thirds of them clearing up 100 to 125 hours of recordings that weren't made for learners.

### P5-01 · Speech that wasn't meant for me
- Must: a wide range: calls, interviews, talks, comedy, drama, news, stories, at every stop from Hindi to Urdu.
- Must: at least 100 hours that a learner can clear up, inside the app or beside it.
- Must: marks whether the speakers know each other well, since friends leave more unsaid.
- Status: partial
- Owner: people
- Have: app/src/main/assets/languages/ur/shows.txt, app/src/main/assets/languages/ur/voices.txt
- Gap: About 29 hours, nearly all phone calls or outside programmes.
- Source: Phase 5 guide, ideas for recordings

### P5-02 · Ten steps through a recording
Listen through once; say what you think you understood; hear a speaker's response; go through it bit by bit; expand on what's new about life; tell it back.
- Must: a learner is led through the steps, over several days for a long recording.
- Must: a learner alone gets each step in a form that works without a mentor.
- Status: built
- Owner: code
- Needs: P2-06
- Have: core/src/commonMain/kotlin/app/guftagu/TenSteps.kt#object TenSteps, core/src/texts/steps.txt, ui/src/commonMain/kotlin/app/guftagu/TenStepsScreen.kt#fun TenStepScreen, core/src/commonTest/kotlin/app/guftagu/TenStepsTest.kt#aLongOneTakesSeveralDays, ui/src/jvmTest/kotlin/app/guftagu/TenStepsScreensTest.kt#aGuideLeadsThroughAllTen, ui/src/jvmTest/kotlin/app/guftagu/TenStepsScreensTest.kt#aloneEachStepWorksWithoutAnybody, web/src/steps.js, web/test/steps.test.mjs, docs/practise-with-someone.md#Ten steps through a recording
- Source: Phase 5 guide, conversation with a mentor

### P5-03 · Bring your own recording
- Must: any audio file can be brought in, given text on the phone, corrected, and cleared up like our own.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/NurturerStory.kt#enum class StorySource, ui/src/commonMain/kotlin/app/guftagu/StoryStudioScreen.kt
- Audit: native_massaging_and_words_5
- Source: Phase 5 guide, making a collection

### P5-04 · Films and drama, scene by scene
Half of a film is seen rather than said, so the learner has a lot to describe.
- Must: steps for working through a film or serial with someone: describe, listen, clear up, ask why.
- Must: at least ten films or serials with study questions.
- Check: film_guides >= 10
- Status: built
- Owner: content
- Have: core/src/texts/films.txt, core/src/commonMain/kotlin/app/guftagu/Films.kt#enum class FilmStep, core/src/commonTest/kotlin/app/guftagu/FilmsTest.kt, ui/src/commonMain/kotlin/app/guftagu/FilmScreen.kt, web/src/more.js#async function cinema, docs/film-guides.md
- Source: Phase 5 guide, using ready-made material

### P5-05 · A word recording that shrinks
New words are kept as short conversations about them. As each gets easy it is dropped, until nothing is left.
- Must: words play in real lines, and the learner takes out the ones that are easy.
- Must: a guide's talk about a word can be one of the recordings.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Track.kt, ui/src/commonMain/kotlin/app/guftagu/TrackScreen.kt
- Audit: native_massaging_and_words_5
- Source: Phase 5 guide, the word recording

### P5-06 · What was really going on?
After a recording, questions to talk over: who are they to each other, why say it like that, was it right, what would you have done?
- Must: a set of questions for stories, for conversations and for speeches.
- Must: "ask a friend" keeps whatever only a person can explain, and brings it up later.
- Status: built
- Owner: code
- Have: core/src/texts/behind.txt, core/src/commonMain/kotlin/app/guftagu/Behind.kt#object Behind, core/src/commonTest/kotlin/app/guftagu/BehindTest.kt#aGuideIsAskedWhatWasKept, ui/src/commonMain/kotlin/app/guftagu/BehindScreen.kt#fun BehindTalkScreen, ui/src/jvmTest/kotlin/app/guftagu/BehindScreensTest.kt#aConversationIsTalkedOverAndAFriendExplainsTheRest, web/src/behind.js#async function talk
- Audit: cultural_talk_and_reading_5
- Source: Phase 5 guide, keeping it interesting

### P5-07 · Things everyone here knows
Jokes, sayings, songs, heroes, scandals and old quarrels that people mention without explaining.
- Must: at least 100 such references, each with a real use and a short account.
- Must: written and checked by people who grew up with them, on both sides of the border.
- Status: partial
- Owner: people
- Have: app/src/main/assets/languages/ur/real.txt#say, app/src/main/assets/languages/ur/phrases.txt
- Gap: 100 sayings and couplets are in; native speakers from India and Pakistan still have to review them (status: draft in metadata.txt).
- Audit: cultural_talk_and_reading_5
- Source: Phase 4 and 5 guides, big conversations and small ones

### P5-08 · Talking that stretches
Twenty to thirty minutes in every session: argue for a view, explain one's work, give a short talk, go on with a long story.
- Must: at least 24 prompts across these kinds, with a choice of subjects to return to for days.
- Must: a talk can be recorded, marked, and given again.
- Check: stretch_subjects >= 24
- Status: built
- Owner: content
- Needs: P3-16, P4-08
- Have: core/src/texts/stretch.txt, core/src/commonMain/kotlin/app/guftagu/Tales.kt#val stretch, core/src/commonTest/kotlin/app/guftagu/StretchTest.kt#eachSubjectHasSomethingNewToSayForDays, ui/src/commonMain/kotlin/app/guftagu/TalesScreen.kt#fun StretchScreen, ui/src/jvmTest/kotlin/app/guftagu/TalesScreensTest.kt#aTalkIsRecordedMarkedAndGivenAgain, web/src/helper.js#async function stretch
- Source: Phase 5 guide, talking activities

### P5-09 · The right way of speaking for the moment
- Must: the same thing said to a child, a friend, an elder and an official.
- Must: recordings are marked by setting, so a learner can compare them.
- Check: ways_of_speaking >= 12
- Check: recordings_by_setting >= 400
- Status: built
- Owner: content
- Needs: P4-11
- Have: core/src/texts/ways.txt, core/src/commonMain/kotlin/app/guftagu/Ways.kt#enum class TalkSetting, core/src/commonTest/kotlin/app/guftagu/WaysTest.kt#whatDoesNotShowItsSettingStaysUnmarked, ui/src/commonMain/kotlin/app/guftagu/WaysScreen.kt#fun WayScreen, ui/src/jvmTest/kotlin/app/guftagu/WaysScreensTest.kt#recordingsAreMarkedAndComparedBySetting, web/src/more.js#async function ways
- Source: Phase 5 guide, other issues in talking

### P5-10 · Reading a lot, alone
- Must: things worth reading for adults in both scripts, graded, at least 50 of them.
- Must: any word can be looked up with a tap and kept.
- Check: things_to_read >= 50
- Status: built
- Owner: content
- Needs: P3-17
- Have: core/src/texts/reads.txt, core/src/commonMain/kotlin/app/guftagu/Reads.kt#enum class ReadStep, core/src/commonTest/kotlin/app/guftagu/ReadsTest.kt#eachStepAsksMore, core/src/jvmTest/kotlin/app/guftagu/DictionaryTest.kt#everyWordToReadIsInIt, ui/src/commonMain/kotlin/app/guftagu/ReadsScreen.kt#fun ReadScreen, ui/src/jvmTest/kotlin/app/guftagu/ReadsScreensTest.kt#aWordIsLookedUpWithATapAndKeptInEitherScript, web/src/more.js#async function reads, docs/graded-reading.md
- Audit: cultural_talk_and_reading_5
- Source: Phase 5 guide, reading

### P5-11 · Joining a group
- Must: help in finding a group that does something the learner likes, and in taking part: first listening, then small jobs, then talking.
- Must: what they note about their groups stays on the device, out of every backup.
- Status: built
- Owner: code
- Needs: P3-12
- Have: core/src/commonMain/kotlin/app/guftagu/Groups.kt#enum class Joining, core/src/texts/groups.txt#find sport, core/src/commonTest/kotlin/app/guftagu/GroupsTest.kt#listeningComesFirstThenSmallJobsThenTalking, ui/src/commonMain/kotlin/app/guftagu/GroupsScreen.kt, ui/src/jvmTest/kotlin/app/guftagu/GroupsScreensTest.kt#theyFindAGroupAndBecomePartOfIt, web/src/groups.js, web/test/groups.test.mjs
- Source: Phase 4 and 5 guides, groups that do things together
