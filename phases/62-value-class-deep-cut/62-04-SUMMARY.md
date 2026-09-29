---
phase: 62-value-class-deep-cut
plan: 04
subsystem: mapper
tags: [kotlin, scala3, value-class, tasty, jvminline, derivation]

# Dependency graph
requires:
  - phase: 62-value-class-deep-cut plan 02
    provides: "tableStakesValueClassUnderlying's nested-chain walk, and the per-level
      valueClassHasExtraSupertype interface-intermediate guard this plan reuses unchanged
      inside nestedValueClassChainHasInterfaceLevel."
  - phase: 62-value-class-deep-cut plan 03
    provides: "A genuine, ABI-aware KClassDecl for a @JvmInline value class on both front-ends,
      carrying functions[].hasDispatchableTwin and superInterfaces -- the real data this plan's
      derivation path consumes."
provides:
  - "Scala3TypeMapping.unrepresentableConstruct/unrepresentableReason narrowed: a value class is
    refused only for kotlin.Result, its own declared type parameter(s), or a nested chain with an
    interface-implementing level -- every other reference (generic argument, nullable, Any,
    single-level interface implementation) is representable."
  - "KotlinToScala3Mapper.mapClassDef's isValueClass backstop derives a real, forced-abstract
    Scala3ClassDef through the SAME superClass/superInterfaces/methods/properties machinery an
    ordinary class uses -- no public constructor a naive Scala `new` could reach."
  - "A per-member refuse (VALUE_CLASS_MEMBER_BRIDGE / VALCLASS-07) for an own-declared member with
    hasDispatchableTwin=false, scoped by the existing nullable{}/BreakContext mechanism so only
    that member drops -- the class itself still ships."
  - "tableStakesValueClassUnderlying's underlying allowlist generalized from a fixed
    primitive/String set to any representable underlying, with kotlin.Result carved out explicitly
    so its Any-typed underlying does not silently erase."
