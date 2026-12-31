package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** What the helper should know, one thing at a time: when a kind of step first comes up. */
internal val TIPS = mapOf(
    Doing.MEET to Line("وہ یہ لفظ پہلی بار سن رہے ہیں۔ آرام سے، مسکرا کر۔", "वे यह शब्द पहली बार सुन रहे हैं। आराम से, मुस्कुराकर।", "vo yeh lafz pehli baar sun rahe hain. aaraam se, muskura kar.", "They are hearing this word for the first time. Take it easy, with a smile."),
    Doing.POINT to Line("عام رفتار سے بولیے، ایک ایک لفظ توڑ کر نہیں۔ ترجمہ مت کیجیے۔", "आम रफ़्तार से बोलिए, एक-एक शब्द तोड़कर नहीं। अनुवाद मत कीजिए।", "aam raftaar se boliye, ek ek lafz tor kar nahin. tarjuma mat keejiye.", "Speak at a normal speed, not word by word. Don't translate."),
    Doing.DO to Line("انھیں سوچنے کا وقت دیجیے۔ غلطی ہو تو بس دوبارہ کہیے۔", "उन्हें सोचने का समय दीजिए। ग़लती हो तो बस दोबारा कहिए।", "unhen sochne ka waqt deejiye. ghalti ho to bas dobaara kahiye.", "Give them time to think. If they get it wrong, just say it again."),
    Doing.NAME to Line("غلط بولیں تو ٹوکیے مت، بس صحیح لفظ خود بول دیجیے۔ تین بار کافی ہے۔", "ग़लत बोलें तो टोकिए मत, बस सही शब्द ख़ुद बोल दीजिए। तीन बार काफ़ी है।", "ghalat bolen to tokiye mat, bas sahi lafz khud bol deejiye. teen baar kaafi hai.", "If they say it wrong, don't stop them. Just say the right word yourself. Three tries are enough."),
    Doing.TALK to Line("زیادہ سنیے، کم بولیے۔ وہ اٹکیں تو ایک لفظ دے دیجیے۔", "ज़्यादा सुनिए, कम बोलिए। वे अटकें तो एक शब्द दे दीजिए।", "zyaada suniye, kam boliye. vo atken to ek lafz de deejiye.", "Listen more than you speak. If they get stuck, give them one word."),
    Doing.SEE to Line("یہ کہانی آپ دونوں کی ہے، جیسی چاہیں بنائیے۔ کوئی ایک صحیح جواب نہیں۔", "यह कहानी आप दोनों की है, जैसी चाहें बनाइए। कोई एक सही जवाब नहीं।", "yeh kahaani aap donon ki hai, jaisi chaahen banaaiye. koi ek sahi jawaab nahin.", "This story belongs to you both: make of it what you like. There is no one right answer."),
    Doing.TELL to Line("بیچ میں ٹوکیے مت۔ وہ اٹکیں تو ایک لفظ دے دیجیے۔", "बीच में टोकिए मत। वे अटकें तो एक शब्द दे दीजिए।", "beech mein tokiye mat. vo atken to ek lafz de deejiye.", "Don't stop them on the way. If they get stuck, give them one word."),
    Doing.RECALL to Line("پہلے انھیں خود کوشش کرنے دیجیے، پھر اپنا جملہ بتائیے۔", "पहले उन्हें ख़ुद कोशिश करने दीजिए, फिर अपना वाक्य बताइए।", "pehle unhen khud koshish karne deejiye, phir apna jumla bataaiye.", "Let them try first, and then tell them how you would say it."))

