---
phase: 102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization
plan: 01
subsystem: engine-internals
tags: [kotlinx-html, tasty, facade-naming, kotlin-model, hyphen-sanitization, consumer-fixture]

requires:
  - phase: 94
    provides: ConsumerJarOracle.kotlinStdlibJar fix and derived-stdlib self-consistency relied on by every real-library consumer fixture
provides:
  - "KFileDecl.facadeBaseName sanitizes a literal hyphen to an underscore, matching kotlinc's own hyphenated-source-file facade-class naming convention"
  - "Measured, real-JVM proof that the hyphenated kotlinx-html facade (gen-consumer-tags.kt -> Gen_consumer_tagsKt) now loads and executes, replacing a NoClassDefFoundError tripwire"
affects: [102-02, 102-03, 102-04]

tech-stack:
  added: []
  patterns:
    - "Single getter (KFileDecl.facadeBaseName) is the sole source of truth every facade-name consumer (mapper, metadata front-end, type mapping) reads from -- fixing it fixes every consumer uniformly"

key-files:
  created: []
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-hyphenated-facade-string-overload/setup.properties (renamed from kotlinx-html-string-overload-runtime-gap)
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-hyphenated-facade-string-overload/expected.check (renamed, content replaced)
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-hyphenated-facade-string-overload/HtmlStringOverloadProbe.scala (renamed, byte-for-byte unchanged)

key-decisions:
  - "Measured outcome branch (a): the call compiles AND executes correctly on a real JVM, returning <html xmlns=\"en\">wrapper</html> -- no second residual error, so expect=success with the real rendered value was kept rather than falling back to expect=runtime-error."
  - "Pre-fix measurement (Open Question 1 from 102-RESEARCH.md) resolved: the MODULE_FACADE backing class WAS already being written under the literal-hyphen internal name (Gen-consumer-tags$package$.class etc.) -- RuntimeBackingPass's MODULE_FACADE branch was reached, it just wrote the wrong (unsanitized) name, which the TASTY-side $minus-mangled reference never matched."

patterns-established:
  - "Pattern 2 from 102-RESEARCH.md confirmed exactly as predicted: adding .replace('-', '_') beside the existing .replace('.', '_') in KFileDecl.facadeBaseName is the entire fix; no other site independently re-derives this name."

requirements-completed: []

duration: 9min
completed: 2026-10-24
---

# Phase 102 Plan 01: Hyphen Sanitization for Derived Facade Names Summary

**One-line `.replace('-', '_')` fix in `KFileDecl.facadeBaseName`, proven RED-first at the unit level and end-to-end on a real JVM against the real `kotlinx-html-jvm:0.12.0` jar -- `createHTML(false, false).html("wrapper", "en")` now renders `<html xmlns="en">wrapper</html>` instead of throwing `NoClassDefFoundError`.**

## Performance

