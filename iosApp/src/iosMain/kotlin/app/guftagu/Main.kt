package app.guftagu

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.window.ComposeUIViewController
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM
import platform.Foundation.NSBundle
import platform.UIKit.UIViewController

/** The whole app, for Swift to put on screen. */
@OptIn(ExperimentalTime::class)
fun mainViewController(): UIViewController {
    val content = Content { bundled("assets/$it").decodeToString() }
    // The phone has a good Devanagari typeface of its own; Nastaliq needs ours.
    val fonts = Fonts(FontFamily(Font("noto_nastaliq", bundled("noto_nastaliq.ttf"))), FontFamily.Default)
    val day = Clock.System.todayIn(TimeZone.currentSystemDefault()).toEpochDays()
    return ComposeUIViewController { App(content, day, fonts) }
}

/** A file Xcode copied into the app from the Android project. */
private fun bundled(name: String) = FileSystem.SYSTEM.read(NSBundle.mainBundle.resourcePath!!.toPath() / name) { readByteArray() }
