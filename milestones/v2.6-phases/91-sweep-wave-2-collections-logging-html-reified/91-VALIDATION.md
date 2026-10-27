---
phase: 91
slug: sweep-wave-2-collections-logging-html-reified
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-19
---

# Phase 91 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

> Built at planning time (2026-10-19) from `91-RESEARCH.md`'s `## Validation Architecture` and the five
> plans' `<verify><automated>` commands. koin-core's expected verdict is PARTIAL by design (its registration
> DSL has no non-reified public twin); this is a pass condition, not a gap in this file's own sense of
> "pending."

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (JUnit Jupiter), via `kettle-testkit`'s existing `tasks.test { useJUnitPlatform() }` |
| **Config file** | `kettle-testkit/build.gradle.kts` (probe Configurations + `tasks.test` 3-spot wiring; 91-04 adds one new fixture source set, no separate JUnit config file) |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests "*<Lib>RealLibraryConsumerProofTest*" --rerun --console=plain` |
| **Full suite command** | `./gradlew :kettle-testkit:test --rerun --console=plain` (module-scoped — NOT the full repo blanket gate, which is reserved for Phase 93's own close) |
| **Estimated runtime** | ~3-8 min per targeted proof-test run (real derivation + `scalac -Werror` + JVM); ~15-25 min for the module-scoped `:kettle-testkit:test` run |

Single Scala leg only (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`) — never add a
`-PscalaTestVersion` flag to any command this phase writes.

---

## Sampling Rate

- **After every task commit:** the targeted `--tests "*<Lib>RealLibraryConsumerProofTest*"` quick-run command
  for the library that task touches (91-04's Task 1: the `koinModuleFixtureJar` build + `unzip -l` check
  instead).
- **After every plan wave:** wave 1 (91-01, 91-02, 91-03, 91-04 — all independent) is sampled by each plan's
  own targeted proof-test runs; the module-scoped `./gradlew :kettle-testkit:test --rerun` runs once, in
  91-05 Task 2, after all four proof tests and the collision test exist.
- **Before `/gsd:verify-work`:** 91-05's cross-library collision check
  (`CollectionsLoggingHtmlKoinCollisionTest`, ROADMAP success criterion 5) green, plus the module-scoped
  `:kettle-testkit:test` run with every failure attributed (phase regression vs reproduced on the phase
  base) in `91-GATE-EVIDENCE.md`.
- **Max feedback latency:** ~25 minutes (the module-scoped test run).

