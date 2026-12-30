package app.guftagu

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** One thing in a list: [key] is its route and its name in the learner's record. [level] is 0 for what has none, and [kind] sorts a mixed list. */
class Listed(val key: String, val picture: String, val title: String, val ur: String?, val sub: String, val level: Int = 0, val kind: String = "")

/** Whether [key] belongs to the everyday theme [u]. A set of phrases belongs where any of its phrases does. */
private fun Content.about(u: CourseUnit, key: String): Boolean {
    val id = key.substringAfter(':')
    return when (key.substringBefore(':')) {
        "talk" -> id in u.talks
        "story" -> id in u.stories
        "show" -> id in u.shows
        "deck" -> decks.find { it.id == id }?.phrases?.any { it.id in u.phrases } == true
        else -> false
    }
}

@Composable private fun Chips(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)

/**
 * How every list of things to take in or do is laid out: what is at the learner's level first, then all the rest by level, so nothing is out of sight.
 * Chips narrow it by level, by everyday theme and by [Listed.kind]; [about] says what a kind is, while it is the one chosen.
 */
@Composable fun Listing(env: Env, all: List<Listed>, open: (String) -> Unit, about: Map<String, String> = emptyMap(), done: (String) -> Boolean = { it in env.store.finished }, started: (String) -> Boolean = { it in env.store.begun }) {
    var level by rememberSaveable { mutableIntStateOf(0) }
    var theme by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf("") }
    var fresh by rememberSaveable { mutableStateOf(false) }
    val c = env.content
    val levels = all.map { it.level }.filter { it > 0 }.distinct().sorted()
    val themes = c.course.filter { u -> all.any { c.about(u, it.key) } }
    val kinds = all.map { it.kind }.filter { it.isNotEmpty() }.distinct()
    if (levels.size > 1) Chips {
        FilterChip(level == 0, { level = 0 }, { Text(tr("All levels")) })
        levels.forEach { n -> FilterChip(level == n, { level = if (level == n) 0 else n }, { Text(tr("Level %d", n)) }) }
    }
    if (themes.size > 1) Chips {
        themes.forEach { u -> FilterChip(theme == u.id, { theme = if (theme == u.id) "" else u.id }, { Text(tr(u.title)) }) }
    }
    Chips {
        FilterChip(fresh, { fresh = !fresh }, { Text(tr("New to you")) })
        if (kinds.size > 1) kinds.forEach { k -> FilterChip(kind == k, { kind = if (kind == k) "" else k }, { Text(tr(k)) }) }
    }
    about[kind]?.let { Quiet(it) }
    val unit = themes.find { it.id == theme }
    val shown = all.filter { (level == 0 || it.level == level) && (unit == null || c.about(unit, it.key)) && (kind.isEmpty() || it.kind == kind) && (!fresh || !done(it.key) && !started(it.key)) }

    @Composable fun heading(text: String) = Text(text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    @Composable fun tiles(list: List<Listed>) = Tiles(list) { x, m ->
        val finished = done(x.key)
        val sub = if (!finished && started(x.key)) listOf(tr("Started"), x.sub).filter { it.isNotEmpty() }.joinToString(" · ") else x.sub
        Tile(env, x.picture, x.title, x.ur, sub, finished, m) { open(x.key) }
    }

    if (shown.isEmpty()) {
        Quiet("Nothing here with these choices.")
        TextButton({ level = 0; theme = ""; kind = ""; fresh = false }) { Text(tr("Clear filters")) }
        return
    }
    // One level chosen, or none to sort by: there is nothing to put first.
    if (level != 0 || levels.size < 2) { tiles(shown); return }
    // The learner's level, or the nearest one below it that has something.
    val mine = levels.lastOrNull { it <= env.settings.effectivePhase } ?: levels.first()
    val yours = shown.filter { it.level == mine }
    if (yours.isNotEmpty()) { heading(tr("For your level")); tiles(yours) }
    (levels - mine).forEach { n ->
        val group = shown.filter { it.level == n }
        if (group.isNotEmpty()) { heading(tr("Level %d: %s", n, tr(Phase.of(n).title))); tiles(group) }
    }
    shown.filter { it.level == 0 }.takeIf { it.isNotEmpty() }?.let { heading(tr("Any level")); tiles(it) }
}
