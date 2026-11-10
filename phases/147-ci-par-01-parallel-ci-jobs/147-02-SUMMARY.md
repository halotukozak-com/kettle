---
phase: 147-ci-par-01-parallel-ci-jobs
plan: 02
subsystem: ci
tags: [github-actions, ci, parallelism, showcase]
requires: [147-01]
provides: [showcase job]
key-files:
  modified: [.github/workflows/ci.yml]
requirements: [CI-PAR-01]
status: complete (147-02-EVIDENCE.md VERDICT PASS, run 42853684303)
---

# Phase 147 Plan 02: showcase job Summary

The scala-cli feature-showcase moved out of `test-default` into its own `showcase (Scala 3 <ver>)` job (needs `matrix`, same Scala matrix, `fail-fast: false`, read-only Gradle cache, no stagger). The five plugin modules are published once in a dedicated step, then the showcase runs in a separate step.

## Deviations from plan
- Plan assumed two showcases. The arrow-showcase step was already removed (f4725a92), so only `feature-showcase` remains: one publish step plus one showcase step. `scala-cli run` appears once (not twice).
- The plan's first step requires `147-01-GATE-EVIDENCE.md` with `VERDICT: PASS`. That file does not exist (147-01 task 3 awaits a CI run). I proceeded on the orchestrator's explicit instruction; the YAML change is independent of the evidence. 147-01's gate must still be closed after the push.
- Task 2 (CI evidence) not done: nothing pushed, no local suites.

## Changes
- `test-default`: removed `Set up scala-cli` and the showcase step; it now ends with `Build and test` and the report upload.
- `showcase`: checkout, JDK 21, setup-gradle (`cache-read-only: true`), `VirtusLab/scala-cli-setup@main`, publish step (five `publishAllPublicationsToKettleTestRepoRepository` tasks, no `-PscalaTestVersion`, JAVA_HOME export kept), showcase step (JAVA_HOME export, nested `( cd examples/feature-showcase/kotlin-lib && ./gradlew publishIvyPublicationToIvyLocalRepository )`, `scala-cli run ... --scala ${{ matrix.scala3-version }}`).
- Untouched: `matrix`, concurrency group, `GRADLE_OPTS`, `collect-reports` (needs still `matrix, test-default, test-kt`; `test-reports-scala-<ver>` still produced only there). Showcase uploads nothing.

Validated: YAML parses, jobs are matrix, lint, build, test-kt, test-default, showcase, collect-reports; `test-default` has no scala-cli/showcase step; needs and artifact names consistent. Not run: any Gradle or CI.

## Verify after the push (orchestrator)
1. On the first master run containing this commit: job `showcase (Scala 3 <ver>)` exists for each Scala version and succeeds; it starts at the same time as `test-default` (no dependency between them).
2. `test-default` has no scala-cli step; `collect-reports` succeeds; artifact `test-reports-scala-<ver>` still exists.
3. Timings: showcase wall time per leg (publish step vs scala-cli step), test-default wall time reduced by roughly the old showcase duration, overall run time vs the 147-01 run. Record in 147-02-EVIDENCE.md (task 2) with `CI run`, sha, `VERDICT`.
4. Close 147-01's gate evidence too (it is a prerequisite per the plan).

## Risks
- showcase compiles the plugin modules without test-default's outputs; with a cold cache or read-only restore-key miss it pays the full compile cost (plan 03 measures it). It is a read-only cache job, so on a cold master it may be slower than the old in-job reuse.
- Showcase now needs its own runner; shared runner quota may queue it with the six test-kt legs.
- A pre-existing showcase failure would surface as a distinct `showcase` check; branch protection needs the new check name if it should be required.
- `scala-cli-setup@main` stays unpinned (pre-existing, accepted).

## Verification result
Run 42853684303: showcase success (155 s), concurrent with test-default, test-default has no scala-cli step, collect-reports success, `test-reports-scala-3.9.0` present. 147-01 gate is now closed with PASS. The showcase publishes nine modules after fix 7991b99e (not five as written above). Earlier runs 42829971951 and 42832492884 failed in showcase; the fix is 7991b99e.
