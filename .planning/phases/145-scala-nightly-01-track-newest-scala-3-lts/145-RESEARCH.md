# Phase 145 Research: SCALA-NIGHTLY-01 (three push legs plus manual nightlies)

Researched 2026-11-10, second revision (user decision 2026-11-10, supersedes the earlier "single newest-LTS leg, no matrix"
text). Only network reads (curl, WebFetch, gh read-only) and source greps were done. No Gradle, sbt or tests were run.
Every claim below is labelled VERIFIED (read from a primary source today) or ASSUMED/PREDICTED (must be measured).

## The user decision being planned

Push/PR legs (all on every push and pull request):

- (a) Scala 3.3 LTS, newest 3.3.x patch. The TASTY emit target 28.3-0 (`TastyVersionTarget.kt`) is Scala 3.3.8's stamp, so this leg is
  the only CI check of the "accepted from 3.3.8 up" promise.
- (b) Scala 3.9 LTS (3.9.0 today).
- (c) Scala 3-next, the pre-release stream of the next minor.

Manual only (`workflow_dispatch`, never scheduled, never on push): 3.3-nightly, 3.9-nightly, 3-nightly (main).

## Verified findings

### What exists on Maven Central (repo1.maven.org, `org/scala-lang/scala3-compiler_3/maven-metadata.xml`, lastUpdated 20261110)

- VERIFIED `<latest>` = `<release>` = `3.10.1`. Stable 3.10.0 and 3.10.1 exist; there is no 3.11.x version and no 3.11 RC.
- VERIFIED newest 3.3.x stable is `3.3.9` (also `3.3.8`, `3.3.9-RC1/2`). Newest 3.9.x stable is `3.9.0`; there is no 3.9.1 yet.
- VERIFIED the Central metadata still lists 1143 `-NIGHTLY` strings, but the newest is `3.8.0-RC1-bin-20250822-658c8bd-NIGHTLY`. Current nightlies are
  NOT on Central; a Gradle build that only declares `mavenCentral()` cannot resolve any current nightly.
- VERIFIED `ch.epfl.scala:tasty-query_3` latest is `1.10.0` (GitHub release v1.10.0, 2026-10-11, notes title "Upgrade to Scala 3.10.0 and support its TASTy").
  The repo pins `tastyQuery = "1.9.0"` ("Upgrade to Scala 3.9.0 and support its TASTy", 2026-08-27).

### Nightly publication (https://repo.scala-lang.org/artifactory/maven-nightlies)

- VERIFIED a plain Maven repository with `org/scala-lang/scala3-compiler_3/maven-metadata.xml` (lastUpdated 20261109052054, 32 KB).
  Version strings look like `<next-patch>-RC1-bin-<yyyymmdd>-<sha7>-NIGHTLY`:
  `3.3.10-RC1-bin-20261108-145fbe5-NIGHTLY` (59 entries on the 3.3 line), `3.9.1-RC1-bin-20261109-19119ba-NIGHTLY` (the lts-3.9 stream, newest-patch-to-be 3.9.1),
  `3.10.2-RC1-bin-20261109-9567d89-NIGHTLY` (the highest line; 125 entries on 3.10.x).
- VERIFIED `<latest>`/`<release>` there currently equal the 3.10.2 entry, but the file interleaves several lines. Do NOT use `<latest>` to pick a
  per-line nightly: filter by the leading `major.minor.` prefix and sort by the `bin-<yyyymmdd>` date (tie-break on file order). Document order is not sorted across lines.
- VERIFIED HTTP 200 for the `.pom` of `scala3-compiler_3` and `scala3-library_3` at `3.3.10-RC1-bin-20261108-145fbe5-NIGHTLY`. Transitive artifacts of a nightly
  (`scala3-library_3`, `scala3-interfaces`, `tasty-core_3`, and for 3.8+ `scala-library`) carry the same NIGHTLY version and live in this repo; 2.13 `scala-library`
  and third-party artifacts stay on Central.
- ASSUMED (not fetched) that main's nightlies are the highest-numbered line in this repository (today `3.10.2-RC1`). "3-nightly (main)" is therefore defined as: the highest
  numeric `major.minor.patch` base among nightly entries, newest date within it. When main moves to 3.11 the rule follows automatically.

### Resolvable version strings for Gradle

