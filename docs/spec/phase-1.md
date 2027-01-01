# Phase 1: here and now

**Where the learner starts:** knows nothing. **Where they end:** follows whole sentences about what they can see, has met close to a thousand words by ear, and can say short things about what is in front of them.

The phase guide lays out forty meetings, about 100 hours. In 1A (meetings 1–15) the learner only listens, points and does. In 1B (16–40) they go on meeting new words by ear, and begin to say the ones they met before. [The programme](phase-1-programme.md) lists what the forty meetings cover.

## 1A: listening, pointing and doing

### P1-01 · Pictures worth pointing at
Everything in this phase rests on things that can be shown.
- Must: a drawing of our own for every pointing item, plain enough to be told apart from the others in its pack.
- Must: colours, sizes, numbers and positions are shown by changing or combining drawings, not by a separate drawing for each sentence.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Drawings.kt#fun picture, app/src/main/assets/languages/ur/drawings.txt, app/src/main/assets/languages/ur/art.txt, tools/art, core/src/commonTest/kotlin/app/guftagu/DrawingsTest.kt
- Check: art >= 250
- Source: Phase 1 guide, materials for meetings

### P1-02 · Two things, then one more
This is the heart of Phase 1. A session starts with two pictures. The learner hears which is which, then is asked for one or the other until it's easy. One new picture joins, and the round goes on. New and difficult ones are asked for more often.
- Must: a pack begins with exactly two items and never adds more than one at a time.
- Must: a new item is named when it appears, and is then asked for in an order the learner can't guess.
- Must: the next item joins only once the newest one has been found.
- Must: the newest item and any that were missed are asked for more than the rest.
- Must: two misses in a row bring the choice back down to two pictures.
- Must: it can be finished alone, by ear, with no text until the end.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Pointing.kt#class PointRun, core/src/commonTest/kotlin/app/guftagu/PointingTest.kt#itStartsWithTwoAndAddsOneAtATime, ui/src/commonMain/kotlin/app/guftagu/PointScreen.kt, web/test/point.test.mjs
- Source: Phase 1 guide, meetings 1–4

### P1-03 · Whole sentences, not lone words
The learner hears "this is a cup", "where is the cup?" and "show me the cup" from the start.
- Must: every item is met inside short sentences that change from one time to the next.
- Must: gender and number agree in every sentence.
- Status: built
- Owner: code
- Needs: P1-02
- Have: core/src/commonMain/kotlin/app/guftagu/Pointing.kt#fun ask, core/src/commonTest/kotlin/app/guftagu/PointingTest.kt#sentencesAgreeWithTheNoun, core/src/commonMain/kotlin/app/guftagu/Together.kt#private fun ways, core/src/commonTest/kotlin/app/guftagu/TogetherTest.kt#theWordsAroundItChange
- Source: Phase 1 guide, meetings 1–3

### P1-04 · Twelve packs to the first few hundred words
Packs follow the subjects of meetings 1–15: people, animals, kitchen, home, room, market, body, family, food, clothes, doing, places.
- Must: at least twelve packs, in the order of the programme.
- Must: at least 360 items across them, no more than 30 new in a pack.
- Must: each pack brings back some items from the packs before.
- Must: what people are doing is met in whole sentences, he and she and they apart.
- Status: built
- Owner: content
- Needs: P1-01, P1-02
- Have: app/src/main/assets/languages/ur/pointing.txt#doing, tools/art/packs.py, core/src/commonMain/kotlin/app/guftagu/Pointing.kt#fun order, core/src/commonTest/kotlin/app/guftagu/PointingTest.kt#peopleComeFirstAndPlacesLast, docs/phase1-phase2-content.md
- Check: pointing_packs >= 12
- Check: pointing_items >= 360
- Audit: dirty_dozen
- Source: Phase 1 guide, meetings 1–15

