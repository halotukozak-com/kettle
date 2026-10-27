---
phase: 20-core-v1-0-surface-parity-from-a-plain-jar
plan: 03
subsystem: metadata-extraction
tags: [kotlin-metadata-jvm, kettle-metadata-frontend, type-mapping, member-extraction, ir-parity]

# Dependency graph
requires:
  - phase: 20-core-v1-0-surface-parity-from-a-plain-jar
    provides: "20-02's ClasspathIndex/ResolvedClassifier classifier resolver, AsmClassFacts, and JvmSignatureFacts gateways"
provides:
  - "MetadataTypeMapper — KmType/KmTypeParameter/KmValueParameter/Visibility -> kettle-model's KTypeRef/KTypeParam/KValueParam/KVisibility, one literal structural mirror per IrModuleExtractor function"
  - "TypeParameterScope — resolves a numeric KmClassifier.TypeParameter(id) to its declaring scope's parameter name via an immutable class-then-method frame stack"
  - "MetadataMemberExtractor — KmFunction/KmProperty -> KFunctionDecl/KPropertyDecl with IR-parity eligibility filtering (fewer filters than IR, each documented why)"
affects: [20-04, 20-05, 20-06, 20-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "literal structural mirror of IrModuleExtractor: same function names (toKTypeRef/toKTypeParam/toKValueParam/toKVisibility/toKVariance, extractFunction/extractProperty), metadata source substituted per field per 19-SPIKE-VERDICT.md's Audit 1 table"
    - "numeric type-parameter id resolution via an immutable TypeParameterScope frame stack (class frame then method frame), the ONE genuine bookkeeping difference from the IR path"
    - "skip-with-warning-never-abort: every unresolved classifier / unresolved type-parameter id degrades to a name-only or T<id> KTypeRef plus a MetadataDiagnostics.skip call, never a crash"
    - "abbreviatedType deliberately never read for ordinary mapping — classifier is already fully expanded at every use site, reproducing IR's expand-at-use-site behavior"

key-files:
  created:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataMemberExtractionTest.kt
  modified: []

key-decisions:
  - "Did not implement the legacy contextReceiverTypes fallback 20-RESEARCH.md's 'read both' note anticipated: kotlin-metadata-jvm 2.4.0's own KDoc on KmFunction/KmProperty.contextReceiverTypes says the field 'is no longer being read or written' and is additionally gated ERROR-level deprecated — it is permanently empty on the pinned version, and a legacy unnamed context receiver is already represented as a '_'-named entry inside the first-class contextParameters list per that same KDoc, so the fallback would be untestable dead code"
  - "ExperimentalContextParameters resolved to kotlin.ExperimentalContextParameters (kotlin-stdlib, implicitly imported via the auto-imported kotlin.* package) rather than any kotlin.metadata-scoped annotation — verified by inspecting the real kotlin-stdlib-2.4.0.jar after the plan-named import path did not resolve"

requirements-completed: []  # EXTRACT-01 stays Pending until this phase's closing plan (plan 20-04+ builds the class/module composition layer on top of these two files)

# Metrics
duration: ~65min
completed: 2026-09-04
---

# Phase 20 Plan 03: Metadata Leaf-Level Extraction — MetadataTypeMapper + MetadataMemberExtractor Summary

**The leaf level of `kettle-metadata-frontend`'s extraction pipeline: `MetadataTypeMapperImpl` (types, type parameters, value parameters, visibility, plus the numeric type-parameter-id `TypeParameterScope` resolver) and `MetadataMemberExtractor` (functions and properties with IR-parity eligibility filtering) — both literal structural mirrors of `IrModuleExtractor`, 12/12 new tests green against the real Phase-20 core fixture jar.**

## Performance

- **Duration:** ~65 min
- **Completed:** 2026-09-04T16:03:30Z
- **Tasks:** 2/2 completed
- **Files modified:** 4 (4 created, 0 modified)

## Accomplishments
- `MetadataTypeMapper.toKTypeRef`/`toKTypeParam`/`toKValueParam`/`toKVisibility`/`toKVariance` map `kotlin-metadata-jvm`'s `KmType`/`KmTypeParameter`/`KmValueParameter`/`Visibility`/`KmVariance` onto `kettle-model`'s `KTypeRef`/`KTypeParam`/`KValueParam`/`KVisibility`/`KVariance`, each a literal structural mirror of `IrModuleExtractor`'s own function of the same shape — proven against the real core fixture: `Point.x` maps to plain `kotlin.Int`; `Crate<out T>`/`Sink<in T>` carry BOTH variance directions verbatim; `Crate.item`'s `T` resolves a numeric `KmClassifier.TypeParameter(id)` to the name `"T"` through the new `TypeParameterScope`; a hand-built nested-class classifier (`kettle/core/Widget.Companion`) splits on the last `/` into `packageName="kettle.core"`/`simpleName="Widget.Companion"`; `Visibility` maps 1:1 with `PRIVATE_TO_THIS -> PRIVATE` and an unmapped case (`LOCAL`) defaulting to `PUBLIC`, mirroring `IrModuleExtractor.toKVisibility`'s own defensive catch-all.
- `TypeParameterScope` — an immutable class-then-method frame stack — resolves a numeric `KmClassifier.TypeParameter(id)` to its declaring scope's parameter NAME. A nested-scope probe proves independent resolution of a class-level id and a method-level id, and that "popping" (using the pre-`push` scope value, since the type is immutable) makes the inner id unresolvable — `nameOf` returns `null`, never throws.
- `MetadataTypeMapperImpl` deliberately never reads `KmType.abbreviatedType` for ordinary mapping (`type.classifier` is already fully expanded at every use site, reproducing `IrModuleExtractor`'s own expand-at-use-site behavior exactly — 20-RESEARCH.md, measured probe 5). An unresolved classifier or an unresolved type-parameter id both degrade to a name-only/`T<id>` `KTypeRef` plus a `MetadataDiagnostics.skip` call — never a crash. `isValueClass`/`valueClassUnderlying`/`valueClassHasExtraSupertype` are implemented fully general (resolving the classifier through `ClasspathIndex`, reading the primary constructor's single parameter, checking supertypes minus `kotlin/Any`) even though Phase 20's fixtures contain no value class, per the plan's "build it fully general now" instruction — Phase 21/22 will not need to re-touch this.
- `MetadataMemberExtractor.extractFunction`/`extractProperty` map `KmFunction`/`KmProperty` onto `KFunctionDecl`/`KPropertyDecl` with FEWER eligibility filters than the IR path (each documented with why in the file's own KDoc): no fake-override filter needed (metadata's `KmClass.functions`/`.properties` list only declared members), no property-accessor filter needed (accessors are never separate `KmFunction` entries), `MemberKind.FAKE_OVERRIDE`/`DELEGATION` skipped defensively, and the data-class/enum synthesized-member name heuristic deliberately NOT written (no fixture to measure against in Phase 20 — 20-RESEARCH.md Open Question 1, explicitly deferred to Phase 21). Proven against the fixture: `Point.sum` extracts with an empty parameter list and `jvmOwnerInternalName="kettle/core/Point"`; `Greeter.greet` is abstract, `EnglishGreeter.greet` is not; `Sink.accept`'s one value parameter (`value`) types as the class-level type parameter `T`, resolved through `TypeParameterScope`; `Point.x`/`Registry.size` both extract as immutable properties (`KmProperty.isVar == false`); a hand-built extension property (non-null `receiverParameterType`) and a hand-built contextual property (non-empty `contextParameters`) are both skipped with a recorded diagnostic; `location.fileName` is the real ASM `SourceFile` value (`"Shapes.kt"`) with `location.line == 0`, the one pre-blessed degrading field.
- The extension-receiver name is synthesized via the SAME `RECEIVER_BASE_NAME = "self"` collision-avoidance rule `IrModuleExtractor.receiverName` uses (metadata carries no receiver name at all, only its type, so unlike the IR path there is no "reuse a legal name" branch — always synthesized).
- All 12 new tests green on the first full run per task (`MetadataTypeMappingTest` 6, `MetadataMemberExtractionTest` 6); `checkFrontendPurity`/`checkModelPurity` stayed green after every task; the full `kettle-metadata-frontend:test` suite (40 tests across 7 classes, including Phase 19/20-02's permanent ground-truth and fixture-hygiene tests) is green; `MetadataVersionGroundTruthTest` re-run `--rerun` clean.

## Task Commits

Each task was committed atomically:

1. **Task 1: MetadataTypeMapper — KmType/KmTypeParameter/KmValueParameter/Visibility + TypeParameterScope** - `a648500` (feat)
2. **Task 2: MetadataMemberExtractor — KmFunction/KmProperty with IR-parity eligibility** - `114edb7` (feat)

**Plan metadata:** (this commit) `docs(20-03): complete metadata leaf-level extraction plan`

## Files Created/Modified
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` - `TypeParameterScope` + `MetadataTypeMapperImpl` (`toKTypeRef`/`toKTypeParam`/`toKValueParam`/`toKVisibility`/`toKVariance`)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` - `MetadataMemberExtractor` (`extractFunction`/`extractProperty`) + `RECEIVER_BASE_NAME`
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt` - 6 tests (created in Task 1)
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataMemberExtractionTest.kt` - 6 tests (created in Task 2)

## Decisions Made
- Did not implement the legacy, unnamed `KmFunction`/`KmProperty.contextReceiverTypes` fallback 20-RESEARCH.md's "read both" note anticipated for older-jar forward-compatibility: inspecting the real `kotlin-metadata-jvm-2.4.0` sources showed that field is now `@Deprecated(level = ERROR)` and its own KDoc states it "is no longer being read or written" — it is permanently empty on the pinned version, and a legacy unnamed context receiver is already represented as a `"_"`-named entry inside the first-class `contextParameters` list per that same KDoc. Wiring the fallback would be untestable dead code; the file's KDoc documents this explicitly instead.
- `ExperimentalContextParameters` (needed to opt in to reading `KmFunction`/`KmProperty.contextParameters`) resolved to `kotlin.ExperimentalContextParameters` (a `kotlin-stdlib` annotation, auto-imported via Kotlin's implicit `kotlin.*` package import) rather than any `kotlin.metadata`-scoped annotation — confirmed by inspecting the real `kotlin-metadata-jvm-2.4.0-sources.jar` (no such annotation class defined there) and then the real `kotlin-stdlib-2.4.0.jar` (`kotlin/ExperimentalContextParameters.class` present).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Removed two "unnecessary non-null assertion" compiler warnings**
- **Found during:** Task 1
- **Issue:** `kmClass!!` inside `classifierRef`'s `valueClassUnderlying`/`valueClassHasExtraSupertype` computation triggered a real Kotlin K2 compiler warning ("Unnecessary non-null assertion (!!) on a non-null receiver") — K2's flow analysis already smart-casts `kmClass` to non-null within the `if (isValueClass)` branch (derived from `kmClass?.isValue == true`), making the `!!` both redundant and a code-smell.
- **Fix:** Removed both `!!` occurrences; the compiler accepts `kmClass` directly in that branch.
- **Files modified:** `MetadataTypeMapper.kt`
- **Verification:** `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.MetadataTypeMappingTest"` compiles with zero warnings, 6/6 green.
- **Committed in:** `a648500` (Task 1 commit)

**2. [Rule 3 - Blocking issue] `ExperimentalContextParameters` import path corrected**
- **Found during:** Task 2
- **Issue:** The plan's own text did not specify the exact import path for the opt-in annotation `KmFunction.contextParameters`/`KmProperty.contextParameters` require. A first attempt assuming a `kotlin.metadata`-scoped annotation failed to resolve.
- **Fix:** Located the real annotation (`kotlin.ExperimentalContextParameters`) by inspecting both the `kotlin-metadata-jvm-2.4.0-sources.jar` (no such class there) and `kotlin-stdlib-2.4.0.jar` (found it), then used it via `@OptIn(ExperimentalContextParameters::class)` at each `contextParameters`-reading function (no explicit import needed — `kotlin.*` is auto-imported in every Kotlin file).
- **Files modified:** `MetadataMemberExtractor.kt`, `MetadataMemberExtractionTest.kt`
- **Verification:** `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.MetadataMemberExtractionTest"` compiles and passes (6/6).
- **Committed in:** `114edb7` (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (1 Rule 1 compiler-warning cleanup, 1 Rule 3 API-surface discovery); neither changed the plan's intended behavior — both were required to make the plan's own literal design compile cleanly against the real, measured `kotlin-metadata-jvm` 2.4.0 API surface.
**Impact on plan:** No scope creep. The `contextReceiverTypes` fallback decision (see "Decisions Made" above) is a documented, measured adaptation of the plan's own "read both" suggestion to what the pinned library version actually supports — not a deviation from a concrete instruction, since the plan itself flagged this as forward-compat robustness rather than something Phase 20's fixtures require.

## Issues Encountered
None beyond the two deviations above.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `MetadataTypeMapperImpl` and `MetadataMemberExtractor` are both in place and proven against the real core fixture jar — plan 20-04 (the class and module extractors, per this plan's own objective: "Plan 20-04's class and module extractors are pure composition on top of these two files") can now compose `KClassDecl`/`KFileDecl`/`KModule` directly on top of a leaf-level mapper that already resolves numeric type-parameter ids, both variance directions, nested-class names, visibility, and IR-parity function/property eligibility.
- One measured, documented gap carried forward for 20-04's awareness (not a blocker, not new — inherited from `kotlin-metadata-jvm`'s own `ClassName` convention): a metadata `ClassName` for a nested class is dot-nested (`"Widget.Companion"`), while the ACTUAL `.class` file / ASM internal name uses `$` (`"Widget$Companion"`, confirmed by `CoreFixtureHygieneTest`) — so `ClasspathIndex.resolve(...)` on a dot-nested classifier NAME (as opposed to a `.class` file's own self-reported ASM name) will not find a match today. This never breaks `MetadataTypeMapperImpl` itself (an unresolved classifier already degrades safely to a diagnostic-bearing, name-only `KTypeRef`, exercised directly by this plan's own nested-class test), but plan 20-04's class/module composition layer should be aware of it if it ever needs to RESOLVE a nested-class type reference (as opposed to just naming it).
- No blockers identified. `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'` and `.planning/REQUIREMENTS.md` are both confirmed empty — zero production code outside `kettle-metadata-frontend` touched, and no requirement IDs ticked (matches this plan's own `requirements: []` frontmatter; EXTRACT-01 stays Pending until this phase's closing plan).

---
*Phase: 20-core-v1-0-surface-parity-from-a-plain-jar*
*Completed: 2026-09-04*

## Self-Check: PASSED

All 4 created source/test files plus this SUMMARY.md confirmed present on disk. Both task commit hashes
(`a648500`, `114edb7`) confirmed present in `git log --oneline --all`.
