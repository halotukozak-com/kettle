---
phase: 58-contained-mapper-consumer-path-fixes
plan: 01
subsystem: kettle-compiler-plugin (test-only ground-truth spike)
tags: [defarg-04, ground-truth-spike, javap, kotlinc-abi]
requires: []
provides:
  - "DEFARG04-HYPOTHESIS: A verdict for plan 58-02's mapper/emitter gate relaxation"
  - "AbstractMemberDefaultGroundTruthTest.kt: reusable, re-runnable measurement fixture"
affects:
  - kettle-mapper (58-02's planned mapper gate relaxation)
  - kettle-tasty-emitter (58-02's planned defaultForwardSpec host targeting)
tech-stack:
  added: []
  patterns:
    - "Measurement test (compile -> ASM read-back -> freeze as named constants -> prove by real reflective invocation), mirroring DefaultArgumentGroundTruthTest/SuspendAbiGroundTruthTest"
key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AbstractMemberDefaultGroundTruthTest.kt
    - .planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-01-abstract-default-javap.txt
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt
decisions:
  - "DEFARG04-HYPOTHESIS: A -- both required legs (jvmTarget 1.8, jvmTarget 21) declare the real static bar$default/two$default bridge directly on the interface itself, not only on Svc$DefaultImpls"
metrics:
  duration: "~50 minutes"
  completed: 2026-09-28
---

# Phase 58 Plan 01: Abstract-Member `$default` Ground-Truth Spike Summary

Measured, via a real in-process kotlinc 2.4.0 compile at three JVM-target/flag combinations, that the
pinned toolchain's `-jvm-default=all` default puts an interface's own default-valued abstract member's
static `$default` bridge directly on the interface itself (Hypothesis A) -- not only on the legacy
`$DefaultImpls` fallback class -- with an abstract class's own abstract member always hosting its bridge
directly on the abstract class.

## What Was Built

**Task 1 -- `AbstractMemberDefaultGroundTruthTest.kt`:** compiles a purpose-built fixture (`interface Svc`
with two default-valued abstract members `bar`/`two`; `abstract class Base` with one default-valued
abstract member `baz`; one non-overriding concrete implementor each) three times: `jvmTarget = "1.8"`,
`jvmTarget = "21"`, and `jvmTarget = "21"` + `-Xjvm-default=disable` (informational). For each leg it reads
back every compiled `.class` with ASM (internal name, `ACC_INTERFACE`, major version via
`ClassReader.readShort(6)`, every static `$default` method's name+descriptor), copies the whole output
tree to `kettle-compiler-plugin/build/ground-truth/abstract-default/<leg>` for Task 2's `javap` pass, then
asserts the measured host/descriptor against named companion-object constants and proves each host is the
real, callable bridge via `URLClassLoader` + reflective invocation (`bar$default(impl, 0, 1, null)` ->
`"impl:5"`; `two$default(impl, "a", 0, 2, null)` -> `"a3"`; `baz$default(baseImpl, 0, 1, null)` -> `14`).

`KettleCompilation.compile` gained a trailing `extraArgs: List<String> = emptyList()` parameter, plumbed
through to the existing `run(...)` overload (which already accepted `extraArgs` internally) -- every
existing caller is unaffected.

**Task 2 -- `evidence/58-01-abstract-default-javap.txt`:** a real JDK 21 `javap -p -c` transcript for every
class present in each of the three legs (`Svc`, `Svc$DefaultImpls`, `SvcImpl`, `Base`, `BaseImpl`), each
leg's class major version, and a final machine-readable block ending in the verdict line plan 58-02 reads.

## Verdict for 58-02

```
ABSTRACT-DEFAULT-HOST[jvm1.8]: kettle/sample/Svc
ABSTRACT-DEFAULT-HOST[jvm21]: kettle/sample/Svc
ABSTRACT-DEFAULT-HOST[jvm21-disable]: kettle/sample/Svc$DefaultImpls
ABSTRACT-CLASS-DEFAULT-HOST[jvm1.8]: kettle/sample/Base
ABSTRACT-CLASS-DEFAULT-HOST[jvm21]: kettle/sample/Base
DEFARG04-HYPOTHESIS: A
DEFAULTIMPLS-SEEN: yes
```

**What 58-02 must do:** Hypothesis A held on both required legs -- the interface-host forwarder mechanism
(`RuntimeBackingSpec.defaultForwardSpec`, already unconditional on `isAbstract`, targeting
`host = rootInternalName` via `DefaultReceiverSource.ALOAD_THIS`) is very likely sufficient once
`KotlinToScala3Mapper.mapFunction`'s `isAbstract` gate is relaxed, matching DEFAULTBRIDGE-01's own
concrete-member precedent almost exactly -- a small, low-risk generalization, not a bigger
per-concrete-implementor mechanism. One real wrinkle 58-02 must account for: `DEFAULTIMPLS-SEEN: yes` --
kotlinc's real `$DefaultImpls` copy of each bridge (present on every leg including the two required ones)
internally delegates by `invokestatic`-calling back to the interface's own static `bar$default`/
`two$default` (see the transcript's `Svc$DefaultImpls` section) -- so as long as Kettle's derivation
targets the interface's own bridge directly (which `ALOAD_THIS`/`rootInternalName` already does), the
`$DefaultImpls` copy is inert and needs no separate handling. Also measured and worth carrying forward:
every real Kotlin `$default` bridge body -- on every leg, on both the interface and `$DefaultImpls` --
begins with a real `athrow` guard (`"Super calls with default arguments not supported in this target"`)
when the trailing marker argument is non-null; this is kotlinc's own super-call restriction, unrelated to
Kettle's own mask/marker convention, and should not be misread as a Kettle-relevant guard.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `ClassReader.readShort` returns `Short`, not `Int`**
- **Found during:** Task 1, first compile of the final (non-probe) test.
- **Issue:** `ClassReader.readShort(6)` (ASM 9.10.1, javap-confirmed: `public short readShort(int)`) returns
  a `Short`, not the `Int` the plan's own interface text implied; assigning it directly to an `Int`-typed
  `ClassFacts.majorVersion` field failed to compile.
- **Fix:** `.toInt()` on the read-back value. Values in scope (52, 65) are well within signed-`Short` range,
  so no precision loss.
- **Files modified:** `AbstractMemberDefaultGroundTruthTest.kt`.
- **Commit:** `5597b249`.

**2. [Rule 3 - Blocking] `-jvm-default=disable` rejected by the pinned kotlinc's argument parser**
- **Found during:** Task 1, informational leg.
- **Issue:** The plan's primary-spelling fallback path applied: `-jvm-default=disable` (without the `X`
  prefix) is not accepted by kotlinc 2.4.0's command-line parser.
- **Fix:** Used `-Xjvm-default=disable` instead, exactly as the plan's own fallback instruction specified.
  Recorded in this SUMMARY per the plan's own instruction.
- **Files modified:** none (compile-argument choice only).
- **Commit:** `5597b249`.

### Concurrent-execution cross-contamination (documented, not a plan deviation)

Per this project's own established precedent for shared-working-directory parallel plan execution (see
`STATE.md`'s Phase 42/44 "Deviation (cross-contamination)" notes for the same class of issue): a
concurrently-executing, different plan (58-04, DEFARG-04's own sibling item in this phase) ran its own
`git add`/`git commit` between this plan's `git add` and `git commit` calls, twice. First,
`AbstractMemberDefaultGroundTruthTest.kt` (already staged by this plan) and the `KettleCompilation.kt`
`extraArgs` edit were swept into 58-04's own commit `65c92dfc` ("test(58-04): failing nested plain-class
property tests") alongside its own two files. The 58-04 agent then self-corrected with `f0c88de3`
("chore(58-04): unstage a concurrently-created file accidentally swept into the previous commit"),
`git rm --cached`-ing `AbstractMemberDefaultGroundTruthTest.kt` back to untracked (content unchanged on
disk) so this plan could commit it under its own attribution -- which this plan then did (`5597b249`).
The `KettleCompilation.kt` `extraArgs` edit was NOT similarly unstaged (58-04 did not touch that file
itself), so it remains permanently attributed to 65c92dfc's commit message; its content was independently
verified byte-identical to this plan's own intended edit (`git show 65c92dfc -- .../KettleCompilation.kt`)
before proceeding, and no history rewrite was attempted per this project's git-safety rules while another
agent was still actively committing to the same branch. No plan content was lost or duplicated; every file
this plan's own tasks require is present, correct, and now committed under this plan's own attribution
except the one `KettleCompilation.kt` line-diff, whose content is confirmed correct at `HEAD` regardless of
which commit message names it.

### Auth Gates

None encountered.

## Verification

- `./gradlew :kettle-compiler-plugin:test --tests '*AbstractMemberDefaultGroundTruthTest*' --tests '*DefaultArgumentGroundTruthTest*'` -- 8/8 tests PASSED, `failures="0"` `errors="0"` `skipped="0"` (confirmed via a `--no-configuration-cache` re-run after one transient `java.io.EOFException` at the Gradle configuration-cache layer, consistent with this session's own concurrent-parallel-build environment; the test JVM run itself never failed).
- `kettle-compiler-plugin/build/ground-truth/abstract-default/{jvm1.8,jvm21,jvm21-disable}/kettle/sample/Svc.class` all exist.
- `git diff --stat HEAD -- '*/src/main'` is empty -- zero `src/main` changes anywhere in the phase's git history to date, this plan included.
- Evidence file: `ABSTRACT-DEFAULT-HOST[` count 3, `DEFARG04-HYPOTHESIS:` count 1 (`A`), `DEFAULTIMPLS-SEEN:` count 1 (`yes`), `major version` count 3 -- all match Task 2's acceptance criteria exactly.

## Self-Check: PASSED

- FOUND: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AbstractMemberDefaultGroundTruthTest.kt`
- FOUND: `.planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-01-abstract-default-javap.txt`
- FOUND: commit `5597b249` (test(58-01): abstract-member $default ground-truth spike)
- FOUND: commit `68194b97` (docs(58-01): javap transcript and DEFARG04-HYPOTHESIS verdict)
- Missing items: none.
