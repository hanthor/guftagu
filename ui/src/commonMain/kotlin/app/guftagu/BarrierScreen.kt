package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** Keeps what was tapped and drawn when the phone is turned. */
private val PICKS = listSaver<Map<Int, String>, String>({ m -> m.flatMap { (k, v) -> listOf("$k", v) } }, { l -> l.chunked(2).associate { (k, v) -> k.toInt() to v } })

/** Library entry card leading into two-screen Barrier information-gap games. */
@Composable fun BarrierEntry(env: Env, open: (String) -> Unit) {
    val all = Barrier.kinds(env.content.halves); val done = all.count { "barrier:${it.wire}" in env.store.finished }
    val sub = if (done == 0) tr("Two screens over Iroh or a QR link — no account needed") else tr("Played: %d of %d", done, all.size)
    Entry("Half the facts each", null, sub, done == all.size, Pic(env, "friends")) { open("partner") }
}

/**
 * Dual-tier information-gap game screen:
 * 1) Primary (2 Android phones): live bidirectional sync & voice hints over Iroh (`guftagu/nurturer/1`).
 * 2) Browser fallback (iPhone / desktop helpers): stateless `#hash` QR link to `guftagu-web/partner`.
 * 3) Same-phone fallback: pass-the-phone role toggle (`Learner's half` / `Helper's half`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun BarrierScreen(env: Env, initialKind: String = "") {
    val s = env.store
    val set = s.settings
    val transport = env.peerTransport
    val connected = transport.state == PeerConnectionState.CONNECTED
    val live = env.liveBarrier

    var kindWire by rememberSaveable { mutableStateOf(BarrierKind.of(initialKind)?.wire ?: BarrierKind.GRID16.wire) }
    var seed by rememberSaveable { mutableIntStateOf(Random.nextInt(1000, 999999)) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    var symmetric by rememberSaveable { mutableStateOf(false) }
    var helperScript by rememberSaveable { mutableStateOf(if (set.hindiFirst) "hi" else "ur") }
    var byEar by rememberSaveable { mutableStateOf(false) }
    var localView by rememberSaveable { mutableStateOf(BarrierRole.LEARNER.wire) }
    var localPicks by rememberSaveable(seed, round, kindWire, stateSaver = PICKS) { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var localRevealed by rememberSaveable(seed, round, kindWire) { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    var showQr by rememberSaveable { mutableStateOf(false) }
    var hintNote by remember { mutableStateOf<String?>(null) }

    val kinds = Barrier.kinds(env.content.halves)
    val activeKind = (live?.kind ?: BarrierKind.of(kindWire)).takeIf { it in kinds } ?: BarrierKind.GRID16
    val activeSeed = live?.seed ?: seed
    val activeRound = live?.round ?: round
    val activeSymmetric = live?.symmetric ?: symmetric
    val activeRole = live?.localRole ?: when {
        activeSymmetric -> if (localView == BarrierRole.HELPER.wire || localView == BarrierRole.PEER_B.wire) BarrierRole.PEER_B else BarrierRole.PEER_A
        else -> if (localView == BarrierRole.HELPER.wire) BarrierRole.HELPER else BarrierRole.LEARNER
    }
    val board = remember(activeKind, activeSeed, activeRound) { Barrier.build(activeKind, activeSeed, activeRound, env.content.halves) }
    val picks = (live?.myPicks ?: localPicks).filterValues { it.isNotEmpty() }
    val peerPicks = live?.peerPicks.orEmpty()
    val revealed = live?.revealed ?: localRevealed

    val partnerRole = when {
        activeSymmetric -> if (activeRole == BarrierRole.PEER_A) BarrierRole.PEER_B else BarrierRole.PEER_A
        else -> BarrierRole.HELPER
    }
    val partnerUrl = remember(activeKind, activeSeed, activeRound, partnerRole, helperScript, byEar) {
        Barrier.partnerUrl(Barrier.WEB_SITE, PartnerLink(activeKind, activeSeed, partnerRole, helperScript, byEar, activeRound))
    }
    val qrBitmap = remember(partnerUrl, showQr) { if (showQr) env.phone.qrBitmap(partnerUrl, 512) else null }

    fun pickSlot(slotIndex: Int, choice: String) {
        // What was drawn is compared once the drawing is uncovered.
        if (revealed && activeKind != BarrierKind.DRAW) return
        if (live != null) {
            val frame = PairProtocol.ControlFrame.BarrierPick(live.sessionId, live.round, slotIndex, choice, live.localRole.wire)
            env.liveBarrier = BarrierSync.apply(live, frame)
            transport.sendControl(frame)
        } else {
            localPicks = localPicks + (slotIndex to choice)
        }
    }

    fun revealRound() {
        Barrier.keep(s, activeKind)
        if (live != null) {
            val frame = PairProtocol.ControlFrame.BarrierRound(live.sessionId, live.round, reveal = true)
            env.liveBarrier = BarrierSync.apply(live, frame)
            transport.sendControl(frame)
        } else {
            localRevealed = true
        }
    }

    fun nextRound() {
        val next = activeRound + 1
        if (live != null) {
            val frame = PairProtocol.ControlFrame.BarrierRound(live.sessionId, next, reveal = false)
            env.liveBarrier = BarrierSync.apply(live, frame)
            transport.sendControl(frame)
        } else {
            round = next
            localPicks = emptyMap()
            localRevealed = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            env.speaker.stop()
            if (env.storyRecorder.recording) env.storyRecorder.cancel()
        }
    }

    val isZeroEnglish = activeRole == BarrierRole.HELPER
    fun partnerLine(l: Line) = l.read(helperScript)

    val askCount = board.slots.count { board.asksSlot(activeRole, it.index) }
    val filledCount = board.slots.count { board.asksSlot(activeRole, it.index) && it.index in picks }
    val rightCount = board.right(activeRole, picks)

    Page(
        if (isZeroEnglish) partnerLine(Line("نصف معلومات", "आधी जानकारी", "aadhi jaankaari", "Half the facts each")) else "Half the facts each",
        env,
        bottom = {
            if (!revealed) {
                if (askCount > 0) Primary("Check together", enabled = filledCount > 0 || activeKind == BarrierKind.DRAW) { revealRound() }
                else Primary("Next card") { nextRound() }
            } else {
                Primary("Next card") { nextRound() }
                TextButton({
                    if (live != null) env.endLiveBarrier(sendEnd = true)
                    env.back()
                }, Modifier.fillMaxWidth()) { Text(tr("Finish")) }
            }
        },
    ) {
        // Round-check badge prevents offline desync between screens.
        Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Thumb(env, board.badge.pic)
                Column(Modifier.weight(1f)) {
                    Text(
                        "${board.badge.roundNumber} · ${board.badge.word.hi} / ${board.badge.word.ur}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (!isZeroEnglish) Quiet("Check that both screens show this same picture before starting.")
                }
            }
        }

        // Live Iroh connection bar (Primary 2-phone path)
        if (connected) {
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                if (live == null) {
                    Text(tr("Connected"), style = MaterialTheme.typography.titleMedium)
                    transport.connectedPeer?.let { Quiet(it.alias) }
                    Button({
                        val sid = "bar_${now()}_${Random.nextInt(100000, 999999)}"
                        val hostRole = if (activeSymmetric) BarrierRole.PEER_A else BarrierRole.LEARNER
                        val frame = PairProtocol.ControlFrame.BarrierStart(sid, hostRole.wire, activeKind.wire, seed, activeSymmetric, round)
                        env.startLiveBarrier(frame, hostRole)
                        transport.sendControl(frame)
                    }, Modifier.fillMaxWidth()) { Text(tr("Start synced on both phones")) }
                } else {
                    val peerAskCount = board.slots.count { !board.asksSlot(activeRole, it.index) }
                    Text(tr("Synced live"), style = MaterialTheme.typography.titleMedium)
                    if (peerAskCount > 0) Quiet(tr("Partner filled %d of %d", board.slots.count { !peerPicks[it.index].isNullOrEmpty() }, peerAskCount))
                    // 1-tap voice hint over Iroh
                    val rec = env.storyRecorder
                    if (rec.available) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (rec.recording) {
                                Button({
                                    rec.stop { res ->
                                        res.onSuccess { imp ->
                                            val meta = PairProtocol.ControlFrame.PanelRecording(
                                                sessionId = live.sessionId,
                                                stepId = "barrier:${activeRound}",
                                                panelPath = "",
                                                title = activeKind.title,
                                                speaker = env.privateLibrary.profile.alias.ifBlank { "Helper" },
                                                audioExt = imp.ext,
                                                bytes = 0L,
                                                sha256 = "",
                                                seconds = imp.seconds,
                                                script = helperScript,
                                                saveToLibrary = false,
                                            )
                                            transport.sendPanelRecording(meta, imp.stagedPath) { ok, err ->
                                                hintNote = if (ok) "Sent." else (err ?: "Could not send right now.")
                                            }
                                        }
                                    }
                                }) { Icon(Icons.Filled.Stop, null); Spacer(Modifier.width(6.dp)); Text(tr("Stop")) }
                            } else {
                                OutlinedButton({ env.withMic { rec.start { err -> hintNote = err } } }) {
                                    Icon(Icons.Filled.FiberManualRecord, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tr("Send voice hint"))
                                }
                            }
                        }
                    }
                    hintNote?.let { Quiet(it) }
                    live.voiceHints.forEachIndexed { idx, clip ->
                        PlayBar(env, remember(clip.id) { clip.toClip() }, label = tr("Play hint %d", idx + 1), alone = false)
                    }
                    TextButton({ env.endLiveBarrier(sendEnd = true) }) { Text(tr("Disconnect")) }
                }
            }
        }

        // Game / Mode setup (hidden while in live synced round unless host resets)
        if (live == null) {
            Panel {
                Text(tr("Choose a game"), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    kinds.forEach { k ->
                        FilterChip(activeKind == k, { kindWire = k.wire; round = 0; localPicks = emptyMap(); localRevealed = false }, { Text(tr(k.title)) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!symmetric, { symmetric = false }, { Text(tr("One helper")) })
                    FilterChip(symmetric, { symmetric = true }, { Text(tr("Two-way (50/50)")) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(localView == BarrierRole.LEARNER.wire, { localView = BarrierRole.LEARNER.wire }, { Text(if (symmetric) tr("Side A") else tr("Learner's half")) })
                    FilterChip(localView == BarrierRole.HELPER.wire, { localView = BarrierRole.HELPER.wire }, { Text(if (symmetric) tr("Side B") else tr("Helper's half")) })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(helperScript == "hi", { helperScript = "hi" }, { Text("हिन्दी") })
                    FilterChip(helperScript == "ur", { helperScript = "ur" }, { Text("اردو") })
                    FilterChip(byEar, { byEar = !byEar }, { Text(tr("By ear (no reading)")) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ showQr = !showQr }) { Text(tr(if (showQr) "Hide partner QR" else "Show partner QR")) }
                    TextButton({ seed = Random.nextInt(1000, 999999); round = 0; localPicks = emptyMap(); localRevealed = false }) { Text(tr("New round")) }
                }
                if (showQr) {
                    if (qrBitmap != null) {
                        Box(Modifier.fillMaxWidth().padding(8.dp), Alignment.Center) {
                            Image(qrBitmap, contentDescription = tr("Show partner QR"), modifier = Modifier.size(220.dp).background(Color.White).padding(8.dp))
                        }
                    }
                    OutlinedButton({ env.phone.copy(partnerUrl); copied = true }, Modifier.fillMaxWidth()) { Text(tr("Copy partner link")) }
                    if (copied) Quiet("Copied.")
                    Quiet("Your partner opens the link in any browser — no app or account needed.")
                }
            }
        }

        if (activeKind.scene) {
            // On one phone, both halves are in the same picks. Between two, the other's drawing comes with theirs.
            val across = Barrier.sheetOf(partnerRole.takeIf { activeSymmetric } ?: BarrierRole.LEARNER)
            HalfScreen(env, board, activeRole, picks, if (live != null) peerPicks[across] else picks[across], revealed, byEar, helperScript, ::pickSlot)
        } else {
        // Known facts (shown to Helper or to the 50% known slots of peerA / peerB)
        val knownSlots = board.slots.filter { board.knowsSlot(activeRole, it.index) }
        if (knownSlots.isNotEmpty()) {
            Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(if (isZeroEnglish) partnerLine(board.helperCue) else tr("Your half to share"), style = MaterialTheme.typography.titleMedium)
                IconButton({ env.speaker.say(board.helperCue) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, tr("Listen")) }
                knownSlots.forEach { sl ->
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            sl.pic?.let { Thumb(env, it) }
                            Column(Modifier.weight(1f)) {
                                Text(if (isZeroEnglish) sl.detailLine.read(helperScript) else if (byEar) sl.label.read(helperScript) else sl.detailLine.read(helperScript), style = MaterialTheme.typography.bodyLarge)
                                if (!isZeroEnglish && !set.urduOnly) Quiet(sl.detailLine.en)
                            }
                            IconButton({ env.speaker.say(sl.detailLine) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, tr("Listen")) }
                        }
                    }
                }
            }
        }

        // Asked slots (interactive board for Learner or the missing 50% slots of peerA / peerB)
        val askedSlots = board.slots.filter { board.asksSlot(activeRole, it.index) }
        if (askedSlots.isNotEmpty()) {
            Text(tr("Ask your partner"), style = MaterialTheme.typography.titleMedium)
            if (activeKind == BarrierKind.GRID16) {
                Quiet("Tap the pictures in the order your partner describes.")
                Look(1.2f) { board.tiles.chunked(4).forEach { rowTiles ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowTiles.forEach { pic ->
                            val chosenSlot = askedSlots.find { picks[it.index] == pic }
                            val correctSlot = askedSlots.find { it.answer == pic }
                            val borderColor = when {
                                revealed && correctSlot != null && picks[correctSlot.index] == pic -> MaterialTheme.colorScheme.secondary
                                revealed && chosenSlot != null -> MaterialTheme.colorScheme.error
                                chosenSlot != null -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(if (chosenSlot != null || (revealed && correctSlot != null)) 3.dp else 1.dp, borderColor),
                                modifier = Modifier.weight(1f).aspectRatio(1.2f).clip(RoundedCornerShape(12.dp)).clickable(enabled = !revealed) {
                                    if (chosenSlot != null) {
                                        if (live != null) {
                                            val f = PairProtocol.ControlFrame.BarrierPick(live.sessionId, live.round, chosenSlot.index, "", live.localRole.wire)
                                            env.liveBarrier = BarrierSync.apply(live, f)
                                            transport.sendControl(f)
                                        } else localPicks = localPicks - chosenSlot.index
                                    } else {
                                        val nextSlot = askedSlots.firstOrNull { picks[it.index].isNullOrEmpty() }
                                        if (nextSlot != null) pickSlot(nextSlot.index, pic)
                                    }
                                },
                            ) {
                                Box {
                                    Picture(env, pic, Modifier.fillMaxSize())
                                    if (chosenSlot != null) {
                                        Surface(Modifier.align(Alignment.TopEnd).padding(4.dp), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                                            Text("${chosenSlot.index + 1}", Modifier.padding(horizontal = 6.dp, vertical = 2.dp), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall)
                                        }
                                    } else if (revealed && correctSlot != null) {
                                        Surface(Modifier.align(Alignment.TopStart).padding(4.dp), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondary) {
                                            Text("${correctSlot.index + 1}", Modifier.padding(horizontal = 6.dp, vertical = 2.dp), color = MaterialTheme.colorScheme.onSecondary, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } }
            } else {
                askedSlots.forEach { sl ->
                    Panel {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            sl.pic?.let { Thumb(env, it) }
                            Column(Modifier.weight(1f)) {
                                Scripts(sl.label, set, big = false)
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            sl.choices.forEach { (code, line) ->
                                val selected = picks[sl.index] == code
                                val isRight = code == sl.answer
                                FilterChip(
                                    selected = selected,
                                    onClick = { pickSlot(sl.index, code) },
                                    enabled = !revealed,
                                    label = { Text(if (revealed && isRight) "✓ " + line.read(helperScript) else line.read(helperScript)) },
                                )
                            }
                        }
                        if (revealed) Quiet(sl.detailLine.read(helperScript))
                    }
                }
            }
        }

        }

        if (revealed && askCount > 0) {
            Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(tr("You matched %d of %d", rightCount, askCount), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}
