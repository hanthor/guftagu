package app.guftagu

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Manages a user-linked backup file persisted via Android Storage Access Framework (Google Drive,
 * Nextcloud, Dropbox, or local Files) so progress stays synced automatically with zero accounts.
 */
class AndroidCloudBackup(private val context: Context) {
    private val metaFile = AtomicFile(File(context.noBackupFilesDir, "cloud-backup.json"))
    private val scheduler = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "guftagu-cloud-backup").apply { isDaemon = true } }
    private var pending: ScheduledFuture<*>? = null
    private var linkedUri: Uri? = null

    var linkedName by mutableStateOf<String?>(null)
        private set
    var lastSyncDay by mutableLongStateOf(0L)
        private set

    init {
        runCatching {
            val o = JSONObject(metaFile.readFully().decodeToString())
            val uriText = o.optString("uri", "")
            if (uriText.isNotBlank()) {
                linkedUri = Uri.parse(uriText)
                linkedName = o.optString("name", "").ifBlank { "guftagu-backup.json" }
                lastSyncDay = o.optLong("day", 0L)
            }
        }
    }

    private fun saveMeta(uri: Uri, name: String, day: Long) {
        val json = JSONObject()
            .put("uri", uri.toString())
            .put("name", name)
            .put("day", day)
            .toString()
        val out = metaFile.startWrite()
        try {
            out.write(json.encodeToByteArray())
            metaFile.finishWrite(out)
        } catch (_: Exception) {
            metaFile.failWrite(out)
        }
    }

    private fun displayName(uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null
        }
    }.getOrNull() ?: "guftagu-backup.json"

    private fun writeBytes(uri: Uri, bytes: ByteArray): Boolean = runCatching {
        val stream = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: context.contentResolver.openOutputStream(uri, "w")
            ?: return false
        stream.use { it.write(bytes) }
        true
    }.getOrDefault(false)

    fun link(uri: Uri, initialJson: String, today: Long): Boolean {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        if (!writeBytes(uri, initialJson.encodeToByteArray())) return false
        val name = displayName(uri)
        linkedUri = uri
        linkedName = name
        lastSyncDay = today
        saveMeta(uri, name, today)
        return true
    }

    fun writeNow(json: String, today: Long): Boolean {
        val uri = linkedUri ?: return false
        val ok = writeBytes(uri, json.encodeToByteArray())
        if (ok) {
            lastSyncDay = today
            saveMeta(uri, linkedName ?: "guftagu-backup.json", today)
        }
        return ok
    }

    fun scheduleAutoSync(json: String, today: Long) {
        if (linkedUri == null) return
        synchronized(this) {
            pending?.cancel(false)
            pending = scheduler.schedule({ writeNow(json, today) }, 1500L, TimeUnit.MILLISECONDS)
        }
    }

    fun readLinked(): String? {
        val uri = linkedUri ?: return null
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
        }.getOrNull()
    }

    fun unlink() {
        synchronized(this) {
            pending?.cancel(false)
            pending = null
        }
        linkedUri?.let { uri ->
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.releasePersistableUriPermission(uri, flags) }
        }
        linkedUri = null
        linkedName = null
        lastSyncDay = 0L
        runCatching { metaFile.delete() }
    }
}
