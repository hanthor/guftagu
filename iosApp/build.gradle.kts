import java.time.Duration

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(21)
    // Only for testing without a Mac what needs no iPhone.
    jvm { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    // Xcode builds this framework and links it into the app; see iosApp.xcodeproj.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { it.binaries.framework { baseName = "GuftaguApp"; isStatic = true } }
    sourceSets {
        commonMain.dependencies {
            implementation(project(":ui"))
        }
        jvmTest.dependencies {
            implementation(kotlin("test-junit"))
        }
        iosTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
// Where the content is. A simulator passes on only what begins with SIMCTL_CHILD_, without that beginning.
tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest>().configureEach {
    val app = rootProject.file("app/src/main")
    inputs.files(rootProject.fileTree("app/src/main/assets")).withPathSensitivity(PathSensitivity.RELATIVE)
    environment("SIMCTL_CHILD_APP", app.path)
    testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
}
tasks.named<Test>("jvmTest") {
    val plist = file("iosApp/Info.plist")
    inputs.file(plist)
    systemProperty("plist", plist.path)
    val properties = rootProject.file("gradle.properties")
    inputs.file(properties)
    systemProperty("properties", properties.path)
    // UiTestsSetupTest reads how Xcode is set up.
    inputs.files("iosApp.xcodeproj/project.pbxproj", "iosApp.xcodeproj/xcshareddata/xcschemes/iosApp.xcscheme", fileTree("iosAppUITests"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

// The app's framework is linked, and its UI tests run, after :core's tests have freed their simulator. Neither after those failed, so that the log ends with why.
tasks.matching { it.name == "linkDebugFrameworkIosSimulatorArm64" || it.name == "iosSimulatorArm64Test" || it.name == "iosUiTest" }.configureEach {
    mustRunAfter(":core:iosSimulatorShutdown")
    val graph = gradle.taskGraph
    onlyIf("The core tests didn't fail") { graph.allTasks.none { it.path == ":core:iosSimulatorArm64Test" && it.state.failure != null } }
}

// What the app does with its notifications, in a test of its own. After the :ui tests, which free their simulator before the app's UI tests need one.
tasks.matching { it.name == "iosSimulatorArm64Test" }.configureEach { mustRunAfter(":ui:iosSimulatorArm64Test") }
tasks.matching { it.name == "iosUiTest" }.configureEach { mustRunAfter("iosSimulatorArm64Test") }

// The real app's UI tests (iosAppUITests), on a simulator. The check on every push gets them after the :ui tests; see ui/build.gradle.kts.
tasks.register<Exec>("iosUiTest") {
    val mac = System.getProperty("os.name").startsWith("Mac")
    onlyIf("Xcode needs a Mac") { mac }
    // Xcode runs Gradle to build the app's framework. Built here first, that inner run finds it done and needs little time or memory.
    if (mac) dependsOn("linkDebugFrameworkIosSimulatorArm64")
    mustRunAfter(":ui:iosSimulatorArm64Test")
    timeout.set(Duration.ofMinutes(20))
    val derived = layout.buildDirectory.dir("ui-tests").get().asFile
    val xcodeProject = file("iosApp.xcodeproj")
    val results = derived.resolve("tests.xcresult")
    fun xcrun(vararg args: String) = ProcessBuilder("xcrun", *args).redirectError(ProcessBuilder.Redirect.INHERIT).start().let { p ->
        p.inputStream.bufferedReader().readText().also { check(p.waitFor() == 0) { "xcrun ${args.joinToString(" ")} failed" } }
    }
    // Failed below instead, after saying why.
    isIgnoreExitValue = true
    doFirst {
        // xcodebuild won't write over the last run's.
        results.deleteRecursively()
        fun version(v: String) = v.trim().split('.', '-').let { it[0].toInt() * 100 + (it.getOrNull(1)?.toInt() ?: 0) }
        // Xcode can't test on a simulator newer than its own SDK, and the app needs 18.4.
        val sdk = version(xcrun("--sdk", "iphonesimulator", "--show-sdk-version"))
        val devices = (groovy.json.JsonSlurper().parseText(xcrun("simctl", "list", "devices", "available", "-j")) as Map<*, *>)["devices"] as Map<*, *>
        val phone = devices.entries.mapNotNull { (runtime, list) ->
            val v = version((runtime as String).substringAfter("SimRuntime.iOS-", "").ifEmpty { return@mapNotNull null })
            val iPhone = (list as List<*>).map { it as Map<*, *> }.lastOrNull { (it["name"] as String).startsWith("iPhone") } ?: return@mapNotNull null
            if (v in 1804..sdk) v to iPhone["udid"] as String else null
        }.maxByOrNull { it.first }?.second ?: error("No iPhone simulator with iOS 18.4 or later that this Xcode can test on")
        commandLine("xcodebuild", "-quiet", "-project", xcodeProject.path, "-scheme", "iosApp", "-destination", "id=$phone",
            "-derivedDataPath", derived.path, "-resultBundlePath", results.path, "-parallel-testing-enabled", "NO", "-test-timeouts-enabled", "YES", "-default-test-execution-time-allowance", "180",
            "ARCHS=arm64", "CODE_SIGNING_ALLOWED=NO", "test")
    }
    // Replaced above, once the simulator is known.
    commandLine("xcodebuild")
    doLast {
        val exit = executionResult.get().exitValue
        if (exit == 0) return@doLast
        // With -quiet the log names the tests that failed but not why. Said last, so that the end of a long log has it.
        val why = runCatching {
            val summary = groovy.json.JsonSlurper().parseText(xcrun("xcresulttool", "get", "test-results", "summary", "--path", results.path)) as Map<*, *>
            (summary["testFailures"] as List<*>).map { it as Map<*, *> }.joinToString("") { "\n${it["testName"]}: ${it["failureText"]}" }
        }.getOrElse { "\nThe reasons couldn't be read: ${it.message}" }
        throw GradleException("The app's UI tests failed: xcodebuild exited with $exit$why")
    }
}
