package app.guftagu

import kotlin.test.*

class VideosTest {
    private val content = Content { testFiles.getValue(it) }
    private var day = 100L
    private fun store(saved: String? = null) = Store(saved, { day }) {}
    private val v = "abcDEF123_-"

    @Test fun findsTheVideoInALink() {
        fun id(t: String) = YouTube.read(t)?.video
        for (l in listOf("https://www.youtube.com/watch?v=$v", "http://m.youtube.com/watch?app=desktop&v=$v&list=PL1", "youtube.com/watch/?v=$v", "https://youtu.be/$v?si=xYz", "https://youtu.be/$v", "https://WWW.YouTube.com/shorts/$v?feature=share",
            "https://www.youtube.com/live/$v", "https://www.youtube-nocookie.com/embed/$v?start=3", "Dekhiye: https://youtu.be/$v\nbahut achha", "https://music.youtube.com/watch?v=$v#x")) assertEquals(v, id(l), l)
        for (l in listOf("", "salaam", v, "https://www.youtube.com/@HUMTV", "https://www.youtube.com/watch?v=short", "https://www.youtube.com/watch?v=$v'\"", "https://www.youtube.com/playlist?list=PL12345678901", "https://vimeo.com/$v", "https://youtu.be/${v}x")) assertNull(id(l), l)
        for ((t, s) in listOf("t=83" to 83, "t=83s" to 83, "t=1m23s" to 83, "t=1h2m3s" to 3723, "t=2m" to 120, "start=7" to 7, "t=soon" to 0, "t=-5" to 0)) assertEquals(s, YouTube.read("https://youtu.be/$v?$t")!!.at, t)
        assertEquals("https://www.youtube.com/watch?v=$v&t=83s", YouTube.watch(v, 83.4f)); assertEquals("https://www.youtube.com/watch?v=$v", YouTube.watch(v))
        assertEquals(setOf("qissa", "taxi", "hyderabadi", "qalai", "jyoti", "nawab"), content.shows.filter { it.video != null }.map { it.id }.toSet())
    }

    @Test fun thePageHoldsOnlyTheirPlayer() {
        val p = YouTube.page(v, 30, "hi")
        assertTrue("https://www.youtube-nocookie.com/embed/$v?enablejsapi=1" in p); assertTrue("&amp;start=30&amp;hl=hi\"" in p); assertTrue("autoplay=1" !in p)
        assertEquals(setOf("www.youtube-nocookie.com", "www.youtube.com"), Regex("https://([^/\"]+)").findAll(p).map { it.groupValues[1] }.toSet())
        for (bad in listOf("", "\"><script>x", "abc", "$v\n")) assertFails { YouTube.page(bad) }
        assertFails { YouTube.page(v, lang = "a\"") }
        assertEquals("play(9.0,12.5)", YouTube.play(9f, 12.46f)); assertEquals("play(0.0,1.0)", YouTube.play(0f, 1f))
        assertEquals(YouTube.Told(true, true, 12.5f, 299f, 0), YouTube.told("\"1,1,12.5,299,0\"")); assertFalse(YouTube.told("1,2,3,4,0")!!.playing)
        for (bad in listOf(null, "null", "", "\"\"", "1,1", "1,1,NaN,3,0", "a,b,c,d,e", "1,1,1,1,1,1")) assertNull(YouTube.told(bad), "$bad")
        assertNull(YouTube.problem(0)); val words = Words(testFiles.getValue("urdu.txt"))
        for (n in listOf(-1, 2, 5, 100, 101, 150, 153)) assertTrue(YouTube.problem(n)!! in words, "$n")
    }

    @Test fun aBrokenPlayerSaysSo() {
        val told = YouTube.told(YouTube.FAILED)!!; assertFalse(told.ready); assertFalse(told.playing)
        assertTrue(YouTube.problem(told.problem)!! in Words(testFiles.getValue("urdu.txt")))
    }

