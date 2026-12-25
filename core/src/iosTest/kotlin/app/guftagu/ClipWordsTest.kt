package app.guftagu

import platform.Foundation.*
import kotlin.test.*

/** Plays without a sound, and is as far into the recording as the test says. */
private class Hand : Gear, Session {
    class Tape(private val from: Float) : app.guftagu.Tape {
        override var running = false
        override var at = 0.0
        override fun start(): Boolean { running = true; at = from.toDouble(); return true }
        override fun stop() { running = false }
    }
    lateinit var tape: Tape
    override fun play() = true
    override fun carry() = true
    override fun record() = true
    override fun rest() {}
    override val languages = emptyList<String>()
    override fun player(path: String, from: Float, slow: Boolean, end: (Boolean) -> Unit) = Tape(from).also { tape = it }
    override fun recorder(path: String): app.guftagu.Tape = fail("Nothing is recorded")
    override fun ears(language: String): Ears = fail("Nothing is heard")
}

/** The mark on the word being said, in a recording of the app's own with its own word times. */
class ClipWordsTest {
    private val hand = Hand()
    private val clips = ClipPlayer(hand, Turns(hand))
    // A line of several words, each said at its own moment before the line ends.
    private val timed = Content { testFiles.getValue(it) }.clips.firstNotNullOf { c ->
        c.segments.firstOrNull { s ->
            val t = Times.read(s.beats)
            t.size >= 4 && t.zipWithNext().all { (a, b) -> b > a } && t.last() + 0.1f < s.end - s.start && s.end < c.seconds
        }?.let { c to it }
    }
    private val line = timed.second
    // There is no app around a test to hold the recording, and the fake player reads none.
    private val clip = timed.first.copy(file = "clip.ogg")
    private val words = Regex("\\S+").findAll(line.line.hi).map { Spot(line.line, line.line.hi, it.range.first) }.toList()
    /** Just after word [i] begins. */
    private fun at(i: Int) = line.start + Times.read(line.beats)[i] + 0.01f
    /** The player looks at its place by way of the main thread's queue. */
    private fun moveTo(seconds: Float) {
        hand.tape.at = seconds.toDouble()
        NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.2))
    }

    @AfterTest fun stop() = clips.stop()

    @Test fun theMarkFollowsTheRecording() {
        clips.play(clip, from = line.start)
        words.forEachIndexed { i, word -> moveTo(at(i)); assertEquals(word, clips.said(clip, line), "word $i") }
        clips.stop()
        assertNull(clips.said(clip, line))
    }

    @Test fun theMarkFollowsAJump() {
        // Into the middle of the line, then back, and on again: each at once, without waiting for the player.
        for (i in listOf(2, 0, words.lastIndex)) {
            clips.play(clip, from = at(i))
            assertEquals(words[i], clips.said(clip, line), "word $i")
        }
        moveTo(at(1))
        assertEquals(words[1], clips.said(clip, line), "goes on from where the player is")
    }
}
