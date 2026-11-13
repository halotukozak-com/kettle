---
phase: 133-sweep-wave-2-io-structural-dsl-cluster
plan: 02
subsystem: kettle-testkit (real-library consumer sweep)
tags: [community-build, okio, sweep, vararg, partial]
requires: [okioProbe / kettle.okioJvm.files (Phase 131 Plan 01)]
provides: [OkioRealLibraryConsumerProofTest, 133-EVIDENCE-okio.md, okio verdict PARTIAL for COMMUNITY2-05]
affects: [133-05 closing plan (FEATURE_PARITY Known-gap row + REQUIREMENTS bookkeeping)]
tech-stack:
  added: []
  patterns: [flat per-library proof class, per-@Test derive into own @TempDir, compile-failure tripwire pin]
key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkioRealLibraryConsumerProofTest.kt
    - .planning/phases/133-sweep-wave-2-io-structural-dsl-cluster/133-EVIDENCE-okio.md
  modified: []
decisions:
  - "Okio verdict is PARTIAL, not FULL PASS: ByteString.Companion.of(vararg Byte) is refused by the mapper (JVM-primitive vararg element) and the call does not resolve from Scala; taxonomy 2, pinned, not fixed"
  - "The call-site gate compares UnsupportedFeature.declarationName directly: the template's declarationNameOf(render()) pattern always yields the declaration kind ('function') and cannot match"
  - "Planned/passed reported as 8/6: the plan said 7 assertions but its own A-E probe list sums to 8"
metrics:
  duration: "~4.5h wall clock, including a session-limit pause; about 30 min of active work"
  completed: 2026-11-09
---

# Phase 133 Plan 02: Okio real-library sweep Summary

Real `okio-jvm-3.18.2.jar` derived through the production `DerivedJarAssembler` and consumed from Scala 3.9.0
under `-Werror` on a real JVM. Buffer UTF-8 and byte round trips, `ByteString.encodeUtf8` (companion factory),
and the generic `use<T : Closeable, R>` extension all pass with value assertions. `ByteString.of(vararg Byte)`
is a pinned taxonomy-2 gap: the mapper refuses primitive-element varargs. **Verdict: PARTIAL.**

## Tasks

| Task | Name | Commit | Files |
|---|---|---|---|
| 1 | Derive real okio, gate the smoke call sites | f5e69e34 | OkioRealLibraryConsumerProofTest.kt (gate test only), 133-EVIDENCE-okio.md (shapes, report, gate) |
| 2 | Value-asserted Scala probes A-E, verdict | 2a22402f | OkioRealLibraryConsumerProofTest.kt (+5 probe tests), 133-EVIDENCE-okio.md (smoke table, gaps, row, verdict) |

## Measured results

Final `./gradlew :kettle-testkit:test --tests "*OkioRealLibraryConsumerProofTest*" --rerun`, run in the detached
worktree `/tmp/kettle-worktrees/133-02`: `BUILD SUCCESSFUL`. JUnit XML
`TEST-dev.kettle.testkit.consumer.OkioRealLibraryConsumerProofTest.xml` shows `tests="6" failures="0" errors="0"`.

- `OKIO-E2E-1: 5|hello`, `OKIO-E2E-2: 65`, `OKIO-E2E-4: test|4`, `OKIO-E2E-5: done`. These are value assertions and they pass.
- `OKIO-E2E-3: compile.success=false`. This is the pinned vararg gap: `[E134] None of the overloaded alternatives of method of in object ByteString`.
- Derivation: no abort. 14 `frontEndDiagnostics`, 3 `skipped`, 22 `mapperUnsupported`.
- Underived Kotlin-`@Metadata` siblings: none. The only siblings are `kotlin-stdlib-2.5.0-Beta2.jar`, which is denylisted, and `annotations-13.0.jar`, which is plain Java.

## Deviations from Plan

1. **[Harness, gate correctness] The gate checks `mapperUnsupported` by `declarationName`, not `declarationNameOf(render())`.**
   - Found during: Task 1, first measured run.
   - Issue: the template pattern, which the plan said to mirror, reduces every rendered entry to its first
     token, the declaration kind `function`. It can never match. The first run let the `okio.Companion.of`
     refusal through as PASSED.
   - Fix: compare `UnsupportedFeature.declarationName` against Kettle's dotted names, gate `skipped` per owner
     class, and add a tripwire asserting the `okio.Companion.of` refusal is still present.
   - The sibling `*RealLibraryConsumerProofTest` files likely share this weakness. I did not change them
     because they are out of scope; flagged for 133-05 and a later fix milestone.
2. **[Probe spelling] `new Buffer()` instead of `Buffer()`, and `import okio.use; b3.use(...)` instead of `use(b3) {...}`.** The plan allowed these choices ("use whichever spelling the real derived TASTY exposes").
3. **[Count] 8 assertion rows, not 7.** The plan's own A-E breakdown is 2+1+2+2+1 = 8. All 8 are recorded rather than dropping one silently.
4. **[Measured gap] Probe C is pinned rather than asserted, per the gap-pinning policy.** No engine change was made (Thread A scope override).
5. **Test method name.** The first compile failed on a `/` in a backticked JVM method name ("buffer/byte-string"). I renamed it to "buffer or byte-string".

## Gaps found (for 133-05)

- Taxonomy 2: `okio.Companion.of`. The reason recorded by the mapper is "its vararg parameter 'data' has a JVM-primitive element type; only reference element types are supported" (tracked as a v1 representability limit). Consumer effect: `ByteString.of(72, 73)` does not resolve. This needs a `docs/FEATURE_PARITY.md` Known-gap row.
- Non-failing observation: `kettle: okio/ByteString has none of its expected fields or getter methods ([size]); runtime backing skipped`. The real accessors are `size()` and `getSize$okio()`. `ByteString.size` still returns the correct value (4) from Scala.

## Self-Check: PASSED

- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkioRealLibraryConsumerProofTest.kt
- FOUND: .planning/phases/133-sweep-wave-2-io-structural-dsl-cluster/133-EVIDENCE-okio.md (contains `## Derivation report`, `## Call-site gate`, a `skipped (` line, and exactly one `OKIO-VERDICT: PARTIAL`)
- FOUND commits: f5e69e34, 2a22402f. Each touches only these two paths.
- Acceptance greps:
  - exact-filename selector present
  - `startsWith(` = 0
  - abstract/base-class pattern = 0
  - `@Disabled` = 0
  - no phase/plan/requirement IDs in the source
  - `new Buffer()`, `ByteString.of(` and `.use(` are all present
- The final `--rerun` JUnit XML shows 6 tests, 0 failures, 0 errors. The committed file is byte-identical (`cmp`) to the one that run used.
- No `*/src/main/*`, `*.gradle.kts` or `docs/` change in either commit. STATE.md, ROADMAP.md and REQUIREMENTS.md are untouched, and no gsd-tools write subcommand was run.
