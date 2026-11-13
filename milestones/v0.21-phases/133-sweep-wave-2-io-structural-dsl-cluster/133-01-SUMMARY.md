---
phase: 133-sweep-wave-2-io-structural-dsl-cluster
plan: 01
subsystem: kettle-testkit consumer proofs
tags: [community-sweep, kotest, real-library, reified-boundary]
requires: [kotestAssertionsCoreProbe wiring (131-01)]
provides: [KotestAssertionsCoreRealLibraryConsumerProofTest, 133-EVIDENCE-kotest-assertions-core.md, COMMUNITY2-03 evidence row (FULL PASS)]
affects: [133-05 closing plan (evidence aggregation, FEATURE_PARITY, bookkeeping)]
tech-stack:
  added: []
  patterns: [flat per-library real-library proof class, reified-sibling name-collision gate asserted PRESENT not absent]
key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotestAssertionsCoreRealLibraryConsumerProofTest.kt
    - .planning/phases/133-sweep-wave-2-io-structural-dsl-cluster/133-EVIDENCE-kotest-assertions-core.md
  modified: []
decisions:
  - "The gate matches the report's measured name formats (`<Facade>.<member>` for mapperUnsupported, `<pkg path>/<Facade>$package$.<member>` for skipped), not the planning-time `io.kotest.matchers.ShouldKt.shouldBe` FQN shape, which would never have matched"
  - "shouldBeInstanceOf/shouldBeTypeOf are not asserted absent (their report name is shared with the refused reified overloads); the REIFIED_TYPE_PARAMETER refusal is asserted present instead, mirroring the Koin precedent"
  - "Kotlin `Any?` receivers surface as `Object` in the derived TASTY, so the probes type their receiver `AnyRef`; this is the faithful mapping, recorded as harness spelling, not a gap"
metrics:
  duration: "~4h40m wall clock (includes an ~11-min cold worktree build and a usage-limit pause)"
  completed: 2026-11-09
  tasks: 2
  files: 2
---

# Phase 133 Plan 01: kotest-assertions-core sweep Summary

The real `kotest-assertions-core-jvm-6.2.6.jar` derives through the production `DerivedJarAssembler`. A
`-Werror` Scala 3.9.0 consumer of its non-reified matcher DSL then passes all 6 planned value assertions
on a real JVM: `shouldBe`, `shouldContain`, `shouldBeEmpty`, `shouldBeBlank`, the generic `shouldHaveSize`
and the `KClass`-taking `shouldBeInstanceOf`. The reified no-arg `shouldBeInstanceOf[T]()` is pinned as
the confirmed compile-time boundary. **Verdict: FULL PASS.**

## Results

- JUnit XML from the final `--rerun` (detached worktree at `57ad9676`):
  `TEST-dev.kettle.testkit.consumer.KotestAssertionsCoreRealLibraryConsumerProofTest.xml` has
  `tests="5" skipped="0" failures="0" errors="0"`, and the build reports `BUILD SUCCESSFUL`. The Task 1
  gate-only version was also run on its own (1 test, PASSED) before its commit.
- Values printed by the run: `E2E-1: alpha|alpha||   `, `E2E-2: 1,2,3`, `E2E-3: alpha`.
- Library-wide report: 5 `frontEndDiagnostics`, 2 `skipped`, 127 `mapperUnsupported`. None of them is at a
  call site.
- Underived Kotlin siblings, matching the plan: `kotest-assertions-shared-jvm-6.2.6`,
  `kotest-common-jvm-6.2.6`, `kotlinx-coroutines-core-jvm-1.10.2`, `kotlinx-coroutines-test-jvm-1.10.2`.

## Commits

| Task | Commit | Description |
|---|---|---|
| 1 | c67f890a | Derive the real jar, print the report, add the call-site gate, evidence sections 1-5 |
| 2 | e3ebe78b | String, Size and InstanceOf value probes, the reified boundary tripwire, smoke table, section-10 row, verdict |

## Deviations from Plan

### Harness corrections (test authoring, not engine work)

**1. [Rule 1 - Bug] Gate name format was wrong at planning time.** The plan named
`ShouldKt.shouldBe`-style FQNs. The real report uses `<Facade>.<member>` (for example `Should.shouldBe`,
`Matchers.shouldBeInstanceOf`) for `mapperUnsupported`, and a slash path for `skipped`. My first draft of
the gate used FQNs, so it could never have matched anything and passed for no real reason. I rewrote it
against the measured formats before committing. (Commit c67f890a.)

**2. [Rule 3 - Blocking] Scala call-site spelling.** The probes first failed to compile with
`value shouldBe is not a member of String` and similar errors, because the top-level functions live in
`<File>$package` facades. Adding `import io.kotest.matchers.{*, string.*, collections.*, types.*}` fixed
it. The `KClass`-taking `shouldBeInstanceOf` also needs an `AnyRef` receiver, because Kotlin's `Any?`
derives as `Object`. That was measured via a temporary scratch test, which was deleted and never committed.
The plan explicitly allowed using whatever spelling the derived TASTY exposes, and the no-arg reified form
was never used as a "make it pass" substitute.

**3. Gate treatment of `shouldBeInstanceOf`/`shouldBeTypeOf`.** The plan said to assert these absent. That
is impossible to do precisely, because their report name is shared with the refused reified overloads.
The gate asserts the `REIFIED_TYPE_PARAMETER` refusal PRESENT instead, and the `KClass` overload is proven
by a real compile and execution.

**4. `shouldBeTypeOf(KClass)` not exercised.** It is outside the 6 planned assertions. It was only tried
with an `Any` receiver during spelling measurement, and that failed the same way. No claim is made about
it.

No engine change. `git diff --stat c67f890a~1 HEAD -- '*/src/main/*' '*.gradle.kts' docs/` is empty. No
`@Disabled`. No STATE/ROADMAP/REQUIREMENTS edits; 133-05 owns those.

## Gaps found

None at any call site. The reified no-arg boundary is the expected, permanent non-goal and not a gap.

## Self-Check: PASSED

- FOUND: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotestAssertionsCoreRealLibraryConsumerProofTest.kt`.
  It is byte-identical (`cmp`) to the file that produced the green JUnit XML, and the c67f890a version is
  byte-identical to the separately green gate-only run.
- FOUND: `.planning/phases/133-sweep-wave-2-io-structural-dsl-cluster/133-EVIDENCE-kotest-assertions-core.md`.
  It contains `## Derivation report` (with the `skipped (2):` line), `## Call-site gate` and exactly one
  `KOTEST-ASSERTIONS-CORE-VERDICT: FULL PASS` line.
- FOUND commits: c67f890a, e3ebe78b.
- Acceptance greps: the exact-filename selector matches, `startsWith(` count is 0, the system property is
  present, abstract/base-class count is 0, there are no phase/plan/requirement IDs in the test file,
  `@Disabled` count is 0, `assertEquals` count is 6, and the only `shouldBeInstanceOf[` is in the
  boundary probe.
