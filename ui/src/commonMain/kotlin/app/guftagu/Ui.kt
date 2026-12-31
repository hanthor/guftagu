package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import kotlinx.coroutines.delay
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

private val LocalFonts = staticCompositionLocalOf<Fonts> { error("No fonts") }
val Nastaliq: FontFamily @Composable @ReadOnlyComposable get() = LocalFonts.current.nastaliq
val Mukta: FontFamily @Composable @ReadOnlyComposable get() = LocalFonts.current.mukta

@OptIn(ExperimentalTime::class) internal fun now() = Clock.System.now().toEpochMilliseconds()
/** "Mon" to "Sun", for a day counted from 1970. */
internal fun weekday(day: Long) = WEEK[LocalDate.fromEpochDays(day).dayOfWeek.isoDayNumber - 1]
private val WEEK = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
/** [text] as it can stand in a web address. */
internal fun encoded(text: String) = text.encodeToByteArray().joinToString("") { b ->
    val c = b.toInt() and 0xFF
    if (c.toChar().let { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "_-!.~'()*" }) "${c.toChar()}" else "%" + c.toString(16).uppercase().padStart(2, '0')
}

/** Everything a screen needs, passed down once. */
class Env(val content: Content, val store: Store, val speaker: Speaking, val listener: Listening, val voiceNote: Recording, val clips: Playing, val downloads: Downloading, val packs: Packs, val post: Posting, val phone: Phone,
          val dictionary: Lazy<Dictionary>, val withMic: (() -> Unit) -> Unit, val back: () -> Unit,
          val privateLibrary: PrivateLibrary = NoPrivateLibrary,
          val peerTransport: PeerTransport = NoPeerTransport,
          val transcriber: StoryTranscriber = NoStoryTranscriber,
          val storyRecorder: StoryAudioRecorder = NoStoryAudioRecorder) {
    /** Staged imported audio waiting for review in [StoryStudioScreen]. */
    var pendingImport by mutableStateOf<AudioImport?>(null)
    /** Active Phase 2 split-role paired Together session, if any. */
    var liveSession by mutableStateOf<PairedSessionState?>(null)
    /** Active live Iroh Barrier information-gap game, if any. */
    var liveBarrier by mutableStateOf<LiveBarrierState?>(null)
    /** Session ID already persisted into Store via Together.keep(...) on the learner phone. */
    var liveKeptSessionId by mutableStateOf("")

    fun attachLiveTransport() {
        peerTransport.setLiveListener(
            onFrame = { frame ->
                when (frame) {
                    is PairProtocol.ControlFrame.SessionStart -> {
                        val role = if (frame.hostRole == "nurturer") "learner" else "nurturer"
                        liveSession = PairedSession.start(frame, role)
                    }
                    is PairProtocol.ControlFrame.BarrierStart -> {
                        val localRole = if (frame.symmetric) {
                            if (frame.hostRole == BarrierRole.PEER_A.wire) BarrierRole.PEER_B else BarrierRole.PEER_A
                        } else {
                            if (frame.hostRole == BarrierRole.HELPER.wire) BarrierRole.LEARNER else BarrierRole.HELPER
                        }
                        liveBarrier = BarrierSync.start(frame, localRole)
                    }
                    is PairProtocol.ControlFrame.BarrierPick,
                    is PairProtocol.ControlFrame.BarrierRound,
                    -> liveBarrier = liveBarrier?.let { BarrierSync.apply(it, frame) }
                    is PairProtocol.ControlFrame.SessionEnd -> {
                        liveSession = liveSession?.let { PairedSession.apply(it, frame) }
                        liveBarrier = liveBarrier?.let { BarrierSync.apply(it, frame) }
                    }
                    else -> liveSession = liveSession?.let { PairedSession.apply(it, frame) }
                }
            },
            onPanelAudio = { clip ->
                if (clip.stepId.startsWith("barrier:")) {
                    liveBarrier = liveBarrier?.let { it.copy(voiceHints = it.voiceHints + clip) }
                } else {
                    liveSession = liveSession?.let { PairedSession.withPanelAudio(it, clip) }
                }
            },
        )
    }

    fun startPairedSession(frame: PairProtocol.ControlFrame.SessionStart, localRole: String) {
        liveSession = PairedSession.start(frame, localRole)
    }

    fun startLiveBarrier(frame: PairProtocol.ControlFrame.BarrierStart, localRole: BarrierRole) {
        liveBarrier = BarrierSync.start(frame, localRole)
    }

    fun endLiveBarrier(sendEnd: Boolean) {
        val cur = liveBarrier
        if (sendEnd && cur != null && !cur.ended && peerTransport.state == PeerConnectionState.CONNECTED) {
            peerTransport.sendControl(PairProtocol.ControlFrame.SessionEnd(cur.sessionId, "done"))
        }
        liveBarrier = null
    }

    fun endPairedSession(sendEnd: Boolean) {
        val cur = liveSession
        if (sendEnd && cur != null && !cur.ended && peerTransport.state == PeerConnectionState.CONNECTED) {
            peerTransport.sendControl(PairProtocol.ControlFrame.SessionEnd(cur.sessionId, "done"))
        }
        liveSession = null
        privateLibrary.clearEphemeral()
    }
    /** The mix playing on the listening shelf, if any. */
    val shelf: ShelfRun = ShelfRun(Voiced(clips, speaker)) { if (shelf.name == Flow.NAME) store.addListening(it) else store.addTime(it) }
    /** Where the learner is in the home tabs, kept while a practice screen is open. */
    var tab by mutableIntStateOf(0)
    val finder = Finder()
    /** The part of the Library that is open, or null for its front page. */
    var part by mutableStateOf<String?>(null)
    var script by mutableStateOf(Reading.today(content.lessons, store.finished, store.day(), store.settings.learning) ?: if (store.settings.hindiFirst) Script.DEVANAGARI else Script.NASTALIQ)
    /** Whether the phone has a page for reminders; see [Practice]. */
    var reminders = false
    val settings get() = store.settings
    /** The script for a helper's own screens: "hi", "ur" or "ro". With No English on there are no roman letters, even where they were chosen before. */
    val nurturerScript: String get() = privateLibrary.profile.script.takeUnless { it.isBlank() || settings.urduOnly && it == "ro" } ?: if (settings.hindiFirst) "hi" else "ur"
    /** Whether the language has a course. Without one, the screens show only what works with recordings and word help. */
    val course get() = content.language.course
    private var cachedInstalled: List<Pack>? = null
    private var cachedPlacesOff: Set<String>? = null
    private var cachedLibraryAway: Set<String>? = null
    private var cachedLibrary: List<Clip> = emptyList()
    /** Installed recordings, less the places turned off and the ones reported as faulty, here or by enough other listeners. */
    val library: List<Clip> get() {
        val inst = packs.installed
        val off = settings.placesOff
        val away = store.away
        if (inst !== cachedInstalled || off != cachedPlacesOff || away != cachedLibraryAway) {
            cachedLibrary = packs.heard(settings, away)
            cachedInstalled = inst
            cachedPlacesOff = off
            cachedLibraryAway = away
        }
        return cachedLibrary
    }
    private var cachedBuiltAway: Set<String>? = null
    private var cachedBuilt: List<Clip> = emptyList()
    /** The app's own recordings, less the ones reported as faulty. */
    val clipsBuiltIn: List<Clip> get() {
        val away = store.away
        if (away != cachedBuiltAway) {
            cachedBuilt = content.clips.filter { it.id !in away }
            cachedBuiltAway = away
        }
        return cachedBuilt
    }
    private var cachedAimKey: Any? = null
    private var cachedAim: Aim? = null
    /** What suits the learner now, for judging a list; cached across tab switches and recompositions for the same state. */
    val aim: Aim get() {
        val lib = library
        val s = store
        val set = s.settings
        val key = listOf(lib, s.finished.toMap(), s.heard.toMap(), s.lexicon, s.words.size, set.effectivePhase, set.lean, set.effectiveSpectrum, set.place, s.crowd.hard, s.day())
        val existing = cachedAim
        if (existing != null && cachedAimKey == key) return existing
        return Ladder.aim(content, lib, s, reach = false).also { cachedAimKey = key; cachedAim = it }
    }
    private val artPaths = HashMap<ArtPicture, List<Pair<ArtShape, androidx.compose.ui.graphics.Path>>>()
    fun paths(art: ArtPicture): List<Pair<ArtShape, androidx.compose.ui.graphics.Path>> =
        artPaths.getOrPut(art) { art.shapes.map { it to androidx.compose.ui.graphics.vector.PathParser().parsePathString(it.path).toPath() } }
    internal var lastUpNextKey: Any? = null
    internal var lastUpNext: List<Clip>? = null
    /** The words the learner has opened, one from the page of another. The last is on screen. */
    val asked = mutableStateListOf<Asked>()
    fun ask(a: Asked) { speaker.stop(); clips.stop(); asked += a }
    /** Leaves the word on screen for the one before it, if any. */
    fun answered() { speaker.stop(); clips.stop(); asked.removeLastOrNull() }
    /** The instruction for this screen, to hear or read again. */
    var told by mutableStateOf<Line?>(null)
    val teaching get() = course && settings.teacher && speaker.audible

    /** Keeps the instruction for [moment] to hand. It is spoken only where it introduces a kind of practice, and then only once ever. [then] runs afterwards, or at once in silence. */
    fun teach(moment: String, then: (() -> Unit)? = null) {
        // The teacher's lines are written for a course.
        if (!course) { then?.invoke(); return }
        val line = you(content.teacherFor(moment, settings.effectiveSpectrum))
        told = line
        if (teaching && moment in INTRODUCTIONS && moment !in settings.taught) {
            store.update { it.copy(taught = it.taught + moment) }
            clips.stop(); speaker.teach(line, then)
        } else then?.invoke()
    }
    fun clip(id: String) = (content.clips + packs.clips + privateLibrary.clips).find { it.id == id }
    /** What a line is about, for lists: its English, or in Urdu-only mode the line itself. */
    fun gist(l: Line) = if (!settings.urduOnly) l.en else if (settings.appInHi) l.hi else l.ur
    fun you(l: Line) = l.forSpeaker(store.settings.feminine)
    /** The learner's own words, in the voice of a man or a woman to match them. */
    fun mine(l: Line) = you(l).copy(man = !settings.feminine)
}

