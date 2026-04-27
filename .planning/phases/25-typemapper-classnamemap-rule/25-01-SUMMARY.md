---
phase: 25-typemapper-classnamemap-rule
plan: 01
subsystem: plugin
tags: [scala, typemapper, refactor, collections, tdd]

# Dependency graph
requires: []
provides:
  - deriveCollectionMapping private def in TypeMapper covers kotlin/collections/X and kotlin/{Throwable,Exception,Error}
  - classNameMap slimmed from ~39 entries to ~25 language-primitive entries
  - TypeMapperCollectionRuleTest with 27 cases (positive + negative + parameterized + nullable)
affects: [phase-26, phase-27, phase-28]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Allowlist-guarded derive rule: jvmCollectionNames Set guards deriveCollectionMapping so unknown kotlin/collections/X types fall through to default dotted-name mapping"
    - "Lookup chain: inlineClassScalaNames.get orElse classNameMap.get orElse deriveCollectionMapping orElse default"

key-files:
  created:
    - plugin/src/test/scala/kotlininterop/TypeMapperCollectionRuleTest.scala
  modified:
    - plugin/src/main/scala/kotlininterop/TypeMapper.scala

key-decisions:
  - "Use jvmCollectionNames allowlist (Set[String]) inside deriveCollectionMapping — naive startsWith(kotlin/collections/) would misfire on kotlin/collections/Grouping → java.util.Grouping (non-existent JVM type)"
  - "Use // line comments instead of scaladoc (/** */) for deriveCollectionMapping — kotlin/collections/* inside /** ... */ terminates the doc comment due to the /* token"
  - "kotlin/Error handled by derive rule; kotlin/RuntimeException kept in classNameMap (not in rule pattern)"

patterns-established:
  - "deriveCollectionMapping: private def + private val allowlist, consulted after classNameMap as orElse fallback"
  - "TDD RED for refactor: write tests against current behavior, remove entries, add rule, tests stay GREEN"

requirements-completed:
  - CLEAN-CNM-01
  - CLEAN-CNM-02
  - CLEAN-CNM-03
  - CLEAN-CNM-04
  - CLEAN-CNM-05
  - CLEAN-CNM-06

# Metrics
duration: 6min
completed: 2026-04-27
---

# Phase 25 Plan 01: TypeMapper classNameMap Rule Summary

**`deriveCollectionMapping` private def replaces 16 hardcoded kotlin/collections and Throwable/Exception entries in TypeMapper.classNameMap, guarded by a jvmCollectionNames allowlist to prevent false positives**

## Performance

- **Duration:** 6 min
- **Started:** 2026-04-27T17:19:36Z
- **Completed:** 2026-04-27T17:26:01Z
- **Tasks:** 3
- **Files modified:** 2 (TypeMapper.scala, new TypeMapperCollectionRuleTest.scala)

## Accomplishments
- Added `deriveCollectionMapping(klass: String): Option[String]` covering all 14 kotlin/collections JVM-backed types (+ their Mutable* variants) and kotlin/{Throwable,Exception,Error}
- Removed 16 entries from classNameMap; ~25 language-primitive entries remain
- 27-case TypeMapperCollectionRuleTest: 14 collection positives, 3 Throwable/Exception/Error positives, 5 nullable/parameterized positives, 5 negative cases
- 288 plugin tests all green (up from 261 baseline, +27 new); GATE-03 method count >= 1950 satisfied; example/compile exits 0

## Task Commits

Each task was committed atomically:

1. **Task 1: TDD RED — TypeMapperCollectionRuleTest** - `ff894cc` (test)
2. **Task 2: GREEN — deriveCollectionMapping + remove entries** - `0e66e37` (refactor)
3. **Task 3: Verification + SUMMARY** - (docs — this commit)

## Files Created/Modified
- `plugin/src/test/scala/kotlininterop/TypeMapperCollectionRuleTest.scala` - 27 munit tests covering derive rule behavior (positive, negative, parameterized, nullable)
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` - Added `jvmCollectionNames` allowlist val + `deriveCollectionMapping` def; updated `mapClassName` lookup chain; removed 16 classNameMap entries

## Decisions Made

- **Allowlist approach for rule scope:** The naive `klass.startsWith("kotlin/collections/")` rule was too broad — `kotlin/collections/Grouping` exists in Kotlin but has no JVM equivalent (`java.util.Grouping` doesn't exist). Fixed by adding `private val jvmCollectionNames: Set[String]` containing the 8 JVM-equivalent base names. The rule only fires when `rest` (after stripping "Mutable") is in that set.

- **Line comments over scaladoc for rule comment:** A `/** ... */` scaladoc block containing `kotlin/collections/*` would be terminated by the `/*` token inside the glob pattern. Switched to `//` line comments to avoid the parse error.

- **kotlin/RuntimeException stays in classNameMap:** The rule only handles `kotlin/Throwable`, `kotlin/Exception`, `kotlin/Error`. `kotlin/RuntimeException` is not in the rule and remains hardcoded — consistent with the plan's "else if klass == kotlin/Throwable || kotlin/Exception || kotlin/Error" shape.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Naive rule misfired on kotlin/collections/Grouping**
- **Found during:** Task 2 (example/compile verification)
- **Issue:** `startsWith("kotlin/collections/")` → strip prefix → `Grouping`, prepend → `java.util.Grouping` which does not exist on the JVM. example/compile failed with "type Grouping is not a member of java.util"
- **Fix:** Added `private val jvmCollectionNames: Set[String]` allowlist; rule only fires when `rest` is in the set
- **Files modified:** plugin/src/main/scala/kotlininterop/TypeMapper.scala
- **Verification:** example/compile exits 0; all 288 plugin tests pass
- **Committed in:** 0e66e37 (Task 2 commit)

**2. [Rule 1 - Bug] Scaladoc comment terminated by /* token in glob pattern**
- **Found during:** Task 2 (compilation)
- **Issue:** `/** Derives ... kotlin/collections/* ... */` — the `/*` inside the glob terminates the `/**` javadoc comment, causing "unclosed comment" parse error and cascading "Not found" errors for all def references
- **Fix:** Replaced `/** ... */` scaladoc block with `//` line comments
- **Files modified:** plugin/src/main/scala/kotlininterop/TypeMapper.scala
- **Verification:** Compiles cleanly
- **Committed in:** 0e66e37 (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 — bugs caught during Task 2 verification)
**Impact on plan:** Both fixes necessary for correct behavior and compilation. No scope changes.

## Issues Encountered
- Stale incremental compilation state after `git stash pop` caused spurious "two errors found" from CodeGenerator.scala — resolved by clean compile confirming no actual errors.

## Next Phase Readiness
- Phase 26 (CLEAN-BOX-03 + ULongRangeSyntax cast cleanup) is unblocked — TypeMapper.scala changes complete
- Phase 27 (Using.resource cleanup) is unblocked — no overlapping plugin files
- Phase 28 (GATE-01 >= 996 tests) will pass: baseline 288 plugin tests now includes +27 from TypeMapperCollectionRuleTest

---
*Phase: 25-typemapper-classnamemap-rule*
*Completed: 2026-04-27*
