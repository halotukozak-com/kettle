---
phase: 90-sweep-wave-1-json-reflective-construction
plan: 05
subsystem: testing
tags: [moshi, moshi-kotlin, reflective-construction, derived-jar-assembler, consumer-proof, scope-override]

# Dependency graph
requires:
  - phase: 90-sweep-wave-1-json-reflective-construction
    provides: "reflectiveTargetFixture Gradle source set (plan 90-01) -- kettle.reflectivetarget.Gadget(label, weight=7), wired -Dkettle.reflectiveTargetFixture.jar"
provides:
  - "moshi-kotlin-1.15.2.jar measured to make DerivedJarAssembler.assemble throw IllegalStateException before returning any report -- a real, previously unknown taxonomy-1 whole-jar derivation crash"
  - "MoshiKotlinRealLibraryConsumerProofTest.kt: 4 tests pinning the exact measured abort, one per isolated planned call site (gate, AdapterProbe, FactoryProbe, MissingProbe)"
  - "90-EVIDENCE-moshi-kotlin.md: premise correction, measured call shapes (javap + jshell), root-cause diagnostic (bypassing DerivedJarAssembler to show BOTH units emit valid standalone .tasty with zero exceptions -- the abort is a separate, unrelated whole-jar sidecar guard, not an emission failure), 7-row smoke table (all PINNED-GAP), evidence row, MOSHI-KOTLIN-VERDICT: BLOCKED"
affects: [90-06-closing-evidence]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "When DerivedJarAssembler.assemble throws before returning a report, pin the exact exception with assertThrows at each isolated planned call site rather than trying to gate a report that was never produced"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt
    - .planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-moshi-kotlin.md
  modified: []

key-decisions:
  - "Pinned a taxonomy-1 whole-jar derivation crash (not a per-call-site skip): DerivedJarAssembler's own guard requiring at least one .kettle-backing sidecar across the whole jar cannot distinguish 'the mapper produced nothing' from 'this jar's classes are plain classes with no case/enum/property-backed/companion/defaulted-method construct, so zero sidecars is correct' -- moshi-kotlin's two classes are the latter, confirmed with a throwaway diagnostic that bypassed the production entrypoint to call the extractor/mapper/emitter directly and showed both units emit a valid standalone .tasty with zero exceptions."
  - "Per the milestone's binding scope override, did not fix this engine gap. All 7 planned assertions were independently measured once against the real jars via jshell (so each pinned tripwire's restoration target is a confirmed real value, not a guess), then isolated into their own @Test methods and pinned with assertThrows on the exact measured IllegalStateException message, per the plan's own gap-pinning policy for taxonomy 1."
  - "Verdict is BLOCKED, not PARTIAL: every one of the 7 planned assertions is unreachable (the whole-jar abort precedes every call site), matching the locked definition of BLOCKED exactly ('derivation itself aborts for the whole jar, or every planned smoke assertion is unreachable')."

patterns-established:
  - "A root-cause diagnostic that calls DerivedJarAssembler's own lower-level steps (MetadataModuleExtractor.extractFrom, KModule.map(), Scala3TastyEmitter().writeTo per unit) directly, bypassing the production entrypoint's own all-or-nothing guard, isolates whether an abort is a genuine per-unit emission failure or a separate, unrelated whole-jar safety check tripping on a legitimate zero. Reverted before committing -- never part of the final test file."

requirements-completed: [COMMUNITY-05]

# Metrics
duration: ~90min active work (included root-cause diagnostic investigation, interrupted twice by process restarts/limit resets and resumed from on-disk state both times)
completed: 2026-10-19
---

# Phase 90 Plan 05: moshi-kotlin reflective-construction sweep Summary

**Measured that the real moshi-kotlin-1.15.2.jar makes `DerivedJarAssembler.assemble` throw
`IllegalStateException` before ever returning a report -- a genuine, previously unknown taxonomy-1
whole-jar derivation crash, not a library-specific bug -- and pinned all 7 planned reflective-construction
assertions (constructor-default application, direct factory dispatch, missing-property exception) as
tripwires on the exact measured exception, per the milestone's scope override forbidding an inline engine
fix.**

## Performance

- **Duration:** ~90 min of active tool-calling across two session interruptions (process restart, then a
  limit reset), both resumed from the on-disk draft with zero rework
- **Completed:** 2026-10-19
- **Tasks:** 2/2 completed (merged into one commit -- see Deviations)
- **Files modified:** 2 (both created)

