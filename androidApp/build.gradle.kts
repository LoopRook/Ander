@file:Suppress("UnstableApiUsage")

import com.android.build.api.instrumentation.AsmClassVisitorFactory
import com.android.build.api.instrumentation.ClassContext
import com.android.build.api.instrumentation.ClassData
import com.android.build.api.instrumentation.FramesComputationMode
import com.android.build.api.instrumentation.InstrumentationParameters
import com.android.build.api.instrumentation.InstrumentationScope
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.testing.Test
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.util.Locale
import java.util.Properties
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

@CacheableTask
abstract class GenerateAndroidStringsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val catalogDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val kotlinReference = Regex("""(?<![\w.])R\.(string|plurals)\.(\w+)""")
        val xmlReference = Regex("""@(string|plurals)/(\w+)""")
        val required = sortedSetOf<String>()
        sources.files.sortedBy { it.path }.forEach { source ->
            val pattern = if (source.extension == "kt") kotlinReference else xmlReference
            pattern.findAll(source.readText()).forEach { match ->
                required += "${match.groupValues[1]}/${match.groupValues[2]}"
            }
        }
        val builder =
            DocumentBuilderFactory
                .newInstance()
                .apply {
                    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                }.newDocumentBuilder()

        fun entries(root: Element): List<Element> = (0 until root.childNodes.length).mapNotNull { root.childNodes.item(it) as? Element }

        fun key(element: Element) = "${element.tagName}/${element.getAttribute("name")}"

        val catalogs =
            catalogDirectory
                .get()
                .asFile
                .listFiles()
                .orEmpty()
                .filter { it.isDirectory && it.name.startsWith("values") }
                .sortedBy { it.name }
                .mapNotNull { directory ->
                    File(directory, "strings.xml").takeIf(File::isFile)?.let { file ->
                        val root = builder.parse(file).documentElement
                        // MetroLoop: T132. Ander's own strings (metroloop_*.xml) sit beside upstream's file.
                        val owners = entries(root).associateTo(mutableMapOf()) { key(it) to file.name }
                        directory
                            .listFiles { extra -> extra.name.startsWith("metroloop_") && extra.extension == "xml" }
                            .orEmpty()
                            .sortedBy { it.name }
                            .forEach { extra ->
                                entries(builder.parse(extra).documentElement).forEach { element ->
                                    val other = owners.put(key(element), extra.name)
                                    require(other == null) {
                                        "${directory.name}: ${key(element)} is in both $other and ${extra.name}"
                                    }
                                    root.appendChild(root.ownerDocument.importNode(element, true))
                                }
                            }
                        directory.name to root
                    }
                }
        val base = entries(catalogs.single { it.first == "values" }.second).associateBy(::key)
        require(required.all(base::containsKey)) {
            "Android references missing shared strings: ${required.filterNot(base::containsKey).joinToString()}"
        }
        val output = outputDirectory.get().asFile
        output.deleteRecursively()
        val transformer = TransformerFactory.newInstance().newTransformer()

        fun escapeAndroidText(node: Node) {
            if (node.nodeType == Node.TEXT_NODE || node.nodeType == Node.CDATA_SECTION_NODE) {
                // Android resources drop bare quotes; the shared catalogs store plain ' and " for Compose.
                node.nodeValue = node.nodeValue.replace("'", "\\u0027").replace("\"", "\\u0022")
            }
            for (index in 0 until node.childNodes.length) {
                escapeAndroidText(node.childNodes.item(index))
            }
        }
        catalogs.forEach { (qualifier, root) ->
            val document = builder.newDocument()
            val resources = document.importNode(root, false)
            document.appendChild(resources)
            entries(root).filter { key(it) in required }.forEach {
                val entry = document.importNode(it, true)
                escapeAndroidText(entry)
                resources.appendChild(entry)
            }
            val destination = File(output, "$qualifier/strings.xml")
            destination.parentFile.mkdirs()
            transformer.transform(DOMSource(document), StreamResult(destination))
        }
        logger.lifecycle("Generated Android catalog: ${required.size} keys in ${catalogs.size} resource directories")
    }
}

