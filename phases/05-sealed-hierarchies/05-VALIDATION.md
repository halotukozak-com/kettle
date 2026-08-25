---
phase: 5
slug: sealed-hierarchies
status: planned
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-25
---

# Phase 5 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter:junit-jupiter`), consistent across all six modules |
| **Config file** | none — no sealed-hierarchy-specific test infra exists yet; existing per-module `build.gradle.kts` test blocks apply unchanged (see Wave 0) |
| **Quick run command** | `./gradlew :kettle-model:test :kettle-mapper:test` |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test` |
| **Estimated runtime** | ~ same order as Phase 4's downstream gate (real kotlinc/scalac round trips dominate) |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew :kettle-model:test :kettle-mapper:test` (fast, no real-compiler round trip)
- **After every plan wave:** Run the quick-run command plus `:kettle-tasty-emitter:test` (adds real-scalac acceptance tests)
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** consistent with Phase 4's established gate

---

## Per-Task Verification Map

| Req ID | Behavior | Test Type | Automated Command | File Exists |
|--------|----------|-----------|--------------------|-------------|
| SEALED-01 | A hand-built `Scala3ClassDef(isSealed=true, isTrait=true, annotations=[...])` pickles to the measured `SEALED TRAIT` + class-shaped `@Child` byte shape and a real scalac accepts it as a valid sealed trait + case-class hierarchy | ground-truth + real-scalac acceptance | `./gradlew :kettle-tasty-emitter:test --tests "*SealedGroundTruthTest*" --tests "*SealedShapeAcceptanceTest*"` | ❌ W0 |
| SEALED-01 | A real Kotlin `sealed interface`/`sealed class` compiled through the real kotlinc+Kettle plugin produces TASTY a real scalac resolves as `sealed trait`/`sealed abstract class` (never emits a Scala 3 `enum`) | real-pipeline acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*SealedHierarchyAcceptanceTest*"` | ❌ W0 |
| SEALED-02 | A sealed hierarchy whose direct subclasses are declared across two (or more) separate Kotlin files in the same module compiles through `IrModuleExtractor`/`KettleCompilation.compile(multiple sources)` with `KClassDecl.sealedSubclasses` complete | unit (extractor) + real-pipeline acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --tests "*MultiFileSealedHierarchyAcceptanceTest*"` | ❌ W0 |
| SEALED-03 | A `match` over a nested (2+ level) sealed hierarchy is exhaustiveness-checked correctly at every level — a real scalac `-Werror` compile of an exhaustive match at each level succeeds, and a deliberately non-exhaustive match at an INTERMEDIATE (not just root) level is genuinely diagnosed | real-scalac typecheck-only (rung 1 of the three-rungs pattern) | `./gradlew :kettle-tasty-emitter:test --tests "*NestedSealedExhaustivenessAcceptanceTest*"` | ❌ W0 |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky — all rows ⬜ pending, no tasks executed yet*

---

## Wave 0 Requirements

- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SealedGroundTruthTest.kt` — measures the exact flag order for the `isTrait=true, isSealed=true` combination and confirms/refutes whether `Scala3TreePickler`'s current hardcoded order needs fixing, plus the `sealed abstract class` root shape, against real scalac 3.3.8/3.8.4, following the exact `CaseClassGroundTruthTest`/`EnumGroundTruthTest` pattern and reusing `AstDecoder`/`TastyDump` (`dev.kettle.emitter.support`, already exist)
- [ ] A hand-built `Scala3ClassDef` sealed-hierarchy fixture proving the new `Scala3Annotation.typeArgument` pickler path end-to-end (`Scala3TreePickler` unit test + a real-scalac `SealedShapeAcceptanceTest`, mirroring `CaseClassShapeAcceptanceTest`/`EnumShapeAcceptanceTest`)
- [ ] A real-Kotlin-through-real-pipeline multi-file acceptance test (SEALED-02) using the already-existing `KettleCompilation.compile(vararg sources)` multi-source support — no new test-support code needed, only a new test file
- [ ] A real-Kotlin-through-real-pipeline nested/multi-level acceptance test (SEALED-03), including a deliberately non-exhaustive `match` at an intermediate sealed level (not just the root) to prove the diagnostic fires at every level
- [ ] Framework install: none — all test infrastructure (JUnit 5, kctfork, `ScalaOracle`, `AstDecoder`/`TastyDump`, `KettleCompilation`) already exists and needs no new dependencies

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (ground-truth measurement + real-scalac acceptance, matching the pattern established in Phases 2-4).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies — confirmed by gsd-plan-checker across all 14 tasks in the 6 plans (05-01/05-02 fill the Wave 0 gaps this file lists; every dependent plan `depends_on` them)
- [x] Sampling continuity: no 3 consecutive tasks without automated verify — confirmed by gsd-plan-checker
- [x] Wave 0 covers all MISSING references — 05-01 (ground truth) and 05-02 (extractor) resolve every open item listed above
- [x] No watch-mode flags
- [x] Feedback latency acceptable (real-compiler round trips dominate, consistent with Phase 4)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-08-25 (gsd-plan-checker: 0 blockers, 2 non-blocking warnings — see 05-04/05-06 SUMMARYs for resolution)

**Note:** Per-Task Verification Map rows above still show `❌ W0` / "no tasks executed yet" — that reflects pre-execution state (test files don't exist on disk yet), not a planning gap. Update those rows to ✅ as each plan's SUMMARY lands.
