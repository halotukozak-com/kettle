---
phase: 01-foundation-test-harness
plan: 03
subsystem: testing
tags: [scala3, tasty-query, tasty, kotlin, junit5]

# Dependency graph
requires:
  - phase: 01-foundation-test-harness (Plan 02)
    provides: ScalaOracle (in-process, classloader-isolated Scala 3 compiler/executor) and ScalaFixtures placeholder source
provides:
  - "TastyInspector: reusable tasty-query Context wrapper over an arbitrary set of classpath paths (not coupled to the placeholder fixture)"
  - "TastyQueryReadBackTest: INFRA-02 structural/semantic read-back evidence against tasty-query's semantic model"
affects: [02-tasty-emitter-core, 03-kotlin-ir-extraction, 04-data-classes, 05-sealed-hierarchies]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "TastyInspector.open(entries) is the reusable tier-1/2 read-back entry point: pass any list of directories/jars containing .tasty/.class output plus the JDK's own java.base module, get back a Context-backed inspector exposing topLevelClass/moduleClass/declaredNames/parentNames"
    - "Asserting TASTY-only facts (isCaseClass, sealed-hierarchy parents) rather than merely 'it parses' is what actually proves TASTY was read, not just bytecode"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/TastyQueryReadBackTest.kt
  modified:
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/TastyInspector.kt

key-decisions:
  - "`List<Path> + Path` is unsafe in this codebase when the right-hand Path could be appended as a single element: java.nio.file.Path implements Iterable<Path> over its own name segments, so Kotlin's `+` operator ambiguity silently resolves to Iterable-flattening instead of single-element append. Always use `list + listOf(path)` for single-path appends to a List<Path>."

patterns-established:
  - "Tier-1/2 read-back proven: emitted TASTY can be loaded by tasty-query and inspected as a real semantic model (case-class flag, sealed parents), not merely parsed as opaque bytes."

requirements-completed: [INFRA-02]

# Metrics
duration: 30min
completed: 2026-08-01
---

# Phase 1 Plan 3: TASTY Read-Back via tasty-query (Tier 1/2) Summary

**A reusable `TastyInspector` wraps a `tasty-query` `Context` over arbitrary classpath entries, and
`TastyQueryReadBackTest` proves it can load emitted TASTY and read TASTY-only semantic facts — case-class flag and
sealed-hierarchy parent linkage — that plain bytecode inspection would never expose.**

## Performance

- **Duration:** ~30 min (a prior session implemented `TastyInspector` and drafted the test but crashed before
  verifying/committing; this session verified, root-caused and fixed a real bug the draft exposed, then committed and
  finalized)
- **Tasks:** 2
- **Files modified:** 2 (1 modified, 1 created)

## Accomplishments

- `TastyInspector` (`kettle-testkit/src/main/kotlin/dev/kettle/testkit/TastyInspector.kt`): a generic, reusable wrapper
  over `tastyquery.jdk.ClasspathLoaders.read` + `tastyquery.Contexts.Context.initialize`, exposing `topLevelClass`,
  `moduleClass`, `declaredNames`, `parentNames`, and a static `open(entries)` factory that always appends the JDK's own
  `java.base` module path. No coupling to the placeholder fixture — Phase 2+ can point it directly at real
  Kettle-emitted TASTY.
