package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** How a check went: how many questions were [right] of those [asked], whether the words were needed only a [little], and whether the story was [told] back, if that was asked. */
internal data class Checked(val right: Int, val asked: Int, val little: Boolean = true, val told: Boolean = true) {
    val followed: Boolean get() = LevelCheck.passed(right, asked) && little
    val passed: Boolean get() = followed && told
}

/** The short check before moving up from [level]. */
@Composable fun LevelCheckScreen(env: Env, level: Int) {
    val s = env.store
    val next = Phase.of(level + 1)
    var result by remember { mutableStateOf<Checked?>(null) }
    val r = result
    if (r == null) { Check(env, level, "Level check") { result = it }; return }
    Page("Level check", env, progress = 1f, bottom = {
        Primary(if (r.passed) "Move up" else "Back to today") {
            if (r.passed) PhaseEngine.moveUp(s, next.number) else PhaseEngine.snooze(s, next.number)
            env.back()
        }
    }) {
        Text(tr("%d of %d right", r.right, r.asked), style = MaterialTheme.typography.headlineMedium)
        if (r.passed) {
            Text(tr("You're ready for Level %d: %s", next.number, tr(next.title)), style = MaterialTheme.typography.titleMedium)
            Quiet(next.summary)
        } else Text(tr(when {
            r.followed -> "You followed it, but telling it back is still hard. Tell a few stories back, and try again in a week."
            !r.little -> "You needed the words for much of it. Keep listening, and try again in a week."
            else -> "Not yet. Keep listening, and try again in a week."
        }), style = MaterialTheme.typography.titleMedium)
    }
}

/** What is asked on leaving [level], for the check on the way up and for placing a newcomer alike. [most] is how many pictures to ask for, and [skip] a way out to show at the bottom. */
@Composable internal fun Check(env: Env, level: Int, title: String, progress: Float = 0f, most: Int = LevelCheck.ROUNDS, skip: @Composable () -> Unit = {}, done: (Checked) -> Unit) {
    val s = env.store
    // Settled when the check opens, so that moving up doesn't change it.
    val signs = remember { LevelCheck.signs(level, LevelCheck.tells(s.settings)) }
    if (Sign.STORY in signs || Sign.SPEAKERS in signs) {
        val clip = remember { LevelCheck.clip(env.content, env.library, s, level)?.also { LevelCheck.used(s, it) } }
        if (clip != null) FollowIt(env, clip, LevelCheck.clarifies(level), Sign.RETELL in signs, title, progress, skip, done)
        else LaunchedEffect(Unit) { done(Checked(0, 0)) }
    } else {
        val speaks = env.speaker.available && env.speaker.voice != Voice.NONE && !env.speaker.silent
        val rounds = remember { LevelCheck.rounds(env.content, level, speaks, Random(s.day())).take(most) }
        PointToIt(env, rounds, title, progress, skip, done)
    }
}

