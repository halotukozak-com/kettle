package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * **MEASUREMENT ONLY.** Zero production-source changes.
 *
 * The two TASTY-shape ground truths this file used to pin -- a name-based same-package and cross-package
 * use-site reference to a generic top-level `type` alias -- are now `scala-generic-alias-same-package-use-site-reference`
 * and `scala-generic-alias-cross-package-use-site-reference` under `tastyDumpFixtures/`. This file keeps
 * only the test that isn't AST-dump shaped: a real, executed round trip through the alias.
 */
class GenericTypeAliasGroundTruthTest {
    private data class Compiled(
        val names: List<String>,
        val asts: ByteArray,
        val outDir: Path,
    ) {
        val tree: List<AstNode> get() = AstDecoder.decode(asts, names)
        val root: AstNode get() = tree.single()
    }

    /** Compiles [source] (optionally against [extraClasspath]) and decodes the ASTs at [tastyRelPath]. */
    private fun compile(
        fileName: String,
        source: String,
        tastyRelPath: String,
        extraClasspath: List<Path> = emptyList(),
        options: List<String> = emptyList(),
    ): Compiled {
        val out = Files.createTempDirectory("kettle-generic-alias-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out, extraClasspath = extraClasspath, options = options)
        check(result.success) { "reference compile failed:\n" + result.output }
        val tastyFile = out.resolve(tastyRelPath)
        check(Files.exists(tastyFile)) {
            "expected tasty at $tastyRelPath but scalac wrote:\n" +
                Files
                    .walk(out)
                    .use { p ->
                        p
                            .filter { Files.isRegularFile(it) }
                            .map { out.relativize(it).toString() }
                            .sorted()
                            .toList()
                    }.joinToString("\n")
        }
        val layout = TastyDump.parse(Files.readAllBytes(tastyFile))
        return Compiled(layout.names, layout.section("ASTs")!!.bytes, out)
    }

    companion object {
        //language=Scala
        private val ALIAS_DECL_SOURCE = """
            package kettle.ref

            type AtomicRef[T] = java.util.concurrent.atomic.AtomicReference[T]
            type Lock = java.util.concurrent.locks.ReentrantLock
        """.trimIndent()

        //language=Scala
        private val USE_SOURCE = """
            package kettle.ref

            def newRef[T](initial: T): AtomicRef[T] = new java.util.concurrent.atomic.AtomicReference[T](initial)
            def newLock(): Lock = new java.util.concurrent.locks.ReentrantLock()
        """.trimIndent()
    }

    @Test
    fun `the generic alias is transparent to a real set-then-get round trip through a separately-compiled use site`() {
        val decl = compile("Atomics.scala", ALIAS_DECL_SOURCE, "kettle/ref/Atomics\$package.tasty")
        val use = compile(
            "Use.scala",
            USE_SOURCE,
            "kettle/ref/Use\$package.tasty",
            extraClasspath = listOf(decl.outDir),
        )

        val probeOut = Files.createTempDirectory("kettle-generic-alias-probe")
        val result = ScalaOracle.compile(
            mapOf(
                "AliasProbe.scala" to
                    //language=Scala
                    """
                    package kettle.ref

                    object AliasProbe:
                      def run: String =
                        val r: kettle.ref.AtomicRef[String] = kettle.ref.newRef("a")
                        r.set("b")
                        r.get()
                    """.trimIndent(),
            ),
            probeOut,
            extraClasspath = listOf(decl.outDir, use.outDir),
            options = listOf("-Werror"),
        )
        assertTrue(
            result.success,
            "real scalac rejected a set-then-get round trip through the generic alias. Compiler output:\n" + result.output,
        )
        val invoked = ScalaOracle.invokeObjectMethod(listOf(probeOut, decl.outDir, use.outDir), "kettle.ref.AliasProbe", "run")
        assertEquals("b", invoked, "expected the generic alias to be transparent end-to-end; got: $invoked")
    }
}
