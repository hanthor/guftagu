package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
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
    /** Whether the listening shelf plays on when the phone is locked. */
    val carries: Boolean get() = false
    /** Keeps [run] going outside the app, with the phone's own controls, until it stops. */
    fun carry(run: ShelfRun) {}
    /** Whether this phone has a [Player]. Without one, videos only open outside the app. */
    val plays: Boolean get() = false
    /** Shows [page], which holds YouTube's own player, in the phone's browser view: gives [w] what runs a call in it, and has it [Watching.follow] the player. Links in it open outside. */
    @Composable fun Player(w: Watching, page: String, modifier: Modifier) {}
    /** Offers [text] to other apps. False if nothing could take it. */
    fun share(text: String): Boolean
    fun copy(text: String)
    /** One of the app's own photographs or book covers, by its path among the assets, or one of the learner's by its name, or null if it can't be read. */
    fun image(path: String): ImageBitmap? = null
    /** What opens [word] in another app on the phone, or null if none would take it. */
    fun lookUp(word: String): (() -> Unit)?
    /** How to get a voice on this phone, as a text from urdu.txt. */
    val voiceHelp: String get() = "Listening needs one. Install the Hindi (or Urdu) voice for Speech Services by Google, then come back. Until then, cards show text."
    /** [voiceHelp] for a language read by a Bengali voice. */
    val bengaliVoiceHelp: String get() = "Listening needs one. Install the Bengali voice for Speech Services by Google, then come back. Until then, cards show text."
    /** What the button that calls [installVoice] says, as a text from urdu.txt. */
    val voiceButton: String get() = "Install a voice"
    /** Leads to where voices are installed, or as near to it as the phone allows. */
    fun installVoice()
    /** What the app says on its own screen before the phone asks for a permission, on a phone that needs that. */
    val sayFirst: SayFirst? get() = null
    /** What opens this app's page in the phone's settings, where its language is chosen, if the phone has that. */
    val appSettings: (() -> Unit)? get() = null
    /** Sets the reminders anew, after a backup has replaced the settings or added to the practice. */
    fun remind()
    /** The kinds of reminder this phone sends; the screens promise no others. */
    val reminds: Set<Nudge> get() = Nudge.entries.toSet()
    /** Whether this phone supports QR + iroh peer-to-peer pairing. */
    val canPair: Boolean get() = false
    /** Whether this phone supports importing local audio files. */
    val canImportAudio: Boolean get() = false
    /** Opens a document picker for an existing audio recording. */
    @Composable fun audioPicker(picked: (AudioImport?, String?) -> Unit): () -> Unit = { {} }
    /** Whether the learner can choose photos of their own from this phone; see [DayPhotos]. */
    val canAddPhotos: Boolean get() = false
    /**
     * Asks for photos and keeps a small copy of each in the app, where no backup takes it and without where it was taken. [done] gets their names in the order they were taken, for [image] and [dropPhotos], and whether any couldn't be read.
     * [room] is how many there is a place for. Gives what opens the chooser.
     */
    @Composable fun photoPicker(room: Int, done: (List<String>, Boolean) -> Unit): () -> Unit = { {} }
    /** Deletes the app's copies. The learner's own photos stay where they are. */
    fun dropPhotos(names: Collection<String>) {}
    /** Renders [text] as a square QR bitmap, or null where unsupported. */
    fun qrBitmap(text: String, sizePx: Int = 512): ImageBitmap? = null
    /** Live camera QR code scanner. */
    @Composable fun QrScanner(onScanned: (String) -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) { Box(modifier) }
    /** Whether this platform can persist a user-linked backup file (e.g. Google Drive via Android SAF). */
    val canLinkCloudBackup: Boolean get() = false
    /** Display name of the linked cloud backup file, or null if none is linked. */
    val linkedBackupName: String? get() = null
    /** Epoch day of the last successful cloud backup sync, or 0 if never synced. */
    val lastCloudSyncDay: Long get() = 0L
    /** Asks where to create a persistent cloud backup file (e.g. in Google Drive or Files) and writes [text] there. */
    @Composable fun cloudLinker(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit = { done(false) }
    /** Writes [text] to the currently linked cloud backup file. */
    fun syncCloudBackup(text: String): Boolean = false
    /** Reads the currently linked cloud backup file, or null if unavailable. */
    fun readCloudBackup(): String? = null
    /** Removes the link to the cloud backup file without deleting local progress. */
    fun unlinkCloudBackup() {}
    /** Platform-appropriate backup explanation, as a text from urdu.txt. */
    val cloudBackupHint: String get() = "Your progress stays on this device. Save a backup file to your cloud drive or Files to move across devices — no account needed."
    /** Platform-appropriate link button label, as a text from urdu.txt. */
    val cloudLinkLabel: String get() = "Link cloud backup file"
}

/** The app's typefaces, which each phone keeps in its own way. */
class Fonts(val nastaliq: FontFamily, val mukta: FontFamily)

/** A dialog over the whole screen, under the phone's own bars too. */
internal expect fun wholeScreen(): DialogProperties
