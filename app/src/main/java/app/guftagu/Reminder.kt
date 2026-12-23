package app.guftagu

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.res.ResourcesCompat
import java.time.LocalDateTime
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toKotlinLocalDateTime
import java.time.ZoneId

/**
 * Sends the nudges and answers the buttons on them. Recall cards and conversation lines are practised in the notification
 * itself, and count like any other practice. What a button does is written in its intent's address: guftagu:grade/t01:L/GOOD.
 */
class Reminder(private val context: Context) {
    private val app = context.applicationContext as GuftaguApp
    // What other listeners said is only known once this has been read.
    init { app.post }
    private val store = app.store
    private val set get() = store.settings
    private val t get() = Tongue(app.words, set.urduOnly, set.appInHi)
    private fun tr(en: String, vararg args: Any) = t.say(en, *args)
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val alarms = context.getSystemService(AlarmManager::class.java)

    // ---------------------------------------------------------------- When

    fun schedule() {
        // Versions up to 1.3 set a repeating alarm without an address.
        alarms.cancel(PendingIntent.getBroadcast(context, 1, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE))
        Nudge.entries.forEach { schedule(it, LocalDateTime.now()) }
    }

    private fun schedule(kind: Nudge, after: LocalDateTime) {
        val next = Planner.next(kind, set.nudges, after.toKotlinLocalDateTime())?.toJavaLocalDateTime()
        // One alarm per kind, so the address must not change with the time; that travels as an extra.
        val intent = tap("send/$kind") { it.putExtra(SLOT, next.toString()) }
        if (next == null) alarms.cancel(intent) else wake(next, intent)
    }

