package app.guftagu

import kotlin.test.*

class CarryTest {
    private val log = mutableListOf<String>()
    /** Whether the phone allows sound now. It doesn't during a call, say. */
    private var allowed = true
    private val turns = Turns(object : Session {
        override fun play() = log.add("quiet") && allowed
        override fun carry() = log.add("locked") && allowed
        override fun leave() { log += "leave" }
        override fun record() = log.add("record")
        override fun rest() { log += "rest" }
    })

    private class Screen : Outside {
        var hear: ((Signal) -> Unit)? = null
        var shown: Showing? = null
        var opened = 0
        override fun open(hear: (Signal) -> Unit) { this.hear = hear; opened++ }
        override fun show(now: Showing) { shown = now }
        override fun close() { hear = null; shown = null }
    }
    private val screen = Screen()
    private var urduOnly = false
    private var devanagari = false
    private val carrier = Carrier(screen, turns) { Tongue(Words("Your listening shelf|میری شیلف|मेरी शेल्फ़"), urduOnly, devanagari) }

    /** Asks for the sound as ClipPlayer does. */
    private inner class Player : Playing {
        override var playing = false; override var position = 0f; override var failed = false; override var onFail: () -> Unit = {}; override var refused = false
        var what = ""; var end: () -> Unit = {}
        override fun on(clip: Clip) = clip.id == what
        override fun on(clip: Clip, from: Float) = on(clip)
        override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) { stop(); what = clip.id; position = from; end = onEnd; refused = !turns.play(carrier.carries(clip)); playing = !refused; failed = refused }
        override fun stop() { playing = false }
    }
    private val player = Player()
    private val run = ShelfRun(player) {}
    private fun clip(id: String) = Clip(id, 1, "Cooking", "Lucknow", "Man", 60f, emptyList(), emptyList(), emptyList(), emptyList(), name = Line("$id ur", "$id hi", "", "$id en"))
    private val mix = listOf(clip("a"), clip("b"), clip("c"))
    private fun start() { carrier.carry(run); run.start(mix) }
    private fun hear(what: Signal) = assertNotNull(screen.hear, "nothing listens")(what)

    @Test fun onlyTheShelfPlaysOnWithTheLockedPhone() {
        player.play(mix[0]); assertEquals("quiet", log.last(), "before the shelf")
        start(); assertEquals("locked", log.last())
        // Something else speaks.
        run.pause(); turns.play(); assertEquals("quiet", log.last())
        run.play(); assertEquals("locked", log.last())
        run.stop(); assertEquals("leave", log.last())
        player.play(mix[0]); assertEquals("quiet", log.last(), "after the shelf")
    }

    @Test fun theMicrophoneTakesOver() {
        start(); val mic = turns.join { }; turns.record(mic)
        log.clear(); run.stop(); assertEquals(emptyList(), log, "leaving would cut the microphone off")
    }

    @Test fun nothingIsLetGoBetweenRecordings() {
        start(); log.clear(); player.playing = false; player.end()
        assertEquals("b", player.what); assertEquals(listOf("locked"), log)
    }

    @Test fun theLockScreenShowsAndWorksTheShelf() {
        start()
        assertEquals(Showing("a en", "Your listening shelf", 60f, 0f, true), screen.shown)
        player.position = 20f; hear(Signal.PAUSE); assertFalse(run.on); assertEquals(Showing("a en", "Your listening shelf", 60f, 18f, false), screen.shown)
        hear(Signal.PLAY); assertTrue(run.on)
        hear(Signal.TOGGLE); assertFalse(run.on); hear(Signal.TOGGLE); assertTrue(run.on)
        hear(Signal.NEXT); assertEquals("b en", screen.shown!!.title)
        hear(Signal.BACK); assertEquals("a en", screen.shown!!.title)
        urduOnly = true; hear(Signal.PAUSE); assertEquals("a ur" to "میری شیلف", screen.shown!!.run { title to artist })
        devanagari = true; hear(Signal.PLAY); assertEquals("a hi" to "मेरी शेल्फ़", screen.shown!!.run { title to artist })
        assertEquals(1, screen.opened)
    }

    @Test fun itLetsGoWhenTheShelfStopsOrEnds() {
        start(); run.stop(); assertNull(screen.hear); assertNull(screen.shown)
        start(); assertNotNull(screen.hear); run.go(mix.size); assertTrue(run.over); assertNull(screen.hear); assertEquals("leave", log.last())
        carrier.carry(run); run.play(); assertEquals("a", player.what); assertNotNull(screen.shown)
    }

    @Test fun newScreensTakeTheShelfOver() {
        start(); val other = ShelfRun(Player()) {}; carrier.carry(other)
        assertFalse(run.on); assertNull(screen.shown)
        other.start(mix); assertEquals("a en", screen.shown!!.title)
    }

    @Test fun unpluggedHeadphonesPauseIt() {
        start(); hear(Signal.UNPLUGGED); assertFalse(run.on)
        hear(Signal.CALL_OVER_CARRY_ON); assertFalse(run.on)
    }

    @Test fun itCarriesOnAfterACallOnlyIfItWasPlayingAndThePhoneSaysSo() {
        start(); hear(Signal.CALL); assertFalse(run.on); hear(Signal.CALL); hear(Signal.CALL_OVER_CARRY_ON); assertTrue(run.on)
        hear(Signal.CALL); hear(Signal.CALL_OVER); assertFalse(run.on); hear(Signal.CALL_OVER_CARRY_ON); assertFalse(run.on, "that call is over")
        hear(Signal.CALL); hear(Signal.CALL_OVER_CARRY_ON); assertFalse(run.on, "it was paused already")
        hear(Signal.PLAY); hear(Signal.CALL); hear(Signal.PAUSE); hear(Signal.CALL_OVER_CARRY_ON); assertFalse(run.on, "the learner paused it meanwhile")
        hear(Signal.PLAY); hear(Signal.CALL); hear(Signal.UNPLUGGED); hear(Signal.CALL_OVER_CARRY_ON); assertFalse(run.on)
    }

    /** The shelf is paused at [title], [at] seconds in, and still looked after. */
    private fun waits(title: String, at: Float) {
        assertFalse(run.on); assertFalse(run.over); assertNotNull(screen.hear, "nothing listens")
        assertEquals(Showing(title, "Your listening shelf", 60f, at, false), screen.shown)
    }

    @Test fun aPhoneThatWontAllowSoundAfterACallLeavesTheShelfWaiting() {
        start(); player.position = 20f; hear(Signal.CALL)
        allowed = false; hear(Signal.CALL_OVER_CARRY_ON); waits("a en", 18f)
        allowed = true; hear(Signal.PLAY); assertTrue(run.on); assertEquals("a" to 18f, player.what to player.position)
    }

    @Test fun aPhoneThatWontAllowSoundToALockScreenButtonLeavesTheShelfWaiting() {
        start(); player.position = 20f; hear(Signal.PAUSE); allowed = false
        hear(Signal.PLAY); waits("a en", 18f)
        hear(Signal.TOGGLE); waits("a en", 18f)
        hear(Signal.NEXT); waits("b en", 0f)
        hear(Signal.BACK); waits("a en", 0f)
        allowed = true; hear(Signal.TOGGLE); assertTrue(run.on)
    }

    @Test fun aPhoneThatWontAllowTheNextRecordingLeavesTheShelfWaiting() {
        start(); allowed = false; player.playing = false; player.end(); waits("b en", 0f)
    }

    @Test fun aShelfStartedWhileThePhoneWontAllowSoundWaitsAtTheFirst() {
        allowed = false; start(); waits("a en", 0f)
        allowed = true; hear(Signal.PLAY); assertTrue(run.on); assertEquals("a", player.what)
    }

    @Test fun leavingTheAppStopsAllButAShelfThatIsOn() {
        fun left(): List<String> { val out = mutableListOf<String>(); carrier.leftApp({ out += "others" }) { out += "recordings" }; return out }
        assertEquals(listOf("others", "recordings"), left())
        start(); assertEquals(listOf("others"), left())
        run.pause(); assertEquals(listOf("others", "recordings"), left())
        run.stop(); assertEquals(listOf("others", "recordings"), left())
    }
}
