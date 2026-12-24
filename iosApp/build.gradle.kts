plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(21)
    // Xcode builds this framework and links it into the app; see iosApp.xcodeproj.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { it.binaries.framework { baseName = "GuftaguApp"; isStatic = true } }
    sourceSets {
        commonMain.dependencies {
            implementation(project(":ui"))
        }
    }
}
