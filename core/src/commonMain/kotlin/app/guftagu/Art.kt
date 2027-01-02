package app.guftagu

/** A filled path, or a line of [width] along it if that isn't 0. */
data class ArtShape(val color: Long, val width: Float, val path: String)
/** A drawing 120 wide and 80 high, on [back]. */
data class ArtPicture(val back: Long, val shapes: List<ArtShape>) {
    fun svg(): String {
        fun hex(c: Long) = "#" + (c and 0xFFFFFF).toString(16).padStart(6, '0')
        return """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 120 80"><path fill="${hex(back)}" d="M0 0h120v80H0z"/>""" + shapes.joinToString("") { s ->
            if (s.width == 0f) """<path fill="${hex(s.color)}" d="${s.path}"/>""" else """<path fill="none" stroke="${hex(s.color)}" stroke-width="${ArtPath.n(s.width)}" stroke-linecap="round" stroke-linejoin="round" d="${s.path}"/>""" } + "</svg>"
    }
}

/** The app's own drawings by name: from art.txt, which tools/art/draw.py writes, and from drawings.txt, which is written by hand. */
class Art(vararg texts: String) {
    val drawings = Drawings(*texts)
    val pictures: Map<String, ArtPicture> = drawings.pictures

    companion object {
        const val WIDTH = 120f; const val HEIGHT = 80f

        /** Which drawing stands for what in the Library, as "kind:id". Themes have drawings of their own names. */
        private val FOR = mapOf(
            "talk:mehmaan" to "welcome", "talk:bazaar" to "bazaar", "talk:doctor" to "health", "talk:train" to "farewell", "talk:makaan" to "home", "talk:dost" to "friends", "talk:rukhsat" to "leaving",
            "talk:upi_shop" to "bazaar", "talk:cab_delivery" to "taxi", "talk:office_flat" to "friends",
            "talk:karachi_chai" to "chai", "talk:lahore_riksha" to "taxi", "talk:mausam" to "rain",
            "talk:ikhtilaf" to "opinion", "talk:darkhwast" to "language",
            "talk:chai_shop" to "chai", "talk:parichay" to "welcome", "talk:tyohar" to "leaving",
            "story:nawab" to "farewell", "story:barish" to "rain", "story:chaay" to "chai", "story:bhool" to "city", "story:khat" to "letter", "story:zaban" to "language",
            "story:banaras" to "nature", "story:patr" to "letter", "story:birbal" to "food",
            "story:br_hare" to "nature", "story:br_wolf" to "nature", "story:br_lion" to "friends", "story:br_fox" to "food",
            "story:br_crow" to "rain", "story:br_bears" to "home", "story:br_ant" to "food", "story:br_cinder" to "stories",
            "deck:survival" to "welcome", "deck:tehzeeb" to "welcome", "deck:connect" to "talks", "deck:grammar" to "words", "deck:idioms" to "phrases", "deck:opinion" to "opinion", "deck:feelings" to "friends", "deck:shehar" to "taxi", "deck:register" to "language", "deck:poetry" to "poetry",
            "deck:shishtachar" to "welcome", "deck:hindi_register" to "language", "deck:dohe" to "poetry",
            "deck:daily" to "home", "deck:kitchen" to "food", "deck:shopping" to "bazaar", "deck:travel" to "taxi", "deck:health_care" to "health",
            "deck:work_tech" to "calls", "deck:storytelling" to "stories", "deck:verbs_flow" to "words", "deck:fillers" to "talks",
            "deck:family_life" to "friends", "deck:society" to "opinion", "deck:pak_daily" to "chai", "deck:hindi_daily" to "nature",
            "show:storyjam" to "stories", "show:qissa" to "city", "show:taxi" to "taxi", "show:hyderabadi" to "talks", "show:qalai" to "chai", "show:jyoti" to "home", "show:nawab" to "welcome", "show:urdunama" to "poetry", "show:duniya" to "voices", "show:vivechana" to "speaking",
            "show:urdubagh" to "letter", "show:humtv" to "friends", "show:karachi" to "other", "show:teacher" to "words", "show:lyricist" to "language", "show:shabana" to "opinion",
            "show:dinbhar" to "voices", "show:puliyabaazi" to "opinion", "show:neelesh" to "stories", "show:kahanisuno" to "stories",
            "show:veena" to "words", "show:sitaar" to "words", "show:malhar" to "letter", "show:khayal" to "letter",
            "show:sarangi" to "words", "show:ibtedai" to "words", "show:lallantop" to "voices", "show:bbcurdu" to "voices", "show:abhivyakti" to "speaking", "show:rekhtaroom" to "poetry",
            "topic:0" to "home", "topic:1" to "friends", "topic:2" to "food", "topic:3" to "language", "topic:4" to "nature", "topic:5" to "city", "topic:6" to "stories", "topic:7" to "welcome", "topic:8" to "calls", "topic:9" to "talks", "topic:10" to "farewell", "topic:11" to "other", "topic:12" to "nature", "topic:13" to "bazaar", "topic:14" to "health",
            "make:chai" to "chai", "make:nimbu" to "food", "make:pack" to "leaving", "make:morning" to "home",
            "make:roti" to "bread", "make:table" to "plate", "make:sabzi" to "bazaar", "make:kitchen" to "pot",
        )
        /** The drawing for [item], such as "talk:doctor" or "theme:food". Something new gets the kites until it has one. */
        fun of(item: String) = if (item.startsWith("theme:")) item.substringAfter(':') else FOR[item] ?: Course.OTHER
    }
}
