package app.guftagu

/** What the app used to put in for a guide who gave no name, and what it says now. */
private val OLD_NAMES = mapOf("Nurturer" to "Guide", "nurturer" to "Guide", "Helper" to "Guide", "Your helper" to "Your guide", "مددگار" to "رہنما", "मददगार" to "रहनुमा", "آپ کا مددگار" to "آپ کے رہنما", "आपका मददगार" to "आपके रहनुमा")

/** The name to show for one that was saved by an earlier version, or sent by a phone that still has one. A name somebody chose stays as it is. */
fun guideName(saved: String) = OLD_NAMES[saved] ?: saved
