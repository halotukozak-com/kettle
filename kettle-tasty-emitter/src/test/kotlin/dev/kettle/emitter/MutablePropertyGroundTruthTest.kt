package dev.kettle.emitter

/**
 * The real scalac shape a Kotlin class-body `var` (row 26, `.planning/FEATURE-PARITY.md`) must reproduce.
 *
 * Measured directly from a real, pinned `scala3-compiler_3` in this repo (`CaseClassGroundTruthTest`'s own
 * "measured, not assumed" discipline) — never from recollection. A class-body `var x: T` compiles to a
 * `MUTABLE`-flagged VALDEF (the SAME node an immutable `val` gets, just with one extra flag byte) followed,
 * as an immediate TEMPLATE sibling, by a SEPARATE synthetic `DEFDEF x_= (x$1: T): Unit` flagged both
 * `MUTABLE` and `FIELDaccessor` — the member a Scala 3 caller's own `b.x = 5` desugars to.
 *
 * Migrated to the folder-per-test TASTY-dump fixtures `scala-class-body-mutable-var-setter` and
 * `scala-object-body-mutable-var-setter` (`kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/`).
 */
class MutablePropertyGroundTruthTest
