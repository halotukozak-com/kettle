---
phase: 91-sweep-wave-2-collections-logging-html-reified
plan: 01
subsystem: testing
tags: [kotlinx-collections-immutable, scala3, consumer-proof, persistent-collections, unresolved-supertype]

# Dependency graph
requires: []
provides:
  - "Real, derived kotlinx-collections-immutable-jvm-0.5.2 jar proven via a real Scala 3 consumer: persistentListOf vararg + PersistentList's own immutable add, and mutate{} batch mutation, both value-asserted and provably non-mutating of the original"
  - "A newly-measured, disclosed engine gap: any member a Kotlin interface inherits ONLY via an unresolved kotlin.collections.* supertype classifier (Collection/List/Map/MutableList) is entirely invisible to a Scala consumer of the derived jar, even though the real bytecode already implements java.util.Collection/List/Map directly -- affects PersistentList.Builder.add, PersistentList.size, PersistentMap.containsKey, PersistentMap.get"
affects: [91-05-closing-disclosure, docs/FEATURE_PARITY.md]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Gap-pinning via an isolated compile-only probe + its own @Test method, asserting the exact measured scalac error fragment for each broken member, so a real unresolved-supertype gap is disclosed without blocking the rest of the suite"
    - "When a plan's own named mechanism (here: the builder()/add()/build() DSL) is measured unreachable, adapt passing assertions to an EQUALLY real, explicitly-declared alternate member of the same idiom (here: PersistentList's own immutable add(E)) rather than silently failing the whole suite or weakening to a non-value check -- and still pin the original named mechanism's own exact failure separately, disclosed, never silently routed around"
    - "toString() is always reachable on a Kettle-derived type (inherited from java.lang.Object, never blocked by an unresolved Kotlin-level supertype) and is a legitimate real-value check when the idiomatic accessor (size/get/containsKey) is itself the thing found unreachable"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt
    - .planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-kotlinx-collections-immutable.md
  modified: []

key-decisions:
  - "Verdict PARTIAL, not FULL PASS: 4/8 planned assertions pass on a real Scala 3/JVM round trip (persistentListOf vararg + immutable add, and mutate{} batch mutation, both proving persistence); the other 4 are pinned gaps, all tracing to ONE systemic root cause -- MetadataModuleExtractor records kotlin.collections.{Collection,List,Map,MutableList} as 'unresolved supertype classifier on the classpath' for this library's own supertype-implementing interfaces, and Kettle drops every member sourced ONLY from that unresolved supertype (never redeclared locally) rather than falling back to the real JVM-level java.util.Collection/List/Map the bytecode already carries."
  - "Probe A (base.builder().apply{add(4)}.build()) is the plan's own named builder-DSL mechanism and is measured entirely unreachable (Builder.add is purely inherited from kotlin.collections.MutableList, never locally redeclared) -- rather than silently substitute or silently fail the whole suite, this plan adapted the 2 'does growing a copy leave the original unchanged' assertions to PersistentList's own explicitly-declared, non-inherited immutable add(E): PersistentList<E> (an equally real, equally public member of the same persistent-collection idiom), and separately pinned the literal builder().add() mechanism as its own named gap, disclosed, not routed around silently."
  - "PersistentList.size() is ALSO unreachable (Collection-inherited), independent of which growth path is used -- there is no idiomatic non-hacky alternate for a numeric size check (parsing toString() to count elements would itself be a hand-rolled workaround), so this one is pinned rather than worked around."
  - "PersistentMap.containsKey/get are unreachable (Map-inherited) with no idiomatic alternate either (toString()-substring-parsing would be the same kind of hand-rolled workaround rejected for size()) -- all 3 of the plan's originally-planned Map assertions (C1-C3) are pinned as one gap test; PersistentMap.put itself (explicitly, directly declared, NOT inherited) is confirmed separately working and unaffected, cited in evidence as supporting context outside the 8 counted rows."

patterns-established:
  - "An unresolved Kotlin-level supertype classifier (kotlin.collections.*) silently drops ALL of that supertype's members from the derived TASTY, even when the real JVM bytecode already implements the equivalent java.util.* interface directly -- any future library whose Kotlin source implements kotlin.collections.{Collection,List,Map,Set,Mutable*} directly (rather than redeclaring every member locally) is likely to hit the exact same gap family."

requirements-completed: [COMMUNITY-07]

# Metrics
duration: ~2h
completed: 2026-10-20
---

# Phase 91 Plan 01: kotlinx-collections-immutable real-library consumer proof Summary

**Persistent-collection builder-DSL idiom proven against the real derived kotlinx-collections-immutable-jvm-0.5.2 jar on a real Scala 3/JVM round trip -- 4/8 value assertions pass (vararg + immutable add, mutate{}); 4 are pinned gaps tracing to one systemic "unresolved kotlin.collections.* supertype drops all its members" root cause, verdict PARTIAL.**

## Performance

- **Duration:** ~2h of active tool-calling
- **Completed:** 2026-10-20
- **Tasks:** 2/2 completed
- **Files modified:** 2 (both created)

