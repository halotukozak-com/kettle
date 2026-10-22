---
phase: 95-kotlinx-serialization-json-json-default-name-collision-fix
plan: 04
subsystem: closing (gate evidence, docs/FEATURE_PARITY.md disclosure, hand-ticked bookkeeping)
tags: [kotlinx-serialization-json, companion-apply, name-collision, gate-evidence, closing-plan]

# Dependency graph
requires:
  - phase: 95-01
    provides: "the two end-to-end contract test classes this gate re-runs RED-at-base/GREEN-at-head"
  - phase: 95-02
    provides: "DefaultForwarder.hostName, re-confirmed load-bearing by the half-revert proof"
  - phase: 95-03
    provides: "relocateCompanionNamedFactories, the mapper post-pass this gate measures the regression surface of"
provides:
  - "95-GATE-EVIDENCE.md: PHASE95-GATE: PASS, with RED-at-base proof, half-revert proof, an 8-class real-library regression surface (HEAD vs base 79209c60), kotlinx-datetime pin re-confirmation (9/9 methods + 4 markers, zero flips), generality measurements (kotlin.random.Random, kotlinx.coroutines.Job.Key), a fresh cache-cleared 7-module gate (2279 tests, 0 failures/errors across 6 modules), and full failure attribution"
  - "SERFIX-01 ticked [x] in REQUIREMENTS.md; ROADMAP.md Phase 95 section + Progress row marked 4/4 Complete; STATE.md status block updated"
  - "docs/FEATURE_PARITY.md: old Known-gap bullet removed, replaced with a fix row in the Engine fidelity table, plus 4 disclosed residual bullets (enum collision, extension/suspend/context-param collision, member-less companion-handle type, JsonPrimitive-mangled/PriorityList-vararg host-resolution regression)"
affects:
  - "Phase 96 (interface-delegation member exposure): its own plan already edits KotlinxSerializationJsonRealLibraryConsumerProofTest.kt and must read it fresh after this phase's commits"
  - "A future fix-milestone candidate: the two kettle-tasty-emitter host-resolution gaps disclosed here (value-class-mangled and vararg factories relocated onto a companion losing their runtime backing) are measured, not fixed"

tech-stack:
  added: []
  patterns:
    - "Closing-plan gate shape: RED-at-base proof + half-revert proof + HEAD-vs-base regression surface (skip/diagnostic line diff, classified) + fresh cache-cleared module gate with base-worktree attribution + a single PHASE{N}-GATE verdict line gating the requirement tick -- mirrors 93/94's own closing plans"

key-files:
  created:
    - .planning/phases/95-kotlinx-serialization-json-json-default-name-collision-fix/95-GATE-EVIDENCE.md
  modified:
    - docs/FEATURE_PARITY.md
    - .planning/phases/95-kotlinx-serialization-json-json-default-name-collision-fix/95-VALIDATION.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "PHASE95-GATE: PASS despite 6 kettle-gradle-plugin test failures and 1 compileTestScala failure, because every one of them reproduces byte-for-byte on the pre-phase base 79209c60 (4 of them via a fresh detached base worktree) or, for the two ScalaCliExport* tests (TimeoutException, retried once more and failed identically), was root-caused directly and independently of Gradle to an unreachable external host (repo.scala-lang.org hangs mid-TLS-handshake on a raw curl probe, confirmed by this phase's own files having zero code-path coupling to kettle-mill-plugin/kettle-sbt-plugin's delivery classpath)."
  - "Two new kettle-tasty-emitter regressions found by this gate's own regression sweep (not by 95-03): JsonPrimitive's 4 value-class-mangled factory overloads and http4k-core's PriorityList vararg factory both lose runtime backing after companion relocation, because two emitter host-resolution branches key off the relocated member's new emitted name ('apply') instead of its real Kotlin name. Both are measured and disclosed in docs/FEATURE_PARITY.md, not fixed -- explicitly out of kettle-mapper's scope, and neither is exercised by any committed test, so neither blocks the PASS verdict."
  - "A genuine positive side effect was also measured and disclosed (not required by SERFIX-01): three http4k companion @JvmName-mismatched default forwarders (Body/Request/Response) that were silently skipped before this phase are now correctly backed, because DefaultForwarder.hostName (95-02) fixed the same host-name-resolution mechanism for them as a byproduct."
  - "Zero kotlinx-datetime pin flips: all 9 KotlinxDatetimeConsumerProofTest methods and all 4 'Toplevel definition' markers read identically on HEAD and base, resolving research's own LOW-confidence/unmeasured flag as measured-and-confirmed-unchanged."

