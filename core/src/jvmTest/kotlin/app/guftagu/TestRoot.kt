package app.guftagu

internal actual fun testRoot(): String = System.getProperty("guftagu.root") ?: ".."
