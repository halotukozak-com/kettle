# Phase 74: Ground-Truth Spike -- Kotlin Version Compatibility -- Verdict

Measured 2026-10-08. Tools: Gradle 9.6.1, Daemon JDK `/usr/local/Cellar/openjdk@21/21.0.10/libexec/openjdk.jdk/Contents/Home`
(Java 21), Kotlin Gradle Plugin held at the repo's own `2.4.0` pin throughout except where a plan explicitly
forces it (74-02's literal/full-graph runs); forced `org.jetbrains.kotlin:kotlin-compiler`/`kotlin-gradle-plugin`
coordinates `1.9.25`/`2.0.21`; kctfork `0.4.1` (paired with `1.9.x`), `0.6.0` (paired with `2.0.21`), `0.13.0`
(the repo's own current pin, both as the `2.4.0` baseline and forced onto `1.9.25` for the cross-major negative
control).

This document settles all five ROADMAP Phase 74 success criteria against four phase-owned, committed,
re-runnable evidence files -- not against `.planning/research/*`'s own predictions, which this phase's real
measurement corrected or sharpened in several places (see `## New findings`):

- `evidence/74-01-compiler-api-compile.txt` -- SC1's API-isolated companion measurement
- `evidence/74-02-module-graph-lockstep.txt` -- SC1's literal command + SC3's full module-graph census
- `evidence/74-03-kctfork-drive.txt` -- SC2's kctfork differential (3-probe-class)
- `evidence/74-04-ir-shape-divergence.txt` -- SC4's IR-shape tests, dump probe, and full-suite census

Re-runnable mechanisms, all committed, unmodified-plugin where stated: `evidence/kspike-force.init.gradle`
(measurement-only Gradle init script forcing one subproject's classpaths onto a target compiler/kctfork
coordinate pair), `evidence/74-01-compat-{1.9.25,2.0.21}.patch` (javap-verified compat patches),
`evidence/74-03-harness-{0.4.1,0.6.0}.patch` (kctfork test-harness patches), and
`evidence/74-04-KspikeIrShapeDumpTest.kt.txt` (a version-neutral IR declaration-origin dump probe).

## Scope proof

```
SCOPE-SRC-FILES: 0
SCOPE-BUILD-FILES: 0
SCOPE-OUTSIDE-PHASE: 0
SCOPE-LEFTOVER-WORKTREES: 0
```

Computed from every commit whose subject matches `^docs\(74(-0[1-5])?\)` (10 commits: the milestone-start
commit `bc12f269` that first wrote `ROADMAP.md`/`REQUIREMENTS.md`/`STATE.md` plus Phase 74's own four plans'
commits). Zero files under any module's `src/`, zero Gradle build files, zero files outside this phase's own
directory or the three shared bookkeeping files (`ROADMAP.md`/`STATE.md` -- `REQUIREMENTS.md` was not touched
by any of these 10 commits), zero leftover `kettle-kspike-74*` worktrees. This plan's own bookkeeping commit
(Task 2) only touches `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`, already permitted by the third filter. This
phase changes no production code: the gate has nothing to regress, so no `74-GATE-EVIDENCE.md` and no blanket
gate run were produced, per this plan's own scope.

## SC1 -- compiler-plugin src/main real-compile result per Kotlin line

> A real `./gradlew :kettle-compiler-plugin:compileKotlin -PkotlinVersion=1.9.25` (and separately
> `=2.0.21`) run result is recorded — compiles cleanly, or fails with a located, diagnosed compile error
> citing the exact missing/changed API.

## Verdict: MEASURED

From `evidence/74-02-module-graph-lockstep.txt`'s `## Machine-readable` block, quoted verbatim (the literal
command, run under full KGP+compiler lockstep):

```
KSPIKE01-LITERAL-2.0.21-OUTCOME: COMPILE-FAILED
KSPIKE01-LITERAL-2.0.21-FIRST-ERROR: e: file:///kettle-util/src/main/kotlin/dev/kettle/util/Nullable.kt:16:1 Syntax error: Expecting a top level declaration.
KSPIKE01-LITERAL-1.9.25-OUTCOME: COMPILE-FAILED
KSPIKE01-LITERAL-1.9.25-FIRST-ERROR: e: file:///kettle-util/src/main/kotlin/dev/kettle/util/Nullable.kt:16:1 Expecting a top level declaration
```

And from `evidence/74-01-compiler-api-compile.txt`'s own `## Machine-readable` block (the API-isolated
companion measurement, forcing ONLY the `kotlin-compiler` coordinate while the module graph stays on the
repo's unmodified KGP `2.4.0` pin), quoted verbatim:

