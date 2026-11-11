package dev.kettle.gradle

import dev.kettle.gradle.support.KettleSampleProject
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Proven against a real, PACKAGED, Gradle-built JAR: a real Scala 3 project can add a Kotlin library built
 * with Kettle as a dependency, and `scalac` resolves/typechecks it via generated TASTY with no Java-interop
 * fallback.
 *
 * **This is the only test in the repository that puts a real, Gradle-built, packaged JAR on a real
 * `scalac` classpath.** Every other acceptance test across Phases 2-8 compiles a Scala 3 consumer against
 * a classes DIRECTORY produced in-process by kctfork -- none has ever consumed a real, published JAR built
 * by a real Gradle build. "Add as a dependency" means a jar on a classpath, and only this test exercises
 * that path. Three things only this test can catch, none of which any directory-based test exercises:
 *  1. Jar-classpath TASTY lookup -- dotc's classpath scanner reads a jar entry differently than a file on
 *     disk under a directory root.
 *  2. `kettleAttachTastyMain` running as a real Gradle task (not a direct call from a test helper).
 *  3. A `.kettle-backing` sidecar leaking into a published artifact -- `RuntimeBackingPass` deletes every
 *     sidecar it applies; only jar packaging would catch one that survived.
 *
 * The Gradle build itself is slow (a real `kotlinc` + the real Kettle plugin + a real `jar` task), so it
 * runs exactly ONCE for the whole class via the lazily-built [jar], shared by every `@Test` method below --
 * reusing [KettleSampleProject]/`GradleRunner`, the same harness [KettleGradlePluginFunctionalTest] already
 * uses, rather than inventing a second Gradle integration mechanism.
 */
class ScalaConsumerDependencyTest {
    companion {
        private const val CONSUMER_FQN = "kettle.consumer.dep.DepConsumer"

        /**
         * Exercises, in one consumer, the three TASTY-only shapes plus the plain top-level function's own
         * facade forwarding:
         *  - `Point(3, -4)` -- a case-class `apply`.
         *  - `case Point(x, y) =>` -- a case-class pattern match WITH BINDING, which needs a real
         *    `unapply` in TASTY. A Scala 3 consumer reading a plain Kotlin jar through Java
         *    classfile interop could compile a *type test* (`p.isInstanceOf[Point]`) but never this.
         *  - `p.manhattan()` -- an extension method called with dot-syntax, needing the TASTY `EXTENSION`
         *    flag; Java interop has no notion of a Kotlin extension function at all.
         *  - `describe(p)` -- a plain top-level function, needing the `MODULE$` facade forwarder.
         */
        //language=Scala
        private val CONSUMER_SOURCE = """
            package kettle.consumer.dep
            import com.example.{Point, describe, manhattan}
            object DepConsumer:
              def run: String =
                val p = Point(3, -4)
                val shape = p match
                  case Point(x, y) => s"${'$'}x/${'$'}y"
                s"${'$'}shape|${'$'}{p.manhattan()}|${'$'}{describe(p)}"
        """.trimIndent()

        /**
         * Test-harness-only classpath addition: `ScalaOracle`'s own invocation classpath is Scala-only, but
         * a real consumer of a Kettle-built Kotlin library gets `kotlin-stdlib` transitively
         * (`ExtensionRuntimeRoundTripTest`'s own idiom).
         */
        private val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        /** The real, Gradle-built jar, assembled exactly ONCE and shared by every `@Test` below. */
        private val jar: Path by lazy { buildJar() }

        private fun buildJar(): Path {
            val projectDir = Files.createTempDirectory("kettle-sample-consumer-dep")
            KettleSampleProject.write(projectDir)
            val result = GradleRunner
                .create()
                .withProjectDir(projectDir.toFile())
                .withArguments("jar", "--stacktrace")
                .forwardOutput()
                .build()
            assertEquals(TaskOutcome.SUCCESS, result.task(":compileKotlin")?.outcome, result.output)
            assertEquals(
                TaskOutcome.SUCCESS,
                result.task(":kettleAttachTastyMain")?.outcome,
                "the attribution task did not run as a real Gradle task\n" + result.output,
            )
            assertEquals(TaskOutcome.SUCCESS, result.task(":jar")?.outcome, result.output)
            return KettleSampleProject.jarFile(projectDir)
        }

        /**
         * Copies [source] to [dest] verbatim EXCEPT for entries ending in `.tasty` -- the negative control
         * that proves the TASTY is load-bearing, not merely present alongside a Java-interop-readable jar.
         */
        private fun stripTasty(source: Path, dest: Path) {
            ZipInputStream(Files.newInputStream(source)).use { zin ->
                ZipOutputStream(Files.newOutputStream(dest)).use { zout ->
                    var entry = zin.nextEntry
                    while (entry != null) {
                        if (!entry.name.endsWith(".tasty")) {
                            zout.putNextEntry(ZipEntry(entry.name))
                            zin.copyTo(zout)
                            zout.closeEntry()
                        }
                        zin.closeEntry()
                        entry = zin.nextEntry
                    }
                }
            }
        }
    }

