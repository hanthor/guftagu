@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM
import org.jetbrains.skia.Image
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.UIKit.*
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.UniformTypeIdentifiers.UTTypePlainText
import platform.UniformTypeIdentifiers.UTTypeZIP
import platform.darwin.NSObject

/** The iPhone's file pickers, browser view for videos, share sheet, lock screen and settings, for the shared screens. */
class IPhone(private val packs: Packs, private val shelf: Carrier, private val plan: () -> Unit) : Phone {
    private val fs = FileSystem.SYSTEM
    /** iOS doesn't keep its delegates. */
    private var picking: Picking? = null

    override fun image(path: String) = runCatching { Image.makeFromEncoded(bundled("assets/${Language.folder()}/$path")).toComposeImageBitmap() }.getOrNull()

    @Composable override fun saver(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit {
        val write by rememberUpdatedState(text); val heard by rememberUpdatedState(done)
        return { name ->
            // iOS moves a finished file to where the learner wants it.
            val file = NSTemporaryDirectory().toPath() / name
            if (runCatching { fs.write(file) { writeUtf8(write()) } }.isFailure) heard(false)
            else pick(UIDocumentPickerViewController(forExportingURLs = listOf(NSURL.fileURLWithPath(file.toString())))) { heard(true) }
        }
    }

    @Composable override fun opener(done: (String?) -> Unit): () -> Unit {
        val heard by rememberUpdatedState(done)
        return { pick(UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeJSON, UTTypePlainText), asCopy = true)) { heard(runCatching { read(it) }.getOrNull()) } }
    }

    @Composable override fun packer(picked: (install: () -> Unit) -> Unit): () -> Unit {
        val heard by rememberUpdatedState(picked)
        return { pick(UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeZIP), asCopy = true)) { heard { packs.install(it) } } }
    }

    /** The phone may let the app read [file] only between start and stop. */
    private fun read(file: NSURL): String {
        val asked = file.startAccessingSecurityScopedResource()
        try { return fs.read(file.path!!.toPath()) { readUtf8() } } finally { if (asked) file.stopAccessingSecurityScopedResource() }
    }

    private fun pick(picker: UIDocumentPickerViewController, then: (NSURL) -> Unit) {
        picking = Picking { picking = null; if (it != null) then(it) }
        picker.delegate = picking
        show(picker)
    }

    /** If the screen went dark, a recording would stop. */
    @Composable override fun StayAwake(on: Boolean) = DisposableEffect(on) {
        UIApplication.sharedApplication.idleTimerDisabled = on
        onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
    }

    override val carries get() = true
    override fun carry(run: ShelfRun) = shelf.carry(run)

    override val plays get() = true
    /** Made only once the learner has tapped to watch, and gone with the player. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Composable override fun Player(w: Watching, page: String, modifier: Modifier) {
        LaunchedEffect(w) { w.follow() }
        val made = remember(page) { VideoPage(page) }
        // Touches and VoiceOver go straight to YouTube's own buttons.
        key(made) { UIKitView({ made.view }, modifier, properties = UIKitInteropProperties(interactionMode = UIKitInteropInteractionMode.NonCooperative, isNativeAccessibilityEnabled = true)) }
        DisposableEffect(made) {
            w.run = made::run
            // Nothing plays on while the learner is elsewhere.
            val watch = NSNotificationCenter.defaultCenter.addObserverForName(UIApplicationDidEnterBackgroundNotification, null, NSOperationQueue.mainQueue) { made.rest() }
            onDispose { NSNotificationCenter.defaultCenter.removeObserver(watch); w.run = null; made.close() }
        }
    }

    override fun share(text: String) = show(UIActivityViewController(activityItems = listOf(text), applicationActivities = null))
    override fun copy(text: String) { UIPasteboard.generalPasteboard.string = text }
    /** An iPhone has no way to ask which apps know a word. */
    override fun lookUp(word: String): (() -> Unit)? = null
    override val voiceHelp get() = Prompts.VOICE
    override val bengaliVoiceHelp get() = Prompts.VOICE_BENGALI
    override val voiceButton get() = Prompts.SETTINGS
    /** Voices are added in the phone's settings. An app may only open its own page there. */
    override fun installVoice() = openPhoneSettings()
    override val sayFirst get() = AskPhone.sayFirst
    override val appSettings: () -> Unit = { openPhoneSettings() }
    /** A backup may bring other reminders or other days of practice. */
    override fun remind() = plan()
    override val reminds get() = Nudge.ON_IPHONE

    /** Puts [screen] over whatever is on top. False if there is nothing to put it over. */
    private fun show(screen: UIViewController): Boolean {
        var top = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return false
        while (true) top = top.presentedViewController ?: break
        top.presentViewController(screen, animated = true, completion = null)
        return true
    }
}

/** Opens the phone's settings for this app, where voices are added and notifications turned on. */
internal fun openPhoneSettings() {
    NSURL.URLWithString(UIApplicationOpenSettingsURLString)?.let { UIApplication.sharedApplication.openURL(it, emptyMap<Any?, Any>(), null) }
}

/** Hears once what was picked: a file, or null if the learner thought better of it. */
private class Picking(private val picked: (NSURL?) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) = picked(didPickDocumentsAtURLs.firstOrNull() as? NSURL)
    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = picked(null)
}
