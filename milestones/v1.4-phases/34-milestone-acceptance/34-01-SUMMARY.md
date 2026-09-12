---
phase: 34-milestone-acceptance
plan: 01
subsystem: examples/consumer-showcase (sbt example project) + Wave-0 spike
tags: [http4k, routing-dsl, A1-family, build-sbt, real-jar-derivation]
dependency-graph:
  requires: []
  provides:
    - "34-ROUTING-SPIKE.md's VERDICT: RED (org.http4k.routing.{bind,routes} unusable) -- 34-02's EventApi implementation shape"
    - "build.sbt with the three real Phase-34 library coordinates wired in and proven to derive cleanly"
  affects:
    - "examples/consumer-showcase/src/main/scala/Main.scala (written in 34-02) -- must use a hand-rolled Request/Response/Method dispatcher, not org.http4k.routing"
tech-stack:
  added:
    - "org.http4k:http4k-core:6.58.0.0 (build.sbt, not yet referenced by Main.scala)"
    - "org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0 (build.sbt, not yet referenced by Main.scala)"
    - "com.squareup.okhttp3:okhttp-jvm:5.5.0 (build.sbt, not yet referenced by Main.scala)"
  patterns:
    - "Wave-0 throwaway compile-only spike (create, run, record verdict, delete) before committing to an architectural shape -- this project's 'ground-truth before implementation' convention, applied here for the first time to an example project rather than an engine module"
key-files:
  created:
    - ".planning/phases/34-milestone-acceptance/34-ROUTING-SPIKE.md"
    - ".planning/phases/34-milestone-acceptance/evidence/34-01-run-sh-baseline.txt"
  modified:
    - "examples/consumer-showcase/build.sbt"
decisions:
  - "http4k's bind/routes routing DSL hits the same A1/APPLIEDtpt-162 tag-confusion family as Wildcard/Handshake/MediaType (real scala.MatchError: 162 reading org/http4k/routing/RoutingHttpHandler.tasty) -- 34-02's EventApi must use a hand-rolled Request/Response/Method dispatcher instead, mirroring the existing v1.3 JDK segments-match structure."
metrics:
  duration: "~25 minutes"
  completed: 2026-09-10
---

# Phase 34 Plan 01: Wave-0 Routing Spike + build.sbt Dependency Wiring Summary

Measured (not assumed) that http4k's `bind`/`routes` DSL crashes real dotc with the same A1/`APPLIEDtpt`-162
family as `Wildcard`/`Handshake`/`MediaType`, recorded a VERDICT: RED in `34-ROUTING-SPIKE.md`, then wired the
three real Phase-34 library coordinates into `build.sbt` and proved via a full `./run.sh` that Kettle's sbt
classpath substitution derives all three cleanly before any `Main.scala` code references them.

## What Was Built

**Task 1 — Wave-0 routing-DSL spike.** Created a throwaway Kotlin JUnit test
(`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/scratch/RoutingDslSpike.kt`) that drove the real
production `dev.kettle.consumer.DerivedJarAssembler` over the real, unmodified
`org.http4k:http4k-core:6.58.0.0` jar (via the already-configured `http4kProbe`), then compiled
34-RESEARCH.md's exact Pitfall-2 snippet (`routes("/health" bind Method.GET to { ... })`) against the derived
jar via `ConsumerJarOracle.compileAgainst`. Ran it with `./gradlew :kettle-testkit:test --tests
"dev.kettle.testkit.consumer.scratch.RoutingDslSpike" --rerun-tasks -i`. The captured compiler output showed
the decisive failure: `import org.http4k.routing.{bind, routes}` itself fails because dotc cannot read
`org/http4k/routing/RoutingHttpHandler.tasty` — `dotty.tools.dotc.core.UnpicklingError`, root-caused by
`scala.MatchError: 162 (of class java.lang.Integer)`, the exact literal signature already measured for
`Wildcard` (31-02), `Handshake` (30-02), and `MediaType` (32-02). Wrote `34-ROUTING-SPIKE.md` with the exact
compiled source, the verbatim captured output, an analysis distinguishing the decisive import-resolution
failure from its three cascading "not found" consequences, and:

```
VERDICT: RED -- org.http4k.routing.RoutingHttpHandler hits the same A1/APPLIEDtpt-162 family as
Wildcard/Handshake/MediaType; EventApi (34-02) falls back to a hand-rolled Request/Response/Method
dispatcher (no functional loss, mirrors the existing JDK segments-match structure).
```

Deleted the throwaway probe file immediately after (`rm` + `rmdir`) and confirmed `git status --porcelain
kettle-testkit/` was empty — no scratch test survives in the committed tree.