- Central versions (floor 3.3.x, LTS 3.9.0, next) need no extra repository.
- A nightly needs the extra repository. Today `settings.gradle.kts` declares `dependencyResolutionManagement { repositories { mavenCentral() } }` only. Nested fixture builds
  (`KettleConsumerSampleProject`, ScalaOracle sample projects in kettle-gradle-plugin/kettle-testkit sources) write their own project-level `repositories { mavenCentral() }`, which
  Gradle prefers over the settings repositories (the source comment in `KettleConsumerSampleProject.kt` records this). So nested GradleRunner builds will not resolve a nightly
  even if the outer build does. PREDICTED effect: nightly manual runs show infrastructure failures in those fixtures; record and classify them, do not fix them in this phase.
- VERIFIED `RepositoryContentDescriptor.includeVersionByRegex(group, moduleName, versionRegex)` exists in Gradle's API (signature only; semantics ASSUMED from Gradle docs). Plan:
  add the nightly repository in `settings.gradle.kts` only when `-PkettleScalaNightlyRepo=true` is passed, with a content filter that sends only `org.scala-lang` modules whose
  version ends in `-NIGHTLY` to it. Default builds stay byte-identical (no third-party repository, no new supply-chain surface).
- `-PscalaTestVersion` is read by `kettle-testkit`, `kettle-tasty-emitter`, `kettle-gradle-plugin`, `kettle-runtime` and `kettle-coroutines-runtime` build scripts (VERIFIED by grep) and is
  baked into `kettle.scalaOracle.version`. `kettle-runtime` and `kettle-coroutines-runtime` also compile their own Scala sources with that version (Gradle `scala {}` plugin), so a non-default
  leg compiles those modules too; a 3.3 syntax problem there would show as a failed compile task, not a failed test (measurement must record failed tasks, not only failed tests).
  The `scalaOracle` configuration itself needs no change beyond the repository.

### scala-cli aliases (showcase and manual use)

- VERIFIED from scala-cli's `docs/commands/compile.md` (main): `3.nightly`, `3.{subbinary}.nightly` (e.g. `3.0.nightly`) and a full nightly version string are accepted; scala-cli adds the nightly
  repository itself, no `--repo` needed.
- VERIFIED from scala-cli `ScalaVersionUtil.scala` (main): aliases `nightly`/`3.nightly`, `lts.nightly`/`3.lts.nightly`, `3.lts`/`lts`, `rc`/`3.rc`, `lts.rc`/`3.lts.rc`, plus versioned LTS tags `3.3.lts`, `3.3.lts.rc`,
  `3.3.lts.nightly` for prefixes in scala-cli's `scala3LtsPrefixes`. There is NO `3.next` alias in that file. The repo's own docs/version-configuration.md already states `3.LTS`/`3.NEXT` are not coordinates;
  that remains true: CI resolves a concrete version string itself and passes it to both Gradle and `scala-cli --scala`.
- `scala-cli-setup@main` installs whichever scala-cli is current; alias behaviour above is not pinned. The plan avoids aliases and always passes concrete versions.

### Resolving "newest next / nightly" at run time (design, to be built in 145-02)

- 3-next rule (user wording: "pre-release stream of the next minor"): the highest version published on Maven Central with `major.minor` strictly greater than the LTS leg's `major.minor`, excluding
  `-NIGHTLY`, ordering `X.Y.Z-RCn` below `X.Y.Z` and below `X.Y.(Z+1)-RC1`. Today that is the STABLE `3.10.1` because the next minor (3.11) has no RC yet; it will turn into `3.11.0-RC1`, `3.11.0-RC2`,
  ... automatically when those ship. If nothing above the LTS minor exists the leg is omitted with a log line (never a failed run).
  Open question for the user: whether `next` should instead mean "RC-only, nothing stable". The planned rule is a superset (follows the pre-release stream when one exists, otherwise the newest Next release).
- Implemented as `.github/scripts/scala_legs.py` (python3, stdlib only, `python3 -I`) reading `gradle.properties` so there is no version literal in YAML. GNU `sort -V` is not used because it orders `X.Y.Z-RC1` after `X.Y.Z`.

### tasty-query / tasty-core on the new legs

- 3.3: VERIFIED by source comment (`StdlibSymbols.kt`, written when the project still had a 3.3.8 leg) that on 3.3 the stdlib is split between `scala3-library_3` (TASTY) and `scala-library` 2.13 (classfiles, no TASTY) and that
  `StdlibSymbols.open` therefore needs the whole oracle classpath. `tastyQuery` was 1.8.x or earlier when that was measured. ASSUMED that `StdlibSymbolsTest` still passes with 1.9.0 on 3.3.9 (not re-measured).
  `ScalaOracle.classpathEntries` already passes the whole oracle classpath. The test `a truncated classpath resolves Any but not Product` should still hold (Product lives in the 2.13 jar), also unmeasured.
