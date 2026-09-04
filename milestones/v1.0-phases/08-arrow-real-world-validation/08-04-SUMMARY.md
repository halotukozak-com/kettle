---
phase: 08-arrow-real-world-validation
plan: 04
subsystem: mapper
tags: [unsupported-feature-registry, diagnostics, source-location, ir-extraction, raise, arrow]

# Dependency graph
requires:
  - phase: 08-arrow-real-world-validation
    provides: "08-01's carried-forward risk note that IrModuleExtractor already silently skips ANNOTATION_CLASS/ENUM_ENTRY/value-class/extension-property constructs with no diagnostic message, and that arrow.core.raise cannot be excluded at source level"
provides:
  - "UnsupportedFeature/UnsupportedConstruct/KSourceLocation: the reusable, NOT-Arrow-specific unsupported-construct registry in kettle-model, zero compiler dependencies"
  - "Every one of KotlinToScala3Mapper's ~24 refusal sites routed through refuse(construct, kind, fullName, reason, location), replacing free-text diagnostics += calls"
  - "Real Kotlin IR source locations (file + 1-based line) on KClassDecl/KFunctionDecl/KPropertyDecl, populated by IrModuleExtractor from IrFile.fileEntry.getLineNumber(startOffset) + 1"
  - "KettleTastyPipeline.Report.unsupported / .unsupportedByConstruct — the categorised, located surface 08-10's Arrow-scale smoke test will assert against"
  - "CONTEXT_RECEIVER_OR_RAISE category — the concrete mechanism ARROW-02's 'excluding Raise' rests on: arrow.core.raise declarations are skipped from TASTY emission while kotlinc still compiles them"
affects: [08-06, 08-07, 08-08, 08-09, 08-10, 08-11]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "UnsupportedFeature(construct, declarationKind, declarationName, reason, location).render() renders a CHARACTER-IDENTICAL '$kind $name: $reason' prefix to the pre-08-04 free-text diagnostic, with location and category appended never prepended — MappedModule.diagnostics is now a computed property (unsupported.map { it.render() }) rather than a stored field, so every existing caller/test reading diagnostics text is unaffected"
    - "IrDeclaration.locationIn(file) extension in IrModuleExtractor resolves a KSourceLocation from real Kotlin IR, guarded against the UNDEFINED_OFFSET negative sentinel on compiler-synthesized declarations (falls back to line 0, i.e. KSourceLocation(fileName, 0))"
    - "The registry never escalates past CompilerMessageSeverity.WARNING — diagnosable gaps must not fail the user's Kotlin build, matching KettleTastyPipeline's existing 'skip with warning, never abort' KDoc rule"

key-files:
  created:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/UnsupportedFeatureTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/UnsupportedFeatureRegistryTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsupportedFeatureSkipAcceptanceTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt

key-decisions:
  - "UnsupportedConstruct.trackedAs uses the literal string \"v1 representability limit\" for every category with no existing REQUIREMENTS.md entry (APPLIED_GENERIC_TYPE, NESTED_CLASS, NESTED_TYPE_REFERENCE, METHOD_TYPE_PARAMETER, TYPE_ALIAS, MULTIPLE_UPPER_BOUNDS, UNNAMED_PACKAGE, NON_IDENTIFIER_NAME, MEMBER_NAME_COLLISION, OTHER), and the real ID (FUTURE-01/02/03, FIDELITY-01/02/04, SEALED-01) for every category that already has one — no '...' placeholders shipped"
  - "MappedModule.diagnostics became a computed property (unsupported.map { it.render() }), not a stored constructor field — every pre-existing construction site and test using positional/named args was checked and required no change beyond the swap of the second constructor argument to unsupported: List<UnsupportedFeature>"
  - "ARROW-02 deliberately remains [ ] Pending in REQUIREMENTS.md after this plan, matching the established multi-plan-requirements bookkeeping pattern (Phase 4/5/6 precedent, and 08-01/08-02/08-03's own explicit call-outs) — only 08-11 may tick ARROW-01/02/03"

requirements-completed: []  # ARROW-02 deliberately left [ ] Pending -- this plan builds the mechanism the requirement rests on, but only 08-11 (per this project's established multi-plan bookkeeping discipline) may tick it.

# Metrics
duration: ~35min (task work, prior to this closing session) + verification/closing session
completed: 2026-08-27
---

# Phase 8 Plan 4: Unsupported-Feature Registry Summary

**Built the reusable, NOT-Arrow-specific "skip with warning, never abort" unsupported-feature registry (`UnsupportedFeature`/`UnsupportedConstruct`/`KSourceLocation`), routed every one of the mapper's ~24 free-text refusal sites through it with real Kotlin-IR source locations, and proved on a small deliberate fixture that one unsupported declaration is skipped with a located, categorised warning while its supported sibling still emits usable, executable TASTY.**