/** Where searches and the like run, away from the screen. Screen tests run them at once, because their clock may draw on whichever thread has just finished. */
var slowly: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default
/** The instructions that are spoken: one for each kind of practice, not one for each screen. */
private val INTRODUCTIONS = setOf("welcome", "today", "new", "scene", "story", "topic", "clip", "reading", "trace", "line", "show", "word", "own", "tell", "round")
/** The voice, so that any line on screen can show the word being spoken. */
val LocalSpeaker = staticCompositionLocalOf<Speaking?> { null }
/** The recordings' player, for the same. */
val LocalClips = staticCompositionLocalOf<Playing?> { null }
/** A word in each script, the line it was cut from, and the recording, if it was said in one. [found] is its entry, where that's already known, and [steps] what of it is open. */
class Asked(val word: Line, val line: Line, val from: Example? = null, val found: Found? = null, val steps: Steps = Steps())
/** What pressing and holding a word does. */
val LocalAsk = staticCompositionLocalOf<((Asked) -> Unit)?> { null }
/** The part of a recording whose text this is. */
val LocalSaid = compositionLocalOf<Example?> { null }

@Composable fun GuftaguTheme(fonts: Fonts, dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) darkColorScheme(
        primary = Color(0xFFE9B44C), onPrimary = Color(0xFF2B1D00), primaryContainer = Color(0xFF26404F), onPrimaryContainer = Color(0xFFE4EEF3),
        secondary = Color(0xFF8FC1B5), secondaryContainer = Color(0xFF223B37), onSecondaryContainer = Color(0xFFD5EBE5),
        background = Color(0xFF12191E), onBackground = Color(0xFFEDE8DD), surface = Color(0xFF12191E), onSurface = Color(0xFFEDE8DD),
        surfaceContainer = Color(0xFF1B252C), surfaceContainerLow = Color(0xFF1B252C), surfaceContainerHigh = Color(0xFF22303A), surfaceContainerHighest = Color(0xFF263640),
        surfaceVariant = Color(0xFF263640), onSurfaceVariant = Color(0xFFB4BFC4), outline = Color(0xFF6C7B83), outlineVariant = Color(0xFF33444E),
        error = Color(0xFFF0A08C), errorContainer = Color(0xFF4F2A22), onErrorContainer = Color(0xFFFADCD3))
    else lightColorScheme(
        primary = Color(0xFF1F3A4D), onPrimary = Color.White, primaryContainer = Color(0xFFDCE7ED), onPrimaryContainer = Color(0xFF14293A),
        secondary = Color(0xFF2F6B5E), secondaryContainer = Color(0xFFD9EAE4), onSecondaryContainer = Color(0xFF123B32),
        background = Color(0xFFFAF6EE), onBackground = Color(0xFF22282C), surface = Color(0xFFFAF6EE), onSurface = Color(0xFF22282C),
        surfaceContainer = Color(0xFFF1EBDF), surfaceContainerLow = Color.White, surfaceContainerHigh = Color(0xFFECE5D7), surfaceContainerHighest = Color(0xFFE6DECE),
        surfaceVariant = Color(0xFFECE5D7), onSurfaceVariant = Color(0xFF586269), outline = Color(0xFF7F888D), outlineVariant = Color(0xFFDCD4C5),
        error = Color(0xFFA63D2A), errorContainer = Color(0xFFF8DDD5), onErrorContainer = Color(0xFF5C1A0E))
    val base = Typography()
    // No extra space between letters: it would break the line that joins a Hindi word.
    fun TextStyle.m() = copy(fontFamily = fonts.mukta, letterSpacing = 0.sp)
    MaterialTheme(colors, typography = Typography(
        headlineMedium = base.headlineMedium.m().copy(fontWeight = FontWeight.Bold), titleLarge = base.titleLarge.m().copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.m().copy(fontWeight = FontWeight.Bold, fontSize = 17.sp), bodyLarge = base.bodyLarge.m().copy(fontSize = 17.sp),
        bodyMedium = base.bodyMedium.m().copy(fontSize = 15.sp), bodySmall = base.bodySmall.m().copy(fontSize = 13.sp),
        labelLarge = base.labelLarge.m().copy(fontWeight = FontWeight.Bold, fontSize = 15.sp), labelMedium = base.labelMedium.m(), labelSmall = base.labelSmall.m())) { CompositionLocalProvider(LocalFonts provides fonts, content = content) }
}

