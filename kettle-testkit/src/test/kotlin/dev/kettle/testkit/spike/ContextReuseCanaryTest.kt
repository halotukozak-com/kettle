package dev.kettle.testkit.spike

import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Measures whether a dotc `ContextBase` can safely outlive a single compile.
 *
 * The class-scoped [oracle] below is the thing under test: in `reuse` mode every canary here compiles
 * through ONE shared `ContextBase`, and that sharing IS the hypothesis. Each canary therefore owns a
 * disjoint package prefix (`c0*`, `c1*`, `c2*`) so one canary's leftover symbols can never explain another
 * canary's verdict, and each canary keeps its whole A-to-B(-to-C) sequence inside a single `@Test`: JUnit 5
 * applies no `MethodOrderer` by default, so any verdict that depended on method order would be a flake.
 *
 * Every canary also runs an always-isolated control arm FIRST. A red control means the fixture or the
 * harness is wrong; a green control plus a red mode-under-test arm is attributable to the shared
 * `ContextBase` and to nothing else.
 *
 * `-Werror` must not appear anywhere in this class: a reused compile legitimately emits
 * `Option -d was updated` / `Option -classpath was updated`, which would fail the build for a reason that
 * has nothing to do with symbol leakage.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ContextReuseCanaryTest {

    private val classMode: ContextStrategy = when (
        val raw = System.getProperty("kettle.spike.contextReuse.mode", "isolated")
    ) {
        "isolated" -> ContextStrategy.ISOLATED
        "reuse" -> ContextStrategy.REUSE
        else -> error("Unknown kettle.spike.contextReuse.mode='$raw' (expected 'isolated' or 'reuse')")
    }

    private val oracle = ContextReuseOracle(classMode)

    @AfterAll
    fun closeOracle() {
        oracle.close()
    }

    @Test
    fun `both context strategies compile real Scala 3 and report real diagnostics`(@TempDir tmp: Path) {
        ContextReuseOracle(ContextStrategy.ISOLATED).use { isolated ->
            val outDir = tmp.resolve("smoke-isolated")
            val ok = isolated.compile(mapOf("Smoke.scala" to smokeSource("c0smoke")), outDir)
            assertTrue(ok.success, "[isolated] smoke compile must succeed:\n${ok.output}")
            assertEquals(0, ok.errorCount, "[isolated] smoke compile must report no errors:\n${ok.output}")
            assertTrue(
                Files.exists(outDir.resolve("c0smoke/Smoke.tasty")),
                "[isolated] smoke compile must write c0smoke/Smoke.tasty under $outDir, found: ${listing(outDir)}",
            )

            val broken = isolated.compile(mapOf("Broken.scala" to BROKEN_SOURCE), tmp.resolve("smoke-isolated-broken"))
            assertFalse(broken.success, "[isolated] a deliberately broken source must not compile:\n${broken.output}")
            assertTrue(
                broken.output.contains("Not found"),
                "[isolated] the reporter must carry dotc's own 'Not found' text:\n${broken.output}",
            )
        }

        ContextReuseOracle(ContextStrategy.REUSE).use { reused ->
            val outA = tmp.resolve("smoke-reuse-a")
            val a = reused.compile(mapOf("SmokeA.scala" to smokeSource("c0smokeA")), outA)
            assertTrue(a.success, "[reuse] first compile must succeed:\n${a.output}")
            assertTrue(
                Files.exists(outA.resolve("c0smokeA/Smoke.tasty")),
                "[reuse] first compile must write c0smokeA/Smoke.tasty under $outA, found: ${listing(outA)}",
            )

            val outB = tmp.resolve("smoke-reuse-b")
            val b = reused.compile(mapOf("SmokeB.scala" to smokeSource("c0smokeB")), outB)
            assertTrue(b.success, "[reuse] second compile on the same shared ContextBase must succeed:\n${b.output}")
            assertTrue(
                Files.exists(outB.resolve("c0smokeB/Smoke.tasty")),
                "[reuse] the second compile must route output to its OWN -d directory $outB, found: ${listing(outB)}",
            )

            val broken = reused.compile(mapOf("Broken.scala" to BROKEN_SOURCE), tmp.resolve("smoke-reuse-broken"))
            assertFalse(broken.success, "[reuse] a deliberately broken source must not compile:\n${broken.output}")
            assertTrue(
                broken.output.contains("Not found"),
                "[reuse] the reporter must carry dotc's own 'Not found' text:\n${broken.output}",
            )
        }
    }

    private fun smokeSource(pkg: String): String = """
        package $pkg
        final case class Smoke(a: Int)
    """.trimIndent()

    private fun listing(dir: Path): List<String> =
        if (!Files.exists(dir)) {
            emptyList()
        } else {
            Files.walk(dir).use { paths -> paths.filter(Files::isRegularFile).map { dir.relativize(it).toString() }.toList() }
        }

    private companion object {
        private val BROKEN_SOURCE = """
            package c0broken
            object X { val y = undefinedThing }
        """.trimIndent()
    }
}
