---
phase: 121-comment-cleanup
plan: 02
subsystem: testing
tags: [kotlin, comments, kdoc, kettle-consumer-support, denylist]

# Dependency graph
requires: []
provides:
  - "Present-tense kotlinx-coroutines denylist rationale in KotlinJarClassifier.kt"
  - "Recorded, evidence-backed scope decision excluding UnsupportedFeature.kt's trackedAs strings from COMMENT-01"
affects: [121-comment-cleanup]

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt

key-decisions:
  - "UnsupportedFeature.kt's trackedAs values (\"v0.6 candidate\", \"BOUNDS-02 residual (v2)\") are excluded from COMMENT-01's scope: they are a real constructor val read by render() and printed in user-facing diagnostics, not comments. File left byte-identical."

patterns-established: []

requirements-completed: [COMMENT-01]

# Metrics
duration: 1min
completed: 2026-11-05
---

# Phase 121 Plan 02: kotlinx-coroutines denylist comment rewrite Summary

**Rewrote KotlinJarClassifier.kt's kotlinx-coroutines denylist comment from refactor-history narration to a present-tense rule, and recorded with grep evidence why UnsupportedFeature.kt is out of scope for COMMENT-01.**

## Performance

- **Duration:** 1 min
- **Started:** 2026-11-05T07:15:08Z
- **Completed:** 2026-11-05T08:16:11+01:00
- **Tasks:** 1 completed
- **Files modified:** 1 (`KotlinJarClassifier.kt`)

**PLAN_BASE:** `2de949018444012f3290ff816efcfdc0ef8ee200`

