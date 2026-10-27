---
phase: 23-gradle-artifact-transform-delivery-caching
plan: 05
subsystem: infra
tags: [gradle-plugin, artifact-transform, delivery, caching, phase-close, both-legs]

# Dependency graph
requires:
  - phase: 23-gradle-artifact-transform-delivery-caching
    provides: "23-01..23-04 — the KettleConsumerGradlePlugin + KettleDerivedJarTransform, the
      KettleConsumerSampleProject fixture, ConsumerTransformAcceptanceTest / CachingTest /
      SubstitutionControlTest / VerificationTest, and checkConsumerPurity"
provides:
  - "23-GATE-EVIDENCE.md — one section per ROADMAP Phase-23 success criterion with quoted, per-leg
    measured evidence, plus a boundary section (no pre-blessed pickler-boundary exception this phase)"
  - "DELIVER-01, DELIVER-02, DELIVER-03 flipped to Validated in REQUIREMENTS.md (checkbox + prose +
    traceability row) — the ONLY requirement tick of Phase 23"
  - "Phase 23 closed in ROADMAP.md (bullet + all 5 plan checkboxes + Progress row 5/5 Complete) and
    STATE.md (frontmatter + Current Position + Phase 23 close section)"
affects: [24]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Phase-close mechanics mirror 22-07 exactly: both-legs full gate strictly sequential, gate
      evidence doc, hand-verified bookkeeping (no gsd-tools state subcommand for the edits), then
      `gsd-tools phase complete` run last with an immediate git-diff + hand-revert of its known
      STATE.md/ROADMAP.md corruption."

key-files:
  created:
    - .planning/phases/23-gradle-artifact-transform-delivery-caching/23-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "The plan's Task 1 was largely executed via two backgrounded gate runs (a prior executor turn
    that ended mid-wait); this closing pass verified both legs' `BUILD SUCCESSFUL` from the on-disk
    gate logs, confirmed all three purity tasks executed green in-gate, read the on-disk test XML
    (1415 / 0 / 0), and completed Tasks 2-3 (gate evidence + ticks + bookkeeping) directly."
  - "Boundary proof: `git diff --stat 213833d^..HEAD -- kettle-{model,mapper,tasty-emitter}/src/main`
    is completely empty. NO pre-blessed exception this phase (contrast Phases 20/21/22). All new
    production code is `kettle-gradle-plugin/src/main/.../{KettleConsumerGradlePlugin,consumer/KettleDerivedJarTransform}.kt`
    + three `build.gradle.kts` edits (root `publishableModules`, `kettle-gradle-plugin` gradlePlugin
    entry + publish tasks, `kettle-consumer` `checkConsumerPurity`). `kettle-consumer/src/main`
    byte-unchanged."
  - "Coverage recomputed by counting: Phase 22 left 16 Validated / 6 Pending; Phase 23 moves exactly
    3 (DELIVER-01/02/03) — 19 Validated / 3 Pending (CPARITY-06, CVALID-01/02, all Phase 24), sum 22."

patterns-established: []

requirements-completed: [DELIVER-01, DELIVER-02, DELIVER-03]

# Metrics
duration: ~3h wall (two backgrounded ~7min gate legs + a backgrounded rerun guard + doc work)
completed: 2026-09-06
---

# Phase 23 Close — Summary

## Both-legs phase gate (verbatim)

| Leg | Result |
|---|---|
| `./gradlew build --continue -PscalaTestVersion=3.3.8` | `BUILD SUCCESSFUL in 6m 41s` — 81 actionable tasks: 29 executed, 4 from cache, 48 up-to-date |
| `./gradlew build --continue -PscalaTestVersion=3.8.4` | `BUILD SUCCESSFUL in 6m 58s` — 81 actionable tasks: 26 executed, 3 from cache, 52 up-to-date |

Run strictly sequentially (3.3.8 to completion, then 3.8.4). On-disk aggregate test XML after the run:
**1415 tests, 0 failures, 0 errors, 0 skipped** (Phase 22 closed at 1407; +8 = the new
`ConsumerTransform*` test methods).

