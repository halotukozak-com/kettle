---
phase: 01-foundation-test-harness
plan: 01
subsystem: infra
tags: [gradle, kotlin, version-catalog, multi-module, dependency-hygiene]

# Dependency graph
requires: []
provides:
  - Six-module Gradle build (kettle-model, kettle-mapper, kettle-tasty-emitter, kettle-compiler-plugin, kettle-gradle-plugin, kettle-testkit)
  - Gradle 9.6.1 wrapper pinned in-repo
  - gradle/libs.versions.toml as the single source of pinned dependency versions
  - checkModelPurity task enforcing zero Kotlin-compiler/Scala dependencies in kettle-model, wired into check
affects: [01-foundation-test-harness (later plans in this phase), 02-tasty-emitter-core, 03-kotlin-ir-extraction]

# Tech tracking
tech-stack:
  added: [Gradle 9.6.1, Kotlin 2.4.0 JVM plugin, Gradle version catalogs, foojay-resolver-convention]
  patterns:
    - "Version catalog (gradle/libs.versions.toml) as single source of truth for every dependency version"
    - "compileOnly for compiler-SPI-only dependencies (kotlin-compiler in kettle-compiler-plugin) with testImplementation duplicating it for test runtime"
    - "Machine-enforced architectural boundary via a custom verification task wired into the check lifecycle (checkModelPurity), not a manual convention"
    - "No project(...) dependency between kettle-gradle-plugin and kettle-compiler-plugin — cross-module reference only via Maven coordinates at runtime (Phase 3)"

key-files:
  created:
    - settings.gradle.kts
    - gradle/libs.versions.toml
    - build.gradle.kts
    - gradle.properties
    - .gitignore
    - gradlew / gradlew.bat / gradle/wrapper/gradle-wrapper.jar / gradle/wrapper/gradle-wrapper.properties
    - kettle-model/build.gradle.kts (includes checkModelPurity guard)
    - kettle-mapper/build.gradle.kts
    - kettle-tasty-emitter/build.gradle.kts
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-gradle-plugin/build.gradle.kts
    - kettle-testkit/build.gradle.kts
  modified: []

key-decisions:
  - "Bootstrapped the wrapper against a throwaway settings.gradle.kts placeholder (rootProject.name only) because `gradle wrapper` requires an existing Gradle build; replaced with the real multi-module settings.gradle.kts immediately after wrapper generation."
  - "Created the six kettle-* module directories during Task 1 (ahead of Task 2's build files) because Gradle 9.6.1 requires an included project's directory to exist at configuration time even before any build.gradle.kts is added — the plan's assumption that Gradle configures included projects using directories that don't yet exist did not hold for this Gradle version."
  - "Reworded the kettle-gradle-plugin build file's explanatory comment to avoid literally containing the string project(\":kettle-compiler-plugin\") — the plan's own suggested comment text collided with its own acceptance-criteria grep for that exact string; the intent (no in-build project dependency) is unchanged."

patterns-established:
  - "Every new module build.gradle.kts uses `alias(libs.plugins.kotlin.jvm)` + `kotlin { jvmToolchain(21) }` + JUnit 5 via version catalog accessors — no hardcoded version strings anywhere outside gradle/libs.versions.toml"
  - "checkModelPurity-style guard tasks: inspect resolved classpath file names for forbidden substrings and throw GradleException with an explicit violation list, wired into `check` via `tasks.named(\"check\") { dependsOn(...) }`"

requirements-completed: [INFRA-04]

# Metrics
duration: 22min
completed: 2026-08-01
---

# Phase 1 Plan 1: Gradle Multi-Module Scaffold + Zero-Compiler-Dependency Guard Summary

**Six-module Gradle 9.6.1 build (model/mapper/tasty-emitter/compiler-plugin/gradle-plugin/testkit) on a single version
catalog, with an automated `checkModelPurity` task that fails `check` the instant a Kotlin-compiler or Scala artifact
leaks onto kettle-model's classpath.**

## Performance

- **Duration:** 22 min
- **Started:** 2026-08-01T15:38:00Z (approx, wrapper bootstrap)
- **Completed:** 2026-08-01T15:41:57Z
- **Tasks:** 3 completed
- **Files modified:** 24 (9 root/wrapper files, 18 module files across 6 modules incl. .gitkeep placeholders, 1 further
  edit to kettle-model/build.gradle.kts)