    @Test fun aKeptClipComesBackLikeAKeptWord() {
        val s = store(); fun q() = Queue.build(content, s.memory, emptySet(), s.log().fresh, 8, day, kept = s.kept, scenes = s.scenes)
        val c = Scene(v, 12.34f, 19f, " A film ", day, " kaun? ", " woh ghar gaya "); s.keep(c)
        assertEquals(listOf(Scene(v, 12.34f, 19f, "A film", day, "kaun?", "woh ghar gaya")), s.scenes.values.toList())
        s.keep(c.copy(to = 12.5f)); s.keep(c.copy(video = "no")); assertEquals(1, s.scenes.size, "too short, or no video")
        assertTrue(q().none { it.mode == Mode.SCENE }, "not on the day itself"); day++
        val card = q().single { it.mode == Mode.SCENE }; assertTrue(card.isNew); assertEquals(8, q().size)
        assertTrue(PhraseCards.all(content, s).any { it.mode == Mode.SCENE }); assertTrue(PhraseCards.waiting(content, s).none { it.mode == Mode.SCENE }, "a notification can't play it")
        s.grade(card, Grade.GOOD); assertEquals(1, s.log().fresh); assertTrue(q().none { it.mode == Mode.SCENE })
        day = s.memory.getValue(c.card).due; assertFalse(q().single { it.mode == Mode.SCENE }.isNew)
        s.keep(c.copy(note = "aur kuchh", day = day)); assertEquals(100, s.scenes.getValue(c.id).day, "changing the note doesn't make it new"); assertTrue(c.card in s.memory)
        // Everything survives a backup, and an unknown card from a later version is passed over.
        val back = store(s.export()); assertEquals(s.scenes.toMap(), back.scenes.toMap()); assertEquals(s.export(), back.export())
        s.dropScene(c.id); assertTrue(s.scenes.isEmpty()); assertFalse(c.card in s.memory)
        assertTrue(Queue.build(content, back.memory, emptySet(), 0, 8, day).none { it.mode == Mode.SCENE })
    }

    @Test fun onlyRealVideosComeOutOfABackup() {
        val s = store(); s.keep(Scene(v, 1f, 5f, "x", day)); val good = s.export()
        assertTrue(store(good.replace(v, "\\\"><script>")).scenes.isEmpty()); assertTrue(store(good.replace("\"to\":5", "\"to\":0")).scenes.isEmpty())
        assertEquals(1, store(good).scenes.size)
    }

    /** Made up for this test, about no real video. */
    private val sample = """
        # sample | https://youtu.be/$v | 0:05 | 1:12.5 | A sample | Nobody, it's a test
        ? یہ کیا ہے؟ | यह क्या है? | yeh kya hai? | What is this?
        + مثال | मिसाल | misaal | An example
        - کہانی | कहानी | kahaani | A story

        ? کیوں؟ | क्यों? | kyon? | Why?
        - کھیل | खेल | khel | A game
        + جانچ | जाँच | jaanch | A test
        - خبر | ख़बर | khabar | News
        """.trimIndent()

    @Test fun questionsByPeopleWhoWatched() {
        val q = Quiz.read(sample).single()
        assertEquals(listOf("sample", v, "A sample", "Nobody, it's a test"), listOf(q.id, q.video, q.title, q.watched)); assertEquals(5f, q.from); assertEquals(72.5f, q.to)
        assertEquals(listOf("What is this?", "Why?"), q.questions.map { it.line.en }); assertEquals(listOf("A test", "A game", "News"), q.questions[1].options.map { it.en }, "the right one first")
        for ((a, b) in listOf("youtu.be/" to "vimeo.com/", "1:12.5" to "0:04", "1:12.5" to "72", "+ مثال" to "- مثال", " | A test" to "", "? کیوں" to "! کیوں", "Nobody, it's a test" to "", "- کہانی | कहानी | kahaani | A story\n" to "")) {
            assertTrue(a in sample); assertFails("$a -> $b") { Quiz.read(sample.replace(a, b)) } }
        assertFails { Quiz.read(sample + "\n" + sample) }; assertTrue(Quiz.read("").isEmpty())
    }

    /** What is in the app: none until someone has watched a video. Each needs its title in both scripts, and a video the app lists. */
    @Test fun theAppsOwnQuestionsAreWhole() {
        val words = Words(testFiles.getValue("urdu.txt"))
        content.quizzes.forEach { q ->
            assertTrue(q.title in words, q.title)
            assertTrue(content.shows.any { it.video == q.video } || content.watch.any { it.video == q.video }, "${q.id}: no such show or watch video")
        }
    }

