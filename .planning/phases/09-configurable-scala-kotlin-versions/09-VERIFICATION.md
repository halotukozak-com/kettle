---
phase: 09-configurable-scala-kotlin-versions
verified: 2026-08-28T16:04:39Z
status: passed
score: 13/13 must-haves verified
---

# Phase 9: Configurable Scala & Kotlin Versions Verification Report

**Phase Goal:** The Scala 3 and Kotlin compiler versions Kettle builds/tests against are configurable rather
than hardcoded, so the project can track new Scala/Kotlin releases (including symbolic channels like Scala's
3.LTS/3.NEXT) without source changes.
**Verified:** 2026-08-28T16:04:39Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | A developer can change which Scala 3 version the whole test matrix resolves by editing one line in `gradle.properties` | ✓ VERIFIED | `gradle.properties` has `kettleScalaLtsVersion=3.3.8` / `kettleScalaLatestVersion=3.8.4`; all four `scalaOracle`-owning modules read them via `findProperty` fallback chain (grep-verified) |
| 2 | `-PscalaTestVersion=3.3.8` still selects the LTS leg in all four modules that own `scalaOracle` | ✓ VERIFIED | `./gradlew :kettle-testkit / :kettle-tasty-emitter / :kettle-compiler-plugin / :kettle-gradle-plugin` accessors all identical; full `./gradlew build --continue -PscalaTestVersion=3.3.8` ran green |
| 3 | Bumping the test-matrix Scala version does NOT change `tasty-core`'s version | ✓ VERIFIED | `tastyCore = "3.8.4"` is an independent catalog key in `gradle/libs.versions.toml`; `tasty-core` library's `version.ref` points at `tastyCore`, not at any test-matrix property |
| 4 | No Scala 3 test-matrix version literal remains in `libs.versions.toml` or any `build.gradle.kts` | ✓ VERIFIED | Repo-wide grep for `3.3.8`/`3.8.4`/`scala3Latest`/`scala3Lts` outside `gradle.properties`/build/examples/.planning returns only the deliberate `tastyCore = "3.8.4"` line |
| 5 | A developer can change which Kotlin version Kettle builds/tests against by editing one line in `gradle.properties` | ✓ VERIFIED | `kettleKotlinVersion=2.4.0` in `gradle.properties`; drives `pluginManagement`, `kotlin-compiler`, `kotlin-gradle-plugin-api`, `kettle.kotlinVersion` |
| 6 | `-PkotlinVersion=<X>` overrides the default for a single invocation, including the KGP itself | ✓ VERIFIED | `settings.gradle.kts`'s `pluginManagement` reads `providers.gradleProperty("kotlinVersion").orElse(providers.gradleProperty("kettleKotlinVersion")).get()`; live `./gradlew :kettle-model:dependencies -PkotlinVersion=2.4.0` resolved `kotlin-stdlib:2.4.0` |
| 7 | All four Kotlin-version consumption sites move together from one value | ✓ VERIFIED | `kettle-compiler-plugin`/`kettle-gradle-plugin` both declare identical `kotlinVersion` accessor feeding `kotlin-compiler`, `kotlin-gradle-plugin-api`, and `systemProperty("kettle.kotlinVersion", kotlinVersion)`; live dependency resolution confirmed `kotlin-compiler:2.4.0` |
| 8 | No Kotlin version literal remains in `settings.gradle.kts`, any `build.gradle.kts`, or the catalog | ✓ VERIFIED | Grep scan clean; `[plugins]` table and `kotlin` catalog key deleted from `libs.versions.toml` |
| 9 | CI's Scala 3 matrix is read from `gradle.properties` at run time, not copied as a literal array | ✓ VERIFIED | `.github/workflows/ci.yml`'s `matrix` job greps `gradle.properties` into `GITHUB_OUTPUT`; `build` job uses `fromJson(needs.matrix.outputs.scala3-versions)`; YAML parses, `needs: matrix` confirmed |
| 10 | CI fails if any Kotlin/Scala version literal appears in a build file, catalog, or workflow | ✓ VERIFIED | "Assert no Kotlin or Scala 3 version literal is hardcoded" step present; ran the guard body locally — empty offender list |
| 11 | A developer can run one command to see which Kotlin/Scala versions the build resolved | ✓ VERIFIED | `./gradlew -q printResolvedVersions` printed all four `key=value` lines matching `gradle.properties`, live-run, with and without `-P` overrides |
| 12 | The stale `libs.versions.toml`-pin guard is gone, replaced by the opposite invariant | ✓ VERIFIED | "Assert pinned versions" step absent; replaced by the anti-hardcode guard (see truth 10) |
| 13 | EXT-02's SIP-54 skip is decided by the actually-resolved Scala version, never a hardcoded 3.3.8 check, un-skipping automatically at >=3.4.0 with zero test-code change | ✓ VERIFIED | `ExtensionAmbiguityAcceptanceTest.currentScalaHasSip54()` delegates to `ScalaVersions.atLeast`; live run on `-PscalaTestVersion=3.3.8` gave 2 passed/3 skipped, on `3.8.4` gave 5 passed/0 skipped; `ScalaVersionsTest` (10 cases incl. `3.10.0` two-digit-minor trap) all passed live |

