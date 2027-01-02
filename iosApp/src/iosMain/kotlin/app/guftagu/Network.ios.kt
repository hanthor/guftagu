@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Network.*
import platform.darwin.dispatch_get_main_queue

/** Follows the phone's connection for as long as the app runs. */
class Network {
    /** Written on the main thread; read by the screens, and by the download queue on its own thread. */
    private val followed = LatestConnection()
    val now get() = followed.now
    private val monitor = nw_path_monitor_create()

    /** [first] runs once, on the main thread, when the phone first says what the connection is. */
    fun start(first: () -> Unit) {
        var heard = false
        nw_path_monitor_set_update_handler(monitor) { path ->
            followed.now = Connection(nw_path_get_status(path) == nw_path_status_satisfied, nw_path_is_expensive(path), nw_path_is_constrained(path))
            if (!heard) { heard = true; first() }
        }
        nw_path_monitor_set_queue(monitor, dispatch_get_main_queue())
        nw_path_monitor_start(monitor)
    }
}
