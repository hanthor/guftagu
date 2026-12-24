package app.guftagu

import kotlin.test.*

/** Progress moves between the Android app and the web version (web/) with nothing lost. */
class WebBackupTest {
    /** backup-1.10.json is the app's own, and backup-web.json what the web version wrote after taking it in: web/test/web.test.mjs checks that. */
    @Test fun aBackupComesBackFromTheWebWhole() {
        fun load(f: String) = Store(null, { 20805L }) {}.also { it.restore(testFiles.getValue(f)) }
        val app = load("backup-1.10.json"); val web = load("backup-web.json")
        assertEquals(9, app.memory.size); assertEquals(6, app.finished.size); assertEquals(2, app.kept.size); assertEquals(2, app.told.size)
        assertEquals(app.memory.toMap(), web.memory.toMap()); assertEquals(app.days.toMap(), web.days.toMap()); assertEquals(app.finished.toMap(), web.finished.toMap())
        assertEquals(app.heard.toMap(), web.heard.toMap()); assertEquals(app.kept.toMap(), web.kept.toMap()); assertEquals(app.told.toList(), web.told.toList()); assertEquals(app.scriptMisses.toMap(), web.scriptMisses.toMap())
        assertEquals(app.settings, web.settings); assertEquals(app.export(), web.export())
    }
}