/** All else the helper sees. They may know no English, so none of it goes through [tr]. */
internal object Say {
    val HELLO = Line("السلام علیکم، نمستے! آپ کے ساتھ بیٹھے ہوئے شخص آپ کی زبان سیکھ رہے ہیں۔ آپ کو پڑھانا نہیں ہے، بس باتیں کرنی ہیں۔ ہر بار اوپر لکھا ہوگا کہ کیا کہنا ہے۔",
        "नमस्ते, अस्सलाम अलैकुम! आपके साथ बैठे हुए व्यक्ति आपकी भाषा सीख रहे हैं। आपको पढ़ाना नहीं है, बस बातें करनी हैं। हर बार ऊपर लिखा होगा कि क्या कहना है।",
        "namaste, assalaam alaikum! aap ke saath baithe hue shakhs aap ki zabaan seekh rahe hain. aap ko parhaana nahin hai, bas baaten karni hain. har baar oopar likha hoga ke kya kehna hai.",
        "Hello! The person beside you is learning your language. You don't have to teach, only talk. Each time, the top will say what to say.")
    val HEAR = Line("پڑھنا نہ چاہیں تو اسپیکر دبا کر سن لیجیے:", "पढ़ना न चाहें तो स्पीकर दबाकर सुन लीजिए:", "parhna na chaahen to speaker daba kar sun leejiye:", "If you'd rather not read, tap the speaker and listen:")
    val HELPER = Line("آپ، جو زبان جانتے ہیں", "आप, जो भाषा जानते हैं", "aap, jo zabaan jaante hain", "You, who know the language")
    val TAP = Line("آپ دبائیے: کیا وہ سمجھ گئے؟", "आप दबाइए: क्या वे समझ गए?", "aap dabaaiye: kya vo samajh gaye?", "You tap: did they understand?")
    val SOUND = Line("آپ دبائیے: ان کا بولنا کیسا لگا؟", "आप दबाइए: उनका बोलना कैसा लगा?", "aap dabaaiye: un ka bolna kaisa laga?", "You tap: how did it sound?")
    val YES = Line("ہاں، آ گیا", "हाँ, आ गया", "haan, aa gaya", "Yes, got it"); val NO = Line("ابھی نہیں", "अभी नहीं", "abhi nahin", "Not yet"); val NEXT = Line("آگے", "आगे", "aage", "Next")
    val LISTEN = Line("سنیے", "सुनिए", "suniye", "Listen")
    val THANKS = Line("شکریہ! آپ کے ساتھ دس منٹ بات کرنا کسی کتاب سے بہتر ہے۔ جو لفظ ابھی نہیں آئے، وہ نیچے لکھے ہیں۔ انھیں باتوں باتوں میں پھر کہیے گا۔", "धन्यवाद! आपके साथ दस मिनट बात करना किसी किताब से बेहतर है। जो शब्द अभी नहीं आए, वे नीचे लिखे हैं। उन्हें बातों-बातों में फिर कहिएगा।",
        "shukriya! aap ke saath das minute baat karna kisi kitaab se behtar hai. jo lafz abhi nahin aae, vo neeche likhe hain. unhen baaton baaton mein phir kahiyega.", "Thank you! Ten minutes of talk with you is better than any book. The words that didn't stick are below. Use them again as you chat.")
    val TOLD = Line("شکریہ! یہ کہانی آپ دونوں نے بنائی۔ دو چار دن بعد ان سے پھر سنیے گا۔", "धन्यवाद! यह कहानी आप दोनों ने बनाई। दो-चार दिन बाद उनसे फिर सुनिएगा।", "shukriya! yeh kahaani aap donon ne banaai. do chaar din baad un se phir suniyega.", "Thank you! You two made this story. Ask them for it again in a few days.")
    val RECAP = Line(
        "آخر میں ایک منٹ کا خلاصہ ریکارڈ کر دیجیے — آج کے لفظ یا کہانی عام بول چال میں سنا دیجیے۔",
        "अंत में एक मिनट का सारांश रिकॉर्ड कर दीजिए — आज के शब्द या कहानी आम बोलचाल में सुना दीजिए।",
        "aakhir mein ek minute ka khulaasa record kar deejiye — aaj ke lafz ya kahaani aam bolchaal mein suna deejiye.",
        "At the end, record a one-minute recap — tell today's words or story in everyday speech.",
    )
}
/** Whether its one picture is shown in its own shape, and not cut to a square. */
internal val TogetherStep.whole get() = pages.singleOrNull()?.let { it.startsWith("covers/") || it.startsWith("${Busy.KIND}/") } == true
internal fun Line.read(script: String) = when (script) { "ur" -> ur; "hi" -> hi; else -> ro }

