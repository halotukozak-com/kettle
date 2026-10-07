# Phase 71 — Deferred Items

Out-of-scope findings surfaced during this phase's own work, logged here rather than fixed (per this
project's own scope-boundary discipline: only issues directly caused by a phase's own changes get fixed in
that phase).

1. **`SbtPluginSubstitutionTest > a bare addSbtPlugin consumer gets the derived jar on BOTH Compile and
   Runtime, compiles TASTY-only Scala 3, and runs on a real JVM` fails on the `lts` leg of the blanket gate
   — a nested real `sbt` invocation cannot resolve `org.scala-lang:scala3-sbt-bridge:3.9.0`.**
   - **Symptom:** `java.lang.IllegalStateException: sbt export Compile / fullClasspath failed (exit=1,
     timedOut=false)` ... `[error] Missing org.scala-lang:scala3-sbt-bridge:3.9.0:compile`.
   - **Observed:** plan 71-06's (CLOSING) own both-legs blanket gate run, `lts` leg only — NOT reproduced on
     the `latest` leg, run concurrently, resolving the exact same artifact version (`3.9.0` — both
     `kettleScalaLtsVersion` and `kettleScalaLatestVersion` are currently pinned to the same value).
   - **Classification:** external (repository/artifact-resolution availability inside the nested real `sbt`
     invocation's own isolated `sbt.boot.directory`/`sbt.ivy.home`, under the gate's doubled concurrent
     two-leg load). `grep -ci 429` on both leg logs returned `0`, so this is not the literal HTTP-429 case
     `scripts/blanket-gate.sh`'s own header names, but the same general category of hazard (a nested
     build-tool invocation hitting a transient resolution problem under load).
   - **Confirmed out of Phase 71's scope:** `kettle-gradle-plugin`/`kettle-sbt-plugin` are untouched by any
     Phase 71 commit — confirmed via `evidence/71-06-gate-and-scope.txt`'s own `SCOPE-MAIN-SRC-FILES: 9`
     frozen-boundary proof (zero entries under either directory).
   - **Status:** Open, unassigned to any phase. Not a KMP-04/KMP-05 blocker. Not previously logged in Phase
     70's own `deferred-items.md` (a new observation this run).
   - Full reproduction detail: `evidence/71-06-gate-and-scope.txt`'s `## Failure triage` item 2.

2. **`:kettle-runtime:compileTestScala` and `DataObjectFixtureTest`/`RequestBodyFixtureTest` (the three
   failures Phase 70's own `deferred-items.md` already logs) recurred, byte-identically, during this phase's
   own gate run.** Re-confirmed, not re-investigated: symptom unchanged on both legs (item 1) and via a
   direct supplemental `:kettle-testkit:test` run (items 2/3, since the gate's own scheduler never reached
   `kettle-testkit` on either leg this run — see finding 3 below). See
   `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/deferred-items.md` for full detail; not
   duplicated here.

3. **The gate's own `check --rerun-tasks` (no `--continue`) lets one pre-existing compile failure
   (`kettle-runtime:compileTestScala`) blank out JUnit XML coverage for two entirely unrelated modules
   (`kettle-compiler-plugin`, `kettle-testkit`) on BOTH legs.** Gradle's default scheduler, once it detects a
   task failure, stops dispatching new work but lets already-running tasks finish — in this run, neither
   module's test task had been dispatched yet when the failure landed. This is a gate-tooling/task-ordering
   limitation exposed by finding 2's pre-existing defect, not a Phase 71 regression. Worked around this run
   via direct supplemental `./gradlew :kettle-compiler-plugin:test` / `:kettle-testkit:test` invocations on
   the same commit (full detail in `evidence/71-06-gate-and-scope.txt`).
   - **Status:** Open, unassigned to any phase. Worth a future phase considering whether the gate should pass
     `--continue` so a single pre-existing failure can no longer blank out unrelated modules' coverage.

**Why these are logged but not fixed here:** Phase 71's own scope is KMP-04 and KMP-05's two success-criteria
sets, not a general engine/gate-tooling hardening pass. Items 1 and 3 are pre-existing or external conditions
in modules/tooling this phase's own commits never touch; fixing either here would violate the frozen-boundary
discipline this entire project's gate-evidence convention is built on. Full reproduction detail, triage, and
the both-legs gate run that found these: `evidence/71-06-gate-and-scope.txt`.
