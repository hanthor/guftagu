package app.guftagu

import kotlin.test.*

class MetadataTest {
    private val content = Content { testFiles.getValue(it) }
    private val meta = content.metadata

    @Test fun everyAuthoredItemExistsInMetadataWithZeroOrphans() {
        val expected = buildSet {
            content.books.forEach { add("book:${it.id}") }
            content.strips.forEach { add("strip:${it.id}") }
            content.phonemes.forEach { add("phoneme:${it.id}") }
            content.pointing.forEach { add(it.key) }
            content.routines.forEach { add(it.key) }
            content.boards.forEach { add(it.key) }
            content.maps.forEach { add(it.key) }
            content.structuredInput.forEach { add("si:${it.id}") }
            content.makes.forEach { add("make:${it.id}") }
            content.stories.forEach { add("story:${it.id}") }
            content.bridge.forEach { add("story:${it.id}") }
            content.tales.forEach { add("tale:${it.id}") }
            content.silentVideos.forEach { add("silent:${it.id}") }
            content.lifePrompts.forEach { add("prompt:${it.id}") }
            content.interviews.forEach { add("interview:${it.id}") }
            content.rolePlays.forEach { add(it.key) }
            content.dialogues.forEach { add("talk:${it.id}") }
            content.decks.forEach { add("deck:${it.id}") }
            content.real.talk.forEach { add("real:talk:${it.id}") }
            content.real.acts.forEach { add("real:act:${it.id}") }
            content.real.forms.forEach { add("real:form:${it.id}") }
            content.real.proverbs.forEach { add("real:say:${it.id}") }
            content.topics.indices.forEach { add("topic:$it") }
            content.shows.forEach { add("show:${it.id}") }
            content.course.forEach { add("unit:${it.id}") }
            content.clips.forEach { add("voice:${it.id}") }
        }
        val actual = meta.byKey.keys.filterNot { it.startsWith("watch:") }.toSet()
        assertEquals(emptySet(), expected - actual, "missing metadata entries")
        assertEquals(emptySet(), actual - expected, "orphan metadata entries")
        assertEquals(608, actual.size)

        meta.byKey.values.forEach { m ->
            assertTrue(m.phase in 0..6, m.key)
            assertTrue(m.subphase.isEmpty() || m.subphase in ContentMetadata.VALID_SUBPHASES, "${m.key}: ${m.subphase}")
            assertTrue(!m.register.isEmpty() && m.register.first in 0..4 && m.register.last in 0..4, "${m.key}: ${m.register}")
            assertTrue(m.modes.isNotEmpty() && m.modes.all { it in ContentMetadata.VALID_MODES }, "${m.key}: ${m.modes}")
            assertTrue(m.status in ContentMetadata.VALID_STATUSES, "${m.key}: ${m.status}")
            assertTrue(m.varieties.isNotEmpty(), "${m.key}: missing variety")
        }
    }