- `TastyQueryReadBackTest` (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/TastyQueryReadBackTest.kt`): compiles the
  placeholder fixture once in `@BeforeAll`, then asserts (1) the emitted class symbol resolves, (2) declared members
  include `label`/`count`/`describe`/`copy`, (3) `isCaseClass` is true (a TASTY-only fact), (4) the companion object
  exposes `Default`, (5) `MarkerA`'s parent list mentions `Marker` (sealed-hierarchy linkage), (6) looking up a
  never-emitted class throws rather than silently passing.
- Verified green on both the LTS-floor (3.3.8) and latest (3.8.4) Scala 3 compiler legs, and as part of the full
  `./gradlew build --continue`.
- Observed declared-member names for `kettle.fixture.Placeholder` (useful reference data for Phase 4's case-class work):
  `_1, equals, productArity, describe, copy$default$1, _2, hashCode, productPrefix, label, canEqual, count, productElement, copy$default$2, <init>, toString, productElementName, copy`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Implement the reusable TastyInspector over tasty-query** - `8364812` (feat, from the prior session)
    - **Bug fix found during this session's verification pass** - `b7cf682` (fix) — see Deviations below
2. **Task 2: Write the INFRA-02 tasty-query read-back test** - `5cdde18` (test)

**Plan metadata:** (this commit) `docs(01-03): complete tasty-query read-back plan`

## Files Created/Modified

- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/TastyInspector.kt` - `open(entries)` fixed to build the
  java.base-inclusive classpath list via `entries + listOf(javaBaseModulePath())` instead of
  `entries + javaBaseModulePath()`.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/TastyQueryReadBackTest.kt` - six `@Test` methods covering class
  resolution, declared members, case-class flag, companion members, sealed hierarchy parent linkage, and the negative
  "fails loudly" case.

## Decisions Made

- `List<Path> + Path` is ambiguous/unsafe: `java.nio.file.Path` implements `Iterable<Path>` (its own name segments), so
  Kotlin resolves the `+` operator to the `Iterable<T>.plus(elements: Iterable<T>)` overload rather than the intended
  single-element `plus(element: T)`. Fixed by wrapping the right-hand side in `listOf(...)`. This is a general
  Kotlin/NIO gotcha worth remembering for any future code appending a single `Path` to a `List<Path>`.
- `assertThrows(Exception::class.java)` (not `Throwable::class.java`) was sufficient for the "fails loudly" case —
  tasty-query's not-found failure is a `scala.MatchError`/exception-family throwable, not an `Error`, so no widening was
  needed.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `TastyInspector.open()` crashed with a `scala.MatchError` on any real (non-empty) invocation**

- **Found during:** Task 2 verification — a prior session had implemented `TastyInspector.kt` (Task 1, committed at
  `8364812`) and drafted `TastyQueryReadBackTest.kt`, but crashed before ever running the test. Running it surfaced a
  hard failure:
  ```
  scala.MatchError: java.base/apple/security/AppleProvider$1.class (of class java.lang.String)
      at tastyquery.jdk.ClasspathLoaders$.$anonfun$6(ClasspathLoaders.scala:87)
      at dev.kettle.testkit.TastyInspector$Companion.open(TastyInspector.kt:43)
  ```
  A prior finalization pass on Plan 01-04 had already investigated this independently, misattributed it to "a
  JDK-version-specific quirk in how tasty-query enumerates java.base on this machine," and logged it to
  `deferred-items.md` as out of scope for 01-04 (correctly — it belonged to 01-03).
- **Root cause (found via isolated repro, not guesswork):** `TastyInspector.open()`'s
  `val paths = (entries + javaBaseModulePath()).distinct()` used `List<Path> + Path`. Because `java.nio.file.Path`
  implements `Iterable<Path>` over its own name segments, Kotlin's overload resolution silently picked
  `Iterable<T>.plus(elements: Iterable<T>)` instead of the intended single-element `plus(element: T)`. This split the
  "modules/java.base" JRT path into two bogus root-relative classpath entries, `"modules"` and `"java.base"`. Since
  `"modules"` alone is a real, walkable JRT directory, `ClasspathLoaders.read` ended up walking the *entire* JDK module
  tree (not just `java.base`), producing relative paths like `"java.base/apple/security/AppleProvider$1.class"` — which
  contain an extra `.` before the true `.class` suffix and don't match tasty-query's single-dot-suffix
  string-interpolation pattern extractor, hence the `MatchError`.
    - Confirmed via a throwaway JUnit test placed side-by-side in the same JVM:
      `ClasspathLoaders.read(listOf(javaBaseModulePath()).toScalaList())` succeeded, while
      `TastyInspector.open(emptyList())` (semantically "the same thing" through the buggy `+`) failed identically to the
      real test — isolating the bug to the operator, not the JDK/environment.
- **Fix:** Changed to `entries + listOf(javaBaseModulePath())` (`List<Path> + List<Path>`, unambiguous). Added a code
  comment explaining the gotcha so it isn't reintroduced.
- **Files modified:** `kettle-testkit/src/main/kotlin/dev/kettle/testkit/TastyInspector.kt`
- **Commit:** `b7cf682`
- **Verification:** All 6 `TastyQueryReadBackTest` cases pass on both the 3.3.8 and 3.8.4 Scala legs; full
  `./gradlew build --continue` is green.

No other deviations — the existing `TastyQueryReadBackTest.kt` (drafted by the prior session) matched the plan's literal
code block exactly and required no changes once the underlying `TastyInspector` bug was fixed.

## Issues Encountered

- The prior 01-04 finalization pass's `deferred-items.md` entry attributing this failure to a JDK/environment quirk has
  been updated in place with the real root cause and resolution (see
  `.planning/phases/01-foundation-test-harness/deferred-items.md`), so the historical record isn't misleading for anyone
  reading it later.

## Next Phase Readiness

- INFRA-02 is closed: `TastyInspector` is proven reusable and fixture-agnostic (`grep -c 'kettle.fixture'` on it returns
  0); Phase 2 onward can point `TastyInspector.open(entries)` directly at real Kettle-emitted TASTY output directories
  with no changes.
- The observed declared-member-name list for a case class
  (`_1, _2, equals, hashCode, canEqual, productArity, productPrefix, productElement, productElementName, copy, copy$default$1, copy$default$2, <init>, toString`,
  plus user-defined members) is useful ground truth for Phase 4's case-class mapping work.
- The `List<Path> + Path` gotcha is worth flagging to anyone writing similar classpath-building code in Phase 2+ (e.g.
  if `kettle-tasty-emitter` test harnesses build their own classpath lists).

---
*Phase: 01-foundation-test-harness*
*Completed: 2026-08-01*

## Self-Check: PASSED

All created/modified files verified present on disk (`TastyInspector.kt`, `TastyQueryReadBackTest.kt`, this
`01-03-SUMMARY.md`); all referenced commits (`8364812`, `b7cf682`, `5cdde18`) verified present in git history.