    @Test fun richVideoStudyGuideParsesTranscriptWordsAndTrickySpots() {
        val rich = """
            # guide1 | https://youtu.be/$v | 0:05 | 1:20 | Study guide | Reviewer, 2026
            ? یہ کیا ہے؟ | यह क्या है? | yeh kya hai? | What is this?
            + مثال | मिसाल | misaal | An example
            - کہانی | कहानी | kahaani | A story
            = 0:05 | 0:09.5 | نمستے دوست | नमस्ते दोस्त | namaste dost | Hello friend
            = 0:10 | 0:14 | آپ کیسے ہیں؟ | आप कैसे हैं? | aap kaise hain? | How are you?
            * مثال | मिसाल | misaal | example | common everyday noun
            * کہانی | कहानी | kahaani | story
            @ 0:10 | 0:14 | fast | آپ کیسے ہیں؟ | आप कैसे हैं? | aap kaise hain? | How are you? | spoken quickly
            @ 0:15 | 0:18 | register | آپ کا شکریہ | आपका धन्यवाद | aapka dhanyavaad | Thank you | polite form
        """.trimIndent()
        val q = Quiz.read(rich).single()
        assertEquals(1, q.questions.size)
        assertEquals(2, q.lines.size)
        assertEquals(5f, q.lines[0].from)
        assertEquals(9.5f, q.lines[0].to)
        assertEquals(2, q.words.size)
        assertEquals("common everyday noun", q.words[0].note)
        assertEquals("", q.words[1].note)
        assertEquals(2, q.tricky.size)
        assertEquals(SpotKind.FAST, q.tricky[0].kind)
        assertEquals(SpotKind.REGISTER, q.tricky[1].kind)
        assertFails { Quiz.read(rich.replace("0:09.5", "0:04")) }
        assertFails { Quiz.read(rich.replace("| fast |", "| unknown |")) }
        assertFails { Quiz.read(rich.replace("? یہ", "! یہ")) }
    }

    /** Made up for this test, about no real video. */
    private val cued = """
        # cue1 | https://youtu.be/$v | 0:05 | 1:12.5 | Two friends | Nobody, 2027-01-02
        @ 0:10 | 0:12 | nod | سر ہلانا | सिर हिलाना | sir hilaana | A slow nod
        @ 0:20.5 | 0:22 | word | ہاں | हाँ | haan | Yes, I see
        ? ہاں، اچھا | हाँ, अच्छा | haan, achha | Yes, I see
        """.trimIndent()

    @Test fun listenerCuesAreReadOnlyWhenSigned() {
        val m = ListenerCues.read(cued).single()
        assertEquals(listOf("cue1", v, 5f, 72.5f), listOf(m.id, m.video, m.from, m.to)); assertEquals(listOf(CueKind.NOD, CueKind.WORD), m.cues.map { it.kind })
        assertEquals(20.5f, m.cues[1].from); assertEquals("haan", m.cues[1].line.roman); assertEquals("Yes, I see", m.giveBack.en)
        for ((a, b) in listOf("Nobody, 2027-01-02" to "Nobody", "Nobody, 2027-01-02" to "2027-01-02", "youtu.be/" to "vimeo.com/", "| nod |" to "| wink |", "0:10 | 0:12" to "0:02 | 0:12", "0:20.5 | 0:22" to "0:20.5 | 1:13",
            "? ہاں" to "! ہاں", "@ 0:10 | 0:12 | nod |" to "@ 0:10 | 0:12 |")) {
            assertTrue(a in cued, a); assertFails("$a -> $b") { ListenerCues.read(cued.replace(a, b)) } }
        assertFails { ListenerCues.read(cued.lines().filterNot { it.startsWith("?") }.joinToString("\n")) }
        assertFails { ListenerCues.read(cued.lines().filterNot { it.startsWith("@") }.joinToString("\n")) }
        assertFails { ListenerCues.read(cued + "\n" + cued) }; assertTrue(ListenerCues.read("").isEmpty())
    }

    @Test fun theAppsOwnListenerCuesAreWhole() {
        val words = Words(testFiles.getValue("urdu.txt"))
        content.listening.forEach { m -> assertTrue(m.title in words, m.title) }
    }
}
