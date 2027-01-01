# Phase 6: living it

**Where the learner starts:** understands most of what goes on around them. **Where they end:** they don't. Growth carries on for as long as they take part.

There are no set hours. The phase guide's worry is people who stopped too soon, or who live beside the language and not in it. The app steps back here, and helps when asked.

### P6-01 · Am I still growing?
- Must: a check every three months: do I follow most of what I hear, and do I hear enough of it?
- Must: when the answer is no, it says which earlier phase's activities would help.
- Must: no level, no score.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Growing.kt#object Growing, core/src/commonTest/kotlin/app/guftagu/GrowingTest.kt, ui/src/commonMain/kotlin/app/guftagu/GrowingScreen.kt, web/src/play.js#async function growing, web/test/growing.test.mjs
- Audit: phase6_sprints_media_lifestyle
- Source: Phase 6 guide, two kinds of Phase 6

### P6-02 · What do I need most?
Situations rated by how often they come up, how much they matter, and how well one manages.
- Must: a learner rates situations, adds their own, and sees where to work first.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Sprints.kt#data class SprintDomain
- Source: Phase 6 guide, needs

### P6-03 · A few weeks on one part of life
The car mechanic, the hairdresser, a wedding speech. Learner first, then guide, then the real thing.
- Must: a plan for one situation: words, the steps of it, a role-play in both parts, going there, talking it over.
- Must: it uses activities from earlier phases and doesn't repeat them.
- Status: built
- Owner: code
- Needs: P3-02, P3-05
- Have: core/src/commonMain/kotlin/app/guftagu/Weeks.kt#object Weeks, core/src/texts/weeks.txt, ui/src/commonMain/kotlin/app/guftagu/WeeksScreen.kt, web/src/weeks.js, core/src/commonTest/kotlin/app/guftagu/WeeksTest.kt, web/test/weeks.test.mjs
- Audit: phase6_sprints_media_lifestyle
- Source: Phase 6 guide, worked examples

### P6-04 · Coming back after a long gap
- Must: someone who stopped is asked what they can still follow, and starts from the right phase.
- Must: they're offered a set of sessions to get going again, and warned that sounding fluent can hide a small vocabulary.
- Status: built
- Owner: code
- Needs: X-09
- Have: core/src/commonMain/kotlin/app/guftagu/Comeback.kt, core/src/texts/comeback.txt, core/src/commonTest/kotlin/app/guftagu/ComebackTest.kt#everySessionHasThreeThingsForEverybody, ui/src/commonMain/kotlin/app/guftagu/ComebackScreen.kt#fun ComebackScreen, ui/src/jvmTest/kotlin/app/guftagu/ComebackScreensTest.kt#todayAsksAndTheSessionsFollow, web/src/comeback.js, web/test/comeback.test.mjs
- Source: Phase 6 guide, getting off the plateau

### P6-05 · Radio, television and books as company
- Must: a changing choice of things to listen to, watch and read, from both sides of the border.
- Must: a word caught outside the app can be kept in seconds.
- Status: built
- Owner: code
- Have: app/src/main/assets/languages/ur/shows.txt, core/src/commonMain/kotlin/app/guftagu/Kept.kt
- Check: shows >= 30
- Source: Phase 6 guide, media and reading

### P6-06 · Making room in the week
- Must: ideas for home, work, study and friends, for one person or a family or a team, one at a time.
- Must: what they take up joins the changes they're trying in their week (P4-13), with no score.
- Status: built
- Owner: content
- Needs: P4-13
- Have: app/src/main/assets/languages/ur/week.txt#family-guest, core/src/commonMain/kotlin/app/guftagu/Week.kt#enum class RoomFor, ui/src/commonMain/kotlin/app/guftagu/WeekScreen.kt#fun RoomScreen, core/src/commonTest/kotlin/app/guftagu/WeekTest.kt#roomIsMadeOneIdeaAtATime, ui/src/jvmTest/kotlin/app/guftagu/WeekScreensTest.kt#aFamilyMakesRoomOneIdeaAtATime, web/test/week.test.mjs
- Source: Phase 6 guide, a hundred waking hours

### P6-07 · Becoming someone's guide
A learner this far on knows what helped.
- Must: they can lend a hand to a newer learner, and invite speakers to record.
- Must: everything passes between people who know each other. Nothing is published, and nobody is matched with a stranger.
- Status: built
- Owner: code
- Needs: X-11
- Have: core/src/commonMain/kotlin/app/guftagu/Newer.kt#object Newer, core/src/texts/newer.txt#level 1, core/src/commonTest/kotlin/app/guftagu/NewerTest.kt#aSpeakerIsAskedForSomethingThatSuitsWhoItIsFor, ui/src/commonMain/kotlin/app/guftagu/NewerScreen.kt, ui/src/jvmTest/kotlin/app/guftagu/NewerScreensTest.kt#theyHelpSomeoneWhoHasJustBegun, web/src/newer.js, web/test/newer.test.mjs
- Source: our own rule, from the guides' idea of growing together
