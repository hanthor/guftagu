package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val ROUNDS = listOf("Your guide is you", "Now you're yourself")
private fun label(step: EventStep) = if (step == EventStep.RECORD) "Act it out" else step.label

@Composable fun SwapsEntry(env: Env, open: (String) -> Unit) {
    val all = env.content.rolePlays
    if (all.isEmpty()) return
    val done = all.count { Swaps.key(it) in env.store.finished }
    Entry("Be me for a while", null, if (done == 0) tr("Hear what you could say, then say it yourself") else tr("Finished: %d of %d", done, all.size), done == all.size, Pic(env, "speaking")) { open(Swaps.PAGE) }
}

/** Every situation there is. What the pair is in the middle of leads. */
@Composable fun SwapsScreen(env: Env, open: (String) -> Unit) = Page("Be me for a while", env) {
    Quiet("Your guide plays you, and you play the other person. So you hear first what you could say. Then you swap.")
    val s = env.store
    fun begun(r: RolePlay) = Swaps.key(r) !in s.finished && (0 until RolePlay.TIMES).any { s.event(Swaps.id(r, it)).done > 0 }
    env.content.rolePlays.sortedByDescending(::begun).forEach { r ->
        val round = Swaps.round(r, s, env.privateLibrary.stories)
        Entry(env.gist(r.title), null, if (begun(r) && round != null) tr("Next: %s", tr(ROUNDS[round])) else r.parts.joinToString(" · ") { env.gist(it.who) }, Swaps.key(r) in s.finished, Pic(env, r.picture)) { open(Swaps.key(r)) }
    }
}

/** One situation with its two rounds. A step opens once the one before it is done, and one that is done can be gone back to. */
@Composable fun SwapScreen(env: Env, play: RolePlay, open: (String) -> Unit) {
    val s = env.store
    val stories = env.privateLibrary.stories
    val at = Swaps.round(play, s, stories)
    val next = at?.let { Swaps.next(play, it, s, stories) }
    fun go(round: Int, step: EventStep) = open("${Swaps.key(play)}:$round:${step.ordinal}")
    DisposableEffect(Unit) { onDispose { env.clips.stop() } }
    Page(env.gist(play.title), env, bottom = if (next == null) null else { { Primary(label(next)) { go(at, next) } } }) {
        if (play.picture.isNotEmpty()) Look(1.5f) { Picture(env, play.picture, Modifier.fillMaxWidth().aspectRatio(1.5f)) }
        Text(env.gist(play.scene), style = MaterialTheme.typography.bodyLarge)
        // The one they are at comes first.
        ROUNDS.withIndex().sortedByDescending { it.index == at }.forEach { (round, name) ->
            val run = s.event(Swaps.id(play, round))
            val story = stories.find { it.id == run.story }
            val step = Swaps.next(play, round, s, stories)
            Panel(color = if (round == at) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(name), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (step == null) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.size(20.dp), MaterialTheme.colorScheme.secondary)
                }
                val (you, helper) = Swaps.start(round).let { it.part(play, true) to it.part(play, false) }
                Text(tr("You: %s", env.gist(you.who))); Text(tr("Your guide: %s", env.gist(helper.who)))
                if (round == at && step == EventStep.RECORD) Say(env, Swaps.ASK[round])
                if (story != null) PlayBar(env, remember(story) { story.toClip() })
                // What is done can be done again.
                Swaps.STEPS.filter { st -> (if (step == null) run.done > 0 else st < step) && (st == EventStep.RECORD || story != null) && (st != EventStep.WORDS || run.words.isNotEmpty()) }.forEach { st ->
                    TextButton({ env.clips.stop(); go(round, st) }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (st == EventStep.RECORD) "Act it out again" else st.label)) }
                }
            }
        }
        Quiet("You can stop after any step and go on another day.")
    }
}

/** One step of a round. */
@Composable fun SwapStepScreen(env: Env, play: RolePlay, round: Int, step: EventStep, open: (String) -> Unit) {
    val s = env.store
    val stories = env.privateLibrary.stories
    val at = Swaps.round(play, s, stories)
    val next = Swaps.next(play, round, s, stories)
    val story = env.privateLibrary.story(s.event(Swaps.id(play, round)).story)
    val over: () -> Unit = { Swaps.done(play, round, step, s, stories); env.back() }
    when {
        // Only as far as they have got.
        at != null && round > at && next != null || next != null && step > next || step != EventStep.RECORD && story == null -> SwapScreen(env, play, open)
        step == EventStep.RECORD -> PlayRound(env, play, round)
        step == EventStep.CLEAR -> if (round == 0) ClearUp(env, Swaps.guide(play, round), story!!, over = over)
            else ClearUp(env, Swaps.guide(play, round), story!!, "Listen right through first. Then go back to where you were looking for a word, and ask your guide how it's said.", Swaps.BETTER, over)
        else -> EventWords(env, Swaps.guide(play, round), story!!, over)
    }
}

/** The cards, one after the other, and then the talk itself, recorded if they like. */
@Composable private fun PlayRound(env: Env, play: RolePlay, round: Int) {
    val s = env.store
    var at by rememberSaveable { mutableStateOf(Swaps.start(round).text()) }
    var script by rememberSaveable { mutableStateOf(if (env.nurturerScript == "ur") "ur" else "hi") }
    var again by rememberSaveable { mutableStateOf("") }
    val run = RoleRun.of(at)
    val go = { at = run.next().text() }
    CountTime(s, at, 600)
    if (run.step == RoleStep.TALK) {
        val without = { Swaps.unrecorded(play, round, s, env.privateLibrary.stories); env.back() }
        val name = if (env.settings.showUr && !env.settings.hindiFirst) play.title.ur else play.title.hi
        RecordHelper(env, "Now talk", "$name · ${round + 1}", Lists.whole(ListKind.SITUATIONS), "Put the phone down between you. Use the words you have, and your hands.", emptyList(), without, {
            CardsAgain(env, play, run, script, again) { again = it }
            if (env.storyRecorder.available && !env.storyRecorder.recording) TextButton(without, Modifier.fillMaxWidth()) { Text(tr("Go on without a recording")) }
        }) { kept -> Swaps.recorded(play, round, kept.id, s); env.back() }
        return
    }
    Page(if (run.step == RoleStep.HELPER) play.title.read(script) else ROUNDS[round], env, bottom = {
        when (run.step) {
            RoleStep.PASS -> HelperButton(RolePlay.READY, script, go)
            RoleStep.HELPER -> HelperButton(RolePlay.BEGIN, script, go)
            else -> Primary("Hide it and pass the phone") { go() }
        }
    }) {
        when (run.step) {
            RoleStep.PASS -> Text(tr("Give the phone to your guide."), style = MaterialTheme.typography.titleLarge)
            // The helper's card stands alone, so that nothing on it is in English.
            RoleStep.HELPER -> {
                Text(play.scene.read(script), style = MaterialTheme.typography.bodyLarge)
                Text(Swaps.ASK[round].read(script), style = MaterialTheme.typography.titleMedium)
                HelperCard(play, run, script, secret = true)
            }
            else -> {
                Text(tr(if (round == 0) "Listen for what your guide says in your place. You can use it next time." else "Now it's your turn. Use what you heard. Something is different this time."), style = MaterialTheme.typography.bodyLarge)
                LearnerCard(env, play, run, secret = true)
                HelperScript(script) { script = it }
            }
        }
    }
}
