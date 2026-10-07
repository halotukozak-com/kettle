---
phase: 71-engine-fixes-default-value-typealias-alias
plan: 05
subsystem: kettle-mapper
tags: [kettle-mapper, typealias, kmp, kotlin-multiplatform, scala3, tasty, consumer-proof]

# Dependency graph
requires:
  - phase: 71-engine-fixes-default-value-typealias-alias
    provides: "71-03's Scala3TypeAlias.typeParams/Scala3TypeRef.aliasExpansion/aliasModule emitter capability and 71-04's KTypeRef.abbreviation/KTypeAliasDecl.expandsToPlatformClass front-end fact"
provides:
  - "Scala3TypeMapping.toScala3 maps a KTypeRef.abbreviation to an alias-named Scala3TypeRef carrying its expansion as aliasExpansion/aliasModule; unrepresentableReason/unrepresentableConstruct also check an abbreviation's own type arguments"
  - "KotlinToScala3Mapper.KTypeAliasDecl.map emits a generic alias (with typeParams) iff expandsToPlatformClass; an ordinary generic alias stays refused with the unchanged diagnostic"
  - "End-to-end proof: the real actualTypeAliasFixture jar, derived by the real production DerivedJarAssembler, yields a Scala facade naming the alias (AtomicRef/Lock), compiled -Werror by a real Scala 3 consumer, and executed on a real JVM"
affects: [71-06-closing-plan]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "The front-end-to-emitter bridge is a single `if (abbreviation != null) return ...` branch placed in front of toScala3's existing body, so the pre-existing (no-abbreviation) path runs byte-for-byte unchanged -- the same additive-field discipline 71-03/71-04 established."
    - "unrepresentableReason/unrepresentableConstruct check an abbreviation's own type arguments LAST, via an elvis after the existing own-type-argument check, so an existing reason always wins and a construct-lookup caller with no fallbackConstruct never crashes on an unrepresentable alias argument."

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/PlatformTypeAliasMappingTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ActualTypeAliasConsumerProofTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "unrepresentableConstruct got the same abbreviation-type-argument check as unrepresentableReason, even though the plan's own acceptance criteria only named unrepresentableReason -- without it, a call site with no fallbackConstruct (every refuseAndAbortIfUnrepresentable site except the type-alias one) would NPE on `construct!!` when an abbreviation's own type argument is unrepresentable. This is a Rule 1/2 fix (missing critical null-safety), not scope creep: the type-alias call site already had a fallbackConstruct precisely because this gap was known to exist for ordinary targets; abbreviation arguments hit the identical gap."
  - "aliasModule is computed as `abbrev.facadeBaseName + \"$package\"` using the same Kotlin multi-dollar string-literal convention (`$$\"$${...}$package\"`) KotlinToScala3Mapper.kt already uses for its own file-facade name -- consistent with 71-03's own `aliasModule` contract (a bare module simple name, never a Scala3TypeRef)."

requirements-completed: []  # KMP-05 stays Pending -- only the closing plan (71-06) ticks it, per kettle-gsd-plan-bookkeeping.

# Metrics
duration: ~45min
completed: 2026-10-07
---

# Phase 71 Plan 05: KMP-05 Mapper Bridge + End-to-End Consumer Proof Summary

**`kettle-mapper` now turns a jar-local platform-class alias's front-end fact into an alias-named `Scala3TypeRef`/generic `Scala3TypeAlias`, proven end to end: the real multiplatform-compiled fixture jar derives a facade where `newRef`/`jvmRef` are declared `AtomicRef[T]`, a real Scala 3 consumer compiles `-Werror` and executes it (`KMP-05-E2E: b|c|false|user-7|2`), and a real tasty-query read-back confirms the declared type still names the alias, not its expansion.**

## Performance

- **Duration:** ~45 min
- **Completed:** 2026-10-07
- **Tasks:** 2
- **Files modified:** 2 modified, 2 created

## Accomplishments

