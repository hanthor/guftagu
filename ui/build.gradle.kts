plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

android {
    namespace = "app.guftagu.ui"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(21)
    androidTarget { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    // Only for testing the screens without a phone.
    jvm { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    iosArm64()
    iosSimulatorArm64()
    sourceSets {
        commonMain.dependencies {
            api(project(":core"))
            api(compose.foundation)
            api(compose.material3)
            api(compose.materialIconsExtended)
            // Android's back button and gesture, and the iPhone's swipe from the edge.
            implementation("org.jetbrains.compose.ui:ui-backhandler:1.9.1")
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
}
// So that the checks on every push, which run testDebugUnitTest, run these too.
tasks.matching { it.name == "testDebugUnitTest" }.configureEach { dependsOn("jvmTest") }
