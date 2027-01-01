package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Zero-English Nurturer copy; always shown in the nurturer's chosen script ("hi", "ur", or "ro"). */
private object NurturerCopy {
    val TITLE = Line("رہنما موڈ", "रहनुमा मोड", "Rehnuma mode", "Guide mode")
    val SETUP_TITLE = Line("آپ کون سی لکھائی پڑھتے ہیں؟", "आप कौन सी लिखाई पढ़ते हैं?", "Aap kaun si likhaai padhte hain?", "Which script do you read?")
    val BY_EAR = Line("سن کر (بغیر پڑھے)", "सुनकर (बिना पढ़े)", "Sun kar (bina padhe)", "By ear (no reading)")
    val SETUP_INTRO = Line("خوش آمدید! اگر آپ پڑھنا نہیں چاہتے تو سن کر والا بٹن دبائیے، پھر نام لکھے بغیر آگے بڑھیں۔", "नमस्ते! अगर आप पढ़ना नहीं चाहते तो सुनकर वाला बटन दबाइए, फिर बिना नाम लिखे आगे बढ़ें।", "Namaste! Agar aap padhna nahin chaahte to sun kar waala button dabaaiye, phir bina naam likhe aage badhein.", "Welcome! If you'd rather not read, tap By ear, then continue without typing a name.")
    val DEFAULT_ALIAS = Line("رہنما", "रहनुमा", "Guide", "Guide")
    val HOME_GUIDE = Line("یہاں سے کیو آر دکھا کر یا اسکین کر کے دوسرے فون سے جڑیں، دو فون پر مشق شروع کریں، یا اپنی کہانی ریکارڈ کریں۔", "यहाँ से क्यूआर दिखाकर या स्कैन करके दूसरे फ़ोन से जुड़ें, दो फ़ोन पर अभ्यास शुरू करें, या अपनी कहानी रिकॉर्ड करें।", "Yahaan se QR dikha kar doosre phone se judein, do phone par abhyaas shuru karein, ya apni kahaani record karein.", "From here, connect with QR, start a two-phone session, or record a story.")
    val NICK_LABEL = Line("آپ کا مختصر نام", "आपका छोटा नाम", "Aapka chhota naam", "Your short name")
    val SAVE = Line("آگے بڑھیں", "आगे बढ़ें", "Aage badhein", "Continue")
    val LEARNER_CARD = Line("جڑے ہوئے سیکھنے والے", "जुड़े हुए सीखने वाले", "Jude hue seekhne waale", "Paired learner")
    val UNPAIRED = Line("ابھی کوئی فون نہیں جڑا ہے۔", "अभी कोई फ़ोन नहीं जुड़ा है।", "Abhi koi phone nahin juda hai.", "No phone paired yet.")
    val RECONNECT = Line("دوبارہ جڑیں", "दोबारा जुड़ें", "Dobaara judein", "Reconnect")
    val DISCONNECT = Line("رابطہ بند کریں", "जुड़ाव बंद करें", "Judaav band karein", "Disconnect")
    val SHOW_QR = Line("کیو آر دکھائیں", "क्यूआर दिखाएँ", "QR dikhaayein", "Show QR")
    val SCAN_QR = Line("کیو آر اسکین کریں", "क्यूआर स्कैन करें", "QR scan karein", "Scan QR")
    val TELL_STORY = Line("اپنی زندگی کی کہانی سنائیے", "अपनी ज़िंदगी की कहानी सुनाइए", "Apni zindagi ki kahaani sunaaiye", "Tell a story from your life")
    val FREE_RECORD = Line("اپنی پسند سے ریکارڈ کریں", "अपनी पसंद से रिकॉर्ड करें", "Apni pasand se record karein", "Record any topic")
    val PROMPTS_TOGGLE = Line("کہانی کے لیے کچھ موضوع", "कहानी के लिए कुछ विषय", "Kahaani ke liye kuchh vishay", "Story prompts")
    val OUTBOX = Line("بھیجنے کے لیے رکھی کہانیاں", "भेजने के लिए रखी कहानियाँ", "Bhejne ke liye rakhi kahaaniyaan", "Saved drafts & outbox")
    val SENT = Line("بھیج دی گئی", "भेज दी गई", "Bhej di gayi", "Sent")
    val SEND_NOW = Line("ابھی بھیجیں", "अभी भेजें", "Abhi bhejein", "Send now")
    val EDIT = Line("دیکھیں / بدلیں", "देखें / बदलें", "Dekhein / badlein", "Edit")
    val BACK_LEARNER = Line("سیکھنے والے موڈ پر واپس جائیں", "सीखने वाले मोड पर वापस जाएँ", "Seekhne waale mode par waapas jaayein", "Switch to Learner mode")
    val PRIVACY_NOTE = Line("یہ کہانیاں صرف آپ دونوں کے فون پر رہتی ہیں۔ انٹرنیٹ پر شیئر نہیں ہوتیں۔", "ये कहानियाँ सिर्फ़ आप दोनों के फ़ोन पर रहती हैं। इंटरनेट पर शेयर नहीं होतीं।", "Yeh kahaaniyaan sirf aap donon ke phone par rehti hain.", "Private to you and your learner.")
    val DIRECT = Line("وائی فائی پر سیدھا رابطہ", "वाई-फ़ाई पर सीधा जुड़ाव", "Wi-Fi par seedha judaav", "Direct on Wi-Fi")
    val RELAY = Line("محفوظ پیئر ٹو پیئر رابطہ", "सुरक्षित पीयर-टू-पीयर जुड़ाव", "Surakshit peer-to-peer judaav", "Encrypted peer-to-peer")
    val CONNECTED = Line("جڑا ہوا ہے", "जुड़ा हुआ है", "Juda hua hai", "Connected")
    val CONNECTING = Line("جڑ رہا ہے…", "जुड़ रहा है…", "Jud raha hai…", "Connecting…")
    val PRACTISE_TOGETHER = Line("دو فون کے ساتھ مل کر مشق کریں", "दो फ़ोन के साथ मिलकर अभ्यास करें", "Do phone ke saath milkar abhyaas karein", "Practise together (2 phones)")
    val JOIN_LIVE = Line("جاری سیشن میں شامل ہوں", "चल रहे सत्र में जुड़ें", "Chal rahe session mein judein", "Join live session")
    val TO_FRIEND = Line("یہی کہانی کسی دوست کو سنائیے", "यही कहानी किसी दोस्त को सुनाइए", "Yahi kahaani kisi dost ko sunaaiye", "Tell this story to a friend too")
    val SKETCH_STORY = Line("خاکہ بنا کر کہانی سنائیے", "ख़ाका बनाकर कहानी सुनाइए", "Khaaka banaa kar kahaani sunaaiye", "Sketch & tell a story")

