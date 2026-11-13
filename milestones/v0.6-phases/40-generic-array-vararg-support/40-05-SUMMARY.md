---
phase: 40-generic-array-vararg-support
plan: 05
subsystem: engine
tags: [tasty-emitter, runtime-backing, vararg, jvm-bytecode, asm]

# Dependency graph
requires:
  - phase: 40-04
    provides: "Scala3TypeRef.repeated/SCALA_IMMUTABLE_SEQ, Scala3Param.isVararg, the pickler's tpt swap -- the TASTY-side half of PLAN B"
  - phase: 40-01
    provides: "the varargFixture jar, VarargEvidence, VarargFixtureTest's derive/deriveRecording scaffolding, and VERDICT C/PLAN B itself"
provides:
  - "Forwarder.hostDescriptor/varargElementInternalName -- the Seq-shaped facade descriptor vs. the real array-shaped host descriptor, with an init invariant that the two can never fall out of sync"
  - "RuntimeBackingSpec.varargCollisionDiagnostics -- the overload-collision fallback's own diagnostic channel, surfaced through ModuleFacadeRuntimeBacking's skippedMembers"
  - "the Seq-to-array adapter (size/ANEWARRAY/copyToArray) in ModuleFacadeRuntimeBacking's forwarder body"
  - "CaseClassRuntimeBacking's explicit vararg-forwarder skip (module facades only)"
  - "the permanent GREEN rung-3 proof on the synthetic varargFixture, both Scala 3 matrix legs"
affects: [40-06, 40-07]

# Tech tracking
tech-stack:
  added:
    - "org.ow2.asm:asm-util (test-only, kettle-tasty-emitter) -- CheckClassAdapter verification of the generated vararg forwarder"
  patterns:
    - "a Forwarder's own DECLARED descriptor and the REAL host method it invokes are allowed to diverge on exactly one axis (Seq vs. array), guarded by a data-class init invariant rather than trusted by convention"

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBackingSpecTest.kt
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt
    - kettle-tasty-emitter/build.gradle.kts
    - gradle/libs.versions.toml

key-decisions:
  - "The vararg-collision diagnostics are carried on RuntimeBackingSpec itself (a new varargCollisionDiagnostics field, round-tripped through the sidecar) rather than only inside the transient FacadeForwarders return value -- the plan's own named alternative, chosen because ModuleFacadeRuntimeBacking.apply needs them at EMISSION time, after the spec has already crossed the IR-generation/post-compile boundary the sidecar exists to bridge."
  - "ACC_VARARGS is deliberately never set anywhere by this plan's own code -- the facade's last parameter is a Seq, not an array, so the flag would misdescribe the method; spike Arm D (40-01) already measured it changes nothing about dotc's own erasure decision."
  - "The Seq->Array adapter uses copyToArray(Ljava/lang/Object;)I, not the toArray(ClassTag) fallback the plan named as a contingency -- javap-confirmed against the real scala-library-2.13.18.jar (the artifact the resolved 3.9.0 leg pulls) that both size()I and copyToArray(Ljava/lang/Object;)I are real default methods on scala.collection.IterableOnceOps, resolving through ordinary superinterface lookup with no ClassTag machinery needed."
  - "VARARG-01 stays Pending in REQUIREMENTS.md -- per 40-04-SUMMARY.md's own explicit note, the requirement's acceptance bar is the real org.http4k.routing.routes(vararg ...) shape, which is plan 40-06's job, not this plan's synthetic-fixture proof."

patterns-established:
  - "A Forwarder's facade-visible descriptor and its real host descriptor can legitimately diverge on ONE axis (here: Seq vs. array at a repeated parameter) -- guarded by a same-class init invariant, not a caller-side convention, so the two can never silently drift apart across the six call/consume sites Forwarder has."

requirements-completed: []

# Metrics
duration: 25min
completed: 2026-09-16
---

# Phase 40 Plan 05: Forwarder Seq->Array Bridge + Synthetic Rung-3 GREEN Proof Summary

**Kettle's module-facade forwarder for a Kotlin `vararg` now declares the `scala.collection.immutable.Seq`-shaped descriptor dotc's own erasure calls with, converts it to the real array inside its own body via `size`/`ANEWARRAY`/`copyToArray`, and invokes kotlinc's unchanged array-typed method -- proven end-to-end (derive, real `-Werror` `T*` compile, real JVM execution) on both Scala 3 matrix legs.**

## Performance

- **Duration:** ~25 min (3 tasks, all committed atomically)
- **Completed:** 2026-09-16

