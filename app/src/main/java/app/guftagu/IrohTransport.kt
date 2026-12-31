package app.guftagu

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import computer.iroh.Connection
import computer.iroh.Endpoint
import computer.iroh.EndpointBuilder
import computer.iroh.EndpointTicket
import computer.iroh.IrohAndroid
import computer.iroh.RecvStream
import computer.iroh.SecretKey
import computer.iroh.SendStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Encrypted peer-to-peer transport over iroh (`preset_n0()`: LAN UDP direct + E2E-encrypted relay fallback).
 * Lazily initializes native libraries only when pairing or reconnecting is explicitly started.
 */
class IrohTransport(
    private val context: Context,
    private val library: AndroidPrivateLibrary,
) : PeerTransport {
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initialized = AtomicBoolean(false)

    override val available: Boolean = true
    override var state by mutableStateOf(PeerConnectionState.IDLE); private set
    override var pathKind by mutableStateOf(PeerPathKind.NONE); private set
    override var connectedPeer by mutableStateOf<PeerInfo?>(null); private set
    override var localTicket by mutableStateOf<String?>(null); private set
    override var activeNonce by mutableStateOf<String?>(null); private set
    override var statusNote by mutableStateOf<String?>(null); private set

    @Volatile private var currentNonce: String? = null
    @Volatile private var liveFrameListener: ((PairProtocol.ControlFrame) -> Unit)? = null
    @Volatile private var livePanelAudioListener: ((PanelClip) -> Unit)? = null
    private var endpoint: Endpoint? = null
    private var connection: Connection? = null
    private var acceptJob: Job? = null
    private var receiveJob: Job? = null

    private fun ensureNative() {
        if (initialized.compareAndSet(false, true)) {
            IrohAndroid.installAndroidContext(context.applicationContext)
        }
    }

    private suspend fun bindEndpoint(): Endpoint {
        endpoint?.takeIf { !it.isClosed() }?.let { return it }
        ensureNative()
        val keyBytes = library.loadOrCreateSecretKeyBytes { SecretKey.generate().toBytes() }
        val ep = EndpointBuilder().apply {
            applyN0()
            secretKey(keyBytes)
            alpns(listOf(PairProtocol.ALPN.encodeToByteArray()))
        }.bind()
        runCatching { ep.online() }
        endpoint = ep
        val ticket = runCatching { EndpointTicket.fromAddr(ep.addr()).toString() }.getOrNull()
        val nonce = randomNonce()
        currentNonce = nonce
        main.post {
            localTicket = ticket
            activeNonce = nonce
        }
        return ep
    }

    override fun startListening(
        role: String,
        alias: String,
        script: String,
        onStoryReceived: (PrivateStory) -> Unit,
    ) {
        if (state == PeerConnectionState.LISTENING || state == PeerConnectionState.CONNECTED) return
        setState(PeerConnectionState.LISTENING, PeerPathKind.NONE, null)
        acceptJob?.cancel()
        acceptJob = scope.launch {
            runCatching {
                val ep = bindEndpoint()
                while (!ep.isClosed()) {
                    val incoming = ep.acceptNext() ?: break
                    val conn = runCatching { incoming.accept().connect() }.getOrNull() ?: continue
                    val ok = handleIncomingConnection(conn, role, alias, script, onStoryReceived)
                    if (!ok) runCatching { conn.close(1L, "unauthorized".encodeToByteArray()) }
                }
            }.onFailure { e ->
                setState(PeerConnectionState.ERROR, PeerPathKind.NONE, e.message ?: "Could not start pairing.")
            }
        }
    }

    override fun connectWithUri(
        uri: String,
        localRole: String,
        localAlias: String,
        localScript: String,
        onStoryReceived: (PrivateStory) -> Unit,
    ) {
        val parsed = PairProtocol.parsePairUri(uri) ?: run {
            setState(PeerConnectionState.ERROR, PeerPathKind.NONE, "Invalid pairing code.")
            return
        }
        setState(PeerConnectionState.CONNECTING, PeerPathKind.NONE, null)
        scope.launch {
            runCatching {
                val ep = bindEndpoint()
                val addr = EndpointTicket.fromString(parsed.ticket).endpointAddr()
                val conn = ep.connect(addr, PairProtocol.ALPN.encodeToByteArray())
                performOutgoingHandshake(conn, parsed.nonce, parsed.ticket, localRole, localAlias, localScript, onStoryReceived)
            }.onFailure { e ->
                setState(PeerConnectionState.ERROR, PeerPathKind.NONE, e.message ?: "Could not connect.")
            }
        }
    }

    override fun reconnect(
        peer: PeerInfo,
        localRole: String,
        localAlias: String,
        localScript: String,
        onStoryReceived: (PrivateStory) -> Unit,
    ) {
        if (peer.ticket.isBlank()) {
            setState(PeerConnectionState.ERROR, PeerPathKind.NONE, "Scan QR once to pair again.")
            return
        }
        setState(PeerConnectionState.CONNECTING, PeerPathKind.NONE, null)
        scope.launch {
            runCatching {
                val ep = bindEndpoint()
                val addr = EndpointTicket.fromString(peer.ticket).endpointAddr()
                val conn = ep.connect(addr, PairProtocol.ALPN.encodeToByteArray())
                performOutgoingHandshake(conn, "", peer.ticket, localRole, localAlias, localScript, onStoryReceived)
            }.onFailure { e ->
                setState(PeerConnectionState.ERROR, PeerPathKind.NONE, e.message ?: "Could not reconnect.")
            }
        }
    }

    private suspend fun handleIncomingConnection(
        conn: Connection,
        localRole: String,
        localAlias: String,
        localScript: String,
        onStoryReceived: (PrivateStory) -> Unit,
    ): Boolean {
        val bi = conn.acceptBi()
        val hello = readFrame(bi.recv()) as? PairProtocol.ControlFrame.Hello ?: return false
        val remoteId = conn.remoteId().toString()
        val allowlist = library.peers.map { it.id }.toSet()
        val allowed = PairProtocol.authorizeHandshake(remoteId, hello.nonce, currentNonce, allowlist)
        if (!allowed) {
            writeFrame(bi.send(), PairProtocol.ControlFrame.HelloAck(accepted = false, role = localRole, alias = localAlias, script = localScript, reason = "unauthorized"))
            runCatching { bi.send().finish() }
            return false
        }
        val nextNonce = randomNonce()
        currentNonce = nextNonce
        writeFrame(bi.send(), PairProtocol.ControlFrame.HelloAck(accepted = true, role = localRole, alias = localAlias, script = localScript))
        runCatching { bi.send().finish() }
        val existingTicket = library.peers.firstOrNull { it.id == remoteId }?.ticket.orEmpty()
        val peer = PeerInfo(remoteId, guideName(hello.alias.ifBlank { hello.role }), hello.role, hello.script, existingTicket, System.currentTimeMillis())
        connection = conn
        val kind = detectPathKind(conn)
        main.post {
            library.savePeer(peer)
            connectedPeer = peer
            pathKind = kind
            activeNonce = nextNonce
            state = PeerConnectionState.CONNECTED
            statusNote = null
        }
        listenForStreams(conn, onStoryReceived)
        return true
    }

    private suspend fun performOutgoingHandshake(
        conn: Connection,
        nonce: String,
        ticket: String,
        localRole: String,
        localAlias: String,
        localScript: String,
        onStoryReceived: (PrivateStory) -> Unit,
    ) {
        val bi = conn.openBi()
        writeFrame(bi.send(), PairProtocol.ControlFrame.Hello(role = localRole, alias = localAlias, script = localScript, nonce = nonce))
        runCatching { bi.send().finish() }
        val ack = readFrame(bi.recv()) as? PairProtocol.ControlFrame.HelloAck
            ?: error("Peer did not respond.")
        if (!ack.accepted) error("Pairing refused: ${ack.reason}")
        val remoteId = conn.remoteId().toString()
        val peer = PeerInfo(remoteId, guideName(ack.alias.ifBlank { ack.role }), ack.role, ack.script, ticket, System.currentTimeMillis())
        connection = conn
        val kind = detectPathKind(conn)
        main.post {
            library.savePeer(peer)
            connectedPeer = peer
            pathKind = kind
            state = PeerConnectionState.CONNECTED
            statusNote = null
        }
        listenForStreams(conn, onStoryReceived)
    }

    override fun setLiveListener(
        onFrame: ((PairProtocol.ControlFrame) -> Unit)?,
        onPanelAudio: ((PanelClip) -> Unit)?,
    ) {
        liveFrameListener = onFrame
        livePanelAudioListener = onPanelAudio
    }

    override fun sendControl(frame: PairProtocol.ControlFrame, onResult: (Boolean, String?) -> Unit) {
        val conn = connection ?: run {
            main.post { onResult(false, "No peer connected.") }
            return
        }
        scope.launch {
            val res = runCatching {
                val bi = conn.openBi()
                writeFrame(bi.send(), frame)
                runCatching { bi.send().finish() }
            }
            main.post {
                res.fold(
                    onSuccess = { onResult(true, null) },
                    onFailure = { onResult(false, it.message ?: "Send failed.") },
                )
            }
        }
    }

    override fun sendPanelRecording(
        meta: PairProtocol.ControlFrame.PanelRecording,
        audioFilePath: String,
        onResult: (Boolean, String?) -> Unit,
    ) {
        val conn = connection ?: run {
            main.post { onResult(false, "No peer connected.") }
            return
        }
        scope.launch {
            val res = runCatching {
                val file = File(audioFilePath)
                require(file.isFile) { "Audio file missing." }
                val len = file.length()
                require(len in 1L..PairProtocol.MAX_AUDIO_BYTES) { "Audio size out of range." }
                val audioBytes = file.readBytes()
                val sha = sha256Hex(audioBytes)
                val frame = meta.copy(bytes = audioBytes.size.toLong(), sha256 = sha)
                val bi = conn.openBi()
                writeFrame(bi.send(), frame)
                bi.send().writeAll(audioBytes)
                runCatching { bi.send().finish() }
                val ack = readFrame(bi.recv()) as? PairProtocol.ControlFrame.StoryAck
                require(ack?.received == true) { ack?.reason ?: "No receipt received." }
            }
            main.post {
                res.fold(
                    onSuccess = { onResult(true, null) },
                    onFailure = { onResult(false, it.message ?: "Transfer failed.") },
                )
            }
        }
    }

    private fun listenForStreams(conn: Connection, onStoryReceived: (PrivateStory) -> Unit) {
        receiveJob?.cancel()
        receiveJob = scope.launch {
            while (connection === conn) {
                val bi = runCatching { conn.acceptBi() }.getOrNull() ?: break
                // Handle each stream concurrently so audio uploads never block live taps/advances.
                scope.launch {
                    runCatching {
                        when (val frame = readFrame(bi.recv())) {
                            is PairProtocol.ControlFrame.StoryOffer -> handleStoryOffer(bi.send(), bi.recv(), frame, onStoryReceived)
                            is PairProtocol.ControlFrame.PanelRecording -> handlePanelRecording(bi.send(), bi.recv(), frame, onStoryReceived)
                            is PairProtocol.ControlFrame.ClarificationClip -> handleClarificationClip(bi.send(), bi.recv(), frame)
                            is PairProtocol.ControlFrame.SketchBundle -> handleSketchBundle(bi.send(), frame)
                            is PairProtocol.ControlFrame.SessionStart,
                            is PairProtocol.ControlFrame.StepAdvance,
                            is PairProtocol.ControlFrame.LearnerTap,
                            is PairProtocol.ControlFrame.WordMarks,
                            is PairProtocol.ControlFrame.SmallAsk,
                            is PairProtocol.ControlFrame.SayWords,
                            is PairProtocol.ControlFrame.Tried,
                            is PairProtocol.ControlFrame.SessionEnd,
                            is PairProtocol.ControlFrame.BarrierStart,
                            is PairProtocol.ControlFrame.BarrierPick,
                            is PairProtocol.ControlFrame.BarrierRound,
                            -> main.post { liveFrameListener?.invoke(frame) }
                            else -> Unit
                        }
                    }
                }
            }
            // The other side has gone: a laptop's page is closed far more often than the app. Unless a new connection took its place, say so.
            if (connection === conn) stop()
        }
    }

    private suspend fun handleStoryOffer(
        send: SendStream,
        recv: RecvStream,
        offer: PairProtocol.ControlFrame.StoryOffer,
        onStoryReceived: (PrivateStory) -> Unit,
    ) {
        val safeId = runCatching { AndroidPrivateLibrary.requireSafeStoryId(offer.id) }.getOrNull()
        if (safeId == null) {
            writeFrame(send, PairProtocol.ControlFrame.StoryAccept(offer.id, false, "id"))
            runCatching { send.finish() }
            return
        }
        if (offer.bytes <= 0L || offer.bytes > PairProtocol.MAX_AUDIO_BYTES) {
            writeFrame(send, PairProtocol.ControlFrame.StoryAccept(safeId, false, "size"))
            runCatching { send.finish() }
            return
        }
        writeFrame(send, PairProtocol.ControlFrame.StoryAccept(safeId, true))
        val audioBytes = readExactBytes(recv, offer.bytes.toInt())
        val sha = sha256Hex(audioBytes)
        val metaLen = PairProtocol.unpackLength(readExactBytes(recv, 4))
        if (metaLen !in 1..PairProtocol.MAX_FRAME_BYTES) {
            writeFrame(send, PairProtocol.ControlFrame.StoryAck(safeId, false, "meta"))
            runCatching { send.finish() }
            return
        }
        val metaJson = readExactBytes(recv, metaLen).decodeToString()
        if (offer.sha256.isBlank() || !sha.equals(offer.sha256, ignoreCase = true)) {
            writeFrame(send, PairProtocol.ControlFrame.StoryAck(safeId, false, "checksum"))
            runCatching { send.finish() }
            return
        }
        val ext = offer.audioExt.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "m4a" }
        val dir = library.storyDir(safeId)
        val audioFile = File(dir, "audio.$ext")
        writeAtomically(audioFile, audioBytes)
        val decoded = PrivateStory.decode(metaJson).copy(
            id = safeId,
            audioFile = audioFile.absolutePath,
            audioExt = ext,
            source = StorySource.NURTURER,
            sent = true,
            sha256 = sha,
            clarifications = emptyList(),
            sketch = null,
        )
        main.post { onStoryReceived(decoded) }
        writeFrame(send, PairProtocol.ControlFrame.StoryAck(safeId, true))
        runCatching { send.finish() }
    }

    private suspend fun handlePanelRecording(
        send: SendStream,
        recv: RecvStream,
        offer: PairProtocol.ControlFrame.PanelRecording,
        onStoryReceived: (PrivateStory) -> Unit,
    ) {
        if (offer.bytes !in 1L..PairProtocol.MAX_AUDIO_BYTES) {
            writeFrame(send, PairProtocol.ControlFrame.StoryAck(offer.stepId, false, "size"))
            runCatching { send.finish() }
            return
        }
        val audioBytes = readExactBytes(recv, offer.bytes.toInt())
        val sha = sha256Hex(audioBytes)
        if (offer.sha256.isBlank() || !sha.equals(offer.sha256, ignoreCase = true)) {
            writeFrame(send, PairProtocol.ControlFrame.StoryAck(offer.stepId, false, "checksum"))
            runCatching { send.finish() }
            return
        }
        val ext = offer.audioExt.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "m4a" }
        val safeId = if (offer.saveToLibrary) {
            runCatching { AndroidPrivateLibrary.requireSafeStoryId(offer.storyId) }
                .getOrElse { PrivateStory.newId(System.currentTimeMillis(), sha.take(6)) }
        } else {
            "${PRIVATE_PREFIX}ephem_${sha.take(8)}"
        }
        val audioFile = if (offer.saveToLibrary) {
            File(library.storyDir(safeId), "audio.$ext")
        } else {
            library.ephemeralAudioFile(safeId, ext)
        }
        writeAtomically(audioFile, audioBytes)
        val cleanTitle = offer.title.ifBlank { offer.speaker.ifBlank { "Guide" } }
        val dur = offer.seconds.coerceAtLeast(1f)
        if (offer.saveToLibrary) {
            val newWord = NewWords.sent(offer.sessionId, offer.stepId, offer.panelPath)
            val retold = Retellings.sent(offer.sessionId, offer.stepId, offer.panelPath)
            val savedStory = PrivateStory(
                id = safeId,
                title = cleanTitle,
                speaker = offer.speaker.ifBlank { "Guide" },
                source = StorySource.NURTURER,
                audioFile = audioFile.absolutePath,
                audioExt = ext,
                seconds = dur,
                createdAt = System.currentTimeMillis(),
                script = offer.script,
                segments = if (newWord != null || retold != null) emptyList() else listOf(
                    StoryDraftSegment(
                        start = 0f,
                        end = dur,
                        ur = if (offer.script == "ur") cleanTitle else "",
                        hi = if (offer.script == "hi") cleanTitle else "",
                        ro = if (offer.script == "ro") cleanTitle else "",
                    )
                ),
                sent = true,
                sha256 = sha,
                newWord = newWord,
                retold = retold,
            )
            main.post { onStoryReceived(savedStory) }
        }
        val panelClip = PanelClip(
            id = safeId,
            stepId = offer.stepId,
            panelPath = offer.panelPath,
            title = cleanTitle,
            speaker = offer.speaker.ifBlank { "Guide" },
            audioPath = audioFile.absolutePath,
            audioExt = ext,
            seconds = dur,
            script = offer.script,
            savedToLibrary = offer.saveToLibrary,
        )
        main.post { livePanelAudioListener?.invoke(panelClip) }
        writeFrame(send, PairProtocol.ControlFrame.StoryAck(safeId, true))
        runCatching { send.finish() }
    }

    private suspend fun handleClarificationClip(
        send: SendStream,
        recv: RecvStream,
        frame: PairProtocol.ControlFrame.ClarificationClip,
    ) {
        val safeStoryId = runCatching { AndroidPrivateLibrary.requireSafeStoryId(frame.storyId) }.getOrNull()
        val safeClarId = runCatching { AndroidPrivateLibrary.requireSafeClarId(frame.clarificationId) }.getOrNull()
        if (safeStoryId == null || safeClarId == null) {
            writeFrame(send, PairProtocol.ControlFrame.StoryAck(frame.clarificationId, false, "id"))
            runCatching { send.finish() }
            return
        }
        if (frame.bytes !in 1L..PairProtocol.MAX_AUDIO_BYTES) {
            writeFrame(send, PairProtocol.ControlFrame.StoryAck(safeClarId, false, "size"))
            runCatching { send.finish() }
            return
        }
        val audioBytes = readExactBytes(recv, frame.bytes.toInt())
        val sha = sha256Hex(audioBytes)
        if (frame.sha256.isBlank() || !sha.equals(frame.sha256, ignoreCase = true)) {
            writeFrame(send, PairProtocol.ControlFrame.StoryAck(safeClarId, false, "checksum"))
            runCatching { send.finish() }
            return
        }
        val ext = frame.audioExt.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "m4a" }
        val target = library.clarificationFile(safeStoryId, safeClarId, ext)
        writeAtomically(target, audioBytes)
        val clar = WordClarification(
            id = safeClarId,
            word = frame.word,
            startMs = frame.startMs,
            endMs = frame.endMs,
            audioFile = target.absolutePath,
            audioExt = ext,
            seconds = frame.seconds.coerceAtLeast(1f),
            sha256 = sha,
        )
        main.post { library.saveClarification(safeStoryId, clar) }
        writeFrame(send, PairProtocol.ControlFrame.StoryAck(safeClarId, true))
        runCatching { send.finish() }
    }

    private suspend fun handleSketchBundle(
        send: SendStream,
        frame: PairProtocol.ControlFrame.SketchBundle,
    ) {
        val safeStoryId = runCatching { AndroidPrivateLibrary.requireSafeStoryId(frame.storyId) }.getOrNull()
        if (safeStoryId == null || frame.sketchJson.length > Sketches.MAX_SKETCH_JSON_BYTES) {
            writeFrame(send, PairProtocol.ControlFrame.StoryAck(frame.storyId, false, "invalid"))
            runCatching { send.finish() }
            return
        }
        val decoded = SketchData.decode(frame.sketchJson)
        if (decoded == null) {
            writeFrame(send, PairProtocol.ControlFrame.StoryAck(safeStoryId, false, "decode"))
            runCatching { send.finish() }
            return
        }
        main.post { library.saveSketch(safeStoryId, decoded) }
        writeFrame(send, PairProtocol.ControlFrame.StoryAck(safeStoryId, true))
        runCatching { send.finish() }
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    override fun sendStory(story: PrivateStory, onResult: (Boolean, String?) -> Unit) {
        val conn = connection ?: return onResult(false, "No peer connected.")
        scope.launch {
            val res = runCatching {
                val file = File(story.audioFile)
                require(file.isFile) { "Audio file missing." }
                val audioBytes = file.readBytes()
                val sha = sha256Hex(audioBytes)
                val bi = conn.openBi()
                writeFrame(
                    bi.send(),
                    PairProtocol.ControlFrame.StoryOffer(
                        id = story.id,
                        title = story.title,
                        speaker = story.speaker,
                        audioExt = story.audioExt,
                        bytes = audioBytes.size.toLong(),
                        sha256 = sha,
                        seconds = story.seconds,
                        script = story.script,
                        createdAt = story.createdAt,
                    ),
                )
                val accept = readFrame(bi.recv()) as? PairProtocol.ControlFrame.StoryAccept
                    ?: error("Peer did not accept story.")
                if (!accept.accepted) error("Declined: ${accept.reason}")
                bi.send().writeAll(audioBytes)
                val metaBytes = PrivateStory.encode(story.copy(sha256 = sha, sent = true, sketch = null)).encodeToByteArray()
                bi.send().writeAll(PairProtocol.packLengthPrefixed(metaBytes))
                runCatching { bi.send().finish() }
                val ack = readFrame(bi.recv()) as? PairProtocol.ControlFrame.StoryAck
                require(ack?.received == true) { ack?.reason ?: "No receipt received." }
                for (clar in story.clarifications) {
                    val clarFile = File(clar.audioFile)
                    if (!clarFile.isFile) continue
                    val clarLen = clarFile.length()
                    if (clarLen !in 1L..PairProtocol.MAX_AUDIO_BYTES) continue
                    val clarBytes = clarFile.readBytes()
                    val clarSha = sha256Hex(clarBytes)
                    val clarBi = conn.openBi()
                    writeFrame(
                        clarBi.send(),
                        PairProtocol.ControlFrame.ClarificationClip(
                            storyId = story.id,
                            clarificationId = clar.id,
                            word = clar.word,
                            startMs = clar.startMs,
                            endMs = clar.endMs,
                            audioExt = clar.audioExt,
                            bytes = clarBytes.size.toLong(),
                            sha256 = clarSha,
                            seconds = clar.seconds,
                        ),
                    )
                    clarBi.send().writeAll(clarBytes)
                    runCatching { clarBi.send().finish() }
                    val clarAck = readFrame(clarBi.recv()) as? PairProtocol.ControlFrame.StoryAck
                    require(clarAck?.received == true) { clarAck?.reason ?: "No receipt for word clip." }
                }
                story.sketch?.let { sk ->
                    val skJson = SketchData.encode(sk)
                    if (skJson.length <= Sketches.MAX_SKETCH_JSON_BYTES) {
                        val skBi = conn.openBi()
                        writeFrame(skBi.send(), PairProtocol.ControlFrame.SketchBundle(story.id, skJson))
                        runCatching { skBi.send().finish() }
                        val skAck = readFrame(skBi.recv()) as? PairProtocol.ControlFrame.StoryAck
                        require(skAck?.received == true) { skAck?.reason ?: "No receipt for sketch." }
                    }
                }
            }
            main.post {
                res.fold(
                    onSuccess = { onResult(true, null) },
                    onFailure = { onResult(false, it.message ?: "Transfer failed.") },
                )
            }
        }
    }

    override fun stop() {
        acceptJob?.cancel(); acceptJob = null
        receiveJob?.cancel(); receiveJob = null
        currentNonce = null
        val oldConn = connection; connection = null
        val oldEp = endpoint; endpoint = null
        main.post {
            state = PeerConnectionState.IDLE
            pathKind = PeerPathKind.NONE
            connectedPeer = null
            localTicket = null
            statusNote = null
        }
        scope.launch {
            runCatching { oldConn?.close(0L, ByteArray(0)) }
            runCatching { oldEp?.shutdown() }
        }
    }

    private fun detectPathKind(conn: Connection): PeerPathKind {
        val selected = runCatching { conn.paths().firstOrNull { it.isSelected } ?: conn.paths().firstOrNull() }.getOrNull()
        return when {
            selected == null -> PeerPathKind.ENCRYPTED_RELAY
            selected.isIp -> PeerPathKind.DIRECT_WIFI
            else -> PeerPathKind.ENCRYPTED_RELAY
        }
    }

    private suspend fun writeFrame(send: SendStream, frame: PairProtocol.ControlFrame) {
        val bytes = PairProtocol.encodeFrame(frame).encodeToByteArray()
        send.writeAll(PairProtocol.packLengthPrefixed(bytes))
    }

    private suspend fun readFrame(recv: RecvStream): PairProtocol.ControlFrame? {
        val lenBytes = readExactBytes(recv, 4)
        val len = PairProtocol.unpackLength(lenBytes)
        if (len <= 0 || len > PairProtocol.MAX_FRAME_BYTES) return null
        val body = readExactBytes(recv, len).decodeToString()
        return PairProtocol.decodeFrame(body)
    }

    private suspend fun readExactBytes(recv: RecvStream, count: Int): ByteArray =
        recv.readExact(count.toUInt())

    private fun setState(s: PeerConnectionState, path: PeerPathKind, note: String?) {
        main.post {
            state = s
            pathKind = path
            statusNote = note
        }
    }

    private fun randomNonce(): String {
        val bytes = ByteArray(12)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