## Accomplishments
- COMMENT-01 audit item 7 rewritten: the kotlinx-coroutines denylist comment now states only the current rule and its measured consequence, with no "WAS listed", "pre-v0.8", or "since v0.8/v0.9" wording.
- COMMENT-01 audit item 8 (`UnsupportedFeature.kt`'s `trackedAs` data strings) formally excluded from this phase's scope, with command-level evidence recorded below.

## Task Commits

Each task was committed atomically:

1. **Task 1: Rewrite the kotlinx-coroutines denylist comment, record the UnsupportedFeature.kt exclusion evidence** - `b3b80f70` (docs)

## Files Created/Modified
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt` - kotlinx-coroutines denylist comment rewritten to present tense; no other lines touched.

## Before / After

**Before (lines 16-22):**
```
    // kotlinx-coroutines WAS listed here (pre-v0.8, when suspend fun/coroutines had no representable Scala
    // 3 shape at all). It is now fully derivable -- kettle-coroutines-runtime's own whole-jar derivation
    // (bypassing this classifier entirely, direct ConsumerMain) proves it end-to-end, real JVM, since v0.8/
    // v0.9. Leaving the prefix here silently passed kotlinx-coroutines-core through EVERY consumer-side
    // delivery layer (Gradle/sbt/Mill) unchanged -- real, undereived Kotlin bytecode, not a hypothetical:
    // measured via examples/coroutines-showcase (`Dispatchers.getDefault()` instead of `.Default`,
    // `Flow.collect`'s raw positional `Continuation`/`Object` instead of a derived `using`/union return).
```

**After:**
```
    // kotlinx-coroutines is deliberately NOT in this denylist: it is fully derivable, proven end-to-end on a
    // real JVM by kettle-coroutines-runtime's own whole-jar derivation (which bypasses this classifier and
    // calls ConsumerMain directly). Listing its prefix here would pass kotlinx-coroutines-core through every
    // consumer-side delivery layer (Gradle/sbt/Mill) as raw, underived Kotlin bytecode, measured via
    // examples/coroutines-showcase: `Dispatchers.getDefault()` instead of `.Default`, and `Flow.collect`'s
    // raw positional `Continuation`/`Object` instead of a derived `using`/union return.
```

## Scope decision: UnsupportedFeature.kt excluded

Per the plan's own objective, `UnsupportedFeature.kt` is excluded from COMMENT-01 (audit item 8). `trackedAs` is a
real `val trackedAs: String` constructor field, read by `UnsupportedFeature.render()` and printed into every
refusal diagnostic (`... [label; tracked as <trackedAs>]`). Changing its string values would be a genuine
code/data change, not a comment edit, so this plan leaves the file byte-identical.

Evidence (run against `PLAN_BASE` / current HEAD):

```
$ grep -n 'val trackedAs: String' kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
30:enum class UnsupportedConstruct(val label: String, val trackedAs: String) {
```

```
$ grep -nF 'tracked as ${construct.trackedAs}' kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
169:        " [${construct.label}; tracked as ${construct.trackedAs}]"
```

```
$ grep -nE '"v1\.5 candidate"|"BOUNDS-02 residual \(v2\)"' kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
116:    CLASS_LEVEL_APPLIED_FBOUND("class-level applied type-parameter bound", "BOUNDS-02 residual (v2)"),
128:    FBOUNDED_METHOD_TYPE_PARAMETER("f-bounded method type parameter", "BOUNDS-02 residual (v2)"),
145:        "v0.6 candidate",
```

```
$ git diff --name-only "$PLAN_BASE" -- kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
(empty — no output)
```

A broader check that this plan touched nothing else under `kettle-model/` also returned empty:
```
$ git diff --name-only "$PLAN_BASE" HEAD -- kettle-model/
(empty — no output)
```

**Two disclosed-but-unedited KDoc lines** (named in the plan's objective, kept exactly as-is, not part of this
plan's scope):
- `UnsupportedFeature.kt:47` — `"Kotlin CONTEXT PARAMETERS (\`context(name: Type)\`) are represented — this constant no longer covers them."`
- `UnsupportedFeature.kt:122` — `"... erases the bounded method type-param to \`Object\` in the module-facade forwarder's descriptor, which no longer matches kotlinc's real, bound-erased method —"`

## Decisions Made
- Excluded `UnsupportedFeature.kt`'s `trackedAs` enum-constructor strings from COMMENT-01's literal-string rewrite: they are runtime diagnostic data read by `render()`, not narrative comments, and editing them would violate the phase's comment-only (SC4) guarantee.

## Deviations from Plan

None - plan executed exactly as written.

## Verification

Comment-only check (`PLAN_BASE..HEAD`, filtered to non-`//`/`/**`/`*`/`*/`/blank added-or-removed lines) printed nothing:
```
$ git diff -U0 "$PLAN_BASE" HEAD -- kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt \
  | grep -E '^[+-]' | grep -vE '^(\+\+\+|---) ' | grep -vE '^[+-][[:space:]]*(//|/\*\*|\*/|\*|$)'
(no output)
```

Targeted verify greps:
- `grep -cE 'WAS listed|pre-v1\.7|since v1\.7|v2\.0' KotlinJarClassifier.kt` → `0`
- `grep -cF 'kotlinx-coroutines is deliberately NOT in this denylist' KotlinJarClassifier.kt` → `1`
- `grep -cF 'Dispatchers.getDefault()' KotlinJarClassifier.kt` → `1`

Build/test (run in an isolated detached worktree at `/tmp/kettle-121-02-wt`, per the project's parallel-builds
isolation guidance, since plans 121-01/121-03 were executing concurrently in the shared main tree):
```
./gradlew :kettle-consumer-support:compileKotlin :kettle-consumer-support:test --rerun --continue --console=plain
BUILD SUCCESSFUL in 8s
```
JUnit XML totals (fresh run, 3 suites):
- `KotlinJarClassifierTest`: 12 tests, 0 failures, 0 errors, 0 skipped
- `KettleDoctorReportTest`: 9 tests, 0 failures, 0 errors, 0 skipped
- `DerivedJarCacheTest`: 8 tests, 0 failures, 0 errors, 0 skipped
- **Total: 29 tests, 0 failures, 0 errors, 0 skipped**

Worktree removed after the run (`git worktree remove --force`); confirmed clean with `git worktree list`.

## Issues Encountered
None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- COMMENT-01 audit item 7 is closed for this file. The full COMMENT-01 requirement (items 1-10, minus the
  excluded item 8) depends on the other 121-xx plans (mapper/model/tasty-emitter clusters) landing too.
- Per this plan's own protocol, STATE.md/ROADMAP.md/REQUIREMENTS.md are NOT touched here — the closing plan
  121-05 is responsible for ticking COMMENT-01 off once every contributing plan has landed.
- `UnsupportedFeature.kt` remains completely untouched by this plan, confirmed by `git diff --name-only`.

---
*Phase: 121-comment-cleanup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- `.planning/phases/121-comment-cleanup/121-02-SUMMARY.md` — FOUND
- Commit `b3b80f70` (KotlinJarClassifier.kt rewrite) — FOUND in `git log --oneline --all`
- Commit `b46c3efd` (this summary) — FOUND in `git log --oneline --all`
- `UnsupportedFeature.kt` and the rest of `kettle-model/` — confirmed empty diff against `PLAN_BASE` at both
  task-time and self-check time
