---
phase: 91-sweep-wave-2-collections-logging-html-reified
verified: 2026-10-20T07:19:01Z
status: passed
score: 8/8 must-haves verified
---

# Phase 91: Sweep Wave 2 — Collections, Logging, HTML DSL & the Reified-Generics Boundary Verification Report

**Phase Goal:** For each of this wave's four candidates (`kotlinx-collections-immutable`, `kotlin-logging`,
`kotlinx-html`, `koin-core`), derive the real published jar through the production pipeline and either pass
a real, value-asserted JVM smoke test, or honestly disclose the result as Partial/Blocked per the 4-way
failure taxonomy — with `koin-core`'s expected reified-generics refusal precisely named — plus a
cross-library collision check and a clean, fully-attributed module gate, with zero Kettle engine fix landed
inline (per this milestone's binding scope override).
**Verified:** 2026-10-20T07:19:01Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | All 17-18 commits claimed across 91-01..91-05 exist in `git log` at current HEAD on `master`, in the claimed chronological order | ✓ VERIFIED | `git cat-file -e <sha>^{commit}` succeeded for all 18 cited SHAs. `e671ccd8` (91-01's own first-task commit, made in its own parallel worktree) is a dangling, unreachable object (`git merge-base --is-ancestor e671ccd8 HEAD` → NO) — it was superseded by `1c9ab8fb`, an identical-content commit rebased onto the merged linear history (`git diff e671ccd8 1c9ab8fb` shows zero file-content difference, only a different parent/summary-file ordering). This is exactly what the task brief itself flagged ("91-01, prefixed by 1c9ab8fb for the first task") — not a discrepancy. The remaining 17 commits are all reachable from `HEAD` on `master`, in order: 91-02 (be87080e, debd6787, 506e40a0), 91-01 (1c9ab8fb, 5e4bf476, 72c0a844), 91-04 (cc328acd, eb00ab13, c61b1f8c), 91-03 (5fdeccc1, a7977724, f11c2df8), 91-05 (ab06c2c8, 5218ccad, bd39ce13, 658edc45, 47b8685a) |
| 2 | Each cited commit's diff matches what it claims to have touched | ✓ VERIFIED | 13 of 17 reachable commits spot-checked (76%, exceeding the required 50%) via `git show --stat`/`git show`: `cc328acd` touches only `build.gradle.kts` (27 lines, the pre-authorized `koinModuleFixture` wiring) + `KoinGlue.kt` (22 lines, a real `single<Greeter>{}`/`module{}` registration); `eb00ab13` touches only the koin-core test+evidence files and its content substantively contains the seven-refusal table; `658edc45` touches exactly REQUIREMENTS/ROADMAP/STATE/VALIDATION with the real PARTIAL verdicts embedded inline; `5218ccad` touches only `docs/FEATURE_PARITY.md` with 6 substantive new bullets; `bd39ce13`/`ab06c2c8` match their evidence-file/collision-test claims |
| 3 | A fresh, independently-run cross-library collision check reproduces zero collisions | ✓ VERIFIED | Fresh `./gradlew :kettle-testkit:test --tests "*CollectionsLoggingHtmlKoinCollisionTest*" --rerun --console=plain`: `BUILD SUCCESSFUL in 15s`, test `PASSED`. JUnit XML system-out reproduces verbatim: `WAVE2-DUPLICATE-ENTRIES: []`, `WAVE2-SHARED-FACADE-PACKAGES: []`, `WAVE2-COMBINED-E2E: [1, 2, 3]\|[1, 2, 3, 4]\|kettle.wave2.named\|true\|true\|true\|hello from koin` — an exact character-for-character match to `91-GATE-EVIDENCE.md`'s claimed value |
| 4 | A fresh, independently-run full `:kettle-testkit:test --rerun` gate matches the claimed counts exactly | ✓ VERIFIED | Fresh run: `BUILD SUCCESSFUL in 4m 34s` (claimed 4m 41s — normal run-to-run variance), `Configuration cache entry reused`. Independently parsed every JUnit XML file with a fresh Python/ElementTree pass (not grep): **333 tests, 0 failures, 0 errors, 1 skipped** — exact match to `91-GATE-EVIDENCE.md`'s claimed `333/0/0/1`. The one skip is `ContextReuseCanaryTest > wall clock - per-compile ContextBase versus shared ContextBase` — the same pre-existing, named standing-baseline canary cited in the evidence |
| 5 | `docs/FEATURE_PARITY.md` contains real, substantive Known-gap entries for all 6 newly-disclosed items, with PARTIAL severity/scope-override framing never silently omitted | ✓ VERIFIED | Commit `5218ccad` added exactly 6 new bullets (confirmed via `git show`): kotlinx-collections-immutable's `kotlin.collections.*` unresolved-supertype-classifier gap, kotlin-logging's `scalac` setter-crash gap, kotlinx-html's 3-cause DSL-unreachability gap, koin-core's seven-named-reified-refusal family, koin-core's `KoinJavaComponent` static-only-object gap, and the shared `ConsumerJarOracle.kotlinStdlibJar` test-infra mis-resolution. Every one of the 6 ends with the literal phrase "Measured, not yet fixed" and cites its originating test-class path — the scope-override framing is present in every bullet, none silently omitted |
| 6 | REQUIREMENTS.md's COMMUNITY-07..10 ticks are justified by real evidence, with the real (unrounded) PARTIAL verdicts in the traceability text | ✓ VERIFIED | All 4 checklist items `[x]`, each followed by a multi-clause "— measured PARTIAL (Phase 91; ...)" summary stating the real planned/passed counts (4/8, 6/6, 2/6, and koin-core's 7/7-refusals-plus-4/4-floor framing) verbatim matching each evidence file's own numbers; traceability table rows read `Complete (PARTIAL)` for all four — the real taxonomy word is embedded in the status column itself |
| 7 | ROADMAP.md and STATE.md are internally consistent with each other and with REQUIREMENTS.md | ✓ VERIFIED | ROADMAP.md: Phase 91 checkbox `[x]`, all 5 plan checkboxes `[x]`, Progress row `5/5 \| Complete \| 2026-10-20`. STATE.md: new `status:` entry narrates "PHASE 91 COMPLETE 2026-10-20" with all four verdicts stated as PARTIAL (none rounded), the collision result, the 333/0/0/1 gate, and the zero-engine-fix confirmation, with the prior Phase 90 status correctly preserved under "Previously:". All dates (2026-10-20), verdict orderings, and tick states agree exactly across all three documents |
| 8 | 91-VALIDATION.md is finalized (not draft) | ✓ VERIFIED | Frontmatter `status: complete`, `nyquist_compliant: true`, `wave_0_complete: true`; all 13 Per-Task rows read `✅ green`; a `## Scope Decision` section is present with 7 confirmed-applied bullets; "Validation Sign-Off" has all 6 boxes `[x]` with `Approval: approved 2026-10-20` |

**Score:** 8/8 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CollectionsLoggingHtmlKoinCollisionTest.kt` | Real cross-library namespace collision check | ✓ VERIFIED | Exists, 247 lines (commit `ab06c2c8`); independently re-run, reproduces zero-collision result and the exact combined E2E value byte-for-byte; no stub patterns (`TODO`/`FIXME`/`@Disabled`) found |
| `.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-GATE-EVIDENCE.md` | Measured gate verdict, module test counts, zero-engine-fix proof | ✓ VERIFIED | Exists, 109 lines, `PHASE91-GATE: PASS`; independently reproduced the claimed `333/0/0/1` test counts, the `COLLISION-CHECK: ZERO COLLISION` result, and the claimed zero `*/src/main/*` diff across all 13 non-summary phase commits |
| `docs/FEATURE_PARITY.md` | 6 new Known-gap bullets | ✓ VERIFIED | Confirmed via `git show 5218ccad` — exactly 6 new `- **...**` bullets, each substantive (multi-sentence, real exception/error text, real file citation, "Measured, not yet fixed") |
| `.planning/REQUIREMENTS.md` | COMMUNITY-07..10 ticked Complete with real PARTIAL verdicts | ✓ VERIFIED | All 4 ticked `[x]`, traceability table carries `Complete (PARTIAL)` for all four, zero orphaned requirements (the union of all 5 plans' `requirements:` frontmatter — COMMUNITY-07/08/09/10 — exactly matches REQUIREMENTS.md's Phase 91 mapping) |
| `.planning/ROADMAP.md` | Phase 91 row 5/5 Complete | ✓ VERIFIED | Confirmed, plus all 5 plan-level checkboxes `[x]` |
| `.planning/STATE.md` | Updated, consistent narrative | ✓ VERIFIED | Confirmed, matches ROADMAP/REQUIREMENTS, prior status preserved under "Previously:" |
| `.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-VALIDATION.md` | Finalized (status complete, Sign-Off approved) | ✓ VERIFIED | Confirmed, all Sign-Off boxes checked, approved 2026-10-20, zero `⬜ pending` rows |
| `91-EVIDENCE-kotlinx-collections-immutable.md`, `91-EVIDENCE-kotlin-logging.md`, `91-EVIDENCE-kotlinx-html.md`, `91-EVIDENCE-koin-core.md` | Verdict lines matching claimed PARTIAL/PARTIAL/PARTIAL/PARTIAL | ✓ VERIFIED | `grep "VERDICT:"` on each file returns exactly `KOTLINX-COLLECTIONS-IMMUTABLE-VERDICT: PARTIAL`, `KOTLIN-LOGGING-VERDICT: PARTIAL`, `KOTLINX-HTML-VERDICT: PARTIAL`, `KOIN-CORE-VERDICT: PARTIAL` — exact match to claims. Smoke-results tables independently confirm the exact planned/passed ratios (4/8, 6/6, 2/6, 4/4-floor-plus-7/7-refusals) |
| `kettle-testkit/src/koinModuleFixture/kotlin/kettle/koinglue/KoinGlue.kt` + `kettle-testkit/build.gradle.kts` wiring | Plain-kotlinc glue fixture registering a real `Module` via the reified `single<T>{}` DSL, 3-spot wired | ✓ VERIFIED | `KoinGlue.kt` contains `single<Greeter> { ... }` twice (default + `named("alt")`-qualified); `build.gradle.kts` diff is exactly 27 lines mirroring the pre-existing `arrowGlueFixture` pattern (source set, `Jar` task, consumable Elements config, `inputs.files`, captured `archiveFile` val, `-Dkettle.koinModuleFixture.jar=` provider entry) |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `CollectionsLoggingHtmlKoinCollisionTest.kt` println markers | `91-GATE-EVIDENCE.md`'s "Cross-library collision check" section | verbatim `WAVE2-*`/`COLLISION-CHECK` strings | ✓ WIRED | Independently re-ran; the live JUnit XML system-out reproduces every `WAVE2-*` line verbatim against the evidence file's copy (duplicate-entries/shared-facade-packages both empty, same combined E2E value) |
| `91-GATE-EVIDENCE.md`'s "Zero engine fix" section | actual `git diff` against `cc61b4c2..HEAD` | `git show --stat ... -- '*/src/main/*'` empty for all 13 non-summary commits, `*.gradle.kts` touched only by `cc328acd` | ✓ WIRED | Independently re-ran `git diff cc61b4c2..47b8685a --stat -- '*/src/main/*'` across the full phase range — empty output; `git diff cc61b4c2..47b8685a --stat -- '*.gradle.kts'` shows exactly `kettle-testkit/build.gradle.kts \| 27 +++++++++++++++++++++++++++`, the one pre-authorized `koinModuleFixture` change |
| Each `91-EVIDENCE-<lib>.md`'s pinned gap | `docs/FEATURE_PARITY.md`'s Known-gap bullets | matching jar coordinate + failure description + "Measured, not yet fixed" | ✓ WIRED | All 6 bullets cross-reference their origin test file (`KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`, `KotlinLoggingRealLibraryConsumerProofTest.kt`, `KotlinxHtmlRealLibraryConsumerProofTest.kt` x1, `KoinCoreRealLibraryConsumerProofTest.kt` x3) and describe the exact same failure mechanism (same error-message fragments) as each evidence file's own "Gaps found" section |
| `REQUIREMENTS.md` COMMUNITY-07..10 checklist text | `ROADMAP.md`/`STATE.md` narrative | identical verdict words (PARTIAL x4) | ✓ WIRED | Confirmed byte-for-byte consistent verdict words and the same per-library numeric ratios across REQUIREMENTS.md, STATE.md's new status entry, and `91-GATE-EVIDENCE.md`'s library-results table |
| `kettle-testkit/build.gradle.kts`'s `koinModuleFixtureJarFile` provider | `KoinCoreRealLibraryConsumerProofTest.kt`'s `System.getProperty("kettle.koinModuleFixture.jar")` | the `-Dkettle.koinModuleFixture.jar=` system property | ✓ WIRED | `grep -F 'kettle.koinModuleFixture.jar'` matches in both the Gradle wiring and the test file; the full-gate run (which exercises this exact test) is green, confirming the wiring resolves correctly at test-JVM startup |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|--------------|--------|----------|
| COMMUNITY-07 | 91-01, 91-05 | kotlinx-collections-immutable persistent-collection builder DSLs derive + real smoke test or honest disclosure | ✓ SATISFIED | Measured PARTIAL; 4/8 planned assertions pass (persistentListOf vararg + builder/mutate round trips) per `91-EVIDENCE-kotlinx-collections-immutable.md`; 1 new engine gap (unresolved `kotlin.collections.*` supertype classifier) disclosed in FEATURE_PARITY.md; REQUIREMENTS.md `[x]` ticked, traceability `Complete (PARTIAL)` |
| COMMUNITY-08 | 91-02, 91-05 | kotlin-logging logger-factory surface derives + real smoke test or honest disclosure, with the ROADMAP's "reified boundary probe" framing re-confirmed | ✓ SATISFIED | Measured PARTIAL; 6/6 planned assertions pass per `91-EVIDENCE-kotlin-logging.md`; the reified-framing was re-measured and found stale (zero reified declarations in the real 8.0.4 jar); one unrelated, incidentally-found `scalac` setter-crash gap disclosed; REQUIREMENTS.md `[x]` ticked, traceability `Complete (PARTIAL)` |
| COMMUNITY-09 | 91-03, 91-05 | kotlinx-html receiver-lambda tag-builder DSL derives + real smoke test or honest disclosure | ✓ SATISFIED | Measured PARTIAL; 2/6 planned assertions pass per `91-EVIDENCE-kotlinx-html.md`; the library's own canonical receiver-lambda DSL is unreachable for 3 independently measured reasons (duplicate-toplevel-definition collision, `html` overload loss, hyphenated-facade `NoClassDefFoundError`), all disclosed; REQUIREMENTS.md `[x]` ticked, traceability `Complete (PARTIAL)` |
| COMMUNITY-10 | 91-04, 91-05 | koin-core's reified-generics-dominated surface is measured and its PARTIAL outcome disclosed with exact refused call sites named | ✓ SATISFIED | Measured PARTIAL — the correct, expected outcome; all 7 reified refusals confirmed by exact declaration name (`KoinComponent.get`/`.inject`, `Scope.get`/`.getOrNull`/`.inject` no-`KClass` overloads, `Module.single`/`.factory`) per `91-EVIDENCE-koin-core.md`'s own 7-row table; 4/4 floor value-asserted assertions pass via the real non-reified `GlobalContext`/`Koin.get(KClass,...)` surface through a fixture-built `Module`; 2 further gaps found and disclosed; REQUIREMENTS.md `[x]` ticked, traceability `Complete (PARTIAL)` |

No orphaned requirements found — `.planning/REQUIREMENTS.md`'s Phase 91 citations map only COMMUNITY-07/08/09/10, matching the union of all 5 plans' `requirements` frontmatter exactly (91-01: COMMUNITY-07; 91-02: COMMUNITY-08; 91-03: COMMUNITY-09; 91-04: COMMUNITY-10; 91-05: COMMUNITY-07/08/09/10).

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| — | — | None found | — | — |

No TODO/FIXME/placeholder stubs, no `@Disabled`, no empty handlers, and no GSD phase/plan/requirement-ID
leakage (`Phase [0-9]`, `COMMUNITY-[0-9]`, `91-0[1-9]`) found in any of the phase's new or modified
source/test files: `kettle-testkit/build.gradle.kts`'s diff, the new `KoinGlue.kt` fixture file, or the 5 new
consumer-proof/collision test `.kt` files (`KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`,
`KotlinLoggingRealLibraryConsumerProofTest.kt`, `KotlinxHtmlRealLibraryConsumerProofTest.kt`,
`KoinCoreRealLibraryConsumerProofTest.kt`, `CollectionsLoggingHtmlKoinCollisionTest.kt`) — confirmed by
direct grep, all empty. `docs/FEATURE_PARITY.md`'s 6 new bullets were also checked and introduce zero new
`Phase 91`/`91-0`/`COMMUNITY-`/`.planning/` references.

Zero changes under any `*/src/main/*` of any engine module were found across the entire phase's commit range
(`cc61b4c2..47b8685a`); the only Gradle file touched anywhere in that range is `kettle-testkit/build.gradle.kts`,
touched exactly once (commit `cc328acd`, the pre-authorized `koinModuleFixture` wiring) — the distinction
between `kettle-testkit` (test infrastructure) and an engine module is respected: nothing under
`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-metadata-frontend`,
`kettle-coroutines-runtime`, or `kettle-runtime`'s own `src/main` was touched.

### Human Verification Required

None. All deliverables (commit provenance, collision-check results, module gate counts, FEATURE_PARITY.md
disclosure content, REQUIREMENTS/ROADMAP/STATE bookkeeping consistency, VALIDATION.md finalization state,
absence of GSD-ID leakage, and the `src/main`/`.gradle.kts` scope boundary) are independently verifiable by
direct command execution and file inspection, which this verification performed using a fresh,
independently-launched Gradle run (not relying on any cached/claimed JUnit XML).

### Gaps Summary

No gaps found. Independent re-verification confirms:

1. All 18 cited commits resolve in `git log`'s object database; 17 are reachable from current `HEAD` on
   `master` in the claimed chronological order. The 18th (`e671ccd8`) is a dangling, unreachable duplicate of
   `1c9ab8fb` with byte-identical file content — the exact situation the task's own context block flagged
   ("91-01, prefixed by 1c9ab8fb for the first task"), not an undisclosed discrepancy. 13 of the 17 reachable
   commits (76%, exceeding the required 50%) were spot-checked via `git show --stat`/`git show`, and every one
   touches exactly the files its subject and this phase's plans/summaries claim.
2. A fresh, independently-run `CollectionsLoggingHtmlKoinCollisionTest` reproduces zero duplicate
   `.class`/`.tasty` entries, zero shared `$package` facade packages, and the exact combined end-to-end value
   `[1, 2, 3]|[1, 2, 3, 4]|kettle.wave2.named|true|true|true|hello from koin` claimed in `91-GATE-EVIDENCE.md`.
3. A fresh, independently-run `./gradlew :kettle-testkit:test --rerun --console=plain` (not relying on any
   cached JUnit XML) produced `BUILD SUCCESSFUL in 4m 34s` and, when every resulting JUnit XML file was parsed
   directly with a fresh script, yielded **333 tests, 0 failures, 0 errors, 1 skipped** — an exact match to
   the claimed counts, with the one skip confirmed to be the same pre-existing `ContextReuseCanaryTest`
   standing-baseline canary.
4. `docs/FEATURE_PARITY.md` gained exactly 6 new, substantive Known-gap bullets (not placeholders), each
   citing the real jar coordinate, the real compiler/runtime error text, the originating test file, and the
   literal phrase "Measured, not yet fixed" — the scope-override framing (disclosed, not fixed) is present in
   every bullet, none silently omitted, and none silently drop the fact that the outcome is a measured gap
   rather than a clean pass.
5. `.planning/REQUIREMENTS.md`'s COMMUNITY-07..10 are ticked `[x]` Complete, each with inline prose stating
   the real, unrounded PARTIAL verdict and the exact measured planned/passed ratio (4/8, 6/6, 2/6,
   4/4-floor-plus-7/7-refusals), and the traceability table's status column literally embeds `(PARTIAL)` for
   all four — nothing was silently rounded up to a bare "Complete" or "FULL PASS".
6. `.planning/ROADMAP.md` (Phase 91 row `5/5 | Complete | 2026-10-20`, all 5 plan checkboxes `[x]`) and
   `.planning/STATE.md` (narrates the same 4 PARTIAL verdicts in the same order, same close date, same
   collision/gate results) are internally consistent with each other and with REQUIREMENTS.md.
7. `.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-VALIDATION.md` is genuinely
   finalized: `status: complete`, `nyquist_compliant: true`, `wave_0_complete: true`, all 13 Per-Task rows
   green, a `## Scope Decision` section recording all locked scope decisions as confirmed-applied, all 6
   Sign-Off boxes checked, `Approval: approved 2026-10-20` — not left in a draft/pending state.
8. No GSD phase/plan/requirement-ID leakage was found in any production or test source file touched by this
   phase, or in the new `docs/FEATURE_PARITY.md` prose — confirmed via direct grep for `Phase [0-9]`,
   `COMMUNITY-[0-9]`, `91-0[1-9]` patterns, all returning empty.
9. The milestone's own binding scope override (disclose, don't fix, any real engine gap found in Phases
   90-92) was honored: `git diff cc61b4c2..47b8685a --stat -- '*/src/main/*'` is empty across the entire
   phase range — zero Kettle engine source files were touched. The only Gradle-script change anywhere in the
   range is the one pre-authorized `kettle-testkit/build.gradle.kts` fixture-wiring edit from 91-04 (test
   infrastructure, not an engine module). The four PARTIAL verdicts — including koin-core's, which is the
   correct and expected outcome per ROADMAP success criterion 4 — are the correct, expected outcomes under
   this override, not failures to be remediated.

Phase 91's goal — deriving all four locked collections/logging/HTML/koin-core candidates through the real
production pipeline, honestly disclosing every real gap found rather than fixing it inline (including
koin-core's seven reified refusals, named precisely rather than investigated as a defect), proving zero
cross-library namespace collision, and leaving a clean, fully-attributed module gate — is independently
confirmed achieved.

---

*Verified: 2026-10-20T07:19:01Z*
*Verifier: Claude (gsd-verifier)*
