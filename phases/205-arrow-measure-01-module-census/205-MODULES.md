# Phase 205: io.arrow-kt module list at the chosen release

**Verified:** 2026-11-15 with `curl` against Maven Central (not assumed). Re-verify at execution (plan 205-01 Task 1 regenerates it).

## Release

- `https://repo1.maven.org/maven2/io/arrow-kt/arrow-core/maven-metadata.xml` and `.../arrow-fx-coroutines/maven-metadata.xml`: `<latest>2.3.0</latest>`, `<release>2.3.0</release>`, `lastUpdated 20261027...`.
- `arrow-core-2.3.0.pom` `Last-Modified: Mon, 26 Oct 2026 11:07:48 GMT`: 20 days old on 2026-11-15, so it passes the two-week rule. Previous versions in the metadata are `2.3.0-alpha.N` pre-releases and `2.2.3` (the arrow-core pin in `kettle-testkit/build.gradle.kts` today).
- User decision 2026-11-15: ONE release for all `io.arrow-kt` modules. Chosen pin: **2.3.0**.

## How the list was made

The group directory `https://repo1.maven.org/maven2/io/arrow-kt/` has 893 entries (many legacy 0.x/1.x artifacts, one directory per Kotlin/Native target). For every entry that is not a platform-suffixed variant (188 left) the file `<artifact>/2.3.0/<artifact>-2.3.0.pom` was requested; 53 exist. Removing the 22 `-jvm` platform artifacts of the Kotlin Multiplatform modules leaves **31 published coordinates at 2.3.0**. A KMP module is the root coordinate (metadata POM) plus `<name>-jvm` (the JVM jar, which Gradle variant selection picks); a JVM-only module is one plain jar.

## Proposed split (a proposal; the final scope list is a USER decision after the census)

In scope candidates (27, JVM library surface). KMP (22, jar is `<name>-jvm-2.3.0.jar`):
`arrow-annotations`, `arrow-atomic`, `arrow-autoclose`, `arrow-cache4k`, `arrow-collectors`, `arrow-core`, `arrow-core-high-arity`, `arrow-core-serialization`, `arrow-eval`, `arrow-exception-utils`, `arrow-functions`, `arrow-fx-coroutines`, `arrow-fx-stm`, `arrow-optics`, `arrow-optics-compose`, `arrow-platform`, `arrow-raise-ktor-server`, `arrow-raise-ktor-server-resources`, `arrow-resilience`, `arrow-resilience-ktor-client`, `suspendapp`, `suspendapp-ktor`.
JVM-only (5, plain jar): `arrow-core-jackson`, `arrow-core-jackson2`, `arrow-core-result4k`, `arrow-core-retrofit`, `arrow-optics-reflect`.

Excluded with a reason (4):
- `arrow-stack`: BOM (`<packaging>pom</packaging>`, no jar).
- `arrow-version-catalog`: Gradle version catalog (`<packaging>toml</packaging>`, no jar).
- `arrow-optics-compiler-plugin`: Kotlin compiler plugin.
- `arrow-optics-ksp-plugin`: KSP processor.
No Gradle plugin, documentation or `analysis` artifact exists at 2.3.0 (the `arrow-gradle-config-*`, `arrow-docs`, `arrow-analysis-*` directories have no 2.3.0 POM).

Pending the census (third-party runtime class path may not resolve or is heavy; decide after the lane reports): `arrow-optics-compose` (needs `org.jetbrains.compose.runtime:runtime-desktop:1.12.2`), the two `arrow-raise-ktor-server*` modules (Ktor server 3.6.0), `arrow-resilience-ktor-client`, `suspendapp-ktor`, `arrow-core-retrofit`, `arrow-core-jackson` and `-jackson2` (Jackson 3 / 2), `arrow-core-serialization` (kotlinx-serialization 1.12.0), `arrow-cache4k` (cache4k 0.14.0), `arrow-core-result4k` (result4k 3.1.0.0).

## Dependency facts read from the 2.3.0 POMs (for the class paths)

- `arrow-core-jvm`: `arrow-atomic-jvm`, `arrow-annotations-jvm`, `arrow-exception-utils-jvm` (compile).
- `arrow-fx-coroutines-jvm`: `arrow-core-jvm`, `arrow-autoclose-jvm` (compile), `arrow-exception-utils-jvm` (runtime).
- `arrow-optics-jvm`, `arrow-fx-stm-jvm`, `arrow-eval-jvm`, `arrow-core-high-arity-jvm`, `arrow-core-retrofit`, `arrow-optics-reflect` (also `arrow-optics-jvm`): depend on `arrow-core-jvm`.
- `arrow-resilience-jvm`: `arrow-fx-coroutines-jvm` (runtime). `arrow-collectors-jvm`: `arrow-fx-coroutines-jvm`, `arrow-atomic-jvm`. `suspendapp-jvm`: `arrow-autoclose-jvm` (runtime).
- Third party: `arrow-core-jackson` `tools.jackson.core:jackson-databind:3.2.4`; `arrow-core-result4k` `dev.forkhandles:result4k:3.1.0.0`; `arrow-optics-compose-jvm` `org.jetbrains.compose.runtime:runtime-desktop:1.12.2`; `arrow-raise-ktor-server-jvm` `io.ktor:ktor-server-core-jvm:3.6.0`; `arrow-cache4k-jvm` `io.github.reactivecircus.cache4k:cache4k-jvm:0.14.0`; `arrow-core-serialization-jvm` `kotlinx-serialization-core-jvm:1.12.0`.
