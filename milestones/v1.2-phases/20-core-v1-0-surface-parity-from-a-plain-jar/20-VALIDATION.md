---
phase: 20
slug: core-v1-0-surface-parity-from-a-plain-jar
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-04
---

# Phase 20 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`junit-jupiter` 5.14.4, `junit-platform-launcher` 1.14.4 — already pinned) via each module's `tasks.test { useJUnitPlatform() }` |
| **Config file** | none centrally — per-module `build.gradle.kts` blocks (`kettle-metadata-frontend/build.gradle.kts:22-24` already present from Phase 19) |
| **Quick run command** | `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.*"` (or the specific new test class) |
| **Full suite command** | `./gradlew build --continue -PscalaTestVersion=3.3.8` then `./gradlew build --continue -PscalaTestVersion=3.8.4` (strictly sequential — concurrent-Gradle-build hazard) |
| **Estimated runtime** | ~15 min per leg for the full gate; ~60-90s for module-scoped quick runs |

---

## Sampling Rate

- **After every task commit:** the relevant module's quick `--tests` run. EXTRACT-01/02/03 unit tests never
  touch Scala at all and run on a single leg; any task touching `ConsumerJarOracle`/rung-3 runs both legs.
- **After every plan wave:** full `./gradlew build --continue` on **both** legs (3.3.8 then 3.8.4, sequential)
  for any wave that touched rung-3 acceptance surface; `git status --porcelain -- '*/src/main/*'` empty for
  `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`.
- **Before `/gsd:verify-work` (closing plan / phase gate):** full suite green on both legs; both showcases
  rebuilt; `checkFrontendPurity` + `checkModelPurity` green; the differential test green.
- **Max feedback latency:** ~90 seconds (quick run).

---

## Per-Task Verification Map

*Task IDs are provisional — planner assigns final IDs.*

| Req ID | Behaviour | Test Type | Automated Command | File Exists | Status |
|---|---|---|---|---|---|
| EXTRACT-01 | `@Metadata` → `KClassDecl` reconstruction (kind, type params, supertypes, functions/properties, ctors, visibility, modality, isData/isValue/isInner, companion, nested) for the 4 fixture constructs | unit | `./gradlew :kettle-metadata-frontend:test --tests "*ClassExtraction*"` | ❌ W0 | ⬜ pending |
| EXTRACT-02 | ASM-only facts: `SourceFile`, `InnerClasses` nesting/static-ness, `ACC_SYNTHETIC`/`ACC_BRIDGE` | unit | `./gradlew :kettle-metadata-frontend:test --tests "*AsmFact*"` | ❌ W0 | ⬜ pending |
| EXTRACT-03 | Classifier resolver: cross-jar resolution, class-vs-interface, unresolved = located skip-with-warning (never crash) | unit | `./gradlew :kettle-metadata-frontend:test --tests "*ClasspathIndex*"` / `*ClassifierResolver*` | ❌ W0 | ⬜ pending |
| EXTRACT-05 | Differential test: same fixture through IR-oracle path AND metadata path, diff the `KModule` trees | integration | `./gradlew :kettle-compiler-plugin:test --tests "*DifferentialEquivalence*"` | ❌ W0 | ⬜ pending |
| EXTRACT-06 | `checkFrontendPurity` green; `kotlin-metadata`/`asm` denylisted on `checkModelPurity` | build-time check | `./gradlew :kettle-metadata-frontend:checkFrontendPurity :kettle-model:checkModelPurity` | ✅ exists, green (Phase 19) | ⬜ pending |
| CPARITY-01 | Rung-3: real Scala 3 `-Werror` compile + real JVM execution, both legs, all 4 fixture constructs | acceptance (rung-3) | `./gradlew :kettle-testkit:test --tests "*CoreSurfaceProof*"` (extends `ConsumerJarProofTest` pattern), per leg via `-PscalaTestVersion` | ❌ W0 | ⬜ pending |
| regression | 0 `src/main` changes to `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` | full gate + `git status --porcelain` | `./gradlew build --continue` both legs | ✅ existing suites | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt` (or
  equivalent entry point) — only `MetadataReaderCeiling.kt` exists today (Phase 19).
- [ ] `kettle-metadata-frontend/build.gradle.kts` — move `asm-tree` from `testImplementation` to
  `implementation` if the annotation-array reads need it (per research's Standard Stack recommendation);
  `checkFrontendPurity`'s denylist already tolerates `asm`.
- [ ] A NEW fixture source set (parallel to, not replacing, `toyFixture`/`toyFixtureOld`) covering the 4
  CONTEXT.md constructs: an `in`-variance class, a plain `object`, a class-with-companion, and a 2-file
  `@JvmMultifileClass` facade pair — confirmed buildable with the existing Gradle source-set mechanism, no
  new plugin/mechanism needed (research's "Fixture Buildability" section).
- [ ] `kettle-compiler-plugin/build.gradle.kts` — add `testImplementation(project(":kettle-metadata-frontend"))`
  for the differential-test harness.
- [ ] The differential-equivalence test itself (`kettle-compiler-plugin/src/test/...`) — reuses
  `KettleCompilation.compile()` as the oracle-`KModule`+bytecode-output source, feeds the same output dir to
  the new metadata front-end, diffs the two `KModule` trees.
- [ ] The classpath-wide `ClasspathIndex` / classifier-resolver type — from-scratch `ZipFile`/`JarFile`
  enumeration (no existing classpath-scanning library in this repo).

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit + differential + rung-3 acceptance).*

---

## Validation Sign-Off

- [x] All tasks have an `<automated>` verify command or a Wave 0 dependency — confirmed against the 7 written
  plans (`20-01` through `20-07`) by `gsd-plan-checker`: every task carries exactly one `<automated>` command.
- [x] Sampling continuity: no 3 consecutive tasks without automated verify — confirmed.
- [x] Wave 0 covers all MISSING references — confirmed, no unattributed `MISSING` refs remained.
- [x] No watch-mode flags — confirmed.
- [x] Feedback latency < 90s (quick run) — module-scoped `--tests` runs stay in this range.
- [x] `nyquist_compliant: true` set in frontmatter.

**Approval:** approved 2026-09-04 (post-plan-checker pass; 0 blockers, 2 warnings fixed in-place — see
`20-02-PLAN.md`'s `permittedSubclassesOf` addition)
