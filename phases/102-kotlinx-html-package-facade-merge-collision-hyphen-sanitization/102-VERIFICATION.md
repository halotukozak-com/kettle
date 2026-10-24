---
phase: 102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization
verified: 2026-10-24T06:15:00Z
status: passed
score: 4/4 must-haves verified
---

# Phase 102: kotlinx-html — Package-Facade Merge Collision & Hyphen Sanitization Verification Report

**Phase Goal:** `kotlinx-html`'s own canonical receiver-lambda tag-builder DSL is reachable from Scala for its
two in-scope disclosed causes — the duplicate-toplevel-definition merge refusal, and the hyphenated-source-file
package-object name mismatch — without touching the already-tracked, explicitly out-of-scope `html`
default-argument-overload collision (`FIDELITY-01`).

**Verified:** 2026-10-24T06:15:00Z
**Status:** passed
**Re-verification:** No — initial verification (no prior VERIFICATION.md existed; this was a retroactive gap
discovered during milestone audit, since the phase's 4 plans were executed via manual wave orchestration
rather than `/gsd:execute-phase`)

This verification independently re-ran the relevant automated checks against the current codebase (not just
the plans' own SUMMARYs) and confirms the claimed state on disk and in a fresh, cache-cleared, real-JVM test
run performed during this verification session.

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|---|---|---|
| 1 | SC1: Referencing the duplicated tag names (`body`/`div`/`p`) against the real `kotlinx-html-jvm:0.12.0` jar no longer triggers dotty's TASTY-unpickler toplevel-merge refusal | ✓ VERIFIED | Fresh, cache-cleared `ConsumerFixtureFactoryTest` run (this session): `tests="91" failures="0" errors="0"`; zero `Toplevel definition (body|div|p)` text anywhere in the system-out; `kotlinx-html-nested-chain-generic-body-root` passes with measured value `true\|true\|true` |
| 2 | SC2: The derived package-object backing class for a hyphenated source file (`gen-consumer-tags.kt`) is sanitized like kotlinc (hyphen→underscore), eliminating the `NoClassDefFoundError` | ✓ VERIFIED | `KFileDecl.facadeBaseName` (`kettle-model/.../KotlinDecls.kt:532-538`) contains `.replace('-', '_')`; fresh `KotlinDeclsTest` run: `tests="49" failures="0" errors="0"`; fresh `KotlinxHtmlRealLibraryConsumerProofTest` run: `tests="2" failures="0" errors="0"` confirms zero hyphenated `kotlinx/html` `.tasty` entries and `Gen_consumer_tags$package$.class` present; `kotlinx-html-hyphenated-facade-string-overload` fixture passes with real rendered value |
| 3 | SC3 (corrected premise): the underlying `body`/`div`/`p` resolution mechanism is proven end-to-end via the actually-measured call shape (single combined argument list), not the originally-named unreachable curried literal | ✓ VERIFIED | `kotlinx-html-nested-chain-generic-body-root` fixture (measured `true\|true\|true`) passes fresh in this session; ROADMAP.md Phase 102 section and `102-GATE-EVIDENCE.md` both carry the dated (2026-10-24) premise correction naming the real call shape; `kotlinx-html-nested-body-toplevel-collision` stays correctly re-pinned as a tripwire on the distinct, disclosed call-shape mechanism (not reopening SC1) |
| 4 | SC4: The out-of-scope `html` default-argument-overload collision (`FIDELITY-01`) is confirmed still present and unchanged | ✓ VERIFIED | `git diff --stat ebff1d58..HEAD -- kettle-testkit/.../kotlinx-html-block-overload-gap` is empty (re-run this session); fixture still passes as `expect=compile-error` on `Required: String`; `KotlinxHtmlRealLibraryConsumerProofTest`'s `assertEquals(2, htmlDefaultCollisions.size)` FIDELITY-01 guard is green in this session's fresh run |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` | `facadeBaseName` sanitizes `-`→`_` | ✓ VERIFIED | Exactly one `.replace('-', '_')` line present, beside the existing `.replace('.', '_')` |
| `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt` | hyphen-sanitization unit assertions | ✓ VERIFIED | Test method present, passes fresh (49/49 module green) |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` | `mergeCrossFileToplevelCollisions` wired into `mapModule` before `relocateCompanionNamedFactories` | ✓ VERIFIED | `val units = relocateCompanionNamedFactories(mergeCrossFileToplevelCollisions(perFile))` present; function body matches the plan's algorithm (host selection by `simpleName` sort, owner backfill before move, property/function split refusal, duplicate-erasure drop with `MEMBER_NAME_COLLISION`) |
| `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` | 10 RED-first contract tests | ✓ VERIFIED | 10 `@Test` methods present, all pass fresh this session (`tests="10" failures="0" errors="0"`) |
| `kettle-testkit/.../consumerFixtures/kotlinx-html-*` (8 folders) | real-jar proof fixtures | ✓ VERIFIED | All 8 folders present (`block-overload-gap`, `defaults-probe-boolean-args`, `div-toplevel-collision`, `generic-receiver-omitted-default-gap`, `hyphenated-facade-string-overload`, `nested-body-toplevel-collision`, `nested-chain-generic-body-root`, `tagconsumer-interface-members`); all pass in this session's fresh `ConsumerFixtureFactoryTest` run (91/91) |
| `kettle-testkit/.../KotlinxHtmlRealLibraryConsumerProofTest.kt` | whole-jar gate for sanitized names, co-location, FIDELITY-01 guard | ✓ VERIFIED | Contains `Gen_consumer_tags` (≥3x), `tracked as FIDELITY-01`, `assertEquals(2`; 2/2 green fresh this session |
| `.planning/phases/102-.../102-GATE-EVIDENCE.md` | SC1-4, module runs, cross-library check, 5 Scope Decisions, verdict | ✓ VERIFIED | Present, 11 `## ` sections, ends `PHASE102-GATE: PASS` |
| `.planning/REQUIREMENTS.md` | HTMLDSL-01/02 ticked | ✓ VERIFIED | `[x] **HTMLDSL-01**`, `[x] **HTMLDSL-02**`, traceability rows both `Complete`, footer dated |
| `.planning/ROADMAP.md` | Phase 102 complete, SC3 premise correction | ✓ VERIFIED | `[x] **Phase 102:`, `4/4 Complete` progress row, dated premise correction present in SC3 text |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `KFileDecl.facadeBaseName` | `Scala3ObjectDef.simpleName` / `RuntimeBackingSpec` MODULE_FACADE name | single getter | ✓ WIRED | One source of truth; no other site independently re-derives the facade name (confirmed by 102-01's own measurement and unchanged since) |
| `KotlinToScala3Mapper.mapModule` | `mergeCrossFileToplevelCollisions` | `relocateCompanionNamedFactories(mergeCrossFileToplevelCollisions(perFile))` | ✓ WIRED | Exact wiring confirmed present in source |
| `REQUIREMENTS.md` HTMLDSL-01/02 ticks | `102-GATE-EVIDENCE.md` verdict | ticks conditioned on verdict line | ✓ WIRED | Gate evidence reads `PHASE102-GATE: PASS`; ticks exist only after that line |
| `KotlinxHtmlRealLibraryConsumerProofTest` FIDELITY-01 guard | `d.mapperUnsupported` html entries | count == 2 | ✓ WIRED | Confirmed green in this session's fresh run |
| `consumerFixtures/kotlinx-html-nested-chain-generic-body-root` | `Gen_consumer_tags$package.tasty` (merged host) | derive + `-Werror` compile + real-JVM run | ✓ WIRED | Confirmed passing fresh, measured value `true\|true\|true` |
| `consumerFixtures/kotlinx-html-block-overload-gap/expected.check` | FIDELITY-01 scope guard | unchanged folder, still red-as-expected | ✓ WIRED | `git diff` empty since pre-phase base; still passes as a pinned `compile-error` tripwire |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| HTMLDSL-01 | 102-02 (model fix), 102-03 (real-jar proof), 102-04 (gate/tick) | Cross-file toplevel-definition merge collision fixed via `mergeCrossFileToplevelCollisions` | ✓ SATISFIED | Fix present in source, 10/10 contract tests green, real-jar proof fixture green, REQUIREMENTS.md ticked with an accurate delivery description |
| HTMLDSL-02 | 102-01 (model fix), 102-04 (gate/tick) | Hyphen sanitization in `KFileDecl.facadeBaseName` | ✓ SATISFIED | Fix present in source, unit test green, real-jar proof fixture green, REQUIREMENTS.md ticked with an accurate delivery description |

No orphaned requirements: `grep -n "Phase 102" .planning/REQUIREMENTS.md` returns exactly HTMLDSL-01 and
HTMLDSL-02's traceability rows plus the dated footer — both match the two requirement IDs declared across the
phase's 4 plans' frontmatter (`102-01: [HTMLDSL-02]`, `102-02: [HTMLDSL-01]`, `102-03: [HTMLDSL-01]`,
`102-04: [HTMLDSL-01, HTMLDSL-02]`).

### Anti-Patterns Found

None found. No TODO/FIXME/placeholder markers, no empty stub implementations, and no console-log-only
implementations in any of the phase's modified production files (`KotlinDecls.kt`, `KotlinToScala3Mapper.kt`).
The fix is a genuine one-line sanitization plus a genuine ~150-line model-level merge pass, both backed by
RED-first contract tests and real-JVM proof, not placeholder code.

### Independent Re-verification Performed This Session

Beyond reading the plans/SUMMARYs, this verification independently re-ran, fresh and cache-cleared, against
the current codebase (not trusting the SUMMARYs' own prior runs):

- `./gradlew :kettle-model:test --tests "*KotlinDeclsTest*"` → `tests="49" failures="0" errors="0"`
- `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*"` → `tests="10" failures="0" errors="0"`
- `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --tests "*KotlinxHtmlRealLibraryConsumerProofTest*"` → `BUILD SUCCESSFUL`, `ConsumerFixtureFactoryTest tests="91" failures="0" errors="0"`, `KotlinxHtmlRealLibraryConsumerProofTest tests="2" failures="0" errors="0"`, all 8 `kotlinx-html-*` fixture testcases present with no `<failure` entries, including the FIDELITY-01 guard fixture passing on its pinned `Required: String` text
- Confirmed `KFileDecl.facadeBaseName` and `mergeCrossFileToplevelCollisions` exist in source exactly as claimed, with the wiring line `relocateCompanionNamedFactories(mergeCrossFileToplevelCollisions(perFile))` present
- Confirmed `git diff --stat ebff1d58..HEAD -- .../kotlinx-html-block-overload-gap` is empty (FIDELITY-01 guard byte-for-byte unchanged)
- Confirmed `ARROW-COVERAGE-BASELINE.md`'s `emittedTastyCount: 34` is still unchanged on disk, matching the phase's own disclosed-not-fixed decision
- Confirmed the `kettle-toplevel-name-collisions` skill already correctly describes the fix (not stale), matching 102-04's own claim
- Confirmed `docs/FEATURE_PARITY.md`'s committed HEAD content matches the claimed disclosure text, the owner's unrelated reformat is still unstaged (`git status --short` shows ` M`), and the diff size (`git diff --numstat 79b4c56f 58ac4426`, 21+33=54 lines) is under the plan's own <60-line acceptance bound
- Confirmed REQUIREMENTS.md/ROADMAP.md/STATE.md bookkeeping ticks and the SC3 dated premise correction are present and accurate

No discrepancy was found between what the SUMMARYs claimed and what is actually on disk / actually passes.

### Human Verification Required

None. All four success criteria and both requirements are verifiable programmatically via real-JVM consumer
fixtures and unit/contract tests, which this verification re-ran fresh.

### Gaps Summary

No gaps. All four observable truths (mapped 1:1 from the ROADMAP's own Success Criteria) are verified, all
required artifacts exist and are substantively wired, both requirement IDs (HTMLDSL-01, HTMLDSL-02) are
satisfied and correctly ticked, and no orphaned requirements exist. The phase's own closing plan (102-04)
already performed a thorough fresh 7-module gate with failure attribution and cross-library disclosure
(`102-GATE-EVIDENCE.md`, `PHASE102-GATE: PASS`); this verification independently re-confirmed the
kotlinx-html-specific portion of that evidence against the current codebase state and found it accurate. The
one pre-existing, already-disclosed, non-regressive `kettle-compiler-plugin` ratchet-staleness failure
(`ArrowModuleCompileSmokeTest`, baseline 34 vs. measured 33) remains open and correctly disclosed, not a gate
blocker — `ARROW-COVERAGE-BASELINE.md` is intentionally left untouched by this phase (owned elsewhere) and was
confirmed still reading 34 on disk.

---

*Verified: 2026-10-24T06:15:00Z*
*Verifier: Claude (gsd-verifier)*
