import org.gradle.api.DefaultTask
import org.gradle.api.attributes.Bundling
import org.gradle.api.attributes.Category
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmEnvironment
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.scala.ScalaCompile
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.process.CommandLineArgumentProvider
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import javax.inject.Inject

plugins {
    scala
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
}

// Production sources are Scala 3; Kotlin is applied only to compile the tests.
// Defaults to the LTS floor so the jar stays usable by every supported Scala 3 consumer; -PscalaTestVersion
// lets each CI leg compile and test it with that leg's compiler. The val must not be named `scalaVersion`:
// inside `scala {}` that name resolves to the extension property itself (circular evaluation).
val runtimeScalaVersion: String = (findProperty("scalaTestVersion") as String?)
    ?: (findProperty("kettleScalaLtsVersion") as String?)
    ?: error("Neither -PscalaTestVersion nor kettleScalaLtsVersion (gradle.properties) is set")

scala {
    scalaVersion = runtimeScalaVersion
}

val kotlinVersion: String = (findProperty("kotlinVersion") as String?)
    ?: (findProperty("kettleKotlinVersion") as String?)
    ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Resolves the real, published :kettle-consumer runtime jar (ConsumerMain's home) without dragging its own
// compileOnly/dependency surface along. NEVER added to compileClasspath/runtimeClasspath/testCompileClasspath/
// testRuntimeClasspath (the four configurations checkRuntimePurity scans for project dependencies below) --
// this is its own separate, tool-only configuration, exactly mirroring kettle-coroutines-runtime's own
// kettleConsumerTool.
val kettleConsumerTool = configurations.create("kettleConsumerTool") {
    isCanBeConsumed = false
    isCanBeResolved = true
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
        attribute(TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE, objects.named(TargetJvmEnvironment.STANDARD_JVM))
    }
}

dependencies {
    add("kettleConsumerTool", project(":kettle-consumer"))
}

/**
 * Derives TASTY for the WHOLE real `kotlin-stdlib` jar through the unmodified
 * `dev.kettle.consumer.ConsumerMain` (`ConsumerMain <plainJar> <outJar> [<classpathRoot> ...]`) -- the exact
 * same mechanism and task shape as kettle-coroutines-runtime's own `deriveCoroutinesJar`. A whole-jar
 * `kotlin-stdlib` derivation used to abort in `KotlinToScala3Mapper` on an extension-receiver unary operator
 * (`operator fun T.unaryMinus()`); the mapper now keeps `hasParamClause = true` for that specific
 * combination instead of violating `Scala3DefDef`'s own invariant, so the whole jar derives today with only
 * soft, disclosed skips.
 */
abstract class DeriveKettleJar
    @Inject
    constructor(private val exec: ExecOperations) : DefaultTask() {
        @get:InputFiles
        @get:PathSensitive(PathSensitivity.NAME_ONLY)
        abstract val sourceJar: ConfigurableFileCollection

        @get:Classpath
        abstract val toolClasspath: ConfigurableFileCollection

        @get:Classpath
        abstract val classpathRoots: ConfigurableFileCollection

        @get:Nested
        abstract val launcher: Property<JavaLauncher>

        @get:OutputFile
        abstract val derivedJar: RegularFileProperty

        @get:OutputFile
        abstract val report: RegularFileProperty

        @TaskAction
        fun derive() {
            val out = derivedJar.get().asFile
            out.parentFile.mkdirs()
            val buffer = ByteArrayOutputStream()
            exec.javaexec {
                executable = launcher.get().executablePath.asFile.absolutePath
                classpath(toolClasspath)
                mainClass.set("dev.kettle.consumer.ConsumerMain")
                args = listOf(sourceJar.singleFile.absolutePath, out.absolutePath) +
                    classpathRoots.files.map { f -> f.absolutePath }
                standardOutput = buffer
            }
            val output = buffer.toString(Charsets.UTF_8)
            print(output)

            val reportFile = report.get().asFile
            reportFile.parentFile.mkdirs()
            reportFile.writeText(output)
        }
    }

val deriveStdlibJar = tasks.register("deriveStdlibJar", DeriveKettleJar::class) {
    group = "kettle"
    description = "Derives TASTY for the whole real kotlin-stdlib jar"

    sourceJar.from(
        configurations.named("compileClasspath").map { cp ->
            val matches = cp.filter { it.name.startsWith("kotlin-stdlib-") && !it.name.contains("-jdk") }
            check(matches.files.size == 1) {
                "Kettle: expected exactly one kotlin-stdlib jar on compileClasspath, found ${matches.files}"
            }
            matches
        },
    )
    toolClasspath.from(kettleConsumerTool)
    classpathRoots.from(
        configurations.named("compileClasspath").map { cp ->
            cp.filter { it.name.startsWith("kotlin-stdlib-") && !it.name.contains("-jdk") }
        },
    )
    launcher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) })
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
            cp.filter { it.name.startsWith("kotlin-stdlib-") && !it.name.contains("-jdk") }
        },
    )
    inputs.file(derivedJarFile).withPropertyName("kettleRuntimeDerivedJar")
    inputs.file(reportFile).withPropertyName("kettleRuntimeDerivationReport")
    inputs.files(plainJarFiles).withPropertyName("kettleRuntimePlainJar")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.runtime.derivedJar=${derivedJarFile.get().asFile.absolutePath}",
                "-Dkettle.runtime.derivationReport=${reportFile.get().asFile.absolutePath}",
                "-Dkettle.runtime.plainJar=${plainJarFiles.singleFile.absolutePath}",
            )
        },
    )
}

// Scans only the module's own four classpaths: the Kotlin plugin's compiler tooling configurations carry
// kotlinx-coroutines legitimately and are not part of what this module ships or tests against.
val forbiddenRuntimeArtifacts = listOf("kotlinx-coroutines")

val checkRuntimePurity =
    tasks.register("checkRuntimePurity") {
        group = "verification"
        description = "Fails if :kettle-runtime resolves kotlinx-coroutines or depends on another project."
        val classpathNames = listOf("compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath")
        val classpaths =
            files(
                configurations.getByName("compileClasspath"),
                configurations.getByName("runtimeClasspath"),
                configurations.getByName("testCompileClasspath"),
                configurations.getByName("testRuntimeClasspath"),
            )
        inputs.files(classpaths).withPropertyName("runtimeClasspaths")
        val projectDependencies =
            classpathNames
                .asSequence()
                .map { configurations.getByName(it) }
                .flatMap { it.allDependencies.withType<ProjectDependency>().asSequence() }
                .map { it.path }
                .distinct()
                .sorted()
                .toList()
        val forbidden = forbiddenRuntimeArtifacts
        doLast {
            val offenders =
                classpaths.files
                    .asSequence()
                    .map { it.name }
                    .filter { fileName -> forbidden.any { fileName.contains(it) } }
                    .distinct()
                    .sorted()
                    .toList()
            if (offenders.isNotEmpty() || projectDependencies.isNotEmpty()) {
                throw GradleException(
                    ":kettle-runtime must depend only on kotlin-stdlib and the Scala 3 library. " +
                        "Forbidden artifacts: $offenders; project dependencies: $projectDependencies",
                )
            }
        }
    }

tasks.named("check") {
    dependsOn(checkRuntimePurity)
}
