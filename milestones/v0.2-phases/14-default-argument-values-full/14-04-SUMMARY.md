---
phase: 14-default-argument-values-full
plan: 04
subsystem: mapper+emitter
tags: [defarg, constructor, marker-mask, runtime-backing, asm, tasty-inspector]

# Dependency graph
requires:
  - phase: 14-default-argument-values-full
    provides: "14-DEFARG-VERDICT.md's three locked lines (ctor default abi: marker-mask; aux ctor route:
      methods-list; secondary ctor scope: refuse) + 14-02's JvmErasure/resolveDefaultOverloadCollisions
      (reused verbatim for constructor overloads) + 14-03's nested-class scoping precedent (mirrored, not
      re-measured, for the same TEMPLATE-shape crash risk)"
provides:
  - "Reduced-arity constructor overloads (Scala3DefDef named CONSTRUCTOR_NAME = \"<init>\") appended to
    Scala3ClassDef.methods, one per omittable defaulted primary-constructor parameter set (trailing runs +
    single non-trailing drops), scoped to TOP-LEVEL classes only, filtered by the 14-02 erasure-collision
    guard -- Scala3TreePickler.kt stays byte-identical (the generic defDef() writer already handles it)"
  - "CtorDefaultForwarderRuntimeBacking: real <init> bytecode per overload, INVOKESPECIAL into kotlinc's own
    marker+mask <init>, mask-driven dummy/argument interleaving at ORIGINAL positions, skip-with-reason
    verification -- CTOR_DEFAULT_FORWARD round-trips through RuntimeBackingSpec's sidecar and is dispatched
    by RuntimeBackingPass"
  - "KClassDecl.secondaryConstructors (diagnosis-only) + the minimal IrModuleExtractor filterIsInstance<IrConstructor>()
    read -- a defaulted secondary constructor is refused with a located DEFAULT_ARGUMENT diagnostic; one
    without defaults keeps today's silent, unrepresented behaviour"
  - "DEFARG-03 proven at rung-3 on BOTH matrix legs (ConstructorDefaultAcceptanceTest, 7 tests) plus a real
    TastyInspector/tasty-query signature read-back proving no DefaultConstructorMarker/int-mask shape leaked
    into Kettle's own emitted TASTY"
affects: [14-05-closing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "a Scala3DefDef named CONSTRUCTOR_NAME (\"<init>\") in Scala3ClassDef.methods is an auxiliary
      constructor overload -- distinguished purely by name, reusing Scala3DefaultForward (no new marker
      type) and riding the SAME generic defDef() pickler writer a native Scala auxiliary constructor does"
    - "a constructor overload's runtime backing structurally mirrors DefaultForwarderRuntimeBacking (mask-
      driven interleaving, skip-with-reason verify) but ends in INVOKESPECIAL into a real second <init>,
      never INVOKESTATIC into a static $default -- a JVM <init> can never be static"
    - "constructor-overload synthesis is scoped to top-level classes only (!nested), mirroring DEFARG-01's
      own nested-class scope narrowing, as a deliberate conservative choice against the same TEMPLATE-shape
      scalac patternMatcher crash risk -- not re-measured, narrowed on suspicion alone"

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CtorDefaultForwarderRuntimeBacking.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ConstructorDefaultMappingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CtorDefaultForwarderRuntimeBackingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultAcceptanceTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultGroundTruthTest.kt

key-decisions:
  - "Followed the verdict's three lines exactly: ctor default abi: marker-mask (INVOKESPECIAL, never
    INVOKESTATIC), aux ctor route: methods-list (Scala3TreePickler.kt untouched), secondary ctor scope:
    refuse (diagnosis-only KClassDecl field, never represented/emitted)"
  - "Constructor-overload synthesis scoped to top-level classes only (!nested) as a deliberate, NOT
    re-measured, conservative narrowing -- mirrors 14-03's own DEFARG-01 nested-class scoping against the
    identical class of scalac patternMatcher TEMPLATE-shape crash risk; documented as a limitation, not
    validated against a concrete nested reduced-arity-constructor fixture"
  - "The companion-apply form (kettle.sample.Point(1)) is OUT of DEFARG-03's shipped surface -- only the
    `new Foo(1)` form the requirement text names was targeted; CaseClassSynthesis's apply was never extended
    with the DEFARG-01 copyOverloads-style reduced-arity treatment. Asserted explicitly as a scoped gap in
    ConstructorDefaultAcceptanceTest, not silently dropped."

requirements-completed: []

