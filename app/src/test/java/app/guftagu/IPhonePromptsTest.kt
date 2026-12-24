package app.guftagu

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** iOS shows these texts itself, from files that [tr] never sees. This keeps them the same as Prompts.kt and urdu.txt. */
class IPhonePromptsTest {
    private val ios = File("../iosApp/iosApp")
    private val name = "CFBundleDisplayName"
    private val english = Prompts.reasons + (name to "Guftagu")
    private val urdu = File("src/main/assets/urdu.txt").readText()
    private val words = Words(urdu)

    private fun strings(lang: String): Map<String, String> {
        val lines = File(ios, "$lang.lproj/InfoPlist.strings").readLines().filter { it.isNotBlank() }
        return lines.associate { l ->
            val m = Regex("\"([^\"\\\\]+)\" = \"([^\"\\\\]+)\";").matchEntire(l)
            assertNotNull("$lang: $l", m)
            m!!.groupValues[1] to m.groupValues[2]
        }.also { assertEquals("$lang has a key twice", lines.size, it.size) }
    }

    @Test fun englishIsTheSameAsInPrompts() {
        val plist = File(ios, "Info.plist").readText()
        val shown = Regex("<key>(\\w+)</key>\\s*<string>([^<]*)</string>").findAll(plist).associate { it.groupValues[1] to it.groupValues[2] }
        assertEquals(english, shown.filterKeys { it in english })
        assertEquals(english, strings("en"))
    }

    @Test fun bothScriptsAreTheSameAsInUrduTxt() = listOf("ur" to false, "hi" to true).forEach { (lang, devanagari) ->
        val shown = strings(lang)
        assertEquals(lang, english.keys, shown.keys)
        Prompts.reasons.forEach { (key, en) ->
            assertNotNull(en, words.find(en, devanagari))
            assertEquals("$lang $key", words.find(en, devanagari), shown[key])
        }
        assertEquals(if (devanagari) "गुफ़्तगू" else "گفتگو", shown[name])
        assertTrue("$lang: urdu.txt spells the name differently", shown.getValue(name) in urdu)
        shown.forEach { (key, text) -> assertFalse("$lang $key: $text", Regex("[A-Za-z\\u00C0-\\u024F]").containsMatchIn(text)) }
    }

    @Test fun settingsAlwaysOfferALanguage() =
        assertTrue(Regex("<key>UIPrefersShowingLanguageSettings</key>\\s*<true/>").containsMatchIn(File(ios, "Info.plist").readText()))

    @Test fun xcodePutsAllThreeInTheApp() {
        val project = File(ios, "../iosApp.xcodeproj/project.pbxproj").readText()
        val regions = project.substringAfter("knownRegions = (").substringBefore(")").split(",").map { it.trim() }
        listOf("en", "ur", "hi").forEach {
            assertTrue(it, it in regions)
            assertTrue(it, "path = $it.lproj/InfoPlist.strings;" in project)
        }
        val resources = project.substringAfter("isa = PBXResourcesBuildPhase;").substringBefore("};")
        assertTrue("not in the Resources phase", "InfoPlist.strings in Resources" in resources)
    }

    /** What Main.kt reads from the app bundle beside the folder of content. */
    @Test fun xcodeCopiesTheFontsAndTitles() {
        val project = File(ios, "../iosApp.xcodeproj/project.pbxproj").readText()
        val resources = project.substringAfter("isa = PBXResourcesBuildPhase;").substringBefore("};")
        listOf("noto_nastaliq.ttf", "mukta.ttf", "mukta_bold.ttf", "titles.txt").forEach { name ->
            assertTrue("$name isn't in the Resources phase", "/* $name in Resources */" in resources)
            val path = Regex("name = ${Regex.escape(name)}; path = ([^;]+);").find(project)?.groupValues?.get(1)
            assertTrue("$name: nothing at $path", path != null && File(ios, "../$path").isFile)
        }
    }
}
