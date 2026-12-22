import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.kxml2)
    implementation(libs.org.json)
    implementation(libs.vlcj)
    implementation(libs.reorderable)
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}

// Playlist, guide and Xtream parsing are plain Kotlin. The desktop app compiles those files
// and leaves the Android UI, player and preferences out.
val sharedData = fileTree(rootProject.file("app/src/main/java/com/sdaza/iptv/data")) {
    include(
        "Models.kt",
        "M3uParser.kt",
        "M3uWriter.kt",
        "XtreamApi.kt",
        "EpgParser.kt",
        "Catchup.kt",
        "Ordering.kt",
        "AdultGroups.kt",
        "Backup.kt",
        "ShortNames.kt",
        "SavedLists.kt",
        "PlaylistChanges.kt",
    )
}

tasks.named<KotlinCompile>("compileKotlin") {
    source(sharedData)
}

// The Mac app takes the Android app's version, so the two don't drift apart.
val appVersion: String = Regex("versionName = \"([^\"]+)\"")
    .find(rootProject.file("app/build.gradle.kts").readText())!!.groupValues[1]

compose.desktop {
    application {
        mainClass = "com.sdaza.iptv.desktop.MainKt"
        jvmArgs += "-Dziptv.version=$appVersion"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg)
            // gson and vlcj (JNA) need these beyond the default runtime.
            modules("java.instrument", "java.sql", "jdk.unsupported")
            packageName = "ziptv"
            packageVersion = "$appVersion.0"
            description = "IPTV player"
            vendor = "sdaza"
            macOS {
                bundleID = "com.sdaza.iptv"
                dockName = "ziptv"
                minimumSystemVersion = "12.0"
                iconFile.set(project.file("icons/ziptv.icns"))
            }
        }
    }
}
