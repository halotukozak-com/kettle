---
phase: 20-core-v1-0-surface-parity-from-a-plain-jar
plan: 04
subsystem: metadata-extraction
tags: [kotlin-metadata-jvm, kettle-metadata-frontend, class-extraction, module-extraction, multifile-facade, ir-parity]

# Dependency graph
requires:
  - phase: 20-core-v1-0-surface-parity-from-a-plain-jar
    provides: "20-02's ClasspathIndex/ResolvedClassifier classifier resolver, AsmClassFacts, and MetadataReader; 20-03's MetadataTypeMapper/TypeParameterScope and MetadataMemberExtractor"
provides:
  - "MetadataClassExtractor — KmClass -> KClassDecl, a literal structural mirror of IrModuleExtractor.extractClass: out-of-scope guard, class-vs-interface supertype partition, the MEASURED kotlin.Any implicit-superclass rule, primary/secondary constructors, companion/nested recursion with the real $-joined ASM owner name"
  - "MetadataModuleExtractor — the front-end's PUBLIC ENTRY POINT: jar/exploded-dir -> KModule + diagnostics, implementing the LOCKED four-step extraction order (enumerate+bucket, resolver-already-built, map, merge)"
  - "ClassName.toAsmInternalName() — the dot-vs-$ nested-class-name translation this plan's composition layer owns, applied at every ClasspathIndex.resolve call site in MetadataClassExtractor.kt"
