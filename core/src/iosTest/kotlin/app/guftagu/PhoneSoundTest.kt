@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package app.guftagu

import platform.AVFAudio.*
import platform.Foundation.*
import kotlin.test.*

/** Tests here have no app around them, so nothing may ask iOS for the microphone: that would end the process. */
private class Answers(private val mic: Boolean, private val speech: Boolean) : MicLeave {
    override val canRecord get() = mic
    override fun microphone(answer: (Boolean) -> Unit) = answer(mic)
    override fun speech(answer: (Boolean) -> Unit) = answer(speech)
}

/** A phone without sound, which the simulator may not have: everything here starts, and goes on until it is stopped. */
private class Mute : Gear, Session {
    val log = mutableListOf<String>()
    /** Whether the phone allows sound now. */
    var allowed = true
    override fun play() = log.add("play") && allowed
    override fun carry() = log.add("carry") && allowed
    override fun record() = log.add("record")
    override fun rest() { log += "rest" }

    class Tape : app.guftagu.Tape {
        override var running = false
        override val at = 1.0
        override fun start(): Boolean { running = true; return true }
        override fun stop() { running = false }
    }
    class Ears : app.guftagu.Ears {
        var open = false
        lateinit var news: (String?, Boolean, NSError?) -> Unit
        override fun open(news: (text: String?, over: Boolean, error: NSError?) -> Unit): String? { open = true; this.news = news; return null }
        override fun close() { open = false }
        override fun cancel() { open = false }
    }
    /** The last of each that was asked for. */
    lateinit var tape: Tape
    lateinit var ears: Ears
    override val languages = listOf("ur-IN")
    override fun player(path: String, from: Float, slow: Boolean, end: (Boolean) -> Unit) = Tape().also { tape = it }
    override fun recorder(path: String) = Tape().also { tape = it }
    override fun ears(language: String) = Ears().also { ears = it }
}

/** Starts the first line at once, without a sound, and queues later ones as AVSpeechSynthesizer does until stopped. */
private class MuteVoice : AVSpeechSynthesizer() {
    var loud = false
    override fun speakUtterance(utterance: AVSpeechUtterance) {
        val first = !loud
        loud = true
        if (first) delegate?.speechSynthesizer(this, didStartSpeechUtterance = utterance)
    }
    override fun stopSpeakingAtBoundary(boundary: AVSpeechBoundary): Boolean { loud = false; return true }
}

private fun post(type: ULong) = NSNotificationCenter.defaultCenter.postNotificationName(AVAudioSessionInterruptionNotification, null, mapOf<Any?, Any?>(AVAudioSessionInterruptionTypeKey to NSNumber(unsignedLong = type)))

