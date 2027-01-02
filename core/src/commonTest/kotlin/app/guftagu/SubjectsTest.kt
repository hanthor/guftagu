package app.guftagu

import kotlin.test.*

class SubjectsTest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun twelveFamiliarSubjectsHaveRecordingsAndGuideQuestions() {
        val subjects = content.subjects
        assertTrue(subjects.size >= 12, "at least twelve subjects, found ${subjects.size}")
        assertEquals(subjects.size, subjects.map { it.id }.toSet().size, "ids are unique")
        val known = content.clips.associateBy { it.id }
        subjects.forEach { s ->
            assertTrue(s.clips.isNotEmpty(), "${s.id} has a recording")
            assertEquals(s.clips.size, s.clips.toSet().size, "${s.id} lists each recording once")
            s.clips.forEach { id -> assertTrue(known.getValue(id).who.isNotBlank(), "$id is of a real speaker") }
            assertTrue(s.questions.size >= 2, "${s.id} has two or more guide questions")
            listOf(s.title) .plus(s.questions).forEach { l -> listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), s.id) } }
            s.topic?.let { assertTrue(it in content.topics.indices, "${s.id} points at a speaking prompt") }
        }
    }

    @Test fun readsTheFileFormat() {
        val s = Subjects.read("# a | u | h | r | e | 3\n= x\n= y\n? u1 | h1 | r1 | e1\n# b | u | h | r | e |\n= z\n").let { it.first() to it.last() }
        assertEquals(listOf("x", "y"), s.first.clips); assertEquals(3, s.first.topic); assertEquals("e1", s.first.questions.single().en)
        assertNull(s.second.topic); assertTrue(s.second.questions.isEmpty())
    }
}
