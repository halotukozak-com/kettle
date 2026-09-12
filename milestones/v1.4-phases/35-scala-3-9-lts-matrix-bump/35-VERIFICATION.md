---
phase: 35-scala-3-9-lts-matrix-bump
verified: 2026-09-12T16:02:15Z
status: passed
score: 8/8 must-haves verified
---

# Phase 35: Scala 3.9 LTS Matrix Bump Verification Report

**Phase Goal:** Kettle's Scala 3 test matrix is current with Scala 3.9.0 LTS (released 2026-09-03): the
"latest" leg moves from 3.8.4 to 3.9.0, the 3.3.8 LTS floor is unchanged, and the entire v1.4 engine-fix
surface (Phases 30-34.1) is re-validated on the new matrix with the same rung-3 evidence bar. Pure
infrastructure: a version-currency bump and re-gate, not new engine capability.
**Verified:** 2026-09-12T16:02:15Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `kettleScalaLatestVersion=3.9.0` / `kettleScalaLtsVersion=3.3.8` in `gradle.properties` | ✓ VERIFIED | Read file directly: both lines present, byte-exact. |
| 2 | `tasty-core` bump decision written down (either way), against real Maven Central evidence | ✓ VERIFIED | `gradle/libs.versions.toml` comment + `evidence/35-01-tasty-core-decision.txt`; independently re-fetched `tasty-core_3` maven-metadata.xml, confirmed 3.9.0 exists (deliberate non-adoption, not availability gap). |
| 3 | Real Gradle resolution: default leg → `scala3-compiler_3:3.9.0`, `-PscalaTestVersion=3.3.8` leg → `:3.3.8` | ✓ VERIFIED | Independently re-ran `./gradlew :kettle-testkit:dependencies --configuration scalaOracle`: resolved `scala3-compiler_3:3.9.0` (matches evidence transcript). |
| 4 | Every version-conditional test site in `kettle-tasty-emitter` / `kettle-testkit` explicitly names 3.9.0, real-measured not inherited | ✓ VERIFIED | `grep -n '"3.9.0"'` on all 7 named files confirms explicit branches; independently re-ran `:kettle-tasty-emitter:test --tests "*TastyHeaderVersionTest*" --tests "*TastyGroundTruthTest*"` on both legs (8/8 PASS each, real BUILD SUCCESSFUL) and `:kettle-testkit:test --tests "*ConsumerJarProofTest*"` (6/6 PASS, real BUILD SUCCESSFUL). |
| 5 | Full engine test suite green on both new legs, zero new failures vs. Phase 30-34.1 baseline | ✓ VERIFIED | `evidence/35-06-gate-scala-3.9.0.txt` / `-3.3.8.txt`: 224c/1614t/0f both legs, UNATTRIBUTED DELTAS: 0, matches 34.1's own baseline exactly. Spot-re-ran two module test subsets live — real BUILD SUCCESSFUL matching claimed counts. |
| 6 | Real rung-3 proof: Kettle-emitted TASTY 28.3-0 loaded without error by real scalac 3.9.0 (derive → compile → JVM execute) | ✓ VERIFIED | `evidence/35-05-arrow-rung3-scala-3.9.0.txt`: "Compiled project (Scala 3.9.0, JVM (21))", compiler version independently proven via the real resolved Bloop/BSP classpath entry (`scala3-compiler_3-3.9.0.jar`), full stdout markers through "Done." |
| 7 | Docs current with 3.9.0; "next LTS" wording reconciled to "current LTS" | ✓ VERIFIED | `docs/version-configuration.md`, `docs/tasty-version-target.md`, `README.md`, `docs/USAGE.md`, `docs/FEATURE_PARITY.md` all grep-confirmed to name 3.9.0; repo-wide sweep for bare `3.8.4` outside tasty-core lines returns empty. |
| 8 | Frozen boundary: zero Kettle engine `src/main` files changed anywhere in the repo across the phase | ✓ VERIFIED | Independently re-derived anchor from `git log --format=%H --reverse -- .planning/phases/35-.../ \| head -1`'s parent (`90c1ee6`, reproduced fresh, matches 35-06's own derivation) and re-ran the unscoped/scoped/per-module diffs: unscoped glob hits only `examples/consumer-showcase/src/main/scala/{Describe,Main}.scala` (user's own pre-existing, already-committed work, unrelated to Phase 35, matching Phase 34.1's established precedent); scoped (`:!examples/*`) and all 10 individual Kettle-module `src/main` diffs are empty. |

