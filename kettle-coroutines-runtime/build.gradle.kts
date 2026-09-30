import org.gradle.api.DefaultTask
import org.gradle.api.attributes.Bundling
import org.gradle.api.attributes.Category
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmEnvironment
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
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
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.ZipFile
import javax.inject.Inject

plugins {
    scala
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
}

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
    implementation(project(":kettle-runtime"))
    implementation(libs.kotlinx.coroutines.core.jvm)
    implementation("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(project(":kettle-testkit"))
}

// Mirrors kettle-testkit's own scalaOracle configuration, pinned to this module's own active leg --
// FlowReifiedNegativeControlTest reuses ScalaOracle directly rather than re-implementing its compiler
// isolation.
val scalaOracle = configurations.create("scalaOracle") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$runtimeScalaVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$runtimeScalaVersion")
}

// Resolves the real, published :kettle-consumer runtime jar (ConsumerMain's home) without dragging its own
// compileOnly/dependency surface along -- request attributes pick the ordinary runtime-jar variant, the
// same one any external consumer resolving dev.kettle:kettle-consumer would get.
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
 * Derives a jar carrying only [sliceEntries] through the unmodified `dev.kettle.consumer.ConsumerMain`
 * (`ConsumerMain <plainJar> <outJar> [<classpathRoot> ...]`), mirroring
 * [dev.kettle.gradle.consumer.KettleDerivedJarTransform]'s `ExecOperations.javaexec` shape. Never derives a
 * whole jar: `TastyAttributionPass.run` throws outside `DerivedJarAssembler`'s own per-unit try/catch on at
 * least one real kotlinx-coroutines-core-jvm 1.8.0 class, aborting the whole run.
 */
abstract class DeriveKettleSlice
    @Inject
    constructor(private val exec: ExecOperations) : DefaultTask() {
        @get:InputFiles
        @get:PathSensitive(PathSensitivity.NAME_ONLY)
        abstract val sourceJar: ConfigurableFileCollection

        @get:Input
        abstract val sliceEntries: ListProperty<String>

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
            val entries = sliceEntries.get()
            val source = sourceJar.singleFile
            val slice = temporaryDir.resolve("slice.jar")
            ZipFile(source).use { zip ->
                JarOutputStream(slice.outputStream()).use { jos ->
                    for (name in entries) {
                        val entry = zip.getEntry(name)
                            ?: error("Kettle: slice entry '$name' not found in $source")
                        val outEntry = JarEntry(name)
                        outEntry.time = 0
                        jos.putNextEntry(outEntry)
                        zip.getInputStream(entry).use { it.copyTo(jos) }
                        jos.closeEntry()
                    }
                }
            }

            val out = derivedJar.get().asFile
            out.parentFile.mkdirs()
            val buffer = ByteArrayOutputStream()
            exec.javaexec {
                executable = launcher.get().executablePath.asFile.absolutePath
                classpath(toolClasspath)
                mainClass.set("dev.kettle.consumer.ConsumerMain")
                args = listOf(slice.absolutePath, out.absolutePath) + classpathRoots.files.map { f -> f.absolutePath }
                standardOutput = buffer
            }
            val output = buffer.toString(Charsets.UTF_8)
            print(output)

            val reportFile = report.get().asFile
            reportFile.parentFile.mkdirs()
            reportFile.writeText(output)
        }
    }

val deriveCoroutinesSlice = tasks.register("deriveCoroutinesSlice", DeriveKettleSlice::class) {
    group = "kettle"
    description = "Derives a Job/CoroutineScope/Deferred/Dispatchers slice from the real kotlinx-coroutines-core-jvm jar"

    sourceJar.from(
        configurations.named("runtimeClasspath").map { cp ->
            val matches = cp.filter { it.name.startsWith("kotlinx-coroutines-core-jvm-") }
            check(matches.files.size == 1) {
                "Kettle: expected exactly one kotlinx-coroutines-core-jvm jar on runtimeClasspath, found ${matches.files}"
            }
            matches
        },
    )
    sliceEntries.set(
        listOf(
            "kotlinx/coroutines/Job.class",
            "kotlinx/coroutines/Job\$Key.class",
            "kotlinx/coroutines/Job\$DefaultImpls.class",
            "kotlinx/coroutines/CoroutineScope.class",
            "kotlinx/coroutines/Deferred.class",
            "kotlinx/coroutines/Deferred\$DefaultImpls.class",
            "kotlinx/coroutines/Dispatchers.class",
        ),
    )
    toolClasspath.from(kettleConsumerTool)
    classpathRoots.from(
        configurations.named("runtimeClasspath").map { cp ->
            cp.filter { it.name.startsWith("kotlinx-coroutines-core-jvm-") || it.name.startsWith("kotlin-stdlib-") }
        },
    )
    launcher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) })
    derivedJar.set(layout.buildDirectory.file("kettle-derived/kotlinx-coroutines-core-jvm-slice-derived.jar"))
    report.set(layout.buildDirectory.file("kettle-derived/derivation-report.txt"))
}

