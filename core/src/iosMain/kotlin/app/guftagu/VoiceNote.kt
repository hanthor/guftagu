@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import androidx.compose.runtime.*
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.*
import platform.CoreAudioTypes.kAudioFormatMPEG4AAC
import platform.Foundation.*

private fun folder(kind: NSSearchPathDirectory) = NSSearchPathForDirectoriesInDomains(kind, NSUserDomainMask, true).first() as String

/**
 * Records the learner's own voice to the [cache] and plays it back. A recording to be kept moves to the folder [mine], which phone backups leave out, under a name with a slash.
 * Nothing leaves the phone. Ask through [Listener.withMic] first, which explains a refusal; recording without leave only fails.
 */
class VoiceNote(private val allowed: MicLeave = AskPhone, private val cache: String = folder(NSCachesDirectory), private val mine: String = folder(NSApplicationSupportDirectory) + "/mine") {
    var recording by mutableStateOf(false)
        private set
    var playing by mutableStateOf<String?>(null)
        private set
    /** The last recording that couldn't be played. */
    var failed by mutableStateOf<String?>(null)
        private set
    private var recorder: AVAudioRecorder? = null
    private var player: AVAudioPlayer? = null
    private var played: Played? = null
    private val files = NSFileManager.defaultManager

    // What was said before the call is kept.
    init { Audio.onCall(::stop) }

    fun path(name: String) = "${if ('/' in name) mine else cache}/$name.m4a"
    private fun data(name: String) = NSData.dataWithContentsOfFile(path(name))?.takeIf { it.length > 0u }
    fun has(name: String) = (files.attributesOfItemAtPath(path(name), null)?.get(NSFileSize)?.toString()?.toLongOrNull() ?: 0) > 0
    private fun makeFolder(path: String) = files.createDirectoryAtPath(path, true, null, null)

    /** Keeps the recording [from] as [to], in place of any before it. With [copy] the first stays too. False if there was nothing to keep. */
    fun keep(from: String, to: String, copy: Boolean = false): Boolean {
        stop()
        val voice = data(from) ?: return false
        makeFolder(path(to).substringBeforeLast('/'))
        NSURL.fileURLWithPath(mine, true).setResourceValue(true, NSURLIsExcludedFromBackupKey, null)
        if (!voice.writeToFile(path(to), atomically = true)) return false
        if (!copy) files.removeItemAtPath(path(from), null)
        return true
    }
    /** Deletes every kept recording except [names], once a backup has replaced what they belonged to. */
    fun tidy(names: Set<String>) {
        stop()
        val keep = names.map(::path).toSet()
        files.subpathsAtPath(mine).orEmpty().map { "$mine/$it" }.filter { it.endsWith(".m4a") && it !in keep }.forEach { files.removeItemAtPath(it, null) }
    }
    fun delete(name: String) { stop(); files.removeItemAtPath(path(name), null) }

    fun record(name: String): Boolean {
        stop()
        if (!allowed.canRecord) return false
        makeFolder(path(name).substringBeforeLast('/'))
        val settings = mapOf<Any?, Any?>(AVFormatIDKey to kAudioFormatMPEG4AAC, AVSampleRateKey to 44100.0, AVNumberOfChannelsKey to 1, AVEncoderBitRateKey to 96000)
        val r = runCatching { AVAudioRecorder(NSURL.fileURLWithPath(path(name)), settings, null) }.getOrNull() ?: return false
        if (!Audio.record() || !r.record()) { r.stop(); Audio.rest(); return false }
        recorder = r; recording = true
        return true
    }

    /** Returns false if nothing usable was recorded. */
    fun stopRecording(): Boolean {
        val r = recorder ?: return false
        recorder = null; recording = false
        val ok = r.currentTime > 0
        r.stop()
        Audio.rest()
        return ok
    }

    fun play(name: String) {
        stop(); failed = null
        val p = player(path(name))
        if (p == null) { failed = name; return }
        played = Played { ok -> if (player === p) { stop(); if (!ok) failed = name } }
        p.delegate = played
        if (Audio.play() && p.play()) { player = p; playing = name } else { played = null; failed = name }
    }

    fun stop() { stopRecording(); player?.stop(); player = null; played = null; playing = null }
}
