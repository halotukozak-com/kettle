---
phase: 209-arrow-reified-01-reified-widening
plan: 01
status: complete
---
# 209-01 SUMMARY: measurement only (no pull request, no repository change)

Executed in worktree `.claude/worktrees/reified-01` (branch `feat/reified-widening-01` cut from origin/main 89a371a63, nothing committed, `git status` empty after the probes were removed). SCRATCH = /private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p209-01. Full results: `209-01-MEASUREMENT.md` next to this file.

Deviation from the orchestrator brief: the brief asked for fixtures, a red/green implementation and a PR; the plan 209-01 is measurement-only (must_haves: "No source file of the repository changes; no pull request"), so none were produced. The only fixture written was a throwaway Q1 probe, deleted.

Headline results:
- Resilience (3): only `isSuspend` blocks; rewriter returns Ok; a rewritten `retry` ran on a real JVM with real arrow-resilience + coroutines and honoured the tag (3 attempts vs 1). 209-04 GO.
- Source lane (9): all `unclassifiable`; 6 via lambdaExpression plus IMPLICIT_CAST (a lambda-only relaxation lifts nothing), 3 via reifiedCallee (stay refused). 209-02 GO CHANGED, source 9 -> 3.
- Q1: scan/rewriter disagreement yields a TASTY def with no body: `NoSuchMethodError` at runtime in plugin AND jar mode (existing defect, reproduced with a `when` switch shape). The IR gate must stay exact.
- Companion members: the hypothesis "only jvmOwnerIsStatic" is refuted. `MetadataClassExtractor.kt:319` passes the host-bytes lambda as `classBytes` (trailing-lambda binding), so every class member has null/false reified facts today; fixing it alone would make `instanceOf` look marker-free and emit a throwing method (singleton lambdas via GETSTATIC are not counted); the rewriter also rejects non-static hosts. 209-03 NO-GO as one PR.
- `as?`: 1 Arrow hit, 3 koin hits, simple placeholder shape. 209-05 GO CHANGED.
- Expected final consumer `reified` count: 55 if 03 is built, 57 if not (54 typeOf + Effect catch + 0 or 2 companion).

Not proven: Scala-side signature/using-clause order for suspend variants and a Scala consumer call; retryOrElse variants were rewritten but not executed; whether the `ReflectionKt$instance$2` clone passes the cloner after kind 2 is accepted; Gradle/sbt/Mill lanes (unmeasured in the census).
Ran on leg 3.10.1 only (no Scala-compiling result depends on the leg; the Q1 fixture ran on 3.10.1).
