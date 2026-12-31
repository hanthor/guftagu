# Rules that hold in every phase

What the six phase guides ask for from the first meeting to the last, as things the app has to do. The [README](README.md) says how to read an entry and how to work through them.

## How a learner meets the language

### X-01 · Understanding comes before speaking
A learner understands far more than they can say, all the way through. Nothing asks them to say a word they haven't already understood several times, and nobody is made to speak.
- Must: every activity can be finished by listening, pointing or doing; speaking is offered and never needed.
- Must: listening-only mode leaves out every speaking step.
- Must: new words are spoken about a session after they were first understood, not in the same step.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Guide.kt#listenOnly, ui/src/commonMain/kotlin/app/guftagu/PhaseScreen.kt#listening-only
- Source: Phase 1 guide, introduction and meetings 1–16

### X-02 · Hear it before you see it
Writing gets between a beginner and the sounds. The ear goes first.
- Must: text is hidden on a first listen everywhere, and shown only after an answer or when asked for.
- Must: no lesson depends on reading before the learner can follow simple stories.
- Status: built
- Owner: code
- Have: ui/src/commonMain/kotlin/app/guftagu/ClipScreen.kt, ui/src/commonMain/kotlin/app/guftagu/StructuredInputScreen.kt#Tap the picture that matches what you hear
- Source: Phase 1 guide, sounds and spelling; Phase 3 guide, reading

### X-03 · The language explains the language
Meaning comes from pictures, actions and other words of the language. English is a last resort, kept short.
- Must: the whole app works in "No English" mode, with no Latin letters on screen.
- Must: a guide who knows no English can run every shared activity.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Words.kt, ui/src/commonMain/kotlin/app/guftagu/TogetherScreen.kt#internal object Say
- Source: Phase 1 guide, method; Phase 2 guide, the monolingual half hour

### X-04 · Meet many words, master few at a time
A strong first meeting followed by many light ones is enough. The learner isn't drilled to perfect recall, and words that haven't been heard for a while come back by themselves.
- Must: every word met is remembered with how often and when it was last met, whatever activity it came up in.
- Must: words come back in new sentences, not only on cards.
- Must: no screen shames a learner for forgetting.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Lexicon.kt#data class Known, core/src/commonMain/kotlin/app/guftagu/Track.kt, core/src/commonMain/kotlin/app/guftagu/Queue.kt
- Source: Phase 1 guide, the iceberg; Phase 5 guide, key skills

### X-05 · A growing listening shelf
Every recording the learner has worked through is kept and heard again, later the same day, that week and months later.
- Must: finished recordings, recordings from a guide, and word recordings all join one shelf.
- Must: the shelf plays with the screen off, recent ones most often and old ones now and then.
- Must: it plays anything the learner has finished in any phase, including Phase 1 picture packs.
- Status: built
- Owner: code
- Needs: P1-02
- Have: core/src/commonMain/kotlin/app/guftagu/Shelf.kt#object Shelf, core/src/commonMain/kotlin/app/guftagu/Shelf.kt#class Voiced, ui/src/commonMain/kotlin/app/guftagu/ShelfScreen.kt, core/src/commonTest/kotlin/app/guftagu/ShelfTest.kt#whateverWasFinishedInAnyPhaseIsOnIt, app/src/test/java/app/guftagu/ShelfTest.kt#picturePacksAreReadWithThePhoneLocked
- Source: every guide, listening again

### X-06 · Helped to say it, not marked down
When a learner gets something wrong, the answer they get back is the right words said naturally.
- Must: a wrong answer replays the right sentence and lets the learner go on.
- Must: guides are told to say it right themselves and carry on, never to stop and correct.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/HelperSays.kt#Doing.NAME to Line, ui/src/commonMain/kotlin/app/guftagu/StructuredInputScreen.kt#Hear it again
- Source: Phase 1 guide, recasting

## How a session is put together

### X-07 · One next thing to do
The phase guides hand a learner a plan for each meeting. The app does the same: open it, and the next useful thing is there.
- Must: Today offers a short mix that fits the phase, what was done lately, and the time the learner has.
- Must: Today draws on every built activity for the learner's phase.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Guide.kt#enum class Act, ui/src/commonMain/kotlin/app/guftagu/HomeTabs.kt
- Source: every guide, sample meetings and weeks

### X-08 · A path through the phases, in order
A learner can see which activities come next in their phase, and which are done, without hours or promises.
- Must: each phase page lists its activities in the order this specification gives them, with what is done.
- Must: finishing a phase's activities offers the next phase's check, and never forces it.
- Must: a learner can go back to an earlier phase's activities at any time.
- Status: built
- Owner: code
- Needs: P1-02, P1-04
- Have: core/src/commonMain/kotlin/app/guftagu/Road.kt, core/src/commonTest/kotlin/app/guftagu/RoadTest.kt, core/src/commonMain/kotlin/app/guftagu/PhaseEngine.kt#Road.finished, ui/src/commonMain/kotlin/app/guftagu/PathScreen.kt, web/src/play.js#async function path, web/test/path.test.mjs
- Source: every guide, order of activities

