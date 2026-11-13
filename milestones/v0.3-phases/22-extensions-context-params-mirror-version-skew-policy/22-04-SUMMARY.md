---
phase: 22-extensions-context-params-mirror-version-skew-policy
plan: 04
subsystem: testing
tags: [kotlin-metadata-jvm, JvmMetadataVersion, EXTRACT-04, metadata-version-skew, kettle-metadata-frontend, kettle-consumer, asm]

requires:
  - phase: 20-core-v1-0-surface-parity-from-a-plain-jar
    provides: "MetadataModuleExtractor per-class extraction loop + the single readMetadataLenient call site + the shipped @Metadata-less-class per-class refusal"
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "the real kettle-consumer DerivedJarAssembler + DerivedJar.frontEndDiagnostics channel + the dataEnumSealed fixture jar"
  - phase: 19-consumer-side-feasibility-spike
    provides: "19-SPIKE-VERDICT.md §2 measured too-new-mv lenient-read tolerance; patchMetadataVersion / stripMetadata ASM helpers"
provides:
  - "The too-new-mv exactly-one-module-level-diagnostic policy, wired into MetadataModuleExtractor.extract()'s existing loop (EXTRACT-04's genuinely-unshipped half)"
  - "TooNewMetadataVersionDiagnosticTest -- the front-end unit proof (exactly one, never per-class, never an abort, stripped-class half unaffected)"
  - "TooNewMetadataVersionAssemblyTest -- EXTRACT-04's end-to-end proof through the real kettle-consumer DerivedJarAssembler, both Scala legs"
affects: [22-07, "phase-22 gate", "EXTRACT-04 requirement tick (22-07 only)"]

tech-stack:
  added: []
  patterns:
    - "Module-level diagnostic subject '<module>' (a fixed marker string) vs. an internalName subject -- deliberately distinguishable in a diagnostics dump"
    - "Comparable JvmMetadataVersion comparison (never re-derived int-array comparison) for the reader-ceiling check"
    - "Code-preserving ASM mv-patch (ClassReader.accept(node, 0), not SKIP_CODE) when the patched jar must stay executable for a rung-3 test"

key-files:
  created:
    - "kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/TooNewMetadataVersionDiagnosticTest.kt"
    - "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/TooNewMetadataVersionAssemblyTest.kt"
  modified:
    - "kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt"

key-decisions:
  - "The new too-new-mv check lives in MetadataModuleExtractor's existing per-class loop, immediately after MetadataReader.read(bytes) and before the when(metadata) dispatch -- NOT a second readLenient call site, and MetadataReader.kt is byte-unchanged"
  - "Task 2's test placed in kettle-testkit (not kettle-consumer as the plan literally said) because ConsumerJarOracle + the -PscalaTestVersion Scala-matrix wiring live only in kettle-testkit and kettle-consumer must not depend on kettle-testkit -- matches every other Phase 20/21/22 rung-3 proof test"
  - "The class is never skipped for a too-new mv alone -- the lenient read already produced a usable model, so it falls through to the normal dispatch unchanged"

patterns-established:
  - "A global (per-extract()-call) boolean flag alongside groups/groupFor for a one-shot module-level diagnostic"

requirements-completed: []

duration: 35m
completed: 2026-09-05
---

# Phase 22 Plan 04: Metadata-Version-Skew Diagnostic Policy Summary

**A too-new `@Metadata` version now reads leniently and emits exactly one `<module>`-level diagnostic per `extract()` call (never one per class, never an abort), wired into `MetadataModuleExtractor`'s existing per-class loop and proven end-to-end through the real `kettle-consumer` pipeline on both Scala 3 legs.**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-09-05T16:45:00Z
- **Completed:** 2026-09-05T17:20:00Z
- **Tasks:** 2
- **Files modified:** 3 (1 production, 2 new test files)

## Accomplishments

