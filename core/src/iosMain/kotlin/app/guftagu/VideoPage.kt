@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIColor
import platform.UIKit.UIScrollViewContentInsetAdjustmentBehavior
import platform.WebKit.*
import platform.darwin.NSObject

/** The iPhone's browser view, only for YouTube's player and gone with it. [page] can't call the app, and links in it open outside. Used on the main thread. */
class VideoPage(page: String) {
    val view = WKWebView(CGRectZero.readValue(), playerSetup())
    /** WebKit doesn't keep its delegates. This one doesn't know the view, so neither keeps the other alive. */
    private val guard = Guard()

    init {
        view.navigationDelegate = guard; view.UIDelegate = guard
        // The app's own back swipe goes on working over the player.
        view.allowsBackForwardNavigationGestures = false
        view.opaque = false; view.backgroundColor = UIColor.blackColor
        view.scrollView.run {
            backgroundColor = UIColor.blackColor; scrollEnabled = false
            contentInsetAdjustmentBehavior = UIScrollViewContentInsetAdjustmentBehavior.UIScrollViewContentInsetAdjustmentNever
        }
        view.loadHTMLString(page, baseURL = NSURL.URLWithString(YouTube.APP))
    }

    /** Runs [call] in the page. [answer] gets what it gave as text, or null if there is none. */
    fun run(call: String, answer: (String?) -> Unit) {
        if (guard.ended) answer(YouTube.FAILED)
        else view.evaluateJavaScript(call) { said, error -> answer(if (error == null) said as? String else null) }
    }
    fun rest() = run(YouTube.REST) {}

    fun close() {
        rest(); view.stopLoading()
        view.navigationDelegate = null; view.UIDelegate = null
        // The view itself goes only when Kotlin next tidies up. Until then it holds nothing of YouTube's.
        view.loadHTMLString("", baseURL = null)
    }
}

/** What the player stores is never written to the phone, and goes with the view. */
internal fun playerSetup() = WKWebViewConfiguration().apply {
    websiteDataStore = WKWebsiteDataStore.nonPersistentDataStore()
    allowsInlineMediaPlayback = true
    // The learner's tap was on the app's own button.
    mediaTypesRequiringUserActionForPlayback = WKAudiovisualMediaTypeNone
}

/** Where a page may lead: on in the player, out of the app, or nowhere. */
internal enum class Route { ON, OUT, NOWHERE }

/** Decides about a way to [url]. [main] is whether it would replace the whole page, or null if it asks for a new window. [first] is true until our own page has begun to load. */
internal fun way(url: String, main: Boolean?, first: Boolean) = when {
    main == false -> Route.ON
    main == true && first && url.trimEnd('/') == YouTube.APP -> Route.ON
    url.startsWith("https://", ignoreCase = true) -> Route.OUT
    else -> Route.NOWHERE
}

private class Guard : NSObject(), WKNavigationDelegateProtocol, WKUIDelegateProtocol {
    /** The page's own process is gone, so it will never answer again. */
    var ended = false; private set
    private var first = true

    /** Whether the player may go on to [url]. If not, it opens outside or not at all. */
    private fun lets(url: NSURL?, main: Boolean?): Boolean {
        val way = way(url?.absoluteString ?: "", main, first)
        if (way == Route.ON && main == true) first = false
        if (way == Route.OUT) UIApplication.sharedApplication.openURL(url!!, emptyMap<Any?, Any>(), null)
        return way == Route.ON
    }

    override fun webView(webView: WKWebView, decidePolicyForNavigationAction: WKNavigationAction, decisionHandler: (WKNavigationActionPolicy) -> Unit) = decisionHandler(
        if (lets(decidePolicyForNavigationAction.request.URL, decidePolicyForNavigationAction.targetFrame?.mainFrame)) WKNavigationActionPolicy.WKNavigationActionPolicyAllow
        else WKNavigationActionPolicy.WKNavigationActionPolicyCancel)

    override fun webView(webView: WKWebView, createWebViewWithConfiguration: WKWebViewConfiguration, forNavigationAction: WKNavigationAction, windowFeatures: WKWindowFeatures): WKWebView? {
        lets(forNavigationAction.request.URL, null)
        return null
    }

    override fun webViewWebContentProcessDidTerminate(webView: WKWebView) { ended = true }
}
