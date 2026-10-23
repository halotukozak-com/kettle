package dev.kettle.emitter

/**
 * Real-scalac ground truth for a TRAILING (not leading) `using` clause -- a shape Kettle itself does not
 * emit today. This measures a REFERENCE Scala 3 program's own compiled TASTY, never Kettle's pickler,
 * settling the `SPLITCLAUSE`-vs-none placement between a non-empty ordinary `params` clause and this new
 * trailing `using` clause before any pickler/mapper code depends on it (51-01-PLAN.md Task 1, this
 * project's own "measurement wins over any prior assumption" convention).
 *
 * Migrated to the folder-per-test TASTY-dump fixture `scala-trailing-using-clause-splitclause-placement`
 * (`kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/`).
 */
class TrailingUsingClauseGroundTruthTest
