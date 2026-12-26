package app.guftagu

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/**
 * Local-only storage for pairing keys, remembered peers, nurturer profile, and private audio stories.
 * Everything lives under `context.noBackupFilesDir/nurturer/` so nothing leaks into cloud backups,
 * `filesDir/packs/`, or `progress.json`.
 */
class AndroidPrivateLibrary(
    context: Context,
    val rootDir: File = File(context.noBackupFilesDir, "nurturer"),
) : PrivateLibrary {
    private val storiesDir = File(rootDir, "stories")
    private val stagingDir = File(rootDir, "staging")
    private val ephemeralDir = File(rootDir, "ephemeral")
    private val peersFile = File(rootDir, "peers.json")
    private val profileFile = File(rootDir, "profile.json")
    private val keyFile = File(rootDir, "device.key")

    private val _stories = mutableStateListOf<PrivateStory>()
    private val _peers = mutableStateListOf<PeerInfo>()
    private var _profile by mutableStateOf(NurturerProfile())

    init {
        rootDir.mkdirs()
        storiesDir.mkdirs()
        stagingDir.mkdirs()
        ephemeralDir.mkdirs()
        clearEphemeral()
        reload()
    }

    override val clips: List<Clip> get() = _stories.map { it.toClip() }
    override val stories: List<PrivateStory> get() = _stories
    override val peers: List<PeerInfo> get() = _peers
    override val profile: NurturerProfile get() = _profile

    fun reload() {
        _profile = runCatching { NurturerProfile.decode(profileFile.readText()) }.getOrDefault(NurturerProfile())
        _peers.clear()
        _peers += runCatching { PeerInfo.decodeList(peersFile.readText()) }.getOrDefault(emptyList())
        _stories.clear()
        storiesDir.listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.name }?.forEach { dir ->
            val meta = File(dir, "story.json")
            if (meta.isFile) {
                runCatching { PrivateStory.decode(meta.readText()) }.onSuccess { st ->
                    if (File(st.audioFile).isFile) _stories += st
                }
            }
        }
        _stories.sortByDescending { it.createdAt }
    }

    fun loadOrCreateSecretKeyBytes(generate: () -> ByteArray): ByteArray {
        if (keyFile.isFile) {
            val existing = keyFile.readBytes()
            if (existing.size == 32) return existing
        }
        val created = generate()
        writeAtomic(keyFile, created)
        return created
    }

    override fun saveProfile(profile: NurturerProfile) {
        _profile = profile
        writeAtomic(profileFile, NurturerProfile.encode(profile).encodeToByteArray())
    }

    override fun savePeer(peer: PeerInfo) {
        _peers.removeAll { it.id == peer.id }
        _peers.add(0, peer)
        writeAtomic(peersFile, PeerInfo.encodeList(_peers).encodeToByteArray())
    }

    override fun removePeer(peerId: String) {
        if (_peers.removeAll { it.id == peerId }) {
            writeAtomic(peersFile, PeerInfo.encodeList(_peers).encodeToByteArray())
        }
    }

    override fun saveStory(story: PrivateStory): PrivateStory {
        val safeId = requireSafeStoryId(story.id)
        val dir = File(storiesDir, safeId).apply { mkdirs() }
        val ext = story.audioExt.ifBlank { "m4a" }.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "m4a" }
        val targetAudio = File(dir, "audio.$ext")
        val srcAudio = File(story.audioFile)
        if (srcAudio.isFile && srcAudio.canonicalPath != targetAudio.canonicalPath) {
            val tmp = File(dir, "audio.$ext.tmp")
            srcAudio.inputStream().use { input -> tmp.outputStream().use { output -> input.copyTo(output) } }
            if (!tmp.renameTo(targetAudio)) {
                tmp.copyTo(targetAudio, overwrite = true)
                tmp.delete()
            }
        }
        val digest = if (story.sha256.isNotBlank()) story.sha256 else if (targetAudio.isFile) sha256Hex(targetAudio) else ""
        val clarDir = File(dir, "clarifications")
        val keptClarFiles = mutableSetOf<String>()
        val storedClars = story.clarifications.mapNotNull { clar ->
            val safeClarId = runCatching { requireSafeClarId(clar.id) }.getOrNull() ?: return@mapNotNull null
            val clarExt = clar.audioExt.ifBlank { "m4a" }.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "m4a" }
            val targetClar = File(clarDir, "$safeClarId.$clarExt")
            val srcClar = File(clar.audioFile)
            if (srcClar.isFile && srcClar.canonicalPath != targetClar.canonicalPath) {
                clarDir.mkdirs()
                val tmp = File(clarDir, "$safeClarId.$clarExt.tmp")
                srcClar.inputStream().use { input -> tmp.outputStream().use { output -> input.copyTo(output) } }
                if (!tmp.renameTo(targetClar)) {
                    tmp.copyTo(targetClar, overwrite = true)
                    tmp.delete()
                }
            }
            if (!targetClar.isFile) return@mapNotNull null
            keptClarFiles += targetClar.name
            val clarDigest = if (clar.sha256.isNotBlank()) clar.sha256 else sha256Hex(targetClar)
            clar.copy(id = safeClarId, audioFile = targetClar.absolutePath, audioExt = clarExt, sha256 = clarDigest)
        }
        if (clarDir.isDirectory) {
            clarDir.listFiles()?.forEach { f ->
                if (f.isFile && f.name !in keptClarFiles) f.delete()
            }
        }
        val stored = story.copy(
            id = safeId,
            audioFile = targetAudio.absolutePath,
            audioExt = ext,
            sha256 = digest,
            clarifications = storedClars,
        )
        writeAtomic(File(dir, "story.json"), PrivateStory.encode(stored).encodeToByteArray())
        _stories.removeAll { it.id == stored.id }
        _stories.add(0, stored)
        _stories.sortByDescending { it.createdAt }
        return stored
    }

    fun storyDir(id: String): File = File(storiesDir, requireSafeStoryId(id)).apply { mkdirs() }

    fun clarificationFile(storyId: String, clarId: String, ext: String): File {
        val safeStory = requireSafeStoryId(storyId)
        val safeClar = requireSafeClarId(clarId)
        val cleanExt = ext.ifBlank { "m4a" }.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "m4a" }
        return File(File(storyDir(safeStory), "clarifications").apply { mkdirs() }, "$safeClar.$cleanExt")
    }

    override fun saveClarification(storyId: String, clarification: WordClarification): WordClarification {
        val safeId = requireSafeStoryId(storyId)
        val safeClarId = requireSafeClarId(clarification.id)
        val cleanExt = clarification.audioExt.ifBlank { "m4a" }.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "m4a" }
        val target = clarificationFile(safeId, safeClarId, cleanExt)
        val src = File(clarification.audioFile)
        if (src.isFile && src.canonicalPath != target.canonicalPath) {
            val tmp = File(target.parentFile, "${target.name}.tmp")
            src.inputStream().use { input -> tmp.outputStream().use { output -> input.copyTo(output) } }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
        val digest = if (clarification.sha256.isNotBlank()) clarification.sha256 else if (target.isFile) sha256Hex(target) else ""
        val stored = clarification.copy(id = safeClarId, audioFile = target.absolutePath, audioExt = cleanExt, sha256 = digest)
        val idx = _stories.indexOfFirst { it.id == safeId }
        if (idx >= 0) {
            val current = _stories[idx]
            val updated = current.copy(clarifications = current.clarifications.filterNot { it.id == safeClarId } + stored)
            _stories[idx] = updated
            writeAtomic(File(File(storiesDir, safeId), "story.json"), PrivateStory.encode(updated).encodeToByteArray())
        }
        return stored
    }

    override fun deleteClarification(storyId: String, clarificationId: String) {
        val safeId = requireSafeStoryId(storyId)
        val safeClarId = requireSafeClarId(clarificationId)
        val idx = _stories.indexOfFirst { it.id == safeId }
        if (idx < 0) return
        val current = _stories[idx]
        val removed = current.clarifications.filter { it.id == safeClarId }
        if (removed.isEmpty()) return
        val clarDir = File(File(storiesDir, safeId), "clarifications").canonicalPath
        removed.forEach { clar ->
            val f = File(clar.audioFile)
            if (f.isFile && runCatching { f.canonicalPath.startsWith(clarDir) }.getOrDefault(false)) f.delete()
        }
        val updated = current.copy(clarifications = current.clarifications.filterNot { it.id == safeClarId })
        _stories[idx] = updated
        writeAtomic(File(File(storiesDir, safeId), "story.json"), PrivateStory.encode(updated).encodeToByteArray())
    }

    override fun saveSketch(storyId: String, sketch: SketchData) {
        val safeId = requireSafeStoryId(storyId)
        val idx = _stories.indexOfFirst { it.id == safeId }
        if (idx < 0) return
        val updated = _stories[idx].copy(sketch = sketch)
        _stories[idx] = updated
        writeAtomic(File(File(storiesDir, safeId), "story.json"), PrivateStory.encode(updated).encodeToByteArray())
    }

    /** Returns a sanitized file path inside `noBackupFilesDir/nurturer/ephemeral/`. */
    fun ephemeralAudioFile(key: String, ext: String): File {
        val cleanKey = key.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(48).ifBlank { "panel" }
        val cleanExt = ext.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "m4a" }
        ephemeralDir.mkdirs()
        return File(ephemeralDir, "$cleanKey.$cleanExt")
    }

    override fun clearEphemeral() {
        ephemeralDir.listFiles()?.forEach { f -> runCatching { if (f.isFile) f.delete() else f.deleteRecursively() } }
    }

    override fun markSent(id: String) {
        val safeId = requireSafeStoryId(id)
        val idx = _stories.indexOfFirst { it.id == safeId }
        if (idx < 0) return
        val updated = _stories[idx].copy(sent = true)
        _stories[idx] = updated
        writeAtomic(File(File(storiesDir, safeId), "story.json"), PrivateStory.encode(updated).encodeToByteArray())
    }

    override fun delete(id: String) {
        val safeId = requireSafeStoryId(id)
        _stories.removeAll { it.id == safeId }
        File(storiesDir, safeId).deleteRecursively()
    }

    override fun story(id: String): PrivateStory? = _stories.find { it.id == id }

    override fun outbox(): List<PrivateStory> = _stories.filter { it.source == StorySource.NURTURER && !it.sent }

    /** Copies a picked/shared audio URI into staging while enforcing 50 MB and 30 min caps. */
    fun stageImport(uri: Uri, resolver: ContentResolver): Result<AudioImport> = runCatching {
        val display = queryDisplayName(resolver, uri) ?: "recording.m4a"
        val mime = resolver.getType(uri).orEmpty()
        val ext = guessExt(display, mime)
        stagingDir.mkdirs()
        val outFile = File(stagingDir, "import_${UUID.randomUUID().toString().take(8)}.$ext")
        var total = 0L
        val buf = ByteArray(16 * 1024)
        resolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output ->
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > PairProtocol.MAX_AUDIO_BYTES) {
                        outFile.delete()
                        throw IllegalArgumentException("That recording is over 50 MB.")
                    }
                    output.write(buf, 0, n)
                }
            }
        } ?: throw IllegalStateException("Could not open that audio file.")
        if (total == 0L) {
            outFile.delete()
            throw IllegalArgumentException("That audio file is empty.")
        }
        val seconds = AudioDecoder.probeDurationSeconds(outFile.absolutePath)
        if (seconds > PairProtocol.MAX_AUDIO_SECONDS) {
            outFile.delete()
            throw IllegalArgumentException("That recording is over 30 minutes.")
        }
        AudioImport(outFile.absolutePath, ext, display, total, seconds.coerceAtLeast(1f))
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun guessExt(display: String, mime: String): String {
        val fromName = display.substringAfterLast('.', "").lowercase().filter { it.isLetterOrDigit() }
        if (fromName in setOf("m4a", "mp3", "wav", "ogg", "opus", "aac", "3gp", "mp4")) return fromName
        return when {
            "ogg" in mime || "opus" in mime -> "ogg"
            "mpeg" in mime || "mp3" in mime -> "mp3"
            "wav" in mime -> "wav"
            "3gpp" in mime -> "3gp"
            "aac" in mime -> "aac"
            else -> "m4a"
        }
    }

    companion object {
        private val SAFE_STORY_ID = Regex("^private_[A-Za-z0-9_-]{1,64}$")
        private val SAFE_CLAR_ID = Regex("^[A-Za-z0-9_-]{1,64}$")

        fun requireSafeStoryId(id: String): String {
            require(SAFE_STORY_ID.matches(id)) { "Invalid private story id: $id" }
            return id
        }

        fun requireSafeClarId(id: String): String {
            require(SAFE_CLAR_ID.matches(id)) { "Invalid clarification id: $id" }
            return id
        }

        fun sha256Hex(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        private fun writeAtomic(file: File, bytes: ByteArray) {
            file.parentFile?.mkdirs()
            val atomic = AtomicFile(file)
            val out = atomic.startWrite()
            try {
                out.write(bytes)
                atomic.finishWrite(out)
            } catch (e: Exception) {
                atomic.failWrite(out)
                throw e
            }
        }
    }
}
