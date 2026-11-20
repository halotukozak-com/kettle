---
phase: 208-arrow-default-01-default-argument-collision
plan: 01
subsystem: mapper
tags: [measurement, default-arg, overload-collision, arrow-fx-coroutines]
requires: []
provides:
  - classification of the 13 default-arg refusals (10 DECLARED-WINS, 3 TRUE-AMBIGUITY)
  - verdict for 208-02 and 208-03
affects: [208-02, 208-03, 208-04]
key-files:
  created:
    - 208-01-MEASUREMENT.md
decisions:
  - fixedRate pair cannot be lifted by a unique JVM name (Scala parameter types are identical)
metrics:
  completed: 2026-11-20
---

# Phase 208 Plan 01: Default-argument collision measurement Summary

Measurement only: 10 of the 13 refusals are noise where the library's own declared overload already serves the call, and the 3 fixedRate refusals are Scala-level ambiguity that no unique JVM name can fix.

SCRATCH = /private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p208-01
Measured on origin/main c8af3bfa1458c4ff264e3b4dc9f912d557a9961c in a detached scratch worktree (removed). The main checkout was not modified (`git status` shows only a pre-existing untracked `.gate-worktrees/`). Details, trace and probe sources: 208-01-MEASUREMENT.md next to this file.

## Row-by-row classification (13 refusals)

Evidence for raceN and parZip rows: javap of arrow-fx-coroutines-jvm-2.3.0.jar shows, in the same facade class, both `raceN (LF/Function2;LF/Function2;LK/Continuation;)Ljava/lang/Object;` (public, no context) and `raceN (LK/CoroutineContext;LF/Function2;LF/Function2;LK/Continuation;)Ljava/lang/Object;`, plus `raceN$default (LK/CoroutineContext;...;ILjava/lang/Object;)`. The mapper trace shows, for each refused synthesized entry, a declared entry (`synthesis=null`, `jvmMethodName=null`, `inDeclared=true`) with the same key, and `compare.py` confirms equal Scala parameter types, return type and suspend clause after type-parameter renaming.

| # | decl | refused key | class | evidence (quoted) |
|---|------|-------------|-------|-------------------|
| 1 | raceN, Race2 | raceN(Function2;Function2;Continuation) | DECLARED-WINS | javap `Race2Kt: public raceN (LF/Function2;LF/Function2;LK/Continuation;)Ljava/lang/Object;`; trace `inDeclared=true`, declared `jvmMethodName=null`; Scala shape equal |
| 2 | raceN, Race3 | raceN(Function2 x3;Continuation) | DECLARED-WINS | javap `Race3Kt: public raceN (LF/Function2;LF/Function2;LF/Function2;LK/Continuation;)...`; same trace result |
| 3 | parZip, 3 type params | parZip(F2;F2;Function4;Continuation) | DECLARED-WINS | javap `ParZipKt: public parZip (LF/Function2;LF/Function2;LF/Function4;LK/Continuation;)...` beside the CoroutineContext one; `inDeclared=true`, Scala shape equal |
| 4 | parZip, 4 | parZip(F2 x2;Function5;Continuation) | DECLARED-WINS | javap `public parZip (LF/Function2;LF/Function2;LF/Function2;LF/Function5;LK/Continuation;)...`; same |
| 5 | parZip, 5 | ...Function6... | DECLARED-WINS | javap `public parZip (... LF/Function6;LK/Continuation;)...`; same |
| 6 | parZip, 6 | ...Function7... | DECLARED-WINS | javap `public parZip (... LF/Function7;LK/Continuation;)...`; same |
| 7 | parZip, 7 | ...Function8... | DECLARED-WINS | javap `public parZip (... LF/Function8;LK/Continuation;)...`; same |
| 8 | parZip, 8 | ...Function9... | DECLARED-WINS | javap `public parZip (... LF/Function9;LK/Continuation;)...`; same |
| 9 | parZip, 9 | ...Function10... | DECLARED-WINS | javap `public parZip (... LF/Function10;LK/Continuation;)...`; same |
| 10 | parZip, 10 | ...Function11... | DECLARED-WINS | javap `public parZip (... LF/Function11;LK/Continuation;)...`; same |
| 11 | fixedRate | fixedRate(JZ) | TRUE-AMBIGUITY | javap `public fixedRate (JZLF/Function0;)Flow` and `public fixedRate-KLykuaI (JZLF/Function0;)Flow` (names differ), but trace: both primaries `firstParamType=scala.Long`; occupant is the earlier SYNTHESIZED sibling (`inSeen=true inDeclared=false`), refused one has `jvmMethodName=fixedRate-KLykuaI realKey=fixedRate-KLykuaI(JZ)` |
| 12 | fixedRate | fixedRate(J) | TRUE-AMBIGUITY | same facts, `realKey=fixedRate-KLykuaI(J)` vs occupant `fixedRate(J)` |
| 13 | fixedRate | fixedRate(JLFunction0;) | TRUE-AMBIGUITY | same facts, `realKey=fixedRate-KLykuaI(JLFunction0;)` |

