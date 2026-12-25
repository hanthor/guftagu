package app.guftagu

import kotlin.test.*

/** What an iPhone needs decided about voices, listening and refusals. */
class SoundTest {
    private val hindi = PhoneVoice("lekha", "hi-IN", man = false, quality = 1)
    private val better = PhoneVoice("lekha-plus", "hi-IN", man = false, quality = 2)
    private val man = PhoneVoice("neel", "hi-IN", man = true, quality = 1)
    private val urdu = PhoneVoice("urdu", "ur-PK", man = null, quality = 1)
    private val english = PhoneVoice("daniel", "en-GB", man = true, quality = 3)

    @Test fun hindiReadsUnlessUrduIsPreferred() {
        assertEquals(Voice.HINDI, Cast(listOf(english, urdu, hindi), urduFirst = false).voice)
        assertEquals(Voice.URDU, Cast(listOf(english, urdu, hindi), urduFirst = true).voice)
        assertEquals(Voice.HINDI, Cast(listOf(english, hindi), urduFirst = true).voice)
        assertEquals(Voice.URDU, Cast(listOf(urdu), urduFirst = false).voice)
    }

    @Test fun withoutAVoiceNothingIsRead() {
        val none = Cast(listOf(english), urduFirst = false)
        assertEquals(Voice.NONE, none.voice)
        assertNull(none.of(null)); assertNull(none.of(true))
    }

    @Test fun menAndWomenSoundLikeIt() {
        val both = Cast(listOf(hindi, better, man), urduFirst = false)
        assertEquals(better to 1f, both.of(null))
        assertEquals(better to 1f, both.of(false))
        assertEquals(man to 1f, both.of(true))
        // Without a man's voice the usual one is made deeper.
        assertEquals(hindi to 0.75f, Cast(listOf(hindi, english), urduFirst = false).of(true))
        assertEquals(man to 1.25f, Cast(listOf(man), urduFirst = false).of(false))
    }

    @Test fun listensInUrduWhereItCanAndElseInHindi() {
        assertEquals("ur-IN", hearing(listOf("en-GB", "hi-IN", "ur-IN")))
        assertEquals("hi-IN", hearing(listOf("en-GB", "hi-IN", "ur-IN"), hindiFirst = true))
        assertEquals("hi-IN", hearing(listOf("en-GB", "hi_IN")))
        assertNull(hearing(listOf("en-GB")))
    }

    @Test fun stopsListeningOnceTheLearnerHas() {
        val h = Hush()
        assertFalse(h.over("", 0)); assertFalse(h.over("", 5000))
        assertFalse(h.over("मैं", 5500)); assertFalse(h.over("मैं", 7000))
        assertFalse(h.over("मैं ठीक", 7400)); assertFalse(h.over("मैं ठीक", 9300))
        assertTrue(h.over("मैं ठीक", 9400))
        // Someone who says nothing isn't waited for.
        val silent = Hush()
        assertFalse(silent.over("", 0)); assertTrue(silent.over("", 6000))
    }

    @Test fun failuresAreToldApart() {
        assertEquals(Trouble.OFFLINE, Trouble.of("NSURLErrorDomain", -1009))
        assertEquals(Trouble.UNHEARD, Trouble.of("kAFAssistantErrorDomain", 1110))
        assertEquals(Trouble.BROKEN, Trouble.of("kLSRErrorDomain", 201))
    }

    @Test fun everyExplanationIsAlsoInUrdu() {
        val words = Words(testFiles.getValue("urdu.txt"))
        for (t in listOf(Trouble.MICROPHONE, Trouble.SPEECH, Trouble.OFFLINE, Trouble.UNHEARD, Trouble.BROKEN)) {
            for (devanagari in listOf(true, false)) assertFalse(assertNotNull(words.find(t, devanagari), t).any { it in 'a'..'z' || it in 'A'..'Z' })
        }
    }

    /** Writes down what the phone is told, in place of its sound. */
    private class Told(var allows: Boolean = true) : Session {
        val log = mutableListOf<String>()
        override fun play(): Boolean { log += "play"; return allows }
        override fun record(): Boolean { log += "record"; return allows }
        override fun rest() { log += "rest" }
    }

    @Test fun openingTheMicrophoneStopsWhatPlays() {
        val phone = Told(); val turns = Turns(phone)
        repeat(2) { n -> turns.join { phone.log += "stop $n" } }
        val mic = turns.join { fail("It isn't stopped by itself") }
        assertTrue(turns.play()); assertTrue(turns.record(mic))
        assertEquals(listOf("play", "stop 0", "stop 1", "record"), phone.log)
    }

    @Test fun playingEndsListeningFirst() {
        val phone = Told(); val turns = Turns(phone)
        lateinit var ear: Turns.User
        ear = turns.join { phone.log += "stop"; turns.done(ear) }
        turns.record(ear); assertFalse(turns.recording)
        assertTrue(turns.play())
        assertEquals(listOf("record", "stop", "rest", "play"), phone.log)
        // Whoever has lost the microphone no longer ends anyone's sound.
        turns.done(ear); assertEquals("play", phone.log.last())
    }

    @Test fun nothingPlaysOverARecording() {
        val phone = Told(); val turns = Turns(phone)
        val tape = turns.join(records = true) { fail("The recording goes on") }
        turns.record(tape); assertTrue(turns.recording)
        assertFalse(turns.play()); assertEquals(listOf("record"), phone.log)
        turns.done(tape); assertFalse(turns.recording); assertTrue(turns.play())
        assertEquals(listOf("record", "rest", "play"), phone.log)
    }

    @Test fun aMicrophoneThatDoesNotOpenIsLetGo() {
        val phone = Told(allows = false); val turns = Turns(phone)
        assertFalse(turns.record(turns.join(records = true) {})); assertFalse(turns.recording)
        assertEquals(listOf("record", "rest"), phone.log)
    }

    @Test fun aCallStopsEveryone() {
        val stopped = mutableListOf<Int>(); val turns = Turns(Told())
        repeat(3) { n -> turns.join { stopped += n } }
        turns.stopAll(); assertEquals(listOf(0, 1, 2), stopped)
    }
}
