package app.guftagu

import kotlinx.serialization.json.*
import kotlin.math.roundToInt

/** Three Phase 2C sketch-anchored storytelling modes. */
enum class SketchMode(val wire: String) {
    LIVE("live"),
    FRAMES("frames"),
    MAP("map");

    companion object {
        fun fromWire(w: String): SketchMode = entries.find { it.wire == w } ?: LIVE
    }
}

/** A Phase 2C mini-life-story prompt parsed from life_prompts.txt. */
data class LifePrompt(
    val id: String,
    val mode: SketchMode,
    val title: String,
    val line: Line,
    val cues: List<Line>,
)

data class SketchPoint(val x: Float, val y: Float)

data class SketchStroke(
    val color: Int = 0,
    val frame: Int = 0,
    val atMs: Long = 0L,
    val points: List<SketchPoint> = emptyList(),
)

data class SketchPin(
    val id: String,
    val label: String,
    val x: Float,
    val y: Float,
    val atMs: Long = 0L,
)

/** Local-only stroke/pin sketch payload synced with a private life-story audio recording. */
data class SketchData(
    val mode: SketchMode = SketchMode.LIVE,
    val promptId: String = "",
    val frameCount: Int = 4,
    val strokes: List<SketchStroke> = emptyList(),
    val pins: List<SketchPin> = emptyList(),
    /** Whether it is from the guide's life, and not the learner's; see [GuideStories]. */
    val byGuide: Boolean = false,
) {
    fun visibleStrokesAt(ms: Long): List<SketchStroke> =
        if (mode == SketchMode.LIVE && ms >= 0L) strokes.filter { it.atMs <= ms } else strokes

    fun activePinAt(ms: Long): SketchPin? =
        if (ms <= 0L) null else pins.filter { it.atMs in 1L..ms }.maxByOrNull { it.atMs }

    companion object {
        private fun clamp01(v: Float): Float = ((v.coerceIn(0f, 1f)) * 1000f).roundToInt() / 1000f

        fun encode(data: SketchData): String = buildJsonObject {
            put("mode", data.mode.wire)
            put("promptId", data.promptId)
            put("frameCount", data.frameCount.coerceIn(4, 6))
            if (data.byGuide) put("byGuide", true)
            put("strokes", JsonArray(data.strokes.map { s ->
                buildJsonObject {
                    put("color", s.color.coerceIn(0, 2))
                    put("frame", s.frame.coerceIn(0, 5))
                    put("atMs", s.atMs.coerceAtLeast(0L))
                    put("points", JsonArray(s.points.map { p ->
                        buildJsonArray {
                            add(clamp01(p.x))
                            add(clamp01(p.y))
                        }
                    }))
                }
            }))
            put("pins", JsonArray(data.pins.map { pin ->
                buildJsonObject {
                    put("id", pin.id)
                    put("label", pin.label)
                    put("x", clamp01(pin.x))
                    put("y", clamp01(pin.y))
                    put("atMs", pin.atMs.coerceAtLeast(0L))
                }
            }))
        }.toString()

        fun decode(raw: String): SketchData? = runCatching {
            val o = Json.parseToJsonElement(raw).jsonObject
            val mode = SketchMode.fromWire(o["mode"]?.jsonPrimitive?.content.orEmpty())
            val promptId = o["promptId"]?.jsonPrimitive?.content.orEmpty()
            val frameCount = (o["frameCount"]?.jsonPrimitive?.intOrNull ?: 4).coerceIn(4, 6)
            val strokes = o["strokes"]?.jsonArray.orEmpty().mapNotNull { el ->
                val so = el.jsonObject
                val pts = so["points"]?.jsonArray.orEmpty().mapNotNull { pel ->
                    val arr = pel.jsonArray
                    if (arr.size < 2) null
                    else {
                        val x = arr[0].jsonPrimitive.floatOrNull ?: return@mapNotNull null
                        val y = arr[1].jsonPrimitive.floatOrNull ?: return@mapNotNull null
                        SketchPoint(clamp01(x), clamp01(y))
                    }
                }
                if (pts.isEmpty()) null
                else SketchStroke(
                    color = (so["color"]?.jsonPrimitive?.intOrNull ?: 0).coerceIn(0, 2),
                    frame = (so["frame"]?.jsonPrimitive?.intOrNull ?: 0).coerceIn(0, 5),
                    atMs = (so["atMs"]?.jsonPrimitive?.longOrNull ?: 0L).coerceAtLeast(0L),
                    points = pts,
                )
            }
            val pins = o["pins"]?.jsonArray.orEmpty().mapNotNull { el ->
                val po = el.jsonObject
                val id = po["id"]?.jsonPrimitive?.content.orEmpty()
                val label = po["label"]?.jsonPrimitive?.content.orEmpty()
                if (id.isBlank() || label.isBlank()) null
                else SketchPin(
                    id = id,
                    label = label,
                    x = clamp01(po["x"]?.jsonPrimitive?.floatOrNull ?: 0.5f),
                    y = clamp01(po["y"]?.jsonPrimitive?.floatOrNull ?: 0.5f),
                    atMs = (po["atMs"]?.jsonPrimitive?.longOrNull ?: 0L).coerceAtLeast(0L),
                )
            }
            SketchData(mode = mode, promptId = promptId, frameCount = frameCount, strokes = strokes, pins = pins, byGuide = o["byGuide"]?.jsonPrimitive?.booleanOrNull == true)
        }.getOrNull()
    }
}

object Sketches {
    const val MAX_SKETCH_JSON_BYTES = 256 * 1024
    /** The prompt for a map of a place the pair both know; see [Familiar]. */
    const val PLACE = "place"

    fun readPrompts(text: String): List<LifePrompt> = Content.blocks(text).mapNotNull { (h, body) ->
        if (h.size < 6) return@mapNotNull null
        val cues = body.filter { it.startsWith("@") }.map { row ->
            Content.line(Content.cells(row.drop(1)))
        }
        LifePrompt(
            id = h[0],
            mode = SketchMode.fromWire(h[1]),
            title = h[2],
            line = Line(h[3], h[4], h[5], h[2]),
            cues = cues,
        )
    }

    val MAP_TEMPLATES: Map<String, List<SketchPin>> = mapOf(
        "home" to listOf(
            SketchPin("gate", "दरवाज़ा · دروازہ", 0.18f, 0.78f),
            SketchPin("courtyard", "आँगन · آنگن", 0.50f, 0.62f),
            SketchPin("kitchen", "रसोई · باورچی خانہ", 0.78f, 0.32f),
            SketchPin("roof", "छत · چھت", 0.30f, 0.24f),
        ),
        "bazaar" to listOf(
            SketchPin("turn", "मोड़ · موڑ", 0.16f, 0.72f),
            SketchPin("chai", "चाय · چائے", 0.44f, 0.48f),
            SketchPin("shop", "दुकान · دکان", 0.74f, 0.28f),
            SketchPin("square", "चौक · چوک", 0.78f, 0.74f),
        ),
        "village" to listOf(
            SketchPin("house", "घर · گھر", 0.22f, 0.66f),
            SketchPin("well", "कुआँ · کنواں", 0.52f, 0.42f),
            SketchPin("tree", "पेड़ · پیڑ", 0.78f, 0.26f),
            SketchPin("road", "सड़क · سڑک", 0.76f, 0.76f),
        ),
    )
}