    @Test
    fun `the built jar contains tasty beside class and no sidecar`() {
        val entries = ZipFile(jar.toFile()).names
        entries shouldContain "com/example/Point.class"
        entries shouldContain "com/example/Point.tasty"
        withClue("the Kettle-authored, runtime-backed module class is missing -- jar entries: $entries") {
            entries shouldContain $$"com/example/Point$.class"
        }
        withClue("the top-level-declarations facade tasty is missing -- jar entries: $entries") {
            entries shouldContain $$"com/example/Library$package.tasty"
        }
        val sidecars = entries.filter { it.endsWith(".kettle-backing") }
        withClue("a .kettle-backing sidecar leaked into the published jar: $sidecars\nall entries: $entries") {
            sidecars.shouldBeEmpty()
        }
    }

    @Test
    fun `a real scalac typechecks a scala 3 consumer with the jar on its classpath`(
        @TempDir tmp: Path,
    ) {
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-out"))
        val compiled = ScalaOracle.compile(
            mapOf("DepConsumer.scala" to CONSUMER_SOURCE),
            consumerOut,
            extraClasspath = [jar],
            options = ["-Werror"],
        )
        withClue(
            "a real scalac failed to typecheck a Scala 3 consumer against the real Gradle-built jar -- " +
                "this is ARROW-01's core clause. The consumer exercises a case-class apply, a case-class " +
                "pattern match with binding (unapply), an extension method with dot-syntax, and a " +
                "top-level function.\n" + compiled.output,
        ) {
            compiled.success.shouldBeTrue()
        }
    }

    @Test
    fun `the consumer executes against the jar and returns the right value`(
        @TempDir tmp: Path,
    ) {
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-out"))
        val compiled = ScalaOracle.compile(
            mapOf("DepConsumer.scala" to CONSUMER_SOURCE),
            consumerOut,
            extraClasspath = [jar],
            options = ["-Werror"],
        )
        withClue("consumer compilation against the real jar failed:\n" + compiled.output) {
            compiled.success.shouldBeTrue()
        }

        val result = try {
            ScalaOracle.invokeObjectMethod(
                [consumerOut, jar, kotlinStdlibJar],
                CONSUMER_FQN,
                "run",
            )
        } catch (e: Throwable) {
            throw AssertionError(
                "executing the consumer against the real Gradle-built jar failed -- a " +
                    "NoSuchFieldError: MODULE$ here would mean 08-05's facade backing did not survive " +
                    "jar packaging",
                e,
            )
        }
        assertEquals("3/-4|7|point", result)
    }

    @Test
    fun `the same consumer FAILS to compile against the same jar with its tasty entries removed`(
        @TempDir tmp: Path,
    ) {
        val strippedJar = tmp.resolve("stripped.jar")
        stripTasty(jar, strippedJar)

        val consumerOut = Files.createDirectories(tmp.resolve("consumer-out"))
        val compiled = ScalaOracle.compile(
            mapOf("DepConsumer.scala" to CONSUMER_SOURCE),
            consumerOut,
            extraClasspath = [strippedJar],
            // No -Werror: a genuine hard compile error is expected here, not a warning promoted to one
            // (SealedHierarchyAcceptanceTest's consumerResultWithoutWerror idiom).
        )

        withClue(
            "the SAME consumer against the SAME jar with .tasty removed should fail to compile -- if it " +
                "succeeds, scalac never actually needed TASTY to resolve com.example.Point, meaning the " +
                "typecheck test would pass for the wrong reason (Java-interop fallback, not real TASTY " +
                "resolution). This is the most important test in this plan.\n" + compiled.output,
        ) {
            compiled.success.shouldBeFalse()
        }
        withClue(
            "expected the diagnostic to mention the pattern match or the extension method -- the shapes " +
                "Java interop cannot supply:\n" + compiled.output,
        ) {
            (
                "Point" in compiled.output ||
                    "manhattan" in compiled.output ||
                    "unapply" in compiled.output ||
                    "not found" in compiled.output.lowercase() ||
                    "not a member" in compiled.output.lowercase()
            ).shouldBeTrue()
        }
    }

    @Test
    fun `the stripped jar still contains the class files`(
        @TempDir tmp: Path,
    ) {
        val strippedJar = tmp.resolve("stripped.jar")
        stripTasty(jar, strippedJar)

        val entries = ZipFile(strippedJar.toFile()).names
        withClue(
            "the stripped jar lost its class files too -- the previous test would then fail because the " +
                "jar was emptied, not because TASTY was specifically removed. entries: $entries",
        ) {
            entries shouldContain "com/example/Point.class"
        }
        withClue("the stripped jar still has .tasty entries, so it is not a valid negative control: $entries") {
            entries.filter { it.endsWith(".tasty") }.shouldBeEmpty()
        }
    }
}
