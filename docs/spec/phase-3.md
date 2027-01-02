# Phase 3: stories we both know

**Where the learner starts:** follows simple stories with pictures. **Where they end:** follows a rich story after a little clearing up, follows explanations about familiar things, and can hold a slow conversation.

The phase guide gives it 250 hours: 100, 75 and 75. The idea is that a learner can follow much harder speech when they already know what it's about. It comes from a story they both know, a place they both know, or a day they spent together.

## 3A: familiar plots, familiar days

### P3-01 · Stories known the world over
The central activity. Pick a tale the learner knows from childhood, hear it told, clear it up, keep it.
- Must: at least 20 such stories, from the plainest to those as long as Cinderella.
- Must: a guide can tell and record any of them from a list of titles, in their own words.
- Must: a story is offered when it fits: under half an hour to clear up.
- Status: partial
- Owner: people
- Have: app/src/main/assets/languages/ur/bridge.txt, core/src/texts/known_plots.txt, core/src/commonMain/kotlin/app/guftagu/Lists.kt#object KnownPlots, core/src/commonTest/kotlin/app/guftagu/Wave6ATest.kt#twentyBridgeStoriesAreValidWithPreviewsAndZeroLatinErrors, core/src/commonTest/kotlin/app/guftagu/ListsTest.kt#aGuideCanPickAnyOfTheTwentyFamiliarStoriesToTell, ui/src/commonMain/kotlin/app/guftagu/Library.kt#Your guide tells one of the twenty familiar stories, web/src/app.js#Your guide tells one of the twenty familiar stories
- Gap: Twenty stories, written by us and read by the phone, and a guide can pick any of them from the Stories screen to tell and record; the pair isn't yet steered to one that fits in under half an hour.
- Check: bridge_stories >= 20
- Source: Phase 3 guide, bridge stories

### P3-02 · How a day goes
Buying bread, seeing a doctor, catching a train: told step by step by someone who does it, about something the learner has done too.
- Must: at least 40 everyday events to choose from, marked when the learner has lived through them.
- Must: six steps kept in order: list, expand, record, clear up, new words, tell it back.
- Status: built
- Owner: code
- Needs: P2-03
- Have: app/src/main/assets/languages/ur/interviews.txt, core/src/commonMain/kotlin/app/guftagu/Events.kt#enum class EventStep, ui/src/commonMain/kotlin/app/guftagu/EventScreen.kt, core/src/commonTest/kotlin/app/guftagu/EventsTest.kt#theSixStepsComeInOrder, ui/src/jvmTest/kotlin/app/guftagu/EventScreensTest.kt
- Check: routine_guides >= 40
- Audit: scripts_and_reminiscing_3a
- Source: Phase 3 guide, scripts of life

### P3-03 · Remember when we…
- Must: steps for doing something together, and talking it over next time: what happened, in order, and then recorded by the guide.
- Must: photos from the day can be used as pictures for the story.
- Status: built
- Owner: code
- Needs: P3-02, P3-09
- Have: core/src/commonMain/kotlin/app/guftagu/Shared.kt#object Shared, core/src/texts/shared.txt, app/src/main/assets/languages/ur/interviews.txt#reminisce, ui/src/commonMain/kotlin/app/guftagu/RememberScreen.kt#RememberScreen, app/src/main/java/app/guftagu/PhotoFiles.kt, web/src/remember.js, web/src/photos.js, core/src/commonTest/kotlin/app/guftagu/RememberTest.kt#photosFollowTheVoice, ui/src/jvmTest/kotlin/app/guftagu/RememberScreensTest.kt#fromTheDayItselfToTheLearnersOwnTelling, app/src/test/java/app/guftagu/PhotoFilesTest.kt, web/test/remember.test.mjs
- Audit: scripts_and_reminiscing_3a
- Source: Phase 3 guide, reminiscing

