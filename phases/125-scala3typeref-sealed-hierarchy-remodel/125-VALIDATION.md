---
phase: 125
slug: scala3typeref-sealed-hierarchy-remodel
status: approved
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-05
---

# Phase 125 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), `useJUnitPlatform()` in every touched module |
| **Config file** | Each module's own `build.gradle.kts` (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`). There is no root-level shared config. Every module compiles with `-Xcollection-literals -Xcompanion-blocks-and-extensions` |
| **Quick run command** | `./gradlew :kettle-model:test --tests 'dev.kettle.model.scala3.Scala3TreeTest' --rerun` (the type itself), then `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.Scala3TypeRefPicklingPinTest' --tests 'dev.kettle.emitter.Scala3TreePicklerTest' --rerun` (pickler bytes) |
| **Full suite command** | `./gradlew :MODULE:test --rerun --continue --console=plain`, one module per invocation. Never use a combined multi-module `--rerun --tests` call (`kettle-gradle-build-hygiene`) |
| **Estimated runtime** | ~20-60s per targeted run. Plan 125-04's two-worktree gate over 3 modules, plus warning counts and 5 downstream compiles, takes several minutes per tree |

---

## Sampling Rate

- **After every task:**
  - Compile-only gate for each touched module (`:M:compileKotlin :M:compileTestKotlin --rerun`).
  - A targeted `--tests` run of the classes that pin the touched code: `Scala3TreeTest`, `JvmErasureTest`, `Scala3TypeRefPicklingPinTest`, `Scala3TreePicklerTest`, plus `*TypeMapping*`, `*PlatformTypeAlias*`, `*JvmDescriptorsTest*` and `*RuntimeBackingSpecTest*` for 125-02 Task 2.
- **After every plan wave:**
  - 125-01: full `:kettle-model:test`.
  - 125-02: full `:kettle-model:test`, with mapper and emitter compiled main + test.
  - 125-03: full `:kettle-tasty-emitter:test`.
- **Before `/gsd:verify-work`:**
  - Plan 125-04 runs the two-detached-worktree gate over kettle-model, kettle-mapper and kettle-tasty-emitter, diffed per `<testcase>`.
  - The gate compares GATE_BASE against PHASE_HEAD. GATE_BASE is the commit holding Plan 01's pins, so those pins run on both the old flat type and the new sealed type.
  - It also compares `w:` warning counts per module.
  - It compiles kettle-compiler-plugin, kettle-metadata-frontend, kettle-consumer, kettle-testkit and kettle-gradle-plugin (main + test) on head. Measured: none of these has a `Scala3TypeRef` code reference.
- **Pin rule:**
  - Plan 01's pins hold literals measured on the unmodified tree. Plans 02-03 must keep them green with zero edits.
  - A changed pin means behavior changed. Fix the production code, never the pin.
  - The pickler pins hash the name table too, so a change in name-interning order fails them.
