package app.guftagu

import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM

internal expect fun testRoot(): String

actual val testFiles: Map<String, String> by lazy {
    val root = testRoot().toPath()
    val fs = FileSystem.SYSTEM
    val paths = LinkedHashMap<String, Path>()
    for ((dir, txtOnly) in listOf(
        root / "app/src/main/assets/languages/ur" to true,
        root / "core/src/commonTest/data" to false,
        root / "core/src/texts" to false,
    )) {
        if (fs.exists(dir)) {
            fs.list(dir).sorted().forEach { p ->
                if (fs.metadata(p).isRegularFile && (!txtOnly || p.name.endsWith(".txt"))) {
                    paths[p.name] = p
                }
            }
        }
    }
    val cache = HashMap<String, String>()
    object : AbstractMap<String, String>() {
        override val keys: Set<String> get() = paths.keys
        override val size: Int get() = paths.size
        override fun containsKey(key: String) = key in paths
        override fun get(key: String): String? =
            if (key !in paths) null else cache.getOrPut(key) { fs.read(paths.getValue(key)) { readUtf8() } }
        override val entries: Set<Map.Entry<String, String>>
            get() = paths.keys.map { k ->
                object : Map.Entry<String, String> {
                    override val key = k
                    override val value get() = get(k)!!
                }
            }.toSet()
    }
}