### P1-05 · The talking picture dictionary
Each meeting ends by adding its pictures to one numbered set with a voice. The learner goes back to it at home, pointing as they listen.
- Must: every item a learner has met is on one page, in the order they met it: named in a pack, by a guide, in a routine or on a board, and also when they left halfway.
- Must: tapping a picture says it; "play all" goes through them in order.
- Must: it never shows words until the learner asks.
- Must: a picture keeps its number.
- Status: built
- Owner: code
- Needs: P1-02
- Have: core/src/commonMain/kotlin/app/guftagu/PictureBook.kt#fun items, core/src/commonTest/kotlin/app/guftagu/PictureBookTest.kt#aPackLeftHalfwayJoinsWithWhatWasNamedAndNothingElse, ui/src/commonMain/kotlin/app/guftagu/PictureBookScreen.kt, ui/src/jvmTest/kotlin/app/guftagu/PictureBookScreenTest.kt#theVoiceGoesThroughThemAllAndThePageKeepsUp, web/test/point.test.mjs
- Source: Phase 1 guide, end of every meeting from 1 on

### P1-06 · Hear it and do it
Commands come from the first meeting: stand, sit, walk, take, give, put, open. Later ones join two actions, or say what not to do.
- Must: at least four routines a learner can do alone, following a voice, with a pause long enough to act.
- Must: a routine starts with two commands and adds one at a time.
- Must: later routines use "and then", "before", "after" and "don't".
- Must: yesterday's actions come back first.
- Status: built
- Owner: code
- Needs: P1-02
- Have: app/src/main/assets/languages/ur/commands.txt, core/src/commonMain/kotlin/app/guftagu/Commands.kt#class CommandRun, core/src/commonTest/kotlin/app/guftagu/CommandsTest.kt#yesterdaysCommandsComeBackFirst, ui/src/commonMain/kotlin/app/guftagu/CommandScreen.kt, web/test/do.test.mjs, core/src/commonMain/kotlin/app/guftagu/Together.kt#COMMANDS
- Audit: tpr_listen_do
- Source: Phase 1 guide, meetings 1–15

### P1-07 · Where things are, and moving them
Things go in, on, under, beside, in front of and behind other things; the learner points at where, then puts them there.
- Must: a board on screen (a room, a market, a town) where things can be placed by ear.
- Must: the same board works with real objects and a guide.
- Status: built
- Owner: code
- Needs: P1-01
- Have: app/src/main/assets/languages/ur/places.txt, core/src/commonMain/kotlin/app/guftagu/Places.kt#class MoveRun, core/src/commonTest/kotlin/app/guftagu/PlacesTest.kt#thingsStayWhereTheyArePutUntilTheyAreMoved, ui/src/commonMain/kotlin/app/guftagu/PlacesScreen.kt, web/test/put.test.mjs, app/src/main/assets/languages/ur/structured_input.txt#to_from_spatial
- Source: Phase 1 guide, meetings 2–4 and 18–22

### P1-08 · Who is doing it, and to whom
I, you, we, they; me, him, her; whose. Learnt from pictures of people doing things, not from tables.
- Must: sets for the doer, the one it is done to, the one it is given to, and the owner.
- Must: sentences that leave the pronoun out, as speakers do.
- Status: built
- Owner: content
- Have: app/src/main/assets/languages/ur/structured_input.txt#left_out, tools/art/whom.py, core/src/commonTest/kotlin/app/guftagu/StructuredInputTest.kt#whoDoesItAndToWhomHasSetsInPhaseOne, ui/src/commonMain/kotlin/app/guftagu/StructuredInputScreen.kt
- Check: si_sets >= 22
- Source: Phase 1 guide, meetings 1, 6, 8 and 19

### P1-09 · Colours, sizes, numbers and money
- Must: colours and sizes tell apart things that are otherwise the same.
- Must: numbers from one to ten by ear, then to a hundred, then prices.
- Must: a number game for two or more people.
- Status: built
- Owner: code
- Needs: P1-01, P1-02
- Have: app/src/main/assets/languages/ur/pointing.txt#sizes, app/src/main/assets/languages/ur/numbers.txt, core/src/commonMain/kotlin/app/guftagu/Pointing.kt#fun near, core/src/commonMain/kotlin/app/guftagu/Bingo.kt#class Bingo, core/src/commonTest/kotlin/app/guftagu/PointingTest.kt#numbersGoToAHundredAndThenIntoPrices, core/src/commonTest/kotlin/app/guftagu/BingoTest.kt, ui/src/commonMain/kotlin/app/guftagu/BingoScreen.kt, web/test/bingo.test.mjs
- Audit: constrained_talk_scenes
- Source: Phase 1 guide, meetings 7, 12 and 13

