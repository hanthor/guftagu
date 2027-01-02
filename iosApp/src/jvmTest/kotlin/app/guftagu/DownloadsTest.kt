package app.guftagu

import androidx.compose.runtime.snapshots.Snapshot
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DownloadsTest {
    @Test fun `iOS downloads from the same catalogue as Android`() =
        assertEquals(Properties().apply { File(System.getProperty("properties")).inputStream().use(::load) }.getProperty("guftagu.catalog"), CATALOG)

    private fun uses(connected: Boolean, expensive: Boolean = false, constrained: Boolean = false) =
        Connection(connected, expensive, constrained).let { it.unmetered to it.mobile }

    @Test fun `only a connection that is neither expensive nor in Low Data Mode is unmetered`() {
        assertEquals(true to false, uses(true))
        assertEquals(false to true, uses(true, expensive = true))
        assertEquals(false to true, uses(true, constrained = true))
        assertEquals(false to true, uses(true, expensive = true, constrained = true))
    }

    @Test fun `without a connection nothing is unmetered or mobile`() {
        for (expensive in listOf(false, true)) for (constrained in listOf(false, true))
            assertEquals(false to false, uses(false, expensive, constrained))
    }

    /** Or the warning about mobile data stays as it was when the page was drawn. */
    @Test fun `screens hear of a change of connection`() {
        val followed = LatestConnection()
        var read: Any? = null
        Snapshot.observe(readObserver = { read = it }) { followed.now }
        var changed = emptySet<Any>()
        val watch = Snapshot.registerApplyObserver { states, _ -> changed = states }
        try { followed.now = Connection(connected = true, expensive = true, constrained = false); Snapshot.sendApplyNotifications() } finally { watch.dispose() }
        assertTrue(read != null && read in changed)
    }
}
