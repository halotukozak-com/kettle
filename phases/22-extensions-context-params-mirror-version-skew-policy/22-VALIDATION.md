---
phase: 22
slug: extensions-context-params-mirror-version-skew-policy
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-05
---

# Phase 22 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 5.14.4 (`gradle/libs.versions.toml`), run via Gradle |
| **Config file** | Per-module `build.gradle.kts` (`useJUnitPlatform()`); no central JUnit config file |
| **Quick run command** | `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.<ClassName>"` (per-module unit) |
| **Full suite command** | `./gradlew build --continue -PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4` (both legs, strictly sequential — established v1.2 concurrent-Gradle-build hazard discipline) |
| **Estimated runtime** | ~9 min per leg for the full gate; ~60-90s for module-scoped quick runs |

---

## Sampling Rate

- **After every task commit:** the single-module `--tests` command for whatever test class that
  task's own acceptance criteria name.
- **After every plan wave:** the owning module's full test suite; `git status --porcelain` on
  `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` confirmed empty, EXCEPT 22-02's
  pre-blessed extension-function operator-alias fix (`kettle-mapper`/`kettle-tasty-emitter`
  `src/main`, per `22-CONTEXT.md`) and any plan deliberately fixing a bug in the shipped IR oracle
  (`kettle-compiler-plugin/src/main`, always allowed).
- **Phase gate (closing plan):** full `./gradlew build --continue` gate green on BOTH Scala matrix
  legs, strictly sequential.
- **Max feedback latency:** ~90 seconds (quick run).

---

## Per-Task Verification Map

*Task IDs are provisional — planner assigns final IDs.*

| Req ID | Behaviour | Test Type | Automated Command | File Exists | Status |
|---|---|---|---|---|---|
| EXTRACT-04 (too-new mv) | Exactly one module-level diagnostic on a too-new `mv`, module still extracts | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataModuleExtractor*"` (or a new dedicated test class) | ❌ W0 | ⬜ pending |
| EXTRACT-04 (too-new mv, end-to-end) | Same policy surfaces correctly through the real `kettle-consumer` pipeline | integration | `./gradlew :kettle-consumer:test --tests "*"` (new test) | ❌ W0 | ⬜ pending |
| EXTRACT-04 (`@Metadata`-less) | Already passes — regression only | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataModuleExtractor*"` | ✅ existing coverage (`MetadataModuleExtractor.kt:132`) | ⬜ pending (regression check) |
| CPARITY-04 (extension fn, dot-syntax) | Real Scala 3 consumer resolves `point.doubled()`, executes | e2e (rung-3), both legs | `./gradlew :kettle-testkit:test --tests "*ExtensionContextParamProofTest*" -PscalaTestVersion={3.3.8,3.8.4}` | ❌ W0 | ⬜ pending |
| CPARITY-04 (context param, given/using) | Real Scala 3 consumer resolves `given`/explicit `using`, executes | e2e (rung-3), both legs | same test class as above | ❌ W0 | ⬜ pending |
| CPARITY-04 (operator alias via extension) | `p1 + p2` resolves and executes via a Kettle-authored extension member, no dependency-class mutation | e2e (rung-3), both legs | same test class, or a dedicated `OperatorAliasExtensionProofTest` (new-code risk) | ❌ W0 | ⬜ pending |
| CPARITY-05 (Mirror, dedicated) | `Mirror.ProductOf`/`Mirror.SumOf` derives and executes, own evidence | e2e (rung-3), both legs | `./gradlew :kettle-testkit:test --tests "*MirrorFormalValidationTest*"` | ❌ W0 — new class, not a re-cite of `DataEnumSealedProofTest` | ⬜ pending |
| DJAR-04 (signed jar) | Assembled successfully into a derived jar, rung-3 executed | e2e (rung-3), both legs | `./gradlew :kettle-consumer:test --tests "*SignedJarAssemblerTest*"` | ❌ W0 — real `jarsigner` fixture | ⬜ pending |
| DJAR-04 (MRJAR) | Every version-dir copy patched, base+versions consistent, or refused with a diagnostic | integration (+ e2e if scope allows) | `./gradlew :kettle-consumer:test --tests "*MultiReleaseJarAssemblerTest*"` | ❌ W0 | ⬜ pending |
| regression | 0 `src/main` changes to `kettle-model` (always) and `kettle-mapper`/`kettle-tasty-emitter` (except 22-02's pre-blessed operator-alias fix) | full gate + `git status --porcelain` | `./gradlew build --continue` both legs | ✅ existing suites | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] A new `MetadataModuleExtractor`-level test (or extend an existing one) asserting exactly-one
      module-level diagnostic on a too-new synthetic `mv`, reusing Phase 19's ASM `mv`-patch
      technique (`MetadataFixtures.kt`, test scope) — covers EXTRACT-04.
- [ ] A `kettle-consumer`-level end-to-end test driving the real pipeline over a too-new-`mv`
      fixture jar — covers EXTRACT-04's "wired through the real pipeline" bar.
- [ ] A new fixture Kotlin source set (mirrors `coreFixture`/`dataEnumSealedFixture`) with: a plain
      extension function, a `context(logger: Logger)` function, and an extension `operator fun` —
      covers CPARITY-04.
- [ ] A rung-3 proof test class for the above fixture, both legs, via `ConsumerJarOracle` — covers
      CPARITY-04.
- [ ] New `kettle-mapper`/`kettle-tasty-emitter` code to route extension-function operator aliases
      through Kettle-authored `extension` members (the `mapFunction` line-1314 early-return gap
      found by research) — production code, not just a fixture.
- [ ] A dedicated `Mirror`-derivation test class with its OWN fixture/evidence (not a re-cite of
      `DataEnumSealedProofTest`) — covers CPARITY-05.
- [ ] A real self-signed toy jar fixture (via `jarsigner`/`keytool`, `ProcessBuilder`-invoked from a
      Gradle test-fixture step) — covers DJAR-04's signed-jar half.
- [ ] A toy MRJAR fixture (base + `META-INF/versions/9/` API-identical variant) — covers DJAR-04's
      MRJAR half.
- [ ] New assembler logic in `kettle-consumer/.../DerivedJarAssembler.kt` (or a sibling file) for
      signature-file stripping + manifest regeneration, and for MRJAR versioned-copy TASTY-attribute
      patching — no test file exists yet because the production code doesn't exist yet.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit + rung-3 acceptance).*

---

## Validation Sign-Off

- [x] All tasks have an `<automated>` verify command or a Wave 0 dependency — Wave 0 items above
  enumerate every net-new fixture/test class the planner must schedule before the tasks that depend
  on them.
- [x] Sampling continuity: no 3 consecutive tasks without automated verify.
- [x] Wave 0 covers all MISSING references — confirmed, no `MISSING` sentinel used.
- [x] No watch-mode flags — confirmed.
- [x] Feedback latency < 90s (quick run) — module-scoped `--tests` runs stay in this range.
- [x] `nyquist_compliant: true` set in frontmatter.

**Approval:** approved 2026-09-05 (derived directly from `22-RESEARCH.md`'s Validation Architecture
section; research confidence HIGH on all cited claims)
