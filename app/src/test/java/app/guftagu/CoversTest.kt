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

    @Test fun eachBusyPictureOpens() {
        val app = ApplicationProvider.getApplicationContext<GuftaguApp>(); val phone = AndroidPhone(app, app.packs)
        for (p in Busy.PICTURES) { val img = phone.image(p.page); assertNotNull(p.id, img); assertEquals(p.id, 960 to 720, img!!.width to img.height) }
        assertEquals("none left over", Busy.PICTURES.map { "${it.id}.jpg" }.toSet(), app.assets.list("${Language.folder()}/busy")!!.toSet())
    }

    @Test fun eachWordlessPictureOpens() {
        val app = ApplicationProvider.getApplicationContext<GuftaguApp>(); val phone = AndroidPhone(app, app.packs)
        val expected = Wordless.STORIES.flatMap { s -> s.pages.map { "${s.id}-$it.jpg" } }.toSet()
        expected.forEach { f -> val img = phone.image("wordless/$f"); assertNotNull(f, img); assertEquals(f, 480, img!!.width) }
        assertEquals("none left over", expected, app.assets.list("${Language.folder()}/wordless")!!.toSet())
    }

    @Test fun eachStripOpens() {
        val app = ApplicationProvider.getApplicationContext<GuftaguApp>(); val phone = AndroidPhone(app, app.packs)
        val expected = Together.STRIPS.flatMap { s -> (1..4).map { "${s.id}-0$it.jpg" } }.toSet()
        expected.forEach { f -> val img = phone.image("strips/$f"); assertNotNull(f, img); assertEquals(f, 480, img!!.width) }
        assertEquals("none left over", expected, app.assets.list("${Language.folder()}/strips")!!.toSet())
    }
}