### P1-10 · Yes or no
A true or false sentence about a picture. It is quick, and shows that the whole sentence was understood.
- Must: true and false sentences about pictures the learner already knows, alone or with a guide.
- Must: false sentences differ in one thing only.
- Status: built
- Owner: code
- Needs: P1-02, P1-03
- Have: core/src/commonMain/kotlin/app/guftagu/YesNo.kt#class YesNoRun, core/src/commonTest/kotlin/app/guftagu/YesNoTest.kt#falseSentencesDifferInOneThing, ui/src/commonMain/kotlin/app/guftagu/YesNoScreen.kt, web/test/yesno.test.mjs
- Source: Phase 1 guide, meetings 9 and 10

### P1-11 · Being polite from the first day
- Must: hello, goodbye, thanks, sorry and excuse me by ear, matched to who is speaking to whom and when.
- Must: the choice between the ways of saying "you" is met in situations.
- Status: built
- Owner: content
- Have: app/src/main/assets/languages/ur/structured_input.txt#thanks_sorry, app/src/main/assets/languages/ur/structured_input.txt#which_you, tools/art/polite.py, core/src/commonTest/kotlin/app/guftagu/StructuredInputTest.kt#theWordForYouFitsOnlyOnePicture, core/src/commonMain/kotlin/app/guftagu/Together.kt#HELLOS
- Source: Phase 1 guide, meetings 1, 3, 4 and 6

### P1-12 · Ways to keep a conversation going
Asking for a repeat, for slower speech, or for a word, in the language.
- Must: at least twelve such lines, met early and offered at any moment in a guide session.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Together.kt#RESCUE
- Check: rescue >= 12
- Audit: power_tools_rescue
- Source: Phase 1 guide, meeting 11

### P1-13 · Videos and picture books that explain themselves
Our addition from the listening-first approach: plenty of speech that pictures make clear.
- Must: enough easy video to fill the time between sessions at every stop from Hindi to Urdu.
- Must: at least 15 minutes of picture-book audio that works offline, with both a Hindi and an Urdu voice.
- Status: partial
- Owner: people
- Have: app/src/main/assets/languages/ur/watch.txt, app/src/main/assets/languages/ur/books.txt, ui/src/commonMain/kotlin/app/guftagu/BookScreen.kt
- Gap: 9.6 of 15 offline minutes; no Hindi voice on the easiest books.
- Audit: visual_ci_input
- Source: our own rule, from docs/comprehensible-input.md

### P1-14 · A big refresh
At meetings 7 and 15 everything met so far comes back in one go.
- Must: a review by ear over every pack so far, longest unheard first.
- Must: the same review as a two-person game.
- Status: built
- Owner: code
- Needs: P1-04
- Have: core/src/commonMain/kotlin/app/guftagu/Refresh.kt#class RefreshRun, core/src/commonTest/kotlin/app/guftagu/RefreshTest.kt#everythingMetComesTheLongestUnheardFirst, core/src/commonTest/kotlin/app/guftagu/RefreshTest.kt#twoPlayersRaceForEachPicture, ui/src/commonMain/kotlin/app/guftagu/RefreshScreen.kt, web/test/refresh.test.mjs
- Source: Phase 1 guide, meetings 7 and 15

## 1B: beginning to speak

### P1-15 · Ear training every day
Ten minutes a day on sounds a new ear mixes up.
- Must: same or different, sort into two groups, and find the sound in a sentence.
- Must: spelling is offered only once the sounds can be told apart.
- Status: built
- Owner: code
- Have: app/src/main/assets/languages/ur/phonemes.txt, core/src/commonMain/kotlin/app/guftagu/Phonemes.kt, ui/src/commonMain/kotlin/app/guftagu/PhonemesScreen.kt
- Check: phoneme_packs >= 6
- Audit: phonemic_acuity
- Source: Phase 1 guide, sound work from meeting 16

### P1-16 · Saying it, up to three tries
The learner says a word they know well by ear. The guide goes up a ladder: understood, clear, close to a native. Three tries at most, and then on.
- Must: only words from an earlier session are asked for.
- Must: no more than three tries, ending with the guide saying it.
- Must: alone, the learner records, hears themselves beside a speaker, and moves on.
- Status: built
- Owner: code
- Needs: P1-02
- Have: core/src/commonMain/kotlin/app/guftagu/Tries.kt#object Sayable, core/src/commonMain/kotlin/app/guftagu/Together.kt#NAME, core/src/commonTest/kotlin/app/guftagu/TriesTest.kt, ui/src/commonMain/kotlin/app/guftagu/SayScreen.kt, ui/src/commonMain/kotlin/app/guftagu/TogetherScreen.kt#fun Rungs, web/test/say.test.mjs
- Audit: constrained_talk_scenes
- Source: Phase 1 guide, meetings 16 on

