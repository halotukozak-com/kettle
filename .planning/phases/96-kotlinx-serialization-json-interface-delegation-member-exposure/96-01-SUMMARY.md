---
phase: 96-kotlinx-serialization-json-interface-delegation-member-exposure
plan: 01
subsystem: testing
tags: [kotlin-metadata, kctfork, scala3-oracle, interface-delegation, kettle-compiler-plugin, kettle-metadata-frontend]

# Dependency graph
requires: []
provides:
  - "One shared dev.kettle.plugin.support.compilePlainFixtureJar test helper, replacing three private copies"
  - "InterfaceDelegationMetadataPathAcceptanceTest: a bare, kctfork-compiled SC4 generality fixture (10 shapes
    + 2 derivation-level tests) proving the metadata path's current interface-delegation gap end to end"
  - "MetadataMemberExtractionTest: 7 unit-level DELEGATION contract cases (kept-member identity, isOverride,
    own-box descriptor boxing, 3 negative controls)"
  - "FidelityReachDifferentialTest: an IR-parity assertion for CachingRepo/IntRepo, and the DELEGATION
    diagnostic whitelist removed from the clean-fixture diagnostics test"
  - "A measured RED/GREEN baseline for every new test, recorded against pre-phase HEAD cdf1e233, for 96-03 to
    flip and 96-04 to attribute"
affects: ["96-02", "96-03", "96-04"]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Shared plain-fixture-jar test helper (dev.kettle.plugin.support.compilePlainFixtureJar) instead of
      per-test-class private copies"
    - "One Scala compile unit per fixture shape in a bare acceptance test, so one RED shape cannot hide another"
    - "Fresh ClasspathIndex/MetadataDiagnostics/MetadataTypeMapper/MetadataMemberExtractor harness per unit
      test, so diagnostics never leak across assertions"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/PlainFixtureJar.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationMetadataPathAcceptanceTest.kt
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NothingErasureAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectTypeAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/JvmStaticObjectMemberAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FidelityReachDifferentialTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataMemberExtractionTest.kt

key-decisions:
  - "IntBoxDeleg (Box<Int> property + function primitive-bound generic) was UNMEASURED before this plan and
    is measured GREEN on the unmodified tree -- property-level own-box boxing for a getter-shaped member
    already round-trips without the DELEGATION fix, unlike the var-setter shape."
  - "IntCellDeleg (Cell<Int> var, a generality probe for setter-side boxing) was UNMEASURED before this plan
    and is measured RED (NoSuchMethodError IntCell.value_$eq) on the unmodified tree -- recorded as a probe
    result per the plan's own instruction, not treated as a deviation requiring a plan change."
  - "CharSeqDeleg's Scala consumer calls t.get(1), not t.charAt(1), because Kettle translates the metadata-
    level Kotlin declaration (kotlin.CharSequence.get) rather than the raw JVM method name (charAt) --
    documented inline as a comment, not asserted as unusual."

requirements-completed: []

# Metrics
duration: 23min
completed: 2026-10-22
---

# Phase 96 Plan 01: RED-first interface-delegation member-exposure contracts Summary

**Lifted a duplicated plain-fixture-jar test helper into one shared function, then wrote three new/extended
RED-first test suites (a bare 12-case kctfork-to-real-JVM acceptance fixture, 7 metadata-frontend unit
cases, and 2 IR-parity assertions) that pin exactly which interface-delegation shapes the metadata
(derived-jar) path currently drops as `MemberKind.DELEGATION`, against the unmodified production tree.**

## Performance

- **Duration:** 23 min (10:33 start of Task 1 work to 10:56 final commit)
- **Started:** 2026-10-22T08:33:00Z (approx, before first commit)
- **Completed:** 2026-10-22T08:56:25Z
- **Tasks:** 3 completed
- **Files modified:** 7 (1 new support file, 1 new test class, 5 modified test files)

