package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.guftagu.Writing.written
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val WRITE = "Write to someone"
private const val APART = "Your journal stays on this device only, and out of every backup. Nobody sees a page unless you show it or send it."

/** The way in to the journal. */
@Composable internal fun WritingEntry(env: Env, open: (String) -> Unit) {
    val n = env.journal.all.size
    Entry(WRITE, null, if (n == 0) tr("A journal for somebody you know, with room for their answer") else tr("Pages you've written: %d", n), false, Pic(env, "letter")) { open(Writing.PAGE) }
}

/** The journal: every page, the latest first, or only those to one person. */
@Composable fun WritingScreen(env: Env, open: (String) -> Unit) {
    val j = env.journal; var only by rememberSaveable { mutableStateOf<String?>(null) }
    Page(WRITE, env, feedback = null, bottom = { Primary(if (j.draft.empty) "Write a page" else "Carry on writing") { open("${Writing.PAGE}:new") } }) {
        Text(tr("Write a little to somebody you know: a friend, your guide, a neighbour. Then show it to them or send it, and keep what they write back."), style = MaterialTheme.typography.bodyLarge)
        Quiet("Don't stop over mistakes. They'll understand, and how they'd say it is what you learn from.")
        val whose = j.all.map { it.to }.distinctBy { it.lowercase() }
        if (whose.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(only == null, { only = null }, { Text(tr("Everyone")) }); whose.forEach { w -> FilterChip(only == w, { only = w }, { Text(w) }) }
        }
        j.all.filter { only == null || it.to.equals(only, true) }.forEach { p -> key(p.id) { Panel(onClick = { open("${Writing.ONE}:${p.id}") }) {
            Quiet(tr("To %s", p.to) + " · " + ago(env, p.day)); Written(p.text.lineSequence().first().let { if (it.length > 90) it.take(90).trimEnd() + "…" else it })
            if (p.answered != null) Text(tr("They've answered"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) else Quiet("No answer yet")
        } } }
        Quiet(APART)
    }
}

/** Writing a new page, which is kept letter by letter until it's done, or changing page [id]. */
@Composable fun WriteScreen(env: Env, id: Int?, open: (String) -> Unit) {
    val j = env.journal; val old = id?.let(j::of)
    // With its cursor, which goes to the end when the app adds something.
    var field by rememberSaveable(id, stateSaver = TextFieldValue.Saver) { mutableStateOf((old?.text ?: j.draft.text).let { TextFieldValue(it, TextRange(it.length)) }) }; val text = field.text
    var who by rememberSaveable(id) { mutableStateOf(old?.to ?: j.draft.who) }
    var script by rememberSaveable(id) { mutableStateOf((old?.let { Writing.script(it.text) }) ?: j.draft.script ?: if (env.settings.appInHi) Script.DEVANAGARI else Script.NASTALIQ) }
    var turn by rememberSaveable { mutableStateOf(j.all.size) }
    var asked by rememberSaveable { mutableStateOf(false) }
    fun keep() { if (old == null) j.draft(Draft(who, field.text, script)) }
    fun put(t: String) { field = TextFieldValue(t, TextRange(t.length)); keep() }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    Page(WRITE, env, feedback = null, bottom = { Primary("Keep this page", enabled = who.isNotBlank() && text.isNotBlank()) {
        env.speaker.stop()
        if (old != null) { j.rewrite(old.id, text); env.back() } else j.keep(env.store.day())?.let { env.store.finish(Writing.PAGE); env.back(); open("${Writing.ONE}:$it") }
    } }) {
        if (old != null) Written(tr("To %s", old.to)) else {
            OutlinedTextField(who, { who = it.take(Meeting.WHO); keep() }, Modifier.fillMaxWidth().testTag("write-who"), textStyle = freeText(), singleLine = true, label = { Text(tr("Who is it for?")) })
            val people = Writing.people(j, env.people).take(6)
            if (people.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { people.forEach { p -> FilterChip(who == p, { who = p; keep() }, { Text(p) }) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(Script.DEVANAGARI to "हिन्दी", Script.NASTALIQ to "اردو").forEach { (s, name) ->
            FilterChip(script == s, { script = s; keep() }, { Text(name, fontFamily = if (s == Script.DEVANAGARI) Mukta else Nastaliq) }) } }
        val ideas = Writing.ideas; val idea = ideas[turn % ideas.size]
        if (text.isBlank()) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(env.gist(idea.todo), style = MaterialTheme.typography.titleMedium)
            Quiet("You could begin like this")
            env.mine(idea.begin).let { Scripts(it, env.settings, big = false); Listen(env, it) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ env.speaker.stop(); asked = false; put(Writing.add(text, env.you(idea.begin).written(script))) }) { Text(tr("Begin with this")) }
                TextButton({ env.speaker.stop(); turn++ }) { Text(tr("Another idea")) }
            }
        }
        OutlinedTextField(field, { if (it.text.length <= Writing.LETTERS) { field = it; keep() } }, Modifier.fillMaxWidth().testTag("write-text"), textStyle = freeText(), label = { Text(tr("What you'd like to tell them")) }, minLines = 6)
        Spelled(env, text, script) { put(Writing.put(text, it)) }
        if (text.isNotBlank() && !asked && old == null) Panel {
            Quiet("End with a question, and they'll have something to answer:")
            env.mine(idea.ask).let { Scripts(it, env.settings, big = false); Listen(env, it) }
            TextButton({ env.speaker.stop(); asked = true; put(Writing.add(text, idea.ask.written(script))) }, contentPadding = PaddingValues(0.dp)) { Text(tr("Add this question")) }
        }
        Quiet(APART)
    }
}

/** What the last word in Latin letters could be in [script], for a keyboard that doesn't have it. */
@Composable private fun Spelled(env: Env, text: String, script: Script, pick: (String) -> Unit) {
    val typed = Writing.latin(text)
    val found by produceState(emptyList<String>(), typed, script) { value = if (typed == null) emptyList() else { delay(120); withContext(slowly) { Writing.spell(typed, script, env.dictionary.value) } } }
    if (typed != null && found.isNotEmpty()) FlowRow(Modifier.testTag("write-spelled"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        found.forEach { w -> SuggestionChip({ pick(w) }, { if (script == Script.NASTALIQ) Urdu(w, 18) else Text(w, fontFamily = Mukta) }) }
    } else if (text.isBlank()) Quiet("If your keyboard doesn't have the letters, type a word in Latin letters, or in English, and pick it from what comes up.")
}

/** One page: what was written, ways to get it to them, and their answer. */
@Composable fun PennedScreen(env: Env, id: Int, open: (String) -> Unit) {
    val j = env.journal; val p = j.of(id); if (p == null) { WritingScreen(env, open); return }
    val day = env.store.day()
    var changing by rememberSaveable { mutableStateOf(false) }
    var theirs by rememberSaveable(p.answer) { mutableStateOf(p.answer) }
    var better by rememberSaveable(p.better) { mutableStateOf(p.better) }
    var sure by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    Page(tr("To %s", p.to), env, feedback = null, bottom = { if (p.answered == null) Primary("Show it to them") { env.speaker.stop(); j.shown(id, day); open("${Writing.ONE}:$id:${Writing.READ}") }
        else Primary(if (j.draft.empty) "Write back to them" else "Carry on writing") { env.speaker.stop(); if (j.draft.empty) j.draft(j.draft.copy(who = p.to)); open("${Writing.PAGE}:new") } }) {
        Quiet(ago(env, p.day)); Body(env, p.text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ if (env.phone.share(p.text)) j.shown(id, day) }) { Text(tr("Share")) }
            OutlinedButton({ env.phone.copy(p.text) }) { Text(tr("Copy")) }
            if (p.answered == null) OutlinedButton({ open("${Writing.PAGE}:$id") }) { Text(tr("Change it")) }
            else OutlinedButton({ env.speaker.stop(); open("${Writing.ONE}:$id:${Writing.READ}") }) { Text(tr("Show it to them")) }
        }
        p.shown?.let { Quiet(tr("You last showed or sent it: %s", ago(env, it))) }
        Text(tr("Their answer"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        if (p.answered != null && !changing) {
            if (p.answer.isNotBlank()) Body(env, p.answer)
            if (p.better.isNotBlank()) { Text(tr("How they'd write it"), style = MaterialTheme.typography.titleMedium); Body(env, p.better); Quiet("Put it beside yours. What did they say in another way?") }
            TextButton({ env.speaker.stop(); changing = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Change their answer")) }
        } else {
            Quiet("They can write it here, or you can put in what they sent you or told you.")
            OutlinedTextField(theirs, { theirs = it.take(Writing.LETTERS) }, Modifier.fillMaxWidth().testTag("write-answer"), textStyle = freeText(), label = { Text(tr("What they answered")) }, minLines = 3)
            OutlinedTextField(better, { better = it.take(Writing.LETTERS) }, Modifier.fillMaxWidth().testTag("write-better"), textStyle = freeText(), label = { Text(tr("How they'd write it")) }, minLines = 3)
            OutlinedButton({ j.answer(id, theirs, better, day); changing = false }, Modifier.fillMaxWidth(), enabled = theirs.isNotBlank() || better.isNotBlank() || p.answered != null) { Text(tr("Keep their answer")) }
        }
        Quiet(APART)
        TextButton({ if (sure) { env.speaker.stop(); env.back(); j.remove(id) } else sure = true }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (sure) "Tap again to remove it" else "Remove this page")) }
    }
}

/** What somebody wrote, as they wrote it, and on request a line at a time, to hear and to look its words up. */
@Composable private fun Body(env: Env, text: String) = Panel {
    var close by rememberSaveable(text) { mutableStateOf(false) }
    if (!close) Written(text) else {
        val lines = env.book()?.let { b -> remember(text, b) { Writing.lines(text, b) } }
        if (lines == null) Written(text) else { Quiet("Tap any word to see what it means, and to keep it."); lines.forEach { Scripts(it, env.settings, big = false, tapAsks = true); Listen(env, it) } }
    }
    if (Writing.script(text) != null) TextButton({ env.speaker.stop(); close = !close }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (close) "As it was written" else "Look at it word by word")) }
}