- `MetadataModuleExtractor.extract()` gained a `var tooNewMvWarned = false` local and, inside the per-class loop right after `val classFile = MetadataReader.read(bytes)`, a `classFile.metadata?.version > JvmMetadataVersion.LATEST_STABLE_SUPPORTED` check (Comparable ordering, no int-array re-derivation) that fires `diagnostics.skip("<module>", ...)` exactly once, then falls through to the unchanged `when(metadata)` dispatch.
- The one and only `readMetadataLenient` call site (`MetadataReader.kt`) is byte-unchanged: `grep -c "readMetadataLenient\|readLenient"` still `4`, `git diff` empty.
- `TooNewMetadataVersionDiagnosticTest` (5 behaviors, front-end unit level) — exactly-one/not-per-class, module identical to the un-patched extraction, global flag regardless of trip count, the shipped stripped-class per-class refusal is separate and unaffected, zero diagnostics on the pinned fixture.
- `TooNewMetadataVersionAssemblyTest` (3 tests, end-to-end through `DerivedJarAssembler.assemble(...)`) — exactly one `<module>` entry in `frontEndDiagnostics` with `skipped` empty, the derived jar still rung-3 EXECUTES a real value, zero `<module>` entries on the clean fixture. Ran on `-PscalaTestVersion=3.3.8` then `3.8.4`, strictly sequential.

### Exact diagnostic text produced (both the unit test and the real pipeline, identical)

```
MetadataDiagnostic(
  subject = <module>,
  reason  = compiled with a Kotlin metadata version (99.0.0) newer than Kettle's pinned reader (2.4.0); some declarations may be incomplete,
  location = <unknown>
)
```

### "Exactly one, not per-class, never an abort" — confirmed

- **Unit (`TooNewMetadataVersionDiagnosticTest`):** a `coreFixture` copy with EVERY `.class` entry's `mv` patched to `[99,0,0]` → `result.diagnostics.filter { it.subject == "<module>" }.size == 1`; `result.module` is `assertEquals`-identical to the un-patched extraction (every file, class, member preserved); a one-class-patched copy still yields exactly one; the un-patched fixture yields zero.
- **End-to-end (`TooNewMetadataVersionAssemblyTest`):** a `dataEnumSealed` copy with every `.class` `mv` patched → `DerivedJar.frontEndDiagnostics` has exactly one `<module>` entry, `DerivedJar.skipped` is empty, the assembly does not abort and produces a jar.

### Stripped-class half unaffected

`TooNewMetadataVersionDiagnosticTest` Test 4: a jar with `kettle/core/Point.class`'s `@Metadata` stripped AND the rest `mv`-patched too-new produces BOTH (a) exactly one `<module>` diagnostic and (b) exactly one `subject == "kettle/core/Point"` diagnostic whose reason still contains `"no @kotlin.Metadata"` (`MetadataModuleExtractor.kt:132`'s shipped text, unchanged). The two subjects differ — the kinds never merge.

### Both-legs rung-3 evidence (strictly sequential, non-overlapping on-disk XML)

| Leg | XML timestamp | Tests | Test 2 executed value | Tests 1/3 diagnostic assertions |
| --- | --- | --- | --- | --- |
| `-PscalaTestVersion=3.3.8` | `2026-09-05T17:04:01.953Z` | 3/3, 0 failures/0 errors | `Money(3,"EUR").copy(amount=5)` → `match { case Money(a,c) => a + c.length }` = **8** (real scalac `-Werror` + real JVM) | Test 1: exactly one `<module>` entry, `skipped` empty. Test 3: zero `<module>` entries on the clean fixture (`frontEndDiagnostics == []`) |
| `-PscalaTestVersion=3.8.4` | `2026-09-05T17:04:11.417Z` | 3/3, 0 failures/0 errors | same, = **8** | same |

Leg 3.3.8's run (`BUILD SUCCESSFUL in 8s`) completed fully before leg 3.8.4 was launched; the XML timestamps (`17:04:01.953Z` strictly before `17:04:11.417Z`) confirm no overlap. No per-leg divergence — the front-end diagnostic is Scala-version-independent and the executed value held identically.

