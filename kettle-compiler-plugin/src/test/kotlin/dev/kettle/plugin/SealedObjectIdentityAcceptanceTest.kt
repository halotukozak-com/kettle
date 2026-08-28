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
 * FIDELITY-13 (`.planning/REQUIREMENTS.md`), the Kotlin-produces-it direction: a Kotlin `object` case of a
 * sealed hierarchy pattern-matches correctly from Scala 3 when the value was produced by REAL KOTLIN CODE
 * (e.g. a function that returns the singleton), not only when a Scala source file constructs it literally.
 *
 * Root cause: `MODULE_FACADE` builds a class (e.g. `Off$`) that is a runtime identity PARALLEL to the real
 * Kotlin singleton (`Off`, reached via `Off.INSTANCE`) rather than the same one — so `Off$.MODULE$ ==
 * Off.INSTANCE` was false, and `case Off =>` (a stable-id pattern, compiled by scalac as
 * `Off$.MODULE$.equals(scrutinee)` -- javap-verified against a real scalac 3.3.8 compile, see this class's
 * own KDoc history) genuinely failed to match a real Kotlin function's return value with `scala.MatchError`.
 *
 * Fixed by giving the facade its own `equals`/`hashCode` recognizing any instance of the real host class as
 * the same value — sound here because a singleton `object` case carries no state, so any two instances
 * (real or facade) of the same class ARE the same value by construction. **What this does NOT fix** (still
 * open, same FIDELITY-13 entry): the REVERSE direction — a Scala-constructed facade instance passed into
 * real Kotlin code that does `is Off` (a hard JVM `instanceof`, not `equals`) still fails, since kotlinc
 * compiles `Off` as `public final class... private Off()` (javap-verified on real vendored `arrow.core.None`
 * during this same investigation) — no subtype relationship can bridge that without patching the real
 * class's own `final`/constructor-visibility, out of this fix's scope.
 */
class SealedObjectIdentityAcceptanceTest {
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

            fun makeOff(): Toggle = Off
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Toggle.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled =
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.sealedidentity.$name",
            "run",
        )
    }

    @Test
    fun `a singleton case returned by a real Kotlin function pattern-matches correctly`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "IdentityConsumer",
                //language=Scala
                """
                package kettle.consumer.sealedidentity
                import kettle.sample.{Toggle, Off, On}
                import kettle.sample.makeOff

                object IdentityConsumer:
                  def describe(t: Toggle): String = t match
                    case Off      => "off"
                    case On(lvl) => "on:" + lvl

                  def run: String = describe(makeOff())
                """.trimIndent(),
            )
        assertEquals(
            "off",
            result,
            "expected the REAL Kotlin Off.INSTANCE (returned by makeOff(), not constructed as a Scala " +
                "literal) to still match `case Off =>`; got: $result",
        )
    }
}
