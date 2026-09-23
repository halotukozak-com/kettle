# Phase 43: Feature Parity Tables (Grounded Audit) - Research

**Researched:** 2026-09-17
**Domain:** Internal documentation grounding — cross-referencing an 836-line internal planning tracker and
dozens of archived milestone artifacts against a new reader-facing table in `docs/FEATURE_PARITY.md`
**Confidence:** HIGH (all citations below were located directly on disk during this research, not recalled
from training data)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Table structure & grouping**
- Group both new tables' rows by construct category, mirroring `.planning/FEATURE-PARITY.md`'s own internal
  structure (Core Shapes, Extended Fidelity, JVM Interop Pain Points, Context Parameters & Mirror Support,
  Out of Scope, Consumer-Side) — not by milestone number and not a flat alphabetical list.
- Add the two new tables as new sections within the existing `docs/FEATURE_PARITY.md`, alongside (not
  replacing) its current "Delivery mechanisms — status table" section. No wholesale restructure of the file,
  no separate new doc.
- One row per construct — matches DOCS-04/05's literal "every...construct" wording. Do not merge related
  constructs into broader combined rows.

**Deferred vs. out-of-scope distinction**
- Within the single "Unsupported" table, use two visually distinct sub-buckets — "Deferred (v2)" and
  "Out-of-scope (permanent)" — rather than two separate tables or a flat undifferentiated list.
- Each row's citation is the real source: a PROJECT.md v2-deferral entry for "Deferred (v2)" rows, or the
  internal tracker's own "Out of Scope" section (`.planning/FEATURE-PARITY.md:223`) for "Out-of-scope"
  rows. The sub-bucket label itself carries no additional rationale prose beyond that citation.

**Style & scope boundary**
- Plain factual statements only — no phase-number citations, no `.planning/...` process-flavor language in
  the reader-facing row text, carrying forward Phase 42's established convention
  (`feedback_kettle_code_style_preferences`). Real evidence file PATHS are NOT process-flavor — SC1/SC2
  explicitly require them as the grounding artifact itself, so paths like
  `.planning/phases/25-shared-consumer-support-extraction/25-GATE-EVIDENCE.md` belong in the Evidence
  column, they just shouldn't be narrated with "measured in Phase 25" prose alongside them.
- One-sentence mechanism per supported construct, matching SC1's literal wording — no deeper per-feature
  mechanism paragraphs. This phase stays a grounded-audit/table-construction task; the fuller "how it was
  achieved" mechanism writeups stay reserved for the future full-docs milestone
  (`project_kettle_full_docs_request`), exactly as Phase 42 already established for ARCHITECTURE.md/USAGE.md/
  MODULES.md.

### Claude's Discretion
- Exact column set beyond Construct/Mechanism-or-Reason/Evidence (e.g. whether to add a "Since" version
  column).
- Exact category ordering and heading names, as long as they map recognizably to
  `.planning/FEATURE-PARITY.md`'s own section structure.
- How to handle a construct that shipped in one milestone and was then deepened/extended in a later one
  (e.g. default arguments: partial in v1.0, full in v1.1) — single row citing the fullest evidence, or
  noting the progression — left to planning/implementation judgment as long as the final state is accurately
  represented.

### Deferred Ideas (OUT OF SCOPE)
- Per-feature "how it was achieved" mechanism deep-dives beyond one sentence — reserved for the future
  full-docs milestone (`project_kettle_full_docs_request`).
- Any restructuring of `docs/FEATURE_PARITY.md`'s existing delivery-mechanism table — out of this phase's
  scope, stays as-is.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| DOCS-04 | A reader can see, at a glance, every supported Kotlin construct and the one-sentence mechanism behind it, via a table in `docs/FEATURE_PARITY.md` | The "Supported Construct Inventory" below (§2) is the complete row-by-row source list: every construct, its shipped mechanism (already one-sentence-able from the source cited), and a real, located Evidence-column citation (GATE-EVIDENCE.md path where one exists, otherwise a real acceptance-test source-file path — never a bare requirement ID) |
| DOCS-05 | A reader can see, at a glance, every unsupported/deferred/out-of-scope Kotlin construct and the one-sentence reason why, via a table in `docs/FEATURE_PARITY.md` | The "Unsupported / Deferred / Out-of-Scope Inventory" below (§3) is the complete row-by-row source list, split into the two locked sub-buckets, each row citing either a PROJECT.md `### Deferred to v2` line, `.planning/FEATURE-PARITY.md`'s `## Out of Scope` table (line 223), or a real diagnostic constant from `UnsupportedFeature.kt` |
</phase_requirements>

## Summary

This phase is pure grounding legwork, not new engineering — the planner's job is to turn the inventory below
into markdown table rows inside `docs/FEATURE_PARITY.md`, in the two locked sub-structures (Supported;
Unsupported split into Deferred (v2) / Out-of-scope). The single biggest finding of this research is that
`.planning/FEATURE-PARITY.md`'s own dated-footer per-construct tracking **stops at Phase 18 (v1.1 milestone
close, 2026-09-04)** — its "Core Shapes"/"Extended Fidelity"/"JVM Interop Pain Points"/"Context Parameters &
Mirror Support" tables only ever describe v1.0/v1.1 constructs. v1.2's constructs get one compact section
("Consumer-Side (v1.2)", line 761) but v1.3 (delivery breadth), v1.4 (data object, multi-file merge,
byte-array/abstract fidelity, corrupted-classfile fix, A1 tag-confusion fix), and v1.5 (companion surface,
default-parameter bridge, vararg, lens/f-bound fixes, query-facade fix) have **no per-construct rows in the
internal tracker at all** — those milestones' own `PROJECT.md` "Validated" bullets (§350-513) and their
per-phase `*-GATE-EVIDENCE.md` files are the only grounding source for them.

A second load-bearing finding: `*-GATE-EVIDENCE.md` as a naming convention **did not exist before Phase 16**
(v1.1). Phases 1-15 (all of v1.0, plus v1.1 Phases 11-15) have no such file — their only artifacts are
per-plan `NN-SUMMARY.md` files, a milestone-level `vX.Y-MILESTONE-AUDIT.md`, and occasional named verdict
files (`11-ROW-27-VERDICT.md`, `13-INNER-VERDICT.md`, `14-DEFARG-VERDICT.md`, `15-ANDTYPE-VERDICT.md`). For
every Core-Shapes/early-Extended-Fidelity construct, the correct SC1-satisfying citation is therefore a real,
located **acceptance-test source file** (e.g. `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/
DataClassAcceptanceTest.kt`), which this research confirmed exists on disk for every such row — not a bare
requirement ID, and not (by itself) a milestone audit file, though the audit file is a valid secondary
citation.

**Primary recommendation:** for every "Supported" row, cite the real `*-GATE-EVIDENCE.md` file when the
construct's owning phase is 16 or later (v1.1 Phase 16 onward through v1.5 Phase 41); for constructs whose
owning phase is 1-15, cite the real acceptance-test source file already named inside
`.planning/FEATURE-PARITY.md`'s own row (these test classes exist on disk, confirmed below). For every
"Unsupported" row, cite `UnsupportedFeature.kt`'s real diagnostic constant (Out-of-scope / representability
gaps) or the exact `PROJECT.md` "Deferred to v2" bullet (v2-deferred items) — never a paraphrase.

---

## 1. Source Map (what exists, where)

### 1.1 The internal tracker's real structure (`.planning/FEATURE-PARITY.md`, 836 lines)

