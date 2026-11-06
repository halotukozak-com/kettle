# Requirements: Kettle — v2.11 Idiomatic-Kotlin & Readability Refactor II

**Defined:** 2026-11-05
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency — whether built with Kettle
(compiler-plugin path) or simply published as a plain jar (consumer-side path) — and `scalac` resolves and
typechecks it directly from Kettle-generated TASTY, with no Java-interop fallback needed. v2.11 adds no new
derivation capability; it continues v2.10's refactor/cleanup line of work (idiomatic Kotlin, smaller
functions, less duplication, fewer/shorter comments) against the engine that already validates that bar,
based on two parallel measurement audits (`.planning/research/v2.11-cleanup-audit-A.md`,
`v2.11-cleanup-audit-B.md`) run fresh at kickoff.

## v1 Requirements

Requirements for this milestone. Each maps to roadmap phases. The `kettle-tasty-emitter/src/main/kotlin/
dev/kettle/emitter/{classfile,asm}/` exclusion noted at kickoff (an uncommitted, concurrent-session
ASM-library migration) was lifted 2026-11-05: the user confirmed that session was their own and no longer
running, and asked for it to be finished. The migration (ASM-wrapper classes moved into a
`dev.kettle.emitter.asm` subpackage, call sites updated) was completed, tested (`kettle-tasty-emitter:test`
740/0, `kettle-compiler-plugin`'s 2 affected tests), and committed (`9f3fe0e7`, `e3b6322f`, `c97b1f8d`,
`40e4207a`) — including fixing one real regression the mechanical `listOf(X)` -> `[X]` codemod introduced
(`EnumRuntimeBackingTest.kt`'s `Path`-is-`Iterable<Path>` overload ambiguity). This directory is no longer
off-limits for later phases in this milestone.

### Duplication (DEDUP)

- [x] **DEDUP-01**: `AnnotationNode.value`/`annotationValue` extraction logic (9 occurrences across 8 files:
  `MetadataFixtures.kt:33`, `MetadataReader.kt:63` [production], `PerUnitEmissionRobustnessTest.kt:209`,
  `ActualTypeAliasFixtureHygieneTest.kt:31`, `MultiFileClassGroundTruthTest.kt:41`,
  `ContextReceiverTypesMeasurementTest.kt:28`, `KotlinxDatetimeConsumerProofTest.kt:40`,
  `MultiFileFacadeFixtureTest.kt:38`) consolidated into one shared helper reused by all call sites.
- [x] **DEDUP-02**: `METADATA_DESC` constant (duplicated verbatim in 11 files) consolidated into a single
  shared constant.
- [x] **DEDUP-03**: `jvmOwnerIsStatic` field declaration (duplicated at `Scala3Tree.kt:340,469`;
  the check logic itself is NOT duplicated — only 1 real use site, `FunctionMapping.kt:496`) consolidated to
  one declaration. Closed as: contract declared once on sealed interface `Scala3JvmBackedMember` (two
  KDoc-less override vals remain, required by Kotlin data-class constructors).
- [x] **DEDUP-04**: `URLClassLoader(` construction (23 sites across 14 files) routed through the existing,
  currently-unused shared `InMemoryClassLoader.kt` helper. Scope corrected 2026-11-05: 21 real sites / 15
  files (not 23/14); 14 sites / 11 files plus `InMemoryClassLoader.kt` routed through kettle-util's
  `urlClassLoaderOf`; 6 sites / 3 files in the concurrent ASM-migration zone deferred (see
  phases/123-test-fixture-production-duplication-cleanup/deferred-items.md).
- [x] **DEDUP-05**: The JUnit5-class-level-parallelism Gradle probe block, duplicated verbatim in
  `kettle-mapper/build.gradle.kts:27-36`, `kettle-metadata-frontend/build.gradle.kts:34-43`, and
  `kettle-model/build.gradle.kts:25-34` (10-line block, at PHASE_BASE), consolidated into one shared `buildSrc`
  convention/function.
- [x] **DEDUP-06**: The toolchain-launcher line duplicated in `kettle-runtime/build.gradle.kts:68` and
  `kettle-coroutines-runtime/build.gradle.kts:85` consolidated the same way.
- [x] **DEDUP-07**: `ModuleMapping.kt`'s 6 sites (`:104,132,186,335,358,382`) that re-derive
  `"$pkg.${facade.simpleName}.$x"` instead of reusing the already-available `facade.fullName` rewritten to
  reuse it.
- [x] **DEDUP-08**: The package/simple-name join logic
  (`if (packageName == null) simpleName else NES("$packageName.$simpleName")`), independently reimplemented
  5-6 times across `Scala3Tree.kt:676,794,841`, `KotlinDecls.kt:94,549`, and `MinimalClassDef.kt:16`,
  consolidated into one shared helper.

### Comment hygiene (COMMENT)

- [x] **COMMENT-01**: Comment count and length reduced at the 15 cited worst-offender sites — GSD
  phase/plan-citation strings baked into `kettle-gradle-plugin`'s spike tests (e.g.
  `MillClasspathOverrideProbeTest.kt:64,147,153,170`) and verbose prose in `kettle-testkit`'s consumer-proof
  tests (e.g. `Http4kConsumerProofTest.kt:72,204-205,309`) — per `kettle-code-comment-hygiene`: keep only the
  non-obvious "why", strip phase/plan/requirement-ID citations and refactor-history phrasing.

