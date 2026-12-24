@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import kotlinx.cinterop.ExperimentalForeignApi
import platform.WebKit.WKAudiovisualMediaTypeNone
import kotlin.test.*

/** The browser view around YouTube's player. No test here makes the view itself, which needs an app around it, or goes near the network. */
class VideoPageTest {
    private val link = "https://www.youtube.com/watch?v=abcDEF123_-"

    @Test fun onlyOurOwnPageLoadsAndOnlyOnce() {
        for (own in listOf(YouTube.APP, YouTube.APP + "/")) assertEquals(Way.ON, way(own, main = true, first = true), own)
        assertEquals(Way.OUT, way(YouTube.APP, main = true, first = false))
        for (first in listOf(true, false)) assertEquals(Way.OUT, way(link, main = true, first), "$first")
        assertEquals(Way.OUT, way(YouTube.APP + ".example/", main = true, first = true), "someone else's address")
    }

    @Test fun thePlayersOwnFramesGoOn() {
        for (url in listOf("https://www.youtube-nocookie.com/embed/abcDEF123_-", "about:blank", "")) assertEquals(Way.ON, way(url, main = false, first = false), url)
    }

    @Test fun aNewWindowOpensOutside() {
        for (first in listOf(true, false)) for (url in listOf(link, "HTTPS://www.youtube.com/", YouTube.APP)) assertEquals(Way.OUT, way(url, main = null, first), url)
    }

    @Test fun nothingButHttpsOpensOutside() {
        for (url in listOf("http://www.youtube.com/", "youtube://abc", "tel:123", "file:///etc/hosts", "javascript:go()", "about:blank", "https:", "")) for (main in listOf(true, null)) assertEquals(Way.NOWHERE, way(url, main, first = true), "$url $main")
    }

    @Test fun thePlayerStoresNothingAndPlaysInThePage() {
        val setup = playerSetup()
        assertFalse(setup.websiteDataStore.persistent); assertTrue(setup.allowsInlineMediaPlayback)
        assertEquals(WKAudiovisualMediaTypeNone, setup.mediaTypesRequiringUserActionForPlayback)
    }
}
