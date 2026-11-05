# Requirements: Kettle v2.10 — Production-Readiness / Idiomatic-Kotlin Refactor Audit

**Defined:** 2026-11-04
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` resolves and
typechecks it directly from Kettle-generated TASTY, with no Java-interop fallback needed. This milestone is
a pure code-quality pass — no new Kotlin construct support, no new tested version, no new engine behavior.
Every requirement below is a structural/readability refactor that must leave the existing test suite's
observable results byte-identical (same pass/fail/skip counts, same diagnostics), proven via a before/after
test re-run, not just a successful compile.

Scope confirmed by the user 2026-11-03 (mid v2.9 kickoff): plain idiomatic Kotlin over clever/convoluted
constructs, smaller functions/files, less duplication, less comment volume (state the why only), semantic
extension helpers in place of raw string/structural checks. Explicitly its own milestone, not folded into
v2.9. Seeded by a fresh, read-only Pass-1 cleanup audit (`.planning/research/v2.10-cleanup-audit.md`,
2026-11-04) — the prior 2026-10-27 audit's two headline findings were independently confirmed already
resolved by separate work landed between v2.8 and v2.9, so this milestone does not reuse that stale list.

## v1 Requirements

### Function/File Decomposition

- [x] **REFACTOR-01**: `KFunctionDecl.toScala3` (`kettle-mapper/.../FunctionMapping.kt`, ~510 lines) is split
  into named helper functions by cohesive group (refusal gates, signature erasure, direct-result-bridge
  detection, compounding-shape refusals, primary DefDef construction, default-overload synthesis, operator-
  alias synthesis, JvmName-alias synthesis), with zero behavior change.
- [x] **REFACTOR-02**: `KClassDecl.mapClassDef` (`kettle-mapper/.../ClassDefMapping.kt`, ~250 lines) is split
  into named helper functions (value-class shape validation, parent/interface mapping, ctor-param erasure,
  ctor-default-overload synthesis, secondary-constructor diagnostics, sealed-annotation computation), with
  zero behavior change.
- [x] **REFACTOR-03**: `KClassDecl.mapTopLevelClass`'s `CLASS, INTERFACE` branch (~150 lines, one `when`
  branch) is split into named helper functions (emittable-nested-declaration filtering, sealed-child-object
  routing, companion-object assembly), with zero behavior change.
- [x] **REFACTOR-04**: `Scala3ObjectDef.moduleClass`'s two near-parallel paired-vs-standalone nested-object
  blocks are unified into one private helper, with zero behavior change.
- [x] **REFACTOR-05**: `extractClass` in the IR front end (`kettle-compiler-plugin/.../IrModuleExtractor.kt`,
  ~189 lines) is split into named helper functions (ctor-param + outer-param-folding extraction, secondary-
  constructor extraction, JVM-internal-name computation), with zero behavior change.
- [x] **REFACTOR-06**: `extractClass` in the metadata front end
  (`kettle-metadata-frontend/.../MetadataClassExtractor.kt`, ~328 lines) is split into named helper functions
  mirroring REFACTOR-05's decomposition shape, with zero behavior change.
- [x] **REFACTOR-07**: `resolveNameCollision` (`kettle-mapper/.../ModuleMapping.kt`, ~130 lines) is split
  into named helper functions for its five independent passes (value-vs-value refusal, erasure-clash
  filtering, ownership backfill, method migration, value migration), with zero behavior change.
- [x] **REFACTOR-08**: `ClassDefMapping.kt` (1027 lines, the largest main-source file outside `pickle/`) is
  split into `ClassDefMapping.kt` (plain/data/value class mapping), `CompanionSynthesis.kt` (companion/Mirror
  synthesis, depends on DEDUP-03/DEDUP-04 landing first), and `NestedClassRouting.kt` (nested-class routing),
  each under ~350 lines.

### Duplication Elimination

- [x] **DEDUP-01**: `outerParamName`/`OUTER_BASE_NAME` (independently reimplemented in
  `kettle-compiler-plugin` and `kettle-metadata-frontend`, self-acknowledged as a mirror in-repo) is unified
  into one shared constant + helper function in `kettle-util`, used by both front ends.
- [x] **DEDUP-02**: `splitClassName` (duplicated within `kettle-metadata-frontend` across
  `MetadataClassExtractor.kt` and `MetadataTypeMapperImpl.kt`) is merged into one function in one file,
  called from both sites.
- [x] **DEDUP-03**: The ~14-line "Mirror surface synthesis" block duplicated between `mapDataClassCompanion`
  and `nestedCaseCompanion` is extracted into one shared helper function.
- [x] **DEDUP-04**: The collision-merge-into-existing-companion pattern duplicated between
  `mapDataClassCompanion` and `mapValueClassCompanion` is extracted into one shared helper function.
- [x] **DEDUP-05**: The `derive(tmp)`/`deriveRecording(tmp, baseName)` test-harness pattern, independently
  redefined in ~30 `kettle-testkit`/other-module test files, is replaced by one shared, parameterized
  `kettle-testkit` helper, with zero change to any test's observable assertions. (Scope note: satisfied as
  the 6 `deriveRecording` evidence-wrapper sites unified into one helper; the 30 `derive(tmp)` data
  one-liners are left untouched by design -- see 114-03/114-04 SUMMARY for the explicit scope decision.)

### Semantic Helpers

- [x] **HELPER-01**: A `Scala3TypeRef.isScalaArray` extension replaces 3 independently-derived raw
  `packageName`/`simpleName` structural checks for "is this a `scala.Array[_]` type" (`Scala3TreePickler.kt`,
  `FunctionMapping.kt`, `JvmErasure.kt`), closing `JvmErasure.kt:103`'s latent gap (missing the
  `packageName == Name("scala")` check) as a side effect, with zero behavior change outside that closed gap.
- [x] **HELPER-02**: Named ASM access-flag extension predicates (e.g. `MethodNode.isStatic`,
  `ClassNode.isInterfaceFlag`, `ClassNode.isAnnotationClass`) replace 6 raw `(x.access and Opcodes.ACC_Y)
  ==/!= 0` bit-tests across `kettle-metadata-frontend`, with zero behavior change.
- [x] **HELPER-03**: A named compound access-flag predicate (e.g. `MethodNode.isInstanceVisible`) replaces
  `InheritedPropertyNames.kt:137`'s raw `(access and (ACC_STATIC or ACC_PRIVATE)) == 0` bit-mask, with zero
  behavior change.

### Comment Cleanup

- [x] **COMMENT-01**: The 10 named refactor-history-narrative and version/milestone-citation comments
  identified in the cleanup audit (`FunctionMapping.kt`, `ClassDefMapping.kt`, `KotlinJarClassifier.kt`,
  `UnsupportedFeature.kt`, `Scala3TypeMapping.kt`, `KotlinDecls.kt`) are rewritten to state only the current,
  present-tense rule — no "used to", "before this fix", "was removed once", or bare version-label strings.
- [x] **COMMENT-02**: `Scala3Tree.kt`'s per-field KDoc on `Scala3DefDef`/`Scala3ObjectDef` is trimmed to state
  each field's own meaning once, with a single pointer to `Scala3TreePickler`'s own KDoc for the mechanism
  "why" — no field-level mechanism re-derivation, no verbatim-repeated boilerplate across sibling fields.
- [x] **COMMENT-03**: `Scala3TreePickler.kt`'s repeated per-call-site `*GroundTruthTest`/`*AcceptanceTest`
  citation trailers are consolidated to state the proof pointer once (in the file's own class KDoc or a
  short glossary comment), not repeated at every individual call site.

## v2 Requirements

Deferred to a future release. Tracked but not in this milestone's roadmap.

### Follow-up cleanup (lower-leverage items noted but not required this milestone)

- **CLEANUP-01**: The `fixture(`/`consumerResult(`/`compileConsumer(`/`writeUnits(` helper-name repetition
  across `kettle-testkit`'s test directory (flagged by the audit as likely the same copy-paste pattern as
  DEDUP-05, but not individually diff-verified) — re-measure once DEDUP-05 lands and its shared-helper shape
  is established, since the same helper may cover both.
- **CLEANUP-02**: `kettle-metadata-frontend/.../MetadataMemberExtractor.kt:116-117`'s verbatim third-party
  KDoc block-quote — compress to one clause. Too small/low-impact to warrant its own phase; fold into
  whichever phase happens to touch that file for another reason, or a future comment-sweep milestone.

### Future-milestone candidates (explicitly NOT this milestone's scope)

- **PARITY-CANDIDATES**: All of the post-v2.8 repo audit's Pass 2 (bugs) and Pass 3 (parity ideas) findings
  remain open, unrelated to this milestone, and are NOT re-listed here — this milestone is code-quality only.
  See `.planning/research/post-v2.8-repo-audit.md` for that list when scoping a future fidelity milestone.
- **ASM-MIGRATION-FOLLOWUP**: Once the concurrent peer session's `kettle-tasty-emitter/.../emitter/
  {classfile,asm}/` migration lands and is committed, that directory (29+8 files, ~9000 lines — the single
  largest cluster in the repo) needs its own cleanup/refactor audit pass, deliberately excluded from this
  milestone's scope.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/` and `.../emitter/asm/` | A concurrent peer session is actively mid-migration there (hand-rolled ASM wrapper → real ASM library), uncommitted at this milestone's kickoff. Touching it risks silently discarding or conflicting with that work. |
| `kettle-sbt-plugin`, `kettle-mill-plugin`, `kettle-coroutines-runtime` | Contain zero Kotlin source (pure Scala / Scala-only tests) — out of scope for a "plain idiomatic Kotlin" milestone. A Scala-idiom equivalent pass would need separate criteria and is not requested. |
| Any bug fix, new Kotlin construct, or new tested version | This milestone is code-quality only, per the user's own explicit framing ("zrefaktorowac kod" — refactor the code, not fix or extend it). Pass 2/Pass 3 audit findings (bugs, parity ideas) are tracked separately, not folded in here. |
| `CLEANUP-01`'s broader `kettle-testkit` helper-name sweep | Flagged but not individually diff-verified by the seeding audit — re-measure after DEDUP-05 rather than acting on an unverified pattern match. |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| REFACTOR-01 | Phase 115 | Complete |
| REFACTOR-02 | Phase 116 | Complete |
| REFACTOR-03 | Phase 116 | Complete |
| REFACTOR-04 | Phase 119 | Complete |
| REFACTOR-05 | Phase 119 | Complete |
| REFACTOR-06 | Phase 119 | Complete |
| REFACTOR-07 | Phase 117 | Complete |
| REFACTOR-08 | Phase 118 | Complete |
| DEDUP-01 | Phase 114 | Complete |
| DEDUP-02 | Phase 114 | Complete |
| DEDUP-03 | Phase 116 | Complete |
| DEDUP-04 | Phase 116 | Complete |
| DEDUP-05 | Phase 114 | Complete |
| HELPER-01 | Phase 120 | Complete |
| HELPER-02 | Phase 120 | Complete |
| HELPER-03 | Phase 120 | Complete |
| COMMENT-01 | Phase 121 | Complete |
| COMMENT-02 | Phase 121 | Complete |
| COMMENT-03 | Phase 121 | Complete |

**Coverage:**
- v1 requirements: 19 total
- Mapped to phases: 19 (roadmap created 2026-11-04, Phases 114-122)
- Unmapped: 0

---
*Requirements defined: 2026-11-04*
*Last updated: 2026-11-04 after roadmap creation (Phases 114-122) — 19/19 requirements mapped, zero orphans, zero duplicates*
