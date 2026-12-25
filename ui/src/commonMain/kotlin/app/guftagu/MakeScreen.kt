package app.guftagu

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

private val PARTS = listOf(
    Triple("do", "Do it as you're told", "Listen and do each step, in the kitchen or with your hands in the air."),
    Triple("say", "Say it as you do it", "Now you're the one talking: say what you're doing."),
    Triple("teach", "Teach somebody who gets it wrong", "A younger cousin is trying it. Put him right before things go wrong."),
)

@Composable fun MakeEntry(env: Env, open: (String) -> Unit) {
    env.content.makes.forEach { m ->
        val sub = if (m.id == "chai") "Do it as you're told, say it as you do it, then teach somebody" else "Everyday routine in short steps"
        Entry(m.label, null, tr(sub), PARTS.all { m.finishKey(it.first) in env.store.finished }, Pic(env, Art.of("make:${m.id}"))) { open(m.route()) }
    }
}

/** What there is to make or do, and the three rounds. */
@Composable fun MakeScreen(env: Env, m: Make = env.content.make, open: (String) -> Unit) = Page(m.label, env) {
    Panel { Scripts(m.title, env.settings); Listen(env, m.title) }
    Text(tr("You'll need"), style = MaterialTheme.typography.titleMedium)
    Panel { Scripts(m.needs, env.settings, big = false); Listen(env, m.needs) }
    if (env.settings.listenOnly) Quiet("Listening-only is on: start with Do it as you're told.")
    PARTS.forEach { (id, title, sub) ->
        val teachSub = if (id == "teach" && m.id == "chai") "A younger cousin is making it. Put him right before the tea is ruined." else sub
        Entry(title, null, tr(teachSub), m.finishKey(id) in env.store.finished) { open(m.route(id)) }
    }
    Quiet("The three get harder. You can do one a day.")
}

/** One round. The words stay hidden until asked for, unless the phone has no voice to say them. */
@Composable fun MakePart(env: Env, m: Make = env.content.make, part: String) {
    val s = env.store; val talk = env.speaker
    val total = if (part == "teach") m.slips.size else m.steps.size
    var at by rememberSaveable(m.id, part) { mutableIntStateOf(0) }
    var shown by rememberSaveable(m.id, part, at) { mutableStateOf(false) }
    val end = at >= total
    /** What the phone says first. When the learner is to speak, it only gives the cue in writing. */
    val first = when { end -> m.thanks.takeIf { part == "teach" }?.let(env::you); part == "do" -> m.steps[at].told; part == "teach" -> m.slips[at].wrong; else -> null }
    DisposableEffect(Unit) { onDispose { talk.stop() } }
    LaunchedEffect(m.id, part, at) { if (first != null && talk.audible) talk.say(first) }
    env.phone.StayAwake(part == "do" && !end)
    CountTime(s, at, 240)
    fun next() { talk.stop(); at++; if (at == total) s.finish(m.finishKey(part)) }
    Page(PARTS.first { it.first == part }.second, env, at / total.toFloat(), bottom = {
        when {
            end -> Primary("Done") { env.back() }
            part == "do" -> Primary("I've done it. What's next?") { next() }
            !shown -> Primary("Show me one way to say it") { shown = true }
            else -> Primary("Next") { next() }
        }
    }) {
        if (end) {
            val endTitle = if (m.id == "chai") {
                if (part == "teach") "The tea is saved." else "The tea is ready."
            } else {
                if (part == "teach") "Saved just in time." else "All done."
            }
            Text(tr(endTitle), style = MaterialTheme.typography.titleLarge)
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
                Heard(env, first!!, shown)
            }
            "say" -> {
                val x = m.steps[at]; val mine = env.mine(x.doing)
                Panel { Scripts(x.cue, s.settings) }
                Text(tr("Do this, and say that you're doing it."), style = MaterialTheme.typography.titleLarge)
                if (shown) Answer(env, mine)
                SayIt(env, mine, shown)
            }
            else -> {
                val x = m.slips[at]
                Heard(env, first!!, shown)
                Text(tr("Put him right. He's younger than you, so call him tum."), style = MaterialTheme.typography.titleLarge)
                if (shown) Answer(env, env.mine(x.right))
                SayIt(env, x.right, shown)
            }
        }
    }
}

/** Something said to the learner, in writing only once they ask. */
@Composable private fun Heard(env: Env, l: Line, all: Boolean) {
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
