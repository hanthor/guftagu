package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The way in, on phones that can record the guide or hold a story already. */
@Composable fun ToFriendEntry(env: Env, open: (String) -> Unit) {
    val stories = env.privateLibrary.stories
    if (!env.storyRecorder.available && stories.isEmpty()) return
    val waiting = ToFriend.both(stories, env.store).firstOrNull()?.takeIf { !ToFriend.done(it.id, env.store) }
    Entry(ToFriend.TITLE, null, if (waiting != null) tr("Ready to hear both ways: %s", waiting.toClip().title) else tr(ToFriend.SUB), false, Pic(env, "friends")) { open(ToFriend.PAGE) }
}

/** The stories that are here both ways, and those a guide could be asked to tell to a friend. */
@Composable fun ToFriendScreen(env: Env, open: (String) -> Unit) {
    val stories = env.privateLibrary.stories
    val both = ToFriend.both(stories, env.store); val old = ToFriend.old(stories, env.store)
    var all by remember { mutableStateOf(false) }
    @Composable fun one(s: PrivateStory) = s.toClip().let { c -> Entry(c.title, null, c.who + " · " + clock(c.seconds), ToFriend.done(s.id, env.store)) { open(ToFriend.key(s.id)) } }
    Page(ToFriend.TITLE, env, feedback = null) {
        Quiet("When your guide tells you a story, they go slowly and pick easy words. To a friend they tell it fast and leave things out. You know the story already, so you can keep up.")
        if (both.isNotEmpty()) { Text(tr("Here both ways"), style = MaterialTheme.typography.titleLarge); both.forEach { one(it) } }
        if (old.isNotEmpty()) {
            Text(tr("Pick an old story"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            (if (all) old else old.take(FEW)).forEach { one(it) }
            if (!all && old.size > FEW) TextButton({ all = true }) { Text(tr("Show all of them")) }
        } else if (both.isEmpty()) {
            Quiet("First you need a story from your guide. Once you know one well, come back here.")
            Entry("Tell it to your guide", null, tr("Your stories, your weekend, a long story in parts"), false, Pic(env, "stories")) { open(Tales.PAGE) }
            if (env.storyRecorder.available) Entry("Record a story", null, tr("Someone tells it, and this phone records it"), false, Pic(env, "voices")) { open("studio:record") }
        }
    }
}
private const val FEW = 8

/** One story: before the friend's telling is here, how to ask for it, and after that both, side by side where there's room. */
@Composable fun BothScreen(env: Env, id: String, open: (String) -> Unit) {
    val s = env.store; val lib = env.privateLibrary; val p = env.clips
    val first = lib.story(id)
    if (first == null) { Page(ToFriend.TITLE, env, feedback = null) { Quiet("These recordings aren't on this phone any more.") }; return }
    val told = ToFriend.tellings(lib.stories, id)
    var going by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) { onDispose { p.stop(); env.speaker.stop() } }
    CountTime(s, id, 600)
    val title = first.toClip().title
    if (told.isEmpty()) AskFor(env, first, title, open)
    else Page(title, env, feedback = null, bottom = { Primary("I can follow it now") { p.stop(); told.forEach { s.finish("clip:${it.id}") }; s.finish(ToFriend.key(id)); env.back() } }) {
        Quiet("Listen right through to the second one, even where it gets too fast. Then play both with your guide, and ask. After that, listen again on your own for a few days.")
        @Composable fun one(story: PrivateStory, label: String, modifier: Modifier) = Panel(modifier, if (story.id == id) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.secondaryContainer) {
            val c = remember(story) { story.toClip() }
            Text(tr(label), style = MaterialTheme.typography.titleMedium)
            Quiet(c.who + " · " + clock(c.seconds))
            PlayBar(env, c)
            TextButton({ p.stop(); open("clip:${story.id}") }) { Text(tr("Open this recording")) }
        }
        if (roomy()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            one(first, "Told to you", Modifier.weight(1f)); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) { told.forEach { one(it, "Told to a friend", Modifier) } }
        } else { one(first, "Told to you", Modifier); told.forEach { one(it, "Told to a friend", Modifier) } }
        Text(tr("Ask your guide"), style = MaterialTheme.typography.titleMedium)
        OneOf(env, ToFriend.ASKS)
        told.forEach { t ->
            TalkAbout(env, t.id, open)
            TextButton({ p.stop(); lib.saveStory(t.copy(friend = "")) }) { Text(tr("These two aren't the same story")) }
            TextButton({ going = t.id }) { Text(tr("Delete the telling to a friend")) }
        }
    }
    going?.let { g -> DeleteRecording(env, g, { going = null }) {} }
}

/** The friend's telling isn't here yet: it's recorded on this phone, asked for with a message, or found among what there is. */
@Composable private fun AskFor(env: Env, first: PrivateStory, title: String, open: (String) -> Unit) {
    val lib = env.privateLibrary
    val choices = ToFriend.choices(lib.stories, first.id)
    var looking by remember { mutableStateOf(false) }
    val can = env.storyRecorder.available
    Page(title, env, feedback = null, bottom = if (can) { { Primary("Record it on this phone") { env.clips.stop(); open("${ToFriend.key(first.id)}:${ToFriend.HERE}") } } } else null) {
        Panel { Text(tr("Told to you"), style = MaterialTheme.typography.titleMedium); PlayBar(env, remember(first) { first.toClip() }) }
        Text(tr("Ask your guide"), style = MaterialTheme.typography.titleMedium)
        Say(env, ToFriend.ASK)
        if (can) Quiet("Lend them this phone for it. It's best if you aren't there, or they'll go slowly for you again.")
        Quiet("If they're far away, they can record it on their own phone and send it to you.")
        OutlinedButton({ env.phone.share(ToFriend.message(first, env.settings.showUr && !env.settings.hindiFirst)) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Send them the question")) }
        if (choices.isNotEmpty() && !looking) TextButton({ looking = true }) { Text(tr("It's on this phone already")) }
        if (looking) {
            Text(tr("Which one is it?"), style = MaterialTheme.typography.titleMedium)
            choices.take(FEW).forEach { c -> Entry(c.toClip().title, null, c.toClip().who + " · " + clock(c.seconds), false) { env.clips.stop(); lib.saveStory(c.copy(friend = first.id)) } }
        }
        if (env.phone.canImportAudio) ImportButton(env, open)
    }
}

/** The guide tells it to somebody else, on the learner's phone, or [away] on their own, where it then waits to be sent. */
@Composable fun ToFriendRecord(env: Env, id: String, away: Boolean) {
    val first = env.privateLibrary.story(id)
    if (first == null) { LaunchedEffect(Unit) { env.back() }; return }
    RecordHelper(env, ToFriend.TITLE, ToFriend.title(first), ToFriend.ASK, "Hear the first one again if you like. Then tell it from memory, without stopping.", emptyList(), { env.back() },
        more = { if (!env.storyRecorder.recording) Panel { Text(tr("The first telling"), style = MaterialTheme.typography.titleMedium); PlayBar(env, remember(first) { first.toClip() }) } },
        mark = { it.copy(friend = id, sent = !away) }) { env.back() }
}