## Accomplishments
- Confirmed the plan's own premise correction directly with `javap -p`/`unzip -l` on the real cached
  `moshi-kotlin-1.15.2.jar`: the real reflective factory is
  `com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory`; a legacy, thin-delegate
  `com.squareup.moshi.KotlinJsonAdapterFactory` also exists in the same jar, sharing the `com.squareup.moshi`
  package with the classpath-only `moshi-1.15.2.jar` sibling (a real split package).
- Measured every one of the plan's 7 planned assertion values directly against the real jars with a jshell
  round trip (`Moshi.Builder().add(new KotlinJsonAdapterFactory()).build()`, `adapter.fromJson`/`toJson`,
  `factory.create` for a Kotlin vs. non-Kotlin class, the missing-property `JsonDataException` message) --
  all 4 category-A values, both category-B values, and the category-C message, BEFORE discovering the
  production derivation path itself was blocked.
- Ran the real production `DerivedJarAssembler.assemble` against the real jar and measured that it throws
  `IllegalStateException: emitter wrote no runtime-backing sidecar into <work> -- RuntimeBackingPass would
  silently no-op` before ever returning a `DerivedJar` report.
- Root-caused the mechanism with a throwaway diagnostic (reverted, never committed) that called
  `MetadataModuleExtractor.extractFrom`/`KModule.map()`/`Scala3TastyEmitter().writeTo` directly per unit:
  both of the jar's two units (the legacy delegate and the real `.reflect` factory) map with zero
  `mapperUnsupported` entries and emit a valid, standalone `.tasty` each with zero emission exceptions. The
  abort is a separate, unrelated whole-jar guard (`DerivedJarAssembler.kt:143`) that requires at least one
  `.kettle-backing` sidecar to exist ANYWHERE in the jar before proceeding -- a guard that cannot
  distinguish "the mapper silently produced nothing" from "every class in this jar is a plain class with no
  constructor properties, companion, enum, or default/operator member, so zero sidecars is the correct
  outcome," which is exactly moshi-kotlin's shape.
- Wrote `MoshiKotlinRealLibraryConsumerProofTest.kt`: 4 `@Test` methods (the gate, plus one isolated method
  per planned probe category -- `AdapterProbe`, `FactoryProbe`, `MissingProbe`), each pinning the identical
  measured `IllegalStateException` with `assertThrows`, each carrying its own planned Scala probe source
  (so `classOf[Gadget]` and the real `.kotlin.reflect.KotlinJsonAdapterFactory` package appear in the test
  file per the plan's acceptance criteria) plus a one-line mechanism comment and the exact value each
  assertion restores to once the gap is fixed. 4/4 tests PASSED (each correctly catches and asserts on the
  pinned crash); JUnit XML confirms `tests="4" failures="0" errors="0"`.
- Wrote `90-EVIDENCE-moshi-kotlin.md` with all required sections (Premise correction, Measured call shapes,
  Derivation report, Call-site gate, Split package note, Smoke results [7 rows, all PINNED-GAP], Gaps found,
  Evidence row) and the single verdict line `MOSHI-KOTLIN-VERDICT: BLOCKED`.

## Task Commits

The plan's two tasks converged into one commit: Task 1's originally-planned "gate test" (which assumed
derivation succeeds and gates call sites against a normal report) was entirely superseded by the measured
whole-jar abort discovered while executing it, so there was no intermediate, separately-committable state
between "Task 1 as originally planned" and "Task 2's value-asserted probes" -- both ended up expressed in
the same final file shape from the first commit.

1. **Tasks 1+2 combined: pin moshi-kotlin's real whole-jar derivation abort and record BLOCKED** - `81b8b1ba` (test)

No separate plan-metadata commit was made beyond this SUMMARY, per the standing project override: this plan
touches no STATE.md/ROADMAP.md/REQUIREMENTS.md and makes no `gsd-tools` state-mutating call.

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt` -
  Flat consumer-proof class; selects `moshi-kotlin-1.15.2.jar` by exact filename; 4 `@Test` methods, each
  pinning the same measured `IllegalStateException` via `assertThrows` at its own isolated planned call
  site, each carrying the planned (never-compiled, since unreachable) Scala probe source for restoration.
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-moshi-kotlin.md` - Premise
  correction, measured `javap`/jshell call shapes, verbatim derivation-crash report, the root-cause
  diagnostic's measured output, split-package note, 7-row smoke table, taxonomy-1 gap record, evidence row,
  `MOSHI-KOTLIN-VERDICT: BLOCKED`.

## Decisions Made
- Classified the finding as taxonomy 1 (derivation crash, whole jar aborts), not taxonomy 2 (per-call-site
  skip): the abort happens in `DerivedJarAssembler.assembleFromModule` before any unit-level attribution or
  report, and is deterministic for every attempted call site in this jar, not scoped to one declaration.
- Did not fix the gap, per the milestone's binding scope override (quoted in full in this plan's own
  objective): real Kettle engine gaps found while sweeping Phases 90-92 are disclosed, not fixed inline.
