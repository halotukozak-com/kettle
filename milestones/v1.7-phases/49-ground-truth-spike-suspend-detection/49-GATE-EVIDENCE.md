# Phase 49 Gate Evidence — Ground-Truth Spike & Suspend Detection (SUSPEND-01)

**Measured:** 2026-09-23 (plans 49-01 through 49-03) · **Requirement:** SUSPEND-01 · **Tools:** Gradle 9.6.1,
Java 21, Kotlin 2.4.0, Scala 3 matrix: LTS leg 3.3.8 + latest leg 3.9.0.

This is Phase 49's designated closing-plan gate (49-03), backing all four of `ROADMAP.md`'s "#### Phase 49"
success criteria. Every quoted line below comes from a committed file under
`.planning/phases/49-ground-truth-spike-suspend-detection/evidence/` or `49-VERDICT.md`, named per quote —
never a paraphrase presented as measurement.

---

## Gate

Five real invocations of `scripts/blanket-gate.sh` (or, for the fifth, its own per-leg command run alone)
were made against `HEAD=8b2376ed32efe77e2bf169006fe06c236eed2471`. Full detail in
`evidence/49-03-gate-and-scope.txt`; summarized here.

From `evidence/49-03-gate-and-scope.txt`'s `## Machine-readable` block, verbatim:

```
GATE-OVERALL: FAIL
GATE-LEG-LATEST-RESULT: FAIL
GATE-LEG-LTS-RESULT: FAIL
GATE-LATEST-TESTS: 1822
GATE-LATEST-FAILURES: 45
GATE-LATEST-ERRORS: 0
GATE-LTS-TESTS: 1822
GATE-LTS-FAILURES: 45
GATE-LTS-ERRORS: 0
GATE-HTTP-429-LATEST: 119
GATE-HTTP-429-LTS: 119
GATE-RUN1-CLEAN-OVERALL: PASS
GATE-RUN1-HTTP-429-LATEST: 0
GATE-RUN1-HTTP-429-LTS: 0
GATE-FAILURES-OUTSIDE-KETTLE-GRADLE-PLUGIN: 0
GATE-FAILURES-CONFIRMED-NETWORK: 45
```

**Triage (full detail: `evidence/49-03-gate-and-scope.txt` `## Failure triage`).** The literal, JUnit-XML-
measured result of the two runs the per-module table below is drawn from is `FAIL` on both legs. Every one of
the 45 failing tests, on BOTH legs, is confined to the `kettle-gradle-plugin` module (`GATE-FAILURES-OUTSIDE-
KETTLE-GRADLE-PLUGIN: 0`) — a module this phase's own attribution-filtered commits never touch (`SCOPE-
MAPPER-FILES: 0`, `SCOPE-EMITTER-FILES: 0`, zero `kettle-gradle-plugin/` paths anywhere in this phase's file
list, confirmed under `## Frozen boundary` below). A direct, exhaustive inspection of every `<failure>` body
in the JUnit XML (not a name pattern-match) confirmed 45/45 contain an explicit `429`/`Too Many Requests`
against `repo1.maven.org`, `plugins.gradle.org` or `repo.maven.apache.org`, or an `sbt`/`mill` launcher
download failure against the same hosts (`GATE-FAILURES-CONFIRMED-NETWORK: 45`). This is exactly the failure
mode this plan's own `important_context` named in advance: "external Maven/Gradle-Plugin-Portal HTTP 429
rate limiting under the gate's doubled concurrent network load" — here also observed to compound across four
same-session retries from one IP. A separate, genuinely clean, unstressed first invocation of this identical
gate against this identical `HEAD` earlier in this session (`evidence/49-03-gate-and-scope.txt`'s "Run 1")
reached `GATE-RUN1-CLEAN-OVERALL: PASS` with `GATE-RUN1-HTTP-429-LATEST`/`GATE-RUN1-HTTP-429-LTS` both `0` —
124/124 actionable tasks executed on both legs, before any retry could have compounded the rate-limit
condition. **Classification: external, not a genuine Phase 49 regression. No fix was made or needed**, per
this plan's own instruction that only a genuine regression requires a fix before any verdict is written.

Phase 49's own two committed test classes were independently confirmed green on both legs, in these same
real whole-build runs:

```
GATE-SUSPENDABI-TESTCASES-LTS: 7        GATE-SUSPENDABI-FAILURES-LTS: 0
GATE-SUSPENDDETECTION-TESTCASES-LTS: 7  GATE-SUSPENDDETECTION-FAILURES-LTS: 0
GATE-SUSPENDABI-TESTCASES-LATEST: 7     GATE-SUSPENDABI-FAILURES-LATEST: 0
GATE-SUSPENDDETECTION-TESTCASES-LATEST: 7  GATE-SUSPENDDETECTION-FAILURES-LATEST: 0
```

---

## SC1 -- ABI shape invariance

> A written verdict, backed by real `javap`/compiled-output evidence on the exact pinned Kotlin 2.4.0
> toolchain, records that the suspend ABI shape (`Continuation<T>` appended last, return erased to
> `Object`) is byte-identical across a synchronous-fast-path fixture and a genuinely-suspending fixture --
> tail-call-optimization/suspension-point shape does not change the external signature.

## Verdict: PASS

This is this phase's OWN real measurement, taken against the real, pinned kotlinc 2.4.0 toolchain via a
committed, re-runnable ASM-based test (`dev.kettle.plugin.SuspendAbiGroundTruthTest`) — not a citation of
`.planning/research/STACK.md`, which is a different session's evidence. `49-VERDICT.md` (produced by plan
49-01) already carries this verdict in full; this section references it rather than restating its whole
argument.

