---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 49
subsystem: mapper
tags: [suspend, value-class, name-mangling, unsupported-construct]
requires: [151-11, 151-48]
provides:
  - a suspend function returning a `@JvmInline` value class over a PRIMITIVE (also nullable) derives and runs; class-member and object-member forms resolve kotlinc's mangled host name
affects: [151-39, 151-13]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt
    - docs/UNSUPPORTED_CONSTRUCTS.md
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendValueClassReturnMappingTest.kt
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-49-*/
completed: 2026-11-12
---

# Phase 151 Plan 49: Suspend function returning a value class Summary

PARTIAL. The primitive-underlying shapes are lifted (mapper only, no emitter change). The reference-underlying shape
failed a measurement (class (b), liftable, needs a result-boxing forwarder) and stays refused, so
`SUSPEND_VALUE_CLASS_COMPOUNDING` is NOT deleted: its raise site is still the last production reference, now narrowed.
Per RULES section 6 the orchestrator must insert a lift plan for the remaining shape before the lane closes.

## What changed

- `FunctionMapping.erasePrimarySignature`: a suspend function no longer takes the erased underlying type for a
  value-class return; the Scala result stays the boxed class (the `Continuation[T]` was already boxed), so the
  signature reads `Meters | CoroutineSuspended` and the forwarder keeps the `Object` return. The return still counts for
  `valueClassInSignature`, so suspend plus value class plus default keeps its refusal.
- A suspend member (class, interface, object) returning a value class marks the mangled host
  (`valueClassMangledHost`), because kotlinc mangles the member name even when only the return is a value class; a
  top-level (static facade) suspend function keeps the plain name. The existing mangled-name resolution of plan 11
  finds `<name>-<hash>`; `SuspendRuntimeBacking` and the builders are untouched.
- `refuseCompoundingShapes`: the old refusal is narrowed to a value class over a reference type
  (`Scala3TypeMapping.valueClassHasPrimitiveRoot` is the discriminator), same construct and label.
- `UnsupportedFeature.kt` KDoc and `docs/UNSUPPORTED_CONSTRUCTS.md` row and section describe the narrowed refusal.

## Measurements (local kotlinc and javap, spike only; each row is a committed fixture run on the pinned compiler)

| Shape | Host descriptor / name | Result delivered | Final class |
|---|---|---|---|
| top-level `suspend fun load(id: Int): Meters` | `load(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;`, plain name | box `Meters` on the immediate path | (b) lifted |
| top-level suspend over a real suspension (`suspendCoroutine`) returning `Meters` | same | box `Meters` after resumption | (b) lifted |
| `Meters?` return | same | box `Meters` (or null) | (b) lifted |
| member `Holder.scaled(k): Meters` (class, object, interface, open class) | name mangled `scaled-5Ezb7I0` / `so-yWjQ3_E`, `Object` return | box | (b) lifted, mangled host resolved |
| `suspend fun userOf(raw: String): UserId` (value class over `String`; also `UserId?`, a value class over a nullable `String`, and a value class nested over `UserId`) | plain name | bare `String` on the immediate path, box `UserId` only after a suspension | NOT lifted: (b), needs a boxing forwarder |

Fixture runs (`PluginDeriveFixtureFactoryTest`, all other folders parked, offline, force36, log `p151-49-fix3.log`):
8 tests, 0 failures: `unsup151-49-suspend-value-class-return` (plus `-jar`: immediate result 3.0, result after a real
suspension 6.0, class member 10.0, Int and String suspend controls), `unsup151-49-suspend-value-class-param-and-return`
(plus `-jar`, 3.5), `unsup151-49-suspend-value-class-nullable` (plus `-jar`, `4.0|null`), the control
`unsup151-49-control-suspend-value-class-reference-return` (refuses with one SUSPEND-02 warning) and the unchanged
`unsup151-11-control-suspend-value-class-default`. `expected.check` values are derived by hand from the Kotlin
semantics (as in plans 45 and 46); the runner compares them against the JVM run of the derived output.

