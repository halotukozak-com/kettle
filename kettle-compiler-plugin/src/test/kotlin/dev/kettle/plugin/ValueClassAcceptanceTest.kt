package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * VALCLASS-01 (`.planning/FEATURE-PARITY.md`, `17-VALUE-CLASS-VERDICT.md` — `valclass-01 route: ship`):
 * the TABLE-STAKES slice of `@JvmInline value class` support now SHIPS (17-02). A Kotlin TOP-LEVEL function
 * taking or returning a single-field value class over a primitive or `String`, at a DIRECT non-nullable
 * parameter/return position, is callable from a Scala 3 consumer and executes correctly — the value class
 * is ERASED to its underlying type in the emitted TASTY (`erase-everywhere`; the value-class name never
 * reaches emitted TASTY, `Scala3TreePickler.kt` is byte-identical) and a runtime-backing forwarder resolves
 * kotlinc's real `-<hash>` name-mangled host method by scanning the compiled host `.class`.
 *
 * **Still refused** (criterion 4, covered by a green assertion here or in `ValueClassIrProbeTest`): a value
 * class at a GENERIC position (`List<Meters>`), a NULLABLE position (`Meters?`), an `Any`/type-parameter
 * position, a NON-PRIMITIVE underlying (`value class Names(val all: List<String>)`), a NESTED value class,
 * an INTERFACE-implementing value class (17-03), `kotlin.Result` (17-03), and class-member/property/
 * constructor-parameter value-class positions (`valclass scope: functions`). `kotlin.UInt`/`ULong`/`UByte`/
 * `UShort` ride the same mechanism (17-03).
 *
 * **Pre-2026-08-29 history** (why this test used to assert refusal): a value-class-typed function was mapped
 * as if the value class were an ordinary reference type — TYPECHECKED fine from a real Scala 3 consumer,
 * then genuinely THREW `InvocationTargetException` at runtime the moment it was called, because a value
 * class's real `<init>` is PRIVATE+SYNTHETIC and any function taking one as a parameter gets kotlinc's own
 * undocumented name-mangling hash suffix. 17-02 handles both: the erase means the pickled signature carries
 * only the underlying primitive/`String`, and the forwarder resolves the real mangled host method name.
 */
class ValueClassAcceptanceTest {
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
        const val METERS_FIXTURE =
            """
            package kettle.sample

            @JvmInline value class Meters(val v: Double)

            fun stretch(m: Meters): Meters = Meters(m.v * 2.0)
            fun raw(m: Meters): Double = m.v
            fun unrelated(x: Int): Int = x + 1
            """

        //language=kotlin
        const val NAME_FIXTURE =
            """
            package kettle.sample

            @JvmInline value class Name(val s: String)

            fun greet(n: Name): Name = Name("hi " + n.s)
            fun label(n: Name): String = n.s
            """

        //language=kotlin
        const val REFUSED_FIXTURE =
            """
            package kettle.sample

            @JvmInline value class Meters(val v: Double)

            fun inList(xs: List<Meters>): Int = xs.size
            fun unrelated(x: Int): Int = x + 1
            """
    }

    @Test
    fun `a Scala consumer round-trips a value-class param and return, dual-channel, and it executes to 6_0`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to METERS_FIXTURE.trimIndent())
        assertTrue(out.kettleWarnings.isEmpty(), "no declaration in METERS_FIXTURE should be refused; got:\n${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "the value-class forwarder must resolve kotlinc's real mangled method, not skip; got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "Consumer.scala" to
                        """
                        package kettle.consumer.vc17

                        object Consumer:
                          def run: Double = kettle.sample.raw(kettle.sample.stretch(3.0))
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "the erased Double round-trip must compile under -Werror:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.vc17.Consumer",
                "run",
            )
        assertEquals(6.0, result)
    }

    @Test
    fun `a String-underlying value class round-trips greet-label to hi bob`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Name.kt" to NAME_FIXTURE.trimIndent())
        assertTrue(out.kettleWarnings.isEmpty(), "no declaration in NAME_FIXTURE should be refused; got:\n${out.kettleWarnings}")
        assertTrue(out.attribution.runtimeBacking.skipped.isEmpty(), "got skips:\n${out.attribution.runtimeBacking.skipped}")

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "Consumer.scala" to
                        """
                        package kettle.consumer.vc17name

                        object Consumer:
                          def run: String = kettle.sample.label(kettle.sample.greet("bob"))
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "the erased String round-trip must compile under -Werror:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.vc17name.Consumer",
                "run",
            )
        assertEquals("hi bob", result)
    }

    @Test
    fun `the value-class name is absent from emitted TASTY -- the consumer sees Double, never Meters`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to METERS_FIXTURE.trimIndent())

        // A consumer that writes the ERASED type literally compiles fine -- stretch's type is Double => Double.
        val okOut = Files.createDirectories(tmp.resolve("ok"))
        val okCompiled =
            ScalaOracle.compile(
                mapOf(
                    "Ok.scala" to
                        """
                        package kettle.consumer.vc17erased

                        object Ok:
                          val f: Double => Double = kettle.sample.stretch
                          def run: Double = f(2.0)
                        """.trimIndent(),
                ),
                okOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(okCompiled.success, "stretch must have Scala type Double => Double:\n" + okCompiled.output)

        // A consumer that NAMES kettle.sample.Meters cannot compile -- the symbol never reached TASTY.
        val badOut = Files.createDirectories(tmp.resolve("bad"))
        val badCompiled =
            ScalaOracle.compile(
                mapOf(
                    "Bad.scala" to
                        """
                        package kettle.consumer.vc17named

                        object Bad:
                          def run: Double = kettle.sample.raw(kettle.sample.stretch(kettle.sample.Meters(3.0)))
                        """.trimIndent(),
                ),
                badOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            )
        assertFalse(badCompiled.success, "kettle.sample.Meters must be unresolvable -- the value-class name never reaches TASTY:\n" + badCompiled.output)
    }

    @Test
    fun `a value class at a generic position stays refused with a located FUTURE-05 diagnostic and is absent from TASTY`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to REFUSED_FIXTURE.trimIndent())
        val warningsText = out.kettleWarnings.joinToString("\n")
        assertTrue(
            out.kettleWarnings.any { it.contains("inList") && it.contains("FUTURE-05") },
            "expected a located FUTURE-05 diagnostic naming inList (List<Meters> generic position); got:\n$warningsText",
        )
        // The ordinary sibling is unaffected.
        assertFalse(out.kettleWarnings.any { it.contains("unrelated") }, "unrelated must not be refused; got:\n$warningsText")

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "Consumer.scala" to
                        """
                        package kettle.consumer.vc17refused
                        import kettle.sample.inList

                        object Consumer:
                          def run: Int = inList(new java.util.ArrayList())
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            )
        assertFalse(compiled.success, "inList must be genuinely unresolvable from Scala:\n" + compiled.output)
    }

    @Test
    fun `an ordinary function in the SAME module as a refused value-class-typed one still works end to end`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to REFUSED_FIXTURE.trimIndent())
        val consumerOut = Files.createDirectories(tmp.resolve("consumer2"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "Consumer2.scala" to
                        """
                        package kettle.consumer.vc17refused
                        import kettle.sample.unrelated

                        object Consumer2:
                          def run: Int = unrelated(5)
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "unrelated should compile fine despite its value-class-typed siblings:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.vc17refused.Consumer2",
                "run",
            )
        assertEquals(6, result)
    }
}
