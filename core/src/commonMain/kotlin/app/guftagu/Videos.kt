package app.guftagu

import kotlin.math.roundToInt

/** The title of a kept clip whose video the learner gave no name. */
const val UNNAMED = "A video from YouTube"

/** Videos on YouTube, shown only in YouTube's own player. The app never fetches a video, its sound, its captions or anything about it. */
object YouTube {
    const val TERMS = "https://www.youtube.com/t/terms"
    const val GOOGLE_PRIVACY = "https://policies.google.com/privacy"
    /** Who is asking, as YouTube requires: the address of the page around the player, made of the app's id. */
    const val APP = "https://app.guftagu"

    private val ID = Regex("[A-Za-z0-9_-]{11}")
    private val PLACE = Regex("(?:youtube\\.com|youtube-nocookie\\.com|youtu\\.be)/(\\S+)", RegexOption.IGNORE_CASE)
    private val PATH = Regex("(?:embed|shorts|live|v)/([^/?&#]+).*")
    private val TIME = Regex("(?:(\\d{1,2})h)?(?:(\\d{1,4})m)?(?:(\\d{1,5})s?)?")
    fun valid(id: String) = ID.matches(id)

    /** A video, and the second a link to it starts at. */
    data class Link(val video: String, val at: Int = 0)
    /** Finds the video in a link or in a text with one in it, as a phone shares it. Null if there is none, as for a channel. */
    fun read(text: String): Link? {
        val m = PLACE.find(text) ?: return null
        val rest = m.groupValues[1]
        val asked = rest.substringAfter('?', "").substringBefore('#').split('&').associate { it.substringBefore('=') to it.substringAfter('=', "") }
        val id = when {
            m.value.startsWith("youtu.be", ignoreCase = true) -> rest.substringBefore('?').substringBefore('/').substringBefore('#')
            rest.substringBefore('?').trimEnd('/') == "watch" -> asked["v"] ?: ""
            else -> PATH.matchEntire(rest)?.groupValues?.get(1) ?: ""
        }
        if (!valid(id)) return null
        val at = TIME.matchEntire(asked["t"] ?: asked["start"] ?: "")?.groupValues?.drop(1)?.map { it.toIntOrNull() ?: 0 }?.let { (h, min, s) -> h * 3600 + min * 60 + s } ?: 0
        return Link(id, at)
    }
    /** Where to open a video outside the app. */
    fun watch(video: String, at: Float = 0f) = "https://www.youtube.com/watch?v=$video" + if (at >= 1) "&t=${at.toInt()}s" else ""

    /**
     * The page around the player, for a phone's own browser view. The player is left as YouTube makes it, apart from settings YouTube documents. The page is told what to do with
     * [play], [REST] and the like, and is asked how things stand with [ASK]; it has no way to call the app. [lang] is the language of the player's own buttons, if not the phone's.
     */
    fun page(video: String, at: Int = 0, lang: String = ""): String {
        require(valid(video) && at >= 0 && lang.all { it in 'a'..'z' })
        val src = "https://www.youtube-nocookie.com/embed/$video?enablejsapi=1&playsinline=1&fs=0&rel=0&origin=" + APP.replace(":", "%3A").replace("/", "%2F") + (if (at > 0) "&start=$at" else "") + (if (lang.isNotEmpty()) "&hl=$lang" else "")
        return """<!DOCTYPE html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="referrer" content="strict-origin-when-cross-origin">
<style>html,body{margin:0;height:100%;background:#000;overflow:hidden}iframe{display:block;width:100%;height:100%;border:0}</style></head><body>
<iframe id="player" src="${src.replace("&", "&amp;")}" allow="autoplay; encrypted-media" referrerpolicy="strict-origin-when-cross-origin"></iframe>
<script>
var p,ready=0,problem=0,end=0,late=setTimeout(function(){if(!ready&&!problem)problem=-1},20000)
function onYouTubeIframeAPIReady(){p=new YT.Player('player',{events:{onReady:function(){ready=1;if(problem==-1)problem=0;clearTimeout(late)},onError:function(e){problem=e.data}}})}
function play(a,b){if(ready){end=b;p.seekTo(a,true);p.playVideo()}}
function go(){if(ready){end=0;p.playVideo()}}
function rest(){if(ready)p.pauseVideo()}
function tell(){return ready?[1,p.getPlayerState(),p.getCurrentTime()||0,p.getDuration()||0,problem].join():[0,-1,0,0,problem].join()}
setInterval(function(){if(!ready||!end)return;var t=p.getCurrentTime();if(t>=end&&p.getPlayerState()==1){end=0;p.pauseVideo()}},100)
</script><script src="https://www.youtube.com/iframe_api" onerror="problem=-1"></script></body></html>"""
    }
    const val ASK = "tell()"
    const val REST = "rest()"
    const val GO = "go()"
    /** What the page would answer to [ASK] if the player broke, for a phone whose browser view is gone. */
    const val FAILED = "0,-1,0,0,5"
    /** Plays from [from] and stops at [to]. */
    fun play(from: Float, to: Float) = "play(${plain(from)},${plain(to)})"

