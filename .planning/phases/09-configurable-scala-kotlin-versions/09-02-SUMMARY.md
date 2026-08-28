---
phase: 09-configurable-scala-kotlin-versions
plan: 02
subsystem: infra
tags: [gradle, kotlin, version-catalog, pluginManagement, kettleKotlinVersion]

# Dependency graph
requires:
  - phase: 09-configurable-scala-kotlin-versions
    provides: "09-01's gradle.properties Scala 3 test-matrix source of truth (kettleScalaLtsVersion/kettleScalaLatestVersion), the accessor idiom this plan mirrors for Kotlin"
provides:
  - "kettleKotlinVersion in gradle.properties as the single Kotlin version knob"
  - "settings.gradle.kts pluginManagement block declaring the Kotlin Gradle Plugin version from a Gradle property (Gradle's documented plugins-via-properties pattern)"
  - "-PkotlinVersion=<X> overriding all four Kotlin-version consumption sites (KGP, kotlin-compiler, kotlin-gradle-plugin-api, kettle.kotlinVersion) together"
  - "gradle/libs.versions.toml with no Kotlin version, library, or [plugins] entry"
affects: [09-03, 09-04, ci-workflow]

tech-stack:
  added: []
  patterns:
    - "pluginManagement { plugins { id(...) version providers.gradleProperty(...).orElse(...).get() } } for property-driven plugin versions in settings scope"
    - "hand-built Maven coordinate string (org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion) instead of a version-catalog alias, mirroring the kettleScalaLatestVersion accessor idiom, so -P overrides work per-invocation"

key-files:
  created: []
  modified:
    - gradle.properties
    - settings.gradle.kts
    - build.gradle.kts
    - gradle/libs.versions.toml
    - kettle-model/build.gradle.kts
    - kettle-mapper/build.gradle.kts
    - kettle-tasty-emitter/build.gradle.kts
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-gradle-plugin/build.gradle.kts
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "Kotlin Gradle Plugin version declared in settings.gradle.kts's pluginManagement (not a plugins {} literal), because plugins {} requires constant literals and cannot read findProperty()"
  - "Default lives in gradle.properties, not gradle/libs.versions.toml, because version catalogs are unreachable from settings scope"
  - "kotlin-compiler and kotlin-gradle-plugin-api stay compileOnly with a hand-built coordinate string rather than a catalog alias, since alias versions bake in at TOML-parse time and cannot be overridden with -P"
  - "All four Kotlin-version consumption sites (KGP, kotlin-compiler, kotlin-gradle-plugin-api, kettle.kotlinVersion) deliberately move together from one property, not independently overridable, because those SPIs are @ExperimentalCompilerApi and not stable across Kotlin releases"

patterns-established:
  - "Property-driven plugin version in pluginManagement mirrors the property-driven catalog-free coordinate pattern 09-01 established for Scala, extended into settings scope where catalogs cannot reach"

requirements-completed: []

# Metrics
duration: 24min
completed: 2026-08-28
---

# Phase 9 Plan 02: Kotlin Version Configurability Summary

**`kettleKotlinVersion` in `gradle.properties` now drives the Kotlin Gradle Plugin (via `pluginManagement`), `kotlin-compiler`, `kotlin-gradle-plugin-api`, and the `kettle.kotlinVersion` fixture system property together, with `-PkotlinVersion=<X>` overriding all four in one invocation.**

## Performance

- **Duration:** 24 min
- **Started:** 2026-08-28T15:58Z (approx, first edit)
- **Completed:** 2026-08-28T16:22Z
- **Tasks:** 2
- **Files modified:** 10

