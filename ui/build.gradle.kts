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
        // In commonTest they would also run as Android unit tests.
        jvmTest {
            kotlin.srcDir("src/fakes/kotlin")
            dependencies {
                implementation(kotlin("test-junit"))
                implementation(compose.desktop.uiTestJUnit4)
                implementation(compose.desktop.currentOs)
            }
        }
        iosTest {
            kotlin.srcDir("src/fakes/kotlin")
            dependencies {
                implementation(kotlin("test"))
                @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
                implementation(compose.uiTest)
            }
        }
    }
}
tasks.named<Test>("jvmTest") {
    val app = rootProject.file("app/src/main")
    inputs.dir(app.resolve("assets")); inputs.dir(app.resolve("res/font"))
    systemProperty("app", app.path)
    // The made-up second language, which core's tests keep.
    val bn = rootProject.file("core/src/jvmTest/resources/languages/bn")
    inputs.dir(bn); systemProperty("bn", bn.path)
}
// Where the content and the typefaces are. A simulator passes on only what begins with SIMCTL_CHILD_, without that beginning.
tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest>().configureEach {
    val app = rootProject.file("app/src/main")
    inputs.files(rootProject.fileTree("app/src/main/assets"), rootProject.fileTree("app/src/main/res/font")).withPathSensitivity(PathSensitivity.RELATIVE)
    environment("SIMCTL_CHILD_APP", app.path)
}
// After :core's tests have freed their simulator. Not after they failed, so that the log ends with why.
tasks.matching { it.name == "iosSimulatorArm64Test" }.configureEach {
    mustRunAfter(":core:iosSimulatorShutdown")
    val graph = gradle.taskGraph
    onlyIf("The core tests didn't fail") { graph.allTasks.none { it.path == ":core:iosSimulatorArm64Test" && it.state.failure != null } }
}
// So that the checks on every push, which run testDebugUnitTest, run these too.
tasks.matching { it.name == "testDebugUnitTest" }.configureEach { dependsOn("jvmTest") }

// So that the check on every push, which comes here from :core's tests, goes through the real app as well.
tasks.matching { it.name == "iosSimulatorArm64Test" }.configureEach { finalizedBy(":iosApp:iosSimulatorArm64Test", ":iosApp:iosUiTest") }
