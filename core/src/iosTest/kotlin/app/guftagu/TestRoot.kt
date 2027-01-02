package app.guftagu

import platform.Foundation.NSProcessInfo

internal actual fun testRoot(): String =
    NSProcessInfo.processInfo.environment["ROOT"] as? String ?: error("Missing SIMCTL_CHILD_ROOT")
