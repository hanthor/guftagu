package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** What the learner's side calls a helper's telling of a picture story. */
internal const val RETOLD = "A picture story, told in the past"

/** What the helper reads about telling the finished story. They may know no English. */
internal object RetoldSay {
    val NAME = Line("تصویروں کی کہانی", "तस्वीरों की कहानी", "tasveeron ki kahaani", "The story of the pictures")
    val TITLE = Line("اب پوری کہانی آپ سنائیے، تین بار", "अब पूरी कहानी आप सुनाइए, तीन बार", "ab poori kahaani aap sunaaiye, teen baar", "Now you tell the whole story, three times")
    val PAST = Line("ایسے سنائیے جیسے یہ سب ہو چکا ہے: «وہ گیا، اس نے دیکھا…»", "ऐसे सुनाइए जैसे यह सब हो चुका है: “वह गया, उसने देखा…”", "aise sunaaiye jaise yeh sab ho chuka hai: \"vo gaya, us ne dekha…\"", "Tell it as something that has already happened: \"He went, he saw…\"")
    val HOW = mapOf(
        Way.DETAIL to Line("پہلی بار: ایک ایک تصویر پر رکیے اور وہ سب کچھ بتائیے جس پر آپ دونوں نے بات کی تھی۔", "पहली बार: एक-एक तस्वीर पर रुकिए और वह सब कुछ बताइए जिस पर आप दोनों ने बात की थी।", "pehli baar: ek ek tasveer par rukiye aur vo sab kuchh bataaiye jis par aap donon ne baat ki thi.", "The first time: stop at each picture, and tell everything the two of you talked about."),
        Way.FLOW to Line("دوسری بار: تصویریں دیکھتے ہوئے پوری کہانی بغیر رکے سنائیے، جیسے کسی دوست کو سناتے ہیں۔", "दूसरी बार: तस्वीरें देखते हुए पूरी कहानी बिना रुके सुनाइए, जैसे किसी दोस्त को सुनाते हैं।", "doosri baar: tasveeren dekhte hue poori kahaani baghair ruke sunaaiye, jaise kisi dost ko sunaate hain.", "The second time: look at the pictures and tell the whole story without stopping, as you would to a friend."),
        Way.MEMORY to Line("تیسری بار: تصویریں دیکھے بغیر سنائیے، جیسی کہانی یاد ہو۔ کچھ رہ جائے تو کوئی بات نہیں۔", "तीसरी बार: तस्वीरें देखे बिना सुनाइए, जैसी कहानी याद हो। कुछ रह जाए तो कोई बात नहीं।", "teesri baar: tasveeren dekhe baghair sunaaiye, jaisi kahaani yaad ho. kuchh reh jaae to koi baat nahin.", "The third time: tell it without the pictures, as you remember it. It doesn't matter if you leave something out."))
    val NEXT = Line("اگلی تصویر", "अगली तस्वीर", "agli tasveer", "Next picture")
    val HELD = Line("ریکارڈنگ رکی ہوئی ہے۔ اس تصویر میں کیا کیا ہوا تھا، پہلے مل کر یاد کیجیے۔", "रिकॉर्डिंग रुकी हुई है। इस तस्वीर में क्या-क्या हुआ था, पहले मिलकर याद कीजिए।", "recording ruki hui hai. is tasveer mein kya kya hua tha, pehle mil kar yaad keejiye.", "The recording is on hold. First remember together what happened in this picture.")
    val GO_ON = Line("آگے ریکارڈ کیجیے", "आगे रिकॉर्ड कीजिए", "aage record keejiye", "Carry on recording")
    val END = Line("کہانی پوری ہوئی", "कहानी पूरी हुई", "kahaani poori hui", "The story is finished")
    val HUSH = Line("بند کیجیے", "बंद कीजिए", "band keejiye", "Stop")
    val DONE = Line("تینوں بار کی کہانی ریکارڈ ہو گئی۔ شکریہ! اب ان کی باری ہے: ان سے کہانی سنیے، اور غلطیاں مت گنیے۔", "तीनों बार की कहानी रिकॉर्ड हो गई। धन्यवाद! अब उनकी बारी है: उनसे कहानी सुनिए, और ग़लतियाँ मत गिनिए।", "teenon baar ki kahaani record ho gai. shukriya! ab un ki baari hai: un se kahaani suniye, aur ghaltiyaan mat giniye.", "All three tellings are recorded. Thank you! Now it's their turn: listen to their story, and don't count the mistakes.")
}

