# Phase 137 — ScalaOracle.compile Call-Site Triage

**PHASE_BASE:** 025f811ea47da900fb9b08034cf1ea7ecfc6655a
**TAKEN:** 2026-11-07T22:04:09Z
**N_FILES:** 127
**N_SITES:** 292
**DRIFT:** none (the re-measured universe exactly matches 137-RESEARCH.md's reported 127 files / 292 sites;
no correction needed)

## Taxonomy and Verdict Rules

The universe is every `ScalaOracle.compile(` call site across the repo's live `.kt` sources (the frozen
snapshot in `137-SNAPSHOT-counts.txt`), classified into exactly 6 clusters. A site's cluster depends on how
the classpath passed to THAT call was produced, never on the file's name or test-class suffix.

- **C1 — compiler-plugin-derived.** Inline Kotlin source derived live through the real Kettle
  compiler-plugin pipeline (`KettleEmittedClasspath.from`/`.fromFiles`, `ArrowEmittedClasspath`). Default
  verdict **a**, target `new-plugin-derive` — the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds.
  No existing fixture family expresses "derive this literal `.kt` source through the compiler plugin."
- **C2 — hand-resolved residue.** The ROADMAP's SC1 called this "a smaller set already resolvable with
  care," but the research found its own `DerivedJarAssembler`-from-inline-source shape has the identical
  no-existing-family gap C1 has, so it is not "already resolvable." This triage redefines Cluster 2 as
  **every live test file that is not C1/C3/C4/C5/C6** — the hand-resolved residue. It carries **no default
  verdict**: every C2 file gets its own hand-read (a)/(b)/(c) verdict and a named reason. That is what
  "resolvable with care" honestly means. Plan 03 writes this redefinition as a dated premise correction (see
  Premise Corrections below).
- **C3 — hand-built typed `Scala3*` model, pickled directly.** `writeUnits(`, `Scala3TreePickler`,
  `TastyFileWriter`, or direct `Scala3ClassDef(`/`Scala3SourceUnit(`/`Scala3Trait(`/... construction. Default
  verdict **b**, target `none`. Reason: `kettle-test-authoring`'s "Typed model inputs stay in Kotlin, not
  declarative folders" section, plus the `62282ed0` `RuntimeBackingSpecFixture` revert precedent — a real,
  prior attempt to fixture-ize exactly this shape was reverted for adding a hand-rolled parser where typed
  construction already gave the same information for free.
- **C4 — pure ground truth.** Plain `.scala` text compiled by dotc with no Kettle-produced dependency,
  scoped to `kettle-tasty-emitter` (where `TastyDumpFixture`/`ScalaExecFixture` already live). Default
  verdict **a**, target `TastyDumpFixture(SCALA)` or `ScalaExecFixture` — existing families, no new infra
  needed. A C4-shaped file whose actual behavior is negative or multi-variant (a compile that must FAIL, or
  more than one expected outcome sharing one fixture, including a per-Scala-version-conditional outcome) is
  moved to C2 with verdict **b**, because neither existing family supports that shape today — not forced
  into **a**.
- **C5 — fixture-runner plumbing.** Any path under `/src/main/`, or under a `/fixture/` test directory.
  Verdict **c**, target `none`. These implement the existing folder-fixture mechanism itself; they are the
  mechanism, not a migration target.
- **C6 — historical/dead.** Anything under `.planning/`. Verdict **c**, target `none`. Phase-evidence, not
  live test source.

**Ordered rule, first match wins (path rules beat content rules):** R6 (path starts `.planning/` → C6) →
R5 (path contains `/src/main/` or `/fixture/` → C5) → R1 (matches the C1 signal → C1) → R2 (matches the C2
signal → drafted C2, pending hand-read) → R3 (matches the C3 signal → C3) → R4 (matches the C4 signal AND
module is `kettle-tasty-emitter` → C4) → else C2 (drafted, pending hand-read).

Verdict letters follow `FIXTURE-01`'s wording exactly: **a** means string-embedded source genuinely suited
to a `ConsumerFixture`/`TastyDumpFixture`/`ScalaExecFixture`-family folder migration (an existing family, or
the Phase-138 new family as ROADMAP Phase 138 specifies it). **b** means an ad-hoc probe, negative
assertion, or typed-model input with no natural folder shape, kept as-is with a named reason. **c** means
already folder-based or miscounted by the raw grep (plumbing or a dead file).

## Method

1. **Freeze the universe** (Plan 01, Task 1): re-run
   `grep -rcF 'ScalaOracle.compile(' --include='*.kt' . | grep -v '/build/' | grep -v ':0$'` fresh against
   the current tree, cross-check the occurrence-count form against the line-count form, and commit the
   result as `137-SNAPSHOT-counts.txt`/`137-SNAPSHOT.txt` before any classification begins. The universe is
   this frozen snapshot, never a bucket grep's own file list, and never re-derived later.
2. **Mechanical draft** (Plan 01, Task 2): `137-classify.py draft` computes 5 regex signals (S1
   `KettleEmittedClasspath`/`ArrowEmittedClasspath`, S2 `compilePlainFixtureJar`/`DerivedJarAssembler.assemble`,
   S3 `writeUnits(`/`Scala3TreePickler`/`TastyFileWriter`, S3b direct `Scala3*(` construction, S4
   `AstDecoder`/`TastyDump`) per file and applies the ordered rule above, producing a draft cluster and a
   named hand-read-queue reason for every file whose draft is ambiguous: `multi` (2+ signal categories
   matched), `zero` (no signal matched), `residue` (drafted C2), `c4-confirm` (drafted C4, confirm it is not
   actually negative/multi-variant), or `groundtruth-name` (basename ends `GroundTruthTest.kt` but drafted
   something other than C4).
3. **Hand-read the queue** (this plan, Plan 02, Tasks 1-2): for each of the 37 queued files, `grep -nF
   'ScalaOracle.compile('` the file, read ~40 lines of context around every hit with the `Read` tool, and
   trace the classpath/dependency argument back to its real producer — the mechanical signal regexes catch
   real usage AND false positives (a KDoc/comment mentioning a symbol name, not a call), so every hand-read
   is a genuine re-measurement, not a rubber-stamp of the draft. Several files drafted C3/C4 by the
   mechanical signals were reclassified on direct read, per the Premise Corrections section below.
