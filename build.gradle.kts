import org.gradle.api.tasks.scala.ScalaCompile
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
    // Version comes from settings.gradle.kts's pluginManagement block.
    id("org.jetbrains.kotlin.jvm") apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.nmcp.aggregation) apply false
    alias(libs.plugins.plugin.publish) apply false
}

fun requireReleaseVersion(version: String) {
    require(!version.endsWith("-SNAPSHOT")) { "releaseVersion must not be a snapshot: $version" }
    require(Regex("""\d+\.\d+\.\d+(-[0-9A-Za-z.-]+)?""").matches(version)) {
        "releaseVersion must be MAJOR.MINOR.PATCH[-prerelease]: $version"
    }
}

val releaseVersion = findTypedProperty<String>("releaseVersion")

allprojects {
    group = "com.halotukozak"
    version = releaseVersion?.also(::requireReleaseVersion) ?: "0.1.0-SNAPSHOT"
}

// CI-only coverage (-Pcoverage). JaCoCo rather than Kover: its report only reads the execution data that the tests
// left behind, so it never triggers the frozen testKt* suites or a task a job excluded with -x.
if (providers.gradleProperty("coverage").isPresent) {
    subprojects {
        apply(plugin = "jacoco")
        extensions.configure<JacocoPluginExtension> { toolVersion = "0.8.14" }
        tasks.withType<Test>().configureEach { finalizedBy(tasks.withType<JacocoReport>()) }
        tasks.withType<JacocoReport>().configureEach { reports.xml.required.set(true) }
        // The emitter ships one class per Kotlin compiler line under one name, as resources; JaCoCo refuses the clash.
        afterEvaluate {
            tasks.withType<JacocoReport>().configureEach {
                val analysed = classDirectories.files
                classDirectories.setFrom(analysed.map { dir -> fileTree(dir) { exclude("**/bridge-classes*/**") } })
            }
        }
    }

    apply(plugin = "jacoco")
    extensions.configure<JacocoPluginExtension> { toolVersion = "0.8.14" }
    tasks.register<JacocoReport>("coverageReport") {
        val modules = subprojects.map { it.layout.projectDirectory }
        executionData.setFrom(modules.map { fileTree(it.dir("build/jacoco")) { include("*.exec") } })
        classDirectories.setFrom(
            modules.flatMap { module ->
                listOf("kotlin", "java", "scala").map { fileTree(module.dir("build/classes/$it/main")) }
            },
        )
        sourceDirectories.setFrom(
            modules.flatMap { module -> listOf("kotlin", "java", "scala").map { module.dir("src/main/$it") } },
        )
        reports.xml.required.set(true)
    }
}

// Tests leak temp directories; give each Test task its own, self-cleaning java.io.tmpdir (see helper).
subprojects {
    isolateTestTempDir()
}

// kettle-gradle-plugin's functional test runs a REAL Gradle build in a temp directory.
// That build resolves the Kettle compiler plugin exactly the way any consumer would — by Maven coordinate,
// off a repository — because the Kotlin Gradle Plugin puts SubpluginArtifact coordinates on a
// kotlinCompilerPluginClasspath configuration and resolves them (docs/contributing/architecture.md Anti-Pattern 3 forbids the
// project dependency that would otherwise short-circuit this). Nothing is published remotely yet, so these
// four modules publish into a build-local file repository the fixture project points at.
//
// The -SNAPSHOT suffix is load-bearing here: it makes every com.halotukozak coordinate a Gradle "changing
// module", which is what lets the fixture's resolutionStrategy.cacheChangingModulesFor(0, "seconds") pick
// up a freshly republished jar instead of one cached from an earlier run of this same test.
val kettleTestRepoDir = layout.buildDirectory.dir("kettle-test-repo")

