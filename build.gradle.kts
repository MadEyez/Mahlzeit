import javax.inject.Inject

plugins {
    id("com.android.application") version "9.5.3"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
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
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    defaultConfig {
        applicationId = "org.mensaplan.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionName = "1.4.2"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:5.5.1")
    testImplementation("com.squareup.okhttp3:okhttp-tls:5.5.1")
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val libraries = variant.runtimeConfiguration.incoming.artifacts.resolvedArtifacts.map { artifacts ->
            artifacts.map { artifact ->
                val id = artifact.id.componentIdentifier
                check(id is ModuleComponentIdentifier) { "Keine Maven-Koordinaten für $id" }
                "${id.group}:${id.module}:${id.version}"
            }.distinct().sorted()
        }
        val inventory = layout.projectDirectory.file("DEPENDENCIES.txt")
        val report = layout.buildDirectory.file("reports/release-dependencies.txt")
        val checkReleaseDependencies = tasks.register("checkReleaseDependencies") {
            group = "verification"
            description = "Vergleicht DEPENDENCIES.txt mit den aufgelösten Release-Bibliotheken."
            inputs.property("libraries", libraries)
            inputs.file(inventory).withPathSensitivity(PathSensitivity.RELATIVE)
            outputs.file(report)
            doLast {
                val resolved = libraries.get()
                val listed = inventory.asFile.readLines()
                report.get().asFile.writeText(resolved.joinToString("\n", postfix = "\n"))
                check(listed == resolved) {
                    val duplicates = listed.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
                    buildString {
                        appendLine("DEPENDENCIES.txt weicht vom releaseRuntimeClasspath ab.")
                        val missing = resolved - listed
                        val extra = listed.toSet() - resolved.toSet()
                        if (missing.isNotEmpty()) appendLine("Fehlende Einträge: $missing")
                        if (extra.isNotEmpty()) appendLine("Überzählige Einträge: $extra")
                        if (duplicates.isNotEmpty()) appendLine("Doppelte Einträge: $duplicates")
                        if (listed != listed.sorted()) appendLine("Die Einträge sind nicht sortiert.")
                        append("Sortierte Liste zum Vergleich: ${report.get().asFile}")
                    }
                }
            }
        }
        tasks.named("check") { dependsOn(checkReleaseDependencies) }
    }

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
