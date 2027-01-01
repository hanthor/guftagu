package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The page for everything people say to each other: recording, bringing in, pairing and sending, and what there is so far. */
const val RECORDINGS = "recordings"

/** Whether this phone can record someone, bring a recording in or pair, or already holds one. The iPhone app can't yet. */
internal val Env.gathers get() = storyRecorder.available || phone.canImportAudio || phone.canPair || privateLibrary.clips.isNotEmpty()

/** The way in from Today. */
@Composable fun RecordingsEntry(env: Env, open: (String) -> Unit) =
    Entry("Recordings and stories", null, env.privateLibrary.clips.size.let { if (it == 0) tr("Record someone you know, or bring in what you have") else count(it) }, false, Pic(env, "friends")) { open(RECORDINGS) }

/** One place for all of it. What this phone can't do isn't offered. Nothing here is sent anywhere, except to a paired phone. */
@Composable fun RecordingsScreen(env: Env, open: (String) -> Unit) = Page("Recordings and stories", env, feedback = null) {
    LaunchedEffect(Unit) { env.told = null }
    @Composable fun heading(text: String) = Text(tr(text), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    Quiet("Kept privately on this phone only.")
    if (env.storyRecorder.available) {
        Entry("Record a story", null, tr("Someone tells it, and this phone records it"), false, Pic(env, "voices")) { open("studio:record") }
        SketchEntry(env, open)
    }
    GuideStoriesEntry(env, open)
    if (env.privateLibrary.stories.isNotEmpty()) ToFriendEntry(env, open)
    ImportButton(env, open)
    Entry("Ask someone about their life", null, tr("Questions for a call to a friend or a relative"), false, Pic(env, "speaking")) { open("asking") }
    AskSpeakerEntry(env, open)
    AskMoreEntry(env, open)
    if (env.phone.canPair) {
        heading("From phone to phone")
        Quiet("Pair two phones once, and stories go straight from one to the other.")
        Entry("Pair with a guide", null, tr("They send you stories from their phone or computer"), false, Pic(env, "calls")) { open("pair:learner") }
        Entry("I'm helping someone learn", null, tr("For the person who already speaks the language"), false, Pic(env, "welcome")) { open("nurturer") }
    }
    if (env.privateLibrary.clips.isNotEmpty()) { heading("Personal recordings"); PersonalRecordings(env, open) }
}

/** What has been recorded, brought in or sent from a paired phone. */
@Composable internal fun PersonalRecordings(env: Env, open: (String) -> Unit) {
    val stories = env.privateLibrary.stories
    NewWords.sets(stories).forEach { NewWordsEntry(env, it, open) }
    Retellings.sets(stories).forEach { RetoldEntry(env, it, open) }
    env.privateLibrary.clips.filterNot { NewWords.mine(it.id) || Retellings.mine(it.id) }.forEach { c ->
        env.privateLibrary.story(c.id)?.let { ToFriend.first(stories, it) }?.let { first -> Entry(c.title, null, c.who + " · " + clock(c.seconds), ToFriend.done(first.id, env.store), Pic(env, "friends")) { open(ToFriend.key(first.id)) }; return@forEach }
        env.privateLibrary.story(c.id)?.takeIf { it.discussion != null }?.let { DiscussedEntry(env, it, open); return@forEach }
        if (env.privateLibrary.story(c.id)?.let(GuideStories::mine) == true) { GuideStoryEntry(env, env.privateLibrary.story(c.id)!!, open); return@forEach }
        Entry(c.title, null, c.sub, "clip:${c.id}" in env.store.finished, Pic(env, "voices")) { open("clip:${c.id}") }
    }
}

/** Brings in a sound file, on phones that can. */
@Composable internal fun ImportButton(env: Env, open: (String) -> Unit) {
    if (!env.phone.canImportAudio) return
    var problem by remember { mutableStateOf<String?>(null) }
    val pick = env.phone.audioPicker { imp, err ->
        if (imp != null) { problem = null; env.pendingImport = imp; open("studio:import") } else if (!err.isNullOrBlank()) problem = err
    }
    OutlinedButton(pick, Modifier.fillMaxWidth()) { Text(tr("Import a recording")) }
    problem?.let { Quiet(it) }
}