    fun of(line: Line, script: String): String = when (script) {
        "ur" -> line.ur
        "ro" -> line.ro
        else -> line.hi
    }
}

/** Zero-English mode for a native-speaking nurturer: pair with a learner, record life stories, and send privately. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun NurturerScreen(env: Env, open: (String) -> Unit) {
    val lib = env.privateLibrary
    val transport = env.peerTransport
    val profile = lib.profile
    var script by rememberSaveable(profile.script) { mutableStateOf(env.nurturerScript) }
    var audioFirst by rememberSaveable(profile.audioFirst) { mutableStateOf(profile.audioFirst) }
    var aliasDraft by rememberSaveable(profile.alias) { mutableStateOf(profile.alias) }
    var showPrompts by rememberSaveable { mutableStateOf(false) }
    var sendNote by remember { mutableStateOf<String?>(null) }

    fun say(line: Line) = NurturerCopy.of(line, script)

    if (profile.alias.isBlank()) {
        Page(say(NurturerCopy.TITLE), env, bottom = {
            Primary(say(NurturerCopy.SAVE), enabled = aliasDraft.trim().isNotEmpty() || audioFirst) {
                lib.saveProfile(NurturerProfile(aliasDraft.trim().ifEmpty { say(NurturerCopy.DEFAULT_ALIAS) }, script, audioFirst))
            }
        }) {
            Text(say(NurturerCopy.SETUP_TITLE), style = MaterialTheme.typography.headlineSmall)
            Hear(env, NurturerCopy.SETUP_INTRO, script)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("hi" to "हिन्दी", "ur" to "اردو", "ro" to "Roman").filterNot { env.settings.urduOnly && it.first == "ro" }.forEach { (k, label) ->
                    FilterChip(script == k && !audioFirst, { script = k; audioFirst = false }, { Text(label) })
                }
                FilterChip(
                    audioFirst,
                    {
                        audioFirst = !audioFirst
                        if (audioFirst && env.speaker.available) env.speaker.say(NurturerCopy.SETUP_INTRO)
                    },
                    { Text(say(NurturerCopy.BY_EAR)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp)) },
                )
            }
            OutlinedTextField(
                value = aliasDraft,
                onValueChange = { aliasDraft = it.take(32) },
                label = { Text(say(NurturerCopy.NICK_LABEL)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(say(NurturerCopy.PRIVACY_NOTE), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val learnerPeer = lib.peers.firstOrNull()
    val connected = transport.state == PeerConnectionState.CONNECTED
    val outbox = lib.outbox()
    val myStories = lib.stories.filter { it.source == StorySource.NURTURER && it.newWord == null && it.retold == null }

    Page(say(NurturerCopy.TITLE), env, bottom = {
        OutlinedButton(env.back, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(say(NurturerCopy.BACK_LEARNER))
        }
    }) {
        if (profile.audioFirst) {
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Helper(NurturerCopy.HOME_GUIDE, script, false)
                Hear(env, NurturerCopy.HOME_GUIDE, script)
            }
        }
        // Paired learner card
        Panel(color = if (connected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
            Text(say(NurturerCopy.LEARNER_CARD), style = MaterialTheme.typography.titleMedium)
            if (transport.connectedPeer != null) {
                Text(transport.connectedPeer!!.alias, style = MaterialTheme.typography.headlineSmall)
                val badge = when (transport.pathKind) {
                    PeerPathKind.DIRECT_WIFI -> say(NurturerCopy.DIRECT)
                    PeerPathKind.ENCRYPTED_RELAY -> say(NurturerCopy.RELAY)
                    PeerPathKind.NONE -> say(NurturerCopy.CONNECTED)
                }
                Text(badge, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                TextButton({ transport.stop() }) { Text(say(NurturerCopy.DISCONNECT)) }
            } else if (learnerPeer != null) {
                Text(learnerPeer.alias, style = MaterialTheme.typography.titleLarge)
                if (transport.state == PeerConnectionState.CONNECTING) {
                    Text(say(NurturerCopy.CONNECTING), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Button({
                        transport.reconnect(learnerPeer, "nurturer", profile.alias, script) { received ->
                            lib.saveStory(received)
                        }
                    }) { Text(say(NurturerCopy.RECONNECT)) }
                }
            } else {
                Text(say(NurturerCopy.UNPAIRED), style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ open("pair:nurturer") }, Modifier.weight(1f)) {
                    Icon(Icons.Filled.QrCode, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(say(NurturerCopy.SHOW_QR))
                }
                OutlinedButton({ open("pair:nurturer:scan") }, Modifier.weight(1f)) {
                    Icon(Icons.Filled.QrCodeScanner, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(say(NurturerCopy.SCAN_QR))
                }
            }
        }

        // Practise together (2 phones)
        Panel {
            val activeLive = env.liveSession != null && !env.liveSession!!.ended
            if (activeLive) {
                Button({ open("paired:nurturer") }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(say(NurturerCopy.JOIN_LIVE))
                }
            } else {
                OutlinedButton({ open("paired:nurturer") }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(say(NurturerCopy.PRACTISE_TOGETHER))
                }
            }
        }

        // Record a life story
        Panel {
            Text(say(NurturerCopy.TELL_STORY), style = MaterialTheme.typography.titleMedium)
            Button({ open("studio:record") }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                Icon(Icons.Filled.Mic, null)
                Spacer(Modifier.width(8.dp))
                Text(say(NurturerCopy.FREE_RECORD))
            }
            OutlinedButton({ open(GuideStories.AWAY) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(say(NurturerCopy.SKETCH_STORY))
            }
            TextButton({ showPrompts = !showPrompts }) {
                Text(say(NurturerCopy.PROMPTS_TOGGLE))
            }
            if (showPrompts) {
                NurturerPrompts.PROMPTS.forEachIndexed { i, prompt ->
                    Surface(
                        onClick = { open("studio:record:$i") },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(say(prompt), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }

        // Drafts, outbox, and sent stories
        if (myStories.isNotEmpty()) {
            Text(say(NurturerCopy.OUTBOX), style = MaterialTheme.typography.titleMedium)
            sendNote?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            myStories.forEach { st ->
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(st.title.ifBlank { st.speaker }, style = MaterialTheme.typography.titleMedium)
                            Text(
                                clock(st.seconds) + if (st.sent) " · " + say(NurturerCopy.SENT) else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton({ open("studio:edit:${st.id}") }) { Text(say(NurturerCopy.EDIT)) }
                        if (!st.sent && connected) {
                            FilledTonalButton({
                                transport.sendStory(st) { ok, err ->
                                    if (ok) { lib.markSent(st.id); sendNote = say(NurturerCopy.SENT) }
                                    else sendNote = err
                                }
                            }) { Text(say(NurturerCopy.SEND_NOW)) }
                        }
                    }
                    if (env.storyRecorder.available && st.friend.isEmpty() && st.discussion == null && ToFriend.tellings(lib.stories, st.id).isEmpty()) TextButton({ open("${ToFriend.key(st.id)}:${ToFriend.AWAY}") }) { Text(say(NurturerCopy.TO_FRIEND)) }
                }
            }
        } else if (outbox.isEmpty()) {
            Text(say(NurturerCopy.PRIVACY_NOTE), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
