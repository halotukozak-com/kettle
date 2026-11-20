---
phase: 236-kotlin-object-used-as-a-type-derive-and-call-extension-funct
plan: 02
subsystem: test fixtures, testkit
tags: [fixtures, kotlin-object, singleton-type, arrow-collectors]
requires: [236-01]
provides:
  - eight real-code fixture folders (plugin and derived-jar mode), red or green as designed, on unmodified origin/main
  - ArrowCollectorsObjectTypeTest consumer-lane proof with a real .scala file
requirements-completed: []
completed: 2026-11-20
---

# Phase 236 Plan 02: Red fixtures for Kotlin objects used as types

Local branch `feat/object-as-type-fixtures` (worktree `/Users/bartlomiejkozak/IdeaProjects/kettle/.claude/worktrees/agent-a8a1060077c16e042`, whose own branch `worktree-agent-a8a1060077c16e042` points at the same head), cut from origin/main `72fccf201`. Not pushed, no PR. SCRATCH = `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad`, logs in `p236-02/logs`.

Commits:
- `6b40c348d` test: add fixtures for a Kotlin object used as a type (core, control, companion guard; 6 folders)
- `a237993ee` test: add scope fixtures for objects in nested, data, interface and override positions (2 folders)
- `1e93e37a5` test: add a consumer proof for the arrow-collectors object receivers (test class and CollectorsConsumer.scala)

`git diff --stat origin/main -- '*/src/main/*'` is empty. Root `ktlintCheck` BUILD SUCCESSFUL.

## Fixtures, per folder per leg (3.3.9 / 3.9.0 / 3.10.1)

| folder (and -jar twin) | 3.3.9 | 3.9.0 | 3.10.1 |
|---|---|---|---|
| object-as-type-extension-parameter-return-member | RED | RED | RED |
| object-as-type-extension-parameter-return-member-jar | RED | RED | RED |
| object-as-type-nested-data-interface-override | RED | RED | RED |
| object-as-type-nested-data-interface-override-jar | RED | RED | RED |
| object-as-type-control-unchanged, -jar | GREEN | GREEN | GREEN |
| object-as-type-companion-guard, -jar | GREEN | GREEN | GREEN |

Each leg's run: 4 FAILED (the red folders), 4 passed; logs `fx-3.3.9.log`, `fx-3.9.0.log`, `fx-3.10.1.log`. Diagnostics were identical on the three legs and in both modes.

Core fixture (verbatim, 3.3.9 log, same on 3.9.0 and 3.10.1): `value describe is not a member of object kettle.sample.Registry.` with `Found: kettle.sample.Registry.type / Required: kettle.sample.Registry`; the same for `listOf`; `Found: ...Registry.type / Required: ...Registry` for `use(Registry)` and `Holder().take(Registry)`; `value label is not a member of kettle.sample.Registry` for `registry().label` and `Holder().give().label`.

Scope fixture: exactly 5 `[E007] Type Mismatch Error ... Found: kettle.sample.Loud.type Required: kettle.sample.Loud` (greetWith, and `SourceImpl().pick(Loud)`), `Outer.Inner.type / Outer.Inner`, `Top.Deep.type / Top.Deep`, `Marker.type / Marker`. The interface-typed lines (`greetViaInterface`, `loudAsGreeter`) raise no error.

Controls: `expected.check` for control and companion guard folders was pasted from the real `actual:` after a PLACEHOLDER run (`7:GREEN:registry:registry:LOUD:LOUD`, `LOUD:LOUD|comp`). The two red folders' `expected.check` are the allowed exception: values written from the measured run on a real JVM and the Kotlin source (core `7:GREEN:registry|registry!:List(1, 2)|use:registry|registry|take:registry|registry`; scope `LOUD:LOUD|LOUD|inner|1|Marker|pick`, the spike value without the companion segment). The fix plans must re-copy them from the real `actual:` and report any difference. `Registry.listOf` calls `kotlin.collections.listOf` and the consumer calls `Registry.listOf(1, 2)`.

## ArrowCollectorsObjectTypeTest (kettle-testkit), both tests red on every leg

Logs `ac-3.3.9.log`, `ac-3.9.0.log`, `ac-3.10.1.log` (BUILD FAILED, 2 failed tests each).

- Call test (all legs): `compile failed (errorCount=4)`, `[E008] value concurrentSet is not a member of object arrow.collectors.Collectors.` ... `arrow.collectors.concurrentSet[T](Collectors)` failed with `Found: arrow.collectors.Collectors.type  Required: arrow.collectors.Collectors` (4 Found lines per log: concurrentSet, concurrentMap, concurrentMapFromEntries, jvm).
- Whole-surface test on 3.9.0 and 3.10.1: `java.lang.AssertionError: assertion failed: Bad superClass for class Collectors: val <none>` (BTypeLoader.createClassInfo, line 179 on 3.9.0, 144 on 3.10.1).
- Whole-surface test on 3.3.9: `failed members: [arrow.collectors.Characteristics, ...]`, `48 should be <= 2` (48 failed, matching the measured baseline); it does not abort.

## Not verified / notes

- Whether the four jvm members' printed values match on the JVM after a fix is not verified (cannot be before the fix); the consumer asserts `true|true|true|true` (every returned object's class name starts with `arrow.collectors.`).
- The pass criterion for the 3.3.9 whole-surface test (`<= 2` failures) and 0 on newer legs is taken from the measured emulation, not yet produced by real code.
- Commit order is core, scope, proof (the plan listed the proof before scope); the three commits are independent.
- The branch `feat/object-as-type-fixtures` was created from the worktree's agent branch at the same head, because the worktree commit guard requires `worktree-agent-*` HEAD.
- The only text in the added lines that matches the identifier grep is the existing system property name `kettle.arrowCensus.arrow-collectors.files` (required, set by the build) and the artifact name `arrow-collectors`.

## Deviations from Plan

None beyond the notes above. First fixture run showed the control and guard folders failing only on PLACEHOLDER, replaced by the real `actual:` as the plan prescribes; the rerun passed them.
