package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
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

/** Zero-English copy used on the Nurturer phone during live two-phone sessions. */
private object LiveCopy {
    val TITLE = Line("دو فون — مل کر مشق", "दो फ़ोन — साथ अभ्यास", "Do phone — saath abhyaas", "Two phones — live")
    val PAIR_FIRST = Line("پہلے دونوں فون جوڑیں", "पहले दोनों फ़ोन जोड़ें", "Pehle donon phone jodein", "Pair phones first")
    val WHAT_TO_DO = Line("کیا کریں؟", "क्या करें?", "Kya karein?", "What shall we do?")
    val POINT = Line("دکھائیے، کیجیے، نام بتائیے", "दिखाइए, कीजिए, नाम बताइए", "Dikhaaiye, keejiye, naam bataaiye", "Point, do and name")
    val STRIPS = Line("روزمرہ کے حالات", "रोज़मर्रा के हालात", "Rozmarra ke haalaat", "Everyday situations")
    val STORY = Line("تصویروں سے کہانی بنائیے", "तस्वीरों से कहानी बनाइए", "Tasveeron se kahaani banaaiye", "Make up a story from pictures")
    val NOTHING_YET = Line("بالکل نیا", "बिल्कुल नया", "Bilkul naya", "Nothing yet")
    val SOME_WORDS = Line("کچھ لفظ آتے ہیں", "कुछ शब्द आते हैं", "Kuchh shabd aate hain", "Some words")
    val START = Line("دو فون سیشن شروع کریں", "दो फ़ोन सत्र शुरू करें", "Do phone session shuru karein", "Start 2-phone session")
    val WAIT_START = Line("ساتھی کے شروع کرنے کا انتظار ہے…", "साथी के शुरू करने का इंतज़ार है…", "Saathi ke shuru karne ka intezaar hai…", "Waiting for your partner to start…")
    val WAIT_TAP = Line("ان کے تصویر چھونے کا انتظار ہے…", "उनके तस्वीर छूने का इंतज़ार है…", "Unke tasveer chhoone ka intezaar hai…", "Waiting for them to tap…")
    val RIGHT_PIC = Line("صحیح تصویر", "सही तस्वीर", "Sahi tasveer", "Right picture")
    val DIFF_PIC = Line("دوسری تصویر", "दूसरी तस्वीर", "Doosri tasveer", "Different picture")
    val RECORD_PANEL = Line("اس تصویر پر بول کر بھیجیں", "इस तस्वीर पर बोलकर भेजें", "Is tasveer par bolkar bhejein", "Record narration")
    val STOP_REC = Line("ریکارڈنگ روکیں", "रिकॉर्डिंग रोकें", "Recording rokein", "Stop recording")
    val RECORDING = Line("ریکارڈ ہو رہا ہے…", "रिकॉर्ड हो रहा है…", "Record ho raha hai…", "Recording…")
    val SENDING = Line("بھیجا جا رہا ہے…", "भेजा जा रहा है…", "Bheja ja raha hai…", "Sending…")
    val SENT = Line("بھیج دیا گیا", "भेज दिया गया", "Bhej diya gaya", "Sent")
    val SAVE_LIB = Line("ذاتی ریکارڈنگ میں محفوظ کریں", "निजी रिकॉर्डिंग में सहेजें", "Niji recording mein sahejein", "Save to Personal recordings")
    val PLAY_ONLY = Line("صرف ابھی سننے کے لیے", "सिर्फ़ अभी सुनने के लिए", "Sirf abhi sunne ke liye", "Play now only")
    val PLAY = Line("سنیے", "सुनिए", "Suniye", "Play")
    val END = Line("سیشن ختم کریں", "सत्र समाप्त करें", "Session khatm karein", "End session")
    val ENDED = Line("سیشن ختم ہوا۔", "सत्र समाप्त हुआ।", "Session khatm hua.", "Session ended.")
    val ANOTHER = Line("ایک اور دور", "एक और दौर", "Ek aur daur", "Another round")
    val FINISH = Line("ختم", "समाप्त", "Samaapt", "Finish")
    val TO_REPEAT = Line("پھر دہرانے کے لیے", "फिर दोहराने के लिए", "Phir dohraane ke liye", "To practise again")
    val DIRECT = Line("وائی فائی پر سیدھا رابطہ", "वाई-फ़ाई पर सीधा जुड़ाव", "Wi-Fi par seedha judaav", "Direct on Wi-Fi")
    val RELAY = Line("محفوظ پیئر ٹو پیئر رابطہ", "सुरक्षित पीयर-टू-पीयर जुड़ाव", "Surakshit peer-to-peer judaav", "Encrypted peer-to-peer")
    val CONNECTED = Line("جڑا ہوا ہے", "जुड़ा हुआ है", "Juda hua hai", "Connected")
    val ALL_STRIPS = Line("سب دکھائیں", "सब दिखाएँ", "sab dikhaaen", "Show all of them")
    val CHOOSE_STRIP = Line("کوئی حالت چنیں", "कोई स्थिति चुनें", "Koi sthiti chunein", "Choose a situation")
    val RECAP_TITLE = Line("آخر میں خلاصہ ریکارڈ کریں", "आख़िर में सारांश रिकॉर्ड करें", "Aakhir mein khulaasa record karein", "Record a session recap")
    val RECORD_RECAP = Line("خلاصہ ریکارڈ کر کے بھیجیں", "सारांश रिकॉर्ड करके भेजें", "Khulaasa record karke bhejein", "Record and send recap")
    val SETUP_GUIDE = Line("دونوں فون جڑنے کے بعد نیچے والا بٹن دبا کر سیشن شروع کریں۔", "दोनों फ़ोन जुड़ने के बाद नीचे वाला बटन दबाकर सत्र शुरू करें।", "Donon phone judne ke baad neeche waala button dabaa kar session shuru karein.", "Once both phones are connected, tap the button below to start the session.")
}

