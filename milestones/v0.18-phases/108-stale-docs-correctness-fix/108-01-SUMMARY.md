---
phase: 108-stale-docs-correctness-fix
plan: 01
subsystem: docs
tags: [kotlin, gradle-properties, compatibility-matrix, ci-gates]

# Dependency graph
requires: []
provides:
  - "docs/COMPATIBILITY.md current-line row corrected to 2.5.0-Beta2 (kctfork 0.14.0 pairing unchanged)"
  - "docs/version-configuration.md knobs-table default and printResolvedVersions worked example corrected to 2.5.0-Beta2, key names unchanged"
  - "README.md toolchain table Kotlin row corrected to 2.5.0-Beta2"
  - "CI's 'compatibility table lists every tested version' gate reproduced green locally"
affects: [109-kotlin-24x-freeze, 113-ci-docs-wrap-up]

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created:
    - .planning/phases/108-stale-docs-correctness-fix/deferred-items.md
  modified:
    - docs/COMPATIBILITY.md
    - docs/version-configuration.md
    - README.md

key-decisions:
  - "ROADMAP/KTMATRIX-08's 'removed Gradle properties' framing for kettleKotlinGradlePluginStdlib/kettleKotlinMatrix was factually wrong (confirmed again at execution against build.gradle.kts lines 204/207): both are current, unchanged printResolvedVersions OUTPUT LABELS, never gradle.properties keys. Only the stale 2.4.20 VALUES were corrected to 2.5.0-Beta2; no key was renamed, removed, or reworded. Success criterion 2 is satisfied by intent (no reference to a nonexistent name), not by its literal (and incorrect) 'removed properties' wording."
  - "README.md line 115's '-PkotlinVersion=2.4.20' override example was deliberately left unchanged: it illustrates overriding the default to a different, real released version, so rewriting it to the new default (2.5.0-Beta2) would make the example a no-op."
  - "A pre-existing, unrelated CI-gate offender (gradle/libs.versions.toml:48, a kotlinMetadataJvm comment line not covered by the gate's exclusion regex) was found while reproducing the 'no hardcoded version literal' gate locally. Confirmed pre-existing (reproduces byte-for-byte on a76b41e0, introduced by commit 5b4be526, well before this phase) and out of this plan's scope (not in files_modified, no ./gradlew or build-file edits allowed). Logged to deferred-items.md, not fixed."

requirements-completed: [KTMATRIX-08]

# Metrics
duration: ~20min
completed: 2026-11-03
---

# Phase 108 Plan 01: Stale-Docs Correctness Fix Summary

**Corrected every stale `2.4.20` "current Kotlin line" literal in COMPATIBILITY.md, version-configuration.md, and README.md to the real current `2.5.0-Beta2` (gradle.properties `kettleKotlinVersion`), value-only, with zero key renames.**

## Performance

- **Duration:** ~20 min
- **Completed:** 2026-11-03T22:28:52Z
- **Tasks:** 3 completed
- **Files modified:** 3 (docs/COMPATIBILITY.md, docs/version-configuration.md, README.md)

