---
phase: 120
slug: semantic-helpers
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-05
---

# Phase 120 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| **Config file** | each module's own `build.gradle.kts`; no shared root test config |
| **Quick run command** | `./gradlew :kettle-model:test --tests "*JvmErasure*" --rerun` (gap closure); `./gradlew :kettle-tasty-emitter:test --tests "*RepeatedParamShapeAcceptanceTest*"` and `:kettle-mapper:test --tests "*VarargMappingTest*" --rerun` (isScalaArray extraction); `./gradlew :kettle-metadata-frontend:test --rerun` (ASM predicates) |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-testkit:test :kettle-metadata-frontend:test --rerun --continue` |
| **Estimated runtime** | ~15-20 minutes for the full suite command |

---

## Sampling Rate

- **After every task commit:** the targeted per-file test filter for the track being touched (see Quick run command above).
- **After every plan wave:** full suite of every module in that wave's own track (Track A: `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`; Track B: `kettle-metadata-frontend`).
- **Phase gate:** two-detached-worktree before/after diff across the EXPANDED 7-module gate set — `kettle-model` (new to this phase's gate), `kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend` — byte-identical pass/fail/skip apart from the one explicitly-named, documented exception (the new `JvmErasureTest` gap-closure test, RED on base / GREEN on head by design).
- **Max feedback latency:** ~300 seconds (compile-only gate)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 120-01-* | 01 | 1 | HELPER-01 | regression (RED-first) | `./gradlew :kettle-model:test --tests "*JvmErasureTest*" --rerun` (1 new RED-then-GREEN test proving the non-scala `Array`-named-type gap exists, then closes) | ❌ Wave 0 | ✅ green |
| 120-02-* | 02 | 2 | HELPER-01 | compile+integration | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test --rerun` (adds `Scala3TypeRef.isScalaArray`, replaces all 3 sites, closes the JvmErasure.kt:103 gap) | ✅ | ✅ green |
| 120-03-* | 03 | 1 | HELPER-02, HELPER-03 | compile+integration | `./gradlew :kettle-metadata-frontend:test --rerun` (adds 5 named access-flag predicates in AsmAccessFlags.kt -- 4 for HELPER-02 incl. `InnerClassNode.isStatic`, 1 compound `isInstanceVisible` for HELPER-03 -- and replaces all 7 raw bit-test sites; existing suite already covers every site, no new test) | ✅ | ✅ green |
| 120-04-* | 04 (closing) | 3 | HELPER-01, HELPER-02, HELPER-03 | acceptance | Two-detached-worktree before/after gate: `kettle-model`, `kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend`, all `--rerun --continue`; scope guard confined to the 3+4 target production files + the 1 new gap-closure test; the one named exception documented; all 3 requirements ticked | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure fully covers HELPER-02 and HELPER-03 (all 7 ASM bit-test call sites already have passing test coverage exercising current, correct behavior in `kettle-metadata-frontend`'s own suite) and HELPER-01's two safe extraction sites (`Scala3TreePickler.kt`'s already-correct check, `FunctionMapping.kt`'s provably-unreachable-as-a-gap check). One real, confirmed coverage gap requires a new RED-first test before the fix, per this project's feature-work discipline (not a regression pin — this is new, correct behavior, not a preserved one):

1. **HELPER-01's `JvmErasure.kt:103` gap closure**: no existing test anywhere in the repo exercises a non-`scala`-package type named `Array` through `JvmErasure.descriptorOf`. Plan 120-01 must add one new test method in `kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt` that asserts the correct class descriptor (`Lcom/example/Array;`) for `com.example.Array[Int]`: (a) on unmodified code it fails with the wrong array-shaped descriptor `[I` (RED, proving the gap exists); (b) after the fix in plan 120-02 it passes with zero test edits (GREEN, proving the gap is closed). At the closing gate this test is a pure addition (absent on PHASE_BASE, PASS on PHASE_HEAD), not an existing test changing status. This is the one test this phase's closing gate explicitly allows to NOT be byte-identical pre/post — it must be named explicitly in 120-04's gate evidence.

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (the one real coverage gap above is explicitly left for plan 120-01 to pin RED-first, not silently skipped)
- [x] No watch-mode flags
- [x] Feedback latency < 300s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-05

---

## Scope Decision Outcome

Recorded 2026-11-05 by the closing plan (120-04), after a fresh two-detached-worktree before/after gate across
the 7-module set (PHASE_BASE `f29822ab`, PHASE_HEAD `51fbd447`).

- **Per-site `isScalaArray` safety split.** `Scala3TreePickler.kt`'s repeated-param check already compared both
  `packageName` and `simpleName`, so its switch to `.isScalaArray` is verbatim-equivalent (zero behavior change).
  `FunctionMapping.kt`'s vararg element-type refusal gains a package check that is unreachable as a behavior
  change: it runs only for vararg parameters, Kotlin admits only array types there, and the mapper builds those
  exclusively through `Scala3TypeRef.array`, whose package is always `scala`. `JvmErasure.kt`'s array-branch
  guard is the one real, disclosed behavior change -- it previously tested only `simpleName == Name("Array")`,
  missing the `packageName == Name("scala")` check, so a non-`scala` type named `Array` mis-erased to a JVM
  array descriptor. kettle-mapper's and kettle-tasty-emitter's empty case-list diffs (measured fresh in this
  gate) confirm the first two sites are behavior-neutral.
- **Member-property placement for `isScalaArray`.** Added as a computed member property in `Scala3TypeRef`'s
  class body, directly after `isApplied`, reusing the companion's existing `private val scalaPkg` with zero
  visibility widening.
- **HELPER-02 predicate-count premise correction (ROADMAP SC3).** The ROADMAP originally stated 3 predicates
  for 6 bit-test sites. The real count, confirmed in this gate's re-grep of PHASE_HEAD content, is 4 HELPER-02
  predicate declarations (`MethodNode.isStatic`, `InnerClassNode.isStatic`, `ClassNode.isInterfaceFlag`,
  `ClassNode.isAnnotationClass`) covering 6 HELPER-02 call sites, plus 1 HELPER-03 compound predicate
  (`MethodNode.isInstanceVisible`) covering 1 more site -- 5 declarations in total covering 7 call sites. The
  extra predicate exists because `AsmClassFacts.kt`'s `nestingOf` tests `ACC_STATIC` on an ASM `InnerClassNode`,
  not a `MethodNode`/`ClassNode`; `InnerClassNode.isStatic` shares its name with `MethodNode.isStatic` on a
  different receiver type without colliding.
- **`isAnnotationClass` kept single-bit.** It stays a plain `ACC_ANNOTATION` test, not a compound
  interface-plus-annotation test; `MetadataTypeMapperImpl.kt`'s call site composes it with
  `resolved.isInterface` itself.
- **`internal` visibility and new home.** All 5 predicates are declared `internal` in a new dedicated file,
  `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmAccessFlags.kt`, rather than being added to
  `AsmClassFacts.kt` (itself one of the rewired call sites) or reusing `kettle-tasty-emitter`'s `AsmCode.kt`
  (no dependency edge between the two modules in this direction, and `AsmCode.kt` sits in this milestone's
  explicitly excluded `emitter/asm/` directory). Confirmed by this gate's `git grep -nF 'AsmCode'
  kettle-metadata-frontend/src` returning 0.
- **7-module gate, `kettle-model` added, `kettle-gradle-plugin` excluded.** `kettle-model` is the first v2.10
  phase to change its own `src/main` (`Scala3Tree.kt`, `JvmErasure.kt`), so it was added to this phase's gate
  set alongside the 6 modules carried over from Phases 114-119. `kettle-gradle-plugin` was excluded: this
  gate's own re-run of `git grep -lE 'JvmErasure|Scala3TypeRef|isScalaArray' PHASE_HEAD -- kettle-gradle-plugin/src`
  returned 0 hits, confirming its tests never observe the changed type.
- **The one named gate exception.** Across all 7 modules' fresh before/after case-list diffs, exactly one line
  differs: `dev.kettle.model.scala3.JvmErasureTest#a type named Array outside package scala erases to its own
  class descriptor() PASS`, present only on PHASE_HEAD. This is a pure addition: the test does not exist at
  PHASE_BASE at all (kettle-model goes from 137 to 138 tests), so this is not an existing test flipping status.
  The behavior gap it pins was proven absent on unmodified code by 120-01's RED run, whose JUnit failure message
  read `expected: <Lcom/example/Array;> but was: <[I>`.
