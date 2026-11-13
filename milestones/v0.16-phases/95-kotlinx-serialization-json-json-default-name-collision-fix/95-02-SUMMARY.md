---
phase: 95-kotlinx-serialization-json-json-default-name-collision-fix
plan: 02
subsystem: emitter
tags: [kotlin, scala3, bytecode, asm, runtime-backing]

# Dependency graph
requires: []
provides:
  - "RuntimeBackingSpec.DefaultForwarder.hostName -- a default-argument forwarder's emitted method name can
    diverge from the real host method its body INVOKESTATICs for the $default bounce"
  - "Sidecar defaultforward line carries an optional trailing ` host <name>` token (7/9/10/12-part shapes),
    round-tripping through render/parse with full backward compatibility for pre-existing (hostless) lines"
affects: ["95-03 (mapper post-pass that relocates Json's top-level fun onto its companion as apply)"]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "DefaultForwarder.hostName mirrors the pre-existing Forwarder.hostName split: name is the emitted
      method, hostName is the real compiled $default host, defaulting to name so every existing construction
      site keeps producing identical bytecode/text"

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt

key-decisions:
  - "hostName defaults to name (not a required constructor param) so all pre-existing DefaultForwarder(...)
    construction sites across the codebase keep compiling with zero edits"
  - "A value-class-mangled default forwarder (def.valueClassMangledHost) keeps targeting def.name, never
    def.jvmMethodName -- that shape is explicitly unmeasured and left exactly as today, per the plan's scope"
  - "Sidecar host token is appended LAST, after any companion suffix, so the companion token's position
    (parts[7] when present) never moves -- only the trailing two tokens (`host <name>`) are new"

requirements-completed: []

duration: 15min
completed: 2026-10-21
---

# Phase 95 Plan 02: Default-Forwarder Host-Name Divergence Summary

**A default-argument forwarder can now be emitted under one method name (e.g. `apply`) while its body
INVOKESTATICs kotlinc's real `<hostName>$default` under a different name (e.g. `Json$default`), with the
sidecar round-trip and byte-identical behaviour for every existing (non-diverging) forwarder pinned by unit
tests.**

## Pre-Plan Base

`a483ecde33734e49116a4a436fa636011756e31b` (captured before this plan's first commit; this worktree's `master`
was already at this commit, confirmed via `git merge --ff-only master` -> "Already up to date").

## Performance

- **Duration:** ~15 min (12:21:09 start capture to 12:36:02 final commit, both UTC+02:00)
- **Started:** 2026-10-21T12:21:09+02:00 (pre-plan base capture)
- **Completed:** 2026-10-21T12:36:02+02:00 (Task 2 commit)
- **Tasks:** 2/2 completed
- **Files modified:** 4 (2 main, 2 test)

## Accomplishments

- Added `RuntimeBackingSpec.DefaultForwarder.hostName: String = name`, the `$default`-target-name counterpart
  to the pre-existing `Forwarder.hostName`.
- `buildDefaultForwarder` now populates it as `if (def.valueClassMangledHost) def.name else def.jvmMethodName
  ?: def.name` -- the exact same precedence `facadeForwarders`' `Forwarder.hostName` already uses, with the
  value-class-mangled carve-out stated explicitly as unmeasured/unchanged.
- `DefaultForwarderRuntimeBacking.verify` and `.emitBody` now build the `$default` lookup key and the
  `INVOKESTATIC` target name from `forwarder.hostName`, never `forwarder.name`. The method's own emitted name
  (`method(forwarder.name, forwarder.descriptor)` in both `DefaultForwarderRuntimeBacking.apply` and
  `ModuleFacadeRuntimeBacking`) is untouched.
- Sidecar `defaultforward` render/parse now carries an optional trailing `host <name>` token, present only when
  `hostName != name`. Line shapes: 7 (bare), 9 (+host), 10 (+companion), 12 (+companion +host). Every
  pre-existing line (hostName == name) renders byte-identically to before -- proven by the full existing
  render-test suite passing unchanged.
- `ModuleFacadeRuntimeBacking.kt` and `CaseClassRuntimeBacking.kt` needed zero edits: both already delegate to
  `DefaultForwarderRuntimeBacking.verify`/`.emitBody`, which now read `hostName` internally. Confirmed via
  `git diff HEAD~1 -- .../ModuleFacadeRuntimeBacking.kt` being empty.

## RED (Task 1)