/** The page as the person it's for reads it, with nothing else of the journal in sight, and room for them to answer. What they write is kept letter by letter. */
@Composable fun ReadPennedScreen(env: Env, id: Int) {
    val j = env.journal; val p = j.of(id) ?: return
    val own = Writing.script(p.text); var other by rememberSaveable { mutableStateOf(false) }
    val script = (own ?: if (env.settings.appInHi) Script.DEVANAGARI else Script.NASTALIQ).let { if (other) Script.entries.first { s -> s != it } else it }
    var theirs by rememberSaveable { mutableStateOf(p.answer) }
    var better by rememberSaveable { mutableStateOf(p.better) }
    fun keep() = j.answer(id, theirs, better, env.store.day())
    Page(tr("For %s", p.to), env, feedback = null, bottom = { Primary("Done") { env.back() } }) {
        Written(Writing.reader.forSpeaker(env.settings.feminine).written(script))
        Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            val lines = if (other) env.book()?.let { b -> remember(p.text, b) { Writing.lines(p.text, b) } } else null
            Written(lines?.joinToString("\n") { it.written(script) } ?: p.text)
        }
        if (own != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Script.entries.reversed().forEach { s ->
            FilterChip(script == s, { other = s != own }, { Text(if (s == Script.DEVANAGARI) "हिन्दी" else "اردو", fontFamily = if (s == Script.DEVANAGARI) Mukta else Nastaliq) }) } }
        if (other) Quiet("The app put it into this script, so a word may be spelled wrong.")
        OutlinedTextField(theirs, { theirs = it.take(Writing.LETTERS); keep() }, Modifier.fillMaxWidth().testTag("read-answer"), textStyle = freeText(), label = { Text(Writing.theirs.written(script)) }, minLines = 4)
        OutlinedTextField(better, { better = it.take(Writing.LETTERS); keep() }, Modifier.fillMaxWidth().testTag("read-better"), textStyle = freeText(), label = { Text(Writing.better.written(script)) }, minLines = 3)
    }
}
