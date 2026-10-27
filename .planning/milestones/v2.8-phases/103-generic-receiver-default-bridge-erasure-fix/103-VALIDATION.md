---
phase: 103
slug: generic-receiver-default-bridge-erasure-fix
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-24
---

# Phase 103 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle |
| **Config file** | each module's own `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); no separate test-framework config file |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun` (unit-level RED/GREEN fixture) |
| **Full suite command** | `./gradlew :kettle-tasty-emitter:test --rerun` then `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` (real-jar gate) |
| **Estimated runtime** | ~90s (unit) + ~3 min (real-jar gate, warm cache) |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun`
- **After every plan wave:** Clear `~/.kettle/consumer-cache`, then
  `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --tests "*ConsumerFixtureFactoryTest*" --rerun`
- **Before `/gsd:verify-work`:** Full suite green — `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-testkit:test --continue --rerun`
- **Max feedback latency:** ~180 seconds (one targeted Gradle test task).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 103-01-01 | 01 | 1 | HTMLDSL-03 | unit (RED-first: 2 bounded tests fail on `Ljava/lang/Object;`, unbounded control passes) | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun` (clean worktree) | ❌ Wave 0 (3 new test methods in existing `RuntimeBackingSpecTest.kt`) | ✅ green |
| 103-01-02 | 01 | 1 | HTMLDSL-03 | unit GREEN + full module | `./gradlew :kettle-tasty-emitter:test --rerun --continue` (clean worktree) | ✅ existing suites | ✅ green |
| 103-02-01 | 02 | 2 | HTMLDSL-03 | integration (real-jar whole-jar gate) | `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` | ✅ existing file, `gapped` pin flipped to no-skip + host-member asserts | ✅ green |
| 103-02-02 | 02 | 2 | HTMLDSL-03 | integration (real Scala caller, -Werror, real JVM) + end-to-end RED via `FIX_SHA~1` | `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` | ❌ Wave 0 (new `consumerFixtures/kotlinx-html-generic-receiver-omitted-trailing-block/`) | ✅ green |
| 103-03-01 | 03 | 3 | HTMLDSL-03 | regression (fresh cache-cleared 7-module gate + base-vs-HEAD `$default` skip diff) | one `./gradlew :<module>:test --rerun --continue` per module (model, metadata-frontend, mapper, tasty-emitter [clean worktree], consumer, compiler-plugin, testkit) | ✅ existing suites | ✅ green |
| 103-03-02 | 03 | 3 | HTMLDSL-03 | bookkeeping/docs checks | `grep -nF "[x] **HTMLDSL-03**" .planning/REQUIREMENTS.md && grep -n "^PHASE103-GATE: PASS" .planning/phases/103-generic-receiver-default-bridge-erasure-fix/103-GATE-EVIDENCE.md` | n/a | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Map confirmed against the real plan structure (103-01/02/03, waves 1-3, sequential) on 2026-10-24.
Planning-time correction: `buildDefaultForwarder` has FIVE unbound `JvmDescriptors` calls, not the four the
research lists -- the fifth builds `droppedParamDescriptors`; 103-01 threads the bounds map through all five.
Environment note: the owner's uncommitted `TastyDump.kt` edit breaks `:kettle-tasty-emitter:compileTestKotlin`
in the main tree, so every emitter-module run happens in a clean worktree.*

---

## Scope Decisions

- **Curried call shape / flat-arity overloads (HTMLDSL-04, Phase 106) and the `html` FIDELITY-01 collision:** out of
  scope. Tripwires `kotlinx-html-block-overload-gap`, `kotlinx-html-generic-receiver-omitted-default-gap` and
  `kotlinx-html-nested-body-toplevel-collision` must stay red on their unchanged fragments; only the
  omitted-default-gap folder's `description=` line is corrected (it overclaims after this fix).
- **`mergeCrossFileToplevelCollisions` (HTMLDSL-05, Phase 105):** not touched.
- **`kotlincHost = true` for the `$default` host descriptor:** not added -- no `Nothing`-typed parameter in any
  kotlinx-html tag builder, unmeasured elsewhere; deferred.
- **`kettle-mapper` `JvmErasure.overloadKey` empty-map default:** deliberate per its own KDoc; not touched.
- **Other descriptor builders in `RuntimeBackingSpec.kt` (constructor-default, operator alias, suspend):** audited by
  103-01's duplicate-copy probe and recorded, not changed.
- **Seven extra same-shape names (`colGroup`, `hGroup`, `map`, `optGroup`, `rp`, `samp`, `sup`):** measured in 103-02;
  confirmed clean (zero `$default` skips) and individually asserted in `KotlinxHtmlRealLibraryConsumerProofTest.kt`'s
  own `noSkip`/`noUnsupported` lists, re-confirmed fresh in `103-GATE-EVIDENCE.md`.
- **Cross-library bonus reach (103-03, measured, not planned):** the shared `typeParamBounds` fix also resolves
  5 exposed-core bridges (`crossJoin`/`fullJoin`/`innerJoin`/`leftJoin`/`rightJoin`), 1 koin-core bridge
  (`createScope`), and 2 kotlin-logging bridges (`catchingWithCompilerData`/`throwingWithCompilerData`) sharing
  kotlinx-html's own method-level bounded-receiver/parameter shape — disclosed in `103-GATE-EVIDENCE.md`'s
  Cross-library behavior-change check, not asserted by any new test (no prior tripwire pinned these skips).
- **exposed-core's `AbstractQuery<T : AbstractQuery<T>>` class-level F-bound (103-03, measured, new residual):**
  `withDistinct$default`'s own return type stays erased to `Object` — a CLASS-level self-bounded type
  parameter, not a DEF-level one, so 103-01's `def.typeParams` fix does not reach it. Confirmed unchanged on
  base and HEAD; not fixed here; a candidate residual for a future phase.

---

## Wave 0 Requirements

- [x] (103-01 Task 1) New unit test methods in `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt`
  (mirroring the existing "a top-level function's trailing-default overload gets a MODULE_FACADE
  defaultForwarders entry" idiom at line 1048, but with a BOUNDED generic receiver) — covers HTMLDSL-03's
  own RED-first unit-level proof.
- [x] (103-02 Task 2) A new `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-*` folder calling
  one of the 6 tag-builder functions while omitting its defaulted trailing parameter, asserting a real
  measured value — covers Success Criterion 3's real-Scala-caller proof. Per `kettle-test-authoring`'s own
  "never hand-write `expected.check`" rule, run once with a `PLACEHOLDER` first and copy the real `actual:`
  text.
- [x] (103-02 Task 1) `KotlinxHtmlRealLibraryConsumerProofTest.kt`'s own `gapped`/`clean` split needs an edit once the fix
  lands — not a new file.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit + real-jar consumer-fixture integration).*

---

## Validation Sign-Off

- [x] All tasks have an automated verify command or a Wave 0 dependency
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (new unit test method, new/updated consumer fixture)
- [x] No watch-mode flags
- [x] Feedback latency < 240s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-24 — all 6 Per-Task rows green on fresh, cache-cleared runs
(`103-GATE-EVIDENCE.md`: `PHASE103-GATE: PASS`); every Wave 0 dependency landed and is confirmed on disk;
no criterion left pending.
