package app.guftagu

import kotlinx.serialization.json.*
import kotlin.test.*

/** The backup format in docs/backup-format.md. These tests run the shared code on the JVM, in JavaScript and on an iPhone simulator, with the same file. They don't cover the iPhone app's own buttons and file pickers for it. */
class BackupTest {
    private val text = testFiles.getValue("backup-1.11.json")
    private val file = Json.parseToJsonElement(text).jsonObject
    /** Wednesday 24 December 2025. */
    private val today = 20446L
    private fun phone(backup: String) = Store(null, { today }) {}.apply { restore(backup) }

    /** What [e] says, however its numbers and spaces are written. */
    private fun plain(e: JsonElement): Any = when (e) {
        is JsonObject -> e.mapValues { plain(it.value) }
        is JsonArray -> e.map(::plain)
        is JsonPrimitive -> if (e.isString) e.content else e.doubleOrNull ?: e.boolean
    }

    private fun assertSame(a: Store, b: Store) {
        assertEquals(a.memory.toMap(), b.memory.toMap()); assertEquals(a.days.toMap(), b.days.toMap()); assertEquals(a.settings, b.settings)
        assertEquals(a.finished.toMap(), b.finished.toMap()); assertEquals(a.scriptMisses.toMap(), b.scriptMisses.toMap()); assertEquals(a.heard.toMap(), b.heard.toMap())
        assertEquals(a.kept.toMap(), b.kept.toMap()); assertEquals(a.told.toMap(), b.told.toMap()); assertEquals(a.looked, b.looked); assertEquals(a.scenes.toMap(), b.scenes.toMap()); assertEquals(a.talks.toMap(), b.talks.toMap())
        assertEquals(a.streak(), b.streak())
    }

    @Test fun restoringAnExportChangesNothing() {
        val first = phone(text)
        assertEquals(Memory(4.546029441066126, 5.108058534895454, 20444, 20449, 2, 0), first.memory["mehmaan0:P"])
        assertEquals(Nudges(1110, setOf(1, 2, 3, 6), true, 3, true, true, 8, 22, true), first.settings.nudges)
        assertEquals(DayLog(9, 7, 5, 62, setOf("talk:mehmaan", "script:3")), first.days[20439])
        assertEquals(4, first.streak(), "over three days off, up to the Tuesday that was missed")
        val second = phone(first.export()); assertSame(first, second)
        assertSame(first, phone(second.export()))
    }

    @Test fun whatIsWrittenIsTheDocumentedFormat() = assertEquals(plain(file), plain(Json.parseToJsonElement(phone(text).export())))

    @Test fun missingOptionalFieldsStillLoad() {
        val whole = phone(text)
        for (key in listOf("version", "heard", "kept", "told", "looked", "scenes")) phone(JsonObject(file - key).toString()).let {
            assertEquals(whole.memory.toMap(), it.memory.toMap(), key); assertEquals(whole.days.toMap(), it.days.toMap(), key); assertEquals(whole.settings, it.settings, key) }
        val set = file.getValue("settings").jsonObject
        fun settings(o: Map<String, JsonElement>) = phone(JsonObject(file + ("settings" to JsonObject(o))).toString()).settings
        val needed = setOf("ur", "hi", "ro", "f", "new", "voice", "hour", "welcomed")
        for (key in set.keys - needed - "nudges") assertEquals(whole.settings.nudges, settings(set - key).nudges, key)
        assertEquals(Settings(showRo = false, feminine = true, newPerDay = 5, voice = "hi", welcomed = true, nudges = Nudges(practice = 18 * 60)), settings(set.filterKeys { it in needed }))
        assertEquals(whole.settings, settings(set + ("later" to JsonPrimitive(1))), "a field from a later version is passed over")
        for (key in needed) assertFails(key) { settings(set - key) }
    }

    @Test fun withoutARequiredFieldNothingChanges() {
        val s = phone(text)
        for (key in listOf("memory", "days", "finished", "misses", "settings")) { assertFails(key) { s.restore(JsonObject(file - key).toString()) }; assertSame(phone(text), s) }
    }
}
