package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp

/** Where everyone's votes on the activities are shown. */
const val RATED = "https://guftagu.org/rated"

/** Every activity, a level at a time, with a vote for each ([Ratings]). Ones that need a guide or are private are here too: only the activity's name and the vote are sent. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun RateScreen(env: Env) = Page(tr("Vote on the activities"), env, feedback = null) {
    var level by rememberSaveable { mutableStateOf(env.settings.effectivePhase) }
    val links = LocalUriHandler.current; val tally = Tally(env.content, env.library, env.store)
    Quiet("Which should we keep, improve or drop? A tap each is enough.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { (1..6).forEach { n -> FilterChip(level == n, { level = n }, { Text(tr("Level %d", n)) }) } }
    Road.activities.filter { it.phase == level && (env.gathers || it.page(tally) != RECORDINGS) }.forEach { a ->
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Thumb(env, a.picture)
                Column(Modifier.weight(1f)) { Text(tr(a.title), style = MaterialTheme.typography.titleMedium); Quiet(a.sub) }
            }
            Ballot(env, a.id)
        }
    }
    Quiet("Your vote is sent without your name or account. Tap it again to take it back.")
    TextButton({ runCatching { links.openUri(RATED) } }) { Text(tr("See everyone's votes")) }
}

/** Keep, improve or drop, and then the reasons for those who want to give one, unless it is [bare]. It goes off when the page is left, so that a few taps are sent as one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun Ballot(env: Env, id: String, bare: Boolean = false) {
    val s = env.store; val r = env.post.votes.ratings; val mine = r.given[id]
    fun done() = Road.done(id, Tally(env.content, env.library, s))
    DisposableEffect(id) { onDispose { env.post.sendRatings() } }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Verdict.entries.forEach { v -> FilterChip(mine?.verdict == v, { r.vote(id, v, done(), s.day()) }, { Text(tr(v.label)) }) }
    }
    if (!bare && mine != null && mine.verdict != Verdict.KEEP) {
        Quiet("What's wrong with it? (optional)")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Flaw.entries.forEach { w -> FilterChip(w in mine.why, { r.why(id, w, done()) }, { Text(tr(w.label)) }) } }
    }
}

/** On Today, now and then: one activity they have done a few times. It stays after the vote, for the reasons, until the page is opened again. */
@Composable internal fun RateCard(env: Env) {
    if (!env.post.open) return
    val s = env.store; val r = env.post.votes.ratings
    val a = remember(s.day()) { r.ask(Tally(env.content, env.library, s), s.day()) } ?: return
    var gone by remember(a.id) { mutableStateOf(false) }
    if (gone) return
    Panel {
        Text(tr("Should we keep this activity?"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(tr(a.title), style = MaterialTheme.typography.titleMedium)
        Ballot(env, a.id)
        if (a.id in r.given) Quiet("Thank you. This helps us decide.")
        else TextButton({ r.pass(a.id, s.day()); gone = true }) { Text(tr("Not now")) }
    }
}

/** The way to [RateScreen], where the activities are listed. */
@Composable internal fun RateEntry(env: Env, open: (String) -> Unit) { if (env.post.open) Entry("Vote on the activities", null, tr("Which should we keep, improve or drop? A tap each is enough."), false) { open(Ratings.PAGE) } }
