---
phase: 133-sweep-wave-2-io-structural-dsl-cluster
plan: 03
subsystem: kettle-testkit (real-library consumer sweep)
tags: [community-build, sqldelight, sweep, interface-implementation, value-class, vararg, partial]
requires: [sqldelightRuntimeProbe / kettle.sqldelightRuntimeJvm.files (Phase 131 Plan 01)]
provides: [SqldelightRuntimeRealLibraryConsumerProofTest, 133-EVIDENCE-sqldelight-runtime.md, sqldelight runtime-jvm verdict PARTIAL for COMMUNITY2-07]
affects: [133-05 closing plan (FEATURE_PARITY Known-gap rows + REQUIREMENTS bookkeeping)]
tech-stack:
  added: []
  patterns: [flat per-library proof class, per-@Test derive into own @TempDir, compile-failure and runtime-exception tripwire pins, shared Scala stub source across isolated sub-probes]
key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/SqldelightRuntimeRealLibraryConsumerProofTest.kt
    - .planning/phases/133-sweep-wave-2-io-structural-dsl-cluster/133-EVIDENCE-sqldelight-runtime.md
  modified: []
decisions:
  - "SQLDelight runtime-jvm verdict is PARTIAL (8 planned / 4 passed): the floor's QueryResult.Value probe and two of the interface-stub direction's four values hit real engine gaps, pinned and not fixed per the scope override"
  - "QueryResult.Value is refused at derivation (FUTURE-05, generic @JvmInline value class): the plan assumed it was already proven, but only non-generic value classes are; taxonomy 2"
  - "A Scala class implementing a derived Kotlin interface compiles under -Werror, and non-vararg members (including generic ones) dispatch correctly across the boundary; two taxonomy-3 runtime gaps remain: a QueryResult implementor calls a nonexistent QueryResult.$init$ (abstract Kotlin val pickled as a concrete trait val), and the interface vararg notifyListeners erases to Seq on both the override and the call"
  - "Call-site gate matches UnsupportedFeature.declarationName and MetadataDiagnostic.subject directly, in the mapper's dotted format: the template's declarationNameOf(render()) only ever yields the declaration kind and passes vacuously"
  - "Interface-stub probes add kettle-runtime's jar to the consumer classpath: the derived QueryResult.await returns T | dev.kettle.runtime.CoroutineSuspended (same wiring as ArrowConsumerProofTest); harness wiring, not an engine change"
metrics:
  duration: "~4.8h wall clock (10:38Z-15:24Z) including a session-limit pause and an 11.5 min cold first build; roughly 1h of active work"
  completed: 2026-11-09
---

# Phase 133 Plan 03: SQLDelight runtime-jvm real-library sweep Summary

The real, unmodified `runtime-jvm-2.4.1.jar` is derived through the production `DerivedJarAssembler` and
consumed from Scala 3.9.0 under `-Werror` on a real JVM. `EnumColumnAdapter<T : Enum<T>>` round-trips
(`Hearts|Spades`). This is the first time this harness has had a Scala consumer implement derived Kotlin
interfaces. The full hand-written `SqlCursor`/`SqlDriver`/`Query[String]`/`QueryResult` stub set compiles, and
`currentTransaction`/inherited `close` dispatch through the `SqlDriver` interface (`null|true`). Three real
gaps are pinned: the generic value class `QueryResult.Value` is refused; a Scala `QueryResult` implementor
dies on a nonexistent `QueryResult.$init$`; and the interface vararg `notifyListeners` erases to `Seq`. Verdict
**PARTIAL**.

## Tasks

| Task | Name | Commit | Result |
|---|---|---|---|
| 1 | Derive the real jar and gate the smoke call sites | `f8b51a2a` | 1/1 green; 0 skipped, 11 mapperUnsupported, 1 frontEndDiagnostic; 3 call-site refusals pinned |
| 2 | Lower-risk floor: EnumColumnAdapter + QueryResult.Value | `8b66636c` | 3/3 green; EnumColumnAdapter 2/2 PASS; QueryResult.Value 2 PINNED (taxonomy 2) |
| 3 | Interface-stub direction + final verdict | `83264aea` | 7/7 green for the whole file; 2 PASS + 2 PINNED (taxonomy 3) + 1 precision tripwire (taxonomy 2) |

Final JUnit XML (`TEST-dev.kettle.testkit.consumer.SqldelightRuntimeRealLibraryConsumerProofTest.xml`,
timestamp `2026-11-09T15:20:48.662Z`): `tests="7" failures="0" errors="0"`. Pinned gaps are passing tripwires.

## Measured outcomes

