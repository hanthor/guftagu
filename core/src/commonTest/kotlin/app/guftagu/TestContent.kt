package app.guftagu

expect val testFiles: Map<String, String>

/** Course content parsed once and shared across read-only tests. */
val testContent: Content by lazy { Content { testFiles.getValue(it) } }
