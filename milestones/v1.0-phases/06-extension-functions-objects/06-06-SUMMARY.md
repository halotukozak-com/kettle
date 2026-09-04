---
phase: 06-extension-functions-objects
plan: 06
subsystem: testing
tags: [acceptance, extension-methods, sip-54, real-pipeline, kettle-compiler-plugin]

# Dependency graph
requires:
  - phase: 06-extension-functions-objects
    provides: "06-03's Scala3TreePickler extension-method pickling, 06-04's IrModuleExtractor extension-receiver extraction, 06-05's KotlinToScala3Mapper extension-receiver threading -- all three already-landed production halves this plan exercises end-to-end for the first time with real Kotlin source"
provides:
  - "ExtensionAcceptanceTest: real-Kotlin-through-real-pipeline EXT-01 acceptance (top-level, object-member, class-member positions; genuine negative control)"
  - "ExtensionAmbiguityAcceptanceTest: real-Kotlin-through-real-pipeline EXT-02 acceptance (package-level and object-level multi-source import shapes), with the 3.8.4-only SIP-54 scope the RESOLVED STATE.md decision required"
  - "EXT-01/EXT-02 marked [x] Complete in .planning/REQUIREMENTS.md -- Phase 6 (Extension Functions & Objects) is now fully complete"
