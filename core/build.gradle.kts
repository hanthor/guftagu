import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
}

/** Files as Kotlin: a map called [name] from each one's name to its text. */
fun TaskContainer.texts(name: String, vararg trees: FileCollection, visible: String = "") = registering {
    val from = files(trees); val out = layout.buildDirectory.dir("generated/$name")
    inputs.files(from); outputs.dir(out)
    doLast {
        fun quote(s: String) = s.map { if (it.code in 32..126 && it !in "\"\\$") "$it" else "\\u%04x".format(it.code) }.joinToString("", "\"", "\"")
        out.get().file("${name.replaceFirstChar(Char::uppercase)}.kt").asFile.writeText("package app.guftagu\n\n${visible}val $name: Map<String, String> = mapOf(\n" + from.files.sorted().joinToString(",\n") { f ->
            // A constant may hold at most 64 KB.
            "\"${f.name}\" to listOf<String>(" + f.readText().chunked(8000).joinToString(",\n") { quote(it) } + ").joinToString(\"\")"
        } + ")\n")
    }
}
/** Content and test files for jsTest; phoneTest reads them lazily from disk so native compilation stays small. */
val testFiles by tasks.texts("testFiles", rootProject.fileTree("app/src/main/assets/languages/ur") { include("*.txt") }, fileTree("src/commonTest/data"), fileTree("src/texts"), visible = "actual ")
/** What the phone apps carry inside them and the web version fetches: see HeldTexts.kt. */
val phoneTexts by tasks.texts("phoneTexts", fileTree("src/texts"), visible = "internal ")

kotlin {
    jvmToolchain(21)
    jvm { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    js { // for web/
        useEsModules()
        nodejs { testTask { useMocha { timeout = "60s" } } }
        binaries.executable()
    }
    iosArm64()
    // Only the tests are optimised: unoptimised, they run so slowly on a simulator that the check on every push runs out of time.
    iosSimulatorArm64 { binaries.getTest(NativeBuildType.DEBUG).optimized = true }
    // What both phones share but a browser can't do, such as unpacking downloads, goes in phoneMain.
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate { common { group("phone") { withJvm(); group("ios") { withIos() } } } }
    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.compose.runtime:runtime:1.9.1")
            api("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
        }
        named("phoneMain") { kotlin.srcDir(phoneTexts); dependencies { api("com.squareup.okio:okio:3.16.4") } }
        commonTest { dependencies { implementation(kotlin("test")) } }
        jsTest { kotlin.srcDir(testFiles) }
    }
}

// The typeface the pictures in notifications are drawn in, and the recordings that are played. A simulator passes on only what begins with SIMCTL_CHILD_, without that beginning.
tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest>().configureEach {
    val font = rootProject.file("app/src/main/res/font/noto_nastaliq.ttf")
    inputs.file(font).withPathSensitivity(PathSensitivity.NONE)
    environment("SIMCTL_CHILD_NASTALIQ", font.path)
    val voices = rootProject.file("app/src/main/assets/languages/ur/voices")
    inputs.file(voices.resolve("cinema.ogg")).withPathSensitivity(PathSensitivity.NONE)
    environment("SIMCTL_CHILD_VOICES", voices.path)
    inputs.files(rootProject.fileTree("app/src/main/assets/languages/ur") { include("*.txt") }, fileTree("src/commonTest/data"), fileTree("src/texts"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
    environment("SIMCTL_CHILD_ROOT", rootProject.projectDir.path)
    // Says why a test failed, not only where.
    testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
}

// Sound needs the simulator's services, which Kotlin's usual way of running tests, without booting it, leaves out.
tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>().configureEach {
    standalone.set(false)
    // Boots it if need be, and waits until it is ready.
    doFirst { check(ProcessBuilder("xcrun", "simctl", "bootstatus", device.get(), "-b").inheritIO().start().waitFor() == 0) { "The simulator didn't boot" } }
}

// The booted simulator takes memory that linking and testing the app need next. A finalizer, so that a failed test frees it too.
val iosSimulatorShutdown by tasks.registering {
    val mac = System.getProperty("os.name").startsWith("Mac")
    onlyIf("Simulators need a Mac") { mac }
    val device = tasks.named<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>("iosSimulatorArm64Test").flatMap { it.device }
    // Only tidying, so a shutdown that fails, say of a simulator that never booted, doesn't fail the build.
    doLast { runCatching { ProcessBuilder("xcrun", "simctl", "shutdown", device.get()).inheritIO().start().waitFor() } }
}
tasks.matching { it.name == "iosSimulatorArm64Test" }.configureEach { finalizedBy(iosSimulatorShutdown) }

// So that the check on every push, which runs this on a simulator, tests the shared screens there too.
tasks.matching { it.name == "iosSimulatorArm64Test" }.configureEach { finalizedBy(":ui:iosSimulatorArm64Test") }

// IPhoneFilesTest compares what the iPhone app reads with what Xcode puts in it.
tasks.named<Test>("jvmTest") {
    systemProperty("guftagu.root", rootProject.projectDir.path)
    inputs.files(rootProject.fileTree("app/src/main/assets"), rootProject.fileTree("app/src/main/res/font"),
        fileTree("src/commonTest/data"), fileTree("src/texts"),
        rootProject.files("library/titles.txt", "library/catalog.json", "iosApp/iosApp.xcodeproj/project.pbxproj", "iosApp/src/iosMain/kotlin/app/guftagu/Main.kt", "core/src/iosMain/kotlin/app/guftagu/ClipPlayer.kt"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
