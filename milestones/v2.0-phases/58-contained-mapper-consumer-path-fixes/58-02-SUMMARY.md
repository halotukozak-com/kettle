---
phase: 58-contained-mapper-consumer-path-fixes
plan: 02
subsystem: kettle-mapper, kettle-tasty-emitter
tags: [defarg-04, default-arguments, abstract-members, interfaces, runtime-backing, jvm-default]

requires:
  - phase: 58-contained-mapper-consumer-path-fixes plan 01
    provides: "DEFARG04-HYPOTHESIS A verdict + measured $default host/descriptor for interface and abstract-class members"
provides:
  - "KotlinToScala3Mapper synthesizes a concrete, isAbstract=false reduced-arity default-argument overload for an interface/abstract-class member, alongside the unchanged deferred full-arity def"
  - "DefaultForwarderRuntimeBacking emits an interface-flagged (itf=true) INVOKESTATIC when its host is an interface, itf=false for a class host or the Svc$DefaultImpls legacy fallback"
  - "RuntimeBackingPass threads a host-bytes reader into DEFAULT_FORWARD so a forwarder can fall back to a real $DefaultImpls sibling when kotlinc's -Xjvm-default=disable moved the bridge there"
affects: [58-07 (phase-closing plan; bookkeeping only, no code)]

tech-stack:
  added: []
  patterns:
    - "TDD RED (test-only, 3 levels: mapper/emitter/acceptance) -> GREEN (mapper) -> GREEN (emitter) -> real-JVM proof + javap evidence, mirroring DEFAULTBRIDGE-01's own concrete-member precedent"
    - "verify-then-fallback-then-skip: DefaultForwarderRuntimeBacking.apply tries the root class first, then a $DefaultImpls sibling via a caller-supplied reader, never emitting an unverified call"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AbstractMemberDefaultArgumentAcceptanceTest.kt
    - .planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-02-red.txt
    - .planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-02-patched-forwarder-javap.txt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/KotlinToScala3MapperTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt

key-decisions:
  - "Relaxed the mapper's default-overload gate from `isAbstract || contextParams.isNotEmpty()` to `contextParams.isNotEmpty()`, but deliberately kept `isAbstract` gating the SEPARATE operator-alias and @JvmName forwarder blocks -- OperatorAliasRuntimeBacking always emits an unconditional INVOKEVIRTUAL, invalid against an interface's own abstract member (needs INVOKEINTERFACE), unverified and out of DEFARG-04's own narrow scope"
  - "Scala-implementor sub-case (a Scala class extending the Kotlin interface directly) measured to fail with InvocationTargetException(NoSuchMethodError: <Host>.<name>$(<Host>)) -- confirmed pre-existing for EVERY Kotlin interface with a concrete member (the Greeting control fails identically), not a DEFARG-04 regression; the acceptance test now pins this exact measured behavior via assertThrows rather than skipping or deleting it"

requirements-completed: [DEFARG-04]

duration: 105min
completed: 2026-09-28
---

# Phase 58 Plan 02: Abstract-Member Default-Argument Forwarding Summary

**Interface/abstract-class members with a Kotlin default parameter value are now Scala-callable without the omitted argument, via a relaxed `KotlinToScala3Mapper` gate and an interface-aware `INVOKESTATIC` in `DefaultForwarderRuntimeBacking` (with a real `$DefaultImpls` fallback), proven on real JVM at both jvmTarget 1.8 and 21.**

## Performance

- **Duration:** 105 min
- **Started:** 2026-09-28T12:40:00Z (approx.)
- **Completed:** 2026-09-28T14:25:34Z
- **Tasks:** 3
- **Files modified/created:** 10

