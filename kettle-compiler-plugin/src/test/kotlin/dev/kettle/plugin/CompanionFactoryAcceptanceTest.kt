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
 * FIDELITY-05 (`.planning/FEATURE-PARITY.md`): Kotlin's "companion factory" idiom —
 * `companion object { operator fun invoke(...): T = ... }`, which lets a Kotlin caller write `Foo(...)` as
 * if it were a constructor — is usable from Scala 3 the same way, `Foo(...)`.
 *
 * Verification-first probe (the MIRROR-01/FUTURE-11/FIDELITY-06 precedent): this is not a distinct mechanism
 * needing its own implementation — it is EXACTLY FIDELITY-02's `invoke` -> `apply` operator alias, applied
 * to a COMPANION member (the `GETSTATIC_COMPANION_FIELD` receiver-source case `OperatorAliasRuntimeBacking`
 * already implements and unit-tests). This class proves the specific real-pipeline, real-source shape
 * FIDELITY-05 names — a genuine "factory call" `Foo(args)`, not merely `foo.invoke(args)` on an existing
 * instance — that `OperatorOverloadAcceptanceTest` did not itself cover.
 */
class CompanionFactoryAcceptanceTest {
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

            class Point(val x: Int, val y: Int) {
                companion object {
                    operator fun invoke(x: Int, y: Int): Point = Point(x, y)
                }
            }
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Factory.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        // Found 2026-08-29 (feature-showcase example): facadeForwarders' ordinary `methodForwarders` loop
        // used to walk the operator-alias def's own SYNTHETIC "apply"-named entry too, producing a spurious
        // "expected Point$Companion.apply(...), but that host declares under 'apply': []" runtime-backing
        // skip -- the real alias still got built correctly right after (from `operatorAliases`), so the
        // fixture still executed, but the skip reason itself was signal noise. Fixed in
        // RuntimeBackingSpec.facadeForwarders; see DefaultArgumentAcceptanceTest's identical note.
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
            "kettle.consumer.factory.$name",
            "run",
        )
    }

    @Test
    fun `a companion object with operator fun invoke is callable as a bare factory call, Foo(args)`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "FactoryCall",
                //language=Scala
                """
                package kettle.consumer.factory
                import kettle.sample.Point

                object FactoryCall:
                  def run: String =
                    val p = Point(3, 4)
                    p.x.toString + "," + p.y.toString
                """.trimIndent(),
            )
        assertEquals(
            "3,4",
            result,
            "expected Point(3, 4) via the companion factory alias to construct x=3,y=4; got: $result",
        )
    }

    @Test
    fun `a companion object with a plain non-operator factory method works via ordinary named dispatch`(
        @TempDir tmp: Path,
    ) {
        val src =
            """
            package kettle.sample2

            class Point3(val x: Int, val y: Int) {
                companion object {
                    fun create(x: Int, y: Int): Point3 = Point3(x, y)
                }
            }
            """.trimIndent()
        val out = KettleEmittedClasspath.from(tmp, "Factory2.kt" to src)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )
        val consumerOut = Files.createDirectories(tmp.resolve("PlainFactory"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "PlainFactory.scala" to
                        """
                        package kettle.consumer.factory
                        import kettle.sample2.Point3

                        object PlainFactory:
                          def run: String =
                            val p = Point3.create(5, 6)
                            p.x.toString + "," + p.y.toString
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.factory.PlainFactory",
                "run",
            )
        assertEquals("5,6", result, "expected Point3.create(5, 6); got: $result")
    }
}