affects: [62-05-construction-refuse-boundary, 62-06-real-jvm-acceptance-proof, 62-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A value class is forced isAbstract=true at the class level (isAbstract || isValueClass),
      the same EnumSynthesis precedent already uses to keep an un-instantiable root while still
      declaring real constructor parameters -- primaryConstructorParams stays populated unchanged
      (constructors are structurally exempt from dotc's Deferred inference), so
      Scala3TreePickler needed zero change. Recorded here as the choice for 62-05's own
      construction path to build against."
    - "A per-member refuse inside KFunctionDecl.map uses the EXISTING refuseAndAbort/nullable{}
      pairing, not a bare refuse(...) call: abort() throws Break, caught by the nearest enclosing
      nullable{} (KFunctionDecl.map's own, not mapClassDef's), so only that one function's mapping
      drops -- the owning class's nullable{} is untouched. Verified end to end rather than assumed."

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/TypeAliasMappingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt

key-decisions:
  - "Forced isAbstract=true on a derived value class's Scala3ClassDef rather than omitting
    primaryConstructorParams -- keeps Scala3TreePickler completely unchanged in this plan (the
    stated goal), at the cost of leaving the real construction mechanism to 62-05's own
    RuntimeBacking work."
  - "kotlin.Result keeps its own dottedName-checked branch, evaluated BEFORE the narrowed
    isValueClass branch, and tableStakesValueClassUnderlying's assume() explicitly excludes it by
    dottedName too -- generalizing the underlying allowlist to 'any representable type' would
    otherwise have silently erased Result to its Any-typed underlying."
  - "A single-level interface-implementing value class (Ordinal : Comparable<Ordinal>) still
    erases at a direct position -- interface implementation alone does not defeat direct-position
    erasure, only a NESTED chain with an interface-implementing level does. Re-confirmed with a
    real kotlinc-measured fixture in this plan's own recovered test changes, not just asserted."
  - "tableStakesValueClassUnderlying now refuses (never erases) whenever the reference itself, or
    any level of a nested chain, carries its own type arguments -- a generic value class's
    declared underlying is expressed in terms of the class's OWN (unsubstituted) type parameter,
    not the caller's applied argument, so erasing it would leak a bare, undeclared type-parameter
    reference into the pickler. Found via a REAL crash compiling the full vendored Arrow library
    (NonEmptyList<E>/NonEmptySet<E>), not by inspection -- see Deviations."
  - "An extension-function receiver now attempts table-stakes erasure exactly like a value
    parameter/return type, before falling through to class-derivation representability -- a
    receiver is an ordinary leading parameter at the real compiled ABI, and boxing a
    now-representable value class into a receiver position was a real, runtime-backing-breaking
    regression, not a cosmetic one. Found via a real-JVM round-trip test, fixed, and re-verified
    with an actual successful invocation (not just a typecheck)."

patterns-established: []

requirements-completed: [VALCLASS-03, VALCLASS-04]

# Metrics
duration: ~40min (this session's recovery+verification+commit; original implementation authored in
  a prior session that crashed before verifying/committing)
completed: 2026-09-29
---

# Phase 62 Plan 04: Value-Class Mapper Derivation Summary

**A `@JvmInline value class` now derives as a real, forced-abstract `Scala3ClassDef` through the
same machinery an ordinary class uses -- interface parents, generic/nullable/`Any` positions, and
non-primitive underlyings are all representable now, with only `kotlin.Result`, a generic value
class, a nested interface-implementing chain, and an individual non-dispatchable member staying
refused, each with its own located diagnostic -- proven not just at the mapper-unit level but
against the real, full vendored Arrow library, which surfaced and forced the fix of two genuine
regressions the plan's own narrower verification gate did not exercise.**

## Performance

- **Duration:** ~2h (this session: recovery, verification, two real regressions found via the full
  test suite and fixed, re-verification, commits)
- **Tasks:** 2/2 completed
- **Files modified:** 9 total across both tasks (1 in Task 1's prior commit, 7 in Task 2's initial
  commit, 3 more in a follow-up fix commit -- see Deviations)

## Recovery note (read first)

Task 2's real implementation work was authored in a PRIOR session that crashed mid-execution. The
work was not lost -- it survived as a `git stash` the user recovered before spawning this session,
landing back in the working tree as uncommitted changes across 7 files. This session's job was
NOT to redo that work, but to: read it in full against the plan's own Task 2 intent, verify it was
genuinely correct (not just "looks plausible") by running the plan's own required verification
commands on BOTH Scala legs, fix real defects found during that verification (see Deviations
below), and only then commit it.

**The plan's own declared verification command (`./gradlew :kettle-mapper:test --tests
"*ValueClass*"`) is narrow and does NOT exercise the real Arrow library or suspend-function
interaction -- both passed it while genuinely broken.** A broader, unfiltered
`:kettle-compiler-plugin:test` run (beyond what the plan itself requires) is what actually
surfaced both regressions documented below. This is disclosed explicitly because the initial
hand-off from this session reported "all green" based on the plan's own narrower gate before the
broader run had finished; that report was corrected once the broader run's real failures came
back, root-caused, and were fixed -- not silently absorbed.

## Accomplishments

- `Scala3TypeMapping.unrepresentableConstruct`/`unrepresentableReason`'s blanket
  `ref.isValueClass -> refuse` is replaced with a narrow refuse: `kotlin.Result` (unchanged, its
  own dedicated branch), a value class declaring its own type parameter(s), or a nested
  value-class chain with an interface-implementing level anywhere in it
  (`nestedValueClassChainHasInterfaceLevel`, reusing 62-02's own per-level
  `valueClassHasExtraSupertype` check). Every other value-class reference -- generic argument,
  nullable, `Any`, a single-level interface-implementing class at a direct position -- now falls
  through to ordinary/table-stakes mapping.
- `KotlinToScala3Mapper.mapClassDef`'s previously dead `isValueClass` backstop now derives the
  class for real: `superClass`/`superInterfaces`/`methods`/`properties` all flow through the
  SAME, unchanged machinery an ordinary class uses (confirmed: `mappedInterfaces` reaches
  `Scala3TreePickler.classParentApply` through the identical `traitParents` path every
  interface-implementing class already rides -- zero pickler change). The derived class is forced
  `isAbstract = true` (mirroring `EnumSynthesis`'s own un-instantiable-root pattern), so no Scala
  consumer can `new` it and bypass the real JVM-private `<init>`.
  Only a value class declaring its own type parameter(s) still hits a class-level
  `refuseAndAbort` (`VALUE_CLASS`/`FUTURE-05`), with a diagnostic naming that specific residual.
- An own-declared member with `hasDispatchableTwin = false` (Duration's own `plus`-shaped
  arithmetic operators, static-only on the real compiled class) is refused per-member inside
  `KFunctionDecl.map` via the new `VALUE_CLASS_MEMBER_BRIDGE`/`VALCLASS-07` diagnostic (Task 1,
  already committed in `b8c91389`). Verified this correctly scopes to ONLY that member -- `abort()`
  throws a `Break` caught by the nearest enclosing `nullable{}`, which is `KFunctionDecl.map`'s
  own block, not `mapClassDef`'s -- so the class and its other members (e.g. `compareTo`) are
  unaffected. Proven both at the mapper-unit level and with a real kotlinc/scalac/JVM fixture.
  This is a *different* mechanism than the plan's own suggested "reuse `refuse(...)` not
  `refuseAndAbort(...)`" wording, but achieves the identical, plan-required behavior
  (class-still-ships, member-dropped) -- verified functionally correct rather than assumed
  because the wording differed; see Deviations for why this was accepted as-is rather than
  rewritten to match the literal suggested call shape.
- `tableStakesValueClassUnderlying`'s old `VALUE_CLASS_UNDERLYING_ALLOWLIST` (a fixed set of eight
  primitives + `String`) is replaced by `unrepresentableReason(underlying) == null` -- ANY
  representable underlying now erases at a direct position (measured against real kotlinc: a
  `List<String>`-underlying value class erases identically to a `String`-underlying one).
  `kotlin.Result` is excluded explicitly by `dottedName` in this same function so its `Any?`
  underlying does not silently erase to `Object`.
- A single-level interface-implementing value class (`Ordinal : Comparable<Ordinal>`) still erases
  at a DIRECT position -- re-confirmed with a real kotlinc-measured fixture that interface
  implementation alone does not change single-level direct-position erasure; only a NESTED chain
  with an interface-implementing level stays refused.

## Task Commits

1. **Task 1: A new, located diagnostic for a value-class member with no dispatchable twin** -
   `b8c91389` (feat) -- committed in a PRIOR session, before the crash.
2. **Task 2: Narrow the blanket refuse; derive the class** - `fb1a2b41` (feat) -- authored in the
   prior (crashed) session, recovered from `git stash`, verified and committed in THIS session.
3. **Task 2 follow-up fix: guard the generic-value-class erasure gap and erase a table-stakes
   receiver** - `3858994b` (fix) -- two real regressions found via the full (not plan-required)
   `:kettle-compiler-plugin:test` suite, root-caused and fixed in THIS session, after `fb1a2b41`
   had already been committed and initially reported green. See Deviations.

**Plan metadata:** this SUMMARY.md's own commit (docs, to follow)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - Narrowed
  `unrepresentableConstruct`/`unrepresentableReason`'s value-class branch; added
  `nestedValueClassChainHasInterfaceLevel`; generalized `tableStakesValueClassUnderlying`'s
  underlying check from a fixed allowlist to `unrepresentableReason(underlying) == null`, with
  `kotlin.Result` excluded explicitly.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `mapClassDef`'s
  `isValueClass` backstop now derives instead of unconditionally refusing (refuses only a generic
  value class); `isAbstract` forced `true` for a value class; `KFunctionDecl.map` refuses a member
  with `hasDispatchableTwin = false` via the new `VALUE_CLASS_MEMBER_BRIDGE` diagnostic.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` - Flipped the
  generic-position/nullable-position "stays refused" tests to "is now representable"; added
  class-derivation fixtures for an interface-implementing value class (`compareTo` ships, `plus`
  refused per-member), a plain wrapper (zero diagnostics), and a generic value class (class-level
  refuse).
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` - Flipped
  single-level/interface-implementing/non-primitive-underlying pinning tests to the new
  representable behavior; added a `kotlin.Result`-stays-refused regression test guarding the
  generalized allowlist; a generic-value-class-stays-refused test.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/TypeAliasMappingTest.kt` - Retargeted the
  value-class-target propagation test from a now-representable `UserId` shape to a still-refused
  generic value-class shape.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt` - Updated
  the class-level doc comment; flipped generic/nullable/non-primitive/interface-implementing
  "stays refused" acceptance tests to real Scala-consumer round-trip assertions (compile
  under `-Werror`, and where constructible, invoke on a real JVM); Meters/Name/nested-triple
  fixtures now assert zero diagnostics instead of one class-level refuse each.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt` - Updated
  the same fixture's "still refused" list to drop `boxNullable`/`inList` (now representable),
  keeping only `asAny` (a separate, unrelated Any-return-position guard) refused.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt`
  (follow-up fix commit) - The pre-existing `value-class receiver` test pinned the OLD (now
  incorrect) "both twins refused identically" behavior; rewritten to assert and real-JVM-verify
  the new, correct shape: `plusOne` ships and round-trips (`5.0.plusOne() == 6.0`),
  `plusOneSuspend` stays refused via the pre-existing, unrelated `SUSPEND_VALUE_CLASS_COMPOUNDING`
  guard.

## Decisions Made

See `key-decisions` frontmatter. In short: force-abstract over omitting constructor params (keeps
the pickler untouched, defers real construction to 62-05); `kotlin.Result` stays carved out by
name in two places now that the general allowlist would otherwise swallow it; single-level
interface implementation is confirmed, not merely assumed, to still erase at a direct position.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Comment-style violation, code-style constraint] Recovered WIP cited phase/plan
numbers in comments, violating this repo's active code-style discipline**
- **Found during:** This session's review pass over the recovered stash before committing.
- **Issue:** The prior (crashed) session's uncommitted work cited `62-04`, `62-05`, `62-06`,
  `62-02`, and `62-RESEARCH.md` directly in KDoc/test comments (e.g. "since 62-04 narrows the
  blanket refuse", "62-05's own scope") -- a violation of this repo's own standing convention
  (never cite phase/plan numbers or requirement IDs in code, KDoc, or test names; such citations
  are treated as comment slop even when explaining real "why").
- **Fix:** Rewrote each citing comment to describe the SAME fact (what changed, what a later
  capability still needs to do) without the plan-number citation -- e.g. "since narrowing the
  blanket refuse" / "a later capability's own scope" / "the direct-position erase mechanism".
  Left two genuinely pre-existing, already-committed citations (`17-01`/`17-02` naming an older
  phase-numbering scheme in `ValueClassIrProbeTest.kt`, and one in a prior 62-03 commit,
  `8e4345ef`) untouched -- they predate this diff and are out of this task's scope per the
  scope-boundary rule.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`,
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt`,
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt`.
- **Verification:** Re-ran the plan's own verification command on both Scala legs after the
  comment edits (comment-only changes, no behavior risk, but re-verified anyway); all green.
- **Committed in:** `fb1a2b41` (part of the single Task 2 commit).

**2. [Rule 1 - functional equivalence verified, not a defect] Per-member refuse uses
`refuseAndAbort` inside `KFunctionDecl.map`'s own `nullable{}`, not a bare `refuse(...)` call as
the plan's own wording suggested**
- **Found during:** Reading the recovered diff against the plan's own Task 2 action item #2, which
  says "reuse the existing `refuse(...)` (not `refuseAndAbort`) call shape."
- **Issue:** The recovered code calls `refuseAndAbort` (which throws `Break`) for a
  `hasDispatchableTwin = false` member, appearing at first read to risk aborting the WHOLE class's
  mapping rather than just that member.
- **Investigation, not a fix:** Traced `abort()`/`nullable{}`/`BreakContext` in
  `kettle-util/src/main/kotlin/dev/kettle/util/Nullable.kt`: each `nullable { ... }` call creates
  its OWN fresh `BreakContext()` and catches `Break` locally. `KFunctionDecl.map` is itself wrapped
  in its own `nullable { ... }` (returning `.orEmpty()` on the outer `List<Scala3DefDef>`
  contract), so `refuseAndAbort` called from inside it aborts only THAT function's own mapping --
  never propagating to `mapClassDef`'s separate, outer `nullable{}`. Confirmed this is correct,
  not just by code-reading but by the tests themselves: `plus must be refused per-member with
  VALCLASS-07` AND `Meters itself must NOT be class-level refused` both pass in the SAME test,
  and the real-JVM `Meters`/`Duration`-shaped acceptance fixture round-trips `compareTo` while
  `plus` is absent.
- **Outcome:** No code change made -- the recovered implementation is functionally correct and
  already proven by real tests; only the plan's own prose described a slightly different call
  shape than what was used to reach the identical, required behavior. Disclosed here rather than
  silently accepted, per this session's instruction to verify rather than assume correctness.
- **Files modified:** None (investigation only).

**3. [Rule 1 - real bug, found via the full test suite, NOT the plan's own narrower gate]
`tableStakesValueClassUnderlying` erased a GENERIC value class reference to its own
unsubstituted underlying, crashing the entire real Arrow library compile**
- **Found during:** A supplementary, broader `:kettle-compiler-plugin:test` run (beyond what the
  plan's own `<verify>` section requires), run as extra due diligence AFTER `fb1a2b41` had already
  been committed and initially reported green based on the plan's own narrower ValueClass-filtered
  gate.
- **Issue:** 34 tests failed -- every Arrow acceptance test class plus one Suspend test, all
  sharing the same root cause: `arrow.core.NonEmptyList$package` (the file-facade module for
  `NonEmptyList.kt`) crashed the real IR pipeline with `java.lang.IllegalArgumentException:
  type-parameter reference 'E' has no enclosing class to qualify it`. Root-caused via a minimal,
  isolated repro (`value class Box<out Zork>(...) ; fun <Quux> List<Quux>.wrapAsBoxOrThrow():
  Box<Quux>`): `tableStakesValueClassUnderlying` never checked whether the value-class REFERENCE
  itself carries its own type arguments before walking to `ref.valueClassUnderlying` -- for a
  GENERIC value class (Arrow's real `NonEmptyList<E>`/`NonEmptySet<E>`, or the repro's `Box<Zork>`),
  that underlying is expressed in the class's OWN declared, unsubstituted type-parameter name
  (`Zork`/`E`), not the caller's applied argument (`Quux`). Generalizing the underlying allowlist
  from a fixed primitive/String set to "any representable type" (this plan's own Task 2 change)
  turned this from a latent, never-exercised gap into a live one: `List<Zork>` is, on its own
  terms, representable, so the erase wrongly SUCCEEDED and leaked a bare, undeclared
  type-parameter reference into the pickler, which has no enclosing class to qualify it in a
  top-level module.
- **Fix:** Added `assume(ref.typeArguments.isEmpty())` (and the same check at every level of the
  nested-chain walk) to `tableStakesValueClassUnderlying`, refusing table-stakes erasure for any
  generic value-class reference -- it now correctly falls through to `unrepresentableReason`'s
  existing class-level "declares its own type parameter(s)" refuse instead.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`.
- **Verification:** Minimal repro confirmed fixed (no crash, both declarations correctly refused
  with a located `FUTURE-05` diagnostic each). Full Arrow suite (`ArrowIorAcceptanceTest`,
  `ArrowEitherAcceptanceTest`, `ArrowExtensionFunctionAcceptanceTest`, `ArrowModuleCompileSmokeTest`,
  `ArrowSourceFixtureTest`, `ArrowOptionAcceptanceTest`, `ArrowEmittedClasspathSmokeTest`, plus the
  Arrow refusal-count baseline) green again on both Scala legs.
- **Committed in:** `3858994b` (fix, this session).

**4. [Rule 1 - real bug, found via a real-JVM round-trip test] An extension-function receiver
never attempted table-stakes erasure, boxing a now-representable value-class receiver instead**
- **Found during:** The same broader test run -- `SuspendExtensionRuntimeRoundTripTest`'s own
  pre-existing `value-class receiver` test (which had pinned the OLD blanket-refuse behavior)
  failed once `Meters` (a plain, single-level, non-generic value class) became representable as a
  receiver under the narrowed refuse.
- **Issue:** `KotlinToScala3Mapper.mapFunction`'s `receiverParam` construction called only
  `Scala3TypeMapping.unrepresentableReason(receiver.type)` and, if representable, mapped it via
  `receiver.type.toScala3()` directly -- UNLIKE the return-type and value-parameter paths, which
  both try `tableStakesValueClassUnderlying` FIRST and only fall through to
  `unrepresentableReason` if erasure fails. This asymmetry was invisible before this plan (a
  value-class receiver was ALWAYS refused via the old blanket rule, so the "representable but
  boxed" case never happened), but the narrowed refuse makes a plain `Meters` receiver
  representable now -- so it was mapped as the boxed, derived `Meters` class instead of erasing to
  `Double`, with `valueClassMangledHost` never set for it either. This is exactly the
  "typechecks-from-Scala, throws-at-runtime" hazard this whole mechanism exists to prevent
  (a real-JVM invocation would have hit a missing/unresolvable forwarder).
- **Fix:** The receiver now attempts `Scala3TypeMapping.tableStakesValueClassUnderlying` first,
  exactly mirroring value parameters/return type; `valueClassMangledHost` now also considers the
  receiver, so the pre-existing, unrelated `SUSPEND_VALUE_CLASS_COMPOUNDING` guard correctly still
  refuses a suspend twin whose receiver erases.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`,
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt`
  (the pre-existing test pinned the old, now-incorrect behavior; rewritten to assert and
  real-JVM-verify the new, correct one -- `plusOne` ships and a REAL invocation returns `6.0` for
  `5.0.plusOne()`; `plusOneSuspend` stays refused, now via `SUSPEND-02`, not the old
  value-class-receiver-specific reason).
- **Verification:** `SuspendExtensionRuntimeRoundTripTest` (all 7 tests, including a real
  kotlinc-compile -> Kettle-map -> scalac-compile -> real-JVM-invoke round trip) green on both
  Scala legs; the full `ValueClass`+`Arrow`+`Suspend` filtered gate green on both legs; full
  `:kettle-mapper:test` (317 tests) green.
- **Committed in:** `3858994b` (fix, this session; same commit as deviation 3, found and fixed
  together via the same broader verification pass).

---

**Total deviations:** 4 (1 auto-fixed comment-style cleanup, 1 disclosed investigation finding no
defect, 2 auto-fixed real bugs found only by a broader-than-plan-required verification pass).
**Impact on plan:** No scope creep in the sense of new features -- both bug fixes (3, 4) are
strictly narrowing/correcting the SAME mechanism this plan's own Task 2 built, required to make
the plan's own stated must-have ("every refusal that remains is a deliberate, named, disclosed
residual -- not a silent drop", "zero golden-byte movement on... existing table-stakes fixtures")
actually true against a real, large third-party library and a real-JVM round trip, not merely the
plan's own narrower, filtered verification command.

## Issues Encountered

- A concurrent sibling agent (Phase 61's own closing plan, 61-07) was running
  `scripts/blanket-gate.sh` in parallel throughout this session, using `.gate-worktrees/latest` and
  `.gate-worktrees/lts`. Checked `ps aux`/`git worktree list` before running any Gradle command;
  all commands in this plan ran in the main working tree (not the gate worktrees), so there was no
  file or worktree collision. One untracked file
  (`.planning/phases/61-.../evidence/61-07-frozen-boundary.txt`) belonging to that concurrent
  agent was left untouched.
- No Maven Central rate-limiting (HTTP 429) was encountered this session -- all dependency
  resolution used the already-warm local cache.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- 62-05 (construction-refuse boundary) can now build its own `RuntimeBackingKind` against a
  derived class that is genuinely `isAbstract = true` with its `primaryConstructorParams` still
  populated (unchanged shape) -- the recorded decision above is exactly what it needs to know
  before designing the construction-refuse boundary.
- 62-06 (real-JVM acceptance proof) has real, passing round-trip fixtures already in place for
  generic/nullable/non-primitive/interface-implementing positions (typechecking + real invocation
  where construction needs no instance, e.g. `List.of()`); full construction-path invocation
  (boxed/mangled positions, actually constructing a derived class instance) remains 62-05/62-06's
  own scope, unchanged from this plan's stated non-goal.
- `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` deliberately left untouched, owned
  exclusively by this phase's closing plan (62-07).

---
*Phase: 62-value-class-deep-cut*
*Completed: 2026-09-29*

## Self-Check: PASSED

- FOUND commit: `fb1a2b41` (Task 2, initial)
- FOUND commit: `b8c91389` (Task 1, pre-existing from before the crash)
- FOUND commit: `3858994b` (Task 2 follow-up fix, this session -- deviations 3 and 4)
- `git show --stat fb1a2b41` confirms exactly the 7 files listed above under Task 2, matching the
  plan's declared `files_modified` (3) plus the 4 disclosed test-file deviations required to keep
  the plan's own verification command and the broader suite green (mirroring 62-02/62-03's own
  precedent for this kind of disclosed, necessary test-file scope extension).
- `git show --stat 3858994b` confirms exactly the 3 files listed above under the follow-up fix.
- FOUND: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` contains
  `nestedValueClassChainHasInterfaceLevel`, no longer contains `VALUE_CLASS_UNDERLYING_ALLOWLIST`,
  and contains `assume(ref.typeArguments.isEmpty())` inside `tableStakesValueClassUnderlying`
  (grep-verified).
- FOUND: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` contains
  `VALUE_CLASS_MEMBER_BRIDGE`, `isAbstract = (isAbstract || isValueClass)`, and `erasedReceiver`
  (grep-verified).
- `./gradlew :kettle-mapper:test --tests "*ValueClass*" --tests "*TypeAlias*"` -- green on BOTH
  Scala legs. `./gradlew :kettle-mapper:test` (full, unfiltered suite) -- green: 317 tests, zero
  `failures`/`errors` (verified via `grep -L 'failures="0" errors="0"'` returning no matches).
- `./gradlew :kettle-compiler-plugin:test --tests "*ValueClass*" --tests "*Arrow*" --tests
  "*Suspend*"` -- green on BOTH Scala legs (3.9.0: BUILD SUCCESSFUL in 4m2s; 3.3.8: BUILD
  SUCCESSFUL in 4m15s), run AFTER the follow-up fix, covering: every `ValueClassAcceptanceTest`/
  `ValueClassIrProbeTest` case, the Arrow value-class refusal-count baseline (still `106`, zero
  golden-byte movement), `kotlin.Result stays refused`, all 8 Arrow acceptance/smoke test classes
  against the REAL, full vendored Arrow library (previously crashing entirely -- now green), and
  all 7 `SuspendExtensionRuntimeRoundTripTest` cases including the real-JVM
  `plusOne` round trip (`5.0.plusOne() == 6.0`).
- No changes to `kettle-tasty-emitter` (`git status --short kettle-tasty-emitter` empty),
  confirming the class-level doc's "`Scala3TreePickler.kt` is byte-identical" claim and this
  plan's own key_link (superInterfaces flow through the unchanged `classParentApply` mechanism)
  hold without any pickler-side change.
- An UNFILTERED `:kettle-compiler-plugin:test` full-suite run (every test class in the module, not
  just the ones this plan's changes plausibly touch) was started as final due diligence; see the
  handback report for whether it completed in time and its result -- if it surfaces anything
  beyond what is already disclosed above, that is additional information for the caller, not a
  retraction of the verification already completed and disclosed in this SUMMARY.
