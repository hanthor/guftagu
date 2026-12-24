package app.guftagu

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.window.DialogProperties

/** What the screens ask of the phone itself, beyond sound: its files, its other apps and its settings. */
interface Phone {
    /** Asks where to keep a file and writes [text] there; [done] hears whether that worked, unless the learner thought better of it. Gives what to call with a name for the file. */
    @Composable fun saver(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit
    /** Asks for a backup and reads it; [done] gets null if it couldn't be read. */
    @Composable fun opener(done: (String?) -> Unit): () -> Unit
    /** Asks for a pack of recordings. [picked] gets what installs it, to be run off the main thread. */
    @Composable fun packer(picked: (install: () -> Unit) -> Unit): () -> Unit
    /** Keeps the screen lit while [on]. */
    @Composable fun StayAwake(on: Boolean)
    /** Whether this phone has a [Player]. Without one, videos only open outside the app. */
    val plays: Boolean get() = false
    /** Shows [page], which holds YouTube's own player, in the phone's browser view: gives [w] what runs a call in it, and has it [Watching.follow] the player. Links in it open outside. */
    @Composable fun Player(w: Watching, page: String, modifier: Modifier) {}
    /** Offers [text] to other apps. False if nothing could take it. */
    fun share(text: String): Boolean
    fun copy(text: String)
    /** What opens [word] in another app on the phone, or null if none would take it. */
    fun lookUp(word: String): (() -> Unit)?
    /** Leads to where voices are installed. */
    fun installVoice()
    /** Sets the reminders anew, after a backup has replaced the settings. */
    fun remind()
}

/** The queue of packs being downloaded, as the screens see it. */
interface Downloading {
    /** Whether there is anywhere to download from. */
    val online: Boolean
    val running: Boolean
    /** Ids of the packs asked for and not yet here. */
    val wanted: List<String>
    val current: Offer?
    /** What went wrong last, as a text from urdu.txt. */
    val problem: String?
    /** Whether a download now would use mobile data. */
    val metered: Boolean
    val places: List<Place>
    val left: List<Offer>
    /** The places with enough recordings to choose from, the fullest first. */
    val towns: List<Pair<String, Int>>
    val queued: List<Offer>
    /** How far the whole queue has come. */
    val progress: Float
    fun progress(p: Place): Float
    /** The packs with anyone from [place] in them. */
    fun from(place: String): List<Offer>
    fun look()
    fun get(list: List<Offer>)
    fun stop(list: List<Offer>)
    fun go()
    /** What to tell the learner about [e], as a text from urdu.txt. */
    fun said(e: Throwable): String
}

/** Everything from one place: what is on the phone, and what is still to get, corrected versions included. */
data class Place(val title: String, val have: List<Pack>, val offers: List<Offer>, val left: List<Offer>) {
    val clips get() = have.sumOf { it.clips.size }
    /** Whether all that is left is newer versions of packs already here. */
    val onlyUpdates get() = left.isNotEmpty() && left.all { o -> have.any { it.id == o.id } }
}

/** Sending votes on recordings, as the screens see it. */
interface Posting {
    val votes: Votes
    val open: Boolean
    fun yes()
    fun no()
    fun forget()
}

/** The app's typefaces, which each phone keeps in its own way. */
class Fonts(val nastaliq: FontFamily, val mukta: FontFamily)

/** A dialog over the whole screen, under the phone's own bars too. */
internal expect fun wholeScreen(): DialogProperties
