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
 * Row 26 (`.planning/FEATURE-PARITY.md`): a Kotlin class-BODY `var` property is both READABLE and
 * WRITABLE from Scala 3 — `b.x = 5` genuinely mutates the real Kotlin instance, not just typechecks.
 *
 * Ground-truth measured (`MutablePropertyGroundTruthTest`): real scalac pickles a class-body `var x: T` as
 * a `MUTABLE`-flagged VALDEF plus a separate sibling `DEFDEF x_= (x$1: T): Unit`, flagged both `MUTABLE`
 * and `FIELDaccessor` — `Scala3TreePickler.mutableSetterDefDef` reproduces this, and
 * `PlainAccessorRuntimeBacking`'s new setter counterpart backs it with real, executable bytecode
 * (`PUTFIELD`, or `INVOKEVIRTUAL` the real `setX(...)` when no same-named field exists — the write-side
 * mirror of FIDELITY-04's own getter fallback, covering a delegated `var` too).
 *
 * A constructor-`var` property (`class Box(var x: Int)`) is a DIFFERENT, PARAM/CASEaccessor-based shape,
 * not exercised here — out of this row's own scope (see `Scala3ValDef.isMutable`'s own KDoc).
 */
class MutablePropertyAcceptanceTest {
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

            class Counter {
                var value: Int = 0
            }

            class Named {
                var label: String = "initial"
            }

            class LazyBackedCounter {
                var tracked: Int by CountingDelegate(0)
            }

            class CountingDelegate(private var backing: Int) {
                operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): Int = backing
                operator fun setValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>, value: Int) { backing = value }
            }
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Mutable.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled =
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.mutable.$name",
            "run",
        )
    }

    @Test
    fun `an Int var property is readable and writable, and the write really mutates the instance`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "IntCounter",
                //language=Scala
                """
                package kettle.consumer.mutable
                import kettle.sample.Counter

                object IntCounter:
                  def run: String =
                    val c = new Counter()
                    val before = c.value
                    c.value = 42
                    val after = c.value
                    before.toString + "->" + after.toString
                """.trimIndent(),
            )
        assertEquals("0->42", result, "expected value to start at 0 and read back 42 after assignment; got: $result")
    }

    @Test
    fun `a String var property is writable, and reassigning it twice keeps the latest write`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "NamedConsumer",
                //language=Scala
                """
                package kettle.consumer.mutable
                import kettle.sample.Named

                object NamedConsumer:
                  def run: String =
                    val n = new Named()
                    n.label = "first"
                    n.label = "second"
                    n.label
                """.trimIndent(),
            )
        assertEquals("second", result, "expected the LATEST write to win; got: $result")
    }

    @Test
    fun `a var property delegated to a custom read-write delegate is writable, closing the FIDELITY-04 var scope note`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "DelegatedMutable",
                //language=Scala
                """
                package kettle.consumer.mutable
                import kettle.sample.LazyBackedCounter

                object DelegatedMutable:
                  def run: String =
                    val c = new LazyBackedCounter()
                    val before = c.tracked
                    c.tracked = 99
                    val after = c.tracked
                    before.toString + "->" + after.toString
                """.trimIndent(),
            )
        assertEquals("0->99", result, "expected tracked to start at 0 and read back 99 after assignment; got: $result")
    }
}
