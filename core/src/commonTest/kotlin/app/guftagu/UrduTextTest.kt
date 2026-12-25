package app.guftagu

import kotlin.test.*

/** The texts of Urdu-only mode, checked on every platform the shared code runs on. */
class UrduTextTest {
    private val file = testFiles.getValue("urdu.txt")

    @Test fun iPhonePromptsHaveBothScripts() {
        assertEquals(setOf("NSMicrophoneUsageDescription", "NSSpeechRecognitionUsageDescription"), Prompts.reasons.keys)
        val words = Words(file)
        Prompts.reasons.forEach { (key, en) ->
            assertTrue(words.find(en, devanagari = false).orEmpty().any { it in '\u0621'..'\u06d3' }, "$key has no Urdu script")
            assertTrue(words.find(en, devanagari = true).orEmpty().any { it in '\u0900'..'\u097f' }, "$key has no Devanagari")
        }
    }

    @Test fun iPhoneVoiceHelpHasBothScripts() {
        val words = Words(file)
        for (en in listOf(Prompts.VOICE, Prompts.VOICE_BENGALI, Prompts.SETTINGS)) {
            assertTrue(words.find(en, devanagari = false).orEmpty().any { it in '\u0621'..'\u06d3' }, "no Urdu script: $en")
            assertTrue(words.find(en, devanagari = true).orEmpty().any { it in '\u0900'..'\u097f' }, "no Devanagari: $en")
        }
    }

    @Test fun noLatinLetterInEitherScript() {
        val latin = Regex("[A-Za-z\\u00C0-\\u024F]")
        val lines = file.lines().filter { it.isNotBlank() && !it.startsWith("#") }
        assertTrue(lines.size > 1000)
        assertEquals(emptyList(), lines.filter { latin.containsMatchIn(it.substringAfter('|').replace(Regex("%[ds]"), "")) })
    }
}