- **Duration:** 9 min (first commit 00:09:05 +02:00, last commit 00:17:17 +02:00; excludes file-reading/context-gathering time before Task 1's first commit)
- **Started:** 2026-10-24T00:00:00+02:00 (approx, context-gathering)
- **Completed:** 2026-10-24T00:17:17+02:00
- **Tasks:** 2 (both `type="auto"`, Task 1 `tdd="true"`)
- **Files modified:** 7 (across 3 commits: 2 production/test files for Task 1, 3 renamed+2 edited fixture files for Task 2)

## Accomplishments

- Pre-fix measurement answered 102-RESEARCH.md's Open Question 1 with hard evidence: the derived jar, BEFORE the fix, already wrote `kotlinx/html/Gen-consumer-tags$package$.class`, `Gen-consumer-tags$package.class`, and `Gen-consumer-tags$package.tasty` (plus the `Gen-tags-h`/`Gen-tag-groups` siblings) under the literal, un-sanitized hyphenated name -- `RuntimeBackingPass`'s `MODULE_FACADE` branch was reached and did write a backing class, just under the wrong string, which never matched the `$minus`-mangled name the TASTY pickler told the compiled Scala caller to link against.
- RED-first unit test (`facadeBaseName turns hyphens into underscores the way kotlinc names the facade class`) added beside the existing dot-sanitization test, confirmed failing with `expected: <Gen_consumer_tags> but was: <Gen-consumer-tags>` on the unfixed tree.
- One-line fix (`.replace('-', '_')` added to the existing `.replace('.', '_')` chain in `KFileDecl.facadeBaseName`, plus an extended KDoc paragraph explaining the `$minus`-mangling mismatch) flips the new test green with zero edits to the assertions, and leaves `kettle-model`/`kettle-metadata-frontend` fully green (49/49 and full suite respectively).
- Post-fix measurement on a fresh, cache-cleared derive confirms every `Gen-*` hyphenated entry is gone from the jar, replaced by `Gen_consumer_tags$package$.class`/`Gen_tag_groups$package$.class`/`Gen_tags_h$package$.class` (and their `.tasty`/non-`$` siblings) -- `unzip -Z1 <jar> | grep -c -- 'Gen-'` is exactly `0`.
- The `kotlinx-html-string-overload-runtime-gap` fixture (previously a `NoClassDefFoundError` tripwire) was renamed to `kotlinx-html-hyphenated-facade-string-overload` and flipped from `expect=runtime-error` to `expect=success`, with the real measured return value `<html xmlns="en">wrapper</html>` pasted verbatim from the diagnostics (never hand-written). The call site (`HtmlStringOverloadProbe.scala`) is byte-for-byte unchanged.
- Fresh, cache-cleared run of the whole `ConsumerFixtureFactoryTest` suite: 89/89 green, zero regressions, including the deliberately-untouched `kotlinx-html-block-overload-gap` (`FIDELITY-01`) fixture, confirmed via an empty `git diff --stat` against it.

## Task Commits

1. **Task 1 (RED): pin kotlinc's hyphen-to-underscore facade name sanitization** - `b648aca7` (test)
2. **Task 1 (GREEN): sanitize hyphens in derived package-object names like kotlinc** - `a4101314` (fix)
3. **Task 2: prove the hyphenated kotlinx-html facade loads on a real JVM** - `76ca5e32` (test)

_No plan-metadata commit yet -- this SUMMARY and STATE.md/ROADMAP.md updates are committed separately per the final_commit step._

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - `KFileDecl.facadeBaseName` now sanitizes `-` to `_` beside the existing `.` rule; KDoc extended to explain the TASTY `$minus`-mangling vs. literal-backing-class-name mismatch this fixes.
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt` - new test method asserting the hyphen-sanitization rule against four cases (plain hyphenated file, multi-hyphen file, path-prefixed hyphenated file, combined hyphen+dot file).
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-hyphenated-facade-string-overload/` (renamed from `kotlinx-html-string-overload-runtime-gap`) - `setup.properties` now carries `expect=success` and a `description=` line (previously missing, a defect under the fixture contract); `expected.check` carries the real measured rendered value; `HtmlStringOverloadProbe.scala` unchanged.

## Decisions Made

- **Measured outcome branch (a)** (per Task 2's own decision tree): the real Scala call compiles under `-Werror` AND executes correctly on a real JVM, returning `<html xmlns="en">wrapper</html>`. No second, separate residual error was found, so `expect=success` with the pasted real value was kept -- branch (b)'s `expect=runtime-error` fallback and branch (c)'s "fix didn't reach the consumer path" stop-and-report were both not needed.
- Pre-fix measurement resolved 102-RESEARCH.md's Open Question 1 definitively: a backing class WAS already written under the literal-hyphen name before this fix (not skipped/absent) -- confirmed via direct `unzip -l` inspection of a fresh derived jar, recorded verbatim below.

## Deviations from Plan

None - plan executed exactly as written. Both tasks' own measured-outcome branches landed on the plan's own "expected outcome" branch (Task 2 branch (a)).

## Pre-fix `unzip -l` evidence (Task 1 Step 1, before any code edit)

Derived jar: `$TMPDIR/kettle-consumer-fixture-kotlinx-html-string-overload-runtime-gap11516547922695581061/derived.jar`

```
     9699  01-01-1970 01:00   kotlinx/html/Gen-consumer-tags$package$.class
      134  01-01-1970 01:00   kotlinx/html/Gen-consumer-tags$package.class
    28863  01-01-1970 01:00   kotlinx/html/Gen-consumer-tags$package.tasty
     7369  01-01-1970 01:00   kotlinx/html/Gen-tag-groups$package$.class
      131  01-01-1970 01:00   kotlinx/html/Gen-tag-groups$package.class
     3734  01-01-1970 01:00   kotlinx/html/Gen-tag-groups$package.tasty
     2215  01-01-1970 01:00   kotlinx/html/Gen-tags-h$package$.class
      127  01-01-1970 01:00   kotlinx/html/Gen-tags-h$package.class
     1074  01-01-1970 01:00   kotlinx/html/Gen-tags-h$package.tasty
```

This answers Open Question 1: the `MODULE_FACADE` branch of `RuntimeBackingPass` IS reached and DOES write a backing class for this spec -- it was written under the literal, un-sanitized hyphenated internal name the whole time, which the TASTY pickler's `$minus`-mangled reference never matched.

## Post-fix `unzip -l` evidence (Task 2 Step 4, after the fix, fresh cache-cleared derive)

Derived jar: `$TMPDIR/kettle-consumer-fixture-kotlinx-html-hyphenated-facade-string-overload6504964926531583003/derived.jar`

```
     9699  01-01-1970 01:00   kotlinx/html/Gen_consumer_tags$package$.class
      134  01-01-1970 01:00   kotlinx/html/Gen_consumer_tags$package.class
    28863  01-01-1970 01:00   kotlinx/html/Gen_consumer_tags$package.tasty
     7369  01-01-1970 01:00   kotlinx/html/Gen_tag_groups$package$.class
      131  01-01-1970 01:00   kotlinx/html/Gen_tag_groups$package.class
     3734  01-01-1970 01:00   kotlinx/html/Gen_tag_groups$package.tasty
     2215  01-01-1970 01:00   kotlinx/html/Gen_tags_h$package$.class
      127  01-01-1970 01:00   kotlinx/html/Gen_tags_h$package.class
     1074  01-01-1970 01:00   kotlinx/html/Gen_tags_h$package.tasty
```

(the `Gen_consumer_tagsKt`/`Gen_tag_groupsKt`/`Gen_tags_hKt` real-JVM-backed entries, unaffected by this fix since they already carried correct names, are present alongside these and omitted here for brevity -- the full grep output was inspected directly, not paraphrased.)

`unzip -Z1 <jar> | grep -c -- 'Gen-'` on this post-fix jar: **0**.

## Measured outcome (Task 2's required disclosure)

**Branch (a)**: the call compiled under `-Werror` and executed correctly on a real JVM. `createHTML(false, false).html("wrapper", "en")` returns the string `<html xmlns="en">wrapper</html>`, pasted verbatim from the test's own `actual:` diagnostic into `expected.check`. No `NoClassDefFoundError`, no residual `NoSuchMethodError` or other second gap was found.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- HTMLDSL-02's mechanism is fixed at its single source of truth (`KFileDecl.facadeBaseName`), proven unit-level RED-to-GREEN and end-to-end on a real JVM against the real published jar.
- `KotlinDeclsTest`/`kettle-model`/`kettle-metadata-frontend` all green; the whole `ConsumerFixtureFactoryTest` suite is 89/89 green on a fresh, cache-cleared run, with the explicitly out-of-scope `kotlinx-html-block-overload-gap` (`FIDELITY-01`) fixture confirmed byte-for-byte unchanged.
- `REQUIREMENTS.md` left untouched -- `HTMLDSL-02` stays Pending per this plan's own explicit instruction; the closing plan (102-04) owns the tick.
- Plan 102-02 (the independent cross-file merge pass for HTMLDSL-01, running concurrently in wave 1 per the ROADMAP) touches `KotlinToScala3Mapper.kt` exclusively and shares no file with this plan -- no merge conflict expected. Plan 102-03 can now rely on hyphenated facade names being correct when it flips the `body`/`div`/`p` toplevel-collision fixtures.

## Self-Check: PASSED

- Commits `b648aca7`, `a4101314`, `76ca5e32` all resolve via `git cat-file -e` at the time of this check.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`,
  `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt`, and all three files under
  `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-hyphenated-facade-string-overload/` exist
  on disk.
- `kettle-model/build/test-results/test/TEST-dev.kettle.model.intermediate.KotlinDeclsTest.xml` showed
  `tests="49" skipped="0" failures="0" errors="0"` from this session's run.
- `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.xml`
  showed `tests="89" skipped="0" failures="0" errors="0"` from this session's fresh, cache-cleared run,
  including exactly one `<testcase name="kotlinx-html-hyphenated-facade-string-overload -- ...">` entry.
- `git diff --stat ebff1d58..HEAD` lists exactly the 7 files this plan's own `files_modified` frontmatter
  names (counting the rename as delete+create), nothing else.

---
*Phase: 102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization*
*Completed: 2026-10-24*
