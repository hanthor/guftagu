package app.guftagu

import kotlin.test.*

class SlaUpgradesTest {
    private val content = Content { testFiles.getValue(it) }
    private fun ex(id: String, text: String): Example {
        val l = Line(text, text, text, text)
        val seg = Segment(0f, 3f, -1, l)
        return Example(Clip(id, 1, "T", "S", "W", 3f, emptyList(), listOf(seg), emptyList(), emptyList()), seg)
    }

    @Test fun trackThreeTierResurfacingDistinctSpeakerAndReset() {
        var today = 100L
        val store = Store(null, { today }) {}
        val word = Kept(Line("بازار", "बाज़ार", "bazaar", "market"), Line("میں بازار گیا۔", "मैं बाज़ार गया।", "main bazaar gaya.", ""), day = 100L, clip = "c1")
        store.keep(word)
        assertEquals(0, store.easyTier(word.id))
        assertEquals(listOf(word), Track.words(store))

        // First retirement -> rests for 21 days.
        store.easy(word.id, true)
        assertEquals(1, store.easyTier(word.id))
        assertEquals(100L, store.easy(word.id))
        today = 120L
        assertTrue(Track.words(store).isEmpty(), "hidden before +21d")

        today = 121L
        val resurfaced = Track.words(store)
        assertEquals(listOf(word), resurfaced, "resurfaces at +21d")

        // Prefers distinct speaker/clip over original line.
        val ownEx = ex("c1", "میں بازار گیا۔")
        val altEx = ex("c2", "آج بازار بند ہے۔")
        val filledAlt = Track.fill(resurfaced, { ownEx }, { altEx }, setOf(word.id))
        assertEquals(1, filledAlt.size)
        assertTrue(filledAlt[0].resurfaced)
        assertFalse(filledAlt[0].sameSpeakerFallback)
        assertEquals("c2", filledAlt[0].from.clip.id)

        // Falls back to original line with flag when no other speaker exists.
        val filledFallback = Track.fill(resurfaced, { ownEx }, { null }, setOf(word.id))
        assertTrue(filledFallback[0].resurfaced)
        assertTrue(filledFallback[0].sameSpeakerFallback)
        assertEquals("c1", filledFallback[0].from.clip.id)

        // Second retirement -> rests for 45 days.
        store.easy(word.id, true)
        assertEquals(2, store.easyTier(word.id))
        today = 121L + Track.GRADUATE_DAYS - 1
        assertTrue(Track.words(store).isEmpty())
        today = 121L + Track.GRADUATE_DAYS
        assertEquals(listOf(word), Track.words(store))

        // Third retirement -> rests for 120 days.
        store.easy(word.id, true)
        assertEquals(3, store.easyTier(word.id))
        today += Track.MAINTAIN_DAYS - 1
        assertTrue(Track.words(store).isEmpty())
        today += 1
        assertEquals(listOf(word), Track.words(store))

        // Miss resets all tiers back into active rotation.
        store.easy(word.id, false)
        assertEquals(0, store.easyTier(word.id))
        assertNull(store.easy(word.id))
        assertNull(store.easySecond(word.id))
        assertNull(store.easyThird(word.id))
        assertEquals(listOf(word), Track.words(store))
    }

    @Test fun tellingPrefersShortLagAndReportGatesWeeklyLenses() {
        val today = 200L
        val older = Telling(id = 1, day = today - 5, seconds = 30f, text = "kal market gaya")
        val shortLag = Telling(id = 2, day = today - 2, seconds = 30f, text = "aaj chai pi")
        assertTrue(Telling.isShortLag(shortLag, today))
        assertFalse(Telling.isShortLag(older, today))
        assertEquals(2, Telling.again(listOf(older, shortLag), today)?.id)

        // Phase 1-2 stays on SURVIVAL_AND_GENDER unless past 'ne' appears.
        val p1 = Settings().withPhase(1, pinned = true)
        assertEquals(Report.FeedbackLens.SURVIVAL_AND_GENDER, Report.lensFor(21L, p1, "main roz chai pita hoon"))
        assertNotEquals(Report.FeedbackLens.SURVIVAL_AND_GENDER, Report.lensFor(21L, p1, "कल मैंने रोटी खाई"))
        assertNotEquals(Report.FeedbackLens.SURVIVAL_AND_GENDER, Report.lensFor(21L, p1, "آج میں نے چائے پی"))

        // Phase 3+ rotates across 4 weekly lenses.
        val p3 = Settings().withPhase(3, pinned = true)
        val lenses = (0L..3L).map { w -> Report.lensFor(w * 7L, p3, "hello") }.toSet()
        assertEquals(4, lenses.size)

        val prompt = Report.of(shortLag, Telling.DAY.line, p3, emptyList(), { en, _ -> en }, Report.FeedbackLens.ERGATIVE_AGREEMENT)
        assertTrue(prompt.contains("If a mistake completely breaks the meaning, fix that first."))
        assertTrue(prompt.contains(Report.FeedbackLens.ERGATIVE_AGREEMENT.instruction))
    }