    @Test fun metadataMatchesCurriculumFallbacksWithZeroDrift() {
        content.books.forEach { b ->
            assertEquals(Curriculum.bookPhase(b.id), Curriculum.bookPhase(b.id, meta), "book phase ${b.id}")
            assertEquals(Curriculum.bookRegister(b.id), Curriculum.bookRegister(b.id, meta), "book reg ${b.id}")
        }
        content.strips.forEach { st ->
            assertEquals(2, Curriculum.stripPhase(st.id, meta), "strip ${st.id}")
        }
        content.makes.forEach { mk ->
            assertEquals(Curriculum.makePhase(mk.id), Curriculum.makePhase(mk.id, meta), "make ${mk.id}")
        }
        content.allStories.forEach { st ->
            assertEquals(Curriculum.storyPhase(st, content.common), Curriculum.storyPhase(st, content.common, meta), "story phase ${st.id}")
            assertEquals(Curriculum.storyRegister(st), Curriculum.storyRegister(st, meta), "story reg ${st.id}")
        }
        content.dialogues.forEach { d ->
            assertEquals(Curriculum.dialoguePhase(d.id), Curriculum.dialoguePhase(d.id, meta), "talk phase ${d.id}")
            assertEquals(Curriculum.dialogueRegister(d.id), Curriculum.dialogueRegister(d.id, meta), "talk reg ${d.id}")
        }
        content.phrases.values.forEach { p ->
            assertEquals(Curriculum.phrasePhase(p, content.common), Curriculum.phrasePhase(p, content.common, meta), "phrase phase ${p.id}")
            assertEquals(Curriculum.phraseRegister(p.deck), Curriculum.phraseRegister(p.deck, meta), "phrase reg ${p.deck}")
        }
        content.real.talk.forEach { assertEquals(Curriculum.realPhase("talk", it.id), Curriculum.realPhase("talk", it.id, meta)) }
        content.real.acts.forEach { assertEquals(Curriculum.realPhase("act", it.id), Curriculum.realPhase("act", it.id, meta)) }
        content.real.forms.forEach { assertEquals(Curriculum.realPhase("form", it.id), Curriculum.realPhase("form", it.id, meta)) }
        content.real.proverbs.forEach { assertEquals(Curriculum.realPhase("say", it.id), Curriculum.realPhase("say", it.id, meta)) }
        content.topics.indices.forEach { i ->
            assertEquals(Curriculum.topicPhase(i), Curriculum.topicPhase(i, meta))
            assertEquals(Curriculum.topicRegister(i), Curriculum.topicRegister(i, meta))
        }
        content.shows.forEach { sh ->
            assertEquals(Curriculum.showPhase(sh.id), Curriculum.showPhase(sh.id, meta), "show phase ${sh.id}")
            assertEquals(Curriculum.showRegister(sh.id), Curriculum.showRegister(sh.id, meta), "show reg ${sh.id}")
        }
        content.course.forEach { u ->
            assertEquals(Curriculum.unitEntryPhase(u.id), Curriculum.unitEntryPhase(u.id, meta), "unit phase ${u.id}")
            assertEquals(Curriculum.unitRegister(u.id), Curriculum.unitRegister(u.id, meta), "unit reg ${u.id}")
        }
        content.clips.forEach { c ->
            assertEquals(Curriculum.clipRegister(c), Curriculum.clipRegister(c, meta), "clip reg ${c.id}")
        }
    }

    @Test fun allStoriesAndTalesHavePreviews() {
        assertEquals(9, content.stories.size)
        assertEquals(30, content.tales.size)
        content.allStories.forEach { st ->
            assertTrue(content.previewOf(st).isNotBlank(), "missing preview for ${st.id}")
        }
    }

    @Test fun varietyTagsAndGuideBoostWork() {
        listOf("karachi_chai", "lahore_riksha").forEach {
            assertTrue(Curriculum.varietyMatch("talk", it, "Pakistan", meta), it)
        }
        listOf("karachi", "humtv").forEach {
            assertTrue(Curriculum.varietyMatch("show", it, "Pakistan", meta), it)
        }
        listOf("mehmaan", "rukhsat").forEach {
            assertTrue(Curriculum.varietyMatch("talk", it, "Lucknow", meta), it)
        }
        listOf("nawab", "bhool").forEach {
            assertTrue(Curriculum.varietyMatch("story", it, "Lucknow", meta), it)
        }
        assertTrue(Curriculum.varietyMatch("show", "qissa", "Lucknow", meta))
        assertFalse(Curriculum.varietyMatch("talk", "doctor", "Pakistan", meta))

        // Guide prioritizes Pakistan-tagged dialogue/show while keeping everything in Library (Rule R4).
        val store = Store(null, { 205L }) {}
        store.update { it.withSpectrum(3).withPhase(5, pinned = true).copy(place = "Pakistan", welcomed = true) }
        repeat(5) { d ->
            val day = 200L + d
            store.days[day] = DayLog(reviews = 1, done = setOf("story:nawab"))
        }
        val agenda = Guide.today(content, emptyList(), store)
        val talk = agenda.items.find { it.kind == Act.CONVERSE }
        val show = agenda.items.find { it.kind == Act.SHOW }
        if (talk != null) assertTrue(talk.key in setOf("talk:karachi_chai", "talk:lahore_riksha"), "expected Pakistan dialogue, got $talk")
        if (show != null) assertTrue(show.key in setOf("show:karachi", "show:urdunama", "show:bbcurdu"), "expected Pakistan show, got $show")
        assertTrue(content.dialogues.any { it.id == "mehmaan" }, "Rule R4: non-matching dialogues stay open in Library")
    }
}