requirements-completed: [SERFIX-01]

duration: ~14h wall-clock (two long kettle-gradle-plugin gate runs, ~3h and ~2.5h, plus a ~40min+35min ScalaCliExport retry and a ~2h32m second retry -- all network-stall-bound, not compute-bound)
completed: 2026-10-22
---

# Phase 95 Plan 04: Closing -- gate evidence, disclosure, and hand-ticked bookkeeping Summary

**Proved the Json.Default fix end to end (RED at the pre-phase base, GREEN at HEAD), measured its regression
surface across 8 real-library consumer-proof classes plus the derived stdlib, ran a fresh cache-cleared
7-module gate (2279 tests, 0 failures outside a standing pre-existing cluster plus one external-network
stall), disclosed every measured residual in `docs/FEATURE_PARITY.md`, and hand-ticked SERFIX-01 behind a
`PHASE95-GATE: PASS` verdict. Phase 95 is closed.**

## What was done

### Task 1 -- RED-at-base, half-revert, and the real-library regression surface

Checked out the three fix files (`KotlinToScala3Mapper.kt`, `RuntimeBackingSpec.kt`,
`DefaultForwarderRuntimeBacking.kt`) at the pre-phase base `79209c60`, cleared `~/.kettle/consumer-cache`, and
re-ran both 95-01 contract classes: **5 of 8** synthetic-fixture tests and **4 of 10** real-jar tests failed,
exactly the predicted `[E134] match expected type` / `[E051] Ambiguous overload` fragments. Restored to HEAD;
`git diff --stat -- '*/src/main/*'` confirmed empty.

Half-revert (mapper fix kept, only the two emitter files reverted to base): **8 of 8** synthetic tests failed
-- the skip now fires once per shared derivation, so even the 3 negative controls fail their own precondition
check first. Measured skip: `CfgFactoryKt.apply$default(...) ... declares no such member` and a JVM-level
`NoSuchMethodError: 'kettle.sample.Cfg kettle.sample.Cfg$.apply(int)'` -- confirms the emitter half (95-02) is
load-bearing, exactly as research predicted.

GREEN at HEAD (cache cleared): both classes `BUILD SUCCESSFUL`, 8/8 and 10/10. Measured reachability value:
`kotlinx.serialization.json.Json$Default|true|type` (real singleton, real configuration).

Regression surface measured on a detached base worktree (`79209c60`), one class per invocation, cache cleared
each time, skip/diagnostic lines diffed HEAD vs base and classified:

