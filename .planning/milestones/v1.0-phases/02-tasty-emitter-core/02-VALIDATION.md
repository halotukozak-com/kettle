---
phase: 2
slug: tasty-emitter-core
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-01
---

# Phase 2 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property               | Value                                                                                                                                 |
|------------------------|---------------------------------------------------------------------------------------------------------------------------------------|
| **Framework**          | JUnit 5 (Jupiter) 5.14.4, via Gradle `useJUnitPlatform()` — same as Phase 1, already wired in `kettle-tasty-emitter/build.gradle.kts` |
| **Config file**        | `kettle-tasty-emitter/build.gradle.kts` (exists; `tasks.test { useJUnitPlatform() }` already present)                                 |
| **Quick run command**  | `./gradlew :kettle-tasty-emitter:test --tests "*ClassPicklerTest*"`                                                                   |
| **Full suite command** | `./gradlew build --continue`                                                                                                          |
| **Estimated runtime**  | ~60-120 seconds (reuses Phase 1's in-process `dotc` round-trip harness)                                                               |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew :kettle-tasty-emitter:test` (fast leg)
- **After every plan wave:** Run `./gradlew build --continue` (full suite, all modules, both Scala 3 matrix legs if
  local `-PscalaTestVersion` override is used)
- **Before `/gsd:verify-work`:** Full suite green, AND explicitly run the round-trip test against **both** the 3.3.8 LTS
  leg and the 3.8.4 latest leg — EMIT-03 is specifically about the LTS floor, so the 3.3.8 leg passing is the actual
  acceptance bar, not just whichever leg is the local default
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

| Task ID  | Plan | Wave | Requirement      | Test Type                                                       | Automated Command                                                            | File Exists | Status     |
|----------|------|------|------------------|-----------------------------------------------------------------|------------------------------------------------------------------------------|-------------|------------|
| 02-01-01 | 01   | 1    | EMIT-01, EMIT-03 | build wiring                                                    | `./gradlew :kettle-tasty-emitter:compileTestKotlin`                          | ❌ W0       | ⬜ pending |
| 02-01-02 | 01   | 1    | EMIT-01, EMIT-03 | integration (ground truth)                                      | `./gradlew :kettle-tasty-emitter:test --tests "*TastyGroundTruthTest*"`      | ❌ W0       | ⬜ pending |
| 02-01-03 | 01   | 1    | EMIT-01          | unit (model compiles)                                           | `./gradlew :kettle-tasty-emitter:compileKotlin`                              | ❌ W0       | ⬜ pending |
| 02-02-01 | 02   | 2    | EMIT-03          | unit (version + name table bytes)                               | `./gradlew :kettle-tasty-emitter:test --tests "*NameTableWriterTest*"`       | ❌ W0       | ⬜ pending |
| 02-02-02 | 02   | 2    | EMIT-01, EMIT-03 | unit (header/UUID vs real scalac)                               | `./gradlew :kettle-tasty-emitter:test --tests "*TastyFileWriterTest*"`       | ❌ W0       | ⬜ pending |
| 02-02-03 | 02   | 2    | EMIT-01          | unit (class-file attributes)                                    | `./gradlew :kettle-tasty-emitter:test --tests "*CompanionClassWriterTest*"`  | ❌ W0       | ⬜ pending |
| 02-03-01 | 03   | 2    | EMIT-02          | unit (compiles)                                                 | `./gradlew :kettle-tasty-emitter:compileKotlin`                              | ❌ W0       | ⬜ pending |
| 02-03-02 | 03   | 2    | EMIT-02          | unit (tasty-query lookup, both legs)                            | `./gradlew :kettle-tasty-emitter:test --tests "*StdlibSymbolsTest*"`         | ❌ W0       | ⬜ pending |
| 02-04-01 | 04   | 3    | EMIT-01, EMIT-02 | unit (golden bytes + differential vs scalac)                    | `./gradlew :kettle-tasty-emitter:test --tests "*ClassPicklerTest*"`          | ❌ W0       | ⬜ pending |
| 02-04-02 | 04   | 3    | EMIT-01          | integration (on-disk emission + tasty-query read-back)          | `./gradlew :kettle-tasty-emitter:test --tests "*TastyEmitterTest*"`          | ❌ W0       | ⬜ pending |
| 02-05-01 | 05   | 4    | EMIT-01, EMIT-02 | integration (compile-and-execute + TASTY-is-read discriminator) | `./gradlew :kettle-tasty-emitter:test --tests "*MinimalClassRoundTripTest*"` | ❌ W0       | ⬜ pending |
| 02-05-02 | 05   | 4    | EMIT-03          | unit (header pinning) + docs                                    | `./gradlew :kettle-tasty-emitter:test --tests "*TastyHeaderVersionTest*"`    | ❌ W0       | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*Every command above must be run on BOTH matrix legs (default 3.8.4 and `-PscalaTestVersion=3.3.8`); the 3.3.8 leg is
EMIT-03's actual acceptance bar.*

---

## Wave 0 Requirements

- [ ] `.../emitter/model/MinimalClassDef.kt` + `QualifiedRef.kt` — phase-scoped tree model, covers EMIT-01 (plan 02-01)
- [ ] `.../emitter/support/TastyDump.kt` + `JavaClassStub.kt` — read-side instrument and companion-class generator
  reused by plans 02-02, 02-04, 02-05 (plan 02-01)
- [ ] `.../emitter/pickle/TastyVersionTarget.kt` — hardcoded `(28, 3, 0)`, covers EMIT-03; must NOT delegate to
  `tasty-core_3:3.8.4`'s baked-in `28/8/0` (plan 02-02)
- [ ] `.../emitter/pickle/NameTableWriter.kt` + `TastyFileWriter.kt` — name table, header, UUID, section assembly (plan
  02-02)
- [ ] `.../emitter/classfile/CompanionClassWriter.kt` — `TASTY` + `Scala` class attributes; without them scalac silently
  ignores the `.tasty` (plan 02-02)
- [ ] `.../emitter/stdlib/StdlibSymbols.kt` — `tasty-query`-backed lookup wrapper, covers EMIT-02 (plan 02-03)
- [ ] `.../emitter/pickle/ClassPickler.kt` + `TastyEmitter.kt` — the pickler and its facade, covers EMIT-01 (plan 02-04)

Open questions from `02-RESEARCH.md` that were settled empirically during planning and no longer need Wave 0 checks:

- Minimal fixture parent shape: both `java.lang.Object` and `scala.Any` work as a class parent in emitted TASTY
  (measured)
- Positions/Comments sections: omittable; an ASTs-only file is accepted by scalac 3.3.8, scalac 3.8.4 and tasty-query
  1.8.0 (measured)
- `tasty-query 1.8.0` API surface: javap-verified; `defn().{AnyClass,ObjectClass,ProductClass,...}`,
  `displayFullName()`, `findTopLevelClass(String)` all confirmed. `findSymbolFromRoot` takes a `List<Name>`, not a
  `String`
- `kettle-testkit` class names/signatures: Phase 1 has landed; `ScalaOracle`, `TastyInspector`, `ScalaFixtures`,
  `ConsumerFixtures` are on disk

New Wave 0 finding that was NOT in the research pass: the companion `.class` must carry `TASTY` (16-byte UUID) and
`Scala` (0-byte) attributes, or scalac never opens the `.tasty` at all. Plan 02-02 implements it; plan 02-05 adds the
discriminating test.

*This phase builds on Phase 1's scaffolding (`kettle-tasty-emitter` module, version catalog) — no from-zero Wave 0
needed for build infrastructure, only for the emitter's own source files listed above.*

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** ready — all 12 tasks carry an `<automated>` verify command