This phase deliberately does NOT run the full repo blanket gate (`./gradlew build --continue`) — the
milestone's grouping rationale reserves that one run for Phase 93.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 91-01-01 | 01 | 1 | COMMUNITY-07 | integration (real derivation, report printed before assertions) | `./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*" --rerun --console=plain` | ✅ | ✅ green |
| 91-01-02 | 01 | 1 | COMMUNITY-07 | integration (real derivation + `scalac -Werror` + JVM) | same `--tests` run + JUnit XML counts + `grep -E "^KOTLINX-COLLECTIONS-IMMUTABLE-VERDICT: (FULL PASS\|PARTIAL\|BLOCKED)$"` on `91-EVIDENCE-kotlinx-collections-immutable.md` | ✅ | ✅ green |
| 91-02-01 | 02 | 1 | COMMUNITY-08 | integration (real derivation, reified-absence re-confirmed) | `./gradlew :kettle-testkit:test --tests "*KotlinLoggingRealLibraryConsumerProofTest*" --rerun --console=plain` | ✅ | ✅ green |
| 91-02-02 | 02 | 1 | COMMUNITY-08 | integration (real derivation + `scalac -Werror` + JVM) | same `--tests` run + JUnit XML counts + `grep -E "^KOTLIN-LOGGING-VERDICT: (FULL PASS\|PARTIAL\|BLOCKED)$"` on `91-EVIDENCE-kotlin-logging.md` | ✅ | ✅ green |
| 91-03-01 | 03 | 1 | COMMUNITY-09 | integration (real derivation, report printed before assertions) | `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun --console=plain` | ✅ | ✅ green |
| 91-03-02 | 03 | 1 | COMMUNITY-09 | integration (real derivation + `scalac -Werror` + JVM) | same `--tests` run + JUnit XML counts + `grep -E "^KOTLINX-HTML-VERDICT: (FULL PASS\|PARTIAL\|BLOCKED)$"` on `91-EVIDENCE-kotlinx-html.md` | ✅ | ✅ green |
| 91-04-01 | 04 | 1 | COMMUNITY-10 | build (fixture source set + 3-spot wiring) | `./gradlew :kettle-testkit:koinModuleFixtureJar` + `unzip -l` for `kettle/koinglue/Greeter.class` + `grep -cF` for the `-Dkettle.koinModuleFixture.jar=` and `inputs.files(koinModuleFixtureJar)` wiring | ✅ | ✅ green |
| 91-04-02 | 04 | 1 | COMMUNITY-10 | integration (real derivation, seven reified refusals confirmed by exact name) | `./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun --console=plain` (expects `KOIN-CORE-REIFIED-REFUSALS-CONFIRMED: 7 of 7`) | ✅ | ✅ green |
| 91-04-03 | 04 | 1 | COMMUNITY-10 | integration (real derivation + `scalac -Werror` + JVM) | same `--tests` run + JUnit XML counts + `grep -E "^KOIN-CORE-VERDICT: PARTIAL$"` on `91-EVIDENCE-koin-core.md` | ✅ | ✅ green |
| 91-05-01 | 05 | 2 | COMMUNITY-07, COMMUNITY-08, COMMUNITY-09, COMMUNITY-10 | integration (cross-library collision check) | `./gradlew :kettle-testkit:test --tests "*CollectionsLoggingHtmlKoinCollisionTest*" --rerun --console=plain` (expects `WAVE2-DUPLICATE-ENTRIES:`, `WAVE2-SHARED-FACADE-PACKAGES:`, `WAVE2-COMBINED-E2E:` lines) | ✅ | ✅ green |
| 91-05-02 | 05 | 2 | COMMUNITY-07, COMMUNITY-08, COMMUNITY-09, COMMUNITY-10 | module gate + evidence | `./gradlew :kettle-testkit:test --rerun --console=plain` (failures attributed against the phase base); `grep -E "^PHASE91-GATE: "`, `grep -E "^COLLISION-CHECK: "`, `grep -c "VERDICT: "` on `91-GATE-EVIDENCE.md` | ✅ | ✅ green |
| 91-05-03 | 05 | 2 | COMMUNITY-07, COMMUNITY-08, COMMUNITY-09, COMMUNITY-10 | bookkeeping / docs | grep REQUIREMENTS.md ticks + traceability rows (both `4`), ROADMAP `[x] **Phase 91:`, a koin-core reified-family fragment in `docs/FEATURE_PARITY.md`, `^status: complete` in this file | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt` — COMMUNITY-07
- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinLoggingRealLibraryConsumerProofTest.kt` — COMMUNITY-08
- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` — COMMUNITY-09
- [x] `kettle-testkit/build.gradle.kts` — one new `koinModuleFixture` plain-`kotlinc` source set + `Jar` task +
  `*Elements` configuration + 3-spot `tasks.test` wiring (`-Dkettle.koinModuleFixture.jar=`), supplying
  `kettle.koinglue.Greeter` and a real `Module` built via the reified `single<T>{}` DSL. Same mechanism as the
  existing `arrowGlueFixture` precedent; the sole Gradle-touching change in this wave, scoped to 91-04 only.
- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt` — COMMUNITY-10
- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CollectionsLoggingHtmlKoinCollisionTest.kt` — ROADMAP success criterion 5 (cross-library collision check)

No test framework install needed — `kettle-testkit:test` and JUnit 5 are already fully configured, and three
of the four probe Configurations need zero further Gradle wiring (already locked and wired by Phase 89);
only `koin-core`'s own new glue fixture (91-04) adds anything to `build.gradle.kts`.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|--------------------|
| Each `91-EVIDENCE-<lib>.md` verdict (FULL PASS / PARTIAL / BLOCKED) matches what the proof test actually pinned — not rounded up or down, and koin-core's PARTIAL is recognized as the correct expected outcome rather than a defect | COMMUNITY-07..10 | Judgment against the 4-way taxonomy and floor/scaling rule in `89-ACCEPTANCE-TEMPLATE.md`; the greps only confirm the verdict line exists | Read each evidence file's `## Evidence row` and `## Gaps found` against the test's JUnit XML and pinned tripwires; confirm every pinned gap (including koin-core's seven named reified refusals) has a matching `docs/FEATURE_PARITY.md` Known gap bullet |

