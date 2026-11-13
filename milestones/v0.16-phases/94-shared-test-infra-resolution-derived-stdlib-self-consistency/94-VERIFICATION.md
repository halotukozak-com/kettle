---
phase: 94-shared-test-infra-resolution-derived-stdlib-self-consistency
verified: 2026-10-21T00:00:00Z
status: passed
score: 4/4 must-haves verified
---

# Phase 94: Shared Test-Infra Resolution & Derived-Stdlib Self-Consistency Verification Report

**Phase Goal:** `kettle-testkit`'s shared `ConsumerJarOracle.kotlinStdlibJar` helper resolves the real
published `kotlin-stdlib` jar even inside a module (like `kettle-testkit` itself) whose own project
dependency on `kettle-runtime` would otherwise shadow it, instead of silently substituting
`kettle-runtime`'s own derived stdlib copy, and the derived-stdlib
`kotlin.collections.ArrayDeque`/`AbstractMutableList` self-inconsistency it silently substituted is made
internally consistent.
**Verified:** 2026-10-21
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (ROADMAP Success Criteria)

| # | Truth (ROADMAP SC) | Status | Evidence |
|---|---|---|---|
| 1 | `ConsumerJarOracle.kotlinStdlibJar`, invoked inside `kettle-testkit`'s own test JVM, resolves the real published stdlib jar by sha256, not `kettle-runtime`'s derived copy | VERIFIED | `ConsumerJarOracle.kt`'s `kotlinStdlibJar` selects by filename-shape regex (`^kotlin-stdlib-[0-9]+\.[0-9]+\.[0-9]+\.jar$`) over `java.class.path`, with zero reference to `Unit::class`/`protectionDomain`. `ConsumerJarOracleKotlinStdlibJarTest.xml` on disk: 2/2 tests, 0 failures, 0 errors, timestamp `2026-10-20T20:30:50.193Z`, matching 94-GATE-EVIDENCE.md exactly. |
| 2 | A real call path constructs/mutates a derived `ArrayDeque` through `AbstractMutableList` with no `IncompatibleClassChangeError`, on both matrix legs (single leg, both 3.9.0) | VERIFIED | `PlainAccessorRuntimeBacking.kt` has a generic `inheritedFinalMethods`/ancestor-walk (via `hostClassBytes`, `ClassMemberTable.finalInstanceMethods`), not an ArrayDeque-name-specific patch. `DerivedStdlibSelfConsistencyTest.xml` on disk: 3/3 tests, 0 failures/errors, timestamp `2026-10-20T20:32:17.061Z`, including the whole-jar load scan (1251/1251 derived classes load, 994/994 real stdlib control) and the real Scala `ArrayDequeThroughSupertype` consumer asserting `"3:zac"`. |
| 3 | The real-library proof tests that worked around this bug locally (koin-core) no longer need the workaround, and still pass | VERIFIED | `KoinCoreRealLibraryConsumerProofTest.kt` and `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` both call `ConsumerJarOracle.compileAgainst`/`ConsumerJarOracle.run` directly; grep confirms zero `runReal`/`runProbe`/`protectionDomain` remaining in either file. Commit `b18cb422` exists in git history. GATE-EVIDENCE before/after tables show identical PASSED outcomes for all 10 test methods across both files. |
| 4 | A fresh, cache-cleared re-run of the affected suite shows zero remaining `ConsumerJarOracle`-shadowing or `ArrayDeque`/`AbstractMutableList` inconsistency anywhere in the suite | VERIFIED | Independently re-ran: `grep -rlE "IncompatibleClassChangeError|overrides final method"` across all six modules' `build/test-results` → 0 matches (exit 1). `grep -rln "Unit::class.java.protectionDomain" kettle-testkit/src` → 0 matches (exit 1; the 3 remaining `.protectionDomain` hits in `ArrowConsumerProofTest.kt`/`AllLibrariesCollisionTest.kt`/`CoroutinesDatetimeCollisionTest.kt` resolve `kettle-runtime`'s own jar via `Class.forName("dev.kettle.runtime.FutureContinuation")`, not the stdlib-shadowing pattern — explicitly out-of-scope per 94-01-PLAN's own scope guard). |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` | deterministic real-stdlib resolution via `java.class.path` | VERIFIED | `kotlinStdlibJar` lazy val filters `java.class.path` entries by filename regex, `.distinct()`, `.singleOrNull()` with a descriptive `error()`. No `protectionDomain` anywhere in file. Wired: `run()` and `assertRoundTripsAgainst()` both consume it. |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ConsumerJarOracleKotlinStdlibJarTest.kt` | sha256-identity regression test | VERIFIED | `class ConsumerJarOracleKotlinStdlibJarTest` exists, asserts sha256 match to the real jar and sha256 mismatch to `kotlin-stdlib-derived.jar`. XML on disk: 2/2 pass. |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt` | ancestor-final-aware accessor synthesis | VERIFIED | Contains `hostClassBytes` parameter, `inheritedFinalMethods()` superclass-chain walk (bounded `MAX_SUPERCLASS_CHAIN_HOPS`), filters both accessors and setters (`_$eq`) by exact name+descriptor match against the ancestor's final set. |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassMemberTable.kt` | `finalInstanceMethods` set | VERIFIED | `finalInstanceMethods: Set<String>` field populated during class read, returned from `ClassMemberTable.read()`. |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedStdlibSelfConsistencyTest.kt` | whole-jar load scan + ArrayDeque-through-supertype Scala consumer proof | VERIFIED | `class DerivedStdlibSelfConsistencyTest` with 3 tests: derived-jar load scan, real-stdlib control load scan, and the real Scala `AbstractMutableList`-typed `ArrayDeque` mutation proof. XML on disk: 3/3 pass. |
| `.planning/phases/94.../94-GATE-EVIDENCE.md` | SC1-SC4 re-confirmation, fresh-run counts, failure attribution, PHASE94-GATE verdict | VERIFIED | Contains `PHASE94-GATE: PASS`; all cited JUnit XML counts (342/738/40/640/84/15 tests; 0/0/0/0/3/0 failures) independently reproduced from the on-disk XML files, byte-for-byte. |
| `.planning/REQUIREMENTS.md` | both requirements ticked | VERIFIED | `[x] **TESTINFRA-01**`, `[x] **STDLIB-01**`, traceability table both rows `Complete`. |
| `.planning/phases/94.../94-VALIDATION.md` | finalized validation record | VERIFIED | `status: complete`, `nyquist_compliant: true` in frontmatter. |
| `docs/FEATURE_PARITY.md` | Known-gap removed, fix disclosed | VERIFIED | New row under "Engine fidelity and interop fixes" for the ancestor-final-aware accessor backing fix; git history (`git log -p`) confirms the old `kotlinStdlibJar mis-resolution`/`ArrayDeque` Known-gap bullet was removed in the same commit. No new adjacent gap needed disclosure (94-02 Task 3 generality probe measured zero additional failures). |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `ConsumerJarOracle.run`/`assertRoundTripsAgainst` | `ConsumerJarOracle.kotlinStdlibJar` | `listOf(outDir, derived.derivedJar, kotlinStdlibJar) + derived.extraRuntimeJars` | WIRED | Confirmed in source: `run()` builds exactly this classpath list. |
| 18 kettle-testkit consumer proof tests | `ConsumerJarOracle.kotlinStdlibJar` | `private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar` | WIRED | 21 files under `kettle-testkit/src/test` reference `ConsumerJarOracle.kotlinStdlibJar` (18 original migrated consumer tests + `ConsumerJarOracleKotlinStdlibJarTest.kt` + `DerivedStdlibSelfConsistencyTest.kt` + `VarargFixtureTest.kt`). Zero remaining `Unit::class.java.protectionDomain` shadowing lookups anywhere in the module. |
| `RuntimeBackingPass.kt` PLAIN_ACCESSORS branch | `PlainAccessorRuntimeBacking.apply(spec, bytes, hostClassBytes)` | the same `rootDir.resolve("$host.class")` reader closure CASE_CLASS/MODULE_FACADE pass | WIRED | Confirmed: the PLAIN_ACCESSORS branch in `RuntimeBackingPass.kt` passes an identical `{ host -> rootDir.resolve("$host.class").takeIf(Files::exists)?.let(Files::readAllBytes) }` closure. |
| `kettle-runtime :deriveStdlibJar` | `kettle-testkit DerivedStdlibSelfConsistencyTest` | `kotlin-stdlib-derived.jar` on test classpath, located by exact filename | WIRED | Test locates the jar via `java.class.path` filtered to `kotlin-stdlib-derived.jar`, matching the pattern. |
| `KoinCoreRealLibraryConsumerProofTest`/`KotlinxSerializationJsonRealLibraryConsumerProofTest` execution | `ConsumerJarOracle.run(...)` | direct call replacing the local helper | WIRED | Both files now call `ConsumerJarOracle.compileAgainst`/`ConsumerJarOracle.run` directly; no local `runReal`/`runProbe` helper remains. |
| REQUIREMENTS.md ticks | 94-GATE-EVIDENCE.md PHASE94-GATE verdict | ticks conditioned on PHASE94-GATE reading PASS | WIRED | `PHASE94-GATE: PASS` present, REQUIREMENTS.md both rows ticked `[x]`/`Complete`. |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| TESTINFRA-01 | 94-01 (owned), 94-03 (ticked) | `ConsumerJarOracle.kotlinStdlibJar` resolves the real stdlib jar, classpath-order-independent | SATISFIED | Filename-shape resolution in source; sha256-identity regression test passing on disk; REQUIREMENTS.md `[x]`/Complete. |
| STDLIB-01 | 94-02 (owned), 94-03 (ticked) | Derived-stdlib `ArrayDeque`/`AbstractMutableList` pair internally consistent | SATISFIED | Generic ancestor-final-aware accessor-skip fix in `PlainAccessorRuntimeBacking.kt`; whole-jar load scan 1251/1251 clean; real Scala consumer proof passing; REQUIREMENTS.md `[x]`/Complete. |

