---
phase: 236-kotlin-object-used-as-a-type-derive-and-call-extension-funct
plan: 01
subsystem: mapper, tasty-emitter, runtime-backing
tags: [spike, kotlin-object, singleton-type, arrow-collectors, tasty]
requires: []
provides:
  - measured design for Kotlin `object` used as a type (receiver, parameter, return, class member)
  - scope decision for nested objects, companions, data objects, interface-implementing objects, overridden members
  - sized follow-up plans 236-02 .. 236-06
affects: [236-02, 236-03, 236-04, 236-05, 236-06]
key-files:
  created:
    - .planning/phases/236-kotlin-object-used-as-a-type-derive-and-call-extension-funct/236-01-SPIKE.md
  modified: []
requirements-completed: []
completed: 2026-11-20
---

# Phase 236 Plan 01: Spike for Kotlin objects used as types Summary

The roadmap design is confirmed, with two corrections: the object type must be written as `X.type` in the TASTY
(`SINGLETONtpt` over a `TERMREF`) AND every position that crosses into host code needs a module-class (`X$`)
descriptor that passes `X.INSTANCE` on, as a replaced facade forwarder for top-level functions and an extra
overload (or interface `default` bridge) for members of real classes. Each half alone fails: the TASTY change
alone type-checks and then throws `NoSuchMethodError` in all six positions on all three Scala legs.

Evidence, tables and verbatim commands are in `236-01-SPIKE.md`. No `src/main` file was edited; the measurements use
hand-built emulations (scalac-produced TASTY, real derived bytecode plus ASM-added methods) on 3.3.9, 3.9.0 and 3.10.1,
each compiled with scalac and run on a real JVM.

## Per design, per Scala version

| design | 3.3.9 | 3.9.0 | 3.10.1 |
|---|---|---|---|
| baseline (unmodified main) | typer error in all positions; backend asserts `Bad superClass for class Collectors` when a call is generated | same (whole-surface check aborts) | same (whole-surface check aborts) |
| A: `X.type` in TASTY, bytecode unchanged | scalac ok, JVM `NoSuchMethodError` x6 | same | same |
| B: facade forwarder over `X$` passing `INSTANCE` (no TASTY change) | no change (typer reads only TASTY); not run separately | same | same |
| A + B (facade replaced) | scalac ok, JVM ok x6 | ok | ok |
| A + C (extra overload on the real host class / interface default) for members | scalac ok, JVM ok (members) | ok | ok |
| A + C everywhere (overloads on facade too) | scalac ok, JVM ok x6 | ok | ok |
| D: class + same-named val (companion style) | not buildable from Scala source (E161) | same | same |
| real arrow-collectors jar with A + C | 4 members compile and run on the JVM | same | same |
| whole-surface scalac check, arrow-collectors with A + C | 46 ok, 2 failed (pre-existing type-alias failures) | 48 ok, **0 failed** | 48 ok, **0 failed** |

## Scope decision (from measurement)

- Top-level object: in scope (the whole design).
- Nested object in a class or in an object (`Outer.Inner`, `Top.Deep`): in scope, same design; the descriptor uses
  the nested module class (`Outer$Inner$`), the TASTY uses an owner-qualified `TERMREF`.
- Companion object used as a type: out of scope, nothing to fix. It already works on all three legs (modelled as a
  class plus a same-named val); keep a guard fixture so the new path never captures it.
- `data object`: in scope, no special case (already emitted as a plain `object`).
- Object implementing an interface: in scope; `X.type` is a subtype of the interface, interface-typed call sites keep
  working (control fixture green before and after).
- Object in an overridden member's signature: in scope; the interface needs a `default` bridge, the implementing
  class an overload. Known limitation: a Scala subclass overriding such a member is callable from Scala, not from
  Kotlin code that uses the host descriptor (AbstractMethodError); document it.

## Predictions falsified or sharpened by measurement

1. "3.3.9 does not assert in the backend": falsified. `Bad superClass for class Collectors` is thrown on 3.3.9 too
   when a call is generated, and the 3.3.9 whole-surface check fails 48 of 79 members.
2. Seed fixture bug: the generic extension `Registry.listOf` in the closed attempt's fixture calls itself and gives a
   `StackOverflowError` at run time; that is why its consumer never called the extensions. The real fixtures must call
   `kotlin.collections.listOf`.
3. Return position at baseline fails differently from the others: `value label is not a member of Registry` (the
   half-defined class has no members), not `Found/Required`.
4. Companions were treated as "reached through the owner, not detected" by the closed attempt; measured: they already
   work end to end and need no change.
5. Returned objects come back as the Scala module singleton (`X$.MODULE$`), not the host `INSTANCE`; members still
   reach the host. Identity against the host instance is not preserved.

## Deviations from Plan

- Hand-built emulation instead of editing the emitter (the plan forbids `src/main` edits); the emulation method is
  described in the spike. Design B alone and the `AddOverloads` replace mode were not run separately (reasons above).
- Two extra scratch test classes (`ScratchArrowConsumerDumpTest`, `ScratchSurfaceOfJarTest`) and seven `spike-object-*`
  fixture folders exist only in the scratch worktree, uncommitted; the branch is not pushed.

## Not run

- No production emitter change, therefore no census refusal-count comparison and no whole-surface run of the full
  Arrow module list; only arrow-collectors was derived and checked.
- Cross-jar object classification in the mapper (an object defined in another jar) is untested; flagged as the main
  mapper risk.