### P1-17 · Games where each knows half
Speaking has a purpose when the other person can't see what you see.
- Must: find the picture, compare prices and ask for times, each with a hidden half.
- Must: works across a table with one phone, on two phones, or with a guide on a web page.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Barrier.kt, ui/src/commonMain/kotlin/app/guftagu/BarrierScreen.kt
- Audit: barrier_info_gap
- Source: Phase 1 guide, meetings 18 and 20

### P1-18 · Draw it, place it, fix it
More games with a hidden half: copy a drawing from a description, put furniture where you're told, find what's different.
- Must: three more games on the same foundations, with a room or town to arrange and two pictures that differ.
- Status: built
- Owner: code
- Needs: P1-07, P1-17
- Have: app/src/main/assets/languages/ur/halves.txt, core/src/commonMain/kotlin/app/guftagu/Halves.kt#class Halves, core/src/commonTest/kotlin/app/guftagu/HalvesTest.kt#twoPicturesDifferInThreePlaces, ui/src/commonMain/kotlin/app/guftagu/HalvesScreen.kt, web/src/partner.js, web/test/halves.test.mjs
- Source: Phase 1 guide, meetings 20, 25 and 26

### P1-19 · Everyday situations in pictures
A page of wordless strips in every meeting: meeting someone, spilling tea, being late. What would they say? Later, the learner tells the strip as a story.
- Must: at least 57 situations of our own, in South Asian settings.
- Must: three ways through each: listen, say what each person says, tell it as a story.
- Status: built
- Owner: content
- Have: app/src/main/assets/languages/ur/strips.txt, core/src/commonMain/kotlin/app/guftagu/Strips.kt, ui/src/commonMain/kotlin/app/guftagu/StripScreen.kt, core/src/commonMain/kotlin/app/guftagu/Together.kt#STRIPS, web/src/app.js, tools/art/wordless/situations.py, core/src/commonTest/kotlin/app/guftagu/StripsAndMakeTest.kt
- Check: strip_situations >= 57
- Audit: pragmatic_strips
- Source: Phase 1 guide, meetings 16–40

### P1-20 · Busy pictures to talk about
- Must: at least 16 crowded scenes, each with the guide's questions going from "where is…" to "why…".
- Status: built
- Owner: content
- Needs: P1-01
- Have: core/src/commonMain/kotlin/app/guftagu/Busy.kt#PICTURES, tools/art/busy/pictures.py, core/src/commonTest/kotlin/app/guftagu/BusyTest.kt
- Check: scenes >= 16
- Source: Phase 1 guide, meetings 27–40

### P1-21 · Asking questions
- Must: who, what, where, when, whose, how many, how and why, by ear first.
- Must: a game in which the learner does the asking.
- Status: built
- Owner: code
- Have: core/src/commonMain/kotlin/app/guftagu/Questions.kt#class AskGame, core/src/texts/questions.txt, core/src/commonTest/kotlin/app/guftagu/QuestionsTest.kt#allEightAreHeardOneAtATime, core/src/commonTest/kotlin/app/guftagu/QuestionsTest.kt#noOneAnswerFindsTheJourney, ui/src/commonMain/kotlin/app/guftagu/QuestionsScreen.kt, web/test/questions.test.mjs, app/src/main/assets/languages/ur/structured_input.txt#question_words
- Source: Phase 1 guide, meetings 23 and 24

### P1-22 · Days, dates, clock and weather
From meeting 31 each session opens with the day, the time and the weather.
- Must: days, months, yesterday and tomorrow, clock times and times of day by ear, on a calendar and a clock.
- Must: guide sessions open with today's date, time and weather, once the learner has done one of these sets, and always from level 2. The meetings begin this at the 31st, so a first session doesn't.
- Must: the two people say what the weather is. The app asks for no location and looks nothing up.
- Status: built
- Owner: code
- Needs: P1-09
- Have: core/src/texts/when.txt, core/src/commonMain/kotlin/app/guftagu/When.kt#fun opens, ui/src/commonMain/kotlin/app/guftagu/WhenScreen.kt#TodayOpening, web/src/days.js, core/src/commonTest/kotlin/app/guftagu/WhenTest.kt, ui/src/jvmTest/kotlin/app/guftagu/WhenScreensTest.kt, web/test/when.test.mjs
- Source: Phase 1 guide, meetings 28–34

