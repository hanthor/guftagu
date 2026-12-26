import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.guftagu"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.guftagu"
        minSdk = 26
        targetSdk = 36
        versionCode = 47
        versionName = "1.36"
        // Where the app looks for packs to download (an https catalog.json); empty hides downloads.
        buildConfigField("String", "CATALOG", "\"${providers.gradleProperty("guftagu.catalog").orElse("").get()}\"")
    }
    // The release key stays out of the repository; see "Signing" in the README. Without it, release builds use the debug key.
    val keyInfo = rootProject.file("signing/key.properties")
    if (keyInfo.exists()) signingConfigs.create("personal") {
        val p = Properties().apply { keyInfo.inputStream().use { load(it) } }
        storeFile = rootProject.file("signing/guftagu.jks")
        storePassword = p.getProperty("storePassword")
        keyAlias = p.getProperty("keyAlias")
        keyPassword = p.getProperty("keyPassword")
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("personal") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/catalog"))
    testOptions.unitTests.isIncludeAndroidResources = true
    testOptions.unitTests.all { it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2"); it.maxHeapSize = "2g"; it.maxParallelForks = 2; it.testLogging { events("failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL; showStandardStreams = true } }
}
kotlin { jvmToolchain(21); compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

// The catalogue of packs and the recordings' titles go in the app too, so that it can say what there is to download before going online.
val catalog by tasks.registering(Copy::class) { from(rootProject.file("library/catalog.json"), rootProject.file("library/titles.txt")); into(layout.buildDirectory.dir("generated/catalog")) }
tasks.named("preBuild") { dependsOn(catalog) }

dependencies {
    implementation(project(":ui"))
    implementation(platform("androidx.compose:compose-bom:2025.10.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("computer.iroh:iroh-android:2.0.0")
    implementation("com.k2fsa.sherpa.onnx:sherpa-onnx-static-link-onnxruntime:2.0.4@aar")
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.camera:camera-core:1.5.3")
    implementation("androidx.camera:camera-camera2:1.5.3")
    implementation("androidx.camera:camera-lifecycle:1.5.3")
    implementation("androidx.camera:camera-view:1.5.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation(platform("androidx.compose:compose-bom:2025.10.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