Fixture flips by `git mv` into the `unsup151-49-` prefix with `expected.warnings` removed: `unsup151-11-control-
suspend-value-class-return` (to `...-return`), `unsup151-07-control-suspend-value-class` (to
`...-param-and-return`) and `suspendabi-sc4-scenario-3-suspend-plus-value-class` (to `...-param-and-return-jar`); all
three declared a primitive value-class return. The one first run of the fixtures failed twice, both informative: a class
member returned a mangled host (no backing found), and the reference-underlying shape threw
`ClassCastException: String cannot be cast to UserId`; both led to the final design above.

## RED evidence

`:kettle-mapper:test --tests '*SuspendValueClassReturnMappingTest*'` before any production change: 6 tests, 4 failed at
`unsupported.shouldBeEmpty()` (the SUSPEND_VALUE_CLASS_COMPOUNDING refusal), the two controls passed (log
`p151-49-red.log`). RED and GREEN ship in one commit per the run instruction.

## Parity (kettle-mapper, base worktree at 548c9605 vs working tree, Phase 143 test-counts tool)

| | tests | failures |
|---|---|---|
| before | 511 | 0 |
| after | 517 | 0 |

Differences only: two flipped `SuspendMappingTest` cases (suspend top-level and interface member returning a value
class, previously asserting the refusal) removed, their coverage replaced by eight `SuspendValueClassReturnMappingTest`
cases. `compare` exits 1 solely because the added class is not whitelisted; the case diff lists nothing else.
`kettle-model` was not re-run in full: its only change is a KDoc comment on the enum entry.

## Deviations from Plan

1. **[Rule 4 outcome, reported not decided] SUSPEND_VALUE_CLASS_COMPOUNDING not deleted.** The reference-underlying
   shape failed measurement; the plan's deletion precondition (raise site is the last main reference) does not hold
   because the narrowed raise site stays. Plan 13 must still handle the entry; this plan does not retire it. A new
   lift plan is needed: the forwarder (suspend member and facade forwarders) must box the bare underlying result when it
   is not `COROUTINE_SUSPENDED` and not already the box, using the value class `box-impl`; nested and nullable-underlying
   chains need the same rule measured (`UN` over `String?` returns a raw `null` that cannot be told from a nullable
   absent result).
2. `SuspendMappingTest.kt`, `Scala3TypeMapping.kt` (a 6-line helper) were edited though not in `files_modified`; no other
   plan of the wave lists them.
3. `ARROW-COVERAGE-BASELINE.md` and the model tests are unchanged (the entry stays). The suspend-value-class-return
   fixtures that pinned a refusal were flipped as above, three rather than one.
4. Non-suspend members returning a value class are also mangled by kotlinc (`mem-A5ZB8Jc`) while the mapper sets
   `valueClassMangledHost` only for parameters; not measured end-to-end in this plan and left as is (possible separate
   gap, no census library evidence).
5. `@JvmStatic` object members returning a value class (static owner) are not marked mangled; unmeasured, would surface
   as a runtime-backing skip, not wrong behaviour.

## Real libraries

CI-PENDING (self-hosted runner offline, GitHub Actions blocked): predictions only. kotest 6 and arrow-fx `NonEmptyList`
users lose the refusal for primitive-underlying suspend returns; reference-underlying ones (`NonEmptyList` is a
reference value class) still refuse, so the expected `mapperUnsupported` movement is smaller than planned. Pinned-compiler
confirmation is the full `PluginDeriveFixtureFactoryTest` run in CI: CI-PENDING for the six positive fixtures and the new
control.

## Still fails after this lands

- Suspend returning a value class over a reference type, nested value-class chain, nullable-underlying (needs the lift plan above).
- Suspend value class plus default argument (own control, unchanged).
- Abstract and interface suspend members over a value class: mapped like plan 11 (mangled host), but a Scala implementor
  of an abstract suspend member returning a value class is not backed (plan 39 follow-up).

## Self-Check: PASSED
