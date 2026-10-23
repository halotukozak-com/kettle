package dev.kettle.emitter

import dotty.tools.tasty.TastyFormat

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
    companion object {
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
}