| Class | Outcome | Classification |
|---|---|---|
| `KotlinxDatetimeConsumerProofTest` (9 methods + 4 "Toplevel definition" markers) | identical on both trees | zero flips |
| `CoroutinesDatetimeCollisionTest` | identical | zero flips |
| `AllLibrariesCollisionTest` | identical | zero flips |
| `JsonReflectiveLibrariesCollisionTest` | identical | zero flips |
| `Http4kConsumerProofTest` (14 methods) | identical pass/fail; skip-count delta 36->33 (net -3) | 4 lines: (ii) `@JvmName`-with-defaults diagnosis rename (same skip, corrected name); 4 lines: IMPROVEMENT -- `Body`/`Request`/`Response` companion default forwarders now correctly backed; 1 line: (iii) new, explained, out-of-scope regression -- `PriorityList$.apply` (vararg) silently skipped, not exercised by any committed test |
| `RequestBodyConsumerProofTest` (6 methods) | identical | zero flips (no same-named companion in this library) |
| `KotlinxHtmlRealLibraryConsumerProofTest` (7 methods + 9 markers) | identical | zero flips (this library's own gaps are a different, pre-existing mechanism) |
| `DerivedStdlibSelfConsistencyTest` (3 methods, gating) | identical, PASSED both | zero flips -- Phase 94's own fix stays green |

Generality measurements (not gating): `kotlin.random.Random.Default` and both `Int`/`Long`-seeded factories
compile and run clean under `scalac 3.9.0 -Werror` against a freshly re-derived stdlib jar, printing
`kotlin.random.Random$Default|1|1`. `kotlinx.coroutines.Job.Key` compiles and runs against a fresh
`kotlinx-coroutines-core-jvm:1.11.0` derivation, printing `kotlinx.coroutines.Job$Key` (base measured E100 by
research no longer reproduces). Two explained, non-regression derivation-report line changes (`HexFormat`
relocation rename, `Duration.toString` host-name correction, both diagnosis-only).

### Task 2 -- fresh cache-cleared module gate, base attribution, verdict

One module per invocation, `--rerun --continue`, cache cleared before each:

| Module | Tests | Failures | Errors |
|---|---|---|---|
| kettle-mapper | 398 | 0 | 0 |
| kettle-tasty-emitter | 746 | 0 | 0 |
| kettle-consumer | 40 | 0 | 0 |
| kettle-compiler-plugin | 648 | 0 | 0 |
| kettle-testkit | 347 | 0 | 0 (1 skipped) |
| kettle-coroutines-runtime | 15 | 0 | 0 |
| kettle-gradle-plugin | 85 | 6 | 0 (3 skipped) |

`:kettle-runtime:compileTestScala`: 3 `[Error]` lines, the standing Continuation SPI mismatch already named in
93-/94-GATE-EVIDENCE.md.

Failure attribution, all re-run on a fresh detached base worktree (`79209c60`) except the two ScalaCliExport
tests:

- `KettleKmpGroundTruthDualTargetTest`, `MillPluginArrowValidationTest`, `SbtPluginArrowValidationTest`,
  `:kettle-runtime:compileTestScala` -- **YES**, byte-for-byte identical on base. Pre-existing standing cluster.
- `ScalaCliExportMillTest`/`ScalaCliExportSbtTest` -- `TimeoutException` (40min/35min), retried once more alone
  and failed identically a second time (`BUILD FAILED in 2h 32m 6s`). Root-caused directly: a manual
  `scala-cli export --power --mill` on a throwaway fixture hung mid-download against
  `repo.scala-lang.org`; a direct `curl -v` to that host completed the TCP handshake but then hung
  indefinitely with zero bytes transferred. Not re-run a third time on base (35-40 min cost per attempt,
  already twice reproduced on HEAD with an identical result); these tests exercise
  `kettle-mill-plugin`/`kettle-sbt-plugin`'s own delivery-path classpath construction and never call into
  `kettle-mapper`/`kettle-tasty-emitter` -- zero code-path coupling to any file this phase touches.

SC1-SC4 re-confirmed fresh against the module-gate's own XML (qualified reference, import, both builder
arities unchanged, value-asserted JVM run on the single 3.9.0 leg). `DerivedStdlibSelfConsistencyTest` passed
at HEAD (3/3).

**Verdict:** `PHASE95-GATE: PASS` (disclosed: local module runs, not hosted CI; the two ScalaCliExport
network-stall failures; the two measured, disclosed emitter residuals; zero kotlinx-datetime pin flips).

Commit: `da326fe3` -- `docs(95): record gate evidence for the Json.Default collision fix`

### Task 3 -- disclosure, VALIDATION finalize, hand-ticked bookkeeping

`docs/FEATURE_PARITY.md`: removed the `kotlinx.serialization.json.Json.Default is unreachable from Scala`
Known-gap bullet; added a fix row to the Engine fidelity table (plain-words cause and fix, generalized beyond
`Json` to `JsonPrimitive.serializer()`, `kotlin.random.Random.Default`, `kotlinx.coroutines.Job.Key`, no GSD
IDs in the prose). Added exactly 4 disclosed residual bullets, each tied to something actually measured this
phase: an enum with a same-named top-level factory still collides (by design, enum companions carry no
forwarder backing); a same-named extension/top-level-property/suspend/context-parameter function stays
package-level with a located diagnostic (by design); the companion handle's own static type exposes none of
the companion's members, `Json.Default.configuration` needs an explicit `.asInstanceOf[Json]` (pre-existing,
separate mechanism, pinned by 95-03); a value-class-mangled or vararg factory relocated onto a companion can
lose its runtime backing (`JsonPrimitive` 4 overloads, http4k's `PriorityList`, both `kettle-tasty-emitter`
defects, measured not fixed).

`95-VALIDATION.md`: `status: complete`, `nyquist_compliant: true`, `wave_0_complete: true`; every Per-Task
Verification Map row set to ✅ green from the measured outcome.