    /** What the page answered to [ASK], or null if that makes no sense. */
    fun told(answer: String?): Told? {
        val p = answer?.trim('"')?.split(',')?.map { it.toFloatOrNull()?.takeIf { n -> n.isFinite() } ?: return null } ?: return null
        if (p.size != 5) return null
        return Told(p[0] == 1f, p[1] == 1f || p[1] == 3f, p[2].coerceAtLeast(0f), p[3].coerceAtLeast(0f), p[4].toInt())
    }
    /** [playing] counts a pause to load. [problem] is YouTube's number for it, -1 if YouTube couldn't be reached, or 0. */
    data class Told(val ready: Boolean, val playing: Boolean, val at: Float, val length: Float, val problem: Int)
    /** What to say about a [problem], as a text from urdu.txt. */
    fun problem(n: Int) = when (n) {
        0 -> null
        -1 -> "YouTube didn't answer. Check the connection, then try again."
        // YouTube also says 150 of a video that isn't there.
        100, 101, 150 -> "YouTube won't play this video here. It may have been taken down, or its owner may not allow it in other apps."
        else -> "YouTube couldn't play this video here."
    }

    internal fun tenths(t: Float) = (t * 10).roundToInt()
    private fun plain(t: Float) = tenths(t).let { "${it / 10}.${it % 10}" }
}

/**
 * A stretch of a YouTube [video] that the learner marked and kept, in seconds from its start. [title] is the show's, or the learner's own. [ask] is a question to themselves, shown before the
 * clip comes back, and [note] what was said in it, shown after. Both are their own words and may be blank. The clip itself stays on YouTube.
 */
data class Scene(val video: String, val from: Float, val to: Float, val title: String, val day: Long, val ask: String = "", val note: String = "") {
    val id get() = "v-$video-${YouTube.tenths(from)}-${YouTube.tenths(to)}"
    /** Its key among the cards. */
    val card get() = "$id:${Mode.SCENE.tag}"
    val phrase get() = Phrase(id, "", Line("", "", "", title))
    val valid get() = YouTube.valid(video) && from >= 0 && to - from >= SHORTEST && to < 100_000
    companion object { const val SHORTEST = 1f }
}

/** One timestamped line from a video transcript, in seconds from the video's start. */
data class VideoLine(val from: Float, val to: Float, val line: Line)

/** Kind of tricky spot worth calling out in a video study guide. */
enum class SpotKind(val tag: String, val label: String) {
    FAST("fast", "Fast speech"),
    IDIOM("idiom", "Idiom"),
    REGISTER("register", "Register"),
    GRAMMAR("grammar", "Grammar"),
    LOCAL("local", "Local speech"),
    NOTE("note", "Watch out");

    companion object {
        fun of(tag: String): SpotKind? = entries.find { it.tag == tag.lowercase() }
    }
}

/** A notable stretch of a video with its category, scripts, and optional learner note. */
data class VideoSpot(val from: Float, val to: Float, val kind: SpotKind, val line: Line)

/**
 * Study guide and questions about a stretch of a video, written or reviewed by someone who watched it. In video-questions.txt:
 *
 *     # id | link | start | end | title | who watched it, and when
 *     ? question in Urdu | Devanagari | roman | English
 *     + the right answer, in the same four
 *     - a wrong one
 *     = from | to | Urdu | Devanagari | roman | English
 *     * Urdu | Devanagari | roman | English [| note]
 *     @ from | to | kind | Urdu | Devanagari | roman | English | note
 *
 * Start and end are minutes and seconds, such as 1:05 or 1:05.5.
 */