## Accomplishments
- `KotlinToScala3Mapper.KFunctionDecl.map`'s default-overload gate no longer excludes abstract members: an interface/abstract-class member with a default parameter now maps to its unchanged deferred full-arity def PLUS a concrete (`isAbstract = false`), reduced-arity overload backed by kotlinc's own shared `$default` static bridge -- exactly the same mechanism `DEFAULTBRIDGE-01` already proved for concrete members.
- `DefaultForwarderRuntimeBacking.emitBody` gained a `hostIsInterface` flag driving its `INVOKESTATIC`'s `itf` bit; `apply` reads the augmented root's own `ACC_INTERFACE` flag and, for kotlinc's `-Xjvm-default=disable` legacy shape, retries a forwarder against a real `Svc$DefaultImpls` sibling via a host-bytes reader `RuntimeBackingPass` now threads through `DEFAULT_FORWARD` (mirroring `CASE_CLASS`'s own idiom).
- Real kotlinc 2.4.0 -> Kettle -> scalac 3.x -> JVM proof at jvmTarget 1.8 and 21, the `-Xjvm-default=disable` leg, and both Scala legs (3.9.0 default, 3.3.8 LTS) -- `new SvcImpl().bar()`, `(s: Svc).bar()`, `new SvcImpl().two("a")`, `new BaseImpl().baz()`, `(b: Base).baz()` all return the Kotlin-declared defaults; `bar(9)` is unchanged.
- javap evidence of the patched `Svc`/`Base` class files across all three legs, confirming the interface-flagged `INVOKESTATIC` on the interface host and the unflagged one on the abstract class / `$DefaultImpls` fallback host.

## Task Commits

1. **Task 1: RED -- failing mapper, emitter and real-JVM tests** - `414c7217` (test)
2. **Task 2: GREEN (mapper) -- synthesize default overloads for abstract members** - `a2587adb` (feat)
3. **Task 3: GREEN (emitter) -- interface-aware $default forwarder, real-JVM proof, javap evidence** - `14ca2005` (feat)

_No separate plan-metadata commit -- per this plan's own explicit instruction, `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` are untouched and all phase-level bookkeeping is deferred to 58-07._

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - relaxed the default-overload gate; kept `isAbstract` gating operator-alias/@JvmName forwarders
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt` - new interface/abstract-class/context-parameter mapper tests
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/KotlinToScala3MapperTest.kt` - updated the one pre-existing test that pinned the now-superseded "abstract members get no default overload" behavior
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt` - `hostIsInterface` param on `emitBody`; `apply` computes it and adds the `$DefaultImpls` fallback
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` - threads a host-bytes reader lambda into the `DEFAULT_FORWARD` branch
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt` - interface-root itf=true test, class-root itf=false regression guard
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AbstractMemberDefaultArgumentAcceptanceTest.kt` - real end-to-end acceptance tests (new file)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt` - added a trailing `extraArgs` parameter
- `.planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-02-red.txt` - RED evidence
- `.planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-02-patched-forwarder-javap.txt` - GREEN javap evidence

## Decisions Made
- Kept `isAbstract` gating the operator-alias (`OPERATOR_ALIAS_MAP`) and `@JvmName` forwarder blocks even though the umbrella gate was relaxed, because `OperatorAliasRuntimeBacking.emitBody` hardcodes `INVOKEVIRTUAL` (`isInterface = false` always) -- calling an interface's own abstract member that way is invalid bytecode (needs `INVOKEINTERFACE`), and this shape was never measured. Two pre-existing tests (`ExtensionOperatorAliasMapperTest`, `KotlinToScala3MapperTest`) already pinned "abstract + operator -> no alias" as permanent behavior; both stayed green after re-scoping the gate this way.
- Pinned the Scala-implementor sub-case's measured failure (`InvocationTargetException` wrapping `NoSuchMethodError: <Host>.<name>$(<Host>)`) via `assertThrows` with the exact message, rather than deleting the test or leaving it red -- see New findings below.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Re-scoped the mapper gate to exclude abstract members from operator-alias/@JvmName forwarder synthesis**
- **Found during:** Task 2 (`./gradlew :kettle-mapper:test` after the gate change)
- **Issue:** Removing `isAbstract` from the SHARED early-return gate also exposed the operator-alias and `@JvmName` forwarder blocks (further down the same function) to abstract members for the first time. `OperatorAliasRuntimeBacking.emitBody` always emits a hardcoded `INVOKEVIRTUAL` with `isInterface = false` -- invalid bytecode against an interface's own abstract member. Two pre-existing tests (`ExtensionOperatorAliasMapperTest.an abstract extension-shaped operator... still returns only the primary`, `KotlinToScala3MapperTest.an abstract function still gets no default-argument-overload forwarders and no operator alias`) failed, correctly flagging this as an unintended scope expansion.
- **Fix:** Re-added `!isAbstract` to the operator-alias `if` condition and wrapped the `@JvmName` forwarder block in `if (!isAbstract) { ... }`, keeping DEFARG-04's change scoped exactly to default-argument overloads. Updated the one test (`KotlinToScala3MapperTest`) whose OTHER assertion (the default-overload count) pinned the now-superseded behavior; its operator-alias assertion needed no change.
- **Files modified:** `KotlinToScala3Mapper.kt`, `KotlinToScala3MapperTest.kt`
- **Verification:** `./gradlew :kettle-mapper:test` -- 283/283 pass
- **Committed in:** `a2587adb` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 bug avoidance, keeping the change within DEFARG-04's stated scope)
**Impact on plan:** Necessary correctness fix; no scope creep beyond what the plan's own `<interfaces>` block already flagged as an existing exclusion pattern to preserve where untested.

## Issues Encountered
None beyond the deviation above.

## New findings

**Scala-implementor sub-case (Task 3, `AbstractMemberDefaultArgumentAcceptanceTest.a Scala class implementing the interface calls the defaulted overload`):** a Scala class directly extending a Kotlin interface (`new Svc: def bar(x: Int) = ...`) and calling its own overridden `bar()` fails at runtime with

```
java.lang.reflect.InvocationTargetException
  caused by: java.lang.NoSuchMethodError: 'java.lang.String kettle.sample.Svc.bar$(kettle.sample.Svc)'
