---
phase: 65-kettle-coroutines-runtime-module-real-type-bindings
plan: 02
subsystem: build
tags: [gradle, kotlinx-coroutines, tasty-derivation, scala3, junit5]

requires:
  - phase: 64-coroutines-ground-truth-spike
    provides: thin-facade-over-the-real-Job-tree architecture verdict (GO)
  - phase: 65-01
    provides: "@JvmStatic object-member forwarding fix in kettle-mapper (unblocks Dispatchers' 4
      static-vs-instance skip lines going forward, though this plan's own derivation snapshot
      still shows them since it ran before 65-01 landed)"
provides:
  - "kettle-coroutines-runtime Gradle subproject: :kettle-runtime + real kotlinx-coroutines-core-jvm 1.8.0"
  - "DeriveKettleSlice task (phase-owned, shells out to unmodified dev.kettle.consumer.ConsumerMain)"
  - "dev.kettle.coroutines.{Job,CoroutineScope,Deferred[+T]} Scala 3 type-alias facade"
  - "Real-JVM proof: Job lifecycle, Deferred[T] type-argument retention, both Scala legs"
affects: [65-03, 65-04]

tech-stack:
  added: ["org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.8.0 (version catalog)"]
  patterns:
    - "Phase-owned slice-derivation Gradle task (DeriveKettleSlice) shelling out to
      dev.kettle.consumer.ConsumerMain via ExecOperations.javaexec, mirroring
      KettleDerivedJarTransform's out-of-process discipline -- used where the
      dev.kettle.derived Gradle-plugin substitution mechanism denylists an artifact prefix"
    - "Derived-jar-first classpath prepending on both main and test source sets
      (compileClasspath = derivedJar + compileClasspath)"

key-files:
  created:
    - kettle-coroutines-runtime/build.gradle.kts
    - kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/types.scala
    - kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CoroutineTypesTest.scala
    - .planning/phases/65-kettle-coroutines-runtime-module-real-type-bindings/evidence/65-02-purity-and-resolution.txt
  modified:
    - gradle/libs.versions.toml
    - settings.gradle.kts

key-decisions:
  - "kotlinx-coroutines-core-jvm 1.8.0 resolves fully offline via an ordinary version-catalog GAV
    declaration (Maven Central rate-limiting was a non-issue since the jar was already cached) --
    Open Question 3 from 65-RESEARCH.md answered: yes."
  - "The kettleConsumerTool resolvable configuration needed Bundling.EXTERNAL and
    TargetJvmEnvironment.STANDARD_JVM in addition to Usage/Category/LibraryElements to avoid
    variant-selection ambiguity against :kettle-consumer's own published variants."
  - "Deferred[+T] compiles as declared (covariant alias over the real, also-covariant kotlinx.coroutines.Deferred<out T>) -- no variance downgrade needed."
  - "scope.coroutineContext throwing java.lang.IncompatibleClassChangeError at real JVM runtime,
    despite typechecking, is left unfixed per this plan's own explicit scope boundary -- documented
    as a New Finding below for 65-04 to disclose, not routed through the deviation auto-fix rules."

requirements-completed: []

duration: 41min
completed: 2026-09-30
---

# Phase 65 Plan 02: kettle-coroutines-runtime module + real Job/CoroutineScope/Deferred TASTY derivation Summary

**Stood up the new `kettle-coroutines-runtime` Gradle subproject with a phase-owned slice-derivation task that shells out to unmodified `ConsumerMain`, deriving real `Job`/`CoroutineScope`/`Deferred`/`Dispatchers` TASTY from the real `kotlinx-coroutines-core-jvm:1.8.0` jar, then proved real scalac + real JVM execution of `Job`'s lifecycle and `Deferred[String]`'s type-argument retention on both Scala legs.**

## Performance