---

## Scope Decision

Scope Decisions locked by `91-RESEARCH.md`/`89-ACCEPTANCE-TEMPLATE.md`, confirmed as applied by execution
(not re-derived):

- **koin-core's module-registration glue fixture is itself out of scope for derivation/smoke-testing —
  confirmed applied.** `koinModuleFixture` is classpath-only Kotlin bytecode exactly like
  `arrowGlueFixture`/`reflectiveTargetFixture`; Kettle never derived it (`DerivedJarAssembler.assemble` was
  only ever called with `koin-core-jvm-4.2.2.jar` as `plainJar`, never the fixture jar).
- **koin-core's three Touchlab `stately-*-jvm` siblings are out of scope for independent
  derivation/smoke-testing — confirmed applied.** All three (`stately-concurrency-jvm`,
  `stately-concurrent-collections-jvm`, `stately-strict-jvm`, 2.1.0) stayed classpath-only siblings, never
  passed as `plainJar`.
- **kotlin-logging's SLF4J/Logback/JUL bridge classes are out of scope — confirmed applied.** None are on
  this probe's resolved classpath (zero SLF4J/Logback/JUL transitive dependency); the library's own
  no-backend `DirectLoggerFactory` fallback is the surface actually exercised.
- **kotlinx-html's non-`stream` rendering backends (DOM-building `kotlinx.html.dom`, JS-target-only API)
  are out of scope — confirmed applied.** Only the JVM `stream`-package `createHTML`/tag-builder surface
  was exercised.
- **kotlinx-collections-immutable's read-only `Immutable*` adapter family is not the headline mechanism —
  confirmed applied.** Assertions targeted the `Persistent*` builder-DSL family the ROADMAP names; the
  `Immutable*` family received no dedicated assertion.
- **No Phase 92 datetime/exposed-core reconciliation work was pulled into this phase — confirmed applied.**
  Zero `*/src/main/*` changes landed in any of this phase's 13 commits (see `91-GATE-EVIDENCE.md`'s own
  "Zero engine fix" section); nothing from Phase 92's own scope was touched.
- **The ROADMAP's own "reified-inline-function boundary probe" framing for kotlin-logging is corrected by
  direct re-measurement (91-02) to a non-reified finding.** `javap -p` against every public class and `*Kt`
  facade in the real `kotlin-logging-jvm-8.0.4.jar` found zero `inline fun <reified T>` declarations
  anywhere in its public API as of this version; the library's own PARTIAL verdict is instead driven
  entirely by one unrelated, incidentally-found gap (the `scalac` setter-assignment internal-compiler-
  assertion crash on `KotlinLoggingConfiguration.loggerFactory`), confirmed and disclosed, not a reified
  refusal.
- **koin-core's expected and accepted PARTIAL verdict is the correct outcome, not a defect — confirmed.**
  All seven reified refusals were confirmed by exact name; the real non-reified companion/module-facade
  surface (`GlobalContext.startKoin`/`.get`/`.stopKoin` plus `Koin.get(KClass, ...)`) is fully usable and
  value-asserted working end to end. Neither this plan nor the closing plan attempted to "fix" the reified
  refusals.

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (the koin-core fixture source set, the four proof tests, the collision test)
- [x] No watch-mode flags
- [x] Feedback latency < 25 min
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-20
