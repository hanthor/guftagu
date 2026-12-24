package app.guftagu

import okio.FileSystem
import okio.Path
import okio.SYSTEM

/**
 * The learner's progress, kept in [file]. A write cut short leaves the last one whole. If what is there can't be read, the learner starts anew,
 * and the old file is moved to a name of its own before anything is written, so that it can still be rescued.
 */
fun storeIn(file: Path, today: () -> Long = ::deviceDay): Store {
    val fs = FileSystem.SYSTEM
    val folder = file.parent!!
    val name = file.name.removeSuffix(".json")
    val text = runCatching { fs.read(file) { readUtf8() } }.getOrNull()
    var spoilt = false
    return Store(text, today) { json -> runCatching {
        fs.createDirectories(folder)
        if (spoilt) {
            fs.atomicMove(file, generateSequence(1) { it + 1 }.map { folder / "$name-unread-$it.json" }.first { !fs.exists(it) })
            spoilt = false
        }
        val fresh = folder / "${file.name}.new"
        fs.write(fresh) { writeUtf8(json) }
        fs.atomicMove(fresh, file)
    } }.also { spoilt = if (text == null) fs.exists(file) else it.unread }
}
