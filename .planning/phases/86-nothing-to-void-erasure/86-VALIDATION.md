---
phase: 86
slug: nothing-to-void-erasure
status: closed
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-16
---

# Phase 86 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via `libs.junit.jupiter`/`libs.junit.platform.launcher` — already declared in every touched module's `build.gradle.kts` |
| **Config file** | Gradle `build.gradle.kts` per module; `gradle.properties` pins `kettleKotlinVersion=2.4.20`, single Scala leg `3.9.0` (no `-PscalaTestVersion` override anywhere — this project's test matrix collapsed to one leg on 2026-10-02, commit `8c34f2c8`) |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" :kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest" -q` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| **Estimated runtime** | Quick run: seconds. Full single-leg `./gradlew build --continue` closing gate: roughly an hour (per `kettle-gsd-phase-workflow`'s own estimate, matching Phase 85's own 1h1m measured run). |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" :kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest" -q`
- **After every plan wave:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --continue`, plus `:kettle-testkit:test --tests "*Arrow*"` once the consumer-proof tests exist
- **Before `/gsd:verify-work`:** Full suite must be green (or every failure freshly reproduced on THIS phase's own pre-phase base commit in a disposable worktree — do NOT cite Phase 83/84/85's own gate-evidence reproductions, those ran on different base commits)
- **Max feedback latency:** ~30 seconds (quick run)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|--------------------|-------------|--------|
| 86-01-T1 | 86-01 | 1 | ERASURE-02 (root-cause fix) | RED: `JvmDescriptorsTest`/`JvmErasureTest`/`VarargOverloadDisambiguationTest`/`RuntimeBackingSpecTest` new `kotlincHost` host/facade-split cases; `ErasureTableAgreementTest` (SC2) — `5d915cfa` | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest"`; `:kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest"` | ✅ | ✅ |
| 86-01-T2 | 86-01 | 1 | ERASURE-02 (root-cause fix) | GREEN: `kotlincHost` erasure mode + `KOTLINC_HOST_ALIASES` table in `JvmDescriptors.kt`, host/facade split in `descriptorsOf`, relaxed `Forwarder.init` invariant, `CHECKCAST` bridge in `ModuleFacadeRuntimeBacking`; both `REFERENCE_ALIASES` tables stay byte-identical — `16564ba7`, plus an in-plan deviation fix for a `.kettle-backing` sidecar round-trip gap — `81aabc5e` | same commands as T1, now green; plus full `:kettle-tasty-emitter:test :kettle-mapper:test` module run | ✅ | ✅ |
| 86-01-T3 | 86-01 | 1 | ERASURE-02 (SC1, fixture route) | End-to-end: a real kotlinc fixture (`Nothing`-returning top-level/extension/object members, a `Nothing?` parameter) derives with zero skips on both the IR-plugin and metadata paths; a real `-Werror` Scala 3 consumer calls each, catching the real exception on a real JVM; the `Nothing?` parameter forwarders execute reflectively — `1904a65d` | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.NothingErasureAcceptanceTest"` | ✅ | ✅ |
| 86-02-T1 | 86-02 | 2 | ERASURE-02 (SC1/SC3, Arrow re-measurement) | RED→GREEN: `ArrowConsumerProofTest` gets `RAISE_GET_VALUE_NOTHING_SKIP_MARKER`/`RAISE_CONTEXTUAL_RAISE_NOTHING_SKIP_MARKER` (absence pins) and `UNRELATED_RAISE_DSL_SKIP_MARKERS` (8-entry presence/no-growth guard); a descriptor-shape test reading the derived facade directly; a real Scala consumer call through `arrow.core.raise.context.raise(using throwingRaise())("boom")` on a real JVM — `45d57dc5` | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ | ✅ |
| 86-02-T2 | 86-02 | 2 | ERASURE-02 (docs) | `docs/FEATURE_PARITY.md`'s `Nothing`-erasure Known-gap bullet removed, replaced with two measured residual bullets (class/interface member, `Nothing?`-as-`Null`); the bounded-method-type-parameter supported row extended; the adjacent `kotlin.Result` bullet left byte-identical; `docs/SUPPORT.md`'s Arrow-skips bullet corrected — `f35d96e1` | `git show HEAD:docs/FEATURE_PARITY.md \| grep ...` (see 86-GATE-EVIDENCE.md) | ✅ | ✅ |
| 86-02-T3 | 86-02 | 2 | ERASURE-02 (phase gate + tick) | Single-leg closing gate, `86-GATE-EVIDENCE.md`, this file's own closure, ROADMAP/STATE hand-edits, REQUIREMENTS.md tick | `./gradlew build --continue` | ✅ | ✅ |

*Status: ✅ green throughout — no RED or flaky task. The phase shipped as 2 plans (86-01, 86-02), not the 3
sketched here before planning (86-03's docs+gate scope folded into 86-02's own Task 2/Task 3).*

---

## Wave 0 Requirements

- [x] `JvmDescriptorsTest.kt` — **Corrected premise:** the measured fix is NOT a one-table-value flip. The
  DEFAULT (scalac-side) `descriptorOf(Scala3TypeRef.NOTHING)` still erases to `"Lscala/runtime/Nothing$;"`
  (scalac 3.9.0 always links a Scala call site against it, javap-confirmed on real
  `scala-library-3.9.0.jar`) — that row stays correct and untouched. The new case is a separate
  `kotlincHost = true` mode that erases `Nothing` to `"Ljava/lang/Void;"`, added as a new, emitter-only
  `KOTLINC_HOST_ALIASES` table, used only for the HOST descriptor.
- [x] `JvmErasureTest.kt` — mirrors the identical agreement case for the hand-synced duplicate's own
  `REFERENCE_ALIASES` table (which also stays untouched and scalac-side-only; `kettle-mapper` never sees
  the host-only table).
- [x] `ErasureTableAgreementTest.kt` (new) — a reflective, cross-module table-agreement pin confirming both
  `REFERENCE_ALIASES` tables still agree row for row and that the host-only mapping is emitter-only (SC2).
- [x] `ArrowConsumerProofTest.kt` — `RAISE_GET_VALUE_NOTHING_SKIP_MARKER`/`RAISE_CONTEXTUAL_RAISE_NOTHING_SKIP_MARKER`
  (mirroring Phase 85's `COMPARISON_SORT_VARARG_SKIP_MARKER` pattern) for the pre-fix skip text, an absence
  assertion post-fix, `UNRELATED_RAISE_DSL_SKIP_MARKERS` (presence/no-growth guard for the 8 unrelated
  entries), and a real Scala 3 consumer call through `arrow.core.raise.context.raise(using
  throwingRaise())("boom")` — context parameters pickle as a LEADING clause, measured against a real
  `-Werror` scalac compile (not the Open Question 1 "pass null" shape, which the fixture route in
  `NothingErasureAcceptanceTest.kt` already covers for the parameter position).
- No new test framework/config needed — every harness this phase needed (`KettleCompilation`,
  `ArrowConsumerProofTest`) already existed.

---

## Scope Notes (from research, for the planner)

- Root cause is a flat, non-recursive table-value fix: `REFERENCE_ALIASES["scala.Nothing"]` maps to the wrong literal (`"Lscala/runtime/Nothing$;"` instead of `"Ljava/lang/Void;"`) in both `JvmDescriptors.kt` (line 46) and `JvmErasure.kt` (line 48) — no control flow involved, structurally different from Phase 85's recursion-dropped-a-parameter bug despite living in the same two hand-synced files.
- Measured three independent ways already (real kotlinc `javap`, real `arrow-core-jvm-2.2.3.jar` `javap`, a live unmodified `ArrowConsumerProofTest` run showing the real current 10-entry skip list, exactly 2 of which are this bug's targets).
- `Scala3TypeMapping.kt`'s `"kotlin.Nothing" to Scala3TypeRef.NOTHING` BUILTINS entry is a separate, correct, UNRELATED concern (the TASTY/facade-side type) — must not be touched. Only the HOST/JVM-descriptor side (`REFERENCE_ALIASES`) is wrong.
- Zero regression risk: no existing test asserts the wrong `Lscala/runtime/Nothing$;` value, so nothing currently depends on the bug. The adjacent `"scala.Null" to "Lscala/runtime/Null$;"` row is a negative control that must stay untouched (no Kotlin-originated derivation path ever produces a `scala.Null` ref).
- The real current Arrow skip list has exactly 10 entries: 2 are this phase's target (`RaiseKt.getValue`, `RaiseContextualKt.raise`), the other 8 are unrelated `kotlin.Result`-direct-position/`bind`-overload-ambiguity entries explicitly owned by Phase 88 (`VALCLASS-12`/`RAISE-01`) — must stay untouched/unaffected, confirmed by an explicit assertion, not just silently ignored.
- Docs correction should mirror Phase 85's 85-02 precedent exactly (see `docs/FEATURE_PARITY.md`'s current `Nothing`-erasure Known-gap bullet at lines ~274-277); the adjacent `kotlin.Result` bullet (lines ~270-273) belongs to a different phase and must not be touched.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification via the real derive→compile→JVM-invoke harness and real third-party-jar derivation.*

---

## Scope Decision

Measured during this phase but deliberately left out of ERASURE-02's own fix, each named instead of
silently ignored:

- **A `Nothing`-typed member of a Kotlin class or interface has no forwarder** (including implementing or
  calling Arrow's own `Raise.raise` interface member directly). The erasure-bridge mechanism only ever
  targets a package-facade/object member; no class/interface-member runtime-backing path exists for this
  shape. Measured, recorded in `docs/FEATURE_PARITY.md`'s Known-gaps, not fixed — a structurally different
  gap from the forwarder-descriptor fix this phase shipped.
- **A Kotlin `Nothing?` parameter is typed as Scala `Nothing`, not `Null`.** A Scala caller cannot pass
  `null` directly (`Found: Null, Required: Nothing`); the forwarder itself is backed and correct, proven
  only by reflection in `NothingErasureAcceptanceTest.kt`. Owned by `Scala3TypeMapping.kt`, deliberately
  untouched per this phase's own scope guard.
- **The transplant path and the trailing-vararg path never cast a `Nothing` parameter.** No measured shape
  needs either: Kotlin forbids `Array<Nothing>`, so no vararg element can ever be `Nothing`, and no measured
  transplant target carries a `Nothing` parameter.
- **The 8 unrelated pre-fix Arrow skip entries** (`kotlin.Result` direct-position members and the
  `RaiseContextualKt.bind` overload-set ambiguity) are owned by a later phase (`VALCLASS-12`/`RAISE-01`,
  Phase 88) — pinned present and unchanged by `UNRELATED_RAISE_DSL_SKIP_MARKERS`, not fixed here.
- **`JvmErasure`'s and `JvmDescriptors`' shared `REFERENCE_ALIASES` tables stay byte-identical and
  untouched.** The real fix lives entirely in a new, separate, emitter-only `KOTLINC_HOST_ALIASES` table
  used only for the HOST descriptor — the scalac-side default (what a Scala call site links against) was
  always correct for `scala.Nothing -> Lscala/runtime/Nothing$;`; the original research premise (flip that
  row to `Void`) was measured insufficient on a real JVM (`NoSuchMethodError`) before this phase's planning
  even started, and is recorded as a dated premise correction in both `86-01-SUMMARY.md` and ROADMAP's own
  Phase 86 SC2.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** closed — `PHASE86-GATE: PASS (disclosed)`, see `86-GATE-EVIDENCE.md`