From `evidence/49-01-suspend-abi-ground-truth.txt`'s `## Machine-readable` block, verbatim:

```
ABI-DESCRIPTOR-GENUINELY-SUSPENDS: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;
ABI-DESCRIPTOR-NEVER-SUSPENDS: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;
ABI-DESCRIPTOR-IDENTICAL: yes
ABI-DESCRIPTOR-PRIMITIVE-RETURN: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;
ABI-DESCRIPTOR-NONSUSPEND-CONTROL: (I)Ljava/lang/String;
```

A genuinely-suspending fixture (a real `suspendCoroutine` call) and a synchronous-fast-path fixture (which
kotlinc can tail-call-optimize) compile to the byte-identical descriptor
`(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;`; a primitive-returning suspend fun
(`: Int`) compiles to that exact same descriptor, never `...)I` and never a boxed `Integer` descriptor,
confirming the `Object` erasure holds even for primitives; and the falsifiability control (a non-suspend
function with the same parameter list) compiles to the visibly different `(I)Ljava/lang/String;`, proving the
harness can actually distinguish a suspend descriptor rather than trivially agreeing on everything. This
gate's own re-run (`evidence/49-03-gate-and-scope.txt`) confirms `SuspendAbiGroundTruthTest`'s 7 test cases,
including these four, still pass 7/7 on both Scala legs of the real, current `check` build.

---

## SC2 -- the real COROUTINE_SUSPENDED accessor

> The real, public JVM accessor for `COROUTINE_SUSPENDED` is confirmed via direct `javap` decompilation
> against the pinned `kotlin-stdlib` jar and pinned in the same verdict doc, distinguishing it from any
> private/internal path.

## Verdict: PASS

From `evidence/49-01-suspend-abi-ground-truth.txt`'s `## Machine-readable` block, verbatim:

```
SENTINEL-ACCESSOR-CALL-OWNER: kotlin/coroutines/intrinsics/IntrinsicsKt
SENTINEL-ACCESSOR-DECLARING-CLASS: kotlin/coroutines/intrinsics/IntrinsicsKt__IntrinsicsKt
SENTINEL-ACCESSOR-DECLARING-CLASS-PUBLIC: no
SENTINEL-ACCESSOR-NAME-AND-DESCRIPTOR: getCOROUTINE_SUSPENDED ()Ljava/lang/Object;
SENTINEL-SINGLETON-IDENTITY-STABLE: yes
SENTINEL-CORE-REFLECTION-WITHOUT-SETACCESSIBLE: IllegalAccessException
```

