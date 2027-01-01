package app.guftagu

import kotlin.test.*

class GuideStoriesTest {
    private val store = Store(null, { 100L }) {}
    private fun story(n: Int, guide: Boolean?) = PrivateStory("private_$n", "Story $n", "Dadi", StorySource.NURTURER, "/tmp/$n.m4a", seconds = 40f, createdAt = n.toLong(), segments = emptyList(),
        sketch = guide?.let { SketchData(strokes = listOf(SketchStroke(points = listOf(SketchPoint(.1f, .2f)))), byGuide = it) })

    @Test fun whoseDrawingItIsGoesAlongWithIt() {
        val s = story(1, true); assertTrue(PrivateStory.decode(PrivateStory.encode(s))!!.sketch!!.byGuide)
        assertEquals(s.sketch, SketchData.decode(SketchData.encode(s.sketch!!)), "as it is sent from phone to phone")
        assertFalse("byGuide" in SketchData.encode(story(1, false).sketch!!)); assertFalse(SketchData.decode("""{"mode":"live"}""")!!.byGuide, "what older versions drew")
    }

    @Test fun onlyTheGuidesOwnDrawnStoriesAreToldBack() {
        val all = listOf(story(1, true), story(2, false), story(3, null), story(4, true), story(5, true))
        assertEquals(listOf(5, 4, 1), GuideStories.all(all, store).map { it.createdAt.toInt() })
        store.finish(GuideStories.key("private_5")); assertEquals(listOf(4, 1, 5), GuideStories.all(all, store).map { it.createdAt.toInt() }, "what waits comes first")
        assertEquals("private_1", GuideStories.of(GuideStories.key("private_1"), all)?.id)
        for (other in listOf(null, "", "tell-day", "past:x", GuideStories.key("private_2"), GuideStories.key("private_9"))) assertNull(GuideStories.of(other, all), "$other")
    }

    @Test fun tellingItBackFinishesIt() {
        val step = Road.ALL.single { it.entry == "P2-13" }; val p = GuideStories.prompt("private_1")
        fun count() = step.count(Tally(Content { testFiles.getValue(it) }, emptyList(), store))
        assertEquals(p, GuideStories.asked(p.id)); assertNull(GuideStories.asked("tell-day")); assertEquals(0, count())
        store.tell(Telling(1, 100, 30f, round = p.id)); assertTrue(GuideStories.done("private_1", store)); assertEquals(1, count())
        store.tell(Telling(2, 101, 30f, first = 1, round = p.id)); assertEquals(1, count(), "the same story again"); assertEquals(2, GuideStories.last(store.told.values, "private_1")?.id)
        store.untell(1); store.untell(2); assertTrue(GuideStories.done("private_1", store), "deleting the recording doesn't undo it")
    }
}