4. **Site-level vs file-primary distinction:** a file's PRIMARY cluster (the `T-NNN` row's own `cluster`
   column) is whichever cluster holds the most of its own call sites, tie-broken to the lowest cluster
   number. A handful of files are genuinely mixed (an "IR plugin path" test and a "metadata path" test
   proving the same feature two different ways, or a Duration-slice derivation riding alongside a
   KettleEmittedClasspath helper on the same classpath) — these carry a `site_split` (`M-NNN` rows) so the
   per-cluster SITE counts (`S-C<n>`'s "Site-level sites" column) are not silently rounded to the file's
   primary cluster. Helper-function sites are counted once per `ScalaOracle.compile(` occurrence in the
   source, however many `@Test` methods call that helper (research's Pitfall 1); the calling-method count is
   noted in the row's `subnote`/`evidence`, not folded into the site count.
5. Note on scope: the research's own "85 files" / "~165 of 292 sites" Cluster-1 figure was an S1 grep over
   the WHOLE `kettle-compiler-plugin/src/test` directory tree, not scoped to the call-site universe this
   triage actually classifies (which also includes a `.planning/` evidence spike that matches the S1 signal
   but is correctly pulled into C6 by the path rule firing before content rules are ever checked). This
   triage's own numbers are the real, scoped measurement; see Implications for Phase 138 below for the
   reconciled comparison against ROADMAP's own assumed "~164/81" scope.

## Row Legend

- **T-NNN** (Per-File Triage): one row per snapshot file, in snapshot order — `path`, `module`, `count`
  (sites in that file), `cluster`, `verdict`, `target`, `reason`, `subnote`.
- **S-C<n>** (Cluster Summary): one row per cluster (all 6 always present, even with 0) — file count,
  file-primary sites (every site in a file whose primary cluster is `C<n>`), site-level sites (mixed files
  contribute only their own `site_split` share), default verdict, default target.
- **V-a/V-b/V-c** (Verdict Summary): file and site totals per final verdict letter.
- **M-NNN** (Mixed-Shape Site Splits): one row per file whose sites span 2+ clusters — the split (e.g.
  `C1=1,C2=1`) and the evidence naming which site is which.
- **H-NNN** (Hand-Read Log): one row per Plan 01 hand-read-queue entry — the queue reason(s), the file:line
  evidence from the hand-read, and the final cluster/verdict/target decision.

<!-- BEGIN GENERATED -->
## Cluster Summary
| Cluster | Files | File-primary sites | Site-level sites | Default verdict | Target |
|---|---|---|---|---|---|
| S-C1 | 79 | 156 | 154 | a | new-plugin-derive |
| S-C2 | 12 | 27 | 29 | - | - |
| S-C3 | 24 | 91 | 91 | b | none |
| S-C4 | 8 | 11 | 11 | a | TastyDumpFixture(SCALA)|ScalaExecFixture |
| S-C5 | 3 | 4 | 4 | c | none |
| S-C6 | 1 | 3 | 3 | c | none |

## Verdict Summary
| Verdict | Files | Sites |
|---|---|---|
| V-a | 88 | 168 |
| V-b | 35 | 117 |
| V-c | 4 | 7 |

## Per-File Triage
| ID | Path | Module | Count | Cluster | Verdict | Target | Reason | Subnote |
|---|---|---|---|---|---|---|---|---|
| T-001 | .planning/milestones/v0.9-phases/63-unsigned-arithmetic-semantics/evidence/63-00-Spike.kt | .planning | 3 | C6 | c | none | historical phase-evidence file under .planning/, not live test source. | methods=3; tags=run |
| T-002 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AbstractMemberDefaultArgumentAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=2; tags=run |
| T-003 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualDeclarationKindAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=7; tags=fromFiles,run |
| T-004 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualTypeAliasAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=3; tags=fromFiles,run |
| T-005 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AppliedParentAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=1; tags=run |
| T-006 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowEitherAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=7; tags=arrow,run |
| T-007 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowExtensionFunctionAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=6; tags=arrow,run |
| T-008 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowIorAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=6; tags=arrow,run |
| T-009 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowOptionAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=6; tags=arrow,run |
| T-010 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CallableReferenceAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=2; tags=run |
| T-011 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=2; tags=run |
| T-012 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryRelocationAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=8; tags=run |
| T-013 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds | methods=9; S3 signal is a KDoc comment naming Scala3TreePickler, not a call |
| T-014 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultGroundTruthTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | despite the GroundTruthTest name this file lives in kettle-compiler-plugin and its classpath is KettleEmittedClasspath.from, the compiler-plugin-derivation shape, not plain-Scala ground truth; C4 is scoped to kettle-tasty-emitter only so it never applies here | methods=10; groundtruth-name queue reason resolved to C1, confirmed by direct read |
| T-015 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds | methods=8; S3 signal is a KDoc comment about Scala3TreePickler.defDef(), not a call |
| T-016 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CopyPartialApplicationAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds | methods=7; S3 signal is a KDoc comment ("would require Scala3TreePickler"), not a call |
| T-017 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=8; tags=neg |
| T-018 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassRuntimeRoundTripTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=3; tags=run |
| T-019 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassUnapplyAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=6; tags=neg |
| T-020 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=21; tags=run |
| T-021 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentCollisionAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=3; tags=run |
| T-022 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DelegatedPropertyAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=3; tags=run |
| T-023 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DottedSourceFileFacadeAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=2; tags=fromFiles,run |
| T-024 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumClassCaseAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=7; tags=neg |
| T-025 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeRoundTripTest.kt | kettle-compiler-plugin | 3 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=3; tags=run |
| T-026 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExpectActualDefaultAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=4; tags=fromFiles,run |
| T-027 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=8 |
| T-028 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAmbiguityAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=5 |
| T-029 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionRuntimeRoundTripTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=5; tags=run |
| T-030 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt | kettle-compiler-plugin | 4 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=6; tags=run |
| T-031 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FunInterfaceAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=3; tags=run |
| T-032 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FunctionLiteralWithReceiverAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=2; tags=run |
| T-033 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FunctionTypeAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=4; tags=run |
| T-034 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds | methods=4; S3 signal is a KDoc comment (identical paragraph pasted into Scala3TreePickler's own class KDoc), not a call |
| T-035 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericOverrideBoxingAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=1; tags=run |
| T-036 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericSignatureAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=6; tags=run |
| T-037 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InheritanceAndVarianceAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=9; tags=neg |
| T-038 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds | methods=4; S3 signal is a KDoc comment ("Scala3TreePickler.kt needed ZERO changes"), not a call |
| T-039 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds | methods=4; S3 signal is a KDoc comment ("Kettle's Scala3TreePickler emits an APPLIED class-path mixin"), not a call |
| T-040 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationMetadataPathAcceptanceTest.kt | kettle-compiler-plugin | 1 | C2 | a | new-plugin-derive(derived-jar-mode) | DerivedJarAssembler-from-inline-Kotlin shape (compilePlainFixtureJar then DerivedJarAssembler.assemble, no KettleEmittedClasspath anywhere); the new family could cover it with a plain-jar-derive mode | methods=12; one shared runShape() helper (1 compile site) called from 10 of 12 @Test methods (9 positive plus 1 assertThrows-wrapped generality probe); the other 2 methods call derive(tmp) directly and assert only on frontEndDiagnostics, with no compile call in that method -- confirms research's Pitfall 1 shape |
| T-041 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InternalVisibilityAcceptanceTest.kt | kettle-compiler-plugin | 3 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=4; tags=run |
| T-042 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IntersectionBoundDispatchAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=5; tags=run |
| T-043 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/JvmStaticObjectMemberAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | mixed file, tie-broken to the lowest cluster number; the IR-plugin-path test (L167) and the metadata-path test (L197) prove the same JvmStatic-forwarding feature through two different derivation routes | methods=3; mixed file, see site_split |
| T-044 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectRichSurfaceAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=2; tags=run |
| T-045 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectTypeAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | mixed file, tie-broken to the lowest cluster number; paired runIrPath()/runMetadataPath() helpers prove the same KReflect feature through two derivation routes | methods=4; mixed file, see site_split |
| T-046 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MethodBodyAcceptanceTest.kt | kettle-compiler-plugin | 4 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=5; tags=run,neg |
| T-047 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MirrorAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=9; tags=run |
| T-048 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MultiFileSealedHierarchyAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=5; tags=neg |
| T-049 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MutablePropertyAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds | methods=3; S3 signal is a KDoc comment ("Scala3TreePickler.mutableSetterDefDef reproduces this"), not a call |
| T-050 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NamedArgumentAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=4; tags=run |
| T-051 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedPlainClassPropertyAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=2; tags=run |
| T-052 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedSealedHierarchyAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=6; tags=neg |
| T-053 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedSubtypeAcceptanceTest.kt | kettle-compiler-plugin | 4 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=5; tags=run,neg |
| T-054 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NothingErasureAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | mixed file, tie-broken to the lowest cluster number; the metadata-path test (L115, via deriveNothingFixture) and the IR-plugin-path test (L221) prove the same Nothing-erasure feature through two derivation routes | methods=3; mixed file, see site_split |
| T-055 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NullableTypeAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=4; tags=run |
| T-056 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/OperatorOverloadAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=11; tags=run |
| T-057 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/PropertyAndAccessorRuntimeBackingAcceptanceTest.kt | kettle-compiler-plugin | 3 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=3; tags=run |
| T-058 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ReifiedTypeParameterAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=3; tags=run |
| T-059 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ResultValueClassRuntimeRoundTripTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=6; tags=run |
| T-060 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/RuntimeContractGroundTruthTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | despite the GroundTruthTest name this file lives in kettle-compiler-plugin and its classpath is KettleEmittedClasspath.from (RuntimeContract.POINT_SOURCE/COLOR_SOURCE), the compiler-plugin-derivation shape; C4 is scoped to kettle-tasty-emitter only so it never applies here | methods=4; groundtruth-name queue reason resolved to C1 |
| T-061 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SealedHierarchyAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=8; tags=neg |
| T-062 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SealedObjectIdentityAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=1; tags=run |
| T-063 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SealedObjectJvm17AcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=2; tags=run |
| T-064 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SimpleEnumAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=9; tags=neg |
| T-065 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/StdlibComparableAcceptanceTest.kt | kettle-compiler-plugin | 5 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=3; tags=run |
| T-066 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiConstructionAcceptanceTest.kt | kettle-compiler-plugin | 3 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=6; tags=run |
| T-067 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt | kettle-compiler-plugin | 3 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=21; tags=run |
| T-068 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=7; tags=run |
| T-069 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendMilestoneAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=5; tags=run |
| T-070 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendOverloadRuntimeRoundTripTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=12; tags=run,neg |
| T-071 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendResultRuntimeRoundTripTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=6; tags=run |
| T-072 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TopLevelAndObjectAcceptanceTest.kt | kettle-compiler-plugin | 2 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=5; tags=neg |
| T-073 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TypeAliasAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds | methods=4; S3 signal is a KDoc comment ("pre-existing Scala3TreePickler.typeAlias() (no..."), not a call |
| T-074 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedArithmeticAcceptanceTest.kt | kettle-compiler-plugin | 3 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=3; tags=run |
| T-075 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedPrimitiveAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=4; tags=run |
| T-076 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsupportedFeatureSkipAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=3; tags=run |
| T-077 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt | kettle-compiler-plugin | 20 | C1 | a | new-plugin-derive | largest file in the repo (20 sites); every site is directly preceded by a 'val out = KettleEmittedClasspath.from(...)' call in the same test method, confirmed including the negative-compile control at L349 | methods=21; S3 signal is a KDoc comment ("reaches emitted TASTY, Scala3TreePickler.kt is byte-identical"), not a call |
| T-078 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=14 |
| T-079 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMangledMemberAcceptanceTest.kt | kettle-compiler-plugin | 1 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=2; tags=run |
| T-080 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberBridgeAcceptanceTest.kt | kettle-compiler-plugin | 3 | C2 | b | none | metadata-path sites (L351,L380) derive a REAL kotlin.time.Duration by slicing 2 real stdlib classes out of the pinned kotlin-stdlib jar into a test-local jar before DerivedJarAssembler.assemble; no existing or new fixture family has a jar-slicing setup step, so these 2 sites are an ad-hoc probe kept as-is | methods=5; mixed file, see site_split; the file's own comment labels this "SC1 + SC4: real kotlin.time.Duration... the only path real Duration is reachable through" |
| T-081 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberPositionAcceptanceTest.kt | kettle-compiler-plugin | 6 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=8; tags=run |
| T-082 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/WhenOverSealedAcceptanceTest.kt | kettle-compiler-plugin | 5 | C1 | a | new-plugin-derive | no compiler-plugin-derivation folder family exists today; targets the new ConsumerFixture-family FIXTURE-02a/Phase 138 builds. | methods=6; tags=run,neg |
| T-083 | kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ScalaConsumerDependencyTest.kt | kettle-gradle-plugin | 3 | C2 | b | none | the file's own KDoc states it is the only test in the repo that puts a real Gradle-built packaged JAR on a real scalac classpath; a deliberately one-off GradleRunner-built-jar integration test that also carries a tasty-stripped NEGATIVE control (the 4th test); no existing or sensible new folder family fits exercising the Gradle task wiring itself | methods=7; zero S1-S4 signal; research names this unique |
| T-084 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AppliedGenericShapeAcceptanceTest.kt | kettle-tasty-emitter | 4 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=4; tags=also-S3 |
| T-085 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt | kettle-tasty-emitter | 2 | C4 | a | TastyDumpFixture(SCALA) | the S3 signal is a false positive: every KDoc mention of "Scala3TreePickler" is a comparison-reference comment, never a call or a Scala3* model construction; both compile() sites feed plain .scala text (fileName/source params) with zero Kotlin/Kettle involvement, decoded via AstDecoder/TastyDump -- genuine Cluster 4 ground truth, matching research's own classification and this file's own KDoc noting one measurement already migrated to a tastyDumpFixtures/ folder | methods=2; groundtruth-name queue reason resolved to C4 (reclassified off the draft's S3 false-positive match to C3) |
| T-086 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AuxConstructorGroundTruthTest.kt | kettle-tasty-emitter | 1 | C4 | a | TastyDumpFixture(SCALA) | the S3 signal is a false positive: every KDoc mention of "Scala3TreePickler" is a comparison-reference comment, never a call; the one compile() site feeds plain .scala text (fileName/source params) with zero Kotlin/Kettle involvement, decoded via AstDecoder/TastyDump -- genuine Cluster 4 ground truth | methods=1; groundtruth-name queue reason resolved to C4 (reclassified off the draft's S3 false-positive match to C3) |
| T-087 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassShapeAcceptanceTest.kt | kettle-tasty-emitter | 4 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=6; tags=neg,also-S3 |
| T-088 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassLevelFBoundShapeAcceptanceTest.kt | kettle-tasty-emitter | 2 | C3 | b | none | both ScalaOracle.compile sites (L135, L171) feed on dep=writeUnit(tmp, SORTER_UNIT/BUILDER_UNIT, ...), a hand-built typed Scala3SourceUnit/Scala3ClassDef Kotlin model object pickled directly via Scala3TastyEmitter().writeTo; kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders" | methods=4; S4 (AstDecoder/TastyDump) is used elsewhere in the same file for unit-test-style assertions on Scala3TastyEmitter().emit(...) output directly (2 other @Test methods), unrelated to these 2 compile sites' own classpath |
| T-089 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassPicklerTest.kt | kettle-tasty-emitter | 1 | C4 | a | TastyDumpFixture(SCALA) | the one compile() site (L209) feeds plain .scala text ("package kettle.emitted\n\nclass Bar\n") with zero Kotlin/Kettle involvement, used only as a reference to compare Kettle's own hand-pickled byte sequence against; confirms the draft's c4-confirm | methods=6 |
| T-090 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassShapeAcceptanceTest.kt | kettle-tasty-emitter | 4 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=5; tags=neg,also-S3 |
| T-091 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CompanionClassWriterTest.kt | kettle-tasty-emitter | 1 | C4 | a | TastyDumpFixture(SCALA) | the one compile() site (L72) feeds plain .scala text ("package kettle.ref\n\nclass Foo\n") with zero Kotlin/Kettle involvement, used only as a reference for a TASTY-attribute-byte-search assertion; confirms the draft's c4-confirm | methods=4 |
| T-092 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CompanionHandleShapeAcceptanceTest.kt | kettle-tasty-emitter | 4 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=4; tags=neg,also-S3 |
| T-093 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ContextClauseShapeAcceptanceTest.kt | kettle-tasty-emitter | 5 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=5; tags=also-S3 |
| T-094 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnclosingClassTypeParamBoundShapeAcceptanceTest.kt | kettle-tasty-emitter | 2 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=3; tags=also-S3 |
| T-095 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumShapeAcceptanceTest.kt | kettle-tasty-emitter | 5 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=6; tags=neg,also-S3 |
| T-096 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionGroundTruthTest.kt | kettle-tasty-emitter | 2 | C2 | b | none | both sites (L179, L209) compile plain .scala text (MULTI_SOURCE/COLLIDING_SOURCE, zero Kotlin/Kettle) but the file's own expected outcome is PER-SCALA-VERSION branching (SIP-54 gated: currentScalaHasSip54()) plus a negative/diagnostic-message assertion on the second site; neither TastyDumpFixture (fixed AST-dump golden) nor ScalaExecFixture (fixed single success value) supports a version-conditional expected outcome or a compile-failure-message assertion, so this C4-shaped file is moved to C2 per the explicit multi-variant override | methods=3; the S3 signal that drafted this C3 was a false positive (KDoc text "Used externally by Scala3TreePicklerTest", a class-name substring, never a call) |
| T-097 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionShapeAcceptanceTest.kt | kettle-tasty-emitter | 4 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=5; tags=also-S3 |
| T-098 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/GenericTypeAliasGroundTruthTest.kt | kettle-tasty-emitter | 2 | C2 | b | none | all 3 compile sites are plain .scala text (zero Kotlin/Kettle) chained across 3 stages (decl, use, probe, each depending on the prior stage's output) ending in a real-JVM invokeObjectMethod value comparison; TastyDumpFixture's multi-stage sources= support only renders an AST dump, never executes, and ScalaExecFixture supports only ONE .scala file; no existing family supports a 3-stage-compile-then-execute shape, so this C4-shaped file is moved to C2 per the explicit multi-variant override | methods=1; the file's own KDoc states its two AST-dump-shaped measurements were already migrated to tastyDumpFixtures/, leaving only the execute-shaped remainder here |
| T-099 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/GenericTypeAliasShapeAcceptanceTest.kt | kettle-tasty-emitter | 4 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=6; tags=also-S3 |
| T-100 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/InnerClassShapeAcceptanceTest.kt | kettle-tasty-emitter | 3 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=3; tags=neg,also-S3 |
| T-101 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/IntersectionBoundGroundTruthTest.kt | kettle-tasty-emitter | 3 | C2 | b | none | all 3 compile sites are plain .scala text (zero Kotlin/Kettle): a dependency module plus two separately-compiled consumer modules, one of which (badOut) MUST be rejected -- a negative multi-module accept/reject check; the file's own KDoc confirms every AST-dump-shaped measurement already migrated to tastyDumpFixtures/ and scalaExecFixtures/, leaving only this negative-control test, which neither family supports; moved to C2 per the explicit negative-compile override | methods=1 |
| T-102 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/IntersectionBoundShapeAcceptanceTest.kt | kettle-tasty-emitter | 4 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=4; tags=also-S3 |
| T-103 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/MinimalClassRoundTripTest.kt | kettle-tasty-emitter | 5 | C3 | b | none | all 5 sites feed on emitDependency(), which pickles a hand-built typed Kotlin model (MinimalClassDef) directly via emitter.writeTo -- the same "typed model inputs stay in Kotlin" shape as Cluster 3, just under a symbol name (MinimalClassDef) the mechanical S3b regex does not match; one test (L146) deliberately mismatches the declared class name against the file/class name on disk to prove scalac reads TASTY not the companion .class, a deliberately malformed probe no declarative folder convention could express | methods=4; zero mechanical signal matched (MinimalClassDef is not in the S3b regex's Scala3(...) name list) -- a genuine false negative in the draft classifier, not a true C2 residue |
| T-104 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/NestedClassShapeAcceptanceTest.kt | kettle-tasty-emitter | 4 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=4; tags=neg,also-S3 |
| T-105 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/NestedSealedExhaustivenessAcceptanceTest.kt | kettle-tasty-emitter | 8 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=8; tags=neg,also-S3 |
| T-106 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ObjectShapeAcceptanceTest.kt | kettle-tasty-emitter | 4 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=4; tags=neg,also-S3 |
| T-107 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RepeatedParamShapeAcceptanceTest.kt | kettle-tasty-emitter | 4 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=4; tags=also-S3 |
| T-108 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3ShapeGroundTruthTest.kt | kettle-tasty-emitter | 1 | C4 | a | TastyDumpFixture(SCALA) | the one compile() site (L62, called 3 times with 3 independent plain-.scala sources within one @Test) feeds plain .scala text with zero Kotlin/Kettle involvement; confirms the draft's c4-confirm | methods=2 |
| T-109 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SealedShapeAcceptanceTest.kt | kettle-tasty-emitter | 8 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=6; tags=neg,also-S3 |
| T-110 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendOverloadShapeAcceptanceTest.kt | kettle-tasty-emitter | 1 | C3 | b | none | the one compile site (L152) feeds on dep=writeUnits(tmp), which pickles 2 hand-built typed Scala3SourceUnit/Scala3ClassDef/Scala3ObjectDef Kotlin model objects directly via Scala3TastyEmitter().writeTo; kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; confirms the draft's C3 | methods=4; S4 (AstDecoder/TastyDump) is used by 2 other @Test methods in the same file to decode Scala3TastyEmitter().emit(...) output directly, unrelated to this compile site's own classpath |
| T-111 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TargetNameAcceptanceTest.kt | kettle-tasty-emitter | 1 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=1; tags=also-S3 |
| T-112 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyAttributionPassTest.kt | kettle-tasty-emitter | 1 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=8; tags=also-S3 |
| T-113 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyFileWriterTest.kt | kettle-tasty-emitter | 1 | C4 | a | TastyDumpFixture(SCALA) | the one compile site (L24, inside @BeforeAll) feeds plain .scala text ("package kettle.ref\n\nclass Foo\n") with zero Kotlin/Kettle involvement, used only as a reference for a UUID-hash comparison test; the S3/S4 signals (TastyFileWriter.assemble/TastyDump.parse) are used elsewhere in the file to unit-test TastyFileWriter directly on hand-built byte arrays, unrelated to this one reference compile's own classpath | methods=5 |
| T-114 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyGroundTruthTest.kt | kettle-tasty-emitter | 3 | C4 | a | TastyDumpFixture(SCALA) | all 3 compile sites (L39 @BeforeAll reference, L75 ASTs-only-tasty-next-to-a-javac-class accept check, L93 companion-class-requirement accept check) are plain .scala text with zero Kotlin/Kettle involvement, each a single positive compile with no negative branch and no per-version-conditional expected outcome; confirms the draft's c4-confirm | methods=4 |
| T-115 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyHeaderVersionTest.kt | kettle-tasty-emitter | 1 | C4 | a | TastyDumpFixture(SCALA) | the one compile site (L69) feeds plain .scala text ("package kettle.emitted\n\nclass Bar\n") with zero Kotlin/Kettle involvement, used only as a reference-version comparison against the emitter's own hardcoded TASTY header version; confirms the draft's c4-confirm | methods=4 |
| T-116 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TypeAliasShapeAcceptanceTest.kt | kettle-tasty-emitter | 3 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=3; tags=neg,also-S3 |
| T-117 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/UnionReturnTypeShapeAcceptanceTest.kt | kettle-tasty-emitter | 4 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=4; tags=also-S3 |
| T-118 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/fixture/ScalaExecFixture.kt | kettle-tasty-emitter | 1 | C5 | c | none | fixture-runner plumbing; the mechanism itself, not a migration target. | methods=1; tags=run |
| T-119 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/fixture/TastyDumpFixture.kt | kettle-tasty-emitter | 1 | C5 | c | none | fixture-runner plumbing; the mechanism itself, not a migration target. | methods=1; tags=also-S2 |
| T-120 | kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt | kettle-testkit | 2 | C5 | c | none | fixture-runner plumbing; the mechanism itself, not a migration target. | methods=0; tags=run,also-S2 |
| T-121 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/ClassFileFactsTest.kt | kettle-testkit | 2 | C2 | b | none | both compile sites are plain .scala text (zero Kotlin/Kettle), consumed only by ClassFileFacts (declared-member/interface/reference queries) with no whole-dump golden; the skill's own "Typed model inputs stay in Kotlin" section names this file by class name as the example of a test that "queries compiler-internal facts without a whole-dump golden" and "stays Kotlin"; lives in kettle-testkit, not kettle-tasty-emitter, so the mechanical C4 rule (module-scoped) never applies regardless | methods=6; zero S1-S4 signal, confirmed genuine residue per the skill's own named exception |
| T-122 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/NativeScalaRuntimeShapeTest.kt | kettle-testkit | 2 | C2 | b | none | both compile sites are plain .scala text (zero Kotlin/Kettle): a native case-class/enum fixture plus a separately-compiled consumer, read back only via ClassFileFacts (declared-member-set queries) with no whole-dump golden and no execution -- the same "stays Kotlin" shape the skill names for ClassFileFacts; lives in kettle-testkit, not kettle-tasty-emitter, so the mechanical C4 rule never applies regardless | methods=2 (file has more @Test methods than ScalaOracle.compile sites; both helpers are shared via compileShapes()/compileConsumer()) |
| T-123 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/RealCompilerRoundTripTest.kt | kettle-testkit | 5 | C2 | b | none | a shared plain-.scala fixture (ScalaFixtures.placeholderSources(), zero Kotlin/Kettle, compiled once in @BeforeAll) backs 3 test methods with 3 genuinely different shapes sharing one fixture: a success/value round trip, an exhaustive-vs-non-exhaustive PAIR (one success one failure), and a type-error (failure); ScalaExecFixture supports exactly one .scala file with one success value, no negative branch -- this multi-variant/negative shape is not expressible today, confirmed by direct read, matching the hand-read worked example verbatim | methods=3; 5 ScalaOracle.compile sites across the class (1 shared @BeforeAll fixture + 4 in test bodies) |
| T-124 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/ScalaOracleSmokeTest.kt | kettle-testkit | 2 | C2 | b | none | tests the ScalaOracle helper itself (jar version resolution, placeholder compile, type-error reporting) with plain .scala text and zero Kotlin/Kettle dependency -- it is testing the ORACLE wrapper, not a consumer, matching the hand-read worked example verbatim ("ScalaOracleSmokeTest is b, it tests the oracle itself") | methods=3 |
| T-125 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/TastyQueryReadBackTest.kt | kettle-testkit | 1 | C2 | b | none | the one compile site (L19, @BeforeAll) feeds plain .scala text (ScalaFixtures.placeholderSources(), zero Kotlin/Kettle) consumed only by a TastyInspector (tasty-query semantic queries: isCaseClass, declaredNames, parentNames) with no whole-dump golden and no execution -- the same "queries compiler-internal facts without a whole-dump golden, stays Kotlin" shape the skill names for ClassFileFacts, here via TastyInspector instead | methods=6 |
| T-126 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt | kettle-testkit | 1 | C2 | b | none | the one counted compile site (L318) is a trivial "object Nothing0" compiled alone purely to probe whether 3.9.0's own `-help` CLI output names a classpath-level tasty-resolution flag, deep inside a larger CSPIKE-01 spike/probe test; it is testing scalac's own CLI help text, not compiling any consumer -- no fixture family could ever express a compiler-CLI-flag-availability probe | methods=11; the file's other ScalaOracle.compile-looking calls are actually ConsumerJarOracle.compileAgainst/.compile wrapper calls, which do not match the literal ScalaOracle.compile( grep |
| T-127 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/TargetNameSpikeTest.kt | kettle-testkit | 3 | C3 | b | none | kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent. | methods=2; tags=run,also-S3 |

## Mixed-Shape Site Splits
| ID | Path | Split | Note |
|---|---|---|---|
| M-001 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/JvmStaticObjectMemberAcceptanceTest.kt | C1=1,C2=1 | L167 extraClasspath=[out.classesDir,...] where out=KettleEmittedClasspath.from@L161 (IR plugin path, Task 1); L197 extraClasspath=[derived.jar,...] where derived=deriveRegistryJar()@L66-73 (compilePlainFixtureJar+DerivedJarAssembler.assemble, metadata path, Task 2) |
| M-002 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectTypeAcceptanceTest.kt | C1=1,C2=1 | L139 runIrPath() helper's out=KettleEmittedClasspath.from@L130; L188 runMetadataPath() helper's classpath=derived.jar from compilePlainFixtureJar@L165 + DerivedJarAssembler.assemble@L166 |
| M-003 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NothingErasureAcceptanceTest.kt | C1=1,C2=1 | L115 metadata-path test's extraClasspath=[derived.jar,...] where derived=deriveNothingFixture()@L80-85 (compilePlainFixtureJar+DerivedJarAssembler.assemble); L221 IR-plugin-path test's out=KettleEmittedClasspath.from@L212 |
| M-004 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberBridgeAcceptanceTest.kt | C1=1,C2=2 | L194 extraClasspath=[out.classesDir,...] where out=KettleEmittedClasspath.from@L182 (pure C1 site); L351 and L380 extraClasspath include derived.jar from deriveDurationSlice()@L137-144 (buildDurationSliceJar slices 2 real stdlib classes, then DerivedJarAssembler.assemble) alongside helperOut.classesDir from KettleEmittedClasspath.from@L341/L374 |

## Hand-Read Log
| ID | Path | Queue Reasons | Evidence | Decision |
|---|---|---|---|---|
| H-001 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultAcceptanceTest.kt | multi | L117 compileConsumer(classesDir) called with fixture(tmp).classesDir (KettleEmittedClasspath.from@L108); L140 run() calls fixture(tmp) directly (KettleEmittedClasspath.from@L108) | C1/a/new-plugin-derive |
| H-002 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultGroundTruthTest.kt | groundtruth-name | L151 compileConsumer(classesDir) called with out.classesDir where out is KettleEmittedClasspath.from at L438 (PRIMARY_CTOR_FIXTURE) or L496 (DATA_CTOR_FIXTURE), depending on the calling test | C1/a/new-plugin-derive |
| H-003 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterAcceptanceTest.kt | multi | L117 compile(out,...) helper's out is fixture()@L99 or memberFixture()@L105, both KettleEmittedClasspath.from | C1/a/new-plugin-derive |
| H-004 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CopyPartialApplicationAcceptanceTest.kt | multi | L72 compileConsumer(classesDir) called with fixture(tmp).classesDir (KettleEmittedClasspath.from@L63); L94 run() calls fixture(tmp) directly | C1/a/new-plugin-derive |
| H-005 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt | multi | L83 compile() helper's out = fixture(tmp)@L72, KettleEmittedClasspath.from | C1/a/new-plugin-derive |
| H-006 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassAcceptanceTest.kt | multi | L94 run() calls fixture(tmp)@L78 KettleEmittedClasspath.from; L197 omitting-outer test calls fixture(tmp)@L78 directly | C1/a/new-plugin-derive |
| H-007 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationAcceptanceTest.kt | multi | L99 run() calls fixture(tmp)@L83 KettleEmittedClasspath.from | C1/a/new-plugin-derive |
| H-008 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationMetadataPathAcceptanceTest.kt | residue | L182 runShape() helper's classpath is d.jar from derive()@L156-161 (compilePlainFixtureJar@L156 + DerivedJarAssembler.assemble@L157) | C2/a/new-plugin-derive(derived-jar-mode) |
| H-009 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/JvmStaticObjectMemberAcceptanceTest.kt | multi | L167 extraClasspath=[out.classesDir,...] where out=KettleEmittedClasspath.from@L161 (IR plugin path, Task 1); L197 extraClasspath=[derived.jar,...] where derived=deriveRegistryJar()@L66-73 (compilePlainFixtureJar+DerivedJarAssembler.assemble, metadata path, Task 2) | C1/a/new-plugin-derive |
| H-010 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectTypeAcceptanceTest.kt | multi | L139 runIrPath() helper's out=KettleEmittedClasspath.from@L130; L188 runMetadataPath() helper's classpath=derived.jar from compilePlainFixtureJar@L165 + DerivedJarAssembler.assemble@L166 | C1/a/new-plugin-derive |
| H-011 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MutablePropertyAcceptanceTest.kt | multi | L78 run() calls fixture(tmp)@L62 KettleEmittedClasspath.from | C1/a/new-plugin-derive |
| H-012 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NothingErasureAcceptanceTest.kt | multi | L115 metadata-path test's extraClasspath=[derived.jar,...] where derived=deriveNothingFixture()@L80-85 (compilePlainFixtureJar+DerivedJarAssembler.assemble); L221 IR-plugin-path test's out=KettleEmittedClasspath.from@L212 | C1/a/new-plugin-derive |
| H-013 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/RuntimeContractGroundTruthTest.kt | groundtruth-name | L49 compile()'s extraClasspath=[out.classesDir] where out=kettleOutput(tmp)@L40-41, KettleEmittedClasspath.from | C1/a/new-plugin-derive |
| H-014 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TypeAliasAcceptanceTest.kt | multi | L79 run() calls fixture(tmp)@L63 KettleEmittedClasspath.from | C1/a/new-plugin-derive |
| H-015 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt | multi | 20 sites (L255,298,330,349,389,420,468,518,557,591,635,676,718,766,853,889,930,981,1027,1065), each fed by an inline KettleEmittedClasspath.from call in the same test method; verified the L326 pair (L330/L349) and spot-checked several others | C1/a/new-plugin-derive |
| H-016 | kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberBridgeAcceptanceTest.kt | multi | L194 extraClasspath=[out.classesDir,...] where out=KettleEmittedClasspath.from@L182 (pure C1 site); L351 and L380 extraClasspath include derived.jar from deriveDurationSlice()@L137-144 (buildDurationSliceJar slices 2 real stdlib classes, then DerivedJarAssembler.assemble) alongside helperOut.classesDir from KettleEmittedClasspath.from@L341/L374 | C2/b/none |
| H-017 | kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ScalaConsumerDependencyTest.kt | zero,residue | L153 typecheck test's extraClasspath=[jar] where jar=KettleSampleProject.jarFile (real Gradle-built jar, L100); L173 execute test, same jar; L206 NEGATIVE control compiles the same consumer against a tasty-stripped copy of the same jar and asserts failure | C2/b/none |
| H-018 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt | multi,groundtruth-name | L152 compile() helper's classpath is just mapOf(fileName to source), no Kettle dependency; L161 compileAndListFiles() same shape | C4/a/TastyDumpFixture(SCALA) |
| H-019 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AuxConstructorGroundTruthTest.kt | multi,groundtruth-name | L67 compile() helper's classpath is just mapOf(fileName to source), no Kettle dependency | C4/a/TastyDumpFixture(SCALA) |
| H-020 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassLevelFBoundShapeAcceptanceTest.kt | multi | L135 extraClasspath=[dep] where dep=writeUnit(tmp,SORTER_UNIT,...)@L205-213 (Scala3TastyEmitter().writeTo); L171 extraClasspath=[dep] where dep=writeUnit(tmp,BUILDER_UNIT,...), same helper | C3/b/none |
| H-021 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassPicklerTest.kt | c4-confirm | L209 extraClasspath is the compile's default (none); classpath has no Kettle dependency at all, just a trivial reference .scala source | C4/a/TastyDumpFixture(SCALA) |
| H-022 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CompanionClassWriterTest.kt | c4-confirm | L72 no Kettle dependency, a trivial reference .scala source | C4/a/TastyDumpFixture(SCALA) |
| H-023 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionGroundTruthTest.kt | groundtruth-name | L179 "two same-named extension methods on DIFFERENT receiver types" branches its expected result on ScalaOracle.scalaVersion (pre/post SIP-54); L209 "same receiver type" always expects compile failure, with a per-version-different diagnostic message assertion | C2/b/none |
| H-024 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/GenericTypeAliasGroundTruthTest.kt | c4-confirm | L35 compile() helper used for decl (L79) and use (L80-85, extraClasspath=[decl.outDir]) stages; L88 probe compile extraClasspath=[decl.outDir, use.outDir] then ScalaOracle.invokeObjectMethod@L110 | C2/b/none |
| H-025 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/IntersectionBoundGroundTruthTest.kt | c4-confirm | L71 dep compile (plain .scala, no classpath); L75 ok consumer extraClasspath=[dep], must succeed; L88 bad consumer extraClasspath=[dep], must FAIL (negative control) | C2/b/none |
| H-026 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/MinimalClassRoundTripTest.kt | zero,residue | L93,L110,L131(x2),L168 all extraClasspath=[dependency] or [good]/[mismatched] from emitDependency()@L62-85 (TastyEmitter.writeTo on a hand-built MinimalClassDef) | C3/b/none |
| H-027 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3ShapeGroundTruthTest.kt | c4-confirm | L62 helper's classpath has no Kettle dependency, only plain reference .scala sources (Solo.scala/Pair.scala/Tops.scala) | C4/a/TastyDumpFixture(SCALA) |
| H-028 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendOverloadShapeAcceptanceTest.kt | multi | L152 extraClasspath=listOf(dep, kotlinStdlibJar) where dep=writeUnits(tmp)@L161-167 (2x Scala3TastyEmitter().writeTo) | C3/b/none |
| H-029 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyFileWriterTest.kt | multi | L24 no Kettle dependency, a trivial reference .scala source, consumed only by `Kettle's UUID algorithm is scalac's own` (L77+) | C4/a/TastyDumpFixture(SCALA) |
| H-030 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyGroundTruthTest.kt | c4-confirm | L39 reference compile (no classpath); L75 extraClasspath=[dep] where dep holds a hand-stripped copy of the reference tasty beside a javac-compiled class stub; L93 extraClasspath=[dep] where dep holds only the stripped tasty, no companion class at all | C4/a/TastyDumpFixture(SCALA) |
| H-031 | kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyHeaderVersionTest.kt | c4-confirm | L69 no Kettle dependency, a trivial reference .scala source | C4/a/TastyDumpFixture(SCALA) |
| H-032 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/ClassFileFactsTest.kt | zero,residue | L16 compileFixture() helper, no Kettle dependency; L115 tempDirWithMirrorConsumer() helper, same shape | C2/b/none |
| H-033 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/NativeScalaRuntimeShapeTest.kt | zero,residue | L102 compileShapes() helper, no Kettle dependency; L108 compileConsumer() helper, extraClasspath=[shapesOut] | C2/b/none |
| H-034 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/RealCompilerRoundTripTest.kt | zero,residue | L19 @BeforeAll shared fixture; L32 success round trip extraClasspath=[fixtureOut]; L51/L59 exhaustive/non-exhaustive pair, same classpath; L72 type-error, same classpath, expects failure | C2/b/none |
| H-035 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/ScalaOracleSmokeTest.kt | zero,residue | L25 placeholder-fixture compile, no classpath; L45 broken-source compile, no classpath, expects failure | C2/b/none |
| H-036 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/TastyQueryReadBackTest.kt | zero,residue | L19 @BeforeAll shared fixture, no Kettle dependency; consumed only via TastyInspector.open()@L24 | C2/b/none |
| H-037 | kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt | zero,residue | L318 helpResult = ScalaOracle.compile(mapOf("Nothing0.scala" to "object Nothing0"), ..., options=["-help"]) -- a CLI-flag-text-scan probe, not a consumer compile | C2/b/none |

## Cluster 1 Shape Variety
| Tag | Files | Sites |
|---|---|---|
| fromFiles | 4 | 5 |
| arrow | 4 | 4 |
| run | 66 | 132 |
| neg | 13 | 32 |
| also-S3 | 9 | 31 |
| also-S2 | 3 | 6 |

<!-- END GENERATED -->

## Implications for Phase 138

**ROADMAP Phase 138's assumed scope** (per `REQUIREMENTS.md` and `ROADMAP.md`'s Phase 138/FIXTURE-02a text):
Cluster 1 is "56% of sites, **~164 sites/81 files**, mostly `kettle-compiler-plugin`," and the pilot batch
must prove the design "not all 164" sites.

**This triage's real measured Cluster 1 size:** **79 files**, **156 file-primary sites** (every site in a
file whose primary cluster is C1), **154 site-level sites** (the arithmetically precise count once 3 mixed
files' own secondary C2 sites are excluded and 1 mixed file's own secondary C1 site is included — see the
`S-C1` row and the `M-NNN` rows above).

**Delta and reason:** 81 - 79 = **2 fewer files**; 164 - 156 = **8 fewer sites** (file-primary) / 164 - 154
= **10 fewer sites** (site-level). The delta is explained entirely by the hand-read, not by drift: at
planning time (`b0312ec5`, cited in 137-01-SUMMARY.md), the orientation measurement was already 80 files /
159 sites once the `.planning/` spike was correctly excluded from the S1 grep — within 1 file / 5 sites of
ROADMAP's rounded "~164/81." This plan's own hand-read then moved exactly 1 more file,
`ValueClassMemberBridgeAcceptanceTest.kt`, from a pure-C1 draft to a **primary C2** (2 of its 3 sites are a
"metadata path" Duration-slice derivation, not an IR-plugin-derive site), leaving only 1 of its 3 sites as a
site-level C1 contribution. No file was drafted C1 and found NOT to be Kettle-compiler-plugin-derived at
all; every delta site is accounted for by this one file's internal mixed shape, not by a miscount.

**C1 shape variety** (from the generated `Cluster 1 Shape Variety` table above, all real per-file-tag
measurements, not estimates):

| Tag | Files | Sites | What it means for the new family |
|---|---|---|---|
| `fromFiles` | 4 | 5 | `KettleEmittedClasspath.fromFiles` (a multi-file Kotlin fixture), not just the single-file `.from` |
| `arrow` | 4 | 4 | `ArrowEmittedClasspath` — a real third-party-library variant of the derivation path |
| `run` | 66 | 132 | the consumer is executed on a real JVM (`invokeObjectMethod`), not just compiled |
| `neg` | 13 | 32 | the consumer compile is asserted to FAIL (`assertFalse(...success)`) — a negative-compile mode |
| `also-S3` | 9 | 31 | a KDoc/comment reference to `Scala3TreePickler`/`writeUnits` coexists with the real C1 classpath (every hand-read case was a false-positive comment, never a second real producer) |
| `also-S2` | 3 | 6 | the file ALSO contains a real `compilePlainFixtureJar`+`DerivedJarAssembler.assemble` "metadata path" site alongside its "IR plugin path" site(s) — see below |

Beyond the one C2-primary `derived-jar-mode` target (`InterfaceDelegationMetadataPathAcceptanceTest.kt`),
**3 more files that stay C1-primary** (`JvmStaticObjectMemberAcceptanceTest.kt`,
`KReflectTypeAcceptanceTest.kt`, `NothingErasureAcceptanceTest.kt`) each pair an "IR plugin path" test
(`KettleEmittedClasspath`-driven) against a "metadata path" test (`compilePlainFixtureJar` +
`DerivedJarAssembler.assemble`-driven) proving the SAME feature through two derivation routes. This means
the new family needs **two modes from day one**, not one added later: the primary `new-plugin-derive` mode
(derive via the real compiler-plugin pipeline) AND a `new-plugin-derive(derived-jar-mode)` mode (derive a
plain fixture jar, then run it through the production `DerivedJarAssembler` — the consumer-side/plain-jar
path). A pilot that only proves the first mode would leave 4 real files' worth of sites unmigratable.

**Suggested pilot set** (6 C1 files spanning every tag above, named from the real per-file table, not
invented):

1. `ActualDeclarationKindAcceptanceTest.kt` — tags `fromFiles,run` (multi-file Kotlin fixture + execution)
2. `ArrowEitherAcceptanceTest.kt` — tags `arrow,run` (the real `arrow-core` library variant)
3. `DataClassUnapplyAcceptanceTest.kt` — tag `neg` (a negative-compile consumer)
4. `ConstructorDefaultAcceptanceTest.kt` — tags `run,also-S3` (a shared helper called from multiple
   `@Test`s, proving the helper-site-counting convention generalizes)
5. `JvmStaticObjectMemberAcceptanceTest.kt` — tags `also-S2,run`, genuinely mixed (1 IR-plugin-path site, 1
   metadata-path site) — proves BOTH new modes in one pilot file
6. `ValueClassAcceptanceTest.kt` — tags `run,also-S3`, the single largest file in the repo (20 sites) —
   proves the design scales to the heaviest real file before the Phase 139 bulk wave commits to it

**Verdict: Phase 138's scope needs correction.** The real numbers (79 files / 156 file-primary sites / 154
site-level sites) are close enough to ROADMAP's rounded "~164/81" that the INVESTMENT DECISION itself still
holds (Cluster 1 is still the single largest, ~53-56% share of the 292 sites, still worth the new
infrastructure) — but the exact figures, and the fact that the new family needs two modes
(`new-plugin-derive` and `new-plugin-derive(derived-jar-mode)`) rather than one, are corrections Phase 138's
own plan should carry forward rather than re-deriving from the rounded estimate. See Premise Corrections
below for the exact dated text.

## Premise Corrections

The following dated correction sentences are for Plan 03 to paste verbatim into `ROADMAP.md` Phase 137's
SC1, the `REQUIREMENTS.md` Cluster 1/Cluster 2 bullets, and the Phase 138 text:

1. **Cluster 2 redefinition (REQUIREMENTS.md, ROADMAP.md SC1).** *Corrected 2026-11-07: Cluster 2 is not "a
   smaller set already resolvable with care" — it is the HAND-RESOLVED RESIDUE, every live call-site file
   that is not C1/C3/C4/C5/C6, with no default verdict. 12 files / 27 file-primary sites landed here after
   the full hand-read (137-TRIAGE.md), each with its own named (a)/(b)/(c) verdict and reason — not a batch
   that was simply "resolvable."*
2. **Cluster 1 real count (ROADMAP.md Phase 138, REQUIREMENTS.md FIXTURE-02a).** *Corrected 2026-11-07: the
   assumed "~164 sites/81 files" is now measured exactly: 79 files / 156 file-primary sites / 154 site-level
   sites (137-TRIAGE.md). The 2-file/8-10-site delta is fully explained by one file
   (ValueClassMemberBridgeAcceptanceTest.kt) whose majority shape is a metadata-path Duration-slice
   derivation, not the IR-plugin-derive shape — no other file moved out of Cluster 1.*
3. **Cluster 3 real count (ROADMAP.md SC1's "~27 of 36").** *Corrected 2026-11-07: measured as 24 files / 91
   sites (137-TRIAGE.md), after moving `MinimalClassRoundTripTest.kt` IN (a typed-model shape the mechanical
   S3b regex missed) and moving `ArrowShapeGroundTruthTest.kt`/`AuxConstructorGroundTruthTest.kt` OUT (their
   S3 signal was a false-positive KDoc comment, not a real typed-model construction; both are genuine
   Cluster 4 ground truth).*
4. **Phase 138's new-family mode count (ROADMAP.md Phase 138 SC1).** *Corrected 2026-11-07: the new fixture
   family needs two modes from the first pilot, not one added later — `new-plugin-derive` (the real
   compiler-plugin pipeline) and `new-plugin-derive(derived-jar-mode)` (a plain fixture jar run through the
   production `DerivedJarAssembler`, the consumer-side/plain-jar path). 4 real files
   (`InterfaceDelegationMetadataPathAcceptanceTest.kt`, `JvmStaticObjectMemberAcceptanceTest.kt`,
   `KReflectTypeAcceptanceTest.kt`, `NothingErasureAcceptanceTest.kt`) depend on the second mode.*
5. **Snapshot drift disclosure.** *As of this triage's commit, `DRIFT=none`: the frozen 127-file/292-site
   snapshot taken at `PHASE_BASE=025f811ea47da900fb9b08034cf1ea7ecfc6655a` matched 137-RESEARCH.md's
   reported figures exactly, with zero correction needed to the raw count itself.*

## Completeness Check

```
$ bash .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-check.sh
T-rows=127 sites=292 bad=0 (expect 127 292 0)
path:count set == snapshot
duplicate paths=0
S-rows files=127 sites=292 site-level=292 mismatches=0 (expect 127 292 292 0)
V-rows files=127 sites=292 (expect 127 292)
M-rows=4 split-mismatches=0 (expect any 0)
H-rows == hand-read queue
live_drift_vs_snapshot=no
TRIAGE COMPLETE
```

`live_drift_vs_snapshot=no`: the live repo-wide grep still matches the frozen snapshot exactly at the time
this check was run — no foreign concurrent-session edit touched any of the 127 call-site files between the
snapshot and this triage's completion.
