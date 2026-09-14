package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * The real scalac TASTY shape for a Scala 3 `using`-clause method (CTXREC-01), measured directly from a
 * real, pinned `scala3-compiler_3` in this repo -- never from recollection and never from
 * `10-RESEARCH.md`'s own dump, which is the EXPECTED, not authoritative, outcome. Mirrors
 * `ExtensionGroundTruthTest`'s structure (06-01): if one of these fails after a Scala 3 bump, the
 * PICKLER -- not this test -- is what changes.
 *
 * **Locked encoding decision, recorded here with its evidence:** CTXREC-01 targets the `using`-clause
 * encoding (one `GIVEN` flag on an ordinary `PARAM` node, reusing EXT-01's existing PARAM/SPLITCLAUSE
 * pickler machinery), NOT the literal `Foo ?=> R` context-function-VALUE encoding. Tests 1-3 measure the
 * `using`-clause shape Kettle will actually emit; test 4 measures the `?=>` alternative's genuinely
 * DIFFERENT, heavier shape (an applied `ContextFunction1` return type plus a synthesized inner `DEFDEF`)
 * as evidence for why it was rejected, without freezing its full shape (nothing reads it).
 */
class ContextParameterGroundTruthTest {
    /** Compiles [source] and decodes EVERY .tasty scalac wrote under the output directory. */
    private fun compileAll(fileName: String, source: String): List<AstNode> {
        val out = Files.createTempDirectory("kettle-context-shape")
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
        private val REFERENCE_SOURCE =
            """
            package kettle.reference

            trait Logger:
              def log(msg: String): Unit

            class Box(val value: Int)

            def greetUsing(using logger: Logger): String =
              logger.log("using"); "hello-using"

            def greetMixed(using logger: Logger)(name: String): String =
              logger.log(name); "hello-" + name

            def greetUsingEmpty(using logger: Logger)(): String =
              logger.log("empty"); "hello-empty"

            def greetCF: Logger ?=> String =
              summon[Logger].log("cf"); "hello-cf"
            """.trimIndent()

        //language=Scala
        private val EXTENSION_WITH_USING_SOURCE =
            """
            package kettle.reference2

            trait Logger:
              def log(msg: String): Unit

            class Box(val value: Int)

            extension (using logger: Logger)(b: Box)
              def described: Int = { logger.log("d"); b.value }
            """.trimIndent()

        /** `TastyFormat.GIVEN()` -- the ONE new flag byte the `using`-clause encoding needs (tag 37). */
        val GIVEN_FLAG_TAG: Int = TastyFormat.GIVEN()

        /** `def f(using x: T): R` -- one clause, one PARAM, no separator, no EMPTYCLAUSE. */
        val USING_ONLY_CLAUSE_TAGS: List<Int> = listOf(TastyFormat.PARAM())

        /** `def f(using x: T)(y: U): R` -- SPLITCLAUSE separates the using clause from a NON-EMPTY own clause. */
        val USING_PLUS_REGULAR_CLAUSE_TAGS: List<Int> =
            listOf(TastyFormat.PARAM(), TastyFormat.SPLITCLAUSE(), TastyFormat.PARAM())

        /** `def f(using x: T)(): R` -- EMPTYCLAUSE is self-delimiting; NO SPLITCLAUSE precedes it. */
        val USING_PLUS_EMPTY_CLAUSE_TAGS: List<Int> = listOf(TastyFormat.PARAM(), TastyFormat.EMPTYCLAUSE())

        /**
         * MEASURED clause-marker tags for `extension (using l: Logger)(b: Box) def described: Int`.
         * 10-RESEARCH.md never measured this shape (it is Pitfall 3's exact hazard).
         *
         * Measured 2026-08-28 against real scalac (both 3.3.8 and 3.8.4): `[PARAM, SPLITCLAUSE, PARAM]` --
         * the GIVEN-flagged `using` clause comes FIRST, then a SPLITCLAUSE, then the extension receiver's
         * own PARAM -- exactly the shape Kettle's existing `defDef()` clause machinery already produces by
         * treating the `using` clause as a leading, GIVEN-flagged receiver-like clause ahead of the real
         * `receiverClause`. This is the ONLY ordering Kettle's clause machinery (receiverClause,
         * splitClause, clause) can produce.
         */
        val EXTENSION_WITH_USING_CLAUSE_TAGS: List<Int> =
            listOf(TastyFormat.PARAM(), TastyFormat.SPLITCLAUSE(), TastyFormat.PARAM())

        /**
         * GO/NO-GO for 10-03/10-04: `true` iff [EXTENSION_WITH_USING_CLAUSE_TAGS] equals
         * `[PARAM, SPLITCLAUSE, PARAM]` with GIVEN on the FIRST param and the receiver second -- the only
         * ordering Kettle's existing `defDef()` clause machinery can produce by prepending a context
         * clause.
         *
         * Measured 2026-08-28: **GO**. 10-03/10-04 MAY implement the context parameter + extension
         * receiver combination.
         */
        const val EXTENSION_WITH_USING_IS_REPRODUCIBLE: Boolean = true
    }