**Score:** 13/13 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `gradle.properties` | `kettleScalaLtsVersion`/`kettleScalaLatestVersion`/`kettleKotlinVersion` defaults | ✓ VERIFIED | All three keys present with correct values and rationale comments |
| `gradle/libs.versions.toml` | `tastyCore` independent pin, no Kotlin/Scala test-matrix keys, no `[plugins]` table | ✓ VERIFIED | Confirmed by direct read; `tastyCore = "3.8.4"`, no `kotlin`/`scala3Latest`/`scala3Lts`, no `[plugins]` |
| `settings.gradle.kts` | `pluginManagement.plugins` block reading `kotlinVersion` from a Gradle property | ✓ VERIFIED | `id("org.jetbrains.kotlin.jvm") version kotlinVersion` present, `providers.gradleProperty("kettleKotlinVersion")` present |
| `build.gradle.kts` | `printResolvedVersions` task | ✓ VERIFIED | Present, live-run produces correct four lines including project-lock-safe `:kettle-model` stdlib probe |
| `.github/workflows/ci.yml` | Matrix generator job + anti-hardcode guard | ✓ VERIFIED | `matrix` job + `fromJson(needs.matrix.outputs.scala3-versions)` present; YAML valid |
| `docs/version-configuration.md` | Version-knob reference, 3.LTS/3.NEXT finding, LTS-floor bump procedure, kctfork ceiling | ✓ VERIFIED | All required sections present: knobs table, "Deliberately NOT a knob", "Why 3.LTS/3.NEXT are not usable", both bump procedures, kctfork ceiling |
| `kettle-testkit/.../ScalaVersions.kt` | Pure, unit-testable comparison; `atLeast`/`parse` exports; min 25 lines | ✓ VERIFIED | 38 lines; exports both functions; numeric regex-based comparison, throws on malformed input |
| `kettle-testkit/.../ScalaVersionsTest.kt` | Proof including two-digit-minor trap; min 30 lines | ✓ VERIFIED | 90 lines, 10 `@Test` cases including `3.10.0`, `3.7.0-RC1`, malformed-string throw; all passed live |
| `kettle-compiler-plugin/.../ExtensionAmbiguityAcceptanceTest.kt` | Delegates to `ScalaVersions.atLeast(...)`, unconditional proof test | ✓ VERIFIED | `import dev.kettle.testkit.ScalaVersions`; `currentScalaHasSip54()` delegates; new unconditional test present and passing on both legs |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|----|--------|---------|
| `kettle-testkit/build.gradle.kts` (and 3 sibling modules) | `gradle.properties kettleScalaLatestVersion` | `findProperty` fallback chain | ✓ WIRED | Identical accessor block present in all four modules; grep + live dependency resolution confirmed |
| `gradle/libs.versions.toml tasty-core` | `tastyCore` version key | `version.ref` | ✓ WIRED | `version.ref = "tastyCore"` present; `tasty-core_3:3.8.4` resolved live |
| `settings.gradle.kts pluginManagement` | `gradle.properties kettleKotlinVersion` | `providers.gradleProperty(...).orElse(...)` | ✓ WIRED | Live `-PkotlinVersion=2.4.0` resolved `kotlin-stdlib:2.4.0` on `:kettle-model` |
| `kettle-compiler-plugin/build.gradle.kts` | `org.jetbrains.kotlin:kotlin-compiler` | hand-built coordinate string | ✓ WIRED | Live dependency query confirmed `kotlin-compiler:2.4.0` on `testRuntimeClasspath` |
| `kettle-gradle-plugin/build.gradle.kts` | `kettle.kotlinVersion` system property | `systemProperty(...)` fed from `kotlinVersion` | ✓ WIRED | `systemProperty("kettle.kotlinVersion", kotlinVersion)` present |
| `.github/workflows/ci.yml matrix job` | `gradle.properties` | grep into `GITHUB_OUTPUT` | ✓ WIRED | `kettleScalaLtsVersion=`/`kettleScalaLatestVersion=` grep pattern present, step verified |
| `.github/workflows/ci.yml build job` | matrix job output | `needs` + `fromJson` | ✓ WIRED | `needs: matrix`, `fromJson(needs.matrix.outputs.scala3-versions)` confirmed via YAML parse |
| `ExtensionAmbiguityAcceptanceTest.kt` | `dev.kettle.testkit.ScalaVersions` | `currentScalaHasSip54` delegation | ✓ WIRED | `ScalaVersions.atLeast(ScalaOracle.scalaVersion, floorMajor, floorMinor)` present, live test run confirms skip flips correctly at 3.4.0 boundary |
| `docs/version-configuration.md` | `gradle.properties` | documented property table | ✓ WIRED | Table lists `kettleKotlinVersion`/`kettleScalaLatestVersion`/`kettleScalaLtsVersion` with correct defaults and override flags |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| VERSCFG-01 | 09-01 | Scala 3 test-matrix versions configurable via `gradle.properties`, `tastyCore` independently pinned | ✓ SATISFIED | Marked `[x]` in REQUIREMENTS.md and ROADMAP.md; live-verified above |
| VERSCFG-02 | 09-02 | Kotlin version configurable via a single `gradle.properties` property, driving all 4 roles | ✓ SATISFIED | Marked `[x]`; live-verified above |
| VERSCFG-03 | 09-03 | CI derives matrix from `gradle.properties`, asserts resolution, anti-hardcode guard | ✓ SATISFIED | Marked `[x]`; YAML validated, guard run locally with empty offenders |
| VERSCFG-04 | 09-04 | EXT-02 SIP-54 gate is version-driven; `3.LTS`/`3.NEXT` negative finding documented | ✓ SATISFIED | Marked `[x]`; live test runs confirm 2p/3s on 3.3.8 and 5p/0s on 3.8.4 |

