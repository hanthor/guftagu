package app.guftagu

import java.io.File
import kotlin.test.*

/** That the UI tests of the real iPhone app are run by testing, and are left out of what is installed or sent to TestFlight. */
class UiTestsSetupTest {
    // Gradle runs this in iosApp/.
    private val project = File("iosApp.xcodeproj/project.pbxproj").readText()
    private val scheme = File("iosApp.xcodeproj/xcshareddata/xcschemes/iosApp.xcscheme").readText()

    private val target = Regex("(\\w{24}) /\\* iosAppUITests \\*/ = \\{\\s*isa = PBXNativeTarget;").find(project)?.groupValues?.get(1)

    @Test fun theProjectHasAUiTestingTarget() {
        assertNotNull(target, "no iosAppUITests target")
        assertTrue("com.apple.product-type.bundle.ui-testing" in project)
        assertTrue("TEST_TARGET_NAME = iosApp;" in project)
        val sources = File("iosAppUITests").listFiles { f -> f.extension == "swift" }.orEmpty()
        assertTrue(sources.isNotEmpty(), "no tests in iosApp/iosAppUITests")
        sources.forEach { assertTrue("${it.name} in Sources */" in project, "${it.name} isn't compiled") }
    }

    @Test fun testingRunsItAndBuildingForUseLeavesItOut() {
        val id = assertNotNull(target)
        assertTrue(id in scheme.substringAfter("<TestAction", "").substringBefore("</TestAction>"), "the scheme doesn't test it")
        assertFalse(id in scheme.substringAfter("<BuildAction").substringBefore("</BuildAction>"), "it would be built into the app's archive")
    }
}
