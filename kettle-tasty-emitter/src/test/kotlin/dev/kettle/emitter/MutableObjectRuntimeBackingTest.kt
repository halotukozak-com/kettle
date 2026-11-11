package dev.kettle.emitter

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * A local, plain-kotlinc regression fixture (`kettle.mutableobj.*`) generalizing the `kotlin-logging`
 * `KotlinLoggingConfiguration.loggerFactory` scalac-crash bug beyond that one real library, derived through
 * the REAL production [DerivedJarAssembler.assemble] entry point, never a hand-built module.
 *
 * `MutableObjectFixture` (every member mutable) and `MixedMutableAndImmutableObjectFixture` (one mutable
 * member coexisting with one immutable member on the SAME object) both READ AND WRITE correctly: assigning
 * either fixture's own mutable member now compiles under `-Werror` and executes on a real JVM, round-tripping
 * the real assigned value -- `MixedMutableAndImmutableObjectFixture.immutable` stays read-only, a genuine
 * `val` that still fails to COMPILE when assigned, never executed, never a crash.
 */
class MutableObjectRuntimeBackingTest {
    private val fixtureJar: Path = Path.of(
        System.getProperty("kettle.mutableObjectFixture.jar")
            ?: error(
                "kettle.mutableObjectFixture.jar is not set -- run via Gradle: ./gradlew :kettle-tasty-emitter:test",
            ),
    )

    private val siblings: List<Path> = [ConsumerJarOracle.kotlinStdlibJar]

    /** Drives the real fixture jar through the REAL production assembler, printing a full report BEFORE
     *  any assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = fixtureJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("mutable-object-derived.jar"),
        )
        println(
            buildString {
                appendLine("[MutableObjectRuntimeBackingTest] fixture jar: $fixtureJar")
                appendLine("[MutableObjectRuntimeBackingTest] derived jar: ${d.jar}")
                appendLine("[MutableObjectRuntimeBackingTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine("[MutableObjectRuntimeBackingTest] mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
            },
        )
        return d
    }

    @Test
    fun `the read path round-trips correctly for both fixtures, pre-fix`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.mutableobj
            import kettle.mutableobj.MutableObjectFixture
            import kettle.mutableobj.MixedMutableAndImmutableObjectFixture
            object ReadProbe:
              def run: String =
                MutableObjectFixture.x.toString + "|" +
                  MixedMutableAndImmutableObjectFixture.mutable.toString + "|" +
                  MixedMutableAndImmutableObjectFixture.immutable.toString
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("ReadProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[MutableObjectRuntimeBackingTest] ReadProbe compile result.success=${result.success}")
        println("[MutableObjectRuntimeBackingTest] ReadProbe compiler output:\n${result.output}")
        withClue("expected -Werror compile to succeed\n\n${result.output}") {
            result.success.shouldBeTrue()
        }

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.mutableobj.ReadProbe",
            "run",
        )
        println("MUTABLE-OBJECT-READ-BASELINE: $value")
        assertEquals(
            "0|0|1",
            value,
            "MutableObjectFixture.x, MixedMutableAndImmutableObjectFixture.mutable/.immutable must all read " +
                "their real default values",
        )
    }

    @Test
    fun `assigning MutableObjectFixture x compiles and executes, round-tripping the real assigned value`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.mutableobj
            import kettle.mutableobj.MutableObjectFixture
            object WriteProbeX:
              def run: String =
                MutableObjectFixture.x = 5
                MutableObjectFixture.x.toString
        """.trimIndent()
        val outDir = tmp.resolve("out")

        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            mapOf("WriteProbeX.scala" to src),
            outDir,
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            "kettle.consumer.mutableobj.WriteProbeX",
            "run",
            "5",
        )
        println("MUTABLE-OBJECT-WRITE-REAL-VALUE-X: $value")
        assertEquals("5", value, "expected MutableObjectFixture.x to read back the real assigned value")
    }

    @Test
    fun `assigning MixedMutableAndImmutableObjectFixture mutable compiles and executes, round-tripping the real assigned value`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.mutableobj
            import kettle.mutableobj.MixedMutableAndImmutableObjectFixture
            object WriteProbeMutable:
              def run: String =
                MixedMutableAndImmutableObjectFixture.mutable = 5
                MixedMutableAndImmutableObjectFixture.mutable.toString
        """.trimIndent()
        val outDir = tmp.resolve("out")

        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            mapOf("WriteProbeMutable.scala" to src),
            outDir,
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            "kettle.consumer.mutableobj.WriteProbeMutable",
            "run",
            "5",
        )
        println("MUTABLE-OBJECT-WRITE-REAL-VALUE-MIXED: $value")
        assertEquals(
            "5",
            value,
            "expected MixedMutableAndImmutableObjectFixture.mutable to read back the real assigned value",
        )
    }

    @Test
    fun `assigning MixedMutableAndImmutableObjectFixture immutable fails to compile, never a runtime crash`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.mutableobj
            import kettle.mutableobj.MixedMutableAndImmutableObjectFixture
            object WriteProbeImmutable:
              def run: String =
                MixedMutableAndImmutableObjectFixture.immutable = 99
                MixedMutableAndImmutableObjectFixture.immutable.toString
        """.trimIndent()
        val outDir = tmp.resolve("out")

        // No setter forwarder is ever built for a non-mutable value (value.isMutable is false), so the
        // Scala compiler itself rejects the assignment to a genuine val -- a plain -Werror COMPILE failure,
        // never an execution attempt, never a crash.
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("WriteProbeImmutable.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("MUTABLE-OBJECT-IMMUTABLE-COMPILE-RESULT: success=${result.success}")
        println("MUTABLE-OBJECT-IMMUTABLE-COMPILE-OUTPUT:\n${result.output}")
        withClue("expected assigning a genuine val (.immutable) to fail to compile, not succeed") {
            result.success.shouldBeFalse()
        }
    }
}