- Kotlin line other than the default for the fixtures was not varied.

## Self-Check: PASSED

`git diff --stat origin/main -- '*/src/main/*'` is empty in the scratch worktree; the scratch branch is local only;
both planning files exist.

## Go/No-Go

**GO.** Chosen design: write the object type as `X.type` in the derived TASTY (`SINGLETONtpt` over a `TERMREF`;
owner-qualified for nested objects), and give every position that reaches host code a module-class (`X$`)
descriptor that passes `X.INSTANCE` on and returns `X$.MODULE$` for an object return: replace the facade forwarder
descriptor for top-level functions (or add it as an overload when other derived code calls the old one), and add an
overload through a new runtime-backing pass for members of real classes (a `default` bridge on interfaces). No new
unsupported-feature category; the refusal from the closed attempt is not reused. Blockers: none. Main risk: the
mapper must recognise a referenced class as an object, also across jars.

### Standing requirement (paste into the must_haves and the verify section of every follow-up plan)

Each code-changing fix PR carries a real-code fixture folder (a real .kt, a real .scala consumer, setup.properties,
expected.check) run through the shared harness, written before the fix and failing for the right reason first.

### Shared rules for every follow-up plan (paste into the plan files)

1. Test first: the fixtures or failing assertions exist and fail for the right reason before any code that makes them pass.
2. No full local test suites. Run only the single scratch test, javap, scalac or fixture you need; push and read CI for the rest.
3. No GSD identifiers (phase, plan or requirement IDs, decision keys) in any code, commit message, PR title or body, or docs outside `.planning`. Grep the diff before reporting a PR.
4. GSD agents run on Sonnet.
5. Never merge a PR; never post a GitHub comment; PRs are non-draft.
6. Everything written into the repository (commits, PRs, code comments, docs) is English.
7. Scratch work happens on a scratch branch and scratch worktree; nothing from the spike is committed outside `.planning`.

### Sized follow-up plans

Each is 2 to 3 tasks, about 50 percent context, requirement ARROW-15, and carries the standing requirement above.

- **236-02: fixtures first** (2 tasks, context about 40 percent). Objective: add the real-code fixture folders that
  fail today for the right reason. Files: new folders under `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/`
  in plugin mode and derived-jar mode, seeded from the spike folders `spike-object-type-*`, `spike-object-scope-*`,
  `spike-object-control-*`, `spike-object-companion-jar` (fixed `listOf`, no `expected.warnings`, names without any
  `spike`), plus a consumer-lane proof calling the four arrow-collectors members against the derived jar in
  `kettle-testkit` (next to `ArrowConsumerProofTest`). Done when each new fixture fails on unmodified main with the
  `Found: X.type  Required: X` or `is not a member` diagnostic, the control and companion fixtures pass, on 3.3.9,
  3.9.0 and 3.10.1.
- **236-03: model and mapper** (3 tasks, about 55 percent). Objective: a new type-reference variant for a module
  singleton (top-level and nested), chosen by the mapper when a referenced class is a Kotlin object, erased to the
  module class (`X$`, `Outer$Inner$`), pickled as `SINGLETONtpt` over `TERMREF`. Files expected:
  `kettle-model/.../scala3/Scala3Tree.kt`, `JvmErasure.kt`, `kettle-mapper/.../Scala3TypeMapping.kt`,
  `FunctionMappingErasure.kt`, `ClassDefMapping.kt`, `NestedClassRouting.kt`, the TASTY pickler in `kettle-tasty-emitter`.
  Includes the cross-jar object classification and a guard that companions, `Unit` and `Nothing` do not enter the path.
  After this plan alone the failure mode is `NoSuchMethodError` (design A alone); the fixtures stay red until 236-04.
- **236-04: emitter and runtime backing** (3 tasks, about 60 percent). Objective: facade forwarders whose descriptor uses
  the module class, pass `X.INSTANCE` to the host, return `X$.MODULE$` for an object return; a new runtime-backing pass
  adding the module-class overload to host class members (and a `default` bridge on host interfaces) modelled on
  `OperatorAliasRuntimeBacking` and `DefaultForwarderRuntimeBacking`; fall back to keeping the old facade descriptor as an
  overload if another derived call site uses it. Files expected: `KettleClassFileWriter.kt`, `ModuleMapping.kt`,
  a new `...RuntimeBacking.kt`, the backing registry. Done when the 236-02 top-level and member fixtures pass in both modes
  on all three legs.
- **236-05: scope extensions** (2 tasks, about 40 percent). Objective: nested objects, data objects, interface-implementing
  objects and overridden members (interface `default` bridge) driven by the fixtures from 236-02; document the
  Scala-override-not-callable-from-Kotlin limitation. Files: the same mapper and backing files plus
  `docs/guide/unsupported-constructs.md` only if an existing statement is now wrong.
- **236-06: Arrow re-measurement and docs** (2 tasks, about 40 percent). Objective: re-run the Arrow census on 3.3.9, 3.9.0
  and 3.10.1: the four arrow-collectors members are emitted and called, the whole-surface scalac check of arrow-collectors
  completes on 3.9.0 and 3.10.1 with 0 failed members (the 2 type-alias failures on 3.3.9 are pre-existing and are only
  required not to grow), census refusal count does not rise, no new unsupported-feature category. Update the guide only
  where object types are now supported; remove nothing that the closed attempt added because it was never merged.