affects: [phase-7-body-translation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "JUnit5 Assumptions.assumeTrue with a named, grep-findable SIP54_SKIP_REASON constant: for a requirement whose acceptance is deliberately scoped to one CI matrix leg only, an explicit documented SKIP (not a branched dual-outcome assertion, and never a silent skip) is the correct idiom when the underlying compiler capability is architecturally absent on the other leg"
    - "SIP-54 multi-source extension resolution requires each candidate to come from an explicit import of a NAMED container (a Kotlin object mapped to a Scala 3 object); a single wildcard import flattening two bare top-level same-named extensions from separate files does not trigger multi-candidate resolution at all, on any Scala 3 version -- a permanent language-mechanic fact, not a version-floor gap"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAmbiguityAcceptanceTest.kt
  modified:
    - .planning/REQUIREMENTS.md

key-decisions:
  - "Followed the RESOLVED STATE.md decision (2026-08-26, user decision): kept the 3.3.8 LTS floor unchanged; scoped EXT-02's core ambiguity-resolution assertions (three of four tests) to the 3.8.4 leg only, via a documented JUnit5 Assumption skip on 3.3.8 rather than the dual-outcome branch-assertion idiom 06-01/06-03 established for their own ground-truth/shape-level tests -- this plan's own note explicitly asked for the skip idiom instead, to avoid the class implying EXT-02 is proven on 3.3.8 when it structurally cannot be"
  - "Rule-1 fixture correction, measured against real scalac 3.8.4 during this plan's own execution: SIP-54 multi-source resolution requires each candidate to come from an explicit import of a NAMED container, never a single flattening wildcard import of two bare top-level same-named extension functions from separate files -- the plan's literal packageLevelFixture (bare top-level functions, one `import kettle.sample.*`) was redesigned to two per-file Kotlin objects with two explicit imports, the only shape a real Scala 3 compiler actually resolves, confirmed by an isolated hand-written pure-Scala reproduction before touching the Kotlin fixture"
  - "EXT-01/EXT-02 marked [x] Complete in REQUIREMENTS.md only after the full five-module gate was green on both matrix legs plus checkModelPurity -- this project's established bookkeeping discipline, and this is the ONLY plan in Phase 6 permitted to do so"

requirements-completed: [EXT-01, EXT-02]

# Metrics
duration: ~70min
completed: 2026-08-26
---

# Phase 6 Plan 6: Extension-Method Real-Pipeline Acceptance (EXT-01/EXT-02 closure) Summary

**Real Kotlin extension functions -- top-level, object-member, and class-member -- compiled through the real Kettle plugin resolve via dot-syntax on a real Scala 3 consumer on both CI matrix legs, and two same-named Kettle-emitted extensions on different receiver types import together without ambiguity on the 3.8.4 leg (the only leg where SIP-54 exists), closing EXT-01 and EXT-02 for Phase 6.**

## Performance

- **Duration:** ~70 min
- **Completed:** 2026-08-26
- **Tasks:** 3/3 completed
- **Files modified:** 3 (2 new test files, 1 requirements doc)

## Accomplishments

- `ExtensionAcceptanceTest` (8 tests) proves EXT-01 from real Kotlin source, through the real
  `KettlePluginRegistrar`, into TASTY a real scalac 3.3.8/3.8.4 resolves: a top-level extension function
  (`fun Box.double()`), one with its own parameter (`fun Box.plus(n: Int)`), one declared inside a Kotlin
  `object`, and one declared inside a Kotlin class body all compile with zero Kettle diagnostics; the
  top-level and object-member ones are dot-callable from a real Scala 3 consumer; the consumer source is
  asserted to never name Kotlin's own `ExtKt` facade or Scala's `Ext$package` facade; and a genuine negative
  control -- a plain, non-extension top-level function taking the same first parameter -- is proven NOT
  dot-callable (with the diagnostic naming the missing member) while still callable the ordinary way, proving
  the emitted `EXTENSION` tag, not shape coincidence, is what makes dot-syntax resolve. The class-member
  position is proven via loadable TASTY plus `TastyInspector.declaredNames`, never reflective invocation --
  Phase 6 emits no bodies or constructor backing, so instantiating `Holder` is out of scope until Phase 7.
- `ExtensionAmbiguityAcceptanceTest` (4 tests) proves EXT-02 in both the package-level (two sibling `.kt`
  files) and object-level (one file, two Kotlin `object`s) import shapes: two Kettle-emitted extension methods
  named `describe`/`show` on different receiver types, imported together into one real Scala 3 consumer file,
  both resolve with zero warnings and no `"Ambiguous"` diagnostic, while a receiver-type mismatch (`String`
  where `Int` is required) is still genuinely rejected -- proving the compiler really resolved the
  receiver-specific overload rather than accepting anything named `describe`.
- Per the RESOLVED STATE.md decision (2026-08-26, user decision), EXT-02's three consumer-facing tests run and
  assert real multi-source resolution ONLY on the `-PscalaTestVersion=3.8.4` leg (where SIP-54 exists, first
  shipped 3.4.0). On the `-PscalaTestVersion=3.3.8` LTS-floor leg they report as documented JUnit5 `Assumption`
  SKIPs carrying a named `SIP54_SKIP_REASON` constant that cites the exact dotty commit (`9464bf0086`) and the
  RESOLVED decision by date -- never a silent skip, and grep-findable in source. The one test that doesn't
  depend on SIP-54 at all (Kettle's own mapper/pickler emitting both same-named `.tasty` files without
  deduplicating one away) runs and asserts on BOTH legs unconditionally.
- The full five-module downstream gate (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test
  :kettle-compiler-plugin:test :kettle-gradle-plugin:test`) ran green on BOTH `-PscalaTestVersion=3.3.8` and
  `=3.8.4`, plus `:kettle-model:checkModelPurity`, BEFORE `.planning/REQUIREMENTS.md` was touched. Only then
  were EXT-01 and EXT-02 marked `[x]` Complete (both the requirements list and the traceability table), with
  no other requirement's checkbox touched (`BODY-01`/`BODY-02`/`ARROW-01`/`ARROW-02`/`ARROW-03` confirmed still
  `[ ]` Pending) -- closing Phase 6 (Extension Functions & Objects) at the requirements level, 6/6 plans
  (06-01..06-06).
- Zero production code changed by this plan -- EXT-01/EXT-02 close purely on 06-03/06-04/06-05's already-landed
  production code, exercised end-to-end with genuine Kotlin source for the first time (mirroring 05-06's own
  closing discipline).

## Task Commits

Each task was committed atomically:

1. **Task 1: ExtensionAcceptanceTest -- EXT-01 real-pipeline acceptance** - `f210380` (test)
2. **Task 2: ExtensionAmbiguityAcceptanceTest -- EXT-02 real-pipeline acceptance** - `8cad88f` (test)
3. **Task 3: full two-leg downstream gate, then mark EXT-01/EXT-02 Complete** - `f674b1d` (docs)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAcceptanceTest.kt` (new, 8 tests) -- EXT-01
  real-Kotlin-through-real-pipeline acceptance across all three declaration positions plus a genuine negative
  control
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAmbiguityAcceptanceTest.kt` (new, 4 tests)
  -- EXT-02 real-Kotlin-through-real-pipeline acceptance, scoped to the 3.8.4 leg for its core
  ambiguity-resolution assertions per the RESOLVED STATE.md decision
- `.planning/REQUIREMENTS.md` -- `EXT-01`/`EXT-02` checkboxes and traceability rows flipped to `[x]`/`Complete`;
  footer timestamp updated; no other requirement touched

## Decisions Made

- Applied the RESOLVED STATE.md decision (2026-08-26) exactly as directed: kept the 3.3.8 LTS floor unchanged,
  scoped EXT-02's core ambiguity-resolution proof to the 3.8.4 ("Next") matrix leg via a documented JUnit5
  `Assumption` skip rather than the dual-outcome branch-assertion idiom 06-01/06-03 used for their own
  ground-truth/shape-level tests. The skip reason is a named constant citing the exact dotty commit and the
  decision date, satisfying the "never a silent skip" requirement.
- EXT-01 stayed proven on BOTH matrix legs unconditionally throughout, since EXT-01 (dot-syntax resolution
  itself) never involves same-named multi-source extensions and has nothing to do with SIP-54.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug in the plan's own fixture design] `packageLevelFixture`'s bare top-level, single-wildcard-import shape does not resolve on ANY Scala 3 version**

- **Found during:** Task 2, running `ExtensionAmbiguityAcceptanceTest` against real scalac 3.8.4 for the first
  time
- **Issue:** The plan's literal `packageLevelFixture` spec declared `fun Box.describe()` and `fun
  Money.describe()` as bare top-level functions in two separate `.kt` files, with the consumer using a single
  `import kettle.sample.*`. Running this against real scalac 3.8.4 (where SIP-54 genuinely exists) produced a
  plain `[E008] Not Found Error` -- `value describe is not a member of kettle.sample.Box`, with dotc reporting
  it had tried only ONE candidate (`kettle.sample.describe(b)`, expecting `Money`) -- not an `"Ambiguous
  extension methods"` diagnostic, and not a successful resolution. Isolated with a hand-written pure-Scala
  reproduction (two files, each with a bare top-level `extension (x: T) def describe()`, compiled together via
  `dotty.tools.dotc.Main` directly): scalac's own namer rejects two same-named bare top-level defs across
  separate files outright (`already defined ... overloaded methods must all be defined in the same group of
  toplevel definitions`), confirming SIP-54's multi-source candidate-gathering mechanism operates over
  EXPLICIT IMPORTS of named containers (matching 06-01/06-03's own `AExt`/`BExt`/`BoxExt`/`MoneyExt`
  precedent), never over members flattened into one scope by a single wildcard import -- a permanent Scala 3
  language-mechanic fact, independent of the separate 3.3.8-vs-3.4.0 LTS-floor gap this plan already scoped
  around.
- **Fix:** Redesigned `packageLevelFixture` to wrap each file's extension in its own Kotlin `object` (`object
  BoxExt { fun Box.describe() }` / `object MoneyExt { fun Money.describe() }`), with the consumer using two
  explicit wildcard imports (`import kettle.sample.BoxExt.*` / `import kettle.sample.MoneyExt.*`) -- the only
  shape a real Scala 3 compiler actually resolves, while still faithfully spanning two separate Kotlin files
  (preserving the "package-level / multi-file" flavor distinct from `objectLevelFixture`'s single-file shape)
  and never naming Kettle's own synthetic `$package` facade (preserving the TYPE-04/05-established "never name
  the facade" discriminator). Verified the fix in isolation via the same hand-written pure-Scala reproduction
  before touching the Kotlin fixture.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAmbiguityAcceptanceTest.kt`
- **Verification:** All 4 tests pass on `-PscalaTestVersion=3.8.4` (the 3 SIP-54-dependent tests report
  SKIPPED, not failed, on `-PscalaTestVersion=3.3.8`, per the RESOLVED decision's own scope).
- **Committed in:** `8cad88f`

---

**Total deviations:** 1 (a real-scalac-measured fixture-design correction, found and fixed within Task 2's own
scope before commit -- not a production-code bug).
**Impact on plan:** No scope creep. The corrected fixture is strictly more faithful to EXT-02's wording
("multiple generated extension methods... imported together") than the plan's original literal spec, which
would not have compiled on any Scala 3 version.

## Issues Encountered

None beyond the deviation above, which was found and resolved entirely within this plan's own Task 2 scope.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- Phase 6 (Extension Functions & Objects) is now fully complete: 06-01 through 06-06, all 6 plans executed,
  EXT-01/EXT-02 both `[x]` Complete in `.planning/REQUIREMENTS.md`.
- Phase 7 (Method-Body IR Translation) can now assume extension-method signatures resolve correctly on the
  real pipeline; BODY-01/BODY-02 will need to give the currently signature-only `DEFDEF`s (including extension
  methods') real bodies, which is what unblocks the class-member extension dot-call proof this plan explicitly
  deferred (instantiating `Holder` needs constructor backing Phase 6 does not provide).
- No blockers for Phase 7.

---
*Phase: 06-extension-functions-objects*
*Completed: 2026-08-26*

## Self-Check: PASSED

- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAcceptanceTest.kt
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAmbiguityAcceptanceTest.kt
- FOUND: .planning/phases/06-extension-functions-objects/06-06-SUMMARY.md
- FOUND: commit f210380
- FOUND: commit 8cad88f
- FOUND: commit f674b1d