| Line range | Section | Constructs covered | Latest milestone covered |
|---|---|---|---|
| 18-38 | `## Core Shapes` | class/interface+inheritance, generics variance, top-level fn/props, object/companion, data class, enum class, sealed class/interface, extension functions, method bodies, `when`-over-sealed | v1.0 (Phases 3-7) |
| 41-52 | `## Real-World Validation` | Arrow end-to-end validation, module/companion facade backing, unsupported-construct skip registry, applied generics, nested case classes | v1.0 (Phase 8) |
| 55-62 | `## Build/Toolchain` | configurable Scala/Kotlin versions (now shipped, table still says "Planned" — stale, see §4 below) | v1.0 (Phase 9) — table text is STALE |
| 65-89 | `## Extended Fidelity (v1.x, v2+)` | default/named params, operator overload, nullable types, delegated properties, companion factory, `internal` visibility, reified generics (out of scope), suspend (out of scope), Scala2→TASTY (deferred), `@JvmInline value class`, unsigned primitives, function literals w/ receiver, contracts (out of scope), `@DslMarker` (out of scope), callable refs, functional interfaces, typealias, interface delegation, multiple upper bounds (BOUNDS-01, deferred v2), f-bounds (BOUNDS-02, deferred v2) | v1.1 (Phases 11-17) |
| 92-186 | `## JVM Interop Pain Points` (30-row full list) | **Restates** the Core Shapes/Extended Fidelity constructs from a "raw interop pain" framing, plus rows 24-30 (function-literal DSL ergonomics, reflective callable refs, mutable var properties, generic-constructor inference, typealias, interface delegation, inner classes) | v1.1 (through Phase 13/GENINFER-02) |
| 188-220 | `## Context Parameters & Mirror Support` | context parameters, (unnamed) context receivers (not targeted), `Raise` DSL (deferred v2), data-class Mirror, sealed Mirror, enum Mirror-adjacent scaffolding (partial) | v1.0 (Phase 10) |
| 223-236 | `## Out of Scope (v1, permanent unless noted)` | suspend/coroutines, Kotlin Multiplatform, full Java-interop annotations, context receivers/Raise (now superseded — CTXREC-01 shipped, see note below), HKT emulation, Scala2→TASTY, byte-for-bit `lazy val`, contracts, `@DslMarker` | Static since 2026-08-27; **one row is stale** (context receivers/Raise says "Deferred to Phase 10... not permanently excluded" — Phase 10 shipped CTXREC-01 for context PARAMETERS; `Raise` itself is still tracked deferred as FUTURE-02, so this row needs re-reading carefully, not copied verbatim) |
| 761-836 | `## Consumer-Side (v1.2)` | Requirement-ID-level table (CSPIKE-01, EXTRACT-01..06, DJAR-01..04, DELIVER-01..03, CPARITY-01..06, CVALID-01/02) + a `CPARITY-06 per-construct outcome` table (10 numbered rows: nullable types, class-member operators, delegated/mutable properties, companion factory, default arguments, typealias, interface delegation, inner classes, value-class+unsigned, generic-ctor inference — each re-validated on the plain-published-jar consumer path) | v1.2 (Phases 19-24) |

**Nothing in `.planning/FEATURE-PARITY.md` names v1.3 (Phases 25-29), v1.4 (Phases 30-35), or v1.5 (Phases
36-41) constructs at the per-construct-row level.** Its dated footer entries (lines 239-743) stop at
"Updated: 2026-09-04 — Phase 18 ... closed." `docs/FEATURE_PARITY.md` (the reader-facing doc this phase
edits) DOES already summarize v1.3-v1.5 at the delivery-mechanism level (its existing "Delivery mechanisms"
table + "Known gaps and limitations" section) — that file, not the internal tracker, is the only pre-existing
per-milestone-through-v1.5 grounding for the newer constructs, alongside `PROJECT.md`'s own "Validated" list.

### 1.2 `PROJECT.md`'s "Validated" list (lines 352-513) — the real v1.0-v1.5 grounding backbone

This is a flat, chronological, one-bullet-per-requirement list, each bullet naming the milestone, phase
number, and requirement ID(s). It is the ONLY place in the repo that names v1.3/v1.4/v1.5 requirement IDs
against a real one-line description of what shipped. Combined with the `find`-confirmed `*-GATE-EVIDENCE.md`
inventory (§1.3), every v1.3-v1.5 bullet maps to a real, existing evidence file by phase number.

Key v1.4/v1.5 bullets relevant to new-construct rows (verbatim phase/requirement citations):
- Kotlin `data object` — v1.4 (Phase 31, DATAOBJ-01/02)
- `okhttp3.RequestBody` overloaded `create(...)` cluster + concrete-open-method abstract-flag fix — v1.4
  (Phase 32, BYTEARRAY-01/02, ABSTRACT-01/02)
- JVM multi-file-class merging (`@JvmMultifileClass`/`@JvmName`) — v1.4 (Phase 33, MULTIFILE-01/02)
- "A1" TASTY tag-confusion family fix (`APPLIEDtpt`/162 vs `APPLIEDtype`/161), all 4 real call sites — v1.4
  (Phase 34.1, A1FIX-01/02)
- Scala 3.9.0 LTS matrix bump — v1.4 (Phase 35, SCALA39-01/02)
- Per-unit derivation robustness (one throwing unit isolated as a located skip, not a whole-jar abort) —
  v1.5 (Phase 36, ROBUST-01)
- http4k `Lens` API `owner = null` emission bug fix — v1.5 (Phase 37, LENS-01)
- `FBOUNDED_METHOD_TYPE_PARAMETER` module-facade forwarder erasure mismatch fix — v1.5 (Phase 37, FBOUND-01)
- `@JvmField`-hoisted companion constants + invoke-style/`create(...)` companion factories get real,
  reachable classfile backing — v1.5 (Phase 38, COMPANION-01/02)
- `$default`/`OverloadMarker` default-parameter convention bridge — v1.5 (Phase 39, DEFAULTBRIDGE-01)
- Generic-array `vararg` (`kotlin.Array<T>`) consumable via real `T*` syntax — v1.5 (Phase 40, VARARG-01)
- Module-facade for `object X : SomeGenericSuperclass(...)` carries the real supertype — v1.5 (Phase 40.1,
  QUERYFACADE-01)
- A genuinely corrupted derived classfile root-caused and fixed — v1.4 (Phase 30, CORRUPT-01/02)

### 1.3 Every `*-GATE-EVIDENCE.md` file that exists on disk (confirmed via `find`, current repo state)

