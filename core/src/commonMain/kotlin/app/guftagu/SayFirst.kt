package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Why the app wants a permission, to be said on its own screen, in the learner's script, before the phone's own question. */
class SayFirst {
    /** The reason to show, as its key in urdu.txt, or null when there is none. */
    var why by mutableStateOf<String?>(null)
        private set
    private var next: (() -> Unit)? = null

    /** Has the phone [ask] at once, unless it is [undecided] and so about to show its question: then [reason] comes first, and [go] asks. A later call takes the place of one still waiting. */
    fun before(undecided: Boolean, reason: String, ask: () -> Unit) {
        if (!undecided) return ask()
        why = reason
        next = ask
    }

    /** The learner has read the reason. */
    fun go() {
        val ask = next ?: return
        drop()
        ask()
    }

    /** Forgets what was waiting, so that nothing is asked and nothing starts. */
    fun drop() { why = null; next = null }
}
