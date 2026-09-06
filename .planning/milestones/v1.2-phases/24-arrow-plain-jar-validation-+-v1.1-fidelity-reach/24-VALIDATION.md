---
phase: 24
slug: arrow-plain-jar-validation-+-v1.1-fidelity-reach
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-06
---

# Phase 24 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. This is the v1.2 milestone's
> falsifiable acceptance gate — the bar for CVALID-01's core Arrow surface is real, not
> "refuse more, ship less" (that latitude applies only to CPARITY-06 reach and individual CVALID-02
> skew outcomes).

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 5.14.4 (`gradle/libs.versions.toml`), `useJUnitPlatform()` per module |
| **Quick run command** | `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.<ClassName>"` (front-end unit) · `./gradlew :kettle-testkit:test --tests "*<ProofTest>*" -PscalaTestVersion=3.3.8` (rung-3, one leg) |
| **Full suite command** | `./gradlew build --continue -PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4` (both legs, strictly sequential — concurrent-Gradle-build hazard, doubly so with nested `GradleRunner` builds) |
| **Rung-3 harness** | `dev.kettle.testkit.ConsumerJarOracle` — real derived jar → real `scalac -Werror` [+ `-Ycheck:all` on ≥1 leg for CVALID-01/02] → real JVM value assertion |
| **Differential suite** | `kettle-compiler-plugin/src/test`: `DifferentialEquivalenceTest`, `DataEnumSealedDifferentialTest` (IR-plugin path = oracle) — must stay green; extend per new reach construct |
| **Estimated runtime** | ~9-10 min per leg full gate; ~60-120s module-scoped; Arrow nested-`GradleRunner` run ~30-60s per isolated user home |

---

## Sampling Rate

- **After every task commit:** the single-module `--tests` command the task's acceptance criteria
  name (front-end unit ~60-90s; one-leg rung-3 ~2-3 min).
- **After every plan wave:** the owning module's full test suite + `git status --porcelain` on
  `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` (must be empty — NO pre-blessed
  exception this phase). `kettle-compiler-plugin/src/main` only if the differential suite finds a
  genuine oracle bug, named.
- **Phase gate (closing plan):** full `./gradlew build --continue` green on 3.3.8 then 3.8.4,
  strictly sequential; differential suite green both legs; both showcases rebuilt; `-Ycheck:all` on
  ≥1 leg for CVALID-01 and CVALID-02.
- **Max feedback latency:** ~2-3 min (one-leg rung-3); front-end unit ~90s.

---

## Per-Task Verification Map

*Task IDs are provisional — planner assigns final IDs.*