/** Hear something and tap its picture, [rounds] times. */
@Composable private fun PointToIt(env: Env, rounds: List<LevelCheck.Round>, title: String, progress: Float, skip: @Composable () -> Unit, done: (Checked) -> Unit) {
    var at by remember { mutableIntStateOf(0) }
    var right by remember { mutableIntStateOf(0) }
    var pick by remember(at) { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) { onDispose { env.clips.stop(); env.speaker.stop() } }
    val round = rounds.getOrNull(at)
    if (round == null) { LaunchedEffect(Unit) { done(Checked(right, rounds.size)) }; return }

    round.word?.let { w -> LaunchedEffect(at) { env.speaker.say(w) } }
    Page(title, env, progress = progress + (1 - progress) * at / rounds.size, bottom = {
        if (pick != null) Primary("Next") { env.clips.stop(); env.speaker.stop(); at++ }
        skip()
    }) {
        Text(tr("Hear it, then tap the picture."), style = MaterialTheme.typography.titleLarge)
        val clip = round.clip
        if (clip != null) PlayBar(env, clip, round.from, round.to, "Hear it again", alone = false)
        else round.word?.let { w ->
            FilledTonalButton({ env.speaker.say(w) }, Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Hear it again"))
            }
        }
        round.pictures.chunked(2).forEachIndexed { row, two ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                two.forEachIndexed { i, pic ->
                    val answer = pic == round.answer
                    val mine = pick == pic
                    val label = tr("Picture %d", row * 2 + i + 1)
                    Surface(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(18.dp))
                            .clickable(enabled = pick == null) { pick = pic; if (answer) right++ }.semantics { contentDescription = label },
                        RoundedCornerShape(18.dp),
                        border = if (pick != null && answer) BorderStroke(5.dp, MaterialTheme.colorScheme.secondary) else null,
                    ) {
                        Box {
                            // A book's page is a photograph among the assets; a word has a drawing.
                            if (pic.endsWith(".jpg")) Photo(env, pic, Modifier.fillMaxSize()) else Picture(env, pic, Modifier.fillMaxSize())
                            if (pick != null && (answer || mine)) Surface(
                                Modifier.align(Alignment.TopEnd).padding(10.dp), RoundedCornerShape(50),
                                if (answer) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                            ) { Icon(if (answer) Icons.Filled.Check else Icons.Filled.Close, tr(if (answer) "Correct" else "Not this one"), Modifier.padding(6.dp)) }
                        }
                    }
                }
                if (two.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private enum class Step { HEAR, CLARIFY, AGAIN, ASK, TELL, TICK }

/** Where the learner's telling is recorded. It is gone when they leave the page. */
private const val TOLD = "check"

/** Follow [clip] by ear: whole, then over it a line at a time if it [clarifies], whole again, and the questions. Then tell it back, if it [tells]. */
@Composable private fun FollowIt(env: Env, clip: Clip, clarifies: Boolean, tells: Boolean, title: String, progress: Float, skip: @Composable () -> Unit, done: (Checked) -> Unit) {
    val s = env.store; val v = env.voiceNote
    var step by remember { mutableStateOf(Step.HEAR) }
    var heard by remember { mutableStateOf(false) }
    val opened = remember { mutableStateListOf<Int>() }
    val answers = remember { mutableStateMapOf<Int, String>() }
    val told = remember { mutableStateListOf<Int>() }
    var since by remember { mutableLongStateOf(0L) }
    var mine by remember { mutableStateOf<Clip?>(null) }
    var failed by remember { mutableStateOf(false) }
    val hindi = remember { !(s.settings.showUr && !s.settings.showHi) }
    val roman = remember { s.settings.roman && !s.settings.readsHi && !s.settings.readsUr }
    // As on a recording's own page: one without written questions asks which lines were in it, without their punctuation.
    val questions = remember { clip.questions.map { it.options }.ifEmpty { heardLines(clip, env.packs.clips + env.content.clips).map { q -> q.map { it.one(roman, hindi).replace(Regex("[،۔؟!,।?.]"), "") } } } }
    val options = remember { questions.map { it.shuffled() } }
    fun result(back: Boolean) = Checked(questions.indices.count { answers[it] == questions[it][0] }, questions.size, LevelCheck.little(opened.size, clip.segments.size), back)
    fun go(to: Step) { env.clips.stop(); heard = false; step = to }
    fun stop() {
        val seconds = (now() - since) / 1000f; since = 0
        if (v.stopRecording()) mine = Clip("mine-check-${now()}", 0, "", "", "", seconds.coerceAtLeast(1f), emptyList(), emptyList(), emptyList(), emptyList(), file = v.path(TOLD)) else failed = true
    }
    DisposableEffect(Unit) { onDispose { env.clips.stop(); v.stop(); v.delete(TOLD) } }
    env.phone.StayAwake(since > 0)
    // Another app may take over the screen, which ends the recording.
    LaunchedEffect(v.recording) { if (since > 0 && !v.recording) stop() }

    // Each step begins at the top of its page.
    key(step) { Page(title, env, progress = progress + (1 - progress) * step.ordinal / Step.entries.size, bottom = {
        when (step) {
            Step.HEAR -> Primary(if (clarifies) "Go over it" else "Answer the questions", enabled = heard) { go(if (clarifies) Step.CLARIFY else Step.ASK) }
            Step.CLARIFY -> Primary("Hear it all again") { go(Step.AGAIN) }
            Step.AGAIN -> Primary("Answer the questions", enabled = heard) { go(Step.ASK) }
            Step.ASK -> Primary("Next", enabled = answers.size == questions.size) { if (tells && result(true).followed) go(Step.TELL) else done(result(true)) }
            Step.TELL -> if (since > 0) Primary("Stop", Icons.Filled.Stop) { stop() } else Primary("I've told it") { go(Step.TICK) }
            Step.TICK -> Primary("Next") { done(result(LevelCheck.toldBack(told.size, clip.segments.size))) }
        }
        skip()
    }) {
        when (step) {
            Step.HEAR, Step.AGAIN -> {
                Text(tr(clip.sub), style = MaterialTheme.typography.titleLarge)
                if (clip.roles.size > 1) Text(tr("Two people are talking to each other, not to you."), style = MaterialTheme.typography.bodyLarge)
                Text(tr(if (step == Step.AGAIN) "Once more, from start to end. Then come the questions." else if (clarifies) "Listen right through, without the words. After that you can go over it." else "Listen right through, without the words. The questions come straight after."), style = MaterialTheme.typography.bodyLarge)
                PlayBar(env, clip, slower = false) { heard = true }
            }
            Step.CLARIFY -> {
                Text(tr("One line at a time. Look at the words only where you lost the thread."), style = MaterialTheme.typography.titleMedium)
                clip.segments.forEachIndexed { i, line ->
                    PlayBar(env, clip, line.start, line.end, alone = false)
                    if (i in opened) SegmentText(env, clip, line, english = true)
                    else TextButton({ opened += i }) { Text(tr("Show me the words")) }
                }
            }
            Step.ASK -> questions.forEachIndexed { i, q ->
                Panel {
                    val written = clip.questions.getOrNull(i)
                    if (written != null) Scripts(written.line, s.settings, big = false, english = true)
                    else Text(tr("Which of these did you hear?"), style = MaterialTheme.typography.titleMedium)
                    options[i].forEach { o -> Choice(answers[i], o, q[0], urdu = written == null && !hindi && !roman) { answers[i] = o } }
                }
            }
            Step.TELL -> {
                Text(tr("Now tell it back, out loud, in your own words."), style = MaterialTheme.typography.titleLarge)
                Text(tr(clip.sub), style = MaterialTheme.typography.bodyLarge)
                Quiet("Record it if you'd like to hear yourself. The recording is deleted when you leave.")
                if (since == 0L) OutlinedButton({ env.withMic { env.clips.stop(); mine = null; v.delete(TOLD); failed = !v.record(TOLD); if (!failed) since = now() } }, Modifier.heightIn(min = 50.dp)) {
                    Icon(Icons.Filled.Mic, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Record"))
                }
                if (failed) Quiet("Nothing was recorded. Try again, and check that no other app is using the microphone.")
            }
            Step.TICK -> {
                Text(tr("Tick each part you told. If someone is with you, let them do it."), style = MaterialTheme.typography.titleLarge)
                mine?.let { PlayBar(env, it, label = "Hear yourself", slower = false) }
                clip.segments.forEachIndexed { i, line ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val part = tr("Part %d of %d", i + 1, clip.segments.size)
                        Checkbox(i in told, { on -> if (on) told += i else told -= i }, Modifier.semantics { contentDescription = part })
                        Box(Modifier.weight(1f)) { SegmentText(env, clip, line, english = true) }
                    }
                }
            }
        }
    } }
}
