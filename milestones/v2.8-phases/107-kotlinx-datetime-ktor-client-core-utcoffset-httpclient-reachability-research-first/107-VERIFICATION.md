---
phase: 107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first
verified: 2026-10-27T11:11:23Z
status: passed
score: 6/6 must-haves verified
---

# Phase 107: kotlinx-datetime/ktor-client-core — UtcOffset/HttpClient Reachability (Research-First) Verification Report

**Phase Goal:** Measure, for the first time, whether `kotlinx-datetime`'s `UtcOffset` and `ktor-client-core`'s
`HttpClient` co-located-name reachability (DATETIME-01) is a real, tractable gap or a confirmed non-defect, and
either fix it or permanently disclose/regression-guard it — with zero production-code change if the verdict is
non-defect.

**Verified:** 2026-10-27T11:11:23Z
**Status:** passed
**Re-verification:** No — initial verification (a prior attempt stalled indefinitely waiting on a background
Gradle notification that never arrived, across a session restart, and never produced a VERIFICATION.md; it was
treated as if it never ran, and every check below was re-run from scratch, including once more across this
session's own restart, with the Gradle module gate re-run in full a second time).

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `UtcOffset()`/`UtcOffset(1)`/`UtcOffset(1,30)`/`UtcOffset(1,30,0)` compile `-Werror` and run on a real JVM against the real `kotlinx-datetime-jvm:0.8.0` jar, returning `Z`/`+01:00`/`+01:30`/`+01:30` | VERIFIED | `kotlinx-datetime-utcoffset-factory-arities/expected.check` = `Z\|+01:00\|+01:30\|+01:30`; fresh `--rerun` of `ConsumerFixtureFactoryTest` passes this fixture (confirmed in this session's own fresh XML, `failures="0"`) |
| 2 | The derivation's skip list proves the merge keeps the declared `UtcOffset` forms and skips only the synthesized zero-arg copy | VERIFIED | `KotlinxDatetimeConsumerProofTest.kt`'s new test method asserts exactly 1 matching skip entry and 0 host-facade skips; fresh `--rerun` of `KotlinxDatetimeConsumerProofTest` (7 tests, 0 failures) in this session |
| 3 | `HttpClient(engineFactory){ block }` compiles `-Werror` against the real `ktor-client-core-jvm:3.6.0` jar (merged cross-file facade) | VERIFIED | `ktor-client-core-httpclient-engine-factory-overload/expected.check` = `compiled`; fresh fixture run passes |
| 4 | `HttpClient(engine, block)` / `HttpClient(block)` are pinned as never-`@Disabled` compile-error tripwires with their real measured `scalac` fragments | VERIFIED | `expected.check` files contain `Missing type parameter for io.ktor.client.HttpClientConfig` / `Ambiguous overload` verbatim; `knownGap=true`/`knownGapReason=` metadata present (added by an unrelated owner commit, additive only, does not touch `expect=`); fresh fixture runs pass |
| 5 | No production code changed anywhere in Phase 107 | VERIFIED | `git diff --stat a0f06d13..e8765b0b -- '*/src/main/*'` empty; `git log --oneline a0f06d13..e8765b0b -- '*/src/main/*' \| grep -c 107` = 0 |
| 6 | DATETIME-01 and Phase 107 are ticked Complete only on a measured PASS, and docs no longer say "unexercised" | VERIFIED | `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` all ticked; `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` carry the measured, confirmed-non-defect wording, no `unexercised` left for this item |

**Score:** 6/6 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-testkit/.../kotlinx-datetime-utcoffset-factory-arities/{setup.properties,UtcOffsetProbe.scala,expected.check}` | GREEN-first success fixture, measured value `Z\|+01:00\|+01:30\|+01:30` | VERIFIED | Present on disk; `expected.check` exact match; fresh `--rerun` PASSED |
| `KotlinxDatetimeConsumerProofTest.kt` (modified) | new skip-list-pin test method + appended Resolved KDoc note, original stale passage kept | VERIFIED | Both present (read in full); `grep -cF "UtcOffsetJvm\$package.UtcOffset:"` = 1; `grep -cF "Toplevel definition UtcOffset is defined in"` still present; fresh test run 7/7 green |
| `kettle-testkit/.../ktor-client-core-httpclient-engine-factory-overload/*` | success fixture, variant B (compile-time reachability), measured `compiled` | VERIFIED | Present; matches SUMMARY's documented variant-A-failed/variant-B-shipped decision |
| `kettle-testkit/.../ktor-client-core-httpclient-engine-block-star-projection-gap/*` | tripwire, `expect=compile-error`, fragment `Missing type parameter for io.ktor.client.HttpClientConfig` | VERIFIED | Present; exact fragment match |
| `kettle-testkit/.../ktor-client-core-httpclient-block-only-overload-gap/*` | tripwire, `expect=compile-error`, fragment `Ambiguous overload` | VERIFIED | Present; exact fragment match |
| `107-GATE-EVIDENCE.md` | gate verdict, measured values, src/main empty-diff proof, failure attribution | VERIFIED | Contains `PHASE107-GATE: PASS`; every cited count independently re-measured and matched in this verification (see below) |
| `docs/SUPPORT.md` | top-level function merge row no longer says unexercised | VERIFIED | Row now reads "real Scala calls through the merged facade are proven for..." and cites `kotlinx-datetime-utcoffset-factory-arities` |
| `.planning/REQUIREMENTS.md` | DATETIME-01 tick | VERIFIED | `[x] **DATETIME-01**`, traceability row `Complete`, Validated 5/5 |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `kotlinx-datetime-utcoffset-factory-arities/setup.properties` | `kettle.kotlinxDatetimeJvm.files` | `library=kotlinxDatetimeJvm` resolved by `ConsumerFixture` | WIRED | `setup.properties` contains `library=kotlinxDatetimeJvm`; fixture ran and passed under `ConsumerFixtureFactoryTest` in this session's fresh run |
| `ktor-client-core-httpclient-*/setup.properties` | `kettle.ktorClientCoreJvm.files` | `library=ktorClientCoreJvm` | WIRED | All three folders contain `library=ktorClientCoreJvm`; all three ran and passed |
| `107-GATE-EVIDENCE.md` verdict | `.planning/REQUIREMENTS.md` DATETIME-01 tick | tick only on `PHASE107-GATE: PASS` | WIRED | Gate evidence file ends `PHASE107-GATE: PASS`; REQUIREMENTS.md DATETIME-01 is ticked `[x]` |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| DATETIME-01 | 107-01, 107-02 | `UtcOffset`/`HttpClient` co-located-name reachability measured and closed | SATISFIED | Both halves measured, permanently regression-guarded, docs corrected, requirement ticked on a measured PASS gate re-verified fresh in this session |

No orphaned requirements found for Phase 107 in `.planning/REQUIREMENTS.md`.

### Anti-Patterns Found

None. `grep -rnE "TODO|FIXME|XXX|HACK|PLACEHOLDER"` over all four new fixture folders: no matches. No GSD
phase/plan/requirement-ID leakage (`Phase [0-9]|107-0[12]|DATETIME-01`) found in any new fixture file or in the
touched `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` passages. No `expected.check` file contains a leftover
`PLACEHOLDER`.

### Independent Re-Measurement (this verification's own fresh runs, not trusted from SUMMARY/GATE-EVIDENCE)

All Gradle runs below were executed in disposable detached worktrees (never the dirty main tree, which carries
unrelated live owner-session edits), with `rm -rf ~/.kettle/consumer-cache` before each, and `--rerun` (never
cached). A first attempt was interrupted by an unrelated session restart partway through the full module gate;
it was restarted from scratch in a freshly recreated worktree rather than trusted partially — the restarted run
completed fully.

- **Scala matrix:** `gradle.properties`: `kettleScalaLtsVersion=3.9.0`, `kettleScalaLatestVersion=3.9.0` — identical,
  single leg confirmed, no `-PscalaTestVersion` used anywhere.
- **Commit hashes:** every SHA cited in `107-01-SUMMARY.md`/`107-02-SUMMARY.md`/`107-GATE-EVIDENCE.md`
  (`0267e537`, `40108394`, `df0bb524`, `76e2f8b9`, `6ec4f1ec`, `e8765b0b`, `8baecae4`, `a0f06d13`, `f10f557b`)
  resolved via `git log -1` with the exact claimed subject line.
- **src/main empty-diff:** `git diff --stat a0f06d13..e8765b0b -- '*/src/main/*'` empty;
  `git log --oneline a0f06d13..e8765b0b -- '*/src/main/*' | grep -c 107` = 0.
- **Targeted sweep** (worktree pinned to `b8c3be82`, `--tests "*KotlinxDatetimeConsumerProofTest*" --tests
  "*KtorClientCoreRealLibraryConsumerProofTest*" --tests "*ConsumerFixtureFactoryTest*" --tests "*ExpectActual*"
  --tests "*AtomicfuRealLibraryConsumerProofTest*" --tests "*SerializationCoreRealLibraryConsumerProofTest*"
  --rerun`): `BUILD SUCCESSFUL in 4m 30s`. Fresh per-class JUnit XML: `KotlinxDatetimeConsumerProofTest`
  tests=7 failures=0; `KtorClientCoreRealLibraryConsumerProofTest` tests=1 failures=0;
  `ConsumerFixtureFactoryTest` tests=102 failures=0; `KotlinxDatetimeExpectActualShapesTest` tests=1 failures=0;
  `AtomicfuRealLibraryConsumerProofTest` tests=1 failures=0; `SerializationCoreRealLibraryConsumerProofTest`
  tests=1 failures=0 — total 113 tests, 0 failures, exactly matching `107-02-SUMMARY.md`'s claimed "113 tests
  total, 0 failures". All four new Phase 107 fixture folders confirmed present and PASSED by name in this
  fresh `ConsumerFixtureFactoryTest` XML.
- **Full module gate** (recreated worktree pinned to `b8c3be82` after the session-restart interruption,
  `:kettle-testkit:test --rerun --continue`): `BUILD FAILED in 7m 1s`, console `369 tests completed, 1 failed,
  1 skipped` — exactly matching `107-GATE-EVIDENCE.md`'s claimed `369`/`1`/`0`/`1`. The one failure,
  `KoinCoreRealLibraryConsumerProofTest`, has the identical testcase name and the identical
  `<failure message="...">` opening text (`org.opentest4j.AssertionFailedError: a mapperUnsupported entry
  mentions GlobalContext/KoinApplication: ...`) as cited in `107-GATE-EVIDENCE.md`.
- **Base attribution** (fresh worktree pinned to `a0f06d13`, `--tests "*KoinCoreRealLibraryConsumerProofTest*"
  --rerun`): `BUILD FAILED in 30s`, `tests="1" failures="1"`, identical failure-message opening text —
  confirming the one module-gate failure is pre-existing, not a Phase 107 regression.
- All disposable worktrees removed after use; `git worktree list` confirmed clean of any leftover `v107-*` entry.

### Human Verification Required

None. Every behavior this phase closes is compiler/JVM-measurable and was re-measured directly.

### Gaps Summary

No gaps. Every must-have truth, artifact, and key link verified fresh in this session, independent of (and
consistent with) the SUMMARY/GATE-EVIDENCE claims. The phase achieved its goal: both halves of DATETIME-01 are
confirmed non-defects, permanently regression-guarded by GREEN-first fixtures and two never-`@Disabled`
tripwires, with zero production-code change, correct docs disclosure, and bookkeeping ticked only on a verified
PASS gate.

---

*Verified: 2026-10-27T11:11:23Z*
*Verifier: Claude (gsd-verifier)*