- `Scala3TypeMapping.KTypeRef.toScala3()` gained a branch, checked before the existing body, that maps a `KTypeRef.abbreviation` to an alias-named `Scala3TypeRef` carrying the expansion as `aliasExpansion` and the alias's own facade as `aliasModule` (`"AtomicsJvm$package"`) -- the existing no-abbreviation path is unchanged (confirmed via a dedicated negative-control test).
- `unrepresentableReason`/`unrepresentableConstruct` both gained a trailing check over an abbreviation's own type arguments (checked AFTER every existing rule, so an existing reason always wins) -- an alias to a generic value class is refused, never crashes a construct-lookup caller.
- `KotlinToScala3Mapper.KTypeAliasDecl.map`'s generic-refusal guard became `typeParameterNames.isNotEmpty() && !expandsToPlatformClass` (diagnostic text unchanged byte-for-byte), and the returned `Scala3TypeAlias` now carries `typeParams = typeParameterNames`.
- `PlatformTypeAliasMappingTest` (5 new tests, written RED-first -- 3/5 genuinely failed against the unmodified mapper, captured via a `git stash` of the two production-file edits before writing the test commit): abbreviation -> alias-named ref with expansion, no-abbreviation passthrough (negative control), platform-class generic alias emission with its type params, non-platform generic alias still refused (negative control), and an abbreviation argument's own unrepresentability refusing cleanly.
- `ActualTypeAliasConsumerProofTest` (3 new tests, all green) proves KMP-05 end to end against the REAL `actualTypeAliasFixture` jar (71-02) through the REAL `DerivedJarAssembler`: (1) derivation mentions no alias name (`AtomicRef`/`Lock`/`newRef`/`readRef`/`jvmRef`/`newLock`) as a skip or `mapperUnsupported` entry, and both file facades (`Atomics$package`, `AtomicsJvm$package`) carry `.tasty`; (2) a real Scala 3 consumer compiles `-Werror` against ONLY the derived jar and executes on a real JVM, returning `"b|c|false|user-7|2"`; (3) a real tasty-query read-back shows `jvmRef`/`newRef`/`newLock`'s declared types all name the alias (`AtomicRef`/`Lock`), while the two negative controls (`labelOf` -> `Label`, `names` -> stdlib `ArrayList`) do not.
- Re-ran `:kettle-mapper:test` (full, green), `:kettle-compiler-plugin:test --tests 'ArrowIorAcceptanceTest' --tests 'TypeAlias*'` (green, `IorNel` still refused exactly once), and the full `:kettle-testkit:test --tests 'dev.kettle.testkit.consumer.*'` suite (169 tests, 2 failures -- both `DataObjectFixtureTest` and `RequestBodyFixtureTest`, the exact two pre-existing failures this phase's own plan names as out of scope; neither mentions an alias name or `$package` resolution).

## Task Commits

Each task was committed atomically:

1. **Task 1a: Write the failing PlatformTypeAliasMappingTest (RED)** - `d3889bce` (test)
2. **Task 1b: Mapper bridge (Scala3TypeMapping + KotlinToScala3Mapper)** - `760b52fe` (feat)
3. **Task 2: End-to-end consumer proof test** - `a50609ca` (test)

**Plan metadata:** (this commit)

_Note: Task 1's RED state was captured by `git stash`-ing the two production-file edits (already drafted alongside the test for context), running the test against the genuinely unmodified mapper (3/5 tests failed as expected, 2/5 negative-control tests already passed), committing the test, then popping the stash and committing the implementation separately -- preserving the plan's own "write the test first, it will be RED" intent even though the implementation was drafted in the same working session._

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - `toScala3`'s abbreviation branch; `unrepresentableReason`/`unrepresentableConstruct`'s trailing abbreviation-argument check
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `KTypeAliasDecl.map`'s `!expandsToPlatformClass` guard and `typeParams = typeParameterNames`
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/PlatformTypeAliasMappingTest.kt` - the 5 new mapper-bridge tests
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ActualTypeAliasConsumerProofTest.kt` - the 3 new end-to-end consumer-proof tests

## Decisions Made

See `key-decisions` in the frontmatter above (the `unrepresentableConstruct` null-safety fix and the `aliasModule` string-literal convention). Both are implementation-detail choices within the plan's own already-specified design, not new architecture.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1/2 - Missing critical null-safety] `unrepresentableConstruct` also checks an abbreviation's own type arguments**
- **Found during:** Task 1, while implementing the `unrepresentableReason` branch the plan's acceptance criteria named
- **Issue:** The plan's acceptance criteria only exercises `unrepresentableReason` directly; but `refuseAndAbortIfUnrepresentable` calls `Scala3TypeMapping.unrepresentableConstruct(this) ?: fallbackConstruct` then `construct!!` -- every call site except the type-alias one passes no `fallbackConstruct`. Without a matching check in `unrepresentableConstruct`, an abbreviation whose own type argument is unrepresentable (e.g. an alias use site over a generic value class) would make `unrepresentableReason` non-null but `unrepresentableConstruct` null, crashing `construct!!` with an NPE at any ordinary (non-type-alias) call site.
- **Fix:** Added the identical trailing check (abbreviation's own type arguments, checked after every existing rule) to `unrepresentableConstruct`'s final `else` branch, mirroring `unrepresentableReason`'s own new branch exactly.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`
- **Verification:** `PlatformTypeAliasMappingTest`'s Test 5 (`assertNotNull(unrepresentableReason(ref))`) passes; `:kettle-mapper:test` full suite green.
- **Committed in:** `760b52fe` (part of Task 1's feat commit)

---

**Total deviations:** 1 auto-fixed (Rule 1/2, missing null-safety).
**Impact on plan:** The fix closes a latent crash path the plan's own acceptance criteria didn't directly exercise but the new abbreviation feature could trigger at any ordinary call site; zero scope creep, zero architectural change, zero behavior change for any pre-existing (non-abbreviation) reference.

## Issues Encountered

None beyond the deviation above. The full `dev.kettle.testkit.consumer.*` regression sweep (169 tests) ran in the background given its multi-minute real-scalac/real-JVM cost; its 2 failures were independently confirmed to be exactly the two pre-existing, out-of-scope failures (`DataObjectFixtureTest`'s sealed-interface `data object` `IncompatibleClassChangeError`, `RequestBodyFixtureTest`'s `AbstractBody`/`@targetName` mismatch) the plan itself names -- neither mentions an alias name, `abbreviation`, or `$package` resolution, confirming no regression from this plan's changes.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- KMP-05 is now proven end to end through BOTH halves of the mechanism (71-03's emitter capability, 71-04's front-end fact) connected by this plan's mapper bridge, against a REAL multiplatform-compiled fixture, a REAL scalac `-Werror` compile, REAL JVM execution, and a REAL tasty-query read-back -- `KMP-05-E2E: b|c|false|user-7|2` and `KMP-05-ALIAS-NAME: jvmRef=...AtomicRef... newRef=...AtomicRef... newLock=...Lock...` are both recorded above, verbatim, for the closing plan (71-06) to quote.
- `TypeAliasMappingTest.kt` and `kettle-compiler-plugin/src/test` are confirmed byte-for-byte unedited (`git diff --stat` empty for both) -- the producer path's own generic-alias refusal (`ArrowIorAcceptanceTest`'s `IorNel`) is unaffected.
- Per this project's own `kettle-gsd-plan-bookkeeping` skill, KMP-05 itself is NOT ticked in `REQUIREMENTS.md` by this plan -- that remains the closing plan's (71-06) exclusive responsibility, which can now also run the full both-legs blanket gate.
- `ROADMAP.md`/`STATE.md` are hand-edited in this plan's final commit, zero `gsd-tools state`/`roadmap`-mutating subcommand invoked, per this project's own standing discipline (the roadmap tool is documented to corrupt Kettle's phase tracking).

## Self-Check: PASSED

All 4 created/modified files confirmed present on disk with the expected content; all 3 task commits (`d3889bce`, `760b52fe`, `a50609ca`) confirmed present in `git log --oneline --all`.

---
*Phase: 71-engine-fixes-default-value-typealias-alias*
*Completed: 2026-10-07*
