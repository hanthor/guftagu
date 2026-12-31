package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** The short check before moving up from [level]. */
@Composable fun LevelCheckScreen(env: Env, level: Int) {
    val s = env.store
    val next = Phase.of(level + 1)
    val speaks = env.speaker.available && env.speaker.voice != Voice.NONE && !env.speaker.silent
    // Settled when the screen opens, so that moving up doesn't change the questions.
    val rounds = remember { LevelCheck.rounds(env.content, level, speaks, Random(s.day())) }
    var at by remember { mutableIntStateOf(0) }
    var right by remember { mutableIntStateOf(0) }
    var pick by remember(at) { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) { onDispose { env.clips.stop(); env.speaker.stop() } }

    val round = rounds.getOrNull(at)
    if (round == null) {
        val passed = LevelCheck.passed(right, rounds.size)
        Page("Level check", env, progress = 1f, bottom = {
            Primary(if (passed) "Move up" else "Back to today") {
                if (passed) PhaseEngine.moveUp(s, next.number) else PhaseEngine.snooze(s, next.number)
                env.back()
            }
        }) {
            Text(tr("%d of %d right", right, rounds.size), style = MaterialTheme.typography.headlineMedium)
            if (passed) {
                Text(tr("You're ready for Level %d: %s", next.number, tr(next.title)), style = MaterialTheme.typography.titleMedium)
                Quiet(next.summary)
            } else Text(tr("Not yet. Keep listening, and try again in a week."), style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    round.word?.let { w -> LaunchedEffect(at) { env.speaker.say(w) } }
    Page("Level check", env, progress = at / rounds.size.toFloat(), bottom = {
        if (pick != null) Primary("Next") { env.clips.stop(); env.speaker.stop(); at++ }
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
