package app.guftagu

import kotlin.test.*

class CurriculumTest {
    private val content = testContent

    @Test fun devanagariSettlesHowCommonAWordIs() {
        val common = content.common
        fun rank(ur: String, hi: String) = Curriculum.phraseMaxRank(Phrase("x", "x", Line(ur, hi, "", "")), common)
        assertEquals(common.getValue("کل"), rank("کل", "कल"))
        assertTrue(rank("کل", "कुल") > 1000, "kul is rarer than kal, though Urdu writes both the same")
        assertEquals(common.getValue("چاچا"), rank("چچا", "चाचा"), "another spelling of a common word")
        assertEquals(common.getValue("کر"), rank("کر", "कर"), "a form of a common verb, not only the rarer noun it also spells")
        fun story(hi: String) = Story("x", "", "", "", List(1) { Line("کل", hi, "", "") }, emptyList(), emptyList())
        assertEquals(1, story("कल").load(common)); assertEquals(1, story("कुल").load(common))
        fun clip(hi: String) = Clip("x", 0, "", "", "", 3f, emptyList(), listOf(Segment(0f, 3f, -1, Line("کل", hi, "", ""))), emptyList(), emptyList())
        assertEquals(common.getValue("کل") + 1, clip("कल").need(common))
        assertTrue(clip("कुल").need(common) > 1000)
    }

    @Test fun everyContentItemHasValidPhaseAndRegister() {
        content.books.forEach { b ->
            assertTrue(Curriculum.bookPhase(b.id) in 1..6, "book:${b.id}")
            assertTrue(Curriculum.bookRegister(b.id).first in 0..4 && Curriculum.bookRegister(b.id).last in 0..4)
        }
        content.watch.forEach { w ->
            assertTrue(Curriculum.watchPhase(w) in 1..3, "watch:${w.video}")
            assertTrue(Curriculum.watchRegister(w).first in 0..4 && Curriculum.watchRegister(w).last in 0..4)
        }
        content.allStories.forEach { s ->
            assertTrue(Curriculum.storyPhase(s, content.common) in 2..4, "story:${s.id}")
            assertTrue(Curriculum.storyRegister(s).first in 0..4)
        }
        content.dialogues.forEach { d ->
            assertTrue(Curriculum.dialoguePhase(d.id) in 2..4, "talk:${d.id}")
            assertTrue(Curriculum.dialogueRegister(d.id).first in 0..4)
        }
        content.phrases.values.forEach { p ->
            assertTrue(Curriculum.phrasePhase(p, content.common) in 2..5, "phrase:${p.id}")
            val reg = Curriculum.phraseRegister(p.deck)
            assertTrue(!reg.isEmpty() && reg.first in 0..4 && reg.last in 0..4, "deck:${p.deck}")
        }
        content.real.talk.forEach { assertTrue(Curriculum.realPhase("talk", it.id) in 3..4) }
        content.real.forms.forEach { assertTrue(Curriculum.realPhase("form", it.id) in 3..4) }
        content.real.proverbs.forEach { assertTrue(Curriculum.realPhase("say", it.id) in 4..5) }
        assertEquals(3, Curriculum.realPhase("talk", "you")); assertEquals(3, Curriculum.realPhase("form", "hum")); assertEquals(4, Curriculum.realPhase("form", "mereko"))
        content.topics.indices.forEach { i -> assertTrue(Curriculum.topicPhase(i) in 3..4) }
        content.shows.forEach { w ->
            assertTrue(Curriculum.showPhase(w.id) in 3..6, "show:${w.id}")
            val reg = Curriculum.showRegister(w.id)
            assertTrue(!reg.isEmpty() && reg.first in 0..4 && reg.last in 0..4, "show:${w.id}")
        }
        content.course.forEach { u ->
            assertTrue(Curriculum.unitEntryPhase(u.id) in 2..5, "unit:${u.id}")
            val reg = Curriculum.unitRegister(u.id)
            assertTrue(!reg.isEmpty() && reg.first in 0..4 && reg.last in 0..4, "unit:${u.id}")
        }
        content.clips.forEach { c ->
            val ph = Curriculum.clipPhase(c, content.common, content.pace)
            assertTrue(ph in 2..5, "native clip ${c.id} must be Phase 2..5, got $ph")
            assertTrue(Curriculum.clipRegister(c) in 0..4, "clip:${c.id}")
        }
    }