class PhoneSoundTest {
    private val folder = NSTemporaryDirectory() + "sound-" + NSUUID().UUIDString
    private fun notes(mic: Boolean) = VoiceNote(Answers(mic, true), "$folder/cache", "$folder/mine")
    private fun put(path: String, text: String) {
        NSFileManager.defaultManager.createDirectoryAtPath(path.substringBeforeLast('/'), true, null, null)
        assertTrue(NSString.create(string = text).writeToFile(path, true, NSUTF8StringEncoding, null))
    }
    private fun read(path: String) = NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null)
    @AfterTest fun clean() { NSFileManager.defaultManager.removeItemAtPath(folder, null) }

    @Test fun aRefusedMicrophoneExplainsItselfAndBlocksNothingElse() {
        val l = Listener(Answers(mic = false, speech = true))
        l.start { fail("Nothing was heard") }
        assertEquals(Trouble.MICROPHONE, l.problem); assertFalse(l.listening)
        l.problem = null
        l.withMic { fail("It wasn't allowed") }
        assertEquals(Trouble.MICROPHONE, l.problem)

        val v = notes(mic = false)
        assertFalse(v.record("say")); assertFalse(v.recording); assertFalse(v.stopRecording())
        // What was recorded before can still be kept and found.
        put(v.path("say"), "voice")
        assertTrue(v.keep("say", "tell/1")); assertTrue(v.has("tell/1"))
    }

    @Test fun refusingSpeechRecognitionLeavesTheMicrophone() {
        val l = Listener(Answers(mic = true, speech = false))
        l.start { fail("Nothing was heard") }
        assertEquals(Trouble.SPEECH, l.problem); assertFalse(l.listening)
        var asked = false
        l.withMic { asked = true }
        assertTrue(asked)
    }

    // One app's worth of sound, on a phone that has none.
    private val phone = Mute()
    private val turns = Turns(phone).heedCalls()
    private val voice = MuteVoice()
    private val speaker = Speaker({ listOf(PhoneVoice("lekha", "hi-IN", man = false, quality = 1)) }, voice, turns) { "hi" }
    private val clips = ClipPlayer(phone, turns)
    private val listener = Listener(Answers(mic = true, speech = true), phone, turns)
    private val note = VoiceNote(Answers(mic = true, speech = true), "$folder/cache", "$folder/mine", phone, turns)
    private val line = Line("سلام", "सलाम", "salaam", "hello")
    private val clip = Clip("a", 1, "", "", "", 30f, emptyList(), emptyList(), emptyList(), emptyList(), file = "a.ogg")
    /** News from the voice comes by way of the main thread's queue. */
    private fun settle() = NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.1))

    /** An ended interruption stops nothing, and one that begins does. */
    private fun call(active: () -> Boolean) {
        assertTrue(active(), "started")
        post(AVAudioSessionInterruptionTypeEnded); assertTrue(active(), "goes on")
        post(AVAudioSessionInterruptionTypeBegan); assertFalse(active(), "stopped by the call")
    }

    @Test fun aCallStopsTheReadingVoice() {
        speaker.say(line); settle()
        call { speaker.playing == 0 }
        assertFalse(voice.loud)
    }
    @Test fun aCallStopsWhatIsReadForTheShelf() {
        val steps = mutableListOf<Int>()
        assertTrue(speaker.read(listOf(line, line), { steps += it }) { fail("It didn't end") }); settle()
        assertEquals(listOf(0), steps); call { speaker.reading }
        assertFalse(voice.loud)
        assertTrue(note.record("say")); assertFalse(speaker.read(listOf(line)) {}); assertTrue(note.recording)
    }
    @Test fun aCallStopsARecordingThatPlays() { clips.play(clip); call { clips.playing }; assertFalse(phone.tape.running) }
    @Test fun aCallStopsTheLearnersOwnRecording() { note.play("say"); call { note.playing == "say" }; assertFalse(phone.tape.running) }
    @Test fun aCallStopsRecording() { assertTrue(note.record("say")); call { note.recording }; assertFalse(phone.tape.running); assertFalse(turns.recording) }
    @Test fun aCallStopsListening() { listener.start { fail("Nothing was heard") }; call { listener.listening }; assertFalse(phone.ears.open); assertNull(listener.problem) }

    @Test fun nothingPlaysOverARecording() {
        assertTrue(note.record("say")); val tape = phone.tape
        speaker.say(line); settle(); clips.play(clip)
        var told = false
        speaker.teach(line) { told = true }
        assertTrue(told, "a lesson doesn't wait for what can't be said")
        assertFalse(voice.loud); assertFalse(speaker.silent); assertFalse(clips.playing); assertFalse(clips.failed)
        assertTrue(note.recording); assertTrue(tape.running)
        assertEquals(listOf("record"), phone.log)
        assertTrue(note.stopRecording())
        speaker.say(line); assertTrue(voice.loud)
    }

    @Test fun playingEndsListening() {
        val ways = listOf<() -> Unit>({ speaker.say(line) }, { clips.play(clip) }, { note.play("say") })
        for (play in ways) {
            listener.start { fail("Nothing was heard") }; assertTrue(listener.listening)
            play()
            assertFalse(listener.listening); assertFalse(phone.ears.open)
            // The microphone was let go before playing, not after, which would cut the sound off.
            assertEquals(listOf("record", "rest", "play"), phone.log.takeLast(3))
            listener.cancel(); assertEquals("play", phone.log.last())
        }
    }

    @Test fun openingTheMicrophoneStopsWhatPlays() {
        val ways = listOf<() -> Unit>({ listener.start { fail("Nothing was heard") } }, { assertTrue(note.record("say")) })
        for (open in ways) {
            speaker.say(line); settle(); clips.play(clip); val tape = phone.tape
            assertEquals(0, speaker.playing); assertTrue(clips.playing)
            open()
            assertEquals(-1, speaker.playing); assertFalse(voice.loud); assertFalse(clips.playing); assertFalse(tape.running)
            listener.cancel(); note.stop()
            note.play("say"); assertEquals("say", note.playing)
            open(); assertNull(note.playing)
            listener.cancel(); note.stop()
        }
    }

    @Test fun whatWasHeardStillComesWhilePlaying() {
        var heard = ""
        listener.start { heard = it }
        phone.ears.news("सलाम", false, null); listener.stop()
        assertFalse(phone.ears.open); assertEquals("rest", phone.log.last())
        clips.play(clip); assertTrue(listener.listening)
        phone.ears.news("सलाम जी", true, null)
        assertEquals("सलाम जी", heard); assertFalse(listener.listening)
        assertTrue(clips.playing); assertEquals("play", phone.log.last())
    }

    @Test fun recordingsAreKeptReplacedAndTidied() {
        val v = notes(mic = true)
        assertFalse(v.keep("say", "tell/1"))
        put(v.path("say"), "first"); assertTrue(v.keep("say", "tell/1", copy = true)); assertTrue(v.has("say"))
        put(v.path("say"), "second"); assertTrue(v.keep("say", "tell/1")); assertFalse(v.has("say"))
        assertEquals("second", read(v.path("tell/1")))
        put(v.path("say"), "third"); assertTrue(v.keep("say", "words/2"))
        v.tidy(setOf("words/2"))
        assertFalse(v.has("tell/1")); assertTrue(v.has("words/2"))
        v.delete("words/2"); assertFalse(v.has("words/2"))
    }

    @Test fun onlyACarriedRecordingAsksToPlayOnWithTheLockedPhone() {
        clips.play(clip); assertEquals("play", phone.log.last())
        clips.carried = { it == clip }
        clips.play(clip); assertEquals("carry", phone.log.last()); assertFalse(clips.refused)
    }

    @Test fun aPhoneThatWontAllowSoundIsToldApartFromABadRecording() {
        phone.allowed = false
        clips.play(clip); assertTrue(clips.refused); assertTrue(clips.failed); assertFalse(clips.playing)
        phone.allowed = true
        clips.play(clip); assertFalse(clips.refused); assertFalse(clips.failed); assertTrue(clips.playing)
        assertTrue(note.record("say"))
        clips.play(clip); assertTrue(clips.refused); assertFalse(clips.failed)
    }

    @Test fun aMissingRecordingSaysSo() {
        val v = notes(mic = true)
        v.play("say"); assertEquals("say", v.failed); assertNull(v.playing)
        val c = ClipPlayer()
        c.play(Clip("gone", 1, "", "", "", 3f, emptyList(), emptyList(), emptyList(), emptyList(), file = "$folder/gone.ogg"))
        assertTrue(c.failed); assertFalse(c.playing)
    }
}
