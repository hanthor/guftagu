package app.guftagu

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.File
import java.io.InputStream
import java.security.SecureRandom

/**
 * The app's copies of the learner's own photos, in [dir], which no backup takes. Each is made smaller and written anew, so nothing of what the camera noted comes along: not where it was taken, nor when.
 */
class PhotoFiles(private val dir: File) {
    /** Keeps a copy of each of [all] that can be read, and gives their names in the order the photos were taken. Those that don't say when stay where they were chosen. */
    fun <T> keep(all: List<T>, open: (T) -> InputStream?): List<String> {
        val kept = all.mapNotNull { one -> runCatching { keep { open(one) ?: error("gone") } }.getOrNull() }
        return (if (kept.all { it.second != null }) kept.sortedBy { it.second } else kept).map { it.first }
    }

    private fun keep(open: () -> InputStream): Pair<String, String?> {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, size) }
        check(size.outWidth > 0 && size.outHeight > 0) { "not a picture" }
        // Halved while reading until it is less than twice as large as it will be, so that a big one fits in memory.
        val small = BitmapFactory.Options().apply { inSampleSize = 1; while (maxOf(size.outWidth, size.outHeight) / (inSampleSize * 2) >= SIDE) inSampleSize *= 2 }
        val read = open().use { BitmapFactory.decodeStream(it, null, small) } ?: error("not a picture")
        val said = runCatching { open().use { ExifInterface(it) } }.getOrNull()
        val scale = minOf(1f, SIDE.toFloat() / maxOf(read.width, read.height))
        val turned = Bitmap.createBitmap(read, 0, 0, read.width, read.height, Matrix().apply { postScale(scale, scale); upright(said?.getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) ?: 1) }, true)
        val name = Shared.name(ByteArray(8).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) })
        dir.mkdirs(); val file = file(name); val half = File(dir, "${file.name}.tmp")
        try { half.outputStream().use { check(turned.compress(Bitmap.CompressFormat.JPEG, 85, it)) }; check(half.renameTo(file)) } finally { half.delete() }
        return name to said?.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)?.takeIf { it.isNotBlank() }
    }
    /** Turns it the way the camera was held. */
    private fun Matrix.upright(how: Int) {
        when (how) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
        }
    }

    fun image(name: String): Bitmap? = if (Shared.mine(name)) BitmapFactory.decodeFile(file(name).path) else null
    fun drop(names: Collection<String>) = names.filter(Shared::mine).forEach { file(it).delete() }
    private fun file(name: String) = File(dir, "${Shared.file(name)}.jpg")

    private companion object { /** The longer side of a copy, in pixels. */ const val SIDE = 1280 }
}