### Callback-hell reduction (CALLBACK)

- [x] **CALLBACK-01**: `ClassFileFacts.kt`'s `referencesFrom` (lines 133-176; 6-7-level nested ASM
  double-visitor, class-visitor returning an anonymous method-visitor) decomposed into named helper
  functions so no single scope holds more than one anonymous-object override.
- [x] **CALLBACK-02**: `ClassFileFacts.kt`'s `readAll` (lines 118-127; 3-level `buildMap{}`/`use{}`/`forEach{}`
  nesting) simplified to reduce the scope-function stack.
- [x] **CALLBACK-03**: `KotlinJarClassifier.kt`'s `isKotlinRuntimeJar` (lines 61-77; 3-level nested
  `use{}`/`use{}`/`any{}` plus two sibling `any{}` calls joined by `||`) restructured so each boolean branch
  is readable independently.
- [x] **CALLBACK-04**: `DerivedJarAssembler.kt`'s `assembleFromModule` COPY-FIRST explode block (lines 90-111;
  nested `ZipFile.use{}` / `getInputStream.use{}` around a `for`/`if`/`else`) flattened or extracted into a
  named helper.
- [x] **CALLBACK-05**: `ModuleMapping.kt`'s `migrateMethods` (lines 169-202 at PHASE_BASE; `for`/`if`/`buildList{}`/`for`/
  `if`-`else`/`context{}` nesting) extracted into a named helper to flatten the control flow.

### requireNotNull / !! / require() modeling-gap audit (INVARIANT)

- [x] **INVARIANT-01**: `Scala3TypeRef` (`kettle-model/.../Scala3Tree.kt:41-70` at `PHASE_BASE`) — which
  encoded 3-4 mutually exclusive variants (top-level package-rooted, type-parameter, owner-qualified
  nested, alias) as one flat data class with nullable fields plus 4 `require()`s in its own `init {}` — is
  now a sealed hierarchy (`TopLevel`/`TypeParam`/`Nested`/`Alias`, `PackageRooted` shared by TopLevel/
  Alias) per `kotlin-invariant-sealed-hierarchy`, with a validating companion `operator fun invoke` flat-
  shape factory preserving existing construction call sites. Structurally eliminated all 5
  `ref.packageName!!` / `owner.packageName!!` sites, measured at `Scala3TreePickler.kt:1294,1299,1308,1386,1631`
  at `PHASE_BASE` (the research's original `:1311,1316,1325,1403,1643` had drifted stale; `:1631` turned
  out to unwrap `Scala3ClassDef.packageName`, not a `Scala3TypeRef` field, closed via `Scala3ClassDef.selfRef()`
  reusing the shared `qualifier()` helper rather than by touching `Scala3TypeRef` itself). Two-worktree
  before/after gate (`125-GATE-EVIDENCE.md`) proved zero behavior change: kettle-mapper and
  kettle-tasty-emitter byte-identical per-testcase (445/445, 740/740), kettle-model identical plus exactly
  the 6 disclosed new pure-addition tests, 5 downstream modules compile clean, warnings not increased.
  Validated 2026-11-05.
- [x] **INVARIANT-02**: `Scala3TastyEmitter.kt:99`'s bare `requireNotNull(unit.objectDef)` (the one
  `requireNotNull` site with no explanatory message among 7 total) given either a named reason or
  restructured through a small helper that documents the module-class-path-implies-objectDef invariant once.
- [x] **INVARIANT-03**: `NestedClassRouting.kt:187`'s `innerRefusalReason(this, bad)!!` — recomputed a second
  time after the same call already gated the `filter` above it — replaced with a single captured value (e.g.
  `.mapNotNull`), removing both the bare `!!` and the duplicate computation.
- [x] **INVARIANT-04**: `VarargOverloadDisambiguation.kt:110 (at PHASE_BASE)`'s `d.varargElementInternalName!!` (same
  recompute-after-filter shape) replaced with a captured non-null value at the point of knowledge.