data class Quiz(
    val id: String,
    val video: String,
    val from: Float,
    val to: Float,
    val title: String,
    val watched: String,
    val questions: List<Item>,
    val lines: List<VideoLine> = emptyList(),
    val words: List<Line> = emptyList(),
    val tricky: List<VideoSpot> = emptyList(),
) {
    /** The first option is always the right one; the screens shuffle. */
    data class Item(val line: Line, val options: List<Line>)

    companion object {
        /** Reads the file, and says which entry is wrong if one is. */
        fun read(text: String): List<Quiz> {
            val out = mutableListOf<Quiz>()
            text.split(Regex("\n(?=#)")).filter { it.isNotBlank() }.forEach { block ->
                val rows = block.lines().filter { it.isNotBlank() }
                val h = cells(rows[0]); val id = h[0]
                require(rows[0][0] == '#' && h.size == 6 && h.all { it.isNotEmpty() }) { "$id: id | link | start | end | title | who watched it" }
                val video = requireNotNull(YouTube.read(h[1])) { "$id: not a link to a video on YouTube" }.video
                val from = seconds(h[2]); val to = seconds(h[3])
                require(from != null && to != null && to - from >= Scene.SHORTEST) { "$id: the times" }
                val questions = mutableListOf<Item>()
                val transcript = mutableListOf<VideoLine>()
                val keyWords = mutableListOf<Line>()
                val spots = mutableListOf<VideoSpot>()
                var line: Line? = null; val right = mutableListOf<Line>(); val wrong = mutableListOf<Line>()
                fun flush() {
                    line?.let { require(right.size == 1 && wrong.isNotEmpty()) { "$id: one right answer, and at least one wrong one" }; questions += Item(it, right + wrong) }
                    line = null; right.clear(); wrong.clear()
                }
                rows.drop(1).forEach { r ->
                    val c = cells(r)
                    when (r[0]) {
                        '?' -> {
                            require(c.size == 4 && c.all { it.isNotEmpty() }) { "$id: four texts in \"$r\"" }
                            flush()
                            line = Line(c[0], c[1], c[2], c[3])
                        }
                        '+' -> {
                            require(c.size == 4 && c.all { it.isNotEmpty() }) { "$id: four texts in \"$r\"" }
                            right += Line(c[0], c[1], c[2], c[3])
                        }
                        '-' -> {
                            require(c.size == 4 && c.all { it.isNotEmpty() }) { "$id: four texts in \"$r\"" }
                            wrong += Line(c[0], c[1], c[2], c[3])
                        }
                        '=' -> {
                            flush()
                            require(c.size == 6 && c.all { it.isNotEmpty() }) { "$id: six cells in \"$r\"" }
                            val s = seconds(c[0]); val e = seconds(c[1])
                            require(s != null && e != null && e > s) { "$id: transcript times in \"$r\"" }
                            transcript += VideoLine(s, e, Line(c[2], c[3], c[4], c[5]))
                        }
                        '*' -> {
                            flush()
                            require(c.size in 4..5 && c.take(4).all { it.isNotEmpty() }) { "$id: four or five cells in \"$r\"" }
                            keyWords += Line(c[0], c[1], c[2], c[3], c.getOrElse(4) { "" })
                        }
                        '@' -> {
                            flush()
                            require(c.size == 8 && c.take(7).all { it.isNotEmpty() }) { "$id: eight cells in \"$r\"" }
                            val s = seconds(c[0]); val e = seconds(c[1])
                            require(s != null && e != null && e > s) { "$id: spot times in \"$r\"" }
                            val kind = requireNotNull(SpotKind.of(c[2])) { "$id: unknown spot kind \"${c[2]}\"" }
                            spots += VideoSpot(s, e, kind, Line(c[3], c[4], c[5], c[6], c[7]))
                        }
                        else -> throw IllegalArgumentException("$id: \"$r\"")
                    }
                }
                flush()
                require((questions.isNotEmpty() || transcript.isNotEmpty() || keyWords.isNotEmpty() || spots.isNotEmpty()) && out.none { it.id == id }) { "$id: no study items, or twice the same id" }
                out += Quiz(id, video, from, to, h[4], h[5], questions, transcript, keyWords, spots)
            }
            return out
        }
        internal fun cells(l: String) = l.drop(1).split("|").map { it.trim() }
        internal fun seconds(t: String): Float? = Regex("(\\d+):([0-5]\\d(?:\\.\\d)?)").matchEntire(t)?.let { it.groupValues[1].toInt() * 60 + it.groupValues[2].toFloat() }
    }
}