- Next/3.10.x: PREDICTED failure with `tastyQuery 1.9.0`: Phase 35-02 measured exactly this pattern (tasty-query 1.8.0 rejected 3.9.0's TASTY 28.9 with `TastyFormatException` in `StdlibSymbolsTest`). 3.10.x stamps a newer TASTY minor than 28.9
  (value not fetched; ASSUMED 28.10), tasty-query 1.10.0 exists for it. Whether bumping `tastyQuery` to 1.10.0 is a hard requirement for a non-blocking leg is decided from measurement (145-01). 1.10.0 must still read 3.3/3.9 TASTY
  (ASSUMED backward compatible; verified only by the measurement re-run).
- Nightlies: tasty-query typically lags a nightly's TASTY minor; expect `TastyFormatException` on `3-nightly` (main) until tasty-query catches up. Manual leg, so recorded, not gated.
- `tastyCore` (production pin 3.8.4) is independent of the oracle and unaffected by all legs.

### Version-conditional assertions (kettle-testkit `ScalaVersions`)

- VERIFIED `ScalaVersions.parse` reads only the leading `major.minor` (regex `^(\d+)\.(\d+)`), so `3.3.9`, `3.10.1` and `3.3.10-RC1-bin-20261108-145fbe5-NIGHTLY` parse correctly, numerically (3.10 is above 3.4). `ScalaVersionsTest` already covers numeric ordering.
- VERIFIED users of `ScalaVersions.atLeast`: `RepeatedParamShapeAcceptanceTest` (picks `xs*` vs `xs: _*` splice syntax at 3.4), `ExtensionShapeAcceptanceTest`, `ExtensionGroundTruthTest`, `VarargFixtureTest`,
  `ExtensionAmbiguityAcceptanceTest` and `ArrowExtensionFunctionAcceptanceTest` (compiler-plugin). On 3.3 the SIP-54 multi-source extension assertions (3 in `ExtensionAmbiguityAcceptanceTest`) are skipped by design (documented in docs/version-configuration.md).
  These behave correctly on 3.3 by construction; they are not failures.
- VERIFIED (grep, not run) HARDCODED single-version checks that fail by construction on every leg except 3.9.0 (they were written for a "single matrix leg" world):
  `kettle-tasty-emitter/.../Scala3ShapeGroundTruthTest.kt:98`, `TastyGroundTruthTest.kt:49,58,98`, `TastyHeaderVersionTest.kt:78-79` (also asserts scalac stamps minor 9),
  `stdlib/StdlibSymbolsTest.kt:93`; `kettle-testkit/.../ConsumerJarOracleSmokeTest.kt:70`, `ScalaOracleSmokeTest.kt:15`, `consumer/ConsumerJarProofTest.kt:246,301,315` (the last three also assert 3.9-specific
  compile-time behaviour of a bare `.tasty`; their own messages record that 3.3.8 behaved differently, so they are expected to have REAL per-line divergences, not only a stale version string).
  Hardcoded `3.3.8` strings in `kettle-gradle-plugin` and `kettle-consumer-support` tests are string fixtures for cache-key tests, unrelated to the oracle.
- The lint job's "no version literal outside gradle.properties" grep covers only settings/build scripts, `libs.versions.toml`, `ci.yml` and `kettle-*/build.gradle.kts`; test sources are not covered, so changing these asserts does not conflict with it.

### GitHub Actions facts

- VERIFIED (GitHub docs, contexts availability table) `jobs.<job_id>.continue-on-error` may use `github, needs, strategy, vars, matrix, inputs`. So `continue-on-error: ${{ contains(fromJson(needs.matrix.outputs.nonblocking-versions), matrix.scala3-version) }}` is valid.
- ASSUMED (to observe in the first run): how a failed continue-on-error matrix job is displayed in the checks list (red job, green workflow).
- ASSUMED: `workflow_dispatch` can only be started for a workflow file that exists on the default branch; the throwaway measurement workflow therefore triggers on `push` to a dedicated branch instead.

## Design decisions (all overrulable; flagged as open questions in the plan summary)

1. gradle.properties shape (single source of truth, readable from settings and project scope):
   - `kettleScalaPushLegs=3.3.9,3.9.0,next` (new): ordered push legs. Tokens are concrete stable `3.N.P` versions or the literal `next`.
   - `kettleScalaNonBlockingLegs=next` (new): legs allowed to fail without failing the run. The user can overrule the 3-next recommendation by emptying this key.
   - `kettleScalaLtsVersion` and `kettleScalaLatestVersion` stay (both 3.9.0): LTS leg and the default for local builds.
   - Well-formedness guard (validated by the `matrix` job through `scala_legs.py validate`, run in CI on every push): list non-empty, no blanks or duplicates, tokens match the grammar, at most one `next`,
     the FIRST token starts with `3.3.` (the TASTY floor leg is required and must be blocking), the LTS and Latest values are legs, LTS/floor are not in the non-blocking set, non-blocking tokens are legs.
2. Which jobs multiply by the Scala legs: only `test-default`, `showcase` and `collect-reports`. `lint`, `build` and all six `test-kt` legs run on the LTS leg only (`primary-versions` output).
3. Showcase per leg: runs on all push legs. It is the only real-consumer scalac check of Kettle-emitted TASTY (scala-cli resolves its own scalac), so on the floor leg it is the end-to-end evidence for the "accepted from 3.3.8 up" promise, and it is cheap
   (one publish plus one `scala-cli run`). A leg where the showcase fails for a measured Scala-line reason (for example 3.3 syntax in `Main.scala`) is recorded in the ledger and the job is limited to the legs measured green; no silent skip.
4. Exclusions: a ledger `scala-line-exclusions/scala-3.3.txt` (same line format as `kettle-compiler-plugin/kotlin-line-exclusions/ktNN.txt`: entry, category, mandatory reason) consumed by the build, ONLY for failures measured on the floor leg.
   The non-blocking `next` leg gets no ledger: its residual failures stay red and visible, are classified in 145-MEASUREMENT.md, and never silently hidden.
5. 3-next on push: RECOMMENDED non-blocking (`continue-on-error`). Evidence it is not stable: it floats by definition (Central's newest release above the LTS changes without any Kettle commit), the TASTY reader gap is predicted today (tasty-query 1.9.0 vs 3.10.x), and
   the stream will cross a minor boundary (3.11 RCs) while tasty-query lags. Promotion to blocking is one property edit once it has been green across a few releases.
6. Manual nightlies: a separate workflow `.github/workflows/scala-nightly.yml` with `on: workflow_dispatch` only (input `line`: `3.3-nightly`, `3.9-nightly`, `3-nightly`, `all`), `permissions: contents: read`, no `schedule`, no `push`, no `pull_request`. It resolves the version with
   `scala_legs.py resolve nightly-3.3|nightly-3.9|nightly-main`, runs `./gradlew test --continue -PscalaTestVersion=<v> -PkettleScalaNightlyRepo=true` and uploads a failing-test summary. Not wired into any claim in README/COMPATIBILITY.
7. Reports artifact: `test-reports-scala-<ver>` keeps its name for 3.9.0 (the Phase 139/140 gate scripts read `test-reports-scala-3.9.0`); the other legs produce `test-reports-scala-3.3.9` and `test-reports-scala-<next version>`.

## Ordering

Phase 145 edits `.github/workflows/ci.yml`: run it after 147-02 has been VERIFIED in CI (see 147-RESEARCH.md ordering). 147-03 (timings of the single-leg layout, `docs/CI.md`) should finish its measurement before 145-04 lands,
otherwise its baseline is three legs. 145-01 and 145-03 touch no workflow that runs on master; 145-04 and 145-05 do.

## Open questions

- Should `next` be allowed to resolve to a stable Next release (3.10.1 today) or must it be an RC/pre-release only? Planned: newest Central release above the LTS minor (stable allowed).
- Pin the floor leg to a concrete patch (`3.3.9`, chosen; bumped by hand with a runbook) or resolve "newest 3.3.x" at run time like `next`? Pinned is reproducible and matches the "one source of truth" rule; run-time resolution would add one more floating leg.
- Three writer caches per run (`test-default` on master per leg) versus the 10 GB repo cache limit: measured in the first 145-04 CI run, adjust `cache-read-only` if it evicts.
- tastyQuery bump to 1.10.0 is a production dependency change (rationale comment in `libs.versions.toml` requires a measured reason): decided in 145-03 from 145-01's data.
