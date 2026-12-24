package app.guftagu

import okio.Buffer
import okio.BufferedSource
import okio.FileHandle
import okio.ForwardingSource
import okio.IOException
import okio.Inflater
import okio.InflaterSource
import okio.Source
import okio.buffer
import okio.use

/**
 * Hands each file in a zip to [each], and fails if one isn't what was packed. Okio's own openZip tidies names like "../x" and ignores
 * checksums, and a pack from a stranger needs both looked at.
 */
internal fun unzip(zip: FileHandle, each: (name: String, content: BufferedSource) -> Unit) {
    val size = zip.size()
    // The list of files is at the end, before a comment of at most 64 KB.
    val tail = Buffer().apply { zip.source((size - 65_557).coerceAtLeast(0)).buffer().use { it.readAll(this) } }.readByteString()
    val end = tail.lastIndexOf(END)
    if (end < 0 || end + 22 > tail.size) throw broken()
    val (count, start) = Buffer().write(tail, end + 10, 12).run { val n = readShortLe().toInt() and 0xffff; skip(4); n to number() }
    zip.source(start).buffer().use { list ->
        repeat(count) {
            if (list.readIntLe() != 0x02014b50) throw broken()
            list.skip(4)
            val flags = list.readShortLe().toInt(); val method = list.readShortLe().toInt()
            list.skip(4)
            val crc = list.readIntLe(); val packed = list.number(); list.skip(4)
            val nameLength = list.length(); val rest = list.length() + list.length()
            list.skip(8)
            val at = list.number()
            val name = list.readUtf8(nameLength); list.skip(rest)
            if (flags and 1 != 0) throw broken()
            // The file's own header repeats the name, with a length of extras that may differ.
            val skip = zip.source(at).buffer().use { h -> if (h.readIntLe() != 0x04034b50) throw broken(); h.skip(22); 30 + h.length() + h.length() }
            val raw = Slice(zip.source(at + skip), packed)
            val sum = Summed(when (method) { 0 -> raw; 8 -> InflaterSource(raw, Inflater(true)); else -> throw broken() })
            sum.buffer().use { content -> each(name, content); while (!content.exhausted()) content.skip(content.buffer.size) }
            if (sum.value != crc || raw.left != 0L) throw broken()
        }
    }
}

private val END = okio.ByteString.of(0x50, 0x4b, 5, 6)
private fun broken() = IOException("This pack is damaged.")
private fun BufferedSource.number() = readIntLe().toLong() and 0xffffffffL
private fun BufferedSource.length() = (readShortLe().toInt() and 0xffff).toLong()

/** The next [left] bytes of a file. */
private class Slice(from: Source, var left: Long) : ForwardingSource(from) {
    override fun read(sink: Buffer, byteCount: Long): Long {
        if (left == 0L) return -1
        val n = super.read(sink, minOf(byteCount, left)); if (n < 0) throw broken()
        left -= n; return n
    }
}

/** Works out the CRC-32 of what passes through. */
private class Summed(from: Source) : ForwardingSource(from) {
    private var c = -1
    val value get() = c.inv()
    private val own = Buffer()
    override fun read(sink: Buffer, byteCount: Long): Long {
        val n = super.read(own, byteCount); if (n < 0) return n
        val b = own.readByteArray()
        for (x in b) c = TABLE[(c xor x.toInt()) and 0xff] xor (c ushr 8)
        sink.write(b); return n
    }
    private companion object { val TABLE = IntArray(256) { var c = it; repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 }; c } }
}
