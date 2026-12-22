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
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class NudgesTest {
    private val app get() = RuntimeEnvironment.getApplication() as GuftaguApp
    private val shade get() = app.getSystemService(NotificationManager::class.java)
    private val alarms get() = shadowOf(app.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
    private val monday = LocalDate.of(2026, 1, 5)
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

    @Test fun slotsKeepToTheChosenHoursAndDays() {
        for (n in listOf(usual, usual.copy(phrases = 6, from = 7, to = 11), usual.copy(practice = 23 * 60 + 30))) for (k in Nudge.entries - Nudge.PRACTICE) for (d in 0L..6L)
            Planner.slots(k, n, monday.plusDays(d)).forEach { assertTrue("$k at $it", it in n.from * 60 until n.to * 60) }
        assertEquals(listOf(12 * 60, 18 * 60), Planner.slots(Nudge.PHRASE, usual, monday))
        assertTrue("no evening word right after the reminder", Planner.slots(Nudge.STREAK, usual.copy(practice = 20 * 60), monday).isEmpty())
        val weekdays = usual.copy(days = (1..5).toSet())
        assertEquals(monday.plusDays(7).atTime(18, 0), Planner.next(Nudge.PRACTICE, weekdays, monday.plusDays(4).atTime(18, 0)))
        assertEquals(monday.plusDays(6).atTime(20, 0), Planner.next(Nudge.WEEKLY, weekdays, monday.atStartOfDay()))
        Nudge.entries.forEach { assertNull(Planner.next(it, Nudges(), monday.atStartOfDay())) }
        assertEquals(0, Planner.mostADay(Nudges())); assertEquals(5, Planner.mostADay(usual))
    }

    @Test fun lateOnesAreDropped() {
        val slot = monday.atTime(18, 0)
        assertTrue(Planner.timely(Nudge.PHRASE, usual, slot, slot.plusMinutes(40)))
        assertTrue("picked up in the evening", Planner.timely(Nudge.PRACTICE, usual, monday.atTime(12, 0), monday.atTime(20, 0)))
        assertFalse(Planner.timely(Nudge.PRACTICE, usual, slot, slot.plusHours(5))); assertFalse(Planner.timely(Nudge.PRACTICE, usual, slot, slot.plusHours(18)))
        assertFalse("never in the quiet hours", Planner.timely(Nudge.STREAK, usual, monday.atTime(20, 30), monday.atTime(21, 5)))
    }

    @Test fun remindsLessOftenWhenAway() {
        fun sent(ago: Int): Boolean { app.store.days.clear(); practised(ago); return Planner.wanted(Nudge.PRACTICE, app.store, 5) }
        assertEquals(listOf(1, 2, 3, 6, 9, 12, 14, 21, 28), (1..30).filter(::sent))
        practised(5); app.store.days.remove(app.store.day() - 30); app.store.days.keys.filter { it > app.store.day() - 5 }.forEach { app.store.days.remove(it) }
        assertFalse(Planner.wanted(Nudge.PHRASE, app.store, 5)); assertFalse(Planner.wanted(Nudge.MESSAGE, app.store, 5))
        app.store.days.clear(); practised(0, 1)
        listOf(Nudge.PRACTICE, Nudge.STREAK).forEach { assertFalse("$it after practising", Planner.wanted(it, app.store, 5)) }
        app.store.days.clear(); practised(1, 2); assertTrue(Planner.wanted(Nudge.STREAK, app.store, 5))
    }

    @Test fun daysOffKeepTheRun() {
        var today = monday.toEpochDay()
        val s = Store(null, { today }) {}
        s.update { it.copy(nudges = usual.copy(days = (1..5).toSet())) }
        listOf(3L, 4L, 5L).forEach { s.days[monday.toEpochDay() - it] = DayLog(reviews = 5) }   // Friday, Thursday, Wednesday
        assertEquals(3, s.streak()); today += 1; assertEquals("Monday was missed", 0, s.streak())
    }

    @Test fun settingsSurviveBackupsOldAndNew() {
        val n = usual.copy(practice = 7 * 60 + 30, days = setOf(1, 3), phrases = 4, from = 8, to = 20)
        set(n); val copy = Store(null) {}; copy.restore(app.store.export()); assertEquals(n, copy.settings.nudges)
        val old = org.json.JSONObject(app.store.export()).also { it.getJSONObject("settings").apply { remove("nudges"); put("hour", 21) } }.toString()
        copy.restore(old); assertEquals(Nudges(practice = 21 * 60), copy.settings.nudges)
    }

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
        assertEquals("2 days in a row. Ready for today?", n.title); assertTrue(n.text(Notification.EXTRA_BIG_TEXT).contains("Real voices: Up the cliff, 0:07"))
        n.press("Listen"); assertEquals("clip:pahaad", opened!!.getStringExtra(Reminder.ROUTE))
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
        val phrase = app.content.phrases.values.first { it.line.en == back.title }
        assertFalse("the answer isn't on the front", front.extras.keySet().any { front.extras.get(it).toString().contains(phrase.line.en) })
        back.press("Good")
        assertEquals(1, app.store.log().reviews); assertTrue("${phrase.id}:L" in app.store.memory); assertEquals(3, app.store.streak())
        val done = shown(Nudge.PHRASE)!!
        assertTrue(done.title, done.title.startsWith("It comes back")); assertEquals("7 more ready", done.text(Notification.EXTRA_TEXT))
        back.press("Good"); assertEquals("a second press counts for nothing", 1, app.store.log().reviews)
        done.press("Next"); assertEquals("What does this mean?", shown(Nudge.PHRASE)!!.title)
    }

    @Test fun aSpeakingCardKeepsItsAnswerBack() {
        val p = app.content.phrases.values.first(); app.store.memory["${p.id}:L"] = Fsrs.review(null, Grade.GOOD, app.store.day() - 1)
        app.store.update { it.copy(newPerDay = 0) }
        assertTrue(Reminder(app).show(Nudge.PHRASE)); val front = shown(Nudge.PHRASE)!!
        assertEquals("Say this aloud in Urdu", front.title); assertEquals(p.line.en, front.text(Notification.EXTRA_TEXT)); assertNull(front.extras.get(Notification.EXTRA_PICTURE))
        assertFalse(front.extras.keySet().any { front.extras.get(it).toString().contains(p.line.hi) })
        front.press("Show the Urdu"); shown(Nudge.PHRASE)!!.press("Again")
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
