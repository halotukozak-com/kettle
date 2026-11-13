# Deferred items — Phase 50

Out-of-scope discoveries logged during execution, not fixed per this project's SCOPE BOUNDARY rule.

## 1. Live IntelliJ Scala-compile-server editing `CoroutineSuspended.scala` outside session control

**Found during:** 50-04 Task 1 (both-legs clean build).

**What:** `kettle-runtime/src/main/scala/dev/kettle/runtime/CoroutineSuspended.scala` shows an unstaged,
uncommitted local diff (`import kotlin.coroutines.intrinsics.IntrinsicsKt` ->
`import kotlin.coroutines.intrinsics.{CoroutineSingletons, IntrinsicsKt}`) that this plan's own commits
never introduced. A running `org.jetbrains.plugins.scala.nailgun.NailgunRunner` (IntelliJ's Scala
compile-server, `ps aux` PID 24605) is the same live process 50-03's own SUMMARY.md already documented
touching this exact file mid-execution ("Issues Encountered" there). The diff was stable across a 3-second
re-check, so it is not actively flapping right now, but it is not this plan's own change either.

**Why deferred, not fixed:** out of this task's file scope (`50-04`'s Task 1 only writes
`evidence/50-04-gate-and-scope.txt`); the module still compiles and all 15/15 tests pass with this
import present in the working tree (confirmed by both-legs `:kettle-runtime:build` in this same task),
so it is not blocking. Per this project's SCOPE BOUNDARY rule, left untouched -- not staged, not
committed, not reverted.

**Recommendation:** a human should glance at this file before the next phase starts a fresh session,
and either accept the change (commit it separately, outside this phase's own attributed commits) or
close the IntelliJ project/compile-server session generating it.