/** The first script of a line: Urdu, or Bengali where a language writes that. Nastaliq slopes steeply and needs far more line height than other text. */
@Composable fun Urdu(text: String, size: Int = 24, modifier: Modifier = Modifier, color: Color = Color.Unspecified, align: TextAlign = TextAlign.Start) = Urdu(AnnotatedString(text), size, modifier, color, align)
@Composable fun Urdu(text: AnnotatedString, size: Int = 24, modifier: Modifier = Modifier, color: Color = Color.Unspecified, align: TextAlign = TextAlign.Start, onLayout: (TextLayoutResult) -> Unit = {}){
    val bengali = text.any(Bengali::has)
    // Bengali keeps to the left when the screen runs right to left. Its typeface is the phone's own.
    Text(text, modifier, color = color, onTextLayout = onLayout, style = TextStyle(fontFamily = if (bengali) FontFamily.Default else Nastaliq, fontSize = size.sp, lineHeight = (size * if (bengali) 1.5 else 2.15).sp,
        textDirection = if (bengali) TextDirection.Ltr else TextDirection.Rtl,
        textAlign = if (bengali && align == TextAlign.Start) TextAlign.Left else align, color = LocalContentColor.current))
}

/** Press and hold a word to ask about it. A short tap still reaches whatever the text sits in, and triggers [onTapWord] when provided. */
@Composable private fun Modifier.asks(line: Line, shown: String, layout: () -> TextLayoutResult?, onTapWord: ((IntRange) -> Unit)? = null): Modifier {
    val ask = LocalAsk.current
    if (ask == null && onTapWord == null) return this
    val currentAsk by rememberUpdatedState(ask)
    val currentTap by rememberUpdatedState(onTapWord)
    val said = LocalSaid.current
    val touch = LocalHapticFeedback.current
    return pointerInput(line, shown, onTapWord != null) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var lastPos = down.position
            var cancelled = false
            val upChange = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || change.isConsumed) { cancelled = true; return@withTimeoutOrNull null }
                    lastPos = change.position
                    if (!change.pressed) return@withTimeoutOrNull change
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        cancelled = true
                        return@withTimeoutOrNull null
                    }
                }
                @Suppress("UNREACHABLE_CODE") null
            }
            if (upChange != null) {
                val tap = currentTap
                if (tap != null && !upChange.isConsumed && (upChange.position - down.position).getDistance() < viewConfiguration.touchSlop) {
                    val at = layout()?.getOffsetForPosition(upChange.position)
                    val range = if (at != null) Follow.range(shown, line.ur, at) else null
                    if (range != null) {
                        upChange.consume()
                        tap(range)
                    }
                }
            } else if (!cancelled) {
                val at = layout()?.getOffsetForPosition(lastPos) ?: return@awaitEachGesture
                currentAsk?.let { openAsk ->
                    Follow.range(shown, line.ur, at)?.let { touch.performHapticFeedback(HapticFeedbackType.LongPress); openAsk(Asked(Follow.cut(line, it), line, said)) }
                }
                do { val e = awaitPointerEvent(); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
            }
        }
    }
}

