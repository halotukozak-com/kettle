# Requirements: Kettle v2.6 — Community Build

**Defined:** 2026-10-18
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` resolves and
typechecks it directly from Kettle-generated TASTY, with no Java-interop fallback needed. This milestone
measures that promise against a breadth of real, published, popular Kotlin/JVM libraries — not just the
hand-written fixtures and the two libraries (Arrow, http4k) already used for deep, targeted validation —
and discloses what it finds rather than fixing it inline.

## Scope Note — corrected 2026-10-18, before any phase started

The milestone's 4-parallel-researcher pass found that Kettle has ALREADY real-library-validated (derive →
real `scalac` compile → real JVM execution) 7 libraries beyond Arrow/http4k, across prior milestones:
`kotlinx-datetime-jvm` (v1.4/v1.5), `okhttp-jvm`/`okio-jvm` (v1.4, transitively), `kotlinx-coroutines-core-jvm`
(v2.0/v2.1), `kotlinx-atomicfu-jvm` (v2.1), `kotlinx-serialization-core-jvm` (v2.1), and
`ktor-client-core-jvm` (v2.1). A naive "10+ new libraries" reading would have risked wasting sweep slots
re-doing already-settled ground — mirroring the exact kind of stale-scope correction v2.5's own milestone
start made. The final 10-library list below is 8 GENUINELY NEW libraries plus 2 DELIBERATE re-confirmations
(`kotlinx-coroutines-core`, re-confirmed because `kettle-coroutines-runtime` makes a meaningful smoke test
possible; `kotlinx-datetime`, re-confirmed because its `Instant`/`Clock` API has drifted since Kettle's last
measurement) — confirmed with the user via `AskUserQuestion` before this file was written.

## v1 Requirements

### Foundation & Harness

- [x] **COMMUNITY-01**: The final 10-library candidate list is locked, cross-checked against every library
  Kettle has already real-library-validated (so no sweep slot is wasted on already-settled ground), and
  each candidate resolves to its correct `-jvm`/variant-selected Maven Central artifact via a real Gradle
  resolution spike (not a bare, unverified GAV — sbt/Ivy has no Gradle-style variant selection, and feeding
  it a bare popularity-ranked coordinate risks silently resolving the wrong, non-JVM artifact).
- [x] **COMMUNITY-02**: A single shared per-library acceptance template is locked before any sweep wave
  starts: the floor (real Gradle resolution, full derivation via the real production `DerivedJarAssembler`,
  ≥2 representative objects via the library's own real idiom with ≥1 through a companion/module-facade
  entry point, ≥2 real value-asserted method/extension calls per object on both Scala 3 matrix legs), the
  construct-category scaling rule (+1 assertion per present category, capped at 8-10), and the 4-way
  failure taxonomy (derivation crash / skip-at-call-site / compiles-but-throws-at-runtime /
  transitive-dependency failure). The Maven Central 429 mitigation already shipped (Phase 77's combined
  invocation + concurrency group + per-leg stagger) is reused verbatim, and an explicit written override
  disabling this project's standing Rule-1/Rule-3 executor auto-fix convention for any gap found in swept
  library code is in place before the first wave's plans are drafted. Locked in
  .planning/phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md.

### Sweep — genuinely new coverage

- [x] **COMMUNITY-03**: `kotlinx-serialization-json` (sealed-class polymorphic JSON serialization) derives
  through the real production pipeline and a real, value-asserted JVM smoke test passes against the real
  published jar on both Scala 3 matrix legs — or is honestly disclosed as Partial/Blocked per the 4-way
  failure taxonomy, not silently rounded up. — measured PARTIAL (Phase 90; 8/8 sealed polymorphic JSON
  value assertions pass on a real JVM; a `Json.Default` name-collision and a `JsonObject.get`
  interface-delegation gap disclosed, neither blocking the 8 core assertions).
- [x] **COMMUNITY-04**: `jackson-module-kotlin` (reflection-driven, default-argument-aware data class
  construction) derives and passes a real smoke test the same way, or is honestly disclosed. — measured
  PARTIAL (Phase 90; 8/8 reflective default-aware construction assertions pass; the entire reified
  `readValue<T>` family disclosed as the permanent `REIFIED_TYPE_PARAMETER` boundary, not among the 8).
- [x] **COMMUNITY-05**: `moshi-kotlin` (a second, independent reflective JSON construction strategy) derives
  and passes a real smoke test the same way, or is honestly disclosed. — measured BLOCKED (Phase 90;
  `DerivedJarAssembler.assemble` itself throws before returning a report for this jar — a whole-jar
  derivation abort disclosed as a Known gap, not a library-specific defect).
- [x] **COMMUNITY-06**: `exposed-core` (delegated-property DSL, receiver-lambda DSL, operator overloading,
  no live-database dependency needed) derives and passes a real smoke test the same way, or is honestly
  disclosed. — measured PARTIAL (Phase 90; only the `QueryBuilder` receiver-lambda DSL call passes
  untouched; any `Table` subclass and any `ComparisonOp` upcast fail to compile, both disclosed; the
  delegated-property DSL recorded as an out-of-scope scope note under the locked no-transaction decision).
- [x] **COMMUNITY-07**: `kotlinx-collections-immutable` (persistent-collection builder DSLs) derives and
  passes a real smoke test the same way, or is honestly disclosed. — measured PARTIAL (Phase 91; 4/8
  planned assertions pass on a real Scala 3/JVM round trip — `persistentListOf` vararg + `PersistentList`'s
  own immutable `add`, and `mutate{}` batch mutation; the other 4 trace to one systemic root cause — any
  member inherited ONLY via an unresolved `kotlin.collections.*` supertype classifier is invisible to a
  Scala consumer, disclosed, not fixed).
- [x] **COMMUNITY-08**: `kotlin-logging` (a small, low-risk reified-inline-function boundary probe) derives
  and passes a real smoke test the same way, or is honestly disclosed. — measured PARTIAL (Phase 91; 6/6
  planned assertions pass — the ROADMAP's own "reified-inline-function boundary probe" framing was stale
  and corrected by direct re-measurement, zero reified declarations exist in this jar's public API as of
  8.0.4; the PARTIAL verdict is instead driven by one unrelated, incidentally-found gap — assigning a
  derived Kotlin `object`'s mutable `var` property from Scala 3 crashes `scalac` with an internal compiler
  assertion — disclosed, not fixed).
- [x] **COMMUNITY-09**: `kotlinx-html` (the canonical receiver-lambda DSL teaching example) derives and
  passes a real smoke test the same way, or is honestly disclosed. — measured PARTIAL (Phase 91; 2/6
  planned assertions pass by bypassing the library's own canonical receiver-lambda tag-builder DSL
  entirely; that DSL — the entire reason this library was swept — is unreachable from Scala for three
  independent, precisely measured reasons, all disclosed, none fixed).
- [x] **COMMUNITY-10**: `koin-core` (the highest reified-generics density of any candidate, deliberately
  included to produce a clean, honest disclosure against Kettle's permanent `REIFIED_TYPE_PARAMETER`
  boundary) is measured and its outcome — expected Partial/refused, not a clean Pass — is disclosed
  precisely, with the exact refused call sites named. — measured PARTIAL (Phase 91; the expected, correct
  outcome — all seven reified refusals confirmed by exact name (`KoinComponent.get`/`.inject`, `Scope.get`/
  `.getOrNull`/`.inject` [no-`KClass` overloads], `Module.single`/`.factory`), 4/4 floor assertions pass via
  the real non-reified `GlobalContext.startKoin`/`.get`/`.stopKoin` + `Koin.get(KClass, ...)` path; two
  further gaps found and disclosed along the way, neither fixed).

### Sweep — deliberate re-confirmation under the v2.6 bar

- [x] **COMMUNITY-11**: `kotlinx-coroutines-core` is re-measured under v2.6's harsher smoke-test bar (a
  real, value-asserted JVM call through `kettle-coroutines-runtime`, not just a derivation-succeeds check),
  confirming the existing coroutines bridge still makes it meaningfully consumable. — measured FULL PASS
  (Phase 92; the version-catalog pin reconciled from 1.8.0 to 1.11.0 and the existing 5-file, 15-test
  real-value-asserted suite re-ran identically before and after, zero new skip/refuse/runtime-failure).
- [x] **COMMUNITY-12**: `kotlinx-datetime` is re-measured against its current, API-drifted release (its
  `Instant`/`Clock` surface has moved toward `kotlin.time` since Kettle's last measurement at v1.4/v1.5),
  confirming the already-shipped coverage still holds or disclosing precisely what has drifted. — measured
  FULL PASS (Phase 92; the drifted `kotlin.time.Instant`/`Clock` surface construction round trip passes
  cleanly end to end, and the one incidentally-resolved open question — mangled `Instant.plus`/`minus`
  reachability — is a disclosed Scala 3/dotty codegen limitation, not a Kettle derivation gap, so it does
  not force a lower verdict).

### Closing

- [x] **COMMUNITY-13**: Every per-library finding from COMMUNITY-03 through COMMUNITY-12 — every skip,
  Partial, or Blocked outcome — is disclosed in `docs/FEATURE_PARITY.md` as a Known gap, not fixed inline;
  a dedicated cross-library integration/collision check confirms (or finds and discloses) package-namespace
  collisions across this milestone's own derived libraries (Arrow's `Either.kt`/`Result.kt` and http4k's
  two routing modules already proved this is a real, repeatable failure mode even at a 2-library scale);
  and one full blanket-gate run (reserved for this phase only, not run per-wave) confirms zero regression.
  — confirmed (Phase 93; all 12 Phase 90-92 disclosures re-confirmed present in `docs/FEATURE_PARITY.md`;
  `AllLibrariesCollisionTest.kt` found zero package-namespace collision across all 9 derivable libraries;
  the one reserved full blanket gate held at exactly the 3 corrected pre-existing failure clusters with
  zero regression; the two-step zero-engine-fix verification across the whole milestone range found exactly
  3 pre-existing-bug fix commits and zero sweep-disclosure fix).

## Out of Scope

| Feature | Reason |
|---------|--------|
| Fixing any real engine gap this sweep finds | Explicitly deferred — disclose as Known gap in `docs/FEATURE_PARITY.md`, fix in a dedicated future milestone, mirroring v2.4's Arrow sweep → v2.5 fix-milestone sequencing (user-confirmed via `AskUserQuestion`) |
| Porting any slice of a swept library's own original JVM test suite | Too much per-library work at 10-library breadth; the real-execution smoke-test bar already catches the defect shapes (COMPANION-01/LENS-01/BYTEARRAY-01) that compile-only checking missed |
| Compile-only acceptance (no real JVM execution) | Already proven insufficient — multiple real historical defects compiled cleanly and only broke at runtime |
| Retrofit (core), plain Gson | Java-authored jars carrying no `@Metadata` — nothing for either Kettle front-end to read; not a Kettle gap, just not a derivable target at all |
| `androidx.*`/Jetpack Compose runtime, Timber | Android-SDK-dependent (`android.*` classes), not resolvable or meaningful on a plain JVM classpath |
| A new shared JUnit base class for the sweep's test files | This project faced the identical fork point at v2.1 (3 near-identical flat files) and declined it; the existing `dev.kettle.testkit` utility layer (composition, not inheritance) is reused unchanged |
| Re-sweeping `okhttp-jvm`/`okio-jvm`/`kotlinx-atomicfu`/`kotlinx-serialization-core` under the v2.6 bar | Already real-library-validated in prior milestones with no measured drift signal (unlike `kotlinx-datetime`'s API move) — left out of this milestone's 10-library slot budget; available as Tier-3 stretch picks for a future sweep if ever needed |
| `mockk`/`kotest-assertions-core` (test-scope libraries) | Realistic "consumer dependency" fit is weaker (test-scope, not a runtime production dependency) — kept as Tier-2/3 stretch candidates, not in this milestone's locked 10 |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|--------------|-------|--------|
| COMMUNITY-01 | Phase 89 | Complete |
| COMMUNITY-02 | Phase 89 | Complete |
| COMMUNITY-03 | Phase 90 | Complete (PARTIAL) |
| COMMUNITY-04 | Phase 90 | Complete (PARTIAL) |
| COMMUNITY-05 | Phase 90 | Complete (BLOCKED) |
| COMMUNITY-06 | Phase 90 | Complete (PARTIAL) |
| COMMUNITY-07 | Phase 91 | Complete (PARTIAL) |
| COMMUNITY-08 | Phase 91 | Complete (PARTIAL) |
| COMMUNITY-09 | Phase 91 | Complete (PARTIAL) |
| COMMUNITY-10 | Phase 91 | Complete (PARTIAL) |
| COMMUNITY-11 | Phase 92 | Complete (FULL PASS) |
| COMMUNITY-12 | Phase 92 | Complete (FULL PASS) |
| COMMUNITY-13 | Phase 93 | Complete (CONFIRMED) |

**Coverage:**
- v1 requirements: 13 total
- Mapped to phases: 13/13 ✓
- Unmapped: 0

---
*Requirements defined: 2026-10-18*
*Last updated: 2026-10-20 after Phase 93 close.*
