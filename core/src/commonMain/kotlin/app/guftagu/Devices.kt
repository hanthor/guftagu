package app.guftagu

/** Reading lines aloud. What the screens need of a phone's voice; each phone has its own `Speaker`. */
interface Speaking {
    val voice: Voice
    /** Index in the list being read, or -1. */
    val playing: Int
    /** The word being spoken, where the phone says. */
    val at: Spot?
    /** True once the phone has claimed a voice and then failed to speak. */
    val silent: Boolean
    val available: Boolean
    /** Safe to rely on sound alone, with the text hidden. */
    val audible: Boolean
    fun connect()
    fun choose()
    /** With [after], waits for the teacher to finish; otherwise cuts in. */
    fun say(line: Line, slow: Boolean = false, after: Boolean = false)
    fun sayAll(lines: List<Line>, slow: Boolean = false, after: Boolean = false)
    /** An instruction from the teacher. [then] runs when it has been said, unless something else cuts in. */
    fun teach(line: Line, then: (() -> Unit)? = null)
    /** Whether [read] is reading, until it ends or anything stops it. */
    val reading: Boolean get() = false
    /**
     * Reads [lines] through for the listening shelf, which goes on with the phone locked. [step] gets the index of each line as it begins.
     * [over] gets true after the last, or false if the voice gives out, and nothing if it is stopped. Returns false, having done nothing, if the phone won't allow sound now.
     */
    fun read(lines: List<Line>, step: (Int) -> Unit = {}, over: (whole: Boolean) -> Unit): Boolean = false
    fun stop()
}

/** Speech recognition. */
interface Listening {
    val available: Boolean
    val listening: Boolean
    val problem: String?
    fun start(onHeard: (String) -> Unit)
    /** Stops listening; what was heard still comes. */
    fun stop()
    fun cancel()
}

/** Recording the learner's own voice and playing it back. A recording to be kept has a name with a slash. */
interface Recording {
    val recording: Boolean
    val playing: String?
    /** The last recording that couldn't be played. */
    val failed: String?
    fun has(name: String): Boolean
    fun path(name: String): String
    /** Keeps the recording [from] as [to], in place of any before it. With [copy] the first stays too. False if there was nothing to keep. */
    fun keep(from: String, to: String, copy: Boolean = false): Boolean
    /** Deletes every kept recording except [names], once a backup has replaced what they belonged to. */
    fun tidy(names: Set<String>)
    fun delete(name: String)
    fun record(name: String): Boolean
    /** Returns false if nothing usable was recorded. */
    fun stopRecording(): Boolean
    fun play(name: String)
    fun stop()
}

/** Playing all or part of a real recording. Times are in seconds. */
interface Playing {
    val playing: Boolean
    val position: Float
    val failed: Boolean
    /** Called when a recording gives out after it has started; [failed] is then set too. */
    var onFail: () -> Unit get() = {}; set(_) {}
    /** Whether the last [play] did nothing because the phone won't allow sound now, as in a call. The recording itself may be fine. */
    val refused: Boolean get() = false
    fun on(clip: Clip): Boolean
    /** Whether [clip] was last played from [from], for screens with several players. */
    fun on(clip: Clip, from: Float): Boolean
    /** The word of [seg] being said now, if its words are timed. */
    fun said(clip: Clip, seg: Segment): Spot? = if (playing && on(clip)) seg.wordAt(position)?.let { Spot(seg.line, seg.line.hi, it) } else null
    fun play(clip: Clip, from: Float = 0f, to: Float = clip.seconds, slow: Boolean = false, onEnd: () -> Unit = {})
    fun stop()
}
