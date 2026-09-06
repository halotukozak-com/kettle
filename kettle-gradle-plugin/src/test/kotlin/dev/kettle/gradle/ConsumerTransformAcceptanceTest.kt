package dev.kettle.gradle

import dev.kettle.gradle.support.KettleConsumerSampleProject
import dev.kettle.testkit.ScalaOracle
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.zip.ZipFile

/**
 * DELIVER-01 + ROADMAP success criterion 4's positive half, proven end-to-end for the Gradle
 * artifact-transform delivery path — the published-jar analogue of [ScalaConsumerDependencyTest], but
 * for `dev.kettle.consumer` + a normal `implementation(...)` of a plain (NOT Kettle-built) Kotlin jar
 * instead of the library-author path.
 *
 * The three things only a real, packaged-jar-on-real-scalac test catches (per
 * [ScalaConsumerDependencyTest]'s KDoc) are covered here for the transform path:
 *  1. jar-classpath TASTY lookup by a real nested `compileScala` (dotc's classpath scanner reading a jar
 *     entry, not a directory root);
 *  2. the transform running as a real Gradle artifact transform (not a direct helper call);
 *  3. a real JVM executing the compiled program against Gradle's own resolved `runtimeClasspath`.
 *
 * Run on BOTH Scala 3 matrix legs as two strictly-sequential invocations
 * (`-PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4`) — never concurrent
 * (nested-`GradleRunner` concurrent-build hazard).
 */
class ConsumerTransformAcceptanceTest {
    companion object {
        private const val CONSUMER_FQN = "kettle.consumer.transform.TransformConsumer"

        /**
         * Test-harness-only classpath addition: the transform's derived jar keeps the ORIGINAL
         * plain-kotlinc `.class` files, which still call `kotlin.jvm.internal.Intrinsics` at execution
         * time even though the Scala 3 consumer resolves everything through TASTY at compile time
         * ([ScalaConsumerDependencyTest]'s own idiom).
         */
        private val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }
    }

    @Test
    fun `a real scala 3 gradle consumer compiles and executes against the transform-derived runtimeClasspath jar`(
        @TempDir projectDir: Path,
    ) {
        KettleConsumerSampleProject.write(projectDir)

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir.toFile())
                .withArguments("compileScala", "kettleResolveRuntimeClasspath", "--stacktrace")
                .forwardOutput()
                .build()

        assertEquals(
            TaskOutcome.SUCCESS,
            result.task(":compileScala")?.outcome,
            "compileScala did not succeed inside the nested build\n" + result.output,
        )

        // ROADMAP criterion 4's positive half: exactly ONE derived jar on the resolved runtimeClasspath
        // for the fixture dependency — substitution (one entry per dependency), not a prepend (two).
        val resolved = KettleConsumerSampleProject.resolvedRuntimeClasspathDir(projectDir)
        val files = Files.list(resolved).use { it.sorted().toList() }
        val derivedJars = files.filter { it.fileName.toString().endsWith("-kettle-derived.jar") }
        assertEquals(
            1,
            derivedJars.size,
            "expected exactly one *-kettle-derived.jar on the resolved runtimeClasspath, found: $files",
        )
        val derivedJar = derivedJars.single()

        // The resolved jar's own Money.class entry must carry the TASTY class-file attribute
        // (KettleGradlePluginFunctionalTest's byte-scan idiom).
        val moneyClassBytes =
            ZipFile(derivedJar.toFile()).use { zip ->
                val entry =
                    zip.getEntry("kettle/dataenum/Money.class")
                        ?: error(
                            "no kettle/dataenum/Money.class in $derivedJar; entries: " +
                                zip.stream().map { it.name }.toList(),
                        )
                zip.getInputStream(entry).use { it.readBytes() }
            }
        assertTrue(
            String(moneyClassBytes, StandardCharsets.ISO_8859_1).contains("TASTY"),
            "the resolved derived jar's kettle/dataenum/Money.class carries no TASTY attribute — " +
                "scalac would silently ignore the generated .tasty and fall back to Java interop",
        )

        val scalaClassesDir = KettleConsumerSampleProject.scalaClassesDir(projectDir)
        assertTrue(Files.isDirectory(scalaClassesDir)) {
            val tree = Files.walk(projectDir.resolve("build/classes")).use { it.toList() }
            "compileScala did not write to $scalaClassesDir — actual build/classes tree: $tree"
        }

        // The execute half: a real JVM runs the compiled Scala program against the resolved (transformed)
        // jar + kotlin-stdlib, mirroring ConsumerJarOracle.run's classpath composition.
        val executed =
            ScalaOracle.invokeObjectMethod(
                listOf(scalaClassesDir, derivedJar, kotlinStdlibJar),
                CONSUMER_FQN,
                "run",
            )
        assertEquals(
            8,
            executed,
            "a real JVM executed the compiled Scala program against the transform-derived jar but did " +
                "not return 8 (Money(5,\"USD\").copy(amount = 8) pattern-matched back to 8); got " +
                "$executed (${executed?.javaClass?.name})",
        )
    }
}