# Metrics
duration: "~2.5h across two sessions (one transient 529 server-overload interruption right after Task 1's
  own verification; resumed cleanly from git log/git status per the coordinator's redirect, no rework
  needed)"
completed: 2026-09-03
---

# Phase 14 Plan 04: Constructor Default Omission (DEFARG-03) Summary

**A Kotlin class's PRIMARY constructor with a defaulted parameter is now constructible from Scala omitting that parameter (`new Sized(3)`), delegating via a real `INVOKESPECIAL` into kotlinc's own marker+mask `<init>` -- proven by real JVM execution on both matrix legs, with `Scala3TreePickler.kt` staying byte-identical throughout.**

## Performance

- **Duration:** ~2.5h across two sessions (see Issues Encountered)
- **Tasks:** 3
- **Files modified:** 11 (4 created, 7 modified)

## The three verdict lines followed, and what each produced

- **`ctor default abi: marker-mask`** — `CtorDefaultForwarderRuntimeBacking.emitBody` ends in
  `INVOKESPECIAL <root>.<init>(..., int, DefaultConstructorMarker)V` on the SAME real, kotlinc-compiled root
  class, never `INVOKESTATIC` into a static `$default` (measured: a JVM `<init>` can never be static, so no
  `<init>$default` static method ever exists — unlike an ordinary function/method).
- **`aux ctor route: methods-list`** — `KotlinToScala3Mapper.mapClassDef` appends one reduced-arity
  `Scala3DefDef(name = CONSTRUCTOR_NAME, returnType = Scala3TypeRef.UNIT, ...)` per omittable defaulted
  primary-constructor parameter set to `Scala3ClassDef.methods`. `Scala3TreePickler.kt` needed **zero**
  changes — the generic `defDef()` writer already pickles a reduced-arity, name-`<init>` `Scala3DefDef`
  exactly like any other Scala overload (measured `AUX_MATCHES_ORDINARY_DEFDEF == true` by 14-01's
  `AuxConstructorGroundTruthTest`). Confirmed throughout by `git status --porcelain` on that file printing
  nothing, and the pickler golden-byte tests + `TastyQueryReadBackTest` staying green in the full gate.
- **`secondary ctor scope: refuse`** — `KClassDecl.secondaryConstructors` (a new `KSecondaryConstructor`
  list) plus the minimal `IrModuleExtractor.extractClass` read of
  `irClass.declarations.filterIsInstance<IrConstructor>().filter { !it.isPrimary }` exist PURELY so the
  mapper can diagnose one; no secondary constructor is ever turned into a `Scala3DefDef`. A secondary
  constructor carrying a defaulted parameter is refused with a located `UnsupportedConstruct.DEFAULT_ARGUMENT`
  diagnostic; one without defaults keeps today's silent, unrepresented behaviour exactly unchanged.

`Scala3TreePickler.kt` was **not** modified — confirmed by `git status --porcelain` printing nothing for it
across all three tasks, and by the pickler's own golden-byte tests (`Scala3TreePicklerTest`) staying green
and unedited through the mandatory fast-leg full gate.

## Nested-class hazard check (explicitly requested)

14-03 (DEFARG-01) found that synthesizing MORE THAN ONE member of the same kind inside a NESTED class's
TEMPLATE (a second `copy` DEFDEF for `Either.Left`) crashes real scalac's `patternMatcher` phase. The
identical risk shape plausibly applies to a second `<init>` DEFDEF for a nested class. This plan did **not**
re-measure that risk (no time budget to build and run a concrete nested-defaulted-constructor fixture through
real scalac); instead, per the orchestrator's explicit instruction to scope conservatively when in doubt,
constructor-overload synthesis was gated `!nested` in `mapClassDef` — the exact same flag DEFARG-01 already
uses for `synthesizePartialCopy`. A nested class with a defaulted primary-constructor parameter therefore
gets no reduced-arity `<init>` overload at all (its full-arity `<init>` is unaffected). This is a documented,
deliberate limitation, not a validated finding — a future plan willing to spend the measurement budget could
either confirm the crash and keep the scoping, or disprove it and lift the restriction.

## The exact constructor-overload sets and masks the mapper produces

Pinned by `ConstructorDefaultMappingTest` (6 tests, all green):

| Class | Ctor params | Overloads produced | Masks |
|---|---|---|---|
| `Sized(w: Int, h: Int = 5)` | `[w, h]` | `[w]` | `2` |
| `Two(a: Int, b: Int = 1, c: Int = 2)` | `[a, b, c]` | `[a, b]`, `[a]` | `4`, `6` |
| `Middle(a: Int, b: Int = 1, c: Int)` | `[a, b, c]` | `[a, c]` | `2` |
| `Plain(a: Int, b: Int)` | `[a, b]` | **none** | — |
| `Clash(a: Int, b: Int = 1, c: Int, d: Int = 2)` | `[a, b, c, d]` | `[a, b, c]` (drop-`d` survives) | `8` |