/** [this] in roman, Devanagari or its first script. A language with recordings only may leave the Devanagari blank, and then its first script stands in for a blank. */
fun Line.one(roman: Boolean, devanagari: Boolean) = (if (roman) ro else if (devanagari) hi else ur).let { if (it.isBlank() && hi.isBlank()) ur else it }
/** Whether [l] is shown in its first script: where that's switched on, or where there'd be neither Devanagari nor roman. */
fun Settings.own(l: Line) = showUr || l.hi.isBlank() && !(roman && l.ro.isNotBlank())

/** A line in whichever scripts the learner has switched on, with the word being spoken picked out, in the recording it comes from or by the phone's voice. When nothing is, [mark] is, where a word stands in its Urdu. */
@Composable fun Scripts(line: Line, settings: Settings, modifier: Modifier = Modifier, big: Boolean = true, english: Boolean = true, mark: IntRange? = null, onWordTap: ((Float) -> Unit)? = null) {
    // Redraws only when the word changes, not at every tick of the clock.
    val clips = LocalClips.current; val speaker = LocalSpeaker.current; val from = LocalSaid.current?.takeIf { it.segment.line.ur == line.ur }
    val said by remember(clips, from) { derivedStateOf { if (clips != null && from != null) clips.said(from.clip, from.segment) else null } }
    val at = said ?: speaker?.at?.takeIf { it.line.ur == line.ur }
    val glow = SpanStyle(background = Color(0x80E9B44C))
    val singleIndic = (settings.showUr xor settings.showHi) && line.ur.isNotBlank() && line.hi.isNotBlank()
    var bridged by remember(line) { mutableStateOf<Line?>(null) }
    LaunchedEffect(bridged) { if (bridged != null) { delay(1800); bridged = null } }
    val onTapWord: ((IntRange) -> Unit)? = if (from != null && clips != null) {
        { range ->
            if (singleIndic) bridged = Follow.cut(line, range)
            val startAt = from.segment.whenSaid(range)?.let { maxOf(from.segment.start, it - LEAD) } ?: from.segment.start
            speaker?.stop()
            if (onWordTap != null) onWordTap(startAt)
            else clips.play(from.clip, startAt, from.segment.end)
        }
    } else null
    @Composable fun lit(s: String): AnnotatedString {
        if (at == null && mark == null) return AnnotatedString(s)
        val text = at?.text ?: line.ur; val map = remember(text, s) { Follow.map(text, s) }
        // The word being said, or else every word of what is marked.
        val spots = if (at != null) listOf(at.char) else mark!!.filter { it < text.length && !text[it].isWhitespace() && (it == mark.first || text[it - 1].isWhitespace()) }
        return buildAnnotatedString { append(s); spots.mapNotNull { Follow.pick(text, map, it) }.distinct().forEach { addStyle(glow, it.first, it.last + 1) } }
    }
    var ur by remember { mutableStateOf<TextLayoutResult?>(null) }; var hi by remember { mutableStateOf<TextLayoutResult?>(null) }; var ro by remember { mutableStateOf<TextLayoutResult?>(null) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        bridged?.let { b ->
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Urdu(b.ur, 18)
                    Text("↔", style = MaterialTheme.typography.bodyMedium)
                    Text(b.hi, fontFamily = Mukta, fontSize = 17.sp)
                }
            }
        }
        // Library recordings have no roman; never leave a line blank for that.
        val bare = !settings.showUr && !settings.showHi && line.ro.isEmpty()
        @Composable fun urLine() { if (settings.own(line)) Urdu(lit(line.ur), if (big) 25 else 19, Modifier.fillMaxWidth().asks(line, line.ur, { ur }, onTapWord)) { ur = it } }
        @Composable fun hiLine() { if ((settings.showHi || bare) && line.hi.isNotEmpty()) Text(lit(line.hi), Modifier.asks(line, line.hi, { hi }, onTapWord), onTextLayout = { hi = it }, fontSize = if (big) 21.sp else 17.sp, lineHeight = if (big) 31.sp else 25.sp, fontFamily = Mukta) }
        if (settings.hindiFirst) { hiLine(); urLine() } else { urLine(); hiLine() }
        if (settings.roman && line.ro.isNotEmpty()) Text(lit(line.ro), Modifier.asks(line, line.ro, { ro }, onTapWord), onTextLayout = { ro = it }, style = if (big) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (english && !settings.urduOnly && line.en.isNotEmpty()) Text(line.en, Modifier.padding(top = 4.dp), style = if (big) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

/** Turns English and roman off everywhere, or back on. */
@Composable fun UrduOnlySwitch(env: Env) = Column {
    val store = env.store
    val on = store.settings.urduOnly
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr("No English"), style = MaterialTheme.typography.titleMedium)
            Quiet("No English and no roman letters anywhere")
        }
        Switch(on, { want -> store.update { it.copy(urduOnly = want, showHi = it.showHi || want && !it.showUr) } }, Modifier.padding(start = 12.dp).testTag("no_english"))
    }
    // A phone words its own questions in the language chosen for the app there, which the app can't change itself.
    val settings = env.phone.appSettings
    if (on && settings != null) OutlinedButton(settings) { Text(tr(Prompts.SETTINGS)) }
}

