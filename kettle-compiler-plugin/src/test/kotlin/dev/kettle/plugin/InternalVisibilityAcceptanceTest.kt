package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * FIDELITY-06 (`.planning/FEATURE-PARITY.md`): a Kotlin `internal` declaration should not leak into a Scala
 * 3 consumer's visible surface. Without Kettle, raw Kotlin bytecode compiles `internal` to a PUBLIC method
 * with a mangled name (e.g. `foo$module_kettle_sample`) -- visible, callable, and confusing from any JVM
 * caller including a plain-Java-interop Scala consumer, breaking encapsulation.
 *
 * Verification-first probe (the MIRROR-01/named-argument/FUTURE-11 precedent): `KotlinToScala3Mapper`
 * already filters every mapped declaration list down to `KVisibility.PUBLIC` only (grep-verified across all
 * 10 call sites in `KotlinToScala3Mapper.kt`) -- an `internal` (or `protected`/`private`) declaration is
 * absent from Kettle-emitted TASTY entirely, not merely renamed. This is arguably a CLEANER outcome than the
 * literal "Scala 3 package-private" shape this row originally imagined: a Scala consumer of Kettle-emitted
 * TASTY cannot see an `internal` member at all, matching Kotlin's own definition that `internal` means
 * "invisible outside this module" -- rather than exposing it as a same-package-only symbol a same-package
 * Scala file could still reference.
 */
class InternalVisibilityAcceptanceTest {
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

            fun publicFun(): String = "public:" + internalFun()

            internal fun internalFun(): String = "internal-value"

            class Widget(val label: String) {
                fun publicMethod(): String = "widget:" + internalMethod()
                internal fun internalMethod(): String = "internal-method"
            }

            internal class InternalWidget(val x: Int)

            internal val internalTopLevelVal: Int = 42
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Internal.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
        expectSuccess: Boolean = true,
    ): Pair<Boolean, String> {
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
                extraClasspath = listOf(out.classesDir),
                options = if (expectSuccess) listOf("-Werror") else emptyList(),
            )
        return compiled.success to compiled.output
    }

    @Test
    fun `a public top-level function and an internal top-level function both compile through Kettle without warnings, and the public one is callable`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("PublicCaller"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "PublicCaller.scala" to
                        """
                        package kettle.consumer.internalvis
                        import kettle.sample.publicFun

                        object PublicCaller:
                          def run: String = publicFun()
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.internalvis.PublicCaller",
                "run",
            )
        assertEquals(
            "public:internal-value",
            result,
            "expected publicFun() to call through to the real internal impl; got: $result",
        )
    }

    @Test
    fun `a Scala consumer cannot reference the internal top-level function by name -- it is genuinely absent from the emitted TASTY surface`(
        @TempDir tmp: Path,
    ) {
        val (success, output) =
            run(
                tmp,
                "TouchInternalFun",
                //language=Scala
                """
                package kettle.consumer.internalvis
                import kettle.sample.internalFun

                object TouchInternalFun:
                  def run: String = internalFun()
                """.trimIndent(),
                expectSuccess = false,
            )
        assertFalse(
            success,
            "expected the consumer to FAIL to compile since internalFun should not be TASTY-visible; output:\n$output",
        )
        assertTrue(
            output.contains("internalFun", ignoreCase = true) || output.contains("not found", ignoreCase = true) ||
                output.contains("not a member", ignoreCase = true),
            "expected a not-found-style error naming internalFun; got:\n$output",
        )
    }

    @Test
    fun `an internal top-level class is genuinely absent from the emitted TASTY surface`(
        @TempDir tmp: Path,
    ) {
        val (success, output) =
            run(
                tmp,
                "TouchInternalClass",
                //language=Scala
                """
                package kettle.consumer.internalvis
                import kettle.sample.InternalWidget

                object TouchInternalClass:
                  def run: Int = new InternalWidget(5).x
                """.trimIndent(),
                expectSuccess = false,
            )
        assertFalse(
            success,
            "expected the consumer to FAIL to compile since InternalWidget should not be TASTY-visible; output:\n$output",
        )
    }

    @Test
    fun `an internal member of a public class is genuinely absent, but the public member of the same class works`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("WidgetCaller"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "WidgetCaller.scala" to
                        """
                        package kettle.consumer.internalvis
                        import kettle.sample.Widget

                        object WidgetCaller:
                          def run: String =
                            val w = new Widget("lbl")
                            w.publicMethod()
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.internalvis.WidgetCaller",
                "run",
            )
        assertEquals(
            "widget:internal-method",
            result,
            "expected publicMethod() to call through to the real internal impl; got: $result",
        )

        val (internalMemberSuccess, internalMemberOutput) =
            run(
                tmp,
                "WidgetInternalTouch",
                //language=Scala
                """
                package kettle.consumer.internalvis
                import kettle.sample.Widget

                object WidgetInternalTouch:
                  def run: String = new Widget("lbl").internalMethod()
                """.trimIndent(),
                expectSuccess = false,
            )
        assertFalse(
            internalMemberSuccess,
            "expected the consumer to FAIL to compile since Widget.internalMethod should not be TASTY-visible; output:\n$internalMemberOutput",
        )
    }
}