**Pre-phase base:** `cdf1e233` (phase 95's own closing commit "docs(phase-95): add verification report
(passed)"). `git diff --stat cdf1e233..HEAD` is empty for every `*/src/main/*` path and for
`.planning/REQUIREMENTS.md`/`.planning/ROADMAP.md`/`.planning/STATE.md` — confirmed below.

## Accomplishments
- One shared `compilePlainFixtureJar` helper now backs all three acceptance tests that need a plain
  (no-Kettle-registrar) kctfork-compiled input jar; the three former private, near-identical copies are gone.
- A new bare SC4 generality fixture (`InterfaceDelegationMetadataPathAcceptanceTest`) proves, through a real
  kctfork compile, the real `DerivedJarAssembler`, a real `-Werror` scalac 3.9.0 compile and real JVM
  execution, that today's metadata path breaks a delegated user-interface `var` setter and every Kotlin
  built-in supertype with no classfile (`Map`, `List<String>`, `List<Int>`, `CharSequence`,
  `(Int) -> Int`), while a Java-interface control (`Comparator`) and a function-only generic user-interface
  control (`Scorer`) already work.
- `MetadataMemberExtractionTest` gained 7 cases proving `MetadataMemberExtractor`'s current DELEGATION
  handling, with 3 explicit negative controls so the eventual fix cannot over-generalize.
- `FidelityReachDifferentialTest` gained an IR-parity assertion for `CachingRepo`/`IntRepo` and lost its
  `MemberKind.DELEGATION` diagnostic whitelist, so the real reach fixture's own delegation diagnostics are no
  longer hidden from the clean-fixture assertion.
- Every new test's RED/GREEN baseline on the unmodified tree is measured and recorded below, so 96-03's fix
  has an exact "what should now flip" checklist and 96-04 can attribute the flip to this plan's own commits.

## Task Commits

Each task was committed atomically:

1. **Task 1: Lift compilePlainFixtureJar into shared test support and migrate the three private copies** -
   `641bab8c` (refactor)
2. **Task 2: Write InterfaceDelegationMetadataPathAcceptanceTest (bare SC4 fixture), RED-first on the
   unmodified tree** - `a0c225d4` (test)
3. **Task 3: Add RED unit cases to MetadataMemberExtractionTest and the IR-parity assertions to
   FidelityReachDifferentialTest** - `ef7a325c` (test)

**Plan metadata:** (this commit, made after this SUMMARY is written)

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/PlainFixtureJar.kt` - the one shared
  plain (no Kettle registrar) kctfork compile-and-rejar helper
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationMetadataPathAcceptanceTest.kt` -
  the bare SC4 generality fixture (10 shape tests + 2 derivation-level tests)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NothingErasureAcceptanceTest.kt` - migrated off
  its private `compilePlainFixtureJar` copy; every assertion line unchanged
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectTypeAcceptanceTest.kt` - same migration
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/JvmStaticObjectMemberAcceptanceTest.kt` - same
  migration (its call site now passes `jarName = "jvmstatic-fixture.jar"` to keep the original jar name)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FidelityReachDifferentialTest.kt` - added the
  `CachingRepo`/`IntRepo` IR-parity test, removed the DELEGATION whitelist clause, renamed the per-construct
  test (dropped "non-delegation"), rewrote the class KDoc sentence about the DELEGATION drop
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataMemberExtractionTest.kt` - added 7
  DELEGATION contract cases (D1-D7) and a `ReachHarness` helper (fresh index/diagnostics/extractor per test)

## RED baseline (measured on the unmodified tree, pre-phase HEAD `cdf1e233`)

### InterfaceDelegationMetadataPathAcceptanceTest (12 tests, 8 failed)
Run: `./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPath*" --rerun`
JUnit XML: `kettle-compiler-plugin/build/test-results/test/TEST-dev.kettle.plugin.InterfaceDelegationMetadataPathAcceptanceTest.xml` (`tests="12" failures="8"`)

| Test (shape) | Outcome | Quoted message |
|---|---|---|
| a delegated user-interface var setter links and runs (UserIface) | RED | `java.lang.NoSuchMethodError: 'void kettle.deleg.LoudGreeter.uses_$eq(int)'` |
| Map delegation ... exposes get, containsKey, size, isEmpty and keys (MapDeleg) | RED | `value get is not a member of kettle.deleg.Registry` |
| List delegation ... exposes get, size, contains and indexOf (ListDeleg) | RED | `value get is not a member of kettle.deleg.Names` |
| List of Int delegation returns kotlinc's boxed get on a real JVM (IntListDeleg) | RED | `value get is not a member of kettle.deleg.Ints` |
| CharSequence delegation exposes length, get and subSequence (CharSeqDeleg) | RED | `value length is not a member of kettle.deleg.Text` |
| Function1 delegation invokes through kotlinc's boxed descriptor (FnDeleg) | RED | `value invoke is not a member of kettle.deleg.Doubler` |
| no delegated member is dropped as MemberKind DELEGATION | RED | `expected no MemberKind.DELEGATION diagnostics; got: [... one MetadataDiagnostic per forwarder for every shape ...]` |
| a delegated primitive-bound generic var getter and setter -- generality probe (IntCellDeleg) | RED (previously UNMEASURED) | `java.lang.NoSuchMethodError: 'void kettle.deleg.IntCell.value_$eq(java.lang.Object)'` |
| a delegated primitive-bound generic property and function apply the member's own box (IntBoxDeleg) | GREEN (previously UNMEASURED) | n/a -- passes already on the unmodified tree |
| control -- Comparator delegation (Java interface, supertype resolves) already works (CmpDeleg) | GREEN (control) | n/a |
| control -- a function-only generic user interface delegation already works (ScorerDeleg) | GREEN (control) | n/a |
| List delegation adds no spurious ListIterator unresolved-classifier diagnostic | GREEN (guard) | n/a |

All outcomes match the plan's `<behavior>` block exactly. IntBoxDeleg and IntCellDeleg were explicitly
UNMEASURED in the plan/research and are recorded here as measured, per the plan's own instruction -- neither
is a deviation from a stated prediction.

### MetadataMemberExtractionTest (15 tests, 5 failed)
Run: `./gradlew :kettle-metadata-frontend:test --tests "*MetadataMemberExtraction*" --rerun`
JUnit XML: `kettle-metadata-frontend/build/test-results/test/TEST-dev.kettle.metadata.MetadataMemberExtractionTest.xml` (`tests="15" failures="5"`)

| Test (D-id) | Outcome | Quoted message |
|---|---|---|
| D1: a real DELEGATION forwarder function is kept as a declared member, with no box flag on an unboxed descriptor | RED | `expected: <get> but was: <null>` |
| D2: a real DELEGATION function with a boxed descriptor return is flagged on its own box | RED | `IntRepo.of's real descriptor ()Ljava/lang/Integer; is this member's own boxed Int -- expected the flag ==> expected: <true> but was: <false>` |
| D3: a hand-built DELEGATION var property is kept with isOverride set, and an unboxed getter is not flagged | RED | `expected: <uses> but was: <null>` |
| D4: a hand-built DELEGATION property with a boxed getter descriptor is flagged on its own box | RED | `expected: <v> but was: <null>` |
| D5: a DELEGATION function whose descriptor boxes a DIFFERENT primitive is not flagged -- own-box precision | RED | `expected: <f> but was: <null>` |
| D6: a DECLARATION property with a boxed getter descriptor is NOT flagged -- the box rule is DELEGATION-scoped | GREEN | n/a |
| D7: a FAKE_OVERRIDE function is still skipped with a recorded diagnostic | GREEN | n/a |

All 8 pre-existing tests in the file stayed green (unchanged).

### FidelityReachDifferentialTest (4 tests, 2 failed)
Run: `./gradlew :kettle-compiler-plugin:test --tests "*FidelityReachDifferentialTest*" --rerun`

| Test | Outcome | Quoted message |
|---|---|---|
| interface delegation forwarders match the IR oracle -- CachingRepo and IntRepo | RED | `class CachingRepo diverges between the IR oracle and the metadata path ==> expected: <KClassDecl(... functions=[KFunctionDecl(name=get, returnType=kotlin.Int, ...)] ...)> but was: <KClassDecl(... functions=[] ...)>` |
| the metadata path reports only located, benign diagnostics on the clean reach fixture | RED | `unexpected metadata-path diagnostics on the clean fixture: [MetadataDiagnostic(subject=get, reason=MemberKind.DELEGATION function, not a declared member, location=ReachSurface.kt), MetadataDiagnostic(subject=of, reason=MemberKind.DELEGATION function, not a declared member, location=ReachSurface.kt)]` |
| per-construct attribution -- every reach construct matches the IR oracle independently (renamed) | GREEN | n/a |
| falsifiability control -- perturbing one field of the metadata module surfaces a named divergence | GREEN | n/a |

### Migrated acceptance tests (Task 1 regression check)
Run: `./gradlew :kettle-compiler-plugin:test --tests "*NothingErasureAcceptanceTest*" --tests "*KReflectTypeAcceptanceTest*" --tests "*JvmStaticObjectMemberAcceptanceTest*" --rerun`

| Class | tests | failures |
|---|---|---|
| NothingErasureAcceptanceTest | 3 | 0 |
| KReflectTypeAcceptanceTest | 4 | 0 |
| JvmStaticObjectMemberAcceptanceTest | 3 | 0 |

Unchanged counts from before the refactor; every assertion line verified byte-identical via
`git diff ... | grep -E "^[-+].*assert"` returning 0 lines.

## Decisions Made
- IntBoxDeleg and IntCellDeleg (both previously UNMEASURED generality probes) were run and recorded as
  measured rather than left as open questions: IntBoxDeleg is GREEN today, IntCellDeleg is RED today
  (`NoSuchMethodError` on the setter). Neither is a deviation from the plan, which explicitly asked for their
  baseline outcome to be recorded "whatever it is."
- No upcast assertion (`java.util.Map`/`List`/`CharSequence` typing) was added anywhere, matching the plan's
  scope guard -- that mechanism is Phase 99's job.

## Deviations from Plan

None - plan executed exactly as written. (One self-inflicted authoring slip was fixed inline before any
commit: an early KDoc comment on `ReachHarness` contained the literal substring `` `kettle/reach/*` ``, which
Kotlin's nestable block comments parse as a nested, unterminated comment open, causing a compile error.
Fixed by rewording to `` `kettle.reach` package `` before the file was ever committed -- not a deviation from
the plan's own instructions, since no production or test behavior was affected, only a comment's wording.)

## Issues Encountered
None beyond the KDoc nesting slip above, caught and fixed before the first commit of Task 3.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- 96-02 (testkit test edits for `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt`) and 96-03 (the
  actual `MetadataMemberExtractor`/`MetadataClassExtractor` fix) can both proceed: every RED shape this fix
  must flip to GREEN, and every control/negative-control that must stay GREEN, is now pinned with an exact
  measured baseline above.
- No blockers. `git diff --stat cdf1e233..HEAD -- '*/src/main/*'` is empty, confirming this plan touched
  tests only.

## Self-Check

Commands actually run in this session, against worktree `/private/tmp/kettle-wt-96-01`, HEAD `ef7a325c`:

```
git diff --stat cdf1e233..HEAD -- '*/src/main/*'
=> (empty)

git diff --stat cdf1e233..HEAD -- .planning/REQUIREMENTS.md .planning/ROADMAP.md .planning/STATE.md
=> (empty)

git log --oneline cdf1e233..HEAD
=> ef7a325c test(96-01): RED-first unit and IR-parity contracts for DELEGATION members
   a0c225d4 test(96-01): RED-first bare SC4 interface-delegation acceptance fixture
   641bab8c refactor(96-01): lift compilePlainFixtureJar into shared test support

[ -f <path> ] for all 7 created/modified test files + this SUMMARY.md
=> all FOUND

git log --oneline --all | grep -q <hash> for 641bab8c, a0c225d4, ef7a325c
=> all FOUND

./gradlew :kettle-compiler-plugin:test --tests "*NothingErasureAcceptanceTest*" \
  --tests "*KReflectTypeAcceptanceTest*" --tests "*JvmStaticObjectMemberAcceptanceTest*" --rerun
=> BUILD SUCCESSFUL; NothingErasureAcceptanceTest tests="3" failures="0",
   KReflectTypeAcceptanceTest tests="4" failures="0",
   JvmStaticObjectMemberAcceptanceTest tests="3" failures="0"

./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPath*" --rerun
=> BUILD FAILED (expected); TEST-...InterfaceDelegationMetadataPathAcceptanceTest.xml tests="12" failures="8"
   (re-run twice in this session; identical count both times -- reproducible)

./gradlew :kettle-metadata-frontend:test --tests "*MetadataMemberExtraction*" --rerun
=> BUILD FAILED (expected); TEST-...MetadataMemberExtractionTest.xml tests="15" failures="5"

./gradlew :kettle-compiler-plugin:test --tests "*FidelityReachDifferentialTest*" --rerun
=> BUILD FAILED (expected); TEST-...FidelityReachDifferentialTest.xml tests="4" failures="2"

grep -rn "private fun compilePlainFixtureJar" kettle-compiler-plugin/src/test
=> 0 lines
grep -c "internal fun compilePlainFixtureJar" .../support/PlainFixtureJar.kt
=> 1
grep -l "import dev.kettle.plugin.support.compilePlainFixtureJar" <3 migrated files> | wc -l
=> 3
grep -c "@Test" InterfaceDelegationMetadataPathAcceptanceTest.kt
=> 12
grep -c "MemberKind.DELEGATION" MetadataMemberExtractionTest.kt
=> 6 (>= 5 required)
grep -F "Ljava/lang/Long;" MetadataMemberExtractionTest.kt
=> matches
grep -F "MemberKind.DECLARATION" MetadataMemberExtractionTest.kt
=> matches
grep -F 'assertClassesEqual("CachingRepo")' / 'assertClassesEqual("IntRepo")' FidelityReachDifferentialTest.kt
=> each match once
grep -F 'reason.contains("MemberKind.DELEGATION")' FidelityReachDifferentialTest.kt
=> 0 lines

git status --short
=> only this SUMMARY.md untracked (before this commit); no unexpected modifications, no staged
   .planning/phases/38-*/39-*/40-*/40.1-*/57-* directories touched
```

All checks above were executed in this session and passed as shown.

## Self-Check: PASSED
