package app.guftagu

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** QR pairing screen supporting Show QR, Scan QR (plus manual link paste), and remembered peers. */
@Composable fun PairScreen(env: Env, arg: String, open: (String) -> Unit) {
    val role = if (arg.startsWith("nurturer")) "nurturer" else "learner"
    val startScan = arg.endsWith(":scan")
    val lib = env.privateLibrary
    val transport = env.peerTransport
    val alias = if (role == "nurturer") lib.profile.alias.ifBlank { "Nurturer" } else "Learner"
    val script = if (role == "nurturer") env.nurturerScript else if (env.settings.hindiFirst) "hi" else "ur"
    var scanTab by rememberSaveable { mutableStateOf(startScan) }
    var manualUri by rememberSaveable { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }

    val book by rememberUpdatedState(env.book())
    // What comes from a browser has only the script it was typed in.
    val receive = { received: PrivateStory -> lib.saveStory(ScriptLink.complete(received, book, env.content.common, env.aim.words)); Unit }

    // Again after a connection has ended, so that the page always has a code to show.
    LaunchedEffect(role, alias, script, transport.state) {
        if (transport.available && transport.state == PeerConnectionState.IDLE) transport.startListening(role, alias, script, receive)
    }
    DisposableEffect(role, alias, script) {
        onDispose {
            // Keep active connected sessions alive when navigating to Nurturer Home; drop idle listeners.
            if (transport.state != PeerConnectionState.CONNECTED) {
                transport.stop()
            }
        }
    }

    val qrUri = remember(transport.localTicket, transport.activeNonce, alias, role, script) {
        val ticket = transport.localTicket
        val nonce = transport.activeNonce
        if (!ticket.isNullOrBlank() && !nonce.isNullOrBlank()) {
            PairProtocol.formatPairUri(PairProtocol.PairUri(ticket, alias, role, script, nonce))
        } else null
    }
    val qrImage = remember(qrUri) { qrUri?.let { env.phone.qrBitmap(it, 512) } }

    Page("Pair with a nurturer", env, bottom = {
        if (transport.state == PeerConnectionState.CONNECTED) {
            OutlinedButton({ transport.stop() }, Modifier.fillMaxWidth()) { Text(tr("Disconnect")) }
        }
        Primary("Done", onClick = env.back)
    }) {
        // Live connection path badge
        val statusText = when (transport.state) {
            PeerConnectionState.CONNECTED -> when (transport.pathKind) {
                PeerPathKind.DIRECT_WIFI -> tr("Direct on Wi-Fi")
                PeerPathKind.ENCRYPTED_RELAY -> tr("Encrypted peer-to-peer")
                PeerPathKind.NONE -> tr("Connected")
            }
            PeerConnectionState.CONNECTING -> tr("Connecting…")
            PeerConnectionState.LISTENING -> tr("Waiting to pair")
            PeerConnectionState.ERROR -> transport.statusNote ?: tr("Could not connect")
            PeerConnectionState.IDLE -> if (transport.available) tr("Ready to pair") else tr("Pairing isn't available on this device.")
        }
        Panel(color = if (transport.state == PeerConnectionState.CONNECTED) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
            Text(statusText, style = MaterialTheme.typography.titleMedium)
            transport.connectedPeer?.let { Quiet(it.alias) }
            transport.statusNote?.takeIf { transport.state != PeerConnectionState.ERROR }?.let { Quiet(it) }
            if (transport.state == PeerConnectionState.CONNECTED) {
                Button({ open("paired:$role") }, Modifier.fillMaxWidth()) {
                    Text(tr(if (env.liveSession != null && !env.liveSession!!.ended) "Join live session" else "Start 2-phone session"))
                }
                OutlinedButton({ open("partner") }, Modifier.fillMaxWidth()) {
                    Text(tr("Half the facts each"))
                }
            }
        }

        // Toggle Show QR vs Scan QR
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!scanTab, { scanTab = false }, { Text(tr("Show QR")) })
            FilterChip(scanTab, { scanTab = true }, { Text(tr("Scan QR")) })
        }

        if (!scanTab) {
            Panel {
                if (qrImage != null) {
                    Box(Modifier.fillMaxWidth().padding(8.dp), Alignment.Center) {
                        Image(qrImage, contentDescription = tr("Show QR"), modifier = Modifier.size(240.dp).background(Color.White).padding(8.dp))
                    }
                } else if (qrUri != null) {
                    Quiet(qrUri)
                } else {
                    Quiet("Preparing pairing code…")
                }
                if (qrUri != null) {
                    OutlinedButton({ env.phone.copy(qrUri); note = "Copied." }, Modifier.fillMaxWidth()) {
                        Text(tr("Copy pairing link"))
                    }
                }
                Quiet("Scan this code once from the other phone. Both phones remember each other after that.")
            }
            // Only learners' phones can be paired with a computer: the web version sends stories, and doesn't take any.
            if (role == "learner") Panel {
                Quiet("Is your helper at a computer? Send them the page for it. Then scan the code they see there.")
                OutlinedButton({ env.phone.share("https://guftagu.org/pair") }, Modifier.fillMaxWidth()) { Text(tr("Send them the page")) }
            }
        } else {
            Panel {
                if (env.phone.canPair) {
                    env.phone.QrScanner(
                        onScanned = { scanned ->
                            if (PairProtocol.parsePairUri(scanned) != null) {
                                transport.connectWithUri(scanned, role, alias, script, receive)
                                note = null
                            } else {
                                note = "That isn't a Guftagu pairing code."
                            }
                        },
                        onCancel = { scanTab = false },
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                    )
                }
                OutlinedTextField(
                    value = manualUri,
                    onValueChange = { manualUri = it },
                    label = { Text(tr("Paste pairing link")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        if (PairProtocol.parsePairUri(manualUri) != null) {
                            transport.connectWithUri(manualUri.trim(), role, alias, script, receive)
                            note = null
                        } else {
                            note = "That isn't a Guftagu pairing code."
                        }
                    },
                    enabled = manualUri.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(tr("Connect")) }
            }
        }
        note?.let { Quiet(it) }

        if (lib.peers.isNotEmpty()) {
            Text(tr("Remembered devices"), style = MaterialTheme.typography.titleMedium)
            lib.peers.forEach { peer ->
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(peer.alias, style = MaterialTheme.typography.titleMedium)
                            Quiet(peer.role)
                        }
                        TextButton({
                            transport.reconnect(peer, role, alias, script, receive)
                        }) { Text(tr("Reconnect")) }
                        TextButton({ lib.removePeer(peer.id) }) { Text(tr("Forget")) }
                    }
                }
            }
        }
    }
}