- **Foreign-edit rule:** reproduce a failure in a file the phase did not edit in a detached worktree at HEAD. Never patch it in the shared tree. `Scala3Tree.kt` is committed only through the own-hunks blob procedure.
- **Max feedback latency:** ~60s (one module's targeted run).

---

## Per-Task Verification Map

| Plan | Task | Requirement | Test Type | Automated Command | File Exists | Status |
|------|------|-------------|-----------|--------------------|-------------|--------|
| 125-01 | 1 | INVARIANT-01 | unit, GREEN-first pins on unmodified code (R2-R4 messages, ref shapes, JvmErasure) | `./gradlew :kettle-model:test --rerun`; XML for `Scala3TreeTest` and `JvmErasureTest` shows `failures="0" errors="0"`; `git diff --stat $PHASE_BASE..HEAD -- '*/src/main/*'` empty | ✅ both test files exist, pins appended | ⬜ pending |
| 125-01 | 2 | INVARIANT-01 | golden byte pins (SHA-256 of AST bytes and name-table bytes) per pickler dispatch path | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.Scala3TypeRefPicklingPinTest' --rerun` | ❌ W0: new file created and measured in this task, on unmodified code | ⬜ pending |
| 125-01 | 2 | INVARIANT-01 | (same row continued) | `grep -c MessageDigest` on the new test file >= 1 | | |
| 125-02 | 1 | INVARIANT-01 | unit, test-first variant-dispatch tests + all Plan 01 pins unedited | `./gradlew :kettle-model:test --rerun`; Scala3TreeTest count = Plan 01 count + 6; grep: 1 `sealed class Scala3TypeRef`, 4 subtype `data class`, 1 `final override fun toString`, 1 `operator fun invoke`, each R1-R4 message exactly once inside the factory; JvmErasure has 8 `is Scala3TypeRef.X ->` branches and 0 `copy(` | ✅ | ⬜ pending |
| 125-02 | 2 | INVARIANT-01 | compile across mapper and emitter, targeted tests, scope greps | compile `:kettle-mapper`, `:kettle-tasty-emitter` main + test (`--rerun`); targeted mapper and emitter `--tests` (pin hashes unchanged); `grep -rn 'copy(typeArguments'` leaves only the 2 KTypeRef lines; classfile/asm diff count = 0; `git show --stat HEAD` = 6 files | ✅ | ⬜ pending |
| 125-03 | 1 | INVARIANT-01 | grep-to-zero + byte-identity pins | `grep -c 'packageName!!' Scala3TreePickler.kt` = 0; `:kettle-tasty-emitter:test --tests 'dev.kettle.emitter.Scala3TypeRefPicklingPinTest' --tests 'dev.kettle.emitter.Scala3TreePicklerTest' --rerun` green, hashes unchanged | ✅ | ⬜ pending |
| 125-03 | 2 | INVARIANT-01 | full module suite + committed-content grep | `./gradlew :kettle-tasty-emitter:test --rerun --continue`, counts read from the XML; `git show HEAD:<pickler> \| grep -c 'packageName!!'` = 0 | ✅ | ⬜ pending |
| 125-04 | 1 | INVARIANT-01 | phase gate (two detached worktrees) + warning counts + downstream compile + criterion greps C1/C2/C3/C5 | `./gradlew :M:test --rerun --continue --no-build-cache` per M in {kettle-model, kettle-mapper, kettle-tasty-emitter} in both trees, then a per-testcase TSV diff; `:M:clean :M:compileKotlin :M:compileTestKotlin \| grep -c '^w: '` with head <= base; `:D:compileKotlin :D:compileTestKotlin` per downstream D; `git diff --name-only $PHASE_BASE $PHASE_HEAD -- …/classfile …/asm` empty | ✅ | ⬜ pending |
| 125-04 | 2 | INVARIANT-01 | bookkeeping grep | `grep -c '\[x\] \*\*INVARIANT-01\*\*' .planning/REQUIREMENTS.md` = 1; ROADMAP Progress row `4/4 \| Complete` | ✅ | ⬜ pending |

Gate pass bar:
- kettle-mapper and kettle-tasty-emitter are identical per testcase.
- kettle-model differs only by the 6 variant-dispatch tests named in 125-02-SUMMARY.md, all PASS.
- Every Plan 01 pin, the existing R1 test, and the edited applied-type-param test in Scala3TreePicklerTest PASS on both sides.

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TypeRefPicklingPinTest.kt`: created in 125-01 Task 2 (wave 1). Its golden hashes are measured on the unmodified pickler before any production change.
- [ ] R2-R4 pin tests appended to `Scala3TreeTest.kt` in 125-01 Task 1. These three invariants have no coverage today; only R1 is tested.

No new framework, fixture or config is needed. Every new test reuses the existing JUnit 5 setup and the fixture style of `Scala3TreeTest.kt`, `JvmErasureTest.kt` and `Scala3TreePicklerTest.kt`.

---

## Manual-Only Verifications

All phase behaviors have automated verification:
- C1: count of the sealed class and its 4 subtypes on committed head content.
- C2: no `init {`, and each R1-R4 message exactly once inside `operator fun invoke`.
- C3: `packageName!!` count goes from 5 to 0.
- C4: per-testcase before/after diff, plus compile-only downstream modules.
- C5: empty diff under `emitter/{classfile,asm}/` for PHASE_BASE..PHASE_HEAD.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (only `Scala3TypeRefPicklingPinTest.kt`, created and measured in 125-01 Task 2)
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-05
