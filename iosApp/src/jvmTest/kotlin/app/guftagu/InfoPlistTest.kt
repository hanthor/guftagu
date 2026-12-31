package app.guftagu

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.w3c.dom.Element

class InfoPlistTest {
    /** The plist's keys and the text of their values. */
    private val info = DocumentBuilderFactory.newInstance().apply {
        // Don't go online for Apple's definition of the format.
        setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
    }.newDocumentBuilder().parse(File(System.getProperty("plist"))).documentElement.getElementsByTagName("dict").item(0).childNodes
        .let { nodes -> (0 until nodes.length).map(nodes::item).filterIsInstance<Element>() }
        .chunked(2).associate { (key, value) -> key.textContent to value.textContent }

    /** The strings of an array in the plist. */
    private fun strings(key: String) = info[key].orEmpty().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

    /** Without audio, iOS stops the listening shelf when the phone is locked. Without fetch, it never wakes the app to plan reminders. */
    @Test fun `the app may play sound and refresh in the background`() = assertEquals(listOf("audio", "fetch"), strings("UIBackgroundModes"))

    /** iOS refuses to register a task whose identifier isn't listed. */
    @Test fun `the refresh that plans reminders is permitted`() {
        val swift = File(System.getProperty("swift")).readText()
        val registered = Regex("static let identifier = \"([^\"]+)\"").find(swift)?.groupValues?.get(1)
        assertEquals(listOf(registered), strings("BGTaskSchedulerPermittedIdentifiers"))
        assertTrue("register(forTaskWithIdentifier: Refresh.identifier" in swift && "didFinishLaunchingWithOptions" in swift, "registered at launch")
        assertTrue("MainKt.refreshReminders()" in swift && "setTaskCompleted" in swift)
    }

    @Test fun `iOS gives the same reasons for each permission as the shared code`() =
        assertEquals(Prompts.reasons, info.filterKeys { it.endsWith("UsageDescription") })
}
