import javax.inject.Inject

plugins {
    id("com.android.application") version "9.5.3"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.10"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10"
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

abstract class CopyLicenseAssets : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val rootFiles: ConfigurableFileCollection

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val licensesDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val fs: FileSystemOperations

    @TaskAction
    fun copy() {
        fs.sync {
            from(rootFiles)
            from(licensesDir) { into("LICENSES") }
            into(outputDir)
        }
    }
}

android {
    buildTypes.configureEach { vcsInfo.include = false }
    namespace = "org.mensaplan.app"
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    compileSdk = 37
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    defaultConfig {
        applicationId = "org.mensaplan.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionName = "1.4.0"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
}

androidComponents {
    onVariants { variant ->
        val copyLicenses = tasks.register<CopyLicenseAssets>(
            "copy${variant.name.replaceFirstChar(Char::uppercase)}LicenseAssets"
        ) {
            rootFiles.from(
                layout.projectDirectory.file("LICENSE"),
                layout.projectDirectory.file("NOTICE.md"),
                layout.projectDirectory.file("PRIVACY.md"),
                layout.projectDirectory.file("DEPENDENCIES.txt")
            )
            licensesDir.set(layout.projectDirectory.dir("LICENSES"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(
            copyLicenses,
            CopyLicenseAssets::outputDir
        )
    }
}

val appCode = requireNotNull(android.defaultConfig.versionCode)
val appVersion = requireNotNull(android.defaultConfig.versionName)
val metadataRoot = layout.projectDirectory.dir("fastlane/metadata/android")

val checkFdroidMetadata = tasks.register("checkFdroidMetadata") {
    group = "verification"
    doLast {
        for (locale in listOf("de-DE", "en-US")) {
            val metadataDir = metadataRoot.dir(locale)
            for (name in listOf("title", "short_description", "full_description", "changelogs/$appCode")) {
                val file = metadataDir.file("$name.txt").asFile
                check(file.isFile && file.readText().isNotBlank()) { "Fehlender Text in $file" }
            }
            check(metadataDir.file("short_description.txt").asFile.readText().trim().length <= 80)
            check(metadataDir.file("changelogs/$appCode.txt").asFile.readText().trim().length <= 500)
            check(metadataDir.file("full_description.txt").asFile.readText().trim().length <= 4000)
            check(metadataDir.file("title.txt").asFile.readText().trim() == "Mahlzeit")
            check(metadataDir.file("images/icon.png").asFile.isFile)
            check(metadataDir.dir("images/phoneScreenshots").asFile.listFiles().orEmpty().count { it.extension == "png" } >= 2)
        }
        println("F-Droid-Texte für $appVersion ($appCode) vorhanden")
    }
}

tasks.named("check") { dependsOn(checkFdroidMetadata) }
tasks.withType<Test>().configureEach {
    for ((key, value) in System.getProperties()) {
        val name = key.toString()
        if (name.startsWith("dishAudit.")) systemProperty(name, value.toString())
    }
}