## Accomplishments
- `docs/COMPATIBILITY.md`'s current-line table row now reads `2.5.0-Beta2` paired with its real, unchanged kctfork `0.14.0` pin; zero `2.4.20` occurrences remain.
- `docs/version-configuration.md`'s knobs-table default and all four `printResolvedVersions` worked-example values now read `2.5.0-Beta2`; the `kettleKotlinGradlePluginStdlib`/`kettleKotlinMatrix` output-label names are verified unchanged against `build.gradle.kts`'s own `println` lines (204, 207).
- `README.md`'s toolchain table states the build Kotlin version as `2.5.0-Beta2`; the `docs/`-wide sweep found no other stale `2.4.20` reference outside README's deliberate override example (line 115, left unchanged).
- Both CI grep gates from `.github/workflows/ci.yml` reproduced locally against the edited tree: the "compatibility table lists every tested version" gate (this plan's target) is green; the "no hardcoded version literal" gate surfaces one pre-existing, out-of-scope offender (logged, not fixed — see Deviations).

## Task Commits

Each task was committed atomically:

1. **Task 1: Fix docs/COMPATIBILITY.md current-line row to 2.5.0-Beta2** - `088ee920` (docs)
2. **Task 2: Fix docs/version-configuration.md stale values without renaming any key** - `ded44161` (docs)
3. **Task 3: Docs-wide stale-version sweep, README fix, and CI-gate reproduction** - `b91eebe1` (docs)

**Plan metadata:** (this commit, docs/STATE/ROADMAP bookkeeping)

## Files Created/Modified
- `docs/COMPATIBILITY.md` - current-line row `2.4.20` -> `2.5.0-Beta2` (1 cell; kctfork `0.14.0` and all other prose untouched)
- `docs/version-configuration.md` - 4 value-only edits: knobs-table default cell, and `kettleKotlinVersion`/`kettleKotlinGradlePluginStdlib`/`kettleKotlinMatrix` lines in the `printResolvedVersions` worked example
- `README.md` - toolchain table Kotlin row `2.4.20` -> `2.5.0-Beta2`; the `-PkotlinVersion=2.4.20` override example at line 115 deliberately left unchanged
- `.planning/phases/108-stale-docs-correctness-fix/deferred-items.md` - new file logging the pre-existing, out-of-scope CI-gate offender found during Step D's local gate reproduction

## Decisions Made

- **"Removed properties" correction (plan-mandated, re-confirmed at execution):** `kettleKotlinGradlePluginStdlib` and `kettleKotlinMatrix` were never `gradle.properties` keys. They are current, unchanged output-label strings printed by `build.gradle.kts`'s `printResolvedVersions` task:
  - Line 204: `println("kettleKotlinGradlePluginStdlib=$stdlibVersion")`
  - Line 207: `println("kettleKotlinMatrix=$kotlinLine19,$kotlinLine20,$kotlinCurrentConfigured")`
  Re-confirmed verbatim against `build.gradle.kts` at execution time (not just carried over from the plan's own research note). Roadmap success criterion 2's literal "removed Gradle properties" wording is false; this plan satisfies its real intent — no reader-facing doc names a nonexistent key — by changing only the stale values, never the key/label names.
- **README.md line 115 kept as-is:** `./gradlew build -PkotlinVersion=2.4.20 # override the Kotlin version for one invocation` stays at `2.4.20` deliberately. The point of that example is overriding the default to a *different*, real released version; rewriting it to the new default (`2.5.0-Beta2`) would turn the example into a no-op override.
- **Pre-existing CI-gate offender logged, not fixed:** see Deviations below.

## Docs-wide sweep output (Task 3, Step A)

```
$ grep -rn '2\.4\.20' docs/ README.md CHANGELOG.md 2>/dev/null
README.md:59:| Kotlin                         | 2.4.20 (build; tested Kotlin lines: see docs/COMPATIBILITY.md)            |
README.md:115:./gradlew build -PkotlinVersion=2.4.20            # override the Kotlin version for one invocation
```

(CHANGELOG.md does not exist in this repo, so it contributed no matches.) Only the two expected README.md hits were found; no other file under `docs/` matched. README.md:59 was fixed (toolchain table); README.md:115 was deliberately kept (see Decisions).

## CI-gate reproduction outputs (Task 3, Step D)

**Gate: "Assert the compatibility table lists every tested version"** (this plan's target gate):

```
=== Gate 2: compatibility table lists every tested version ===
gate2 OK
```

All five of `kettleKotlinLine19Version`/`kettleKotlinLine20Version`/`kettleKotlinVersion`/`kettleScalaLtsVersion`/`kettleScalaLatestVersion`'s `gradle.properties` values are present in `docs/COMPATIBILITY.md`; no "currently maintained" phrase found. Green.

**Gate: "Assert no Kotlin or Scala 3 version literal is hardcoded outside gradle.properties"** (ci.yml lines 82-99, run verbatim, no Gradle):

```
=== Gate 1: no hardcoded version literal ===
Version literals must live only in gradle.properties. Offenders:
gradle/libs.versions.toml:48:# Bumped 2.4.0 -> 2.5.0-Beta2 to track kettleKotlinVersion's own bump to 2.5.0-Beta2: that bump moved
```

This gate reports one offender, but it is pre-existing and out of this plan's scope — see Deviations below. The plan's own objective note confirms "it scans only build files, not docs, so this phase cannot change its result" — the docs edits did not introduce or change this result either way.

## Deviations from Plan

### Not fixed — logged out-of-scope discovery

**1. [Scope boundary] Pre-existing CI-gate offender in gradle/libs.versions.toml, unrelated to this plan's docs edits**
- **Found during:** Task 3, Step D (local CI-gate reproduction)
- **Issue:** The "no hardcoded version literal" gate's `OFFENDERS` grep matches `gradle/libs.versions.toml:48`, a comment-prose line inside the `kotlinMetadataJvm` catalog entry's explanatory block (`# Bumped 2.4.0 -> 2.5.0-Beta2 to track kettleKotlinVersion's own bump to 2.5.0-Beta2: that bump moved`). The gate's exclusion regex (`grep -v '...kotlinMetadataJvm...'`) only filters lines that literally contain the key name; this comment line precedes the `kotlinMetadataJvm = "2.5.0-Beta2"` line and does not itself contain that key name, so it slips through.
- **Confirmed pre-existing:** reproduced byte-for-byte identical at commit `a76b41e0` (the commit immediately before Phase 108 began), via `git show a76b41e0:gradle/libs.versions.toml`. Introduced by commit `5b4be526` ("chore: bump kotlin-metadata-jvm to 2.5.0-Beta2..."), well before this phase.
- **Why not fixed:** `gradle/libs.versions.toml` is not in this plan's `files_modified` list; the plan's objective explicitly scopes this plan to value-only doc edits in `docs/COMPATIBILITY.md`, `docs/version-configuration.md`, and `README.md`, and forbids running `./gradlew` or editing build/CI-config files.
- **Logged in:** `.planning/phases/108-stale-docs-correctness-fix/deferred-items.md`
- **Impact on plan:** None — this plan's own target gate ("compatibility table lists every tested version") is confirmed green; the "no hardcoded literal" gate's offender is unrelated to anything this plan touched and was already failing before this plan ran.

---

**Total deviations:** 1 logged (0 auto-fixed; scope-boundary discovery only)
**Impact on plan:** No scope creep. All three planned tasks completed exactly as written; the one discovery found during gate reproduction was out of scope by the plan's own explicit rules and is recorded, not fixed.

## Issues Encountered
None beyond the logged out-of-scope discovery above.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 108 (single-plan phase) is fully complete: all three success criteria met, requirement KTMATRIX-08 delivered.
- Phase 109 (Kotlin 2.4.x Freeze) has no dependency on this phase beyond it being closed first (ROADMAP: "Depends on: Nothing... no dependency on Phase 108's docs fix").
- The logged `gradle/libs.versions.toml:48` CI-gate offender is a real, pre-existing defect that CI would currently fail on; it is out of scope for every phase in this milestone unless a later phase's scope explicitly covers CI-config/build-file hygiene (Phase 113, CI + Docs Wrap-Up, is the most likely home — flag it there).

## Self-Check: PASSED

- `088ee920` found in `git log`.
- `ded44161` found in `git log`.
- `b91eebe1` found in `git log`.
- `docs/COMPATIBILITY.md` contains `` | `2.5.0-Beta2` | current line `` and zero `2.4.20` occurrences (confirmed).
- `docs/version-configuration.md` contains zero `2.4.20` occurrences and four `2.5.0-Beta2` occurrences (confirmed).
- `README.md` contains the corrected toolchain row and the deliberately-unchanged `-PkotlinVersion=2.4.20` override line (confirmed).
- `.planning/phases/108-stale-docs-correctness-fix/deferred-items.md` exists (confirmed, created this session).
- `git diff --stat 088ee920~1 HEAD -- .planning/ROADMAP.md .planning/REQUIREMENTS.md .planning/STATE.md` is empty (confirmed — no bookkeeping files touched by the three task commits).

---
*Phase: 108-stale-docs-correctness-fix*
*Completed: 2026-11-03*
