---
phase: 106-html-fidelity-01-curried-call-shape-mechanism-research-gated
plan: 03
subsystem: testing
tags: [kotlin-mapper, scala3, kotlinx-html, default-arguments, overload-resolution, tdd]

requires:
  - phase: 106-01
    provides: RED mapper-unit contract for the trailing-block default-overload shape
  - phase: 106-02
    provides: RED end-to-end fixtures (trailingBlockFixture source set, three new consumer folders)
provides:
  - "Mechanism 1: trailing-block default-overload generation in the function-path default-overload block"
  - "Declared-first collision precedence in resolveDefaultOverloadCollisions"
  - "Four consumer-fixture folders flipped to expect=success from real measurements"
  - "Two pre-existing tripwires (lone-null ambiguity, curried two-list call) re-confirmed/re-pinned from real measurements"
affects: [106-04]

tech-stack:
  added: []
  patterns:
    - "Symmetric trim() on both sides of a ConsumerFixture SUCCESS-path exact-value comparison"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/fixture/ConsumerFixture.kt
    - kettle-testkit/src/test/resources/consumerFixtures/trailing-block-omitted-leading-defaults/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/trailing-block-omitted-leading-defaults/expected.check
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-bare-block-chain/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-bare-block-chain/expected.check
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-generic-receiver-omitted-default-gap/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-generic-receiver-omitted-default-gap/expected.check
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-block-overload-gap/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-block-overload-gap/expected.check
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-body-toplevel-collision/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-body-toplevel-collision/expected.check

key-decisions:
  - "kotlinx-html-nested-bare-block-chain's real measured value (true|true|true|false) differs from the plan's own predicted true|true|true|true: the probe's own div(classes = null) == \"<div></div>\" check is itself affected by createHTML(true, false)'s prettyPrint=true trailing newline, independent of the mapper fix (which compiles and resolves the call correctly either way). Pinned the real measured value per the never-hand-write-expected.check rule, since editing the probe's own Scala assertion is out of this task's file scope."
  - "[Rule 3 - blocking] ConsumerFixture.kt's Expect.SUCCESS branch now trims its own actual value before comparing, symmetric with expected.check's file-read trim, because kotlinx.html's own prettyPrint=true writer appends a real trailing newline after a top-level render that the asymmetric trim made permanently unmatchable for an exact-value probe (kotlinx-html-block-overload-gap). Verified zero risk to any other folder: expectedCheck is already canonically trimmed, so trimming an already-unpadded actual is a no-op for every fixture whose probe has no surrounding whitespace."

requirements-completed: [HTMLDSL-04]

duration: ~49min
completed: 2026-10-26
---

# Phase 106 Plan 03: Mechanism 1 GREEN fix and consumer-fixture flip Summary

**Lands Mechanism 1 (trailing-block default-overload generation for a defaulted, Kotlin-function-typed last parameter) plus declared-first collision precedence in `KotlinToScala3Mapper.kt`, flips four consumer fixtures to measured `expect=success` values, and re-pins the two still-failing kotlinx-html tripwires from fresh measurements.**

## Performance

- **Duration:** ~49 min
- **Started:** 2026-10-26T11:28:04Z
- **Completed:** 2026-10-26T12:16:59Z
- **Tasks:** 2/2 completed
- **Files modified:** 14 (2 mapper, 12 testkit)

## Fix Commit

`59cd9eb8` -- `fix(106-03): derive trailing-block default overloads and let declared overloads win collisions`

## Accomplishments

- **Mechanism 1 landed** in the function mapper's default-overload block: a defaulted, Kotlin-function-typed last parameter after a defaulted run of length >= 2 now derives one flat overload per positional-prefix length that keeps the block (`forwarderDropping` extracted as a local function, reused by both the existing subset loop and the new trailing-block loop). A candidate whose erasure an earlier sibling already owns is silently dropped via an `occupied` set, never refused.
- **Declared-first collision precedence** landed in `resolveDefaultOverloadCollisions`: `declaredKeys` is now pre-computed from every `defaultForward == null` def, and a synthesized def is refused whenever its erasure matches ANY declared def's key, not just an earlier one in iteration order. Declared-vs-declared behavior (both kept) is unchanged.
- **`isKotlinFunctionType`** visibility changed from `private` to `internal` in `Scala3TypeMapping.kt` so the mapper can test the last value parameter's type.
- **kettle-mapper fully green with zero test edits**: 428 tests, 0 failures, 0 errors (`DefaultArgumentMappingTest` 24/0, `ConstructorDefaultMappingTest` 9/0, `KotlinToScala3MapperTest` 35/0). Every 106-01 RED test now passes.
- **Four consumer-fixture folders flipped to `expect=success`** with real measured values (see below).
- **`kotlinx-html-lone-null-leading-default`** re-confirmed green (`expect=compile-error`, ambiguity fragment unchanged).
- **`kotlinx-html-nested-body-toplevel-collision`** re-pinned (still `expect=compile-error`) with a freshly measured diagnostic fragment and an accurate description of the still-unfixed two-argument-list call shape.
- **`KotlinxHtmlRealLibraryConsumerProofTest`**'s "what still does not work" KDoc paragraph rewritten to match the measured post-fix facts (KDoc-only diff, confirmed via `git show`).
- **`ConsumerFixtureFactoryTest`**: 98 tests, 0 failures (was 98/1 with the lone-null folder intentionally RED before this plan).
- **`KotlinxHtmlRealLibraryConsumerProofTest`**: 2 tests, 0 failures, including the unmodified `assertEquals(2, htmlDefaultCollisions.size)` FIDELITY-01 scope guard.

