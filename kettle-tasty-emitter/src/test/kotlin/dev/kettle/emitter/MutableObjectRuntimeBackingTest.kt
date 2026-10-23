package dev.kettle.emitter

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * A local, plain-kotlinc regression fixture (`kettle.mutableobj.*`) generalizing the `kotlin-logging`
 * `KotlinLoggingConfiguration.loggerFactory` scalac-crash bug beyond that one real library, derived through
 * the REAL production [DerivedJarAssembler.assemble] entry point, never a hand-built module.
 *
 * `MutableObjectFixture` (every member mutable) and `MixedMutableAndImmutableObjectFixture` (one mutable
 * member coexisting with one immutable member on the SAME object) both READ correctly on current HEAD --
 * only the WRITE path is broken. Assigning either fixture's own mutable member crashes `scalac` itself with
 * an internal compiler assertion, never a plain `-Werror` diagnostic -- measured directly below, not
 * predicted. This is the intended, documented RED state until the pickler/runtime-backing fix lands.
 */
class MutableObjectRuntimeBackingTest {
    private val fixtureJar: Path = Path.of(
        System.getProperty("kettle.mutableObjectFixture.jar")
            ?: error(
                "kettle.mutableObjectFixture.jar is not set -- run via Gradle: ./gradlew :kettle-tasty-emitter:test",
            ),
    )

    private val siblings: List<Path> = listOf(ConsumerJarOracle.kotlinStdlibJar)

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
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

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
    fun `assigning MutableObjectFixture x crashes scalac with the exact undeclared-phase-getters assertion -- RED`(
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

        // The crash is a scalac INTERNAL COMPILER ASSERTION thrown straight out of compilation itself --
        // not a plain -Werror diagnostic surfaced through ScalaCompileResult.success -- measured directly.
        val thrown = assertThrows(Throwable::class.java) {
            ConsumerJarOracle.compileAgainst(
                mapOf("WriteProbeX.scala" to src),
                outDir,
                listOf(d.jar) + siblings,
            )
        }
        // scalac's own internal compiler assertion escapes as a bare AssertionError, wrapped by reflection
        // in a java.lang.reflect.InvocationTargetException -- measured directly, not predicted.
        println("MUTABLE-OBJECT-WRITE-CRASH-X: ${thrown.javaClass.name}: ${thrown.message}")
        println("MUTABLE-OBJECT-WRITE-CRASH-X-CAUSE: ${thrown.cause?.javaClass?.name}: ${thrown.cause?.message}")
        assertEquals(java.lang.reflect.InvocationTargetException::class.java, thrown.javaClass)
        assertEquals(AssertionError::class.java, thrown.cause?.javaClass)
        assertTrue(
            thrown.cause?.message?.contains("setter x_= entered in object MutableObjectFixture") == true,
            "expected the exact measured scalac internal-compiler-assertion message; actual: ${thrown.cause?.message}",
        )
    }

    @Test
    fun `assigning MixedMutableAndImmutableObjectFixture mutable crashes the same way -- RED, second independent shape`(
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

        val thrown = assertThrows(Throwable::class.java) {
            ConsumerJarOracle.compileAgainst(
                mapOf("WriteProbeMutable.scala" to src),
                outDir,
                listOf(d.jar) + siblings,
            )
        }
        println("MUTABLE-OBJECT-WRITE-CRASH-MIXED: ${thrown.javaClass.name}: ${thrown.message}")
        println(
            "MUTABLE-OBJECT-WRITE-CRASH-MIXED-CAUSE: ${thrown.cause?.javaClass?.name}: ${thrown.cause?.message}",
        )
        assertEquals(java.lang.reflect.InvocationTargetException::class.java, thrown.javaClass)
        assertEquals(AssertionError::class.java, thrown.cause?.javaClass)
        assertTrue(
            thrown.cause?.message?.contains(
                "setter mutable_= entered in object MixedMutableAndImmutableObjectFixture",
            ) == true,
            "expected the exact measured scalac internal-compiler-assertion message; actual: ${thrown.cause?.message}",
        )
    }
}