## Accomplishments
- Declared the Kotlin Gradle Plugin version in `settings.gradle.kts`'s `pluginManagement { plugins { ... } }` block, reading `kotlinVersion` (override) falling back to `kettleKotlinVersion` (default) via `providers.gradleProperty(...).orElse(...).get()` — Gradle's own documented "manage plugin versions via properties" pattern, required because `plugins {}` blocks cannot read `findProperty()`.
- Switched all seven `plugins {}` blocks (root + six subprojects) from `alias(libs.plugins.kotlin.jvm)` to version-free `id("org.jetbrains.kotlin.jvm")`, inheriting the version from `pluginManagement`.
- Repointed `kettle-compiler-plugin`'s `kotlin-compiler` and `kettle-gradle-plugin`'s `kotlin-gradle-plugin-api` dependency coordinates, plus `kettle-gradle-plugin`'s `kettle.kotlinVersion` system property, at a shared `kotlinVersion` accessor (`findProperty("kotlinVersion") ?: findProperty("kettleKotlinVersion") ?: error(...)`), mirroring the `scalaTestVersion` idiom 09-01 established.
- Stripped `gradle/libs.versions.toml` of the `kotlin` version, `kotlin-compiler`/`kotlin-gradle-plugin-api` library entries, and the entire `[plugins]` table (now fully unreferenced), leaving `tastyCore`/`tastyQuery`/`junit`/`junitPlatform`/`kctfork`/`asm` untouched.
- `compileOnly` configurations for both SPI dependencies were preserved exactly (INFRA-04's compiler-purity guard and the `withPluginClasspath()` injection-safety rationale both stayed intact).

## Task Commits

Each task was committed atomically:

1. **Task 1: Declare the Kotlin Gradle Plugin version in pluginManagement and switch all seven plugins blocks to a version-free id()** - `c0f7a20` (feat)
2. **Task 2: Repoint kotlin-compiler, kotlin-gradle-plugin-api and the kettle.kotlinVersion system property at the same property, and strip the catalog's Kotlin entries** - `966b43e` (feat)

**Plan metadata:** (this commit, docs)

## Files Created/Modified
- `gradle.properties` - appended `kettleKotlinVersion=2.4.0` with the four-role lockstep explanation and the kctfork known-ceiling caveat
- `settings.gradle.kts` - `pluginManagement` now declares `id("org.jetbrains.kotlin.jvm") version kotlinVersion`, resolved from `providers.gradleProperty("kotlinVersion").orElse(providers.gradleProperty("kettleKotlinVersion")).get()`
- `build.gradle.kts` - `id("org.jetbrains.kotlin.jvm") apply false` (was `alias(libs.plugins.kotlin.jvm) apply false`)
- `kettle-model/build.gradle.kts`, `kettle-mapper/build.gradle.kts`, `kettle-tasty-emitter/build.gradle.kts`, `kettle-compiler-plugin/build.gradle.kts`, `kettle-gradle-plugin/build.gradle.kts`, `kettle-testkit/build.gradle.kts` - `id("org.jetbrains.kotlin.jvm")` (was `alias(libs.plugins.kotlin.jvm)`)
- `kettle-compiler-plugin/build.gradle.kts` - added `kotlinVersion` accessor; `compileOnly`/`testImplementation` now target `"org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion"`
- `kettle-gradle-plugin/build.gradle.kts` - added `kotlinVersion` accessor; `compileOnly`/`testImplementation` now target `"org.jetbrains.kotlin:kotlin-gradle-plugin-api:$kotlinVersion"`; `systemProperty("kettle.kotlinVersion", kotlinVersion)`
- `gradle/libs.versions.toml` - removed `kotlin` version, `kotlin-compiler`/`kotlin-gradle-plugin-api` libraries, and the whole `[plugins]` table; added a VERSCFG-01/VERSCFG-02 explanatory header

## Decisions Made
- Kotlin Gradle Plugin version declared in `pluginManagement` (settings scope), not a `plugins {}` literal — `plugins {}` requires constant literal versions and cannot read `findProperty()`.
- Default lives in `gradle.properties`, not `gradle/libs.versions.toml` — version catalogs are explicitly unreachable from settings scope.
- `kotlin-compiler`/`kotlin-gradle-plugin-api` stay hand-built coordinate strings rather than catalog aliases, since alias versions bake in at TOML-parse time and cannot be overridden with `-P`.
- All four Kotlin-version consumption sites move together from one property (not independently overridable) — the two SPIs are `@ExperimentalCompilerApi` and not source/binary stable across Kotlin releases.

## Deviations from Plan

None - plan executed exactly as written. Two acceptance-criteria grep counts in the plan text (`kctfork` in `gradle.properties`, `kettleKotlinVersion` in each accessor file) stated an expected count of 1 but the verbatim text the plan itself specified naturally produces more matching lines (4 and 3 respectively, mirroring the pre-existing `kettleScalaLatestVersion`/Scala accessor pattern's own line count) — verified this is consistent with 09-01's already-landed idiom, not a defect, and proceeded with the plan's action text verbatim.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `kettleKotlinVersion` in `gradle.properties` is now the single edit needed to move Kettle to a different Kotlin version across all four consumption roles; `-PkotlinVersion=<X>` overrides it for a single invocation, verified against the KGP itself (previously impossible), `kotlin-compiler`, `kotlin-gradle-plugin-api`, and the GradleRunner fixture's `kettle.kotlinVersion` system property.
- `gradle/libs.versions.toml` no longer contains any Kotlin version, library, or `[plugins]` entry.
- `VERSCFG-02` deliberately remains `[ ]` Pending in `REQUIREMENTS.md` — only 09-04 may close it, per this plan's own scope and the project's established multi-plan-requirements bookkeeping discipline.
- 09-03/09-04 can now build CI matrix wiring and final closure on top of both `kettleScalaLtsVersion`/`kettleScalaLatestVersion` (09-01) and `kettleKotlinVersion` (this plan) being live, verified knobs.

---
*Phase: 09-configurable-scala-kotlin-versions*
*Completed: 2026-08-28*

## Self-Check: PASSED
- FOUND: .planning/phases/09-configurable-scala-kotlin-versions/09-02-SUMMARY.md
- FOUND: c0f7a20 (Task 1 commit)
- FOUND: 966b43e (Task 2 commit)
