package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Where the list of packs is. The same as `guftagu.catalog` in gradle.properties, which Android is built with. */
const val CATALOG = "https://raw.githubusercontent.com/hanthor/guftagu/main/library/catalog.json"

/** The phone's connection. [expensive] is mobile data or a hotspot; [constrained] is Low Data Mode. */
class Connection(connected: Boolean, expensive: Boolean, constrained: Boolean) {
    /** Whether a download may start by itself. */
    val unmetered = connected && !expensive && !constrained
    /** Whether to tell the learner that a download would use mobile data. */
    val mobile = connected && (expensive || constrained)

    companion object {
        /** Also what is known before the phone has said anything. */
        val NONE = Connection(connected = false, expensive = false, constrained = false)
    }
}

/** The connection as last heard of. A screen that has read it is drawn again when it changes. */
internal class LatestConnection {
    var now by mutableStateOf(Connection.NONE)
}