No orphaned requirements found — REQUIREMENTS.md's Phase 9 section maps exactly to VERSCFG-01..04, all four claimed by plans and all four ticked `[x]` only in 09-04 (per project's multi-plan-requirements bookkeeping discipline).

### Anti-Patterns Found

None. Scanned all phase-modified core files (`gradle.properties`, `libs.versions.toml`, `settings.gradle.kts`,
`build.gradle.kts`, `ci.yml`, `docs/version-configuration.md`, `ScalaVersions.kt`, `ScalaVersionsTest.kt`,
`ExtensionAmbiguityAcceptanceTest.kt`, and all four `scalaOracle`-owning build files) for TODO/FIXME/HACK/
PLACEHOLDER/"coming soon" — zero hits.

### Human Verification Required

None. All must-haves are mechanically verifiable via grep, live Gradle invocations, and test execution, and
all were executed live during this verification (not merely trusted from SUMMARY.md claims).

### Gaps Summary

No gaps found. All 13 derived truths across all four plans (09-01 through 09-04) verified against the live
codebase:

- Both matrix legs (`-PscalaTestVersion=3.3.8` and `=3.8.4`) build fully green (`./gradlew build --continue`),
  confirmed by direct execution during this verification — including the previously-noted FIDELITY-07-related
  Arrow test failures documented in `deferred-items.md`, which were resolved by commit `752c1c9` (landed after
  09-03, before 09-04) and are absent from the current clean build.
- `./gradlew :kettle-model:checkModelPurity` passes.
- `./gradlew -q printResolvedVersions` reports correct values with and without `-P` overrides.
- The CI anti-hardcode guard, run locally against the real repo, produces an empty offender list.
- `ExtensionAmbiguityAcceptanceTest` reports exactly 2 passed/3 skipped on the LTS leg and 5 passed/0 skipped on
  the latest leg, matching the plan's stated acceptance criteria exactly.
- `ScalaVersionsTest`'s 10 cases (including the `3.10.0` two-digit-minor lexicographic trap and the
  `3.7.0-RC1` release-candidate case) all pass live.
- VERSCFG-01 through VERSCFG-04 are `[x]` Complete in both `.planning/REQUIREMENTS.md` and
  `.planning/ROADMAP.md`, ticked only by the designated closing plan (09-04), consistent with this project's
  documented multi-plan-requirements bookkeeping discipline.

Phase 9's goal — configurable Scala 3 and Kotlin versions, with the `3.LTS`/`3.NEXT` symbolic-channel question
answered (as a documented rejection, not left unaddressed) — is genuinely achieved, not merely task-complete.

---

*Verified: 2026-08-28T16:04:39Z*
*Verifier: Claude (gsd-verifier)*