```
KSPIKE01-BASELINE-2.4.0-COMPILE: SUCCESS
KSPIKE01-API-2.0.21-COMPILE: FAILED
KSPIKE01-API-2.0.21-ERROR-COUNT: 55
KSPIKE01-API-2.0.21-ERROR-SYMBOLS: IrParameterKind,parameters,kind,toKotlin,isNullable,type,name,pluginId-override
KSPIKE01-API-1.9.25-COMPILE: FAILED
KSPIKE01-API-1.9.25-ERROR-COUNT: 73
KSPIKE01-API-1.9.25-ERROR-SYMBOLS: IrParameterKind,parameters,kind,toKotlin,isNullable,type,name,pluginId-override,UnsafeDuringIrConstructionAPI,MESSAGE_COLLECTOR_KEY
```

**Reconciliation, since the two measurements' own `e:` symbol sets do NOT overlap:** that is itself the real
answer, not a discrepancy. The literal ROADMAP SC1 command never reaches `:kettle-compiler-plugin:compileKotlin`
at all on either line -- it fails first, in a module `kettle-compiler-plugin` depends on transitively
(`kettle-util`), on a syntax feature (`context(...)` parameters) wholly unrelated to `IrModuleExtractor.kt`'s
own API usage. 74-01's API-isolated measurement, forcing only the compiler coordinate while leaving the
module graph on its normal KGP `2.4.0` pin, independently confirms `kettle-compiler-plugin`'s own `src/main`
ALSO genuinely fails to compile against both older compiler lines (55/73 real `e:` errors, concentrated in
`IrModuleExtractor.kt`/`KettlePluginRegistrar.kt`, with `IrFunction.parameters`/`IrParameterKind` -- KT-68003
-- the dominant cause, exactly as `PITFALLS.md` Pitfall 1 predicted). Both breaks are real, independently
measured, and compounding, not mutually exclusive: fixing `kettle-util` alone would not make the literal
command succeed, because `kettle-compiler-plugin`'s own break is still there underneath, merely masked today
by `kettle-util`'s earlier one.

## SC2 -- kctfork differential, one test per line

> At least one differential acceptance test runs through kctfork `0.4.1` (paired with the `1.9.25` leg)
> and kctfork `0.6.0` (paired with the `2.0.21` leg), with pass/fail recorded per line, including whether
> forcing kctfork `0.4.1`'s bundled `kotlin-compiler-embeddable:1.9.23` up to the target `1.9.25`
> (same-minor-line) works cleanly.

## Verdict: MEASURED

From `evidence/74-03-kctfork-drive.txt`'s `## Machine-readable` block, quoted verbatim:

```
KSPIKE02-L1-COMPILER: 1.9.23
KSPIKE02-L1-KCTFORK: 0.4.1
KSPIKE02-L1-PluginRegistrarTest: FAIL
KSPIKE02-L1-FAILURE-KIND: COMPILE
KSPIKE02-L2-COMPILER: 1.9.25
KSPIKE02-L2-KCTFORK: 0.4.1
KSPIKE02-L2-PluginRegistrarTest: FAIL
KSPIKE02-L2-FAILURE-KIND: COMPILE
KSPIKE02-L3-COMPILER: 2.0.21
KSPIKE02-L3-KCTFORK: 0.6.0
KSPIKE02-L3-PluginRegistrarTest: FAIL
KSPIKE02-L3-FAILURE-KIND: COMPILE
KSPIKE02-CTL-COMPILER: 1.9.25
KSPIKE02-CTL-KCTFORK: 0.13.0
KSPIKE02-CTL-PluginRegistrarTest: FAIL
KSPIKE02-CTL-FAILURE-KIND: UNCLEAN-API-FAILURE
KSPIKE02-FORCE-1.9.23-TO-1.9.25-CLEAN: yes
KSPIKE02-1.9-LINE-DIFFERENTIAL: FAIL
KSPIKE02-2.0-LINE-DIFFERENTIAL: FAIL
KSPIKE02-RECOMMENDED-KCTFORK-1.9: none
KSPIKE02-RECOMMENDED-KCTFORK-2.0: none
KSPIKE02-CROSS-MAJOR-CONTROL-RESULT: UNCLEAN-API-FAILURE
```

The kctfork pairing itself is clean (`0.4.1`<->`1.9.23`/`1.9.25`, `0.6.0`<->`2.0.21` all resolve exactly as
documented; `KSPIKE02-FORCE-1.9.23-TO-1.9.25-CLEAN: yes`), and per-line pinning is proven load-bearing (the
cross-major control throws a real `NoSuchMethodError` before any Kettle logic runs). But EVERY real
differential assertion -- both paired legs AND the cross-major control -- still FAILs end to end, for TWO
different reasons: the cross-major control fails from genuine kctfork-API uncleanliness (exactly Pitfall 4's
predicted failure mode), while the two paired, documented-correct legs (L1/L2/L3) fail for an entirely
different, newly-surfaced reason: `KettleCompilation.run`'s `inheritClassPath=true` couples every
forced-older-compiler leg to the repo's own `2.4.0`-compiled `kotlin-stdlib` jar on the classpath, whose
metadata version exceeds each forced-older compiler's own read ceiling, so even a bare `class Foo` never
reaches Kettle's plugin logic. `KSPIKE02-RECOMMENDED-KCTFORK-{1.9,2.0}: none` because no pairing reached a
genuinely clean, full green differential end to end -- NOT because the kctfork-version pairings themselves
are wrong (they are proven correct in isolation).