Compiling the new tests against the unmodified `DefaultForwarder` failed exactly as expected, for the right
reason (`hostName` not existing), with **zero production-code edits**:

```
e: .../DefaultForwarderRuntimeBackingTest.kt:459:21 No parameter with name 'hostName' found.
e: .../DefaultForwarderRuntimeBackingTest.kt:489:13 No parameter with name 'hostName' found.
e: .../RuntimeBackingSpecTest.kt:337:46 Unresolved reference 'hostName' on receiver of type 'RuntimeBackingSpec.DefaultForwarder'.
e: .../RuntimeBackingSpecTest.kt:390:21 No parameter with name 'hostName' found.
e: .../RuntimeBackingSpecTest.kt:400:21 No parameter with name 'hostName' found.
e: .../RuntimeBackingSpecTest.kt:436:41 Unresolved reference 'hostName' on receiver of type 'RuntimeBackingSpec.DefaultForwarder'.
e: .../RuntimeBackingSpecTest.kt:462:48 Unresolved reference 'hostName' on receiver of type 'RuntimeBackingSpec.DefaultForwarder'.
e: .../RuntimeBackingSpecTest.kt:488:48 Unresolved reference 'hostName' on receiver of type 'RuntimeBackingSpec.DefaultForwarder'.
```

`Execution failed for task ':kettle-tasty-emitter:compileTestKotlin' ... NAMED_PARAMETER_NOT_FOUND`.
`git diff --stat HEAD -- '*/src/main/*'` was empty at this point (confirmed before committing).

## GREEN (Task 2)

Test counts, before (`HEAD~1` of this plan, i.e. the pre-plan base) vs after this plan's final commit:

| File | Before (`@Test` count) | After |
|---|---|---|
| `RuntimeBackingSpecTest.kt` | 78 | 84 (+6) |
| `DefaultForwarderRuntimeBackingTest.kt` | 8 | 10 (+2) |

Module-wide JUnit XML after Task 2 (`kettle-tasty-emitter/build/test-results/test/*.xml`, summed):
**746 tests, 0 failures, 0 errors.** `RuntimeBackingSpecTest`: `tests="84" failures="0" errors="0"`.
`DefaultForwarderRuntimeBackingTest`: `tests="10" failures="0" errors="0"`. Every pre-existing exact-text
`render produces ...` test is among the passing 84/10 (no test file was edited beyond the new additions).

Real-pipeline guard: `./gradlew :kettle-compiler-plugin:test --tests "*DefaultArgument*" --rerun` ->
**BUILD SUCCESSFUL**, all `DefaultArgumentAcceptanceTest`, `DefaultArgumentCollisionAcceptanceTest` and
`DefaultArgumentGroundTruthTest` cases PASSED (default-argument fixtures go through the real
render -> sidecar -> parse -> backing round trip, not just an in-memory call).

## Sidecar Shapes (exact)

`defaultforward <name> <descriptor> <hostInternalName> <defaultMethodDescriptor> <mask> <receiverText>
<droppedParamDescriptors>[ companion <outer> <field>][ host <hostName>]`

- **7 parts** (base only): `hostName == name`, no companion. Byte-identical to every pre-existing line.
- **9 parts** (+ host): `hostName != name`, no companion. New shape this plan introduces.
- **10 parts** (+ companion): `hostName == name`, companion present. Byte-identical to every pre-existing
  companion-suffixed line.
- **12 parts** (+ companion + host): both present, host token always trailing, companion token's position
  (`parts[7]`) unaffected by whether a host token follows.

