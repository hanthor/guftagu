package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** What the guide goes by while telling all of [t], and what its pieces are called afterwards. */
@Composable internal fun turnCues(env: Env, t: Tale): List<String> = if (t.kind != TaleKind.TURNS) emptyList() else
    ByTurns.cues(t.part, ByTurns.opening(t)?.let(env::you)?.let { if (env.settings.showUr && !env.settings.hindiFirst) it.ur else it.hi }.orEmpty())

/** The two of them make up a story, a sentence each. The phone says whose turn it is, and keeps a few words for each sentence. */
@Composable internal fun TurnsPart(env: Env, t: Tale) {
    val s = env.store
    val turns = t.part.turns
    val mine = ByTurns.mine(t)
    var words by rememberSaveable { mutableStateOf("") }
    var more by rememberSaveable { mutableIntStateOf(0) }
    val first = ByTurns.opening(t)
    val full = turns.size >= ByTurns.MOST
    CountTime(s, turns.size, 300)
    fun said() { env.speaker.stop(); s.part(t.id) { ByTurns.said(it, words) }; words = ""; more = 0 }
    Page(Tales.label(t.kind, TaleStep.TELL), env, bottom = {
        if (!full) Primary("Said it") { said() }
        // What is still in the field belongs to a sentence that was said.
        if (ByTurns.canEnd(t.part)) OutlinedButton({ if (words.isNotBlank()) said(); s.part(t.id) { it.copy(told = true, day = if (it.told) it.day else s.day()) }; env.back() }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("That was the end of the story")) }
    }) {
        if (turns.isEmpty()) {
            Quiet(Tales.how(t.kind))
            Text(tr("For your guide"), style = MaterialTheme.typography.titleMedium)
            Say(env, Tales.help(t.kind))
        }
        if (first != null) { Text(tr("It begins like this"), style = MaterialTheme.typography.titleMedium); Say(env, env.you(first)) }
        if (!full) Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
            Text(tr(if (mine) "Your turn" else "Your guide's turn"), style = MaterialTheme.typography.titleLarge)
            if (mine) {
                val (way, ask) = ByTurns.hint(t, more)
                Quiet("You could begin with this:"); Scripts(way, env.settings, big = false)
                Quiet("Or think about this:"); Scripts(ask, env.settings, big = false); Listen(env, ask)
                TextButton({ env.speaker.stop(); more++ }, contentPadding = PaddingValues(0.dp)) { Text(tr("Another idea")) }
            } else Quiet(if (turns.isEmpty() && first == null) "They begin the story with one sentence." else "They go on from your sentence with one of their own.")
            OutlinedTextField(words, { words = it.take(Tales.LETTERS) }, Modifier.fillMaxWidth().testTag("turn"), textStyle = freeText(), label = { Text(tr("A few words to remember it by, if you like")) })
        } else Quiet("That's a long story! Bring it to its end.")
        if (!ByTurns.canEnd(t.part)) Quiet(tr("It can end once there are %d sentences.", ByTurns.LEAST))
        if (turns.isNotEmpty()) {
            Text(tr("The story so far"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            TurnList(t)
            TextButton({ s.part(t.id) { ByTurns.undo(it) } }) { Text(tr("Take back the last sentence")) }
        }
    }
}

/** The sentences of [t], with who said each. */
@Composable internal fun TurnList(t: Tale) = t.part.turns.forEachIndexed { i, w ->
    val who = tr(if (ByTurns.mine(t, i)) "You" else "Your guide")
    Column { Quiet("${i + 1} · $who"); if (w.isNotEmpty()) Written(w) }
}