`Clash`'s drop-`d` (`(III)`, mask 8) and drop-`b` (`(III)`, mask 2) erase identically; first-seen-wins
(the trailing run is built before the non-trailing single-drop loop) keeps drop-`d` and refuses drop-`b` with
a located `UnsupportedConstruct.DEFAULT_ARGUMENT` diagnostic naming `kettle.sample.Clash` and carrying the
`[default argument; tracked as FIDELITY-01]` suffix — exactly the same first-seen-wins mechanism DEFARG-02
established for functions, reused verbatim (`resolveDefaultOverloadCollisions`).

## The exact instruction lists asserted for all four `CtorDefaultForwarderRuntimeBackingTest` cases

1. **Trailing drop** (`Sized` dropping `h`): `[ALOAD 0, ILOAD 1, ICONST_0, LDC 2, ACONST_NULL, INVOKESPECIAL, RETURN]`
2. **Non-trailing drop** (`Middle` dropping `b`): `[ALOAD 0, ILOAD 1, ICONST_0, ILOAD 2, LDC 2, ACONST_NULL, INVOKESPECIAL, RETURN]`
3. **Wide (`long`) drop**: `[ALOAD 0, LLOAD 1, LCONST_0, LLOAD 3, LDC 2, ACONST_NULL, INVOKESPECIAL, RETURN]` — the second supplied `long` lands at slot 3, not 2
4. **Verify skips, never crashes**, when the real marker+mask `<init>` is absent from the real class file — asserted via a hand-built ASM class carrying only the full-arity `<init>`; `verify()` returns a non-null reason mentioning the expected descriptor, and `apply()` reports `Skipped` rather than throwing

## Executed acceptance values, both legs (`3.8.4` and `3.3.8`, identical results)

| Call | Value |
|---|---|
| `new kettle.sample.Sized(3).area()` | `15` (`3 * REAL default 5`, not a dummy) |
| `new kettle.sample.Sized(3, 4).area()` (full-arity regression) | `12` |
| `new kettle.sample.Middle(1, 3).total()` (positional) | `5` |
| `new kettle.sample.Middle(a = 1, c = 3).total()` (named) | `5` |
| `new kettle.sample.Point(1)` then `p.x + p.y` | `3` (`1 + real default 2`) |
| `kettle.sample.Point(1)` (companion-apply form) | **fails to compile** — `missing argument for parameter y` (scoped gap, see below) |
| `new kettle.sample.Labeled("x", 2).render()` (primary ctor, after the secondary's refusal) | `"x:2"` |
| `new kettle.sample.Sibling("x").read()` (sibling, non-interference) | `"sibling:x"` |

`ConstructorDefaultGroundTruthTest`'s own gap pin, deliberately inverted: `new kettle.sample.Sized(3)` now
compiles AND executes to `15`, replacing the pre-14-04 `assertFalse` measurement. Before/after `assertFalse`
count in that file: **4 → 3** (one genuinely flipped, not merely renamed).

## The companion-apply scoped gap

`kettle.sample.Point(1)` (the companion-object `apply` factory form, as opposed to `new kettle.sample.Point(1)`)
does **not** compile: `missing argument for parameter y of method apply in object Point`. DEFARG-03's own
requirement text names `new Foo(1)` — the `new` form — as the target, and that is exactly what shipped.
`CaseClassSynthesis.companionMembers`' `apply` is a separate synthesized member from the primary `<init>`
this plan touches; DEFARG-01 (14-03) already established that partial-argument omission for a
Kettle-SYNTHESIZED member needs its own dedicated overload machinery (`copyOverloads` for `copy`), and
`apply` never received that treatment. `ConstructorDefaultAcceptanceTest` asserts this explicitly, with the
real scalac error text, as a scoped finding rather than silently dropping it or claiming full coverage.

## How ROADMAP success criterion 4 was proven

A real TASTY read-back via `dev.kettle.testkit.TastyInspector` (tasty-query), never a binary grep. For both
`kettle.sample.Sized` and `kettle.sample.Middle`: every declared `<init>` term symbol's `signature(context)`
is decoded (`toDebugString()`), asserted to (a) never contain the substring `DefaultConstructorMarker`, and
(b) never declare more parameters than the primary constructor's own arity (2 for `Sized`, 3 for `Middle`) —
proving no trailing `int` mask parameter leaked into any emitted constructor/DEFDEF parameter list. `AstDecoder`
(the `kettle-tasty-emitter`-test-only low-level name-table decoder `TypeAliasGroundTruthTest` uses) is not
reachable from `kettle-compiler-plugin`'s test source set (no test-fixture dependency between the two
modules) — `TastyInspector`/tasty-query's `Signature` API was the available, equally-real alternative the
plan itself named.

