package app.guftagu

import kotlin.random.Random

/** A single beamed panel narration clip (ephemeral or saved directly to Personal recordings). */
data class PanelClip(
    val id: String,
    val stepId: String,
    val panelPath: String,
    val title: String,
    val speaker: String,
    val audioPath: String,
    val audioExt: String = "m4a",
    val seconds: Float,
    val script: String = "hi",
    val savedToLibrary: Boolean = false,
) {
    /** Converts to a privacy-isolated [Clip] so PlayBar and ClipPlayer play it directly. */
    fun toClip(): Clip {
        val safeId = if (isPrivateClipId(id)) id else "${PRIVATE_PREFIX}$id"
        val label = speaker.ifBlank { "Guide" }
        val cleanTitle = title.ifBlank { label }
        val dur = seconds.coerceAtLeast(1f)
        return Clip(
            id = safeId,
            step = 1,
            title = cleanTitle,
            sub = "From $label",
            who = label,
            seconds = dur,
            roles = emptyList(),
            segments = listOf(Segment(0f, dur, -1, Line(cleanTitle, cleanTitle, cleanTitle, ""))),
            questions = emptyList(),
            vocab = emptyList(),
            file = audioPath,
            fromHindi = script == "hi",
            name = Line(cleanTitle, cleanTitle, cleanTitle, cleanTitle),
            private = true,
            source = StorySource.NURTURER.wire,
        )
    }

    /** Promotes an ephemeral panel clip into a first-class [PrivateStory] for Personal recordings. */
    fun toPrivateStory(nowMs: Long, randHex: String): PrivateStory {
        val label = speaker.ifBlank { "Guide" }
        val cleanTitle = title.ifBlank { label }
        val dur = seconds.coerceAtLeast(1f)
        return PrivateStory(
            id = PrivateStory.newId(nowMs, randHex),
            title = cleanTitle,
            speaker = label,
            source = StorySource.NURTURER,
            audioFile = audioPath,
            audioExt = audioExt.ifBlank { "m4a" },
            seconds = dur,
            createdAt = nowMs,
            script = script,
            segments = listOf(
                StoryDraftSegment(
                    start = 0f,
                    end = dur,
                    ur = if (script == "ur") cleanTitle else "",
                    hi = if (script == "hi") cleanTitle else "",
                    ro = if (script == "ro") cleanTitle else "",
                )
            ),
            sent = true,
        )
    }
}

/** Synchronized state for a live two-phone split-role [Together] session. */
data class PairedSessionState(
    val sessionId: String,
    val localRole: String,
    val mode: String,
    val tale: String,
    val none: Boolean,
    val listenOnly: Boolean,
    val together: Together,
    val learnerTap: String? = null,
    val panelAudio: Map<String, PanelClip> = emptyMap(),
    val ended: Boolean = false,
    val endReason: String = "",
    /** The new words marked in the pictures so far. */
    val marks: List<WordMark> = emptyList(),
    /** The small talk going on before the first step, if any. */
    val small: PairProtocol.ControlFrame.SmallAsk? = null,
    /** What turns the wording of the steps, as the session began with it. */
    val seed: Int = 0,
) {
    val step: TogetherStep? get() = together.step
    val stepIndex: Int get() = together.done
    val isComplete: Boolean get() = together.step == null
    val learnerTapCorrect: Boolean?
        get() = if (learnerTap == null || step == null) null else learnerTap == step?.picture
}

/** Pure deterministic dual-session sync state machine shared by both Nurturer and Learner phones. */
object PairedSession {
    private val THING_IDS = Together.THINGS.map { it.first }.toSet()
    private val COMMAND_IDS = Together.COMMANDS.map { it.first }.toSet()
    private val STRIP_IDS = Together.STRIPS.map { it.id }.toSet()
    private val TALE_IDS = Together.TALES.map { it.first }.toSet()
    private const val POINT_COUNT = 5
    private const val COMMAND_COUNT = 4

    /** Deterministic pick of 5 things + 4 commands when starting without the learner's Store. */
    fun defaultChosen(seed: Int): List<String> {
        val luck = Random(seed)
        return Together.THINGS.shuffled(luck).take(POINT_COUNT).map { it.first } +
            Together.COMMANDS.shuffled(luck).take(COMMAND_COUNT).map { it.first }
    }