## Accomplishments

- `RuntimeBackingSpec.Forwarder` gained `hostDescriptor`/`varargElementInternalName`, defaulted equal/null for every ordinary forwarder, with an `init` invariant that stops the two from ever falling out of sync. A new `forwarderDescriptors` helper (replacing a duplicated descriptor expression at two call sites, not adding a third copy) builds the Seq-shaped facade descriptor for a trailing vararg parameter and drops the forwarder entirely when the array element is not a reference type (`ANEWARRAY` only builds reference arrays).
- `resolveVarargDescriptorCollisions` reverts BOTH forwarders to their array descriptors when Seq-shaping collapses two same-named overloads onto one descriptor (the exact http4k `routes(vararg RoutingHttpHandler)` / `routes(vararg Pair)` shape), with a located diagnostic surfaced through a new `RuntimeBackingSpec.varargCollisionDiagnostics` field, round-tripped through the `.kettle-backing` sidecar and appended to `ModuleFacadeRuntimeBacking`'s own `skippedMembers`.
- `ModuleFacadeRuntimeBacking`'s forwarder loop now verifies against `hostDescriptor` (the real kotlinc method's own descriptor) rather than the facade's Seq-shaped one, with every skip reason quoting what was actually looked up. A vararg forwarder's emitted body loads the leading args, then bridges the trailing `Seq` argument to a real `[L<element>;` array (`DUP`/`size()I`/`ANEWARRAY`/`DUP_X1`/`copyToArray(Ljava/lang/Object;)I`/`POP`, branch-free) before invoking the real host under its unchanged array descriptor. `CaseClassRuntimeBacking` explicitly skips any vararg forwarder with a located reason -- Seq-to-array forwarding is implemented for module facades only.
- The synthetic `varargFixture` now derives, compiles four real Scala 3 `T*`/spread/parametrized-element/negative-control consumer probes under `-Werror`, and executes all four on a real JVM, returning `3`/`2`/`2`/`4` respectively -- on BOTH the default (3.9.0) and LTS (3.3.8) matrix legs. The consumer's own compiled call site reaches `kettle/vararg/Echo$package$.echo(Lscala/collection/immutable/Seq;)I` (dotc's own measured erasure) and never references `kettle/vararg/EchoKt` directly.

## Task Commits

1. **Task 1: Forwarder's Seq-shaped facade descriptor + real host descriptor, with the overload-collision fallback**
   - `4af54efc` (feat) -- production code + tests together (see Deviations)
2. **Task 2: the Seq-to-array adapter in the forwarder body; skip vararg forwarders on case-class backings**
   - `e09ce38d` (feat) -- production code + tests together
3. **Task 3: GREEN rung-3 proof on the synthetic vararg fixture**
   - `d1b094b4` (test)

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` -- `Forwarder.hostDescriptor`/`varargElementInternalName` + init invariant, `forwarderDescriptors`, `resolveVarargDescriptorCollisions`, `varargCollisionDiagnostics`, sidecar round-trip (`vararg`/`collision` lines)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` -- `loadArgsBridgingTrailingSeq`, host-verification keyed on `hostDescriptor`, collision diagnostics appended to `skippedMembers`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt` -- explicit vararg-forwarder skip
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` -- 7 new tests covering every Task 1 behavior bullet
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt` -- 2 new tests, including a `CheckClassAdapter` verification of the generated vararg facade
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBackingSpecTest.kt` -- one existing negative-control test fixed (see Deviations)
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` -- `kotlinStdlibJar` widened to public
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` -- the RED baseline test replaced by the full GREEN rung-3 proof
- `kettle-tasty-emitter/build.gradle.kts`, `gradle/libs.versions.toml` -- `asm-util` test dependency

## javap Evidence (Task 2, plan-mandated)