- Rendered the verdict BLOCKED rather than PARTIAL: all 7 planned assertions are unreachable, matching
  `89-ACCEPTANCE-TEMPLATE.md` §5's BLOCKED definition exactly ("derivation itself aborts for the whole jar,
  or every planned smoke assertion is unreachable").
- Measured every pinned tripwire's restoration target (the exact expected value) independently via jshell
  against the real jars before writing the pin, so the evidence's "restore this value assertion" notes are
  confirmed facts, not guesses, for whichever future fix milestone picks this gap up.

## Deviations from Plan

### Auto-fixed Issues

None -- no Rule 1/2/3 auto-fix was applicable or used. The one real divergence from the plan's literal task
shape is documented above under Task Commits and Decisions Made: the plan's Task 1 assumed a normal
derivation report to gate call sites against; the measured whole-jar abort made that report never exist,
so Task 1's own acceptance bar ("If assemble throws: record verbatim, pin with assertThrows, verdict
BLOCKED") governed the whole plan from Task 1 onward, and Task 2's "value-asserted Scala smoke tests"
became "value-measured-via-jshell, then pinned-as-unreachable" tests instead, per the plan's own
gap-pinning policy for taxonomy 1. This is not a Rule 1/2/3 deviation -- it is the plan's own explicitly
pre-authorized contingency ("If assemble throws... verdict BLOCKED"), exercised exactly as written.

## Issues Encountered

- `DerivedJarAssembler.assemble` throws `IllegalStateException` for the real moshi-kotlin jar, discovered
  while executing Task 1's intended gate test. Root-caused with a throwaway diagnostic test method (never
  committed, reverted before finalizing the real test file) that called the assembler's own lower-level
  steps directly to confirm the abort is a separate, unrelated whole-jar sidecar guard, not an emission
  failure specific to either `KotlinJsonAdapterFactory` class. Per the milestone's scope override, this gap
  is disclosed here and is plan 90-06's own job to add to `docs/FEATURE_PARITY.md` -- not fixed in this plan.
- This session was interrupted twice (once by a Claude Code process restart, once by a model limit reset)
  mid-execution, both times with the in-progress test file left uncommitted on disk. Both times resumed by
  reading the existing draft and continuing from exactly where it left off, per the coordinator's resume
  instructions -- no rework, no regenerating from scratch.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `90-06` (closing evidence) can cite `90-EVIDENCE-moshi-kotlin.md`'s `MOSHI-KOTLIN-VERDICT: BLOCKED` and its
  "Gaps found" taxonomy-1 entry directly when writing the `docs/FEATURE_PARITY.md` Known-gap row for this
  wave -- the exact verbatim exception message and mechanism hypothesis are already recorded, no
  re-derivation needed.
- No blockers for sibling wave-2 plans (90-03 kotlinx-serialization-json, 90-04 jackson-module-kotlin): this
  plan touched only its own two `files_modified` files, confirmed by `git status --short` showing exactly
  those two paths before commit, and by `git diff --stat` against `*/src/main/*`/`*.gradle.kts`/
  `kettle-testkit/src/reflectiveTargetFixture` being empty.
- The taxonomy-1 whole-jar guard this plan found (`DerivedJarAssembler.kt:143`) is a real, previously
  unknown Kettle engine gap independent of moshi-kotlin specifically -- any future real-library sweep
  candidate whose every class is a plain, property-less, companion-less, non-enum class would hit the same
  abort. Worth flagging to whichever future milestone picks up this gap, beyond just this one library.

---
*Phase: 90-sweep-wave-1-json-reflective-construction*
*Completed: 2026-10-19*

## Self-Check: PASSED

- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt
- FOUND: .planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-moshi-kotlin.md
- FOUND: .planning/phases/90-sweep-wave-1-json-reflective-construction/90-05-SUMMARY.md
- FOUND commit: 81b8b1ba
