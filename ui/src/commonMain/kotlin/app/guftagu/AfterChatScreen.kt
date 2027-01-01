package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** What a round on this screen is called, and its picture: "point", "strip", "story" or a busy picture. */
internal fun roundOf(mode: String) = when (mode) { "strip" -> "Everyday situations" to "chai"; "story" -> "Make up a story from pictures" to "stories"; Busy.KIND -> "Talk about a busy picture" to "city"; else -> "Point, do and name" to "apple" }

/**
 * Once they have chatted: a few things to do together, with the best of them first. [round] is what the session itself goes on with, and leads if they [picked] it at the start.
 * Back from something they did, they can choose again or look back at the session. [reads] is how the guide reads, or null when they have a phone of their own.
 */
@Composable internal fun AfterChatScreen(env: Env, title: String, reads: String?, audioFirst: Boolean, round: Pair<String, String>, picked: Boolean, open: (String) -> Unit, chat: () -> Unit, end: () -> Unit, go: () -> Unit) {
    val s = env.store; var turn by rememberSaveable { mutableIntStateOf(0) }; var been by rememberSaveable { mutableStateOf(false) }
    // Worked out afresh each time they are back here, and it stands still while they choose.
    val offers = remember { AfterChat.offers(Lists.all(env.content, s, env.privateLibrary.stories, env.storyRecorder.available), Tally(env.content, env.library, s)) }
    val few = AfterChat.few(offers, turn); val lead = if (picked && turn == 0) null else few.firstOrNull()
    fun begin(o: Chance) { env.speaker.stop(); LookBack.met(s); been = true; turn = 0; open(o.page) }
    fun on() { env.speaker.stop(); go() }
    LaunchedEffect(Unit) { if (audioFirst && !been && reads != null && env.speaker.available) env.speaker.say(AfterChat.guide()) }
    Page(title, env, bottom = {
        if (been) { if (LookBack.done(s)) Primary("Finish", onClick = end) else Primary(LOOK_TOGETHER) { open(if (reads == null) "${LookBack.PAGE}:${LookBack.TWO}" else LookBack.PAGE) } }
        else Primary("Open it") { if (lead == null) on() else begin(lead) }
        if (been && !LookBack.done(s)) TextButton(end, Modifier.fillMaxWidth()) { Text(tr("Finish")) }
        else if (!been) TextButton({ env.speaker.stop(); chat() }, Modifier.fillMaxWidth()) { Text(tr("Chat a bit longer")) }
    }) {
        Text(tr(if (been) "What else shall we do?" else "What shall we do now?"), style = MaterialTheme.typography.headlineSmall)
        if (!been) {
            if (reads != null) Panel(color = MaterialTheme.colorScheme.primaryContainer) { Text(Say.HELPER.read(reads), style = MaterialTheme.typography.labelLarge); val l = AfterChat.guide(); Helper(l, reads, false); Hear(env, l, reads) }
            Quiet("In a chat you mostly say what you can say already. Something to do together brings new words.")
            Wanted(env)
        }
        @Composable fun own() = Choice(env, round.first, null, "", round.second, lead == null && !been, ::on)
        if (lead == null) own()
        few.forEach { o -> key(o.id) { Choice(env, o.title, o.line, o.sub, o.picture, o === lead && !been) { begin(o) } } }
        if (lead != null) own()
        if (offers.size > few.size) TextButton({ turn++ }) { Text(tr("Other ideas")) }
    }
}

/** One thing to choose, in the pair's own words where they gave it a name. The one that [leads] is what the button opens. */
@Composable private fun Choice(env: Env, title: String, line: Line?, sub: String, picture: String, leads: Boolean, onClick: () -> Unit) =
    Panel(color = if (leads) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, onClick = onClick) { Row(verticalAlignment = Alignment.CenterVertically) {
        Thumb(env, picture)
        Column(Modifier.weight(1f)) {
            if (line != null) Text(tr("From your lists"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (line == null) Text(tr(title), style = MaterialTheme.typography.titleMedium) else if (Lists.plain(line)) Written(line.en) else Text(env.gist(line), style = MaterialTheme.typography.titleMedium)
            if (sub.isNotEmpty()) Quiet(sub)
        }
    } }