abstract class VerifyComposeResourcesTask : DefaultTask() {
    @get:InputDirectory
    abstract val apkDirectory: DirectoryProperty

    @get:Input
    abstract val resourceRoot: Property<String>

    @get:InputDirectory
    abstract val beatweaveLicenses: DirectoryProperty

    @TaskAction
    fun verify() {
        val apks =
            apkDirectory
                .get()
                .asFile
                .listFiles { file -> file.extension == "apk" }
                .orEmpty()
        require(apks.isNotEmpty()) { "No APKs found" }
        val root = resourceRoot.get()
        val licenses = beatweaveLicenses.get().asFile
        apks.forEach { file ->
            ZipFile(file).use { apk ->
                require(apk.getEntry("$root/values/strings.commonMain.cvr") != null) {
                    "Compose string resources are missing from ${file.name}"
                }
                licenses.walkTopDown().filter { it.isFile }.forEach {
                    val path = "$root/files/licenses/beatweave/${it.relativeTo(licenses).invariantSeparatorsPath}"
                    require(apk.getEntry(path) != null) { "$path is missing from ${file.name}" }
                }
            }
        }
    }
}

// navigation3-ui 1.3.0-alpha07 drops z-indices of settled scenes that AnimatedContent can still build
// transitions for, so NavDisplay's zIndices[key] throws NoSuchElementException. A missing z-index reads as 0.
abstract class NavDisplayZIndexFallback : AsmClassVisitorFactory<InstrumentationParameters.None> {
    override fun createClassVisitor(
        classContext: ClassContext,
        nextClassVisitor: ClassVisitor,
    ): ClassVisitor =
        object : ClassVisitor(Opcodes.ASM9, nextClassVisitor) {
            override fun visitMethod(
                access: Int,
                name: String?,
                descriptor: String?,
                signature: String?,
                exceptions: Array<out String>?,
            ): MethodVisitor =
                object : MethodVisitor(Opcodes.ASM9, super.visitMethod(access, name, descriptor, signature, exceptions)) {
                    override fun visitMethodInsn(
                        opcode: Int,
                        owner: String,
                        name: String,
                        descriptor: String,
                        isInterface: Boolean,
                    ) {
                        if (owner == "androidx/collection/MutableObjectFloatMap" && name == "get" &&
                            descriptor == "(Ljava/lang/Object;)F"
                        ) {
                            super.visitInsn(Opcodes.FCONST_0)
                            super.visitMethodInsn(opcode, owner, "getOrDefault", "(Ljava/lang/Object;F)F", isInterface)
                        } else {
                            super.visitMethodInsn(opcode, owner, name, descriptor, isInterface)
                        }
                    }
                }
        }