## Task Commits

1. **Task 1: the exactly-one module-level diagnostic, wired into the existing extraction loop** — `db1e45f` (feat) — TDD: test written failing-first (3/5 red — the 2 that pass without production code are the "module still usable" and "zero on pinned fixture" invariants), production change added, 5/5 green.
2. **Task 2: end-to-end proof through the real kettle-consumer pipeline** — `2295f14` (test)

**Plan metadata:** _this commit_ (docs: complete plan)

## Files Created/Modified

- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt` — added `import kotlin.metadata.jvm.JvmMetadataVersion`, the `var tooNewMvWarned` local, and the ~10-line too-new-mv check inside the per-class loop before the `when` dispatch. Nothing else touched.
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/TooNewMetadataVersionDiagnosticTest.kt` — new, 5 tests. Reuses `patchMetadataVersion` / `stripMetadata` (Phase 19 `MetadataFixtures.kt`); rebuilds a temp-file copy of `coreFixtureJar` with patched `.class` entries.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/TooNewMetadataVersionAssemblyTest.kt` — new, 3 tests. Drives the real `dev.kettle.consumer.DerivedJarAssembler`; own code-preserving ASM `mv`-patch helper (`ClassReader.accept(node, 0)`).

## Decisions Made

- **Check location:** immediately after `MetadataReader.read(bytes)` and before the `when (val metadata = classFile.metadata)` dispatch, exactly as `22-RESEARCH.md` §"Code Examples" worked out. `classFile.metadata?.version` is read once; the class is never skipped for this reason alone.
- **`<module>` as the subject marker** (vs. `internalName` for the existing per-class stripped refusal) — a deliberately different subject so the two diagnostic kinds are distinguishable in a diagnostics dump.
- **`JvmMetadataVersion.LATEST_STABLE_SUPPORTED` directly** (its `Comparable` ordering), not `MetadataReaderCeiling.LATEST_STABLE_SUPPORTED`'s `IntArray` mirror — per `22-RESEARCH.md`'s own recommendation.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Task 2's test relocated from `kettle-consumer` to `kettle-testkit`**
- **Found during:** Task 2 (end-to-end proof)
- **Issue:** The plan's literal task text (and `must_haves.artifacts`) put the test at `kettle-consumer/src/test/kotlin/dev/kettle/consumer/TooNewMetadataVersionAssemblyTest.kt`, run via `./gradlew :kettle-consumer:test ... -PscalaTestVersion=3.3.8`. But `ConsumerJarOracle` (the required `assertRoundTrips` rung-3 harness) lives in `kettle-testkit/src/main`, the `-PscalaTestVersion` Scala-matrix wiring (`scalaOracle` configuration, fixture-jar system properties) lives only in `kettle-testkit/build.gradle.kts`, and `kettle-consumer/build.gradle.kts` explicitly documents that `kettle-consumer` must **not** depend on `kettle-testkit` (it would invert the dependency direction — `kettle-testkit`'s own tests depend on `kettle-consumer`). The plan-specified location cannot compile or run the required assertions.
- **Fix:** Placed the test at `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/TooNewMetadataVersionAssemblyTest.kt`, package `dev.kettle.testkit.consumer`, run via `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.TooNewMetadataVersionAssemblyTest" --rerun -PscalaTestVersion=<X>`. This is exactly where every other Phase 20/21/22 rung-3 proof test lives (`DataEnumSealedProofTest`, `ExtensionContextParamProofTest`, `MirrorFormalValidationTest`) and for the same reason. The plan's intent — "proven end-to-end through the REAL kettle-consumer pipeline, not just the raw MetadataModuleExtractor in isolation" — is fully preserved: the test imports and drives `dev.kettle.consumer.DerivedJarAssembler`.
- **Files modified:** test file location/package only; a code-preserving `mv`-patch helper is duplicated in the test (the plan already anticipated duplicating the patch technique at consumer-test scope, since `kettle-consumer` does not see `kettle-metadata-frontend`'s test sources).
- **Verification:** both legs green, `grep -c` acceptance checks (`DerivedJarAssembler` 6, `frontEndDiagnostics` 10, `assertRoundTrips` 1) all pass.
- **Committed in:** `2295f14` (Task 2 commit)

**2. [Rule 3 - Blocking] Code-preserving `mv`-patch for the rung-3 test**
- **Found during:** Task 2
- **Issue:** `MetadataFixtures.patchMetadataVersion` (the Phase 19 helper the plan names) reads with `ClassReader.SKIP_CODE`, so its output has no method bodies. Fine for the front-end (which never reads code), but Task 2's derived jar is executed on a real JVM (`Money.copy(...)` at runtime) — bodiless classes would fail verification/execution.
- **Fix:** The test's own duplicated patch helper reads with `ClassReader.accept(node, 0)` (bodies + frames preserved) and writes with a non-frame-computing `ClassWriter(0)`.
- **Files modified:** test file only.
- **Verification:** Test 2's `Money` round-trip executes to `8` on both legs.
- **Committed in:** `2295f14` (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 3 - blocking). Zero production-code impact — both are test-scope only.
**Impact on plan:** No scope change. The plan's stated policy (exactly one module-level diagnostic, module still fully extracts, stripped-class half untouched) and its two proof levels (unit + end-to-end both legs) are delivered exactly. Only the second test's Gradle module and the patch helper's code-preservation flag differ from the literal task text.

## Issues Encountered

None beyond the two deviations above. The lenient read at `mv = [99,0,0]` produced a fully usable model through the whole pipeline (as `19-SPIKE-VERDICT.md` §2 already measured) — `module` byte-identical to the un-patched extraction, `skipped` empty, derived jar executes.

## Verification Results

- `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.TooNewMetadataVersionDiagnosticTest" --rerun` — 5/5 green.
- `./gradlew :kettle-metadata-frontend:test --rerun` — green in full (no regression, including the existing stripped-class coverage in `MetadataModuleExtractionTest`).
- `./gradlew :kettle-metadata-frontend:checkFrontendPurity :kettle-model:checkModelPurity` — both exit 0.
- `./gradlew :kettle-metadata-frontend:test :kettle-consumer:test --rerun` — green in full.
- `./gradlew :kettle-testkit:test --rerun -PscalaTestVersion=3.3.8` — full suite green (58s).
- `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.TooNewMetadataVersionAssemblyTest" --rerun -PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4` — 3/3 each, strictly sequential.
- `grep -c "tooNewMvWarned" MetadataModuleExtractor.kt` = 3 (≥ 1). `grep -c "readMetadataLenient\|readLenient" MetadataReader.kt` = 4 (unchanged; `git diff` empty). `grep -c "<module>" TooNewMetadataVersionDiagnosticTest.kt` = 3 (≥ 1).
- `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*' 'kettle-consumer/src/main/*'` — EMPTY.
- `git diff --exit-code -- .planning/REQUIREMENTS.md` — clean (this plan ticks nothing; `requirements: []`).

## Next Phase Readiness

- EXTRACT-04's two halves are now both shipped: the `@Metadata`-less-class refusal (Phase 20) and the too-new-`mv` module-level diagnostic (this plan). 22-07 is the plan that ticks `EXTRACT-04` — not this one.
- Next: 22-05 (signed-jar hygiene).
- No blockers. The `<module>` subject marker is a new convention available to 22-05/22-06 if they need a module-level (vs. per-class) diagnostic.

## Self-Check: PASSED

- `TooNewMetadataVersionDiagnosticTest.kt` — FOUND
- `TooNewMetadataVersionAssemblyTest.kt` — FOUND
- `22-04-SUMMARY.md` — FOUND
- commit `db1e45f` (Task 1) — FOUND
- commit `2295f14` (Task 2) — FOUND

---
*Phase: 22-extensions-context-params-mirror-version-skew-policy*
*Completed: 2026-09-05*