    @Test
    fun `def f(using x T) R pickles a single PARAM carrying a trailing GIVEN flag, no separator`() {
        val roots = compileAll("Ref.scala", REFERENCE_SOURCE)
        val greetUsing = defDefNamed(roots, "greetUsing")
        assertEquals(
            USING_ONLY_CLAUSE_TAGS,
            greetUsing.clauseTags(),
            "using-only clause shape drifted; measured tags: " + greetUsing.clauseTags(),
        )
        val param = greetUsing.children.first { it.tag == TastyFormat.PARAM() }
        assertEquals("logger", param.name)
        assertEquals(
            GIVEN_FLAG_TAG,
            param.paramFlagTags().lastOrNull(),
            "expected the using PARAM's trailing children to end with GIVEN",
        )
    }

    @Test
    fun `def f(using x T)(y U) R pickles PARAM SPLITCLAUSE PARAM, only the first PARAM carries GIVEN`() {
        val roots = compileAll("Ref.scala", REFERENCE_SOURCE)
        val greetMixed = defDefNamed(roots, "greetMixed")
        assertEquals(
            USING_PLUS_REGULAR_CLAUSE_TAGS,
            greetMixed.clauseTags(),
            "using-plus-regular clause shape drifted; measured tags: " + greetMixed.clauseTags(),
        )
        val params = greetMixed.children.filter { it.tag == TastyFormat.PARAM() }
        assertEquals(2, params.size)
        assertEquals("logger", params[0].name)
        assertEquals("name", params[1].name)
        assertTrue(
            params[0].paramFlagTags().contains(GIVEN_FLAG_TAG),
            "expected the FIRST PARAM (using clause) to carry GIVEN",
        )
        assertTrue(
            !params[1].paramFlagTags().contains(GIVEN_FLAG_TAG),
            "expected the SECOND PARAM (regular clause) to NOT carry GIVEN",
        )
    }

    @Test
    fun `def f(using x T)() R -- the Kettle-emitted shape -- pickles PARAM EMPTYCLAUSE, no SPLITCLAUSE`() {
        val roots = compileAll("Ref.scala", REFERENCE_SOURCE)
        val greetUsingEmpty = defDefNamed(roots, "greetUsingEmpty")
        assertEquals(
            USING_PLUS_EMPTY_CLAUSE_TAGS,
            greetUsingEmpty.clauseTags(),
            "using-plus-empty clause shape drifted; measured tags: " + greetUsingEmpty.clauseTags(),
        )
        val param = greetUsingEmpty.children.first { it.tag == TastyFormat.PARAM() }
        assertTrue(param.paramFlagTags().contains(GIVEN_FLAG_TAG), "expected the using PARAM to carry GIVEN")
    }

    @Test
    fun `the literal context-function-type form Logger to String produces a structurally different, PARAM-less DEFDEF`() {
        val roots = compileAll("Ref.scala", REFERENCE_SOURCE)
        val greetUsing = defDefNamed(roots, "greetUsing")
        val greetCF = defDefNamed(roots, "greetCF")

        val usingParamCount = greetUsing.children.count { it.tag == TastyFormat.PARAM() }
        val cfParamCount = greetCF.children.count { it.tag == TastyFormat.PARAM() }
        assertEquals(1, usingParamCount, "expected greetUsing's DEFDEF to have exactly one direct PARAM child")
        assertEquals(
            0,
            cfParamCount,
            "expected greetCF's DEFDEF (Logger ?=> String) to have ZERO direct PARAM children",
        )
    }

    @Test
    fun `GO NO-GO -- extension (using l Logger)(b Box) def described Int is measured and frozen`() {
        val roots = compileAll("ExtUsing.scala", EXTENSION_WITH_USING_SOURCE)
        val described = defDefNamed(roots, "described")
        val measuredTags = described.clauseTags()

        assertEquals(
            EXTENSION_WITH_USING_CLAUSE_TAGS,
            measuredTags,
            "extension+using clause shape drifted; measured tags: $measuredTags\n" +
                "update EXTENSION_WITH_USING_CLAUSE_TAGS / EXTENSION_WITH_USING_IS_REPRODUCIBLE " +
                "(the measurement wins over any prior assumption)",
        )

        val isReproducible =
            measuredTags == listOf(TastyFormat.PARAM(), TastyFormat.SPLITCLAUSE(), TastyFormat.PARAM())
        assertEquals(
            EXTENSION_WITH_USING_IS_REPRODUCIBLE,
            isReproducible,
            "GO/NO-GO verdict drifted from the measured shape",
        )

        if (isReproducible) {
            val params = described.children.filter { it.tag == TastyFormat.PARAM() }
            assertEquals(2, params.size)
            assertTrue(
                params[0].paramFlagTags().contains(GIVEN_FLAG_TAG),
                "expected the FIRST PARAM (using clause) to carry GIVEN",
            )
            assertTrue(
                !params[1].paramFlagTags().contains(GIVEN_FLAG_TAG),
                "expected the SECOND PARAM (extension receiver) to NOT carry GIVEN",
            )
            assertEquals("logger", params[0].name)
            assertEquals("b", params[1].name)
            assertEquals(TastyFormat.EXTENSION(), described.children.last().tag)
        }
    }
}