### P3-04 · Tell me what you're watching
The guide watches a wordless film and says what is happening. The learner can't see it. Then they swap.
- Must: at least seven short films without speech, with places to pause.
- Must: a way for one of the two to watch and the other only to hear.
- Status: built
- Owner: code
- Have: app/src/main/assets/languages/ur/silent_videos.txt, ui/src/commonMain/kotlin/app/guftagu/SilentVideoScreen.kt
- Check: silent_videos >= 7
- Audit: silent_cartoon_3a
- Source: Phase 3 guide, action cartoons

### P3-05 · Be me for a while
The guide plays the learner and the learner plays the shopkeeper. So the learner hears first what they could say. Then they swap.
- Must: at least twelve situations in two parts, guide first.
- Must: both rounds can be recorded and cleared up.
- Status: built
- Owner: code
- Needs: P2-10
- Have: core/src/commonMain/kotlin/app/guftagu/Swaps.kt, ui/src/commonMain/kotlin/app/guftagu/SwapScreen.kt, app/src/main/assets/languages/ur/role_plays.txt, core/src/commonTest/kotlin/app/guftagu/SwapsTest.kt#theHelperPlaysTheLearnerFirst, ui/src/jvmTest/kotlin/app/guftagu/SwapScreensTest.kt#bothRoundsAreRecordedAndClearedUp, web/src/swaps.js, web/test/swaps.test.mjs, app/src/main/assets/languages/ur/dialogues.txt, agent
- Check: role_plays >= 12
- Audit: role_plays_3a
- Source: Phase 3 guide, role-plays

### P3-06 · A place we both know
- Must: walk through a familiar place in words, or talk at length about one object, then record it.
- Must: at least twelve places and ten objects to begin from, and a way to add one's own.
- Status: built
- Owner: content
- Needs: P3-02
- Have: app/src/main/assets/languages/ur/interviews.txt#place_street, core/src/commonMain/kotlin/app/guftagu/Familiar.kt#object Familiar, core/src/commonMain/kotlin/app/guftagu/Sketches.kt#PLACE, ui/src/commonMain/kotlin/app/guftagu/EventScreen.kt#FamiliarScreen, web/src/helper.js#known, core/src/commonTest/kotlin/app/guftagu/FamiliarTest.kt, ui/src/jvmTest/kotlin/app/guftagu/EventScreensTest.kt#aThingInTheirHandsIsTalkedAboutAndRecorded, web/test/helper.test.mjs#thing_lock
- Check: known_places >= 12
- Source: Phase 3 guide, familiar places

### P3-07 · Hear one form a lot, then use it a lot
When a learner is reaching for a form, flood them with it.
- Must: at least 14 forms, each with many real lines and something to tell that needs it.
- Must: the forms offered are ones this learner tries and misses.
- Status: built
- Owner: content
- Have: app/src/main/assets/languages/ur/real.txt, core/src/commonMain/kotlin/app/guftagu/Real.kt, core/src/commonMain/kotlin/app/guftagu/Reach.kt, core/src/commonTest/kotlin/app/guftagu/ReachTest.kt#todayOffersOnlyThose
- Check: forms >= 14
- Source: Phase 3 guide, flooding

### P3-08 · Building a story by turns
- Must: two people make up a story, a sentence each, and the guide records the whole.
- Must: whoever is stuck gets a way to begin the next sentence and a question to think about, and these move with the story from its start to its end.
- Status: built
- Owner: code
- Needs: P3-16
- Have: core/src/commonMain/kotlin/app/guftagu/ByTurns.kt#object ByTurns, core/src/texts/turns.txt, ui/src/commonMain/kotlin/app/guftagu/TurnsScreen.kt#Your guide's turn, core/src/commonTest/kotlin/app/guftagu/ByTurnsTest.kt#theTwoOfThemTakeTurns, ui/src/jvmTest/kotlin/app/guftagu/TurnsScreensTest.kt#aStoryIsMadeUpByTurnsAndTheGuideTellsAllOfIt, web/test/turns.test.mjs
- Source: Phase 3 guide, stories made together