/** Five labeled discrete stops along the Hindi–Urdu spectrum (0 = Pure Hindi .. 4 = Pure Urdu). */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun SpectrumPicker(env: Env) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val current = Spectrum.of(env.settings.effectiveSpectrum)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Spectrum.entries.forEach { sp ->
            FilterChip(
                selected = current == sp,
                onClick = {
                    val updated = env.settings.withSpectrum(sp.stop)
                    env.store.update { updated }
                    env.speaker.choose()
                    env.script = updated.learning.firstOrNull() ?: if (updated.hindiFirst) Script.DEVANAGARI else Script.NASTALIQ
                },
                label = { Text(tr(sp.label)) },
            )
        }
    }
    Quiet(current.sub)
}

/** Which scripts the learner reads already, and explicit opt-in for learning unfamiliar scripts. */
@Composable fun ReadsPicker(env: Env) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val s = env.settings
    fun set(n: Settings) { env.store.update { n }; (n.learning.firstOrNull() ?: if (n.readsHi && !n.readsUr) Script.NASTALIQ else if (n.readsUr && !n.readsHi) Script.DEVANAGARI else if (n.hindiFirst) Script.DEVANAGARI else Script.NASTALIQ).let { env.script = it } }
    Text(tr("I can already read"), style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(s.readsHi, { set(s.copy(readsHi = !s.readsHi)) }, { Text("देवनागरी") })
        FilterChip(s.readsUr, { set(s.copy(readsUr = !s.readsUr)) }, { Urdu("نستعلیق", 15) })
    }
    if (!s.readsHi || !s.readsUr) {
        Text(tr("I want to learn"), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!s.readsHi) FilterChip(s.effectiveLearnHi, { set(s.copy(learnHi = !s.effectiveLearnHi)) }, { Text("देवनागरी") })
            if (!s.readsUr) FilterChip(s.effectiveLearnUr, { set(s.copy(learnUr = !s.effectiveLearnUr)) }, { Urdu("نستعلیق", 15) })
        }
    }
    if (s.learning.isNotEmpty() && s.effectivePhase < READING) {
        Quiet("Letters and written words start at Level 3, after plenty of listening.")
        FilterChip(s.readEarly, { set(s.copy(readEarly = !s.readEarly)) }, { Text(tr("Show me reading now")) })
    }
    if (s.learning.isEmpty() && !(s.readsHi && s.readsUr)) Quiet("Reading lessons are off until you pick a script above.")
    else Quiet(when (s.readsHi to s.readsUr) {
        true to false -> "You're learning Nastaliq. Lessons give the answers in Devanagari."
        false to true -> "You're learning Devanagari. Lessons give the answers in Nastaliq."
        true to true -> "You read both, so Today won't suggest reading lessons."
        else -> "Leave both off if you're learning both."
    })
}

