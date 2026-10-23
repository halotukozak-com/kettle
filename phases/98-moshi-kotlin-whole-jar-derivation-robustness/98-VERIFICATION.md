---
phase: 98-moshi-kotlin-whole-jar-derivation-robustness
verified: 2026-10-23T00:00:00Z
status: passed
score: 6/6 must-haves verified
---

# Phase 98: moshi-kotlin — Whole-Jar Derivation Robustness Verification Report

**Phase Goal:** A real published jar whose every class is plain (no constructor property, companion, enum,
or default/operator member) derives successfully — `DerivedJarAssembler.assemble`'s whole-jar guard
distinguishes "zero runtime-backing sidecars is the genuinely correct outcome" from "the mapper silently
produced nothing" instead of aborting on the former.
**Verified:** 2026-10-23
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 (SC1) | Deriving the real published `moshi-kotlin:1.15.2` jar no longer throws `IllegalStateException: emitter wrote no runtime-backing sidecar...`; `DerivedJarAssembler.assemble` returns a normal report | ✓ VERIFIED | Independently re-ran, fresh, with `~/.kettle/consumer-cache` cleared first (confirmed absent both before and after): `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun --console=plain` → `BUILD SUCCESSFUL`, all 5/5 tests PASSED, including `the real jar derives cleanly with zero exception, zero skips, and both units carry a tasty entry`. |
| 2 (SC2) | The guard correctly distinguishes legitimate-zero from silent-no-op, proven by a regression fixture for EACH case | ✓ VERIFIED | Independently re-ran `./gradlew :kettle-consumer:test --tests "*DerivedJarAssemblerTest*" --tests "*WholeJarSidecarGuardTest*" --rerun --console=plain` → fresh JUnit XML: `DerivedJarAssemblerTest` `tests="9" failures="0" errors="0"` (7 pre-existing + 2 new Fixture-A, both passing on the real `plainOnlyFixture` jar); `WholeJarSidecarGuardTest` `tests="2" failures="0" errors="0"` (Fixture B: direct unit test of the extracted `checkRuntimeBackingSidecarExpectation` function — positive control `expectedSidecarCount=0` does not throw, negative control `expectedSidecarCount=1` against an empty dir still throws `IllegalStateException` with the exact original message). Read `Thing.kt` directly: genuinely plain (one method, no properties/companion/enum/default/operator member) — matches research's shape requirement exactly. |
| 3 (SC3) | Both of moshi-kotlin's two real classes reachable/usable from a real Scala 3 consumer, compiling under `-Werror`, executing on a real JVM | ✓ VERIFIED | Same fresh run above: `AdapterProbe`, `FactoryProbe`, `MissingProbe` all PASSED. Read the committed test file directly: all 3 probes call `ConsumerJarOracle.compileAgainst(...)` then `ConsumerJarOracle.run(...)`, asserting real measured values (`"7|g|{\"label\":\"g\",\"weight\":3}|true"`, `"KotlinJsonAdapter(kettle.reflectivetarget.Gadget).nullSafe()|null"`, `"Required value 'label' missing at $"`) — zero `assertThrows` calls remain in the file, confirmed by direct read. Only one Scala matrix leg exists currently (`kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0`), so "both legs" collapses to one real run, consistent with 97's own precedent. |
| 4 (Regression safety) | Full gate (2482 tests, 0 failures, 0 errors, 1 skipped) holds on spot re-check | ✓ VERIFIED | Independently re-ran `:kettle-mapper:test --rerun` fresh: XML sums to `tests=404 skipped=0 failures=0 errors=0`, matching the claimed per-module row exactly. Independently re-ran `:kettle-consumer:test --rerun` (full module, unfiltered): XML sums to `tests=44 skipped=0 failures=0 errors=0`, matching the claimed per-module row exactly (`98-GATE-EVIDENCE.md`'s own stated delta from Phase 97's 40 to 44, accounted for by the 4 new tests this phase added). No discrepancy found in either spot-check. |
| 5 (Bookkeeping) | REQUIREMENTS/ROADMAP/STATE/FEATURE_PARITY all reflect closure | ✓ VERIFIED | `REQUIREMENTS.md:47` ticked `[x] **REFLECT-01**`; traceability row `line 118`: `\| REFLECT-01 \| Phase 98 \| Complete \|`. `ROADMAP.md:458-460` Phase 98 ticked `[x]` with completion date; Progress table row `line 747`: `4/4 \| Complete \| 2026-10-23`. `STATE.md`'s frontmatter `status:` block (lines 17+) opens with `"PHASE 98 COMPLETE 2026-10-23..."`. `docs/FEATURE_PARITY.md:216` carries a fix row citing both `WholeJarSidecarGuardTest.kt` and `MoshiKotlinRealLibraryConsumerProofTest.kt`; grep for the old gap language (`"aborts whole-jar"`, `"silently no-op"`) across `docs/FEATURE_PARITY.md` returns nothing — the stale disclosure bullet is genuinely gone, not merely amended alongside it. |
| 6 (Scope discipline) | Exactly one production file touched across the whole phase | ✓ VERIFIED | `git diff --stat 1ebb3ec0..HEAD -- '*/src/main/*'` (base commit immediately before 98-01's first commit, through current HEAD) returns exactly one file: `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` (23 insertions, 5 deletions). No mapper/emitter core logic touched, consistent with research's claim this is a `kettle-consumer`-only orchestration fix. `git status --short` confirms the 5 pre-existing untracked phase directories (38/39/40/40.1/57) remain untouched and unstaged, per the phase's own scope guard. |

**Score:** 6/6 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` | Guard gated on `expectedSidecarCount`, delegated to extracted `checkRuntimeBackingSidecarExpectation` | ✓ VERIFIED | Read directly, lines 142-147 and 192-206: `val expectedSidecarCount = mapped.units.sumOf { RuntimeBackingSpec.allFor(it.unit).size }` followed by `checkRuntimeBackingSidecarExpectation(work, expectedSidecarCount)`; the extracted `internal fun checkRuntimeBackingSidecarExpectation(work: Path, expectedSidecarCount: Int)` early-returns (`if (expectedSidecarCount <= 0) return`) before the original disk-scan `check()`. Exact match to the task's specified shape. |
| `kettle-testkit/src/plainOnlyFixture/kotlin/kettle/plainonly/Thing.kt` | Genuinely all-plain fixture class | ✓ VERIFIED | Read directly: `class Thing { fun greet(name: String): String = "hi, $name" }` — zero constructor property, zero companion, zero enum, zero default/operator member. Matches research's and ROADMAP's shape requirement exactly. |
| `kettle-consumer/src/test/kotlin/dev/kettle/consumer/WholeJarSidecarGuardTest.kt` | Fixture B — direct unit test of the extracted guard function | ✓ VERIFIED | Read directly: 2 tests, one negative control (`expectedSidecarCount = 1` against an empty `@TempDir` still throws `IllegalStateException` with the exact message) and one positive control (`expectedSidecarCount = 0` does not throw). Both independently re-run green. |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt` | 4 pinned-gap tests flipped to real value assertions | ✓ VERIFIED | Read directly: zero `assertThrows` call sites remain; all 4 probes (main derivation + `AdapterProbe`/`FactoryProbe`/`MissingProbe`) assert real measured values via `ConsumerJarOracle`/`DerivedJarResult`; a 5th test (98-01's own addition) measures `RuntimeBackingSpec.allFor` summed over moshi-kotlin's real units as exactly `0`. All 5 independently re-run green, fresh. |
| `98-GATE-EVIDENCE.md` | Fresh, cache-cleared 7-module gate, 2482 tests / 0 failures / 0 errors / 1 skip | ✓ VERIFIED | Read in full; two independent spot-check re-runs (`kettle-mapper`, `kettle-consumer`) both reproduce the exact claimed per-module counts. No discrepancy. |
| `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`, `docs/FEATURE_PARITY.md` | All reflect Phase 98 closure | ✓ VERIFIED | See Truth 5 above — all four files directly grepped and confirmed. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `DerivedJarAssembler.assembleFromModule`'s emission loop | `checkRuntimeBackingSidecarExpectation` | `expectedSidecarCount = mapped.units.sumOf { RuntimeBackingSpec.allFor(it.unit).size }` computed from the SAME function the emitter (`Scala3TastyEmitter.writeTo`) itself consults | ✓ WIRED | Confirmed by direct source read (no new classifier invented, per research's "Don't Hand-Roll" directive) and by the Fixture A real-jar proof: the real `plainOnlyFixture` jar (and the real moshi-kotlin jar) both derive cleanly with `expectedSidecarCount == 0`, while every pre-existing `dataEnumSealedFixture`-driven test (`expectedSidecarCount > 0`) stays green, unregressed. |
| `MoshiKotlinRealLibraryConsumerProofTest`'s probe Scala source strings | `ConsumerJarOracle.compileAgainst`/`ConsumerJarOracle.run` | New wiring added in 98-03 | ✓ WIRED | Confirmed by direct source read: each probe now calls `ConsumerJarOracle.compileAgainst(...)` then `ConsumerJarOracle.run(DerivedJarResult(...), ...)`, asserting the exact measured value — not merely building the source string and leaving it uncompiled (the pre-98-03 state). Independently re-run green. |

### Requirements Coverage

| Requirement | Source Plan(s) | Description | Status | Evidence |
|---|---|---|---|---|
| REFLECT-01 | 98-01, 98-02, 98-03, 98-04 | A real published jar whose every class is plain derives successfully instead of aborting whole-jar derivation; the guard distinguishes legitimate-zero from silent-no-op | ✓ SATISFIED | All 6 truths above independently verified fresh, by direct re-run and direct source read — not by trusting SUMMARY prose. `REQUIREMENTS.md`/`ROADMAP.md` both correctly reflect completion. |

No orphaned requirements found: `REQUIREMENTS.md`'s traceability table maps only REFLECT-01 to Phase 98, and it appears in 98-04's `requirements-completed: [REFLECT-01]` frontmatter.

### Anti-Patterns Found

None. The production fix (`DerivedJarAssembler.kt`) is a real, substantive behavioral change (a positive-signal gate reusing an already-proven-correct function), not a stub or special-case carve-out — confirmed by direct source read, not SUMMARY trust. No `TODO`/`FIXME`/placeholder patterns found in any of the touched production or test files. The one notable, transparently-disclosed deviation (not a code anti-pattern): 98-03 discovered and fixed a latent Scala-source-template indentation bug (nested-object-vs-top-level-object due to a `.trimIndent()` interaction) while wiring the probes through the oracle for the first time — this was disclosed in 98-03-SUMMARY.md's own "Deviations from Plan" section as an in-scope Rule 1 auto-fix, and this verifier independently confirmed the fix shape (`moshiSetupSrc + "\n" + """...""".trimIndent()`) matches the pattern already used by `ExposedCoreRealLibraryConsumerProofTest`'s `usersTableScala`, by reading both files directly.

### Human Verification Required

None. Every observable truth was independently re-measured this session against real, freshly-generated JUnit XML output (`~/.kettle/consumer-cache` cleared first), and cross-checked against production source read directly at the cited line numbers — not inferred from SUMMARY prose.

### Gaps Summary

No gaps found. This verification independently re-ran every command the task asked for:

1. `rm -rf ~/.kettle/consumer-cache` (confirmed absent before and after) then `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun --console=plain` → 5/5 PASSED fresh.
2. `./gradlew :kettle-consumer:test --tests "*DerivedJarAssemblerTest*" --tests "*WholeJarSidecarGuardTest*" --rerun --console=plain` → `DerivedJarAssemblerTest` 9/9, `WholeJarSidecarGuardTest` 2/2, both fresh JUnit XML confirmed.
3. Direct read of `DerivedJarAssembler.kt` confirmed the exact guard shape the task specified (`expectedSidecarCount` + `checkRuntimeBackingSidecarExpectation` with the `<= 0` early return).
4. Direct read of `Thing.kt` confirmed it is genuinely all-plain.
5. Direct read of `MoshiKotlinRealLibraryConsumerProofTest.kt` confirmed `AdapterProbe`/`FactoryProbe`/`MissingProbe` assert real measured values wired through the oracle, zero `assertThrows` remaining.
6. Spot-check fresh re-runs of `:kettle-consumer:test` (full, unfiltered: 44/44, 0 failures/errors) and `:kettle-mapper:test` (404/404, 0 failures/errors) both matched `98-GATE-EVIDENCE.md`'s claimed per-module counts exactly — no discrepancy.
7. Bookkeeping files (`REQUIREMENTS.md`, `ROADMAP.md`, `STATE.md`, `docs/FEATURE_PARITY.md`) all directly grepped and confirmed to reflect closure; stale gap language confirmed absent from `docs/FEATURE_PARITY.md`.
8. `git diff --stat 1ebb3ec0..HEAD -- '*/src/main/*'` confirmed exactly one production file touched across the whole phase, and `git status --short` confirmed the 5 pre-existing untracked phase directories remain untouched.

Phase 98's goal is genuinely achieved: the real, unmodified `moshi-kotlin:1.15.2` jar derives cleanly, both regression-fixture directions (legitimate-zero and genuine-failure) are proven, and both of moshi-kotlin's real classes are reachable and usable from a real Scala 3 consumer under `-Werror` on a real JVM.

---
*Verified: 2026-10-23*
*Verifier: Claude (gsd-verifier)*