No orphaned requirements found — `.planning/REQUIREMENTS.md`'s traceability table only maps TESTINFRA-01 and STDLIB-01 to Phase 94, both present in plan frontmatter (94-03's `requirements: [TESTINFRA-01, STDLIB-01]`).

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|---|---|---|---|---|
| — | — | none found | — | `grep -nE "TODO|FIXME|XXX|HACK|PLACEHOLDER|not implemented"` over all four production files modified this phase returned zero matches. |

### Human Verification Required

None. All four ROADMAP success criteria are mechanically verifiable from source code, JUnit XML on disk, git
history, and documentation diffs, and were independently re-checked rather than taken from SUMMARY.md
claims.

### Gaps Summary

No gaps found. Independent re-verification (not trusting SUMMARY.md claims) confirmed:
- `ConsumerJarOracle.kt` has zero `protectionDomain` references and a filename-shape resolution strategy.
- `PlainAccessorRuntimeBacking.kt` has a genuinely general (not ArrayDeque-named) ancestor-final-method walk,
  reusing `RuntimeBackingPass`'s `hostClassBytes` reader, with both positive (two-hop ancestor) and negative
  (non-final ancestor, private-final ancestor) test coverage in `RuntimeBackingPassTest.kt`.
- All JUnit XML counts cited in `94-GATE-EVIDENCE.md` were independently recomputed from the actual XML files
  on disk and matched exactly (342/738/40/640/84/15 tests across six modules; 3 failures total, all three
  reproduced in the attribution table and independently confirmed to be the pre-existing
  `KettleKmpGroundTruthDualTargetTest`/`MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest` cluster,
  not regressions).
- `docs/FEATURE_PARITY.md`'s edit landed: the old Known-gap bullet was removed and a new "Engine fidelity and
  interop fixes" row added, confirmed via `git log -p`.
- REQUIREMENTS.md, ROADMAP.md (checkbox, plan checkboxes, Progress row), and STATE.md are all consistent and
  hand-edited as the closing plan's scope guard required.
- Commit `b18cb422` (workaround removal) and the three plan-summary commits all exist in git history.

---

_Verified: 2026-10-21_
_Verifier: Claude (gsd-verifier)_
