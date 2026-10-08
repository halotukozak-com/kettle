---
phase: 71
slug: engine-fixes-default-value-typealias-alias
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-07
---

# Phase 71 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), Gradle `test` task, Kotlin 2.4.0 test sources |
| **Config file** | per-module `build.gradle.kts` (no central JUnit config file) |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.<NewExpectActualDefaultTest>' --console=plain` (KMP-04) / `./gradlew :kettle-metadata-frontend:test --tests 'dev.kettle.metadata.<NewAbbreviatedTypeTest>' --console=plain` (KMP-05) |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:test --console=plain` and `:kettle-metadata-frontend:test --console=plain` (module-scoped); `./scripts/blanket-gate.sh` (both Scala legs) for the closing-plan full-project gate |
| **Estimated runtime** | ~30-90s single targeted test; full module suite a few minutes; blanket gate ~2h/leg per Phase 70 precedent |

---

## Sampling Rate

- **After every task commit:** Run the single new/affected test class only, targeted via `--tests`.
- **After every plan wave:** Run both modules' full `test` task (`:kettle-compiler-plugin:test`, `:kettle-metadata-frontend:test`) plus the pickler golden-byte test (`:kettle-tasty-emitter:test --tests '*Scala3TreePickler*'`) to directly verify SC4's "zero golden-byte movement" claim.
- **Before `/gsd:verify-work`:** Full-project gate (`./scripts/blanket-gate.sh`), both Scala legs, per Phase 70's own closing-plan precedent — re-check (don't re-litigate) the three pre-existing failures logged in `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/deferred-items.md` if they resurface.
- **Max feedback latency:** ~90 seconds (single targeted test).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 71-01-01 | 01 | 1 | KMP-04 | unit (differential extraction, mpp vs plain) | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.ExpectActualDefaultExtractionTest'` | ❌ W0 — created by this task | ⬜ pending |
| 71-01-02 | 01 | 1 | KMP-04 | acceptance (real scalac -Werror + JVM) | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.ExpectActualDefaultAcceptanceTest'` | ❌ W0 — created by this task | ⬜ pending |
| 71-01-03 | 01 | 1 | KMP-04 | contingent fix + ordinary-default regression | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.ExpectActualDefault*' --tests 'dev.kettle.plugin.DefaultArgument*' --tests 'dev.kettle.plugin.ConstructorDefault*'` | derived | ⬜ pending |
| 71-02-01 | 02 | 1 | KMP-05 | fixture hygiene (real multiplatform kotlinc metadata) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.ActualTypeAliasFixtureHygieneTest'` | ❌ W0 — created by this task | ⬜ pending |
| 71-02-02 | 02 | 1 | KMP-05 | ground truth (real scalac TASTY) | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.GenericTypeAliasGroundTruthTest'` | ❌ W0 — created by this task | ⬜ pending |
| 71-03-01/02 | 03 | 2 | KMP-05 | shape acceptance (Kettle TASTY read by scalac) + golden bytes | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.GenericTypeAliasShapeAcceptanceTest' --tests 'dev.kettle.emitter.Scala3TreePicklerTest'` | ❌ W0 — Task 1 creates (RED) | ⬜ pending |
| 71-04-01/02 | 04 | 2 | KMP-05 | unit (consumer-path extraction over fixture jar) | `./gradlew :kettle-metadata-frontend:test --tests 'dev.kettle.metadata.AbbreviatedTypeAliasTest'` | ❌ W0 — Task 1 creates (RED) | ⬜ pending |
| 71-05-01 | 05 | 3 | KMP-05 | unit (mapper bridge) | `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.PlatformTypeAliasMappingTest'` | ❌ W0 — created by this task | ⬜ pending |
| 71-05-02 | 05 | 3 | KMP-05 | acceptance (derive -> scalac -Werror -> JVM -> TASTY read-back) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.ActualTypeAliasConsumerProofTest'` | ❌ W0 — created by this task | ⬜ pending |
| 71-06-01 | 06 | 4 | KMP-04 + KMP-05 | SC4 regression + full gate | SC4 suites + `./scripts/blanket-gate.sh` both legs | derived | ⬜ pending |
| 71-06-02/03 | 06 | 4 | both | evidence + bookkeeping | `71-GATE-EVIDENCE.md`; hand-edited REQUIREMENTS/ROADMAP/STATE | derived | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] A new KMP-04 regression test class under `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/` — re-measures RESEARCH.md's headline finding (both top-level and class-member `actual fun` shapes) via the existing `KettleCompilation.compile`/`compileFiles` kctfork harness (`-Xmulti-platform`/`-Xcommon-sources`), widened to cover secondary constructors, suspend functions, value-class hosts, and non-trailing/multi-parameter defaults not checked by research. Escalates to a real production-code fix only if a genuine gap turns up (research found `hasDefault` already reads `true` for the two shapes measured).
- [ ] A new KMP-05 regression test class under `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/` — exercises `MetadataTypeMapper.classifierRef`'s new `abbreviatedType`-preference logic (scoped to `ResolvedClassifier.JavaOrMetadataless` expansion targets, per RESEARCH.md's recommendation) against a synthetic fixture (hand-written `.class`/`@Metadata` or a tiny real `kotlinc`-compiled module) — NOT the real `atomicfu-jvm` dependency, confirmed stale for this shape.
- [ ] No new test framework/fixture infrastructure needed — both `KettleCompilation` (producer path) and `kettle-metadata-frontend`'s existing `MetadataReader`/`ClasspathIndex` test scaffolding (consumer path) already support what both new tests need.

---

## Manual-Only Verifications

*None — both KMP-04 and KMP-05 have automated verification paths (unit + real-compile/real-JVM-execution acceptance tests).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: 100% of tasks carry automated verify
- [x] Wave 0 covers all MISSING references (KMP-04 and KMP-05 regression test classes)
- [x] No watch-mode flags
- [x] Feedback latency < 90s for per-task sampling (full gate is a known, accepted exception at the closing plan, matching Phase 70's own precedent)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-07 (derived from 71-RESEARCH.md's own "## Validation Architecture" section)
