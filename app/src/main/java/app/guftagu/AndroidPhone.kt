package app.guftagu

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

val FONTS = Fonts(FontFamily(Font(R.font.noto_nastaliq)), FontFamily(Font(R.font.mukta), Font(R.font.mukta_bold, FontWeight.Bold)))

/** Android's file pickers, share sheet and settings, for the shared screens. [context] is the activity they open from. */
class AndroidPhone(private val context: Context, private val packs: Packs) : Phone {
    @Composable override fun saver(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) done(runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text().encodeToByteArray()) } }.isSuccess)
        }
        return launcher::launch
    }

    @Composable override fun opener(done: (String?) -> Unit): () -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) done(runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }.getOrNull())
        }
        return { launcher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
    }

    @Composable override fun packer(picked: (install: () -> Unit) -> Unit): () -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) picked { context.contentResolver.openInputStream(uri)!!.use { packs.install(it) } }
        }
        return { launcher.launch(arrayOf("application/zip", "application/octet-stream")) }
    }

    /** If the screen went dark, a recording would stop. */
    @Composable override fun StayAwake(on: Boolean) { val v = LocalView.current; DisposableEffect(on) { v.keepScreenOn = on; onDispose { v.keepScreenOn = false } } }

    override fun share(text: String) = runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }.isSuccess
    override fun copy(text: String) = context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Guftagu", text))

    override fun lookUp(word: String): (() -> Unit)? {
        val ask = Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain").putExtra(Intent.EXTRA_PROCESS_TEXT, word).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        if (context.packageManager.queryIntentActivities(ask, 0).isEmpty()) return null
        return { context.startActivity(Intent.createChooser(ask, null)) }
    }

    override fun installVoice() {
        runCatching { context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
            .onFailure { runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) } }
    }

    override fun remind() = Reminder(context).schedule()
}