### X-09 · Know when to move on
Each phase ends with things a learner can do, not with a number of hours.
- Must: moving from Phase 1 to 2 and 2 to 3 is offered after a short check by ear.
- Must: the later phases are offered after signs the phase guides name: following a story after a little clarifying, retelling it, following two speakers.
- Must: a learner who arrives knowing some of the language is placed by the same signs.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/LevelCheck.kt#enum class Sign, core/src/commonMain/kotlin/app/guftagu/PlacementCheck.kt#PlacementSession, ui/src/commonMain/kotlin/app/guftagu/LevelCheckScreen.kt#FollowIt, core/src/jvmTest/kotlin/app/guftagu/LevelCheckTest.kt#everyLevelButTheLastEndsWithItsOwnSign, core/src/commonTest/kotlin/app/guftagu/PlacementCheckTest.kt, ui/src/jvmTest/kotlin/app/guftagu/LevelChecksScreenTest.kt
- Source: every guide, readiness signs

### X-10 · Hours kept for planning only
The phase guides suggest 100, 150, 250, 500 and 500 hours. We use them to see how much material is missing and never show them to a learner.
- Must: no learner page shows an hour target, a word target or a promise of fluency.
- Must: `docs/goals.md` measures what we have against those hours on every test run.
- Status: built
- Owner: code
- Have: docs/goals.md, core/src/jvmTest/kotlin/app/guftagu/GoalsTest.kt
- Source: every guide, length of the phase

## People

### X-11 · A guide beside the learner
The phase guides are built on a paid or willing speaker who meets the learner often. The app has to make that person's work easy.
- Must: a guide can start with no reading beforehand and no English, in Hindi or Urdu, or by ear alone.
- Must: every activity marked for two people works on one shared phone.
- Must: activities where the two must not see each other's screen work on two phones.
- Status: built
- Owner: code
- Have: ui/src/commonMain/kotlin/app/guftagu/TogetherScreen.kt, ui/src/commonMain/kotlin/app/guftagu/PairedTogetherScreen.kt, ui/src/commonMain/kotlin/app/guftagu/NurturerScreen.kt
- Source: every phase guide, on the speaker's part

### X-12 · A learner with nobody near
Many learners won't have a guide. They need a way through every phase on their own, and a nudge towards people.
- Must: each phase has enough to do alone to reach its closing signs by ear.
- Must: from Phase 3 on, the app keeps suggesting ways to find people to talk to.
- Status: built
- Owner: code
- Needs: P1-02, P1-06
- Have: core/src/commonMain/kotlin/app/guftagu/Alone.kt#object Alone, core/src/texts/alone.txt#level 6, core/src/commonMain/kotlin/app/guftagu/Meeting.kt#fun due, ui/src/commonMain/kotlin/app/guftagu/AloneScreen.kt, core/src/commonTest/kotlin/app/guftagu/AloneTest.kt#theFirstTwoLevelsCanBeLeftWithoutAHelperOrDownloads, core/src/commonTest/kotlin/app/guftagu/AloneTest.kt#fromLevelThreeTheSuggestionsToFindPeopleKeepComing, ui/src/jvmTest/kotlin/app/guftagu/AloneScreensTest.kt#fromLevelThreeTodayHasAnIdeaEachWeek, web/test/alone.test.mjs
- Source: Phase 3 and 4 guides, relationships

### X-13 · Real voices
The learner should hear people. A phone's own voice stands in only until someone has recorded the line.
- Must: any line in any activity can carry a recording, which is played before the phone's voice.
- Must: a learner can choose to hear recordings only.
- Must: at least one Hindi and one Urdu speaker for every Phase 1 and 2 line.
- Status: partial
- Owner: people
- Have: core/src/commonMain/kotlin/app/guftagu/Sound.kt, core/src/jvmTest/kotlin/app/guftagu/RecordingsOnlyTest.kt
- Gap: Speakers have yet to record most Phase 1 and 2 lines.
- Source: Phase 1 guide, recordings for home

### X-14 · What people say stays theirs
Life stories are private. The phase guides ask for a priest's or a doctor's discretion.
- Must: recordings of a learner or guide stay on their own devices unless they send them to each other.
- Must: nothing about a private recording reaches votes, reports or backups without being asked for.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/NurturerStory.kt#PRIVATE_PREFIX, web/src/pair.js, docs/privacy.md
- Source: Phase 4 guide, confidentiality

## The language itself

### X-15 · Hindi, Urdu and everything between
The phase guides assume one community. Ours has two scripts and one spoken middle ground.
- Must: every activity works at each of the five stops between Hindi and Urdu.
- Must: words that differ by community follow the learner's choice.
- Must: every new line has Devanagari, Urdu script, roman and English, and a check that they agree.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Phase.kt#Spectrum, tools/library/ramp_audit.py
- Source: our own rule, from docs/approaches.md

### X-16 · A native speaker checks our words
We write most lines ourselves, so they need a second pair of eyes from people who grew up speaking.
- Must: every written line is marked as checked or not.
- Must: a reviewer can work through unchecked lines quickly, by phone.
- Status: partial
- Owner: people
- Have: docs/native-review.md, docs/lines-to-check.md, app/src/main/assets/languages/ur/doubts.txt
- Gap: The review sheets exist; hundreds of lines still wait for a reviewer.
- Source: our own rule, from docs/native-review.md
