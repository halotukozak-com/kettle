---
phase: 94-shared-test-infra-resolution-derived-stdlib-self-consistency
plan: 02
subsystem: derivation
tags: [bytecode, asm, runtime-backing, kotlin-stdlib, scala3, linkage]

# Dependency graph
requires:
  - phase: 94-01
    provides: "ConsumerJarOracle.kotlinStdlibJar resolving the real published kotlin-stdlib jar by filename, independent of classpath order"
provides:
  - "PlainAccessorRuntimeBacking never writes an accessor/setter that re-declares an ancestor's real final Java-interop bridge"
  - "ClassMemberTable.finalInstanceMethods: name+descriptor of every declared final, non-static, non-private method"
  - "DerivedStdlibSelfConsistencyTest: whole-jar load scan (L1/L2) plus a real Scala 3 ArrayDeque-through-AbstractMutableList consumer proof (S1)"
  - "Measured confirmation that the same collision shape does not occur in 3 derived real-library jars (kotlinx-collections-immutable, koin-core, kotlinx-serialization-json)"
affects: [94-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A superclass-chain walk (capped at 16 hops, mirroring ModuleFacadeRuntimeBacking's own) reads each ancestor's real .class file from the derivation's own rootDir to decide whether a generated accessor would collide with an inherited final bridge"
    - "A per-method, per-descriptor skip (never a name-based special case) keeps the Scala-only mutable setter (<name>_$eq) working even when the paired getter is dropped"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedStdlibSelfConsistencyTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassMemberTable.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt

key-decisions:
  - "Per the plan's deliberate deviation from 94-RESEARCH.md: the skip is per emitted method (getter and setter checked against the inherited-final set independently by their own exact name+descriptor), not a blanket 'skip both' -- the setter's real JVM name (<name>_$eq) never collides with a kotlinc Java-interop bridge, so skipping it unconditionally would have deleted ArrayDeque's own working Scala write path for no linkage benefit"
  - "The measured S1 Scala consumer spelling (list.add/remove/add(0,_)/size/get through an AbstractMutableList[String]-typed reference) compiled -Werror on the first try with zero spelling adjustment -- no ambiguity between remove(Object) and the inherited final remove(int)"

requirements-completed: []

# Metrics
duration: ~35min
completed: 2026-10-20
---

# Phase 94 Plan 02: Derived-Stdlib Self-Consistency (Inherited-Final Accessor Fix) Summary

**PlainAccessorRuntimeBacking now walks the real superclass chain and skips any accessor/setter whose exact name+descriptor an ancestor already declares `final`, fixing the one measured linkage failure (`ArrayDeque.size()I` vs `AbstractMutableList.size()I`) in the freshly re-derived 1251-class kotlin-stdlib jar, with a real Scala 3 consumer now mutating a derived `ArrayDeque` through its `AbstractMutableList` supertype on a real JVM.**

## Performance

- **Duration:** ~35 min
- **Tasks:** 3 completed
- **Files modified:** 4 production/test files changed, 1 test file created, 1 throwaway probe created and deleted

## Accomplishments

- Measured the pre-fix baseline: the existing re-derived `kotlin-stdlib-derived.jar` had exactly 1 linkage failure in 1251 classes (`IncompatibleClassChangeError: class kotlin.collections.ArrayDeque overrides final method kotlin.collections.AbstractMutableList.size()I`), confirmed by a whole-jar `Class.forName` load scan.
- Wrote RED tests at three levels — 7 synthetic ASM-built ancestor-final cases through the real `RuntimeBackingPass` pipeline (`RuntimeBackingPassTest`), a whole-jar load scan plus a real-stdlib control (`DerivedStdlibSelfConsistencyTest` L1/L2), and a real Scala 3 consumer mutating a derived `ArrayDeque` through its `AbstractMutableList` supertype (S1) — all failing for the exact measured wrong value.
- Made it GREEN: `ClassMemberTable` now also collects `finalInstanceMethods`; `PlainAccessorRuntimeBacking.apply` gained an optional `hostClassBytes` reader and walks the root class's own superclass chain to skip any accessor or mutable setter an ancestor already bridges `final`; `RuntimeBackingPass`'s `PLAIN_ACCESSORS` branch now passes the same `rootDir`-backed host-class reader its `CASE_CLASS`/`DEFAULT_FORWARD` siblings already use.
- Re-derived the whole stdlib fresh (`--rerun-tasks`, cache cleared first): the jar's sha256 changed, all 1251 classes now load with zero failures, the derivation report's header counts and every `Kettle: skipped` line are byte-for-byte unchanged (sorted diff empty), and `javap` confirms `ArrayDeque` keeps `getSize()`/`size_$eq(int)` and no longer declares `size()`.
- Measured (not fixed) the same collision shape in 3 derived real-library jars whose classes extend stdlib collections: zero failures in all three (kotlinx-collections-immutable-jvm 115 classes, koin-core-jvm 279 classes, kotlinx-serialization-json-jvm 167 classes).

## Task Commits

Each task was committed atomically:

1. **Task 1: RED — synthetic ancestor-final cases, whole-jar load scan, ArrayDeque Scala consumer** - `3be03c2d` (test)
2. **Task 2: GREEN — skip accessors an ancestor already declares final, re-derive the whole stdlib fresh** - `510b8380` (fix)
3. **Task 3: Generality measurement beyond the stdlib (no fix; throwaway probe, deleted)** - no commit (nothing to commit; tree confirmed clean)

_No separate plan-metadata commit was made: per this plan's own standing-rule override, REQUIREMENTS.md/ROADMAP.md/STATE.md are left untouched by this interim plan, and this SUMMARY.md is committed by itself (see below)._

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassMemberTable.kt` - added `finalInstanceMethods: Set<String>` (name+descriptor of every declared final, non-static, non-private method), populated in the existing one-pass ASM read
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt` - `apply` gained an optional `hostClassBytes: (String) -> ByteArray? = { null }` parameter and a private `inheritedFinalMethods` superclass-chain walk (capped at 16 hops, mirroring `ModuleFacadeRuntimeBacking`); accessors/setters whose exact name+descriptor collides with an inherited final method are filtered out before `ClassFileEditor.augment` runs; a class whose every accessor is already bridged returns `Backed(rootClassBytes)` (unchanged bytes) rather than a false skip
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` - the `PLAIN_ACCESSORS` branch now passes the same `rootDir.resolve("$host.class")` reader closure the `CASE_CLASS`/`DEFAULT_FORWARD` branches already pass
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt` - 7 new `@Test` methods (A-G) pinning the inherited-final collision, a direct and a two-superclasses-up final bridge, two negative controls (non-final, private-final), a multi-accessor case, a mutable-setter case, and an unreadable-ancestor case, plus the shared `buildClass`/`MethodSpec`/`FieldSpec` ASM helper and `declaresMethod` helper
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedStdlibSelfConsistencyTest.kt` (new) - `derivedStdlibJar` resolution by exact filename on `java.class.path`; L1/L2 whole-jar load scans; S1 real Scala 3 `ArrayDequeThroughSupertype` consumer proof

## Decisions Made

- Kept the fix per-method, per-descriptor (never "skip both getter and setter together") — the deliberate deviation from 94-RESEARCH.md's step-3 fix shape, stated in the plan's own objective, confirmed correct: `ArrayDeque` keeps its working `size_$eq(I)V` Scala write path in the final derivation report.
- The Scala consumer call shape (`list.add(_)`, `.remove("b")`, `.add(0, "z")`, `.size`, `.get(i)`) measured through `-Werror` compilation on the first attempt with no overload ambiguity; `remove(Object)` (inherited through `java.util.AbstractList`/`AbstractCollection`) was selected unambiguously over `AbstractMutableList`'s own final index-based `remove(int)`, since a `String` literal cannot convert to `Int`.
- `Backed(rootClassBytes)` (identity bytes, not a new skip reason) is returned when every accessor of a class is already covered by an inherited final bridge, so such a class is correctly reported as backed (through inheritance) rather than appearing as a new, spurious skip line — confirmed by the empty sorted report diff.

## Duplicate-copy probe (Task 2, Step 4)

Grepped every `*RuntimeBacking.kt` for a bare property/forward-named `method(...)` call writing directly onto a real root class (not a Kettle-authored module/companion facade). Besides the now-fixed `PlainAccessorRuntimeBacking`, the following write a bare-named method directly onto a kotlinc-compiled root class and could theoretically collide with an inherited final ancestor bridge of the identical name+descriptor, though none does so in the measured stdlib (0 failures beyond the fixed case) or the 3 swept real libraries:
- `DefaultForwarderRuntimeBacking` (`DEFAULT_FORWARD`): writes the real function's own name as a reduced-arity forwarder directly on root.
- `OperatorAliasRuntimeBacking` (`OPERATOR_ALIAS`): writes the Scala operator-alias name directly on root.
- `DirectBoxBridgeRuntimeBacking` (`DIRECT_BOX_BRIDGE`): writes `bridge.name`/`bridge.hostName` directly on root.
- `ValueClassMemberBridgeRuntimeBacking` / `ValueClassErasureBridgeRuntimeBacking`: write the real member's own name directly on root.
- `CtorDefaultForwarderRuntimeBacking` writes only `<init>` (never virtually dispatched/inherited in the final-method sense), so it is not a candidate for this collision shape.
- `CaseClassRuntimeBacking`/`EnumRuntimeBacking` root-patches generate Kettle-invented Scala `Product`/enum protocol method names (`copy`, `productArity`, `values`, `ordinal`, etc.), not real Kotlin-interop names, making an accidental collision with a real ancestor's final bridge structurally unlikely.
None of these were changed; Step 6's whole-jar scan showed zero new failures beyond the one fixed case, so per the plan's instruction they are recorded here, not touched.

## Generality beyond the stdlib (Task 3)

Measured via a throwaway load-scan probe (`ThrowawayInheritedFinalProbe.kt`, created, run, then deleted; `git status --short`/`git diff --stat` confirmed clean afterward) over the headline derived jar of each of the 3 named real libraries, with the real stdlib and sibling jars on the loader classpath:

- `kotlinx-collections-immutable-jvm-0.5.2.jar`: classes=115, failures=0
- `koin-core-jvm-4.2.2.jar`: classes=279, failures=0
- `kotlinx-serialization-json-jvm-1.11.0.jar`: classes=167, failures=0

No failures occurred in any of the three libraries, so there is no classification to record for plan 94-03's disclosure — the residual risk this probe was built to find (a consumer library class extending a stdlib collection whose final ancestor bridge lives outside the derivation's own `rootDir`) did not materialize in any of the three swept libraries. This is a measured zero, not an assumed one.

## Deviations from Plan

None beyond the plan's own already-named deliberate deviation (per-method skip, not "skip both") — plan executed exactly as written, including the Task 1 Step 1 Scala-spelling measurement (no spelling adjustment needed) and the Task 3 generality probe (measured zero failures, nothing to fix or disclose).

## Measurements

- **Pre-fix derived jar sha256:** `8a36cc0af72aed7299f11c3cb5dd8019f58f2af8f648c9f6bc05b372f84378df`
- **Post-fix derived jar sha256:** `d99b7db29094444308beda16595f9e6b138085c0dd12e91e92ef10c2e3db507f`
- **RED failure messages (quoted from JUnit XML):**
  - `RuntimeBackingPassTest` (4 failures, matching A/B/E/F): e.g. `"Leaf must not re-declare the ancestor's final size()I bridge ==> expected: <false> but was: <true>"`, `"Leaf must not re-declare a final size()I bridge two superclasses up ==> expected: <false> but was: <true>"`, `"size()I must be dropped, the other accessor must not be ==> expected: <false> but was: <true>"`, `"size()I must still be dropped ==> expected: <false> but was: <true>"`
  - `DerivedStdlibSelfConsistencyTest` L1: `"linkage failures in .../kotlin-stdlib-derived.jar: [LoadFailure(className=kotlin.collections.ArrayDeque, exceptionType=IncompatibleClassChangeError, message=class kotlin.collections.ArrayDeque overrides final method kotlin.collections.AbstractMutableList.size()I)] ==> expected: <true> but was: <false>"`
  - `DerivedStdlibSelfConsistencyTest` S1: `java.lang.IncompatibleClassChangeError: class kotlin.collections.ArrayDeque overrides final method kotlin.collections.AbstractMutableList.size()I`
- **Measured Scala consumer spelling:** compiled `-Werror` on the first attempt, no adjustment needed:
  ```scala
  val deque = new ArrayDeque[String]()
  val list: AbstractMutableList[String] = deque
  list.add("a"); list.add("b"); list.add("c")
  list.remove("b")
  list.add(0, "z")
  // ... s"${list.size}:$sb" == "3:zac"
  ```
- **Module test counts (post-fix, from JUnit XML):** `kettle-tasty-emitter` whole module: tests=738, skipped=0, failures=0, errors=0 (16 `@Test` methods in `RuntimeBackingPassTest`, up from 9 pre-plan). `DerivedStdlibSelfConsistencyTest`: tests=3, failures=0, errors=0.
- **Report diff:** `diff <(sort <pre-fix report>) <(sort <post-fix report>)` — empty (exit 0); `grep -ciE "IncompatibleClassChange|overrides final" derivation-report.txt` — 0.
- **javap excerpt (post-fix `kotlin.collections.ArrayDeque`):**
  ```
  public int getSize();
  public void size_$eq(int);
  ```
  (no `public int size();`)
- **Load-scan generality:** post-fix L1 system-out: `classes=1251 failures=0`; control L2 (real stdlib): `classes=994 failures=0`.
- **Commit SHAs:** `3be03c2d` (RED), `510b8380` (GREEN).

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The derived stdlib is now internally linkage-consistent; every later real-library proof test built on top of it inherits a clean `ArrayDeque`/`AbstractMutableList` pair rather than a confirmed-recurring crash.
- The duplicate-copy probe's list of other bare-root-patching `*RuntimeBacking.kt` files is recorded above for future reference, in case a future real library (outside this plan's 3-library sweep) hits the same collision shape through one of them.
- Plan 94-03 ticks `STDLIB-01` (confirmed still `Pending` in `.planning/REQUIREMENTS.md` at this plan's close) and can proceed with its own closing work; the "Generality beyond the stdlib" measurement above (all zero) is ready for 94-03 to cite or fold into its own disclosure, with no adjacent gap to disclose.

## Self-Check: PASSED

- Commit `3be03c2d` found in `git log --oneline --all`
- Commit `510b8380` found in `git log --oneline --all`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedStdlibSelfConsistencyTest.kt` exists
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ThrowawayInheritedFinalProbe.kt` does not exist (deleted); `git status --short`/`git diff --stat` empty for `kettle-testkit/src` and `kettle-tasty-emitter/src`
- `kettle-tasty-emitter` full-module JUnit XML (738 tests, 0 failures, 0 errors) and `DerivedStdlibSelfConsistencyTest` JUnit XML (3 tests, 0 failures, 0 errors) re-confirmed from `build/test-results/test/TEST-*.xml` at commit time
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md` confirmed untouched by this plan (`git diff --stat` on all three is empty)

---
*Phase: 94-shared-test-infra-resolution-derived-stdlib-self-consistency*
*Plan: 02*
*Completed: 2026-10-20*
