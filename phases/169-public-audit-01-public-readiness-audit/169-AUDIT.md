# 169 audit, sections 1-4 (evidence, report only)

Audited commit: 94d4bb2b84b4e009d1778e536cccceda2fc558b2 (= origin/main). Tree: 4499 tracked files. History: `git ... --all`, 6158 commits across 225 refs (origin/main alone: 2728 commits). Date 2026-11-18. No value is recorded, only location and kind.

## 1. Secrets
Tool: gitleaks 8.30.1 (`gitleaks dir --redact -f json .` for the tree; `gitleaks git --redact --log-opts="--all" -f json .` for history). Reports went to a scratch file, never to terminal.
- Tree: 1 hit, rule generic-api-key, `.github/scripts/test_scala_legs.py:56`. FALSE POSITIVE: the literal is a Scala nightly version string (`3.9.0-RC1-bin-<date>-<sha>-NIGHTLY`). Same line, first seen in commit 397a57259, is the only history hit.
- History (--all): 1 hit, the same false positive.
Fallback pattern search (second opinion): `git grep -nIE` for private-key headers, `ghp_`/`github_pat_`/`gho_`, `AKIA`, `xox[bp]-`, `Authorization:`/`Bearer `, quoted password/secret/token/api-key assignments, `signing.|ossrh|sonatype`; sensitive file names (`.env`, `*.pem`, `*.p12`, `*.jks`, `*.keystore`, `id_rsa`, `*.pfx`) in tree and in `git log --all --name-only`.
- Tree key shapes: 0. Authorization/Bearer literals: 0. signing/ossrh/sonatype mentions: 0. Sensitive file names: 0 in tree, 0 in history.
- Quoted credential-like assignments: 2 lines, both non-secrets: `.github/scripts/test_scala_legs.py:56` (above) and `kettle-compiler-plugin/src/test/kotlin/halotukozak/kettle/plugin/fixture/PluginDeriveFixture.kt:157` (test fixture literal).
- History key shapes: 2 commits (d47f3cacc, e8ab37cfe), both only on branch `planning`, paths `phases/169-.../169-01-PLAN.md`, `phases/196-.../196-01-PLAN.md`, `196-03-PLAN.md`. Kinds: private-key-header text and `github_pat_` as a PATTERN NAME inside plan prose ("verify greps the repo for BEGIN PGP PRIVATE KEY"). FALSE POSITIVES, no key material.
- CI-expected repository variables: `CI_FAST_RUNNER` (6 uses), `CI_LONG_RUNNER` (8), `KMP_NATIVE_PROBE` (1), `MAVEN_MIRROR_URL` (16). No `secrets.*` references at all.
Blind spots: gitleaks default rules plus the regex list only; no entropy sweep of binaries, no scan of GitHub Actions logs/artifacts, issues, PR text, releases, or deleted refs not in the clone; trufflehog not installed (not used).

## 2. Personal data and local paths
- Tree `/Users/`, `/home/x`, `C:\Users`, `file:///`: 0 matches (excluding .planning, which is gitignored and untracked).
- E-mail addresses in tree: 0 real (3 Kotlin/Scala `this@x.y` false matches). IP addresses in tree: 0.
- Owner name/handle in tree: `halotukozak` appears only as the Kotlin package / Maven group / repo-org (`halotukozak.kettle`, `halotukozak-com/kettle`, NOTICE and README copyright); no personal e-mail or full name outside NOTICE/README attribution (to confirm, intended).
- History identities: origin/main 2727 commits by `Bartłomiej Kozak <halotukozak@gmail.com>` (personal gmail, becomes public in commit metadata) plus 1 `renovate[bot]` noreply. --all: 6161 + 1. For the owner to confirm, not a defect by itself.
- History `/Users/`: origin/main 0 commits. `--all`: 470 commits, ALL on the `planning` branch (plan and research files, e.g. `research/PITFALLS.md`, `phases/203-*/203-0N-PLAN.md`, `phases/26-.../evidence/26-02-fc12-tool-classpath.txt`), containing the author's local home path `/Users/bartlomiejkozak/IdeaProjects/kettle` and a local username.

## 3. Internal runner names and hosts
- `.github/workflows/ci.yml`: `runs-on: ${{ vars.CI_FAST_RUNNER || 'self-hosted' }}` at lines 44,104,230,267,686; `vars.CI_LONG_RUNNER || 'self-hosted'` at 300,373,429,485,555,619; `external-tools.yml:30` same. `scala-nightly.yml:27,74` hard-code `runs-on: self-hosted` (no variable fallback).
- Internal-flavoured comments: `ci.yml:24` ("several self-hosted runners share one machine"), `:27` (runners are scarce), `:94-96` (persistent `~/.gradle`), `:657` (scala-cli preinstalled at `/usr/local/bin/scala-cli, v1.19.0` on the self-hosted runner), `:653` arm64 runners.
- `docs/contributing/ci.md`: line 5 names the runners `ubuntu-1..4`, line 39 "four self-hosted runners share one machine", line 58 autoscaler note ("three runners on one machine, 70 to 89 percent utilisation"), lines 64-70 tool paths/ARM64 Linux/OpenJDK 21 on the runners.
- Mirror: `MAVEN_MIRROR_URL` variable (16 uses) with default `https://cache-redirector.jetbrains.com/maven-central` (public JetBrains proxy, not internal); `.github/actions/maven-mirror/{action.yml,mirror.init.gradle}`. No internal hostnames, credentials or private URLs found.
- Fork/public behaviour: `ci.yml`/`external-tools.yml` fall back to `self-hosted` when the variables are unset, so a fork or a public run with no self-hosted runner queues forever. `scala-nightly.yml` has no override. `cache-disabled: runner.environment == 'self-hosted'` assumes a persistent `~/.gradle` only on self-hosted and re-enables caching on hosted runners (works). Needs `scala-cli` preinstalled on self-hosted (scala-cli-setup exists for others).
- `docs/CI.md` and `scripts/blanket-gate.sh` do not exist in this tree (docs live at `docs/contributing/ci.md`; no `scripts/` hit for runner/host strings).
- Public reader view: variable-driven runner labels and the mirror are normal configuration; the `ubuntu-1..4` names, "shared machine"/utilisation figures, and hard-coded `self-hosted` in scala-nightly are internal detail.
- Remote URL: `https://github.com/halotukozak-com/kettle.git`. Placeholder `github.com/kettle/kettle` NOT present; `kettle-mill-plugin/build.mill:67` already uses `https://github.com/halotukozak-com/kettle`. (`kettle-sbt-plugin` has no tracked files; sbt plugin lives elsewhere.)

## 4. Planning references from tracked files
- `git grep -nIE '\.planning|GSD|Phase [0-9]+' -- . ':!.planning'`: 6 lines in 5 files, all benign tooling references: `.github/scripts/select_tests.py:37`, `.github/scripts/test_select_tests.py:111,125`, `.gitignore:41`, `buildSrc/src/main/kotlin/KettleScalafmt.kt:27`, `buildSrc/src/test/kotlin/KettleScalafmtTest.kt:35`. No GSD, no phase numbers, no requirement-id pattern `[A-Z]{3,}-[0-9]{2}`, no milestone labels in tracked files.
- `.planning` in the main tree: `.gitignore:41:.planning`; `git ls-files .planning` empty (untracked). No tracked `.claude/`, `CLAUDE.md`, `AGENTS.md`.
- `.planning` in origin/main history: 0 commits. BUT `origin/planning` exists on the remote (and local `planning`): the whole planning tree, 470+ commits with local paths, is a pushed branch. If the repository goes public as-is, that branch is public.
- Commit metadata on origin/main: 2014 of 2728 commits carry a `Co-Authored-By: Claude` trailer; 1376 subjects carry a `(NNN)`/`phase N` style identifier; 76 messages mention GSD or `.planning`.

