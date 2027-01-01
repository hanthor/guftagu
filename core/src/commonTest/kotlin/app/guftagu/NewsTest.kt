package app.guftagu

import kotlin.test.*

/** Following one story in the news for several days. */
class NewsTest {
    private var today = 100L
    private var saved = ""
    private val store = Store(null, { today }) { saved = it }
    private fun begin(name: String = "The flood", topic: String = "weather", at: Long = 1L) = News.new(name, topic, at, store.news.values)!!.also(store::news).id
    private fun story(id: String) = store.news.getValue(id)

    @Test fun thereIsNewsToHearAndToReadInHindiAndInUrdu() {
        for (urdu in listOf(false, true)) for (hear in listOf(false, true)) assertTrue(News.sources.any { it.urdu == urdu && it.hear == hear }, "$urdu $hear")
        assertEquals(News.sources.size, News.sources.map { it.id }.toSet().size); assertEquals(News.sources.size, News.sources.map { it.url }.toSet().size)
        for (s in News.sources) { assertTrue(s.url.startsWith("https://"), s.id); whole(s.name, s.id); whole(s.about, s.id) }
        assertEquals(listOf("In Urdu", "In Hindi"), News.shelves(Settings(spectrum = 4)).map { it.first }); assertEquals(listOf("In Hindi", "In Urdu"), News.shelves(Settings(spectrum = 1)).map { it.first })
    }

    @Test fun everyDayHasThreeThingsToDo() {
        val all = NewsDay.entries.flatMap { d -> News.tasks(d).also { assertEquals(3, it.size, d.wire) } }
        assertEquals(all.size, all.map { it.todo.en }.toSet().size); assertEquals(all.size, all.map { it.say.en }.toSet().size)
        for (l in all.flatMap { listOf(it.todo, it.say) }) { whole(l, l.en); assertTrue(l.ur.last() in "۔؟!" && l.hi.last() in "।?!" && l.ro.last() in ".?!" && l.en.last() in ".?!", l.en) }
    }

    @Test fun everySortOfStoryHasItsWords() {
        assertTrue(News.topics.size >= 6); assertNull(News.topic(""))
        for (t in News.topics) {
            whole(t.label, t.id); assertTrue(t.words.size >= 6, t.id); assertEquals(t.words.size, t.words.map { it.line.hi to it.line.ur }.toSet().size, t.id)
            for (w in t.words) { whole(w.line, t.id); assertTrue(w.side == null || w.side == "hi" || w.side == "ur", t.id) }
        }
        assertTrue(News.topics.any { t -> t.words.any { it.side == "hi" } && t.words.any { it.side == "ur" } }, "the two kinds of news differ most in their words")
    }

    @Test fun theStepsGoOnForAsLongAsTheStoryDoes() {
        assertEquals(listOf(NewsDay.MEET, NewsDay.NEW, NewsDay.OTHER, NewsDay.GUESS, NewsDay.VIEWS, NewsDay.GUESS, NewsDay.VIEWS), (0..6).map(News::plan))
        val id = begin(); assertFalse(News.rests(story(id), today))
        News.follow(store, id, "jang", " barish ; selaab "); assertTrue(News.rests(story(id), today)); assertEquals(listOf(Followed(100, "jang", "barish ; selaab")), story(id).days)
        News.follow(store, id, "", "and again"); assertEquals(listOf(Followed(100, "jang", "barish ; selaab\nand again")), story(id).days, "one day counts once")
        today = 101; assertFalse(News.rests(story(id), today)); News.follow(store, id, "", ""); assertFalse(News.key(id) in store.finished)
        today = 105; News.follow(store, id, "un_ur", ""); assertTrue(News.enough(story(id))); assertTrue(News.key(id) in store.finished, "the days needn't be one after the other")
        News.follow(store, "gone", "", "")
    }

    @Test fun anotherPlaceIsOfferedOnTheDayThatAsksForOne() {
        val set = Settings(spectrum = 1); val all = News.shelves(set).flatMap { it.second }.map { it.id }; val s = NewsStory("1", "x", "", 1)
        assertEquals(all, News.suggest(s, set).map { it.id })
        val one = s.copy(days = listOf(Followed(1, all[2]))); assertEquals(all[2], News.suggest(one, set).first().id, "where they heard it last")
        val two = one.copy(days = one.days + Followed(2, all[0])); assertEquals(listOf(all[1], all[3]), News.suggest(two, set).take(2).map { it.id }); assertEquals(all.toSet(), News.suggest(two, set).map { it.id }.toSet())
    }

    @Test fun whatWaitsForTodayComesFirst() {
        val a = begin("a", at = 1); val b = begin("b", at = 2); val c = begin("c", at = 3); store.news(story(c).copy(over = true)); News.follow(store, a, "", "")
        fun order() = News.order(store.news.values, today).map { it.id }
        assertEquals(listOf(b, a, c), order()); today = 101; assertEquals(listOf(b, a, c), order(), "what was only begun leads"); News.follow(store, b, "", ""); assertEquals(listOf(a, b, c), order())
    }

    @Test fun aGuideTellsTheSameStory() {
        val id = begin(" The flood "); assertEquals("The flood", story(id).name); assertNull(News.talk(story(id), store.tales.values))
        val t = News.talk(story(id), store, 9L)!!; assertEquals(TaleKind.NEWS, t.kind); assertEquals("The flood", t.text); assertEquals(t, News.talk(story(id), store, 10L), "the same one the next day"); assertEquals(1, store.tales.size)
    }

    @Test fun theStoriesAreKeptInABackup() {
        assertNull(News.new("  ", "weather", 1, emptyList())); store.finish("clip:x"); assertFalse("\"news\"" in saved)
        val a = begin("سیلاب \"دو\""); val b = begin("match", "", 1L); assertNotEquals(a, b, "begun in one moment, and still apart")
        News.follow(store, a, "jang", "پانی\nشہر"); store.news(story(b).copy(over = true))
        val again = Store(saved, { today }) {}; assertEquals(store.news.toMap(), again.news.toMap())
        again.unfollow(a); assertEquals(setOf(b), again.news.keys.toSet()); assertEquals(2, store.news.size)
    }

    private fun whole(l: Line, where: String) { listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), where) }; assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi), "$where: ${l.ur} ${l.hi}") }
}
