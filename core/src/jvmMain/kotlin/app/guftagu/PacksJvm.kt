package app.guftagu

import okio.Path
import java.net.URI
import kotlin.concurrent.thread

internal actual fun lock() = object : Lock { override fun <T> hold(job: () -> T): T = synchronized(this) { job() } }
internal actual fun inBackground(job: () -> Unit) { thread(block = job) }
internal actual fun freeSpace(dir: Path) = dir.toFile().usableSpace
internal actual fun address(base: String, link: String) = URI(base).resolve(link).toString()
