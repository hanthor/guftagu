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
    }
}
tasks.named<Test>("jvmTest") {
    val plist = file("iosApp/Info.plist")
    inputs.file(plist)
    systemProperty("plist", plist.path)
    val properties = rootProject.file("gradle.properties")
    inputs.file(properties)
    systemProperty("properties", properties.path)
}
