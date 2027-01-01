package app.guftagu

/** The browser fetches these files. The tests that all platforms share have them here before they begin. */
@OptIn(ExperimentalStdlibApi::class)
@Suppress("DEPRECATION", "unused")
@EagerInitialization
private val texts = listOf("sittings.txt", "frames.txt", "alone.txt", "films.txt", "market.txt", "stretch.txt", "turns.txt", "questions.txt", "when.txt", "ways.txt", "reads.txt", "unseen.txt", "acting.txt", "sessions.txt", "groups.txt", "writing.txt", "known_plots.txt", "news.txt", "behind.txt", "meeting.txt", "shared.txt", "plots.txt", "newer.txt", "lifelists.txt", "weeks.txt", "noticing.txt", "comeback.txt", "steps.txt").forEach { holdText(it, testFiles.getValue(it)) }