/** What opens a session, for the one who speaks the language: today, or small talk. */
private fun opening(env: Env, it: PairProtocol.ControlFrame.SmallAsk, listenOnly: Boolean) = When.Opening.of(it.ask)?.guide(env.content.numbers, listenOnly) ?: if (it.ask == AfterChat.ASK) AfterChat.guide(two = true) else SmallTalk.helper(it.ask, it.again, listenOnly)

/**
 * Split-role live two-phone Together screen (Phase 2 of docs/nurturer-pairing.md).
 * Nurturer phone renders strictly zero-English prompts, tips, live tap feedback, and 1-tap panel narration.
 * Learner phone renders strictly learner cues, interactive pictures, and beamed narration playback.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun PairedTogetherScreen(env: Env, roleArg: String, open: (String) -> Unit) {
    val isNurturer = roleArg == "nurturer"
    val lib = env.privateLibrary
    val transport = env.peerTransport
    val recorder = env.storyRecorder
    val set = env.store.settings
    val script = if (isNurturer) env.nurturerScript
    else if (set.hindiFirst) "hi" else "ur"
    val connected = transport.state == PeerConnectionState.CONNECTED
    val session = env.liveSession

    fun nSay(l: Line) = l.read(script)

    if (isNurturer && lib.profile.audioFirst && session != null) {
        val liveStep = session.step
        val spoken = if (session.ended || liveStep == null) {
            if (session.tale.isEmpty()) Say.THANKS else Say.TOLD
        } else {
            session.small?.let { opening(env, it, session.listenOnly) } ?: session.together.helper!!
        }
        LaunchedEffect(session.sessionId, session.stepIndex, session.ended, lib.profile.audioFirst, session.small, session.together.tries) {
            if (env.speaker.available) env.speaker.say(spoken)
        }
    }

    var mode by rememberSaveable { mutableStateOf("point") }
    var none by rememberSaveable { mutableStateOf(set.effectivePhase == 1 && TOGETHER !in env.store.finished) }
    val firstStrip = rememberSaveable { Together.nextStrip(env.store.finished) }
    var stripId by rememberSaveable { mutableStateOf(firstStrip) }
    var everyStrip by rememberSaveable { mutableStateOf(false) }
    var taleId by rememberSaveable { mutableStateOf(Together.nextTale(env.store.finished)) }
    var saveToLib by rememberSaveable { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var sendNote by remember { mutableStateOf<String?>(null) }
    var wording by remember { mutableIntStateOf(0) }
    var wordNote by remember { mutableStateOf<String?>(null) }
    var pastNote by remember { mutableStateOf<String?>(null) }
    var meaning by remember(session?.sessionId, session?.stepIndex) { mutableStateOf(false) }
    var look by remember(session?.sessionId, session?.stepIndex) { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            env.speaker.stop()
            env.clips.stop()
            if (recorder.recording) recorder.cancel()
        }
    }

    val pageTitle = if (isNurturer) nSay(LiveCopy.TITLE) else "Two phones"
    // Whether this meeting has had its small talk; another round doesn't begin it again.
    var opened by rememberSaveable { mutableStateOf(false) }
    // From the third level on something to do is offered once they have chatted.
    var offering by rememberSaveable { mutableStateOf(false) }; var more by rememberSaveable { mutableStateOf(false) }

    // ── Setup state (before SessionStart) ───────────────────────────────────────────
    if (session == null) {
        Page(pageTitle, env, bottom = {
            if (!connected) {
                Primary(if (isNurturer) nSay(LiveCopy.PAIR_FIRST) else "Pair phones first") { open("pair:$roleArg") }
            } else {
                Primary(if (isNurturer) nSay(LiveCopy.START) else "Start 2-phone session") {
                    val randHex = List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")
                    val seed = env.store.helped; if (mode == "point") env.store.sitDown()
                    val chosen = when {
                        mode != "point" -> emptyList()
                        isNurturer -> PairedSession.defaultChosen(seed)
                        else -> Together.choose(env.store, seed)
                    }
                    val frame = PairProtocol.ControlFrame.SessionStart(
                        sessionId = "sess_${now()}_$randHex",
                        hostRole = roleArg,
                        mode = mode,
                        tale = when (mode) { "strip" -> stripId; "story" -> taleId; else -> "" },
                        chosen = chosen,
                        seed = seed,
                        none = none,
                        listenOnly = if (isNurturer) false else set.listenOnly,
                        say = if (isNurturer || mode != "point") emptyList() else Sayable.things(env.store, env.content.pointing, seed),
                    )
                    env.startPairedSession(frame, roleArg)
                    transport.sendControl(frame)
                }
            }
        }) {
            val badge = when (transport.pathKind) {
                PeerPathKind.DIRECT_WIFI -> if (isNurturer) nSay(LiveCopy.DIRECT) else tr("Direct on Wi-Fi")
                PeerPathKind.ENCRYPTED_RELAY -> if (isNurturer) nSay(LiveCopy.RELAY) else tr("Encrypted peer-to-peer")
                PeerPathKind.NONE -> if (connected) {
                    if (isNurturer) nSay(LiveCopy.CONNECTED) else tr("Connected")
                } else {
                    if (isNurturer) nSay(LiveCopy.PAIR_FIRST) else tr("Pair phones first")
                }
            }
            Panel(color = if (connected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
                Text(badge, style = MaterialTheme.typography.titleMedium)
                transport.connectedPeer?.let { Text(it.alias, style = MaterialTheme.typography.bodyMedium) }
                if (isNurturer) Hear(env, LiveCopy.SETUP_GUIDE, script)
            }

            Panel {
                Text(if (isNurturer) nSay(LiveCopy.WHAT_TO_DO) else tr("What shall we do?"), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(mode == "point", { mode = "point" }, { Text(if (isNurturer) nSay(LiveCopy.POINT) else tr("Point, do and name")) })
                    FilterChip(mode == "strip", { mode = "strip" }, { Text(if (isNurturer) nSay(LiveCopy.STRIPS) else tr("Everyday situations")) })
                    FilterChip(mode == "story", { mode = "story" }, { Text(if (isNurturer) nSay(LiveCopy.STORY) else tr("Make up a story from pictures")) })
                }
            }

            if (mode == "point") Panel {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(none, { none = true }, { Text(if (isNurturer) nSay(LiveCopy.NOTHING_YET) else tr("Nothing yet")) })
                    FilterChip(!none, { none = false }, { Text(if (isNurturer) nSay(LiveCopy.SOME_WORDS) else tr("Some words")) })
                }
            } else if (mode == "strip") Panel {
                Text(if (isNurturer) nSay(LiveCopy.CHOOSE_STRIP) else tr("Choose a situation"), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val some = if (everyStrip) Together.STRIPS else Together.someStrips(env.store.finished, firstStrip)
                    some.forEach { st ->
                        FilterChip(
                            stripId == st.id,
                            { stripId = st.id },
                            { Text(if (isNurturer) st.helper.read(script).take(22) else tr(st.title)) },
                        )
                    }
                    if (!everyStrip) TextButton({ everyStrip = true }) { Text(if (isNurturer) nSay(LiveCopy.ALL_STRIPS) else tr("Show all of them")) }
                }
            }

            if (connected) {
                Text(if (isNurturer) nSay(LiveCopy.WAIT_START) else tr("Waiting for your partner to start…"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton({ open("partner") }, Modifier.fillMaxWidth()) { Text(tr("Half the facts each")) }
            }
        }
        return
    }

    if (!isNurturer) LaunchedEffect(session.together.met) { env.store.meet(session.together.met) }

    // ── Completed or ended state ────────────────────────────────────────────────────
    val step = session.step
    if (step == null || session.ended) {
        if (step == null && !isNurturer) {
            LaunchedEffect(session.sessionId) {
                if (env.liveKeptSessionId != session.sessionId) {
                    env.liveKeptSessionId = session.sessionId
                    session.together.keep(env.store, env.content.common)
                }
            }
        }
        Page(pageTitle, env, bottom = {
            // A recording under way isn't lost to a stray tap.
            Primary(if (isNurturer) nSay(LiveCopy.FINISH) else "Finish", enabled = wording == 0 && !sending) {
                env.endPairedSession(sendEnd = !session.ended)
                env.back()
            }
            TextButton({
                env.endPairedSession(sendEnd = false)
                sendNote = null; wordNote = null; pastNote = null
            }, Modifier.fillMaxWidth(), enabled = wording == 0 && !sending) {
                Text(if (isNurturer) nSay(LiveCopy.ANOTHER) else tr("Another round"))
            }
        }) {
            if (session.ended && step != null) {
                Text(if (isNurturer) nSay(LiveCopy.ENDED) else tr("Session ended."), style = MaterialTheme.typography.headlineSmall)
            } else if (isNurturer) {
                val thanks = if (session.tale.isEmpty()) Say.THANKS else Say.TOLD
                Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                    Helper(thanks, script, false)
                    Hear(env, thanks, script)
                }
                // The learner notes what comes of it, on their own phone.
                Panel(color = MaterialTheme.colorScheme.primaryContainer) { Helper(LookBack.GUIDE, script, false); Hear(env, LookBack.GUIDE, script) }
                if (session.together.notYet.isNotEmpty()) Panel {
                    Text(nSay(LiveCopy.TO_REPEAT), style = MaterialTheme.typography.titleMedium)
                    session.together.notYet.forEach { w -> Helper(w, script, false) }
                }
                if (session.marks.isNotEmpty()) Panel {
                    val saved = session.marks.mapIndexedNotNull { i, m -> session.panelAudio[NewWords.step(i + 1, m)]?.let { i + 1 to it.toClip() } }.toMap()
                    RecordNewWords(env, session.marks, script, saved, wording, { wording = it }, busy = sending || !connected || wording < 0) { n, imp ->
                        val word = session.marks[n - 1]
                        val meta = PairProtocol.ControlFrame.PanelRecording(
                            sessionId = session.sessionId, stepId = NewWords.step(n, word), panelPath = word.page,
                            title = "${nSay(NewWordSay.ADD)} · $n", speaker = lib.profile.alias.ifBlank { nSay(Say.HELPER) },
                            audioExt = imp.ext, bytes = imp.bytes, sha256 = "", seconds = imp.seconds, script = script,
                            saveToLibrary = true, storyId = NewWords.id(session.sessionId, n),
                        )
                        sending = true; wordNote = nSay(LiveCopy.SENDING)
                        transport.sendPanelRecording(meta, imp.stagedPath) { ok, _ ->
                            sending = false
                            // Only what has arrived counts as done; the rest can be recorded again.
                            wordNote = nSay(if (ok) LiveCopy.SENT else NewWordSay.TROUBLE)
                            if (ok) env.liveSession?.let { cur ->
                                env.liveSession = PairedSession.withPanelAudio(cur, PanelClip(meta.storyId, meta.stepId, meta.panelPath, meta.title, meta.speaker, imp.stagedPath, imp.ext, imp.seconds, script, true))
                            }
                        }
                    }
                    wordNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                // The whole story in the past, three times. That is its recap too.
                if (session.mode == "story" && recorder.available) Panel {
                    val pages = remember(session.tale) { Together.story(session.tale).pages }
                    val told = session.panelAudio.values.mapNotNull { c -> Retellings.sent(session.sessionId, c.stepId, c.panelPath)?.let { it.way to c.toClip() } }.toMap()
                    RecordRetelling(env, pages, script, told, Way.entries.getOrNull(-wording - 1), { wording = if (it == null) 0 else -it.ordinal - 1 }, busy = sending || !connected || wording > 0) { way, turns, imp ->
                        val meta = PairProtocol.ControlFrame.PanelRecording(
                            sessionId = session.sessionId, stepId = Retellings.step(way, turns), panelPath = pages.first(),
                            title = "${nSay(RetoldSay.NAME)} · ${way.ordinal + 1}", speaker = lib.profile.alias.ifBlank { nSay(Say.HELPER) },
                            audioExt = imp.ext, bytes = imp.bytes, sha256 = "", seconds = imp.seconds, script = script,
                            saveToLibrary = true, storyId = Retellings.id(session.sessionId, way),
                        )
                        sending = true; pastNote = nSay(LiveCopy.SENDING)
                        transport.sendPanelRecording(meta, imp.stagedPath) { ok, _ ->
                            sending = false
                            pastNote = nSay(if (ok) LiveCopy.SENT else NewWordSay.TROUBLE)
                            if (ok) env.liveSession?.let { cur ->
                                env.liveSession = PairedSession.withPanelAudio(cur, PanelClip(meta.storyId, meta.stepId, meta.panelPath, meta.title, meta.speaker, imp.stagedPath, imp.ext, imp.seconds, script, true))
                            }
                        }
                    }
                    pastNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                val sentRecap = session.panelAudio["recap"]
                if (session.mode != "story" && wording == 0) Panel {
                    Text(nSay(LiveCopy.RECAP_TITLE), style = MaterialTheme.typography.titleMedium)
                    Helper(Say.RECAP, script, false)
                    Hear(env, Say.RECAP, script)
                    if (recorder.recording) {
                        Text(nSay(LiveCopy.RECORDING) + " " + clock(recorder.elapsedSeconds), style = MaterialTheme.typography.titleMedium)
                        Button({
                            recorder.stop { res ->
                                res.onSuccess { imp ->
                                    sending = true
                                    sendNote = nSay(LiveCopy.SENDING)
                                    val randHex = List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")
                                    val storyId = "private_recap_${now()}_$randHex"
                                    val speakerName = lib.profile.alias.ifBlank { nSay(Say.HELPER) }
                                    val meta = PairProtocol.ControlFrame.PanelRecording(
                                        sessionId = session.sessionId,
                                        stepId = "recap",
                                        panelPath = "",
                                        title = nSay(LiveCopy.RECAP_TITLE),
                                        speaker = speakerName,
                                        audioExt = imp.ext,
                                        bytes = imp.bytes,
                                        sha256 = "",
                                        seconds = imp.seconds,
                                        script = script,
                                        saveToLibrary = true,
                                        storyId = storyId,
                                    )
                                    transport.sendPanelRecording(meta, imp.stagedPath) { ok, err ->
                                        sending = false
                                        if (ok) {
                                            sendNote = nSay(LiveCopy.SENT)
                                            val preview = PanelClip(
                                                id = storyId,
                                                stepId = "recap",
                                                panelPath = "",
                                                title = meta.title,
                                                speaker = meta.speaker,
                                                audioPath = imp.stagedPath,
                                                audioExt = imp.ext,
                                                seconds = imp.seconds,
                                                script = script,
                                                savedToLibrary = true,
                                            )
                                            env.liveSession?.let { cur ->
                                                env.liveSession = PairedSession.withPanelAudio(cur, preview)
                                            }
                                        } else {
                                            sendNote = err ?: nSay(LiveCopy.END)
                                        }
                                    }
                                }.onFailure { err ->
                                    sendNote = err.message
                                }
                            }
                        }, Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Stop, null)
                            Spacer(Modifier.width(8.dp))
                            Text(nSay(LiveCopy.STOP_REC))
                        }
                    } else {
                        OutlinedButton({
                            env.withMic {
                                env.speaker.stop(); env.clips.stop()
                                recorder.start { err -> sendNote = err }
                            }
                        }, Modifier.fillMaxWidth(), enabled = recorder.available && connected && !sending) {
                            Icon(Icons.Filled.FiberManualRecord, null)
                            Spacer(Modifier.width(8.dp))
                            Text(nSay(LiveCopy.RECORD_RECAP))
                        }
                    }
                    sendNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    sentRecap?.let { clip -> PlayBar(env, clip.toClip(), label = nSay(LiveCopy.PLAY)) }
                }
            } else {
                Text(tr("Well done, both of you."), style = MaterialTheme.typography.headlineSmall)
                if (!LookBack.done(env.store)) Button({ env.speaker.stop(); env.clips.stop(); open("${LookBack.PAGE}:${LookBack.TWO}") }, Modifier.fillMaxWidth()) { Text(tr(LOOK_TOGETHER)) }
                val words = NewWords.of(lib.stories, session.sessionId)
                if (words.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(tr("New words from your guide"), style = MaterialTheme.typography.titleMedium)
                    Quiet(tr("Words: %d", words.size))
                    Button({ open("${NewWords.PAGE}:${session.sessionId}") }, Modifier.fillMaxWidth()) { Text(tr("Hear them and find the picture")) }
                } else if (session.marks.isNotEmpty()) Quiet("Your guide is recording the new words. They'll come here.")
                val told = Retellings.of(lib.stories, session.sessionId)
                if (told.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(tr(RETOLD), style = MaterialTheme.typography.titleMedium)
                    told.forEach { Quiet(it.retold!!.way.label) }
                    Button({ open("${Retellings.PAGE}:${session.sessionId}") }, Modifier.fillMaxWidth()) { Text(tr("Hear the story, then tell it")) }
                } else if (session.mode == "story") Quiet("Your guide can now tell the whole story three times, as something that happened. It will come here.")
                val recap = session.panelAudio["recap"]
                if (recap != null) {
                    Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(tr("Session recap from your guide"), style = MaterialTheme.typography.titleMedium)
                        PlayBar(env, recap.toClip(), label = "Play")
                        if (recap.savedToLibrary) {
                            Quiet("Saved to Personal recordings")
                            if (env.clip(recap.id) != null) {
                                OutlinedButton({ open("clip:${recap.id}") }, Modifier.fillMaxWidth()) {
                                    Text(tr("Open in Personal recordings"))
                                }
                            }
                        } else {
                            OutlinedButton({
                                val randHex = List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")
                                val saved = lib.saveStory(recap.toPrivateStory(now(), randHex))
                                env.liveSession?.let { cur ->
                                    env.liveSession = PairedSession.markPanelSaved(cur, "recap", saved.id)
                                }
                            }, Modifier.fillMaxWidth()) {
                                Text(tr("Save to Personal recordings"))
                            }
                        }
                    }
                }
                if (session.together.notYet.isNotEmpty()) Panel {
                    Text(tr("To practise again"), style = MaterialTheme.typography.titleMedium)
                    session.together.notYet.forEach { w -> Scripts(w, set, big = false); Listen(env, w) }
                }
                if (session.together.knew.isNotEmpty()) Panel {
                    Text(tr("You knew these"), style = MaterialTheme.typography.titleMedium)
                    session.together.knew.forEach { Scripts(it, set, big = false) }
                }
                if (session.mode == "story") {
                    env.content.books.find { it.id == session.tale }?.let { b ->
                        Entry(b.title, if (set.showUr) b.ur else null, tr(b.sub), "book:${session.tale}" in env.store.finished, Pic(env, "book:${session.tale}")) { open("book:${session.tale}") }
                    } ?: env.content.tales.find { it.id == session.tale }?.let { t ->
                        Entry(t.title, if (set.showUr) t.ur else null, tr(t.sub), "story:${session.tale}" in env.store.finished, Pic(env, "story:${session.tale}")) { open("story:${session.tale}") }
                    }
                }
            }
        }
        return
    }

    /** Tells the other phone what is being asked, or with "" that the session goes on. */
    fun asks(ask: String, again: Boolean) {
        val frame = PairProtocol.ControlFrame.SmallAsk(session.sessionId, ask, again)
        env.liveSession = env.liveSession?.let { PairedSession.apply(it, frame) }
        transport.sendControl(frame)
    }

    // ── Small talk to open with ─────────────────────────────────────────────────────
    if (isNurturer) session.small?.let { small ->
        SmallTalkHelper(env, pageTitle, opening(env, small, session.listenOnly)!!, script, nSay(LiveCopy.END)) { env.endPairedSession(sendEnd = true); env.back() }
        return
    }
    if (!isNurturer && !session.none && !opened && session.stepIndex == 0) {
        SmallTalkScreen(env, pageTitle, null, listenOnly = session.listenOnly, more = more, changed = ::asks) { opened = true; offering = AfterChat.due(env.store) }
        return
    }
    if (!isNurturer && offering && session.stepIndex == 0) {
        // The other phone waits, and says so, until they go on with the session or end it here.
        LaunchedEffect(session.sessionId) { asks(AfterChat.ASK, false) }
        AfterChatScreen(env, pageTitle, null, false, roundOf(session.mode), session.mode != "point", open, chat = { offering = false; more = true; opened = false }, end = { env.endPairedSession(sendEnd = true); env.back() }) { asks("", false); offering = false }
        return
    }

    // ── Active split-role step ──────────────────────────────────────────────────────
    val total = (session.together.done + session.together.left).coerceAtLeast(1)
    val beamed = session.panelAudio[step.id]

    /** Both phones show the same numbers, whichever was tapped. */
    fun mark(marks: List<WordMark>) {
        val frame = PairProtocol.ControlFrame.WordMarks(session.sessionId, NewWords.write(marks))
        env.liveSession = PairedSession.apply(session, frame)
        transport.sendControl(frame)
    }

    fun advance(known: Boolean) {
        env.speaker.stop()
        env.clips.stop()
        if (recorder.recording) recorder.cancel()
        sendNote = null
        val frame = PairProtocol.ControlFrame.StepAdvance(session.sessionId, session.stepIndex, known)
        env.liveSession = PairedSession.apply(session, frame)
        transport.sendControl(frame)
    }

    /** Both phones count the tries. */
    fun tried(rung: Rung) {
        env.speaker.stop()
        val frame = PairProtocol.ControlFrame.Tried(session.sessionId, session.stepIndex, session.together.tries.rungs.size, "${rung.mark}")
        env.liveSession = PairedSession.apply(session, frame)
        transport.sendControl(frame)
    }

    Page(
        pageTitle,
        env,
        session.together.done.toFloat() / total,
        bottom = {
            if (isNurturer) {
                if (session.together.trying) {
                    Rungs(script, ::tried)
                } else if (!step.part.checked || step.part == Doing.NAME) {
                    Button({ advance(step.part != Doing.NAME || session.together.tries.best > Rung.NOT_YET) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                        Helper(Say.NEXT, script, false, false)
                    }
                } else {
                    Helper(Say.TAP, script, false)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({ advance(false) }, Modifier.weight(1f).heightIn(min = 50.dp)) {
                            Helper(Say.NO, script, false, false)
                        }
                        Button({ advance(true) }, Modifier.weight(1f).heightIn(min = 50.dp)) {
                            Helper(Say.YES, script, false, false)
                        }
                    }
                }
                TextButton({ env.endPairedSession(sendEnd = true); env.back() }, Modifier.fillMaxWidth()) {
                    Text(nSay(LiveCopy.END))
                }
            } else {
                Quiet("Your guide moves to the next step.")
                OutlinedButton({ env.endPairedSession(sendEnd = true); env.back() }, Modifier.fillMaxWidth()) {
                    Text(tr("End session"))
                }
            }
        },
    ) {
        if (isNurturer) {
            // ── Nurturer view: helper prompt + tips + tap mirror + panel narration ───
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Text(Say.HELPER.read(script), style = MaterialTheme.typography.labelLarge)
                Helper(session.together.helper!!, script, true)
                Helper(SittingSay.TIPS.getValue(step.part), script, false)
                Hear(env, session.together.helper!!, script)
            }

            if (step.part == Doing.POINT) {
                val tapped = session.learnerTap
                Panel(
                    color = when (session.learnerTapCorrect) {
                        true -> MaterialTheme.colorScheme.secondaryContainer
                        false -> MaterialTheme.colorScheme.errorContainer
                        null -> MaterialTheme.colorScheme.surfaceContainerLow
                    }
                ) {
                    Text(
                        when (session.learnerTapCorrect) {
                            true -> nSay(LiveCopy.RIGHT_PIC)
                            false -> nSay(LiveCopy.DIFF_PIC)
                            null -> nSay(LiveCopy.WAIT_TAP)
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    step.among.chunked(2).forEachIndexed { row, two ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            two.forEachIndexed { i, pic ->
                                val shape = RoundedCornerShape(14.dp)
                                val right = pic == step.picture
                                val edge = when {
                                    tapped == null && right -> MaterialTheme.colorScheme.outline
                                    tapped == pic && right -> MaterialTheme.colorScheme.primary
                                    tapped == pic && !right -> MaterialTheme.colorScheme.error
                                    tapped != null && right -> MaterialTheme.colorScheme.primary
                                    else -> null
                                }
                                Surface(
                                    Modifier.weight(1f).aspectRatio(1.5f).clip(shape)
                                        .semantics { contentDescription = nSay(LiveCopy.POINT) + " ${row * 2 + i + 1}"; selected = pic == tapped },
                                    shape,
                                    border = edge?.let { BorderStroke(4.dp, it) },
                                ) { Picture(env, pic, Modifier.fillMaxSize()) }
                            }
                        }
                    }
                }
            } else {
                Panel {
                    if (step.picture != null) Banner(env, step.picture!!)
                    else if (step.part == Doing.SEE) NewWordPicture(env, step.pages.single(), session.marks, script, ::mark)
                    else if (step.whole) Whole(env, step.pages[0], "1")
                    else step.pages.chunked(2).forEachIndexed { row, two ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            two.forEachIndexed { i, p ->
                                Photo(env, p, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(14.dp)), "${row * 2 + i + 1}")
                            }
                            if (two.size == 1 && step.pages.size > 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // 1-tap panel narration recording & beaming on story/strip steps
            if (step.part == Doing.SEE || step.part == Doing.TELL || step.part == Doing.RECALL) {
                Panel {
                    Text(nSay(LiveCopy.RECORD_PANEL), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(saveToLib, { saveToLib = true }, { Text(nSay(LiveCopy.SAVE_LIB)) })
                        FilterChip(!saveToLib, { saveToLib = false }, { Text(nSay(LiveCopy.PLAY_ONLY)) })
                    }
                    if (recorder.recording) {
                        Text(nSay(LiveCopy.RECORDING) + " " + clock(recorder.elapsedSeconds), style = MaterialTheme.typography.titleMedium)
                        Button({
                            recorder.stop { res ->
                                res.onSuccess { imp ->
                                    sending = true
                                    sendNote = nSay(LiveCopy.SENDING)
                                    val randHex = List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")
                                    val panelTitle = step.word.read(script).ifBlank { nSay(LiveCopy.TITLE) }
                                    val speakerName = lib.profile.alias.ifBlank { "Guide" }
                                    val storyId = if (saveToLib) PrivateStory.newId(now(), randHex) else "${PRIVATE_PREFIX}ephem_$randHex"
                                    val meta = PairProtocol.ControlFrame.PanelRecording(
                                        sessionId = session.sessionId,
                                        stepId = step.id,
                                        panelPath = step.pages.firstOrNull().orEmpty(),
                                        title = panelTitle,
                                        speaker = speakerName,
                                        audioExt = imp.ext,
                                        bytes = imp.bytes,
                                        sha256 = "",
                                        seconds = imp.seconds,
                                        script = script,
                                        saveToLibrary = saveToLib,
                                        storyId = if (saveToLib) storyId else "",
                                    )
                                    transport.sendPanelRecording(meta, imp.stagedPath) { ok, err ->
                                        sending = false
                                        if (ok) {
                                            sendNote = nSay(LiveCopy.SENT)
                                            val preview = PanelClip(
                                                id = storyId,
                                                stepId = step.id,
                                                panelPath = meta.panelPath,
                                                title = meta.title,
                                                speaker = meta.speaker,
                                                audioPath = imp.stagedPath,
                                                audioExt = imp.ext,
                                                seconds = imp.seconds,
                                                script = script,
                                                savedToLibrary = saveToLib,
                                            )
                                            env.liveSession?.let { cur ->
                                                env.liveSession = PairedSession.withPanelAudio(cur, preview)
                                            }
                                        } else {
                                            sendNote = err ?: nSay(LiveCopy.END)
                                        }
                                    }
                                }.onFailure { err ->
                                    sendNote = err.message
                                }
                            }
                        }, Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Stop, null)
                            Spacer(Modifier.width(8.dp))
                            Text(nSay(LiveCopy.STOP_REC))
                        }
                    } else {
                        Button({
                            env.withMic {
                                env.speaker.stop(); env.clips.stop()
                                recorder.start { err -> sendNote = err }
                            }
                        }, Modifier.fillMaxWidth(), enabled = recorder.available && connected && !sending) {
                            Icon(Icons.Filled.FiberManualRecord, null)
                            Spacer(Modifier.width(8.dp))
                            Text(nSay(LiveCopy.RECORD_PANEL))
                        }
                    }
                    sendNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    beamed?.let { clip -> PlayBar(env, clip.toClip(), label = nSay(LiveCopy.PLAY)) }
                }
            }
        } else {
            // ── Learner view: strictly learner cues only (never step.helper or its tips) ─
            Panel {
                Text(tr("You"), style = MaterialTheme.typography.labelLarge)
                Text(env.gist(session.together.learner!!), style = MaterialTheme.typography.titleMedium)
                if (step.part == Doing.MEET || session.none && step.part == Doing.TALK) {
                    Scripts(step.said, set, english = true)
                    Listen(env, step.said)
                } else if (step.part != Doing.TELL && step.part != Doing.RECALL) {
                    if (meaning) {
                        Scripts(step.said, set, big = false)
                    } else {
                        TextButton({ meaning = true }, contentPadding = PaddingValues(0.dp)) {
                            Text(tr(if (!step.part.checked) "What did they ask?" else "I'm lost: what does it mean?"))
                        }
                    }
                }

                if (step.part == Doing.POINT) {
                    step.among.chunked(2).forEachIndexed { row, two ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            two.forEachIndexed { i, pic ->
                                val shape = RoundedCornerShape(14.dp)
                                val label = tr("Picture %d", row * 2 + i + 1)
                                val picked = session.learnerTap == pic
                                val edge = if (picked) MaterialTheme.colorScheme.primary else null
                                Surface(
                                    Modifier.weight(1f).aspectRatio(1.5f).clip(shape)
                                        .clickable {
                                            val tap = PairProtocol.ControlFrame.LearnerTap(session.sessionId, session.stepIndex, pic)
                                            env.liveSession = PairedSession.apply(session, tap)
                                            transport.sendControl(tap)
                                        }
                                        .semantics { contentDescription = label; selected = picked },
                                    shape,
                                    border = edge?.let { BorderStroke(4.dp, it) },
                                ) { Picture(env, pic, Modifier.fillMaxSize()) }
                            }
                        }
                    }
                } else if (step.picture != null) {
                    Banner(env, step.picture!!)
                }

                if (step.part == Doing.RECALL && !look) {
                    TextButton({ look = true }, contentPadding = PaddingValues(0.dp)) {
                        Text(tr(if (step.pages.size == 1) "Show the picture" else "Show the pictures"))
                    }
                } else if (step.part == Doing.SEE) {
                    NewWordPicture(env, step.pages.single(), session.marks, null, ::mark)
                } else if (step.whole) {
                    Whole(env, step.pages[0], tr("Picture %d", 1))
                } else {
                    step.pages.chunked(2).forEachIndexed { row, two ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            two.forEachIndexed { i, p ->
                                Photo(env, p, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(14.dp)), tr("Picture %d", row * 2 + i + 1))
                            }
                            if (two.size == 1 && step.pages.size > 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                if (step.part == Doing.SEE) {
                    Quiet("To ask for a word:")
                    Scripts(Together.ASK, set, big = false, english = true)
                    Listen(env, Together.ASK)
                }
            }

            // Beamed panel narration card on Learner phone
            if (beamed != null) {
                Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(tr("Narration from your guide"), style = MaterialTheme.typography.titleMedium)
                    PlayBar(env, beamed.toClip(), label = "Play")
                    if (beamed.savedToLibrary) {
                        Quiet("Saved to Personal recordings")
                    } else {
                        OutlinedButton({
                            val randHex = List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")
                            val saved = lib.saveStory(beamed.toPrivateStory(now(), randHex))
                            env.liveSession?.let { cur ->
                                env.liveSession = PairedSession.markPanelSaved(cur, step.id, saved.id)
                            }
                        }, Modifier.fillMaxWidth()) {
                            Text(tr("Save to Personal recordings"))
                        }
                    }
                }
            }

            if (session.none) Panel {
                Text(tr("You can always say"), style = MaterialTheme.typography.titleMedium)
                if (set.urduOnly) Together.RESCUE.forEach { Scripts(it, set, big = false) }
                else Together.RESCUE.forEach { l ->
                    Row {
                        Text(l.ro, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Text(l.en, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
