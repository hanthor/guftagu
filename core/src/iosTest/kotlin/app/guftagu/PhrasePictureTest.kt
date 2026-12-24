@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import kotlinx.cinterop.*
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM
import platform.CoreGraphics.*
import platform.Foundation.NSData
import platform.Foundation.NSProcessInfo
import platform.UIKit.UIImage
import kotlin.math.abs
import kotlin.test.*

/** The picture in a phrase card. [PhrasePicture.attachment] is untested: iOS may want an app around it. */
class PhrasePictureTest {
    /** The app's own typeface; build.gradle.kts says where it is. */
    private val font = FileSystem.SYSTEM.read(assertNotNull(NSProcessInfo.processInfo.environment["NASTALIQ"] as? String, "NASTALIQ should be the path of the font").toPath()) { readByteArray() }
    private val picture = PhrasePicture(font)
    private val lines = Content { testFiles.getValue(it) }.phrases.values.flatMap { p -> listOf(false, true).map { p.line.forSpeaker(it).ur } }.distinct()

    private class Pixels(val w: Int, val h: Int, private val rgba: UByteArray) {
        /** Whether the pixel is [rgb], give or take what a change of colour space does. */
        fun near(x: Int, y: Int, rgb: Int) = (0..2).all { abs(rgba[(y * w + x) * 4 + it].toInt() - (rgb shr (16 - 8 * it) and 255)) <= 6 }
    }

    private fun pixels(png: NSData): Pixels {
        val image = assertNotNull(UIImage.imageWithData(png)?.CGImage)
        val w = CGImageGetWidth(image).toInt(); val h = CGImageGetHeight(image).toInt()
        val rgba = UByteArray(w * h * 4)
        rgba.usePinned {
            val space = CGColorSpaceCreateDeviceRGB()
            val to = assertNotNull(CGBitmapContextCreate(it.addressOf(0), w.convert(), h.convert(), 8u, (w * 4).convert(), space, CGImageAlphaInfo.kCGImageAlphaPremultipliedLast.value))
            CGContextDrawImage(to, CGRectMake(0.0, 0.0, w.toDouble(), h.toDouble()), image)
            CGContextRelease(to); CGColorSpaceRelease(space)
        }
        return Pixels(w, h, rgba)
    }

    @Test fun aLineIsDrawnWhole() {
        val couplets = lines.filter { '\n' in it }
        for (line in listOf(lines.first(), (lines - couplets).maxBy { it.length }, couplets.maxBy { it.length })) {
            val p = pixels(assertNotNull(picture.png(line), line))
            assertEquals(1024 to 512, p.w to p.h)
            assertTrue((0 until p.h).any { y -> (0 until p.w).any { x -> p.near(x, y, 0x1F3A4D) } }, "No ink: $line")
            // Ink on the edge would mean that some of it was cut off.
            for (x in 0 until p.w) for (y in listOf(0, p.h - 1)) assertTrue(p.near(x, y, 0xFAF6EE), "$x,$y: $line")
            for (y in 0 until p.h) for (x in listOf(0, p.w - 1)) assertTrue(p.near(x, y, 0xFAF6EE), "$x,$y: $line")
        }
    }

    @Test fun everyPhraseFits() { for (line in lines) assertNotNull(picture.png(line), line) }

    @Test fun whatDoesNotFitGetsNoPicture() {
        val half = List(16) { "کتاب" }.joinToString(" ")
        assertNotNull(picture.png("$half $half"))
        assertNull(picture.png("$half\n$half"), "Half a couplet may not go on to a second line")
        assertNull(picture.png(List(400) { "کتاب" }.joinToString(" ")))
        for (blank in listOf("", " ", "\n")) assertNull(picture.png(blank))
    }

    @Test fun aFontThatCannotBeReadGivesNoPicture() {
        for (bad in listOf(ByteArray(0), ByteArray(1000) { it.toByte() })) {
            assertNull(PhrasePicture(bad).png(lines.first()))
            assertNull(PhrasePicture(bad).attachment(lines.first()))
        }
    }
}