    @Test fun clipDifficultySmoothingFixesOutliers() {
        val byId = content.clips.associateBy { it.id }
        val aim = Aim(30f, 2000, content.common, pace = content.pace)
        val mol = byId.getValue("mol")
        val order = byId.getValue("order")
        val pahaad = byId.getValue("pahaad")
        val shumal = byId.getValue("shumal")
        assertTrue(aim.load(mol) > aim.load(order), "mol (${aim.load(mol)}) must exceed order (${aim.load(order)})")
        assertTrue(aim.load(pahaad) < aim.load(shumal), "pahaad (${aim.load(pahaad)}) must be easier than shumal (${aim.load(shumal)})")
        assertEquals(5, Curriculum.clipPhase(mol, content.common, content.pace))
        assertTrue(Curriculum.clipPhase(pahaad, content.common, content.pace) in 2..3)
        assertTrue(content.clips.none { Curriculum.clipPhase(it, content.common, content.pace) == 1 })
    }

    @Test fun welcomeIsNotAPhase1Unit() {
        assertTrue(Curriculum.unitEntryPhase("welcome") >= 3)
        assertEquals(2, Curriculum.unitEntryPhase("food"))
        assertEquals(5, Curriculum.unitEntryPhase("calls"))
    }

    @Test fun spectrumPenaltyIsSmooth() {
        val base = content.clips.first { it.id == "khana" }
        val hiFormal = base.copy(file = "pack-hindi-formal-6/x.ogg")
        val hi = base.copy(file = "pack-hindi/x.ogg")
        val ur = base.copy(file = "lucknow/x.ogg")
        val aimHi = Aim(base.seconds, 5000, content.common, spectrum = 0)
        assertTrue(aimHi.miss(hiFormal) < aimHi.miss(hi))
        assertTrue(aimHi.miss(hi) < aimHi.miss(ur))
        val aimUr = Aim(base.seconds, 5000, content.common, spectrum = 4)
        assertTrue(aimUr.miss(ur) < aimUr.miss(hi))
        assertTrue(aimUr.miss(hi) < aimUr.miss(hiFormal))
    }

    @Test fun newSettingsFieldsRoundTripAndOmitDefaults() {
        val empty = Store(null, { 100L }) {}
        val json = empty.export()
        assertFalse("\"phase\"" in json)
        assertFalse("\"spectrum\"" in json)
        assertFalse("\"listenOnly\"" in json)
        assertFalse("\"learnHi\"" in json)
        assertFalse("\"learnUr\"" in json)

        val s = Store(null, { 100L }) {}
        s.update {
            it.withSpectrum(0).withPhase(2, pinned = true)
                .copy(speakPhase = 1, listenOnly = true, placed = true, learnUr = false)
        }
        val back = Store(s.export(), { 100L }) {}.settings
        assertEquals(s.settings, back)
        assertEquals(0, back.spectrum)
        assertEquals("hi", back.lean)
        assertEquals(2, back.phase)
        assertEquals(1, back.level)
        assertEquals(1, back.speakPhase)
        assertTrue(back.listenOnly)
        assertTrue(back.phasePinned)
        assertTrue(back.placed)
        assertFalse(back.showUr)
        assertEquals(false, back.learnUr)
    }

    @Test fun legacyLevelAndLeanFallback() {
        assertEquals(1, Settings(level = 1).effectivePhase)
        assertEquals(3, Settings(level = 2).effectivePhase)
        assertEquals(4, Settings(level = 3).effectivePhase)
        assertEquals(5, Settings(level = 4).effectivePhase)
        assertEquals(1, Settings(lean = "hi").effectiveSpectrum)
        assertEquals(2, Settings(lean = "").effectiveSpectrum)
        assertEquals(3, Settings(lean = "ur").effectiveSpectrum)
    }