    /** Within ten minutes of [at], or once the phone is next picked up. Without a window Android may take hours over it. */
    private fun wake(at: LocalDateTime, intent: PendingIntent) =
        alarms.setWindow(AlarmManager.RTC_WAKEUP, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), 10 * 60_000, intent)

    fun received(intent: Intent) {
        val path = intent.data?.schemeSpecificPart?.split("/")
        if (path == null) { schedule(); return }     // the phone started, the app was updated, or the clock changed
        val arg = path.getOrElse(1) { "" }
        when (path[0]) {
            "send" -> {
                val kind = Nudge.valueOf(arg)
                val now = LocalDateTime.now()
                val slot = runCatching { LocalDateTime.parse(intent.getStringExtra(SLOT)) }.getOrDefault(now)
                if (Planner.timely(kind, set.nudges, slot.toKotlinLocalDateTime(), now.toKotlinLocalDateTime()) && Planner.wanted(kind, store, cards().size)) show(kind)
                schedule(kind, maxOf(now, slot))
            }
            "later" -> { manager.cancel(Nudge.PRACTICE.id); wake(LocalDateTime.now().plusHours(1), tap("again")) }
            "again" -> if (Planner.wanted(Nudge.PRACTICE, store, cards().size)) show(Nudge.PRACTICE)
            "card" -> { manager.cancel(Nudge.STREAK.id); if (!show(Nudge.PHRASE)) manager.cancel(Nudge.PHRASE.id) }
            "reveal" -> card(arg)?.let { phrase(it, true) } ?: manager.cancel(Nudge.PHRASE.id)
            "grade" -> grade(arg, Grade.valueOf(path[2]))
            "reply" -> answer(arg, path[2].toInt(), RemoteInput.getResultsFromIntent(intent)?.getCharSequence(REPLY)?.toString().orEmpty().trim())
        }
    }

    // ---------------------------------------------------------------- What

    /** Shows a nudge now, whatever the time. False if there is nothing to show. */
    fun show(kind: Nudge): Boolean {
        when (kind) {
            Nudge.PRACTICE -> practice()
            Nudge.STREAK -> post(kind, base(kind, tr("%d days in a row", store.streak()), tr("One phrase is enough to keep it going."))
                .addAction(0, tr("One phrase now"), tap("card")).addAction(0, tr("Open"), open(kind, "")))
            // Moves along through the day, so a card that was ignored isn't sent again straight away.
            Nudge.PHRASE -> phrase(cards().let { it.getOrNull(LocalDateTime.now().hour % maxOf(it.size, 1)) } ?: return false, false)
            Nudge.MESSAGE -> message()
            Nudge.WEEKLY -> weekly()
        }
        return true
    }

    private fun practice() {
        val cards = all()
        val fresh = cards.count { it.isNew }
        val clip = Course.plan(app.content, app.packs.heard(store.settings, store.away), store).clip
        val streak = store.streak()
        val away = store.days.filterValues { it.active }.keys.maxOrNull()?.let { store.day() - it } ?: 0
        val title = if (away >= 4) tr("Good to see you. Shall we start gently?") else if (streak >= 2) tr("%d days in a row. Ready for today?", streak) else tr("Time for a little guftagu")
        val recall = tr("%d to review, %d new", cards.size - fresh, fresh)
        val b = base(Nudge.PRACTICE, title, recall, if (cards.isEmpty()) "" else "review")
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOf(tr("Recall") + ": " + recall,
                tr("Real voices") + ": " + tr(clip.title) + ", " + clock(clip.seconds), tr("Fifteen minutes today is plenty.")).joinToString("\n")))
        if (cards.isNotEmpty()) b.addAction(0, tr("Recall"), open(Nudge.PRACTICE, "review"))
        post(Nudge.PRACTICE, b.addAction(0, tr("Listen"), open(Nudge.PRACTICE, "clip:${clip.id}")).addAction(0, tr("In an hour"), tap("later")))
    }

    private fun all() = Queue.build(app.content, store.memory, store.playedDialogues(), store.log().fresh, set.newPerDay, store.day(), unit = set.unit, kept = store.kept)
    /** Phrases only: a kept word needs its line heard, which a notification can't do. */
    private fun cards() = all().filter { it.mode != Mode.WORD }
    /** A card still waiting for an answer today; null once it was answered in the app. */
    private fun card(key: String) = cards().find { it.key == key }

    private fun phrase(card: Card, open: Boolean) {
        val line = card.phrase.line.forSpeaker(set.feminine)
        val plain = if (set.urduOnly) app.words.plain(card.phrase.id)?.forSpeaker(set.feminine) else null
        val listen = card.mode == Mode.LISTEN
        val meaning = plain?.let(::one) ?: if (set.urduOnly) one(line) else line.en
        val b = if (open) base(Nudge.PHRASE, meaning, small(line))
            else if (listen) base(Nudge.PHRASE, tr("What does this mean?"), small(line))
            else base(Nudge.PHRASE, if (set.urduOnly) tr("Say this more beautifully") else tr("Say this aloud"), meaning)
        if ((open || listen) && set.showUr) b.setStyle(NotificationCompat.BigPictureStyle().bigPicture(picture(line.ur)).setSummaryText(small(line)).setContentDescription(line.ur))
        else b.setStyle(NotificationCompat.BigTextStyle().bigText(if (open || listen) face(line) else meaning))
        if (!open) b.addAction(0, tr(if (listen) "Show meaning" else "Show the answer"), tap("reveal/${card.key}"))
        else listOf(Grade.AGAIN, Grade.HARD, Grade.GOOD).forEach { b.addAction(0, tr(it.label), tap("grade/${card.key}/$it")) }
        post(Nudge.PHRASE, b)
    }

    private fun grade(key: String, g: Grade) {
        val card = card(key)
        if (card == null) { manager.cancel(Nudge.PHRASE.id); return }
        store.grade(card, g)
        manager.cancel(Nudge.STREAK.id)
        val days = store.memory.getValue(key).due - store.day()
        val left = cards().size
        val b = base(Nudge.PHRASE, if (days <= 1) tr("It comes back tomorrow") else tr("It comes back in %d days", days), if (left == 0) tr("That's all for now") else tr("%d more ready", left)).setTimeoutAfter(10 * 60_000)
        if (left > 0) b.addAction(0, tr("Next"), tap("card"))
        post(Nudge.PHRASE, b)
    }

    /** One line of a conversation, to be answered from the notification. */
    private fun message() {
        val all = app.content.dialogues.flatMap { d -> d.turns.indices.map { d to it } }
        val (d, i) = all[(store.day() * 37 % all.size).toInt()]
        val goal = tr(d.turns[i].goal)
        val reply = NotificationCompat.Action.Builder(0, tr("Reply"), tap("reply/${d.id}/$i", PendingIntent.FLAG_MUTABLE))
            .addRemoteInput(RemoteInput.Builder(REPLY).setLabel(goal).build()).setAllowGeneratedReplies(false).build()
        post(Nudge.MESSAGE, base(Nudge.MESSAGE, tr(d.title), goal, "talk:${d.id}").setSubText(goal).setStyle(chat(d, i)).addAction(reply)
            .addAction(0, tr("Whole conversation"), open(Nudge.MESSAGE, "talk:${d.id}")))
    }

    private fun chat(d: Dialogue, i: Int) = NotificationCompat.MessagingStyle(Person.Builder().setName(tr("You")).build()).setConversationTitle(tr(d.title)).setGroupConversation(true)
        .addMessage(face(d.turns[i].partner.forSpeaker(set.feminine)), System.currentTimeMillis(), Person.Builder().setName(tr("They say")).build())

    private fun answer(id: String, i: Int, said: String) {
        val d = app.content.dialogues.find { it.id == id } ?: return
        val turn = d.turns[i]
        if (said.isEmpty()) { message(); return }
        // Only a wording close to one of the three known replies can be judged. Otherwise show a good one to compare with.
        val (near, score) = turn.replies.map { it to Match.compare(said, it.line.forSpeaker(set.feminine)).score }.maxBy { it.second }
        val verdict = if (score < 0.6f) null else tr(when (near.quality) { '+' -> "Lucknow style"; '~' -> "Natural"; else -> "Misses the mark" })
        val best = turn.best.line.forSpeaker(set.feminine)
        val now = System.currentTimeMillis()
        val style = chat(d, i).addMessage(said, now, null as Person?)
            .addMessage(listOfNotNull(verdict, face(best), best.note.takeIf { it.isNotEmpty() && !set.urduOnly }).joinToString("\n"), now, Person.Builder().setName(tr("A good answer")).build())
        post(Nudge.MESSAGE, base(Nudge.MESSAGE, tr(d.title), one(best), "talk:$id").setStyle(style).addAction(0, tr("Whole conversation"), open(Nudge.MESSAGE, "talk:$id")))
    }

    private fun weekly() {
        val week = (store.day() - 6..store.day()).map { store.log(it) }
        val reviews = week.sumOf { it.reviews }
        val lines = listOfNotNull(tr("%d days, %d min", week.count { it.active }, week.sumOf { it.seconds } / 60), tr("%d new phrases met", week.sumOf { it.fresh }),
            if (reviews > 0) tr("Remembered at review") + ": ${week.sumOf { it.passed } * 100 / reviews}%" else null)
        post(Nudge.WEEKLY, base(Nudge.WEEKLY, tr("Your week of practice"), lines[0], "progress")
            .setStyle(NotificationCompat.InboxStyle().also { s -> lines.forEach(s::addLine) }))
    }

    // ---------------------------------------------------------------- How

    private val Nudge.id get() = ordinal + 1
    fun allowed() = NotificationManagerCompat.from(context).areNotificationsEnabled()
    /** What the learner has just opened the app to do needs no reminder any more. */
    fun opened(kind: Int) { listOf(Nudge.PRACTICE.id, Nudge.STREAK.id, kind).forEach(manager::cancel) }

    /** Named in the learner's language, so phone settings match the app. */
    fun channels() {
        manager.deleteNotificationChannel("daily")
        Nudge.entries.forEach { k ->
            manager.createNotificationChannel(NotificationChannel(k.name, tr(k.title), if (k == Nudge.PHRASE || k == Nudge.WEEKLY) NotificationManager.IMPORTANCE_LOW else NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    private fun base(kind: Nudge, title: String, text: String, route: String = "") = NotificationCompat.Builder(context, kind.name)
        .setSmallIcon(R.drawable.ic_notify).setColor(0xFF1F3A4D.toInt()).setContentTitle(title).setContentText(text)
        .setAutoCancel(true).setOnlyAlertOnce(true).setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setContentIntent(open(kind, route))

    private fun post(kind: Nudge, b: NotificationCompat.Builder) { if (allowed()) { channels(); manager.notify(kind.id, b.build()) } }

    private fun tap(path: String, flag: Int = PendingIntent.FLAG_IMMUTABLE, extra: (Intent) -> Unit = {}) = PendingIntent.getBroadcast(context, 0,
        Intent(context, ReminderReceiver::class.java).setData(Uri.fromParts("guftagu", path, null)).also(extra),
        PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31 || flag != PendingIntent.FLAG_MUTABLE) flag else 0)

    private fun open(kind: Nudge, route: String) = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java)
        .setData(Uri.fromParts("guftagu", "open/$kind/$route", null)).putExtra(ROUTE, route).putExtra(KIND, kind.id)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** The line in every script the learner reads, one per row. */
    private fun face(l: Line) = listOfNotNull(l.ur.takeIf { set.showUr }, l.hi.takeIf { set.showHi }, l.ro.takeIf { set.roman && it.isNotEmpty() }).ifEmpty { listOf(l.hi) }.joinToString("\n")
    private fun one(l: Line) = (if (set.showHi) l.hi else if (set.showUr || l.ro.isEmpty()) l.ur else l.ro).replace("\n", " ")
    /** Beside the Nastaliq picture: the scripts the picture doesn't show. */
    private fun small(l: Line) = listOfNotNull(l.hi.takeIf { set.showHi }, l.ro.takeIf { set.roman && it.isNotEmpty() }).ifEmpty { listOf(one(l)) }.joinToString(" · ").replace("\n", " ")

    /** The phone's own notification text is rarely in Nastaliq, so the line is drawn in the app's typeface. */
    fun picture(text: String): Bitmap {
        val (w, h, edge) = Triple(1024, 512, 56)
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { color = 0xFF1F3A4D.toInt(); typeface = ResourcesCompat.getFont(context, R.font.noto_nastaliq) }
        val layout = generateSequence(92f) { it - 6 }.map { size ->
            paint.textSize = size
            StaticLayout.Builder.obtain(text, 0, text.length, TextPaint(paint), w - 2 * edge).setAlignment(Layout.Alignment.ALIGN_CENTER).setTextDirection(TextDirectionHeuristics.RTL).build()
        }.first { it.paint.textSize < 40 || it.height <= h - edge / 2 && ('\n' !in text || it.lineCount == 1 + text.count { c -> c == '\n' }) }   // a couplet keeps its two halves whole
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b -> Canvas(b).run { drawColor(0xFFFAF6EE.toInt()); translate(edge.toFloat(), (h - layout.height) / 2f); layout.draw(this) } }
    }

    companion object { const val ROUTE = "route"; const val KIND = "kind"; private const val SLOT = "slot"; const val REPLY = "reply" }
}

val Nudge.title get() = when (this) {
    Nudge.PRACTICE -> "Daily reminder"; Nudge.STREAK -> "Keep the run going"; Nudge.PHRASE -> "Phrase cards"; Nudge.MESSAGE -> "A line to answer"; Nudge.WEEKLY -> "Weekly summary" }

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Reminder(context).received(intent)
}