    override fun isInstrumentable(classData: ClassData): Boolean =
        classData.className.startsWith("androidx.navigation3.ui.NavDisplayKt__NavDisplayKt")
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    // MetroLoop: T92: Sentry Gradle plugin removed; Android builds upload nothing to Sentry.
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

composeCompiler {
    includeTraceMarkers.set(false)
}

val appVersion = providers.gradleProperty("appVersion").get()
// MetroLoop: app ID, display name, launcher icon and release asset name come from metroloop.properties (one place).
val branding =
    providers
        .fileContents(rootProject.layout.projectDirectory.file("metroloop.properties"))
        .asText
        .map { text -> Properties().apply { load(text.reader()) } }
        .get()

fun brand(key: String): String = branding.getProperty(key) ?: error("metroloop.properties is missing $key")
// The shared app_name string (a Compose resource, also shown on desktop) cannot read the file, so a mismatch fails the build instead.
val sharedAppName =
    DocumentBuilderFactory
        .newInstance()
        .apply { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        .newDocumentBuilder()
        .parse(rootProject.file("shared/src/commonMain/composeResources/values/strings.xml"))
        .getElementsByTagName("string")
        .let { nodes -> (0 until nodes.length).map { nodes.item(it) as Element }.firstOrNull { it.getAttribute("name") == "app_name" } }
        ?.textContent
        ?.trim()
check(sharedAppName == brand("displayName")) {
    "app_name in shared/.../values/strings.xml is \"$sharedAppName\" but metroloop.properties displayName is \"${brand("displayName")}\""
}
// The launcher icon must exist as a resource, so a typo in iconResource fails here and not at install time.
check(
    brand("iconResource").split("/").let { (type, name) ->
        rootProject.file("androidApp/src/main/res").listFiles { dir -> dir.name.startsWith(type) }.orEmpty().any { dir ->
            dir.listFiles { file -> file.nameWithoutExtension == name }.orEmpty().isNotEmpty()
        }
    },
) { "iconResource ${brand("iconResource")} in metroloop.properties has no matching file under androidApp/src/main/res" }
// Match isCrashReportingAvailable. Nightlies never initialize Sentry.
// MetroLoop: T92: still picks src/sentry/kotlin for standard release builds, which holds the no-op reporters.
val includeCrashReporting = '+' !in appVersion
val bundledLanguageXmlFactory =
    XMLInputFactory.newInstance().apply {
        setProperty(XMLInputFactory.SUPPORT_DTD, false)
        setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false)
    }

fun catalogHasEntries(catalog: File): Boolean =
    catalog.inputStream().buffered().use { stream ->
        val reader = bundledLanguageXmlFactory.createXMLStreamReader(stream)
        try {
            while (reader.hasNext()) {
                if (reader.next() == XMLStreamConstants.START_ELEMENT) {
                    val name = reader.localName
                    if (name == "string" || name == "plurals") return true
                }
            }
            false
        } finally {
            reader.close()
        }
    }
val bundledLanguageTags =
    rootProject
        .file("shared/src/commonMain/composeResources")
        .listFiles()
        .orEmpty()
        .asSequence()
        .filter { it.isDirectory && it.name.startsWith("values-") && it.name != "values-xml" }
        .filter { directory ->
            val catalog = File(directory, "strings.xml").takeIf(File::isFile) ?: return@filter false
            catalogHasEntries(catalog)
        }.map { directory ->
            val qualifier = directory.name.removePrefix("values-")
            val languageTag =
                if (qualifier.startsWith("b+")) {
                    qualifier.removePrefix("b+").replace('+', '-')
                } else {
                    qualifier.replace(Regex("-r(?=[A-Z]{2}(?:$|-))"), "-")
                }
            Locale.forLanguageTag(languageTag).toLanguageTag()
        }.filter { it.isNotBlank() && it != "und" }
        .distinct()
        .sorted()
        .toList()
        .also { require(it.isNotEmpty()) { "No bundled language resources were found" } }

// MetroLoop: T92: Sentry upload settings removed; no source context, mappings or symbols leave the build.

android {
    namespace = "com.metrolist.android"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    ndkVersion = libs.versions.androidNdk.get()

    bundle {
        language {
            enableSplit = false
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    defaultConfig {
        applicationId = brand("appId") // MetroLoop: metroloop.properties
        minSdk = 24
        targetSdk = 37
        versionCode = 158
        versionName = appVersion

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        buildConfigField("Long", "DISCORD_APP_ID", "1447278780795064401L")
        buildConfigField("Boolean", "UPDATER_ENABLED", "true")
        buildConfigField("String", "RELEASE_APK_NAME", "\"${brand("releaseApkName")}\"") // MetroLoop: the updater's asset name
        manifestPlaceholders["appIcon"] = "@" + brand("iconResource") // MetroLoop: metroloop.properties
        buildConfigField("String", "BUNDLED_LANGUAGE_TAGS", "\"${bundledLanguageTags.joinToString(",")}\"")
    }

    // Distribution channels: every build type combines with one store flavor, so the foss APK keeps
    // its own Gradle variant (assembleFossRelease) and its own build/outputs/apk/foss/release directory.
    flavorDimensions += "store"
    productFlavors {
        create("standard") {
            dimension = "store"
        }
        // The free build ships without Sentry, the in-app updater or install permissions.
        create("foss") {
            dimension = "store"
            buildConfigField("Boolean", "UPDATER_ENABLED", "false")
        }
    }

    val keystorePath = System.getenv("KEYSTORE_PATH") ?: ""
    val storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
    val keyAliasName = System.getenv("KEY_ALIAS") ?: ""
    val keyPasswordVal = System.getenv("KEY_PASSWORD") ?: ""

    val hasReleaseSigning =
        keystorePath.isNotBlank() &&
            storePassword.isNotBlank() &&
            keyAliasName.isNotBlank() &&
            keyPasswordVal.isNotBlank()

    if (hasReleaseSigning) {
        signingConfigs {
            create("release")
        }
        val releaseConfig = signingConfigs["release"]
        releaseConfig.storeFile = File(keystorePath)
        releaseConfig.storePassword = storePassword
        releaseConfig.keyAlias = keyAliasName
        releaseConfig.keyPassword = keyPasswordVal
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            ndk.debugSymbolLevel = "FULL"
            manifestPlaceholders["appLabel"] = brand("displayName")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = if (hasReleaseSigning) signingConfigs["release"] else null
        }
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".benchmark"
            isDebuggable = false
            isProfileable = true
            matchingFallbacks += "release"
        }
        debug {
            applicationIdSuffix = ".debug"
            manifestPlaceholders["appLabel"] = brand("displayName") + " Debug"
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        getByName("test").resources.directories +=
            rootProject
                .project(
                    ":shared",
                ).layout.buildDirectory
                .dir("generated/assets/copyAndroidMainComposeResourcesToAndroidAssets")
                .get()
                .asFile.absolutePath
        // The debug source set holds the no-op Sentry reporters; the foss flavor ships without crash reporting.
        getByName("foss").kotlin.directories += "src/debug/kotlin"
    }

    packaging {
        dex.useLegacyPackaging = true
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/INDEX.LIST"
            excludes += "META-INF/io.netty.versions.properties"
            excludes += "META-INF/CONTRIBUTORS.md"
            excludes += "META-INF/LICENSE.md"
            excludes += "lib/**"
            excludes += "google/protobuf/*.proto"
        }

        jniLibs {
            useLegacyPackaging = true
            keepDebugSymbols +=
                setOf(
                    "**/libandroidx.graphics.path.so",
                    "**/libdatastore_shared_counter.so",
                    // Already stripped by LLD; another NDK strip rewrites its ELF section table.
                    "**/libopusV2JNI.so",
                    "**/libsentry-android.so",
                    "**/libsentry.so",
                )
        }
    }

    lint {
        baseline = file("lint-baseline.xml")
        // Test sources are not shipped; analyzing them doubled lint time in CI.
        ignoreTestSources = true
        // Android lint cannot resolve Compose Multiplatform variants or generated resource accessors from :shared.
        disable += "MissingTranslation"
        disable += "MissingQuantity"
        disable += "PluralsCandidate"
        disable += "UnusedResources"
    }
}
// MetroLoop: versionCode must never go below the floor recorded in metroloop.properties (raise the floor after each release).
val currentVersionCode = android.defaultConfig.versionCode ?: 0
check(currentVersionCode >= brand("versionCodeFloor").toInt()) {
    "versionCode $currentVersionCode is below versionCodeFloor ${brand("versionCodeFloor")} in metroloop.properties"
}

val generateAndroidStrings =
    tasks.register<GenerateAndroidStringsTask>("generateAndroidStrings") {
        catalogDirectory.set(rootProject.layout.projectDirectory.dir("shared/src/commonMain/composeResources"))
        sources.from(
            project.buildFile,
            fileTree("src") {
                include("**/*.kt", "**/*.xml")
                exclude("test/**", "androidTest/**")
            },
        )
        sources.from(
            rootProject.fileTree("shared/src/androidMain") {
                include("**/*.kt", "**/*.xml")
            },
        )
        outputDirectory.set(layout.buildDirectory.dir("generated/androidStrings/res"))
    }

androidComponents {
    beforeVariants { variantBuilder ->
        // The foss flavor is distributed as one release APK. Its debug and benchmark variants stay
        // disabled so a build tree only ever holds that one FOSS APK; with them enabled, assembleDebug
        // and assemble would drop extra FOSS APKs next to it.
        if (variantBuilder.flavorName == "foss" && variantBuilder.buildType != "release") {
            variantBuilder.enable = false
        }
    }
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(generateAndroidStrings, GenerateAndroidStringsTask::outputDirectory)
        variant.instrumentation.transformClassesWith(NavDisplayZIndexFallback::class.java, InstrumentationScope.ALL) {}
        variant.instrumentation.setAsmFramesComputationMode(FramesComputationMode.COMPUTE_FRAMES_FOR_INSTRUMENTED_METHODS)
        // Debug builds and the foss flavor keep the no-op reporters from src/debug/kotlin, so only the
        // shipping store builds take the crash-reporting implementations.
        if (variant.flavorName == "standard" && variant.buildType != "debug") {
            val kotlinSources =
                checkNotNull(variant.sources.kotlin) { "Kotlin sources are not registered for ${variant.name}" }
            kotlinSources.addStaticSourceDirectory(if (includeCrashReporting) "src/sentry/kotlin" else "src/debug/kotlin")
        }
        val variantName = variant.name.replaceFirstChar(Char::uppercaseChar)
        val verification =
            tasks.register<VerifyComposeResourcesTask>("verify${variantName}ComposeResources") {
                apkDirectory.set(
                    layout.buildDirectory.dir(
                        "outputs/apk/" + listOfNotNull(variant.flavorName, variant.buildType).joinToString("/"),
                    ),
                )
                resourceRoot.set("assets/composeResources/com.metrolist.shared.generated.resources")
                beatweaveLicenses.set(
                    rootProject.layout.projectDirectory.dir("shared/src/commonMain/composeResources/files/licenses/beatweave"),
                )
            }
        tasks.configureEach {
            if (name == "assemble$variantName") finalizedBy(verification)
        }
    }
}

