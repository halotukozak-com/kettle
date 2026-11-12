# Phase 145 plan 03 gate evidence

## CI measurement run

Branch `measure-145` (throwaway, force-updated once to rebase on master 4bb8f960), head `2b29b48b`, workflow `scala-leg-measure.yml`.
Legs 3.3.9, 3.9.0 (control), 3.10.1, with the Coursier mirror env and tasty-query 1.10.0 on the branch only.

| run | outcome |
|-----|---------|
| 43307782872 (sha c5ddb7c1), attempts 1 and 2 | all legs died in 13 s: `kotest-assertions-core:6.2.7` is 404 on the JetBrains mirror and Maven Central answers 429 to the runner IP; master CI is green only through its Gradle cache. |
| 43310188505 (sha 2b29b48b, Kotest pinned to 6.2.6 on the branch) | 3.10.1 and 3.3.9 jobs: "The self-hosted runner lost communication with the server" after 24 and 10 minutes, no artifacts; the 3.9.0 job stayed queued for 90 minutes. No usable CI data. |

CI verdict for 3.3.9 / 3.9.0 / 3.10.1: NOT MEASURED (infrastructure), see the local evidence below.

## Local evidence (same Gradle tasks CI runs, Kotest 6.2.6 and tasty-query 1.10.0, mirror init script, `--continue`)

| leg | tasks | result |
|-----|-------|--------|
| 3.9.0 | tasty-emitter, compiler-plugin, testkit, runtime, coroutines-runtime `test` | BUILD SUCCESSFUL, 0 failures |
| 3.3.9 | runtime, coroutines-runtime, compiler-plugin, testkit `test` (hidden by the compile failure in 145-01) | BUILD SUCCESSFUL: runtime 35, coroutines-runtime 15, compiler-plugin 982 (985 minus 3 `minScalaVersion=3.4` fixtures), testkit 467 (1 ignored), 0 failures |
| 3.3.9 | tasty-emitter `test` | 0 failures (852 tests, 3 ignored) |
| 3.10.1 | tasty-emitter, compiler-plugin, testkit, runtime, coroutines-runtime `test` | 74 failures: 73 `TastyDumpFixtureFactoryTest` goldens (3.10 drops the `SourceFile` annotation from the ASTs section in 73 of 73) and 1 `stdlibcmp-...-facade-statics-are-b` (a call to `CollectionsKt.sorted` compiles on 3.10) |

Not reproducible locally: `kettle-gradle-plugin:test` (nested Gradle builds resolve from Maven Central, HTTP 429); its 3.3.9 failures in 145-MEASUREMENT.md were only the 8 Mill 429 tests plus the 6 version asserts, all addressed by this plan's edits and the Coursier env.

VERDICT: FAIL (no completed CI run; the local evidence is green on 3.3.9 and 3.9.0 for every module touched, but the gate requires the CI run)
