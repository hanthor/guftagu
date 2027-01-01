package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

// A phone, sound and downloads that do nothing, for the screens' tests on the JVM and on an iPhone simulator.

internal class FakePhone(override val reminds: Set<Nudge> = Nudge.entries.toSet()) : Phone {
    /** The player's answer, and what it was told to do. */
    var answer = "\"0,-1,0,0,0\""; val calls = mutableListOf<String>(); override var plays = true
    @Composable override fun Player(w: Watching, page: String, modifier: Modifier) { Box(modifier); LaunchedEffect(w) { w.run = { call, back -> if (call == YouTube.ASK) back(answer) else calls += call }; w.look() } }
    var file: String? = null; var name = ""; var reminded = 0
    @Composable override fun saver(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit = { name = it; file = text(); done(true) }
    @Composable override fun opener(done: (String?) -> Unit): () -> Unit = { done(file) }
    @Composable override fun packer(picked: (install: () -> Unit) -> Unit): () -> Unit = {}
    @Composable override fun StayAwake(on: Boolean) {}
    override fun share(text: String) = true
    override fun copy(text: String) {}
    override fun lookUp(word: String) = null
    override var voiceHelp = super.voiceHelp; override var voiceButton = super.voiceButton
    override fun installVoice() {}
    override var appSettings: (() -> Unit)? = null
    override var sayFirst: SayFirst? = null
    override fun remind() { reminded++ }
    /** The photos the learner picks next, or none on a phone that can't add any, and the copies deleted since. */
    var picked: List<String>? = null; val droppedPhotos = mutableListOf<String>()
    override val canAddPhotos: Boolean get() = picked != null
    @Composable override fun photoPicker(room: Int, done: (List<String>, Boolean) -> Unit): () -> Unit = { done(picked.orEmpty(), false) }
    override fun dropPhotos(names: Collection<String>) { droppedPhotos += names }
    override var canLinkCloudBackup = false
    var cloudName by mutableStateOf<String?>(null)
    var cloudDay by mutableLongStateOf(0L)
    var cloudText: String? = null
    var cloudOk = true
    override val linkedBackupName: String? get() = cloudName
    override val lastCloudSyncDay: Long get() = cloudDay
    @Composable override fun cloudLinker(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit = { n ->
        if (cloudOk) { cloudName = n; cloudText = text(); cloudDay = 20810L }
        done(cloudOk)
    }
    override fun syncCloudBackup(text: String): Boolean {
        if (!cloudOk || cloudName == null) return false
        cloudText = text; cloudDay = 20810L
        return true
    }
    override fun readCloudBackup(): String? = cloudText
    override fun unlinkCloudBackup() { cloudName = null; cloudDay = 0L }
}
internal object Mute : Speaking {
    override val voice = Voice.NONE; override val playing = -1; override val at = null; override val silent = false; override val available = false; override val audible = false
    override fun connect() {}
    override fun choose() {}
    override fun say(line: Line, slow: Boolean, after: Boolean) {}
    override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) {}
    override fun teach(line: Line, then: (() -> Unit)?) { then?.invoke() }
    override fun stop() {}
}
internal object Deaf : Listening {
    override val available = false; override val listening = false; override val problem = null
    override fun start(onHeard: (String) -> Unit) {}
    override fun stop() {}
    override fun cancel() {}
}
internal object NoTape : Recording {
    override val recording = false; override val playing = null; override val failed = null
    override fun has(name: String) = false
    override fun path(name: String) = name
    override fun keep(from: String, to: String, copy: Boolean) = false
    override fun tidy(names: Set<String>) {}
    override fun delete(name: String) {}
    override fun record(name: String) = false
    override fun stopRecording() = false
    override fun play(name: String) {}
    override fun stop() {}
}
internal object NoClips : Playing {
    override val playing = false; override val position = 0f; override val failed = false
    override fun on(clip: Clip) = false
    override fun on(clip: Clip, from: Float) = false
    override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) {}
    override fun stop() {}
}
internal object NoDownloads : Downloading {
    override val online = false; override val running = false; override val wanted = emptyList<String>(); override val current = null; override val problem = null; override val metered = false
    override val places = emptyList<Place>(); override val left = emptyList<Offer>(); override val towns = emptyList<Pair<String, Int>>(); override val queued = emptyList<Offer>(); override val progress = 0f
    override fun progress(p: Place) = 0f
    override fun from(place: String) = emptyList<Offer>()
    override fun look() {}
    override fun get(list: List<Offer>) {}
    override fun later(list: List<Offer>) {}
    override fun stop(list: List<Offer>) {}
    override fun go() {}
    override fun said(e: Throwable) = ""
}
internal object NoPost : Posting {
    override val votes = Votes(null) {}; override val open = false
    override fun yes() {}
    override fun no() {}
    override fun forget() {}
}
