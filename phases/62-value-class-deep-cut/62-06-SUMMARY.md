---
phase: 62-value-class-deep-cut
plan: 06
subsystem: mapper
tags: [kotlin, scala3, value-class, tasty, jvminline, real-jvm-proof, name-mangling]

# Dependency graph
requires:
  - phase: 62-value-class-deep-cut plan 04
    provides: "A value class derives as a real, forced-abstract Scala3ClassDef through the same
      superClass/superInterfaces/methods/properties machinery an ordinary class uses -- the real
      derivation this plan's fixtures exercise end to end."
  - phase: 62-value-class-deep-cut plan 05
    provides: "RuntimeBackingKind.VALUE_CLASS's synthesized companion apply forwarding to the real
      box-impl allocator -- the construction path this plan's companion-apply fixture drives from a
      real Scala consumer."
provides:
  - "Real, kotlinc+scalac+JVM-executed proof for all four VALCLASS-03/04 acceptance shapes: real
    kotlin.time.Duration interface dispatch, List<UserId> generic-position round-trip (flipped from
    FUTURE-05 refusal to SHIPPED), a nullable value-class position (both null and non-null case), an
    Any-typed position, and Scala-side construction via the companion apply -- on both Scala matrix
    legs (3.9.0, 3.3.8)."
  - "A fixed, real bug in KotlinToScala3Mapper: valueClassMangledHost incorrectly included
    return-only erasure, causing RuntimeBackingSpec to search for a name-mangled host method that
    does not exist for a return-only-erased function (mint/slugify), producing a genuine, reproduced
    NoSuchMethodError. Real-name mangling is now correctly tracked as a PARAMETER-position-only
    concept, separate from the broader (return-inclusive) flag the suspend/default-argument
    compounding refusals still conservatively use."
  - "A fixed, second real gap in Scala3TypeMapping.tableStakesValueClassUnderlying: a nullable value
    class over a REFERENCE-typed underlying (String, List<String>) now correctly erases transparently
    exactly like the non-nullable case (measured: showName-<hash>(java.lang.String), no box-impl
    involved) instead of incorrectly falling through to the boxed-nominal-class path a PRIMITIVE
    underlying genuinely needs."