**Score:** 8/8 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `gradle.properties` | `kettleScalaLatestVersion=3.9.0`, `kettleScalaLtsVersion=3.3.8` | ✓ VERIFIED | Confirmed byte-exact on disk. |
| `gradle/libs.versions.toml` | `tastyCore = "3.8.4"` unchanged + no-bump rationale; `tastyQuery = "1.9.0"` bumped | ✓ VERIFIED | Both pins confirmed; tasty-query 1.9.0 independently confirmed to exist on Maven Central (fresh curl). |
| `.github/workflows/ci.yml` | Comment-and-exemption-list-only diff (tastyQuery added to VERSCFG-03 exception clause) | ✓ VERIFIED | `git diff 8892afe -- .github/workflows/ci.yml` shows exactly a comment update + one grep exclusion pattern extension; zero logic change; explicitly authorized by ROADMAP's "Unfrozen this phase: CI matrix config." |
| `kettle-tasty-emitter/src/test/.../TastyHeaderVersionTest.kt`, `TastyGroundTruthTest.kt`, `Scala3ShapeGroundTruthTest.kt`, `stdlib/StdlibSymbolsTest.kt`, `support/TastyDump.kt` | 3.9.0-explicit version-guard repairs | ✓ VERIFIED | grep confirms explicit `"3.9.0"` branches; live re-run green on both legs. |
| `kettle-testkit/src/test/.../ScalaOracleSmokeTest.kt`, `ConsumerJarOracleSmokeTest.kt`, `consumer/ConsumerJarProofTest.kt` | 3.9.0-explicit version-guard repairs | ✓ VERIFIED | grep confirms explicit branches; live re-run green (`ConsumerJarProofTest` 6/6 PASS). |
| `docs/version-configuration.md`, `docs/tasty-version-target.md`, `README.md`, `docs/USAGE.md`, `docs/FEATURE_PARITY.md` | Current with 3.9.0, "next LTS" wording reconciled | ✓ VERIFIED | Content grep-confirmed against claimed lines. |
| `.planning/phases/35-.../evidence/*` (14 files) | Real transcripts for every plan's claims | ✓ VERIFIED | All 14 files present on disk; spot-checked content against independently re-run commands — matches. |
| `.planning/phases/35-.../35-GATE-EVIDENCE.md` | Five `## Verdict: PASS` sections | ✓ VERIFIED | Present, all 5 SC verdicts PASS, each citing real evidence. |
| `.planning/REQUIREMENTS.md` | SCALA39-01/02 `[x]` Validated, Coverage 15/15 | ✓ VERIFIED | Confirmed `[x]` ticks, Traceability rows, "Validated: 15/15", "Pending: 0/15". |
| `.planning/ROADMAP.md` | Phase 35 `[x]`, all 6 plans `[x]`, SC5 no longer cites stale `Handshake` | ✓ VERIFIED | Phase 35 checklist `[x]`, Progress table row "Complete", SC5 text now cites `Sorter`'s cyclic-reference gap with an explicit edit note explaining the `Handshake`→`Sorter` substitution. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `gradle.properties` | CI matrix generation | `kettleScalaLatestVersion=3.9.0` read by ci.yml's gen step | ✓ WIRED | `evidence/35-01-version-resolution-scala-3.9.0.txt` Part D: `scala3-versions=["3.3.8","3.9.0"]`, reproduced verbatim from ci.yml. |
| `gradle.properties` | resolved `scalaOracle` configuration | `./gradlew :kettle-testkit:dependencies --configuration scalaOracle` | ✓ WIRED | Independently re-ran, resolved `scala3-compiler_3:3.9.0` on default leg. |
| `examples/arrow-showcase/scala-consumer/Main.scala` | real scalac 3.9.0 reading Kettle-derived TASTY 28.3-0 | `scala-cli run ... --scala 3.9.0` | ✓ WIRED | `evidence/35-05-arrow-rung3-scala-3.9.0.txt`: full 3-step transcript, compiler version independently proven via resolved Bloop/BSP classpath. |
| `evidence/35-02/35-03` measured-divergence files | `.planning/research/unsupported-construct-triage.md` / `post-v1.4-candidates.md` | named Scala 3.9.0 readings appended | ✓ WIRED | Both triage docs contain "Phase 35" dated readings for A6-A10 and the ByteString entry; closing statement "Phase 35 found 0 residual(s) that reproduce only on Scala 3.9.0" present in both. |
| `35-GATE-EVIDENCE.md` | ROADMAP Phase 35 SC1-SC5 | one `## Verdict: PASS` per criterion, quoting committed evidence | ✓ WIRED | All 5 present, each citing real evidence files verified above. |
| `.planning/REQUIREMENTS.md` | SCALA39-01/SCALA39-02 | hand-edited `[x]` ticks + Traceability rows + Coverage counts | ✓ WIRED | Confirmed directly in file. |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| SCALA39-01 | 35-01, 35-02, 35-03, 35-04, 35-06 | "latest" leg 3.8.4→3.9.x, LTS floor unchanged, tasty-core decision written down, docs updated | ✓ SATISFIED | `gradle.properties`, `gradle/libs.versions.toml`, docs sweep, `REQUIREMENTS.md` `[x]` with cited evidence. |
| SCALA39-02 | 35-05, 35-06 | Full suite green on both legs + rung-3 real-library proof + residual routing | ✓ SATISFIED | `35-GATE-EVIDENCE.md` SC2/SC3/SC5, `35-06-gate-*.txt`, `35-05-arrow-rung3-*.txt`, `REQUIREMENTS.md` `[x]` with cited evidence. |

