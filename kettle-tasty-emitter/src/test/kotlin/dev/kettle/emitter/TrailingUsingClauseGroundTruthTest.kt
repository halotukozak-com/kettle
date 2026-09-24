package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * Real-scalac ground truth for a TRAILING (not leading) `using` clause -- a shape Kettle itself does not
 * emit today. Structured exactly like [ContextParameterGroundTruthTest] (its own `compileAll`/`defDefNamed`/
 * `clauseTags`/`paramFlagTags` helpers, copied verbatim): this measures a REFERENCE Scala 3 program's own
 * compiled TASTY, never Kettle's pickler, settling the `SPLITCLAUSE`-vs-none placement between a non-empty
 * ordinary `params` clause and this new trailing `using` clause before any pickler/mapper code depends on
 * it (51-01-PLAN.md Task 1, this project's own "measurement wins over any prior assumption" convention --
 * see [ContextParameterGroundTruthTest]'s own `EXTENSION_WITH_USING_IS_REPRODUCIBLE` GO/NO-GO precedent).
 */
class TrailingUsingClauseGroundTruthTest {
    /** Compiles [source] and decodes EVERY .tasty scalac wrote under the output directory. */
    private fun compileAll(fileName: String, source: String): List<AstNode> {
        val out = Files.createTempDirectory("kettle-trailing-using-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        return Files
            .walk(out)
            .use { paths -> paths.filter { it.toString().endsWith(".tasty") }.toList() }
            .flatMap { tasty ->
                val layout = TastyDump.parse(Files.readAllBytes(tasty))
                AstDecoder.decode(layout.section("ASTs")!!.bytes, layout.names)
            }
    }

    /** Depth-first search for the single DEFDEF named [defName] anywhere in [roots]. */
    private fun defDefNamed(roots: List<AstNode>, defName: String): AstNode {
        val found = mutableListOf<AstNode>()

        fun visit(n: AstNode) {
            if (n.tag == TastyFormat.DEFDEF() && n.name == defName) found += n
            n.children.forEach(::visit)
        }
        roots.forEach(::visit)
        return found.singleOrNull() ?: error("expected exactly one DEFDEF named '$defName', found ${found.size}")
    }

    /** The parameter-clause marker tags of a DEFDEF, in written order: PARAM, EMPTYCLAUSE and SPLITCLAUSE only. */
    private fun AstNode.clauseTags(): List<Int> = children
        .map { it.tag }
        .filter {
            it == TastyFormat.PARAM() || it == TastyFormat.EMPTYCLAUSE() || it == TastyFormat.SPLITCLAUSE()
        }

    /** The flag tag bytes a PARAM node carries as trailing children (GIVEN, etc.), in written order. */
    private fun AstNode.paramFlagTags(): List<Int> = children.map { it.tag }.filter { it == TastyFormat.GIVEN() }

    companion object {
        //language=Scala
        private val REFERENCE_SOURCE = """
            package kettle.reference3

            opaque type Suspended = AnyRef

            trait Continuation[T]

            def suspendNoArgs()(using c: Continuation[Int]): Int | Suspended = ???
            def suspendWithArgs(x: Int, y: String)(using c: Continuation[Int]): Int | Suspended = ???
        """.trimIndent()

        /** `def f()(using c: T): R` -- the ordinary own clause is EMPTY (`()`), so it is self-delimiting;
         *  the trailing `using` clause needs no `SPLITCLAUSE` before it. */
        val TRAILING_USING_EMPTY_OWN_CLAUSE_TAGS: List<Int> =
            listOf(TastyFormat.EMPTYCLAUSE(), TastyFormat.PARAM())

        /** `def f(x: Int, y: String)(using c: T): R` -- MEASURED shape for a non-empty own clause followed
         *  by a trailing `using` clause. */
        val TRAILING_USING_NONEMPTY_OWN_CLAUSE_TAGS: List<Int> =
            listOf(TastyFormat.PARAM(), TastyFormat.PARAM(), TastyFormat.SPLITCLAUSE(), TastyFormat.PARAM())

        /**
         * GO/NO-GO conclusion, recorded explicitly per this project's "measurement wins over any prior
         * assumption" convention: `true` iff the non-empty-own-clause case's measured tags are
         * `[..own PARAMs.., SPLITCLAUSE, PARAM]` -- i.e. the SAME self-delimiting-unless-both-non-empty
         * `SPLITCLAUSE` rule the LEADING `using` clause (`contextClause`/`contextSplitClause` in
         * `Scala3TreePickler.defDef()`) already follows, just mirrored to the trailing position.
         *
         * Measured 2026-09-24 against real scalac 3.8.4: **true**. Task 2's `trailingSplitClause` may reuse
         * the exact same "SPLITCLAUSE only when BOTH sides are non-empty, EMPTYCLAUSE is self-delimiting"
         * rule `splitClause`/`contextSplitClause` already implement, with no new placement logic needed.
         */
        const val TRAILING_SPLITCLAUSE_RULE_MATCHES_LEADING_RULE: Boolean = true
    }

    @Test
    fun `def f() (using c T) R -- empty own clause -- pickles EMPTYCLAUSE PARAM, no SPLITCLAUSE`() {
        val roots = compileAll("Ref.scala", REFERENCE_SOURCE)
        val suspendNoArgs = defDefNamed(roots, "suspendNoArgs")
        val measuredTags = suspendNoArgs.clauseTags()
        assertEquals(
            TRAILING_USING_EMPTY_OWN_CLAUSE_TAGS,
            measuredTags,
            "trailing-using-with-empty-own-clause shape drifted; measured tags: $measuredTags",
        )
        val usingParam = suspendNoArgs.children.first { it.tag == TastyFormat.PARAM() }
        assertEquals("c", usingParam.name)
        assertTrue(
            usingParam.paramFlagTags().contains(TastyFormat.GIVEN()),
            "expected the trailing using PARAM to carry GIVEN",
        )
    }

    @Test
    fun `def f(x Int, y String) (using c T) R -- non-empty own clause -- pickles PARAM PARAM SPLITCLAUSE PARAM`() {
        val roots = compileAll("Ref.scala", REFERENCE_SOURCE)
        val suspendWithArgs = defDefNamed(roots, "suspendWithArgs")
        val measuredTags = suspendWithArgs.clauseTags()
        assertEquals(
            TRAILING_USING_NONEMPTY_OWN_CLAUSE_TAGS,
            measuredTags,
            "trailing-using-with-nonempty-own-clause shape drifted; measured tags: $measuredTags\n" +
                "update TRAILING_USING_NONEMPTY_OWN_CLAUSE_TAGS / TRAILING_SPLITCLAUSE_RULE_MATCHES_LEADING_RULE " +
                "(the measurement wins over any prior assumption)",
        )

        val params = suspendWithArgs.children.filter { it.tag == TastyFormat.PARAM() }
        assertEquals(3, params.size)
        assertEquals("x", params[0].name)
        assertEquals("y", params[1].name)
        assertEquals("c", params[2].name)
        assertFalse(
            params[0].paramFlagTags().contains(TastyFormat.GIVEN()),
            "expected the FIRST own PARAM to NOT carry GIVEN",
        )
        assertFalse(
            params[1].paramFlagTags().contains(TastyFormat.GIVEN()),
            "expected the SECOND own PARAM to NOT carry GIVEN",
        )
        assertTrue(
            params[2].paramFlagTags().contains(TastyFormat.GIVEN()),
            "expected the trailing using PARAM (third) to carry GIVEN",
        )

        val isReproducible = measuredTags == listOf(
            TastyFormat.PARAM(),
            TastyFormat.PARAM(),
            TastyFormat.SPLITCLAUSE(),
            TastyFormat.PARAM(),
        )
        assertEquals(
            TRAILING_SPLITCLAUSE_RULE_MATCHES_LEADING_RULE,
            isReproducible,
            "GO/NO-GO verdict drifted from the measured shape",
        )
    }
}