## SC3 -- module graph compile census under KGP 1.9.25/2.0.21

> The full module graph's (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-gradle-plugin`,
> etc.) compile status under Kotlin Gradle Plugin `1.9.25`/`2.0.21` is recorded per module.

## Verdict: MEASURED

Full per-module/per-version/MAIN+TEST census from `evidence/74-02-module-graph-lockstep.txt`'s
`## Machine-readable` block, quoted verbatim (72 cells: 12 modules x {MAIN,TEST} x {2.4.0 baseline, 2.0.21,
1.9.25}):

```
KSPIKE03-G9-2.4.0-OUTCOME: SUCCESS
KSPIKE03-G9-2.0.21-OUTCOME: COMPILE-FAILED
KSPIKE03-G9-2.0.21-KGP-STDLIB: 2.0.21
KSPIKE03-G9-1.9.25-OUTCOME: COMPILE-FAILED
KSPIKE03-G9-1.9.25-KGP-STDLIB: 1.9.25
KSPIKE03-G9-2.4.0-kettle-util-MAIN: SUCCESS
KSPIKE03-G9-2.4.0-kettle-util-TEST: NO-SOURCE
KSPIKE03-G9-2.4.0-kettle-model-MAIN: SUCCESS
KSPIKE03-G9-2.4.0-kettle-model-TEST: SUCCESS
KSPIKE03-G9-2.4.0-kettle-mapper-MAIN: SUCCESS
KSPIKE03-G9-2.4.0-kettle-mapper-TEST: SUCCESS
KSPIKE03-G9-2.4.0-kettle-tasty-emitter-MAIN: SUCCESS
KSPIKE03-G9-2.4.0-kettle-tasty-emitter-TEST: SUCCESS
KSPIKE03-G9-2.4.0-kettle-metadata-frontend-MAIN: SUCCESS
KSPIKE03-G9-2.4.0-kettle-metadata-frontend-TEST: SUCCESS
KSPIKE03-G9-2.4.0-kettle-compiler-plugin-MAIN: SUCCESS
KSPIKE03-G9-2.4.0-kettle-compiler-plugin-TEST: SUCCESS
KSPIKE03-G9-2.4.0-kettle-consumer-MAIN: SUCCESS
KSPIKE03-G9-2.4.0-kettle-consumer-TEST: SUCCESS
KSPIKE03-G9-2.4.0-kettle-consumer-support-MAIN: SUCCESS
KSPIKE03-G9-2.4.0-kettle-consumer-support-TEST: SUCCESS
KSPIKE03-G9-2.4.0-kettle-gradle-plugin-MAIN: SUCCESS
KSPIKE03-G9-2.4.0-kettle-gradle-plugin-TEST: SUCCESS
KSPIKE03-G9-2.4.0-kettle-testkit-MAIN: SUCCESS
KSPIKE03-G9-2.4.0-kettle-testkit-TEST: SUCCESS
KSPIKE03-G9-2.4.0-kettle-runtime-MAIN: NO-SOURCE
KSPIKE03-G9-2.4.0-kettle-runtime-TEST: SUCCESS
KSPIKE03-G9-2.4.0-kettle-coroutines-runtime-MAIN: NO-SOURCE
KSPIKE03-G9-2.4.0-kettle-coroutines-runtime-TEST: NO-SOURCE
KSPIKE03-G9-2.0.21-kettle-util-MAIN: FAILED
KSPIKE03-G9-2.0.21-kettle-util-TEST: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-model-MAIN: SUCCESS
KSPIKE03-G9-2.0.21-kettle-model-TEST: FAILED
KSPIKE03-G9-2.0.21-kettle-mapper-MAIN: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-mapper-TEST: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-tasty-emitter-MAIN: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-tasty-emitter-TEST: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-metadata-frontend-MAIN: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-metadata-frontend-TEST: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-compiler-plugin-MAIN: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-compiler-plugin-TEST: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-consumer-MAIN: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-consumer-TEST: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-consumer-support-MAIN: SUCCESS
KSPIKE03-G9-2.0.21-kettle-consumer-support-TEST: SUCCESS
KSPIKE03-G9-2.0.21-kettle-gradle-plugin-MAIN: FAILED
KSPIKE03-G9-2.0.21-kettle-gradle-plugin-TEST: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-testkit-MAIN: FAILED
KSPIKE03-G9-2.0.21-kettle-testkit-TEST: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-runtime-MAIN: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-runtime-TEST: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-coroutines-runtime-MAIN: NOT-REACHED
KSPIKE03-G9-2.0.21-kettle-coroutines-runtime-TEST: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-util-MAIN: FAILED
KSPIKE03-G9-1.9.25-kettle-util-TEST: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-model-MAIN: SUCCESS
KSPIKE03-G9-1.9.25-kettle-model-TEST: FAILED
KSPIKE03-G9-1.9.25-kettle-mapper-MAIN: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-mapper-TEST: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-tasty-emitter-MAIN: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-tasty-emitter-TEST: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-metadata-frontend-MAIN: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-metadata-frontend-TEST: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-compiler-plugin-MAIN: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-compiler-plugin-TEST: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-consumer-MAIN: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-consumer-TEST: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-consumer-support-MAIN: SUCCESS
KSPIKE03-G9-1.9.25-kettle-consumer-support-TEST: SUCCESS
KSPIKE03-G9-1.9.25-kettle-gradle-plugin-MAIN: FAILED
KSPIKE03-G9-1.9.25-kettle-gradle-plugin-TEST: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-testkit-MAIN: FAILED
KSPIKE03-G9-1.9.25-kettle-testkit-TEST: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-runtime-MAIN: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-runtime-TEST: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-coroutines-runtime-MAIN: NOT-REACHED
KSPIKE03-G9-1.9.25-kettle-coroutines-runtime-TEST: NOT-REACHED
KSPIKE03-GRADLE9-BLOCKS-KGP-2.0.21: no
KSPIKE03-GRADLE9-BLOCKS-KGP-1.9.25: no
```