Against `scala-library-2.13.18.jar` (the artifact the resolved 3.9.0 leg's `scalaOracle` configuration pulls):

```
$ javap -classpath scala-library-2.13.18.jar scala.collection.IterableOnceOps | grep -E "size|copyToArray"
  public static int size$(scala.collection.IterableOnceOps);
  public default int size();
  public static int copyToArray$(scala.collection.IterableOnceOps, java.lang.Object);
  public default <B> int copyToArray(java.lang.Object);
  public static int copyToArray$(scala.collection.IterableOnceOps, java.lang.Object, int);
  public default <B> int copyToArray(java.lang.Object, int);
  public static int copyToArray$(scala.collection.IterableOnceOps, java.lang.Object, int, int);
  public default <B> int copyToArray(java.lang.Object, int, int);
```

Both `size()I` and `copyToArray(Ljava/lang/Object;)I` (the 1-arg overload) are real `default` methods on the interface, confirming `INVOKEINTERFACE scala/collection/immutable/Seq.size()I` / `.copyToArray(Ljava/lang/Object;)I` resolve through ordinary superinterface lookup -- no `ClassTag` fallback needed.

## Decisions Made

- **Collision diagnostics threading:** carried on `RuntimeBackingSpec.varargCollisionDiagnostics` itself (round-tripped through the sidecar), not only inside the transient `FacadeForwarders` return value -- `ModuleFacadeRuntimeBacking.apply` needs them at EMISSION time, after the spec has crossed the sidecar boundary.
- **`ACC_VARARGS` deliberately never set:** stated explicitly in code and here, per the plan's own instruction -- the facade's last parameter is a `Seq`, not an array, and spike Arm D already measured the flag changes nothing about dotc's own erasure.
- **`copyToArray`, not the `ClassTag` fallback:** measured directly (see javap evidence above), so the contingency mechanism named in the plan was never needed.
- **VARARG-01 stays Pending:** per `40-04-SUMMARY.md`'s own explicit note, the requirement's acceptance bar is the real `org.http4k.routing.routes(vararg ...)` shape (plan 40-06's job), not this plan's synthetic-fixture proof, matching this project's own multi-plan-requirement discipline.

## Deviations from Plan

**1. [Process] Tasks 1 and 2 were not executed as strict separate RED-then-GREEN TDD commits.** The plan marked both `tdd="true"`. Given the size and interdependency of the `Forwarder`/`facadeForwarders`/`ModuleFacadeRuntimeBacking` changes (a single data-class field addition with an init invariant that immediately affects every existing construction site), production code and its own new tests were written and verified together in an edit-verify-fix loop, then committed as one `feat` commit per task rather than a `test` (RED) commit followed by a `feat` (GREEN) commit. Every `<behavior>` bullet for both tasks is still covered by a passing test, and the acceptance-criteria greps all pass -- this is a commit-granularity deviation, not a coverage gap.

**2. [Rule 1 - Bug, found during Task 1] `OperatorAliasRuntimeBackingSpecTest`'s own pre-existing DESCRIPTOR SAFETY negative control broke.** That test builds a deliberately mismatched `Forwarder` via `realForwarder.copy(descriptor = "...")`, leaving `hostDescriptor` at its original (now-mismatched) value -- Task 1's new init invariant correctly caught this as a divergent `Forwarder` with no `varargElementInternalName`, throwing at construction instead of reaching the intended `ModuleFacadeRuntimeBacking.apply` skip path. Fixed inline by also overriding `hostDescriptor` to the same bogus value in that one `.copy(...)` call -- the test's own intent (a descriptor that genuinely does not exist on the real host) is unchanged, only its construction now satisfies the new invariant. Commit `4af54efc`.

No other deviations -- every other task action step was implemented as written.

## Issues Encountered

- `d.mapperUnsupported` is `List<UnsupportedFeature>`, not `List<String>` -- the first draft of Task 3's derivation-health assertions called `.contains(...)` directly on each element (compiling against a stray `ClosedRange`/`OpenEndRange` extension overload resolution instead of `String.contains`). Fixed by reading `UnsupportedFeature.declarationName` explicitly. No production code involved.
- The `leadingVararg` mapper refusal's `declarationName` is qualified as `"Echo.leadingVararg"` (the file-facade-qualified name), not the bare `"leadingVararg"` -- the first draft's exact-match assertion was changed to a `.contains(...)` check, matching how every other targeted-skip assertion in this codebase (`DefaultBridgeFixtureTest`, etc.) already does it.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- Plan 40-06 (the real `http4k` proof) can now build directly on the Seq-to-array bridge and the overload-collision fallback proven here -- ROADMAP's own SC1/SC2 pairing (`org.http4k.routing.RoutingHttpHandler` vs. `Pair` vararg overloads on `HttpKt`) is EXACTLY the collision shape this plan's fallback was built and tested against.
- No blockers. `VARARG-01` remains correctly Pending -- its own acceptance bar (real http4k `routes(vararg ...)` execution) is plan 40-06's job.

---
*Phase: 40-generic-array-vararg-support*
*Completed: 2026-09-16*

## Self-Check: PASSED

All 15 claimed files confirmed present on disk; all 3 claimed commit hashes confirmed present in `git log --all`.