```

The `Greeting` control (`interface Greeting { fun hello(): String = "hi" }`, a plain CONCRETE member with no default parameters at all) fails **identically**:

```
java.lang.NoSuchMethodError: 'java.lang.String kettle.sample.Greeting.hello$(kettle.sample.Greeting)'
```

This confirms the gap is **pre-existing for every Kotlin interface with a concrete member** whenever a Scala class extends it directly (dotc's own trait/mixin composition scheme expects a real `<name>$` static forwarder on the interface -- distinct from Kotlin's `<name>$default` mask/marker bridge -- that Kettle does not yet emit for any Kotlin-declared interface member) -- **not** a DEFARG-04 regression, and out of this plan's contained scope. The consuming pattern this plan's own SC1 bar actually requires (`SvcImpl().bar()`, `(s: Svc).bar()`, and equivalent `Base`/`BaseImpl` calls -- i.e. a Kotlin class implementing the interface, called from Scala, never a Scala class implementing a Kotlin interface/trait directly) is unaffected and fully proven. The acceptance test now pins this exact measured `InvocationTargetException`/`NoSuchMethodError` pair via `assertThrows` with a one-line comment, for both the `Greeting` control and the `Svc` subject, so it stays a documented, re-runnable finding rather than a silently-deleted or permanently-red test.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- DEFARG-04 is fully implemented and proven end to end (real kotlinc -> Kettle -> scalac -> JVM), both required jvmTarget legs, both Scala legs, plus the `-Xjvm-default=disable`/`$DefaultImpls` fallback leg.
- Depends on plan 58-01 (DONE) for the ground-truth verdict; this plan itself makes no further changes needed by other 58-0x plans.
- The Scala-implementor `<name>$` static-forwarder gap (see New findings) is a separate, real, pre-existing limitation worth tracking as its own future item -- it affects any Scala class extending a Kotlin interface, independent of default arguments.
- 58-07 (the phase's closing plan) still needs to mark DEFARG-04 complete in `.planning/REQUIREMENTS.md` and update `ROADMAP.md`/`STATE.md` -- deliberately not done here.

---
*Phase: 58-contained-mapper-consumer-path-fixes*
*Completed: 2026-09-28*

## Self-Check: PASSED

- FOUND: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AbstractMemberDefaultArgumentAcceptanceTest.kt`
- FOUND: `.planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-02-red.txt`
- FOUND: `.planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-02-patched-forwarder-javap.txt`
- FOUND: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- FOUND: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt`
- FOUND: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt`
- FOUND: commit `414c7217` (test(58-02): failing tests for abstract-member defaults)
- FOUND: commit `a2587adb` (feat(58-02): synthesize default overloads for abstract members)
- FOUND: commit `14ca2005` (feat(58-02): interface-aware default forwarder for abstract members)
- Missing items: none.