/** A session with somebody who speaks the language: the phone lies between the two, and tells each what to do. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun TogetherScreen(env: Env, open: (String) -> Unit) {
    val s = env.store; val set = s.settings
    // Which letters the helper reads: often not the ones the learner does.
    var reads by rememberSaveable { mutableStateOf(if (set.hindiFirst) "hi" else "ur") }
    var audioFirst by rememberSaveable { mutableStateOf(false) }
    var round by rememberSaveable { mutableIntStateOf(0) }; var taps by rememberSaveable { mutableStateOf("") }; var begun by rememberSaveable { mutableStateOf(false) }; var kept by rememberSaveable { mutableStateOf(false) }
    // Someone who only just began may not know a single word.
    var none by rememberSaveable { mutableStateOf(set.effectivePhase == 1 && TOGETHER !in s.finished) }; var meaning by remember(taps, round) { mutableStateOf(false) }
    /** The story, strip ("strip:<id>") or busy picture ("busy:<id>") they talk about, or empty for pointing, doing and naming. */
    var tale by rememberSaveable { mutableStateOf("") }; var look by remember(taps, round) { mutableStateOf(false) }
    val isStrip = tale.startsWith("strip:"); val isBusy = tale.startsWith("${Busy.KIND}:")
    fun busy() = "${Busy.KIND}:" + Busy.next(s.finished)
    // Each meeting opens with small talk, and another round is still the same meeting. Someone who knows nothing yet has the hellos instead.
    var opened by rememberSaveable { mutableStateOf(false) }; val small = !none && !opened
    val stripId = tale.removePrefix("strip:")
    // Flat cache key (no '/') so optional helper audio stays on-device and outside backups.
    val noteKey = if (tale.isNotEmpty()) "together-${tale.replace(':', '-')}" else ""
    var hasNote by remember(noteKey, round) { mutableStateOf(noteKey.isNotEmpty() && env.voiceNote.has(noteKey)) }
    // The new words marked in the pictures, and the session their recordings belong to.
    var marked by rememberSaveable(round) { mutableStateOf("") }; val marks = remember(marked) { NewWords.read(marked) }
    val session = rememberSaveable(round) { "set_${now()}_${Random.nextInt(0x100000, 0x1000000).toString(16)}" }
    var wording by remember(round) { mutableIntStateOf(0) }
    var savedRecapId by rememberSaveable(round) { mutableStateOf<String?>(null) }
    var recapError by remember(round) { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            env.voiceNote.stop()
            if (env.storyRecorder.recording) env.storyRecorder.cancel()
        }
    }
    // Kept as it was through a turn of the phone and what it teaches.
    val seed = rememberSaveable(round) { s.helped }; val about = rememberSaveable(round) { Together.choose(s, seed).joinToString(" ") }
    val say = rememberSaveable(round) { Sayable.things(s, env.content.pointing, seed).joinToString(" ") }
    val plan = remember(about, say, none, tale, set.listenOnly) {
        when {
            tale.isEmpty() -> Together.plan(about.split(" "), seed, none, listenOnly = set.listenOnly, say = say.split(" "))
            tale.startsWith("strip:") -> Together.situation(tale.removePrefix("strip:"), listenOnly = set.listenOnly)
            isBusy -> Busy.session(tale.substringAfter(':'), listenOnly = set.listenOnly)
            else -> Together.story(tale)
        }
    }
    val now = remember(plan, taps) { taps.fold(plan) { t, c -> t.take(c) } }; val step = now.step
    var chosen by remember(taps, round) { mutableStateOf<String?>(null) }
    fun take(c: Char) { if (taps.isEmpty() && tale.isEmpty()) s.sitDown(); env.speaker.stop(); env.voiceNote.stop(); taps += c }
    fun tap(known: Boolean) = take(if (known) '1' else '0')
    CountTime(s, taps.length, 300)
    LaunchedEffect(begun, taps, round, audioFirst, small) {
        if (begun && !small && audioFirst && env.speaker.available) {
            env.speaker.say(now.helper ?: if (tale.isEmpty() || isBusy) Say.THANKS else Say.TOLD)
        }
    }
    if (step == null) LaunchedEffect(round) { if (!kept) { kept = true; now.keep(s, env.content.common) } }

    if (!begun) { Page("Practise with someone", env, bottom = { Primary("Start") { begun = true } }) {
        Text(tr("Sit down with someone who speaks it: a teacher, a friend, a relative. The app tells each of you what to do."), style = MaterialTheme.typography.bodyLarge)
        Panel { Text(tr("How much do you know?"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(true to "Nothing yet", false to "Some words").forEach { (v, l) -> FilterChip(none == v, { none = v; if (v) tale = "" }, { Text(tr(l)) }) } } }
        // A story or situation asks for a few words to begin with.
        if (!none) Panel { Text(tr("What shall we do?"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(tale.isEmpty(), { tale = "" }, { Text(tr("Point, do and name")) })
                FilterChip(isBusy, { tale = busy() }, { Text(tr("Talk about a busy picture")) })
                FilterChip(tale.isNotEmpty() && !isStrip && !isBusy, { tale = Together.nextTale(s.finished) }, { Text(tr("Make up a story from pictures")) })
                FilterChip(isStrip, { tale = "strip:" + Together.nextStrip(s.finished) }, { Text(tr("Everyday situations")) })
            } }
        Panel { Text(tr("Your helper reads"), style = MaterialTheme.typography.titleMedium)
            val scriptChips = if (set.hindiFirst) listOf("hi" to "हिन्दी", "ur" to "اردو", "ro" to "Roman") else listOf("ur" to "اردو", "hi" to "हिन्दी", "ro" to "Roman")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                scriptChips.filter { !set.urduOnly || it.first != "ro" }.forEach { (k, l) -> FilterChip(reads == k && !audioFirst, { reads = k; audioFirst = false }, { Text(l) }) }
                FilterChip(
                    audioFirst,
                    {
                        audioFirst = !audioFirst
                        if (audioFirst && env.speaker.available) env.speaker.say(Say.HELLO)
                    },
                    { Text(tr("By ear (no reading)")) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp)) },
                )
            } }
        Panel(color = MaterialTheme.colorScheme.primaryContainer) { Quiet("Show them this, or let them hear it:"); Helper(Say.HELLO, reads, false); if (env.speaker.voice == Voice.HINDI || env.speaker.voice == Voice.URDU) Helper(Say.HEAR, reads, false); Hear(env, Say.HELLO, reads) }
        if (env.phone.canPair) Panel {
            Text(tr("Two phones"), style = MaterialTheme.typography.titleMedium)
            val live = env.liveSession
            if (live != null && !live.ended) {
                Button({ open("paired:learner") }, Modifier.fillMaxWidth()) { Text(tr("Join live session")) }
            } else if (env.peerTransport.state == PeerConnectionState.CONNECTED) {
                Button({ open("paired:learner") }, Modifier.fillMaxWidth()) { Text(tr("Start 2-phone session")) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ open("pair:learner") }, Modifier.weight(1f)) { Text(tr("Pair with a nurturer")) }
                TextButton({ open("nurturer") }) { Text(tr("I'm helping someone learn")) }
            }
            OutlinedButton({ open("partner") }, Modifier.fillMaxWidth()) { Text(tr("Half the facts each")) }
        }
        SmallNotesEntry(env, open)
        Quiet("Put the phone between you. It takes about 10 minutes, and your helper needs no English.")
        Quiet("Nothing is recorded unless you tap Record, and any recording stays only on this phone.")
    }; return }
    if (small) { SmallTalkScreen(env, "Practise with someone", reads, audioFirst) { opened = true }; return }

    if (step == null) { Page("Practise with someone", env, bottom = { val free = wording == 0; Primary("Finish", enabled = free, onClick = env.back); TextButton({ taps = ""; kept = false; if (isStrip) tale = "strip:" + Together.nextStrip(s.finished) else if (isBusy) tale = busy() else if (tale.isNotEmpty()) tale = Together.nextTale(s.finished); round++ }, Modifier.fillMaxWidth(), enabled = free) { Text(tr("Another round")) } }) {
        Text(tr("Well done, both of you."), style = MaterialTheme.typography.headlineSmall)
        Panel(color = MaterialTheme.colorScheme.primaryContainer) { val thanks = if (tale.isEmpty() || isBusy) Say.THANKS else Say.TOLD; Helper(thanks, reads, false); Hear(env, thanks, reads) }
        if (marks.isNotEmpty()) {
            val recorded = NewWords.of(env.privateLibrary.stories, session)
            Panel {
                Quiet("Your helper says each new word in a sentence, and you'll hear them all again.")
                val title = tr("New word from a picture story"); val speaker = env.privateLibrary.profile.alias.ifBlank { tr("Your helper") }
                RecordNewWords(env, marks, reads, recorded.associate { it.newWord!!.number to it.toClip() }, wording, { wording = it }, busy = wording < 0) { n, imp ->
                    env.privateLibrary.saveStory(PrivateStory(NewWords.id(session, n), "$title · $n", speaker, StorySource.NURTURER, imp.stagedPath, imp.ext, imp.seconds, now(), reads, emptyList(), newWord = NewWord(session, n, marks[n - 1])))
                }
                if (recorded.isNotEmpty() && !env.storyRecorder.recording) Primary("Hear them and find the picture") { open("${NewWords.PAGE}:$session") }
            }
        }
        // The whole story in the past, three times, once it's finished. That is its recap too.
        val isStory = tale.isNotEmpty() && !isStrip && !isBusy
        val told = Retellings.of(env.privateLibrary.stories, session)
        if (isStory && (env.storyRecorder.available || told.isNotEmpty())) Panel {
            val pages = remember(tale) { Together.story(tale).pages }
            Quiet("Your helper tells the whole story three times, as something that happened. Then it's your turn.")
            val speaker = env.privateLibrary.profile.alias.ifBlank { tr("Your helper") }
            val name = tr(RETOLD); val names = Way.entries.associateWith { "$name · " + tr(it.label) }
            RecordRetelling(env, pages, reads, told.associate { it.retold!!.way to it.toClip() }, Way.entries.getOrNull(-wording - 1), { wording = if (it == null) 0 else -it.ordinal - 1 }, busy = wording > 0) { way, turns, imp ->
                env.privateLibrary.saveStory(PrivateStory(Retellings.id(session, way), names.getValue(way), speaker, StorySource.NURTURER, imp.stagedPath, imp.ext, imp.seconds, now(), reads, emptyList(), retold = Retold(session, pages.first(), way, turns)))
            }
            if (told.isNotEmpty() && !env.storyRecorder.recording) Primary("Hear the story, then tell it") { open("${Retellings.PAGE}:$session") }
        }
        if (noteKey.isNotEmpty() && wording == 0) Panel { HelperVoiceNote(env, noteKey, hasNote) { hasNote = it } }
        if (!isStory && wording == 0 && (env.storyRecorder.available || savedRecapId != null)) Panel {
            val recapLabel = when {
                isStrip -> Together.STRIPS.find { it.id == stripId }?.let { tr(it.title) } ?: tr("Session recap")
                isBusy -> tr("A busy picture")
                tale.isNotEmpty() -> env.content.books.find { it.id == tale }?.title
                    ?: env.content.tales.find { it.id == tale }?.title
                    ?: tr("Session recap")
                else -> tr("Session recap")
            }
            val speakerName = env.privateLibrary.profile.alias.ifBlank { tr("Your helper") }
            Text(tr("Save a recap to Personal recordings"), style = MaterialTheme.typography.titleMedium)
            Helper(Say.RECAP, reads, false)
            Hear(env, Say.RECAP, reads)
            if (env.storyRecorder.recording) {
                Text(clock(env.storyRecorder.elapsedSeconds), style = MaterialTheme.typography.titleMedium)
                Button({
                    env.storyRecorder.stop { res ->
                        res.onSuccess { imp ->
                            val randHex = List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")
                            val story = PrivateStory(
                                id = "private_recap_${now()}_$randHex",
                                title = recapLabel,
                                speaker = speakerName,
                                source = StorySource.NURTURER,
                                audioFile = imp.stagedPath,
                                audioExt = imp.ext,
                                seconds = imp.seconds,
                                createdAt = now(),
                                script = reads,
                                segments = emptyList(),
                                sent = true,
                            )
                            savedRecapId = env.privateLibrary.saveStory(story).id
                            recapError = null
                        }.onFailure { err ->
                            recapError = err.message
                        }
                    }
                }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Stop, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Stop recording"))
                }
            } else {
                OutlinedButton({
                    env.withMic {
                        env.speaker.stop(); env.clips.stop(); env.voiceNote.stop()
                        recapError = null
                        env.storyRecorder.start { recapError = it }
                    }
                }, Modifier.fillMaxWidth(), enabled = env.storyRecorder.available) {
                    Icon(Icons.Filled.FiberManualRecord, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Record session recap"))
                }
            }
            savedRecapId?.let { id ->
                Quiet("Saved to Personal recordings")
                FilledTonalButton({ open("clip:$id") }, Modifier.fillMaxWidth()) {
                    Text(tr("Open in Personal recordings"))
                }
            }
            recapError?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        if (now.notYet.isNotEmpty()) Panel { Text(tr("To practise again"), style = MaterialTheme.typography.titleMedium); now.notYet.forEach { w -> Scripts(w, set, big = false); Listen(env, w) } }
        if (now.knew.isNotEmpty()) Panel { Text(tr("You knew these"), style = MaterialTheme.typography.titleMedium); now.knew.forEach { Scripts(it, set, big = false) } }
        if (isStrip) {
            Together.STRIPS.find { it.id == stripId }?.let { st ->
                Text(tr(st.title), style = MaterialTheme.typography.titleMedium)
            }
            Quiet("You walked through an everyday situation together. Try it again another day, or pick another one.")
        } else env.content.books.find { it.id == tale }?.let { b ->
            Text(tr("The pictures come from a book. See how it tells the story."), style = MaterialTheme.typography.bodyLarge)
            Entry(b.title, if (set.showUr) b.ur else null, tr(b.sub), "book:$tale" in s.finished, Pic(env, "book:$tale")) { open("book:$tale") }
            BookCredit(env, b)
        } ?: env.content.tales.find { it.id == tale }?.let { t ->
            Text(tr("The picture comes from an old tale. See how it goes."), style = MaterialTheme.typography.bodyLarge)
            Entry(t.title, if (set.showUr) t.ur else null, tr(t.sub), "story:$tale" in s.finished, Pic(env, "story:$tale")) { open("story:$tale") }
            StoryCredit(env, t.credit!!)
        } ?: run { if (tale.isEmpty() || isBusy) Quiet("The app remembers which words you knew, and brings the others back.") }
    }; return }

    val total = now.done + now.left
    val activeFeedback = when {
        isStrip -> FeedbackTarget("strip", stripId)
        tale.isNotEmpty() -> FeedbackTarget("together", tale)
        else -> FeedbackTarget("together", "point")
    }
    /** What they look at: part of the learner's own card, or beside both cards on a tablet. */
    val wide = roomy()
    val pictures: @Composable ColumnScope.() -> Unit = {
        if (step.part == Doing.POINT) step.among.chunked(2).forEachIndexed { row, two -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { two.forEachIndexed { i, pic ->
            val shape = RoundedCornerShape(14.dp); val label = tr("Picture %d", row * 2 + i + 1); val right = pic == step.picture
            // Once they have pointed, the right one is shown, whichever they chose.
            val edge = if (chosen == null) null else if (right) MaterialTheme.colorScheme.primary else if (pic == chosen) MaterialTheme.colorScheme.error else null
            Surface(Modifier.weight(1f).aspectRatio(1.5f).clip(shape).clickable(enabled = chosen == null) { chosen = pic }.semantics { contentDescription = label; selected = pic == chosen }, shape, border = edge?.let { BorderStroke(4.dp, it) }) { Picture(env, pic, Modifier.fillMaxSize()) }
        } } } else if (step.picture != null) Banner(env, step.picture!!)
        if (step.part == Doing.RECALL && !look) Unit
        else if (step.part == Doing.SEE) NewWordPicture(env, step.pages.single(), marks, null) { marked = NewWords.write(it) }
        else if (step.whole) Whole(env, step.pages[0], tr("Picture %d", 1))
        else step.pages.chunked(2).forEachIndexed { row, two -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            two.forEachIndexed { i, p -> Photo(env, p, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(14.dp)), tr("Picture %d", row * 2 + i + 1)) }
            if (two.size == 1 && step.pages.size > 1) Spacer(Modifier.weight(1f)) } }
    }
    Page("Practise with someone", env, now.done.toFloat() / total, bottom = {
        if (now.trying) Rungs(reads) { take(it.mark) } else if (!step.part.checked || step.part == Doing.NAME) Button({ tap(true) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Helper(Say.NEXT, reads, false, false) } else {
            Helper(Say.TAP, reads, false)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ tap(false) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Helper(Say.NO, reads, false, false) }
                Button({ tap(true) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Helper(Say.YES, reads, false, false) }
            }
        }
    }, feedback = activeFeedback) {
        if (wide && (step.among.isNotEmpty() && step.part == Doing.POINT || step.picture != null || step.pages.isNotEmpty() && (step.part != Doing.RECALL || look)))
            Look(if (step.part == Doing.SEE) .85f else if (step.picture != null && step.part != Doing.POINT || step.among.size > 2) 1.5f else if (step.pages.isEmpty()) 3f else if (isBusy || step.whole) 4 / 3f else 1f, 8.dp, pictures)
        Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(Say.HELPER.read(reads), style = MaterialTheme.typography.labelLarge)
            Helper(now.helper!!, reads, true)
            // Somebody who only listens is told about the picture, so there's nothing to wait for.
            if (!(isBusy && set.listenOnly && step.part == Doing.TALK) && (now.done == 0 || plan.let { p -> taps.dropLast(1).fold(p) { t, c -> t.take(c) }.step?.part != step.part })) Helper(TIPS.getValue(step.part), reads, false)
            Hear(env, now.helper!!, reads)
        }
        Panel {
            Text(tr("You"), style = MaterialTheme.typography.labelLarge); Text(env.gist(now.learner!!), style = MaterialTheme.typography.titleMedium)
            // What they are to say themselves, and for a new word its meaning too. Elsewhere the meaning waits until they ask, so that they listen first.
            if (step.part == Doing.MEET || none && step.part == Doing.TALK) { Scripts(step.said, set, english = true); Listen(env, step.said) }
            else if (step.part != Doing.TELL && step.part != Doing.RECALL) { if (meaning) Scripts(step.said, set, big = false) else TextButton({ meaning = true }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (!step.part.checked) "What did they ask?" else "I'm lost: what does it mean?")) } }
            if (!wide) pictures()
            if (step.part == Doing.RECALL && !look) TextButton({ look = true }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (step.pages.size == 1) "Show the picture" else "Show the pictures")) }
            if (step.part == Doing.SEE) {
                Quiet("To ask for a word:"); Scripts(Together.ASK, set, big = false, english = true); Listen(env, Together.ASK)
                if (noteKey.isNotEmpty()) HelperVoiceNote(env, noteKey, hasNote) { hasNote = it }
            }
        }
        if (none) Panel { Text(tr("You can always say"), style = MaterialTheme.typography.titleMedium); if (set.urduOnly) Together.RESCUE.forEach { Scripts(it, set, big = false) } else Together.RESCUE.forEach { l -> Row { Text(l.ro, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Text(l.en, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium) } } }
    }
}