Both older Kotlin versions fail for the SAME three independent real reasons, at the SAME layer (real Kotlin
source, not Gradle-vs-KGP tooling, with one partial exception): (1) `kettle-util`'s `context(...)`
context-parameters syntax (2.2+-stabilised, unavailable on 1.9.25/2.0.21) -- `kettle-util` is the root of the
main-sourceSet dependency graph, so this single failure blocks `kettle-mapper`/`kettle-tasty-emitter`/
`kettle-metadata-frontend`/`kettle-compiler-plugin`/`kettle-consumer`'s own `compileKotlin` from ever being
reached on either leg; (2) `kettle-model` test sources and `kettle-testkit` main sources' `$$"..."`
multi-dollar string interpolation (2.1+-only), independent of (1); (3) `kettle-gradle-plugin`'s own compile
against Gradle's `gradle-api-9.6.1.jar`, whose `.kotlin_module` metadata version (2.2.0) exceeds what KGP
1.9.25/2.0.21's bundled compiler can read -- the ONE genuine Gradle-vs-KGP tooling interaction, but it
manifests as a per-module `COMPILE-FAILED`, not a whole-build config failure, since `kettle-gradle-plugin` is
the only module compiling against Gradle's own API. `KSPIKE03-GRADLE9-BLOCKS-KGP-{2.0.21,1.9.25}: no` --
Gradle 9.6.1 does NOT block KGP application itself at either older version; `printResolvedVersions`' own
`kettleKotlinGradlePluginStdlib=` line confirms the `-PkotlinVersion` knob genuinely moved the Kotlin Gradle
Plugin on every leg that reached execution.

## SC4 -- K1/K2 IR-shape divergence

> Existing IR-shape-sensitive tests (e.g. `DataClassIrOriginTest`) are run for real against `1.9.x` and
> compared against `2.0.x`/`2.4.x`, with any K1/K2 declaration-origin divergence documented.

## Verdict: MEASURED

From `evidence/74-04-ir-shape-divergence.txt`'s `## Machine-readable` block, quoted verbatim:

```
KSPIKE04-1.9-LEG: L2 1.9.25
KSPIKE04-2.4.0-DataClassIrOriginTest: PASS
KSPIKE04-2.4.0-SimpleEnumAcceptanceTest: PASS
KSPIKE04-2.4.0-MultiFileSealedHierarchyAcceptanceTest: PASS
KSPIKE04-2.4.0-FacadeJvmGroundTruthTest: PASS
KSPIKE04-2.4.0-PluginRegistrarTest: PASS
KSPIKE04-2.0.21-DataClassIrOriginTest: FAIL
KSPIKE04-2.0.21-SimpleEnumAcceptanceTest: FAIL
KSPIKE04-2.0.21-MultiFileSealedHierarchyAcceptanceTest: FAIL
KSPIKE04-2.0.21-FacadeJvmGroundTruthTest: FAIL
KSPIKE04-2.0.21-PluginRegistrarTest: FAIL
KSPIKE04-1.9.x-DataClassIrOriginTest: FAIL
KSPIKE04-1.9.x-SimpleEnumAcceptanceTest: FAIL
KSPIKE04-1.9.x-MultiFileSealedHierarchyAcceptanceTest: FAIL
KSPIKE04-1.9.x-FacadeJvmGroundTruthTest: FAIL
KSPIKE04-1.9.x-PluginRegistrarTest: FAIL
KSPIKE04-2.4.0-DATA-CLASS-SYNTH-ORIGIN: GENERATED_DATA_CLASS_MEMBER
KSPIKE04-2.4.0-USER-OVERRIDE-ORIGIN: DEFINED
KSPIKE04-2.0.21-DATA-CLASS-SYNTH-ORIGIN: GENERATED_DATA_CLASS_MEMBER
KSPIKE04-2.0.21-USER-OVERRIDE-ORIGIN: DEFINED
KSPIKE04-1.9.x-DATA-CLASS-SYNTH-ORIGIN: BLOCKED
KSPIKE04-1.9.x-USER-OVERRIDE-ORIGIN: BLOCKED
KSPIKE04-FULLSUITE-2.4.0-TESTS: 601
KSPIKE04-FULLSUITE-2.4.0-FAILED: 0
KSPIKE04-FULLSUITE-2.4.0-EXCLUDED-FILES: 0
KSPIKE04-FULLSUITE-2.4.0-NEW-VS-BASELINE: none
KSPIKE04-FULLSUITE-2.0.21-TESTS: 550
KSPIKE04-FULLSUITE-2.0.21-FAILED: 524
KSPIKE04-FULLSUITE-2.0.21-EXCLUDED-FILES: 4
KSPIKE04-FULLSUITE-2.0.21-NEW-VS-BASELINE: same 99-class list (baseline had 0 failures)
KSPIKE04-FULLSUITE-1.9.x-TESTS: 536
KSPIKE04-FULLSUITE-1.9.x-FAILED: 514
KSPIKE04-FULLSUITE-1.9.x-EXCLUDED-FILES: 5
KSPIKE04-FULLSUITE-1.9.x-NEW-VS-BASELINE: same 98-class list (baseline had 0 failures)
KSPIKE04-K1-K2-DIVERGENCE: observed
KSPIKE04-DIVERGENCE-SUMMARY: DataClassIrOriginTest's bare Point/Named data-class fixtures (no enum/value-class/JvmStatic/uppercase) reach IR generation cleanly on 2.0.21 (5/7 PASS) but fail to reach IR generation at all on 1.9.25 (1/7 PASS) because 1.9.25's own stdlib-metadata-read ceiling ("expected version is 1.9.0") is narrower than 2.0.21's ("2.0.0"-"2.1.0") and is crossed by ordinary data-class synthesis alone, not only by enum/value-class/JvmStatic/uppercase constructs
```

At full-suite scale (601/550/536 tests on 2.4.0/2.0.21/1.9.x respectively), nearly the ENTIRE suite fails on
both forced-older lines (99/100 classes on 2.0.21, 98/99 on 1.9.x) -- but every one of the combined 1038
failures was regex-classified against real JUnit messages and 0 are a genuine `UNCLEAN-API-FAILURE`, 0 are a
genuine behavioural `ASSERTION` divergence; 100% match the SAME classpath/metadata-ceiling root cause SC2
measured. Beneath that shared ceiling, one real, narrower K1-vs-K2 divergence IS measured
(`KSPIKE04-K1-K2-DIVERGENCE: observed`): 1.9.25's own stdlib-metadata-read ceiling is crossed by ordinary bare
`data class` synthesis alone (no enum/value-class/`JvmStatic`/`uppercase()` needed), while 2.0.21's wider
ceiling tolerates those same bare fixtures -- confirmed by an ad hoc, uncommitted diagnostic isolating the
bare fixture alone, reproducing the identical `"expected version is 1.9.0"` message.

## SC5 -- written GO/NO-GO/ADJUST-SCOPE verdict document

> A written GO/NO-GO/ADJUST-SCOPE verdict document exists, explicitly naming Phase 76's actual required
> scope (kctfork-pinning only vs. kctfork-pinning + per-Kotlin-major source variants).

## Verdict: MEASURED

This document is that artifact. See `## Overall verdict` and `## Phase 76 scope` below for the rule-derived
call and Phase 76's actual named scope.

## Overall verdict

Applying the plan's own explicit decision rule, step by step, against the keys quoted above:

**Line status** (per Kotlin line L in {1.9, 2.0}; the 1.9 leg uses `KSPIKE04-1.9-LEG`'s compiler, L2 1.9.25):
`KSPIKE02-1.9-LINE-DIFFERENTIAL: FAIL` and `KSPIKE02-2.0-LINE-DIFFERENTIAL: FAIL` (both quoted in SC2 above)
trigger the rule's `dropped iff ... the differential is FAIL` branch directly -- this branch short-circuits
on FAIL alone, independent of `KSPIKE01-COMPAT-*-REACHED-GREEN` or `KSPIKE04-FULLSUITE-*-NEW-VS-BASELINE`'s
own values. **Both lines are `dropped`.**

**PHASE76-SCOPE:** `KSPIKE01-API-2.0.21-COMPILE: FAILED` and `KSPIKE01-API-1.9.25-COMPILE: FAILED` rule out
`kctfork-pinning-only` (requires both `SUCCESS`). `KSPIKE01-SINGLE-SOURCE-VIABLE: no` rules out
`+single-source-compat-rewrite` and selects `kctfork-pinning+per-major-source-variants`. `KSPIKE04-K1-K2-
DIVERGENCE: observed` appends `+k1-behavioural-handling`.

**KSPIKE-VERDICT:** both lines `dropped` satisfies the rule's own first clause, `NO-GO iff both lines are
dropped`, exactly. **NO-GO.**

```
KSPIKE-VERDICT: NO-GO
PHASE76-SCOPE: kctfork-pinning+per-major-source-variants+k1-behavioural-handling
PHASE76-LINE-1.9: dropped
PHASE76-LINE-2.0: dropped
KCTFORK-PAIRING-1.9: none
KCTFORK-PAIRING-2.0: none
KCTFORK-PAIRING-2.4: 0.13.0 with 2.4.0 (current pin; 0.14.0/2.4.20 NOT measured by this phase)
PHASE75-IMPACT: kettle-util's context(...) params and kettle-model/kettle-testkit's $$ multi-dollar interpolation (both 2.1+-only) block most of the module graph at 1.9.25/2.0.21 under matching KGP -- Phase 75's 6-leg CI matrix needs per-leg source variants or module exclusion for kettle-util/kettle-model-test/kettle-testkit on those two lines (see evidence/74-02-module-graph-lockstep.txt)
PHASE77-IMPACT: kettle-gradle-plugin cannot compile against Gradle 9.6.1 with KGP 1.9.25/2.0.21 regardless of Kettle's own source (Gradle's own API jar ships metadata newer than those KGP lines' bundled compiler can read) -- Phase 77 should route this as a hard per-module ceiling to document/exclude, not a fixable source issue (see evidence/74-02-module-graph-lockstep.txt)
```

**NO-GO, honestly explained -- this is not a verdict that Kettle can never support older Kotlin lines.** Every
genuine API-shape question this phase set out to measure came back answerable, and mostly fixable: 74-01's
compat patches are small and real (2 files/16 lines for 2.0.21, 3 files/18 lines for 1.9.25, both
javap-verified and independently reaching a green compile), 74-02's three module-graph breaks are each
independently diagnosed and scoped, and 74-03's kctfork pairings are proven clean in isolation (the cross-major
control's clean `NoSuchMethodError` is the only genuine kctfork-API-shape failure measured anywhere in this
phase). What forces the rule's own `NO-GO` branch is a FOURTH, deeper problem SC2's differential PASS/FAIL
check exposes, one that neither of ROADMAP Phase 76 SC2's two anticipated branches (kctfork-pinning-only /
+per-major-source-variants) was ever scoped to fix: `KettleCompilation.run`'s `inheritClassPath=true` ties
every forced-older-compiler leg to the repo's own `2.4.0`-compiled `kotlin-stdlib`, a ceiling confirmed to
recur at full-suite scale by 74-04 (99/100 and 98/99 classes), and 74-03's own key-decision explicitly declined
to attempt routing around it ("that would be an architectural change to the measurement apparatus itself").
Until that ceiling is solved -- e.g., not inheriting the host classpath and supplying a version-matched
`kotlin-stdlib` explicitly to the older in-process compiler -- adding per-major source variants to
`kettle-compiler-plugin`'s own `src/main` (closing 74-01's gap) will NOT, by itself, make KPLUG-03's
differential suite pass at 1.9.x/2.0.x: it would still hit the SAME classpath/metadata-ceiling `COMPILE`
failure this phase measured on every paired leg, every time.

## Phase 76 scope

Per this verdict, Phase 76's actual required scope is **three** things, not the two ROADMAP's own SC2
anticipated:

1. **kctfork matrix-indexing (KPLUG-01).** Use the pairings PROVEN clean in isolation -- `0.4.1` for `1.9.x`
   (natural `1.9.23`, forcing to `1.9.25` confirmed clean: `KSPIKE02-FORCE-1.9.23-TO-1.9.25-CLEAN: yes`),
   `0.6.0` for `2.0.21` -- not the `KCTFORK-PAIRING-{1.9,2.0}: none` recorded above, which reflects "no pairing
   reached a full green differential end to end," not "no viable kctfork pairing." The per-line pinning
   mechanism itself (`gradle/libs.versions.toml` becoming matrix-indexed) is unaffected by the NO-GO.
2. **Per-Kotlin-major source variants for `kettle-compiler-plugin`'s own `src/main` (KPLUG-02)**, scoped
   exactly to 74-01's measured, javap-verified patch diffstats: the `IrFunction.parameters`/`IrParameterKind`
   family (KT-68003), the `pluginId` override-direction flip, and the `MESSAGE_COLLECTOR_KEY` qualifier
   (`CLIConfigurationKeys` on 1.9.25 vs. `CommonConfigurationKeys` from 2.0.21 on) -- 2 files/16 lines for
   2.0.21, 3 files/18 lines for 1.9.25 (a strict superset), no speculative generalization beyond these three
   measured symbol families.
3. **A NEW, previously-unscoped fix for the `inheritClassPath`/stdlib-version ceiling itself** -- UNMEASURED
   by Phase 74 (no candidate fix was attempted or verified by any of the four plans). Without this, (1) and
   (2) are necessary but measured-insufficient to reach a passing differential suite on either older line;
   KPLUG-03's "runs and passes against all three target Kotlin lines" cannot be satisfied by (1)+(2) alone.
   Candidate directions (not evaluated here): construct the forced-older in-process compiler's classpath
   explicitly (not `inheritClassPath`), supplying a version-matched `kotlin-stdlib` rather than the repo's own
   `2.4.0` jar; or drive the older-line acceptance tests via a real out-of-process `kotlinc` CLI invocation
   instead of in-process kctfork (per `PITFALLS.md` Pitfall 4's own original "how to avoid" recommendation,
   which this phase's measurement now independently reinforces for a different, additional reason).
4. **The excluded test files are unresolved, not merely "handled."** `KSPIKE04-FULLSUITE-2.0.21-EXCLUDED-FILES:
   4`, `KSPIKE04-FULLSUITE-1.9.x-EXCLUDED-FILES: 5` (plus 74-03's own 4-5 non-protected test files deleted per
   leg to reach a compiling test source set) must be investigated and restored as part of Phase 76's own work,
   not left silently excluded.
5. **`KSPIKE04-K1-K2-DIVERGENCE: observed`** needs its own disclosed, distinct handling path: 1.9.25's own
   narrower stdlib-metadata-read ceiling (crossed by ordinary bare data classes alone) is a real risk beyond
   the shared ceiling fix in (3) -- whether solving (3) generally also resolves this narrower 1.9.x-specific
   threshold is itself unmeasured by this phase and should be re-verified once (3) lands.
6. **Out of Phase 76's own compiler-plugin-scoped mandate, but a hard precondition for Phase 75/77's full-matrix
   success criteria:** 74-02's three module-graph breaks (`kettle-util`, `kettle-model`-test/`kettle-testkit`,
   `kettle-gradle-plugin`) are NOT `kettle-compiler-plugin` issues and are not this phase's or Phase 76's job to
   fix -- see `PHASE75-IMPACT`/`PHASE77-IMPACT` above, routed forward explicitly.

## New findings

1. **Pitfall 4 (`.planning/research/PITFALLS.md`) is partially corrected, not merely confirmed.** It predicted
   "classpath conflicts, `NoSuchMethodError`, or other internal-API-shape failures" when forcing kctfork past
   its native range. That prediction is confirmed EXACTLY by the cross-major control (`CTL`:
   `NoSuchMethodError`) -- but it is NOT the dominant story for the two documented-correct, in-range pairings
   (L1/L2/L3), whose real, newly-surfaced blocker (`inheritClassPath=true` + the repo's own `2.4.0` stdlib) is
   a measurement-apparatus/classpath-inheritance issue, not a kctfork-compiler-API-shape issue at all. Pitfall
   4's own "how to avoid" (drive version-varying legs via real out-of-process `kotlinc`, not in-process
   kctfork) turns out to be the right-shaped fix for a DIFFERENT reason than originally stated.
2. **Three new, independent module-graph-level source breaks (74-02), entirely unrelated to kctfork or
   `kettle-compiler-plugin`'s own IR API:** `kettle-util`'s `context(...)` parameters, `kettle-model`/
   `kettle-testkit`'s multi-dollar string interpolation, `kettle-gradle-plugin`'s Gradle-9.6.1-API-jar-metadata
   mismatch. ROADMAP SC1's own literal command never even reaches `kettle-compiler-plugin`'s own compile step
   today, a finding no prior research pass surfaced.
3. **Gradle 9.6.1 does NOT block KGP 1.9.25/2.0.21 application at the configuration layer**
   (`KSPIKE03-GRADLE9-BLOCKS-KGP-{2.0.21,1.9.25}: no`) -- a corrected, stronger-than-worried-about finding;
   every failure measured is a genuine Kotlin-source or classpath-metadata issue, not a Gradle-vs-KGP tooling
   failure.
4. **A genuine, narrower K1-vs-K2 divergence beneath the shared ceiling** (`KSPIKE04-K1-K2-DIVERGENCE:
   observed`): 1.9.25's own stdlib-metadata-read ceiling is crossed by ordinary bare data-class synthesis
   alone, not only by richer constructs -- a stricter threshold than 2.0.21's, not anticipated by prior
   research.
5. **The single-source viability question got a clean, confident "no"** (`KSPIKE01-SINGLE-SOURCE-VIABLE: no`)
   -- not a deprecation-only story; the pre-unification `IrFunction` accessors are genuinely ABSENT (not
   merely deprecated) on `2.4.0`, confirmed via `javap` against the real jar's constant pool.

## HTTP 429 signal

```
KSPIKE01-HTTP-429-OBSERVED: no
KSPIKE03-HTTP-429-OBSERVED: no
KSPIKE02-HTTP-429-OBSERVED: no
```

(`KSPIKE01-*` is 74-01's own prefix, `KSPIKE03-*` is 74-02's own prefix, `KSPIKE02-*` is 74-03's own prefix --
each plan's machine-readable block keeps the prefix assigned at requirements-definition time, not necessarily
matching its own plan number.) 74-04 recorded no separate `HTTP-429-OBSERVED` key: it reused 74-03's own
already-resolved worktree and coordinates, performing no new network dependency resolution. Zero HTTP 429s
observed across all four plans' real `./gradlew`/kctfork invocations in this phase.

## What this does NOT claim

- kctfork `0.14.0`/Kotlin `2.4.20` untested -- this phase measured `0.13.0`/`2.4.0` (the current pin) and
  `0.4.1`/`0.6.0` against `1.9.x`/`2.0.21` only.
- K2-on-1.9 via `-language-version 2.0` untested -- not attempted by any plan in this phase.
- Excluded test files (74-03: 4-5 per leg; 74-04: 4 on `2.0.21`, 5 on `1.9.x`) are unmeasured on their legs --
  they were deleted to reach a compiling test source set, never run and never asserted against.
- The scratch Gradle downgrade mentioned in 74-02 is a measurement device that was never actually needed
  (`KSPIKE03-SCRATCH-NEEDED: no`), not a proposal.
- KGP `2.4.0` compiling against a `1.9.25`/`2.0.21` compiler jar (this phase's own forced-coordinate
  measurement technique) is NOT the deployment shape Phase 76 will ship -- a real per-Kotlin-major source
  variant build will run matching KGP+compiler+stdlib together, which this phase deliberately did NOT measure
  (74-01/74-03 isolate ONE axis at a time precisely so each axis's own failure could be attributed cleanly).
- No fix for the `inheritClassPath`/stdlib-metadata-ceiling finding was attempted or verified anywhere in this
  phase -- it is reported purely as a measured blocker to route forward, per 74-03's own explicit decision not
  to work around it.
- Every fact in this verdict is pinned to this phase's own base commits (`bc12f269` for 74-01/74-02,
  `ee1428bc` for 74-03, `6223387a` for 74-04, per each evidence file's own `BASE-COMMIT` line) on one capture
  host (Gradle 9.6.1, JDK 21, `macos`) -- it says nothing about any other Kotlin/Gradle/host-architecture
  combination.

## Addendum (2026-10-08, after this document was written): SC3's relevance corrected, not its facts

SC3's module-graph census (`kettle-util`/`kettle-model`/`kettle-testkit`/`kettle-gradle-plugin` failing to
compile under KGP `1.9.25`/`2.0.21`) remains **measured fact** -- nothing here disputes it. What changed is
whether it matters: a user-identified architecture correction (recorded in `.planning/ROADMAP.md`'s Phase 75
and 77 sections, commit `ac4f3e28`) established that the Kotlin-version matrix tests which `kotlinc`
produced the Kotlin **input** being derived, not which Kotlin Gradle Plugin version builds Kettle's own
tool -- Kettle's own modules always build with Kettle's own current/latest pinned Kotlin version. SC3's
finding is therefore **informational, not an action item** for any phase: those four modules never build
under KGP `1.9.25`/`2.0.21` at all, so there is nothing there to fix, exclude, or route around. SC1/SC2/SC4's
findings about `kettle-compiler-plugin` itself are UNAFFECTED by this correction -- that module's own compiled
bytecode genuinely is loaded into a live, specific-version compiler process (via kctfork in tests, or a real
consumer's own KGP in production), so its multi-version coupling remains real and Phase 76's scope stands.