/** All the pictures of a story, small enough to see together. A tap on one that [starts] somewhere goes there. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun StoryPages(env: Env, pages: List<String>, now: Int = -1, starts: (Int) -> Boolean = { false }, go: (Int) -> Unit = {}) {
    if (pages.size == 1) { MarkedPage(env, pages[0], emptyList(), tr("Picture %d", 1)); return }
    pages.indices.chunked(4).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        row.forEach { i ->
            val shape = RoundedCornerShape(10.dp); val label = tr("Picture %d", i + 1)
            Surface(Modifier.weight(1f).aspectRatio(1f).clip(shape).then(if (starts(i)) Modifier.clickable { go(i) } else Modifier).semantics { contentDescription = label; selected = i == now }, shape, border = if (i == now) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null) {
                Photo(env, pages[i], Modifier.fillMaxSize())
            }
        }
        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
    } }
}

/** The end of a picture story: the helper tells all of it in the past, three times, and turns the pictures as they go. [saved] are those done, to play back, and [keep] takes a new one with the seconds at which the picture was turned.
 * [on] is the one being recorded, or null: the page has other things to record with the same microphone, and must know whose turn it is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun RecordRetelling(env: Env, pages: List<String>, reads: String, saved: Map<Way, Clip>, on: Way?, turn: (Way?) -> Unit, busy: Boolean, keep: (Way, List<Float>, AudioImport) -> Unit) {
    val rec = env.storyRecorder
    var way by rememberSaveable { mutableStateOf(Way.DETAIL) }
    var turns by remember { mutableStateOf(emptyList<Float>()) }
    var trouble by remember { mutableStateOf(false) }
    val running = on == way && rec.recording; val page = turns.size
    env.phone.StayAwake(running)
    Text(RetoldSay.TITLE.read(reads), style = MaterialTheme.typography.titleMedium)
    if (!running) Helper(RetoldSay.PAST, reads, false)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Way.entries.forEach { w -> val n = "${w.ordinal + 1}"; FilterChip(way == w, { way = w; trouble = false }, { Text(if (w in saved) "$n ✓" else n) }, enabled = on == null) }
    }
    val how = RetoldSay.HOW.getValue(way)
    Helper(how, reads, false)
    if (!running) Hear(env, how, reads)
    if (way != Way.MEMORY) MarkedPage(env, pages[if (running) page else 0], emptyList(), if (running) "${page + 1}" else "1")
    if (running) {
        Text(clock(rec.elapsedSeconds) + if (way == Way.MEMORY || pages.size == 1) "" else " · ${page + 1} / ${pages.size}", style = MaterialTheme.typography.titleMedium)
        if (rec.held) {
            Helper(RetoldSay.HELD, reads, false)
            Button({ rec.hold(false) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Icon(Icons.Filled.FiberManualRecord, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Helper(RetoldSay.GO_ON, reads, false, false) }
        } else if (way != Way.MEMORY && page < pages.lastIndex) Button({
            turns = turns + rec.elapsedSeconds
            // Slowly, there is time between the pictures to go over the next one. Straight through, there isn't.
            if (way == Way.DETAIL && rec.canHold) rec.hold(true)
        }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Helper(RetoldSay.NEXT, reads, false, false) }
        OutlinedButton({
            val w = way; val at = turns
            rec.stop { r ->
                turn(null); trouble = r.isFailure
                // On to the next that has none yet.
                r.onSuccess { keep(w, at, it); way = Way.entries.firstOrNull { o -> o != w && o !in saved } ?: w }
            }
        }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Icon(Icons.Filled.Stop, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Helper(RetoldSay.END, reads, false, false) }
    } else {
        if (rec.available) OutlinedButton({
            env.withMic {
                env.speaker.stop(); env.clips.stop(); env.voiceNote.stop(); trouble = false; turns = emptyList(); turn(way)
                if (!rec.start { trouble = true; turn(null) }) turn(null)
            }
        }, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = on == null && !rec.recording && !busy) {
            Icon(Icons.Filled.FiberManualRecord, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Helper(if (way in saved) NewWordSay.AGAIN else NewWordSay.RECORD, reads, false, false)
        }
        saved[way]?.let { c -> val playing = env.clips.on(c) && env.clips.playing
            FilledTonalButton({ env.speaker.stop(); if (playing) env.clips.stop() else env.clips.play(c) }) { Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Helper(if (playing) RetoldSay.HUSH else Say.LISTEN, reads, false, false) } }
    }
    if (trouble) Helper(NewWordSay.TROUBLE, reads, false)
    if (Way.entries.all { it in saved }) Helper(RetoldSay.DONE, reads, false)
}

/** The way in to one story's tellings, for the learner. */
@Composable internal fun RetoldEntry(env: Env, all: List<PrivateStory>, open: (String) -> Unit) {
    val first = all.firstOrNull()?.retold ?: return
    Entry(RETOLD, null, all.first().toClip().who + " · " + clock(all.sumOf { it.seconds.toDouble() }.toFloat()), all.all { "clip:${it.id}" in env.store.finished }, Pic(env, first.page)) { open("${Retellings.PAGE}:${first.set}") }
}