val publishableModules = setOf(
    "kettle-model",
    // Load-bearing transitive dependency: kettle-mapper/kettle-metadata-frontend/kettle-tasty-emitter
    // each have implementation(project(":kettle-util")), which becomes a real Maven <dependency> in
    // their published POMs -- unpublished, that dependency fails to resolve the first time a consumer
    // (e.g. kettle-gradle-plugin's functional tests) resolves the full graph by Maven coordinate.
    "kettle-util",
    "kettle-mapper",
    "kettle-tasty-emitter",
    "kettle-compiler-plugin",
    // withPluginClasspath() injection makes KGP's own KotlinCompilerPluginSupportPlugin invisible to
    // the injected com.halotukozak.kettle plugin classloader (NoClassDefFoundError, since kotlin-gradle-plugin-api is
    // compileOnly on kettle-gradle-plugin). The fully published route — resolving id("com.halotukozak.kettle") by
    // Maven coordinate the same way a real consumer would — sidesteps that isolation entirely.
    "kettle-gradle-plugin",
    // kettle-consumer's transform-tool classpath is resolved by Maven coordinate
    // (a detachedConfiguration on "com.halotukozak:kettle-consumer:$KETTLE_VERSION", mirroring
    // registerAttributionTask) — it must be published to kettleTestRepo like every other tool artifact.
    "kettle-consumer",
    // Load-bearing transitive dependency of kettle-consumer's own POM: kettle-consumer's
    // implementation(project(":kettle-metadata-frontend")) becomes a real Maven <dependency> once
    // kettle-consumer is published via maven-publish's from(components["java"]) — if this module were
    // never itself published to kettleTestRepo, resolving kettle-consumer's POM would fail with an
    // unresolved dependency the first time the transform's detachedConfiguration is resolved.
    "kettle-metadata-frontend",
    // kettle-consumer-support is a dependency of kettle-gradle-plugin, whose
    // own published POM must then be able to resolve it; also published so the sbt/Mill plugins
    // can depend on it by Maven coordinate the same way kettle-consumer's tool classpath already does.
    "kettle-consumer-support",
    // examples/coroutines-showcase: every derived suspend-function signature's return type references
    // halotukozak.kettle.runtime.CoroutineSuspended (the T | CoroutineSuspended union), so an external consumer
    // calling ANY derived suspend member (not just Future.fromSuspend/suspend[T,R]) needs kettle-runtime
    // resolvable by Maven coordinate, the same way kettle-coroutines-runtime already depends on it as a
    // project dependency inside this build.
    "kettle-runtime",
    // Opt-in: the KTypeOf macro for consumers that need a kotlin.reflect.KType for a Scala type. Separate from
    // kettle-runtime so a consumer that only calls derived suspend functions does not take it on.
    "kettle-runtime-reflect",
)

// kettle-gradle-plugin also applies java-gradle-plugin, which — once maven-publish is present — generates
// its own "pluginMaven" publication and the com.halotukozak.kettle marker publication automatically. Creating a second
// "maven" publication at the same coordinate would be a hard error (two publications, one GAV). Checked by
// name, not `plugins.hasPlugin("java-gradle-plugin")`: within the `plugins { }` block both
// `kotlin("jvm")` and `java-gradle-plugin` apply in the same pass, and `plugins.withId("org.jetbrains.kotlin.jvm")`
// fires synchronously as soon as the Kotlin plugin line is processed — before java-gradle-plugin (the next
// line) has been applied — so `hasPlugin` would see it as absent every time.
val pluginMarkerModules = setOf("kettle-gradle-plugin")

val moduleDescriptions = mapOf(
    "kettle-model" to "Language-neutral intermediate representation of Kotlin declarations and the Scala 3 tree model used by Kettle.",
    "kettle-util" to "Shared utility types and early-return helpers used across the Kettle modules.",
    "kettle-mapper" to "Pure Kotlin-to-Scala-3 semantic translation over the Kettle model.",
    "kettle-tasty-emitter" to "TASTy writer and JVM class-file runtime backing for Kotlin declarations mapped to Scala 3.",
    "kettle-compiler-plugin" to "Kotlin compiler plugin that derives Scala 3 TASTy from Kotlin sources during compilation.",
    "kettle-gradle-plugin" to "Gradle plugins that derive Scala 3 TASTy from Kotlin sources and from compiled Kotlin dependencies.",
    "kettle-consumer" to "Derives Scala 3 TASTy for already-compiled Kotlin jars on a consumer classpath.",
    "kettle-metadata-frontend" to "Reconstructs the Kettle model from the Kotlin metadata and bytecode of an already-compiled jar.",
    "kettle-consumer-support" to "Build-tool-agnostic support library shared by the Kettle consumer-side build plugins.",
    "kettle-runtime" to "Scala-side runtime bridge for calling Kotlin suspend functions derived by Kettle.",
    "kettle-runtime-reflect" to "Scala 3 macro that derives a kotlin.reflect.KType for a Scala type, equal to Kotlin's typeOf.",
)