    @Test fun hindiUrduParityAcrossRegisters() {
        val pairs = listOf(
            "phrases" to content.phrases.values.map { Curriculum.phraseRegister(it.deck) },
            "dialogues" to content.dialogues.map { Curriculum.dialogueRegister(it.id) },
            "stories" to content.stories.map { Curriculum.storyRegister(it) },
            "shows" to content.shows.map { Curriculum.showRegister(it.id) },
            "real" to (content.real.forms.map { Curriculum.realRegister("form") } + content.real.talk.map { Curriculum.realRegister("talk") } + content.real.proverbs.map { Curriculum.realRegister("say") }),
            "watch" to content.watch.map { Curriculum.watchRegister(it) },
        )
        pairs.forEach { (kind, ranges) ->
            val r0 = ranges.count { 0 in it }
            val r4 = ranges.count { 4 in it }
            assertTrue(r0 > 0 && r4 > 0, "$kind parity missing: r0=$r0 r4=$r4")
            // Videos are what other people have made, and there are far more for Hindi. Listing them takes nothing from Urdu, which must keep what it had.
            if (kind == "watch") assertTrue(r4 >= 52, "Urdu videos were lost: $r4")
            else assertTrue(kotlin.math.abs(r0 - r4) <= 6, "$kind parity imbalance: r0=$r0 r4=$r4")
        }
    }

    @Test fun videosSpanAllSixPhases() {
        for (ph in 1..3) {
            val group = content.watch.filter { Curriculum.watchPhase(it) == ph }
            assertTrue(group.any { 0 in Curriculum.watchRegister(it) }, "watch phase $ph needs Hindi")
            assertTrue(group.any { 4 in Curriculum.watchRegister(it) }, "watch phase $ph needs Urdu")
        }
        for (ph in 4..6) {
            val group = content.shows.filter { Curriculum.showPhase(it.id) == ph }
            assertTrue(group.any { 0 in Curriculum.showRegister(it.id) }, "shows phase $ph needs R0")
            assertTrue(group.any { 4 in Curriculum.showRegister(it.id) }, "shows phase $ph needs R4")
        }
    }

    @Test fun showShelvesForLevelsThreeToFive() {
        val words = Words(testFiles.getValue("urdu.txt"))
        for (ph in 3..5) {
            val shelf = content.shows.filter { Curriculum.showPhase(it.id, content.metadata) == ph }
            assertTrue(shelf.any { "Leans Hindi" in it.notes }, "level $ph needs a show that leans Hindi")
            assertTrue(shelf.any { "Leans Urdu" in it.notes }, "level $ph needs a show that leans Urdu")
            shelf.forEach { w -> assertEquals(2, w.notes.size, "${w.id} needs notes"); w.notes.forEach { assertTrue(it in words, "no translation for $it") } }
        }
    }

    @Test fun showNotesAgreeWithTheRegisterTheAppUses() {
        content.shows.filter { it.notes.isNotEmpty() }.forEach { w ->
            // Both the metadata and the table used without it decide what Today offers and how the list is sorted.
            for (reg in listOf(Curriculum.showRegister(w.id, content.metadata), Curriculum.showRegister(w.id))) {
                when {
                    "Leans Hindi" in w.notes -> assertEquals(0..2, reg, w.id)
                    "Leans Urdu" in w.notes -> assertTrue(reg.first >= 2 && reg.last == 4, "${w.id}: $reg")
                    else -> assertEquals(0..4, reg, w.id)
                }
            }
        }
    }

    @Test fun literaryStoriesAreNotOnTheEasierShelves() {
        val storyjam = content.shows.first { it.id == "storyjam" }
        assertEquals(5, Curriculum.showPhase("storyjam", content.metadata))
        assertEquals(5, Curriculum.showPhase("storyjam"))
        assertEquals(listOf("Likely hard: formal or bookish words", "Both Hindi and Urdu"), storyjam.notes)
    }

    @Test fun everyDialogueReplyFollowsItsTalkMetadata() {
        content.dialogues.forEach { d ->
            val key = "talk:${d.id}"
            val base = content.metadata[key] ?: return@forEach
            val moved = ContentMetadata(mapOf(key to base.copy(phase = if (base.phase == 5) 4 else 5, register = 1..1)))
            content.talkPhrases.getValue(d.id).forEach { p ->
                assertEquals(moved.of("talk", d.id)!!.phase, Curriculum.phrasePhase(p, content.common, moved), "phase of ${p.id}")
            }
        }
    }
}
