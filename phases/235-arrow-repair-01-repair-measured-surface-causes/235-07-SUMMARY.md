# 235-07 SUMMARY (partial: diagnosis done, fix not started)

Status: Task 1 complete. Tasks 2 and 3 not executed. No branch pushed, no PR, no commit.

Merge gate: PR #228 (235-03) MERGED 2026-11-19T13:03:17Z, `git merge-base --is-ancestor 91d5bf979 origin/main` true. Work ran on origin/main 91d5bf979.

Finding (VERDICT generator-bug, see 235-07-DIAGNOSIS.md): the `Bad superClass for class Collectors` assertion is not a parent-list-order problem (hypothesis rejected: the module `Collectors` has parent `java.lang.Object`, no class `Collectors` exists in the emitted TASTY). It is caused by four Kotlin extension functions whose receiver type is the Kotlin `object Collectors`; Kettle emits the receiver as `TypeRef(arrow.collectors, Collectors)` (a class that does not exist) instead of the singleton `Collectors.type`. scalac rejects the class form itself (`type Collectors is not a member of p`) and accepts `p.Collectors.type`.

Measured: derive ok (0 FE, 0 skipped, 0 mapper); 79 members, per-member compile: 4 crash (`concurrentSet`, `concurrentMapFromEntries`, `concurrentMap` in `Collectors$package`; `jvm` in `JvmCollector$package`), all others OK or unreferenced. Whole-module abort on 3.9.0 and 3.10.1; on 3.3.9 `ok=0 failed=48 unref=31` (batch error unattributable) with the same 4 members failing alone.

Small reproduction (not committed, in scratch repro/): coreFixture `object Hub` + `fun Hub.describe()` + `fun label(hub: Hub, ...)` and consumer fixture `core-object-as-type`: red on main with `Found: kettle.core.Hub.type, Required: kettle.core.Hub`. Real-world reach is wider than arrow-collectors: any Scala call of a Kotlin extension or function taking a Kotlin object type.

Unfinished and why: the fix spans kettle-model (KTypeRef/Scala3TypeRef singleton form), kettle-metadata-frontend and kettle-compiler-plugin (set the flag), kettle-mapper (map it; overlaps the module 235-04 edits), kettle-tasty-emitter pickle (TERMREF singleton) and classfile (facade takes `Collectors$`, forwarder pushes `Collectors.INSTANCE`, same shape as the Nothing/Void bridge). That is not the emitter-only change plan 235-07 lists. No PARITY file (no code changed).

Proposed next step (needs user decision): treat as its own plan "Kotlin object as a type", sequenced after 235-04 merges (shared kettle-mapper), with the `core-object-as-type` fixture as the red test and an `ArrowCollectorsProofTest` gating proof asserting the four members compile.

Also noted: on Scala 3.3.9 `Collector$package.Collector` / `NonSuspendCollector` (type aliases) fail to compile alone; unexamined, separate from this cause.