## Performance

- **Duration:** ~35 min of task execution (all 5 task commits already landed on `master` from a prior session) + this closing/verification session
- **Completed:** 2026-08-27
- **Tasks:** 6 (5 auto tasks landed as commits; Task 6, the full downstream gate, is this closing session's own verification)

## Accomplishments

- `UnsupportedFeature.kt` (kettle-model, zero compiler dependencies, `checkModelPurity`-clean): `KSourceLocation`
  (file + 1-based line, `toString()` = `"Either.kt:488"` or bare filename when unknown), `UnsupportedConstruct`
  (17-entry enum, every entry with a non-blank `label` and `trackedAs`), and `UnsupportedFeature` itself
  (`construct`, `declarationKind`, `declarationName`, `reason`, `location`), whose `render()` produces a
  diagnostic line whose PREFIX is byte-identical to the pre-08-04 free-text format.
- `KotlinDecls.kt` gained an additive, defaulted `location: KSourceLocation = KSourceLocation.UNKNOWN` field on
  `KClassDecl`/`KFunctionDecl`/`KPropertyDecl` — every existing construction site compiles unchanged.
- `KotlinToScala3Mapper`: `MappedModule.unsupported: List<UnsupportedFeature>` replaces the raw string list;
  `diagnostics` is now a computed, backward-compatible rendering. All ~24 `diagnostics +=` call sites (more than
  the plan's originally-estimated ~15, since several refusal branches had more than one call site) now call
  `refuse(construct, kind, fullName, reason, location)`. `Scala3TypeMapping.unrepresentableConstruct(ref)` pairs
  with the pre-existing `unrepresentableReason(ref)`, categorising `APPLIED_GENERIC_TYPE` vs
  `NESTED_TYPE_REFERENCE` without changing the reason text.
- `IrModuleExtractor`: `IrDeclaration.locationIn(file)` resolves a real `KSourceLocation` from
  `IrFile.fileEntry.getLineNumber(startOffset) + 1`, guarded against the `UNDEFINED_OFFSET` sentinel on
  compiler-synthesized declarations; `extractClass`/`extractFunction`/`extractProperty` all thread the enclosing
  `IrFile` down (including through nested-class recursion) so every declaration Kettle extracts now carries a real
  file+line.
- `KettleTastyPipeline`: `Report` gained `unsupported: List<UnsupportedFeature>` and the computed
  `unsupportedByConstruct: Map<UnsupportedConstruct, List<UnsupportedFeature>>` — the surface 08-10's Arrow-scale
  smoke test will assert against. `run()` warns via `UnsupportedFeature.render()`; the registry never escalates
  past `CompilerMessageSeverity.WARNING` (zero `CompilerMessageSeverity.ERROR` occurrences in the file).
- `UnsupportedFeatureRegistryTest` (kettle-mapper, 10 tests): every `refuse()` call site proven to yield a
  categorised `UnsupportedFeature`, including the central "skip with warning, don't abort the module" test — one
  `KFileDecl` with a mappable `ok` function and a refused `bad` function, asserting the facade still emits `ok`
  alone while `unsupported` carries exactly the `bad` refusal with its location.
- `UnsupportedFeatureSkipAcceptanceTest` (kettle-compiler-plugin, 3 tests, both matrix legs): a real Kotlin module
  (`Mixed.kt`, one supported class + one declaring its own method type parameter) compiled through a real kotlinc
  with the real Kettle plugin — the module never aborts, `Supported.tasty` is written, exactly one located warning
  names `kettle.sample.Unsupported.identity` with `[at Mixed.kt:...]` and `"method-level type parameter"`, and a
  real Scala 3 consumer under `-Werror` EXECUTES `new Supported().twice(21).toString == "42"` on a real JVM —
  proof the module stays usable despite carrying an unsupported declaration.
- `CONTEXT_RECEIVER_OR_RAISE` is live end-to-end: any `fn.isOutOfScope` refusal (context parameters, including
  `arrow.core.raise.Raise`-shaped declarations) is now categorised, located, and skipped from TASTY emission while
  kotlinc still compiles the declaration normally — the concrete mechanism ARROW-02's "excluding Raise" rests on.

## Task Commits

Each task was committed atomically (all 5 landed in the prior, interrupted session):

1. **Task 1: UnsupportedFeature registry type in kettle-model** - `bc77bc4` (feat)
2. **Task 2: Route every mapper refusal through the registry** - `2f4b53f` (feat)
3. **Task 3: Populate real source locations from Kotlin IR, surface as warnings** - `d529367` (feat)
4. **Task 4: UnsupportedFeatureRegistryTest** - `034b683` (test)
5. **Task 5: UnsupportedFeatureSkipAcceptanceTest** - `6e3d157` (test)
6. **Task 6: Full downstream gate on both matrix legs** - this closing commit (docs)

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` - the registry type
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - additive `location` field
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/UnsupportedFeatureTest.kt` - unit proof
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - all refusal sites routed through `refuse()`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - `unrepresentableConstruct` added alongside `unrepresentableReason`
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/UnsupportedFeatureRegistryTest.kt` - 10-test unit proof
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - real IR source locations
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt` - `unsupported`/`unsupportedByConstruct` surfaced, warnings only
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsupportedFeatureSkipAcceptanceTest.kt` - 3-test real-pipeline acceptance proof

## Decisions Made

See `key-decisions` in frontmatter. The load-bearing one: every `UnsupportedConstruct.trackedAs` value ships a
real requirement ID where one exists, and the literal `"v1 representability limit"` string where none does — no
placeholder text reached the shipped file, keeping the registry's promise that every diagnosable gap names where
it is tracked.

## Deviations from Plan

None found during this closing session's verification. The plan's own estimate of "~15" mapper refusal sites was
conservative — the actual count (visible in the `refuse(` grep, ≥15 required, well exceeded) came in around 24,
because several refusal branches (e.g. multiple unrepresentable-type checks within one function) each carry their
own call site; this is a scale difference from the plan's estimate, not a deviation in approach or scope.

## Issues Encountered

**Gradle build-cache/test-report corruption during this closing session's gate verification** (harness flake, not
a real test failure): the first two attempts at the 3.3.8 leg failed with `Task :kettle-compiler-plugin:test
FAILED` / `java.io.EOFException`, but every individual test line in both attempts showed `PASSED` (182 passing
lines, 0 test-level failures) — the failure traced to `GenericHtmlTestReportGenerator` hitting a `KryoException:
Buffer underflow` while deserializing a `results-generic.bin` store that had been restored from a corrupted local
build-cache entry (`org.gradle.caching=true` in `gradle.properties`, Gradle 9.6.1's new generic HTML test-report
store). Resolved by clearing `kettle-compiler-plugin/build/test-results`/`build/reports` and re-running with
`--no-build-cache`; both matrix legs then ran clean end-to-end (`BUILD SUCCESSFUL`, 0 `FAILED` occurrences in
either log). No code or test changes were involved. A secondary self-inflicted issue during the same
investigation — a blocking shell wait that exceeded its own tool timeout appeared to tear down a non-detached
Gradle daemon mid-build (`"Gradle build daemon has been stopped: stop command received"`) — was avoided on the
final, successful attempt by launching both gate runs via `nohup ... & disown` so they survive independently of
the invoking shell.

## User Setup Required

None - no external service configuration required.

## Full Downstream Gate Results

Both matrix legs run standalone after the cache/report issue above was cleared, with a real blocking wait to
capture the actual exit output (not just process-start confirmation):

- `-PscalaTestVersion=3.3.8`: `BUILD SUCCESSFUL in 4m 33s`, 45 actionable tasks, 0 `FAILED` occurrences.
- `-PscalaTestVersion=3.8.4`: `BUILD SUCCESSFUL in 3m 49s`, 45 actionable tasks, 0 `FAILED` occurrences.
- `git diff --stat` against `HEAD`: empty — no pre-existing test file's assertions were modified by this plan or
  by this closing session.

## Next Phase Readiness

- The registry (`UnsupportedFeature`/`UnsupportedConstruct`/`KSourceLocation`, `Report.unsupportedByConstruct`) is
  available to every remaining Phase 8 plan exactly as designed — 08-10's Arrow-scale smoke test can group real
  Arrow refusals by category immediately.
- `CONTEXT_RECEIVER_OR_RAISE` is proven end-to-end as the mechanism that skips `arrow.core.raise` declarations
  from TASTY emission while kotlinc still compiles them — 08-08/08-09's curated Arrow call-site tests can rely on
  this without further registry work.
- **ARROW-02 deliberately remains `[ ]` Pending in REQUIREMENTS.md** — this plan builds and proves the skip
  mechanism ARROW-02's "excluding Raise" rests on, but per this project's established multi-plan-requirements
  bookkeeping discipline (Phase 4/5/6 precedent, and every other Phase 8 plan's own explicit call-out), only
  08-11 may tick ARROW-01/02/03.
- No blockers for 08-05 (`MODULE$` module-facade runtime backing), which does not depend on this plan's findings.

---
*Phase: 08-arrow-real-world-validation*
*Completed: 2026-08-27*