val pomUrl = KETTLE_PROJECT_URL
val pomScmConnection = "scm:git:https://github.com/halotukozak-com/kettle.git"
val pomScmDeveloperConnection = "scm:git:ssh://git@github.com/halotukozak-com/kettle.git"
val licenseName = "Apache-2.0"
val licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0.txt"

subprojects {
    if (name in publishableModules) {
        // withId, not a bare apply: components["java"] does not exist until the Kotlin JVM plugin has been
        // applied by the subproject's own build file, which happens after this block is evaluated.
        plugins.withId("org.jetbrains.kotlin.jvm") {
            extensions.configure<KotlinJvmProjectExtension> { explicitApi() }
            // Apache-2.0 asks that every distributed copy carries the licence text and the NOTICE file.
            tasks.named<Jar>("jar") {
                from(rootProject.layout.projectDirectory.file("LICENSE")) { into("META-INF") }
                from(rootProject.layout.projectDirectory.file("NOTICE")) { into("META-INF") }
            }
            extensions.configure<JavaPluginExtension> {
                withSourcesJar()
                withJavadocJar()
            }
            apply(plugin = "maven-publish")
            extensions.configure<PublishingExtension> {
                if (name !in pluginMarkerModules) {
                    publications.create<MavenPublication>("maven") {
                        from(components.getByName("java"))
                    }
                }
                repositories.maven {
                    name = "kettleTestRepo"
                    url = kettleTestRepoDir.get().asFile.toURI()
                }
                val moduleName = name
                val moduleDescription = moduleDescriptions.getValue(moduleName)
                publications.withType<MavenPublication>().configureEach {
                    val isMarker = name.endsWith("PluginMarkerMaven")
                    pom {
                        if (!isMarker) {
                            this.name = moduleName
                            description = moduleDescription
                        }
                        url = pomUrl
                        licenses {
                            license {
                                name = licenseName
                                url = licenseUrl
                            }
                        }
                        developers {
                            developer {
                                id = "halotukozak"
                                name = "Bartłomiej Kozak"
                                url = "https://github.com/halotukozak"
                            }
                        }
                        scm {
                            url = pomUrl
                            connection = pomScmConnection
                            developerConnection = pomScmDeveloperConnection
                        }
                    }
                }
            }
            configureKettleSigning()
            if (releaseVersion != null) apply(plugin = "com.gradleup.nmcp")
        }
    }
}

// A release build gathers every publication above into one Central Publisher Portal bundle. The upload stays
// AUTOMATIC (the portal publishes it once it validates, as in the other repositories) and runs only with the remote flag
// and credentials.
if (releaseVersion != null) {
    apply(plugin = "com.gradleup.nmcp.aggregation")
    // Without this the nmcp-tasks classpath is not found on a clean machine, where no mirror init script adds Maven Central.
    repositories { mavenCentral() }
    val mavenCentralUsername = findTypedProperty<String>("mavenCentralUsername")
    val mavenCentralPassword = findTypedProperty<String>("mavenCentralPassword")
    extensions.configure<nmcp.NmcpAggregationExtension> {
        centralPortal {
            // Empty rather than absent, so a missing credential skips the upload through the guard below instead of
            // failing the whole task graph.
            username = mavenCentralUsername.orEmpty()
            password = mavenCentralPassword.orEmpty()
            publishingType = "AUTOMATIC"
        }
    }
    dependencies {
        for (module in publishableModules) add("nmcpAggregation", project(":$module"))
    }
    // The sbt and Mill plugins are built by their own tools, which publish a release signed and with checksums into
    // kettleTestRepoDir; the bundle takes their release directories from there when they exist.
    tasks.named<Zip>("nmcpZipAggregation") {
        from(kettleTestRepoDir) {
            include(
                "com/halotukozak/kettle-sbt-plugin_2.12_1.0/$releaseVersion/**",
                "com/halotukozak/kettle-sbt-plugin_sbt2_3/$releaseVersion/**",
                "com/halotukozak/kettle-mill-plugin_mill1_3/$releaseVersion/**",
            )
        }
    }
    val credentials = mapOf(
        "mavenCentralUsername" to mavenCentralUsername,
        "mavenCentralPassword" to mavenCentralPassword,
    )
    // Every nmcp task that talks to the portal, including the per-module ones the module plugin adds; the module tasks
    // get no credentials at all, so they can never upload.
    allprojects {
        tasks
            .matching { it.name.startsWith("nmcpPublish") && !it.name.endsWith("ToMavenLocal") }
            .configureEach { guardRemoteUpload(this, credentials) }
    }
}

