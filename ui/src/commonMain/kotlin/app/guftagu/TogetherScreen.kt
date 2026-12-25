package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** What the helper should know, one thing at a time: when a kind of step first comes up. */
private val TIPS = mapOf(
    Doing.MEET to Line("وہ یہ لفظ پہلی بار سن رہے ہیں۔ آرام سے، مسکرا کر۔", "वे यह लफ़्ज़ पहली बार सुन रहे हैं। आराम से, मुस्कुराकर।", "vo yeh lafz pehli baar sun rahe hain. aaraam se, muskura kar.", "They are hearing this word for the first time. Take it easy, with a smile."),
    Doing.POINT to Line("عام رفتار سے بولیے، ایک ایک لفظ توڑ کر نہیں۔ ترجمہ مت کیجیے۔", "आम रफ़्तार से बोलिए, एक-एक लफ़्ज़ तोड़कर नहीं। तर्जुमा मत कीजिए।", "aam raftaar se boliye, ek ek lafz tor kar nahin. tarjuma mat keejiye.", "Speak at a normal speed, not word by word. Don't translate."),
    Doing.DO to Line("انھیں سوچنے کا وقت دیجیے۔ غلطی ہو تو بس دوبارہ کہیے۔", "उन्हें सोचने का वक़्त दीजिए। ग़लती हो तो बस दोबारा कहिए।", "unhen sochne ka waqt deejiye. ghalti ho to bas dobaara kahiye.", "Give them time to think. If they get it wrong, just say it again."),
    Doing.NAME to Line("غلط بولیں تو ٹوکیے مت، بس صحیح لفظ خود بول دیجیے۔", "ग़लत बोलें तो टोकिए मत, बस सही लफ़्ज़ ख़ुद बोल दीजिए।", "ghalat bolen to tokiye mat, bas sahi lafz khud bol deejiye.", "If they say it wrong, don't stop them. Just say the right word yourself."),
    Doing.TALK to Line("زیادہ سنیے، کم بولیے۔ وہ اٹکیں تو ایک لفظ دے دیجیے۔", "ज़्यादा सुनिए, कम बोलिए। वे अटकें तो एक लफ़्ज़ दे दीजिए।", "zyaada suniye, kam boliye. vo atken to ek lafz de deejiye.", "Listen more than you speak. If they get stuck, give them one word."),
    Doing.SEE to Line("یہ کہانی آپ دونوں کی ہے، جیسی چاہیں بنائیے۔ کوئی ایک صحیح جواب نہیں۔", "यह कहानी आप दोनों की है, जैसी चाहें बनाइए। कोई एक सही जवाब नहीं।", "yeh kahaani aap donon ki hai, jaisi chaahen banaaiye. koi ek sahi jawaab nahin.", "This story belongs to you both: make of it what you like. There is no one right answer."),
    Doing.TELL to Line("بیچ میں ٹوکیے مت۔ وہ اٹکیں تو ایک لفظ دے دیجیے۔", "बीच में टोकिए मत। वे अटकें तो एक लफ़्ज़ दे दीजिए।", "beech mein tokiye mat. vo atken to ek lafz de deejiye.", "Don't stop them on the way. If they get stuck, give them one word."),
    Doing.RECALL to Line("پہلے انھیں خود کوشش کرنے دیجیے، پھر اپنا جملہ بتائیے۔", "पहले उन्हें ख़ुद कोशिश करने दीजिए, फिर अपना जुमला बताइए।", "pehle unhen khud koshish karne deejiye, phir apna jumla bataaiye.", "Let them try first, and then tell them how you would say it."))