// Derived jar first, so scalac/the JVM see the derived Job/CoroutineScope/Deferred/Dispatchers (and the
// derived-only Dispatchers$/Job$ mirror classes) before the plain, undecorated coroutines jar.
val derivedCoroutinesJar = files(deriveCoroutinesSlice.flatMap { it.derivedJar })

sourceSets.named("main") {
    compileClasspath = derivedCoroutinesJar + compileClasspath
    runtimeClasspath = derivedCoroutinesJar + runtimeClasspath
}
sourceSets.named("test") {
    compileClasspath = derivedCoroutinesJar + compileClasspath
    runtimeClasspath = derivedCoroutinesJar + runtimeClasspath
}

tasks.named<ScalaCompile>("compileTestScala") {
    dependsOn(deriveCoroutinesSlice)
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
    // Gradle's Test task enables -ea by default, which auto-enables kotlinx.coroutines' debug agent -- it
    // renames the running thread to append "@coroutine#N" for the duration of a coroutine body, which
    // breaks a same-thread identity assertion (Dispatchers.Unconfined) that has nothing to do with debugging.
    systemProperty("kotlinx.coroutines.debug", "off")
    dependsOn(deriveCoroutinesSlice)
    val derivedJarFile = deriveCoroutinesSlice.flatMap { it.derivedJar }
    val reportFile = deriveCoroutinesSlice.flatMap { it.report }
    val plainJarFiles = files(
        configurations.named("runtimeClasspath").map { cp ->
            cp.filter { it.name.startsWith("kotlinx-coroutines-core-jvm-") }
        },
    )
    inputs.file(derivedJarFile).withPropertyName("kettleCoroutinesDerivedJar")
    inputs.file(reportFile).withPropertyName("kettleCoroutinesDerivationReport")
    inputs.files(plainJarFiles).withPropertyName("kettleCoroutinesPlainJar")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.coroutines.derivedJar=${derivedJarFile.get().asFile.absolutePath}",
                "-Dkettle.coroutines.derivationReport=${reportFile.get().asFile.absolutePath}",
                "-Dkettle.coroutines.plainJar=${plainJarFiles.singleFile.absolutePath}",
            )
        },
    )
    val scalaOracleFiles = files(scalaOracle)
    val scalaOracleVersion = runtimeScalaVersion
    // The MAIN source set's own runtime classpath (derived coroutines jar + kotlinx-coroutines-core-jvm +
    // kotlin-stdlib) -- NOT the test runtime classpath. The test runtime classpath transitively carries
    // kettle-testkit's own tasty-query dependency, which drags a DIFFERENT scala3-library version (3.8.3)
    // onto the classpath; combined with ScalaOracle's own isolated scala3-library jar for this leg, dotc
    // fails with "package scala contains object and package with same name: caps" (measured on the 3.3.8
    // leg). The probed Probe.scala snippet only ever needs kotlinx.coroutines.flow.Flow/FlowKt, which the
    // main runtime classpath alone already provides.
    val mainRuntimeClasspathFiles = sourceSets.main.get().runtimeClasspath
    inputs.files(scalaOracleFiles).withPropertyName("kettleScalaOracleClasspath")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracleFiles.asPath}",
                "-Dkettle.scalaOracle.version=$scalaOracleVersion",
                "-Dkettle.coroutines.testClasspath=${mainRuntimeClasspathFiles.asPath}",
            )
        },
    )
}