A legacy line with no host token (any pre-existing persisted sidecar, which could only ever have `hostName ==
name` since the field didn't exist before) parses with `hostName` set to `name`, confirmed by a dedicated
test constructing the raw legacy text by hand (not via `render`, to avoid the test validating itself).

## Task Commits

1. **Task 1: RED -- unit tests for a diverging default-forwarder host name and its sidecar round trip** -
   `76cda21d` (test)
2. **Task 2: GREEN -- DefaultForwarder.hostName, its population, its two consumers, and the sidecar host
   token** - `8571c974` (fix)

No separate plan-metadata commit was made for this SUMMARY: per this plan's own scope guard, `.planning/
REQUIREMENTS.md`, `.planning/ROADMAP.md` and `.planning/STATE.md` stay untouched (this is an interim plan in
a multi-plan phase, run in parallel with sibling plan 95-01 in a separate worktree), and no `gsd-tools`
write subcommand was run.

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - added
  `DefaultForwarder.hostName`, populated it in `buildDefaultForwarder`, extended sidecar render/parse for the
  7/9/10/12-part `defaultforward` line shapes, rewrote the `name` KDoc to drop the now-false "always match"
  claim.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt` -
  `verify` and `emitBody` now target `forwarder.hostName` for the `$default` key/INVOKESTATIC, leaving the
  emitted method's own name (`forwarder.name`) untouched.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` - 6 new tests: the
  relocated-companion-apply shape, byte-identical render when `hostName == name`, the diverging-host-name
  render/parse round trip (bare and companion-suffixed), the legacy-line parse, the value-class-mangled
  negative control, and the `@JvmName`-renamed top-level-function case.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt` - 2 new
  tests: the full `apply()`-pipeline proof that the emitted method keeps its own name while its INVOKESTATIC
  targets `hostName$default`, and a `verify`-level proof that it looks up `hostName`'s `$default`, not `name`'s
  (both a correct-host-bytes and a wrong-host-bytes case).

## Decisions Made

- `hostName` defaults to `name` (optional, last constructor parameter) rather than a required field, so every
  pre-existing `DefaultForwarder(...)` construction site across the codebase (main and test) kept compiling
  with zero edits -- confirmed by `grep -rn "DefaultForwarder(" kettle-*/src --include='*.kt'` before editing.
- The sidecar host token is appended strictly last (after any companion suffix), so the companion token's
  fixed position (`parts[7]`) never shifts regardless of whether a host token follows -- avoids a combinatorial
  parse rewrite and keeps the companion-only (10-part) shape identical to before.
- The value-class-mangled carve-out (`if (def.valueClassMangledHost) def.name else ...`) is implemented exactly
  as the plan specified and pinned by a dedicated negative-control test, but is explicitly documented (in the
  plan, this SUMMARY, and the code comment) as an unmeasured, intentionally-unchanged shape -- not claimed as a
  fix.

## Deviations from Plan

None - plan executed exactly as written. Both main-file edits matched the plan's described action steps
verbatim (field placement, `buildDefaultForwarder` precedence, `verify`/`emitBody` target swap, sidecar
7/9/10/12 shapes). No architectural changes, no scope-guard files touched (`kettle-mapper/**`, `kettle-model/
**`, `ModuleFacadeRuntimeBacking.kt`, `CaseClassRuntimeBacking.kt`, `Forwarder`/`OperatorAlias`/
`CtorDefaultForwarder` lines, the untracked `.planning/phases/38-*`/`39-*`/`40-*`/`40.1-*`/`57-*` directories,
or `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`).

## Issues Encountered

None. The parallel-wave worktree setup (`git merge --ff-only master`) found this worktree already at the
correct base commit (`a483ecde`, matching `master`), so no fast-forward was actually needed.

## What Still Fails After This Plan (by design)

Nothing in any real derivation changes yet for `Json` -- no mapper produces a relocated `apply` until plan 03
lands. The one real-derivation side effect this plan *can* cause -- an existing `@JvmName`-renamed function
with default arguments (not value-class-mangled) now targets `<jvmName>$default` instead of a `<kotlinName>
$default` that never existed -- is unit-pinned here (`an @JvmName-renamed top-level function's default
forwarder targets the JVM name`) but its real-library skip-line diff is NOT measured by this plan. That
measurement belongs to the closing plan (95-04), per the phase's own stated scope.

## Next Phase Readiness

The runtime-backing half of the fix (`DefaultForwarder.hostName`) is in place, unit-pinned, and byte-identical
for every existing default forwarder. Plan 95-03's mapper post-pass (relocating `Json`'s top-level `fun
Json(...)` onto its companion as `apply`) can now rely on `hostName = def.jvmMethodName ?: def.name` to make
the reduced-arity overload correctly target `JsonKt.Json$default` instead of the non-existent `apply$default`.
No blockers.

---
*Phase: 95-kotlinx-serialization-json-json-default-name-collision-fix*
*Plan: 02*
*Completed: 2026-10-21*

## Self-Check: PASSED

- FOUND: `.planning/phases/95-kotlinx-serialization-json-json-default-name-collision-fix/95-02-SUMMARY.md`
- FOUND: `76cda21d` (Task 1, test commit)
- FOUND: `8571c974` (Task 2, fix commit)
- FOUND: `a483ecde` (pre-plan base)
- `git status --short` clean after all commits; final HEAD in this worktree is the SUMMARY doc commit
  (created after the two code commits above, so it is not separately listed as a "task commit").