// Warning guard: a Kotlin or Scala compiler warning fails the build. The Kotlin guard is skipped when
// -PkotlinVersion pins a compiler line other than the default one the sources are kept warning-free on
// (no other line currently compiles the sources at all: the sources use 2.5 syntax).
subprojects {
    val pinnedToOtherKotlin = findTypedProperty<String>("kotlinVersion")
        ?.let { it != findTypedProperty<String>("kettleKotlinVersion") } == true
    if (!pinnedToOtherKotlin) {
        tasks.withType<KotlinCompilationTask<*>>().configureEach {
            compilerOptions.allWarningsAsErrors.set(true)
        }
    }
    tasks.withType<ScalaCompile>().configureEach {
        // scalac emits the class version of the JDK it runs on unless told otherwise, which would make the Scala
        // modules (kettle-runtime, kettle-runtime-reflect) need Java 25; the Kotlin and Java ones target 17.
        scalaCompileOptions.additionalParameters =
            (scalaCompileOptions.additionalParameters ?: emptyList()) + listOf("-Werror", "-release", "17")
    }

    // The strict flags of the other repositories, for production Scala only. The 3.3 leg lacks several of them.
    // -WunstableInlineAccessors is left out: its fix, @publicInBinary, does not exist on 3.3.
    val scalaLeg = findTypedProperty<String>("scalaTestVersion") ?: findTypedProperty<String>("kettleScalaLtsVersion")
    if (scalaLeg?.startsWith("3.3.") == false) {
        tasks.withType<ScalaCompile>().matching { it.name == "compileScala" }.configureEach {
            scalaCompileOptions.additionalParameters = scalaCompileOptions.additionalParameters.orEmpty() + listOf(
                "-deprecation", "-feature", "-unchecked", "-new-syntax", "-language:noAutoTupling",
                "-Yexplicit-nulls", "-Wsafe-init", "-Wunused:all", "-Wvalue-discard", "-Wnonunit-statement",
                "-Wenum-comment-discard", "-Wimplausible-patterns",
                "-Wtostring-interpolated", "-Wrecurse-with-default", "-Wwrong-arrow", "-Winfer-union",
                "-Wshadow:private-shadow",
            )
        }
    }
}

// Type-resolved detekt over every module's main, test and testFixtures source sets; the frozen Kotlin-line source sets are not analysed.
// The analyzer crashes on RuntimeBackingSpecCodecParse.kt (newer Kotlin syntax than the analyzer supports), so it is excluded.
subprojects {
    apply(plugin = "dev.detekt")
    tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        exclude("**/RuntimeBackingSpecCodecParse.kt")
    }
    tasks.withType<dev.detekt.gradle.DetektCreateBaselineTask>().configureEach {
        exclude("**/RuntimeBackingSpecCodecParse.kt")
    }
    // The plain detekt task has no type resolution and ignores the per-source-set baselines; only the dedicated CI job runs detekt.
    tasks.matching { it.name == "check" }.configureEach {
        setDependsOn(dependsOn.filterNot { it is TaskProvider<*> && it.name.startsWith("detekt") })
    }
}

// Analyses a file with a known violation and fails unless the expected finding is reported, so a silently dead rule fails CI.
apply(plugin = "dev.detekt")

