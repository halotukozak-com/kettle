# Phase 38 Gate Evidence — Companion-Surface Backing

**Measured:** 2026-09-14 · **Requirements:** COMPANION-01, COMPANION-02
**Tools:** Gradle 9.6.1, Java 21 (OpenJDK 21.0.10, Homebrew), Scala 3 matrix: default leg (resolved
`kettleScalaLatestVersion` 3.9.0) + LTS floor 3.3.8
**Execution discipline:** every Gradle invocation run strictly sequentially, never concurrently against this
checkout

This is Phase 38's designated closing-plan gate (38-06), backing all four of ROADMAP.md "### Phase 38"'s
success criteria and the two — and only two — requirement ticks of this phase, **COMPANION-01** and
**COMPANION-02**. Every quoted line below comes from a committed file under
`.planning/phases/38-companion-surface-backing/evidence/`, never a SUMMARY's paraphrase.

**Ground-truth before implementation.** `38-01`'s own RED baseline (`evidence/38-01-red-baseline-scala-3.9.0.txt`)
recorded the honest pre-fix failure against the synthetic `companionFixture` jar BEFORE any production code
changed: `Envelope.create` failed to compile (`value create is not a member of object kettle.companion.Envelope`)
and a 4-entry runtime-backing skip list reproduced both COMPANION-01's and COMPANION-02's real triggering
shapes (`Signal$.READY`/`.DONE` getter-not-found, `Envelope$.invoke` host-mismatch).

---

## SC1 — `Status.OK`, `Status.CREATED`, and the other `@JvmField`-hoisted static constants on real
`org.http4k.core.Status` are reachable from Scala without a `NoSuchMethodError` at runtime.

## Verdict: PASS

**ROADMAP criterion (verbatim):** "`Status.OK`, `Status.CREATED`, and the other `@JvmField`-hoisted static
constants on real `org.http4k.core.Status` are reachable from Scala without a `NoSuchMethodError` at
runtime."

**(a) The synthetic-fixture rung-3 proof, from `evidence/38-03-companion01-rung3-scala-3.9.0.txt`** —
`kettle.companion.Signal`'s own `@JvmField`-hoisted `READY`/`DONE` constants, BEFORE the real-http4k
convergence:

```
skipped (2): [...Envelope$.invoke... COMPANION-02's own unrelated residual at this point in the phase...]
execution outcomes:
  readyCode -> SUCCEEDED: 1
  doneCode -> SUCCEEDED: 2
  plainCode -> SUCCEEDED: 3
```

No skip mentions `getREADY`/`getDONE` — the exact pre-fix skip shape 38-01's own baseline recorded is gone.

**(b) The REAL http4k-core proof, from `evidence/38-05-companion01-status-rung3-scala-3.9.0.txt`** — the
literal `Status.OK`/`Status.CREATED` construct named in this SC's own wording, against real, unmodified
`org.http4k:http4k-core:6.58.0.0`:

```
statusGetterSkips (0): []
d.skipped.size = 27
okCode -> SUCCEEDED: 200
createdCode -> SUCCEEDED: 201
okDescription -> SUCCEEDED: OK
```

`statusGetterSkips` (filtered on `Status$Companion.get`) is empty across ALL 62 real `Status` constants — the
exact inverse of the pre-fix `NoSuchMethodError`-triggering skip shape this SC names. `d.skipped.size = 27`
is non-zero but attributable to OTHER, unrelated http4k derivation residuals (DEFAULTBRIDGE-01's own
`invoke$default` bridges, the `Query$` defect, etc.) — not a COMPANION-01 regression, confirmed by the
targeted `statusGetterSkips` filter being empty.

**(c) Both Scala 3 matrix legs, from `evidence/38-05-matrix-legs.txt`:**

```
Leg 1 -- default (resolved Scala 3.9.0): statusGetterSkips=[], okCode()->200, createdCode()->201
Leg 2 -- 3.3.8 LTS floor:                statusGetterSkips=[], okCode()->200, createdCode()->201 (identical)
```

Identical executed values on both legs — no version-gated divergence.

---

## SC2 — Kotlin invoke-style companion factories (`Response(status, version)`) execute at runtime instead of
throwing `NoSuchMethodError` for their unbacked `apply(...)`.

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Kotlin invoke-style companion factories (`Response(status, version)`)
execute at runtime instead of throwing `NoSuchMethodError` for their unbacked `apply(...)`."

**(a) The synthetic-fixture rung-3 proof, from `evidence/38-04-companion02-rung3-scala-3.9.0.txt`** —
`kettle.companion.Envelope`'s own `@JvmName("create")`-renamed `operator fun invoke`:

