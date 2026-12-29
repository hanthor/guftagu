package app.guftagu

import kotlin.test.*
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import platform.UserNotifications.UNNotificationContent
import platform.UserNotifications.UNNotificationRequest

/**
 * A button pressed on a phrase card, as the app's notification delegate handles it. Tests have no app around them, so a stand-in takes the place of the
 * phone's notification centre, and the progress is kept in a file of its own. build.gradle.kts says where the app's files are.
 */
class CardAnswersTest {
    private class Pretend : PhraseNotice.Shade {
        val removed = mutableListOf<String>()
        val replaced = mutableListOf<Pair<String, UNNotificationContent>>()
        override fun remove(id: String) { removed += id }
        override fun replace(id: String, next: UNNotificationContent, then: () -> Unit) { replaced += id to next; then() }
    }

    private val app = assertNotNull(NSProcessInfo.processInfo.environment["APP"] as? String, "APP should be the path of app/src/main").toPath()
    private fun text(name: String) = FileSystem.SYSTEM.read(app / "assets" / Language.folder() / name) { readUtf8() }
    private val content = Content { text(it) }
    private val words = Words(text("urdu.txt"))
    private val folder = NSTemporaryDirectory().toPath() / "guftagu-cards-${NSUUID().UUIDString}"
    private val file = folder / "progress.json"
    private val today = 20810L
    private val good = PhraseNotice.action(Grade.GOOD)

    @AfterTest fun tidy() = FileSystem.SYSTEM.deleteRecursively(folder)

    private fun open() = storeIn(file) { today }.apply { update { it.copy(newPerDay = 2) } }
    private fun tongue(s: Store) = s.settings.let { Tongue(words, it.urduOnly, it.appInHi, it.hindiFirst) }
    private fun answers(s: Store) = CardAnswers({ content }, { s }, { tongue(s) }, { null })
    /** The notification of [c] with its meaning showing, which has the buttons for the marks. */
    private fun shown(c: Card, s: Store) = UNNotificationRequest.requestWithIdentifier("card", PhraseNotice.card(c, s.settings, tongue(s), true), null)
    private fun Store.listening() = PhraseCards.waiting(content, this).first { it.mode == Mode.LISTEN }
    private fun disk() = FileSystem.SYSTEM.read(file) { readUtf8() }

    /** Presses [action] on [asked], and says how many times the phone was told it was done. */
    private fun Store.press(asked: UNNotificationRequest, action: String, shade: Pretend): Int {
        var done = 0
        answers(this).answered(asked, action, shade) { done++ }
        return done
    }

    @Test fun aMarkCountsOnceAndIsOnDiskBeforeThePhoneIsTold() {
        val s = open(); val c = s.listening(); val asked = shown(c, s); val shade = Pretend()
        var onDisk: String? = null
        answers(s).answered(asked, good, shade) { onDisk = disk() }
        assertEquals(Fsrs.review(null, Grade.GOOD, today), s.memory[c.key])
        assertEquals(1, s.log().reviews)
        assertEquals(listOf("card"), shade.replaced.map { it.first })
        assertTrue(shade.removed.isEmpty())
        assertEquals(s.export(), onDisk)
        // A learner who opens the app next finds it.
        val reopened = storeIn(file) { today }
        assertEquals(s.memory[c.key], reopened.memory[c.key])
        assertEquals(1, reopened.log().reviews)
    }

    @Test fun aSecondMarkChangesNothingAndTakesTheCardAway() {
        val s = open(); val c = s.listening(); val asked = shown(c, s); val shade = Pretend()
        assertEquals(1, s.press(asked, good, shade))
        val saved = disk(); val memory = s.memory[c.key]
        for (a in Grade.entries.map(PhraseNotice::action)) assertEquals(1, s.press(asked, a, shade))
        assertEquals(memory, s.memory[c.key]); assertEquals(1, s.log().reviews); assertEquals(saved, disk())
        assertEquals(1, shade.replaced.size)
        assertEquals(Grade.entries.map { "card" }, shade.removed)
    }

    @Test fun aCardAnsweredInTheAppChangesNothing() {
        val s = open(); val c = s.listening(); val asked = shown(c, s); val shade = Pretend()
        s.grade(c, Grade.HARD)
        val saved = disk(); val memory = s.memory[c.key]
        assertEquals(1, s.press(asked, good, shade))
        assertEquals(memory, s.memory[c.key]); assertEquals(1, s.log().reviews); assertEquals(saved, disk())
        assertTrue(shade.replaced.isEmpty())
        assertEquals(listOf("card"), shade.removed)
    }

    @Test fun anUnknownButtonChangesNothing() {
        val s = open(); val c = s.listening(); val asked = shown(c, s); val shade = Pretend()
        val saved = disk()
        assertEquals(1, s.press(asked, "grade-unknown", shade))
        assertNull(s.memory[c.key]); assertEquals(0, s.log().reviews); assertEquals(saved, disk())
    }
}