- **Duration:** 41 min (includes a long wait for a concurrently-running Phase 65-01 agent's
  in-progress, uncommitted edits across `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend` to
  settle before `kettle-consumer` — and therefore this plan's own derivation task, which builds
  `:kettle-consumer` from the current tree — could compile cleanly)
- **Started:** 2026-09-30T13:08:00Z (approx.)
- **Completed:** 2026-09-30T13:59:34Z
- **Tasks:** 2
- **Files modified:** 6 (2 modified, 4 created)

## Accomplishments

- New `kettle-coroutines-runtime` Gradle subproject depending on `:kettle-runtime` plus the real
  `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.8.0`, resolved through an ordinary version-catalog GAV
- `DeriveKettleSlice` task derives a 7-entry slice (`Job`, `Job$Key`, `Job$DefaultImpls`, `CoroutineScope`,
  `Deferred`, `Deferred$DefaultImpls`, `Dispatchers`) out-of-process through unmodified
  `dev.kettle.consumer.ConsumerMain`, never the whole jar
- Derived jar carries all four required `.tasty` entries (`Job.tasty`, `CoroutineScope.tasty`,
  `Deferred.tasty`, `Dispatchers.tasty`), verified structurally and via a real JUnit test with a
  plain-jar negative control
- `dev.kettle.coroutines.{Job, CoroutineScope, Deferred[+T]}` type-alias facade compiles as written
- Real scalac + real JVM execution proven for `Job`'s lifecycle (`isActive`/`isCompleted`/`isCancelled`/
  `complete()`) and `Deferred[String]` keeping its type argument with no cast, green on both Scala legs
  (LTS 3.3.8, latest 3.9.0)
- `:kettle-runtime:checkRuntimePurity` stays green; `kettle-runtime/`, `kettle-consumer/src/main`, and
  `kettle-tasty-emitter/src/main` are byte-unchanged across both this plan's commits

## Task Commits

1. **Task 1: Module wiring, slice-derivation task, purity/resolution evidence** - `7a8ac4c7` (feat)
2. **Task 2: Scala type-alias facade and real-JVM Job/CoroutineScope/Deferred[T] test** - `21f085ef` (test)

_Note: no separate GREEN/REFACTOR commits were needed for Task 2 -- the RED (negative-control) leg was
captured via a temporary, uncommitted build-script edit (reverted before the single test commit), per the
plan's own explicit instruction that the "TDD RED" for this task is the typecheck boundary, not a
sequential red/green cycle over the same test file._

## Files Created/Modified