**Task 2 — build.sbt wiring + baseline proof.** Replaced the comment-only `// NOT here: ...` block in
`examples/consumer-showcase/build.sbt`'s `libraryDependencies` with the three real, exact coordinates from
34-RESEARCH.md's Standard Stack table (`org.http4k:http4k-core:6.58.0.0`,
`org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0`, `com.squareup.okhttp3:okhttp-jvm:5.5.0`) plus an updated
comment citing the four fixing phases (30-33). `scalaVersion`, `name`, `version`, `Compile / run / fork`, and
`Compile / mainClass` are byte-unchanged (confirmed via `git diff`). Ran the full three-step
`./run.sh` (publish Kettle modules → publish kettle-sbt-plugin → `sbt run`) with `Main.scala` STILL the
pre-existing v1.3 JDK-based implementation, unchanged. The run succeeded end-to-end: all three new
dependencies (plus their transitives, including `okio-jvm`) resolved and were auto-derived by
`KettleClasspathOverride`, `sbt compile`/`run` succeeded, and the old JDK-based `Main.scala` executed
correctly, ending with the expected `Done -- Arrow above is a real, unmodified jar ...` line. Captured the
full transcript to `.planning/phases/34-milestone-acceptance/evidence/34-01-run-sh-baseline.txt` (535 lines,
no `BUILD FAILED`).

## Routing-Spike Verdict (headline result)

**RED.** `org.http4k.routing.{bind, routes}` cannot be used. Real, measured evidence:

```
-- Error: .../RoutingSpike.scala:4:7
import org.http4k.routing.{bind, routes}
       ^
Could not read definition method bind in .../http4k-core-derived.jar(org/http4k/routing/Bind$package.tasty). Caused by the following exception:
dotty.tools.dotc.core.UnpicklingError: Could not read definition class RoutingHttpHandler in .../http4k-core-derived.jar(org/http4k/routing/RoutingHttpHandler.tasty). Caused by the following exception:
scala.MatchError: 162 (of class java.lang.Integer)
```

This confirms 34-RESEARCH.md's Open Question 1 / Pitfall 2: `RoutingHttpHandler`'s class-parent shape
(`extends RoutingHandler<Response, Filter, RoutingHttpHandler>`) is a fourth, independent emission site for
the pre-existing A1/`APPLIEDtpt` tag-confusion family in `kettle-tasty-emitter`'s pickler — not a new
(sixth) v1.4 gap, and out of this frozen phase's scope to fix (`src/main` work, routed to v1.5 alongside
`Wildcard`/`Handshake`/`MediaType` in `.planning/research/post-v1.4-candidates.md` Thread 1 /
`unsupported-construct-triage.md`'s bucket-A). **34-02's `EventApi` must dispatch over bare
`org.http4k.core.{Request, Response, Method, Status}` via manual path/method pattern matching**, mirroring
the existing v1.3 JDK `segments match { ... }` structure — this is the concrete, cited architectural
constraint 34-02 now proceeds with.

## Deviations from Plan

None — plan executed exactly as written. Both tasks' `<action>` steps, `<verify>` commands, and
`<acceptance_criteria>` were followed verbatim; no Rule 1-4 deviation was triggered.

## Self-Check

- `.planning/phases/34-milestone-acceptance/34-ROUTING-SPIKE.md` — FOUND, contains `VERDICT: RED`
- `.planning/phases/34-milestone-acceptance/evidence/34-01-run-sh-baseline.txt` — FOUND, 535 lines, contains
  `Done -- Arrow above is a real`, no `BUILD FAILED`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/scratch/RoutingDslSpike.kt` — CONFIRMED ABSENT
  (deleted per plan constraint)
- `examples/consumer-showcase/build.sbt` — contains all three exact coordinate lines; `scalaVersion`/`name`/
  `version`/`Compile / run / fork`/`Compile / mainClass` byte-unchanged per `git diff`
- Commit `9a7fb29` (Task 1, `34-ROUTING-SPIKE.md`) — FOUND in `git log`
- Commit `b2f02ed` (Task 2, `build.sbt` + evidence file) — FOUND in `git log`

## Self-Check: PASSED

## Requirements Note

Per this plan's frontmatter (`requirements: []`, `contributes_to: [EXAMPLE-01]`) and this project's confirmed
multi-plan-requirements bookkeeping discipline, EXAMPLE-01 is **NOT** ticked in `REQUIREMENTS.md` by this
plan. Only Phase 34's closing plan (34-05) may tick it.
