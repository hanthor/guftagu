package app.guftagu

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The copies the app keeps of the learner's own photos: small, upright, in the order they were taken, and with nothing of what the camera noted. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoFilesTest {
    @get:Rule val folder = TemporaryFolder()

    /** A photo with its left half red, which the camera says was held as [how], and when it was [taken]. */
    private fun photo(how: Int, taken: String, w: Int = 400, h: Int = 200): ByteArray {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE); for (x in 0 until w / 2) for (y in 0 until h) setPixel(x, y, Color.RED) }
        val jpg = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 95, it) }.toByteArray()
        val tiff = ByteBuffer.allocate(8 + 2 + 24 + 4 + 2 + 12 + 4 + 20).order(ByteOrder.LITTLE_ENDIAN)
        tiff.put("II".toByteArray()).putShort(42).putInt(8)
        tiff.putShort(2); tiff.putShort(0x0112).putShort(3).putInt(1).putShort(how.toShort()).putShort(0); tiff.putShort(0x8769.toShort()).putShort(4).putInt(1).putInt(38); tiff.putInt(0)
        tiff.putShort(1); tiff.putShort(0x9003.toShort()).putShort(2).putInt(20).putInt(56); tiff.putInt(0); tiff.put("$taken\u0000".toByteArray())
        val note = "Exif\u0000\u0000".toByteArray() + tiff.array(); val n = note.size + 2
        return jpg.copyOfRange(0, 2) + byteArrayOf(0xff.toByte(), 0xe1.toByte(), (n shr 8).toByte(), n.toByte()) + note + jpg.copyOfRange(2, jpg.size)
    }
    private val dir get() = File(folder.root, "photos")

    @Test fun copiesAreUprightInOrderAndSayNothingElse() {
        val files = PhotoFiles(dir); val later = photo(1, "2026:12:30 12:00:00"); val first = photo(6, "2026:12:30 09:00:00")
        val names = files.keep(listOf(later, first)) { it.inputStream() }; assertEquals(2, names.size); assertTrue(names.all(Shared::mine))
        val turned = files.image(names[0])!!; assertEquals(200 to 400, turned.width to turned.height); assertTrue("what was left is on top", Color.red(turned.getPixel(100, 50)) > 200); assertTrue(Color.blue(turned.getPixel(100, 350)) > 200)
        assertEquals(400, files.image(names[1])!!.width)
        for (f in dir.listFiles()!!) { val text = f.readBytes().toString(Charsets.ISO_8859_1); assertFalse("2026:12:30" in text); assertFalse("Exif" in text) }
    }

    @Test fun aBigOneIsMadeSmallerAndWhatCannotBeReadIsLeftOut() {
        val files = PhotoFiles(dir); val names = files.keep(listOf(photo(1, "2026:12:30 12:00:00", 3000, 1500), "not a photo".toByteArray())) { it.inputStream() }
        assertEquals(1280, files.image(names.single())!!.width); assertEquals(640, files.image(names.single())!!.height)
        // The folder first: asked for a file that is gone, Robolectric makes an empty one.
        files.drop(names + "mine/../photos"); assertEquals(0, dir.listFiles()!!.size); assertNull(files.image(names.single())); assertNull(files.image("mine/../secret"))
    }
}
