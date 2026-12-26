package app.guftagu

import java.io.File
import kotlin.test.*

/** Whether what the iPhone app reads from its bundle is where Xcode puts it. A wrong path compiles, and some only show as silence. */
class IPhoneFilesTest {
    private val root = File("").absoluteFile.let { if (File(it, "iosApp").exists()) it else it.parentFile }
    private val project = File(root, "iosApp/iosApp.xcodeproj/project.pbxproj").readText()

    /** Every file Xcode copies from the rest of the project, by its path in the app. */
    private val bundle = Regex("/\\* (\\S+) in Resources \\*/").findAll(project.substringAfter("isa = PBXResourcesBuildPhase;").substringBefore("};")).flatMap { found ->
        val name = found.groupValues[1]
        // The app's own icons and texts have no path outside its folder.
        val path = Regex("name = ${Regex.escape(name)}; path = \\.\\./([^;]+); sourceTree = SOURCE_ROOT;").find(project)?.groupValues?.get(1) ?: return@flatMap emptySequence()
        val from = File(root, path)
        assertTrue(from.exists(), "$name: nothing at $path")
        from.walk().filter { it.isFile }.map { if (it == from) name else "$name/" + it.relativeTo(from).invariantSeparatorsPath }
    }.toSet()

    /** A source file, with the language's folder put where it is named. */
    private fun source(path: String) = File(root, path).readText().replace("\${Language.folder()}", Language.folder())

    @Test fun everyRecordingIsWhereThePlayerLooks() {
        val player = source("core/src/iosMain/kotlin/app/guftagu/ClipPlayer.kt")
        val folder = assertNotNull(Regex("pathForResource\\(clip\\.id, \"ogg\", \"([^\"]+)\"\\)").find(player), "ClipPlayer looks in another way now").groupValues[1]
        val clips = Content { File(root, "app/src/main/assets/${Language.folder()}/$it").readText() }.clips
        assertTrue(clips.isNotEmpty())
        assertEquals(emptyList(), clips.map { "$folder/${it.id}.ogg" }.filter { it !in bundle })
    }

    @Test fun everythingMainReadsIsThere() {
        val main = source("iosApp/src/iosMain/kotlin/app/guftagu/Main.kt")
        val read = Regex("\\btext\\(\"([^\"]+)\"\\)").findAll(main).map { it.groupValues[1] } + Regex("\\bfont\\(\"([^\"]+)\"").findAll(main).map { it.groupValues[1] + ".ttf" }
        assertTrue(read.count() >= 6, "Main.kt reads in another way now: ${read.toList()}")
        // "$id" stands for any name.
        read.forEach { path -> val like = Regex(path.split(Regex("\\$\\w+")).joinToString("[^/]+") { Regex.escape(it) }); assertTrue(bundle.any(like::matches), "$path isn't in the app") }
    }

    /** Main.kt leaves the language's own files to [LanguageFolder]. */
    @Test fun everythingTheLanguageFolderReadsIsThere() {
        val read = mutableListOf<String>()
        val folder = LanguageFolder { read += it; File(root, "app/src/main/assets/${Language.folder()}/$it").readText() }
        folder.content; folder.words; folder.dictionary.value
        assertTrue("urdu.txt" in read && "dictionary/words.tsv" in read)
        assertEquals(emptyList(), read.filter { "assets/${Language.folder()}/$it" !in bundle })
    }
}
