plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
// Optional ASCII build path for Windows JVM test workers in a Cyrillic checkout.
providers.environmentVariable("OHMLETTE_BUILD_DIR").orNull?.let { layout.buildDirectory.set(file(it)) }
android {
    namespace = "ua.chyzhevskyi.ohmlette"
    compileSdk = 37
    defaultConfig {
        applicationId = "ua.chyzhevskyi.ohmlette"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "ua.chyzhevskyi.ohmlette.history.HistoryInstrumentation"
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
val stageKeval by tasks.registering(Copy::class) {
    from("libs/keval-jvm-2.0.1.jar")
    into(layout.buildDirectory.dir("vendor"))
}
dependencies {
    implementation(files(layout.buildDirectory.file("vendor/keval-jvm-2.0.1.jar")).builtBy(stageKeval))
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.12.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