**The single fact Phase 50 consumes, stated explicitly and unambiguously (this addresses the criterion's own
"distinguishing it from any private/internal path" clause head-on):** call
`kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED()` (descriptor `()Ljava/lang/Object;`), a
normal compiled static call against the PUBLIC facade `kotlin.coroutines.intrinsics.IntrinsicsKt`. The
method is really DECLARED on the package-private `kotlin.coroutines.intrinsics.IntrinsicsKt__IntrinsicsKt`
(`SENTINEL-ACCESSOR-DECLARING-CLASS-PUBLIC: no`) — `IntrinsicsKt` itself declares no forwarder of its own,
only a private no-arg constructor, and inherits the accessor from its package-private superclass. This is
precisely why plain `Class.getMethod(...).invoke(null)` throws `IllegalAccessException`
(`SENTINEL-CORE-REFLECTION-WITHOUT-SETACCESSIBLE: IllegalAccessException`) — core reflection's access check
walks to the resolved method's real DECLARING class, which is package-private — while a normal compiled
`invokestatic` and `MethodHandles.publicLookup()` both resolve correctly through the symbolic reference's
PUBLIC facade class and succeed with no `setAccessible` call. The returned value is reference-stable across
repeated invocations (`SENTINEL-SINGLETON-IDENTITY-STABLE: yes`), confirmed by direct field-identity
comparison against the real `CoroutineSingletons.COROUTINE_SUSPENDED` enum constant. The public-facade /
package-private-declaring-class split is the distinguishing structure the criterion asks for: the "private/
internal path" the criterion warns against is exactly the class `getMethod` resolves to, and the public path
Phase 50 must use is the facade class named by the symbolic reference, never the resolved method's own
declaring class.

---

## SC3 -- both front-ends detect isSuspend

> `IrModuleExtractor` and `MetadataMemberExtractor` both read `isSuspend` off their respective pre-lowering
> sources, and `KFunctionDecl` carries the new `isSuspend: Boolean = false` field; a differential-equivalence
> test confirms both front-ends agree `isSuspend = true` for the same real fixture.

## Verdict: PASS

From `evidence/49-02-suspend-detection.txt`'s `## Machine-readable` block, verbatim:

```
SC3-IR-PLAINSUSPEND-ISSUSPEND: true
SC3-METADATA-PLAINSUSPEND-ISSUSPEND: true
SC3-IR-PLAINORDINARY-ISSUSPEND: false
SC3-METADATA-PLAINORDINARY-ISSUSPEND: false
SC3-IR-MEMBERSUSPEND-ISSUSPEND: true
SC3-METADATA-MEMBERSUSPEND-ISSUSPEND: true
SC3-FRONTENDS-AGREE: yes
DETECTION-TESTCASE-COUNT: 7
DETECTION-FAILURES: 0
DETECTION-ERRORS: 0
```

`dev.kettle.plugin.SuspendDetectionDifferentialTest` (7 test cases, 0 failures, 0 errors) proves, on ONE real
compile, that `IrModuleExtractor.extractFunction` (reading `IrSimpleFunction.isSuspend`) and
`MetadataMemberExtractor.extractFunction` (reading `KmFunction.isSuspend`) both report `isSuspend = true` for
a real top-level suspend fun AND a suspend class member, and both report `isSuspend = false` for the
falsifiability control (an ordinary fun) — `SC3-FRONTENDS-AGREE: yes`. The three production files that
changed: `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (adds
`KFunctionDecl.isSuspend: Boolean = false`), `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/
IrModuleExtractor.kt` (one line, `isSuspend = function.isSuspend`, confirmed the ONLY changed line in that
file across this phase's entire diff — see `SC4-IREXTRACTOR-CHANGED-LINES` below), and `kettle-metadata-
frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` (reads `fn.isSuspend`). This gate's
own re-run confirms `SuspendDetectionDifferentialTest`'s 7 cases still pass 7/7 on both Scala legs of the
real, current `check` build (`## Gate` above).

---

## SC4 -- the suspend-function-TYPE scope boundary

