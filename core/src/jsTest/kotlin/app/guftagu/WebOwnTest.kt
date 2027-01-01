package app.guftagu

import kotlin.js.json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebOwnTest {
    private var today = 100.0
    private var saved: String? = null
    private fun own() = Web({ testFiles[it] ?: "" }, "", "", saved, { today }, { saved = it }).mine

    @Test fun aTellingIsKeptMarkedAndToldAgain() {
        val o = own(); assertNull(o.ask("nothing", 0)); assertNull(o.ask("", 7))
        assertEquals("day/1", o.nextFile()); assertEquals(1, o.told(0.4, "", -1, 0)); o.mark(1, 0.3, "STUCK"); o.mend(1, arrayOf(" a ", "a", "b", "c"))
        val again = o.ask("", 1); assertEquals(1, again.first); assertEquals(listOf("a", "b"), (again.fixes as Array<dynamic>).map { it.text as String })
        today += 1; assertEquals(1, o.due().id); assertEquals(2, o.told(500.0, "", -1, 1)); assertNull(o.due())
        // Another visit reads the same back.
        val t = own().telling(2); assertEquals(180f, t.it.seconds); assertEquals(1, t.first.id); assertTrue(t.latest as Boolean); assertFalse(own().telling(1).latest as Boolean); assertNull(own().telling(3))
    }

    @Test fun theThreeStoriesWait() {
        val o = own(); val id = Life.STORIES[0].id; o.told(20.0, id, -1, 0)
        assertEquals(90, o.life()[0].asDynamic().wait); today += 90; assertEquals(0, o.life()[0].asDynamic().wait); assertEquals(1, o.ask(id, 0).first, "told again, it is heard beside the first")
    }

    @Test fun aStoryNeedsItsRecording() {
        val o = own(); val id = o.begin("life"); fun step() = o.story(id).step as String
        fun row(n: String, apart: Boolean = false) = json("id" to n, "title" to n, "speaker" to "", "seconds" to 9.0, "createdAt" to 1.0, "apart" to apart)
        o.onward(id); assertEquals("RECORD", step()); o.holds(arrayOf(row("private_1"), row("private_2", true))); assertEquals(1, (o.story(id).free as Array<*>).size, "not one made for something else")
        o.recorded(id, "private_1"); o.onward(id); assertEquals("LISTEN", step()); o.spot(id, false, 3.0, ""); o.spotNote(id, false, 1, "x"); assertEquals("x", o.story(id).unclear[0].note)
        o.holds(emptyArray()); assertEquals("RECORD", step(), "deleted, or in another browser"); o.elsewhere(id); o.onward(id); assertEquals("LISTEN", step())
    }

    private fun row(n: String) = json("id" to n, "title" to n, "speaker" to "", "seconds" to 9.0, "createdAt" to 1.0, "apart" to true)

    @Test fun aRecordingIsTakenInTenSteps() {
        val o = own(); val long = json("id" to "private_1", "title" to "The wedding", "speaker" to "Dadi", "seconds" to 900.0, "createdAt" to 1.0, "apart" to false); o.holds(arrayOf(long))
        assertEquals(1, (o.steps(arrayOf("private_1")).own as Array<*>).size); o.stepsBegin("private_1"); fun at() = own().also { it.holds(arrayOf(long)) }.stepsOne("private_1")
        o.stepsNext("private_1"); o.stepsSum("private_1", "A wedding"); o.stepsNext("private_1"); assertEquals("A wedding", at().sum, "another visit goes on with it"); o.stepsNext("private_1")
        assertEquals("clear", at().step); assertTrue(at().rests as Boolean); assertEquals(300f, at().to); o.stepsMark("private_1", 12.0, ""); o.stepsNote("private_1", 1, "what they shouted"); assertEquals("what they shouted", at().marks[0].note)
        today += 1; assertFalse(at().rests as Boolean); assertEquals("private_1", o.stepsToday().id); o.stepsLater("private_1"); assertNull(o.stepsToday())
        assertEquals("private_1", o.stepsOf(0, "steps-first-private_1")); assertEquals("", o.stepsOf(0, "day")); o.passForget("private_1"); assertNull(o.stepsOne("private_1"), "it goes with the recording")
    }

    @Test fun aLongStoryGoesOnWhereItStopped() {
        val o = own(); val id = o.taleNew("parts", " My school days ", "", 5.0); assertEquals("TELL", o.tale(id).step)
        o.taleNote(id, "the first day"); o.taleTold(id); assertEquals("RECORD", o.tale(id).step)
        o.holds(arrayOf(row("private_1"))); o.taleKept(id, "private_1"); assertEquals("CLEAR", o.tale(id).step); o.taleClear(id); assertTrue(o.tale(id).goesOn as Boolean)
        o.taleOn(id); assertEquals("the first day", o.tale(id).stopped); assertEquals("private_1", o.tale(id).before.id); assertEquals(2, (own().tale(id).parts as Array<*>).size, "another visit goes on with it")
        o.untale(id); assertNull(o.tale(id)); assertEquals("", o.taleNew("parts", " ", "", 6.0)); assertNull(o.taleKind("nothing"))
    }

    @Test fun anIdeaOnAListIsRecordedClearedAndToldBack() {
        val o = own(); o.listAdd("day", "The day at the fair", 5.0); o.listAdd("day", "The day it rained", 6.0); val first = o.lists().next.id as String
        o.other(); assertTrue(o.lists().next.id != first); o.choose(first); assertEquals(first, own().lists().next.id)
        listOf("we went", "we ate", "we came home").forEachIndexed { i, x -> o.cue(first, i, x) }; o.holds(arrayOf(row("private_2"))); o.eventKept(first, "private_2"); assertEquals("CLEAR", o.event(first).next); o.eventOver(first, "CLEAR")
        assertTrue(o.event(first).there as Boolean); o.holds(emptyArray()); assertFalse(o.event(first).there as Boolean, "deleted, or in another browser"); o.unlist(first); assertNull(o.event(first))
    }

    @Test fun theHelperPlaysTheLearnerFirstAndThenTheySwap() {
        val o = own(); val all = o.swaps(); assertTrue(all.size >= 12); val id = all[3].asDynamic().id as String; fun round(n: Int): dynamic = o.swap(id).rounds[n]
        assertEquals(0, o.swap(id).at); assertEquals("RECORD", round(0).next); assertEquals(round(0).you, round(1).helper, "they swap"); assertNull(o.swap("nothing"))
        o.holds(arrayOf(row("private_1"))); o.swapKept(id, 0, "private_1"); assertEquals("CLEAR", round(0).next); assertEquals(id, own().swaps()[0].asDynamic().id, "what they are in the middle of leads")
        o.newWord(round(0).id as String, "kiraya"); o.swapOver(id, 0, "CLEAR"); assertEquals("WORDS", round(0).next); o.swapOver(id, 0, "WORDS"); assertEquals(1, o.swap(id).at); assertEquals(3, (round(0).again as Array<*>).size)
        o.swapKept(id, 1, ""); assertEquals(-1, own().swap(id).at); assertTrue(own().swaps().first { it.asDynamic().id == id }.asDynamic().done as Boolean)
    }

    @Test fun aPictureStoryIsMadeUpAndItsWordsAreFound() {
        val o = own(); val s = o.sitting(false, 0); assertEquals(6, (s.pages as Array<*>).size); assertEquals(8, (s.steps as Array<*>).size); assertTrue(o.sitting(false, 1).tale != s.tale)
        o.satDown(s.tale as String); assertTrue(own().sitting(false, 0).tale != s.tale, "another visit begins the next one")
        val pages = s.pages as Array<String>; val words = arrayOf(json("number" to 1, "page" to pages[0]), json("number" to 2, "page" to pages[1]))
        val first = o.hunt(words, 1, emptyArray()); assertTrue(first.byPage as Boolean); val again = o.hunt(words, 1, arrayOf("wrong")); assertEquals(2, again.left, "one that was missed comes back"); assertEquals(first.right, o.hunt(words, 1, arrayOf("wrong", again.right as String)).right)
        val past = o.past(pages[2]); assertEquals(6, (past.pages as Array<*>).size); assertNull(past.mine); o.told(20.0, past.round as String, -1, 0); assertEquals("0:20", (o.past(pages[0]).mine.`when` as String).takeLast(4)); assertEquals(6, (o.ask(past.round as String, 0).pages as Array<*>).size)
    }

    @Test fun aSituationHasItsFourPictures() {
        val s = own().sitting(true, 0); assertTrue(s.strip as Boolean); assertEquals(4, (s.pages as Array<*>).size); assertEquals("", s.from)
    }

    @Test fun aTapWhileListeningGoesOnTheList() {
        val o = own(); o.holds(arrayOf(row("private_1"), row("private_2"))); assertEquals(0, o.asks().size)
        o.askHere("private_1", 3.0); assertEquals(1, o.askedHere("private_1").count); val key = o.asks()[0].asDynamic().key as String; val l = o.line(key)
        assertEquals("private_1", l.source, "begun by a tap, it goes by the recording"); assertNull(o.story(l.story as Int).line); assertEquals("RECORDED", l.step)
        o.askAnswer(key, "private_2"); o.askOver(key, "HEARD"); assertEquals("CLEARED", o.line(key).step, "only the step it is at"); o.askOver(key, "CLEARED"); assertEquals("WORDS", o.line(key).step); o.askBack(key); assertEquals("CLEARED", o.line(key).step)
        o.askHere("private_2", 4.0); assertEquals(1, (o.line(key).more as Array<*>).size); assertEquals(key, o.askedHere("private_2").origin.key); assertNull(o.askedHere("private_1").origin); assertNull(o.line("9:9"))
    }

    @Test fun aSentenceIsSaidAnotherWay() {
        val o = own(); val id = o.told(20.0, "", -1, 0); val n = o.sentences(id).n as Int
        o.sentence(id, n, 0.0, 5.0, "", "", "", 0.0); assertEquals(0, (o.sentences(id).said as Array<*>).size, "no version to go by"); o.sentence(id, n, 0.0, 5.0, "", "", "", 2.0)
        val x = o.sentences(id).said[0]; assertEquals(x.file, x.sound.file); assertTrue(x.next as Boolean); assertEquals(2, o.sounds().size); assertEquals(2, o.soundsOf(id).size); assertTrue(o.telling(id).ready as Boolean)
        val again = o.told(9.0, "", -1, id); assertEquals(1, (o.telling(again).meant as Array<*>).size); o.sentencesHeard(id, 20.0); assertTrue(o.sentences(id).over as Boolean); o.sentencesAfresh(id); assertFalse(o.sentences(id).over as Boolean)
        o.sentenceNext(id, n, false); assertFalse(o.telling(id).ready as Boolean); o.unsentence(id, n); assertEquals(2, o.sounds().size); assertNull(o.sentences(99))
    }

    @Test fun aTalkKnowsWhatItIsAboutAndTheStoriesInIt() {
        val o = own(); fun talk(n: String, of: String, made: Double): dynamic { val r = row(n).asDynamic(); r.createdAt = made; r.talk = json("of" to of, "stories" to emptyArray<Any?>(), "open" to -1.0); return r }
        o.holds(arrayOf(row("private_1"), talk("private_2", "private_1", 2.0), talk("private_3", "private_2", 3.0))); assertNull(o.discussed("private_1")); assertNull(o.discuss("private_9"))
        assertEquals("Talk: private_1", o.discuss("private_1").name); assertEquals(1, o.talks("private_1").size); assertEquals(listOf("private_2", "private_3"), o.talksWith("private_1").toList(), "the talk about the talk has pieces of it too")
        var t = o.discussed("private_2").talk; t = o.marked(t, "begin", 20.0, 0, ""); assertEquals(15f, t.open); t = o.marked(t, "end", 60.0, 0, ""); t = o.marked(t, "name", 0.0, 0, "The flood")
        val r = row("private_2").asDynamic(); r.talk = t; o.holds(arrayOf(r)); val d = o.discussed("private_2"); assertNull(d.of, "what it was about is deleted, and it can still be heard"); assertEquals("The flood", d.stories[0].label); assertEquals("0:45", d.stories[0].long)
        assertEquals(0, (o.marked(t, "drop", 0.0, 0, "").stories as Array<*>).size)
    }
}
