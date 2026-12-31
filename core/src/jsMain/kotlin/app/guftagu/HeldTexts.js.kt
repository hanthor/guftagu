package app.guftagu

private val fetched = HashMap<String, String>()
internal actual fun heldText(name: String): String = fetched[name] ?: error("$name isn't here yet")
/** Takes in one of the files in core/src/texts. */
internal fun holdText(name: String, text: String) { fetched[name] = text }
internal actual fun holdsText(name: String) = name in fetched