/** The learner hears the story told in the past, each way in turn, while the pictures follow the voice, and then tells it back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun RetoldScreen(env: Env, set: String, open: (String) -> Unit) {
    val s = env.store; val p = env.clips
    // Settled on opening, so that nothing changes under the learner.
    val all = remember(set) { Retellings.of(env.privateLibrary.stories, set) }
    if (all.isEmpty()) { Page(RETOLD, env) { Quiet("These recordings aren't on this phone any more.") }; return }
    val clips = remember(all) { all.map { it.toClip() } }
    var at by rememberSaveable(set) { mutableIntStateOf(0) }
    var sure by remember { mutableStateOf(false) }
    val told = all[at].retold!!; val clip = clips[at]
    val pages = remember(all) { NewWords.pages(told.page) }
    val now = if (p.on(clip)) told.pageAt(p.position).coerceAtMost(pages.lastIndex) else 0
    val mine = Retellings.last(s.told.values, told.page)
    DisposableEffect(Unit) { onDispose { p.stop() } }
    CountTime(s, at, 300)
    env.phone.StayAwake(p.on(clip) && p.playing)
    val top = rememberLazyListState()
    LaunchedEffect(at) { top.scrollToItem(0) }
    fun heard() { p.stop(); s.finish("clip:${clip.id}") }

    Page(RETOLD, env, (at + 1f) / all.size, bottom = {
        if (at < all.lastIndex) Primary("Hear the next telling") { heard(); at++ }
        else {
            // While they only listen, nobody asks them to speak.
            if (!s.settings.listenOnly) Primary(if (mine == null) "Now tell it yourself" else "Tell it again") { heard(); open("${Retellings.TELL}:${told.page}") }
            if (s.settings.listenOnly) Primary("Finish") { heard(); env.back() } else TextButton({ heard(); env.back() }, Modifier.fillMaxWidth()) { Text(tr("Finish")) }
        }
    }, at = top) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { all.forEachIndexed { i, st -> FilterChip(i == at, { p.stop(); at = i }, { Text(tr(st.retold!!.way.label)) }) } }
        Quiet(when (told.way) {
            Way.DETAIL -> "You know what happens. Listen to how it's said now that it's over."
            Way.FLOW -> "The same story, faster. Let it run, and look at the pictures."
            Way.MEMORY -> "Your helper told this one without looking. Find each picture yourself as you listen."
        })
        PlayBar(env, clip)
        if (told.way != Way.MEMORY) MarkedPage(env, pages[now], emptyList(), tr("Picture %d", now + 1))
        if (told.way == Way.MEMORY) StoryPages(env, pages)
        else if (told.turns.isNotEmpty()) {
            Quiet("Tap a picture to hear its part.")
            StoryPages(env, pages, now, { told.start(it) != null }) { n -> env.speaker.stop(); p.play(clip, told.start(n)!!) }
        }
        if (mine != null) Entry("Your own telling", null, clock(mine.seconds), true) { open("told:${mine.id}") }
        TextButton({ sure = true }) { Text(tr("Delete these recordings")) }
    }
    if (sure) AlertDialog({ sure = false }, title = { Text(tr("Delete these recordings")) }, text = { Text(tr("They will be removed from this phone.")) },
        confirmButton = { TextButton({ sure = false; p.stop(); all.forEach { env.privateLibrary.delete(it.id) }; env.back() }) { Text(tr("Delete")) } },
        dismissButton = { TextButton({ sure = false }) { Text(tr("Cancel")) } })
}
