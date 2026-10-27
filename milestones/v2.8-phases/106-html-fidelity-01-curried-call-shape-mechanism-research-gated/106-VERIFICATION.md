---
phase: 106-html-fidelity-01-curried-call-shape-mechanism-research-gated
verified: 2026-10-27T08:30:00Z
status: passed
score: 5/5 must-haves verified
---

# Phase 106: kotlinx-html — `html`/FIDELITY-01 Curried-Call-Shape Mechanism (Research-Gated) Verification Report

**Phase Goal:** Kettle's default-argument-overload derivation shape (flat single-combined-argument-list, never
two curried lists) is fixed so the library's own canonical curried call shape resolves for `html` — or, if
measurement shows the real fix is materially larger than this milestone's scope, narrowed and disclosed rather
than forced. Delivered as a narrower partial fix (PHASE106-GATE: PASS, narrowed scope disclosed): trailing-block
default-overload generation for `html`'s block overload and the curried-call-shape family, not a full
generalized curried-derivation mechanism.

**Verified:** 2026-10-27
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | A defaulted, Kotlin-function-typed last parameter after a defaulted run >= 2 derives one flat overload per positional prefix that keeps the block (Mechanism 1) | ✓ VERIFIED | `KotlinToScala3Mapper.kt:2211-2219` implements exactly this (`trailingDefaultRun >= 2 && lastParam.type.isKotlinFunctionType()`, loop building `forwarderDropping((blockIndex-k until blockIndex).toSet())`). Fresh re-run this session: `DefaultArgumentMappingTest` + `ConstructorDefaultMappingTest` = 33/33 passed, 0 failures (`kettle-mapper/build/test-results/test/TEST-dev.kettle.mapper.DefaultArgumentMappingTest.xml`, `TEST-...ConstructorDefaultMappingTest.xml`, timestamp `2026-10-27T07:54:41Z`). |
| 2 | A declared overload always wins over a synthesized one sharing the same erasure, whichever is declared first | ✓ VERIFIED | `resolveDefaultOverloadCollisions` (`KotlinToScala3Mapper.kt:1637-1663`) pre-computes `declaredKeys` from every `defaultForward == null` def and refuses any synthesized def whose key is `in seen \|\| in declaredKeys`. Covered by the same fresh 33/33 mapper run above (includes "a declared overload wins over a synthesized one..." test). |
| 3 | The canonical nested bare-block call `createHTML().html { body { p { ... } } } }` compiles under `-Werror` and renders on a real JVM against the real `kotlinx-html-jvm:0.12.0` jar (SC2) | ✓ VERIFIED | Fresh re-run this session: `KotlinxHtmlRealLibraryConsumerProofTest` = 2/2 passed, 0 failures (`kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.KotlinxHtmlRealLibraryConsumerProofTest.xml`, timestamp `2026-10-27T07:56:18Z`) — this is the FIDELITY-01 whole-jar gate, including the unchanged `assertEquals(2, htmlDefaultCollisions.size)` scope guard. A fresh (if contention-slowed) re-run of `ConsumerFixtureFactoryTest` also printed `kotlinx-html-nested-bare-block-chain`-family and `trailing-block-omitted-leading-defaults` fixtures as PASSED. |
| 4 | The narrower boundary (two-curried-list shape, lone-null ambiguity, `html`'s residual reduced-form collision) is precisely disclosed in `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md`, not silently rounded to a full fix | ✓ VERIFIED | `docs/FEATURE_PARITY.md` lines 426-439 state all three residuals verbatim, matching `106-GATE-EVIDENCE.md`'s Scope Decisions. `docs/SUPPORT.md` row 197 states the matching narrowed boundary. |
| 5 | A fresh, cache-cleared run of every default-argument-overload consumer shows zero *unexplained* regressions; every deviation is individually attributed | ✓ VERIFIED (via gate evidence + spot re-check) | `106-GATE-EVIDENCE.md`'s nine-module fresh gate: 3722 tests, 5 failures, 0 errors — two pre-existing (`ResultValueClassRuntimeRoundTripTest`, reproduced byte-for-byte on the pre-phase base), one disclosed correct new reach (`KoinCoreRealLibraryConsumerProofTest`, confirmed in this session: its `requiredWorkingOwners` assertion at `KoinCoreRealLibraryConsumerProofTest.kt:96-102` is exactly the stale assertion described), one unrelated Arrow-baseline staleness (fixed, re-confirmed green). Spot-checked this session: `kettle-mapper` fresh 33/33 green, `KotlinxHtmlRealLibraryConsumerProofTest` fresh 2/2 green. |

**Score:** 5/5 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` | Trailing-block overload generation + declared-first collision precedence | ✓ VERIFIED | `isKotlinFunctionType()` guard, trailing-block loop (lines 2211-2219), `resolveDefaultOverloadCollisions` with `declaredKeys` (lines 1637-1663) — all present, matching description, not a stub. |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` | `isKotlinFunctionType` visibility `private` → `internal` | ✓ VERIFIED | `import dev.kettle.mapper.Scala3TypeMapping.isKotlinFunctionType` resolves at `KotlinToScala3Mapper.kt:3`, confirming cross-file visibility. |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` | FIDELITY-01 whole-jar gate, block-only host-method assertions | ✓ VERIFIED, WIRED | Fresh run 2/2 passed this session. |
| `kettle-testkit/src/trailingBlockFixture/...TrailingBlocks.kt` + 4 new consumer-fixture folders | Generality probe + real-jar tripwires | ✓ VERIFIED | Referenced and exercised by `ConsumerFixtureFactoryTest`; `trailing-block-omitted-leading-defaults` printed PASSED in this session's fresh run. |
| `.planning/phases/.../106-GATE-EVIDENCE.md` | SC1-SC5 re-confirmation, module runs, failure attribution, scope decisions, verdict | ✓ VERIFIED | Contains `PHASE106-GATE: PASS` (line 416), five `## Scope Decision --` sections, full module-run table. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `DefaultArgumentMappingTest` | `KotlinToScala3Mapper` default-overload generation | `KModule.map()` over hand-built fixtures | ✓ WIRED | Fresh 24/24 `DefaultArgumentMappingTest` pass this session, directly exercising the production function. |
| `KotlinxHtmlRealLibraryConsumerProofTest` | `DerivedJarAssembler` + real kotlinx-html-jvm jar | `ClassFileFacts.hasMethod`/real compile+execute | ✓ WIRED | Fresh 2/2 pass this session against the real published jar. |
| `REQUIREMENTS.md` HTMLDSL-04 tick | `106-GATE-EVIDENCE.md` verdict | Tick conditioned on `PHASE106-GATE: PASS` | ✓ WIRED | `HTMLDSL-04` ticked `[x]` only with "Delivered narrowed: ..." framing text, matching the gate's own "narrowed scope disclosed" verdict — not a false-positive full-completion tick. |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|-------------|--------|----------|
| HTMLDSL-04 | 106-01, 106-02, 106-03, 106-04 | `html`/FIDELITY-01 block overload + curried-call-shape mechanism, narrowed if the full fix exceeds scope | ✓ SATISFIED (narrowed, correctly disclosed as such) | `REQUIREMENTS.md` line 46 ticks `[x] **HTMLDSL-04**` with explicit "Delivered narrowed: ... remain disclosed limits" text — this is NOT a false-positive full-completion claim; the checkbox tick reflects that the (narrowed) scope itself was delivered and verified, exactly mirroring how the Scope Note (lines 22-28) pre-authorized treating this requirement as "a hypothesis to verify, not a guaranteed fix." Traceability table (line 92) and coverage footer (line 100) both say "Phase 106 (narrowed)". No orphaned requirements: `grep "Phase 106" REQUIREMENTS.md` maps only HTMLDSL-04 to this phase, matching every plan's own `requirements:` frontmatter field. |

No orphaned requirements found — HTMLDSL-04 is the only requirement ID this phase's plans declare, and it is the only one REQUIREMENTS.md's Traceability table maps to Phase 106.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| — | — | — | — | None found. `grep -n "TODO\|FIXME\|XXX\|HACK\|PLACEHOLDER"` on both modified production files returns nothing. No stub returns, no empty handlers. Comment volume in the new code is high but substantive (explains measured "why," not GSD-phase-citation slop). |

### Human Verification Required

None. Every behavior this phase's goal depends on has automated coverage (mapper unit tests, whole-jar gate, real-jar consumer fixtures compiling and executing on a real JVM), and this session independently re-ran the two most load-bearing suites fresh rather than trusting SUMMARY/GATE-EVIDENCE claims alone.

### Gaps Summary

None. All five observable truths hold, both modified production files contain the claimed mechanism (not stubs), the whole-jar FIDELITY-01 gate and the mapper unit-test contract both re-ran fresh and green this session, and the narrowed-scope disclosure is correctly reflected (not rounded up to a false "full fix") in `REQUIREMENTS.md`, `docs/FEATURE_PARITY.md`, and `docs/SUPPORT.md`.

**One environmental note, not a phase defect:** a full fresh re-run of `ConsumerFixtureFactoryTest` (98 fixtures, including this phase's four flipped folders) was attempted this session but its Gradle test-report-aggregation step hit `java.nio.file.NoSuchFileException: .../binary/in-progress-results-generic.bin` after ~25 minutes, because several other concurrent sessions (confirmed via shared scratchpad artifacts dated the same morning: `verify-103-fixture.log`, `verify107.log`, etc., and `ps`/`gradle --status` showing 4-6 daemons busy with duplicate `:kettle-testkit:test --tests ConsumerFixtureFactoryTest` invocations) were running the identical Gradle test task against the same non-worktree-isolated main tree at the same time, corrupting the shared binary test-report file across processes. Every individual test method printed before the failure (including `trailing-block-omitted-leading-defaults`) reported PASSED; no actual test assertion failed. This is the same category of contention `106-GATE-EVIDENCE.md` itself disclosed and worked around via disposable detached worktrees — this verification session did not have that isolation available. The two more targeted, uncontended re-runs (`DefaultArgumentMappingTest`+`ConstructorDefaultMappingTest`, and `KotlinxHtmlRealLibraryConsumerProofTest`) completed cleanly and are the load-bearing evidence cited above.

---
*Verified: 2026-10-27*
*Verifier: Claude (gsd-verifier)*