@Composable fun ScriptPicker(store: Store) {
    val s = store.settings
    // At least one script always stays on.
    fun set(n: Settings) { if (n.showUr || n.showHi || n.roman) store.update { n } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (s.hindiFirst) {
            FilterChip(s.showHi, { set(s.copy(showHi = !s.showHi)) }, { Text("देवनागरी") })
            FilterChip(s.showUr, { set(s.copy(showUr = !s.showUr)) }, { Text(tr("Urdu")) })
        } else {
            FilterChip(s.showUr, { set(s.copy(showUr = !s.showUr)) }, { Text(tr("Urdu")) })
            FilterChip(s.showHi, { set(s.copy(showHi = !s.showHi)) }, { Text("देवनागरी") })
        }
        if (!s.urduOnly) FilterChip(s.showRo, { set(s.copy(showRo = !s.showRo)) }, { Text(tr("Roman")) })
    }
}

/** Gives the instruction as this comes on screen, and again whenever [moment] changes. */
@Composable fun Teach(env: Env, moment: String, then: (() -> Unit)? = null) {
    // The voice takes a moment to load when the app opens.
    if (env.speaker.voice != Voice.LOADING) LaunchedEffect(moment) { env.teach(moment, then) }
}

@Composable fun TeacherSwitch(env: Env) = Row(verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
        Text(tr("A teacher who speaks"), style = MaterialTheme.typography.titleMedium)
        Quiet("Introduces each kind of practice once, in everyday words, and starts recordings for you")
    }
    Switch(env.settings.teacher, { on -> env.speaker.stop(); env.store.update { it.copy(teacher = on) } }, Modifier.padding(start = 12.dp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Page(title: String, env: Env, progress: Float? = null, bottom: (@Composable ColumnScope.() -> Unit)? = null, list: (LazyListScope.() -> Unit)? = null, at: LazyListState = rememberLazyListState(), back: (() -> Unit)? = null, /** Stays in sight, above what scrolls, or beside it on a phone held sideways. */ top: (@Composable () -> Unit)? = null, feedback: FeedbackTarget? = LocalFeedbackTarget.current, body: @Composable ColumnScope.() -> Unit = {}) {
    val scroll = rememberScrollState()
    var words by remember(env.told) { mutableStateOf(false) }
    var sentNotice by remember { mutableStateOf(false) }
    var feedbackOpen by remember { mutableStateOf(false) }
    val showFeedback = env.post.open && feedback != null && !FeedbackNote.isPrivateTarget(feedback.kind, feedback.target)
    // Moved from one place to the other when the phone is turned, not made again.
    val pinned = remember { movableContentOf<(@Composable () -> Unit)?> { it?.invoke() } }
    val sideways = top != null && list == null && sideways()
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    LaunchedEffect(sentNotice) {
        if (sentNotice) {
            kotlinx.coroutines.delay(4000)
            sentNotice = false
        }
    }
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                Column {
                    TopAppBar({ Text(tr(title), style = MaterialTheme.typography.titleLarge) }, navigationIcon = {
                        IconButton(back ?: env.back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                        actions = {
                            env.told?.takeIf { env.teaching && back == null }?.let { t -> IconButton({ words = true; env.clips.stop(); env.speaker.say(t) }) { Icon(Icons.Filled.RecordVoiceOver, tr("What did the teacher say?")) } }
                            if (showFeedback) FeedbackIconButton { feedbackOpen = true }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
                    if (progress != null) LinearProgressIndicator({ progress }, Modifier.fillMaxWidth(), drawStopIndicator = {})
                    if (sentNotice) Surface({ sentNotice = false }, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Thanks — your feedback was sent."), Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    if (words) env.told?.let { t -> Surface({ words = false }, color = MaterialTheme.colorScheme.primaryContainer) {
                        Column(Modifier.padding(16.dp)) {
                            Scripts(t, env.settings, big = false)
                            TextButton({ words = false; env.speaker.stop(); env.store.update { it.copy(teacher = false) } }, contentPadding = PaddingValues(0.dp)) { Text(tr("Turn the teacher off")) }
                            Quiet("You can turn it back on in Profile.")
                        }
                    } }
                    if (!sideways) pinned(top)
                }
            },
            // While the learner types under something pinned, every bit of height counts.
            bottomBar = { if (bottom != null && !sideways && !(top != null && typing)) Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = bottom) },
        ) { pad ->
            if (list != null) LazyColumn(Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize(), at, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = list)
            else if (sideways) Row(Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize()) {
                Box(Modifier.weight(1.1f)) { pinned(top) }
                Column(Modifier.weight(1f).verticalScroll(scroll).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { body(); if (bottom != null) bottom() }
            } else Column(Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize().verticalScroll(scroll).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = body)
        }
        if (feedbackOpen && showFeedback) {
            FeedbackOverlay(env, feedback, onDismiss = { feedbackOpen = false }, onSent = { sentNotice = true })
        }
    }
}

/** Whether the window is wide but too low for anything to be pinned above the page. */
@Composable fun sideways() = LocalWindowInfo.current.containerSize.let { it.width > it.height && it.height < with(LocalDensity.current) { 600.dp.toPx() } }

@Composable fun Panel(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainerLow, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val inner: @Composable () -> Unit = { Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), content = content) }
    if (onClick == null) Surface(modifier.fillMaxWidth(), shape, color, border = border, content = inner)
    else Surface(onClick, modifier.fillMaxWidth(), shape = shape, color = color, border = border, content = inner)
}