### P3-09 · Lists to draw on
- Must: the pair keeps lists of events, shared days, places and situations, and picks the next one from them.
- Must: each shows what has been recorded, cleared up, and told back.
- Status: built
- Owner: code
- Needs: P3-02
- Have: core/src/commonMain/kotlin/app/guftagu/Lists.kt#enum class ListKind, ui/src/commonMain/kotlin/app/guftagu/ListsScreen.kt#Do this next, core/src/commonTest/kotlin/app/guftagu/ListsTest.kt#eachShowsHowFarItHasGot, ui/src/jvmTest/kotlin/app/guftagu/ListsScreensTest.kt
- Source: Phase 3 guide, planning a week

## 3B: stories from here

### P3-10 · Know the plot before you hear it
Local stories become shared ones by learning what happens beforehand, in a language the learner knows.
- Must: every local story has a short account of its plot.
- Must: a learner can read it over several days, a part at a time, before hearing the story.
- Status: built
- Owner: code
- Have: core/src/texts/plots.txt, core/src/commonMain/kotlin/app/guftagu/Plots.kt#object Plots, ui/src/commonMain/kotlin/app/guftagu/PlotsScreen.kt, web/src/plots.js, core/src/commonTest/kotlin/app/guftagu/PlotsTest.kt, ui/src/jvmTest/kotlin/app/guftagu/PlotsScreensTest.kt, web/test/plots.test.mjs
- Audit: host_stories_3b
- Source: Phase 3 guide, 3B

### P3-11 · Harder a little at a time
Twelve steps of difficulty, from wordless books through tales, films and longer stories to school subjects and ideas.
- Must: every story, film and talk has a place on one scale.
- Must: what is offered next follows how the last few felt.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Ladder.kt#enum class Felt, app/src/main/assets/languages/ur/metadata.txt
- Source: Phase 3 guide, choosing resources

### P3-12 · Friends beyond the guide
- Must: ideas for meeting people, a few at a time, that suit where the learner lives.
- Must: a learner can note who they've met and what they'd like to ask next.
- Must: notes about people stay on the device, out of every backup.
- Status: built
- Owner: code
- Needs: X-14
- Have: core/src/commonMain/kotlin/app/guftagu/Meeting.kt#val IDEAS, ui/src/commonMain/kotlin/app/guftagu/MeetingScreen.kt, core/src/commonTest/kotlin/app/guftagu/MeetingTest.kt#aFewIdeasAtATimeForWhereTheyLive, ui/src/jvmTest/kotlin/app/guftagu/MeetingScreensTest.kt#someoneMetIsNotedWithWhatToAskNext, web/test/meeting.test.mjs
- Source: Phase 3 guide, relationships

## 3C: beyond simple stories

### P3-13 · Topics I already know well
Explanations are harder than stories, unless the subject is yours. Twelve subjects in topics_clips.txt each link to recordings of real people from voices.txt and to questions for a guide. No recording yet suits the prompts on someone who influenced you, a language mistake that made people laugh, social media, or technology and sport beyond climbing; record or harvest a short explanation of each.
- Must: a learner picks subjects they know, and is offered recordings about them, or questions for a guide to talk about them.
- Must: at least twelve subjects with recordings.
- Status: built
- Owner: people
- Have: app/src/main/assets/languages/ur/topics.txt, app/src/main/assets/languages/ur/voices.txt, app/src/main/assets/languages/ur/topics_clips.txt, core/src/commonMain/kotlin/app/guftagu/Subjects.kt, core/src/commonTest/kotlin/app/guftagu/SubjectsTest.kt#twelveFamiliarSubjectsHaveRecordingsAndGuideQuestions, ui/src/commonMain/kotlin/app/guftagu/SubjectScreen.kt
- Audit: expository_and_speed_3c
- Source: Phase 3 guide, 3C, familiar topics