val detektRedPathCheck = tasks.register<dev.detekt.gradle.Detekt>("detektRedPathCheck") {
    val report = layout.buildDirectory.file("reports/detekt-red-path/report.xml")
    val stdlib = configurations.detachedConfiguration(
        dependencies.create("org.jetbrains.kotlin:kotlin-stdlib:${findTypedProperty<String>("kettleKotlinVersion")}"),
    )
    setSource(file("config/detekt/fixtures"))
    config.setFrom(file("config/detekt/detekt.yml"))
    libraries.setFrom(stdlib)
    ignoreFailures = true
    allRules = false
    autoCorrect = false
    buildUponDefaultConfig = false
    disableDefaultRuleSets = false
    multiPlatformEnabled = false
    noJdk = false
    debug = false
    parallel = false
    detektClasspath.setFrom(configurations.getByName("detekt"))
    pluginClasspath.setFrom(configurations.getByName("detektPlugins"))
    failOnSeverity = dev.detekt.gradle.extensions.FailOnSeverity.Error
    reports.sarif.required = false
    reports.sarif.outputLocation = layout.buildDirectory.file("reports/detekt-red-path/report.sarif")
    reports.html.required = false
    reports.html.outputLocation = layout.buildDirectory.file("reports/detekt-red-path/report.html")
    reports.markdown.required = false
    reports.markdown.outputLocation = layout.buildDirectory.file("reports/detekt-red-path/report.md")
    reports.checkstyle.required = true
    reports.checkstyle.outputLocation = report
    doLast {
        val text = report.get().asFile.takeIf { it.exists() }?.readText().orEmpty()
        check("UnsafeCallOnNullableType" in text) { "detekt did not report UnsafeCallOnNullableType on the red-path fixture" }
    }
}

registerKtlintTasks(project, libs.versions.ktlint.get())
registerScalafmtTasks(project)

// A machine-readable echo of the versions this build ACTUALLY resolved, so CI (and a developer
// running one command locally) can assert that -PkotlinVersion / -PscalaTestVersion genuinely reached every
// consumption site instead of silently no-op'ing. gradle.properties is the single source of truth for all
// three values; nothing else may hardcode them (enforced by ci.yml's "no hardcoded version literal" guard).
//
// kettleKotlinGradlePluginStdlib is the load-bearing one: it reads the kotlin-stdlib that the APPLIED Kotlin
// Gradle Plugin put on :kettle-model's compileClasspath, which is the only observable proof from inside the
// build that settings.gradle.kts's pluginManagement version override took effect (a plugin's own version is
// not visible in any dependency report).
val kettleResolvedKotlinVersion: String =
    findTypedProperty<String>("kotlinVersion")
        ?: findTypedProperty<String>("kettleKotlinVersion")
        ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

val kettleResolvedScalaTestVersion: String =
    findTypedProperty<String>("scalaTestVersion")
        ?: findTypedProperty<String>("kettleScalaLatestVersion")
        ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")

val kettleResolvedScalaLtsVersion: String =
    findTypedProperty<String>("kettleScalaLtsVersion")
        ?: error("kettleScalaLtsVersion is not set in gradle.properties")

val kettleKotlinLine19Version: String =
    findTypedProperty<String>("kettleKotlinLine19Version")
        ?: error("kettleKotlinLine19Version is not set in gradle.properties")

val kettleKotlinLine20Version: String =
    findTypedProperty<String>("kettleKotlinLine20Version")
        ?: error("kettleKotlinLine20Version is not set in gradle.properties")

val kettleKotlinLine21Version: String =
    findTypedProperty<String>("kettleKotlinLine21Version")
        ?: error("kettleKotlinLine21Version is not set in gradle.properties")

val kettleKotlinLine22Version: String =
    findTypedProperty<String>("kettleKotlinLine22Version")
        ?: error("kettleKotlinLine22Version is not set in gradle.properties")

val kettleKotlinLine23Version: String =
    findTypedProperty<String>("kettleKotlinLine23Version")
        ?: error("kettleKotlinLine23Version is not set in gradle.properties")

val kettleKotlinLine24Version: String =
    findTypedProperty<String>("kettleKotlinLine24Version")
        ?: error("kettleKotlinLine24Version is not set in gradle.properties")

// The CURRENT line as CONFIGURED in gradle.properties, not the -P override -- the matrix is the configured
// list of every line, not whichever single leg this particular invocation happens to be running.
val kettleKotlinCurrentConfiguredVersion: String =
    findTypedProperty<String>("kettleKotlinVersion")
        ?: error("kettleKotlinVersion is not set in gradle.properties")

// Under this repo's default `org.gradle.parallel=true`, Gradle 9 refuses ANY resolution of a configuration
// that is not owned by the currently-executing task's own project ("Resolution of the configuration ...
// was attempted without an exclusive lock. This is unsafe and not allowed."), whether that resolution
// happens eagerly at configuration time or lazily inside a task action -- there is no project-lock-safe way
// for a ROOT-project task to resolve a SUBPROJECT's configuration directly. The supported pattern is a real
// cross-project TASK dependency instead: a task OWNED BY :kettle-model resolves its own compileClasspath
// (safe -- it always runs under its own project's lock) and writes the result to a file; printResolvedVersions
// depends on that task and reads the file. This still genuinely resolves :kettle-model's real compileClasspath
// at build time -- the stdlib probe is not eliminated, only its plumbing is made project-lock-safe.
val kettleModelStdlibVersionFile = layout.buildDirectory.file("kettle-kotlin-stdlib-version.txt")

