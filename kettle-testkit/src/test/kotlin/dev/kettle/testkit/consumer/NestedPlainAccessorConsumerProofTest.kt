package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/**
 * The consumer-path (metadata front-end) sibling of `NestedPlainClassPropertyAcceptanceTest`: the same
 * `RuntimeBackingSpec.nestedSpecsFor` gap, proven over the real, un-Kettled `nestedClassifierFixture` jar --
 * `Node.Impl`, a nested plain class with one constructor `val`, is readable through a real derived jar on a
 * real JVM.
 */
class NestedPlainAccessorConsumerProofTest {
    private val nestedClassifierFixtureJar: Path = Path.of(
        System.getProperty("kettle.nestedClassifierFixture.jar")
            ?: error("kettle.nestedClassifierFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    private fun derived(tmp: Path): DerivedJarResult {
        val d = DerivedJarAssembler.assemble(
            plainJar = nestedClassifierFixtureJar,
            classpath = listOf(kotlinStdlibJar),
            workRoot = tmp,
            outJar = tmp.resolve("nested-classifier-derived.jar"),
        )
        check(d.frontEndDiagnostics.isEmpty()) { "front-end diagnostics: ${d.frontEndDiagnostics}" }
        return DerivedJarResult(d.jar, d.skipped)
    }

    @Test
    fun `a nested plain class's constructor val is readable from Scala over the real derived jar`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer.nestedaccessor
            import kettle.nested.{Node, Tree, Wrapper}

            object NestedPlainAccessorConsumer {
              def run(): String = {
                val leaf = new Tree.Leaf(7)
                val impl = new Node.Impl(5)
                val branch = new Tree.Branch(leaf, new Tree.Leaf(1))
                val l = branch.left match {
                  case x: Tree.Leaf => x.value
                  case _: Tree.Branch => -1
                }
                s"${'$'}{leaf.value},${'$'}{impl.value},${'$'}l,${'$'}{new Wrapper(9).value}"
              }
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTrips(
                mapOf("NestedPlainAccessorConsumer.scala" to src),
                tmp.resolve("out-nested-plain-accessor"),
                derived,
                "kettle.consumer.nestedaccessor.NestedPlainAccessorConsumer",
                "run",
                "7,5,7,9",
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "NestedPlainAccessorConsumerProofTest FAILED: ${e.message}",
                e,
            )
        }
        assertEquals("7,5,7,9", value)
    }
}