## 5. Third-party licences
Source: the POM files of every artifact the clean clone downloaded into its own empty Gradle home (`$GRADLE_USER_HOME/caches/modules-2/files-2.1`), read with a stdlib-only script (licence name and URL, following `<parent>` POMs when the child has none). Coverage: 630 group:artifact:version coordinates = 404 distinct group:artifact, resolved by `assemble` (section 6) plus `:<module>:dependencies` for the 12 Gradle modules (that resolves every configuration's graph, including test, fixture and Kotlin version-matrix configurations, without running tests). Scope: "published runtime" = member of the `runtimeClasspath` of a module in `publishableModules` (what the published POMs pull in for a user); "build/test only" = everything else. The audited repository licence is Apache-2.0 (`LICENSE`, `NOTICE`, `build.gradle.kts` POM block `licenseName = "Apache-2.0"`, both plugins declare Apache-2.0).

Licence normalisation (distinct artifacts): Apache-2.0 334 (variants: "The Apache Software License, Version 2.0", "Apache License, Version 2.0", "Apache 2.0", "Apache-2.0"), BSD-2-Clause 25, MIT 13, EPL-2.0 8, BSD-3-Clause 6 plus 7 jline entries whose POM says only "BSD" (jline is BSD-3-Clause; kept as per POM), Apache-2.0 OR LGPL-2.1 (dual) 2, MPL-2.0 1, LGPL-2.1 1, UNKNOWN 7. Published runtime classpath: 11 distinct artifacts (14 coordinates), all permissive: Apache-2.0 (kotlin-stdlib, kotlin-metadata-jvm, JetBrains annotations, kotlinx-coroutines-core-jvm and -bom, scala-library, scala3-library_3, tasty-core_3, tasty-query_3) and BSD-3-Clause (ASM `asm`, `asm-tree`). Nothing copyleft or unknown reaches the published runtime classpath. `kotlin-compiler-embeddable` is compile-time/host provided and not shipped. The thin module jars bundle no third-party classes (checked: `kettle-util`, `kettle-compiler-plugin`, `kettle-consumer` jars contain only Kettle classes).

Compatibility rule used (the licence of the repository is Apache-2.0): permissive licences (Apache-2.0, MIT, BSD-2/3-Clause, ISC) are compatible with distributing under Apache-2.0; Apache-2.0 dependencies require the dependant to carry their NOTICE content only when their jar is redistributed bundled (Kettle jars are thin, dependencies are fetched by coordinate); GPL/AGPL would be incompatible; LGPL, EPL, MPL are weak copyleft and only matter when their code is bundled or modified inside a published artifact. Unknown = no licence entry in the POM, never assumed.

### 5.1 Flagged entries (copyleft or unknown) with scope
| artifact | version | licence | scope reached | verdict |
|----------|---------|---------|---------------|---------|
| org.jetbrains.intellij.deps:trove4j | 1.0.20200330 | LGPL-2.1 | build/test only (transitive of `kotlin-compiler-embeddable` in Kotlin matrix and fixture configurations) | not shipped, not bundled; no obligation on Kettle artifacts |
| net.java.dev.jna:jna, jna-platform | 5.9.0, 5.14.0 | Apache-2.0 OR LGPL-2.1-or-later (dual, Apache-2.0 election available) | build/test only (`testCompileClasspath`, Ktor/Arrow glue fixture runtime) | not shipped; dual licence includes Apache-2.0 |
| dev.zacsweers.kctfork:core | 0.4.1, 0.6.0, 0.7.1, 0.9.0, 0.12.1, 0.14.0 | MPL-2.0 | test only (Kotlin compile-testing library, `testImplementation`/matrix legs) | not shipped, unmodified; MPL file-level copyleft not triggered |
| org.junit:junit-bom, org.junit.jupiter:*, org.junit.platform:* (8 artifacts) | 1.10.1 to 6.0.3 | EPL-2.0 | test only | not shipped, unmodified; no obligation |
| dev.detekt gradle plugin marker 2.0.0-alpha.6; org.gradle.kotlin.kotlin-dsl marker 6.7.13; org.gradle.toolchains.foojay-resolver-convention marker 1.0.0; org.jetbrains.kotlin.jvm marker 2.5.0-Beta2; org.jetbrains.kotlin.plugin.power-assert marker 2.5.0-Beta2 | as listed | UNKNOWN: Gradle plugin marker POMs carry no licence entry | build tooling only | the real plugin artifacts they point to (detekt, Gradle kotlin-dsl, foojay, Kotlin Gradle plugin) carry their own licences (Apache-2.0 in the cases I know); not individually verified, declared from upstream knowledge |
| org.gradle.toolchains:foojay-resolver | 1.0.0 | UNKNOWN: POM has no licence entry (upstream repository declares Apache-2.0, not verified from POM) | build tooling (settings plugin, may download a JDK) | open, low |
| org.sonatype.oss:oss-parent | 7 | UNKNOWN: parent POM only, no code | parent POM | none |

### 5.2 Supplementary rows (POM lookup, not from the clean Gradle home)
Maven Central answered HTTP 429 to the clean clone and to a direct `curl -I` for hours, so these Gradle-reported `FAILED` graph nodes (all in test or Kotlin-matrix configurations of `kettle-testkit` and `kettle-coroutines-runtime`, none in a published runtime classpath) were looked up by plain HTTP GET of their POM through the public JetBrains Maven Central proxy, only to read the licence (no build input): kotlin-build-tools-api, kotlin-daemon-embeddable, kotlin-script-runtime 2.4.20 and kotlin-annotation-processing-embeddable 2.4.21 (Apache-2.0); okio 3.18.2 (Apache-2.0); classgraph 4.8.195 (MIT); auto-service-annotations 1.1.1 (Apache-2.0 via parent auto-service-aggregator); scala-library 3.8.4 (Apache-2.0); kctfork core 0.4.1/0.6.0/0.7.1/0.9.0/0.12.1 (MPL-2.0, already in 5.1). Not verifiable: the transitive children of those unresolved nodes (the graph stops at them); they are test/build scope.

### 5.3 sbt and Mill plugin dependencies
The sbt/Mill plugins are not part of the Gradle build, so they were not resolved by the clean build; declared coordinates were read from the files and POM licences looked up as in 5.2.
- `kettle-sbt-plugin` (`build.sbt`, `project/build.properties`): `com.halotukozak:kettle-consumer-support:0.1.0-SNAPSHOT` (Kettle's own, Apache-2.0; only transitive is kotlin-stdlib, Apache-2.0); build on sbt 1.10.7 (org.scala-sbt:sbt, POM Apache-2.0) and Scala 2.12.20 (scala-library, POM Apache-2.0). `project/plugins.sbt` is empty. The plugin itself declares `licenses := Apache-2.0`. `kettle-consumer` is deliberately not on the plugin's own classpath.
- `kettle-mill-plugin` (`build.mill`, `.mill-version`): `com.lihaoyi::mill-libs:1.0.6` (POM MIT, compile API only) and `com.halotukozak:kettle-consumer-support` (Kettle, Apache-2.0); Scala 3.7.4 (scala3-library_3, Apache-2.0).
- Not verified: the transitive closure of sbt 1.10.7 and mill-libs 1.0.6 was not enumerated (no sbt or Mill run); both are build-tool provided and not redistributed by Kettle.

### 5.4 Vendored sources, bundled binaries, embedded third-party code
- Tracked files with third-party licence headers: only Gradle wrapper scripts (`gradlew`, `gradlew.bat`, `examples/feature-showcase/kotlin-lib/gradlew*`, Apache-2.0 headers by Gradle); `LICENSE`, `NOTICE` are Kettle's.
- Bundled binaries: two tracked jars, `gradle/wrapper/gradle-wrapper.jar` and `examples/feature-showcase/kotlin-lib/gradle/wrapper/gradle-wrapper.jar` (Gradle wrapper, Apache-2.0). No `.class`, `.so`, `.dylib`, `.zip` tracked.
- Third-party source in tests: not vendored. `kettle-compiler-plugin/build.gradle.kts` fetches Arrow sources by sparse git clone of a pinned commit from `https://github.com/arrow-kt/arrow.git` at test time (Apache-2.0, provenance file written by `GitSparseSources.kt`); the "real library" tests derive published jars (Arrow, http4k, Ktor, Koin, kotlinx and others) resolved from Maven Central as test inputs (`docs/contributing/test-pins.md` describes pins; nothing redistributed). `ktlint` binary is downloaded from GitHub releases by `buildSrc` (build tool, MIT).
- NOTICE hygiene: `NOTICE` holds only the Kettle copyright line. The built jars contain no `META-INF/LICENSE` or `META-INF/NOTICE` (0 in `kettle-util`, `kettle-compiler-plugin`, `kettle-consumer` jars); the POM carries the licence name and URL.

### 5.5 Compatibility verdict against Apache-2.0
COMPATIBLE. Everything a user receives through Kettle's published runtime classpath (11 artifacts) is Apache-2.0 or BSD-3-Clause, both compatible with an Apache-2.0 distribution; there is no GPL/AGPL anywhere, and no LGPL/EPL/MPL code is shipped or bundled in a Kettle artifact (they appear only in build and test scope: trove4j LGPL-2.1, jna dual LGPL/Apache, kctfork MPL-2.0, JUnit EPL-2.0). Caveats, all open as findings: unknown-licence entries are plugin marker or parent POMs only (no code); a few transitive nodes of test-only graphs could not be resolved because of Central rate limiting (5.2); the sbt and Mill transitive closures were not enumerated (5.3); the published jars carry no LICENSE/NOTICE file (5.4). Nothing here decides the licence; it records that the current Apache-2.0 choice has no conflict in the observed dependency set.

### 5.6 Per-artifact table (all 404 distinct artifacts, grouped by licence family)
Columns: group:artifact, versions resolved, normalised licence (from POM), scope.

| artifact | versions | licence | scope |
|----------|----------|---------|-------|
| app.cash.sqldelight:runtime-jvm | 2.4.1 | Apache-2.0 | build/test only |
| ch.epfl.scala:tasty-query_3 | 1.10.0 | Apache-2.0 | published runtime |
| co.touchlab:stately-common | 2.1.0 | Apache-2.0 | build/test only |
| co.touchlab:stately-common-jvm | 2.1.0 | Apache-2.0 | build/test only |
| co.touchlab:stately-concurrency | 2.1.0 | Apache-2.0 | build/test only |
| co.touchlab:stately-concurrency-jvm | 2.1.0 | Apache-2.0 | build/test only |
| co.touchlab:stately-concurrent-collections | 2.1.0 | Apache-2.0 | build/test only |
| co.touchlab:stately-concurrent-collections-jvm | 2.1.0 | Apache-2.0 | build/test only |
| co.touchlab:stately-iso-collections | 2.1.0 | Apache-2.0 | build/test only |
| co.touchlab:stately-iso-collections-jvm | 2.1.0 | Apache-2.0 | build/test only |
| co.touchlab:stately-isolate | 2.1.0 | Apache-2.0 | build/test only |
| co.touchlab:stately-isolate-jvm | 2.1.0 | Apache-2.0 | build/test only |
| co.touchlab:stately-strict | 2.1.0 | Apache-2.0 | build/test only |
| co.touchlab:stately-strict-jvm | 2.1.0 | Apache-2.0 | build/test only |
| com.eed3si9n:sjson-new-core_2.13 | 0.10.1, 0.9.0 | Apache-2.0 | build/test only |
| com.eed3si9n:sjson-new-scalajson_2.13 | 0.10.1 | Apache-2.0 | build/test only |
| com.fasterxml:oss-parent | 43, 75, 79 | Apache-2.0 | build/test only |
| com.fasterxml.jackson:jackson-base | 2.13.2, 2.13.4, 2.22.2, 2.22.4 | Apache-2.0 | build/test only |
| com.fasterxml.jackson:jackson-bom | 2.13.2, 2.13.4, 2.22.2, 2.22.4 | Apache-2.0 | build/test only |
| com.fasterxml.jackson:jackson-parent | 2.13, 2.21, 2.22 | Apache-2.0 | build/test only |
| com.fasterxml.jackson.core:jackson-annotations | 2.13.2, 2.13.4, 2.21, 2.22 | Apache-2.0 | build/test only |
| com.fasterxml.jackson.core:jackson-core | 2.13.2, 2.13.4, 2.22.2, 2.22.4 | Apache-2.0 | build/test only |
| com.fasterxml.jackson.core:jackson-databind | 2.13.4.2, 2.22.2, 2.22.4 | Apache-2.0 | build/test only |
| com.fasterxml.jackson.datatype:jackson-datatype-jsr310 | 2.13.2, 2.13.4 | Apache-2.0 | build/test only |
| com.fasterxml.jackson.module:jackson-module-kotlin | 2.22.2, 2.22.4 | Apache-2.0 | build/test only |
| com.fasterxml.jackson.module:jackson-modules-java8 | 2.13.2, 2.13.4 | Apache-2.0 | build/test only |
| com.github.ajalt.clikt:clikt-core | 5.1.0 | Apache-2.0 | build/test only |
| com.github.ajalt.clikt:clikt-core-jvm | 5.1.0 | Apache-2.0 | build/test only |
| com.github.ajalt.clikt:clikt-jvm | 5.1.0 | Apache-2.0 | build/test only |
| com.github.ajalt.mordant:mordant | 3.0.2 | Apache-2.0 | build/test only |
| com.github.ajalt.mordant:mordant-core | 3.0.2 | Apache-2.0 | build/test only |
| com.github.ajalt.mordant:mordant-core-jvm | 3.0.2 | Apache-2.0 | build/test only |
| com.github.ajalt.mordant:mordant-jvm | 3.0.2 | Apache-2.0 | build/test only |
| com.github.ajalt.mordant:mordant-jvm-ffm | 3.0.2 | Apache-2.0 | build/test only |
| com.github.ajalt.mordant:mordant-jvm-ffm-jvm | 3.0.2 | Apache-2.0 | build/test only |
| com.github.ajalt.mordant:mordant-jvm-graal-ffi | 3.0.2 | Apache-2.0 | build/test only |
| com.github.ajalt.mordant:mordant-jvm-graal-ffi-jvm | 3.0.2 | Apache-2.0 | build/test only |
| com.github.ajalt.mordant:mordant-jvm-jna | 3.0.2 | Apache-2.0 | build/test only |
| com.github.ajalt.mordant:mordant-jvm-jna-jvm | 3.0.2 | Apache-2.0 | build/test only |
| com.github.ben-manes.caffeine:caffeine | 2.9.3 | Apache-2.0 | build/test only |
| com.google.code.gson:gson | 2.11.0 | Apache-2.0 | build/test only |
| com.google.code.gson:gson-parent | 2.11.0 | Apache-2.0 | build/test only |
| com.google.devtools.ksp:symbol-processing-api | 2.3.12 | Apache-2.0 | build/test only |
| com.google.errorprone:error_prone_annotations | 2.10.0, 2.27.0 | Apache-2.0 | build/test only |
| com.google.errorprone:error_prone_parent | 2.10.0, 2.27.0 | Apache-2.0 | build/test only |
| com.lmax:disruptor | 3.4.2 | Apache-2.0 | build/test only |
| com.squareup.moshi:moshi | 1.15.2 | Apache-2.0 | build/test only |
| com.squareup.moshi:moshi-kotlin | 1.15.2 | Apache-2.0 | build/test only |
| com.squareup.okhttp3:okhttp | 4.12.0 | Apache-2.0 | build/test only |
| com.squareup.okhttp3:okhttp-jvm | 5.5.0 | Apache-2.0 | build/test only |
| com.squareup.okio:okio | 3.18.1, 3.6.0, 3.7.0 | Apache-2.0 | build/test only |
| com.squareup.okio:okio-jvm | 3.18.1, 3.18.2, 3.6.0, 3.7.0 | Apache-2.0 | build/test only |
| com.squareup.retrofit2:retrofit | 3.0.0 | Apache-2.0 | build/test only |
| com.typesafe:config | 1.4.9 | Apache-2.0 | build/test only |
| dev.detekt:detekt-api | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-cli | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-core | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-gradle-plugin | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-kotlin-analysis-api | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-kotlin-analysis-api-standalone | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-metrics | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-parser | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-psi-utils | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-report-checkstyle | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-report-html | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-report-markdown | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-report-sarif | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-rules | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-rules-comments | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-rules-complexity | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-rules-coroutines | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-rules-empty-blocks | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-rules-exceptions | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-rules-naming | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-rules-performance | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-rules-potential-bugs | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-rules-style | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-tooling | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.detekt:detekt-utils | 2.0.0-alpha.6 | Apache-2.0 | build/test only |
| dev.drewhamilton.poko:poko-annotations | 0.23.1 | Apache-2.0 | build/test only |
| dev.drewhamilton.poko:poko-annotations-jvm | 0.23.1 | Apache-2.0 | build/test only |
| dev.forkhandles:result4k | 3.1.0.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-annotations | 2.2.3, 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-annotations-jvm | 2.2.3, 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-atomic | 2.2.3, 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-atomic-jvm | 2.2.3, 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-autoclose | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-autoclose-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-cache4k-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-collectors-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-core | 2.2.3, 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-core-high-arity-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-core-jackson | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-core-jackson2 | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-core-jvm | 2.2.3, 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-core-result4k | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-core-retrofit | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-core-serialization-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-eval-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-exception-utils | 2.2.3, 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-exception-utils-jvm | 2.2.3, 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-functions-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-fx-coroutines | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-fx-coroutines-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-fx-stm-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-optics | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-optics-compiler-plugin | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-optics-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-optics-ksp-plugin | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-optics-reflect | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-platform-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-raise-ktor-server | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-raise-ktor-server-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-raise-ktor-server-resources-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-resilience | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-resilience-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:arrow-resilience-ktor-client-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:suspendapp-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.arrow-kt:suspendapp-ktor-jvm | 2.3.0 | Apache-2.0 | build/test only |
| io.get-coursier:interface | 1.0.29-M4 | Apache-2.0 | build/test only |
| io.github.detekt.sarif4k:sarif4k | 0.6.0 | Apache-2.0 | build/test only |
| io.github.detekt.sarif4k:sarif4k-jvm | 0.6.0 | Apache-2.0 | build/test only |
| io.github.java-diff-utils:java-diff-utils | 4.15, 4.16 | Apache-2.0 | build/test only |
| io.github.java-diff-utils:java-diff-utils-parent | 4.15, 4.16 | Apache-2.0 | build/test only |
| io.github.oshai:kotlin-logging-jvm | 8.0.4 | Apache-2.0 | build/test only |
| io.github.reactivecircus.cache4k:cache4k | 0.14.0 | Apache-2.0 | build/test only |
| io.github.reactivecircus.cache4k:cache4k-jvm | 0.14.0 | Apache-2.0 | build/test only |
| io.insert-koin:koin-core-jvm | 4.2.2 | Apache-2.0 | build/test only |
| io.kotest:kotest-assertions-core | 6.2.6 | Apache-2.0 | build/test only |
| io.kotest:kotest-assertions-core-jvm | 6.2.6 | Apache-2.0 | build/test only |
| io.kotest:kotest-assertions-shared | 6.2.6 | Apache-2.0 | build/test only |
| io.kotest:kotest-assertions-shared-jvm | 6.2.6 | Apache-2.0 | build/test only |
| io.kotest:kotest-common | 6.2.6 | Apache-2.0 | build/test only |
| io.kotest:kotest-common-jvm | 6.2.6 | Apache-2.0 | build/test only |
| io.ktor:ktor-client-apache5 | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-client-apache5-jvm | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-client-cio | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-client-cio-jvm | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-client-core | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-client-core-jvm | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-events | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-events-jvm | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-http | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-http-cio | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-http-cio-jvm | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-http-jvm | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-io | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-io-jvm | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-network | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-network-jvm | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-network-tls | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-network-tls-certificates | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-network-tls-certificates-jvm | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-network-tls-jvm | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-resources | 3.6.0 | Apache-2.0 | build/test only |
| io.ktor:ktor-resources-jvm | 3.6.0 | Apache-2.0 | build/test only |
| io.ktor:ktor-serialization | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-serialization-jvm | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-server-call-logging | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-server-call-logging-jvm | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-server-core | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-server-core-jvm | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-server-resources | 3.6.0 | Apache-2.0 | build/test only |
| io.ktor:ktor-server-resources-jvm | 3.6.0 | Apache-2.0 | build/test only |
| io.ktor:ktor-server-test-host-jvm | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-server-websockets | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-server-websockets-jvm | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-sse | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-sse-jvm | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-test-dispatcher | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-test-dispatcher-jvm | 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-utils | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-utils-jvm | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-websocket-serialization | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-websocket-serialization-jvm | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-websockets | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.ktor:ktor-websockets-jvm | 3.6.0, 3.6.1 | Apache-2.0 | build/test only |
| io.mockk:mockk-agent | 1.14.11 | Apache-2.0 | build/test only |
| io.mockk:mockk-agent-api | 1.14.11 | Apache-2.0 | build/test only |
| io.mockk:mockk-agent-api-jvm | 1.14.11 | Apache-2.0 | build/test only |
| io.mockk:mockk-agent-jvm | 1.14.11 | Apache-2.0 | build/test only |
| io.mockk:mockk-core | 1.14.11 | Apache-2.0 | build/test only |
| io.mockk:mockk-core-jvm | 1.14.11 | Apache-2.0 | build/test only |
| io.mockk:mockk-dsl | 1.14.11 | Apache-2.0 | build/test only |
| io.mockk:mockk-dsl-jvm | 1.14.11 | Apache-2.0 | build/test only |
| io.mockk:mockk-jvm | 1.14.11 | Apache-2.0 | build/test only |
| io.netty:netty-bom | 4.2.12.Final | Apache-2.0 | build/test only |
| io.opentelemetry:opentelemetry-bom | 1.49.0 | Apache-2.0 | build/test only |
| net.bytebuddy:byte-buddy | 1.17.6, 1.18.2 | Apache-2.0 | build/test only |
| net.bytebuddy:byte-buddy-agent | 1.17.6, 1.18.2 | Apache-2.0 | build/test only |
| net.bytebuddy:byte-buddy-parent | 1.17.6, 1.18.2 | Apache-2.0 | build/test only |
| net.openhft:java-parent-pom | 1.1.28 | Apache-2.0 | build/test only |
| net.openhft:root-parent-pom | 1.2.12 | Apache-2.0 | build/test only |
| net.openhft:zero-allocation-hashing | 0.16 | Apache-2.0 | build/test only |
| org.apache:apache | 23, 27 | Apache-2.0 | build/test only |
| org.apache.httpcomponents:httpcomponents-parent | 14 | Apache-2.0 | build/test only |
| org.apache.httpcomponents.client5:httpclient5 | 5.6.4 | Apache-2.0 | build/test only |
| org.apache.httpcomponents.client5:httpclient5-parent | 5.6.4 | Apache-2.0 | build/test only |
| org.apache.httpcomponents.core5:httpcore5 | 5.4.3 | Apache-2.0 | build/test only |
| org.apache.httpcomponents.core5:httpcore5-h2 | 5.4.3 | Apache-2.0 | build/test only |
| org.apache.httpcomponents.core5:httpcore5-parent | 5.4.3 | Apache-2.0 | build/test only |
| org.apache.logging:logging-parent | 3 | Apache-2.0 | build/test only |
| org.apache.logging.log4j:log4j | 2.17.1 | Apache-2.0 | build/test only |
| org.apache.logging.log4j:log4j-api | 2.17.1 | Apache-2.0 | build/test only |
| org.apache.logging.log4j:log4j-core | 2.17.1 | Apache-2.0 | build/test only |
| org.apiguardian:apiguardian-api | 1.1.2 | Apache-2.0 | build/test only |
| org.fusesource:fusesource-pom | 1.12 | Apache-2.0 | build/test only |
| org.fusesource.jansi:jansi | 2.4.1, 2.4.3 | Apache-2.0 | build/test only |
| org.gradle.kotlin:gradle-kotlin-dsl-plugins | 6.7.13 | Apache-2.0 | build/test only |
| org.http4k:http4k-core | 6.58.0.0 | Apache-2.0 | build/test only |
| org.http4k:http4k-format-core | 6.58.0.0 | Apache-2.0 | build/test only |
| org.http4k:http4k-format-jackson | 6.58.0.0 | Apache-2.0 | build/test only |
| org.http4k:http4k-realtime-core | 6.58.0.0 | Apache-2.0 | build/test only |
| org.jcommander:jcommander | 1.85 | Apache-2.0 | build/test only |
| org.jetbrains:annotations | 13.0, 23.0.0, 24.0.1 | Apache-2.0 | published runtime |
| org.jetbrains.exposed:exposed-core | 1.6.0 | Apache-2.0 | build/test only |
| org.jetbrains.intellij.deps.kotlinx:kotlinx-coroutines-bom | 1.10.2-intellij-1 | Apache-2.0 | build/test only |
| org.jetbrains.intellij.deps.kotlinx:kotlinx-coroutines-core | 1.10.2-intellij-1 | Apache-2.0 | build/test only |
| org.jetbrains.intellij.deps.kotlinx:kotlinx-coroutines-core-jvm | 1.10.2-intellij-1 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:fus-statistics-gradle-plugin | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-annotation-processing-embeddable | 2.4.20 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-assignment | 2.4.21 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-assignment-compiler-plugin-embeddable | 2.4.21 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-build-statistics | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-build-tools-api | 2.4.0, 2.4.10, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-build-tools-compat | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-build-tools-cri-impl | 2.4.0, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-build-tools-impl | 2.4.0, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-compiler | 1.9.25, 2.0.21, 2.1.21, 2.2.21, 2.3.21, 2.4.10, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-compiler-embeddable | 1.9.25, 2.0.21, 2.1.21, 2.2.21, 2.3.21, 2.4.0, 2.4.20, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-compiler-runner | 2.4.0, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-daemon-client | 2.4.0, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-daemon-embeddable | 1.9.25, 2.0.21, 2.1.21, 2.2.21, 2.3.21, 2.4.0, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-gradle-plugin | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-gradle-plugin-annotations | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-gradle-plugin-api | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-gradle-plugin-idea | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-gradle-plugin-idea-proto | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-gradle-plugins-bom | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-klib-commonizer-api | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-klib-commonizer-embeddable | 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-metadata-jvm | 2.5.0-Beta2 | Apache-2.0 | published runtime |
| org.jetbrains.kotlin:kotlin-native-utils | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-power-assert | 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-power-assert-compiler-plugin-embeddable | 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-power-assert-runtime | 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-power-assert-runtime-jvm | 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-reflect | 1.6.10, 1.8.21, 1.9.25, 2.0.21, 2.1.21, 2.2.21, 2.3.20, 2.3.21, 2.4.10, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-sam-with-receiver | 2.4.21 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-sam-with-receiver-compiler-plugin-embeddable | 2.4.21 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-script-runtime | 1.9.25, 2.0.21, 2.1.21, 2.2.21, 2.3.21, 2.4.0, 2.4.10, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-scripting-common | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-scripting-compiler-embeddable | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-scripting-compiler-impl-embeddable | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-scripting-jvm | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-stdlib | 1.9.25, 2.0.21, 2.1.21, 2.2.21, 2.3.21, 2.4.0, 2.4.10, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | published runtime |
| org.jetbrains.kotlin:kotlin-stdlib-common | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-stdlib-jdk7 | 1.8.0, 1.8.21, 1.9.10, 1.9.25, 2.0.21, 2.1.21, 2.2.21, 2.3.21, 2.4.10, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-stdlib-jdk8 | 1.8.0, 1.8.21, 1.9.10, 1.9.25, 2.0.21, 2.1.21, 2.2.21, 2.3.21, 2.4.10, 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-test | 2.4.21 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-test-annotations-common | 2.4.21 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-test-junit5 | 2.4.21 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-tooling-core | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-util-io | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-util-klib | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:kotlin-util-klib-metadata | 2.4.21, 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlin:typescript-export-standalone-embeddable | 2.5.0-Beta2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:atomicfu | 0.27.0 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:atomicfu-jvm | 0.27.0, 0.33.0 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm | 0.5.2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-coroutines-bom | 1.10.1, 1.10.2, 1.11.0, 1.6.4, 1.8.0 | Apache-2.0 | published runtime |
| org.jetbrains.kotlinx:kotlinx-coroutines-core | 1.10.1, 1.10.2, 1.11.0, 1.5.0 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm | 1.10.1, 1.10.2, 1.11.0, 1.5.0, 1.6.4, 1.8.0 | Apache-2.0 | published runtime |
| org.jetbrains.kotlinx:kotlinx-coroutines-debug | 1.11.0 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-coroutines-jdk8 | 1.10.2, 1.11.0 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-coroutines-slf4j | 1.11.0 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-coroutines-test | 1.10.2, 1.11.0 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-coroutines-test-jvm | 1.10.2, 1.11.0 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-datetime-jvm | 0.7.1-0.6.x-compat, 0.8.0 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-html-jvm | 0.12.0 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-io-bytestring | 0.9.1, 0.9.2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-io-bytestring-jvm | 0.9.1, 0.9.2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-io-core | 0.9.1 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-io-core-jvm | 0.9.1, 0.9.2 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-serialization-bom | 1.11.0, 1.12.0 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-serialization-core | 1.11.0, 1.12.0, 1.4.1 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-serialization-core-jvm | 1.11.0, 1.12.0, 1.4.1 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-serialization-json | 1.11.0, 1.4.1 | Apache-2.0 | build/test only |
| org.jetbrains.kotlinx:kotlinx-serialization-json-jvm | 1.11.0, 1.4.1 | Apache-2.0 | build/test only |
| org.objenesis:objenesis | 3.4 | Apache-2.0 | build/test only |
| org.objenesis:objenesis-parent | 3.4 | Apache-2.0 | build/test only |
| org.opentest4j:opentest4j | 1.3.0 | Apache-2.0 | build/test only |
| org.ow2:ow2 | 1.5.1 | Apache-2.0 | build/test only |
| org.scala-lang:scala-compiler | 2.13.16 | Apache-2.0 | build/test only |
| org.scala-lang:scala-library | 2.13.16, 3.10.0, 3.9.0 | Apache-2.0 | published runtime |
| org.scala-lang:scala-reflect | 2.13.16 | Apache-2.0 | build/test only |
| org.scala-lang:scala3-compiler_3 | 3.9.0 | Apache-2.0 | build/test only |
| org.scala-lang:scala3-directives-parser_3 | 3.9.0 | Apache-2.0 | build/test only |
| org.scala-lang:scala3-interfaces | 3.9.0 | Apache-2.0 | build/test only |
| org.scala-lang:scala3-library_3 | 3.10.0, 3.8.4, 3.9.0 | Apache-2.0 | published runtime |
| org.scala-lang:scala3-repl_3 | 3.9.0 | Apache-2.0 | build/test only |
| org.scala-lang:scala3-sbt-bridge | 3.9.0 | Apache-2.0 | build/test only |
| org.scala-lang:scala3-tasty-inspector_3 | 3.9.0 | Apache-2.0 | build/test only |
| org.scala-lang:scaladoc_3 | 3.9.0 | Apache-2.0 | build/test only |
| org.scala-lang:tasty-core_3 | 3.8.4, 3.9.0 | Apache-2.0 | published runtime |
| org.scala-lang.modules:scala-parallel-collections_2.13 | 0.2.0 | Apache-2.0 | build/test only |
| org.scala-lang.modules:scala-parser-combinators_2.13 | 1.1.2 | Apache-2.0 | build/test only |
| org.scala-lang.modules:scala-xml_2.13 | 2.3.0 | Apache-2.0 | build/test only |
| org.scala-sbt:collections_2.13 | 1.11.5 | Apache-2.0 | build/test only |
| org.scala-sbt:compiler-bridge_2.13 | 1.12.0 | Apache-2.0 | build/test only |
| org.scala-sbt:compiler-interface | 1.12.0 | Apache-2.0 | build/test only |
| org.scala-sbt:core-macros_2.13 | 1.11.5 | Apache-2.0 | build/test only |
| org.scala-sbt:io_2.13 | 1.10.5 | Apache-2.0 | build/test only |
| org.scala-sbt:launcher-interface | 1.4.4 | Apache-2.0 | build/test only |
| org.scala-sbt:util-control_2.13 | 1.11.5 | Apache-2.0 | build/test only |
| org.scala-sbt:util-interface | 1.11.5 | Apache-2.0 | build/test only |
| org.scala-sbt:util-logging_2.13 | 1.11.5 | Apache-2.0 | build/test only |
| org.scala-sbt:util-position_2.13 | 1.11.5 | Apache-2.0 | build/test only |
| org.scala-sbt:util-relation_2.13 | 1.11.5 | Apache-2.0 | build/test only |
| org.scala-sbt:zinc-apiinfo_2.13 | 1.12.0 | Apache-2.0 | build/test only |
| org.scala-sbt:zinc-classfile_2.13 | 1.12.0 | Apache-2.0 | build/test only |
| org.scala-sbt:zinc-classpath_2.13 | 1.12.0 | Apache-2.0 | build/test only |
| org.scala-sbt:zinc-compile-core_2.13 | 1.12.0 | Apache-2.0 | build/test only |
| org.scala-sbt:zinc-core_2.13 | 1.12.0 | Apache-2.0 | build/test only |
| org.scala-sbt:zinc-persist-core-assembly | 1.12.0 | Apache-2.0 | build/test only |
| org.scala-sbt:zinc-persist_2.13 | 1.12.0 | Apache-2.0 | build/test only |
| org.scala-sbt:zinc_2.13 | 1.12.0 | Apache-2.0 | build/test only |
| org.snakeyaml:snakeyaml-engine | 2.10, 3.0.1 | Apache-2.0 | build/test only |
| tools.jackson:jackson-base | 3.1.2, 3.2.4 | Apache-2.0 | build/test only |
| tools.jackson:jackson-bom | 3.1.2, 3.2.4 | Apache-2.0 | build/test only |
| tools.jackson.core:jackson-core | 3.1.2, 3.2.4 | Apache-2.0 | build/test only |
| tools.jackson.core:jackson-databind | 3.1.2, 3.2.4 | Apache-2.0 | build/test only |
| tools.jackson.dataformat:jackson-dataformat-yaml | 3.1.2 | Apache-2.0 | build/test only |
| tools.jackson.dataformat:jackson-dataformats-text | 3.1.2 | Apache-2.0 | build/test only |
| net.java.dev.jna:jna | 5.14.0, 5.9.0 | Apache-2.0 OR/AND LGPL-2.1 | build/test only |
| net.java.dev.jna:jna-platform | 5.9.0 | Apache-2.0 OR/AND LGPL-2.1 | build/test only |
| org.jline:jline | 3.27.1 | BSD (variant per POM) | build/test only |
| org.jline:jline-native | 3.27.1, 4.0.14 | BSD (variant per POM) | build/test only |
| org.jline:jline-parent | 3.27.1, 4.0.14 | BSD (variant per POM) | build/test only |
| org.jline:jline-reader | 4.0.14 | BSD (variant per POM) | build/test only |
| org.jline:jline-terminal | 3.27.1, 4.0.14 | BSD (variant per POM) | build/test only |
| org.jline:jline-terminal-jni | 3.27.1, 4.0.14 | BSD (variant per POM) | build/test only |
| org.scala-sbt.jline:jline | 2.14.7-sbt-9a88bc413e2b34a4580c001c654d1a7f4f65bf18 | BSD (variant per POM) | build/test only |
| com.vladsch.flexmark:flexmark | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-ext-anchorlink | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-ext-autolink | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-ext-emoji | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-ext-gfm-strikethrough | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-ext-gfm-tasklist | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-ext-ins | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-ext-superscript | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-ext-tables | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-ext-wikilink | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-ext-yaml-front-matter | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-java | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-jira-converter | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-util | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-util-ast | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-util-builder | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-util-collection | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-util-data | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-util-dependency | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-util-format | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-util-html | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-util-misc | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-util-options | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-util-sequence | 0.64.8 | BSD-2-Clause | build/test only |
| com.vladsch.flexmark:flexmark-util-visitor | 0.64.8 | BSD-2-Clause | build/test only |
| com.eed3si9n:shaded-scalajson_2.13 | 1.0.0-M4 | BSD-3-Clause | build/test only |
| org.ow2.asm:asm | 9.11.1 | BSD-3-Clause | published runtime |
| org.ow2.asm:asm-analysis | 9.11.1 | BSD-3-Clause | build/test only |
| org.ow2.asm:asm-tree | 9.11.1 | BSD-3-Clause | published runtime |
| org.ow2.asm:asm-util | 9.11.1 | BSD-3-Clause | build/test only |
| org.scala-lang.modules:scala-asm | 9.9.0-scala-1 | BSD-3-Clause | build/test only |
| org.junit:junit-bom | 5.10.1, 5.10.2, 5.13.3, 5.14.3, 5.14.4, 6.0.3 | EPL-2.0 | build/test only |
| org.junit.jupiter:junit-jupiter | 5.14.4 | EPL-2.0 | build/test only |
| org.junit.jupiter:junit-jupiter-api | 5.10.1, 5.14.4 | EPL-2.0 | build/test only |
| org.junit.jupiter:junit-jupiter-engine | 5.10.1, 5.14.4 | EPL-2.0 | build/test only |
| org.junit.jupiter:junit-jupiter-params | 5.14.4 | EPL-2.0 | build/test only |
| org.junit.platform:junit-platform-commons | 1.10.1, 1.14.4 | EPL-2.0 | build/test only |
| org.junit.platform:junit-platform-engine | 1.10.1, 1.14.4 | EPL-2.0 | build/test only |
| org.junit.platform:junit-platform-launcher | 1.10.1, 1.14.4 | EPL-2.0 | build/test only |
| org.jetbrains.intellij.deps:trove4j | 1.0.20200330 | LGPL-2.1 | build/test only |
| com.eed3si9n:shaded-jawn-parser_2.13 | 1.3.2 | MIT | build/test only |
| com.github.ajalt.colormath:colormath | 3.6.0 | MIT | build/test only |
| com.github.ajalt.colormath:colormath-jvm | 3.6.0 | MIT | build/test only |
| com.swoval:file-tree-views | 2.1.12 | MIT | build/test only |
| nl.big-o:liqp | 0.9.2.3 | MIT | build/test only |
| org.checkerframework:checker-qual | 3.19.0 | MIT | build/test only |
| org.jsoup:jsoup | 1.22.2 | MIT | build/test only |
| org.nibor.autolink:autolink | 0.6.0 | MIT | build/test only |
| org.scala-sbt:sbinary_2.13 | 0.5.1 | MIT | build/test only |
| org.slf4j:slf4j-api | 1.7.36, 2.0.19, 2.0.9 | MIT | build/test only |
| org.slf4j:slf4j-bom | 2.0.19, 2.0.9 | MIT | build/test only |
| org.slf4j:slf4j-parent | 1.7.36, 2.0.19, 2.0.9 | MIT | build/test only |
| ua.co.k:strftime4j | 1.0.6 | MIT | build/test only |
| dev.zacsweers.kctfork:core | 0.14.0 | MPL-2.0 | build/test only |
| dev.detekt:dev.detekt.gradle.plugin | 2.0.0-alpha.6 | UNKNOWN (no licence entry) | build/test only |
| org.gradle.kotlin.kotlin-dsl:org.gradle.kotlin.kotlin-dsl.gradle.plugin | 6.7.13 | UNKNOWN (no licence entry) | build/test only |
| org.gradle.toolchains:foojay-resolver | 1.0.0 | UNKNOWN (no licence entry) | build/test only |
| org.gradle.toolchains.foojay-resolver-convention:org.gradle.toolchains.foojay-resolver-convention.gradle.plugin | 1.0.0 | UNKNOWN (no licence entry) | build/test only |
| org.jetbrains.kotlin.jvm:org.jetbrains.kotlin.jvm.gradle.plugin | 2.5.0-Beta2 | UNKNOWN (no licence entry) | build/test only |
| org.jetbrains.kotlin.plugin.power-assert:org.jetbrains.kotlin.plugin.power-assert.gradle.plugin | 2.5.0-Beta2 | UNKNOWN (no licence entry) | build/test only |
| org.sonatype.oss:oss-parent | 7 | UNKNOWN (no licence entry) | build/test only |

## 6. Clean-clone build
- Clone: `git clone --no-hardlinks /Users/bartlomiejkozak/IdeaProjects/kettle <tmp>/clone` then `git checkout c47e428cedcef6cdf2bc5621cd627148d661a425` (= origin/main at the time of the run, `Merge pull request #239 from halotukozak-com/test/growth-guards`; it is 116 commits after the sections 1-4 audited commit 94d4bb2b8, and a descendant of the CI-verified commit 195be5be7). Temp dir inside the session scratchpad, deleted at the end.
- Environment: `GRADLE_USER_HOME=<tmp>/gradle-home` (empty), no `-P` flags, no mirror, no local properties; the only environment variable of interest set is `JAVA_HOME` (inherited). Gradle 9.9.2 downloaded by the wrapper. JDK: Homebrew OpenJDK 21.0.11 (the toolchain requirement was met by the installed JDK; the foojay resolver did not download one, `gradle-home/jdks` does not exist).
- Build command: `./gradlew --no-daemon --no-build-cache --no-configuration-cache --console=plain assemble`. Result: `BUILD SUCCESSFUL in 2m 8s`, 33 actionable tasks, 33 executed (nothing cached).
- Dependency resolution for the licence report: `./gradlew --no-daemon --no-build-cache --no-configuration-cache --console=plain --continue :<module>:dependencies` for the 12 Gradle modules (`BUILD SUCCESSFUL in 6m 49s`; 28 graph nodes reported `FAILED` because Maven Central returned HTTP 429, see 5.2) and `:<module>:dependencies --configuration runtimeClasspath` for the 10 published modules (`BUILD SUCCESSFUL in 7s`). `--no-daemon` throughout, no `--stop`.
- Tests: NOT run locally, by owner decision (dashboard `169-02-clean-clone-tests`: build only). Tests are covered by CI: green main CI run 44624177340 (workflow `CI`, event push, head sha 195be5be7bc32434ff35389e66306faad791bc5f, conclusion `success`, completed 2026-11-19T22:35:40Z). That run proves the tests pass on the CI runner, not on a clean local clone; the clone built here is a later commit (c47e428ce), so its tests were not exercised by that exact run. Test counts: not collected (no test run).
- `git status --short` in the clone after the build: empty (no untracked or modified files; build outputs are gitignored), so the build has no untracked-file dependency.
- Failures: none in the build. Observation, not a failure: unauthenticated `curl` and Gradle both hit HTTP 429 from Maven Central during the long dependency-resolution step; a new contributor on a shared IP could see the same (the build does carry a mirror fallback in CI, `MAVEN_MIRROR_URL`).
- Not verified: anything the test tasks resolve at test time (real-library fixture jars downloaded lazily by tests, nested fixture builds); the CI jobs `test-plugin`, `test-kt`, `test-rest`, `test-gradle-plugin`, `showcase` were not reproduced locally.

## 7. Findings (final states)
Decision ids are the dashboard decisions of 2026-11-20. A state is one of fixed (SHA), accepted (decision id), deferred (to the history purge, with the reason) or informational. No row is open.

| id | area | where | kind | state |
|----|------|-------|------|-------|
| F-01 | planning/personal | remote branch `origin/planning` (470 commits) | whole planning tree with local home path and planning content pushed to the remote; will be public | deferred to the history purge (decision `audit-history-findings`, answer purge-later): the branch is removed from the remote as part of the purge, which runs before the repository is made public |
| F-02 | personal | author identity on all commits | personal gmail address in commit metadata (2727 on main) | deferred to the history purge (decision `audit-history-findings`, answer purge-later); the owner confirmed the address by choosing purge-later, so it stays as is (not rewritten) |
| F-03 | planning refs | origin/main history: 1376 subjects with phase/ID style, 76 GSD/.planning mentions | internal process wording in commit messages | deferred to the history purge (decision `audit-history-findings`, answer purge-later): history-only, tree is clean; master history is purged as the last step, with a backup first |
| F-04 | AI attribution | 2014 `Co-Authored-By: Claude` trailers on main | informational, owner decision | accepted (owner, 2026-11-20, `audit-history-findings`): trailers stay |
| F-05 | runners | `docs/contributing/ci.md:5,39,58,64-70`; `ci.yml:24,27,94-96,653-657` | internal runner names (`ubuntu-1..4`), shared-machine/utilisation detail | accepted (decision `audit-tree-findings`, answer accept): left as is |
| F-06 | runners | `.github/workflows/scala-nightly.yml:27,74` | hard-coded `self-hosted`, no variable fallback; fork runs queue forever | accepted (decision `audit-tree-findings`, answer accept): left as is |
| F-07 | runners | `ci.yml`, `external-tools.yml` | default `self-hosted` fallback blocks forks without runners | accepted (decision `audit-tree-findings`, answer accept): left as is |
| F-08 | secrets | gitleaks FP at `.github/scripts/test_scala_legs.py:56` | none (version string) | informational: false positive, no gitleaks CI gate exists, nothing to do |
| F-09 | licence | LGPL-2.1: trove4j 1.0.20200330; jna 5.9.0/5.14.0 (dual with Apache-2.0) | weak copyleft, build/test scope only, not shipped or bundled | accepted (owner, 2026-11-20): build/test scope only, not shipped |
| F-10 | licence | MPL-2.0: dev.zacsweers.kctfork core (6 versions); EPL-2.0: JUnit 5/6 (8 artifacts) | weak copyleft, test scope only, unmodified | accepted (owner, 2026-11-20): test scope only, unmodified |
| F-11 | licence | 7 coordinates without a licence entry (5 Gradle plugin markers, foojay-resolver 1.0.0, oss-parent 7) | unknown by POM; markers/parent carry no code; foojay-resolver upstream Apache-2.0 not verified from POM | accepted (owner, 2026-11-20): no code in markers/parent; foojay-resolver is a build-time plugin |
| F-12 | licence | published jars (`kettle-util`, `kettle-compiler-plugin`, `kettle-consumer` checked) | no `META-INF/LICENSE` or `NOTICE` inside the jars; POM has licence name/URL | fixed: PR #242 merged 2026-11-20, main head b78a5d9f2 (LICENSE and NOTICE in META-INF of every published jar), main run 44694632598 green |
| F-13 | licence | Maven Central HTTP 429 during clean build; 28 test/matrix graph nodes unresolved | transitives of kotlin-build-tools-api 2.4.20, okio 3.18.2, classgraph, auto-service-annotations, kctfork old versions not enumerated; sbt/Mill transitive closure not enumerated | accepted (owner, 2026-11-20): Maven Central 429 is transient; the proxy POM fetch covered those nodes |
| F-14 | clean-clone build | tests not run locally (owner decision), CI run 44624177340 (sha 195be5be7) green; clone built c47e428ce | local clean-clone test result absent | accepted (owner, 2026-11-20): tests are covered by CI run 44624177340 on 195be5be7 |

## 8. Routed to the history purge
Findings that exist only in git history (the tree is clean). Nothing is rewritten in this phase; the purge is the last step before the repository is made public, and a backup is taken first. Locations only, no values.

| id | where in history | what the purge does |
|----|------------------|---------------------|
| F-01 | remote branch `origin/planning` and local `planning`: 470 commits containing the local home path `/Users/...` in plan/research files (e.g. `research/PITFALLS.md`, `phases/203-*/203-0N-PLAN.md`, `phases/26-*/evidence/26-02-fc12-tool-classpath.txt`); false-positive key-pattern text in commits d47f3cacc and e8ab37cfe (`phases/169-*/169-01-PLAN.md`, `phases/196-*/196-01-PLAN.md`, `196-03-PLAN.md`) | the `.planning` branch is removed from the remote; `.planning` stays gitignored in the main tree |
| F-03 | `origin/main`: 1376 subjects with `(NNN)`/`phase N` identifiers, 76 messages mentioning GSD or `.planning` (commit messages, not paths) | master history is purged/rewritten as the last step, with a backup first |
| F-02 (note only) | author `Bartłomiej Kozak <halotukozak@gmail.com>` on 2727 `origin/main` commits (6161 on `--all`) | the address STAYS: the owner confirmed it by choosing purge-later; it is not rewritten |

## 9. Summary and verdict
Audited tree commit 94d4bb2b8 (sections 1-4), build commit c47e428ce (section 6). 14 findings.

Counts per area and state:

| area | findings | fixed | accepted | deferred to purge | informational |
|------|----------|-------|----------|-------------------|---------------|
| planning / personal / process (F-01..F-04) | 4 | 0 | 1 (F-04) | 3 (F-01, F-02, F-03) | 0 |
| runners (F-05..F-07) | 3 | 0 | 3 | 0 | 0 |
| secrets (F-08) | 1 | 0 | 0 | 0 | 1 |
| licences (F-09..F-13) | 5 | 1 (F-12) | 4 | 0 | 0 |
| clean-clone build (F-14) | 1 | 0 | 1 | 0 | 0 |
| total | 14 | 1 | 9 | 3 | 1 |

Open rows: 0. Open questions: none (all answered on the dashboard 2026-11-20).

Verdict: the working tree is ready to be made public. No secrets, no personal paths or e-mail addresses, no copyleft or unknown-licence code reaches a published artifact, the clean-clone build succeeds, and the published jars now carry LICENSE and NOTICE. The repository as a whole is NOT ready to be made public until the history purge is done: `origin/planning` (local paths, planning content) and the process wording in master commit messages are still reachable in history.

Remaining owner actions (making the repository public is out of scope of this phase and stays with the owner), in order:
1. Run the history purge first: back up, remove the `.planning` branch from the remote, purge master history (section 8).
2. Enable private vulnerability reporting in the repository settings.
3. Then change the repository visibility to public.