```
skipped (0): []
Envelope.tasty containsNameCreate: true
execution outcomes:
  viaInvokeSugar -> SUCCEEDED: a
  viaRealJvmName -> SUCCEEDED: b
  viaPlainFactory -> SUCCEEDED: c
```

`viaPlainFactory -> SUCCEEDED: c` is the negative control (a member with NO `@JvmName` divergence) — proof
the fix did not disturb the ordinary companion-member path.

**(b) The REAL http4k-core proof, from `evidence/38-05-companion02-response-rung3-scala-3.9.0.txt`** — the
literal `Response(status, version)` invoke-sugar construct this SC names, against real, unmodified
`org.http4k:http4k-core:6.58.0.0`:

```
invokeSkips (0): []
d.skipped.size = 27
tastyHasCreate = true
viaInvokeSugar -> SUCCEEDED: 200
viaRealJvmName -> SUCCEEDED: 201
```

`invokeSkips` (filtered on the exact pre-fix shape `Response$Companion.invoke(`/`Request$Companion.invoke(`,
open paren included) is empty — the `apply(...)` forwarder that pre-fix threw `NoSuchMethodError` for is now
correctly targeted at `create`, the real compiled member. `viaInvokeSugar() -> 200` is the literal
`Response(Status.OK, "HTTP/1.1").status.code` invocation this SC names, executing on a real JVM.

**(c) Both Scala 3 matrix legs, from `evidence/38-05-matrix-legs.txt`:** identical `invokeSkips=[]`,
`tastyHasCreate=true`, `viaInvokeSugar()->200` on both legs — no version-gated divergence.

---

## SC3 — The real, correctly-backed companion factory siblings (`Response.create(...)`) are callable from
Scala under their real name, not just the invoke-sugar form.

## Verdict: PASS

**ROADMAP criterion (verbatim):** "The real, correctly-backed companion factory siblings
(`Response.create(...)`) are callable from Scala under their real name, not just the invoke-sugar form."

**(a) The synthetic-fixture rung-3 proof, from `evidence/38-04-companion02-rung3-scala-3.9.0.txt`** — the
alternate-name member itself:

```
Envelope.tasty containsNameCreate: true
viaRealJvmName -> SUCCEEDED: b
```

`kettle.companion.Envelope.create("b", 2)` — the literal real-JVM-name form, NOT the invoke-sugar form —
compiles and executes, returning the concrete value `b`.

**(b) The REAL http4k-core proof, from `evidence/38-05-companion02-response-rung3-scala-3.9.0.txt`** — the
literal `Response.create(...)` construct this SC names verbatim:

```
tastyHasCreate = true
viaRealJvmName -> SUCCEEDED: 201
```

`Response.create(Status.CREATED, "HTTP/1.1").status.code` — the exact `Response.create(...)` shape this SC's
own wording names, compiling `-Werror` clean and executing on a real JVM, returning `201`. The derived
`Response.tasty`'s raw bytes carry the ASCII name `create` (`tastyHasCreate = true`), confirming the
compile-time half of this criterion independently of the execution result.

**(c) Both Scala 3 matrix legs:** `evidence/38-05-matrix-legs.txt` records `viaRealJvmName() -> 201`
identically on both the default (3.9.0) and LTS floor (3.3.8) legs.

---

## SC4 — Both fixes are confirmed against real `org.http4k.core.Status`/`Response`, real derive → real
scalac compile → real JVM execution, both Scala 3 matrix legs.

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Both fixes are confirmed against real `org.http4k.core.Status`/`Response`,
real derive → real scalac compile → real JVM execution, both Scala 3 matrix legs."

**(a) Real derive → real scalac compile → real JVM execution, from `evidence/38-05-matrix-legs.txt`** —
both new permanent test methods in `Http4kConsumerProofTest.kt`, against the REAL, unmodified
`org.http4k:http4k-core:6.58.0.0` jar (never the synthetic `companionFixture`):

```
Command: ./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Http4kConsumerProofTest'
Leg 1 (default, resolved 3.9.0): 9 tests total, 9 passed, 0 failed, 0 errors
Leg 2 (3.3.8 LTS floor, explicit -PscalaTestVersion override): 9 tests total, 9 passed, 0 failed, 0 errors
```

Both legs: `BUILD SUCCESSFUL`, identical executed values (`okCode->200`, `createdCode->201`,
`viaInvokeSugar->200`, `viaRealJvmName->201`) — no version-gated divergence found.