## Accomplishments

- Bootstrapped a pinned Gradle 9.6.1 wrapper from zero (no gradle on PATH, no wrapper in repo) using a throwaway
  downloaded distribution
- Established `gradle/libs.versions.toml` as the single source of pinned versions (kotlin 2.4.0, scala3Latest 3.8.4,
  scala3Lts 3.3.8, tastyQuery 1.8.0, junit 5.14.4, kctfork 0.13.0) with `kotlin-compiler` (not `-embeddable`) as the SPI
  artifact
- Scaffolded all six `kettle-*` modules with correct dependency direction: `kettle-model` depends on nothing;
  `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin` depend on `kettle-model`; `kettle-gradle-plugin` has
  zero in-build project dependencies
- Added and empirically proved a `checkModelPurity` guard task wired into `check` that fails the build with an explicit
  `INFRA-04 violation` message if any Kotlin-compiler or Scala artifact resolves onto any of kettle-model's four
  classpaths
- `./gradlew clean build --continue` is BUILD SUCCESSFUL across all six modules

## Task Commits

Each task was committed atomically:

1. **Task 1: Bootstrap Gradle 9.6.1 wrapper, settings, version catalog and root build** - `be0e7e4` (feat)
2. **Task 2: Create the six module build files with correct dependency direction** - `4e64f1d` (feat)
3. **Task 3: Add the automated kettle-model dependency-purity guard** - `6b5c7c9` (feat)

**Plan metadata:** (pending — this commit)

## Files Created/Modified

- `settings.gradle.kts` - Six-module include list, foojay toolchain resolver, mavenCentral repositories
- `gradle/libs.versions.toml` - Single source of pinned versions for kotlin/scala3/tastyQuery/junit/kctfork plus
  library/plugin accessors
- `build.gradle.kts` - Root build: `dev.kettle` group/version applied to allprojects, kotlin-jvm plugin declared
  `apply false`
- `gradle.properties` - JVM args, parallel + build cache enabled, configuration-cache deliberately NOT enabled
- `.gitignore` - build/, .gradle/, .idea/, etc.
- `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties` - Wrapper
  pinned to gradle-9.6.1-bin.zip
- `kettle-model/build.gradle.kts` - Zero dependencies beyond JUnit test scope, plus `checkModelPurity` task wired into
  `check`
- `kettle-mapper/build.gradle.kts` - `implementation(project(":kettle-model"))`
- `kettle-tasty-emitter/build.gradle.kts` - depends on kettle-model + tasty-core (implementation), tasty-query
  (testImplementation)
- `kettle-compiler-plugin/build.gradle.kts` - `compileOnly(libs.kotlin.compiler)` +
  `implementation(project(":kettle-model"))`; kctfork for tests
- `kettle-gradle-plugin/build.gradle.kts` - `java-gradle-plugin` + kotlin-gradle-plugin-api; no project dependency on
  kettle-compiler-plugin
- `kettle-testkit/build.gradle.kts` - `implementation(project(":kettle-model"))`
- `kettle-*/src/{main,test}/kotlin/dev/kettle/*/.gitkeep` - Tracked-but-empty source package directories for Phases 2+

## Decisions Made

- Bootstrapped the wrapper via a throwaway one-line `settings.gradle.kts` placeholder before writing the real
  multi-module settings file, since `gradle wrapper` requires a directory with an existing Gradle build to run against.
