package app.guftagu

// Made from the files by core/build.gradle.kts.
internal actual fun heldText(name: String): String = phoneTexts.getValue(name)
internal actual fun holdsText(name: String) = name in phoneTexts
