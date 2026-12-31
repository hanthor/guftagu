package app.guftagu

import kotlin.test.*

/** The web's index has its own writer and reader, so what a stretch was cut from is checked through both. */
class WebCutFromTest {
    private val own = Content { testFiles.getValue(it) }.clips
    private fun block(id: String, from: String? = null) = "# $id | 1 | Food | Delhi | Woman | 30.0\n" + from?.let { "< $it\n" }.orEmpty() + "= 0 | 30 | کیا | क्या | | \n"
    private val text = listOf(block("long"), block("one", "long"), block("other")).joinToString("\n")
    private val index = (listOf("%test|Test|urdu") + lines(text, testFiles.getValue("common.txt"), "", { 1 })).joinToString("\n")
    /** A learner who has heard the app's own, lately, and what [also] adds. */
    private fun web(also: Store.() -> Unit): Web {
        var saved: String? = null
        Store(null, { 100L }) { saved = it }.apply { own.forEach { finished["clip:${it.id}"] = 95L }; also(); update { it.copy(level = 3) } }
        return Web({ testFiles[it] ?: "" }, index, "", saved, { 100.0 }, {})
    }
    private fun Web.offered(): List<String> { val n = next(); return listOf(n.today.id as String) + (n.ahead as Array<dynamic>).map { it.id as String } }
    private fun check(web: Web) {
        for (loaded in listOf(false, true)) {
            if (loaded) web.texts(text)
            val got = web.offered()
            assertTrue("other" in got && "long" !in got, "text loaded: $loaded, $got")
        }
    }

    @Test fun aRecordingWithAHeardStretchIsNotOffered() = check(web { finished["clip:one"] = 95L })

    @Test fun norWhenTheStretchWasThenHidden() = check(web { finished["clip:one"] = 95L; heard["one"] = Heard(fault = Fault.SOUND) })
}
