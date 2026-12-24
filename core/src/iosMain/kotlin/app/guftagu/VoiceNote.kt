@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import androidx.compose.runtime.*
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.*

private fun folder(kind: NSSearchPathDirectory) = NSSearchPathForDirectoriesInDomains(kind, NSUserDomainMask, true).first() as String

/**
 * Records the learner's own voice to the [cache] and plays it back. A recording to be kept moves to the folder [mine], which phone backups leave out, under a name with a slash.
 * Nothing leaves the phone. Ask through [Listener.withMic] first, which explains a refusal; recording without leave only fails.
 */
class VoiceNote(
    private val allowed: MicLeave = AskPhone, private val cache: String = folder(NSCachesDirectory), private val mine: String = folder(NSApplicationSupportDirectory) + "/mine",
    private val gear: Gear = PhoneGear, private val turns: Turns = phoneTurns,
) : Recording {
    override var recording by mutableStateOf(false)
        private set
    override var playing by mutableStateOf<String?>(null)
        private set
    /** The last recording that couldn't be played. */
    override var failed by mutableStateOf<String?>(null)
        private set
    private var recorder: Tape? = null
    private var player: Tape? = null
    private val files = NSFileManager.defaultManager

    // What was said before the call is kept.
    private val me = turns.join(records = true, stop = ::stop)

    override fun path(name: String) = "${if ('/' in name) mine else cache}/$name.m4a"
    private fun data(name: String) = NSData.dataWithContentsOfFile(path(name))?.takeIf { it.length > 0u }
    override fun has(name: String) = (files.attributesOfItemAtPath(path(name), null)?.get(NSFileSize)?.toString()?.toLongOrNull() ?: 0) > 0
    private fun makeFolder(path: String) = files.createDirectoryAtPath(path, true, null, null)

    /** Keeps the recording [from] as [to], in place of any before it. With [copy] the first stays too. False if there was nothing to keep. */
    override fun keep(from: String, to: String, copy: Boolean): Boolean {
        stop()
        val voice = data(from) ?: return false
        makeFolder(path(to).substringBeforeLast('/'))
        NSURL.fileURLWithPath(mine, true).setResourceValue(true, NSURLIsExcludedFromBackupKey, null)
        if (!voice.writeToFile(path(to), atomically = true)) return false
        if (!copy) files.removeItemAtPath(path(from), null)
        return true
    }
    /** Deletes every kept recording except [names], once a backup has replaced what they belonged to. */
    override fun tidy(names: Set<String>) {
        stop()
        val keep = names.map(::path).toSet()
        files.subpathsAtPath(mine).orEmpty().map { "$mine/$it" }.filter { it.endsWith(".m4a") && it !in keep }.forEach { files.removeItemAtPath(it, null) }
    }
    override fun delete(name: String) { stop(); files.removeItemAtPath(path(name), null) }

    override fun record(name: String): Boolean {
        stop()
        if (!allowed.canRecord) return false
        makeFolder(path(name).substringBeforeLast('/'))
        val r = gear.recorder(path(name)) ?: return false
        if (!turns.record(me)) return false
        if (!r.start()) { r.stop(); turns.done(me); return false }
        recorder = r; recording = true
        return true
    }

    /** Returns false if nothing usable was recorded. */
    override fun stopRecording(): Boolean {
        val r = recorder ?: return false
        recorder = null; recording = false
        val ok = r.at > 0
        r.stop()
        turns.done(me)
        return ok
    }

    override fun play(name: String) {
        stop(); failed = null
        var p: Tape? = null
        p = gear.player(path(name)) { ok -> if (player === p) { stop(); if (!ok) failed = name } }
        if (p != null && turns.play() && p.start()) { player = p; playing = name } else failed = name
    }

    override fun stop() { stopRecording(); player?.stop(); player = null; playing = null }
}