## Measured values landed in `expected.check`

| Folder | expect | Measured value/fragment |
| --- | --- | --- |
| `trailing-block-omitted-leading-defaults` | success | `-:1:x\|p:1:y\|untitled,inner\|r=none` (matched the plan's own prediction exactly) |
| `kotlinx-html-nested-bare-block-chain` | success | `true\|true\|true\|false` (plan predicted `true\|true\|true\|true`; see Deviations) |
| `kotlinx-html-generic-receiver-omitted-default-gap` | success | `false` (matched prediction) |
| `kotlinx-html-block-overload-gap` | success | `<html>x</html>` (matched prediction, after the symmetric-trim deviation below) |
| `kotlinx-html-lone-null-leading-default` | compile-error | `Ambiguous overload. The overloaded alternatives of method div in package kotlinx.html` (unchanged, re-confirmed) |
| `kotlinx-html-nested-body-toplevel-collision` | compile-error | `value body: <overloaded kotlinx.html.body> does not take parameters` (re-measured, was `method body in package kotlinx.html does not take more parameters` before the fix) |

## Task Commits

1. **Task 1: Trailing-block overloads and declared-first collision precedence in the mapper (GREEN)** - `59cd9eb8` (fix)
2. **Task 2: Flip and re-pin the kotlinx-html and synthetic consumer folders from real measurements** - `3efb0d86` (test)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - Mechanism 1's trailing-block overload loop, `forwarderDropping` extraction, declared-first collision precedence.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - `isKotlinFunctionType` visibility `private` -> `internal`.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` - KDoc-only rewrite of the "what still does not work" paragraph.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/fixture/ConsumerFixture.kt` - symmetric `.trim()` on the SUCCESS-path `actual` value (deviation, see below).
- Ten `setup.properties`/`expected.check` pairs across five consumer-fixture folders (see table above).

## Decisions Made

- Used the real measured value for `kotlinx-html-nested-bare-block-chain` (`true|true|true|false`) rather than the plan's predicted `true|true|true|true`, since the probe's own `div(classes = null) == "<div></div>"` check is independently affected by `createHTML(true, false)`'s own `prettyPrint=true` trailing newline -- a library rendering quirk, not a mapper defect, and the probe's `.scala` source is out of this task's file scope to edit.
- Added a one-line symmetric `.trim()` to `ConsumerFixture.kt`'s `Expect.SUCCESS` comparison (see Deviations) rather than editing `HtmlBlockProbe.scala` (also out of scope) or leaving `kotlinx-html-block-overload-gap` unflipped.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `ConsumerFixture.kt`'s SUCCESS-path comparison now trims its own `actual` value**
- **Found during:** Task 2, measuring `kotlinx-html-block-overload-gap`'s real `actual` value after flipping it to `expect=success`.
- **Issue:** The printed diagnostic text for `actual` and `expected` looked byte-identical (`<html>x</html>`) in every log, yet the fixture still reported a mismatch. A one-off debug probe (`System.err.println` of `.length`/`.map { it.code }`, reverted before the real fix -- confirmed via `git diff` returning empty) showed `actual.length == 15` (a trailing `\n`, code 10) against `expectedCheck.length == 14`. `createHTML()`'s own default `prettyPrint = true` appends a real trailing newline after a top-level render; `ConsumerFixture.kt` already trims `expected.check`'s file content on read but never trimmed the probe's own `actual` return value, making an exact-value `SUCCESS` probe of a pretty-printed top-level render permanently unmatchable regardless of what `expected.check` contains.
- **Fix:** Added `.trim()` to the `actual` value in the `Expect.SUCCESS` branch, with a one-sentence comment explaining why.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/fixture/ConsumerFixture.kt`
- **Verification:** Re-ran `ConsumerFixtureFactoryTest` (98 tests, 0 failures, cache cleared first) -- confirms the fix helps `kotlinx-html-block-overload-gap` with zero regressions elsewhere (every other folder's `actual` already has no surrounding whitespace today, so trimming it is a no-op for them).
- **Committed in:** `3efb0d86` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 blocking), plus 1 measured-value discrepancy from the plan's own prediction (documented above, not an auto-fix).
**Impact on plan:** The `ConsumerFixture.kt` fix is a one-line, symmetric, zero-risk change confined to test infrastructure (`*/src/test/*`), outside the plan's `*/src/main/*` scope guard. No production-code scope creep.

## Issues Encountered

- Two transient, unrelated disruptions from the repository owner's own concurrent work in a separate session, both self-resolved with no action needed from this plan: (1) `:kettle-metadata-frontend:compileKotlin` briefly failed on an unrelated nullable-receiver smart-cast error in `MetadataMemberExtractor.kt` (owner's own uncommitted WIP, fixed by them moments later, confirmed by retrying the same command); (2) an external formatter pass briefly reformatted (whitespace/line-wrap only, no semantic change) this plan's own `KotlinToScala3Mapper.kt`/`Scala3TypeMapping.kt` on disk between verification runs -- restored via `git checkout HEAD --` before any further work, confirmed `git diff` empty against the committed fix afterward.
- A one-off root-cause debug probe was added to and fully reverted from `ConsumerFixture.kt` before the real fix was written (confirmed via `git diff` returning empty for that intermediate state).

## RED Re-proof Quotes

### Stash-based (Task 1, mapper unit tests)

`git stash push` on the two mapper files, re-ran `--tests "*DefaultArgumentMappingTest*" --rerun`: 5 failures, exactly matching 106-01's own quoted RED messages:

```
a required leading parameter stays in every trailing-block overload():
expected: <[[x, classes, block], [x, classes], [x], [x, block]]> but was: <[[x, classes, block], [x, classes], [x]]>

a declared overload wins over a synthesized one with the same erasure regardless of declaration order():
exactly one run def must erase to (String): [... two defs ...]

a top-level extension with a defaulted block gets the block-only overload with its receiver kept():
java.util.NoSuchElementException: Collection contains no element matching the predicate.

a longer defaulted run keeps the block after every positional prefix():
expected: <[[prefix, count, block], [prefix, count], [prefix], [], [prefix, block], [block]]> but was: <[[prefix, count, block], [prefix, count], [prefix], []]>

a defaulted block after a defaulted leading parameter gets an overload keeping only the block():
expected: <[[classes, block], [classes], [], [block]]> but was: <[[classes, block], [classes], []]>
```

`git stash pop` restored the fix; `git stash list` confirmed empty afterward; re-run was green (428/0).

### Checkout-based (Task 2, fixture-driven fix)

`git checkout 59cd9eb8~1 -- KotlinToScala3Mapper.kt Scala3TypeMapping.kt`, cleared the consumer cache, re-ran `ConsumerFixtureFactoryTest`: 6 failures, exactly the four flip folders plus the two re-pinned tripwires, each with its pre-fix fragment:

```
kotlinx-html-block-overload-gap: Found: kotlinx.html.HTML => Unit; Required: String
kotlinx-html-generic-receiver-omitted-default-gap: Found: kotlinx.html.DIV => Unit; Required: String
kotlinx-html-nested-bare-block-chain: Found: kotlinx.html.P => Unit; Required: String
trailing-block-omitted-leading-defaults: (same compile-error shape)
kotlinx-html-lone-null-leading-default: expected compilation to fail (a plain -Werror diagnostic) but it succeeded
kotlinx-html-nested-body-toplevel-collision: method body in package kotlinx.html does not take more parameters
```

`git checkout HEAD -- KotlinToScala3Mapper.kt Scala3TypeMapping.kt` restored the fix; `git diff`/`git diff --cached` confirmed empty for `*/src/main/*`; re-run was green (98/0).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Mechanism 1 is landed, verified, and double RED-proven. SC2 (the canonical nested bare-block call shape) and SC5 (both pre-existing tripwires flipped/re-confirmed with accurate disclosure) hold. The explicit-argument-plus-braces curried two-list shape (`h.body(null) { ... }`) remains genuinely unfixed and disclosed, as scoped. 106-04 (if any) can build on this base without further mapper changes to the default-overload path.

## Self-Check: PASSED

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` and `Scala3TypeMapping.kt` exist with the Mechanism 1 fix; `git diff` against `HEAD` is empty.
- Commit `59cd9eb8` exists in `git log`.
- Commit `3efb0d86` exists in `git log`.
- All ten fixture files and `ConsumerFixture.kt`/`KotlinxHtmlRealLibraryConsumerProofTest.kt` exist with the measured content; `grep -rlF "PLACEHOLDER" consumerFixtures/` prints nothing.
- `kettle-mapper/build/test-results/test/TEST-*.xml`: 428 tests, 0 failures, 0 errors.
- `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.xml`: 98 tests, 0 failures.
- `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.KotlinxHtmlRealLibraryConsumerProofTest.xml`: 2 tests, 0 failures.

---
*Phase: 106-html-fidelity-01-curried-call-shape-mechanism-research-gated*
*Completed: 2026-10-26*
