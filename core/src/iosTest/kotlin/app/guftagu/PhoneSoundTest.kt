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

    @Test fun aPhoneCallStopsTheSound() {
        var stopped = 0
        Audio.onCall { stopped++ }
        fun post(type: ULong) = NSNotificationCenter.defaultCenter.postNotificationName(AVAudioSessionInterruptionNotification, null, mapOf<Any?, Any?>(AVAudioSessionInterruptionTypeKey to NSNumber(unsignedLong = type)))
        post(AVAudioSessionInterruptionTypeEnded); assertEquals(0, stopped)
        post(AVAudioSessionInterruptionTypeBegan); assertEquals(1, stopped)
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

    @Test fun aMissingRecordingSaysSo() {
        val v = notes(mic = true)
        v.play("say"); assertEquals("say", v.failed); assertNull(v.playing)
        val c = ClipPlayer()
        c.play(Clip("gone", 1, "", "", "", 3f, emptyList(), emptyList(), emptyList(), emptyList(), file = "$folder/gone.ogg"))
        assertTrue(c.failed); assertFalse(c.playing)
    }
}
