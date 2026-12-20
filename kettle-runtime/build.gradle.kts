import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    scala
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(25)
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    compilerOptions {
        // Experimental since Kotlin 2.4.0 (KEEP-0416) -- lets this module's own source use
        // bracket-literal [...] syntax for List/MutableList construction.
        freeCompilerArgs.add("-Xcollection-literals")
        freeCompilerArgs.add("-Xcompanion-blocks-and-extensions")
        // Experimental since Kotlin 2.3.0 -- warns on ignored results from must-use functions.
        // "full" marks every function in this module as must-use too, not only stdlib's own.
        freeCompilerArgs.add("-Xreturn-value-checker=full")
    }
}

// Built on JDK 25, emitting Java 17 bytecode.
tasks.withType<JavaCompile>().configureEach { options.release.set(17) }

// The only Java source is package-private, and javadoc fails when it has nothing to document.
tasks.javadoc { options.memberLevel = JavadocMemberLevel.PACKAGE }

// Production sources are Scala 3; Kotlin is applied only to compile the tests.
// Defaults to the LTS floor so the jar stays usable by every supported Scala 3 consumer; -PscalaTestVersion
// lets each CI leg compile and test it with that leg's compiler. The val must not be named `scalaVersion`:
// inside `scala {}` that name resolves to the extension property itself (circular evaluation).
val runtimeScalaVersion: String = findTypedProperty<String>("scalaTestVersion")
    ?: findTypedProperty<String>("kettleScalaLtsVersion")
    ?: error("Neither -PscalaTestVersion nor kettleScalaLtsVersion (gradle.properties) is set")

scala {
    scalaVersion = runtimeScalaVersion
}

val kotlinVersion: String = findTypedProperty<String>("kotlinVersion")
    ?: findTypedProperty<String>("kettleKotlinVersion")
    ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

val kettleConsumerTool = kettleConsumerTool()

val deriveStdlibJar = tasks.register("deriveStdlibJar", DeriveKettleJar::class) {
    group = "kettle"
    description = "Derives TASTy for the whole real kotlin-stdlib jar"

    sourceJar.from(
        configurations.named("compileClasspath").map { cp ->
            val matches = cp.filter { it.name.startsWith("kotlin-stdlib-") && "-jdk" !in it.name }
            check(matches.files.size == 1) {
                "Kettle: expected exactly one kotlin-stdlib jar on compileClasspath, found ${matches.files}"
            }
            matches
        },
    )
    toolClasspath.from(kettleConsumerTool)
    classpathRoots.from(
        configurations.named("compileClasspath").map { cp ->
            cp.filter { it.name.startsWith("kotlin-stdlib-") && "-jdk" !in it.name }
        },
    )
    launcher.set(jdk25Launcher())
    derivedJar.set(layout.buildDirectory.file("kettle-derived/kotlin-stdlib-derived.jar"))
    report.set(layout.buildDirectory.file("kettle-derived/derivation-report.txt"))
}

// Derived jar first, so scalac/the JVM see the fully-derived kotlin-stdlib (every type's real TASTY,
// including declaration-site variance, e.g. Continuation's own `in T`, and the derived-only module-mirror
// classes a bare Kotlin-object VALUE reference's GETSTATIC bytecode needs) before the plain, undecorated jar.
val derivedStdlibJar = files(deriveStdlibJar.flatMap { it.derivedJar })

// Published to consumers as an ADDITIONAL runtimeElements artifact (not apiElements -- see git history for
// why that broke every consumer's own compile). A consumer that also resolves the PLAIN kotlin-stdlib
// (directly or transitively, e.g. through kotlinx-coroutines-core) gets BOTH files on its runtime
// classpath, which non-deterministically shadows its own compiled bytecode's expected shape -- confirmed,
// measured as a real `ClassCastException`. The consumer is responsible for excluding the plain
// kotlin-stdlib from its own runtime classpath so this derived jar is the sole source (see
// kettle-coroutines-runtime/build.gradle.kts for the pattern); that's an ordinary dependency-exclusion, not
// a second derivation pipeline.
artifacts {
    add("runtimeElements", deriveStdlibJar.flatMap { it.derivedJar }) {
        classifier = "derived-stdlib"
        builtBy(deriveStdlibJar)
    }
}

sourceSets.named("main") {
    compileClasspath = derivedStdlibJar + compileClasspath
    runtimeClasspath = derivedStdlibJar + runtimeClasspath
}
sourceSets.named("test") {
    compileClasspath = derivedStdlibJar + compileClasspath
    runtimeClasspath = derivedStdlibJar + runtimeClasspath
}

tasks.named<ScalaCompile>("compileScala") {
    dependsOn(deriveStdlibJar)
}

// Test sources are Kotlin (real suspend fun fixtures, which Scala cannot express -- Kotlin's own
// compiler forbids calling `suspend fun` outside a coroutine) and Scala (everything that calls them, plus
// this module's own Scala API). The two compilers don't share ordering/classpath the way java+scala do.
tasks.named<ScalaCompile>("compileTestScala") {
    dependsOn(tasks.named("compileTestKotlin"))
    dependsOn(deriveStdlibJar)
    classpath += files(tasks.named("compileTestKotlin").map { it.outputs.files })
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
    dependsOn(deriveStdlibJar)
    val derivedJarFile = deriveStdlibJar.flatMap { it.derivedJar }
    val reportFile = deriveStdlibJar.flatMap { it.report }
    val plainJarFiles = files(
        configurations.named("compileClasspath").map { cp ->
            cp.filter { it.name.startsWith("kotlin-stdlib-") && "-jdk" !in it.name }
        },
    )
    val knownSkipsPath = layout.projectDirectory.file("src/test/resources/known-skips.txt").asFile.absolutePath
    val updateKnownSkips = providers.gradleProperty("kettle.updateKnownSkips").getOrElse("false")
    inputs.file(derivedJarFile).withPropertyName("kettleRuntimeDerivedJar")
    inputs.file(reportFile).withPropertyName("kettleRuntimeDerivationReport")
    inputs.files(plainJarFiles).withPropertyName("kettleRuntimePlainJar")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.runtime.derivedJar=${derivedJarFile.get().asFile.absolutePath}",
                "-Dkettle.runtime.derivationReport=${reportFile.get().asFile.absolutePath}",
                "-Dkettle.runtime.knownSkips=$knownSkipsPath",
                "-Dkettle.updateKnownSkips=$updateKnownSkips",
                "-Dkettle.runtime.plainJar=${plainJarFiles.singleFile.absolutePath}",
            )
        },
    )
}

// Scans only the module's own four classpaths: the Kotlin plugin's compiler tooling configurations carry
// kotlinx-coroutines legitimately and are not part of what this module ships or tests against.
val forbiddenRuntimeArtifacts = listOf("kotlinx-coroutines")

val checkRuntimePurity = registerPurityGate(
    taskName = "checkRuntimePurity",
    moduleName = ":kettle-runtime",
    kind = "kotlinx-coroutines or project",
    forbidden = forbiddenRuntimeArtifacts,
    forbidProjectDependencies = true,
)

tasks.named("check") {
    dependsOn(checkRuntimePurity)
}
