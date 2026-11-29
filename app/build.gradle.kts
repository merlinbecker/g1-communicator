plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val vendorAssets = rootProject.layout.projectDirectory.dir("vendor/pocket-concierge-assets")

// liblc3 + JNI-Brücke zusätzlich für den Rechner bauen, damit Unit-Tests die echte Dekodierung prüfen (cc nötig).
// Ohne -lm: Mathefunktionen kommen aus der laufenden JVM, das vermeidet glibc-Versionskonflikte.
val hostLc3Dir = layout.buildDirectory.dir("hostLc3")
val hostLc3 = tasks.register<Exec>("hostLc3") {
    val cpp = file("src/main/cpp")
    val javaHome = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(17) }
        .map { it.metadata.installationPath.asFile.absolutePath }
    val mac = System.getProperty("os.name").startsWith("Mac")
    val out = hostLc3Dir.map { it.file(if (mac) "libg1lc3.dylib" else "libg1lc3.so").asFile }
    inputs.dir(cpp)
    outputs.dir(hostLc3Dir)
    doFirst { hostLc3Dir.get().asFile.mkdirs() }
    executable = "cc"
    argumentProviders += CommandLineArgumentProvider {
        val jh = javaHome.get()
        listOf(
            "-O2", "-std=c11", "-shared", "-fPIC",
            "-I$jh/include", "-I$jh/include/" + (if (mac) "darwin" else "linux"),
            "-I${cpp}/liblc3/include", "-I${cpp}/liblc3",
            "-o", out.get().absolutePath,
            "${cpp}/lc3_jni.c",
        ) + fileTree("${cpp}/liblc3") { include("*.c") }.files.map { it.absolutePath }.sorted()
    }
}

android {
    namespace = "de.pocketconcierge.g1"
    // 37.1: okhttp 5.5 und androidx verlangen mindestens API 37.1 zum Kompilieren
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "de.pocketconcierge.g1"
        // minSdk 29: BLE mit 2 Verbindungen, Foreground-Service-Typen und Scoped Storage; siehe ADR-002
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        externalNativeBuild {
            cmake {
                cFlags += listOf("-O2", "-std=c11")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.31.6"
        }
    }

    sourceSets {
        getByName("main") {
            // Tileset und Schrift aus dem Server-Repo (Kopie), als Assets fonts/… und tilemap/… im APK
            assets.directories.add(vendorAssets.asFile.path)
        }
    }

    testOptions {
        unitTests.all {
            it.systemProperty("g1.assets", vendorAssets.asFile.absolutePath)
            it.systemProperty("g1.golden", file("src/test/resources/golden").absolutePath)
            it.systemProperty("g1.demoBmp", file("src/test/resources/demo").absolutePath)
            it.systemProperty("g1.lc3Vector", file("src/androidTest/assets/sine440_16k_10ms.lc3").absolutePath)
            it.systemProperty("java.library.path", hostLc3Dir.get().asFile.absolutePath)
            it.dependsOn(hostLc3)
            it.systemProperty("g1.updateGolden", (project.findProperty("g1.updateGolden") ?: "false").toString())
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        // Vorgaben des Auftrags legen die Versionen fest; neuere Versionen sind kein Fehler
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }

    packaging {
        resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}")
    }
}

// Lizenztexte fremder Teile als Assets unter licenses/ (Lizenz-Bildschirm der App)
abstract class LicenseAssetsTask : DefaultTask() {
    /** Zielname → Quelldatei */
    @get:Input abstract val names: ListProperty<String>
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val files: ListProperty<RegularFile>
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction fun copy() {
        val dir = outputDir.get().asFile.resolve("licenses")
        dir.deleteRecursively()
        dir.mkdirs()
        names.get().zip(files.get()).forEach { (n, f) -> f.asFile.copyTo(dir.resolve(n), overwrite = true) }
    }
}

val licenseAssets = tasks.register<LicenseAssetsTask>("licenseAssets") {
    val root = rootProject.layout.projectDirectory
    val entries = buildList {
        add("MIT-g1-communicator.txt" to root.file("LICENSE"))
        root.dir("LICENSES").asFile.listFiles().orEmpty().sortedBy { it.name }
            .forEach { add(it.name to root.file("LICENSES/${it.name}")) }
        add("OFL-1.1-pocket-8x16.txt" to vendorAssets.file("fonts/LICENSE-OFL.txt"))
        add("liblc3-NOTICE.txt" to layout.projectDirectory.file("src/main/cpp/liblc3/NOTICE"))
    }
    names.set(entries.map { it.first })
    files.set(entries.map { it.second })
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(licenseAssets, LicenseAssetsTask::outputDir)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)
    implementation(libs.okhttp.sse)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
