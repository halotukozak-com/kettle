---
phase: 139-fixture-02b-bulk-migration-wave
plan: 04
subsystem: kettle-compiler-plugin tests
tags: [fixtures, plugin-derive, FIXTURE-02b]
requirements: [FIXTURE-02b]
key-files:
  created: [kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/{dataclass,dataclassrt,dcunapply,enumcase,enumrt,simpleenum,mirror}-*]
  modified: [DataClassAcceptanceTest, DataClassRuntimeRoundTripTest, EnumClassCaseAcceptanceTest, EnumRuntimeRoundTripTest, SimpleEnumAcceptanceTest, MirrorAcceptanceTest]
  deleted: [DataClassUnapplyAcceptanceTest.kt (all four tests migrated, class empty)]
---

# Phase 139 Plan 04: Data classes and enums to plugin-derive fixtures

36 folder fixtures replace 31 embedded-compile tests across 7 classes; every restored emit-time assertion is
enforced by `manifest_check.py --final` (floor rev honoured, 0 waivers). Parity: removed=31 added=35
fail_to_pass=2 unexplained=0.

## Mapping (old class#test -> folder(s) -> expect)

| Old test | Folder(s) | expect | Restored checks |
|---|---|---|---|
| DataClassAcceptance#a Scala 3 consumer constructs... | dataclass-a-scala-3-consumer-constructs-the-data-class | compile-success | - |
| #every synthesized case-class member is callable | dataclass-every-synthesized-case-class-member-is-callable | compile-success | - |
| #the Mirror Product surface resolves | dataclass-the-mirror-product-surface-resolves | compile-success | - |
| #Kotlin's own synthetic members are NOT exposed | dataclass-kotlin-s-own-synthetic-members-are-not-exposed | compile-error (`component1 is not a member`, scalaOptions blank) | - |
| #the TASTY is really read | dataclass-the-tasty-is-really-read | compile-error (`neverDeclared is not a member`, scalaOptions blank) | - |
| #a data class with a String field... | dataclass-a-data-class-with-a-string-field-and-a-kotlin | compile-success | W |
| DataClassRuntimeRoundTrip#a real Scala 3 consumer... | dataclassrt-a-real-scala-3-consumer-of-a-kettle-emitted | success (`r=3,4;eq=true;a=3;arity=2;pe=1;d=3;fp=7,8`) | - |
| DataClassUnapply#val destructuring / pattern match / direct unapply | dcunapply-a-val-destructuring-binds-both-fields, dcunapply-a-pattern-match-destructures-the-data-class, dcunapply-unapply-is-callable-directly-and-returns-the | compile-success | - |
| DataClassUnapply#nested destructuring | dcunapply-nested-destructuring-works | compile-success | files (Point.tasty, Line.tasty) |
| EnumClassCase#constructor arguments | enumcase-an-enum-with-constructor-arguments-emits-a | compile-success | W + files (Planet.tasty) |
| #match over a parameterised enum | enumcase-a-match-over-a-parameterised-enum-is-exhaustive-a / -b | compile-success / compile-error (`exhaustive`) | - |
| #overriding enum's cases nameable | enumcase-the-overriding-enum-s-cases-are-still-nameable | compile-success | - |
| #abstract member still declared | enumcase-the-enum-s-abstract-member-is-still-declared | compile-success | - |
| #no nested case-class type (split) | enumcase-no-nested-case-class-type-is-emitted-for-any | compile-error (`WAITING`, scalaOptions blank) | files (expectNoFiles State$WAITING.tasty) |
| #an enum with a single entry works | enumcase-an-enum-with-a-single-entry-works | compile-success | W |
| EnumRuntimeRoundTrip#real consumer | enumrt-a-real-scala-3-consumer-of-a-kettle-emitted-a / -b | success (`vs=3;v=GREEN;f=BLUE;o=0;m=r`) / success (`GREEN`) | - |
| #exhaustive match under -Werror | enumrt-the-exhaustive-match-over-color-compiles-with | compile-success | - |
| SimpleEnum#names every case | simpleenum-a-scala-3-consumer-names-every-case-with-kotlin-a / -b | compile-success / compile-error (`Red is not a member`) | - |
| #companion scaffolding callable | simpleenum-the-companion-scaffolding-is-callable | compile-success | - |
| #exhaustive match clean under -Werror | simpleenum-an-exhaustive-match-compiles-clean-under-werror | compile-success | blank |
| #non-exhaustive match diagnosed | simpleenum-a-non-exhaustive-match-is-diagnosed | compile-error (`exhaustive`) | - |
| #TASTY is really read | simpleenum-the-tasty-is-really-read | compile-error (`NEVER_DECLARED is not a member`) | - |
| #Kotlin's own enum statics | simpleenum-kotlin-s-own-enum-statics-are-not-exposed | compile-error (`entries is not a member`) | - |
| Mirror (7 tests) | mirror-a-kettle-emitted-data-class-has-a-real-mirror, mirror-a-generic-kettle-emitted-data-class-has-a-real, mirror-a-kettle-emitted-sealed-hierarchy-has-a-real, mirror-a-nested-kettle-emitted-sealed-hierarchy-has-a, mirror-the-intermediate-node-of-a-nested-kettle, mirror-a-mirror-driven-show-typeclass-derivation-for-a, mirror-a-mirror-driven-showsum-typeclass-derivation | success; checks equal the original assertEquals literals (`x,y\|3,4`, `value,label\|42,meaning`, `Square,Circle\|1,0`, `OtherChild,NestedChild\|1,0`, `LeafB,LeafA\|1,0`, `Point(x=3,y=4)\|NativePoint(x=1,y=2)`, `Shape.Square\|Shape.Circle`) | W each |