**(b) The whole-module regression suite, both legs, from `evidence/38-06-blanket-gate-scala-default.txt` and
`evidence/38-06-blanket-gate-scala-3.3.8.txt`** (this plan's own Task 1, the full blanket gate):

```
Default leg:  260 classes / 1724 tests / 0 failures / 0 errors / 0 skipped -- FULLY GREEN across the whole build.
LTS leg:      260 classes / 1724 tests / 0 failures / 0 errors / 3 pre-existing, version-gated skips
              (ExtensionAmbiguityAcceptanceTest, matching Phase 37's own recorded baseline exactly) across
              the same eight commands.
```

Every command `BUILD SUCCESSFUL`, run strictly sequentially, never concurrently against this checkout, with
`--rerun-tasks` on every invocation.

**(c) The pre-existing regression suites all stay green, from the same two blanket-gate evidence files** —
neither COMPANION-01 nor COMPANION-02's fix disturbed any pre-Phase-38 test class; both nine-subproject
`check` sweeps (command 8 of 8 on each leg) are fully green with zero unattributed movement (the only deltas
against Phase 37's own last-measured baseline, +5 classes/+34 tests default leg and +56 classes/+328 tests
LTS leg, are fully attributable to this phase's own new test files, itemized in each blanket-gate evidence
file's own "Delta against Phase 37's own last-measured baseline" section).

---

## Frozen Boundary

From `evidence/38-06-frozen-boundary.txt` (anchor `a6ed35a9377bbf5c2c3d227c42290623ca40880c`, Phase 38's own
planning commit):

```
git diff --name-only a6ed35a9377bbf5c2c3d227c42290623ca40880c..HEAD -- '*/src/main/*'

kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionFieldRuntimeBacking.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
```

**SEVEN `src/main` files.** ROADMAP Phase 38's own frozen-boundary EXPECTATION named only TWO modules
(`kettle-mapper`'s `KotlinToScala3Mapper`, and `kettle-tasty-emitter`'s `CompanionClassWriter`/
`ModuleFacadeRuntimeBacking`/`TastyAttributionPass`/`RuntimeBackingSpec`) — the REAL boundary diverges in two
ways, both named explicitly rather than silently folded in, per this project's own established convention
(37-07 did the identical thing for `Scala3TypeMapping.kt`):

1. **`CompanionFieldRuntimeBacking.kt` (NEW file)** — plan-authorized by 38-03, a new sibling in the
   `*RuntimeBacking.kt` family resolving `38-RESEARCH.md`'s own Open Question 1 (no new `RuntimeBackingKind`
   needed; a field-backed accessor rides inside the existing `MODULE_FACADE` spec).
2. **`MetadataMemberExtractor.kt`, `KotlinDecls.kt`, `Scala3Tree.kt` (three files in `kettle-metadata-frontend`
   and `kettle-model`, BOTH modules entirely outside ROADMAP's own two-module expectation)** —
   plan-authorized by 38-02: `38-RESEARCH.md`'s own root-cause analysis established the fix must originate at
   the metadata/mapper boundary (where `JvmSignatureFacts` becomes real `jvmGetterName`/`jvmFieldName`/
   `jvmMethodName` fields), not the emitter alone (Pitfall 1).

`CompanionClassWriter.kt` and `TastyAttributionPass.kt` — both named in ROADMAP's own expectation — needed NO
change (absent from the seven-file diff above; an unused expectation, named as a one-line finding).
`ModuleFacadeRuntimeBacking.kt`'s own `resolveSuperInit` (the `Query$` supertype-backing territory) is
confirmed untouched by a zero-match grep, even though the file itself WAS changed for an unrelated reason
(the new `fieldForwarders` emission loop).

Ten test-only files and two build files round out the complete boundary, each attributed to its originating
plan — full detail in `evidence/38-06-frozen-boundary.txt`. Zero files touched in
`kettle-compiler-plugin/src/main/` (the IR-extraction front end) anywhere in this phase.

---

## Carried forward, not fixed

Four still-open, precisely-routed findings — none silently dropped:

1. **The `Query$` module-facade `super_class` defect.** Measured this phase (`38-RESEARCH.md` Open
   Question 4) as a structurally DIFFERENT root cause from COMPANION-01/02:
   `ModuleFacadeRuntimeBacking.resolveSuperInit`'s silent `java.lang.Object` fallback fires when the real
   parent class has no accessible no-arg/`DefaultConstructorMarker` constructor — `BiDiLensSpec`'s real,
   only constructor takes 4 required arguments, so neither `hasMarkerCtor` nor `hasPlainCtor` is ever true.
   Deliberately NOT touched by any Phase 38 task, confirmed by a zero-match `resolveSuperInit` grep on every
   commit that changed `ModuleFacadeRuntimeBacking.kt`. Routed to Phase 41 / a future milestone. Still has no
   requirement ID.
2. **The metadata-invisible 1-arg `create(Status)` `@JvmOverloads` overload.** `Response$Companion`'s real
   compiled bytecode declares a genuinely separate, non-`$default` 1-arg `create(Status)` overload, invisible
   at the `kotlin-metadata-jvm` level entirely (Kotlin's own metadata lists exactly ONE function for the
   whole companion). Routed to Phase 39 (DEFAULTBRIDGE-01) — reaching it needs bytecode-level `@JvmOverloads`
   detection, structurally outside this phase's `JvmSignatureFacts`-wiring mechanism.
   `REQUIREMENTS.md`'s own COMPANION-02 wording names `Response.create(...)` generically without committing
   to every overload; the full-arity `create(Status,String)` proof this phase lands satisfies it literally.
3. **The IR-path asymmetry.** `IrModuleExtractor` does not compute `jvmGetterName`/`jvmFieldName`/
   `jvmMethodName` at all — they are null on that path by construction, and every consumer's `?: <source
   name>` fallback silently preserves pre-Phase-38 behaviour for anything reached via the IR path. Deliberate
   (`38-RESEARCH.md` Open Question 2) — COMPANION-01/02's own acceptance criteria are explicitly
   jar-derivation (metadata-path) scenarios, matching `REQUIREMENTS.md`'s own "confirmed fixed against real
   `org.http4k.core.Status`/`Response`" wording. Logged, not a defect.
4. **The stale `kettle.dataObjectEvidence.dir`/`kettle.companionEvidence.dir` Gradle-property evidence
   regeneration hazard.** Pre-existing, already logged by 37-03; recurred on every single Phase 38 plan
   (38-02 through this closing plan) — worked around each time by reverting drifted evidence files and
   deleting stray regenerated ones (see `deferred-items.md`'s own fourth entry, appended by this plan). Still
   not fixed; not this phase's scope.

Full detail for all four: `deferred-items.md` (appended by this plan with the fourth entry and a closing
line marking the file complete as of Phase 38's close).

---

## Phase 37 cross-reference

Phase 37's own `37-GATE-EVIDENCE.md` (../37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md) rendered SC2 a
`PARTIAL` verdict, naming TWO Rung-D (real JVM execution) blockers for LENS-01's own real-http4k Lens
consumer surface: an unnamed `Query$` module-facade `super_class` defect, and COMPANION-02.

**COMPANION-02 is now discharged** — `evidence/38-05-companion02-response-rung3-scala-3.9.0.txt` and its
3.3.8 sibling prove `Response.create(...)` (the exact shape `37-GATE-EVIDENCE.md`'s own SC2 section named)
compiles and executes on a real JVM, both matrix legs. Plan 38-05 recorded this discharge directly in the
pre-existing LENS-01 test's own KDoc (citing 38-05 and the new test method by name), leaving the `Query$`
blocker sentence completely untouched.

**The `Query$` module-facade `super_class` defect remains open** — see "Carried forward, not fixed" item 1
above; still routed to Phase 41.

**`37-GATE-EVIDENCE.md` itself is NOT retroactively edited by this plan** — a past gate document is evidence
of what was true when it was written, not a living document. Its own SC2 `PARTIAL` verdict stands exactly as
Phase 37 wrote it; the discharge of one of its two named blockers is recorded here, in Phase 38's own gate
document, and in plan 38-05's own test KDoc — never by editing Phase 37's own file.

---

## Summary

- All four ROADMAP Phase 38 success criteria: **PASS**.
- Full blanket gate green on both Scala 3 matrix legs, run strictly sequentially with `--rerun-tasks`
  (`evidence/38-06-blanket-gate-scala-default.txt`, `evidence/38-06-blanket-gate-scala-3.3.8.txt`).
- Frozen boundary: SEVEN `src/main` files, matching this plan's own `<interfaces>`-block-stated expected
  shape exactly — no silent divergence (`evidence/38-06-frozen-boundary.txt`).
- Four carried-forward findings named and routed, none silently dropped.
- Phase 37's own gate document cross-referenced, not retroactively edited.
- COMPANION-01 and COMPANION-02 ticked `[x]`/Validated in `REQUIREMENTS.md` by this plan, and by no earlier
  one in this phase.