    /** Reconstructs the exact same [Together] queue and 4-picture grids on both phones. */
    fun buildTogether(
        mode: String,
        tale: String,
        chosen: List<String>,
        seed: Int,
        none: Boolean,
        listenOnly: Boolean,
        say: List<String> = emptyList(),
    ): Together = when (mode) {
        "strip" -> {
            val stripId = if (tale in STRIP_IDS) tale else Together.STRIPS.first().id
            Together.situation(stripId, listenOnly = listenOnly)
        }
        "story" -> {
            val taleId = if (tale in TALE_IDS) tale else Together.TALES.first().first
            Together.story(taleId)
        }
        else -> {
            val validChosen = if (
                chosen.size >= POINT_COUNT + 1 &&
                chosen.take(POINT_COUNT).all { it in THING_IDS } &&
                chosen.drop(POINT_COUNT).all { it in COMMAND_IDS }
            ) chosen else defaultChosen(seed)
            Together.plan(validChosen, seed, none = none, listenOnly = listenOnly, say = say)
        }
    }

    fun start(frame: PairProtocol.ControlFrame.SessionStart, localRole: String): PairedSessionState {
        val normalizedMode = when (frame.mode) {
            "strip", "story" -> frame.mode
            else -> "point"
        }
        val cleanTale = when (normalizedMode) {
            "strip" -> if (frame.tale in STRIP_IDS) frame.tale else Together.STRIPS.first().id
            "story" -> if (frame.tale in TALE_IDS) frame.tale else Together.TALES.first().first
            else -> ""
        }
        val together = buildTogether(
            mode = normalizedMode,
            tale = cleanTale,
            chosen = frame.chosen,
            seed = frame.seed,
            none = frame.none,
            listenOnly = frame.listenOnly,
            say = frame.say,
        )
        return PairedSessionState(
            sessionId = frame.sessionId,
            localRole = localRole,
            mode = normalizedMode,
            tale = cleanTale,
            none = frame.none,
            listenOnly = frame.listenOnly,
            together = together,
            seed = frame.seed,
        )
    }

    fun apply(state: PairedSessionState, frame: PairProtocol.ControlFrame): PairedSessionState = when (frame) {
        is PairProtocol.ControlFrame.StepAdvance -> {
            if (frame.sessionId != state.sessionId || state.ended || frame.stepIndex != state.together.done) state
            else state.copy(together = state.together.tap(frame.known), learnerTap = null, small = null)
        }
        is PairProtocol.ControlFrame.LearnerTap -> {
            val curStep = state.together.step
            if (
                frame.sessionId != state.sessionId ||
                state.ended ||
                frame.stepIndex != state.together.done ||
                curStep?.part != Doing.POINT ||
                frame.pictureId !in curStep.among
            ) state
            else state.copy(learnerTap = frame.pictureId)
        }
        is PairProtocol.ControlFrame.SmallAsk -> {
            // Only to open with. A question this version doesn't know is left to the learner to ask.
            if (frame.sessionId != state.sessionId || state.ended || state.stepIndex > 0) state
            else state.copy(small = frame.takeIf { SmallTalk.question(it.ask) != null || it.ask == AfterChat.ASK || When.Opening.of(it.ask) != null })
        }
        is PairProtocol.ControlFrame.SayWords -> {
            // Only until the naming would begin, so that both phones still have the same steps before them.
            if (frame.sessionId != state.sessionId || state.ended || state.mode != "point" || state.listenOnly || state.step?.part !in setOf(Doing.MEET, Doing.POINT, Doing.DO)) state
            else state.copy(together = state.together.saying(frame.say, state.seed))
        }
        is PairProtocol.ControlFrame.Tried -> {
            val rung = Rung.entries.find { "${it.mark}" == frame.rung }
            // The number keeps a try that comes twice from counting twice.
            if (rung == null || frame.sessionId != state.sessionId || state.ended || frame.stepIndex != state.stepIndex || frame.number != state.together.tries.rungs.size) state
            else state.copy(together = state.together.tried(rung))
        }
        is PairProtocol.ControlFrame.WordMarks -> {
            // Only while a picture is being talked about. After that the helper records them, and a number must stay with its word.
            if (frame.sessionId != state.sessionId || state.ended || state.step?.part != Doing.SEE) state
            else { val pages = NewWords.pages(state.step!!.pages.first()); state.copy(marks = NewWords.read(frame.marks).filter { it.page in pages }) }
        }
        is PairProtocol.ControlFrame.SessionEnd -> {
            if (frame.sessionId != state.sessionId) state
            else state.copy(ended = true, endReason = frame.reason)
        }
        else -> state
    }

    fun withPanelAudio(state: PairedSessionState, clip: PanelClip): PairedSessionState =
        state.copy(panelAudio = state.panelAudio + (clip.stepId to clip))

    fun markPanelSaved(state: PairedSessionState, stepId: String, savedId: String): PairedSessionState {
        val cur = state.panelAudio[stepId] ?: return state
        return state.copy(panelAudio = state.panelAudio + (stepId to cur.copy(id = savedId, savedToLibrary = true)))
    }
}
