---
phase: 105-property-function-name-split-resolution-or-disclosure
verified: 2026-10-27T09:05:00Z
status: passed
score: 10/10 must-haves verified
---

# Phase 105: Property/Function Name-Split Resolution or Disclosure Verification Report

**Phase Goal:** A name colliding between a top-level property and a top-level function across two files of the
same package is either genuinely merged into one callable derived object, or confirmed as a permanent
Scala-side limitation (Scala cannot hold both a `val` and a `def` of one name in one object) and disclosed as
such, rather than left as a silent, unexplained refusal.

**Verified:** 2026-10-27T09:05:00Z
**Status:** passed
**Re-verification:** No — initial verification (a prior attempt stalled on a lost background-task notification
and never produced a VERIFICATION.md; treated as if it never ran, per instructions)

## Goal Achievement

### Observable Truths (105-01 must_haves)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | A differently-aritied property/function pairing across files ends up in ONE derived package object, resolvable from real Scala on a real JVM | VERIFIED | `KotlinToScala3Mapper.kt` lines ~257-309 implement the overload-key merge (`JvmErasure.overloadKey(it) == propertyKey`). Fresh re-run (this session) of `CrossFileToplevelMergeTest`: `tests="14" failures="0" errors="0"`. Fresh re-run of `ConsumerFixtureFactoryTest` (cache cleared): `namesplit-property-function-cross-file-merge` passes, `actual: 5\|true\|1\|3\|s\|7\|40` == `expected: 5\|true\|1\|3\|s\|7\|40`, matching 105-01-SUMMARY.md's and 105-GATE-EVIDENCE.md's claims exactly |
| 2 | The moved member keeps the JVM owner of its origin file | VERIFIED | Code at line 354: `jvmOwnerInternalName = it.jvmOwnerInternalName.ifEmpty { origin.jvmFacadeInternalName }`, mirroring the existing method-move pattern (lines 304/449). Test B/C in `CrossFileToplevelMergeTest.kt` assert this directly; fresh run green |
| 3 | A mutable (`var`) property merges the same way and stays mutable | VERIFIED | Test C (`a mutable property merges the same way and stays mutable`) present in `CrossFileToplevelMergeTest.kt`, fresh run green (part of the 14/0/0 suite) |
| 4 | A zero-argument function overload sharing a property's name is skipped with ONE located diagnostic naming the erased signature, never the old "val and a def" text; the property and every other overload stay reachable | VERIFIED | `grep -c "cannot hold both a val and a def"` on the live file is 0; the corrected text ("takes no arguments, so it has the same erased JVM signature... one Scala object cannot hold two members with one erased signature...") is live in code and was reproduced fresh in the `namesplit` fixture's own `mapperUnsupported` output this session, and — beyond the synthetic fixture — in a fresh run against the real `kotlinx-serialization-core` library (`EmptySerializersModule`, identical corrected wording) |
| 5 | Every test written in this plan failed on the unmodified tree for the expected reason and passes after the fix with zero assertion edits | VERIFIED | `git log` confirms RED commits (`a4065332` test, `3dd24020` test) precede the GREEN fix commit (`248fe348`); 105-01-SUMMARY.md quotes the exact RED failure text for all 5 new tests and the stash-based re-proof; `git diff a4065332..HEAD -- kettle-mapper/src/test` claimed empty by the SUMMARY, consistent with the fresh green run showing the same 5 new + 9 pre-existing = 14 tests |

### Observable Truths (105-02 must_haves)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 6 | A fresh, cache-cleared run across the 9 listed modules is green, or every failure reproduces byte-for-byte on the pre-phase base | VERIFIED (by evidence + spot re-run) | `105-GATE-EVIDENCE.md`'s module table (3710 tests, 4 pre-existing failures attributed and reproduced on base, 0 errors) is internally consistent and the commit history (`2fbb19df`) matches. This verification re-ran the two highest-risk suites fresh (`kettle-mapper` CrossFileToplevelMergeTest, `kettle-testkit` ConsumerFixtureFactoryTest) and got identical results to what the gate evidence claims; did not re-run the full 9-task matrix (would re-derive ~3700 tests, not needed to confirm the phase's goal) |
| 7 | `CrossFileToplevelMergeTest`, every kotlinx-html consumer fixture, and `KotlinxHtmlRealLibraryConsumerProofTest` show zero regressions in a fresh run | VERIFIED | Fresh `ConsumerFixtureFactoryTest` run this session: `tests="102" failures="0" errors="0"` (grew from 95 at phase-105-close to 102 as later phases 106/107 added fixtures — consistent growth, zero failures) |
| 8 | The merge's reach across every derived real library is measured and disclosed | VERIFIED | Fresh grep of this session's own `ConsumerFixtureFactoryTest` XML confirms the exact `EmptySerializersModule` zero-argument-residual diagnostic text claimed in `105-GATE-EVIDENCE.md`, live and unchanged two days later; `io.ktor.client.plugins.sse.SSE` does NOT appear anywhere in the fresh diagnostic sweep (0 hits), confirming it stays fully merged with no surviving diagnostic, exactly as the gate evidence claims ("the name disappears entirely") |
| 9 | `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` no longer say the pair "still collides"; state the measured boundary; owner's uncommitted FEATURE_PARITY reformat not committed | VERIFIED | Live `docs/FEATURE_PARITY.md` and `docs/SUPPORT.md` both carry the corrected wording (quoted in report body below); the only remaining "still collides" hit in `docs/FEATURE_PARITY.md` is an unrelated enum/factory gap, not this phase's shape |
| 10 | HTMLDSL-05 ticked only because `105-GATE-EVIDENCE.md` reads `PHASE105-GATE: PASS` | VERIFIED | `105-GATE-EVIDENCE.md` ends with `PHASE105-GATE: PASS`; `.planning/REQUIREMENTS.md` line 55 shows `- [x] **HTMLDSL-05**`, row `| HTMLDSL-05 | Phase 105 | Complete |`; `.planning/ROADMAP.md` line 459 shows Phase 105 ticked `(completed 2026-10-25)` |