## Accomplishments
- Fast-forwarded this worktree's branch onto `master` first (it had been created before Phases 89-91's
  planning docs and `kettle-testkit` infrastructure landed there) -- a lossless, pure fast-forward merge
  (this branch's own tip was already an ancestor of `master`), needed to even see the plan, research, and
  template files this execution required.
- Derived the real, unmodified `kotlinx-collections-immutable-jvm-0.5.2.jar` through the production
  `DerivedJarAssembler` (headline jar only; 2 underived siblings: `kotlin-stdlib-2.4.20.jar`,
  `annotations-13.0.jar`) and gated all 9 planned DSL smoke call sites against the full derivation report
  (0 `skipped`, 0 `mapperUnsupported`, 6 own-scoped `frontEndDiagnostics` -- all "unresolved supertype
  classifier" notes, none matching a forbidden call-site term) before any value assertion ran.
- Value-asserted, on a real JVM: `persistentListOf(1, 2, 3)` (the vararg call Phase 40's generic-array-vararg
  fix specifically targets) followed by `PersistentList`'s own immutable `add(4)`, proving persistence
  (`base` stays `[1, 2, 3]`, the grown copy is `[1, 2, 3, 4]`); and `mutate{}` batch-mutating a list in one
  call (`base2` stays `[a, b]`, `mutated` becomes `[b, c]`) -- 4/4 pass.
- Found and pinned, as two isolated gap tests asserting the exact measured `scalac` error fragments (never
  fixed, per this milestone's scope override): (1) `PersistentList.Builder.add` and `PersistentList.size`
  both unreachable (inherited only via unresolved `kotlin.collections.MutableList`/`Collection`); (2)
  `PersistentMap.containsKey`/`.get` both unreachable (inherited only via unresolved
  `kotlin.collections.Map`), while confirming `PersistentMap.put` itself (explicitly, directly declared)
  works correctly.
- Identified and documented the systemic root cause common to both gaps: Kettle's `MetadataModuleExtractor`
  records `kotlin.collections.{Collection,List,Map,MutableList}` as an "unresolved supertype classifier on
  the classpath" for this library's own interfaces, and appears to drop every member sourced ONLY from that
  unresolved supertype -- even though the real JVM bytecode already implements the equivalent
  `java.util.Collection`/`List`/`Map` directly (confirmed via `javap -p`). This is a substantially larger and
  more consequential finding than the ROADMAP's own framing of this library as a low-risk "cleanest
  candidate."

## Task Commits

Each task was committed atomically:

1. **Task 1: Create the flat kotlinx-collections-immutable proof class, derive the real jar, and gate the smoke call sites** - `e671ccd8` (test)
2. **Task 2: Value-asserted Scala smoke tests for persistentListOf/builder/build, mutate{}, and persistentMapOf/put; record the verdict** - `96c374d2` (test)

No separate plan-metadata commit beyond this SUMMARY, per the standing project override for this milestone:
this plan touches no STATE.md/ROADMAP.md/REQUIREMENTS.md/docs/ and makes no `gsd-tools` state-mutating call.

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt` -
  Flat consumer-proof class: derives the real headline jar, gates its call sites, 5 `@Test` methods (1 gate
  + 2 passing value-asserted probes + 2 isolated gap-pinning tripwire tests).
- `.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-kotlinx-collections-immutable.md` -
  Measured `javap` call shapes, verbatim derivation report, call-site gate, 8-row smoke-results table, both
  gaps found (with mechanism hypotheses and verbatim `scalac` errors), the template §10 evidence row, and
  the single verdict line `KOTLINX-COLLECTIONS-IMMUTABLE-VERDICT: PARTIAL`.

## Decisions Made
- Verdict is **PARTIAL**: 4/8 planned assertions pass; the other 4 are pinned gaps, all one root cause.
- Probe A's 2 "growth leaves the original unchanged" assertions were adapted to `PersistentList`'s own
  explicitly-declared immutable `add(E)` once `Builder.add` was measured unreachable -- an equally real,
  equally public alternate member of the same persistent-collection idiom, disclosed as a substitution, with
  the original named `builder().add().build()` mechanism separately pinned as its own gap.
- `PersistentList.size()` and `PersistentMap.containsKey`/`.get` have no idiomatic non-hacky alternate (a
  `toString()`-parsing workaround would itself be a hand-rolled substitute for the real accessor), so all 4
  of those planned assertions are pinned rather than worked around.
- `PersistentMap.put` itself is confirmed working (explicitly declared, not inherited) and is cited in
  evidence as supporting context, but is NOT counted among the 8 rows (the acceptance bar requires exactly
  8, matching the plan's own original 3+2+3 breakdown).

## Deviations from Plan

### Auto-fixed Issues (Rule 3 -- environment/own test-authoring bugs, not Kettle engine gaps)

**1. [Rule 3 - Blocking] This worktree's branch was created before Phases 89-91 landed on `master`**
- **Found during:** initial file reads (the plan, research, and acceptance-template files this execution
  requires did not exist in this worktree at all).
- **Issue:** the 4 parallel worktree branches for this wave were all still pointed at the commit just before
  Phase 89's planning docs, `kettle-testkit` probe wiring, and engine fixes landed on `master`.
- **Fix:** `git merge --ff-only master` -- a lossless, pure fast-forward (this branch's own tip was already
  an ancestor of `master`'s history, so no local work was at risk and no conflict was possible).
- **Files modified:** none beyond the fast-forward itself (83 files, all pre-existing upstream work, not
  authored by this plan).
- **Commit:** none -- the fast-forward moved the branch pointer; it created no new commit of its own.

**2. [Rule 3 - Blocking] `cd <absolute main-checkout path> && ./gradlew ...` silently ran Gradle against the
main checkout instead of this worktree**
- **Found during:** the first Task 1 test run (new test file was never compiled; Gradle's own `properties`
  task confirmed `rootDir` resolved to the main checkout, not this worktree, whenever the command's own `cd`
  prefix was used).
- **Issue:** running the plan's own literal verify command (which `cd`s to the hardcoded absolute repo
  path) from inside this isolated worktree overrides the worktree's own working directory, so every `./gradlew`
  invocation built and tested the WRONG checkout.
- **Fix:** ran every `./gradlew` invocation directly from this worktree's own root (no `cd` prefix) for the
  remainder of the plan.
- **Files modified:** none (a command-invocation fix, not a file change).
- **Commit:** none (no file change to commit).

**3. [Rule 1 - Bug] `java.util.List.removeAt` does not exist (Kotlin-only method name)**
- **Found during:** Task 2's first `MutateProbe`/combined-probe compile attempt.
- **Issue:** used the Kotlin stdlib's own `MutableList.removeAt(index)` name inside a Scala lambda typed as
  plain `java.util.List[String]` (the mutate function's real, erased lambda-parameter type) -- the real JDK
  method is `remove(int index)`.
- **Fix:** `it.remove(0)` instead of `it.removeAt(0)`.
- **Files modified:** the test file (within the Task 2 commit).
- **Commit:** `96c374d2`

**4. [Rule 1 - Bug] A shared multi-line Kotlin-string "helper" interpolated into a larger `.trimIndent()`
template broke Scala 3's significant-whitespace parsing**
- **Found during:** Task 2's first compile attempt (two `[E018]`/`[E103]` syntax errors from the embedded
  `fmt` helper's own re-indentation once spliced into the outer template).
- **Issue:** `$fmtHelperSrc` interpolated a separately-`trimIndent()`'d block into the middle of another
  `trimIndent()`'d block at a different indentation level, producing inconsistent leading whitespace Scala 3
  rejected.
- **Fix:** dropped the shared helper entirely in favor of `.toString()` (always reachable, inherited from
  `java.lang.Object`) once the underlying gap made per-element iteration moot anyway.
- **Files modified:** the test file (within the Task 2 commit).
- **Commit:** `96c374d2`

---

**Total deviations:** 4 (2 environment/Rule-3 blocking issues with no file-level fix to commit, 2 Rule-1 own
test-authoring bugs fixed within the Task 2 commit). Separately, 2 REAL engine gaps were found and
DISCLOSED (not fixed) per the milestone's scope override -- see "Gaps found" in the evidence file.

## Issues Encountered
- The two environment issues above (stale worktree branch, and the plan's own literal `cd <path> &&
  ./gradlew` verify-command prefix silently targeting the wrong checkout) cost the most iteration time; both
  are now resolved and documented above for any sibling plan (91-02/91-03/91-04) hitting the same pattern in
  its own parallel worktree.
- The magnitude of the "unresolved kotlin.collections.* supertype drops all its members" gap was not
  anticipated by the plan or research -- the ROADMAP characterized this library as the wave's lowest-risk,
  "cleanest candidate" (zero siblings, zero reified). It is genuinely clean on those two specific axes, but
  carries a much larger, previously-undisclosed representability gap on a different axis entirely (inherited
  JDK-interop members via an unresolved Kotlin stdlib supertype).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- 91-05 (closing disclosure) can cite both pinned gaps directly from
  `91-EVIDENCE-kotlinx-collections-immutable.md`'s "Gaps found" section for its `docs/FEATURE_PARITY.md`
  rows: a single systemic finding -- any member inherited ONLY via an unresolved `kotlin.collections.*`
  supertype classifier (not locally redeclared) is invisible to a Scala consumer of a Kettle-derived jar,
  even when the real JVM bytecode already implements the equivalent `java.util.*` interface directly.
- This finding is likely NOT unique to `kotlinx-collections-immutable` -- 91-05 or a future fix milestone
  may want to check whether `kotlinx-html`'s `TagConsumer`/other wave-2 libraries' own interfaces implement
  `kotlin.collections.*` directly in the same way.
- No blockers for 91-02/91-03/91-04: this plan's files (`KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`,
  `91-EVIDENCE-kotlinx-collections-immutable.md`) are fully disjoint from theirs, and no shared fixture or
  `build.gradle.kts` was touched.

---
*Phase: 91-sweep-wave-2-collections-logging-html-reified*
*Completed: 2026-10-20*

## Self-Check: PASSED

- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt
- FOUND: .planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-kotlinx-collections-immutable.md
- FOUND commit: e671ccd8
- FOUND commit: 96c374d2