affects: [62-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A value-class-mangled REAL host name is a PARAMETER-position-only fact (return type never
      participates in JVM overload resolution) -- tracked via a separate local (realHostNameMangled)
      from the broader, return-inclusive valueClassMangledHost flag the pre-existing
      suspend/default-argument compounding refusals still conservatively key on, so this fix could
      not silently relax those unrelated, already-tested guards."
    - "A nullable value class's own real erasure behavior bifurcates on the JVM-ness of its root
      underlying: a REFERENCE-typed underlying (String, List<String>, ...) erases transparently at a
      nullable position exactly like the non-nullable direct-position case (no box-impl anywhere in
      real bytecode); only a PRIMITIVE-typed underlying (Double, Int, ...) needs the boxed-nominal
      class-derivation path when nullable, since only a primitive is incapable of representing null
      itself."

key-files:
  created: []
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ValueClassConsumerProofTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-testkit/src/reachFixture/kotlin/kettle/reach/InnerAndValue.kt

key-decisions:
  - "Flipped idCount(List<UserId>)'s own REFUSED test into a real round-trip by adding a new
    idsOf(): List<UserId> factory to the reachFixture's own InnerAndValue.kt (outside this plan's
    literal declared files_modified) -- unavoidable: idCount alone (called with an empty
    Scala-constructed list) proves representability but not a real round-trip of actual elements; a
    Kotlin-side factory building real elements is required to prove the plan's own must-have (reading
    a real element's value back)."
  - "The companion-apply construction fixture reads the constructed instance's own property directly
    (Meters(5.0).v, Name(\"abc\").s) rather than passing it back into a Kotlin function -- a
    String-underlying value class at a nullable/boxed parameter position was DISCOVERED (this
    session, via the fix below) to erase transparently to the raw String, so a constructed Name
    instance cannot be passed into any TASTY-declared function taking Name at all; reading its own
    real, already-dispatchable getter is the correct, ABI-accurate round-trip proof instead."
  - "Two real, previously-undiscovered production bugs were found and fixed via this plan's own
    broader-than-declared verification (the exact ground-truth-first discipline this project's own
    established precedent requires), not merely worked around in the new test fixtures -- see
    Deviations."
  - "A third, related issue was found (a redundant, spuriously-skipping @JvmName-alias entry for a
    metadata-front-end-extracted, value-class-mangled function, affecting mint/render/twice in the
    reachFixture-driven DerivedJarAssembler path specifically) and deliberately NOT fixed -- verified,
    via a direct forced-invocation probe, to be purely cosmetic skip-list noise with the PRIMARY
    forwarder entry still resolving and executing correctly, matching this codebase's own established
    precedent for this exact class of noise (CompanionFactoryAcceptanceTest's own documented
    finding). Disclosed rather than silently left or silently fixed beyond this plan's own scope."

requirements-completed: [VALCLASS-03, VALCLASS-04]

# Metrics
duration: ~3h
completed: 2026-09-29
---

# Phase 62 Plan 06: Real-JVM Acceptance Proof for Value-Class Derivation Summary

**Every VALCLASS-03/04 acceptance shape named by the ROADMAP -- real `kotlin.time.Duration`
`compareTo` dispatch, `List<UserId>` generic-position round-trip (flipped from FUTURE-05 refusal to
SHIPPED), a nullable and an `Any`-typed position, and Scala-side construction via the companion
`apply` -- is now proven correct end to end on a real JVM, on both Scala matrix legs, and two genuine
production bugs this proof surfaced (a return-only-erasure name-mangling false positive, and a
reference-underlying nullable-erasure gap) are fixed, not merely worked around.**

## Performance

- **Duration:** ~3h (including ground-truth measurement via scratch probes, two real regressions
  found, root-caused, and fixed)
- **Tasks:** 2/2 completed
- **Files modified:** 5 total (2 declared test files, 2 mapper production files, 1 reachFixture
  fixture file -- see Deviations for why the latter three were necessary)

## Accomplishments

- **`kotlin.time.Duration` dispatch (the literal ROADMAP-named VALCLASS-04 scenario):** a new
  `ValueClassAcceptanceTest` fixture returns the REAL `kotlin.time.Duration` (from the project's own
  pinned `kotlin-stdlib`, via `5.seconds`/`3.seconds`) at a nullable-return (boxed, unmangled)
  position; a real Scala consumer calls `.compareTo(...)` on it, dispatching through Duration's own
  already-compiled `compareTo(Object)` bridge -- zero new pickler work, executed and asserted
  positive on a real JVM.
- **The SAME dispatch, for a Kettle-DERIVED (not stdlib) interface-implementing value class:** a
  hand-built `Ordinal : Comparable<Ordinal>`, returned at a nullable position, dispatches
  `compareTo` correctly through its own derived `classParentApply`-declared `Comparable[Ordinal]`
  parent -- `Ordinal(9).compareTo(Ordinal(4))` executes and returns `5` on a real JVM.
- **`List<UserId>` flipped from FUTURE-05 refusal to SHIPPED:** `ValueClassConsumerProofTest`'s own
  `idCount(List<UserId>)` test (previously asserting a located refusal) now drives a real
  `idsOf(): List<UserId>` Kotlin-side factory (added to the reachFixture) through the REAL production
  `DerivedJarAssembler` pipeline; a real Scala consumer calls `idCount`/`idsOf`, reads the real
  element count, and reads a real element's own `.raw` value back -- executes correctly (`"2:10"`) on
  a real JVM, both Scala legs.
- **Nullable and `Any`-typed positions, both directions, real JVM:** `maybe`/`show` (nullable
  `Meters?`, primitive underlying) executes correctly for BOTH the null and non-null case
  (`"Meters(v=5.0)|null"`); a top-level `val anyBox: Any = Meters(3.0)` is read back from Scala,
  cast, and its real `.v` reads `3.0` -- confirming a real boxed instance round-trips, not a raw
  underlying and not a `ClassCastException`.
- **Companion-apply construction, both underlying kinds:** a Scala consumer calls `Meters(5.0)` and
  `Name("abc")` directly (the synthesized companion `apply` -> `box-impl` path 62-05 built), then
  reads each constructed instance's own real property (`.v`/`.s`) back -- `"5.0|abc"` on a real JVM.
- **Two real production bugs found and fixed, not papered over** -- see Deviations.
- **Zero golden-byte movement** on every pre-existing VALCLASS-01/02 table-stakes fixture and 62-02's
  nested-direct-position fixture: all pass identically before and after this plan's fixes; the ONLY
  behavior change is that `mint`/`slugify` (previously silently degraded to a graceful "located skip"
  fallback by the SAME latent bug this plan found and fixed) now genuinely SHIP and execute, a pure
  improvement, never a regression.

## Task Commits

1. **Task 1 + Task 2 (combined, single commit):** flipped `idCount`/`idsOf` proof, five new
   `ValueClassAcceptanceTest` real-JVM fixtures (Duration, derived-interface dispatch, nullable,
   Any, construction), and the two production mapper fixes - `8231a30a` (test)

**Plan metadata:** this SUMMARY.md's own commit (docs, to follow)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ValueClassConsumerProofTest.kt` -
  `idCount(List<UserId>)`'s test flipped from a REFUSED/FUTURE-05 assertion to a real
  `shipsOrLocatedSkip`-driven round trip; class-level KDoc updated to no longer describe it as
  refused.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt` - Five new
  real-JVM fixtures and tests: `MAYBE_SHOW_FIXTURE` (nullable, both cases), `ANY_VC_FIXTURE`
  (Any-typed), `DURATION_FIXTURE` (real stdlib Duration dispatch), `ORDINAL_DISPATCH_FIXTURE`
  (derived-interface dispatch), `CONSTRUCT_FIXTURE` (companion-apply construction, both underlying
  kinds).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - New `realHostNameMangled`
  local, tracked separately from the pre-existing `valueClassMangledHost`: only a value-class-erased
  PARAMETER (or receiver) sets it, never a return-only erasure. Feeds the `Scala3DefDef`'s own
  `valueClassMangledHost` field (consumed by `RuntimeBackingSpec` to pick EXACT vs
  `KOTLIN_VALUE_CLASS_MANGLED` host-name resolution); the pre-existing, broader
  `valueClassMangledHost` local is unchanged and still gates the suspend/default-argument compounding
  refusals.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` -
  `tableStakesValueClassUnderlying` now accepts a NULLABLE `ref` too, erasing it exactly like the
  non-nullable case whenever the root underlying is a JVM REFERENCE type (a new
  `NULLABLE_PRIMITIVE_BOXES`-keyed guard excludes a PRIMITIVE underlying, which still needs real
  boxing when nullable and correctly falls through to class-derivation).
- `kettle-testkit/src/reachFixture/kotlin/kettle/reach/InnerAndValue.kt` - New `idsOf(): List<UserId>`
  factory; `idCount`'s own doc comment updated (no longer "OUT-OF-SLICE").

## Decisions Made

See `key-decisions` frontmatter. In short: the flipped `idCount` proof needed a small, disclosed
reachFixture addition beyond the plan's literal file list; the construction fixture reads properties
directly rather than round-tripping through a Kotlin function (the correct, ABI-accurate design once
the reference-underlying nullable-erasure fact was discovered); two real bugs were fixed, one
disclosed-but-not-fixed cosmetic issue was left alone with direct empirical justification.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug, found via this plan's own required real-JVM verification]
`valueClassMangledHost` incorrectly included RETURN-only value-class erasure, causing a genuine,
reproduced `NoSuchMethodError` for `mint`/`slugify`-shaped functions**
- **Found during:** Task 1, verifying the flipped `idCount` test via the real
  `DerivedJarAssembler`/`ConsumerJarOracle` production pipeline (not just the lighter-weight IR-plugin
  path `ValueClassAcceptanceTest` uses). A forced-invocation probe (bypassing the test's own
  graceful "located skip" fallback) reproduced a REAL `NoSuchMethodError: 'long
  kettle.reach.InnerAndValue$package$.mint(long)'` on a real JVM -- `render(mint(42L))` was silently
  broken via the reachFixture's own production pipeline, before ANY of this session's edits
  (confirmed via `git stash` against the untouched, already-committed baseline).
- **Issue:** `mint(raw: Long): UserId` erases only at its RETURN position (no value-class-typed
  parameter) -- real kotlinc measurably does NOT mangle the compiled name in that case (`mint(long)J`,
  no hash suffix; return type never participates in JVM overload resolution). The mapper's
  `valueClassMangledHost` flag, however, was set `true` from `erasedReturn != null` alone, forcing
  `RuntimeBackingSpec`'s runtime-backing forwarder to search for a NAME-MANGLED host method
  (`"mint-*"`) that does not exist, producing zero candidates and a silent, "graceful" skip that the
  reach-fixture-level tests' own dual-mode (ship-or-located-skip) design had been quietly tolerating.
- **Fix:** Added a new, separately-tracked `realHostNameMangled` local, set `true` only by an actual
  value-class-erased PARAMETER or receiver (never by return-only erasure), and used it -- instead of
  the broader, return-inclusive `valueClassMangledHost` -- to set the `Scala3DefDef`'s own
  `valueClassMangledHost` field, the ONE thing `RuntimeBackingSpec` consumes to choose its host-name
  lookup strategy. The pre-existing, broader `valueClassMangledHost` local is otherwise UNCHANGED and
  still exclusively gates the suspend/default-argument compounding refusals (deliberately kept
  conservative, out of this plan's own scope) -- verified this did not regress
  `SuspendMappingTest`'s own `a suspend interface member returning a value class is refused the same
  way` test, which depends on that unchanged, broader semantics.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- **Verification:** A forced-invocation probe confirmed `render(mint(42L))` now genuinely executes
  and returns `"user-42"` on a real JVM (not merely typechecks). Full `kettle-mapper:test` (317
  tests, unfiltered) green. The plan's own declared verification command green on BOTH Scala legs.
  `mint`/`slugify` flipped from silent "located skip" to genuine `SHIPPED` in
  `ValueClassConsumerProofTest`'s own dump, a pure improvement with zero golden-byte movement on any
  fixture that was already genuinely shipping.
- **Committed in:** `8231a30a`

**2. [Rule 1 - Bug, found while designing the companion-apply construction fixture]
`tableStakesValueClassUnderlying` refused a nullable value class over a REFERENCE-typed underlying,
when real kotlinc erases it transparently, identically to the non-nullable case**
- **Found during:** Task 2, the companion-apply construction fixture -- `showName(n: Name?): String`
  (a `String`-underlying value class) FAILED to compile from Scala with `Name("abc")` passed in:
  `Found: kettle.sample.Name, Required: String`. A follow-up javap measurement (`showName-1ibGOhw`
  compiling to a RAW `java.lang.String` parameter, `maybeName` to a RAW `java.lang.String` return, no
  `box-impl` anywhere) confirmed real kotlinc erases a nullable REFERENCE-underlying value class
  transparently, at both parameter (mangled) and return (unmangled) positions -- ONLY a
  PRIMITIVE-underlying value class (`Meters?`, `Double`) genuinely needs the boxed-nominal
  representation when nullable, since only a primitive cannot itself carry `null`.
- **Fix:** `tableStakesValueClassUnderlying` now accepts a nullable `ref` too, erasing it exactly like
  the non-nullable case UNLESS the final, chain-resolved root underlying is one of the eight JVM
  primitives (`NULLABLE_PRIMITIVE_BOXES`'s own key set), in which case it still correctly falls
  through to the boxed class-derivation path.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`. The
  plan's own `CONSTRUCT_FIXTURE`/test were redesigned to read the constructed instance's own property
  directly (`Meters(5.0).v`/`Name("abc").s`) rather than round-tripping through a Kotlin function --
  the ABI-accurate proof, given a `String`-underlying value class cannot be passed to ANY
  TASTY-declared function at a boxed position at all (it erases transparently everywhere).
- **Verification:** The redesigned construction fixture compiles and executes correctly
  (`"5.0|abc"`) on a real JVM. Full `kettle-mapper:test` (317 tests) and the plan's own declared
  verification command green on both Scala legs, including every pre-existing nullable/generic/Any
  fixture this narrowing could have affected.
- **Committed in:** `8231a30a`

---

**Total deviations:** 2 auto-fixed real bugs (both Rule 1, found via this plan's own required
real-JVM verification, not the plan's own narrower per-fixture assertions), plus one disclosed
reachFixture addition (Rule 3, unavoidable for the flipped `idCount` proof) and one deliberately
NOT-fixed, empirically-verified-cosmetic finding (see below). No architectural scope creep: both
fixes are narrow corrections to the SAME `valueClassMangledHost`/erasure mechanism 62-04's own plan
built, required to make this plan's own stated must-have ("every refusal/skip that remains is
deliberate and disclosed, not silent") actually true.

## Issues Encountered

- **A third, related issue found and deliberately NOT fixed, disclosed here rather than silently
  left or silently expanded into scope:** `mint`/`render`/`twice` (functions carrying BOTH a
  value-class parameter AND, via the metadata front-end's own `@JvmName`-alias-generation logic, an
  ALREADY-RESOLVED `jvmMethodName`) still show a spurious, redundant skip entry in
  `ValueClassConsumerProofTest`'s own `d.skipped` dump (e.g. `render-OxxyoxY -> ... found 0`) --
  caused by `KotlinToScala3Mapper`'s pre-existing `@JvmName`-alias synthesis
  (`forwarders += primary.copy(name = realJvmName)`, intended for a genuine `@JvmName`-renamed
  declaration like http4k's `@JvmName("create") operator fun invoke`) ALSO firing for a value class's
  own INCIDENTAL name-mangle, producing a second, bogus alias entry that searches for a
  double-mangled name and fails. A direct, forced-invocation probe confirmed this is PURELY cosmetic
  skip-list noise -- the PRIMARY, correctly-named forwarder entry (`render`, not `render-OxxyoxY`)
  resolves and executes correctly regardless (`render(mint(42L))` returns `"user-42"` on a real JVM)
  -- matching this codebase's own already-documented precedent for this exact class of noise
  (`CompanionFactoryAcceptanceTest`'s own comment on a structurally identical spurious-alias-walk
  issue). Left unfixed: it is a separate, pre-existing (present before this session), narrower issue
  touching a shared `@JvmName`-alias mechanism this plan's own scope does not own, and fixing it
  would require distinguishing "a genuine `@JvmName` rename" from "an incidental value-class mangle"
  at the mapper level -- real, new engineering outside this plan's own declared files and must-haves.
- A concurrent Maven Central rate-limit (HTTP 429) mentioned as a known possible environmental issue
  was NOT encountered this session -- all dependency resolution used the already-warm local/Gradle
  cache.
- Unrelated, pre-existing uncommitted changes to `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`
  were observed in the working tree at one point during this session (not caused by this plan's own
  work) and were left completely untouched, per this plan's own standing constraint that those files
  are owned exclusively by the phase's closing plan.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- 62-07 (phase close) can now cite this plan's own real-JVM proof for every VALCLASS-03/04 acceptance
  scenario the ROADMAP names, plus the two disclosed production fixes, when closing out the phase's
  requirements.
- The disclosed-but-not-fixed `@JvmName`-alias/value-class-mangle noise (Issues Encountered) is a
  candidate for a future, separately-scoped cleanup if it is ever judged worth the engineering --
  not currently blocking anything, verified cosmetic.
- `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` deliberately left untouched, owned exclusively
  by this phase's closing plan (62-07).

---
*Phase: 62-value-class-deep-cut*
*Completed: 2026-09-29*

## Self-Check: PASSED

- FOUND commit: `8231a30a` (`git log --oneline --all | grep 8231a30a`)
- `git show --stat 8231a30a` confirms exactly 5 files changed, matching this summary's own
  "Files Created/Modified" list exactly (2 declared test files, 2 mapper production files, 1
  reachFixture fixture file).
- FOUND: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ValueClassConsumerProofTest.kt`
  contains `idsOf` and no longer contains the string `FUTURE-05` in the flipped test's own name
  (grep-verified: the class-level KDoc's historical `FUTURE-05` references were also updated).
- FOUND: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt`
  contains `MAYBE_SHOW_FIXTURE`, `ANY_VC_FIXTURE`, `DURATION_FIXTURE`, `ORDINAL_DISPATCH_FIXTURE`,
  `CONSTRUCT_FIXTURE` (grep-verified).
- FOUND: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` contains
  `realHostNameMangled` (grep-verified).
- FOUND: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`'s
  `tableStakesValueClassUnderlying` no longer contains `!ref.isNullable` in its own leading `assume`
  and contains `NULLABLE_PRIMITIVE_BOXES` in a new nullable-guard (grep-verified).
- `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test :kettle-mapper:test --tests
  "*ValueClass*" --tests "*Duration*"` -- green on BOTH Scala legs (default 3.9.0, and
  `-PscalaTestVersion=3.3.8`): `ValueClassAcceptanceTest` 17/17, `ValueClassConsumerProofTest` 8/8,
  `ValueClassMappingTest` 16/16, zero failures/errors on either leg (verified via JUnit XML
  `tests="N" skipped="0" failures="0" errors="0"`).
- `./gradlew :kettle-mapper:test` (full, unfiltered suite) -- green: 317 tests, zero failures/errors,
  confirming the `valueClassMangledHost`/`tableStakesValueClassUnderlying` changes did not regress
  any other mapper fixture (including the pre-existing suspend-value-class-compounding refusal test
  this plan's own fix was designed not to disturb).
- `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test --tests "*Reach*" --tests
  "*InnerClass*"` -- green (`FidelityReachDifferentialTest`, `FidelityReachProofTest`,
  `ReachFixtureHygieneTest`, `InnerClassDifferentialTest`, `InnerClassConsumerProofTest`), confirming
  the `InnerAndValue.kt` reachFixture edit (`idsOf` addition) caused no regression elsewhere in the
  same fixture file.
- A forced-invocation probe (temporary, not committed) directly confirmed `render(mint(42L))`
  executes and returns `"user-42"` on a real JVM via the production `DerivedJarAssembler` pipeline,
  both before this plan's fix (genuinely `NoSuchMethodError`, reproduced against the untouched
  baseline via `git stash`) and after (genuinely correct) -- the ground-truth basis for Deviation 1's
  own claim.
