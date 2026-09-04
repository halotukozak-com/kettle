---
phase: 04
slug: data-classes-enums
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-15
---

# Phase 04 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property               | Value                                                                                                             |
|------------------------|-------------------------------------------------------------------------------------------------------------------|
| **Framework**          | JUnit 5 (`junit-jupiter:5.14.4`, project-wide standard, already wired in every module)                            |
| **Config file**        | Per-module `tasks.test { useJUnitPlatform() }` (already present)                                                  |
| **Quick run command**  | `./gradlew :kettle-tasty-emitter:test --tests "*DataClass*"` / `--tests "*Enum*"`                                 |
| **Full suite command** | `export JAVA_HOME=$(/usr/libexec/java_home -v 25) && ./gradlew build --continue` (both `-PscalaTestVersion` legs) |
| **Estimated runtime**  | ~90 seconds (targeted) / ~6 minutes (full suite, both legs)                                                       |

---

## Sampling Rate

- **After every task commit:** Run the targeted `--tests "*<Feature>*"` command for the feature just touched
- **After every plan wave:** Run the full `TastyInspector`/`ScalaOracle` acceptance tier for every feature touched in
  that wave, on the default Scala 3 leg
- **Before `/gsd:verify-work`:** Full suite must be green on **both** `-PscalaTestVersion` legs (3.3.8 LTS + 3.8.4
  latest)
- **Max feedback latency:** ~90 seconds

---

## Per-Task Verification Map

| Task ID              | Plan | Wave | Requirement | Test Type  | Automated Command                                                                   | File Exists | Status     |
|----------------------|------|------|-------------|------------|-------------------------------------------------------------------------------------|-------------|------------|
| 04-W0-01             | 00   | 0    | DATA-01/02  | unit       | `./gradlew :kettle-tasty-emitter:test --tests "*CaseClassGroundTruthTest*"`         | ❌ W0       | ⬜ pending |
| 04-W0-02             | 00   | 0    | DATA-01/02  | unit       | `./gradlew :kettle-tasty-emitter:test --tests "*EnumGroundTruthTest*"`              | ❌ W0       | ⬜ pending |
| 04-W0-03             | 00   | 0    | DATA-01/02  | unit       | `./gradlew :kettle-compiler-plugin:test --tests "*DataClassIrOriginTest*"`          | ❌ W0       | ⬜ pending |
| 04-DATA01-acceptance | TBD  | TBD  | DATA-01     | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*DataClassAcceptanceTest*"`        | ❌ W0       | ⬜ pending |
| 04-DATA01-unapply    | TBD  | TBD  | DATA-01     | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*DataClassUnapplyAcceptanceTest*"` | ❌ W0       | ⬜ pending |
| 04-DATA02-simple     | TBD  | TBD  | DATA-02     | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*SimpleEnumAcceptanceTest*"`       | ❌ W0       | ⬜ pending |
| 04-DATA02-classcase  | TBD  | TBD  | DATA-02     | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*EnumClassCaseAcceptanceTest*"`    | ❌ W0       | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*Exact task IDs/waves/plans to be finalized by the planner; this map will be reconciled once PLAN.md files exist.*

---

## Wave 0 Requirements

- [ ] `kettle-tasty-emitter/src/test/kotlin/.../CaseClassGroundTruthTest.kt` — extends Phase 2's `TastyGroundTruthTest`
  pattern with a multi-field case class fixture, using `TastyInspector`/`tasty-query` to confirm `Product`/
  `Mirror.Product` membership and `canEqual`/`unapply` shape
- [ ] `kettle-tasty-emitter/src/test/kotlin/.../EnumGroundTruthTest.kt` — same, for both a simple-case and a class-case
  enum fixture
- [ ] `kettle-compiler-plugin/src/test/kotlin/.../DataClassIrOriginTest.kt` — resolves the `IrDeclarationOrigin`
  question for overridden `equals`/`hashCode`/`toString` before the extraction rule is finalized
- [ ] Framework install: none needed — JUnit 5, `tasty-query`, and `scala3-compiler` (via `ScalaOracle`) are already
  resolvable from every relevant module's existing `build.gradle.kts`

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (structural `TastyInspector` + real-compile-and-run
`ScalaOracle` acceptance tests).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 90s (targeted) / full suite gated only at wave/phase boundaries
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-08-15
