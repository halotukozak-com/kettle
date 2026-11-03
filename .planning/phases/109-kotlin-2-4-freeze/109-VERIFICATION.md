---
phase: 109-kotlin-2-4-freeze
verified: 2026-11-04T00:30:00Z
status: passed
score: 4/4 must-haves verified
---

# Phase 109: Kotlin 2.4.x Freeze Verification Report

**Phase Goal:** Kotlin 2.4.x is tested as its own permanently frozen representative line, independent of
whatever version the "current line" slot moves to next.
**Verified:** 2026-11-04T00:30:00Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `./gradlew :kettle-compiler-plugin:testKt24 --rerun` runs the full shared src/test/kotlin suite against kotlin-compiler 2.4.21 driven by kctfork 0.14.0 and ends BUILD SUCCESSFUL, with zero failures/errors in the JUnit XML | VERIFIED | Re-read JUnit XML directly from `kettle-compiler-plugin/build/test-results/testKt24/` (111 `TEST-*.xml` files, mtime 2026-11-04 00:05, matching the SUMMARY's cited run window): summed `tests=666, failures=0, errors=0, skipped=0`; `grep -l '<failure\|<error'` found 0 files. |
| 2 | `kt24.txt` exists with the shared 4-line header and every entry below it (expected: none) names a failure actually observed in this phase's own run, never copied from kt19/kt20 | VERIFIED | File is exactly 4 lines, all comment lines (`grep -cv '^#'` = 0), byte-identical diff vs `kt20.txt`'s first 4 lines confirmed via the Task-1 commit diff. Zero entries, consistent with the 0 failures/errors above. |
| 3 | testKt24's resolved kotlin-compiler/kotlin-compiler-embeddable is 2.4.21 regardless of `kettleKotlinVersion`/`-PkotlinVersion`; selectable by task name alone | VERIFIED | Independently re-ran (not trusting SUMMARY): `./gradlew :kettle-compiler-plugin:dependencies --configuration testKt24RuntimeClasspath` shows `kotlin-compiler:2.4.21` and `kotlin-compiler-embeddable:2.4.20 -> 2.4.21`. Re-ran again with `-PkotlinVersion=2.4.20` override — identical resolution (2.4.21), proving true independence from the override, not just from the default. |
| 4 | Default `test`, `testKt19`, `testKt20` legs and `testAllKotlinLines` aggregate are wired exactly as before (no change) | VERIFIED | `git diff --stat 5745f596~1 c795a018~1 -- docs/ .github/ build.gradle.kts kettle-testkit/` is empty. `dependsOn("test", "testKt19", "testKt20")` count is 1 (unchanged), and the diff of the Task-2 commit shows no change to the `testAllKotlinLines` block (confirmed by scoped diff grep returning nothing). |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `gradle.properties` | `kettleKotlinLine24Version=2.4.21` present, existing keys (19/20/current) unchanged | VERIFIED | Line 47: `kettleKotlinLine24Version=2.4.21`; lines 43/44/48 unchanged (`1.9.25`, `2.0.21`, `2.5.0-Beta2`). |
| `gradle/libs.versions.toml` | `kctfork-core-kt24 = { module = "dev.zacsweers.kctfork:core", version = "0.14.0" }` (literal, not `version.ref`) | VERIFIED | Line 71 matches exactly; `kctfork-core-kt19`/`kctfork-core-kt20` unchanged (`0.4.1`/`0.6.0`); shared `kctfork` alias (`0.14.0`) unchanged; no `2.4.21` literal in this file. |
| `kettle-compiler-plugin/kotlin-line-exclusions/kt24.txt` | Header-only ledger, 4 lines | VERIFIED | Exactly 4 lines, all comments, content matches kt20.txt's header verbatim (per Task-1 commit diff). |
| `kettle-compiler-plugin/build.gradle.kts` | `mainKt24`/`testKt24` source sets, resolutionStrategy pin, fixture probe, registered `testKt24` Test task | VERIFIED | All 10 expected patterns grep to count 1 each (`findTypedProperty<String>("kettleKotlinLine24Version")`, `sourceSets.create("mainKt24"/"testKt24")`, `compatKt24` src dirs, `useVersion(kettleKotlinLine24Version)`, `readKotlinLineLedger("kt24")`, `libs.kctfork.core.kt24`, `detachedJarProbe("kctforkFixtureKt24")`, `tasks.register<Test>("testKt24")`); opt-in counts match spec exactly (`CompilerConfiguration.Internals` = 2, `UnsafeDuringIrConstructionAPI` = 6); no `2.4.21` literal and no `KTMATRIX`/`Phase N`/`109-` token in the file. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `build.gradle.kts` | `gradle.properties kettleKotlinLine24Version` | `findTypedProperty<String>("kettleKotlinLine24Version")` | WIRED | Pattern found, count 1. |
| `build.gradle.kts` | `kotlin-line-exclusions/kt24.txt` | `readKotlinLineLedger("kt24")` | WIRED | Pattern found, count 1; file exists (configuration would fail otherwise — live `--dry-run` succeeded). |
| `build.gradle.kts` testKt24Implementation | `libs.versions.toml kctfork-core-kt24` | `libs.kctfork.core.kt24` | WIRED | Pattern found, count 1; dependency resolution independently confirmed `dev.zacsweers.kctfork:core:0.14.0` resolves in `testKt24RuntimeClasspath`. |
| testKt24 compilation | `CompilerConfiguration.Internals` + `UnsafeDuringIrConstructionAPI` opt-ins | per-compilation `compilerOptions.optIn` | WIRED | Both opt-ins present on `testKt24` (and `mainKt24` has the Ir one); `compileTestKt24Kotlin` task exists in the dry-run task graph (`:kettle-compiler-plugin:compileTestKt24Kotlin SKIPPED` — i.e. registered and up to date). |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| KTMATRIX-01 | 109-01 | Kettle tests Kotlin 2.4.x as its own frozen representative line, independent of `kettleKotlinVersion` | SATISFIED | All 4 truths above verified directly against the repo and a live re-run of dependency resolution; REQUIREMENTS.md marks it Validated (checkbox `[x]`, mapping table row `KTMATRIX-01 | Phase 109 | Validated`), consistent with actual code state. No orphaned requirements found for Phase 109 (only KTMATRIX-01 maps to this phase in REQUIREMENTS.md's phase table). |

### Anti-Patterns Found

None. Diff of all five phase-modified/created files (`gradle.properties`, `gradle/libs.versions.toml`,
`kettle-compiler-plugin/build.gradle.kts`, `kettle-compiler-plugin/kotlin-line-exclusions/kt24.txt`,
`.planning/phases/109-kotlin-2-4-freeze/deferred-items.md`) scanned for TODO/FIXME/XXX/HACK/PLACEHOLDER —
zero matches.

### Scope Guard / Hygiene Checks

- `git diff --stat 5745f596~1 c795a018~1 -- docs/ .github/ build.gradle.kts kettle-testkit/` — empty (no
  out-of-scope files touched).
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt` — still
  uncommitted (`git status --short` shows it modified, untouched by any of this phase's 4 commits); confirmed
  not present in any commit touching this file via `git log --oneline -- <path>` (latest commit for that path
  predates this phase).
- `./gradlew :kettle-compiler-plugin:testKt24 --dry-run --console=plain` — live re-run: `BUILD SUCCESSFUL in
  1s`, `Configuration cache entry reused`, all `*Kt24*` tasks present (`compileTestKt24Kotlin`,
  `compileTestKt24Java`, `processMainKt24Resources`, `mainKt24Classes`, `processTestKt24Resources`,
  `testKt24Classes`, `testKt24`), no configuration-cache-problem line.
- REQUIREMENTS.md bookkeeping (commit `c795a018`) is consistent with the above: KTMATRIX-01 is the only
  requirement scoped to Phase 109, and it is marked Validated with a description matching what was actually
  built.

### Human Verification Required

None. All must-haves are mechanically checkable (file greps, live Gradle dependency/dry-run re-execution,
JUnit XML counts) and were independently re-verified against the live repository rather than taken from the
SUMMARY's prose.

### Gaps Summary

No gaps. All 4 observable truths, all 4 required artifacts, and all 4 key links verified directly against
the current repository state — not merely cross-checked against SUMMARY claims. The executor's reported
JUnit XML counts (`tests=666, failures=0, errors=0, skipped=0`) were independently re-summed from the actual
result files on disk and matched exactly. The independence-from-`kettleKotlinVersion` claim was independently
re-tested with a live `-PkotlinVersion=2.4.20` override and reproduced the same 2.4.21 resolution. The scope
guard (no `docs/`, `.github/`, root `build.gradle.kts`, or `kettle-testkit/` changes) was independently
re-diffed across the full commit range and is clean.

---

*Verified: 2026-11-04T00:30:00Z*
*Verifier: Claude (gsd-verifier)*
