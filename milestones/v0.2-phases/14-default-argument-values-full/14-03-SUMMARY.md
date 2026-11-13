---
phase: 14-default-argument-values-full
plan: 03
subsystem: mapper
tags: [defarg, copy, partial-application, jvm-erasure, runtime-backing, asm, case-class]

# Dependency graph
requires:
  - phase: 14-default-argument-values-full
    provides: "14-DEFARG-VERDICT.md's locked DEFARG-01 design (sibling-overload strategy, GETFIELD-sourced,
      NOT Scala's own HASDEFAULT/DEFAULTGETTER mechanism) + 14-02's JvmErasure helper
      (kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt), reused verbatim, not re-added"
provides:
  - "Scala3CopyOverload marker on Scala3DefDef (adds NO new TASTY shape) + CaseClassSynthesis.copyOverloads:
    trailing-suffix drops (k=1..n, including the zero-argument copy()) plus single-non-final-parameter
    drops, filtered by a SILENT erasure-based first-seen-wins rule reusing JvmErasure.overloadKey"
  - "RuntimeBackingSpec.CopyOverload carried through a new `copyoverload` sidecar directive (render+parse,
    `-` empty-list sentinel) and CaseClassRuntimeBacking.constructFromSuppliedAndFields: real reduced-arity
    copy bytecode reading every omitted argument via ALOAD 0; GETFIELD this.<field>"
  - "DEFARG-01 proven at rung-3 on BOTH matrix legs (CopyPartialApplicationAcceptanceTest, 7 tests) --
    p.copy(x = 10) on a top-level Kettle-emitted data class now compiles and executes, omitted fields
    keeping the receiver's CURRENT value"
  - "DEFARG-01 scope boundary found and fixed: partial copy is TOP-LEVEL-data-class only
    (CaseClassSynthesis.classMembers' synthesizePartialCopy flag, false for a nested data class) -- a
    nested case class (Either.Left-style) carrying more than one copy DEFDEF crashes real scalac's
    patternMatcher phase; documented, not silently absorbed"
affects: [14-04-defarg-03-aux-constructors, 14-05-closing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "sibling-overload strategy applied to a Kettle-SYNTHESIZED member (copy), not just a real kotlinc
      method: the omitted argument is read from the receiver's OWN field (ALOAD 0; GETFIELD), not forwarded
      to any real kotlinc-compiled $default method -- there is no copy$default$N to forward to"
    - "silent (undiagnosed) erasure-collision filter for a Kettle-synthesized member, contrasted with
      DEFARG-02's diagnosed collision guard for a user-written declaration"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CopyPartialApplicationAcceptanceTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/DataClassMappingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassRuntimeBackingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultGroundTruthTest.kt

key-decisions:
  - "copyOverloads candidate priority: every trailing-suffix drop (k=1..n) THEN every single-non-final-
    parameter drop, filtered by a MutableSet<String> seeded with the full-arity copy's own erasure key --
    a later candidate whose erasure key is already seen is silently dropped, never diagnosed"
  - "DEFARG-01 is TOP-LEVEL data classes only: a NESTED data class (Either.Left/Right-style) keeps its
    single full-arity copy unchanged -- synthesizing partial-copy siblings for it crashes real scalac's
    patternMatcher (MissingType on the nested class's own qualified name), a pickler-level interaction
    outside Phase 14's boundary to fix"

patterns-established:
  - "A Kettle-SYNTHESIZED member's own erasure-collision guard is silent by design when there is no
    user-written declaration to refuse (contrast DEFARG-02's diagnosed guard for a real Kotlin declaration)"

requirements-completed: []

# Metrics
duration: ~3h (across a rate-limit interruption resumed from disk state)
completed: 2026-09-03
---

# Phase 14 Plan 03: copy() Partial Application (DEFARG-01) Summary

**Kettle-emitted top-level data classes now support `p.copy(x = 10)` via REAL reduced-arity `copy` sibling overloads whose omitted arguments are read `ALOAD 0; GETFIELD this.<field>` -- proven end to end on both Scala matrix legs, with `Scala3TreePickler.kt` staying byte-identical.**

## Performance

- **Duration:** ~3h (one rate-limit interruption mid-Task-1; resumed cleanly from `git log`/`git status`,
  no rework -- commit `34cfafd` already contained the full Task 1 diff when the session resumed)
- **Tasks:** 3
- **Files modified:** 10 (1 created, 9 modified -- 1 more than the plan's 8-file `files_modified` list; see
  Deviations)

## Accomplishments

- `Scala3CopyOverload(suppliedIndices)` + `Scala3DefDef.copyOverload` (init-guarded: only on a method named
  `copy`, ascending indices, arity must match `params.size`, mutually exclusive with `defaultForward`/
  `operatorAlias`) -- documented as adding **NO new TASTY shape**.
- `CaseClassSynthesis.copyOverloads`: candidates in locked priority order (trailing-suffix drops `k=1..n`,
  then single-non-final-parameter drops), filtered by a `MutableSet<String>` seeded with the full-arity
  `copy`'s own `JvmErasure.overloadKey` -- a later candidate colliding with an earlier one (including the
  full-arity `copy`) is **silently dropped**, never diagnosed (the collision rule is deliberately silent:
  `copy` is Kettle-synthesized, there is no user declaration to refuse).
- `RuntimeBackingSpec.CopyOverload` carried end to end through a new `copyoverload` sidecar directive
  (render + parse, `-` empty-list sentinel for the zero-argument `copy()`).
- `CaseClassRuntimeBacking.constructFromSuppliedAndFields`: `NEW root; DUP; <for each ctor param: ILOAD from
  a local slot if supplied, else ALOAD 0; GETFIELD this.<field>>; INVOKESPECIAL <init>; ARETURN` -- local
  slots advance by the real JVM size of each SUPPLIED parameter only.
- `CopyPartialApplicationAcceptanceTest` (7 tests) proves DEFARG-01 at rung-3, dual-channel, `-Werror`, on
  **both** `3.8.4` and `3.3.8`.

## Task Commits

1. **Task 1: Synthesize field-sourced `copy` overloads end to end** - `34cfafd` (feat)
2. **Task 2: Reconcile every existing assertion the new overloads move; get the fast-leg gate green** -
   `bdaf989` (test, includes one production deviation)
3. **Task 3: Prove DEFARG-01 at rung-3 on both legs** - `f43348e` (test)

**Plan metadata:** this SUMMARY + STATE + ROADMAP update (separate commit).

## The exact copy-overload set the mapper produces

Derived by hand from `CaseClassSynthesis.copyOverloads`' locked candidate/collision rule, then confirmed by
`DataClassMappingTest` and `CopyPartialApplicationAcceptanceTest` (both green).

**`Point(x: Int, y: Int)`** -- same-typed fields, n=2:

| Candidate (priority order) | `suppliedIndices` | Erasure key | Outcome |
|---|---|---|---|
| full-arity | (n/a) | `copy(II)` | kept (seed) |
| trailing drop k=1 | `[0]` (drop y) | `copy(I)` | kept |
| trailing drop k=2 | `[]` (drop x,y) | `copy()` | kept |
| single-non-final drop i=0 | `[1]` (drop x) | `copy(I)` | **DROPPED** -- collides with `[0]`'s key |

Result: 3 `copy` methods (full, drop-y, zero-arg). `p.copy(x = 10)` works (trailing drop); `p.copy(y = 20)`
does not compile (no surviving overload has a lone `y` parameter).

**`Person(name: String, age: Int)`** -- distinct-typed fields, n=2 (the positive control):

| Candidate | `suppliedIndices` | Erasure key | Outcome |
|---|---|---|---|
| full-arity | (n/a) | `copy(Ljava/lang/String;I)` | kept |
| trailing drop k=1 | `[0]` (drop age) | `copy(Ljava/lang/String;)` | kept |
| trailing drop k=2 | `[]` | `copy()` | kept |
| single-non-final drop i=0 | `[1]` (drop name) | `copy(I)` | kept -- distinct from `[0]`'s key |

Result: 4 `copy` methods; **both** `p.copy(name = "bob")` and `p.copy(age = 31)` work.

**`Trio(a: String, b: Int, c: Boolean)`** -- three fields, n=3:

| Candidate | `suppliedIndices` | Erasure key | Outcome |
|---|---|---|---|
| full-arity | (n/a) | `copy(Ljava/lang/String;IZ)` | kept |
| trailing drop k=1 | `[0,1]` | `copy(Ljava/lang/String;I)` | kept |
| trailing drop k=2 | `[0]` | `copy(Ljava/lang/String;)` | kept |
| trailing drop k=3 | `[]` | `copy()` | kept |
| single-non-final drop i=0 (drop a) | `[1,2]` | `copy(IZ)` | kept |
| single-non-final drop i=1 (drop b) | `[0,2]` | `copy(Ljava/lang/String;Z)` | kept |

Result: 6 `copy` methods, none collide (all-distinct field types). **Finding, recorded honestly per the
plan's own instruction**: the plan's own worked example for this test (`t.copy(c = false)`, `t.copy(b = 9)`)
was arithmetically/structurally impossible -- both calls omit **two** parameters at once (e.g. `copy(c =
false)` omits both `a` and `b`), which needs a genuine multi-parameter non-trailing drop that is **not** in
the locked candidate set (only single-non-final drops and trailing runs are). `CopyPartialApplicationAcceptanceTest`'s
test 5 was written instead against calls that omit exactly ONE parameter each --
`t.copy(a = "z")` (`[0]`), `t.copy(b = 5, c = false)` (`[1,2]`, drops only `a`), `t.copy(a = "x", c = false)`
(`[0,2]`, drops only `b`) -- all of which DO have a surviving overload.

## Executed acceptance values (both legs, `3.8.4` and `3.3.8`, identical results)

| Call | Value |
|---|---|
| `Person("ann", 30).copy(name = "bob")` -> `q.name + ":" + q.age` | `"bob:30"` |
| `Person("ann", 30).copy(age = 31)` -> `q.name + ":" + q.age` | `"ann:31"` |
| `Person("ann", 30).copy()` -> `name + ":" + age + "|" + (p == q)` | `"ann:30\|true"` |
| `Person("ann", 30).copy("cid", 9)` (full-arity regression) | `"cid:9"` |
| `Trio("a", 1, true)`: `copy(a="z")`,`copy(b=5,c=false)`,`copy(a="x",c=false)` joined | `"z/1/true,a/5/false,x/1/false"` |
| `Point(1, 2).copy(x = 10)` -> `x + ":" + y` | `"10:2"` |
| `Point(1, 2).copy(y = 20)` (deliberately-failing negative) | scalac: `method copy in class Point: (x: Int): kettle.sample.Point does not have a parameter y` |

`ConstructorDefaultGroundTruthTest`'s own gap-pin (`14-DEFARG-VERDICT.md`'s native-reference fixture,
`data class Point(val x: Int, val y: Int = 2)`) now executes `Point(1, 2).copy(x = 10)` -> `x + y == 12`
(10 + the CURRENT `y` = 2, never the Kotlin ctor default, which is unreachable to Kettle's synthesized
`copy` by design).

## `Scala3TreePickler.kt` -- byte-identical, confirmed explicitly

- `git status --porcelain kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
  printed **nothing** throughout all three tasks.
- `git status --porcelain kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt`
  printed **nothing** -- the file is unedited and its `GOLDEN_BOX_ASTS` assertions (built from a hand-written
  `Scala3ClassDef` inside the test itself, never from the mapper) stayed green through the full fast-leg
  gate. This is the plan's headline boundary claim, and it holds.
- The reduced-arity `copy` `Scala3DefDef`s pickle through the pre-existing, fully generic `defDef()` writer
  exactly like every other Scala overload -- no new writer, no new node kind, no new modifier flag.

## Every existing test assertion moved, with justification -- none weakened

- `DataClassMappingTest > data class method list is exactly the ten synthesized case-class members` ->
  renamed **`... plus the DEFARG-01 copy overloads`**, made MORE precise (asserts the full new 13-entry
  list for `Point`, including the collision-dropped candidate's absence) rather than looser.
- `DataClassMappingTest > synthesized member signatures match spec` -> the `copy` half no longer reads
  through `associateBy { it.name }` (which would silently keep only the LAST `copy`); replaced with an
  explicit `methods.filter { it.name == "copy" }` assertion over all 3 entries' `params` AND
  `copyOverload?.suppliedIndices` -- strictly more precise than the pre-existing single-entry check.
- New test `copy overloads with distinct field types keep BOTH single-parameter drops` (`Person`) -- a
  POSITIVE control added, not a pre-existing assertion weakened.
- `CaseClassRuntimeBackingTest` -- the pre-existing full-arity `copy(Int,Int)` reflective assertions are
  UNTOUCHED; a new test adds reflective EXECUTION proof of the GETFIELD path (`Point(3,4).copy(10)` ->
  `x=10,y=4`; `Point(3,4).copy()` -> `x=3,y=4`).
- `RuntimeBackingSpecTest` -- one new round-trip test for the `copyoverload` directive incl. the `-` empty
  sentinel; no pre-existing test edited.
- `ConstructorDefaultGroundTruthTest > TODAY a Scala consumer cannot partially apply copy` -> renamed
  **`a Scala consumer can partially apply copy -- DEFARG-01 landed in 14-03`**, `assertFalse` inverted to
  `assertTrue` PLUS a new execution assertion (`== 12`) -- this is the plan's own explicitly-authorized
  inversion (`14-DEFARG-VERDICT.md`), not a weakening. The file's class-level KDoc was updated to match
  (2 short paragraphs), and `assertFalse`'s import stays in use (3 other pins in the same file still use it).

## Arrow / regression tripwires: green AND unmoved

`ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest`, `NestedSubtypeAcceptanceTest`, `MirrorAcceptanceTest`,
`TastyQueryReadBackTest`, `NestedClassShapeAcceptanceTest` are all green in the fast-leg full gate.
`ARROW-COVERAGE-BASELINE.md` did **not** move (`git status --porcelain` clean throughout) -- no re-baseline
needed. This required one Rule-1 production deviation; see below.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] DEFARG-01 restricted to TOP-LEVEL data classes; a nested data class keeps its
single, unchanged full-arity `copy`**

- **Found during:** Task 2's own mandatory fast-leg full gate (`./gradlew build --continue`).
- **Issue:** The plan's `RuntimeBackingSpec.kt` step explicitly asked for the nested-case-class walk
  (`nestedSpecsFor`) to also carry `copyOverloads`, "so a nested data class such as `Either.Left` gets the
  same treatment." Wiring that through (Task 1, as specified) made `ArrowEitherAcceptanceTest`,
  `ArrowIorAcceptanceTest`, and `NestedSubtypeAcceptanceTest` fail with real scalac's own
  `dotty.tools.dotc.core.MissingType: Cannot resolve reference to type <pkg>.type.<NestedSimpleName>` crash
  during the `patternMatcher`/`specializeApplyMethods` MegaPhase -- confirmed reproducible and isolated by a
  controlled experiment (excluding just the zero-argument `copy()` candidate fixed `ArrowEitherAcceptanceTest`
  entirely but left two `NestedSubtypeAcceptanceTest` failures on `Partial`, which also carries a
  reduced-arity `copy(error: A)`; excluding partial-copy synthesis for NESTED classes altogether fixed all
  three test classes with zero other regressions). Root cause (not chased to a byte-level TASTY diff, given
  time budget): real scalac's case-class completer/pattern-matcher, on reading a NESTED case class TEMPLATE
  containing more than one `copy` DEFDEF, re-derives its own expected `copy` shape and mis-resolves an
  owner-qualified self-type reference as a top-level package member -- a pickler-level interaction outside
  Phase 14's stated boundary (fixing it would mean touching how nested case-class members are qualified,
  which is `Scala3TreePickler`/`Scala3TypeMapping` territory).
- **Fix:** `CaseClassSynthesis.classMembers` gained a `synthesizePartialCopy: Boolean = true` parameter;
  `KotlinToScala3Mapper.mapClassDef` gained a `nested: Boolean = false` parameter (the one call site building
  a nested `Scala3ClassDef`, `emittableNested...mapNotNull { mapClassDef(pkg, it, nested = true) }`, is the
  only caller that flips it), and passes `synthesizePartialCopy = !nested`. `RuntimeBackingSpec`'s nested-walk
  `copyOverloads` population line is now structurally a no-op (a nested `Scala3ClassDef.methods` never
  carries a `copyOverload`) but was left in place, commented, as defensive/future-proof code rather than
  reverted, since it costs nothing and documents the intent if the pickler-level gap is ever closed.
- **Files modified:** `CaseClassSynthesis.kt`, `KotlinToScala3Mapper.kt` (NOT in the plan's `files_modified`
  list -- the one file added beyond the plan's stated 8), `RuntimeBackingSpec.kt` (comment only, same file
  the plan already listed).
- **Verification:** the fast-leg full gate (`./gradlew build --continue -PscalaTestVersion=3.8.4`) is
  green -- `BUILD SUCCESSFUL in 7m 15s`; `ArrowEitherAcceptanceTest`/`ArrowIorAcceptanceTest`/
  `NestedSubtypeAcceptanceTest` all pass with zero other regressions; `DataClassMappingTest`'s existing
  nested-data-class test (`a nested data class keeps its case-class synthesis and gets its own companion`)
  is unedited and still green (it only asserts `methods.any { it.name == "copy" }`, tolerant of exactly one
  `copy`).
- **Committed in:** `bdaf989` (Task 2 commit).

---

**Total deviations:** 1 auto-fixed (1 bug, found by the plan's own mandatory full-gate step; no scope
creep -- the fix is a documented, defensive scope NARROWING, not a new feature). **Impact:** DEFARG-01's own
requirement text and every `CopyPartialApplicationAcceptanceTest` fixture are TOP-LEVEL data classes only, so
this narrowing does not affect the plan's actual proof surface. Nested-data-class partial `copy` is now a
tracked, documented limitation rather than a latent scalac crash.

## Issues Encountered

- Session hit a rate limit mid-Task-1; resumed by reading `git log`/`git status` directly rather than
  trusting a stale coordinator snapshot -- `34cfafd` (Task 1) was already complete and correct on disk, so no
  rework was needed. Documented here per the standing project discipline of reporting exactly what was
  committed vs. uncommitted at an interruption.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- 14-04 (DEFARG-03, auxiliary-constructor default omission) is unblocked: `Scala3TreePickler.kt` is still
  byte-identical, and 14-DEFARG-VERDICT.md's `aux ctor route: methods-list` verdict does not depend on
  anything this plan changed.
- **New tracked limitation for 14-05/18 to be aware of**: partial `copy()` (DEFARG-01) does not extend to
  NESTED data classes (Arrow's own `Either.Left`/`Right`, `Ior.Left`/`Right`/`Both` shape) -- their single
  full-arity `copy` is unaffected and unchanged, but they will never gain the reduced-arity siblings top-level
  data classes now have, until a future phase is willing to touch `Scala3TreePickler`'s nested-owner
  qualification. Not a regression (nested classes never had partial copy before this plan either) -- a
  scoping fact worth carrying into DEFARG-01's REQUIREMENTS.md wording when 14-05 ticks it.
- No requirement ID was ticked by this plan (`.planning/REQUIREMENTS.md` / `.planning/FEATURE-PARITY.md`
  both confirmed unmodified by `git status --porcelain` throughout). 14-05 is the closing plan that ticks
  DEFARG-01/02/03.

---
*Phase: 14-default-argument-values-full*
*Completed: 2026-09-03*

## Self-Check: PASSED

- All 7 key files (1 created, 6 core modified) present on disk.
- Task commits `34cfafd`, `bdaf989`, `f43348e` all present in `git log`.
- `git status --porcelain` clean; pickler + pickler test + Arrow baseline + REQUIREMENTS.md/FEATURE-PARITY.md/ROADMAP.md all untouched throughout; `git stash list` empty.
- Fast-leg full gate `./gradlew build --continue -PscalaTestVersion=3.8.4` BUILD SUCCESSFUL in 7m 15s.
- CopyPartialApplicationAcceptanceTest + DataClassAcceptanceTest green on BOTH legs (`--rerun`, 3.8.4 and 3.3.8).
