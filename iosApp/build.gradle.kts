plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(21)
    // Only for testing the screens without a Mac.
    jvm { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    // Xcode builds this framework and links it into the app; see iosApp.xcodeproj.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { it.binaries.framework { baseName = "GuftaguApp"; isStatic = true } }
    sourceSets {
        commonMain.dependencies {
            implementation(project(":ui"))
        }
        jvmTest.dependencies {
            implementation(kotlin("test-junit"))
            implementation(compose.desktop.uiTestJUnit4)
            implementation(compose.desktop.currentOs)
        }
    }
}
tasks.named<Test>("jvmTest") {
    val app = rootProject.file("app/src/main")
    inputs.dir(app.resolve("assets")); inputs.dir(app.resolve("res/font"))
    systemProperty("app", app.path)
    val plist = file("iosApp/Info.plist")
    inputs.file(plist)
    systemProperty("plist", plist.path)
}
