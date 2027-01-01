package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** The way in to the learner's own week, and to small changes that let more of it be lived in the language. */
@Composable internal fun WeekEntry(env: Env, open: (String) -> Unit) =
    Entry("Your week in the language", null, tr("Home, work, friends: small changes you choose"), false, Pic(env, "clock")) { open(Week.PAGE) }

/** The way in to bigger changes, for one person, a family or a team. */
@Composable private fun RoomEntry(env: Env, open: (String) -> Unit) =
    Entry("Making room in the week", null, tr("Bigger changes, one at a time: for you, your family or your team"), false, Pic(env, "family")) { open(Week.ROOM) }

private fun weekIdea(env: Env, id: String) = env.content.week.find { it.id == id }
/** What a change is, in our words or the learner's. */
@Composable private fun Changed(env: Env, c: WeekChange) = weekIdea(env, c.idea)?.let { Text(env.gist(it.todo), style = MaterialTheme.typography.titleMedium) } ?: Written(c.own)

/** The parts of a week by how far each is lived in the language, and the changes the learner is trying. Nothing is counted. */
@Composable fun WeekScreen(env: Env, open: (String) -> Unit) = Page("Your week in the language", env, feedback = null) {
    val week = env.week
    @Composable fun heading(text: String) = Text(tr(text), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    @Composable fun parts(title: String, all: List<WeekPart>) { if (all.isNotEmpty()) { heading(title); all.forEach { p -> Entry(p.label, null, tr(p.about), false, Pic(env, p.pic)) { open("${Week.PAGE}:${p.wire}") } } } }
    @Composable fun changes(title: String, all: List<WeekChange>) { if (all.isNotEmpty()) { heading(title); all.forEach { c -> key(c.id) { Panel(onClick = { open("${Week.ONE}:${c.id}") }) { Quiet(c.part.label); Changed(env, c); if (c.note.isNotEmpty()) Text(c.note, style = freeText()) } } } } }
    Text(tr("Most of what you learn from here on comes from time with people. Open a part of your week and see what could happen in the language there."), style = MaterialTheme.typography.bodyLarge)
    changes("What you're trying", week.trying)
    parts(WeekHow.LIVED.heading, week.parts(WeekHow.LIVED))
    parts(WeekHow.COULD.heading, week.parts(WeekHow.COULD))
    parts("Not looked at yet", week.parts(null))
    parts(WeekHow.OUT.heading, week.parts(WeekHow.OUT))
    changes("Part of your week now", week.changes.filter { it.kept })
    RoomEntry(env, open)
    Quiet("These notes stay on this device only, and out of every backup.")
}

/** One part of the week: how it is now, and a few small changes to choose from. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun WeekPartScreen(env: Env, part: WeekPart, open: (String) -> Unit) = Page(part.label, env, feedback = null) {
    val s = env.store; val week = env.week; val living = env.people.living; val how = week.how[part]
    var asking by rememberSaveable { mutableStateOf(false) }
    var turn by rememberSaveable { mutableStateOf(0) }
    var own by rememberSaveable { mutableStateOf("") }
    Quiet(part.about)
    Text(tr("How is it now?"), style = MaterialTheme.typography.titleMedium)
    WeekHow.entries.forEach { h -> FilterChip(h == how, { week.mark(part, h) }, { Text(tr(h.label), Modifier.padding(vertical = 12.dp)) }, Modifier.fillMaxWidth()) }
    if (how == WeekHow.OUT) Quiet("That's fine. You can change your mind whenever you like.")
    else if (living == null || asking) LivingChoice(env) { turn = 0; asking = false }
    else {
        @Composable fun full() = Quiet("Three at a time is plenty. When one is part of your week, or you let it go, there's room for another.")
        Text(tr("Small changes to try"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        if (!week.room) full()
        // Put in order once, so that one just taken up stays where it is and none is passed over.
        val order = rememberSaveable(living) { week.ideas(env.content.week, part, living).joinToString(" ") { it.id } }.split(' ').mapNotNull { weekIdea(env, it) }
        Meeting.few(order, turn).forEach { i -> key(i.id) { Panel {
            Text(env.gist(i.todo), style = MaterialTheme.typography.titleMedium)
            Quiet("You could say")
            env.you(i.say).let { Scripts(it, s.settings, big = false); Listen(env, it) }
            if (week.has(i.id)) Quiet("You've chosen this") else OutlinedButton({ week.choose(i, s.day()) }, enabled = week.room) { Text(tr("I'll try this")) }
        } } }
        if (order.size > Meeting.AT_ONCE) OutlinedButton({ env.speaker.stop(); turn++ }, Modifier.fillMaxWidth()) { Text(tr("Other ideas")) }
        Text(tr("Or something of your own"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(own, { own = it.take(Meeting.LETTERS) }, Modifier.fillMaxWidth().testTag("week-own"), textStyle = freeText(), label = { Text(tr("What you'd like to do in the language")) }, minLines = 2)
        OutlinedButton({ if (week.choose(part, own, s.day())) own = "" }, Modifier.fillMaxWidth(), enabled = week.room && own.isNotBlank()) { Text(tr("I'll try my own idea")) }
        week.trying.filter { it.part == part }.let { mine -> if (mine.isNotEmpty()) {
            Text(tr("What you're trying"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            mine.forEach { c -> key(c.id) { Panel(onClick = { env.speaker.stop(); open("${Week.ONE}:${c.id}") }) { Changed(env, c) } } }
        } }
        if (part == WeekPart.FRIENDS) MeetingEntry(env, open)
        if (part == WeekPart.FREE) GroupsEntry(env, open)
        TextButton({ env.speaker.stop(); asking = true }, Modifier.fillMaxWidth()) { Text(tr("I live somewhere else")) }
    }
    Quiet("These notes stay on this device only, and out of every backup.")
}

/** Bigger changes that make room in the week, one at a time, for one person, a family or a team. What they take up joins the other changes to their week. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun RoomScreen(env: Env, open: (String) -> Unit) = Page("Making room in the week", env, feedback = null) {
    val s = env.store; val week = env.week; val living = env.people.living; val whose = week.whose
    var asking by rememberSaveable { mutableStateOf(false) }
    var at by rememberSaveable { mutableStateOf<RoomIn?>(null) }
    fun first() = if (whose == null || living == null) null else week.making(env.content.week, whose, at, living).firstOrNull()?.id
    // The one on show stays there once it's taken up, until they ask for another.
    var shown by rememberSaveable(whose, living, at) { mutableStateOf(first()) }
    @Composable fun <T> choice(title: String, all: List<T>, now: T, label: (T) -> String, pick: (T) -> Unit) {
        Text(tr(title), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { all.forEach { o -> FilterChip(o == now, { env.speaker.stop(); pick(o) }, { Text(tr(label(o)), Modifier.padding(vertical = 12.dp)) }) } }
    }
    Text(tr("You're awake for about a hundred hours a week. One change can give a few more of them to the language, and to the people who speak it."), style = MaterialTheme.typography.bodyLarge)
    choice("Whose week is it?", RoomFor.entries.toList(), whose, { it!!.label }) { week.makeRoom(it!!) }
    if (whose != null) {
        if (living == null || asking) LivingChoice(env) { asking = false }
        else {
            choice("Where could there be room?", listOf(null) + RoomIn.entries, at, { it?.label ?: "Anywhere in the week" }) { at = it }
            val idea = shown?.let { weekIdea(env, it) }; val making = idea?.making
            if (idea == null || making == null) Quiet("You've taken up everything here. Look at another part of the week, or come back later.")
            else key(idea.id) {
                val taken = week.has(idea.id)
                Panel {
                    Quiet(making.where.label)
                    Text(env.gist(idea.todo), style = MaterialTheme.typography.titleMedium)
                    Text(tr("The first step"), style = MaterialTheme.typography.titleSmall)
                    Text(env.gist(making.start), style = MaterialTheme.typography.bodyLarge)
                    Quiet("You could say")
                    env.you(idea.say).let { Scripts(it, s.settings, big = false); Listen(env, it) }
                    if (taken) Quiet("You've chosen this") else OutlinedButton({ week.choose(idea, s.day()) }, enabled = week.room) { Text(tr("I'll try this")) }
                }
                if (!taken && !week.room) Quiet("Three at a time is plenty. When one is part of your week, or you let it go, there's room for another.")
                if (taken || week.making(env.content.week, whose, at, living).size > 1) OutlinedButton({ env.speaker.stop(); if (!taken) week.pass(idea.id); shown = first() }, Modifier.fillMaxWidth()) { Text(tr("Another idea")) }
            }
            week.trying.let { mine -> if (mine.isNotEmpty()) {
                Text(tr("What you're trying"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
                mine.forEach { c -> key(c.id) { Panel(onClick = { env.speaker.stop(); open("${Week.ONE}:${c.id}") }) { Quiet(c.part.label); Changed(env, c) } } }
            } }
            TextButton({ env.speaker.stop(); asking = true }, Modifier.fillMaxWidth()) { Text(tr("I live somewhere else")) }
        }
    }
    Quiet("These notes stay on this device only, and out of every backup.")
}

/** One change the learner has chosen: what to say, how it goes, and whether it has become part of the week. */
@Composable fun WeekChangeScreen(env: Env, change: WeekChange) {
    val week = env.week; val c = remember { change }; val idea = weekIdea(env, c.idea)
    var note by rememberSaveable { mutableStateOf(c.note) }
    fun keepNote() { if (note.trim() != c.note) week.note(c.id, note) }
    Page(c.part.label, env, feedback = null, bottom = {
        Primary("Save it") { keepNote(); env.back() }
        if (!c.kept) TextButton({ keepNote(); week.keep(c.id); env.back() }, Modifier.fillMaxWidth()) { Text(tr("It's part of my week now")) }
    }) {
        Panel(color = MaterialTheme.colorScheme.primaryContainer) { Changed(env, c); Quiet(ago(env, c.day)) }
        idea?.making?.let { Text(tr("The first step"), style = MaterialTheme.typography.titleMedium); Text(env.gist(it.start), style = MaterialTheme.typography.bodyLarge) }
        if (idea != null) { Quiet("You could say"); env.you(idea.say).let { Panel { Scripts(it, env.settings); Listen(env, it) } } }
        Text(tr("How is it going?"), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(note, { note = it.take(Meeting.LETTERS) }, Modifier.fillMaxWidth().testTag("week-note"), textStyle = freeText(), label = { Text(tr("What was easy, what was hard, who was there")) }, minLines = 3)
        Quiet("These notes stay on this device only, and out of every backup.")
        TextButton({ week.drop(c.id); env.back() }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (c.kept) "Remove" else "Let it go")) }
    }
}