| Req | Behaviour | Test type | Automated command | File exists | Status |
|---|---|---|---|---|---|
| CPARITY-06 (classifier gap) | `classifierRef` normalizes dot→`$`; zero spurious diagnostic on a nested supertype / sealed-subclass | unit + differential | `./gradlew :kettle-metadata-frontend:test --tests "*ClassifierRef*"` | ❌ W0 | ⬜ pending |
| CVALID-01 (Arrow headless) | Real `arrow-core-jvm-2.2.3.jar` → `DerivedJarAssembler` → Scala consumer of `Either`/`Option`/`Ior`/extension/variance compiles `-Werror` + executes, both legs, `-Ycheck:all` ≥1 leg | e2e rung-3, both legs | `./gradlew :kettle-testkit:test --tests "*ArrowConsumerProofTest*" -PscalaTestVersion={3.3.8,3.8.4}` | ❌ W0 | ⬜ pending |
| CVALID-01 (Arrow end-to-end) | `dev.kettle.consumer` plugin + `implementation("io.arrow-kt:arrow-core:2.2.3")` → `:compileScala` SUCCESS + real JVM execution + `TASTY` attribute on the substituted jar | e2e nested `GradleRunner`, both legs | `./gradlew :kettle-gradle-plugin:test --tests "*ArrowTransformAcceptanceTest*" -PscalaTestVersion={3.3.8,3.8.4}` | ❌ W0 | ⬜ pending |
| CVALID-01 (stdlib denylist) | `KettleDerivedJarTransform` passes a real `kotlin-stdlib`/`kotlin-reflect` jar through unchanged (`outputs.file(input)`, byte-identical); `:compileScala` still succeeds | integration | `./gradlew :kettle-gradle-plugin:test --tests "*StdlibPassThrough*"` | ❌ W0 | ⬜ pending |
| CVALID-02 (real skew) | Same small fixture built by kotlinc 1.9.25 AND 2.4.0 → both derived + consumed (or cleanly skipped-with-diagnostic) on both legs, `-Ycheck:all` ≥1 leg | e2e rung-3, both legs | `./gradlew :kettle-testkit:test --tests "*VersionSkewConsumerProofTest*" -PscalaTestVersion={3.3.8,3.8.4}` | ❌ W0 | ⬜ pending |
| CVALID-02 (synthetic fallback) | `-Xmetadata-version` / ASM `mv`-patch skew still reads leniently, one module diagnostic, no abort | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataVersionGroundTruthTest*"` | ✅ Phase 19, permanent | ⬜ pending (regression) |
| CPARITY-06 (nullable) | Nullable ref `T?`→`T`, nullable primitive→boxed; rung-3 executes | e2e rung-3, both legs | `./gradlew :kettle-testkit:test --tests "*FidelityReachProofTest*"` | ❌ W0 | ⬜ pending |
| CPARITY-06 (operators / delegation / companion) | class-member `operator fun`, delegated `val`/`var`, companion `invoke`→`apply`; rung-3 executes | e2e rung-3, both legs | `*FidelityReachProofTest*` or per-construct proof | ❌ W0 | ⬜ pending |
| CPARITY-06 (default args) | `copy()` partial, non-trailing drop, ctor omission from a metadata-sourced spec; rung-3 | e2e rung-3, both legs | `*FidelityReachProofTest*` | ❌ W0 | ⬜ pending |
| CPARITY-06 (typealias) | monomorphic top-level alias resolves transparently + through `Mirror` + pattern match; rung-3 | e2e rung-3, both legs | `*FidelityReachProofTest*` | ❌ W0 | ⬜ pending |
| CPARITY-06 (interface delegation) | `class S : Repo by backing` usable where `Repo` expected, zero front-end code; rung-3 | e2e rung-3, both legs | `*FidelityReachProofTest*` | ❌ W0 | ⬜ pending |
| CPARITY-06 (inner classes) | `inner class` with `$outer` folded param; `isOuterGeneric`; rung-3 executes; differential vs Phase-13 IR oracle | e2e rung-3 + differential, both legs | `*InnerClassConsumerProofTest*` + differential | ❌ W0 | ⬜ pending |
| CPARITY-06 (value class, top-level fun) | top-level `fun` taking/returning a `@JvmInline value class` over primitive/`String` erases + executes; everything else refused | e2e rung-3, both legs | `*ValueClassConsumerProofTest*` | ❌ W0 | ⬜ pending |
| CPARITY-06 (generic-ctor / APPLIEDtpt) | `class X : Interface<Concrete>` refused with the existing `162` diagnostic (not fixed) | unit | refusal assertion in a front-end test | partial (refusal wired) | ⬜ pending |
| criterion 4 | full gate + differential suite green both legs; `FEATURE-PARITY.md` + `REQUIREMENTS.md` updated | full gate + `git status --porcelain` | `./gradlew build --continue` both legs | ✅ existing suites | ⬜ pending |
| regression | `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` byte-unchanged (NO pre-blessed exception) | full gate + `git diff --stat` | `git diff --stat <phase-base>^..HEAD -- kettle-model/src/main kettle-mapper/src/main kettle-tasty-emitter/src/main` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `MetadataTypeMapper.classifierRef` fix + `toAsmInternalName` promoted to `internal`
  (`kettle-metadata-frontend/src/main`) — shared prerequisite for the Arrow sealed surface +
  typealias + value-class reach.
