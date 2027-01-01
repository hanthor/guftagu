package app.guftagu

import kotlinx.serialization.json.*

/** Identifies a piece of public content or screen that a learner can send feedback about. */
data class FeedbackTarget(
    val kind: String,
    val target: String,
    val label: String = "",
)

/** Quick-tap feedback tags shared across Android, iOS, Web, and the Cloudflare Worker. */
enum class FeedbackTag(val wire: String, val label: String) {
    WRONG_WORD("wrong_word", "Wrong word or script"),
    AUDIO("audio", "Audio or playback issue"),
    UNNATURAL("unnatural", "Unnatural Hindi or Urdu"),
    TOO_HARD("too_hard", "Too hard"),
    TOO_EASY("too_easy", "Too easy"),
    BROKEN("broken", "Something's broken"),
    LIKE("like", "Really helpful"),
    IDEA("idea", "Suggestion"),
}

/** Validated voluntary content feedback note (tags + optional free-form text). */
data class FeedbackNote(
    val kind: String,
    val target: String,
    val tags: List<String>,
    val note: String,
    val phase: Int? = null,
    val spectrum: Int? = null,
    val app: String? = null,
    val surface: String? = null,
) {
    fun toJsonObject(): JsonObject = buildJsonObject {
        put("kind", kind)
        put("target", target)
        put("tags", JsonArray(tags.map(::JsonPrimitive)))
        put("note", note)
        phase?.let { put("phase", it) }
        spectrum?.let { put("spectrum", it) }
        app?.let { put("app", it) }
        surface?.let { put("surface", it) }
    }

    companion object {
        const val MAX_NOTE = 1000
        const val MAX_TAGS = 4
        private const val MAX_TARGET = 120

        val VALID_KINDS = setOf(
            "clip", "book", "story", "talk", "deck", "phrase", "watch", "show",
            "lesson", "make", "round", "strip", "together", "word", "topic", "page", "app",
        )
        val VALID_TAGS = FeedbackTag.entries.map { it.wire }.toSet()
        private val VALID_APPS = setOf("en", "hi", "ur")
        private val VALID_SURFACES = setOf("android", "ios", "web")
        private val PRIVATE_ROUTES = setOf(
            "nurturer", "pair", "paired", "studio", "recordings", "tell", "told", "life",
            "ask", "asking", "lifetalk", AskMore.PAGE, AskMore.ONE, Discussions.PAGE, Discussions.ONE, "video", "videos", "scene", "tell-prompt",
            LifeLists.PAGE, LifeLists.ONE, Events.STEP, Swaps.ONE, Lists.PAGE, News.PAGE, Behind.PAGE, Behind.ASK, Weeks.PAGE, Weeks.TELL, Sentences.PAGE, Tales.PAGE, Tales.ONE, Tales.STRETCH_PAGE, SmallTalk.PAGE, Meeting.PAGE, Meeting.ONE, Week.PAGE, Week.ONE, Week.ROOM, PassOn.PAGE, Writing.PAGE, Writing.ONE, Groups.PAGE, Groups.ONE, Shared.PAGE, Shared.ALBUM, Shared.HEAR, Noticing.PAGE, Noticing.ASK, Retellings.PAGE, Retellings.TELL, GuideStories.PAGE, GuideStories.TELL, ToFriend.PAGE, TenSteps.PAGE, TenSteps.SPEAK, TenSteps.REPLY, LookBack.PAGE, LookBack.MINUTES,
        )

        /** Personal recordings, nurturer pairing, and user-private notes never allow remote feedback. */
        fun isPrivateTarget(kind: String, target: String): Boolean {
            val lowKind = kind.lowercase()
            val lowTarget = target.lowercase()
            if (lowKind in PRIVATE_ROUTES) return true
            return "private_" in lowTarget
        }

        /** Maps an active navigation route (and bottom tab index) to a public [FeedbackTarget], or null for private screens. */
        fun targetForRoute(route: String, tab: Int = 0): FeedbackTarget? {
            if (route.isEmpty()) {
                val home = when (tab) {
                    0 -> "today"
                    1 -> "library"
                    2 -> "practise"
                    else -> "progress"
                }
                return FeedbackTarget("app", home)
            }
            val head = route.substringBefore(':')
            val arg = route.substringAfter(':', "")
            if (head in PRIVATE_ROUTES) return null
            return when (head) {
                "clip" -> if (arg.isBlank() || isPrivateClipId(arg)) null else FeedbackTarget("clip", arg)
                "book", "story", "talk", "deck", "watch", "show", "round", "word", "topic" ->
                    FeedbackTarget(head, arg.ifBlank { head })
                "phrases" -> FeedbackTarget("deck", arg.ifBlank { "phrases" })
                "deva", "script", "letters", "lines" ->
                    FeedbackTarget("lesson", if (arg.isBlank()) head else "$head:$arg")
                "chai", "make" -> FeedbackTarget("make", arg.ifBlank { "chai" })
                "strip" -> FeedbackTarget("strip", arg.ifBlank { "strip" })
                "strips" -> FeedbackTarget("strip", "list")
                Unseen.KIND, Unseen.FIRST -> FeedbackTarget("page", if (arg.isBlank()) Unseen.KIND else "${Unseen.KIND}:$arg")
                Plots.KIND -> FeedbackTarget("page", "${Plots.KIND}:${arg.substringBefore(':')}")
                "together" -> FeedbackTarget("together", arg.ifBlank { "point" })
                "review" -> FeedbackTarget("phrase", "review")
                "unit" -> FeedbackTarget("topic", arg.ifBlank { "unit" })
                "form", "act", Reads.PAGE -> FeedbackTarget("page", if (arg.isBlank()) head else "$head:$arg")
                else -> FeedbackTarget("page", head.take(40))
            }?.takeIf { !isPrivateTarget(it.kind, it.target) }
        }

        /** Validates and normalizes a feedback submission; returns null if empty, malformed, or private. */
        fun sanitize(
            kind: String,
            target: String,
            tags: List<String>,
            note: String,
            phase: Int? = null,
            spectrum: Int? = null,
            app: String? = null,
            surface: String? = null,
        ): FeedbackNote? {
            val cleanKind = kind.trim().lowercase()
            if (cleanKind !in VALID_KINDS) return null
            val cleanTarget = target.filter { it.code >= 0x20 }.trim().take(MAX_TARGET)
            if (cleanTarget.isEmpty() || isPrivateTarget(cleanKind, cleanTarget)) return null
            val cleanTags = tags.filter { it in VALID_TAGS }.distinct().take(MAX_TAGS)
            val cleanNote = note.trim()
            if (cleanNote.length > MAX_NOTE) return null
            if (cleanTags.isEmpty() && cleanNote.isEmpty()) return null
            val cleanPhase = phase?.takeIf { it in 1..6 }
            val cleanSpectrum = spectrum?.takeIf { it in 0..4 }
            val cleanApp = app?.takeIf { it in VALID_APPS }
            val cleanSurface = surface?.takeIf { it in VALID_SURFACES }
            return FeedbackNote(cleanKind, cleanTarget, cleanTags, cleanNote, cleanPhase, cleanSpectrum, cleanApp, cleanSurface)
        }
    }
}