Rows 3 to 10 are the arities in census order (the census gives only the key; arity is read off the `FunctionN` in the key).

## fixedRate facts

- Real names differ (`fixedRate` vs `fixedRate-KLykuaI`) with the same descriptor shape; no JVM collision in Kotlin.
- The mapper erases `Duration` to `scala.Long`, so both overloads have the Scala parameter list `(Long, Boolean, () => ComparableTimeMark)`. `jvmOverloadKey` uses `name` only, so the Duration siblings get the same three keys as the Long siblings; `realJvmOverloadKey` differs. The collision is also real in the derived facade (forwarder name comes from `def.name`, so a second `fixedRate(JZ)` would be emitted) and at scalac level.
- Collision scope is the facade merge (ModuleMapping.kt:416); per-function lists (FunctionMapping.kt:238) are clean.
- Probe, three legs (3.3.9 and 3.9.0 via scala-cli, 3.10.1 via dotty.tools.dotc.Main from the Gradle cache): a hand-written Scala facade with `@targetName` on the second overload compiles, but a consumer call fails on all three: `Ambiguous overload. The overloaded alternatives of method fixedRate in object Facade with types (period: Long, dropIfSlow: Boolean, timeStamp: () => Long): String / (timeMillis: Long, ...): String both match arguments ((1000L : Long), (true : Boolean), () => Long)`. Verdict: INFEASIBLE. No JVM run is reachable.
- Existing derived probe jar (Kotlin Long plus Duration pair): scalac consumer compiled and ran on all three legs: `long:1000:true:5`, `long:1000:true:0`, `long:1000:true:7`; every call reaches the Long overload, the Duration overload is unreachable (side finding: second declared overload has no facade forwarder today).

## Deviations from Plan

- [Rule 3] The plan named a 3.x multi-leg run only for the probe; 3.10.1 is not in the Coursier cache, so that leg was run with the compiler jars from the Gradle cache directly (`java -cp ... dotty.tools.dotc.Main`).
- The roadmap line "151-34-PLAN.md - existing, executed from Phase 151" quoted in 208-COMMON was not found in the current ROADMAP.md; the stale references found are ROADMAP.md line 1531 and the dashboard mapping (arrow-build.py line 42, not 41). Recorded in MEASUREMENT section 4.
- The plan-listed `.planning` output files could not be written there; they are in `SCRATCH/planning-files/`.

## Threat model / hygiene

Probes lived in SCRATCH and the detached worktree, which was removed with `git worktree remove --force`; the throwaway trace println is kept only as 208-01-scratch-trace.patch. No install, no commit, no push, no PR, no GitHub comment, decisions.json untouched.

## Verdict

208-02 scope: the 10 DECLARED-WINS rows (raceN x2 Race2/Race3, parZip x8 arities 3..10): a synthesized default overload whose key is occupied by a DECLARED overload with an equal Scala parameter list is skipped without the `default-arg` warning; the 3 fixedRate rows are not in scope
208-03 branch: B

## Self-Check: PASSED

Files present in SCRATCH/planning-files: 208-01-MEASUREMENT.md (13 table rows, 2 verdict lines), 208-01-SUMMARY.md, trace, compare script, scratch patch, probe sources. No commits were made, so there are no hashes to check.
