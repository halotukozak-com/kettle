# Phase 151: CI confirmation of the CI-PENDING items (2026-11-12)

CI run: GitHub Actions 43284635595, head `9e0b9cdc`, all 14 jobs `success` (build, lint, test-rest, test-plugin, test-kt19..24,
test-gradle-plugin, showcase, collect-reports). `PluginDeriveFixtureFactoryTest` runs on every Kotlin line (kt19..kt24), so every
`unsup151-*` fixture folder below passed on all six pinned compilers (RULES section 5).

## Resolved: fixture-level CI-confirm (pinned compilers)

| Plan | Fixture folders on master | CI-PENDING items closed |
|------|---------------------------|-------------------------|
| 151-29 | 12 (`unsup151-29-*`) | six SPIKE-B shape measurements; full pluginDeriveFixtures + emitter/mapper suites |
| 151-30 | 3 | SPIKE-B 1.1 descriptors; full suites |
| 151-32 | 7 | fixture/unit side |
| 151-49 | 7 | six positive fixtures and the new control |
| 151-51 | 9 | pinned-compiler confirmation of `unsup151-51-*` |
| 151-52 | 4 | CI-confirm line (plan 23 must still retain NESTED_TYPE_REFERENCE and cite 151-52-MEASUREMENTS.md) |
| 151-53 | 10 | nested-object hosting fixtures |
| 151-56 | 8 | the 8 new folders, cells 6 and 7 |

One fix was needed to get there: `Scala3ClassDef` rejected a nested class in the empty package (commit `fafda05a`), and the
intersection-bound pins were refreshed to plan 33's `scalaErasure`.

## NOT confirmed: real-library re-runs and census movements

These were predictions or local-only measurements and no CI job proves them:

- Plan 30: sqldelight-runtime `QueryResult.Value<T>` and arrow `NonEmptyList` library re-run.
- Plan 32: http4k-core class-level f-bound (2 to 0) and ktor-server-core (1 to 0) re-runs.
- Plans 49, 51, 53: `mapperUnsupported` movement for kotest 6 / arrow-fx / exposed-core (predictions only).
- Plan 56: the real two-facade `@JvmField` run.

Reason: the real-library tests for arrow, sqldelight and http4k in `kettle-testkit` are `@Disabled` since 2026-11-12
(backlog 999.3), the census numbers were never re-measured on CI, and the sbt/Mill/scala-cli spike classes are `@Disabled`
(backlog 999.4). Closing these needs backlog 999.3 first.