Only the canonical `.planning/` paths below are real (a stray duplicate tree exists under
`.claude/worktrees/agent-*/.planning/...` from an unrelated agent worktree — **do not cite that path**, it
is not part of this repository's real history and will not survive worktree cleanup):

| Phase | Evidence file |
|---|---|
| 16 | `.planning/milestones/v1.1-phases/16-generic-constructor-type-inference-f-bounds/16-04-GATE-EVIDENCE.md` |
| 17 | `.planning/milestones/v1.1-phases/17-value-classes-unsigned-primitives/17-04-GATE-EVIDENCE.md` |
| 18 | `.planning/milestones/v1.1-phases/18-milestone-validation/18-03-GATE-EVIDENCE.md` |
| 20 | `.planning/milestones/v1.2-phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-GATE-EVIDENCE.md` |
| 21 | `.planning/milestones/v1.2-phases/21-data-enum-sealed-derived-jar-assembly/21-GATE-EVIDENCE.md` |
| 22 | `.planning/milestones/v1.2-phases/22-extensions-context-params-mirror-version-skew-policy/22-GATE-EVIDENCE.md` |
| 23 | `.planning/milestones/v1.2-phases/23-gradle-artifact-transform-delivery-caching/23-GATE-EVIDENCE.md` |
| 24 | `.planning/milestones/v1.2-phases/24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-GATE-EVIDENCE.md` |
| 25 | `.planning/milestones/v1.3-phases/25-shared-consumer-support-extraction/25-GATE-EVIDENCE.md` |
| 27 | `.planning/milestones/v1.3-phases/27-sbt-delivery/27-GATE-EVIDENCE.md` |
| 28 | `.planning/milestones/v1.3-phases/28-mill-delivery/28-GATE-EVIDENCE.md` |
| 29 | `.planning/milestones/v1.3-phases/29-scala-cli-honest-answer/29-GATE-EVIDENCE.md` |
| 30 | `.planning/milestones/v1.4-phases/30-corrupted-classfile-root-cause-fix/30-GATE-EVIDENCE.md` |
| 31 | `.planning/milestones/v1.4-phases/31-data-object-derivation/31-GATE-EVIDENCE.md` |
| 32 | `.planning/milestones/v1.4-phases/32-requestbody-fidelity-bytearray-abstract/32-GATE-EVIDENCE.md` |
| 33 | `.planning/milestones/v1.4-phases/33-multifile-class-facade-merging/33-GATE-EVIDENCE.md` |
| 34 | `.planning/milestones/v1.4-phases/34-milestone-acceptance/34-GATE-EVIDENCE.md` |
| 34.1 | `.planning/milestones/v1.4-phases/34.1-a1-tag-confusion-family-fix/34.1-GATE-EVIDENCE.md` |
| 35 | `.planning/milestones/v1.4-phases/35-scala-3-9-lts-matrix-bump/35-GATE-EVIDENCE.md` |
| 36 | `.planning/milestones/v1.5-phases/36-per-unit-derivation-robustness/36-GATE-EVIDENCE.md` |
| 37 | `.planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md` |
| 38 | `.planning/milestones/v1.5-phases/38-companion-surface-backing/38-GATE-EVIDENCE.md` |
| 39 | `.planning/milestones/v1.5-phases/39-default-parameter-bridge-exposure/39-GATE-EVIDENCE.md` |
| 40 | `.planning/milestones/v1.5-phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md` |
| 40.1 | `.planning/milestones/v1.5-phases/40.1-query-facade-supertype-fix/40.1-GATE-EVIDENCE.md` |
| 41 | `.planning/milestones/v1.5-phases/41-milestone-acceptance-consumer-showcase-rewrite/41-GATE-EVIDENCE.md` |
| 42 | `.planning/phases/42-core-docs-refresh-architecture-usage-modules/42-GATE-EVIDENCE.md` (docs track, not a construct) |
| 44 | `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/44-GATE-EVIDENCE.md` (test-speed track, not a construct) |

**Phases 1-15 (all of v1.0, plus v1.1 Phases 11-15) have NO `GATE-EVIDENCE.md` file — confirmed by directly
listing each phase directory.** They have only `NN-MM-SUMMARY.md` per-plan files plus these named verdict
files: `11-ROW-27-VERDICT.md`, `13-INNER-VERDICT.md`, `14-DEFARG-VERDICT.md`, `15-ANDTYPE-VERDICT.md`. The
milestone-level `v1.0-MILESTONE-AUDIT.md` and `v1.1-MILESTONE-AUDIT.md` exist and are real, verified evidence
(status: passed, all requirements re-verified with live evidence) but are milestone-wide, not per-construct —
usable as a secondary/backup citation, not the primary one when a more specific acceptance-test file exists.

### 1.4 Real, locatable acceptance-test source files (the SC1 fallback for Phases 1-15 constructs)

Confirmed present on disk (illustrative, not exhaustive — every construct named in `.planning/
FEATURE-PARITY.md`'s Core Shapes / Extended Fidelity tables already names its own real test class in its
own row text, and this research spot-confirmed the test files exist):

`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/`: `DataClassAcceptanceTest.kt`,
`SimpleEnumAcceptanceTest.kt`, `SealedHierarchyAcceptanceTest.kt`, `MultiFileSealedHierarchyAcceptanceTest.kt`,
`NestedSealedHierarchyAcceptanceTest.kt`, `ExtensionAcceptanceTest.kt`, `MethodBodyAcceptanceTest.kt`,
`WhenOverSealedAcceptanceTest.kt`, `TopLevelAndObjectAcceptanceTest.kt`, `InheritanceAndVarianceAcceptanceTest.kt`,
`NamedArgumentAcceptanceTest.kt`, `OperatorOverloadAcceptanceTest.kt`, `NullableTypeAcceptanceTest.kt`,
`DelegatedPropertyAcceptanceTest.kt`, `MutablePropertyAcceptanceTest.kt`, `CompanionFactoryAcceptanceTest.kt`,
`InternalVisibilityAcceptanceTest.kt`, `FunctionLiteralWithReceiverAcceptanceTest.kt`,
`CallableReferenceAcceptanceTest.kt`, `FunInterfaceAcceptanceTest.kt`, `TypeAliasAcceptanceTest.kt`,
`InterfaceDelegationAcceptanceTest.kt`, `InnerClassAcceptanceTest.kt`, `GenericConstructorInferenceAcceptanceTest.kt`,
`ValueClassAcceptanceTest.kt`, `UnsignedPrimitiveAcceptanceTest.kt`, `ReifiedTypeParameterAcceptanceTest.kt`,
`ContextParameterAcceptanceTest.kt`, `MirrorAcceptanceTest.kt`, `FBoundAcceptanceTest.kt`,
`DefaultArgumentAcceptanceTest.kt`, `ConstructorDefaultAcceptanceTest.kt`, `CopyPartialApplicationAcceptanceTest.kt`,
`DefaultArgumentCollisionAcceptanceTest.kt`, `ArrowEitherAcceptanceTest.kt`, `ArrowOptionAcceptanceTest.kt`,
`ArrowIorAcceptanceTest.kt`, `ArrowExtensionFunctionAcceptanceTest.kt`, `UnsupportedFeatureSkipAcceptanceTest.kt`.

`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/`: `ClassShapeAcceptanceTest.kt`,
`CaseClassShapeAcceptanceTest.kt`, `EnumShapeAcceptanceTest.kt`, `SealedShapeAcceptanceTest.kt`,
`ExtensionShapeAcceptanceTest.kt`, `ObjectShapeAcceptanceTest.kt`, `NestedClassShapeAcceptanceTest.kt`,
`InnerClassShapeAcceptanceTest.kt`, `TypeAliasShapeAcceptanceTest.kt`, `ContextClauseShapeAcceptanceTest.kt`,
`IntersectionBoundShapeAcceptanceTest.kt`, `A1ClassLevelFBoundShapeAcceptanceTest.kt`,
`AppliedGenericShapeAcceptanceTest.kt`, `RepeatedParamShapeAcceptanceTest.kt`, `TargetNameAcceptanceTest.kt`.

### 1.5 v1.2-v1.5 construct-level test files (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/`)

This is the module where every consumer-side (plain-jar) and consumer-showcase-driven (v1.3-v1.5) real-jar
proof test lives — confirmed on disk:

`DataObjectFixtureTest.kt`, `MultiFileClassGroundTruthTest.kt`, `MultiFileFacadeFixtureTest.kt`,
`CompanionFixtureTest.kt`, `DefaultBridgeFixtureTest.kt`, `VarargFixtureTest.kt`,
`CorruptedClassfileFixtureTest.kt`, `Http4kConsumerProofTest.kt`, `OkHttpConsumerProofTest.kt`,
`KotlinxDatetimeConsumerProofTest.kt`, `RequestBodyConsumerProofTest.kt`, `RequestBodyFixtureTest.kt`,
`ArrowConsumerProofTest.kt`, `A1FixtureProofTest.kt`, `InnerClassConsumerProofTest.kt`,
`ValueClassConsumerProofTest.kt`, `MirrorFormalValidationTest.kt`, `CoreSurfaceProofTest.kt`,
`DataEnumSealedProofTest.kt`, `ExtensionContextParamProofTest.kt`, `ExtensionOperatorAliasProofTest.kt`,
`FidelityReachProofTest.kt`, `VersionSkewConsumerProofTest.kt`, `TargetNameSpikeTest.kt`.

Two additional non-`consumer/`-scoped sources worth citing directly, both real production source (not test):
`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` (the `UnsupportedConstruct`
enum — the canonical, real diagnostic-label registry, see §3.2) and `kettle-tasty-emitter/src/test/kotlin/
dev/kettle/emitter/AbstractFlagGroundTruthTest.kt`/`EnclosingClassTypeParamBoundShapeAcceptanceTest.kt` for
the v1.4/v1.5 emitter-level ground-truth constructs.

---

## 2. Supported Construct Inventory (source list for DOCS-04's table)

One row per construct, grouped to match the planner's category choice. Evidence column shows the STRONGEST
available real citation (GATE-EVIDENCE.md when the owning phase is ≥16; acceptance-test source file
otherwise). Mechanism column is already reducible to one sentence from the cited source.

### Core Shapes (v1.0, Phases 3-7 — no GATE-EVIDENCE.md exists; cite the test file)

| Construct | One-sentence mechanism | Evidence |
|---|---|---|
| `class`/`interface` + inheritance | Emits Scala 3 `class`/`trait` with correct inheritance edges | `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassShapeAcceptanceTest.kt`; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InheritanceAndVarianceAcceptanceTest.kt` |
| Generics with `in`/`out` variance | Maps to Scala 3 `-`/`+` declaration-site variance | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InheritanceAndVarianceAcceptanceTest.kt`, `GenericSignatureAcceptanceTest.kt` |
| Top-level functions/properties | Emits Scala 3 top-level defs directly, no synthetic wrapper class exposed | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TopLevelAndObjectAcceptanceTest.kt` |
| `object` / companion `object` | Emits a Scala 3 `object` with correct companion linkage | `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ObjectShapeAcceptanceTest.kt`; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TopLevelAndObjectAcceptanceTest.kt` |
| `data class` | Emits a Scala 3 case class with `copy`/`equals`/`hashCode`/`unapply` | `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassShapeAcceptanceTest.kt`; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassAcceptanceTest.kt`, `DataClassUnapplyAcceptanceTest.kt` |
| `enum class` | Emits a Scala 3 `enum` (`scala.reflect.Enum`, `values`/`valueOf`/`fromOrdinal`) | `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumShapeAcceptanceTest.kt`; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SimpleEnumAcceptanceTest.kt`, `EnumClassCaseAcceptanceTest.kt` |
| `sealed class`/`sealed interface` | Emits a Scala 3 `sealed trait` + case-class hierarchy, real exhaustiveness | `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SealedShapeAcceptanceTest.kt`; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SealedHierarchyAcceptanceTest.kt`, `MultiFileSealedHierarchyAcceptanceTest.kt`, `NestedSealedHierarchyAcceptanceTest.kt` |
| Extension functions (`fun T.foo()`) | Emits Scala 3 extension methods with dot-syntax call support | `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionShapeAcceptanceTest.kt`; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAcceptanceTest.kt`, `ExtensionAmbiguityAcceptanceTest.kt` |
| Method bodies (control flow) | Emits a body-less `DEFDEF`; real execution dispatches to kotlinc's own already-correct `.class` bytecode at runtime | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MethodBodyAcceptanceTest.kt`; mechanism documented in `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`'s `Scala3DefDef` KDoc |
| `when`-over-sealed-hierarchy | Compiles to a genuine Scala 3 `match` with real compiler-checked exhaustiveness | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/WhenOverSealedAcceptanceTest.kt` |

### Real-World Validation / Arrow (v1.0, Phase 8 — no GATE-EVIDENCE.md; cite the fixture test files)

| Construct | One-sentence mechanism | Evidence |
|---|---|---|
| Real Scala 3 project depends on a Kettle-built Kotlin library end-to-end | `scalac` resolves and typechecks via generated TASTY with no Java-interop fallback | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowModuleCompileSmokeTest.kt`; `examples/arrow-showcase/` |
| Arrow's stable core surface (`Either`/`Option`/`Ior`, extensions, generics-with-variance) | Compiles and executes against real, unmodified Arrow source | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowEitherAcceptanceTest.kt`, `ArrowOptionAcceptanceTest.kt`, `ArrowIorAcceptanceTest.kt`, `ArrowExtensionFunctionAcceptanceTest.kt` |

### Extended Fidelity (v1.1, Phases 11-17 — Phases 16/17 have GATE-EVIDENCE.md; 11-15 do not)

| Construct | One-sentence mechanism | Evidence |
|---|---|---|
| Default/named parameters | Trailing-run defaults forward via `INVOKESTATIC` to kotlinc's real `$default` method; named args read real TASTY parameter names | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt`, `NamedArgumentAcceptanceTest.kt`, `ConstructorDefaultAcceptanceTest.kt`, `CopyPartialApplicationAcceptanceTest.kt` (Phase 11/14, `14-DEFARG-VERDICT.md`) |
| Operator overloading (`operator fun`) | Patches a real, executable Scala-callable alias (`+`/`-`/`*`/... ) directly onto the host class, forwarding to the unchanged plain-named method | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/OperatorOverloadAcceptanceTest.kt` |
| Nullable types (`T?`) | Plain `T` for reference types; a nullable primitive boxes to its real `java.lang.*` wrapper | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NullableTypeAcceptanceTest.kt` |
| Delegated properties | `val`/`var` delegated properties fall back to `INVOKEVIRTUAL`ing the real getter/setter when no same-named backing field exists | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DelegatedPropertyAcceptanceTest.kt`, `MutablePropertyAcceptanceTest.kt` |
| Companion factory patterns | A companion `operator fun invoke(...)` reuses the operator-overload `invoke`→`apply` alias mechanism | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryAcceptanceTest.kt` |
| `internal` visibility modifier | `KotlinToScala3Mapper` filters every declaration list to `PUBLIC` only — `internal` members are absent from emitted TASTY entirely | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InternalVisibilityAcceptanceTest.kt` |
| `@JvmInline value class` (top-level fn, primitive/`String` underlying) | Erased everywhere to the underlying type; a `.class`-prefix + erased-descriptor scan resolves kotlinc's real mangled `-<hash>` method name | `.planning/milestones/v1.1-phases/17-value-classes-unsigned-primitives/17-04-GATE-EVIDENCE.md`; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt` |
| Unsigned primitives (`UInt`/`ULong`/`UByte`/`UShort`) | Ride the value-class erase+mangle mechanism unchanged, erasing to the signed underlying type | `.planning/milestones/v1.1-phases/17-value-classes-unsigned-primitives/17-04-GATE-EVIDENCE.md`; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedPrimitiveAcceptanceTest.kt` |
| Function literals with receiver (`T.() -> R`) — functional half | Ordinary Scala lambda, receiver folded into the leading positional parameter | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FunctionLiteralWithReceiverAcceptanceTest.kt` |
| Callable/property references (function-type usage) | Compiles to a synthetic `kotlin.jvm.functions.FunctionN` class, callable as an ordinary Scala lambda | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CallableReferenceAcceptanceTest.kt` |
| Functional interfaces (`fun interface`, SAM) | An ordinary one-abstract-method JVM interface; Scala 3's own SAM conversion does the rest, zero production code | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FunInterfaceAcceptanceTest.kt` |
| Type aliases (`typealias`) | Monomorphic top-level alias emitted as a real Scala 3 top-level `type` alias, zero pickler change | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TypeAliasAcceptanceTest.kt` |
| Interface delegation (`class X : Y by z`) | kotlinc's own `DELEGATED_MEMBER` forwarders pass extraction unchanged — zero Kettle production code | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationAcceptanceTest.kt` |
| Multiple upper bounds (`where T : A, T : B`) — emission half only | Emits a real Scala 3 `ANDtype` intersection bound; the all-interface runtime round trip is deferred (see §3) | `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/IntersectionBoundShapeAcceptanceTest.kt` (`15-ANDTYPE-VERDICT.md`) |
| Generic-constructor type-argument inference (`Box(x)`, `new Box(x)`) | Primary constructor's type-parameter clause pickled as a `SHAREDtype` back-reference to the class's own type parameter symbol | `.planning/milestones/v1.1-phases/16-generic-constructor-type-inference-f-bounds/16-04-GATE-EVIDENCE.md`; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt` |
| Single-level `inner class` | Outer instance folded into the primary constructor as a leading value parameter — zero pickler change | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassAcceptanceTest.kt`; `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/InnerClassShapeAcceptanceTest.kt` (`13-INNER-VERDICT.md`) |
| Mutable class-body `var` properties | Real `PUTFIELD`/`INVOKEVIRTUAL setX(...)` write-side backing, NameTransformer-encoded JVM setter name | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MutablePropertyAcceptanceTest.kt` |

### Context Parameters & Mirror Support (v1.0, Phase 10 — no GATE-EVIDENCE.md)

| Construct | One-sentence mechanism | Evidence |
|---|---|---|
| Context parameters (`context(name: Type)`) | Emits a leading Scala 3 `using` clause; caller supplies via `given` or explicit `using` | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterAcceptanceTest.kt` |
| Data-class `Mirror` support | Scala 3's own typer synthesizes `Mirror.Product` from the shape Kettle already produces — zero production code | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MirrorAcceptanceTest.kt` |
| Sealed-hierarchy `Mirror` support | Scala 3's own typer synthesizes `Mirror.Sum`, proven flat and nested/multi-level | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MirrorAcceptanceTest.kt` |

### v1.2 Consumer-Side (Phases 19-24 — GATE-EVIDENCE.md exists for 20-24; see also §1.5's `kettle-testkit` tests)

| Construct/mechanism | One-sentence mechanism | Evidence |
|---|---|---|
| Consumer-side generation from a plain, already-published jar | `.class` + `@Metadata`/ASM reconstruction, zero kotlinc dependency, proven byte-for-byte equivalent to the IR-plugin oracle | `.planning/milestones/v1.2-phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-GATE-EVIDENCE.md` |
| Metadata-version-skew lenient reading | `readLenient`/`readStrict` tolerance across two real kotlinc majors (1.9.25 vs 2.4.0) | `.planning/milestones/v1.2-phases/22-extensions-context-params-mirror-version-skew-policy/22-GATE-EVIDENCE.md`; `.planning/milestones/v1.2-phases/24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-GATE-EVIDENCE.md` |
| Real published Arrow consumed with zero Kettle in Arrow's own build | Compiles `-Werror`, executes, `-Ycheck:all` clean both matrix legs | `.planning/milestones/v1.2-phases/24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-GATE-EVIDENCE.md`; `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` |
| Gradle artifact-transform automatic substitution | One configuration block substitutes derived jars before `scalac` runs, cached via Gradle's transform cache | `.planning/milestones/v1.2-phases/23-gradle-artifact-transform-delivery-caching/23-GATE-EVIDENCE.md` |

*(Discretion note for the planner: the `CPARITY-06 per-construct outcome` table at `.planning/
FEATURE-PARITY.md:799-812` re-validates 10 already-listed Extended Fidelity constructs on the consumer path
specifically — recommend NOT duplicating these as separate rows in the new reader-facing table (would
violate "one row per construct" in spirit, since it's the same Kotlin construct, just a second delivery
path); instead, if a "Consumer-Side" category section is kept, scope it to the consumer-path-SPECIFIC
mechanism rows above, which are not Kotlin-language constructs already covered elsewhere.)*

### v1.3 Delivery Breadth (Phases 25, 27-29 — GATE-EVIDENCE.md exists for all four; not Kotlin-construct rows, likely out of DOCS-04's "construct" scope — flagged, not resolved, see §5)

These are delivery-mechanism rows, not Kotlin-language constructs, and the existing "Delivery mechanisms —
status table" in `docs/FEATURE_PARITY.md` already covers them (locked as staying "as-is" per CONTEXT.md).
Listed here only so the planner can confirm none of DOCS-04's "every construct" wording is meant to cover
them a second time.

### v1.4/v1.5 New Constructs (Phases 30-41 — GATE-EVIDENCE.md exists for every phase)

| Construct | One-sentence mechanism | Evidence |
|---|---|---|
| Corrupted derived-classfile root cause | Root-caused and fixed a real bytecode-corruption bug in `WebSocketListener.class` derivation | `.planning/milestones/v1.4-phases/30-corrupted-classfile-root-cause-fix/30-GATE-EVIDENCE.md` |
| `data object` (zero-ctor-param singleton `data class` variant) | Derives correctly as its own construct, not folded into plain `object` handling | `.planning/milestones/v1.4-phases/31-data-object-derivation/31-GATE-EVIDENCE.md`; `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataObjectFixtureTest.kt` |
| `ByteArray`/overloaded-factory fidelity (`okhttp3.RequestBody.create(...)`) | A `kotlin.ByteArray` parameter no longer poisons Scala overload resolution for its whole method name | `.planning/milestones/v1.4-phases/32-requestbody-fidelity-bytearray-abstract/32-GATE-EVIDENCE.md`; `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyConsumerProofTest.kt` |
| Concrete-open-method abstract-flag fix | A concrete open method with a real default body is no longer wrongly marked abstract in derived TASTY | `.planning/milestones/v1.4-phases/32-requestbody-fidelity-bytearray-abstract/32-GATE-EVIDENCE.md`; `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AbstractFlagGroundTruthTest.kt` |
| JVM multi-file-class merging (`@JvmMultifileClass`/`@JvmName`) | Replicates kotlinc's own JVM multi-file-class merging in Kettle's derivation | `.planning/milestones/v1.4-phases/33-multifile-class-facade-merging/33-GATE-EVIDENCE.md`; `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt`, `MultiFileFacadeFixtureTest.kt` |
| "A1" TASTY tag-confusion family fix | `APPLIEDtpt`/162 vs `APPLIEDtype`/161 fixed across all four real call sites in `Scala3TreePickler` | `.planning/milestones/v1.4-phases/34.1-a1-tag-confusion-family-fix/34.1-GATE-EVIDENCE.md`; `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/A1FixtureProofTest.kt`; `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/A1ClassLevelFBoundShapeAcceptanceTest.kt` |
| Per-unit derivation robustness | One throwing unit is isolated as a located skip instead of aborting the whole derived jar | `.planning/milestones/v1.5-phases/36-per-unit-derivation-robustness/36-GATE-EVIDENCE.md`; `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt` |
| http4k `Lens` `owner = null` emission fix | Fixes a real emission bug in the http4k `Lens` API surface | `.planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md`; `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` |
| `FBOUNDED_METHOD_TYPE_PARAMETER` forwarder erasure fix | Fixes a module-facade forwarder erasure mismatch for a self-referential method-level f-bound | `.planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md`; `kettle-mapper/src/test/kotlin/dev/kettle/mapper/FBoundedMethodTypeParamNarrowingTest.kt` |
| `@JvmField`-hoisted companion constants + invoke/`create(...)` companion factories | Real, reachable classfile backing for companion constants and factory methods that were previously stub-only | `.planning/milestones/v1.5-phases/38-companion-surface-backing/38-GATE-EVIDENCE.md`; `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt` |
| `$default`/`OverloadMarker` default-parameter bridge | Derives a Scala-callable form of Kotlin's internal default-parameter convention | `.planning/milestones/v1.5-phases/39-default-parameter-bridge-exposure/39-GATE-EVIDENCE.md`; `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DefaultBridgeFixtureTest.kt` |
| Generic-array `vararg` (`kotlin.Array<T>`) | Consumable from Scala using real `T*` varargs syntax via `@targetName`-disambiguated overloads | `.planning/milestones/v1.5-phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md`; `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` |
| `object X : SomeGenericSuperclass(...)` module facade | Carries the real supertype instead of `java.lang.Object`, fixing a real measured `VerifyError` | `.planning/milestones/v1.5-phases/40.1-query-facade-supertype-fix/40.1-GATE-EVIDENCE.md` |

---

## 3. Unsupported / Deferred / Out-of-Scope Construct Inventory (source list for DOCS-05's table)

### 3.1 Out-of-scope (permanent) — cite `.planning/FEATURE-PARITY.md:223` (`## Out of Scope`) and/or `UnsupportedFeature.kt`'s real diagnostic constants

| Construct | One-sentence reason | Evidence |
|---|---|---|
| Coroutines/`suspend` functions | No Scala 3 equivalent exists; open-ended continuation-passing-style transform | `.planning/FEATURE-PARITY.md:227` (Out of Scope table); `UnsupportedFeature.kt`'s `SUSPEND_FUNCTION` constant |
| Reified type parameters (`inline fun <reified T>`) | Reification is a pure kotlinc-compiler-internal mechanism (source-level inlining at every call site) with no representable TASTY shape a Scala caller could ever trigger | `.planning/FEATURE-PARITY.md:75` (row, reclassified 2026-08-29); `UnsupportedFeature.kt`'s `REIFIED_TYPE_PARAMETER` constant; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ReifiedTypeParameterAcceptanceTest.kt` |
| Compiler contracts (`contracts { ... }`) | A pure Kotlin-compiler-internal smart-cast hint with zero bytecode/TASTY representation of any kind | `.planning/FEATURE-PARITY.md:234` (Out of Scope table) |
| `@DslMarker` scope isolation | Restricts which implicit receiver is visible in a nested lambda-with-receiver block — Scala 3 has no implicit-receiver-scoped lambda syntax to restrict in the first place | `.planning/FEATURE-PARITY.md:235` (Out of Scope table) |
| Kotlin Multiplatform constructs (`expect`/`actual`) | Project is explicitly JVM-only | `.planning/FEATURE-PARITY.md:228` (Out of Scope table); `PROJECT.md:603` |
| Full Java-interop annotation semantics (`@JvmStatic`, `@JvmName`, etc.) | Target `javac`-facing interop, not Scala 3 | `.planning/FEATURE-PARITY.md:229` (Out of Scope table) |
| HKT emulation (`Kind<F, A>`) | Historical pre-0.11 Arrow pattern, unused by current Arrow | `.planning/FEATURE-PARITY.md:231` (Out of Scope table) |
| Byte-for-bit Scala `lazy val` reconstruction | A plain forwarding getter/setter is functionally correct without it | `.planning/FEATURE-PARITY.md:233` (Out of Scope table) |
| Scala 2 → TASTY generation | A sequencing choice (Kotlin paths ship first), not a rejection — a separate, still-unstarted generation path | `.planning/FEATURE-PARITY.md:232` (Out of Scope table); `PROJECT.md:587` |
| A consumer-side Scala 3 **compiler plugin** reading `@Metadata` directly | A closed architectural door — a `dotc` `PluginPhase` runs after the frontend has already fixed the classpath/loaded dependency symbols, so it physically cannot inject Kotlin TASTY at that point | `PROJECT.md:596-601` |
| A true scala-cli-native wrapper/launcher (base architecture, distinct from the tracked `SCALACLI-02` v2 candidate) | scala-cli has no automatic in-process integration by design | `PROJECT.md:592-595`; `.planning/milestones/v1.3-phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` |

### 3.2 Deferred (v2) — cite the exact `PROJECT.md` "Deferred to v2" bullet (lines 543-583) or the matching v2 requirement in `.planning/REQUIREMENTS.md`'s "v2 Requirements" section

| Construct | One-sentence reason | Evidence |
|---|---|---|
| Multiple upper bounds, all-interface runtime round trip (BOUNDS-01) | Kotlin erases a multi-interface bound to the FIRST bound while Scala's `erasedGlb` is commutative with a lexicographic tie-break, so the two compilers emit different constructor descriptors — a real language-level JVM erasure divergence, not a Kettle bug | `PROJECT.md:554-557`; `.planning/FEATURE-PARITY.md:87` |
| F-bounded type parameters, class-level and method-level (BOUNDS-02) | Class-level hits a pre-existing TASTY tag-selection bug (fixed for the immediate crash by A1FIX-01, but unmasked a NEW `[E046]` cyclic-reference error needing a `TYPEREFsymbol`+prefix writer Kettle's pickler doesn't have); method-level hits the same erasure residual as BOUNDS-01 | `PROJECT.md:558-564`; `.planning/FEATURE-PARITY.md:88` |
| Value-class deep cut (generic/nullable/`Any` position, non-primitive underlying, nested value class, interface-implementing value class, `kotlin.Result`, class-member/property/ctor-param positions) | All refused with a located `FUTURE-05` diagnostic rather than mis-erased; only the top-level-function, primitive/`String`-underlying case ships | `PROJECT.md:565-566`; `UnsupportedFeature.kt`'s `VALUE_CLASS` constant |
| Unsigned-arithmetic semantics (overflow, unsigned comparison/division) | Only the raw round-trip value ships; a Scala consumer gets the raw bits kotlinc's own unsigned op produced, nothing more | `PROJECT.md:567` |
| Default argument values on abstract/interface members | Only concrete-member defaults shipped (v1.1 Phase 14) | `PROJECT.md:569`; `UnsupportedFeature.kt`'s `DEFAULT_ARGUMENT` constant |
| `EXTRACT-02`'s `PermittedSubclasses` (captured, unconsumed) | Real published Arrow's Java-8 bytecode carries no such attribute — nothing in v1.2's own acceptance bar forced consumption | `PROJECT.md:570-572`; `.planning/FEATURE-PARITY.md:821-836` |
| Nested-plain-class (non-`data`) `val` accessor-name gap | `Owner$Nested.name()` emitted vs kotlinc's real `getName()` — a frozen shared-mapper/emitter naming choice | `PROJECT.md:573-576` |
| Inner class of a generic outer (consumer path) | Located skip with a Java-interop fallback, matching the pre-existing IR-plugin path's own limit | `PROJECT.md:577` |
| `class X : Interface<Concrete>` applied class-path mixin parent | `scala.MatchError: 162` at unpickle time — a latent, pre-existing pickler gap on the applied class-path mixin case | `PROJECT.md:578-580`; `.planning/FEATURE-PARITY.md:86` (Interface delegation row's own deferred scope note) |
| Function-literal-with-receiver DSL ergonomics (implicit-receiver lambda body) | Scala 3 has no literal syntax equivalent to Kotlin's implicit-receiver lambda body | `.planning/FEATURE-PARITY.md:124` (row 24) |
| Reflective callable/property references (`KFunction`/`KProperty`, `.call(...)`) | A genuinely heavier, separate mechanism — the `kotlin-reflect` runtime library, no Scala 3 reflection-bridge equivalent attempted | `.planning/FEATURE-PARITY.md:125` (row 25) |
| `Raise` DSL's own context-receiver-shaped surface (FUTURE-02) | CTXREC-01 delivered the underlying context-parameter mechanism; `Raise`'s specific DSL usage of it remains unaddressed | `PROJECT.md:608-609`; `.planning/FEATURE-PARITY.md:194` |
| `SCALACLI-02` — a true scala-cli-native wrapper | Would require the shadow-Maven-repo idea TSPIKE-02 measured NO-GO, plus demonstrated user demand | `PROJECT.md:545-547` |
| `METALS-01` — Metals/BSP-visible derived symbols (sbt, Mill) | Real, unverified risk that a classpath override may not propagate to each tool's own BSP export path | `PROJECT.md:548-550` |
| `DOCTOR-01` — `kettle doctor`/`--dry-run` diagnostic subcommand | Not attempted this milestone, tracked as a v2 candidate | `PROJECT.md:551-552` |
| `sbt 2.x` support | Measured mutually incompatible with sbt 1.x plugin artifacts (different cross-suffix) | `docs/FEATURE_PARITY.md:77` (pre-existing "Deferred" table); `.planning/milestones/v1.3-phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` |
| `ENCLOSING_CLASS_TYPE_PARAM_BOUND` (method/ctor type param bound referencing an enclosing class type param) | `Scala3TreePickler.defDef`'s `selfAwareConstructorLevelTypeParam(owner = null)` call throws `IllegalArgumentException`; refused rather than aborting the whole derived jar (found against real http4k `LensExtractor`/`LensInjector`/`BiDiLens`) | `UnsupportedFeature.kt`'s `ENCLOSING_CLASS_TYPE_PARAM_BOUND` constant (labeled "v1.5 candidate" in source — confirm current status against `.planning/research/unsupported-construct-triage.md` before citing as "still open," since this label may be stale relative to Phase 37's LENS-01/FBOUND-01 fixes) |
| `org.http4k.lens.Path$.of(...)` construction-time `NoSuchMethodError` | A companion-backing-family defect found by Phase 41's Wave-0 spike, no owning phase yet (PATHOF-01) | `PROJECT.md:528-529`; `.planning/REQUIREMENTS.md:58-59` (v2 Requirements, PATHOF-01) |
| `json(WsMessage$Companion)` any-candidate-forces-completion crash | Blocks `http4k-format-jackson`'s non-inline alternative — a new manifestation of the already-tracked `okio.ByteString` mechanism (JSONCOMPLETION-01) | `PROJECT.md:530-532`; `.planning/REQUIREMENTS.md:60-62` (v2 Requirements, JSONCOMPLETION-01) |
| Kotlin `suspend` function support | User-requested 2026-09-16, deliberately deferred to its own future milestone/phase (SUSPEND-01) | `PROJECT.md:536-537`; `.planning/REQUIREMENTS.md:64-67` (v2 Requirements, SUSPEND-01) |
| `.klib` (Kotlin/Native / Multiplatform container format) as an input format | A genuinely separate binary format/problem; remains a stretch goal, not settled scope | `PROJECT.md:589-591` |

**Note on a genuine grounding trap found while researching this phase** (this satisfies success criterion 4
— a real discrepancy caught, not silently skipped): `.planning/FEATURE-PARITY.md:230` still reads "Context
receivers / `Raise` DSL (v1 only) — Deferred to Phase 10 (CTXREC-01), not permanently excluded" inside its
`## Out of Scope` table. Read literally/copied straight into a new table row, this would incorrectly imply
context parameters themselves are still out-of-scope/unshipped. The truth (confirmed by both `PROJECT.md:373`
and `.planning/FEATURE-PARITY.md:192,206-210`) is that context PARAMETERS shipped and are ✅ Complete
(CTXREC-01, Phase 10) — only the separate `Raise` DSL surface (FUTURE-02) remains deferred. A row built from
this stale table line without cross-checking the Extended Fidelity/Context-Parameters sections would produce
exactly the kind of wrong row `project_kettle_requirements_bug` warns about. The planner should write two
separate, correctly-scoped rows (context parameters → Supported table; `Raise` DSL → Deferred table), never
one row copying this stale "Out of Scope" table line verbatim.

---

## 4. A second stale-content trap worth flagging (not a construct-row issue, but adjacent)

`.planning/FEATURE-PARITY.md:59-61`'s `## Build/Toolchain` table still lists "Configurable Scala 3
test-matrix version," "Configurable Kotlin compiler version," and "EXT-02's SIP-54 gap" as `📋 Planned`
(Phase 9, TBD IDs) — but `PROJECT.md:377-378` confirms these shipped and were Validated as VERSCFG-01..04 in
v1.0 Phase 9. This row is not itself a Kotlin-language construct DOCS-04/05 needs to table, but it is a
second concrete instance of the internal tracker's own content going stale after a milestone closes without
the tracker being updated — worth a one-line mention if the planner wants extra evidence for SC4's "at least
one discrepancy caught and corrected" bar, in addition to the `Raise`/context-receivers trap above (§3.2's
closing note), which is the stronger, more directly on-topic example since it involves an actual per-construct
Out-of-Scope row.

---

## 5. Open Questions for the Planner

1. **Does "Consumer-Side" deserve its own row-category, or should it fold into Extended Fidelity?**
   - What we know: the CONTEXT.md decision names "Consumer-Side" as one of six categories to mirror. The
     internal tracker's own "Consumer-Side (v1.2)" section is almost entirely a second validation of
     constructs already listed under Core Shapes/Extended Fidelity, on a second delivery path (plain-jar
     extraction vs. IR-plugin).
   - What's unclear: whether "one row per construct" means the SAME Kotlin construct validated twice (author
     path + consumer path) gets one row or two.
   - Recommendation: one row per construct (matching the "not merge related constructs" decision's spirit —
     these are the same construct, not related-but-distinct ones), with the Evidence column optionally citing
     both the author-path and consumer-path evidence file when both exist. Reserve the "Consumer-Side"
     category heading for the handful of genuinely consumer-path-specific mechanisms (metadata-version-skew
     tolerance, the differential-equivalence oracle) that are not themselves Kotlin-language constructs but
     also aren't already in the existing (frozen) "Delivery mechanisms" table — or drop the category heading
     entirely if nothing qualifies once "Delivery mechanisms"-table overlap is excluded. This is a genuine
     judgment call within Claude's Discretion per CONTEXT.md, not resolved here.

2. **Does "JVM Interop Pain Points" (the 30-row full list, lines 92-186) warrant its own row set, given it
   mostly restates Core Shapes/Extended Fidelity constructs under a different framing?**
   - What we know: rows 1-23 of that table are the exact same constructs already in Core Shapes/Extended
     Fidelity/Context-Parameters, just reframed as "pain without Kettle." Only rows 24-30 add genuinely
     separate residual/gap framing (already captured above as their own construct rows: FUTURE-07 residual,
     FUTURE-10 residual, mutable var properties, generic-ctor inference, typealias, interface delegation,
     inner classes — all already listed in §2's Extended Fidelity table).
   - Recommendation: do not build a duplicate "JVM Interop Pain Points" row set — every construct it names is
     already covered under Core Shapes/Extended Fidelity/Context-Parameters above. If the planner wants a
     "JVM Interop Pain Points" heading at all (per the locked category-mirroring decision), consider it a
     pure re-grouping/cross-reference of already-built rows rather than a source of new content, to avoid
     genuinely duplicating every row per the "one row per construct" decision's evident intent.

3. **`ENCLOSING_CLASS_TYPE_PARAM_BOUND`'s current status is ambiguous from source alone.** `UnsupportedFeature.kt`
   labels it `"v1.5 candidate"` in its `trackedAs` field, but Phase 37 (v1.5) already shipped `FBOUND-01`
   (`FBOUNDED_METHOD_TYPE_PARAMETER`, a DIFFERENT, explicitly-distinguished category per the same file's own
   KDoc) and `LENS-01` against the exact same real http4k `Lens`/`BiDiLens` surface this category's KDoc cites
   as its motivating example. Before writing this row, the planner/implementer should grep
   `.planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md` for whether
   `ENCLOSING_CLASS_TYPE_PARAM_BOUND` itself (not just its `FBOUNDED_METHOD_TYPE_PARAMETER` sibling) was
   closed, still refused, or was never actually hit by the real http4k fixture Phase 37 used — this research
   did not conclusively resolve which, and getting it wrong would be exactly the kind of ungrounded row SC1/
   SC2 forbid.

---

## Architecture Patterns

### Recommended citation style (already the established convention — do not invent a new one)

- **Supported rows:** `<real-file-path>` alone (matching `docs/FEATURE_PARITY.md`'s existing "Delivery
  mechanisms" table's own Evidence column style, e.g. `.planning/phases/25-shared-consumer-support-extraction/
  25-GATE-EVIDENCE.md`), or `<real-file-path>` + a real test-class name when no GATE-EVIDENCE.md exists for
  the owning phase (e.g. `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassAcceptanceTest.kt`).
- **Unsupported rows:** a `PROJECT.md` line citation (`PROJECT.md:NNN`) for Deferred (v2) rows, or
  `.planning/FEATURE-PARITY.md:223` / the specific Out-of-Scope table row for permanent Out-of-scope rows —
  per CONTEXT.md's locked decision, never narrated with phase-number prose alongside the citation.
- **Never** cite a bare requirement ID (`FIDELITY-02`) with no file path attached — this is the literal
  failure mode SC1/SC2 exist to prevent, and it is exactly the failure mode `.planning/FEATURE-PARITY.md`'s
  OWN table style (Requirement + Phase columns, no Evidence column at all) would produce if copied verbatim
  into the new reader-facing table without adding a real Evidence citation per row.

### Anti-pattern found and avoided in this research
- Trusting `.planning/FEATURE-PARITY.md`'s own construct-status cell text as current without checking whether
  a LATER milestone's `PROJECT.md` bullet or `*-GATE-EVIDENCE.md` file supersedes it (see §3.2's closing note
  and §4) — the internal tracker is itself planning prose that "sometimes ticks early" or, in this case, goes
  stale after ticking correctly. Always cross-check against `PROJECT.md`'s "Validated"/"Deferred to v2" lists,
  which are actively maintained through v1.5, before trusting a `.planning/FEATURE-PARITY.md` cell at face
  value.

## Validation Architecture

This phase edits a single markdown documentation file (`docs/FEATURE_PARITY.md`); there is no application
code to unit-test, and no JUnit/pytest-style test framework applies. Its own success criteria are
grounding-verification assertions checkable by shell commands against the written file plus the cited source
tree — this section maps each success criterion to a concrete, scriptable check rather than a test file.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | None (documentation-content phase) — verification is shell-based (`grep`/`test -f`/diff), not a compiled test suite |
| Config file | none |
| Quick run command | `test -f "<cited-path>"` per Evidence-column citation (confirms the file exists) |
| Full suite command | A cross-reference script diffing every construct name in `.planning/FEATURE-PARITY.md` + `PROJECT.md`'s Validated/Deferred/Out-of-Scope sections against the new tables' construct-name column (see SC3) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DOCS-04 (SC1) | Every "Supported" row cites a real, existing file | grounding-check | `grep -oP '(?<=\`)[^\`]+\.md\|[^\`]+\.kt(?=\`)' docs/FEATURE_PARITY.md \| xargs -I{} test -f {}` (loop, assert every citation resolves) | ❌ Wave 0 — no such script exists yet, write as a one-off verification command in the phase's own gate-evidence step, not a permanent repo script |
| DOCS-04/05 (SC1/SC2) | No row cites a bare requirement ID with no file | grounding-check | Manual/grep review: no Evidence-column cell should match `^[A-Z]+-[0-9]+$` alone with no accompanying path | ❌ Wave 0 |
| DOCS-05 (SC2) | Every "Unsupported" row cites a real, located reason | grounding-check | Same file-existence check as SC1, applied to the Unsupported table's Evidence column | ❌ Wave 0 |
| DOCS-04/05 (SC3) | Zero constructs present in the internal tracker but missing from the new tables (or explicitly justified) | diff-check | Manual cross-reference: enumerate every construct-row Construct-column value from `.planning/FEATURE-PARITY.md`'s Core Shapes/Extended Fidelity/Context-Parameters/Out-of-Scope tables and confirm each appears in the new tables (this research's §2/§3 inventories ARE that enumeration) | ❌ Wave 0 — no automated set-diff tooling exists; this is a manual audit step, matching Phase 42's own precedent (`42-GATE-EVIDENCE.md`'s zero-omission set-diff was hand-verified, not scripted) |
| DOCS-04/05 (SC4) | At least one grounding check catches and corrects a wrong row (or explicitly states zero found) | narrative | N/A — this research already found one (§3.2's closing note on the stale `Raise`/context-receivers Out-of-Scope row) and a second, weaker candidate (§4's stale Build/Toolchain table) for the planner/implementer to write up explicitly, not silently absorb | ✅ found during this research |

### Sampling Rate
- **Per task commit:** spot-check newly-added Evidence-column citations with `test -f`.
- **Per wave merge:** re-run the full construct-name cross-reference (SC3) against the current state of both
  new tables.
- **Phase gate:** full manual grounding audit (every citation `test -f`'d, every construct cross-referenced)
  before `/gsd:verify-work`, matching Phase 42's own `42-GATE-EVIDENCE.md` precedent of quoting real grep/diff
  output per success criterion rather than asserting completion narratively.

### Wave 0 Gaps
- No existing automated tooling for "every Evidence-column citation in a markdown table resolves to a real
  file" — recommend the implementer write this as a one-off shell loop captured in the phase's own
  `evidence/` directory (matching `42-01-SUMMARY.md`'s/`44-GATE-EVIDENCE.md`'s established pattern of
  committing real command transcripts), not a permanent repo script, since this phase does not establish an
  ongoing CI gate for `docs/FEATURE_PARITY.md`'s own internal consistency.
- No existing tooling for the SC3 construct-name set-diff either — plan for a manual, evidence-committed audit
  step (this research's §2/§3 tables are the raw input a planner/executor needs for that audit).

## Sources

### Primary (HIGH confidence — read directly from the repository during this research)
- `.planning/phases/43-feature-parity-tables-grounded-audit/43-CONTEXT.md` — locked decisions, discretion areas
- `.planning/REQUIREMENTS.md` — DOCS-04/05 wording, v2 Requirements section (PATHOF-01, JSONCOMPLETION-01, SUSPEND-01)
- `.planning/STATE.md` — v1.6 milestone history, phase-closure narrative
- `.planning/FEATURE-PARITY.md` (all 836 lines, read in full) — the internal per-construct tracker
- `docs/FEATURE_PARITY.md` (all 121 lines, read in full) — the existing reader-facing doc this phase extends
- `docs/MODULES.md` — real 12-module inventory (Phase 42 output), used to sanity-check source-file paths
- `.planning/PROJECT.md` (Requirements section, lines 350-611, read in full) — the v1.0-v1.5 Validated/Active/
  Deferred-to-v2/Out-of-Scope bullet lists
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — the real
  `UnsupportedConstruct` diagnostic-label registry
- Direct `find`/`ls` of every `.planning/milestones/vX.Y-phases/` directory and every `*-GATE-EVIDENCE.md`
  file on disk (§1.3's table is a direct transcription of real `find` output, not a training-data guess)
- Direct `find` of every `*AcceptanceTest.kt`/`*ProofTest.kt`/`*FixtureTest.kt` file confirmed present under
  `kettle-compiler-plugin/`, `kettle-tasty-emitter/`, `kettle-testkit/`, `kettle-mapper/`, `kettle-consumer/`

### Secondary (MEDIUM confidence)
- None — this research relied entirely on primary, on-disk sources; no external library/framework
  documentation applies to this phase's domain (internal grounding of internal documents).

### Tertiary (LOW confidence)
- `ENCLOSING_CLASS_TYPE_PARAM_BOUND`'s current closed/open status (§5, open question 3) — the source-level
  `"v1.5 candidate"` label may be stale relative to Phase 37's real fixes; flagged, not resolved, needs a
  targeted grep of `37-GATE-EVIDENCE.md` before being cited as still-open in the final table.

## Metadata

**Confidence breakdown:**
- Source inventory (which GATE-EVIDENCE.md/test files exist, at which paths): HIGH — every citation in §1-§3
  was confirmed by direct `find`/`Read` against the real repository during this research session, not
  recalled.
- Construct-to-evidence mapping (§2/§3 tables): HIGH for every row citing a `*-GATE-EVIDENCE.md` file or a
  `PROJECT.md` line number; MEDIUM for a handful of rows relying on an acceptance-test file name already
  present in `.planning/FEATURE-PARITY.md`'s own row text (confirmed the file exists, did not read every
  test's full body to re-verify the one-sentence mechanism claim word-for-word).
- Open questions (§5): explicitly flagged as unresolved judgment calls, not asserted as fact.

**Research date:** 2026-09-17
**Valid until:** Until the next phase/milestone that touches `.planning/FEATURE-PARITY.md` or ships a new
construct (this repository's own planning tracker changes fast — daily during an active milestone) — treat
this research's §1.3 GATE-EVIDENCE.md inventory as valid only for the current repository state at commit
time of this research; re-`find` before trusting it if significant time has passed.
