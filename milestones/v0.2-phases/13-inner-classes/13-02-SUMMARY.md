---
phase: 13-inner-classes
plan: 02
subsystem: compiler-plugin
tags: [inner-class, ir-extraction, mapper, unsupported-feature-registry]

requires:
  - phase: 13-01
    provides: the Option-B verdict (fold outer into primaryConstructorParams) + measured $outer/ctor shape
provides:
  - KClassDecl.isInner (+ isOuterGeneric) flag
  - IrModuleExtractor folds an inner class's DispatchReceiver (outer) into primaryConstructorParams as a
    collision-safe leading value parameter, instead of silently dropping it
  - KotlinToScala3Mapper refuses every unsupported inner-class sub-case (generic outer, inner data class,
    multi-level nesting, inner-in-companion) with a located INNER_CLASS diagnostic, BEFORE the existing
    nested-class companion-member routing
  - UnsupportedFeature.INNER_CLASS refusal category
affects: [phase-13 closing plan 13-03, phase-13 verification]

tech-stack:
  added: []
  patterns:
    - "Extractor-can't-refuse, mapper-refuses: a flag threaded from the extractor (no diagnostic channel)
       to the mapper (has refuse()), reusing the Phase 12 typealias precedent"
    - "Fold a receiver into primaryConstructorParams to reuse ALL downstream machinery unchanged (same
       principle as the extension-receiver fold, applied to the inner-class outer instance)"

key-files:
  created:
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/InnerClassDeclTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassExtractionTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/InnerClassMappingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/InnerClassShapeAcceptanceTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt (13-01's pinned
      "silent drop" assertion deliberately inverted — now correctly captures the outer)

key-decisions:
  - "Scala3TreePickler.kt untouched — Option B reuses the existing companion-hosted nested-class /
    ordinary-constructor-parameter pickler paths with no new branch, exactly as 13-RESEARCH.md predicted"
  - "Real scalac resolves the emitted shape: new Outer.Inner(o, 5) compiles under -Werror; omitting the
    outer argument fails to compile — the compile-time replacement for the silent wrong-arity
    NoSuchMethodError INNER-01 exists to close"

patterns-established:
  - "INNER_CLASS refusal category: generic-outer inner classes, inner data classes, multi-level nesting,
    and inner-in-companion all refused with a located diagnostic before reaching the pickler"

requirements-completed: []

duration: ~75min (executor rate-limited after Task 3's commit; bookkeeping finalized by orchestrator)
completed: 2026-09-02
---

# Phase 13 Plan 02: Inner Class Implementation (Option B) Summary

**A Kotlin `inner class` is now extracted with its outer instance intact (folded into
`primaryConstructorParams`) instead of silently dropped, and real scalac resolves the resulting
companion-hosted class — `Scala3TreePickler.kt` needed zero changes.**

## Performance

- **Duration:** ~75 min (executor hit the session rate limit right after committing Task 3; all 3 task
  commits landed clean; SUMMARY/STATE/ROADMAP finalized by the orchestrator)
- **Completed:** 2026-09-02
- **Tasks:** 3/3 committed (`a874f4c`, `d2e1c09`, `dec5d19`)
- **Files modified:** 4 production files (+128/-3), 5 test files created/modified

## Accomplishments

- **Task 1 (`a874f4c`)** — `KClassDecl.isInner` (+ `isOuterGeneric`) added; `IrModuleExtractor` reads
  `irClass.isInner` for the first time (previously zero hits anywhere in `src/main`) and folds the
  constructor's `DispatchReceiver` (outer) parameter into `primaryConstructorParams` as a collision-safe
  leading value parameter (`OUTER_BASE_NAME`), instead of silently dropping it.
- **Task 2 (`d2e1c09`)** — `KotlinToScala3Mapper` gains an inner-class branch placed BEFORE the existing
  nested-class companion-member routing, refusing every sub-case Phase 13 does not attempt (generic outer,
  `inner data class`, multi-level nesting, `inner` in a companion/`object`) with a located, categorized
  `INNER_CLASS` diagnostic — never silently dropped, never aborting the module.
- **Task 3 (`dec5d19`)** — `InnerClassShapeAcceptanceTest` proves real scalac resolves the emitted shape:
  `new Outer.Inner(o, 5)` compiles under `-Werror`; omitting the outer argument fails to compile (closing
  INNER-01's silent-wrong-arity trap at compile time); a negative control proves the emitted TASTY is
  really read. Both legs (3.3.8, 3.8.4) green, plus the named golden-byte tripwires
  (`Scala3TreePicklerTest`, `NestedClassShapeAcceptanceTest`, `TastyQueryReadBackTest`,
  `MirrorAcceptanceTest`, `NestedSubtypeAcceptanceTest`).

## Deviations

- **Executor rate-limited near completion.** All 3 task commits are clean and scoped to exactly the files
  the plan named. The orchestrator finalized SUMMARY.md / STATE.md / ROADMAP.md.
- **13-01's pinned silent-drop assertion deliberately inverted** in `InnerClassIrProbeTest.kt` — the
  inversion is itself the visible proof the fix landed (13-01 pinned "today drops the outer"; 13-02 flips
  that assertion to "now captures the outer"), per the plan's own design.

## Verification

- `grep -c isInner kettle-model/.../KotlinDecls.kt` → 4; `grep -c INNER_CLASS
  kettle-model/.../UnsupportedFeature.kt` → 1; `grep -c OUTER_BASE_NAME
  kettle-compiler-plugin/.../IrModuleExtractor.kt` → 4 — all must_have artifacts present.
- All 5 named test files exist and compile.
- `git diff ba7720b..HEAD --stat` limited to production: exactly the 4 files the plan named (+128/-3).
- `.planning/REQUIREMENTS.md` and `.planning/FEATURE-PARITY.md` unchanged (this plan carries no
  requirement IDs).
- No rogue reformatting; `git stash list` empty.

## Follow-ups for 13-03 (closing plan)

- Rung-3 `InnerClassAcceptanceTest` (real kotlinc → real plugin → real scalac → real JVM execution) proving
  outer+inner state is readable from a correctly-wired instance, both legs.
- Mandatory regression guard re-run: `NestedClassShapeAcceptanceTest`, `ArrowEitherAcceptanceTest`,
  `ArrowIorAcceptanceTest`, `NestedSubtypeAcceptanceTest` unchanged, both legs.
- Full gate both legs + both showcases; tick INNER-01; `FEATURE-PARITY.md` dated 2026-09-02 footer entry.