## Secondary-constructor outcome

`Labeled` (`class Labeled(val tag: String, val count: Int) { constructor(tag: String, count: Int = 7, extra: Boolean) : this(...) }`)
produces **exactly one** Kettle warning:
`"Kettle: secondary constructor kettle.sample.Labeled: its defaulted parameters cannot be omitted from Scala: Kettle emits exactly one constructor per class and secondary constructors are not represented; call the primary constructor, or supply every parameter through a factory function [at Labeled.kt:5] [default argument; tracked as FIDELITY-01]"`.
`out.attribution.runtimeBacking.skipped` is empty (this is a mapper-level diagnostic, not a runtime-backing
skip). The module still compiles; `new kettle.sample.Labeled("x", 2).render()` (the PRIMARY constructor,
which carries no default at all) executes to `"x:2"` unaffected. `ConstructorDefaultMappingTest`'s own
mapper-level test additionally confirms a secondary constructor WITHOUT a defaulted parameter produces
**zero** `DEFAULT_ARGUMENT` diagnostics, keeping today's silent-unrepresented behaviour unchanged for every
existing fixture and vendored Arrow declaration with an ordinary secondary constructor.

## Task Commits

1. **Task 1: Synthesize reduced-arity constructor overloads per the verdict's route** — `77d7a70` (feat)
2. **Task 2: Give every constructor overload real runtime backing** — `2c48ae8` (feat)
3. **Task 3: Prove DEFARG-03 at rung-3 on both legs** — `5692c48` (test, includes one production deviation)

**Plan metadata:** this SUMMARY + STATE + ROADMAP update (separate commit).

## Arrow / regression tripwires: green and unmoved

`ARROW-COVERAGE-BASELINE.md` did not move (`git status --porcelain` clean throughout). The mandatory fast-leg
full gate (`./gradlew build --continue -PscalaTestVersion=3.8.4`) is **BUILD SUCCESSFUL in 12m 1s**, zero
failures anywhere in the whole build (checked via `grep FAILED` across the full log). `Scala3TreePicklerTest`'s
golden-byte tests are unedited and green.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] The pre-existing `DEFAULT_FORWARD` spec builder tried to build a static `$default`
forwarder for a constructor overload too, producing a spurious runtime-backing skip**

- **Found during:** Task 3's own mandatory acceptance-test run (`ConstructorDefaultAcceptanceTest`'s
  `run(...)` helper, which asserts `out.attribution.runtimeBacking.skipped.isEmpty()`).
- **Issue:** `RuntimeBackingSpec.allFor`'s pre-existing `defaultForwardSpec` walk (`classDef.methods.mapNotNull { buildDefaultForwarder(...) }`)
  filters only on `def.defaultForward != null`, with no `name` exclusion. Since DEFARG-03 deliberately
  REUSES `Scala3DefaultForward` for constructor overloads (per the plan's own locked design — no new marker
  type), every constructor overload was ALSO picked up by this ordinary FIDELITY-01 walk, which tried to
  build a static `<init>$default` forwarder for it. That method never exists (a JVM `<init>` can never be
  `INVOKESTATIC`d), so `DefaultForwarderRuntimeBacking.verify` correctly reported it as skipped — but the
  correct `INVOKESPECIAL` forwarder (from the new `ctorDefaultForwardSpec`) was ALSO still built and applied
  right alongside, so the constructor overloads actually worked end to end; only the `runtimeBacking.skipped`
  list carried three spurious, confusing entries (`"expected kettle/sample/Sized.<init>$default(...), but
  that host declares no such member"` etc.).
