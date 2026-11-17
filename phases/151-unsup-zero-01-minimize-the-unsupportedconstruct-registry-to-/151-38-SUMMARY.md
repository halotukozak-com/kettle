---
phase: 151
plan: 38
subsystem: mapper
tags: [receiver-lambda, context-function, spike, no-code]
requires: [151-36, 151-34]
provides: measured verdict on mapping T.() -> R to a Scala 3 context function; plan closed with no source change
requirements: [UNSUP-ZERO-01]
completed: 2026-11-17
status: complete
---

# Phase 151 Plan 38: receiver lambdas as context functions Summary (2026-11-17)

The plan was optional and measurement-first. The measurement ended it: no production code, fixture or test changed.

## What was measured

Full evidence is in `151-38-SPIKE.md`. In short:

- The Scala-visible shape (bare `body { div { text("x") } }`) compiles and runs when the context-function forwarders
  are written by hand, on Scala 3.3.9, 3.9.0 and 3.10.1 against the real derived `kotlinx-html-jvm-0.12.0` jar.
- Every way of putting it into the derived API either breaks call shapes that work today, silently changes what
  existing code does (an empty page with no warning), or accepts nesting Kotlin rejects.
- The mapper has the data it needs (`kotlin/ExtensionFunctionType` on the block parameter), so the verdict is about
  the shape, not about missing metadata.

## Decisions

- Plan decision (hard rule: any failure ends the plan after recording the evidence): stopped with the measured failure.
- User decision 2026-11-17, option A: document only the forms that work today (measured on three legs); no engine change.
- The context-function mechanism moves out of this phase (user decision `plan-38-context-dsl`, answer v213).
- A curried twin overload for the `html` residual is recorded in the spike as the next small candidate, not built here.

## Verification

- No code changed, so no test run applies. The spike's probes were compiled and executed with `scala-cli` on three
  Scala versions; the throwaway worktree was removed.

## Deviations

- The plan expected a mapper change or a recorded stop; it is the recorded stop.

## Known stubs

None.