### P1-23 · Out and about
Shops, rooms, places in the neighbourhood, transport, directions, jobs and what is done there.
- Must: a map game: go, turn, stop, past, across, as far as.
- Must: packs for places, jobs and transport join the pointing packs.
- Status: built
- Owner: code
- Needs: P1-04, P1-07
- Have: app/src/main/assets/languages/ur/maps.txt, app/src/main/assets/languages/ur/pointing.txt#at_work, tools/art/town.py, core/src/commonMain/kotlin/app/guftagu/Maps.kt#class WayRun, core/src/commonTest/kotlin/app/guftagu/MapsTest.kt#whatIsSaidMeansOneThing, ui/src/commonMain/kotlin/app/guftagu/WayScreen.kt, web/src/way.js, web/test/way.test.mjs
- Source: Phase 1 guide, meetings 18–37

### P1-24 · Buying and selling
The first real conversation: ask the price, bargain, pay, count the change.
- Must: a role-play for two with prices and money, and the learner in both parts.
- Must: the same alone, by ear and then aloud.
- Status: built
- Owner: code
- Needs: P1-09
- Have: core/src/commonMain/kotlin/app/guftagu/Market.kt#class MarketTable, core/src/commonMain/kotlin/app/guftagu/Market.kt#class MarketRun, core/src/texts/market.txt, core/src/commonTest/kotlin/app/guftagu/MarketTest.kt, ui/src/commonMain/kotlin/app/guftagu/MarketScreen.kt, web/test/market.test.mjs
- Source: Phase 1 guide, meetings 8, 15 and 31

### P1-25 · Can, must, want, because, if
Short pieces of grammar understood before they're used, each through a game.
- Must: sets for wanting, ability, duty, reasons, conditions, before and after, not, and "the one who…".
- Must: each set has pictures or actions to answer with, never a blank to fill.
- Status: built
- Owner: content
- Needs: P1-01
- Have: app/src/main/assets/languages/ur/structured_input.txt#one_who, tools/art/grammar.py, core/src/commonTest/kotlin/app/guftagu/StructuredInputTest.kt#everyPieceOfGrammarHasASetInPhaseOne, ui/src/commonMain/kotlin/app/guftagu/StructuredInputScreen.kt
- Check: si_items >= 120
- Source: Phase 1 guide, meetings 30–40

### P1-26 · Acting it out
- Must: charades from a card, with the watcher saying what is happening.
- Must: feelings, tastes and small actions such as coughing or hugging are in the cards.
- Status: built
- Owner: code
- Needs: P1-06
- Have: app/src/main/assets/languages/ur/pointing.txt#feelings, core/src/texts/acting.txt, core/src/commonMain/kotlin/app/guftagu/Acting.kt, core/src/commonTest/kotlin/app/guftagu/ActingTest.kt, ui/src/commonMain/kotlin/app/guftagu/ActingScreen.kt, web/src/acting.js
- Source: Phase 1 guide, meetings 11, 27 and 35

### P1-27 · A plan for each meeting
A guide and a learner open one page and have an hour laid out.
- Must: forty sessions in order, each with something new, something from last time, sound work and a strip.
- Must: a missed or repeated session does no harm.
- Must: from session 36 the pair can choose what goes in.
- Status: built
- Owner: code
- Needs: P1-04, P1-06, P1-16
- Have: core/src/commonMain/kotlin/app/guftagu/Sessions.kt#object Sessions, core/src/texts/sessions.txt, core/src/commonTest/kotlin/app/guftagu/SessionsTest.kt#aMissedSessionDoesNoHarm, ui/src/commonMain/kotlin/app/guftagu/SessionsScreen.kt, ui/src/jvmTest/kotlin/app/guftagu/SessionsScreensTest.kt, web/src/sessions.js, web/test/sessions.test.mjs, docs/practise-with-someone.md
- Source: Phase 1 guide, the forty meeting plans