Counts: 43 manifest rows; 31 migrated, 3 split-or-stays-with-compile-removed, rest stays; 36 folders; 35 new PASS factory
cases in the parity view; 2 FAIL->PASS in place; 10 further BEFORE FAILs (the E018 family) were removed and
replaced by PASS fixtures (DataClassRuntimeRoundTrip real-consumer, EnumRuntimeRoundTrip x2, Mirror x7).

## FAIL -> PASS (recorded improvements)
- DataClassRuntimeRoundTripTest#the round trip is deterministic across fresh temp dirs (consumer Scala re-written with braces).
- DataClassRuntimeRoundTripTest#RuntimeContract missingFrom is empty for the Point-owned contract (no longer depends on the collapsed consumer).

## Residue and kept-in-Kotlin
- Residue (keeps a ScalaOracle.compile site, for Phase 140's exception list): `DataClassRuntimeRoundTripTest#the round trip is deterministic across fresh temp dirs` (byte compare of two consumer compiles; the Point$.class presence checks stay in it).
- The predicted exception is CONFIRMED: the determinism test compares consumer .class bytes of two separate compiles and cannot be a folder.
- Stays-derive-only (no compile call): DataClassAcceptance#a Kotlin data class emits..., #tasty-query sees...; DataClassRuntimeRoundTrip#missingFrom (now split: reads the emitted classesDir without scalac; its execution half is the shared dataclassrt fixture); EnumClassCase#per-entry body override (expectWarningCount and State.tasty assertions stay in Kotlin verbatim) and #no nested case-class type (TastyInspector half + files-absent assertion stay in Kotlin as well as in the folder); EnumRuntimeRoundTrip#missingFrom; SimpleEnum#a Kotlin enum class compiles without crashing (includes the `UnsupportedOperationException` absence check, no runner key), #tasty-query sees the enum shape, #mixed module; Mirror x3 zero-diagnostic tests.
- Dispositions changed with DISPOSITION notes: DataClassAcceptance#tasty-query and SimpleEnum#tasty-query (planner marked split; originals contain no scalac compile).

## Disclosures
- No real scalac internal-assertion site found among these classes; `expect=crash` stays unproven.
- Literal check: every success fixture's expected.check equals the original assertion literal (EnumRT compared against the GreenToString read-back, which is `GREEN`).
- Mirror Show/ShowSum consumers were recovered programmatically from `git show 0c221ed1` (Scala indentation syntax kept verbatim); a whitespace-insensitive comparison to HEAD matched for 6 of 8 recovered consumers and not for those two (the collapsed HEAD text differs); both fixtures pass with the original expected strings.
- Negative-compile expected.check substrings are chosen from the real scalac messages (original asserted only failure/errorCount >= 1), so they are stricter than the originals.
- The mixed scalac option semantics: originals that passed no `options =` carry `scalaOptions=` (blank).
- Process incident: while debugging the landing script a stray commit `9fe860b6` ("x", trimming DataClassAcceptanceTest.kt only) landed on master; 139-03 committed on top before it could be dropped, so it remains in history (its content is superseded by the 139-04 commit a30f215f). No other files were affected.
- Foreign dirty main-tree files observed: none among this plan's paths (only kettle-tasty-emitter EnumRuntimeBackingTest.kt matched a class name pattern, it is not mine).
- Scratch note: helper scripts were written to scratchpad/g04 (not scratchpad/gen).

## Commands
- Quick loops: `./gradlew :kettle-compiler-plugin:test --rerun --continue` with the factory class + the 7 classes (about 3m 15s to 3m 50s each); final run BUILD SUCCESSFUL: factory 84/84, MirrorAcceptanceTest 2, DataClassRuntimeRoundTripTest 2, SimpleEnumAcceptanceTest 3, EnumClassCaseAcceptanceTest 2, DataClassAcceptanceTest 2, EnumRuntimeRoundTripTest 1 (XML).
- `manifest_check.py --final --floor-rev <add commit>` -> MANIFEST CHECK OK rows=43 waivers=0.
- `parity_diff.py` -> removed=31 added=35 fail_to_pass=2 unexplained=0.

## Self-Check: PASSED
Folders, commits a30f215f and 0f9dec97, and main-tree/worktree byte identity (cmp) verified.