// BuildType.initWith does not inherit variant-specific dependencies.
configurations["benchmarkImplementation"].extendsFrom(configurations["releaseImplementation"])

configurations
    .matching {
        it.name in
            setOf(
                "standardDebugRuntimeClasspath",
                "standardReleaseRuntimeClasspath",
                "standardBenchmarkRuntimeClasspath",
                "fossReleaseRuntimeClasspath",
            )
    }.configureEach {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-reflect")
    }

// AGP creates a dependency configuration for a flavor and a build type together only when the build
// initializes it, so the crash-reporting SDK is declared per variant instead of per build type.
val standardReleaseImplementation = configurations.create("standardReleaseImplementation")
val standardBenchmarkImplementation = configurations.create("standardBenchmarkImplementation")

dependencies {
    implementation(project(":shared"))

    implementation(libs.activity)
    implementation(libs.androidx.exifinterface)
    implementation(libs.lifecycle.process)
    implementation(libs.androidx.work.runtime)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    implementation(libs.material3)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)

    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)

    implementation(libs.media3.common)
    implementation(libs.media3.exoplayer)
    implementation(project(":opusDecoder"))
    implementation(libs.media3.inspector)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.session)
    implementation(libs.media3.datasource)
    implementation(libs.media3.ui)
    implementation(libs.androidx.car.app)
    implementation(libs.androidx.media)

    implementation(libs.coil)
    implementation(libs.coil.network.okhttp)

    implementation(libs.room.runtime)
    implementation(libs.datastore)

    implementation(libs.materialKolor)
    implementation(libs.shimmer)
    implementation(libs.compose.reorderable)

    implementation(libs.timber)
    implementation(libs.coroutines.guava)
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.websockets)
    implementation(libs.okhttp)
    implementation(libs.splashscreen)

    // MetroLoop: T92: no Sentry native crash library in Android builds.

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.junit4)
    testImplementation(libs.junit4)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.ktor.client.content.negotiation)
    testImplementation(libs.ktor.serialization.json)
    testImplementation(libs.robolectric)
    testImplementation(libs.multiplatform.settings.test)
    testImplementation(libs.kotlinx.coroutines.test)

    coreLibraryDesugaring(libs.desugaring)
}

tasks.matching { it.name.endsWith("UnitTestJavaRes") }.configureEach {
    dependsOn(":shared:copyAndroidMainComposeResourcesToAndroidAssets")
}

tasks.withType<Test>().configureEach {
    jvmArgs("--enable-native-access=ALL-UNNAMED", "--sun-misc-unsafe-memory-access=allow")
}