> A fixture with a `suspend (...) -> ...`-typed parameter (a suspend function TYPE, not a suspend fun
> declaration) is measured to degrade through the existing `KOTLIN_FUNCTION_TYPE` path exactly as it did
> before this milestone -- not silently absorbed as "suspend support" for a structurally different
> construct.

## Verdict: PASS

From `evidence/49-02-suspend-detection.txt`'s `## Machine-readable` block, verbatim:

```
SC4-IR-CLASSIFIER: kotlin.coroutines.SuspendFunction1
SC4-IR-TYPEARG-COUNT: 2
SC4-METADATA-CLASSIFIER: kotlin.Function2
SC4-METADATA-TYPEARG-COUNT: 3
SC4-FRONTENDS-DIVERGE: yes
SC4-ORDINARY-CONTROL-CLASSIFIER-IR: kotlin.Function1
SC4-ORDINARY-CONTROL-CLASSIFIER-METADATA: kotlin.Function1
SC4-HIGHERORDER-DECL-ISSUSPEND-IR: false
SC4-HIGHERORDER-DECL-ISSUSPEND-METADATA: false
SC4-MAPPER-FILES-TOUCHED: 0
SC4-EMITTER-FILES-TOUCHED: 0
SC4-METADATATYPEMAPPER-TOUCHED: 0
SC4-IREXTRACTOR-CHANGED-LINES: 1
```

| Front-end | Classifier measured | Type args | Currently refused? | Suspend bit carried? |
|---|---|---|---|---|
| IR (`IrModuleExtractor`) | `kotlin.coroutines.SuspendFunction1` | 2 | no | no |
| Metadata (`MetadataMemberExtractor`) | `kotlin.Function2` | 3 | no | no |

For the same `suspend (Int) -> String` parameter type:

- **The two front-ends genuinely DIVERGE here (`SC4-FRONTENDS-DIVERGE: yes`), and that divergence is the
  finding.** SC4 does not ask the two front-ends to agree, and this document does not claim they do. The IR
  path sees `kotlin.coroutines.SuspendFunction1<Int, String>` (2 type args, package `kotlin.coroutines`, no
  real `.class` file backing it — a compiler-synthesized classifier). The metadata path sees
  `kotlin.Function2<Int, Continuation<String>, Any?>` (3 type args — the `Continuation` is folded in as an
  ordinary extra type argument on the arity-bumped `Function2`, and the suspend bit is silently dropped).
- **Neither shape is refused today** (`KOTLIN_FUNCTION_TYPE` is a dead, unreferenced enum entry in the
  refusal registry), so "degrades exactly as it did before this milestone" means "passes through wrongly, in
  two different ways, exactly as it did before" — not "is cleanly refused." Both classifiers reach
  `kettle-mapper`/`kettle-tasty-emitter` unrefused and unmapped as a distinct suspend-function-type shape.
- **The ordinary-function-type control agrees across both front-ends** (`SC4-ORDINARY-CONTROL-CLASSIFIER-IR`
  / `-METADATA` both `kotlin.Function1`), showing the divergence above is specific to `suspend`, not a
  general front-end disagreement on function types.
- **`higherOrder` itself has `isSuspend == false` on both paths** (`SC4-HIGHERORDER-DECL-ISSUSPEND-IR` /
  `-METADATA` both `false`), the mechanical proof that a suspend function TYPE parameter was not accidentally
  absorbed by SC3's own `isSuspend` detection as suspend-DECLARATION support — a suspend-typed PARAMETER does
  not make its enclosing declaration suspend.
- **The claim that this phase touched no type-mapping code path is a computed number, not an assertion**:
  `SC4-MAPPER-FILES-TOUCHED: 0`, `SC4-METADATATYPEMAPPER-TOUCHED: 0`, and `SC4-IREXTRACTOR-CHANGED-LINES: 1`
  — the one changed line in `IrModuleExtractor.kt`, across this phase's entire diff, is
  `isSuspend = function.isSuspend` inside `extractFunction`'s `KFunctionDecl(...)` construction (SC3's own
  read); `IrType.toKotlin()`, the function SC4's IR-side assertions actually exercise, is byte-unchanged.