val resolveKettleModelKotlinStdlibVersion =
    project(":kettle-model").tasks.register("resolveKotlinStdlibVersionForVersionCfg") {
        group = "help"
        description =
            "Resolves the kotlin-stdlib version on :kettle-model's own compileClasspath " +
                "(the observable proof that the applied Kotlin Gradle Plugin's version override took effect) " +
                "and writes it to a file printResolvedVersions reads."
        // Wired at CONFIGURATION time into a Provider, so the action neither reaches for Task.project (which
        // Gradle reports as an execution-time configuration-cache failure) nor captures a live Configuration
        // (which the configuration cache cannot serialize at all). Both forms were measured and rejected.
        // rootComponent is Gradle's own configuration-cache-compatible entry point
        // into a resolution result; resolution is still deferred to the Provider's first read below, so it
        // still happens inside this task, under :kettle-model's own project lock. The breadth-first walk
        // from the root component covers the same component set the previous `allComponents` read did.
        val stdlibVersion =
            project(":kettle-model")
                .configurations
                .named("compileClasspath")
                .flatMap { it.incoming.resolutionResult.rootComponent }
                .map { root ->
                    val queue = ArrayDeque(listOf(root))
                    val seen = mutableSetOf<ComponentIdentifier>()
                    var found: String? = null
                    while (found == null && queue.isNotEmpty()) {
                        val component = queue.removeFirst()
                        if (seen.add(component.id)) {
                            val moduleVersion = component.moduleVersion
                            if (moduleVersion != null &&
                                moduleVersion.group == "org.jetbrains.kotlin" &&
                                moduleVersion.name == "kotlin-stdlib"
                            ) {
                                found = moduleVersion.version
                            }
                            for (result in component.dependencies) {
                                if (result is ResolvedDependencyResult) queue.addLast(result.selected)
                            }
                        }
                    }
                    found ?: "NOT-FOUND"
                }
        val outputFile = kettleModelStdlibVersionFile
        outputs.file(outputFile)
        doLast {
            val file = outputFile.get().asFile
            file.parentFile.mkdirs()
            file.writeText(stdlibVersion.get())
        }
    }

tasks.register("printResolvedVersions") {
    group = "help"
    description = "Prints the Kotlin and Scala 3 versions this build resolved, one key=value pair per line."
    dependsOn(resolveKettleModelKotlinStdlibVersion)
    val kotlinVersion = kettleResolvedKotlinVersion
    val scalaTestVersion = kettleResolvedScalaTestVersion
    val scalaLtsVersion = kettleResolvedScalaLtsVersion
    val stdlibVersionFile = kettleModelStdlibVersionFile
    val kotlinLine19 = kettleKotlinLine19Version
    val kotlinLine20 = kettleKotlinLine20Version
    val kotlinLine21 = kettleKotlinLine21Version
    val kotlinLine22 = kettleKotlinLine22Version
    val kotlinLine23 = kettleKotlinLine23Version
    val kotlinLine24 = kettleKotlinLine24Version
    val kotlinCurrentConfigured = kettleKotlinCurrentConfiguredVersion
    doLast {
        val stdlibVersion = stdlibVersionFile
            .get()
            .asFile
            .readText()
            .trim()
        println("kettleKotlinVersion=$kotlinVersion")
        println("kettleKotlinGradlePluginStdlib=$stdlibVersion")
        println("kettleScalaTestVersion=$scalaTestVersion")
        println("kettleScalaLtsVersion=$scalaLtsVersion")
        println("kettleKotlinMatrix=$kotlinLine19,$kotlinLine20,$kotlinLine21,$kotlinLine22,$kotlinLine23,$kotlinLine24,$kotlinCurrentConfigured")
    }
}

tasks.register<Exec>("installGitHooks") {
    group = "help"
    description = "Points git at .githooks, whose pre-commit formats the staged Kotlin files with ktlint."
    commandLine("git", "config", "core.hooksPath", ".githooks")
}