/** What a listener does while the other person talks. */
enum class CueKind(val tag: String, val label: String) {
    NOD("nod", "A nod"),
    GAZE("gaze", "Eyes and posture"),
    WORD("word", "A small word");

    companion object {
        fun of(tag: String): CueKind? = entries.find { it.tag == tag.lowercase() }
    }
}

/** One thing the listener does between [from] and [to] seconds of the video, described in [line]. */
data class ListenerCue(val from: Float, val to: Float, val kind: CueKind, val line: Line)

/** A stretch of a video of two people talking, watched by [watched], with the [cues] of the listening in it and a [giveBack] to practise. */
data class ListenerClip(val id: String, val video: String, val from: Float, val to: Float, val title: String, val watched: String, val cues: List<ListenerCue>, val giveBack: Line)

/**
 * Two-person video moments where one person listens, signed by someone who watched them with the sound on. In listener_cues.txt, empty until somebody has:
 *
 *     # id | link | start | end | title | name, YYYY-MM-DD
 *     @ from | to | kind | Urdu | Devanagari | roman | English
 *     ? Urdu | Devanagari | roman | English
 *
 * The kind is nod, gaze or word. Start and end are minutes and seconds, such as 1:05 or 1:05.5. The ? line is the one give-back to practise.
 */
object ListenerCues {
    private val SIGNED = Regex(".+, \\d{4}-\\d{2}-\\d{2}")

    fun read(text: String): List<ListenerClip> {
        val out = mutableListOf<ListenerClip>()
        text.split(Regex("\n(?=#)")).filter { it.isNotBlank() }.forEach { block ->
            val rows = block.lines().filter { it.isNotBlank() }
            val h = Quiz.cells(rows[0]); val id = h[0]
            require(rows[0][0] == '#' && h.size == 6 && h.all { it.isNotEmpty() }) { "$id: id | link | start | end | title | who watched it, and when" }
            require(SIGNED.matches(h[5])) { "$id: signed with a name and a date, as name, YYYY-MM-DD" }
            val video = requireNotNull(YouTube.read(h[1])) { "$id: not a link to a video on YouTube" }.video
            val from = Quiz.seconds(h[2]); val to = Quiz.seconds(h[3])
            require(from != null && to != null && to - from >= Scene.SHORTEST) { "$id: the times" }
            val cues = mutableListOf<ListenerCue>(); val back = mutableListOf<Line>()
            rows.drop(1).forEach { r ->
                val c = Quiz.cells(r)
                when (r[0]) {
                    '@' -> {
                        require(c.size == 7 && c.all { it.isNotEmpty() }) { "$id: seven cells in \"$r\"" }
                        val s = Quiz.seconds(c[0]); val e = Quiz.seconds(c[1])
                        require(s != null && e != null && e > s && s >= from && e <= to) { "$id: cue times inside the clip in \"$r\"" }
                        cues += ListenerCue(s, e, requireNotNull(CueKind.of(c[2])) { "$id: unknown cue kind \"${c[2]}\"" }, Line(c[3], c[4], c[5], c[6]))
                    }
                    '?' -> {
                        require(c.size == 4 && c.all { it.isNotEmpty() }) { "$id: four texts in \"$r\"" }
                        back += Line(c[0], c[1], c[2], c[3])
                    }
                    else -> throw IllegalArgumentException("$id: \"$r\"")
                }
            }
            require(cues.isNotEmpty() && back.size == 1 && out.none { it.id == id }) { "$id: at least one cue, one give-back, and no other block with this id" }
            out += ListenerClip(id, video, from, to, h[4], h[5], cues.sortedBy { it.from }, back.single())
        }
        return out
    }
}
