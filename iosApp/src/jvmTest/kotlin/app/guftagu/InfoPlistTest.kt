package app.guftagu

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import org.w3c.dom.Element

class InfoPlistTest {
    /** The plist's keys and the text of their values. */
    private val info = DocumentBuilderFactory.newInstance().apply {
        // Don't go online for Apple's definition of the format.
        setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
    }.newDocumentBuilder().parse(File(System.getProperty("plist"))).documentElement.getElementsByTagName("dict").item(0).childNodes
        .let { nodes -> (0 until nodes.length).map(nodes::item).filterIsInstance<Element>() }
        .chunked(2).associate { (key, value) -> key.textContent to value.textContent }

    @Test fun `iOS gives the same reasons for each permission as the shared code`() =
        assertEquals(Prompts.reasons, info.filterKeys { it.endsWith("UsageDescription") })
}
