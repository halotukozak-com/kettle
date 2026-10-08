# Requirements: Kettle — v2.1 (Kotlin Multiplatform `expect`/`actual`, JVM-actual-only)

**Defined:** 2026-10-05
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` resolves/typechecks it
directly from Kettle-generated TASTY, with no Java-interop fallback needed (see `PROJECT.md` for the full
accumulated statement). **Extended in v2.1:** the same bar now holds when the Kotlin library is itself a
Kotlin Multiplatform project — Kettle looks only at the already-resolved JVM `actual` target (ignoring
JS/Native entirely) and does not need to become multiplatform-aware beyond correctly handling that one
jvm-target module/source-set.

## Scope Note

Research (`.planning/research/{STACK,FEATURES,ARCHITECTURE,PITFALLS,COMPANION-SPIKE,SUMMARY}.md`) found,
via real measured compiles (not reasoned-from-docs), that `expect`/`actual` resolves away before either
Kettle front-end (`kettle-compiler-plugin`'s IR hook, `kettle-metadata-frontend`'s bytecode/metadata reader)
ever observes it — a compiled `actual` declaration is structurally ordinary Kotlin/JVM output. This milestone
is therefore overwhelmingly validation, with two genuine, measured engineering gaps (KMP-04, KMP-05) rather
than a new engine.

## v1 Requirements

### Core Derivation (validation, no production-code change predicted)

- [x] **KMP-01**: A real, unmodified `./gradlew` build of a real `kotlin("multiplatform") { jvm() }` module,
  run through Kettle's real, unmodified `kettle-compiler-plugin`, confirms the direct-probe findings
  generalize: zero `expect` IR nodes reach `IrModuleExtractor`, every `actual` declaration is structurally
  ordinary. Also confirms `kettle-gradle-plugin`'s existing `isApplicable` JVM-only gate behaves correctly
  against a module declaring `jvm()` alongside a non-JVM target (e.g. `linuxX64()`) — the one shape no prior
  probe exercised. **Validated** via `70-GATE-EVIDENCE.md` (all four ROADMAP Phase 70 success criteria PASS,
  both-legs blanket gate re-confirmed, three pre-existing unrelated gate failures excluded as judged
  non-regressions): `KettleKmpGroundTruthTest` (single-target, 6/6), `KettleKmpGroundTruthDualTargetTest`
  (dual-target js/linuxX64, 9/9, `linuxX64` really measured not merely toolchain-gated), and
  `KmpLibraryMetadataSkewTest` (11/11) — all real-`GradleRunner`, unmodified-plugin, both Scala legs. Honest
  limit carried from SC1: the "zero `expect` IR nodes reach `IrModuleExtractor`" clause is proven by the
  strongest available real-Gradle-level inference chain (real `-Xfragment-*`/`-Xmulti-platform` args, byte/
  structural TASTY identity vs. a plain-JVM control, zero Kettle diagnostics), not a direct IR-node-level
  instrumentation count (out of scope for every plan in this phase).
- [x] **KMP-02**: `actual class`/`fun`/`val`/`object`/`interface`/`annotation class` derive correctly through
  `kettle-compiler-plugin`, one regression fixture per declaration kind. **Validated** via
  `72-GATE-EVIDENCE.md`: `ActualDeclarationKindAcceptanceTest` (7/7 green, one dedicated test per
  kind plus a tasty-set parity falsifiability check) proves all six kinds derive correctly through a
  real scalac `-Werror` compile and real JVM execution. Honest limit: `actual annotation class` is
  proven as exact parity with a plain-JVM control (`MyAnno.class` present / `.tasty` absent in both),
  not a `.tasty`-backed derivation — Kettle never derives a `.tasty` for any Kotlin annotation class
  (`IrModuleExtractor.kt` maps `ClassKind.ANNOTATION_CLASS` to `null` unconditionally, for any Kotlin,
  `actual`-qualified or not).
- [x] **KMP-03**: `actual typealias` derives correctly through both `kettle-metadata-frontend` and
  `kettle-compiler-plugin` (reuses the existing TYPEALIAS-01/02 mechanism; regression fixture only).
  **Validated** via `72-GATE-EVIDENCE.md`: `ActualTypeAliasAcceptanceTest` (compiler-plugin path) and
  `MonomorphicActualTypeAliasConsumerProofTest` (consumer path, via the real `DerivedJarAssembler`)
  both prove a monomorphic `actual typealias` (one JDK-platform-class expansion, one Kotlin-authored-
  class expansion) derives and executes correctly on a real JVM, with the compiler-plugin fixture's
  derived `.tasty` set byte-for-byte identical to a plain, non-`actual` typealias control — direct
  proof of mechanism reuse. Honest limit: this fixture is deliberately distinct from KMP-05's own
  generic-alias-name-preservation fixture (Phase 71); an ordinary (monomorphic) `actual typealias`
  needs no resolution logic distinct from an ordinary `typealias`, per this file's own "Out of Scope"
  table.

### Engine Fixes (real, measured gaps)

- [x] **KMP-04**: An `actual fun`'s default parameter value — declared only on the `expect` side, never
  repeated on `actual` per Kotlin's own language rule — is correctly reflected in the derived Scala facade.
  Fixes `IrModuleExtractor.kt:622`'s `hasDefault = this.defaultValue != null`, which reads `false` for such a
  parameter today, silently narrowing the derived API's callable surface. **Validated** via
  `71-GATE-EVIDENCE.md`: `ExpectActualDefaultExtractionTest`/`ExpectActualDefaultAcceptanceTest` (both green)
  prove the facade stays optional with and without the expect-only default supplied. Honest limit: the
  requirement's own premise measured FALSE — `hasDefault` already reads `true` with zero Kettle code change,
  because kotlinc's own `FunctionDefaultParametersActualizer` backfills `IrValueParameter.defaultValue` before
  Kettle's extension runs; no edit to `IrModuleExtractor.kt:622` was made or needed. Scoped to `actual fun`,
  `actual class` member functions, and `actual constructor`s — `actual val` has no parameters, no referent.
- [x] **KMP-05**: An `actual typealias` to a generic platform class (e.g. kotlinx-atomicfu's
  `actual typealias AtomicRef<T> = java.util.concurrent.atomic.AtomicReference<T>`) preserves the alias's own
  common-source-set name in the derived Scala facade, not the underlying platform class's name. New
  `abbreviatedType`-handling logic in `kettle-metadata-frontend`. **Validated** via `71-GATE-EVIDENCE.md`:
  `AbbreviatedTypeAliasTest`/`PlatformTypeAliasMappingTest`/`GenericTypeAliasGroundTruthTest`/
  `GenericTypeAliasShapeAcceptanceTest`/`ActualTypeAliasFixtureHygieneTest`/`ActualTypeAliasConsumerProofTest`
  (all green) prove a real multiplatform-compiled fixture's derived facade names the alias (`AtomicRef`/
  `Lock`), not its expansion, for both common-site and jvm-site use sites, compiled `-Werror` and executed on
  a real JVM (`KMP-05-E2E: b|c|false|user-7|2`). Honest limit: the real, published `kotlinx-atomicfu-jvm`
  no longer has this exact alias shape (per `71-RESEARCH.md`) — proof is against a real compile of a
  synthetic analog, not the real library; consumer-path only (producer-path generic-alias refusal is
  unchanged).

### Real-Library Validation

- [x] **KMP-06**: Real published Kotlin Multiplatform libraries consumed end-to-end (consumer path) with zero
  expect/actual-specific defects: `kotlinx-atomicfu`, `kotlinx-serialization-core`, `ktor-client-core` (new),
  plus a sanity re-check of the already-consumed `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm` (v1.4/
  v2.0 precedent) specifically for expect/actual shapes. **Validated** via `72-GATE-EVIDENCE.md`:
  `AtomicfuRealLibraryConsumerProofTest`/`SerializationCoreRealLibraryConsumerProofTest`/
  `KtorClientCoreRealLibraryConsumerProofTest` (all green) consume all three real, unmodified jars
  end-to-end on a real JVM with zero expect/actual-specific defect across 31 skipped + 135
  mapperUnsupported entries; `KotlinxDatetimeExpectActualShapesTest`/`ExpectActualShapesTest`
  (kettle-coroutines-runtime) re-check both already-consumed libraries, finding and closing one
  masked gap (the dotted `X.common.kt` facade skip, fixed by this phase's own 72-02 and proven on the
  real coroutines consumer). Honest limit: one general, non-expect/actual-specific Kettle
  representability gap found and routed forward, not fixed (`ktor-client-core`'s `ProxyConfig.type`
  extension property with a receiver type cannot be derived in any form — confirmed general via ~15
  unrelated non-`actual` occurrences of the identical refusal in the same run); no real-library proof
  exists of a generic platform-class alias preserving its own name (KMP-05's own real-library gap,
  unchanged by this phase).

### Scope Documentation

- [x] **KMP-07**: `PROJECT.md`'s "Out of Scope: Kotlin Multiplatform constructs (`expect`/`actual`) — project
  is explicitly JVM-only" line is replaced with an accurate JVM-actual-only scope statement. The
  `expect class` + companion-object collision risk (KT-59644) is documented as investigated and cleared (not
  a residual risk) — see `COMPANION-SPIKE.md`: the issue is scoped to the Native klib metadata frontend, not
  JVM compilation, and was fixed upstream in Kotlin 1.9.20, long before Kettle's pinned 2.4.0.
  **Validated** via this phase's own docs-only edits (plan 73-01): `PROJECT.md`'s Out of Scope bullet now
  states the measured JVM-actual-only scope (JS/Native/`.klib` ignored, KMP-08/KMP-09 future; no
  `expect`/`actual`-aware code path, zero `src/main` reads of `isExpect`/`isActual`); KT-59644 is recorded as
  investigated and cleared in both `PROJECT.md` and `docs/FEATURE_PARITY.md`, citing `COMPANION-SPIKE.md`'s
  zero-semantic-difference `javap -v` diff; `docs/FEATURE_PARITY.md` gains a test-cited Kotlin Multiplatform
  subsection with its measured limits. Honest deviation: ROADMAP SC1's "beyond the two Phase 71 fixes" was
  not used verbatim, because Phase 71 made one production change (KMP-05) and KMP-04 needed none; the
  docs name the real changes (KMP-05, 72-02) as general fixes. Zero code files touched
  (`evidence/73-01-scope.txt`: `SCOPE-CODE-FILES: 0`).

## v2 Requirements

Deferred to a future release. Tracked but not in this milestone's roadmap.

### Multiplatform Breadth

- **KMP-08**: `.klib` ingestion (reading JS/Native/metadata klibs to synthesize a Scala contract from the
  `expect` side directly) — a genuinely separate binary format/problem, architecturally a brand-new front-end.
- **KMP-09**: Android (`.aar`) target support — a distinct KMP target with its own packaging and API-level
  desugaring wrinkles (e.g. real `java.time.Instant` desugaring below API 26), not named in this milestone's
  scope.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| `.klib` ingestion (JS/Native/metadata klibs) | Architecturally a new front-end; conflicts with JVM-actual-only scope. See KMP-08. |
| Android (`.aar`) target | Distinct packaging/desugaring concerns, not a JVM-target wrinkle. See KMP-09. |
| Source-level expect/actual relationship validation | Meaningless once only the compiled JVM artifact is visible — `expect` declarations never reach a compiled jar. |
| Treating `actual typealias` as needing resolution logic distinct from ordinary `typealias` | Confirmed (STACK.md/FEATURES.md) to be the identical `KmTypeAlias` metadata shape; only the alias-name-preservation case (KMP-05) needs new code. |
| Cross-platform fidelity / JS-Native-aware facades | Contradicts the explicit JVM-actual-only scope; Scala 3 has no such target anyway. |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| KMP-01 | Phase 70 | Validated |
| KMP-02 | Phase 72 | Validated |
| KMP-03 | Phase 72 | Validated |
| KMP-04 | Phase 71 | Validated |
| KMP-05 | Phase 71 | Validated |
| KMP-06 | Phase 72 | Validated |
| KMP-07 | Phase 73 | Validated |

**Coverage:**
- v1 requirements: 7 total
- Mapped to phases: 7/7
- Unmapped: 0 ✓
- Validated: 7/7 (KMP-01..KMP-07)
- Pending: 0/7

---
*Requirements defined: 2026-10-05*
*Last updated: 2026-10-08 — Phase 73 CLOSED (plan 73-01), KMP-07 ticked Validated; all 7 v2.1 requirements
Validated. v2.1's phase sequence is complete; the milestone itself is not yet audited/completed
(`/gsd:audit-milestone` / `/gsd:complete-milestone` pending).*