### P3-14 · Films, books and news in short
- Must: a guide is asked for the plot of a film or book both know, and it's recorded and cleared up.
- Must: steps for following one news story over several days, with links to news in Hindi and Urdu.
- Status: built
- Owner: code
- Needs: P3-09
- Have: core/src/commonMain/kotlin/app/guftagu/Lists.kt#PLOTS, core/src/texts/known_plots.txt, core/src/commonMain/kotlin/app/guftagu/News.kt, core/src/texts/news.txt, docs/news-links.md, ui/src/commonMain/kotlin/app/guftagu/NewsScreen.kt, web/src/news.js
- Source: Phase 3 guide, 3C

### P3-15 · The same story told to a friend
A guide tells an old story again, this time to another speaker. It's faster and looser, and the learner already knows it.
- Must: a guide is asked to do so, and both recordings are kept side by side.
- Status: built
- Owner: code
- Needs: P2-02, P3-01
- Have: core/src/commonMain/kotlin/app/guftagu/ToFriend.kt#object ToFriend, ui/src/commonMain/kotlin/app/guftagu/ToFriendScreen.kt#fun BothScreen, ui/src/commonMain/kotlin/app/guftagu/NurturerScreen.kt#TO_FRIEND, core/src/commonTest/kotlin/app/guftagu/ToFriendTest.kt#theSecondTellingStaysBesideTheFirst, ui/src/jvmTest/kotlin/app/guftagu/ToFriendScreensTest.kt#theGuideIsAskedAndBothAreKeptSideBySide, web/src/friend.js, web/test/friend.test.mjs, docs/practise-with-someone.md#told to a friend
- Source: Phase 3 guide, 3C, stories told between speakers

### P3-16 · Talking more
- Must: telling a story back, stories from life, what I did at the weekend, a long story told in parts, and what everyone is talking about.
- Must: each ends with the guide's own telling, recorded.
- Must: a long story remembers where it had got to.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Tales.kt#enum class TaleKind, ui/src/commonMain/kotlin/app/guftagu/TalesScreen.kt#Where you had got to, core/src/commonTest/kotlin/app/guftagu/TalesTest.kt#aLongStoryRemembersWhereItHadGotTo, core/src/commonTest/kotlin/app/guftagu/TalesTest.kt#eachEndsWithTheHelpersOwnTelling, ui/src/jvmTest/kotlin/app/guftagu/TalesScreensTest.kt, ui/src/commonMain/kotlin/app/guftagu/TellScreen.kt
- Source: Phase 3 guide, 3C, getting to talk

### P3-17 · Beginning to read
Reading starts with stories already known by ear.
- Must: both scripts can be learned a few letters at a time.
- Must: the first things to read are stories and strips the learner has heard.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Reading.kt, app/src/main/assets/languages/ur/readings.txt, ui/src/commonMain/kotlin/app/guftagu/ReadingScreen.kt
- Source: Phase 3 guide, reading

### P3-18 · Not only small talk
Chatting only repeats what one can say already.
- Must: guide sessions from Phase 3 keep a few minutes for chat and then offer an activity.
- Status: built
- Owner: code
- Needs: P2-04, P3-09
- Have: core/src/commonMain/kotlin/app/guftagu/AfterChat.kt, core/src/commonTest/kotlin/app/guftagu/AfterChatTest.kt#itBeginsAtTheThirdLevel, core/src/texts/sittings.txt#after chat, ui/src/commonMain/kotlin/app/guftagu/AfterChatScreen.kt, ui/src/jvmTest/kotlin/app/guftagu/SmallTalkScreensTest.kt#laterOnSomethingToDoComesAfterTheChat, web/src/afterchat.js, web/test/afterchat.test.mjs
- Source: Phase 3 guide, a warning on small talk