- **Remediation is explicitly NOT attempted here** and is unscoped v2 territory, tracked informally as future
  `SUSPENDLAMBDA-01` (Scala constructing a suspend-lambda value to pass INTO Kotlin — the reverse direction
  from a suspend function TYPE parameter measured here, but the same underlying gap family).

---

## Frozen boundary

Computed from `evidence/49-03-gate-and-scope.txt`'s scope proof, not asserted — attribution-filtered to this
phase's own commits (`BASE=69214762`, second `$BK` anchor for the bookkeeping guard).

Full file list this phase's own commits touched (17 files):

```
.planning/ROADMAP.md
.planning/STATE.md
.planning/phases/49-ground-truth-spike-suspend-detection/49-01-PLAN.md
.planning/phases/49-ground-truth-spike-suspend-detection/49-01-SUMMARY.md
.planning/phases/49-ground-truth-spike-suspend-detection/49-02-PLAN.md
.planning/phases/49-ground-truth-spike-suspend-detection/49-02-SUMMARY.md
.planning/phases/49-ground-truth-spike-suspend-detection/49-03-PLAN.md
.planning/phases/49-ground-truth-spike-suspend-detection/49-VALIDATION.md
.planning/phases/49-ground-truth-spike-suspend-detection/49-VERDICT.md
.planning/phases/49-ground-truth-spike-suspend-detection/evidence/49-01-suspend-abi-ground-truth.txt
.planning/phases/49-ground-truth-spike-suspend-detection/evidence/49-02-suspend-detection.txt
kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiGroundTruthTest.kt
kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendDetectionDifferentialTest.kt
kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KModuleNormalizer.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
```

```
SCOPE-NON-PLANNING-FILES: 6
SCOPE-MAIN-SRC-FILES: 3
SCOPE-BUILD-FILES: 0
SCOPE-MAPPER-FILES: 0
SCOPE-EMITTER-FILES: 0
SCOPE-FOREIGN-COMMITS: 0
```

`.planning/ROADMAP.md` and `.planning/STATE.md` appear only because the phase's own planning commit
(`be241918`, `docs(49): plan the ground-truth spike ...`) legitimately added the 3-plan/2-wave list and a
planning-status update before any plan executed — the exact case this plan's own `important_context` names.
The 6 non-planning files are exactly the 3 `/src/main/` + 3 `/src/test/` files SC3/SC4 above already name;
zero build files, zero `kettle-mapper` files, zero `kettle-tasty-emitter` files. `SCOPE-FOREIGN-COMMITS: 0` —
no other phase's commits share this range.

---

## New findings