- [ ] `kettle-metadata-frontend/src/test/.../ClassifierRefNormalizationTest` — nested supertype /
  nested sealed-subclass fixture, zero spurious diagnostic + differential-equivalence check.
- [ ] `arrowGlueFixture` source set (`kettle-testkit/build.gradle.kts`) — depends on
  `io.arrow-kt:arrow-core:2.2.3`, provides the `Main.scala` helper surface; `ArrowGlueFixtureHygieneTest`
  (no `dev.kettle`).
- [ ] `arrowCoreProbe` resolvable configuration exposing the resolved `arrow-core-jvm` + siblings +
  stdlib file list to `:kettle-testkit:test`.
- [ ] `ConsumerJarOracle` multi-jar `run(...)` overload (or `DerivedJarResult.extraRuntimeJars`) —
  current `run` only appends `kotlin-stdlib`; Arrow needs the sibling jars on the exec classpath.
- [ ] `ArrowConsumerProofTest` (`kettle-testkit/src/test/.../consumer/`) — headless rung-3, both
  legs, `-Ycheck:all` ≥1 leg.
- [ ] `KettleDerivedJarTransform` stdlib denylist + `StdlibPassThroughTest` (`kettle-gradle-plugin`).
- [ ] `ArrowTransformAcceptanceTest` (`kettle-gradle-plugin`) — one full nested-`GradleRunner`
  `dev.kettle.consumer` + real `io.arrow-kt:arrow-core` run, both legs.
- [ ] `skewFixture` source set + `skewFixtureJar19` `JavaExec` task
  (`kotlin-compiler-embeddable:1.9.25`) + `VersionSkewConsumerProofTest`.
- [ ] Reach fixture source set(s) (nullable / operators+delegation+companion / defaults / typealias /
  inner / valueclass) + `FidelityReachProofTest` + `InnerClassConsumerProofTest` +
  `ValueClassConsumerProofTest` + differential-suite extensions.
- [ ] `-Ycheck:all` Wave-0 probe against `DataEnumSealedProofTest` (both legs) — settle whether the
  already-shipped Phase-21/22 consumer-path TASTY passes `-Ycheck` before the gate depends on it.
- [ ] `.planning/FEATURE-PARITY.md` "Consumer-Side (v1.2)" section skeleton (filled at phase close).

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (front-end unit + rung-3 acceptance +
differential equivalence + nested-`GradleRunner` end-to-end).*

---

## Validation Sign-Off

- [x] All tasks have an `<automated>` verify command or a Wave 0 dependency — Wave 0 items enumerate
  every net-new fixture / test / production change the planner must schedule first.
- [x] Sampling continuity: no 3 consecutive tasks without automated verify.
- [x] Wave 0 covers all MISSING references — confirmed, no `MISSING` sentinel used.
- [x] No watch-mode flags — confirmed.
- [x] Feedback latency bounded (one-leg rung-3 ~2-3 min; front-end unit ~90s) — acceptable for this
  phase's integration-heavy, real-published-jar nature.
- [x] `nyquist_compliant: true` set in frontmatter.

**Approval:** approved 2026-09-06 (derived directly from `24-RESEARCH.md`'s Validation Architecture
section; research confidence HIGH on all 7 measured questions, MEDIUM on the CPARITY-06 reach effort
tags. `arrow-core:2.2.3` confirmed a plain Java-8 jar (no signing, no MRJAR, clean `mv=[2,2,0]`
lenient read); `classifierRef` dot-vs-`$` gap confirmed to surface with Arrow's nested subclasses and
fixed in `kettle-metadata-frontend/src/main` only; `PermittedSubclasses` confirmed NOT forced by the
real Java-8 Arrow jar — cleanly deferrable with the measured reason; real kotlinc 1.9.25 available for
the CVALID-02 skew slice.)
