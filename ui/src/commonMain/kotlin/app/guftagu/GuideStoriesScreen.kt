package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The way in, on phones that can record the guide or hold a story of theirs already. */
@Composable fun GuideStoriesEntry(env: Env, open: (String) -> Unit) {
    val all = GuideStories.all(env.privateLibrary.stories, env.store)
    if (!env.storyRecorder.available && all.isEmpty()) return
    val waiting = all.firstOrNull()?.takeIf { !env.store.settings.listenOnly && !GuideStories.done(it.id, env.store) }
    Entry(GuideStories.TITLE, null, if (waiting != null) tr("Ready to tell back: %s", waiting.title) else tr(GuideStories.SUB), false, Pic(env, "stories")) { open(GuideStories.PAGE) }
}

@Composable internal fun GuideStoryEntry(env: Env, s: PrivateStory, open: (String) -> Unit) =
    Entry(s.title, null, s.toClip().who + " · " + clock(s.seconds), GuideStories.done(s.id, env.store), Pic(env, "stories")) { open(GuideStories.key(s.id)) }

/** All the stories that guides have drawn and told, and a way to begin another. */
@Composable fun GuideStoriesScreen(env: Env, open: (String) -> Unit) {
    val can = env.storyRecorder.available
    val all = GuideStories.all(env.privateLibrary.stories, env.store)
    Page(GuideStories.TITLE, env, bottom = if (can) { { Primary("Draw and tell a new one") { open(GuideStories.HERE) } } } else null) {
        Quiet("When you've drawn something from your own life, it's your guide's turn. A drawing slows a story down, and you can ask about every part of it.")
        if (!can) Quiet("Recording isn't available on this device.")
        all.forEach { GuideStoryEntry(env, it, open) }
    }
}

/** One of them: the learner hears it while the drawing grows, asks about it, and tells it back. */
@Composable fun GuideStoryScreen(env: Env, id: String, open: (String) -> Unit) {
    val s = env.store; val p = env.clips
    val story = env.privateLibrary.story(id)?.takeIf(GuideStories::mine)
    var sure by remember { mutableStateOf(false) }
    if (story == null) { Page(GuideStories.TITLE, env) { Quiet("These recordings aren't on this phone any more.") }; return }
    val clip = remember(story) { story.toClip() }
    val on = p.on(clip) && p.playing
    val mine = GuideStories.last(s.told.values, id)
    val speaks = !s.settings.listenOnly
    DisposableEffect(Unit) { onDispose { p.stop() } }
    CountTime(s, id, 300)
    env.phone.StayAwake(on)
    fun heard() { p.stop(); s.finish(Shelf.key(clip)) }
    Page(story.title, env, bottom = {
        // While they only listen, nobody asks them to speak.
        if (!speaks) Primary("Finish") { heard(); env.back() }
        else {
            Primary(if (mine == null) "Now tell it yourself" else "Tell it again") { heard(); open("${GuideStories.TELL}:$id") }
            if (!GuideStories.done(id, s)) TextButton({ heard(); s.finish(GuideStories.key(id)); env.back() }, Modifier.fillMaxWidth()) { Text(tr("I've told it without recording")) }
        }
    }) {
        Quiet(if (story.sketch!!.mode == SketchMode.LIVE) "Listen, and watch the drawing grow as it did when your guide told it." else "Listen, and find each part in the drawing.")
        Look(4f / 3) { SketchCanvas(story.sketch!!, interactive = false, playingMs = if (on) (p.position * 1000f).toLong() else -1L) }
        PlayBar(env, clip)
        Text(tr("If something isn't clear"), style = MaterialTheme.typography.titleMedium)
        OneOf(env, Events.UNCLEAR)
        if (speaks) { Text(tr("For your guide, while you tell it"), style = MaterialTheme.typography.titleMedium); Say(env, GuideStories.HELP) }
        if (mine != null) Entry("Your own telling", null, clock(mine.seconds), true) { open("told:${mine.id}") }
        TextButton({ sure = true }) { Text(tr("Delete this recording")) }
    }
    if (sure) AlertDialog({ sure = false }, title = { Text(tr("Delete this recording?")) }, text = { Text(tr("The drawing goes with it. What you told yourself stays.")) },
        confirmButton = { TextButton({ sure = false; p.stop(); env.privateLibrary.delete(id); env.passed.forget(PassOn.key(id)); env.store.unwork(id); env.back() }) { Text(tr("Delete")) } },
        dismissButton = { TextButton({ sure = false }) { Text(tr("Cancel")) } })
}
