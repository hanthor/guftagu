package app.guftagu

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Each longer story's cover can be read, and a missing picture does no harm. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoversTest {
    @Test fun eachCoverOpens() {
        val app = ApplicationProvider.getApplicationContext<GuftaguApp>(); val phone = AndroidPhone(app, app.packs)
        app.content.tales.forEach { val i = phone.image("covers/${it.id}.jpg"); assertNotNull(it.id, i); if (it.credit!!.old) assertTrue(it.id, i!!.width in 560..720) else assertEquals(440, i!!.width) }
        assertEquals("none left over", app.content.tales.map { "${it.id}.jpg" }.toSet(), app.assets.list("${Language.folder()}/covers")!!.toSet())
        assertNull(phone.image("covers/none.jpg"))
    }
}