Floor:
- `EnumColumnAdapter[Suit](Array(Hearts, Spades))`: `encode(Hearts)` gives `Hearts`, `decode("Spades").name()` gives `Spades`. PASS.
- `QueryResult.Value[Int](42)` / `QueryResult.Value[String]("ok")`: does not compile, `value Value is not a
  member of object app.cash.sqldelight.db.QueryResult`. PINNED-GAP (taxonomy 2, FUTURE-05).

Interface-stub direction:
- `(driver: SqlDriver).currentTransaction()` returns `null`. PASS.
- `(driver: SqlDriver).close()` sets the stub flag to `true`. PASS.
- `(driver: SqlDriver).notifyListeners("a", "b")` throws `java.lang.NoSuchMethodError: 'void
  app.cash.sqldelight.db.SqlDriver.notifyListeners(scala.collection.immutable.Seq)'`, and the override
  compiled to `notifyListeners(Seq)` only. PINNED-GAP (taxonomy 3).
- `new HelloQuery(driver).executeAsOne()` throws `java.lang.NoSuchMethodError: 'void
  app.cash.sqldelight.db.QueryResult.$init$(app.cash.sqldelight.db.QueryResult)'` at `Canned.<init>`. PINNED-GAP
  (taxonomy 3). The stack shows real round-trip dispatch first: Kotlin's `executeAsOne`, then the Scala
  `execute[R]` override, then the Scala `executeQuery[R]` via the interface, then Kotlin's mapper lambda, then
  the Scala `SqlCursor.next()`.
- Precision: `driver.addListener(...)` through `SqlDriver` does not compile (`value addListener is not a
  member of app.cash.sqldelight.db.SqlDriver`), because the non-last Kotlin vararg is refused (taxonomy 2).

## Deviations from Plan

### Auto-fixed Issues (test-harness authoring only)

**1. [Rule 1 - Bug] Call-site gate copied from the Exposed template passed vacuously for mapper refusals**
- **Found during:** Task 1
- **Issue:** `declarationNameOf(render())` returns the rendered entry's leading declaration kind (`function`,
  `class`), so it can never match a forbidden FQN.
- **Fix:** Match `UnsupportedFeature.declarationName` and `MetadataDiagnostic.subject` directly in the
  mapper's dotted format. Pin the 3 measured refusals as must-still-fire tripwires. Assert that
  `QueryResult`'s only entry is the SEALED-01 sealed-to-open downgrade.
- **Commit:** `f8b51a2a`

**2. [Rule 3 - Blocking] Interface-stub consumers need kettle-runtime on the classpath**
- **Found during:** Task 3
- **Issue:** The derived `QueryResult.await` references `dev.kettle.runtime.CoroutineSuspended`.
- **Fix:** Add kettle-runtime's jar to the compile and runtime classpaths of the interface-stub sub-probes,
  as `ArrowConsumerProofTest` does. Harness wiring, no engine change.
- **Commit:** `83264aea`

### Plan-shape adjustments
- Task 2 probe B was planned as a passing value-class round-trip. It is a pinned taxonomy-2 gap, and the test
  name states the real outcome.
- Task 3's single combined probe was split into isolated sub-probes so that the passing values
  (`currentTransaction`, `close`) are not masked by the two runtime gaps. The plan permits this split for
  precision. `close` was added as a value assertion, giving the interface direction 4 planned assertions.
- The QueryResult refusal makes it impossible to build a `QueryResult` from Scala, so the stub had to
  implement `QueryResult` itself. That is how the `$init$` gap surfaced.

### Engine gaps (not fixed, per the scope override)
All engine gaps are recorded in `133-EVIDENCE-sqldelight-runtime.md` with taxonomy, verbatim errors and
mechanism hypotheses, for 133-05's FEATURE_PARITY Known-gap rows. Zero changes under any `*/src/main/*`,
`*.gradle.kts`, or `docs/` in this plan's commits.

## Known Stubs
None. The Scala `SqlDriver`/`SqlCursor`/`Query`/`QueryResult` stubs are the plan's intended test fixtures
(canned results, never a live database).

## Self-Check: PASSED
- FOUND: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/SqldelightRuntimeRealLibraryConsumerProofTest.kt`
- FOUND: `.planning/phases/133-sweep-wave-2-io-structural-dsl-cluster/133-EVIDENCE-sqldelight-runtime.md`
- FOUND commits: `f8b51a2a`, `8b66636c`, `83264aea` (each touches only the two files above)
- Final `--rerun` JUnit XML: `tests="7" failures="0" errors="0"`, run from a detached worktree whose test
  file was byte-identical (`cmp`) to the committed one
- Exactly one `SQLDELIGHT-RUNTIME-VERDICT: PARTIAL` line in the evidence file