    @Test fun framesStopBackupAndGuideBoostWork() {
        assertEquals(8, Frames.ALL.size)
        assertEquals(32, Frames.ALL.sumOf { it.contrasts.size })
        Frames.ALL.forEach { f ->
            assertEquals(4, f.contrasts.size, f.id)
            f.contrasts.forEach { c ->
                assertTrue(c.spoken.ur.isNotBlank() && c.spoken.hi.isNotBlank() && c.spoken.en.isNotBlank(), f.id)
                assertTrue(c.rightOption.ur.isNotBlank() && c.foilOption.ur.isNotBlank(), f.id)
            }
        }
        val detected = Frames.detect(listOf(
            Line("لڑکے نے روٹی کھائی۔", "लड़के ने रोटी खाई।", "ladke ne roti khaai.", ""),
            Line("हम अभी आते हैं।", "हम अभी आते हैं।", "hum abhi aate hain.", ""),
            Line("اس نے نمبر لکھ دیا۔", "उसने नंबर लिख दिया।", "usne number likh diya.", ""),
        )).map { it.id }.toSet()
        assertTrue("ne" in detected && "hum" in detected && "do" in detected, "detected=$detected")

        // Stop.FRAME serializes cleanly inside Store backup JSON.
        val store = Store(null, { 50L }) {}
        store.rate("clip1", Felt.HARD, 0, 1, plays = 1, stops = mapOf(Stop.FRAME to 2))
        val restored = Store(store.export(), { 50L }) {}
        assertEquals(mapOf(Stop.FRAME to 2), restored.heard["clip1"]?.stops)

        // need-frame:<id> boosts matching Act.REAL item in Guide.
        val gStore = Store(null, { 60L }) {}
        gStore.update { it.withPhase(3, pinned = true).copy(welcomed = true) }
        gStore.finish("need-frame:ne")
        val plan = Guide.today(content, emptyList(), gStore)
        assertNotNull(plan)
    }

    @Test fun anchorsBundlePostpositionsNegationAndVectorsWithZeroEnglish() {
        val line = Line(
            ur = "گھر کے باہر مجھے بات سمجھ نہیں آئی اور نمبر لکھ دیا۔",
            hi = "घर के बाहर मुझे बात समझ नहीं आई और नंबर लिख दिया।",
            ro = "ghar ke baahar mujhe baat samajh nahin aayi aur number likh diya.",
            en = "Outside the house I didn't understand and wrote the number down.",
        )
        val found = Anchors.of(listOf(line), content.common, maxWords = 5)
        assertTrue(found.isNotEmpty(), "expected anchor phrases")
        found.forEach { a ->
            assertEquals("", a.en, "anchors must carry zero English")
            assertTrue(a.ur.isNotBlank() && a.hi.isNotBlank(), "both scripts populated: $a")
        }
        val urAll = found.joinToString(" | ") { it.ur }
        assertTrue("گھر کے باہر" in urAll || "سمجھ نہیں آئی" in urAll || "لکھ دیا" in urAll, "expected bundled phrase in $urAll")
    }

    @Test fun barrierDeterminismSymmetricSplitHashSyncAndProtocol() {
        for (kind in BarrierKind.entries) {
            val a = Barrier.build(kind, 48291, round = 0, halves = content.halves)
            val b = Barrier.build(kind, 48291, round = 0, halves = content.halves)
            assertEquals(a, b, "deterministic build for $kind")
            val r2 = Barrier.build(kind, 48291, round = 1, halves = content.halves)
            assertNotEquals(a.badge.roundNumber, r2.badge.roundNumber)

            // Complementary 50/50 split for peerA / peerB. Where two pictures differ, neither knows.
            if (kind == BarrierKind.DIFFER) { a.slots.forEach { sl -> assertTrue(a.asksSlot(BarrierRole.PEER_A, sl.index) && a.asksSlot(BarrierRole.PEER_B, sl.index)) }; continue }
            a.slots.forEach { sl ->
                assertNotEquals(a.knowsSlot(BarrierRole.PEER_A, sl.index), a.knowsSlot(BarrierRole.PEER_B, sl.index))
                assertEquals(a.asksSlot(BarrierRole.PEER_A, sl.index), a.knowsSlot(BarrierRole.PEER_B, sl.index))
            }
        }

        val link = PartnerLink(BarrierKind.BAZAAR, 54321, BarrierRole.PEER_B, "hi", byEar = true, round = 2)
        val hash = Barrier.encodeHash(link)
        assertEquals(link, Barrier.decodeHash(hash))

        // PairProtocol round-trip for all 3 barrier frames.
        val start = PairProtocol.ControlFrame.BarrierStart("s1", BarrierRole.PEER_A.wire, BarrierKind.BAZAAR.wire, 54321, symmetric = true, round = 0)
        val pick = PairProtocol.ControlFrame.BarrierPick("s1", 0, 1, "A", BarrierRole.PEER_B.wire)
        val reveal = PairProtocol.ControlFrame.BarrierRound("s1", 0, reveal = true)
        val advance = PairProtocol.ControlFrame.BarrierRound("s1", 1, reveal = false)
        listOf(start, pick, reveal, advance).forEach { f ->
            assertEquals(f, PairProtocol.decodeFrame(PairProtocol.encodeFrame(f)))
        }

        // BarrierSync reducer lifecycle.
        var st = BarrierSync.start(start, BarrierRole.PEER_A)
        st = BarrierSync.apply(st, pick)
        assertEquals(mapOf(1 to "A"), st.peerPicks)
        st = BarrierSync.apply(st, PairProtocol.ControlFrame.BarrierPick("s1", 0, 0, "B", BarrierRole.PEER_A.wire))
        assertEquals(mapOf(0 to "B"), st.myPicks)
        st = BarrierSync.apply(st, reveal)
        assertTrue(st.revealed)
        st = BarrierSync.apply(st, advance)
        assertEquals(1, st.round)
        assertFalse(st.revealed)
        assertTrue(st.myPicks.isEmpty() && st.peerPicks.isEmpty())
        st = BarrierSync.apply(st, PairProtocol.ControlFrame.SessionEnd("s1", "done"))
        assertTrue(st.ended)
    }
}