Purity gates green on both legs, executed in-gate: `:kettle-metadata-frontend:checkFrontendPurity`,
`:kettle-model:checkModelPurity`, `:kettle-consumer:checkConsumerPurity`.

Pre-existing library-author-path tests unregressed on both legs (`ScalaConsumerDependencyTest`,
`KettleGradlePluginFunctionalTest`, `KettleGradlePluginTest`) — the new `gradlePlugin` entry + extended
`kettleTestRepoPublishTasks` in `kettle-gradle-plugin/build.gradle.kts` did not regress the
library-author plugin. A dedicated `--rerun` regression guard over all 5 new + 2 pre-existing test
classes was also run on 3.3.8.

## The three ticks + pre-tick proof

- **Pre-tick proof:** `git log --oneline 213833d^..HEAD -- .planning/REQUIREMENTS.md` was empty before
  this plan; `23-0{1,2,3,4}-PLAN.md` all carry `requirements: []`. DELIVER-01/02/03 flipped here, once.
- **DELIVER-01** — Validated (both legs). `ConsumerTransformAcceptanceTest`: real Scala 3 Gradle
  consumer, one plugin + normal `implementation(...)`, `:compileScala` `SUCCESS` + real JVM execution
  to `8` against the transform-derived `runtimeClasspath` jar; `BUILD SUCCESSFUL` 3.3.8 `43s` / 3.8.4
  `24s`. Artifact transform, not a scalac plugin.
- **DELIVER-02** — Validated (both legs). `ConsumerTransformCachingTest` (4 methods, isolated Gradle
  user home): second build marker `0` / `UP_TO_DATE`; unrelated-touch marker `0`; dependency
  content-hash bump marker `>= 1`; `scalaVersion` `@Input` bump marker `>= 1` on both. Transform-cache
  invalidation granularity (not Zinc per-file).
- **DELIVER-03** — Validated (both legs). `checkConsumerPurity` — new `kettle-consumer` task, denylist
  keyed on measured-real Gradle 9.6.1 API jar names, `BUILD SUCCESSFUL`, zero `org.gradle` on any
  classpath. `grep -rn "org.gradle" kettle-consumer/src/main/` → none.

## No pickler-boundary exception this phase

`git diff --stat 213833d^..HEAD -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*'
'kettle-tasty-emitter/src/main/*'` → **completely empty**. `kettle-consumer/src/main` also
byte-unchanged (only its `build.gradle.kts` gained `checkConsumerPurity`). Unlike Phases 20, 21, and
22 — each of which had exactly one pre-blessed exception — Phase 23 touched zero frozen-module
production code. All new code: `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/` +
`build.gradle.kts` edits.

## Carried-forward hazards for Phase 24 (confirmed untouched again)

1. **EXTRACT-02's `PermittedSubclasses` partial** — captured but unconsumed; no Phase-23 sealed
   fixture.
2. **`MetadataTypeMapper.classifierRef`'s nested-class-name (dot-vs-`$`) gap** — still unexercised;
   Phase 23 reused only top-level `dataEnumSealed` fixture shapes.
3. The `MetadataClassExtractor`/`MetadataTypeMapperImpl` double-diagnostic redundancy (21-05) — untouched.

## Bookkeeping

REQUIREMENTS.md / ROADMAP.md / STATE.md hand-edited (no `gsd-tools` state subcommand). `gsd-tools
phase complete "23"` run last; its output diffed immediately and any STATE.md/ROADMAP.md corruption
hand-reverted before the final commit (per the pattern every v1.2 phase close has hit).

## Deviations

The 23-05 executor agent ended two turns mid-wait on backgrounded gate/guard runs without committing;
this closing pass finished Tasks 1-3 directly from the completed background-run logs and the on-disk
test XML. No behavioural deviation — the gate ran exactly as the plan specified (both legs, strictly
sequential, full `build --continue`).
