package app.guftagu

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

private const val CHAI = "Make chai"
private val PARTS = listOf(
    Triple("do", "Do it as you're told", "Listen and do each step, in the kitchen or with your hands in the air."),
    Triple("say", "Say it as you do it", "Now you're the one talking: say what you're doing."),
    Triple("teach", "Teach somebody who gets it wrong", "A younger cousin is making it. Put him right before the tea is ruined."),
)

@Composable fun MakeEntry(env: Env, open: (String) -> Unit) =
    Entry(CHAI, null, tr("Do it as you're told, say it as you do it, then teach somebody"), PARTS.all { "chai:${it.first}" in env.store.finished }) { open("chai") }

/** What there is to make, and the three rounds. */
@Composable fun MakeScreen(env: Env, open: (String) -> Unit) = Page(CHAI, env) {
    val m = env.content.make
    Panel { Scripts(m.title, env.settings); Listen(env, m.title) }
    Text(tr("You'll need"), style = MaterialTheme.typography.titleMedium)
    Panel { Scripts(m.needs, env.settings, big = false); Listen(env, m.needs) }
    PARTS.forEach { (id, title, sub) -> Entry(title, null, tr(sub), "chai:$id" in env.store.finished) { open("chai:$id") } }
    Quiet("The three get harder. You can do one a day.")
}

/** One round. The words stay hidden until asked for, unless the phone has no voice to say them. */
@Composable fun MakePart(env: Env, part: String) {
    val s = env.store; val m = env.content.make; val talk = env.speaker
    val total = if (part == "teach") m.slips.size else m.steps.size
    var at by rememberSaveable { mutableIntStateOf(0) }
    var shown by rememberSaveable(at) { mutableStateOf(false) }
    val end = at >= total
    /** What the phone says first. When the learner is to speak, it only gives the cue in writing. */
    val first = when { end -> m.thanks.takeIf { part == "teach" }?.let(env::you); part == "do" -> m.steps[at].told; part == "teach" -> m.slips[at].wrong; else -> null }
    DisposableEffect(Unit) { onDispose { talk.stop() } }
    LaunchedEffect(at) { if (first != null && talk.audible) talk.say(first) }
    env.phone.StayAwake(part == "do" && !end)
    CountTime(s, at, 240)
    fun next() { talk.stop(); at++; if (at == total) s.finish("chai:$part") }
    Page(PARTS.first { it.first == part }.second, env, at / total.toFloat(), bottom = {
        when {
            end -> Primary("Done") { env.back() }
            part == "do" -> Primary("I've done it. What's next?") { next() }
            !shown -> Primary("Show me one way to say it") { shown = true }
            else -> Primary("Next") { next() }
        }
    }) {
        if (end) {
            Text(tr(if (part == "teach") "The tea is saved." else "The tea is ready."), style = MaterialTheme.typography.titleLarge)
            if (first != null) Panel { Scripts(first, s.settings); Listen(env, first) }
            else {
                Quiet("Here is all of it once more.")
                m.steps.forEach { x -> (if (part == "do") x.told else env.mine(x.doing)).let { l -> Panel(onClick = { talk.say(l) }) { Scripts(l, s.settings, big = false) } } }
            }
            return@Page
        }
        Text(tr("%d of %d", at + 1, total), style = MaterialTheme.typography.titleMedium)
        when (part) {
            "do" -> {
                Text(tr("Listen, and do it."), style = MaterialTheme.typography.titleLarge)
                Heard(env, first!!, shown) { shown = true }
            }
            "say" -> {
                val x = m.steps[at]; val mine = env.mine(x.doing)
                Panel { Scripts(x.cue, s.settings) }
                Text(tr("Do this, and say that you're doing it."), style = MaterialTheme.typography.titleLarge)
                SayIt(env, mine, shown)
                if (shown) Answer(env, mine)
            }
            else -> {
                val x = m.slips[at]
                Heard(env, first!!, shown) { shown = true }
                Text(tr("Put him right. He's younger than you, so call him tum."), style = MaterialTheme.typography.titleLarge)
                SayIt(env, x.right, shown)
                if (shown) Answer(env, env.mine(x.right))
            }
        }
    }
}

/** Something said to the learner, in writing only once they ask. */
@Composable private fun Heard(env: Env, l: Line, all: Boolean, show: () -> Unit) {
    var read by rememberSaveable(l.ro) { mutableStateOf(false) }
    Panel {
        if (read || all || !env.speaker.audible) Scripts(l, env.settings) else TextButton({ read = true }) { Text(tr("Show the text")) }
        Listen(env, l)
    }
}

@Composable private fun Answer(env: Env, l: Line) {
    Text(tr("One way to say it"), style = MaterialTheme.typography.titleMedium)
    Panel(color = MaterialTheme.colorScheme.primaryContainer) { Scripts(l, env.settings); Listen(env, l) }
}