@Composable fun Primary(text: String, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled, shape = RoundedCornerShape(16.dp)) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(tr(text))
    }

/** Small print. Like [Primary] and [Page], it puts fixed texts into Urdu by itself. */
@Composable fun Quiet(text: String) = Text(tr(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable fun Listen(env: Env, line: Line) {
    if (!env.speaker.available) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton({ env.speaker.say(line) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Listen")) }
        TextButton({ env.speaker.say(line, slow = true) }) { Text(tr("Slowly")) }
    }
    // A course installs a voice from Today. Without one, only a Bengali language has a place to, on Progress.
    if (env.speaker.silent) Quiet(when {
        env.course -> "The voice didn't play. It may still be downloading: connect to the internet, or install it from the Today tab."
        Voice.bengali(env.content.language.voices) -> "The voice didn't play. It may still be downloading: connect to the internet, or install it from the Profile tab."
        else -> "The voice didn't play. It may still be downloading: connect to the internet."
    })
}

/** Say it, then either have the phone check the words or hear yourself back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun SayIt(env: Env, target: Line, showTarget: Boolean) {
    var result by remember(target) { mutableStateOf<Match.Result?>(null) }
    var recorded by remember(target) { mutableStateOf(false) }
    val l = env.listener
    val v = env.voiceNote
    DisposableEffect(target) { onDispose { l.cancel(); v.stop() } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // With large text the second button goes to a line of its own.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (l.available) OutlinedButton({
                if (l.listening) l.stop() else env.withMic { env.speaker.stop(); v.stop(); l.start { heard -> result = Match.compare(heard, target) } }
            }) {
                Icon(if (l.listening) Icons.Filled.Stop else Icons.Filled.Mic, null, Modifier.size(20.dp)); Spacer(Modifier.width(6.dp))
                Text(tr(if (l.listening) "Listening…" else "Check me"))
            }
            OutlinedButton({
                if (v.recording) recorded = v.stopRecording() else env.withMic { env.speaker.stop(); l.cancel(); recorded = false; v.record("say") }
            }) {
                Icon(if (v.recording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord, null, Modifier.size(20.dp)); Spacer(Modifier.width(6.dp))
                Text(tr(if (v.recording) "Stop" else "Record"))
            }
            if (recorded) IconButton({ v.play("say") }) { Icon(Icons.Filled.PlayArrow, tr("Play my recording")) }
        }
        l.problem?.let { Quiet(it) }
        result?.let { r ->
            if (!showTarget) Quiet(tr("Heard: %s", r.heard)) else {
                val good = MaterialTheme.colorScheme.secondary
                val bad = MaterialTheme.colorScheme.error
                Text(buildAnnotatedString { r.words.forEach { (w, ok) ->
                    withStyle(SpanStyle(color = if (ok) good else bad, fontWeight = if (ok) FontWeight.Normal else FontWeight.Bold)) { append(w) }; append(" ") } },
                    fontFamily = if (r.words.any { it.first.any { c -> c in '\u0600'..'\u06FF' } }) Nastaliq else Mukta, fontSize = 18.sp, lineHeight = 38.sp)
                Quiet(tr("Heard: %s", r.heard))
                Quiet(tr("%d of %d words matched. A different wording can still be right.", r.words.count { it.second }, r.words.size))
            }
        }
    }
}

/** Adds the time spent on a screen to today's total, ignoring long idle stretches. */
@Composable fun CountTime(store: Store, key: Any?, cap: Int = 120) {
    DisposableEffect(key) {
        val start = now()
        onDispose { store.addTime(((now() - start) / 1000).toInt().coerceAtMost(cap)) }
    }
}
