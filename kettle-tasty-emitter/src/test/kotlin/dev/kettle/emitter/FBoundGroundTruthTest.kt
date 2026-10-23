package dev.kettle.emitter

/**
 * Real scalac's native TASTY for class-level F-bounded type parameters, both matrix legs: the
 * argument-position shape (`Sorter[T <: Comparable[T]]`) and the CRTP head-position shape
 * (`Builder[T <: Builder[T]]`). Every self-reference is an address-based TYPEREFsymbol; Kettle's
 * pickler must match these shapes.
 *
 * The primary-constructor ctor-copy ground truth this file used to pin is now the folder-per-test
 * TASTY-dump fixtures `scala-fbound-sorter-ctor-typeparam-copy` and `scala-fbound-builder-ctor-typeparam-copy`
 * (`kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/`). The real-JVM-execution measurements are
 * migrated to the folder-per-test pure-Scala execution fixtures `fbound-sorter-exec` and `fbound-crtp-exec`
 * (`kettle-tasty-emitter/src/test/resources/scalaExecFixtures/`). This file now keeps only the companion
 * constants `ClassLevelFBoundShapeAcceptanceTest` still references externally.
 */
class FBoundGroundTruthTest {
    internal companion object {
        /** Real scalac's native class-level `TYPEPARAM T` preorder tag sequence for
         *  `class Sorter[T <: Comparable[T]]`, used externally by `ClassLevelFBoundShapeAcceptanceTest`. */
        // MEASURED (both legs, 2026-09-28)
        val NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS: List<Int> =
            listOf(133, 163, 117, 64, 161, 117, 64, 116, 90, 116, 64, 6, 22)

        /** Definition-node targets inside Sorter's class-level `TYPEPARAM T`, used externally by
         *  `ClassLevelFBoundShapeAcceptanceTest`. */
        // MEASURED (both legs, 2026-09-28)
        val NATIVE_SORTER_SYMBOL_REF_TARGETS: List<String> = listOf("TYPEPARAM T", "TYPEDEF Sorter")
    }
}
