package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The way in to the plots of the stories from here, for whoever reads English. */
@Composable fun PlotsEntry(env: Env, open: (String) -> Unit) {
    if (Plots.on(env.settings)) Entry("Know the plot first", null, tr("A few lines a day. When you hear the story, you'll already know what happens."), false, Pic(env, "tale")) { open(Plots.PAGE) }
}

/** All the stories whose plot can be read beforehand, and how far each has got. */
@Composable fun PlotsScreen(env: Env, open: (String) -> Unit) = Page("Know the plot first", env) {
    val s = env.store
    Quiet("People here have known these stories since they were children. Read what happens, a little each day, and then hear the story itself.")
    // Settled on opening, so that nothing moves under the learner.
    remember { Plots.order(env.content, s) }.forEach { st -> Plots.find(st.id)?.let { p ->
        val n = Plots.read(p, s); val step = Plots.step(p, s)
        val sub = when (step) {
            Plots.Step.READ -> if (n == 0) tr("In %d parts", p.parts.size) else tr("Today: part %d of %d", n + 1, p.parts.size)
            Plots.Step.WAIT -> tr("The next part is for tomorrow")
            Plots.Step.SLEEP -> tr("Tomorrow you can hear the story")
            Plots.Step.HEAR -> tr("You know what happens. Now hear it.")
            Plots.Step.HEARD -> tr("Finished")
        }
        Entry(st.title, if (s.settings.showUr) st.ur else null, sub, "story:${st.id}" in s.finished, Pic(env, "story:${st.id}")) { open(p.key) }
    } }
}

/** The plot of one story: today's part, and those read before once the learner has tried to remember them. [Plots] says which it is. */
@Composable fun PlotScreen(env: Env, st: Story, p: Plot, open: (String) -> Unit) {
    val s = env.store; val n = Plots.read(p, s)
    /** Someone who doesn't wait for tomorrow. */
    var on by rememberSaveable(st.id, n) { mutableStateOf(false) }
    var shown by rememberSaveable(st.id, n) { mutableStateOf(false) }
    val step = Plots.step(p, s).let { if (on && it == Plots.Step.WAIT) Plots.Step.READ else it }
    LaunchedEffect(st.id) { env.told = null }
    CountTime(s, n to on, 90)
    // The part to read now or read just now stands by itself. What came before waits to be remembered.
    val now = when (step) { Plots.Step.READ -> n; Plots.Step.WAIT, Plots.Step.SLEEP -> n - 1; else -> null }
    val before = if (step == Plots.Step.HEARD) emptyList() else p.parts.take(now ?: p.parts.size)
    @Composable fun part(i: Int) = Panel { Text(tr("Part %d of %d", i + 1, p.parts.size), style = MaterialTheme.typography.titleSmall); Text(p.parts[i], style = MaterialTheme.typography.bodyLarge) }
    Page(st.title, env, n / (p.parts.size + 1f) + if (step == Plots.Step.HEARD) 1f / (p.parts.size + 1) else 0f, bottom = {
        when (step) {
            Plots.Step.READ -> Primary("I've read it") { Plots.finish(p, s) }
            Plots.Step.WAIT -> { Primary("Finish", onClick = env.back); TextButton({ on = true }, Modifier.fillMaxWidth()) { Text(tr("Read on now")) } }
            Plots.Step.SLEEP -> { Primary("Finish", onClick = env.back); TextButton({ open("story:${st.id}") }, Modifier.fillMaxWidth()) { Text(tr("Hear it now")) } }
            Plots.Step.HEAR, Plots.Step.HEARD -> Primary("Hear the story") { open("story:${st.id}") }
        }
    }) {
        Look(1.25f) { if (st.credit?.old == true) Whole(env, "covers/${st.id}.jpg") else Banner(env, "story:${st.id}") }
        if (step == Plots.Step.HEAR) Text(tr("You know what happens. Now hear it."), style = MaterialTheme.typography.titleLarge)
        if (before.isNotEmpty()) {
            if (shown) before.indices.forEach { part(it) }
            else {
                if (step == Plots.Step.READ || step == Plots.Step.HEAR) Text(tr("What has happened so far? Tell it to yourself, and then look."), style = MaterialTheme.typography.bodyLarge)
                OutlinedButton({ shown = true }, Modifier.fillMaxWidth()) { Text(tr("Show what I've read")) }
            }
        }
        now?.let { part(it) }
        if (step == Plots.Step.HEARD) p.parts.indices.forEach { part(it) }
        if (step == Plots.Step.WAIT) Text(tr("That's all for today. What do you think happens next?"), style = MaterialTheme.typography.titleMedium)
        if (step == Plots.Step.SLEEP) Text(tr("Now you know the whole plot. Sleep on it, and hear the story tomorrow."), style = MaterialTheme.typography.titleMedium)
    }
}