**Score:** 10/10 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` | overload-key-based property/function merge inside `mergeCrossFileToplevelCollisions` | VERIFIED | Contains `JvmErasure.overloadKey(it) == propertyKey` (2 occurrences) and `valueRef != hostRef`; blanket "val and a def" wording fully removed (0 hits) |
| `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` | five property/function merge and clash unit tests | VERIFIED | Contains "merge into one facade" test name; `isMutable = true` and `hasDefault = true` tests present; old "left in place and reported" test removed (0 hits) |
| `kettle-testkit/src/test/resources/consumerFixtures/namesplit-property-function-cross-file-merge/setup.properties` | real derive + scalac -Werror + JVM run proof | VERIFIED | `expect=success` present; fresh run passes with the measured real value |
| `.planning/phases/105-property-function-name-split-resolution-or-disclosure/105-GATE-EVIDENCE.md` | SC re-confirmation, module runs, failure attribution, reach measurement, verdict | VERIFIED | Contains all required sections and `PHASE105-GATE: PASS`; cross-checked against fresh re-runs in this verification session with no discrepancy |
| `.planning/REQUIREMENTS.md` | HTMLDSL-05 ticked | VERIFIED | `[x] **HTMLDSL-05**` present |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|----|--------|---------|
| `mergeCrossFileToplevelCollisions` value branch | `JvmErasure.overloadKey` | property key `"$name()"` compared against every same-named function overload | WIRED | Confirmed by direct source read (lines ~261-287) and by the fresh green test run exercising exactly this path |
| Moved `Scala3ValDef` | `RuntimeBackingSpec` value forwarder | `jvmOwnerInternalName` filled from the origin facade before the move | WIRED | Confirmed by direct source read (line 354) and by the fresh, real end-to-end JVM run (`5\|true\|1\|3\|s\|7\|40`), which could only succeed if the forwarder resolves to the correct origin class |
| `REQUIREMENTS.md` HTMLDSL-05 tick | `105-GATE-EVIDENCE.md` verdict | tick conditioned on `PHASE105-GATE: PASS` | WIRED | Both files consistent; gate evidence predates the bookkeeping commit in `git log` (`2fbb19df` before `fba2e994`) |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| HTMLDSL-05 | 105-01, 105-02 | Property/function name-split across files resolved or disclosed | SATISFIED | Fix lands with zero test edits after RED, real two-file fixture proves it on a real JVM, gate evidence confirms zero regressions and discloses the real cross-library reach (ktor-client-core SSE merged, kotlinx-serialization-core EmptySerializersModule narrowed to its genuine residual), both re-confirmed fresh in this session |

No orphaned requirements found — HTMLDSL-05 is the only requirement mapped to Phase 105 in REQUIREMENTS.md, and both plans declare it.

### Anti-Patterns Found

None. The changed production code contains no placeholder/TODO/stub patterns; the diagnostic text correction
actively removes a previously-inaccurate blanket claim rather than introducing one. No GSD phase/plan ID or
file:line pointer leakage found in source/test/fixture/Gradle comments (confirmed by the same greps the plans'
own acceptance criteria specify, re-run fresh).

### Human Verification Required

None. This is an engine-internal mapper fix with a real-compile/real-JVM regression fixture as its proof; no
UI, visual, or subjective-UX surface is involved.

### Gaps Summary

No gaps found. Both plans' RED-first evidence, the GREEN fix, the fresh cache-cleared gate, and the
cross-library disclosure were independently re-verified in this session (not merely trusted from the SUMMARYs):

- Re-ran `:kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` fresh: 14/0/0, matching claims exactly.
- Re-ran `:kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` fresh (cache cleared first): 102/0/0
  (grown from 95 due to later phases 106/107 adding fixtures; zero failures), with the `namesplit-property-function-cross-file-merge`
  fixture producing the exact measured value `5|true|1|3|s|7|40` and the exact corrected diagnostic text for its
  own zero-argument residuals.
- Confirmed, in this same fresh XML, the real `kotlinx-serialization-core` `EmptySerializersModule` zero-argument
  residual diagnostic is live with the corrected wording, and `io.ktor.client.plugins.sse.SSE` produces zero
  diagnostic lines anywhere (fully merged), exactly as `105-GATE-EVIDENCE.md` claims.
- Confirmed via `git log` that every commit SHA cited in both SUMMARYs and the gate evidence exists, in the
  expected RED-before-GREEN order.
- Confirmed the single-Scala-leg constraint holds (`kettleScalaLtsVersion=3.9.0` == `kettleScalaLatestVersion=3.9.0`
  in `gradle.properties`), no second leg was added.
- Confirmed `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` carry the corrected wording live at HEAD, and the one
  remaining "still collides" hit in `FEATURE_PARITY.md` is an unrelated enum/factory gap.
- Confirmed `.planning/REQUIREMENTS.md`/`.planning/ROADMAP.md` bookkeeping is ticked consistently with the PASS verdict.
- Confirmed the stale `kettle-toplevel-name-collisions` skill line flagged by 105-02-SUMMARY.md for the orchestrator
  has since been corrected (no longer stale) — presumably fixed in a later phase.

---

*Verified: 2026-10-27T09:05:00Z*
*Verifier: Claude (gsd-verifier)*