No orphaned requirements: REQUIREMENTS.md maps exactly SCALA39-01/SCALA39-02 to Phase 35, both declared in plan frontmatter (35-01 through 35-06), both accounted for above.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| — | — | none found | — | Scanned all 10 phase-modified source/config files (test files, gradle.properties, libs.versions.toml, ci.yml) for TODO/FIXME/XXX/HACK/placeholder markers — none present. |

### Human Verification Required

None. This phase is pure version-matrix infrastructure with fully automatable success criteria (version
literals, real `./gradlew` builds, real derive→compile→execute pipeline, doc greps, git diffs) — all
independently re-verified above with live re-runs, not merely trusted from committed transcripts.

### Gaps Summary

None. All 8 derived observable truths verified against the live codebase, not merely against SUMMARY
claims. Independent re-runs performed:
- `./gradlew :kettle-testkit:dependencies --configuration scalaOracle` (default leg → 3.9.0, live)
- `./gradlew :kettle-tasty-emitter:test --tests "*TastyHeaderVersionTest*" --tests "*TastyGroundTruthTest*"` on both legs (8/8 PASS each, live BUILD SUCCESSFUL)
- `./gradlew :kettle-testkit:test --tests "*ConsumerJarProofTest*"` (6/6 PASS, live BUILD SUCCESSFUL)
- Fresh `curl` against Maven Central for `tasty-query_3` (1.9.0 exists)
- Frozen-boundary anchor independently re-derived (`90c1ee6`, matches 35-06's own derivation) and all diff checks (unscoped, scoped, per-module, ci.yml content) reproduced live with identical results to the committed evidence
- `git log --oneline --all` confirms all 15 commits claimed across 35-01 through 35-06 exist
- `.planning/REQUIREMENTS.md` and `.planning/ROADMAP.md` read directly, confirming `[x]` ticks, 15/15 Coverage, and the corrected SC5 wording (Sorter replacing stale Handshake)

Phase goal achieved: the Scala 3 test matrix is current with 3.9.0 LTS, the 3.3.8 floor is unchanged, and
the full v1.4 engine-fix surface is re-validated on the new matrix at the same rung-3 evidence bar. This
closes the v1.4 Engine Hardening milestone at 15/15 requirements Validated.

---
_Verified: 2026-09-12T16:02:15Z_
_Verifier: Claude (gsd-verifier)_