affects: [20-05, 20-06, 20-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "literal structural mirror of IrModuleExtractor.extractClass/extractFile: same partition-then-filter-Any supertype rule, same $-joined nested/companion owner-name recursion, same facade-vs-part member ownership distinction"
    - "kotlin/Any recognized by NAME alone (never resolved through ClasspathIndex) so the implicit-superclass rule fires correctly even when kotlin-stdlib is not indexed"
    - "hasNonAnySupertype computed from the RAW (pre-resolution) supertypes list, decoupled from resolution success, so an unresolved-but-textually-present supertype cannot spuriously resurrect the kotlin.Any placeholder"
    - "one MetadataReader.read per enumerated .class entry, bucketed by its own KotlinClassMetadata subtype in a single when (Class/FileFacade/MultiFileClassPart/MultiFileClassFacade/SyntheticClass/Unknown/null), never a second raw ASM parse of the same bytes"
    - "ClassName.toAsmInternalName() (replace('.', '$')) — the composition layer's own fix for the dot-vs-$ nested-class-name mismatch 20-03-SUMMARY.md carried forward, applied at every classifier-name resolve call in MetadataClassExtractor.kt (supertypes, sealed subclasses); nested-class recursion itself needs no translation since KmClass.nestedClasses already gives plain relative simple names"

key-files:
  created:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataModuleExtractionTest.kt
  modified: []

key-decisions:
  - "Resolved the dot-vs-$ nested-class-name mismatch (20-03-SUMMARY.md's carried-forward gap) entirely within this plan's own two files, per its explicit brief: a private ClassName.toAsmInternalName() extension normalizes any classifier ClassName (package segment is always slash-separated and never contains a literal '.', so replacing every '.' with '$' is lossless) before every ClasspathIndex.resolve call in MetadataClassExtractor.kt (the supertype partition and sealed-subclass resolution). Nested-class recursion itself needs no translation at all: KmClass.nestedClasses already returns plain relative simple names (e.g. \"Companion\", never \"Widget.Companion\"), so joining one onto the CURRENT class's own already-$-joined classFile.internalName is correct as-is — this is exactly why FIDELITY-09's companion-owner-name test (Widget.Companion's create carrying jvmOwnerInternalName == \"kettle/core/Widget$Companion\") passed on the first run with no special-casing. MetadataTypeMapper.kt (20-03, frozen, not in this plan's file list) still resolves a classifier's raw dot-joined name directly and was deliberately left untouched — Phase 20's fixture set has no nested-class-shaped SUPERTYPE or sealed-subclass reference to exercise that residual gap end-to-end, so fixing MetadataTypeMapper.classifierRef itself is documented as a carried-forward Phase 21 task (the phase that adds the sealed-hierarchy construct) rather than spec-creeping into this plan's two files."
  - "hasNonAnySupertype is computed from the RAW kmClass.supertypes list (checking classifier names directly), decoupled from whether each supertype actually resolved — an unresolved-but-textually-present supertype (test 7's isolated Greeter-missing scenario) must not cause kotlin.Any to be spuriously treated as the sole/only supertype and resurrected as superClass. This is a refinement beyond the plan's literal wording (which spoke of 'when any other supertype is present' without addressing the unresolved case explicitly) but is the only interpretation consistent with 'never guessed' for a dropped entry."
  - "MetadataModuleExtractor sets each top-level function/property's jvmOwnerInternalName directly at the point of extraction (the FileFacade/MultiFileClassPart's own already-known facade name), rather than deferring to a batch .copy(...) pass at the end the way IrModuleExtractor.extractFile does — because metadata reconstructs a KFileDecl piecemeal across possibly-several independently-read .class entries that already know their own facade name individually, unlike IR's single whole-IrFile walk which only learns the facade name once, after enumerating all its declarations. Functionally equivalent; documented as an intentional per-entry adaptation, not a deviation."

requirements-completed: []  # EXTRACT-01 stays Pending — this is the closing plan for extraction logic, but requirement-tick bookkeeping across this phase's remaining plans (20-05 differential test, 20-06 rung-3 proof, 20-07 close) is deferred to the phase-closing plan per this phase's own established per-plan discipline (20-01/02/03 all carried requirements: [])

# Metrics
duration: ~75min
completed: 2026-09-04
---

# Phase 20 Plan 04: Metadata Class/Module Composition — MetadataClassExtractor + MetadataModuleExtractor Summary

**The front-end's public entry point: `MetadataModuleExtractor.extractFrom(jarOrDir)` composes `MetadataClassExtractor`'s `KmClass -> KClassDecl` mapping (supertype partition, kotlin.Any rule, companion/nested recursion) with the LOCKED four-step enumerate-bucket-map-merge order to turn a plain, un-Kettle'd Kotlin jar into a complete `KModule` — 15/15 new tests green against the real Phase-20 core fixture jar, including exploded-directory parity and two negative controls (unresolved supertype, stripped `@Metadata`) that degrade to a located diagnostic rather than a crash.**

## Performance

- **Duration:** ~75 min
- **Started:** 2026-09-04T15:58:00Z (approx, continuing from 20-03's completion)
- **Completed:** 2026-09-04T17:13:34Z
- **Tasks:** 2/2 completed
- **Files modified:** 4 (4 created, 0 modified)

## Accomplishments
- `MetadataClassExtractor.extractClass` maps a `KmClass` onto `KClassDecl` as a literal structural mirror of `IrModuleExtractor.extractClass`: the out-of-scope guard (`ANNOTATION_CLASS`/`ENUM_ENTRY`/value class) fires first; the supertype partition resolves each classifier through `ClasspathIndex` to answer class-vs-interface, recognizes `kotlin/Any` by NAME alone (so the rule fires correctly even without `kotlin-stdlib` indexed), and applies the MEASURED rule verbatim — `kotlin.Any` is dropped the instant any OTHER supertype (even interface-only) is textually present in metadata, and survives as `superClass` only when it is the sole entry; primary/secondary constructors, `isData`/`isSealed`/`isAbstract`/visibility all map directly; companion and nested classes recurse with the real `$`-joined ASM owner name (FIDELITY-09) — proven against the real fixture: `Point` (`superClass=kotlin.Any`, ctor params `x`/`y`), `Greeter` (`INTERFACE`, `superClass=null`, abstract), `EnglishGreeter` (`superInterfaces=[Greeter]`, implicit Any correctly dropped), `Widget.Companion` reachable only through `nested` with `create.jvmOwnerInternalName == "kettle/core/Widget$Companion"`, `Registry` (`OBJECT`), `Crate<out T>`/`Sink<in T>` (both variance directions verbatim), and an isolated unresolved-`Greeter` negative control (no crash, conservative `superInterfaces`, exactly one located diagnostic naming `kettle/core/Greeter`).
- **The dot-vs-`$` nested-class-name seam 20-03-SUMMARY.md carried forward is resolved at this composition layer**, exactly as the plan instructed: a private `ClassName.toAsmInternalName()` (`replace('.', '$')`, lossless for any `ClassName` since the package segment never itself contains a literal `.`) is applied before every `ClasspathIndex.resolve` call this file makes against a metadata-sourced classifier name (the supertype partition, sealed-subclass resolution). Nested-class recursion itself needed no translation at all — `KmClass.nestedClasses` already returns plain relative simple names (`"Companion"`), so joining one onto the CURRENT class's own already-`$`-joined `classFile.internalName` was correct from the start, which is exactly why the `Widget.Companion` owner-name test passed on the first run.
- `MetadataModuleExtractor.extract`/`extractFrom` — the front-end's public entry point — implements the LOCKED four-step extraction order (`19-SPIKE-VERDICT.md` §8) literally: enumerate every `.class` entry under the target root and read each ONCE through `MetadataReader.read` (the same read gives both the ASM `ClassNode` and the `KotlinClassMetadata`); the resolver (`index`) is reused, never rebuilt; each bucket (`Class`/`FileFacade`/`MultiFileClassPart`/`MultiFileClassFacade`/`SyntheticClass`/`Unknown`/`null`) is mapped in one `when`; same-file groups are merged into `KFileDecl`, applying its own contract (`jvmFacadeInternalName = ""` when there are no top-level functions/properties) and sorted by `(packageName, fileName)` for determinism. A nested class (including a companion) is explicitly skipped at the top level via `AsmClassFacts.nestingOf` so it is never double-surfaced; a `MultiFileClassPart`'s members carry the FACADE's internal name (`metadata.facadeClassName`), never the part's own, matching Audit 1's facade-vs-part distinction.
- Proven against the real fixture: `extractFrom(coreFixtureJar, [kotlinStdlibJar])` returns exactly the five expected `KFileDecl`s (`Shapes.kt`/`Variance.kt`/`Registry.kt`/`UtilsA.kt`/`UtilsB.kt`), `Shapes.kt` groups `Greeter`/`Point`/`EnglishGreeter` from three separately-read `.class` entries sharing one `SourceFile`, `Widget.Companion` never appears as a top-level entry, `UtilsA.kt`/`UtilsB.kt` both carry `jvmFacadeInternalName == "kettle/core/Utils"` with every member's `jvmOwnerInternalName` pointing at the FACADE (never the `Utils__UtilsAKt`/`Utils__UtilsBKt` part classes), the three non-facade files all have an empty `jvmFacadeInternalName`, two `extract` calls on the same jar produce `==`-equal `KModule`s, an exploded directory (the jar unzipped to a `@TempDir`) produces a `KModule` structurally `==` to the jar-sourced one, and a `@Metadata`-stripped copy of `Point.class` yields a located diagnostic naming `kettle/core/Point` while `Shapes.kt`'s OTHER two classes and every other file still extract normally.
- All 15 new tests green on the first full run per task (`MetadataClassExtractionTest` 7, `MetadataModuleExtractionTest` 8); `checkFrontendPurity`/`checkModelPurity` stayed green after every task; the Phase-19 permanent ground-truth tests (`MetadataVersionGroundTruthTest`, `MetadataSurfaceProbeTest`) re-run `--rerun` clean.

## Task Commits

Each task was committed atomically:

1. **Task 1: MetadataClassExtractor — KmClass -> KClassDecl** - `ea0c607` (feat)
2. **Task 2: MetadataModuleExtractor — jar/dir enumeration, KFileDecl grouping, multifile facade routing** - `6c84245` (feat)

**Plan metadata:** (this commit) `docs(20-04): complete metadata class/module composition plan`

## Files Created/Modified
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - `MetadataClassExtractor.extractClass` + `ClassName.toAsmInternalName()`
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt` - `MetadataExtractionResult` + `MetadataModuleExtractor` (`extract`/`extractFrom`)
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt` - 7 tests (created in Task 1)
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataModuleExtractionTest.kt` - 8 tests (created in Task 2)

## Decisions Made
- Fixed the dot-vs-`$` nested-class-name mismatch entirely within this plan's own two files rather than touching `MetadataTypeMapper.kt` (20-03, frozen, outside this plan's declared file list) — see `key-decisions` in the frontmatter for the full reasoning, including the one residual, documented, unexercised gap carried forward to Phase 21 (a nested-class-shaped supertype or sealed-subclass reference would still trigger a spurious diagnostic inside `MetadataTypeMapper.classifierRef` even after this file's own resolution succeeds, since that file still resolves the raw dot-joined name; no Phase 20 fixture exercises this path).
- `hasNonAnySupertype` is computed from the metadata-level raw supertypes list (by classifier name), independent of resolution success, so an unresolved-but-textually-present supertype cannot spuriously resurrect `kotlin.Any` as the superclass — a defensible refinement of the plan's "whenever any other supertype is present" wording for the one edge case (test 7) the plan itself left unspecified (it asserts `superInterfaces` conservatism and diagnostic count, not `superClass`).
- `MetadataModuleExtractor` sets `jvmOwnerInternalName` directly at the point of per-entry extraction (each `FileFacade`/`MultiFileClassPart` already knows its own facade name when read) instead of IR's deferred batch `.copy(...)` pass — functionally equivalent, adapted to metadata's piecemeal (multi-entry) file reconstruction versus IR's single whole-file walk.

## Deviations from Plan

None beyond the two documented adaptations above (both recorded under "Decisions Made" since neither required a Rule 1-4 auto-fix — they are design choices made while implementing the plan's own explicitly-flagged open questions, not corrections of a bug/blocker/missing-feature). No architectural changes, no Rule 4 checkpoints triggered.

## Issues Encountered
- A `sortedBy { it.packageName to it.fileName }` in the determinism test failed to compile (`Pair` is not `Comparable`) — replaced with `sortedWith(compareBy({...}, {...}))`, a trivial test-only fix caught immediately by `compileTestKotlin`, not a Rule 1-4 deviation against production code.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `MetadataClassExtractor` and `MetadataModuleExtractor` complete this phase's extraction logic: `MetadataModuleExtractor.extractFrom(coreFixtureJar, [kotlinStdlibJar])` now returns a complete, deterministic `KModule` from a plain, un-Kettle'd jar, ready for 20-05's differential test (comparing this `KModule` against the same fixture compiled through the existing IR-plugin path) and 20-06's rung-3 proof.
- The dot-vs-`$` nested-class-name gap is now DOCUMENTED and PARTIALLY closed (this composition layer's own call sites) rather than merely noted — the one residual gap (inside `MetadataTypeMapper.classifierRef`, unexercised by any Phase 20 fixture) is explicitly named for Phase 21, which is the first phase with a fixture (the sealed-hierarchy construct) that could actually exercise a nested-class-shaped classifier reference end-to-end.
- No blockers identified. `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'` and `.planning/REQUIREMENTS.md` are both confirmed empty — zero production code changed outside `kettle-metadata-frontend`, and no requirement IDs ticked (matches this plan's own `requirements: []` frontmatter; EXTRACT-01 stays Pending).

---
*Phase: 20-core-v1-0-surface-parity-from-a-plain-jar*
*Completed: 2026-09-04*

## Self-Check: PASSED

All 4 created source/test files plus this SUMMARY.md confirmed present on disk. Both task commit hashes
(`ea0c607`, `6c84245`) confirmed present in `git log --oneline --all`.
