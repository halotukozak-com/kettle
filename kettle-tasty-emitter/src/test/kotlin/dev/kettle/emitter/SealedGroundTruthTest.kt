package dev.kettle.emitter

import dotty.tools.tasty.TastyFormat

/**
 * The Scala 3 sealed-hierarchy TASTY shapes Kettle's sealed-hierarchy pickler must reproduce.
 *
 * Measured directly from a real, pinned `scala3-compiler_3` in this repo -- never from recollection or from
 * an earlier research dump, which is the EXPECTED (not authoritative) outcome.
 *
 * The direct-children-only `@Child` scoping ground truth this file used to pin is now the folder-per-test
 * TASTY-dump fixtures `scala-sealed-nested-child-direct-children-only` and
 * `scala-sealed-nested-root-direct-children-only` (`kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/`).
 * This file now keeps only the companion constants other ground-truth tests (`Scala3TreePicklerTest`) still
 * reference externally.
 */
class SealedGroundTruthTest {
    companion object {
        /** Measured flag tags on a plain `sealed trait` root TYPEDEF (isTrait + isSealed, no ENUM, no CASE), in
         *  written order. Used externally by `Scala3TreePicklerTest`. */
        val SEALED_TRAIT_ROOT_FLAG_TAGS: List<Int> = listOf(TastyFormat.SEALED(), TastyFormat.TRAIT())

        /** Measured flag tags on a `sealed abstract class` root TYPEDEF (no ENUM, no TRAIT), in written order.
         *  Used externally by `Scala3TreePicklerTest`. */
        val SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS: List<Int> = listOf(TastyFormat.SEALED(), TastyFormat.ABSTRACT())

        /** Measured node-tag path of a CLASS-shaped `@Child` argument: the tag of the argument node, then of its
         *  qualifier. Used externally by `Scala3TreePicklerTest`. */
        val CLASS_CHILD_ARGUMENT_TAGS: List<Int> = listOf(TastyFormat.TYPEREF(), TastyFormat.TERMREFpkg())
    }
}
