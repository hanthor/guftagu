package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Interactive compounding activity buffet for any phase (1..6), powered by [PhaseBuffet.forPhase].
 * Layer 1 highlights what just unlocked in the chosen phase; Layer 2 keeps earlier activities one tap away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun PhaseBuffetScreen(env: Env, initialPhase: Int, open: (String) -> Unit) {
    var chosen by rememberSaveable(initialPhase) { mutableIntStateOf(initialPhase.coerceIn(1, 6)) }
    val phase = Phase.of(chosen)
    val s = env.store
    val set = s.settings
    val c = env.content
    val catalog = remember(chosen, env.library, set.effectiveSpectrum, set.place, set.noReading, set.readsHi, set.readsUr, s.kept.size) {
        PhaseBuffet.forPhase(c, env.library, s, chosen)
    }
    val rounds = if (catalog.hasRounds) remember(env.library, env.aim) { Rounds.all(c, env.library, env.aim) } else emptyList()

    Page(tr("Activities for Phase %d", phase.number), env) {
        Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr("Phase %d: %s", phase.number, tr(phase.title)), style = MaterialTheme.typography.titleLarge)
            Text(tr(phase.summary), style = MaterialTheme.typography.bodyMedium)
            Quiet("Pick anything that fits this phase. Earlier activities stay open as you grow, and Today builds your daily mix automatically.")
            if (chosen != set.effectivePhase) {
                TextButton({ s.update { it.withPhase(chosen, pinned = true) } }, contentPadding = PaddingValues(0.dp)) {
                    Text(tr("Jump to this phase"))
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Phase.entries.forEach { p ->
                FilterChip(chosen == p.number, { chosen = p.number }, { Text(tr("Phase %d", p.number)) })
            }
        }
        if (set.listenOnly && chosen >= 2) {
            Quiet("Listening-only is on — speaking activities are optional.")
        }

        // Layer 1: New in Phase N
        if (chosen >= 2) {
            Text(tr("New in Phase %d", chosen), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleLarge)
        }

        val showNewPhonemes = chosen == 1 && catalog.newPhonemes.isNotEmpty()
        val showNewSi = chosen in 1..2 && catalog.newStructuredInput.isNotEmpty()
        val showNewStrips = chosen == 2 && catalog.strips.isNotEmpty()
        val showNewSilent = chosen == 1 && catalog.silentVideos.isNotEmpty()
        val showNewRounds = chosen == 3 && rounds.isNotEmpty()
        val showNewShelf = chosen == 3 && catalog.hasShelf
        val hasListen = catalog.newWatch.isNotEmpty() || catalog.newBooks.isNotEmpty() || showNewPhonemes ||
            showNewSi || showNewStrips || showNewSilent || catalog.newStories.isNotEmpty() ||
            catalog.newClips.isNotEmpty() || showNewRounds || showNewShelf
        if (hasListen) {
            Text(tr("Listen and watch"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            if (catalog.newWatch.isNotEmpty()) {
                val seen = catalog.watch.count { "watch:${it.video}" in s.finished }
                Entry(
                    "Videos for beginners",
                    null,
                    if (seen == 0) tr("Slow talk about what you can see, almost without English") else tr("Watched: %d of %d", seen, catalog.watch.size),
                    seen == catalog.watch.size,
                    Pic(env, "world"),
                ) { open("watching") }
            }
            if (catalog.newBooks.isNotEmpty()) {
                Tiles(catalog.newBooks) { b, m ->
                    "book:${b.id}".let { key ->
                        Tile(env, key, b.title, if (set.showUr) b.ur else null, tr(b.sub), key in s.finished, m) { open(key) }
                    }
                }
            }
            if (showNewPhonemes) PhonemesEntry(env, open)
            if (showNewSi) StructuredInputEntry(env, open)
            if (showNewStrips) StripsEntry(env, open)
            if (showNewSilent) SilentVideosEntry(env, open)
            catalog.newStories.forEach { st ->
                Entry(st.title, if (set.showUr) st.ur else null, tr(st.sub), "story:${st.id}" in s.finished, Pic(env, "story:${st.id}")) {
                    open("story:${st.id}")
                }
            }
            if (catalog.newClips.isNotEmpty()) {
                val aim = env.aim
                val picks = remember(catalog.newClips, aim, s.finished.toMap(), s.day()) {
                    Course.set(catalog.newClips, aim, s.past(), s.day(), 3)
                }
                picks.forEach { Voice(env, it, open, aim) }
                Entry("Real voices", null, count(catalog.clips.size), false, Pic(env, "voices")) { open("library:") }
            }
            if (showNewRounds) {
                Entry("One question, several voices", null, tr("Hear how different people answer it, then answer it yourself"), false, Pic(env, "voices")) {
                    open("rounds")
                }
            }
            if (showNewShelf) ShelfEntry(env, open)
        }

        val readingLesson = if (catalog.hasReading) {
            Course.scripts(c, s).firstOrNull()?.let { sc ->
                val list = c.lessons[sc].orEmpty()
                val nextLesson = list.firstOrNull { it.id !in s.finished } ?: list.firstOrNull()
                nextLesson?.let { sc to it }
            }
        } else null
        val showNewSayings = chosen == 4 && catalog.hasSayings
        val showNewTrack = chosen == 2 && catalog.hasTrack
        val hasWords = catalog.newRealForms.isNotEmpty() || catalog.newRealTalk.isNotEmpty() || showNewSayings ||
            catalog.newDecks.isNotEmpty() || showNewTrack || readingLesson != null
        if (hasWords) {
            Text(tr("Words and patterns"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            if (catalog.newRealForms.isNotEmpty()) {
                Entry("Ten real lines", null, tr("Hear one form in lines people really said, then tell something with it"), false, Pic(env, "voices")) {
                    open("forms")
                }
            }
            if (catalog.newRealTalk.isNotEmpty()) {
                Entry("Keep the talk going", null, tr("Short phrases from real phone calls, for when you'd otherwise fall silent"), false, Pic(env, "calls")) {
                    open("keep")
                }
            }
            if (showNewSayings) {
                Entry("A proverb for the moment", null, tr("Six moments, and what people say in them"), false, Pic(env, "poetry")) {
                    open("sayings")
                }
            }
            catalog.newDecks.forEach { d ->
                val met = d.phrases.count { "${it.id}:L" in s.memory }
                Entry(d.title, if (set.showUr) d.ur else null, tr(d.sub) + " · " + tr("Met %d of %d", met, d.phrases.size), met == d.phrases.size, Pic(env, Art.of("deck:${d.id}"))) {
                    open("deck:${d.id}")
                }
            }
            if (showNewTrack) TrackEntry(env, open)
            readingLesson?.let { (sc, lesson) ->
                Entry(
                    "Learn to read",
                    null,
                    tr(if (sc == Script.NASTALIQ) "Urdu script" else "Hindi script") + " · " + tr("Lesson %d", lesson.index + 1),
                    false,
                    Pic(env, "stories"),
                ) { open(lesson.id) }
            }
        }

        val showNewTogether = chosen == 1
        val showNewBarrier = chosen == 1
        val showNewMake = chosen == 2 && catalog.makes.isNotEmpty()
        val showNewAsk = chosen == 4
        val showNewInterviews = chosen == 3
        val hasPeople = showNewTogether || showNewBarrier || showNewMake || showNewAsk || showNewInterviews
        if (hasPeople) {
            Text(tr("With someone"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            if (showNewTogether) {
                Entry("Practise with someone", null, tr("A teacher, a friend or a relative beside you, and the app between you"), TOGETHER in s.finished, Pic(env, "friends")) {
                    open(TOGETHER)
                }
            }
            if (showNewBarrier) BarrierEntry(env, open)
            if (showNewMake) MakeEntry(env, open)
            if (showNewAsk) {
                Entry("Ask someone about their life", null, tr("Questions for a call to a friend or a relative"), false, Pic(env, "friends")) {
                    open("asking")
                }
            }
            if (showNewInterviews) InterviewsEntry(env, open)
        }

        val showNewTell = chosen == 3
        val showNewLife = chosen == 4
        val showNewSketch = chosen == 2
        val hasSpeak = catalog.newDialogues.isNotEmpty() || showNewTell || catalog.newTopics.isNotEmpty() || showNewLife || showNewSketch
        if (hasSpeak) {
            Text(tr("Speak and tell"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            catalog.newDialogues.forEach { d ->
                Entry(d.title, if (set.showUr) d.ur else null, tr(d.sub), "talk:${d.id}" in s.finished, Pic(env, Art.of("talk:${d.id}"))) {
                    open("talk:${d.id}")
                }
            }
            if (showNewTell) {
                Entry("Tell me about your day", null, tr("Talk for a minute or two, listen back, and get help from any AI assistant if you like."), false, Pic(env, "speaking")) {
                    open("tell")
                }
            }
            catalog.newTopics.forEach { i ->
                val t = c.topics[i]
                Entry(env.gist(env.you(t.line)), null, if (set.urduOnly) "" else t.line.ro, "topic:$i" in s.finished, Pic(env, Art.of("topic:$i"))) {
                    open("topic:$i")
                }
            }
            if (showNewLife) {
                Entry("Three stories from your life", null, tr("Told now and every three months, to hear how far you've come"), false, Pic(env, "stories")) {
                    open("stories3")
                }
            }
            if (showNewSketch) SketchEntry(env, open)
        }

        val showNewVideos = chosen == 4
        val showNewSprints = chosen == 5
        val hasWorld = catalog.newShows.isNotEmpty() || showNewVideos || showNewSprints
        if (hasWorld) {
            Text(tr("Out in the world"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            catalog.newShows.forEach { w ->
                Entry(w.title, null, tr(w.sub), "show:${w.id}" in s.finished, Pic(env, Art.of("show:${w.id}"))) {
                    open("show:${w.id}")
                }
            }
            if (showNewVideos) {
                Entry(
                    "Clips from YouTube",
                    null,
                    s.scenes.size.let { if (it == 0) tr("Keep sentences from any video, and practise them") else tr("Clips kept: %d", it) },
                    false,
                    Pic(env, "world"),
                ) { open("videos") }
            }
            if (showNewSprints) SprintsEntry(env, open)
        }

        // Layer 2: Keep using from Phases 1–(N-1) — compact one-tap entries, zero duplicates of Layer 1
        if (chosen >= 2) {
            Text(tr("Keep using from Phases 1–%d", chosen - 1), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleLarge)
            // From Phase 1
            Entry("Practise with someone", null, tr("A teacher, a friend or a relative beside you, and the app between you"), TOGETHER in s.finished, Pic(env, "friends")) {
                open(TOGETHER)
            }
            BarrierEntry(env, open)
            if (catalog.phonemes.isNotEmpty()) PhonemesEntry(env, open)
            if (catalog.structuredInput.isNotEmpty() && !showNewSi) StructuredInputEntry(env, open)
            if (catalog.silentVideos.isNotEmpty()) SilentVideosEntry(env, open)
            if (catalog.watch.isNotEmpty() && catalog.newWatch.isEmpty()) {
                val seen = catalog.watch.count { "watch:${it.video}" in s.finished }
                Entry(
                    "Videos for beginners",
                    null,
                    if (seen == 0) tr("Slow talk about what you can see, almost without English") else tr("Watched: %d of %d", seen, catalog.watch.size),
                    seen == catalog.watch.size,
                    Pic(env, "world"),
                ) { open("watching") }
            }
            if (catalog.books.isNotEmpty() && catalog.newBooks.isEmpty()) {
                val booksDone = catalog.books.count { "book:${it.id}" in s.finished }
                val targetBook = catalog.books.firstOrNull { "book:${it.id}" !in s.finished } ?: catalog.books.first()
                Entry(
                    "Picture book",
                    null,
                    tr("Finished: %d of %d", booksDone, catalog.books.size),
                    booksDone == catalog.books.size,
                    Pic(env, "book:${targetBook.id}"),
                ) { open("book:${targetBook.id}") }
            }
            // From Phase 2
            if (chosen >= 3) {
                if (catalog.strips.isNotEmpty()) StripsEntry(env, open)
                catalog.makes.let { makes ->
                    if (makes.isNotEmpty()) {
                        val parts = listOf("do", "say", "teach")
                        val nextMake = makes.firstOrNull { m -> parts.any { m.finishKey(it) !in s.finished } } ?: makes.first()
                        Entry(
                            nextMake.label,
                            null,
                            tr("Everyday routine in short steps"),
                            parts.all { nextMake.finishKey(it) in s.finished },
                            Pic(env, Art.of("make:${nextMake.id}")),
                        ) { open(nextMake.route()) }
                    }
                }
                SketchEntry(env, open)
                if (catalog.hasTrack) TrackEntry(env, open)
            }
            // From Phase 3
            if (chosen >= 4) {
                if (rounds.isNotEmpty()) {
                    Entry("One question, several voices", null, tr("Hear how different people answer it, then answer it yourself"), false, Pic(env, "voices")) {
                        open("rounds")
                    }
                }
                if (catalog.realForms.isNotEmpty() && catalog.newRealForms.isEmpty()) {
                    Entry("Ten real lines", null, tr("Hear one form in lines people really said, then tell something with it"), false, Pic(env, "voices")) {
                        open("forms")
                    }
                }
                if (catalog.realTalk.isNotEmpty() && catalog.newRealTalk.isEmpty()) {
                    Entry("Keep the talk going", null, tr("Short phrases from real phone calls, for when you'd otherwise fall silent"), false, Pic(env, "calls")) {
                        open("keep")
                    }
                }
                Entry("Tell me about your day", null, tr("Talk for a minute or two, listen back, and get help from any AI assistant if you like."), false, Pic(env, "speaking")) {
                    open("tell")
                }
                InterviewsEntry(env, open)
                ShelfEntry(env, open)
            }
            // From Phase 4
            if (chosen >= 5) {
                if (catalog.hasSayings) {
                    Entry("A proverb for the moment", null, tr("Six moments, and what people say in them"), false, Pic(env, "poetry")) {
                        open("sayings")
                    }
                }
                Entry("Three stories from your life", null, tr("Told now and every three months, to hear how far you've come"), false, Pic(env, "stories")) {
                    open("stories3")
                }
                Entry("Ask someone about their life", null, tr("Questions for a call to a friend or a relative"), false, Pic(env, "friends")) {
                    open("asking")
                }
                Entry(
                    "Clips from YouTube",
                    null,
                    s.scenes.size.let { if (it == 0) tr("Keep sentences from any video, and practise them") else tr("Clips kept: %d", it) },
                    false,
                    Pic(env, "world"),
                ) { open("videos") }
            }
            // From Phase 5
            if (chosen >= 6) {
                SprintsEntry(env, open)
            }
        }
    }
}
