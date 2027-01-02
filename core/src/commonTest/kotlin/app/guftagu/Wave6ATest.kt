package app.guftagu

import kotlin.test.*

class Wave6ATest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun twentyBridgeStoriesAreValidWithPreviewsAndZeroLatinErrors() {
        assertEquals(20, content.bridge.size)
        assertTrue(content.bridge.all { it.id.startsWith("br_") && it.credit == null })
        assertTrue(content.allStories.containsAll(content.bridge))
        content.bridge.forEach { st ->
            assertTrue(st.lines.size >= 7, st.id)
            assertEquals(2, st.questions.size, st.id)
            assertEquals(6, st.questions.flatMap { it.options }.toSet().size, st.id)
            assertEquals(3, st.vocab.size, st.id)
            assertTrue(content.previewOf(st).isNotBlank(), "preview missing for ${st.id}")
            assertEquals(3, Curriculum.storyPhase(st, content.common, content.metadata), st.id)
            assertEquals(0..4, Curriculum.storyRegister(st, content.metadata), st.id)
        }
    }

    /** With No English on, every text around a story is read from urdu.txt; one that is missing shows as English. */
    @Test fun everyBridgeStoryHasItsTitleSubAnswersAndWordsInUrduAndHindi() {
        val words = Words(testFiles.getValue("urdu.txt"))
        content.bridge.forEach { st ->
            (listOf(st.title, st.sub) + st.questions.flatMap { it.options } + st.vocab.map { it.en }).forEach { en ->
                listOf(true, false).forEach { hi -> assertNotNull(words.find(en, hi), "${st.id}: $en") }
            }
        }
    }

    @Test fun sevenSilentVideosParseCleanlyWithCuesAndConnectors() {
        assertEquals(7, content.silentVideos.size)
        val ids = content.silentVideos.map { it.video }.toSet()
        assertEquals(
            setOf("JOhiWY7XmoY", "Z4C82eyhwgU", "SkVqJ1SGeL0", "u9lj-c29dxI", "PVGeM40dABA", "WhWc3b3KhnY", "aqz-KE-bpKQ"),
            ids,
        )
        content.silentVideos.forEach { v ->
            assertTrue(v.cues.size >= 3, v.id)
            assertTrue(v.connectors.size >= 3, v.id)
            assertTrue(v.credit.contains("CC BY"), v.id)
            v.cues.forEach { cue ->
                assertTrue(cue.atSeconds > 0, "${v.id} cue time")
                listOf(cue.label.ur, cue.label.hi, cue.label.ro, cue.label.en).forEach {
                    assertTrue(it.isNotBlank(), "${v.id} cue blank")
                }
            }
            v.connectors.forEach { c ->
                listOf(c.ur, c.hi, c.ro, c.en).forEach {
                    assertTrue(it.isNotBlank(), "${v.id} connector blank")
                }
            }
            assertTrue("silent:${v.id}" in content.metadata.byKey, "metadata missing silent:${v.id}")
        }
    }
}
