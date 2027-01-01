package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable internal fun GrowingEntry(env: Env, open: (String) -> Unit) =
    Entry("Am I still growing?", null, tr("A few quick questions, every three months"), false, Pic(env, "nature")) { open(Growing.PAGE) }

/** Whether they follow most of what they hear, from the hardest down to what they do follow, and whether they hear plenty. Then what would help, or that nothing more is needed. */
@Composable fun GrowingScreen(env: Env, open: (String) -> Unit) {
    val s = env.store; val last = Follows.entries.size
    /** Which question is asked: one of [Follows], then how much they hear, and after that what they said. */
    var at by rememberSaveable { mutableIntStateOf(if (Growing.asks(s)) 0 else last + 1) }
    var follows by rememberSaveable { mutableStateOf<Follows?>(null) }
    val said = s.grown
    if (at <= last || said == null) Page("Am I still growing?", env, bottom = {
        fun hears(yes: Boolean) { Growing.answer(s, follows, yes); at = last + 1 }
        Primary("Yes") { if (at < last) { follows = Follows.entries[at]; at = last } else hears(true) }
        OutlinedButton({ if (at < last) at++ else hears(false) }, Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text(tr(if (at < last) "Not yet" else "No")) }
    }) {
        if (at == 0) Quiet("Think of the last few weeks. There's no score, and your level stays as it is.")
        Text(tr(Follows.entries.getOrNull(at)?.ask ?: Growing.HEARS), style = MaterialTheme.typography.headlineSmall)
    } else Page("Am I still growing?", env, bottom = { Primary("Finish", onClick = env.back) }) {
        val tally = remember(said) { Tally(env.content, env.library, s) }; val from = said.from
        @Composable fun steps(all: List<RoadMark>) = all.forEach { m -> key(m.step.title) { StepEntry(env, m, false) { open(m.step.page(tally)) } } }
        if (said.growing) {
            Text(tr("Yes, you're still growing."), style = MaterialTheme.typography.headlineSmall)
            Text(tr("You follow most of what you hear, and you hear plenty. That's all it takes: go on living in the language."), style = MaterialTheme.typography.bodyLarge)
        }
        if (from != null) {
            Text(tr("What would help you follow more"), style = MaterialTheme.typography.headlineSmall)
            Text(tr("These come from “%s”. Take what you like, even if you've done it before, and give it a few hours each week.", tr(Phase.of(from).title)), style = MaterialTheme.typography.bodyLarge)
            steps(Growing.help(from, tally) { env.gathers || it.step.page(tally) != RECORDINGS })
            TextButton({ open("phase:$from") }) { Text(tr("See everything there")) }
        }
        if (!said.hears) {
            Text(tr("Where you could hear more"), style = MaterialTheme.typography.headlineSmall)
            Text(tr(if (from == null) "You follow what you hear. Now it takes more of it, from people around you." else "What you practise stays when you hear it all week, from people around you."), style = MaterialTheme.typography.bodyLarge)
            steps(Growing.more(tally))
        }
        if (LookBack.minutes(s).size > 1) MinutesEntry(env, open)
        Quiet("Ask yourself again in three months.")
        TextButton({ follows = null; at = 0 }) { Text(tr("Answer again")) }
    }
}