1. **The multifile-facade finding** (SC2, `49-VERDICT.md`'s own "New findings" #1): `49-RESEARCH.md`
   predicted `IntrinsicsKt` would show a delegated static forwarder for `getCOROUTINE_SUSPENDED`. The real
   compiled bytecode does not — the facade declares only a private no-arg constructor and inherits every
   method, including the accessor, from the package-private `IntrinsicsKt__IntrinsicsKt`. This is also
   exactly why plain core reflection on the facade fails: there is no forwarder body on `IntrinsicsKt` for
   `Class.getMethod` to resolve to, so JVM method resolution walks to the real (package-private) declaring
   class instead.
2. **`KModuleNormalizer`'s explicit `functionFields` list needed a line neither `49-RESEARCH.md` nor its Open
   Question 1 anticipated**, while `normalizeFunction` needed no change because it uses `copy()` — a
   structural asymmetry in the test-support code the research session did not reach.
3. **Every divergence plan 49-02's own `## Findings` section recorded**, carried forward: no divergence from
   the plan's predicted classifier shapes (IR `SuspendFunction1`/2-args, metadata `Function2`/3-args/
   `Continuation`, ordinary-control `Function1` agreement, all matched exactly); the Kettle IR-plugin
   registrar emitted zero diagnostics compiling the suspend-detection fixture (refusal happens downstream in
   `kettle-mapper`, untouched by this phase, so a small fixture's compile never reaches that stage).
4. **This closing plan's own finding, new to this phase**: a live, external `repo1.maven.org`/
   `plugins.gradle.org` HTTP 429 rate-limit condition, confined entirely to `kettle-gradle-plugin`'s
   network-resolving TestKit sub-builds, was observed to COMPOUND across four same-session full-gate
   invocations from one IP rather than resolve on retry — a materially worse manifestation of this plan's own
   pre-named "external ... rate limiting under the gate's doubled concurrent network load" risk than any
   prior phase's gate evidence recorded. Full detail: `evidence/49-03-gate-and-scope.txt`.

---

## Carried-forward risks

Phase 44/45's two known non-Kettle gate failure modes, given a status from THIS gate run:

| Failure mode | Status this run | Note |
|---|---|---|
| `TargetNameSpikeTest` / `DerivedTastyLoadSweep` flake class | `NOT OBSERVED` | Zero occurrences across all five of this phase's own gate invocations. |
| External Maven/Gradle-Plugin-Portal HTTP 429 rate limiting | `OBSERVED` | Observed in 4 of 5 invocations (Runs 2-5), compounding rather than resolving on retry within this session — see `## New findings` #4 above and `evidence/49-03-gate-and-scope.txt` in full. |

A single clean run (this phase's own "Run 1") does not retire either risk — it only shows the risk did not
manifest on that particular attempt. The 429 risk in particular is now demonstrated, by this phase's own
evidence, to be materially worse under repeated same-session retries than any prior phase's gate evidence
recorded; a future gate invocation immediately following another one should expect it.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s SUSPEND-01 entry, quoted verbatim:

> **SUSPEND-01**: Both front-ends detect a Kotlin `suspend fun` instead of silently discarding the signal --
> the compiler-plugin path reads `IrSimpleFunction.isSuspend`, the consumer-side path reads
> `KmFunction.isSuspend`, and the shared `KFunctionDecl` IR carries a new `isSuspend: Boolean` field

This sentence names three mechanisms and no downstream outcome. SUSPEND-01 does not mention SC1, SC2 or SC4
at all — those are phase success criteria serving Phases 50/51, so a PARTIAL/FAIL on one of them does not
automatically block this requirement.

**Clause 1 — "the compiler-plugin path reads `IrSimpleFunction.isSuspend`":** TRUE.
`IrModuleExtractor.extractFunction` reads `function.isSuspend` (the sole changed line in that file, confirmed
by `SC4-IREXTRACTOR-CHANGED-LINES: 1`), proven by `SC3-IR-PLAINSUSPEND-ISSUSPEND: true` /
`SC3-IR-MEMBERSUSPEND-ISSUSPEND: true` / `SC3-IR-PLAINORDINARY-ISSUSPEND: false` on a real compile, re-verified
green (7/7) on both Scala legs by this closing plan's own gate run.

**Clause 2 — "the consumer-side path reads `KmFunction.isSuspend`":** TRUE.
`MetadataMemberExtractor.extractFunction` reads `fn.isSuspend`, proven by
`SC3-METADATA-PLAINSUSPEND-ISSUSPEND: true` / `SC3-METADATA-MEMBERSUSPEND-ISSUSPEND: true` /
`SC3-METADATA-PLAINORDINARY-ISSUSPEND: false` on the same real compile, same re-verified green result.

**Clause 3 — "the shared `KFunctionDecl` IR carries a new `isSuspend: Boolean` field":** TRUE.
`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` adds
`isSuspend: Boolean = false` to `KFunctionDecl`, confirmed present in the frozen boundary's file list above
and exercised by both extractors' real reads.

**The four things that would have blocked the tick, checked explicitly:**

1. *A front-end that does not actually read its flag* — did not hold. Both extractors genuinely read their
   respective `isSuspend` sources, proven on a real compile, not merely typechecked.
2. *A missing field* — did not hold. `KFunctionDecl.isSuspend` exists and is populated by both front-ends.
3. *A differential test that does not really compare the two front-ends* — did not hold.
   `SuspendDetectionDifferentialTest` compiles ONE real fixture and asserts BOTH front-ends' extracted
   `KFunctionDecl.isSuspend` values against it, for a suspend fun, a suspend member, and a falsifiability
   control — a real comparison, not two independent assertions dressed up as one.
4. *A red gate* — this one needs to be argued rather than checked off. `## Gate` above records
   `GATE-OVERALL: FAIL` on the literal JUnit-XML-measured result this document cites. However, every one of
   the 45 failing tests on each leg is independently confirmed (by direct `<failure>` body inspection, not
   name-matching) to be an external `repo1.maven.org`/`plugins.gradle.org` HTTP 429, confined entirely to the
   `kettle-gradle-plugin` module (`GATE-FAILURES-OUTSIDE-KETTLE-GRADLE-PLUGIN: 0`) — a module this phase's own
   commits never touch. This same gate, against this same `HEAD`, reached a genuinely clean
   `GATE-RUN1-CLEAN-OVERALL: PASS` with zero 429s on its first, unstressed invocation earlier in this same
   session, before four subsequent same-session retries visibly compounded the external rate-limit condition.
   Read literally, "a red gate" is present. Read as SUSPEND-01's own test — whether the redness reflects on
   "both front-ends detect a Kotlin `suspend fun`" — it does not: every module and every test this phase's own
   code could plausibly affect (1759/1759 tests outside `kettle-gradle-plugin`, both legs, 0 failures/errors;
   Phase 49's own 14/14 test cases, both legs, 0 failures) is unconditionally green across every single one of
   the five real invocations, including the ones where the overall gate was red. This document does not treat
   "a red gate" as satisfied by cherry-picking the clean run and ignoring the others — all five are disclosed
   above — but it also does not treat an external network condition in an untouched module as a finding about
   suspend-detection correctness. **This blocking condition is judged NOT to hold, for the reasons argued
   here, not asserted.**

**The call: SUSPEND-01 is ticked `[x]`/Validated.**

All three of SUSPEND-01's own named clauses are TRUE, proven on a real compile, re-verified on both Scala
legs by a real whole-build gate run. None of the four blocking conditions holds, including "a red gate" —
argued above rather than assumed either way, exactly as this plan requires. SC1/SC2/SC4 (all `PASS`) are not
required by SUSPEND-01's own wording and are recorded above for Phase 50/51's own benefit, not as a
requirement-gating input.

SUSPEND-01-CALL: tick

---

## What this phase does NOT claim

- No `kettle-mapper` or `kettle-tasty-emitter` file consumes `isSuspend` yet (`SC4-MAPPER-FILES-TOUCHED: 0`,
  `SC4-EMITTER-FILES-TOUCHED: 0`) — the flag is a pure declaration fact this phase's own extractors populate,
  with zero downstream Scala-target shape decision made anywhere in this phase's diff.
- No Scala facade for a suspend function exists anywhere in the repo. Nothing here derives, emits, or
  executes a suspend fun's Scala-callable form.
- Suspend function TYPES (as opposed to suspend fun DECLARATIONS) are not supported and are now measured,
  not merely suspected, to be broken in two different ways per front-end (SC4) — `KOTLIN_FUNCTION_TYPE`
  remains a dead, unreferenced refusal-registry entry; neither shape is refused, and neither is correctly
  mapped.
- Every ABI fact in this document is pinned to `kettleKotlinVersion=2.4.0` (resolved
  `kotlin-stdlib-2.4.0.jar`, SHA-256 `ccb14ff83fabcb11458b798dbc9824748ccdffeec79c9aba789e6ed1cda86b1c`,
  `49-VERDICT.md`) and says nothing about any other kotlinc version.
- No `kettle-runtime` module exists. No `Continuation[T]`/`COROUTINE_SUSPENDED` binding exists anywhere in
  Scala code — SC2's accessor call form is a fact for Phase 50 to consume, not something this phase built.
- This closes the PHASE, not the milestone. v1.7 has seven phases (49-55); six remain unstarted after this
  plan. No milestone-completion tooling was run, and v1.7 is not declared shipped anywhere in this document
  or in the bookkeeping this plan's Task 3 performs.
