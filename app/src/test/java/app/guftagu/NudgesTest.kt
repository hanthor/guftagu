package app.guftagu

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class NudgesTest {
    private val app get() = RuntimeEnvironment.getApplication() as GuftaguApp
    private val shade get() = app.getSystemService(NotificationManager::class.java)
    private val alarms get() = shadowOf(app.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
    private val usual = Nudges.ON

    @Before fun allow() { shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS); set(usual) }
    private fun set(n: Nudges) = app.store.update { it.copy(nudges = n) }
    private fun shown(k: Nudge): Notification? = shadowOf(shade).getNotification(k.ordinal + 1)
    private fun Notification.text(key: String) = extras.getCharSequence(key)?.toString().orEmpty()
    private val Notification.title get() = text(Notification.EXTRA_TITLE)
    /** Presses a button as the phone would, optionally with typed text. */
    private fun Notification.press(label: String, typed: String? = null) {
        val a = actions.firstOrNull { it.title.toString() == label } ?: error("No \"$label\" among ${actions.map { it.title }}")
        val intent = Intent(shadowOf(a.actionIntent).savedIntent)
        if (typed != null) {
            assertTrue("a reply needs a mutable intent", shadowOf(a.actionIntent).flags and PendingIntent.FLAG_MUTABLE != 0)
            RemoteInput.addResultsToIntent(a.remoteInputs, intent, Bundle().apply { putCharSequence(a.remoteInputs[0].resultKey, typed) })
        }
        if (shadowOf(a.actionIntent).isActivityIntent) opened = intent else ReminderReceiver().onReceive(app, intent)
    }
    private var opened: Intent? = null
    private fun practised(vararg ago: Int) = ago.forEach { app.store.days[app.store.day() - it] = DayLog(reviews = 10, passed = 8, fresh = 3, seconds = 600) }

    @Test fun oneAlarmForEachKindAndNoneWhenOff() {
        Reminder(app).schedule(); Reminder(app).schedule()
        assertEquals(5, alarms.scheduledAlarms.size); alarms.scheduledAlarms.forEach { assertEquals("ten minutes at most", 600_000L, it.windowLengthMs) }
        set(Nudges(practice = 8 * 60)); Reminder(app).schedule(); assertEquals(1, alarms.scheduledAlarms.size)
        set(Nudges()); Reminder(app).schedule(); assertEquals(0, alarms.scheduledAlarms.size)
        // After a restart the phone has forgotten every alarm.
        set(usual); ReminderReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED)); assertEquals(5, alarms.scheduledAlarms.size)
    }

    @Test fun anAlarmSendsAndSetsTheNext() {
        val now = LocalDateTime.now()
        set(Nudges(practice = now.hour * 60 + now.minute)); Reminder(app).schedule()
        val alarm = Intent(shadowOf(alarms.scheduledAlarms.single().operation).savedIntent).putExtra("slot", now.withSecond(0).withNano(0).toString())
        ReminderReceiver().onReceive(app, alarm)
        assertNotNull(shown(Nudge.PRACTICE)); assertTrue(alarms.scheduledAlarms.single().triggerAtTime > System.currentTimeMillis())
        shade.cancelAll(); ReminderReceiver().onReceive(app, alarm.putExtra("slot", now.minusDays(1).toString())); assertNull("too late", shown(Nudge.PRACTICE))
    }

    @Test fun reminderOpensPracticeOrWaitsAnHour() {
        practised(1, 2); Reminder(app).show(Nudge.PRACTICE)
        val n = shown(Nudge.PRACTICE)!!
        assertEquals("2 days in a row. Ready for today?", n.title); assertTrue(n.text(Notification.EXTRA_BIG_TEXT).contains("Real voices: Calling a restaurant, 0:08"))
        n.press("Listen"); assertEquals("clip:order", opened!!.getStringExtra(Reminder.ROUTE))
        val before = alarms.scheduledAlarms.size
        n.press("In an hour"); assertNull(shown(Nudge.PRACTICE)); assertEquals(before + 1, alarms.scheduledAlarms.size)
        ReminderReceiver().onReceive(app, Intent(shadowOf(alarms.scheduledAlarms.last().operation).savedIntent)); assertNotNull(shown(Nudge.PRACTICE))
    }

    @Test fun aCardIsPractisedInTheShade() {
        practised(1, 2)
        Reminder(app).show(Nudge.STREAK); shown(Nudge.STREAK)!!.press("One phrase now")
        assertNull("the evening word has done its job", shown(Nudge.STREAK))
        val front = shown(Nudge.PHRASE)!!
        assertEquals("What does this mean?", front.title)
        @Suppress("DEPRECATION") val pic = front.extras.getParcelable<Bitmap>(Notification.EXTRA_PICTURE)!!
        File("build/screens").apply { mkdirs() }.resolve("nudge-picture.png").outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
        front.press("Show meaning")
        val back = shown(Nudge.PHRASE)!!
        // Which card comes depends on the hour, and an Urdu and a Hindi phrase may share their English.
        val candidates = app.content.phrases.values.filter { it.line.en == back.title }
        assertTrue("expected phrase matching ${back.title}", candidates.isNotEmpty())
        assertFalse("the answer isn't on the front", front.extras.keySet().any { front.extras.get(it).toString().contains(back.title) })
        back.press("Good")
        assertEquals(1, app.store.log().reviews); assertTrue(candidates.any { "${it.id}:L" in app.store.memory }); assertEquals(3, app.store.streak())
        val done = shown(Nudge.PHRASE)!!
        assertTrue(done.title, done.title.startsWith("It comes back")); assertEquals("7 more ready", done.text(Notification.EXTRA_TEXT))
        back.press("Good"); assertEquals("a second press counts for nothing", 1, app.store.log().reviews)
        done.press("Next"); assertEquals("What does this mean?", shown(Nudge.PHRASE)!!.title)
    }

    @Test fun aSpeakingCardKeepsItsAnswerBack() {
        val p = app.content.phrases.values.first(); app.store.memory["${p.id}:L"] = Fsrs.review(null, Grade.GOOD, app.store.day() - 1)
        app.store.update { it.copy(newPerDay = 0) }
        assertTrue(Reminder(app).show(Nudge.PHRASE)); val front = shown(Nudge.PHRASE)!!
        assertEquals("Say this aloud", front.title); assertEquals(p.line.en, front.text(Notification.EXTRA_TEXT)); assertNull(front.extras.get(Notification.EXTRA_PICTURE))
        assertFalse(front.extras.keySet().any { front.extras.get(it).toString().contains(p.line.hi) })
        front.press("Show the answer"); shown(Nudge.PHRASE)!!.press("Again")
        assertFalse("nothing left", Reminder(app).show(Nudge.PHRASE))
    }

    @Suppress("DEPRECATION") private fun Notification.messages() = extras.getParcelableArray(Notification.EXTRA_MESSAGES)!!.map { (it as Bundle).getCharSequence("text").toString() }

    @Test fun aLineIsAnsweredInTheShade() {
        Reminder(app).show(Nudge.MESSAGE)
        val n = shown(Nudge.MESSAGE)!!
        val partner = n.messages().single().lines()
        val turn = app.content.dialogues.flatMap { it.turns }.first { it.partner.forSpeaker(false).hi == partner[1] }
        assertEquals(turn.goal, n.actions[0].remoteInputs[0].label)
        for (r in turn.replies) for (typed in r.line.forSpeaker(false).let { listOf(it.ur, it.hi, it.ro) }) {
            Reminder(app).show(Nudge.MESSAGE); shown(Nudge.MESSAGE)!!.press("Reply", typed)
            val m = shown(Nudge.MESSAGE)!!.messages(); assertEquals(typed, m[1])
            assertTrue(m[2], m[2].startsWith(mapOf('+' to "Lucknow style", '~' to "Natural", '-' to "Misses the mark").getValue(r.quality))); assertTrue(turn.best.line.forSpeaker(false).hi in m[2])
        }
        Reminder(app).show(Nudge.MESSAGE); shown(Nudge.MESSAGE)!!.press("Reply", "kela neela samundar")
        assertTrue("no verdict on an unknown wording", shown(Nudge.MESSAGE)!!.messages()[2].startsWith(turn.best.line.forSpeaker(false).ur))
        assertTrue("replies aren't kept", "kela" !in app.store.export())
        shown(Nudge.MESSAGE)!!.press("Whole conversation"); assertTrue(opened!!.getStringExtra(Reminder.ROUTE)!!.startsWith("talk:"))
    }

    @Test fun nothingInLatinWhenUrduOnly() {
        practised(1, 2)
        for (hi in listOf(true, false)) {
            app.store.update { it.copy(urduOnly = true, showHi = hi, showUr = true) }
            val seen = mutableListOf<String>()
            fun read(k: Nudge) { val n = shown(k)!!
                fun texts(b: Bundle) { b.keySet().filterNot { it.endsWith("template", true) || it.contains("rebuild") || it.contains("appInfo") }.forEach { key -> when (val v = b.get(key)) { is CharSequence -> seen += "$v"; is Bundle -> texts(v); is Array<*> -> v.forEach { if (it is Bundle) texts(it) else if (it is CharSequence) seen += "$it" } } } }
                texts(n.extras); n.actions.orEmpty().forEach { a -> seen += a.title.toString(); a.remoteInputs?.forEach { seen += it.label.toString() } } }
            Nudge.entries.forEach { assertTrue(Reminder(app).show(it)); read(it) }
            shown(Nudge.PHRASE)!!.press(app.words.find("Show meaning", hi)!!); read(Nudge.PHRASE)
            shown(Nudge.PHRASE)!!.press(app.words.find("Good", hi)!!); read(Nudge.PHRASE)
            shown(Nudge.MESSAGE)!!.press(app.words.find("Reply", hi)!!, "جی"); read(Nudge.MESSAGE)
            seen += shade.notificationChannels.map { it.name.toString() }
            assertTrue(seen.size > 30); seen.forEach { assertFalse(it, Regex("[A-Za-z]").containsMatchIn(it) || '{' in it) }
        }
    }

    @Test fun everyPhraseFitsItsPicture() {
        app.content.phrases.values.sortedByDescending { it.line.ur.length }.take(6).forEachIndexed { i, p ->
            val b = Reminder(app).picture(p.line.forSpeaker(false).ur)
            fun ink(y: Int) = (0 until b.width).any { b.getPixel(it, y) != 0xFFFAF6EE.toInt() }
            assertFalse("${p.id} touches the edge", ink(0) || ink(b.height - 1))
            if (i == 0) File("build/screens").apply { mkdirs() }.resolve("nudge-longest.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun tappingLeadsToTheRightScreen() {
        app.store.update { it.copy(welcomed = true) }; Reminder(app).show(Nudge.PRACTICE)
        fun go(route: String) = Robolectric.buildActivity(MainActivity::class.java, Intent().putExtra(Reminder.ROUTE, route).putExtra(Reminder.KIND, 1)).setup()
        for (r in listOf("review", "progress", "clip:dar", "clip:gone", "talk:mehmaan", "talk:nonsense", "rubbish:1", "")) go(r).pause().destroy()
        assertNull("opened, so cleared", shown(Nudge.PRACTICE))
    }
}