/** Optional on-device recording of the helper's wording for a story or everyday situation. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun HelperVoiceNote(env: Env, noteKey: String, hasNote: Boolean, setHasNote: (Boolean) -> Unit) {
    val v = env.voiceNote
    val playing = v.playing == noteKey
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        OutlinedButton({
            if (v.recording) {
                val ok = v.stopRecording()
                setHasNote(ok && v.has(noteKey))
            } else env.withMic {
                env.speaker.stop(); env.clips.stop(); v.stop()
                if (v.record(noteKey)) setHasNote(false)
            }
        }) {
            Icon(if (v.recording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(tr(if (v.recording) "Stop recording" else "Record helper"))
        }
        if (hasNote && !v.recording) {
            FilledTonalButton({ if (playing) v.stop() else { env.speaker.stop(); env.clips.stop(); v.play(noteKey) } }) {
                Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(tr(if (playing) "Stop" else "Play helper's voice"))
            }
            IconButton({ v.delete(noteKey); setHasNote(false) }) {
                Icon(Icons.Filled.Delete, tr("Delete recording"))
            }
        }
    }
}

/** [Listen] for the helper, in their own language. */
@Composable internal fun Hear(env: Env, l: Line, reads: String) { if (env.speaker.available) FilledTonalButton({ env.speaker.say(l) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Helper(Say.LISTEN, reads, false, false) } }

/** The helper's four answers to a try at a word, two to a row, or one under the other where the letters are large. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun Rungs(reads: String, tap: (Rung) -> Unit) {
    Helper(Say.SOUND, reads, false)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f) 1 else 2) {
        Rung.entries.forEach { r -> if (r == Rung.NOT_YET) OutlinedButton({ tap(r) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Helper(r.label, reads, false, false) }
            else FilledTonalButton({ tap(r) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Helper(r.label, reads, false, false) } }
    }
}

@Composable internal fun Helper(l: Line, reads: String, big: Boolean, wide: Boolean = true) = when (reads) {
    "ur" -> Urdu(l.ur, if (big) 24 else 18, if (wide) Modifier.fillMaxWidth() else Modifier)
    else -> Text(if (reads == "hi") l.hi else l.ro, style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium)
}