/** All else the helper sees. They may know no English, so none of it goes through [tr]. */
private object Say {
    val HELLO = Line("السلام علیکم، نمستے! آپ کے ساتھ بیٹھے ہوئے شخص آپ کی زبان سیکھ رہے ہیں۔ آپ کو پڑھانا نہیں ہے، بس باتیں کرنی ہیں۔ ہر بار اوپر لکھا ہوگا کہ کیا کہنا ہے۔",
        "नमस्ते, अस्सलाम अलैकुम! आपके साथ बैठे हुए शख़्स आपकी ज़बान सीख रहे हैं। आपको पढ़ाना नहीं है, बस बातें करनी हैं। हर बार ऊपर लिखा होगा कि क्या कहना है।",
        "namaste, assalaam alaikum! aap ke saath baithe hue shakhs aap ki zabaan seekh rahe hain. aap ko parhaana nahin hai, bas baaten karni hain. har baar oopar likha hoga ke kya kehna hai.",
        "Hello! The person beside you is learning your language. You don't have to teach, only talk. Each time, the top will say what to say.")
    val HEAR = Line("پڑھنا نہ چاہیں تو اسپیکر دبا کر سن لیجیے:", "पढ़ना न चाहें तो स्पीकर दबाकर सुन लीजिए:", "parhna na chaahen to speaker daba kar sun leejiye:", "If you'd rather not read, tap the speaker and listen:")
    val HELPER = Line("آپ، جو زبان جانتے ہیں", "आप, जो ज़बान जानते हैं", "aap, jo zabaan jaante hain", "You, who know the language")
    val TAP = Line("آپ دبائیے: کیا وہ سمجھ گئے؟", "आप दबाइए: क्या वे समझ गए?", "aap dabaaiye: kya vo samajh gaye?", "You tap: did they understand?")
    val YES = Line("ہاں، آ گیا", "हाँ, आ गया", "haan, aa gaya", "Yes, got it"); val NO = Line("ابھی نہیں", "अभी नहीं", "abhi nahin", "Not yet"); val NEXT = Line("آگے", "आगे", "aage", "Next")
    val LISTEN = Line("سنیے", "सुनिए", "suniye", "Listen")
    val THANKS = Line("شکریہ! آپ کے ساتھ دس منٹ بات کرنا کسی کتاب سے بہتر ہے۔ جو لفظ ابھی نہیں آئے، وہ نیچے لکھے ہیں۔ انھیں باتوں باتوں میں پھر کہیے گا۔", "शुक्रिया! आपके साथ दस मिनट बात करना किसी किताब से बेहतर है। जो लफ़्ज़ अभी नहीं आए, वे नीचे लिखे हैं। उन्हें बातों-बातों में फिर कहिएगा।",
        "shukriya! aap ke saath das minute baat karna kisi kitaab se behtar hai. jo lafz abhi nahin aae, vo neeche likhe hain. unhen baaton baaton mein phir kahiyega.", "Thank you! Ten minutes of talk with you is better than any book. The words that didn't stick are below. Use them again as you chat.")
    val TOLD = Line("شکریہ! یہ کہانی آپ دونوں نے بنائی۔ دو چار دن بعد ان سے پھر سنیے گا۔", "शुक्रिया! यह कहानी आप दोनों ने बनाई। दो-चार दिन बाद उनसे फिर सुनिएगा।", "shukriya! yeh kahaani aap donon ne banaai. do chaar din baad un se phir suniyega.", "Thank you! You two made this story. Ask them for it again in a few days.")
}
private fun Line.read(script: String) = when (script) { "ur" -> ur; "hi" -> hi; else -> ro }