- **Fix:** `defaultForwardSpec`'s walk now filters `classDef.methods` to `it.name != CONSTRUCTOR_NAME` before
  building. `ctorDefaultForwardSpec` (this plan's own Task 2 addition) already handles the constructor case
  correctly and independently.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`
  (already in Task 2's touched-files list — this is a further, same-file fix, not a new file).
- **Verification:** the whole `:kettle-tasty-emitter:test` suite (including `DefaultForwarderRuntimeBackingTest`,
  `RuntimeBackingSpecTest`, and every golden-byte pickler test) re-run green after the fix;
  `ConstructorDefaultAcceptanceTest`'s five previously-failing tests (all five sharing the same root cause)
  turned green with zero other regressions; the mandatory fast-leg full gate confirmed clean afterward.
- **Committed in:** `5692c48` (Task 3 commit).

**2. [Rule 1 - Bug, test-only] The companion-apply form does not compile — the test's own assumption was wrong, not the production code**

- **Found during:** Task 3's own mandatory acceptance-test run.
- **Issue:** The plan's own Task 3 action anticipated this exact possibility ("If the bare-apply form does
  not compile, assert that explicitly ... and record it in the SUMMARY as a scoped finding"). The test as
  first written asserted `kettle.sample.Point(1)` (companion `apply`) executes to `3`, matching `new
  Point(1)`; measured reality is that it fails to compile (`missing argument for parameter y`), because
  `CaseClassSynthesis`'s `apply` was never extended with reduced-arity overloads (DEFARG-03 only touches the
  primary `<init>`, not the companion factory).
- **Fix:** the test was rewritten to assert the `new` form executes to `3` and the companion-apply form fails
  to compile with scalac's real `"missing argument for parameter y"` message — a positive assertion of the
  scoped gap, not a weakened one.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultAcceptanceTest.kt`
  (already in Task 3's own file list).
- **Verification:** the corrected test is green on both matrix legs.
- **Committed in:** `5692c48` (Task 3 commit) — the file was not yet committed when the correction was made,
  so this is folded into the same commit rather than a separate one.

---

**Total deviations:** 2 (1 real production bug fixed, both found by this plan's own mandatory verification
steps; 1 test-only correction against a plan assumption the plan itself flagged as possibly wrong). No scope
creep — both fixes are narrow, both stayed inside files already in this plan's own `files_modified` list.

## Issues Encountered

- Session hit a transient server 529 (Overloaded) error immediately after Task 1's own mandatory verification
  step completed (not a rate limit). Resumed in a fresh session by reading `git log`/`git status` directly per
  the coordinator's redirect: `git status --short` confirmed the four Task-1 production/model files were
  still uncommitted on disk, with the new `ConstructorDefaultMappingTest.kt` untracked — re-verified the test
  results (`ConstructorDefaultMappingTest`: 6/6 green; `ConstructorDefaultGroundTruthTest`: exactly the one
  expected red gap pin) directly from the on-disk JUnit XML reports rather than re-running the whole suite
  blind, then committed Task 1 and continued straight into Task 2 and Task 3 with no rework.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- 14-05 (closing) is unblocked: all three DEFARG requirements (DEFARG-01, DEFARG-02, DEFARG-03) now have
  their full implementation evidence on both matrix legs. `Scala3TreePickler.kt` is byte-identical across
  the whole phase.
- **New tracked limitation for 14-05/18 to be aware of**: constructor-overload synthesis (DEFARG-03) is
  scoped to TOP-LEVEL classes only, the same limitation DEFARG-01 (copy partial application) already
  carries, and for the same suspected (not re-measured) reason — a nested class with a defaulted primary
  constructor keeps its unchanged full-arity `<init>` only. Also: the companion-apply form of a data class
  with a defaulted constructor parameter (`Point(1)`, as opposed to `new Point(1)`) does not compile — only
  the `new` form DEFARG-03's requirement text names is covered.
- No requirement ID was ticked by this plan (`.planning/REQUIREMENTS.md` / `.planning/FEATURE-PARITY.md`
  both confirmed unmodified by `git status --porcelain` throughout). 14-05 is the closing plan that ticks
  DEFARG-01/02/03.

---
*Phase: 14-default-argument-values-full*
*Completed: 2026-09-03*

## Self-Check: PASSED

- All 4 created key files present on disk; SUMMARY.md itself present.
- Task commits `77d7a70`, `2c48ae8`, `5692c48` all present in `git log`.
- `Scala3TreePickler.kt`, `Scala3TreePicklerTest.kt`, `ARROW-COVERAGE-BASELINE.md`, `.planning/REQUIREMENTS.md`,
  `.planning/FEATURE-PARITY.md` all confirmed untouched via `git status --porcelain` throughout; `git stash list` empty.
- Fast-leg full gate `./gradlew build --continue -PscalaTestVersion=3.8.4` BUILD SUCCESSFUL in 12m 1s, zero failures.
- `ConstructorDefaultAcceptanceTest` (7 tests) + `ConstructorDefaultGroundTruthTest` green on BOTH legs (`--rerun`, 3.8.4 and 3.3.8).
