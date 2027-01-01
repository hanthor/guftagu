package app.guftagu

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.random.Random

private val SKETCH_COLORS = listOf(
    Color(0xFF1F3A4D),
    Color(0xFFB35A36),
    Color(0xFF2F6F4E),
)

@Composable fun SketchEntry(env: Env, open: (String) -> Unit) {
    Entry(
        "Sketch a life story",
        null,
        tr("Draw scenes, boxes, or a quick map while recording a personal story"),
        false,
        Pic(env, "stories"),
    ) { open("sketch") }
}

/** Interactive or read-only multi-mode sketch surface for Phase 2C personal stories. */
@Composable fun SketchCanvas(
    sketch: SketchData,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    activeColor: Int = 0,
    activeFrame: Int = 0,
    playingMs: Long = -1L,
    ratio: Float = 4f / 3f,
    /** What is on the sheet already, under the strokes. */
    under: @Composable () -> Unit = {},
    onAddStroke: (SketchStroke) -> Unit = {},
    onTapPin: (SketchPin) -> Unit = {},
    onTapMap: (Float, Float) -> Unit = { _, _ -> },
) {
    var draftPoints by remember { mutableStateOf<List<SketchPoint>>(emptyList()) }
    var draftColor by remember { mutableIntStateOf(activeColor) }
    var draftFrame by remember { mutableIntStateOf(activeFrame) }
    val currentSketch by rememberUpdatedState(sketch)
    val currentColor by rememberUpdatedState(activeColor)
    val currentFrame by rememberUpdatedState(activeFrame)
    val currentOnAddStroke by rememberUpdatedState(onAddStroke)
    val currentOnTapPin by rememberUpdatedState(onTapPin)
    val currentOnTapMap by rememberUpdatedState(onTapMap)

    val visibleStrokes = remember(sketch, playingMs) { sketch.visibleStrokesAt(playingMs) }
    val activePinId = remember(sketch, playingMs) { sketch.activePinAt(playingMs)?.id }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.medium)
            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
    ) {
        under()
        val cols = if (currentSketch.frameCount > 4) 3 else 2
        val rows = 2
        val drawModifier = if (!interactive) {
            Modifier.fillMaxSize()
        } else {
            Modifier.fillMaxSize().pointerInput(currentSketch.mode, currentSketch.frameCount) {
                // In frames, a point counts from the corner of its own frame, where it is drawn.
                fun point(at: Offset, frame: Int): SketchPoint {
                    val x = at.x / size.width.coerceAtLeast(1); val y = at.y / size.height.coerceAtLeast(1)
                    return if (currentSketch.mode == SketchMode.FRAMES) SketchPoint((x * cols - frame % cols).coerceIn(0f, 1f), (y * rows - frame / cols).coerceIn(0f, 1f)) else SketchPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
                }
                if (currentSketch.mode == SketchMode.MAP) {
                    detectTapGestures { offset ->
                        val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val hit = currentSketch.pins.minByOrNull { hypot(it.x - nx, it.y - ny) }
                            ?.takeIf { hypot(it.x - nx, it.y - ny) <= 0.1f }
                        if (hit != null) currentOnTapPin(hit) else currentOnTapMap(nx, ny)
                    }
                } else {
                    detectDragGestures(
                        onDragStart = { start ->
                            draftColor = currentColor
                            draftFrame = currentFrame
                            draftPoints = listOf(point(start, draftFrame))
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            draftPoints = draftPoints + point(change.position, draftFrame)
                        },
                        onDragEnd = {
                            if (draftPoints.isNotEmpty()) {
                                currentOnAddStroke(SketchStroke(color = draftColor, frame = draftFrame, points = draftPoints))
                            }
                            draftPoints = emptyList()
                        },
                        onDragCancel = { draftPoints = emptyList() },
                    )
                }
            }
        }

        Canvas(drawModifier) {
            val w = size.width
            val h = size.height

            fun strokePath(points: List<SketchPoint>, frame: Int, colorIdx: Int) {
                if (points.isEmpty()) return
                val path = Path()
                val cw = w / cols
                val ch = h / rows
                val fx = (frame % cols) * cw
                val fy = (frame / cols) * ch
                fun mapPt(p: SketchPoint): Offset =
                    if (currentSketch.mode == SketchMode.FRAMES) Offset(fx + p.x * cw, fy + p.y * ch)
                    else Offset(p.x * w, p.y * h)
                val first = mapPt(points.first())
                path.moveTo(first.x, first.y)
                if (points.size == 1) {
                    drawCircle(SKETCH_COLORS.getOrElse(colorIdx) { SKETCH_COLORS[0] }, radius = 4f, center = first)
                    return
                }
                points.drop(1).forEach { pt ->
                    val o = mapPt(pt)
                    path.lineTo(o.x, o.y)
                }
                drawPath(
                    path = path,
                    color = SKETCH_COLORS.getOrElse(colorIdx) { SKETCH_COLORS[0] },
                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            if (currentSketch.mode == SketchMode.FRAMES) {
                val cw = w / cols
                val ch = h / rows
                for (i in 0 until currentSketch.frameCount.coerceIn(4, 6)) {
                    val col = i % cols
                    val row = i / cols
                    val active = interactive && i == currentFrame
                    drawRect(
                        color = if (active) Color(0x181F3A4D) else Color.Transparent,
                        topLeft = Offset(col * cw, row * ch),
                        size = Size(cw, ch),
                    )
                    drawRect(
                        color = if (active) Color(0xFF1F3A4D) else Color(0x40000000),
                        topLeft = Offset(col * cw, row * ch),
                        size = Size(cw, ch),
                        style = Stroke(width = if (active) 4f else 2f),
                    )
                }
            }

            if (currentSketch.mode == SketchMode.MAP) {
                // Subtle guide grid for a setting map
                drawLine(Color(0x22000000), Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = 2f)
                drawLine(Color(0x22000000), Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 2f)
            }

            visibleStrokes.forEach { st -> strokePath(st.points, st.frame, st.color) }
            if (draftPoints.isNotEmpty()) strokePath(draftPoints, draftFrame, draftColor)

            if (currentSketch.mode == SketchMode.MAP) {
                currentSketch.pins.forEach { pin ->
                    val center = Offset(pin.x * w, pin.y * h)
                    val isActive = pin.id == activePinId
                    if (isActive) {
                        drawCircle(Color(0x55B35A36), radius = 26f, center = center)
                    }
                    drawCircle(if (isActive) Color(0xFFB35A36) else Color(0xFF1F3A4D), radius = 14f, center = center)
                    drawCircle(Color.White, radius = 5f, center = center)
                }
            }
        }

        if (currentSketch.mode == SketchMode.FRAMES) {
            val colsF = if (currentSketch.frameCount > 4) 3 else 2
            for (i in 0 until currentSketch.frameCount.coerceIn(4, 6)) {
                val c = i % colsF
                val r = i / colsF
                Text(
                    "${i + 1}",
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(
                            x = maxWidth * (c.toFloat() / colsF) + 8.dp,
                            y = maxHeight * (r.toFloat() / 2f) + 6.dp,
                        ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (currentSketch.mode == SketchMode.MAP) {
            currentSketch.pins.forEach { pin ->
                Text(
                    pin.label,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(
                            x = (maxWidth * pin.x - 24.dp).coerceIn(4.dp, (maxWidth - 88.dp).coerceAtLeast(4.dp)),
                            y = (maxHeight * pin.y + 10.dp).coerceIn(4.dp, (maxHeight - 24.dp).coerceAtLeast(4.dp)),
                        ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pin.id == activePinId) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** Phase 2C sketch-anchored personal life story studio (Draw-as-you-go, Story frames, Setting map). [arg] is the prompt to begin with, or says that the guide tells a story of their own; see [GuideStories]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun SketchScreen(env: Env, arg: String, open: (String) -> Unit) {
    val prompts = env.content.lifePrompts
    val here = "sketch:$arg" == GuideStories.HERE; val theirs = here || "sketch:$arg" == GuideStories.AWAY
    val recorder = env.storyRecorder
    val lib = env.privateLibrary
    val transport = env.peerTransport

    var selectedId by rememberSaveable { mutableStateOf(arg.takeUnless { theirs }.orEmpty().ifBlank { prompts.firstOrNull()?.id.orEmpty() }) }
    val prompt = prompts.find { it.id == selectedId } ?: prompts.firstOrNull()
    var modeName by rememberSaveable(prompt?.id) { mutableStateOf((prompt?.mode ?: SketchMode.LIVE).wire) }
    val mode = SketchMode.fromWire(modeName)
    var frameCount by rememberSaveable { mutableIntStateOf(4) }
    var activeFrame by rememberSaveable { mutableIntStateOf(0) }
    var activeColor by rememberSaveable { mutableIntStateOf(0) }
    var pinLabel by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var speaker by rememberSaveable { mutableStateOf(lib.profile.alias.ifBlank { "" }) }
    val strokes = remember { mutableStateListOf<SketchStroke>() }
    val pins = remember { mutableStateListOf<SketchPin>() }
    var staged by remember { mutableStateOf<AudioImport?>(null) }
    var statusNote by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val currentSketch = SketchData(
        mode = mode,
        promptId = prompt?.id.orEmpty(),
        frameCount = frameCount,
        strokes = strokes.toList(),
        pins = pins.toList(),
        byGuide = theirs,
    )
    val asrLang = if (env.settings.showUr && !env.settings.hindiFirst) "ur" else "hi"
    val previewClip = remember(staged, title, speaker) {
        staged?.let { st ->
            PrivateStory(
                id = "sketch_preview",
                title = title.ifBlank { "Sketch story" },
                speaker = speaker.ifBlank { "Personal" },
                source = StorySource.NURTURER,
                audioFile = st.stagedPath,
                audioExt = st.ext,
                seconds = st.seconds.coerceAtLeast(1f),
                script = asrLang,
                segments = emptyList(),
            ).toClip()
        }
    }
    val playingMs = previewClip?.let { pc ->
        if (env.clips.playing && env.clips.on(pc)) (env.clips.position * 1000f).toLong() else -1L
    } ?: -1L

    DisposableEffect(Unit) {
        onDispose {
            env.clips.stop()
            if (recorder.recording) recorder.cancel()
        }
    }

    fun persist(sendNow: Boolean) {
        val audio = staged ?: return
        val randHex = List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")
        val id = PrivateStory.newId(now(), randHex)
        val promptTitle = prompt?.let { if (asrLang == "ur") it.line.ur else it.line.hi }.orEmpty()
        val story = PrivateStory(
            id = id,
            title = title.trim().ifBlank { promptTitle.ifBlank { "Life story" } },
            speaker = speaker.trim().ifBlank { "Guide" },
            source = StorySource.NURTURER,
            audioFile = audio.stagedPath,
            audioExt = audio.ext,
            seconds = audio.seconds.coerceAtLeast(1f),
            createdAt = now(),
            script = asrLang,
            segments = listOf(StoryDraftSegment(0f, audio.seconds.coerceAtLeast(1f), "", "", "")),
            sent = false,
            sketch = currentSketch,
        )
        val saved = lib.saveStory(story)
        if (here) { env.back(); open(GuideStories.key(saved.id)); return }
        if (!theirs) env.store.finish("${Road.SKETCH}:${prompt?.id ?: "own"}")
        if (sendNow && transport.state == PeerConnectionState.CONNECTED) {
            busy = true
            transport.sendStory(saved) { ok, err ->
                busy = false
                if (ok) { lib.markSent(saved.id); env.back() }
                else statusNote = err ?: "Could not send right now."
            }
        } else {
            env.back()
        }
    }

    // What was told here is for this phone, whoever it is paired with.
    val connected = !here && transport.state == PeerConnectionState.CONNECTED
    Page(if (here) GuideStories.TITLE else "Sketch a life story", env, bottom = {
        Primary(
            if (connected) "Save & send" else "Save sketch story",
            enabled = staged != null && !recorder.recording && !busy,
        ) { persist(sendNow = connected) }
    }) {
        Quiet("Kept privately on this device only.")
        if (theirs) Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
            if (here) Text(tr("For your guide"), style = MaterialTheme.typography.titleMedium)
            Helper(GuideStories.DRAW, env.nurturerScript, true); Hear(env, GuideStories.DRAW, env.nurturerScript)
        }
        if (here) Quiet("Help with the drawing, and ask about what you see. These questions can get a story going.")
        if (prompts.isNotEmpty()) {
            Text(tr("Choose a story prompt"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                prompts.forEach { p ->
                    val label = if (env.settings.showUr && !env.settings.hindiFirst) p.line.ur else p.line.hi
                    FilterChip(selected = p.id == prompt?.id, onClick = { selectedId = p.id }, label = { Text(label) })
                }
            }
        }
        prompt?.let { p ->
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Scripts(p.line, env.settings, big = false)
                p.cues.forEach { cue -> Scripts(cue, env.settings, big = false, english = false) }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(mode == SketchMode.LIVE, { modeName = SketchMode.LIVE.wire }, { Text(tr("Draw as you go")) })
            FilterChip(mode == SketchMode.FRAMES, { modeName = SketchMode.FRAMES.wire }, { Text(tr("Story frames")) })
            FilterChip(mode == SketchMode.MAP, {
                modeName = SketchMode.MAP.wire
                if (pins.isEmpty()) pins.addAll(Sketches.MAP_TEMPLATES["home"].orEmpty())
            }, { Text(tr("Setting map")) })
        }

        if (mode == SketchMode.FRAMES) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(frameCount == 4, { frameCount = 4; if (activeFrame > 3) activeFrame = 0 }, { Text(tr("4 frames")) })
                FilterChip(frameCount == 6, { frameCount = 6 }, { Text(tr("6 frames")) })
                for (i in 0 until frameCount) {
                    FilterChip(activeFrame == i, { activeFrame = i }, { Text("${i + 1}") })
                }
            }
        } else if (mode == SketchMode.MAP) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("home" to "Home", "bazaar" to "Bazaar", "village" to "Village").forEach { (key, label) ->
                    AssistChip(onClick = {
                        pins.clear()
                        pins.addAll(Sketches.MAP_TEMPLATES[key].orEmpty())
                    }, label = { Text(tr(label)) })
                }
            }
            OutlinedTextField(
                value = pinLabel,
                onValueChange = { pinLabel = it.take(24) },
                label = { Text(tr("New pin label (then tap map)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (mode != SketchMode.MAP) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(0 to "Ink blue", 1 to "Clay red", 2 to "Leaf green").forEach { (cIdx, label) ->
                    FilterChip(activeColor == cIdx, { activeColor = cIdx }, { Text(tr(label)) })
                }
            }
        }

        Look(4f / 3) { SketchCanvas(
            sketch = currentSketch,
            interactive = true,
            activeColor = activeColor,
            activeFrame = activeFrame,
            playingMs = playingMs,
            onAddStroke = { st ->
                val atMs = if (recorder.recording) (recorder.elapsedSeconds * 1000f).toLong() else 0L
                strokes += st.copy(atMs = atMs)
            },
            onTapPin = { pin ->
                if (recorder.recording) {
                    val idx = pins.indexOfFirst { it.id == pin.id }
                    if (idx >= 0) pins[idx] = pin.copy(atMs = (recorder.elapsedSeconds * 1000f).toLong())
                }
            },
            onTapMap = { nx, ny ->
                val label = pinLabel.trim()
                if (label.isNotEmpty()) {
                    val atMs = if (recorder.recording) (recorder.elapsedSeconds * 1000f).toLong() else 0L
                    pins += SketchPin("pin_${now()}_${pins.size}", label, nx, ny, atMs)
                    pinLabel = ""
                }
            },
        ) }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                if (mode == SketchMode.MAP) {
                    if (pins.isNotEmpty()) pins.removeAt(pins.lastIndex)
                } else {
                    if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
                }
            }, Modifier.weight(1f)) { Text(tr("Undo")) }
            OutlinedButton({
                if (mode == SketchMode.MAP) pins.clear() else strokes.clear()
            }, Modifier.weight(1f)) { Text(tr("Clear")) }
        }

        Panel {
            if (recorder.recording) {
                Text(tr("Recording…") + " " + clock(recorder.elapsedSeconds), style = MaterialTheme.typography.titleLarge)
                Button({
                    recorder.stop { res ->
                        res.onSuccess { staged = it; statusNote = null }
                            .onFailure { statusNote = it.message ?: "Recording failed." }
                    }
                }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Stop, null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Stop recording"))
                }
            } else {
                Button({
                    env.withMic { recorder.start { err -> statusNote = err } }
                }, Modifier.fillMaxWidth(), enabled = recorder.available) {
                    Icon(Icons.Filled.FiberManualRecord, null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr(if (staged == null) "Record story" else "Record again"))
                }
                if (!recorder.available) Quiet("Recording isn't available on this device.")
            }
            previewClip?.let { pc -> PlayBar(env, pc, label = "Play") }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(80) },
            label = { Text(tr("Title")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = speaker,
            onValueChange = { speaker = it.take(40) },
            label = { Text(tr("Speaker")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        statusNote?.let { Quiet(it) }
    }
}
