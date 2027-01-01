package app.guftagu

/** A story told in pictures alone. [asks] has one entry for each picture: what the helper may ask about it. They are questions, never a script, since the story is the pair's to tell. */
data class WordlessStory(val id: String, val asks: List<Line>) {
    val pages get() = asks.indices.map { "0${it + 1}" }
}

/**
 * Our own picture stories for a learner and a helper, the plainest first. tools/art/wordless draws the pictures (wordless/<id>-01.jpg and on), and says beside each what it has to show.
 * A native speaker hasn't checked the questions yet.
 */
object Wordless {
    val STORIES by lazy { SITTINGS.all("wordless").map { (id, lines) -> WordlessStory(id, lines.map { it.line(0) }) } }
}
