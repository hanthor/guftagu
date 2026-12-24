@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package app.guftagu

import kotlinx.cinterop.*
import platform.CoreFoundation.*
import platform.CoreGraphics.*
import platform.CoreText.*
import platform.Foundation.*
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.UserNotifications.UNNotificationAttachment

/**
 * Draws the line of a phrase card in Nastaliq, which the phone's own notification text rarely is. It looks like the picture on Android.
 * [font] is the bundled typeface, as a file's bytes. Works on any thread and without the app on screen.
 */
class PhrasePicture(private val font: ByteArray) {
    /** For [PhraseNotice]: the picture of [line], or null if it can't be made. A new file every time, because the phone takes the file away when it shows the notification. */
    fun attachment(line: String): UNNotificationAttachment? {
        val png = png(line) ?: return null
        // The names say nothing of the phrase.
        val path = NSTemporaryDirectory() + "phrase-" + NSUUID().UUIDString + ".png"
        if (!png.writeToFile(path, true)) return null
        return UNNotificationAttachment.attachmentWithIdentifier("phrase-picture", NSURL.fileURLWithPath(path), null, null)
            ?: null.also { NSFileManager.defaultManager.removeItemAtPath(path, null) }
    }

    /** [line] as a PNG. Null if the font can't be read, or if the line doesn't fit whole even at the smallest size. */
    fun png(line: String): NSData? = autoreleasepool { memScoped {
        val halves = line.split('\n').filter { it.isNotBlank() }
        if (font.isEmpty() || halves.isEmpty()) return@memScoped null
        val bytes = own(font.usePinned { CFDataCreate(null, it.addressOf(0).reinterpret(), font.size.convert()) })
        val face = own(CGFontCreateWithDataProvider(own(CGDataProviderCreateWithCFData(bytes)))) ?: return@memScoped null
        val rows = generateSequence(92.0) { it - 6 }.takeWhile { it >= 38 }.firstNotNullOfOrNull { rows(halves, face, it) } ?: return@memScoped null
        draw(rows)
    } }

    /** One row of text. [ink] is what it really covers, seen from the start of its baseline; [y] is the height of that baseline. */
    private class Row(val text: CTLineRef, val ink: Ink, val y: Double)
    private class Ink(val left: Double, val bottom: Double, val width: Double, val height: Double)

    /** [halves] set at [size], the first baseline at 0. Null if they don't fit. */
    private fun MemScope.rows(halves: List<String>, face: CGFontRef, size: Double): List<Row>? {
        val font = own(CTFontCreateWithGraphicsFont(face, size, null, null)) ?: return null
        val step = CTFontGetAscent(font) + CTFontGetDescent(font) + CTFontGetLeading(font)
        val rows = mutableListOf<Row>()
        for (half in halves) {
            val setter = own(CTTypesetterCreateWithAttributedString(own(styled(half, font)))) ?: return null
            var at = 0
            while (at < half.length) {
                val count = CTTypesetterSuggestLineBreak(setter, at.convert(), W - 2 * EDGE).toInt()
                // A couplet keeps its two halves whole.
                if (count <= 0 || halves.size > 1 && count < half.length) return null
                val text = own(CTTypesetterCreateLine(setter, CFRangeMake(at.convert(), count.convert()))) ?: return null
                // Nastaliq reaches far above and below its line, and past its ends, so the letters themselves are measured.
                val ink = CTLineGetBoundsWithOptions(text, kCTLineBoundsUseGlyphPathBounds).useContents { Ink(origin.x, origin.y, this.size.width, this.size.height) }
                if (ink.width > W - EDGE) return null
                rows += Row(text, ink, -step * rows.size)
                at += count
            }
        }
        return rows.takeIf { top(it) - bottom(it) <= H - EDGE }
    }

    private fun top(rows: List<Row>) = rows.maxOf { it.y + it.ink.bottom + it.ink.height }
    private fun bottom(rows: List<Row>) = rows.minOf { it.y + it.ink.bottom }

    /** Right to left, whatever the line begins with. */
    private fun MemScope.styled(text: String, font: CTFontRef): CFAttributedStringRef? {
        val s = own(CFAttributedStringCreateMutable(null, 0)) ?: return null
        CFAttributedStringReplaceString(s, CFRangeMake(0, 0), own(CFStringCreateWithCString(null, text, kCFStringEncodingUTF8)))
        val all = CFRangeMake(0, CFAttributedStringGetLength(s))
        val leftwards = alloc<ByteVar>().also { it.value = 1 }   // kCTWritingDirectionRightToLeft
        val way = alloc<CTParagraphStyleSetting> {
            spec = kCTParagraphStyleSpecifierBaseWritingDirection
            valueSize = 1.convert()
            value = leftwards.ptr
        }
        CFAttributedStringSetAttribute(s, all, kCTFontAttributeName, font)
        CFAttributedStringSetAttribute(s, all, kCTParagraphStyleAttributeName, own(CTParagraphStyleCreate(way.ptr, 1.convert())))
        CFAttributedStringSetAttribute(s, all, kCTForegroundColorFromContextAttributeName, kCFBooleanTrue)
        return CFAttributedStringCreateCopy(null, s)
    }

    private fun MemScope.draw(rows: List<Row>): NSData? {
        val to = own(CGBitmapContextCreate(null, W.toInt().convert(), H.toInt().convert(), 8u, 0u, own(CGColorSpaceCreateDeviceRGB()), CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value)) ?: return null
        CGContextSetRGBFillColor(to, 0xFA / 255.0, 0xF6 / 255.0, 0xEE / 255.0, 1.0)
        CGContextFillRect(to, CGRectMake(0.0, 0.0, W, H))
        CGContextSetRGBFillColor(to, 0x1F / 255.0, 0x3A / 255.0, 0x4D / 255.0, 1.0)
        CGContextSetTextMatrix(to, CGAffineTransformMake(1.0, 0.0, 0.0, 1.0, 0.0, 0.0))
        val up = (H - top(rows) - bottom(rows)) / 2
        for (r in rows) {
            CGContextSetTextPosition(to, (W - r.ink.width) / 2 - r.ink.left, up + r.y)
            CTLineDraw(r.text, to)
        }
        val image = own(CGBitmapContextCreateImage(to)) ?: return null
        return UIImagePNGRepresentation(UIImage.imageWithCGImage(image))
    }

    /** Lets go of [ref] when the drawing is over. */
    private fun <T : CPointed> MemScope.own(ref: CPointer<T>?) = ref?.also { defer { CFRelease(it) } }

    private companion object { const val W = 1024.0; const val H = 512.0; const val EDGE = 56.0 }
}
