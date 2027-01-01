package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

private const val WIDE = Art.WIDTH / Art.HEIGHT

/**
 * One side of a game with things to arrange, to draw, or to tell apart: the picture, what this side has to say about it, and what they find out by asking.
 * [picks] is what they have put, marked or drawn so far, and [theirs] the other side's drawing, as [SketchData] writes it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun HalfScreen(env: Env, board: BarrierBoard, role: BarrierRole, picks: Map<Int, String>, theirs: String?, revealed: Boolean, byEar: Boolean, script: String, pick: (Int, String) -> Unit) {
    val drawings = env.content.art.drawings; val scene = board.scene; val helper = role == BarrierRole.HELPER
    val asked = board.slots.filter { board.asksSlot(role, it.index) }; val asks = asked.isNotEmpty() && !helper
    fun say(l: Line) { env.clips.stop(); env.speaker.say(l) }
    /** A heading on both sides' screens. The helper may know no English. */
    @Composable fun Head(english: String, line: Line) = Text(if (helper) line.read(script) else tr(english), style = MaterialTheme.typography.titleMedium)

    if (asks && !revealed) {
        Text(tr("Ask your partner"), style = MaterialTheme.typography.titleMedium)
        Quiet(when (board.kind) {
            BarrierKind.PLACE -> "Tap the thing, then its place"
            BarrierKind.DRAW -> "Draw it here or on paper. Then let your partner see it, and change what they tell you to."
            else -> "This is your picture. Your partner's is different in three places. Tap those places."
        })
    }
    when {
        board.kind == BarrierKind.PLACE && scene != null -> {
            var held by remember(board, role) { mutableStateOf<Int?>(null) }
            val at = board.standing(role, picks, whole = revealed); val mine = scene.board.places.filter { p -> board.slots.any { !board.asksSlot(role, it.index) && it.answer == p.id } }
            if (revealed) { val right = asked.filter { picks[it.index] == it.answer }.map { it.answer }
                Look(WIDE) { BoardRings(env, scene.board, at, at.keys.filter { p -> asked.any { it.answer == p.id } }, at.keys.filter { it.id in right }.toSet(), at.keys.filter { p -> asked.any { it.answer == p.id } && p.id !in right }.toSet()) }
            } else {
                Look(WIDE) { BoardRings(env, scene.board, at, if (asks) scene.board.places - mine.toSet() else emptyList()) { p ->
                    val there = asked.find { picks[it.index] == p.id }?.index; val h = held
                    // What stands there already is picked up.
                    if (there != null) held = there else if (h != null) { held = null; pick(h, p.id) }
                } }
                if (asks) Tray(env, asked.map { board.thing(it.index) }, held?.let(board::thing)) { t -> held = asked.first { board.thing(it.index) == t }.index }
            }
        }
        board.kind == BarrierKind.DIFFER && scene != null -> {
            val here = scene.of(role); val differ = scene.board.places.filter { p -> board.slots.any { it.answer == p.id } }; val chosen = scene.board.places.filter { it.id in picks.values }
            if (revealed) Look(WIDE / 2) {
                Head("Your picture", YOURS); BoardRings(env, scene.board, here, (differ + chosen).distinct(), differ.toSet(), (chosen - differ.toSet()).toSet())
                Head("Your partner's picture", THEIRS); BoardRings(env, scene.board, scene.across(role), differ, differ.toSet())
            } else Look(WIDE) { BoardRings(env, scene.board, here, if (asks) scene.board.places else emptyList(), chosen.toSet()) { p -> board.mark(picks, p.id)?.let { (slot, id) -> pick(slot, id) } } }
        }
        board.kind == BarrierKind.DRAW -> {
            val sheet = Barrier.sheetOf(role); val drawn = remember(picks[sheet]) { picks[sheet]?.let(SketchData::decode) ?: SketchData() }
            fun keep(strokes: List<SketchStroke>) { if (strokes.isEmpty()) pick(sheet, "") else SketchData.encode(SketchData(strokes = strokes)).let { if (it.length <= Sketches.MAX_SKETCH_JSON_BYTES) pick(sheet, it) } }
            @Composable fun Sheet(of: SketchData, whole: Boolean, open: Boolean) = SketchCanvas(of, interactive = open, ratio = WIDE, under = { Passing(remember(board, role, whole) { board.drawing(role, drawings, whole) }, Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))) }, onAddStroke = { keep(drawn.strokes + it) })
            if (helper) {
                Look(WIDE) { Passing(remember(board) { board.drawing(role, drawings) }, Modifier.fillMaxWidth().aspectRatio(WIDE).clip(RoundedCornerShape(16.dp))) }
            } else if (revealed) Look(WIDE / 2) {
                Head("The drawing", WHOLE); Passing(remember(board) { board.drawing(role, drawings, whole = true) }, Modifier.fillMaxWidth().aspectRatio(WIDE).clip(RoundedCornerShape(16.dp)))
                if (drawn.strokes.isNotEmpty()) { Head("Your drawing", MADE); Sheet(drawn, whole = false, open = false) }
            } else {
                Look(WIDE) { Box(Modifier.testTag("sheet")) { Sheet(drawn, whole = false, open = true) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ keep(drawn.strokes.dropLast(1)) }, Modifier.weight(1f), enabled = drawn.strokes.isNotEmpty()) { Text(tr("Undo")) }
                    OutlinedButton({ keep(emptyList()) }, Modifier.weight(1f), enabled = drawn.strokes.isNotEmpty()) { Text(tr("Clear")) }
                }
            }
            // The one who described it says what is still to be changed.
            val other = remember(theirs) { theirs?.let(SketchData::decode) }
            if (other != null && other.strokes.isNotEmpty() && !revealed) Panel {
                Head("Your partner's drawing so far", SO_FAR); if (!helper) Quiet("Tell them what to change.")
                val across = if (role == BarrierRole.PEER_A) BarrierRole.PEER_B else if (role == BarrierRole.PEER_B) BarrierRole.PEER_A else BarrierRole.LEARNER
                SketchCanvas(other, interactive = false, ratio = WIDE, under = { Passing(remember(board, across) { board.drawing(across, drawings) }, Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))) })
            }
        }
    }

    if (revealed && asks) {
        if (board.kind == BarrierKind.DRAW) Quiet("Tap what you got right.")
        asked.forEach { sl ->
            val right = if (board.kind == BarrierKind.DIFFER) sl.answer in picks.values else picks[sl.index] == sl.answer
            val site = scene?.board?.places?.find { it.id == sl.answer }
            Panel {
                if (board.kind == BarrierKind.DRAW) FilterChip(right, { pick(sl.index, if (right) "" else sl.answer) }, { Text((if (right) "✓ " else "") + sl.answerLine.read(script)) })
                else if (board.kind == BarrierKind.DIFFER && scene != null && site != null) {
                    Text((if (right) "✓ " else "✗ ") + tr("Your picture"), style = MaterialTheme.typography.labelLarge); Told(env, scene.line(scene.of(role), site), script, ::say)
                    Text(tr("Your partner's picture"), style = MaterialTheme.typography.labelLarge); Told(env, scene.line(scene.across(role), site), script, ::say)
                } else Told(env, sl.detailLine, script, ::say, if (right) "✓ " else "✗ ")
            }
        }
        return
    }

    val facts = board.facts(role)
    if (facts.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(if (helper) board.helperCue.read(script) else tr("Your half to share"), style = MaterialTheme.typography.titleMedium)
        if (helper) IconButton({ say(board.helperCue) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, tr("Listen")) }
        // By ear, only what the sentence is about can be read. The picture says the rest.
        facts.forEach { f -> Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface) { Box(Modifier.padding(12.dp)) {
            Told(env, f.line, script, ::say, shown = if (byEar) f.label else f.line, english = !helper)
        } } }
    }
}

/** A sentence to read or hear, in the script of whoever reads it out. */
@Composable private fun Told(env: Env, line: Line, script: String, say: (Line) -> Unit, before: String = "", shown: Line = line, english: Boolean = true) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text(before + shown.read(script), style = MaterialTheme.typography.bodyLarge)
            if (english && !env.settings.urduOnly) Quiet(shown.en)
        }
        IconButton({ say(line) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, tr("Listen")) }
    }

private val YOURS = Line("آپ کی تصویر", "आपकी तस्वीर", "aapki tasveer", "Your picture")
private val THEIRS = Line("ساتھی کی تصویر", "साथी की तस्वीर", "saathi ki tasveer", "Your partner's picture")
private val WHOLE = Line("اصل تصویر", "असल तस्वीर", "asal tasveer", "The drawing")
private val MADE = Line("آپ کی بنائی ہوئی تصویر", "आपकी बनाई हुई तस्वीर", "aapki banaayi hui tasveer", "Your drawing")
private val SO_FAR = Line("ساتھی نے اب تک یہ بنایا ہے", "साथी ने अब तक यह बनाया है", "saathi ne ab tak yeh banaaya hai", "Your partner's drawing so far")