- Created the six `kettle-*` module directories in Task 1 (before Task 2's build files existed) because Gradle 9.6.1
  refuses to configure an `include()`d project whose directory does not exist, even without a build.gradle.kts present —
  the plan's stated assumption ("Gradle configures included projects without them") did not hold on this Gradle version.
  This is a necessary environmental correction, not a scope change.
- Reworded the explanatory comment in `kettle-gradle-plugin/build.gradle.kts` so it no longer literally contains the
  substring `project(":kettle-compiler-plugin")` — the plan's own suggested comment text and its own acceptance-criteria
  grep for that exact string were in direct conflict. The functional intent (no in-build project dependency between the
  two modules) is fully preserved; only wording changed.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Created module directories ahead of Task 2 to unblock `./gradlew projects`**

- **Found during:** Task 1
- **Issue:** `./gradlew projects` failed with
  `Configuring project ':kettle-gradle-plugin' without an existing directory is not allowed` — Gradle 9.6.1 requires
  included project directories to exist at configuration time, contradicting the plan's stated assumption that build
  files (added in Task 2) were the only prerequisite.
- **Fix:** Created empty `kettle-model/`, `kettle-mapper/`, `kettle-tasty-emitter/`, `kettle-compiler-plugin/`,
  `kettle-gradle-plugin/`, `kettle-testkit/` directories during Task 1 so `./gradlew projects` could configure and list
  all six subprojects per the Task 1 acceptance criteria; Task 2 then populated these same directories with build files
  and source trees.
- **Files modified:** (directory creation only, no file content change)
- **Verification:** `./gradlew projects --quiet | grep -c "Project ':kettle-"` returns 6
- **Committed in:** `be0e7e4` (Task 1 commit) — directories became populated/tracked in `4e64f1d` (Task 2)

**2. [Rule 1 - Bug] Fixed self-conflicting acceptance criteria in kettle-gradle-plugin's guard comment**

- **Found during:** Task 2
- **Issue:** The plan's literal suggested content for `kettle-gradle-plugin/build.gradle.kts` includes a comment
  `// Deliberately NO project(":kettle-compiler-plugin") dependency ...`, but the plan's own Task 2 acceptance criteria
  checks `grep -c 'project(":kettle-compiler-plugin")' kettle-gradle-plugin/build.gradle.kts` returns 0. Following the
  action literally would make its own verification fail.
- **Fix:** Reworded the comment to "Deliberately NO in-build project dependency on the kettle-compiler-plugin
  module — ..." which preserves the documented rationale without containing the literal forbidden substring.
- **Files modified:** `kettle-gradle-plugin/build.gradle.kts`
- **Verification:** `grep -c 'project(":kettle-compiler-plugin")' kettle-gradle-plugin/build.gradle.kts` returns 0;
  `./gradlew build --continue` still BUILD SUCCESSFUL
- **Committed in:** `4e64f1d` (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (1 blocking/environmental, 1 self-conflicting verification text)
**Impact on plan:** Both were necessary to satisfy the plan's own stated acceptance criteria; no architectural or scope
changes. No functional behavior differs from the plan's intent.

## Issues Encountered

- Gradle 9.6.1's `wrapper` task refuses to run in a directory with no settings/build file at all; resolved by generating
  the wrapper against a throwaway one-line `settings.gradle.kts` first, then overwriting it with the real multi-module
  settings content (see Decisions Made).
- None of these issues affected the final acceptance criteria — all Task 1-3 acceptance checks and the plan's five
  overall `<verification>` steps pass.

### Guard demonstration (Task 3, recorded per plan instructions)

1. Temporarily added `testImplementation(libs.tasty.query)` to `kettle-model/build.gradle.kts`.
2. `./gradlew :kettle-model:checkModelPurity` **FAILED** with:
   `INFRA-04 violation: :kettle-model must have zero compiler/Scala dependencies, but resolved: [scala-library-3.8.3.jar, scala3-library_3-3.8.3.jar, tasty-query_3-1.8.0.jar]`
   (the guard also caught the transitive `scala-library`/`scala3-library` jars pulled in by `tasty-query_3`, beyond just
   the direct artifact named in the plan)
3. Removed the temporary line; `./gradlew :kettle-model:checkModelPurity` **PASSED** again (`BUILD SUCCESSFUL`), and
   `grep -c 'tasty.query' kettle-model/build.gradle.kts` returns 0.

## User Setup Required

None - no external service configuration required. Gradle wrapper is self-contained; no credentials, API keys, or manual
dashboard steps needed.

## Next Phase Readiness

- All six module boundaries exist and build green; Plan 02 of this phase can add Scala oracle/test-harness wiring to
  `kettle-testkit` without touching the module topology.
- `checkModelPurity` is live in `check`, so any future plan that accidentally adds a Kotlin-compiler or Scala dependency
  to `kettle-model` will fail CI immediately rather than being discovered later.
- No blockers identified for the remainder of Phase 1.

---
*Phase: 01-foundation-test-harness*
*Completed: 2026-08-01*

## Self-Check: PASSED

All 15 claimed created files verified present on disk (root wrapper/config files, six module build.gradle.kts files).
All 3 task commit hashes (`be0e7e4`, `4e64f1d`, `6b5c7c9`) verified present in `git log`.
