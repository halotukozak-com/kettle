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
- [ ] **KMP-02**: `actual class`/`fun`/`val`/`object`/`interface`/`annotation class` derive correctly through
  `kettle-compiler-plugin`, one regression fixture per declaration kind.
- [ ] **KMP-03**: `actual typealias` derives correctly through both `kettle-metadata-frontend` and
  `kettle-compiler-plugin` (reuses the existing TYPEALIAS-01/02 mechanism; regression fixture only).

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

- [ ] **KMP-06**: Real published Kotlin Multiplatform libraries consumed end-to-end (consumer path) with zero
  expect/actual-specific defects: `kotlinx-atomicfu`, `kotlinx-serialization-core`, `ktor-client-core` (new),
  plus a sanity re-check of the already-consumed `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm` (v1.4/
  v2.0 precedent) specifically for expect/actual shapes.

### Scope Documentation

- [ ] **KMP-07**: `PROJECT.md`'s "Out of Scope: Kotlin Multiplatform constructs (`expect`/`actual`) — project
  is explicitly JVM-only" line is replaced with an accurate JVM-actual-only scope statement. The
  `expect class` + companion-object collision risk (KT-59644) is documented as investigated and cleared (not
  a residual risk) — see `COMPANION-SPIKE.md`: the issue is scoped to the Native klib metadata frontend, not
  JVM compilation, and was fixed upstream in Kotlin 1.9.20, long before Kettle's pinned 2.4.0.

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
| KMP-02 | Phase 72 | Pending |
| KMP-03 | Phase 72 | Pending |
| KMP-04 | Phase 71 | Validated |
| KMP-05 | Phase 71 | Validated |
| KMP-06 | Phase 72 | Pending |
| KMP-07 | Phase 73 | Pending |

**Coverage:**
- v1 requirements: 7 total
- Mapped to phases: 7/7
- Unmapped: 0 ✓
- Validated: 3/7 (KMP-01, KMP-04, KMP-05)
- Pending: 4/7 (KMP-02, KMP-03, KMP-06, KMP-07)

---
*Requirements defined: 2026-10-05*
*Last updated: 2026-10-07 — Phase 71 CLOSED, KMP-04 and KMP-05 both ticked `[x]`/Validated via
`71-GATE-EVIDENCE.md` (plan 71-06, CLOSING). All four Phase 71 ROADMAP success criteria measured PASS.
KMP-04's own requirement text premise (`IrModuleExtractor.kt:622` reading `false`) measured FALSE — the
observable goal (facade stays optional) is met via kotlinc's own `FunctionDefaultParametersActualizer`, zero
Kettle code change. KMP-05 proven end to end against a real multiplatform-compiled (but alias-shape-synthetic)
fixture, both common-site and jvm-site use sites, real `-Werror` scalac compile, real JVM execution
(`KMP-05-E2E: b|c|false|user-7|2`). Both-legs blanket gate re-run (`GATE-OVERALL: FAIL`, judged not a Phase 71
regression — the same three Phase-70-logged pre-existing failures plus one new external
`scala3-sbt-bridge:3.9.0` resolution failure on the `lts` leg only, in modules this phase never touches; every
Phase 71 test class green, confirmed via the gate's own JUnit XML plus direct supplemental runs for the two
modules the gate's own scheduler never reached). KMP-02, KMP-03, KMP-06, KMP-07 unchanged, still Pending.*
