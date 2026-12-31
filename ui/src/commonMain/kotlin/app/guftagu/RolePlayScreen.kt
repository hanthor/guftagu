package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The way in to the role-plays. */
@Composable fun RolePlaysEntry(env: Env, open: (String) -> Unit) {
    val all = env.content.rolePlays
    if (all.isEmpty()) return
    val done = all.count { it.key in env.store.finished }
    Entry("Role-plays for two", null, if (done == 0) tr("Two people, two secret cards, and your own words") else tr("Finished: %d of %d", done, all.size), done == all.size, Pic(env, "friends")) { open("roles") }
}

@Composable fun RolePlaysScreen(env: Env, open: (String) -> Unit) = Page("Role-plays for two", env) {
    Quiet("Each of you gets a card that says what you want. Keep it secret, and talk until you've settled it.")
    env.content.rolePlays.forEach { r ->
        Entry(env.gist(r.title), null, r.parts.joinToString(" · ") { env.gist(it.who) }, r.key in env.store.finished, Pic(env, r.picture)) { open(r.key) }
    }
}

/** One situation for two people with one phone: [RoleRun] says where they are. The helper's side is in the helper's script, with no English. */
@Composable fun RolePlayScreen(env: Env, play: RolePlay) {
    var at by rememberSaveable(play.id) { mutableStateOf(RoleRun().text()) }
    var script by rememberSaveable(play.id) { mutableStateOf(if (env.nurturerScript == "ur") "ur" else "hi") }
    /** Whose card is being looked at again while they talk: "learner", "helper" or nobody's. */
    var again by rememberSaveable(play.id) { mutableStateOf("") }
    val run = RoleRun.of(at)
    fun go(to: RoleRun) { again = ""; at = to.text() }
    fun finish() { env.store.finish(play.key); env.back() }
    CountTime(env.store, at, 600)

    @Composable fun LearnerCard(secret: Boolean) = Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        if (secret) Quiet("This card is only for you.")
        Text(env.gist(run.part(play, true).who), style = MaterialTheme.typography.titleLarge)
        run.card(play, true).forEach { Text(env.gist(it), style = MaterialTheme.typography.bodyLarge) }
    }
    @Composable fun HelperCard(secret: Boolean) = Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
        if (secret) Text(RolePlay.SECRET.read(script), style = MaterialTheme.typography.bodyMedium)
        Text(run.part(play, false).who.read(script), style = MaterialTheme.typography.titleLarge)
        run.card(play, false).forEach { Text(it.read(script), style = MaterialTheme.typography.bodyLarge) }
    }

    Page(if (run.step == RoleStep.HELPER) play.title.read(script) else env.gist(play.title), env, bottom = {
        when (run.step) {
            RoleStep.CHOOSE -> {}
            RoleStep.LEARNER -> Primary("Hide it and pass the phone") { go(run.next()) }
            RoleStep.PASS -> Button({ go(run.next()) }, Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text(RolePlay.READY.read(script)) }
            RoleStep.HELPER -> Button({ go(run.next()) }, Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text(RolePlay.BEGIN.read(script)) }
            RoleStep.TALK -> Primary("We've settled it") { go(run.next()) }
            RoleStep.AFTER -> if (run.last) Primary("Finish") { finish() } else {
                Primary("Swap parts") { go(run.next()) }
                TextButton({ finish() }, Modifier.fillMaxWidth()) { Text(tr("Finish")) }
            }
        }
    }) {
        // The helper's card stands alone, so that nothing on it is in English.
        if (run.step != RoleStep.HELPER) {
            // On a page with cards, they come first in sight.
            if (run.step != RoleStep.LEARNER && run.step != RoleStep.AFTER) Look(1.5f) { Picture(env, play.picture, Modifier.fillMaxWidth().aspectRatio(1.5f)) }
            Panel {
                Text(env.gist(play.scene), style = MaterialTheme.typography.bodyLarge)
                Text(play.scene.read(script), style = MaterialTheme.typography.bodyLarge)
            }
        }
        when (run.step) {
            RoleStep.CHOOSE -> {
                Text(tr("The helper reads"), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(script == "hi", { script = "hi" }, { Text("हिन्दी") })
                    FilterChip(script == "ur", { script = "ur" }, { Text("اردو") })
                }
                Text(tr("Who does the learner play first?"), style = MaterialTheme.typography.titleMedium)
                play.parts.forEachIndexed { i, p -> Panel(onClick = { go(run.choose(i)) }) { Text(env.gist(p.who), style = MaterialTheme.typography.titleMedium) } }
                Quiet("You swap parts afterwards.")
            }
            RoleStep.LEARNER -> {
                if (run.time > 0) Quiet("Now the other part. Something is different this time.")
                LearnerCard(secret = true)
            }
            RoleStep.PASS -> Text(tr("Give the phone to your helper."), style = MaterialTheme.typography.titleLarge)
            RoleStep.HELPER -> HelperCard(secret = true)
            RoleStep.TALK -> {
                Text(tr("Now talk"), style = MaterialTheme.typography.titleLarge)
                Quiet("Put the phone down between you. Use the words you have, and your hands.")
                if (again == "learner") LearnerCard(secret = true)
                if (again == "helper") HelperCard(secret = true)
                OutlinedButton({ again = if (again == "learner") "" else "learner" }, Modifier.fillMaxWidth()) { Text(tr(if (again == "learner") "Hide" else "The learner's card")) }
                OutlinedButton({ again = if (again == "helper") "" else "helper" }, Modifier.fillMaxWidth()) { Text((if (again == "helper") RolePlay.HIDE else RolePlay.AGAIN).read(script)) }
            }
            RoleStep.AFTER -> {
                Text(tr("Did you both get what you wanted?"), style = MaterialTheme.typography.titleLarge)
                Quiet("Here are both cards. Talk about what was hard to say.")
                LearnerCard(secret = false)
                HelperCard(secret = false)
            }
        }
    }
}