- [x] **INVARIANT-05**: `Scala3TypeMapping`'s two sibling nullable-returning functions
  (`unrepresentableReason`/`unrepresentableConstruct`), whose agreement is enforced only by KDoc convention,
  merged into one function returning a single nullable `UnrepresentableInfo(construct, reason)`-shaped
  value, removing the bare `!!` at `FunctionMapping.kt:226` and `KotlinToScala3Mapper.kt:163`.

### Semantic-helper-over-raw-check sweep (HELPER)

- [x] **HELPER-01**: `FunctionMapping.kt:610 (at PHASE_BASE)`'s `val isUnaryAlias = aliasName.startsWith("unary_")` (preceded
  by an explanatory comment on Scala 3's prefix-unary convention) extracted into a named extension property
  (e.g. `isUnaryOperatorAliasName`) matching the project's established `is*`-extension-property house style
  (`AsmAccessFlags.kt`'s `MethodNode.isStatic`, `Scala3Tree.kt`'s `NonEmptyString.isConstructor`). Confirmed
  by a repo-wide sweep (audit B) to be the **only** remaining instance of this anti-pattern shape in main
  source — no other sites are in scope for this requirement.

### Build hygiene (BUILD)

- [x] **BUILD-01**: `buildSrc/src/main/kotlin/DeriveKettleJar.kt`'s custom task annotated `@CacheableTask`
  (missing gap found during the v2.11 test-speed follow-up research; the task otherwise already qualifies
  for build-cache reuse).

### Decomposition (DECOMP)

- [x] **DECOMP-01**: `RuntimeBackingPass.kt`'s single 385-line, 10-nesting-level `run()` function
  (12 sealed-subtype branches -- corrected 2026-11-06 from 11 --, each needing extraction into its own
  private function) — lives inside `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/`.
  Unblocked 2026-11-05: the directory's concurrent-session ASM-wrapper migration (the blocker that
  deferred this to v2) is now finished and committed (`9f3fe0e7`, `e3b6322f`, `c97b1f8d`, `40e4207a`).
  Re-measure line/branch counts fresh at kickoff — they may have shifted during the migration.

## v2 Requirements (Blocked / Deferred)

Acknowledged but not actionable this milestone — tracked for whenever their blocker clears.

### Structural sibling of INVARIANT-01

- **INVARIANT-06**: `KTypeRef` (`kettle-model/.../KotlinDecls.kt:86-91`) carries the same nullable-field
  tagged-union shape as `Scala3TypeRef`, on a smaller scale. Deferred pending the outcome of INVARIANT-01 —
  apply the same sealed-hierarchy treatment only after that pattern is validated on the larger type.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| Fixture-description boilerplate dedup | Already resolved — `FixtureDescription.kt` exists and is in use repo-wide; audit A confirmed no remaining duplication of this shape. |
| The `require()` sites in `Scala3Tree.kt` (~53) / `KotlinDecls.kt` (~16) data-class `init{}` blocks, beyond the `Scala3TypeRef`/`KTypeRef` clusters | Audit B confirmed these are legitimate cross-field invariant guards (name-uniqueness, non-negative line numbers, parameter-clause consistency) — not a single either/or choice, not practically eliminable via sealed typing. |
| Re-running GSD's standard 4-domain domain research | This is a pure internal refactor/cleanup milestone against an already-validated engine, matching v2.10's own precedent of using targeted measurement agents instead. |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| DEDUP-01 | 123 | Complete |
| DEDUP-02 | 123 | Complete |
| DEDUP-03 | 124 | Complete |
| DEDUP-04 | 123 | Complete |
| DEDUP-05 | 128 | Complete |
| DEDUP-06 | 128 | Complete |
| DEDUP-07 | 124 | Complete |
| DEDUP-08 | 124 | Complete |
| COMMENT-01 | 128 | Complete |
| CALLBACK-01 | 126 | Complete |
| CALLBACK-02 | 126 | Complete |
| CALLBACK-03 | 126 | Complete |
| CALLBACK-04 | 126 | Complete |
| CALLBACK-05 | 126 | Complete |
| INVARIANT-01 | 125 | Complete |
| INVARIANT-02 | 127 | Complete |
| INVARIANT-03 | 127 | Complete |
| INVARIANT-04 | 127 | Complete |
| INVARIANT-05 | 127 | Complete |
| HELPER-01 | 128 | Complete |
| BUILD-01 | 128 | Complete |
| DECOMP-01 | 129 | Complete |

**Coverage:**
- v1 requirements: 22 total
- Mapped to phases: 22/22
- Unmapped: 0

---
*Requirements defined: 2026-11-05*
*Last updated: 2026-11-05 after synthesizing `.planning/research/v2.11-cleanup-audit-A.md`,
`v2.11-cleanup-audit-B.md`, and the test-speed follow-up's `@CacheableTask` finding.*