/** A session with somebody who speaks the language: the phone lies between the two, and tells each what to do. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun TogetherScreen(env: Env, open: (String) -> Unit) {
    val s = env.store; val set = s.settings
    // Which letters the helper reads: often not the ones the learner does.
    var reads by rememberSaveable { mutableStateOf(if (set.lean == "ur" || set.showUr && !set.showHi) "ur" else "hi") }
    var round by rememberSaveable { mutableIntStateOf(0) }; var taps by rememberSaveable { mutableStateOf("") }; var begun by rememberSaveable { mutableStateOf(false) }; var kept by rememberSaveable { mutableStateOf(false) }
    // Someone who only just began may not know a single word.
    var none by rememberSaveable { mutableStateOf(set.level == 1 && TOGETHER !in s.finished) }; var meaning by remember(taps, round) { mutableStateOf(false) }
    /** The story they build from pictures, or empty for pointing, doing and naming. */
    var tale by rememberSaveable { mutableStateOf("") }; var look by remember(taps, round) { mutableStateOf(false) }
    // Kept as it was, past midnight, a turn of the phone and what it teaches.
    val seed = rememberSaveable(round) { s.day().toInt() * 31 + round }; val about = rememberSaveable(round) { Together.choose(s, seed).joinToString(" ") }
    val plan = remember(about, none, tale) { if (tale.isEmpty()) Together.plan(about.split(" "), seed, none) else Together.story(tale) }; val now = remember(plan, taps) { taps.fold(plan) { t, c -> t.tap(c == '1') } }; val step = now.step
    var chosen by remember(taps, round) { mutableStateOf<String?>(null) }
    fun tap(known: Boolean) { env.speaker.stop(); taps += if (known) '1' else '0' }
    CountTime(s, taps.length, 300)
    if (step == null) LaunchedEffect(round) { if (!kept) { kept = true; now.keep(s, env.content.common) } }

    if (!begun) { Page("Practise with someone", env, bottom = { Primary("Start") { begun = true } }) {
        Text(tr("Sit down with someone who speaks it: a teacher, a friend, a relative. The app tells each of you what to do."), style = MaterialTheme.typography.bodyLarge)
        Panel { Text(tr("How much do you know?"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(true to "Nothing yet", false to "Some words").forEach { (v, l) -> FilterChip(none == v, { none = v; if (v) tale = "" }, { Text(tr(l)) }) } } }
        // A story asks for a few words to begin with.
        if (!none) Panel { Text(tr("What shall we do?"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("" to "Point, do and name", Together.nextTale(s.finished) to "Make up a story from pictures").forEach { (v, l) -> FilterChip(tale.isEmpty() == v.isEmpty(), { tale = v }, { Text(tr(l)) }) } } }
        Panel { Text(tr("Your helper reads"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("ur" to "اردو", "hi" to "हिन्दी", "ro" to "Roman").filter { !set.urduOnly || it.first != "ro" }.forEach { (k, l) -> FilterChip(reads == k, { reads = k }, { Text(l) }) } } }
        Panel(color = MaterialTheme.colorScheme.primaryContainer) { Quiet("Show them this, or let them hear it:"); Helper(Say.HELLO, reads, false); if (env.speaker.voice == Voice.HINDI || env.speaker.voice == Voice.URDU) Helper(Say.HEAR, reads, false); Hear(env, Say.HELLO, reads) }
        Quiet("Put the phone between you. It takes about 10 minutes, and your helper needs no English.")
        Quiet("Nothing about your helper is recorded or kept.")
    }; return }

    if (step == null) { Page("Practise with someone", env, bottom = { Primary("Finish", onClick = env.back); TextButton({ taps = ""; kept = false; if (tale.isNotEmpty()) tale = Together.nextTale(s.finished); round++ }, Modifier.fillMaxWidth()) { Text(tr("Another round")) } }) {
        Text(tr("Well done, both of you."), style = MaterialTheme.typography.headlineSmall)
        Panel(color = MaterialTheme.colorScheme.primaryContainer) { val thanks = if (tale.isEmpty()) Say.THANKS else Say.TOLD; Helper(thanks, reads, false); Hear(env, thanks, reads) }
        if (now.notYet.isNotEmpty()) Panel { Text(tr("To practise again"), style = MaterialTheme.typography.titleMedium); now.notYet.forEach { w -> Scripts(w, set, big = false); Listen(env, w) } }
        if (now.knew.isNotEmpty()) Panel { Text(tr("You knew these"), style = MaterialTheme.typography.titleMedium); now.knew.forEach { Scripts(it, set, big = false) } }
        env.content.books.find { it.id == tale }?.let { b ->
            Text(tr("The pictures come from a book. See how it tells the story."), style = MaterialTheme.typography.bodyLarge)
            Entry(b.title, b.ur, tr(b.sub), "book:$tale" in s.finished, Pic(env, "book:$tale")) { open("book:$tale") }
            BookCredit(env, b)
        } ?: env.content.tales.find { it.id == tale }?.let { t ->
            Text(tr("The picture comes from an old tale. See how it goes."), style = MaterialTheme.typography.bodyLarge)
            Entry(t.title, t.ur, tr(t.sub), "story:$tale" in s.finished, Pic(env, "story:$tale")) { open("story:$tale") }
            StoryCredit(env, t.credit!!)
        } ?: Quiet("The app remembers which words you knew, and brings the others back.")
    }; return }

    val total = now.done + now.left
    Page("Practise with someone", env, now.done.toFloat() / total, bottom = {
        if (!step.part.checked) Button({ tap(true) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Helper(Say.NEXT, reads, false, false) } else {
            Helper(Say.TAP, reads, false)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ tap(false) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Helper(Say.NO, reads, false, false) }
                Button({ tap(true) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Helper(Say.YES, reads, false, false) }
            }
        }
    }) {
        Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(Say.HELPER.read(reads), style = MaterialTheme.typography.labelLarge)
            Helper(step.helper, reads, true)
            if (now.done == 0 || plan.let { p -> taps.dropLast(1).fold(p) { t, c -> t.tap(c == '1') }.step?.part != step.part }) Helper(TIPS.getValue(step.part), reads, false)
            Hear(env, step.helper, reads)
        }
        Panel {
            Text(tr("You"), style = MaterialTheme.typography.labelLarge); Text(env.gist(step.learner), style = MaterialTheme.typography.titleMedium)
            // What they are to say themselves, and for a new word its meaning too. Elsewhere the meaning waits until they ask, so that they listen first.
            if (step.part == Doing.MEET || none && step.part == Doing.TALK) { Scripts(step.word, set, english = true); Listen(env, step.word) }
            else if (step.part != Doing.TELL && step.part != Doing.RECALL) { if (meaning) Scripts(if (step.part == Doing.DO) Together.COMMANDS.first { "do:${it.first}" == step.id }.second.second else step.word, set, big = false) else TextButton({ meaning = true }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (!step.part.checked) "What did they ask?" else "I'm lost: what does it mean?")) } }
            if (step.part == Doing.POINT) step.among.chunked(2).forEachIndexed { row, two -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { two.forEachIndexed { i, pic ->
                val shape = RoundedCornerShape(14.dp); val label = tr("Picture %d", row * 2 + i + 1); val right = pic == step.picture
                // Once they have pointed, the right one is shown, whichever they chose.
                val edge = if (chosen == null) null else if (right) MaterialTheme.colorScheme.primary else if (pic == chosen) MaterialTheme.colorScheme.error else null
                Surface(Modifier.weight(1f).aspectRatio(1.5f).clip(shape).clickable(enabled = chosen == null) { chosen = pic }.semantics { contentDescription = label; selected = pic == chosen }, shape, border = edge?.let { BorderStroke(4.dp, it) }) { Picture(env, pic, Modifier.fillMaxSize()) }
            } } } else if (step.picture != null) Banner(env, step.picture!!)
            if (step.part == Doing.RECALL && !look) TextButton({ look = true }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (step.pages.size == 1) "Show the picture" else "Show the pictures")) }
            else if (step.pages.singleOrNull()?.startsWith("covers/") == true) Whole(env, step.pages[0], tr("Picture %d", 1))
            else step.pages.chunked(2).forEachIndexed { row, two -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                two.forEachIndexed { i, p -> Photo(env, p, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(14.dp)), tr("Picture %d", row * 2 + i + 1)) }
                if (two.size == 1 && step.pages.size > 1) Spacer(Modifier.weight(1f)) } }
            if (step.part == Doing.SEE) { Quiet("To ask for a word:"); Scripts(Together.ASK, set, big = false, english = true); Listen(env, Together.ASK) }
        }
        if (none) Panel { Text(tr("You can always say"), style = MaterialTheme.typography.titleMedium); if (set.urduOnly) Together.RESCUE.forEach { Scripts(it, set, big = false) } else Together.RESCUE.forEach { l -> Row { Text(l.ro, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Text(l.en, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium) } } }
    }
}

/** [Listen] for the helper, in their own language. */
@Composable private fun Hear(env: Env, l: Line, reads: String) { if (env.speaker.available) FilledTonalButton({ env.speaker.say(l) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Helper(Say.LISTEN, reads, false, false) } }

@Composable private fun Helper(l: Line, reads: String, big: Boolean, wide: Boolean = true) = when (reads) {
    "ur" -> Urdu(l.ur, if (big) 24 else 18, if (wide) Modifier.fillMaxWidth() else Modifier)
    else -> Text(if (reads == "hi") l.hi else l.ro, style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium)
}
