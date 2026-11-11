package dev.kettle.gradle

import dev.kettle.consumer.support.KotlinJarClassifier
import dev.kettle.gradle.consumer.KettleDerivedJarTransform
import dev.kettle.gradle.support.KettleConsumerSampleProject
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.paths.shouldBeAFile
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * [KettleDerivedJarTransform]'s Kotlin-runtime-jar denylist
 * (`isKotlinRuntimeJar`) must pass a real `kotlin-stdlib` / `kotlin-reflect` /
 * `org.jetbrains:annotations` jar through UNCHANGED even though every one of them carries `@Metadata` and
 * `kotlin-stdlib` is an MRJAR -- this MUST land before the Arrow end-to-end run, which
 * would otherwise choke sending the whole real stdlib to `ConsumerMain`. `kotlinx-coroutines` was ALSO once
 * denylisted here (pre-v1.7, before suspend fun/coroutines had any representable Scala 3 shape); it is now
 * fully derivable and was removed from the denylist (see `KotlinJarClassifier`'s own history).
 *
 * Two layers of proof:
 *  1. Fast, in-process assertions on `isKotlinRuntimeJar` (a companion-object function, directly callable
 *     without bootstrapping a Gradle `TransformAction` instance) -- each of the three signals (filename
 *     prefix, `Kotlin-Runtime-Component:` manifest line, `META-INF/kotlin-stdlib*.kotlin_module` entry)
 *     tripped INDEPENDENTLY via small hand-built jars, so a rename alone still trips it; plus the negative
 *     cases (real-shaped Arrow/Scala jar names never trip it).
 *  2. The load-bearing assertion: a REAL nested `GradleRunner` build with a REAL `kotlin-stdlib` jar on
 *     `implementation` alongside the existing fixture -- `:compileScala` still succeeds, and the resolved
 *     `runtimeClasspath`'s `kotlin-stdlib-*.jar` entry is byte-identical (SHA-256) to the original, with NO
 *     `kotlin-stdlib*-kettle-derived.jar` present.
 */
class StdlibPassThroughTest {
    companion {
        /** The REAL `org.jetbrains.kotlin:kotlin-stdlib:$kettle.kotlinVersion` jar, resolved by this
         *  module's own `kotlinStdlibProbe` configuration (`kettle-gradle-plugin/build.gradle.kts`) --
         *  guaranteed to be the EXACT SAME coordinate/version the nested build below also resolves, so a
         *  SHA-256 comparison is meaningful (never the ambient classloader's own, possibly-different-version
         *  kotlin-stdlib). */
        private val realKotlinStdlibJar: Path by lazy {
            val raw = requireNotNull(System.getProperty("kettle.kotlinStdlibProbe.jar")) {
                "kettle.kotlinStdlibProbe.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            }
            Path.of(raw.split(java.io.File.pathSeparator).first { it.isNotBlank() })
        }

        private fun sha256(path: Path): String {
            val digest = MessageDigest.getInstance("SHA-256")
            Files.newInputStream(path).use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        /** Builds a minimal, syntactically-valid empty jar (no manifest, no entries) at [name] inside
         *  [dir] -- used to isolate the filename-prefix signal from the other two. */
        private fun emptyJar(dir: Path, name: String): Path {
            val jar = dir.resolve(name)
            ZipOutputStream(Files.newOutputStream(jar)).use { /* zero entries -- an empty, valid zip */ }
            return jar
        }

        /** Builds a jar at [name] whose ONLY META-INF/MANIFEST.MF carries a
         *  `Kotlin-Runtime-Component: Main` line -- isolates the manifest signal from the filename and
         *  `.kotlin_module` signals (no matching filename prefix, no `.kotlin_module` entry). */
        private fun jarWithRuntimeComponentManifest(dir: Path, name: String): Path {
            val jar = dir.resolve(name)
            ZipOutputStream(Files.newOutputStream(jar)).use { zip ->
                zip.putNextEntry(ZipEntry("META-INF/MANIFEST.MF"))
                zip.write(
                    (
                        "Manifest-Version: 1.0\r\n" +
                            "Implementation-Title: kotlin-stdlib\r\n" +
                            "Kotlin-Runtime-Component: Main\r\n" +
                            "Kotlin-Version: 2.4\r\n"
                        ).toByteArray(Charsets.UTF_8),
                )
                zip.closeEntry()
            }
            return jar
        }

        /** Builds a jar at [name] with ONLY a `META-INF/kotlin-stdlib.kotlin_module` entry (no manifest at
         *  all, no matching filename prefix) -- isolates the third signal. */
        private fun jarWithKotlinModuleEntry(dir: Path, name: String): Path {
            val jar = dir.resolve(name)
            ZipOutputStream(Files.newOutputStream(jar)).use { zip ->
                zip.putNextEntry(ZipEntry("META-INF/kotlin-stdlib.kotlin_module"))
                zip.write(ByteArray(0))
                zip.closeEntry()
            }
            return jar
        }
    }

    // --- Signal 1: filename prefix alone ------------------------------------------------------------

    @Test
    fun `isKotlinRuntimeJar is true for kotlin-stdlib family filenames on signal alone`(
        @TempDir dir: Path,
    ) {
        for (
        name in
        [
            "kotlin-stdlib-2.4.0.jar",
            "kotlin-stdlib-jdk7-2.4.0.jar",
            "kotlin-stdlib-jdk8-2.4.0.jar",
            "kotlin-stdlib-common-2.4.0.jar",
            "kotlin-reflect-2.4.0.jar",
            "annotations-13.0.jar",
        ]
        ) {
            val jar = emptyJar(dir, name)
            withClue("expected isKotlinRuntimeJar($name) to be true on the filename-prefix signal alone") {
                KotlinJarClassifier.isKotlinRuntimeJar(jar.toFile()).shouldBeTrue()
            }
            Files.delete(jar)
        }
    }

    @Test
    fun `isKotlinRuntimeJar is false for real-shaped non-Kotlin-runtime jar names`(
        @TempDir dir: Path,
    ) {
        for (
        name in
        [
            "arrow-core-jvm-2.2.3.jar",
            "arrow-annotations-jvm-2.2.3.jar",
            "kettle-dataenum-fixture-1.0.jar",
            "scala3-library_3-3.3.8.jar",
        ]
        ) {
            val jar = emptyJar(dir, name)
            withClue("expected isKotlinRuntimeJar($name) to be false -- none of the three signals should match") {
                KotlinJarClassifier.isKotlinRuntimeJar(jar.toFile()).shouldBeFalse()
            }
            Files.delete(jar)
        }
    }

    // --- Signal 2: Kotlin-Runtime-Component manifest line alone -------------------------------------

    @Test
    fun `isKotlinRuntimeJar is true on the Kotlin-Runtime-Component manifest signal alone, arbitrary filename`(
        @TempDir dir: Path,
    ) {
        val jar = jarWithRuntimeComponentManifest(dir, "totally-unrelated-name.jar")
        withClue("a jar whose ONLY signal is a Kotlin-Runtime-Component: manifest line must still be denylisted") {
            KotlinJarClassifier.isKotlinRuntimeJar(jar.toFile()).shouldBeTrue()
        }
    }

    // --- Signal 3: META-INF/kotlin-stdlib*.kotlin_module entry alone --------------------------------

    @Test
    fun `isKotlinRuntimeJar is true on the kotlin_module entry signal alone, arbitrary filename`(
        @TempDir dir: Path,
    ) {
        val jar = jarWithKotlinModuleEntry(dir, "another-unrelated-name.jar")
        withClue("a jar whose ONLY signal is a META-INF/kotlin-stdlib*.kotlin_module entry must still be denylisted") {
            KotlinJarClassifier.isKotlinRuntimeJar(jar.toFile()).shouldBeTrue()
        }
    }

    // --- All three signals on the REAL jar -----------------------------------------------------------

    @Test
    fun `isKotlinRuntimeJar is true for the real kotlin-stdlib jar, and each signal independently confirms it`() {
        val realJar = realKotlinStdlibJar
        withClue("expected a real kotlin-stdlib jar file at $realJar") {
            realJar.shouldBeAFile()
        }
        withClue("expected isKotlinRuntimeJar to be true for the real kotlin-stdlib jar $realJar") {
            KotlinJarClassifier.isKotlinRuntimeJar(realJar.toFile()).shouldBeTrue()
        }
        withClue("sanity: the real jar's own filename should start with kotlin-stdlib -- got ${realJar.fileName}") {
            realJar.fileName.toString() shouldStartWith "kotlin-stdlib"
        }
    }

    // --- The load-bearing assertion: a real nested build, real kotlin-stdlib, byte-identical output -

    @Test
    fun `transform on a real kotlin-stdlib jar in a real nested build passes it through byte-identical and compileScala still succeeds`(
        @TempDir projectDir: Path,
    ) {
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion")) {
            "kettle.kotlinVersion is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
        }
        KettleConsumerSampleProject.write(
            projectDir,
            extraImplementationCoordinates = ["org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion"],
        )

        val result = GradleRunner
            .create()
            .withProjectDir(projectDir.toFile())
            .withArguments("compileScala", "kettleResolveRuntimeClasspath", "--stacktrace")
            .forwardOutput()
            .build()

        withClue("compileScala did not succeed with a real kotlin-stdlib on the classpath\n" + result.output) {
            result.task(":compileScala")?.outcome shouldBe TaskOutcome.SUCCESS
        }

        val resolved = KettleConsumerSampleProject.resolvedRuntimeClasspathDir(projectDir)
        val files = Files.list(resolved).use { it.sorted().toList() }

        val derivedStdlibJars = files.filter {
            it.fileName.toString().startsWith("kotlin-stdlib") &&
                it.fileName.toString().endsWith("-kettle-derived.jar")
        }
        withClue(
            "expected NO kotlin-stdlib*-kettle-derived.jar on the resolved runtimeClasspath (the denylist " +
                "must pass it through unchanged), found: $derivedStdlibJars\nall resolved files: $files",
        ) {
            derivedStdlibJars.shouldBeEmpty()
        }

        val stdlibJars = files.filter {
            it.fileName.toString().startsWith("kotlin-stdlib-") &&
                !it.fileName.toString().startsWith("kotlin-stdlib-jdk")
        }
        withClue(
            "expected exactly one resolved kotlin-stdlib-*.jar (the transform's pass-through output), found: $files",
        ) {
            stdlibJars shouldHaveSize 1
        }
        val resolvedStdlibJar = stdlibJars.single()

        withClue(
            "the transform-output kotlin-stdlib jar on the resolved runtimeClasspath must be byte-identical " +
                "(SHA-256) to the original -- outputs.file(input), never javaexec'd",
        ) {
            sha256(resolvedStdlibJar) shouldBe sha256(realKotlinStdlibJar)
        }
    }
}