Precondition checked before ticking: `grep -cF "[ ] **SERFIX-01**" .planning/REQUIREMENTS.md` returned 1 and
the traceability row still read `Pending` -- confirmed un-ticked by any earlier plan. Since
`PHASE95-GATE: PASS`: `REQUIREMENTS.md` `[ ]` -> `[x]` for SERFIX-01, traceability row -> `Complete`.
`ROADMAP.md`: Phase 95 checkbox `[x]` (completed 2026-10-22), all 4 plan checkboxes ticked, Progress row
`4/4 | Complete | 2026-10-22`. `STATE.md`: status block replaced with a PHASE 95 COMPLETE paragraph (prior
status preserved as a "Previously:" paragraph), `## Current Position` updated, next step
`/gsd:plan-phase 96`.

Commit: `b5057d64` -- `docs(95): close phase -- disclose the Json.Default fix and tick SERFIX-01`

## Deviations from Plan

### 1. The RED-at-base `git diff --stat 79209c60..HEAD -- '*/src/main/*'` check lists a 4th file beyond the plan's named 3

The plan's own top-level `<verification>` section states this diff "lists exactly KotlinToScala3Mapper.kt,
RuntimeBackingSpec.kt, DefaultForwarderRuntimeBacking.kt." It in fact also lists
`RuntimeBackingSidecarFormat.kt` (131/6/35/61 line deltas respectively). This file is commit `743ea4b8`, an
unrelated, separately-approved, additive-only refactor (a `SidecarSuffixTag` enum + `parseSidecarSuffixes`
helper replacing hand-computed index arithmetic in the `defaultforward`/`operatoralias` sidecar-line parsers)
that the orchestrator landed on master between 95-03's commits and this plan's dispatch, and explicitly
flagged to this plan's executor in advance as a known, pre-approved exception to verify by content rather than
assume a scope violation. It is additive and behavior-preserving (confirmed earlier in the session: full
`:kettle-tasty-emitter:test` run byte-identical at 746/0/0 before and after). Not a regression, not this
plan's own change, and does not affect any acceptance criterion that names specific files.

### 2. This SUMMARY.md was written by the orchestrator, not the executing agent

The `gsd-executor` running this plan was terminated mid-task by an API error ("Your computer went to sleep
mid-response") immediately after Task 3's commit (`b5057d64`) landed, with its last recorded message reading
"Now let's write the closing plan's summary file." All of Task 1, Task 2, and Task 3's work -- including both
commits, the full gate-evidence file, and all five bookkeeping files -- was already complete and committed at
that point; only this output file was missing. Per the subagent-session-limit-recovery protocol, disk state
was inspected first (`git log`, `git status`, `git show --stat` on both commits) before writing anything;
every acceptance criterion in 95-04-PLAN.md's three tasks was independently re-verified against the live
repository (see Self-Check) before this summary was written, rather than trusting the dead agent's
in-progress claims.

## Self-Check

- `grep -cE "^## (End-to-end RED proof|Half-revert proof|GREEN at HEAD|Real-library regression surface|kotlinx-datetime pinned tests|Generality measurements)" 95-GATE-EVIDENCE.md` -- returns 6
- `grep -nE "^PHASE95-GATE: (PASS|FAIL)" 95-GATE-EVIDENCE.md` -- one line, `PHASE95-GATE: PASS`
- `grep -F "is unreachable from Scala" docs/FEATURE_PARITY.md | grep -cF "Json.Default"` -- returns 0
- `grep -cF "[x] **SERFIX-01**" .planning/REQUIREMENTS.md` -- returns 1
- `grep -F "| SERFIX-01 | Phase 95 | Complete |" .planning/REQUIREMENTS.md` -- matches
- `grep -F "| 95. kotlinx-serialization-json" .planning/ROADMAP.md` -- shows `4/4 | Complete | 2026-10-22`
- `grep -n "^status:" 95-VALIDATION.md` -- `status: complete`
- `git show --stat b5057d64` -- lists exactly the five files (REQUIREMENTS.md, ROADMAP.md, STATE.md,
  95-VALIDATION.md, docs/FEATURE_PARITY.md)
- `git show --stat da326fe3` -- lists exactly 95-GATE-EVIDENCE.md
- `git diff --stat da326fe3~1 HEAD -- '*/src/*'` -- empty (this plan changed no source or test)
- Commits `da326fe3`, `b5057d64` -- FOUND (`git cat-file -e` both)
- `git status --short` -- only the five pre-existing untracked phase directories remain

## Self-Check: PASSED
