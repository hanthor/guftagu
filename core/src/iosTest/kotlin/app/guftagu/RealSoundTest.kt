@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package app.guftagu

import kotlinx.cinterop.*
import platform.Foundation.*
import platform.posix.getenv
import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.*

/**
 * A built-in recording through the app's own player, with the simulator's real sound. A WAV made here is played the same way,
 * to tell a simulator without sound from a recording that is refused. A simulator is not a real iPhone.
 */
class RealSoundTest {
    private val folder = NSTemporaryDirectory() + "real-sound-" + NSUUID().UUIDString
    private val cinema by lazy {
        val voices = assertNotNull(getenv("VOICES")?.toKString(), "VOICES is not set, so no recording was tried. core/build.gradle.kts passes it as SIMCTL_CHILD_VOICES.")
        "$voices/cinema.ogg".also { assertTrue(NSFileManager.defaultManager.fileExistsAtPath(it), "No recording at $it") }
    }
    @AfterTest fun clean() {
        PhoneSession.leave()
        NSFileManager.defaultManager.removeItemAtPath(folder, null)
    }

    /** Three seconds of a quiet tone: mono 16-bit PCM. */
    private fun wav(): String {
        val rate = 24000
        val size = rate * 3 * 2
        val bytes = ByteArray(44 + size)
        fun put(at: Int, n: Int, count: Int = 4) = repeat(count) { bytes[at + it] = (n shr 8 * it).toByte() }
        fun name(at: Int, s: String) = s.encodeToByteArray().copyInto(bytes, at)
        name(0, "RIFF"); put(4, 36 + size); name(8, "WAVE")
        name(12, "fmt "); put(16, 16); put(20, 1, 2); put(22, 1, 2); put(24, rate); put(28, rate * 2); put(32, 2, 2); put(34, 16, 2)
        name(36, "data"); put(40, size)
        for (i in 0 until size / 2) put(44 + i * 2, (1000 * sin(2 * PI * 440 * i / rate)).toInt(), 2)
        NSFileManager.defaultManager.createDirectoryAtPath(folder, true, null, null)
        val path = "$folder/control.wav"
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        assertTrue(data.writeToFile(path, true), "The WAV control couldn't be written")
        return path
    }

    /** Plays the file for a moment. Gives the stage that failed, or null. */
    private fun problem(path: String, from: Float = 0f, slow: Boolean = false): String? {
        val tape = PhoneGear.player(path, from, slow) {} ?: return "no player made"
        try {
            if (!tape.start()) return "start() returned false"
            val first = tape.at
            if (first < from - 0.5 || first > from + 2) return "the position did not begin near $from s: it was $first s"
            var now = first
            // Up to five seconds, because CI machines are slow.
            repeat(50) {
                if (now > first + 0.2) return null
                NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.1))
                now = tape.at
            }
            return "the position did not move: from $first s to $now s"
        } finally {
            tape.stop()
        }
    }

    private fun plays(from: Float = 0f, slow: Boolean = false) {
        val session = PhoneSession.play()
        val control = problem(wav())?.let { "failed ($it)" } ?: "played"
        val failed = problem(cinema, from, slow) ?: return
        fail("cinema.ogg from $from s${if (slow) ", slowly" else ""}: $failed. WAV control: $control. Audio session allowed: $session.")
    }

    @Test fun theWavControlPlays() {
        val session = PhoneSession.play()
        problem(wav())?.let { fail("control.wav: $it. WAV control: failed. Audio session allowed: $session.") }
    }
    @Test fun aBuiltInRecordingPlaysFromTheStart() = plays()
    @Test fun aBuiltInRecordingPlaysFromTheMiddle() = plays(from = 23.55f)
    @Test fun aBuiltInRecordingPlaysSlowly() = plays(slow = true)
}