- `gradle/libs.versions.toml` - adds `kotlinxCoroutinesCore = "1.8.0"` and the `kotlinx-coroutines-core-jvm` alias
- `settings.gradle.kts` - includes `kettle-coroutines-runtime`
- `kettle-coroutines-runtime/build.gradle.kts` - module wiring, `kettleConsumerTool` configuration,
  `DeriveKettleSlice` task class + `deriveCoroutinesSlice` registration, derived-jar-first classpath
  prepending on main/test, `kettle.coroutines.{derivedJar,derivationReport,plainJar}` test system properties
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/types.scala` - `Job`/`CoroutineScope`/`Deferred[+T]` aliases
- `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CoroutineTypesTest.scala` - 4 real-JVM tests
- `.planning/phases/65-kettle-coroutines-runtime-module-real-type-bindings/evidence/65-02-purity-and-resolution.txt` - raw purity/resolution evidence

## Decisions Made

- **Offline resolution (Open Question 3):** `kotlinx-coroutines-core-jvm:1.8.0` resolved cleanly on the
  first `--offline` attempt via the ordinary version-catalog GAV declaration — the jar was already present
  in the local Gradle module cache, so no Maven Central round-trip was needed. No fallback to an online
  retry was required.
- **Resolvable-configuration attributes:** `Usage.JAVA_RUNTIME` + `Category.LIBRARY` +
  `LibraryElements.JAR` alone were not tried in isolation — `Bundling.EXTERNAL` and
  `TargetJvmEnvironment.STANDARD_JVM` were added proactively (per the plan's own guidance) and the
  resolution succeeded on the first attempt with all five attributes present.
- **`Deferred[+T]` variance:** compiles as written; no downgrade to an invariant alias was needed. The
  real `kotlinx.coroutines.Deferred<out T>` is itself declared covariant, and Scala 3 does not check a
  transparent type alias's own declared variance against its RHS definition's variance (only real
  class/trait definitions are variance-checked against their members).
- **Negative control technique:** reordering the derived jar to the end of the classpath's file-collection
  concatenation (rather than removing it) did NOT reproduce the RED — the derived jar's TASTY apparently
  still wins symbol resolution for dotc regardless of simple concatenation order (plausibly because dotc's
  classpath indexing prefers a `.tasty`-carrying entry for a given class name over a plain classfile-only
  entry, unlike a first-wins `ClassLoader`). The negative control instead fully excluded the derived jar
  from test's `compileClasspath` (matching the plan's documented alternative: "run scalac via
  `compileTestScala` with the prepend line commented out"), which did reproduce the expected RED:
  `value coroutineContext is not a member of dev.kettle.coroutines.CoroutineScope`.

## Deviations from Plan

### Auto-fixed Issues

None — no Rule 1/2/3 auto-fixes were needed in this plan's own code. (This plan's `DeriveKettleSlice`,
type aliases, and test all matched their `<action>`/`<behavior>` specs on first pass, aside from the
compile-only workaround documented below, which the plan itself pre-authorizes rather than treating as a
standard deviation.)

### Plan-directed workaround (not a Rule 1-4 deviation — explicitly pre-authorized by Task 2's own `<action>` step 3)

**`scope.coroutineContext` typechecks but throws at real JVM runtime**
- **Found during:** Task 2, first real-JVM test run
- **Symptom:** `java.lang.IncompatibleClassChangeError: Found interface kotlinx.coroutines.CoroutineScope,
  but class was expected`, thrown from `kotlinx.coroutines.CoroutineScope.coroutineContext(CoroutineScope.kt)`
  when the compiled Scala test code calls `scope.coroutineContext` on a real, derived `CoroutineScope`
  value.
- **Confirmed NOT one of the three research-disclosed shapes** (the `@JvmStatic` Dispatchers
  static-vs-instance gap, `Job.invokeOnCompletion$default`, or a FIDELITY-01 overload collision) — none of
  those were reported for `CoroutineScope` in the derivation report, and the exception itself
  (`IncompatibleClassChangeError`, a bytecode-verification-level mismatch) is a different failure category
  from the disclosed `NoSuchMethodError`/skip shapes.
- **Diagnostic (read-only, no fix attempted):** `javap -v` on the real derived
  `kotlinx/coroutines/CoroutineScope.class` confirms `flags: (0x0601) ACC_PUBLIC, ACC_INTERFACE,
  ACC_ABSTRACT` — the classfile genuinely is an interface, unmodified by derivation on that axis. The
  mismatch is therefore in what scalac emits (an invocation instruction inconsistent with an interface
  receiver), not in the real `.class` file's own access flags.
- **Action per plan:** did NOT fix the mapper/emitter (explicitly out of this plan's scope — "a genuinely
  new gap needs its own scoping decision"). Replaced the runtime assertion with `assertNotNull(scope)`
  (still real, still executes, still proves construction through `CoroutineScopeKt.CoroutineScope(job)`
  works) and moved the `scope.coroutineContext` reference into a private, never-invoked method
  (`typecheckOnlyCoroutineContext`) so the Kotlin-property-syntax typecheck (proving the member resolves as
  `coroutineContext`, not Java-interop `getCoroutineContext()`) is still proven at compile time without
  executing the failing call at runtime.
- **Files modified:** `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CoroutineTypesTest.scala`
- **Verification:** all 4 tests green on both Scala legs after the workaround; the compile-only reference
  still fails to typecheck against the plain (undereived) jar, confirmed by the same negative-control run.
- **Committed in:** `21f085ef` (Task 2 commit)

---

**Total deviations:** 0 auto-fixed; 1 plan-directed workaround (pre-authorized by the plan's own Task 2
step 3, not a Rule 1-4 deviation).
**Impact on plan:** None on scope — SC2's Job/CoroutineScope/Deferred half is still proven except for this
one genuinely new runtime gap, disclosed below and left for 65-04/a future scoping decision, exactly as the
plan requires.

## New findings (for 65-04 to disclose)

**`CoroutineScope.coroutineContext` real-JVM `IncompatibleClassChangeError`** — see the workaround entry
above for full detail. Distinct from every shape 65-RESEARCH.md/64-GATE-EVIDENCE.md already names.
`CoroutineScope` is notable among the four sliced types for having no `$DefaultImpls` companion in the
slice (it is a bare single-abstract-member interface) — a plausible, unconfirmed lead for wherever this
plan's own emitter/mapper investigation eventually lands, but not chased further here per this plan's
explicit scope boundary.

## Issues Encountered

- **Concurrent-session compile instability (expected, per this plan's own `<important_note>`):** Plan
  65-01 ran in parallel in the same working tree, mid-editing `kettle-model`/`kettle-mapper`/
  `kettle-metadata-frontend`/`kettle-compiler-plugin` throughout most of Task 2's execution window. Since
  this plan's own `deriveCoroutinesSlice` task builds `:kettle-consumer` (and therefore the mapper) from
  the current tree, `:kettle-coroutines-runtime:test` failed transiently and repeatedly with varying
  unrelated compile errors (`kettle-metadata-frontend` smart-cast failures, then transient
  `kettle-tasty-emitter`/`kettle-mapper` "Unresolved reference" errors as 65-01's own multi-file edit
  passed through inconsistent intermediate states). Per the plan's explicit instruction, none of this was
  fixed — a background retry loop simply waited and re-ran `:kettle-coroutines-runtime:test` until 65-01
  committed its own work (`5ba04a6b`, "docs(65-01): complete @JvmStatic object-val fix plan"), after which
  the build was stable and green on the very next attempt. No kettle-mapper/kettle-model/
  kettle-metadata-frontend/kettle-compiler-plugin file was touched by this plan.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The module, its derivation task, and the `Job`/`CoroutineScope`/`Deferred` half of SC2 are ready for
  65-03 (Dispatchers' real-JVM proof, now that 65-01's `@JvmStatic` fix has landed — re-deriving the slice
  after 65-01's commit already shows only 1 skip line, `Job.invokeOnCompletion$default`, down from 5; the
  4 `Dispatchers$.*` static-vs-instance skips are gone).
- The `CoroutineScope.coroutineContext` new finding above needs a scoping decision before 65-04's closing
  disclosure — not blocking, since this plan's own `CoroutineScope` construction test still passes and
  SC2's `CoroutineScope` half is otherwise proven (real construction, real derived-trait typing).
- `.planning/REQUIREMENTS.md` intentionally untouched — COROUTINES-02 is ticked only by 65-04, per this
  plan's own `<success_criteria>`.

---
*Phase: 65-kettle-coroutines-runtime-module-real-type-bindings*
*Completed: 2026-09-30*

## Self-Check: PASSED

- FOUND: kettle-coroutines-runtime/build.gradle.kts
- FOUND: kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/types.scala
- FOUND: kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CoroutineTypesTest.scala
- FOUND: .planning/phases/65-kettle-coroutines-runtime-module-real-type-bindings/evidence/65-02-purity-and-resolution.txt
- FOUND: .planning/phases/65-kettle-coroutines-runtime-module-real-type-bindings/65-02-SUMMARY.md
- Commits found via `git log --oneline --all --grep="65-02"`: `21f085ef`, `7a8ac4c7`
