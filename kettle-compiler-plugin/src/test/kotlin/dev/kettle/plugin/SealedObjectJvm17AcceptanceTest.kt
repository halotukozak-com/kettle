package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * A Kotlin `object` child of a `sealed class`, compiled by kotlinc at `-jvm-target 17` or newer, must
 * remain loadable/usable from Scala 3.
 *
 * At JVM 17+ kotlinc emits a real `PermittedSubclasses` attribute (JEP 409) on its `sealed class`, listing
 * only the real Kotlin subclass names it compiled. Kettle's `MODULE_FACADE` mechanism synthesizes an
 * additional class (e.g. `Off$`) that also `extends` the same sealed parent, to give the Kotlin `object`
 * the `MODULE$`-bearing shape Scala 3's object convention needs — but that facade class is never listed in
 * the parent's real `PermittedSubclasses`, so the JVM verifier rejects loading it:
 * `IncompatibleClassChangeError: class kettle.sample.Off$ cannot inherit from sealed class
 * kettle.sample.Toggle`. This happens at class-loading time, unconditionally, which is why `run` below
 * crashes even on a branch that merely references `Off` without matching on it.
 *
 * Below `-jvm-target 17`, kotlinc never emits `PermittedSubclasses`, so no other sealed-hierarchy test in
 * this repo catches it. [KettleEmittedClasspath.from]'s `jvmTarget` parameter lets this test opt in.
 */
class SealedObjectJvm17AcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            sealed class Toggle
            object Off : Toggle()
            data class On(val level: Int) : Toggle()
            """
    }

    private fun fixture(tmp: Path) =
        KettleEmittedClasspath.from(tmp, "Toggle.kt" to FIXTURE_SOURCE.trimIndent(), jvmTarget = "17")

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled = ScalaOracle.compile(
            mapOf("$name.scala" to source),
            consumerOut,
            extraClasspath = listOf(out.classesDir),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.sealedjvm17.$name",
            "run",
        )
    }

    @Test
    fun `a Kotlin object child of a JVM 17+ sealed class is loadable and usable from Scala`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ToggleReferenceConsumer",
            //language=Scala
            """
            package kettle.consumer.sealedjvm17
            import kettle.sample.Off

            object ToggleReferenceConsumer:
              def run: String = Off.getClass.getName
            """.trimIndent(),
        )
        // Loading `Off` at all is the whole proof here: pre-fix, this line never returns -- the JVM
        // verifier throws IncompatibleClassChangeError the moment kettle.sample.Off$ (Kettle's facade,
        // extending the JVM-17+-sealed kettle.sample.Toggle) is class-loaded, before any method on it runs.
        assertEquals("kettle.sample.Off$", result, "expected the real facade class to have loaded; got: $result")
    }

    @Test
    fun `an exhaustive match over the JVM 17+ sealed hierarchy executes both branches`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ToggleMatchConsumer",
            //language=Scala
            """
            package kettle.consumer.sealedjvm17
            import kettle.sample.{Toggle, Off, On}

            object ToggleMatchConsumer:
              def describe(t: Toggle): String = t match
                case Off      => "off"
                case On(lvl) => "on:" + lvl

              def run: String = describe(Off) + "|" + describe(On(5))
            """.trimIndent(),
        )
        assertEquals(
            "off|on:5",
            result,
            "expected both Off and On branches to dispatch and execute correctly; got: $result",
        )
    }
}
