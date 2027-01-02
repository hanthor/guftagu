package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp

private fun Env.listed() = Lists.all(content, store, privateLibrary.stories, storyRecorder.available)

@Composable fun ListsEntry(env: Env, open: (String) -> Unit) {
    val all = env.listed()
    val next = Lists.next(all, env.store.chosen).firstOrNull()
    Entry("Lists to draw on", null, if (next != null) tr("Next: %s", env.gist(next.guide.line)) else tr("Events, days, places, things and situations for the two of you"), false, Pic(env, "friends")) { open(Lists.PAGE) }
}

/** The lists, and above them the one thing to do next. */
@Composable fun ListsScreen(env: Env, open: (String) -> Unit) {
    val s = env.store
    val all = env.listed()
    val next = Lists.next(all, s.chosen).firstOrNull()
    Page("Lists to draw on", env, bottom = if (next == null) null else { {
        val say = Shared.next(next, s.event(next.id))
        Primary(say) { open("${Events.STEP}:${next.id}" + if (say == Shared.DO) "" else ":${(next.next ?: next.kind.first).ordinal}") }
    } }) {
        Quiet("Keep these lists with your guide. Whenever something comes to mind, put it down, and you'll always have something to do together.")
        if (next != null) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr("Do this next"), style = MaterialTheme.typography.titleMedium)
            Name(env, next)
            Quiet(next.kind.label)
            Marks(next.marks)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ open("${Events.STEP}:${next.id}") }) { Text(tr("All the steps")) }
                val order = Lists.next(all, "")
                if (order.size > 1) TextButton({ s.choose(order[(order.indexOfFirst { it.id == next.id } + 1) % order.size].id) }) { Text(tr("Something else instead")) }
            }
        }
        ListKind.entries.forEach { k ->
            val here = all.filter { it.kind == k }
            Entry(k.label, null, if (here.isEmpty()) tr(k.sub) else tr("On the list: %d", here.size) + " · " + tr("Told back: %d", here.count { it.told }), false, Pic(env, k.picture)) { open("${Lists.PAGE}:${k.wire}") }
        }
    }
}

/** One list: what is on it, how far each thing has got, and a place for more. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ListScreen(env: Env, kind: ListKind, open: (String) -> Unit) {
    val s = env.store
    val every = env.listed()
    val all = every.filter { it.kind == kind }
    val next = Lists.next(every, s.chosen).firstOrNull()
    // What is about to go from the list although something was done with it.
    var going by rememberSaveable { mutableStateOf("") }
    Page(kind.label, env) {
        Quiet(kind.sub)
        AddField(kind.hint, "idea", Lists.LETTERS) { t ->
            Lists.idea(kind, t, now(), s.ideas.values)?.let { i ->
                s.list(i)
                // They put it down because they do it.
                if (kind == ListKind.EVENTS) s.event(i.id) { it.copy(lived = true) }
            }
        }
        if (kind == ListKind.EVENTS) OutlinedButton({ open(Events.PAGE) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Choose from everyday events")) }
        if (kind == ListKind.PLACES || kind == ListKind.THINGS) OutlinedButton({ open(Familiar.PAGE) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Choose from places and things")) }
        if (kind == ListKind.DAYS) OutlinedButton({ open(Shared.PAGE) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Ideas, and how it goes")) }
        // What is left to do comes first.
        all.sortedBy { it.told }.forEach { l -> Panel(onClick = { open("${Events.STEP}:${l.id}") }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Name(env, l) }
                IconButton({ if (l.begun || l.told || env.photos.of(l.id).isNotEmpty()) going = l.id else s.unlist(l.id) }) { Icon(Icons.Filled.Close, tr("Remove")) }
            }
            Marks(l.marks)
            if (l.id == next?.id) Text(tr("This is next"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            else if (!l.told) TextButton({ s.choose(l.id) }, contentPadding = PaddingValues(0.dp)) { Text(tr("Do this next")) }
        } }
        if (kind == ListKind.PLOTS) {
            Quiet("Tap one that you've both seen or read, in any language. Your guide can watch it again beforehand.")
            KnownPlots.suggested(s, s.ideas.values)?.let { fit ->
                Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(tr("Good fit for now"), style = MaterialTheme.typography.titleMedium)
                    Text(env.gist(fit.title), style = MaterialTheme.typography.titleLarge)
                    Quiet(fit.reason)
                    FilledTonalButton({ s.list(Lists.plot(fit.id, now())) }) { Text(tr("Put on the list")) }
                }
            }
        }
        Lists.offers(kind, env.content, s.ideas.values).forEach { (label, more) ->
            Text(tr(label), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { more.forEach { (i, title) -> AssistChip({ s.list(i.copy(at = now())) }, { Text(env.gist(title)) }) } }
        }
        if (kind == ListKind.PLOTS) OutlinedButton({ open(Films.PAGE) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Watch a film together")) }
        Quiet("The lists stay with your progress on this phone and in your backups. Leave out names and anything private.")
    }
    if (going.isNotEmpty()) AlertDialog({ going = "" }, title = { Text(tr("Take it off the list?")) }, text = { Text(tr("What you put down about it goes too. A recording of it stays.") + if (env.photos.of(going).isEmpty()) "" else " " + tr("Its photos go from Guftagu. Your own copies stay where they are.")) },
        confirmButton = { TextButton({ env.dropPhotos(going); s.unlist(going); going = "" }) { Text(tr("Remove")) } },
        dismissButton = { TextButton({ going = "" }) { Text(tr("Cancel")) } })
}

@Composable internal fun Name(env: Env, l: OnList) = if (Lists.plain(l.guide.line)) Written(l.guide.line.en) else Text(env.gist(l.guide.line), style = MaterialTheme.typography.titleMedium)

private val OnList.marks get() = listOf("Recorded" to recorded, "Cleared up" to cleared, "Told back" to told)

/** How far something has got, each step with a tick or an empty ring. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun Marks(marks: List<Pair<String, Boolean>>) = FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    marks.forEach { (label, done) ->
        val said = tr(label) + ": " + tr(if (done) "Done" else "Not yet")
        Row(Modifier.clearAndSetSemantics { contentDescription = said }, verticalAlignment = Alignment.CenterVertically) {
            Icon(if (done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null, Modifier.size(18.dp), if (done) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline)
            Spacer(Modifier.width(6.dp))
            Text(tr(label), style = MaterialTheme.typography.bodyMedium, color = if (done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
