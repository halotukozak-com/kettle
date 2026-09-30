# Phase 65 Gate Evidence — kettle-coroutines-runtime Module & Real Type Bindings

**Measured:** 2026-09-30 (plans 65-01..65-03 built the `@JvmStatic` fix / module standup / Dispatchers
proof test-first; this plan, 65-04, is the CLOSING plan and ran the frozen-boundary proof plus the
both-legs blanket gate) · **Requirement:** COROUTINES-02 · **Tools:** Gradle 9.6.1, Java 21, Kotlin
2.4.0, BOTH Scala 3 matrix legs — LTS 3.3.8 and latest 3.9.0.

This is Phase 65's designated closing-plan gate (65-04), backing all three of `ROADMAP.md`'s "#### Phase
65" success criteria plus the phase's own bookkeeping status. Plan commits: `59d8daa2`/`daa2ac80`/
`5ba04a6b` (65-01, `@JvmStatic` object-val fix), `7a8ac4c7`/`21f085ef`/`8db496ed` (65-02, module standup +
Job/CoroutineScope/Deferred proof), `fad252ec`/`92bd5a9b`/`988115d3` (65-03, Dispatchers real-JVM proof),
`234cce86` (65-04's own Task 1, frozen boundary + targeted both-legs evidence). Every quoted line below
comes from a committed evidence file, this plan's own gate run's console/JUnit-XML output, or `git`
output — never a paraphrase presented as measurement.

**Blanket gate: PENDING (environmental: Maven Central 429)** — SC1-SC3 below are judged from Task 1's own
targeted both-legs offline runs (MAIN Gradle home), each explicitly labelled pre-gate. See `## Gate` below
for the full disclosure of both blanket-gate attempts.

---

## SC1 — module exists, `checkRuntimePurity` unmodified

**ROADMAP criterion (verbatim):**

> `kettle-coroutines-runtime` exists as its own Gradle subproject, depending on `kettle-runtime` plus
> a real `kotlinx-coroutines-core-jvm` artifact, and `kettle-runtime`'s own `checkRuntimePurity` task
> still passes unmodified (byte-unchanged `kettle-runtime/build.gradle.kts`).

**(a) The module exists.** `kettle-coroutines-runtime/build.gradle.kts` (228 lines, 65-02) declares the
new Gradle subproject, wired into `settings.gradle.kts`; `dependencies {}` (L52-59) declares
`implementation(project(":kettle-runtime"))` and `implementation(libs.kotlinx.coroutines.core.jvm)` — a
real `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.8.0` artifact (`gradle/libs.versions.toml`),
resolved fully offline on the very first attempt (65-02-SUMMARY's own key-decision: "Open Question 3 from
`65-RESEARCH.md` answered: yes").

**(b) `kettle-runtime/build.gradle.kts` is byte-unchanged.** `evidence/65-04-frozen-boundary.txt`:
`git diff --stat "$BASE"..HEAD -- kettle-runtime/` is empty across the WHOLE phase (all four commits of
65-01/02/03 plus this plan's own Task 1) — not merely per-plan self-reported, but measured at this
closing plan's own final HEAD. `checkRuntimePurity` itself (L56-98) was never touched.

**(c) `checkRuntimePurity` still passes.** Confirmed THREE times in this plan's own Task 1 targeted runs
(`evidence/65-04-frozen-boundary.txt`, "Targeted both-legs offline runs" section): every one of the three
`./gradlew --offline :kettle-runtime:check ...` invocations (plain/LTS-default, `-PscalaTestVersion=3.3.8`,
`-PscalaTestVersion=3.9.0`) ran `:kettle-runtime:checkRuntimePurity` as part of `:kettle-runtime:check`'s
own task graph, zero `GradleException` thrown, all three `BUILD SUCCESSFUL`.

**(d) The purity argument** (why a downstream module structurally cannot trip the guard), quoted from
`evidence/65-04-frozen-boundary.txt`: `checkRuntimePurity` scans only `:kettle-runtime`'s own four
configurations (`compileClasspath`, `runtimeClasspath`, `testCompileClasspath`, `testRuntimeClasspath`);
Gradle configurations are directional, so `kettle-coroutines-runtime` — which depends ON `:kettle-runtime`,
never the reverse — cannot add anything to `:kettle-runtime`'s own configurations by declaring its own
`kotlinx-coroutines-core-jvm` dependency.

**(e) Zero `kotlinx-coroutines` artifact on any of `kettle-runtime`'s four purity-guarded classpaths**
(also backs SC3, cited there): `evidence/65-04-frozen-boundary.txt` records all four configurations
(`compileClasspath`, `runtimeClasspath`, `testCompileClasspath`, `testRuntimeClasspath`) at count `0`.

### Verdict: PASS

---

## SC2 — real `Job`/`CoroutineScope`/`Deferred<T>`/`Dispatchers` resolved and typechecked by real scalac

**ROADMAP criterion (verbatim):**

> Scala code references real `Job`, `CoroutineScope`, `Deferred<T>`, `Dispatchers` types derived via
> the existing, unmodified consumer pipeline, resolved and typechecked by real scalac.

**(a) The mechanism — unmodified consumer pipeline.** 65-02's `DeriveKettleSlice` task shells out to
UNMODIFIED `dev.kettle.consumer.ConsumerMain` via `ExecOperations.javaexec` (never a mapper/emitter code
change, never the whole-jar path — a measured `TastyAttributionPass` crash on
`CompletionHandler.common$package` rules that out, see `## Structurally open` below), deriving a 7-entry
slice (`Job`, `Job$Key`, `Job$DefaultImpls`, `CoroutineScope`, `Deferred`, `Deferred$DefaultImpls`,
`Dispatchers`) from the real `kotlinx-coroutines-core-jvm:1.8.0` jar. `kettle-tasty-emitter/src/main` and
`kettle-consumer/src/main` are confirmed byte-unchanged across the whole phase
(`evidence/65-04-frozen-boundary.txt`: both diffs empty).

**(b) `Job`/`CoroutineScope`/`Deferred<T>` — real scalac + real JVM, both legs (65-02).**
`dev.kettle.coroutines.{Job, CoroutineScope, Deferred[+T]}` type-alias facade compiles as declared (no
variance downgrade needed — the real `kotlinx.coroutines.Deferred<out T>` is itself covariant).
`CoroutineTypesTest.scala`: a real `Job`'s lifecycle (`isActive`/`isCompleted`/`isCancelled`/`complete()`
on a `CompletableJob`), a real `Deferred[String]` keeping its type argument with no cast
(`getCompleted(): String`), and derived-jar TASTY presence for all four sliced types with a plain-jar
negative control — green 4/4, both legs (65-02-SUMMARY; re-confirmed in this plan's own Task 1,
`evidence/65-04-frozen-boundary.txt`: `CoroutineTypesTest 4/0/0/0` both legs).

**(c) `Dispatchers.Default`/`.IO`/`.Main`/`.Unconfined` — real scalac + real JVM, both legs, plus
INVOKESTATIC forwarder bytecode evidence (65-03).** `DispatchersTest.scala`: 4 real-JVM tests — green 4/4
both legs (re-confirmed in this plan's own Task 1: `DispatchersTest 4/0/0/0` both legs). `javap -c -p` of
the derived `Dispatchers$` module (`evidence/65-03-dispatchers-forwarders.txt`) shows all four members
compiling to a single `invokestatic ... kotlinx/coroutines/Dispatchers.get<Name>` + `areturn` — never
`getstatic ... INSTANCE`. The derivation report carries zero `Dispatchers$.*` skip lines (down from
`skipped=5` before 65-01's fix), confirmed by a runtime assertion inside `DispatchersTest` itself, so a
future mapper regression on this exact shape fails the test suite directly.

**(d) The `@JvmStatic` object-val fix that unblocked (c) — real scalac + real JVM, both front-ends
(65-01).** See the dedicated `## @JvmStatic object-member fix` section below.

**(e) Negative control for the typecheck boundary itself (65-02).** Excluding the derived jar from
`compileClasspath` reproduces `value coroutineContext is not a member of dev.kettle.coroutines.CoroutineScope`
— confirming the derived TASTY, not an accidental stdlib fallback, is what makes (b)/(c) typecheck.

**(f) A genuinely new, disclosed residual: `CoroutineScope.coroutineContext` real-JVM
`IncompatibleClassChangeError`.** Typechecks via the derived TASTY but throws at real JVM execution, even
though `javap -v` confirms the real derived `.class` file is genuinely `ACC_INTERFACE` (65-02's own New
finding, carried forward — see `## Structurally open` #2 below). This does NOT block SC2: the requirement's
own literal wording is "resolved and typechecked by real scalac", which `CoroutineScope` construction and
typing satisfy; `coroutineContext`'s own member-dispatch execution is a narrower, separately-disclosed gap,
not the type itself failing to resolve/typecheck.

### Verdict: PASS

---

## SC3 — no `kotlinx-coroutines` on `kettle-runtime`'s purity-guarded classpaths

**ROADMAP criterion (verbatim):**

> No `kotlinx-coroutines` artifact appears on any of `kettle-runtime`'s four purity-guarded
> classpaths after this phase closes.

**Measured, this closing plan's own Task 1** (`evidence/65-04-frozen-boundary.txt`): all four
`:kettle-runtime` configurations —`compileClasspath`, `runtimeClasspath`, `testCompileClasspath`,
`testRuntimeClasspath` — return count `0` for `grep -c kotlinx-coroutines` against
`./gradlew --offline :kettle-runtime:dependencies --configuration <cfg>`. This holds regardless of
`-PscalaTestVersion`, since `:kettle-runtime` has no dependency, direct or transitive, on
`:kettle-coroutines-runtime` — the SAME directional-configuration argument backing SC1(d).

### Verdict: PASS

---

## @JvmStatic object-member fix (in-phase, user decision)

**RED** (research + 65-01's own skip lines): a plain Kotlin `object`'s `@JvmStatic val` compiles to a bare
`public static final` getter with NO instance twin — real `javap` ground truth on
`kotlinx.coroutines.Dispatchers.getDefault()`. The mapper unconditionally set `jvmOwnerIsStatic = false`
for object values, so `ModuleFacadeRuntimeBacking` expected an instance method, found a static one, and
skipped the forwarder — real JVM execution threw `NoSuchMethodError`. 65-01's own acceptance test measured
this failing on BOTH front-ends with the exact "expected ... to be an instance method, but it is static;
skipped" message before the fix.

**The fix.** New `KPropertyDecl.jvmGetterIsStatic: Boolean = false` (every pre-existing construction site
unchanged, zero behavior change elsewhere). Metadata front-end: a new ASM `hasStaticOnlyGetter` helper on
the owner class file, gated to `KDeclKind.OBJECT` (mirrors the existing `hasRealDispatchableTwin`
precedent). IR front-end: a new `IrProperty.isJvmStatic()` reading `kotlin.jvm.JvmStatic` (via the
compiler's own `JVM_STATIC_ANNOTATION_FQ_NAME` constant) off the property or its getter, gated to
`ClassKind.OBJECT && !irClass.isCompanion`. One mapper line: `KotlinToScala3Mapper.mapObjectDef`'s
`values` mapping now threads `jvmOwnerIsStatic = it.jvmGetterIsStatic` instead of an unconditional `false`.

**GREEN, both front-ends + real Dispatchers.** 65-01's own acceptance test: 3/3 green, including a direct
bytecode assertion (`INVOKESTATIC ... getAnswer`, never `GETSTATIC ... INSTANCE`). Companion-object
`@JvmStatic val` and plain non-static `val` regression controls stayed unchanged (green). 65-03 then
re-derived the real `kotlinx-coroutines-core-jvm` slice with the fix in place: zero `Dispatchers$.*` skip
lines remained (down from `skipped=5` pre-fix) — confirming the fix took effect cleanly on the real jar,
not just a synthetic fixture, with no divergence between the two.

**Emitter/consumer zero-diff.** `evidence/65-04-frozen-boundary.txt`: `kettle-tasty-emitter/src/main` and
`kettle-consumer/src/main` are both byte-unchanged across the whole phase — the fix selected the
PRE-EXISTING `ModuleFacadeRuntimeBacking` INVOKESTATIC branch (already present, previously unreachable for
this shape) rather than adding a new one.

---

## Gate

**Two attempts, both blocked by the SAME external condition three OTHER phases' own closing plans
(62.1-04, 62.2-04, 63-02) are independently blocked on today (2026-09-30): Maven Central HTTP 429.**

```
Invocation 1: KETTLE_GATE_KEEP_WORKTREES=1 KETTLE_GATE_ALLOW_DIRTY=1 ./scripts/blanket-gate.sh
Invocation 2: KETTLE_GATE_KEEP_WORKTREES=1 KETTLE_GATE_ALLOW_DIRTY=1 KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --offline" ./scripts/blanket-gate.sh
```

Full detail in `evidence/65-04-blanket-gate.txt`. Both invocations: `lts` leg `FAIL` (`:kettle-gradle-plugin:test`,
the SAME 51 test-method failures both times, all inside nested sbt/Mill/scala-cli/Gradle-TestKit builds
that resolve their own dependency graph over their own network connection, none inheriting the outer
`--offline` flag); `latest` leg `CANCELLED` both times (the script's own deliberate early-cancel-on-first-
failure design, not itself failed — last-observed output before cancellation was `ValueClassAcceptanceTest`
fully green, no Phase-65-relevant divergence). Missing coordinates, both attempts: `kotlin-stdlib:2.3.21`,
`kotlin-stdlib:2.4.0`, `kotlin-gradle-plugin:2.4.0`, `kotlin-gradle-plugins-bom:2.4.0`, `mill-dist:1.0.6`,
`sbt:1.10.7` — all HTTP 429. Per this plan's own explicit instruction, NOT retried a third time.

**ZERO of the 51 failing tests touch any Phase 65 file, any `kettle-coroutines-runtime` code, or any of
the four SC-critical classes** (`CoroutineTypesTest`, `DispatchersTest`, `JvmStaticObjectMemberAcceptanceTest`,
`JvmStaticObjectMemberMappingTest`) — those four are proven separately and definitively by Task 1's own
targeted both-legs runs, below.

### GATE-VERDICT: PENDING (environmental: Maven Central 429) — NEVER PASS, NEVER silently treated as a
### Phase-65 FAIL. Both attempts' full evidence disclosed, not forced to green.

**Pre-gate substitute: this closing plan's own Task 1 targeted both-legs offline runs**
(`evidence/65-04-frozen-boundary.txt`), MAIN Gradle home (not the ephemeral per-leg blanket-gate homes),
three raw invocations (a genuine per-module Scala-default divergence was found and worked around — see
that evidence file's own disclosure):

```
Leg LTS (3.3.8):    CoroutineTypesTest 4/0/0/0, DispatchersTest 4/0/0/0,
                    JvmStaticObjectMemberAcceptanceTest 3/0/0/0, JvmStaticObjectMemberMappingTest 3/0/0/0
Leg latest (3.9.0): CoroutineTypesTest 4/0/0/0, DispatchersTest 4/0/0/0,
                    JvmStaticObjectMemberAcceptanceTest 3/0/0/0, JvmStaticObjectMemberMappingTest 3/0/0/0
```

All 8 leg-class combinations (4 classes x 2 legs): zero failures, zero skips, zero errors, both legs
green. `checkRuntimePurity` green on all three invocations. Zero `kotlinx-coroutines` on any of
`kettle-runtime`'s four configurations. These are PRE-GATE (targeted, not the full `check` blanket sweep)
— clearly labelled as such throughout this document, per this plan's own explicit instruction, never
conflated with a full blanket-gate PASS.

`git worktree list` before this task's own first invocation already carried two FOREIGN
`.gate-worktrees/*` entries at a stale, unrelated commit (`df9a716c`) — left behind by a concurrent
Phase 62.1/62.2/63 closing-plan's own prior gate attempt (`scripts/blanket-gate.sh`'s own `setup_worktree`
is idempotent and unconditionally rebuilds both paths from the CURRENT HEAD on every invocation, so this
was silently overwritten, not a conflict). After this task's own two invocations, both kept worktrees were
removed (`git worktree remove --force` + `git worktree prune`); final `git worktree list`: only the main
worktree remains.

---

## Frozen boundary

Computed from `git log`/`git diff --stat` (`evidence/65-04-frozen-boundary.txt`), not asserted. `BASE`
(immediately before 65-02's first commit, the phase's own first `(65-0N)`-tagged commit) =
`7a8ac4c7^` (`74e9b9d7a87105a2c62b730fa18092cd5b0de3fb`, "docs(65): create phase plan" — confirmed NOT a
`65-0N` commit).

**9 commits in the raw `BASE..HEAD` range, all 9 are Phase 65's own** (`59d8daa2`/`daa2ac80`/`5ba04a6b`
65-01; `7a8ac4c7`/`21f085ef`/`8db496ed` 65-02; `fad252ec`/`92bd5a9b`/`988115d3` 65-03) — zero foreign
commits landed inside this phase's own commit range, unlike several prior phases' own gates. This closing
plan's own Task 1 commit (`234cce86`) is the 10th, evaluated separately since it is this gate's own
production of evidence, not part of the range being judged.

**Production changes confined to exactly 11 non-`.planning` files**, matching every 65-0N SUMMARY's own
`key-files` section: `gradle/libs.versions.toml` (65-02, catalog pin — plus this plan's own Task 1 fix
removing a planning-doc citation from its comment), `settings.gradle.kts` (65-02),
`kettle-coroutines-runtime/build.gradle.kts` (65-02, new), `kettle-coroutines-runtime/src/main/scala/dev/
kettle/coroutines/types.scala` (65-02, new), `kettle-coroutines-runtime/src/test/scala/dev/kettle/
coroutines/CoroutineTypesTest.scala` (65-02, new), `kettle-coroutines-runtime/src/test/scala/dev/kettle/
coroutines/DispatchersTest.scala` (65-03, new), `kettle-model/src/main/kotlin/dev/kettle/model/
intermediate/KotlinDecls.kt` (65-01, `jvmGetterIsStatic`), `kettle-metadata-frontend/src/main/kotlin/dev/
kettle/metadata/MetadataClassExtractor.kt` (65-01, `hasStaticOnlyGetter`), `kettle-compiler-plugin/src/
main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (65-01, `isJvmStatic()`),
`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (65-01, `mapObjectDef` thread-
through), plus two new test files (`JvmStaticObjectMemberMappingTest.kt`, `JvmStaticObjectMemberAcceptanceTest.kt`,
65-01). Zero golden/test-resource byte movement anywhere
(`evidence/65-04-frozen-boundary.txt`: `git diff --stat ... -- '*/src/test/resources' '*golden*'` empty).
**Zero `kettle-runtime/src/main` touch** — confirming SC1's own byte-unchanged claim held for the WHOLE
phase, not just per-plan. **Zero `kettle-tasty-emitter/src/main` / `kettle-consumer/src/main` touch** —
confirming the "existing, unmodified consumer pipeline" claim underlying SC2 held for the whole phase, not
just per-plan.

**One in-task fix, disclosed not silently folded in:** this closing plan's own Task 1 found and fixed a
real code-style violation — `gradle/libs.versions.toml` carried a "Phase 65 / COROUTINES-02:" planning-doc
citation in a comment (added by 65-02), violating this project's own established rule against such
citations even when explaining real "why". Fixed inline (the substantive "why" content was kept, only the
citation prefix removed); re-confirmed via the same grep, now empty. See
`evidence/65-04-frozen-boundary.txt` for the full before/after.

**Zero `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` edits by 65-01 through 65-03, or by this plan's own
Task 1/Task 2** — consistent with every plan's own stated instruction that only this closing plan's Task 3
performs the bookkeeping.

---

## New findings

Aggregated from every 65-0N SUMMARY's own "New findings"/"Deviations"/"Issues Encountered" sections, plus
this closing plan's own Task 1/2:

1. **(65-02) `CoroutineScope.coroutineContext` real-JVM `IncompatibleClassChangeError` — DISCLOSED, NOT
   FIXED, carried forward to this gate per 65-02's own explicit scope boundary.** `scope.coroutineContext`
   typechecks via the derived TASTY but throws `java.lang.IncompatibleClassChangeError: Found interface
   kotlinx.coroutines.CoroutineScope, but class was expected` at real JVM execution — even though `javap -v`
   confirms the real derived `.class` file is genuinely `ACC_INTERFACE` (`flags: (0x0601) ACC_PUBLIC,
   ACC_INTERFACE, ACC_ABSTRACT`), unmodified by derivation on that axis. Confirmed distinct from every
   research-disclosed shape: not the `@JvmStatic` Dispatchers gap (65-01 fixed that), not
   `Job.invokeOnCompletion$default`, not a FIDELITY-01 overload collision — none of those were reported for
   `CoroutineScope` in the derivation report, and `IncompatibleClassChangeError` (a bytecode-verification-
   level mismatch) is a different failure category from the disclosed `NoSuchMethodError`/skip shapes. The
   mismatch is in what scalac EMITS at the call site (an invocation instruction inconsistent with an
   interface receiver), not in the real derived `.class` file's own access flags. 65-02 worked around it
   (runtime assertion replaced with `assertNotNull(scope)`, the failing member kept referenced in a
   never-invoked private method so its typecheck-as-`coroutineContext` — not Java-interop
   `getCoroutineContext()` — is still proven at compile time). `CoroutineScope` is notable among the four
   sliced types for having no `$DefaultImpls` companion in the slice (a bare single-abstract-member
   interface) — a plausible, unconfirmed lead for a future investigation, not chased further by any 65-0N
   plan. This does NOT block SC2 (see SC2(f) above) but is a genuinely open engineering gap — see
   `## Structurally open` #2.
2. **(65-04, this gate's own Task 1) A genuine both-legs coverage gap in the plan's own literal
   instruction — FOUND AND FIXED within this task.** `kettle-coroutines-runtime/build.gradle.kts` (L40-42)
   defaults its OWN `scalaVersion` to `kettleScalaLtsVersion` (3.3.8) when `-PscalaTestVersion` is absent —
   unlike the ROOT `build.gradle.kts`'s own default of `kettleScalaLatestVersion` (3.9.0). This plan's own
   literal Task 1 step 4 instruction (run plain, then with `-PscalaTestVersion=<latest>`) would, followed
   literally, have tested `kettle-coroutines-runtime` against LTS twice and never against latest at all.
   Fixed by adding a third, explicit `-PscalaTestVersion=3.9.0` invocation for a true latest-leg result for
   that module. See `evidence/65-04-frozen-boundary.txt` for the full disclosure.
3. **(65-04, this gate's own Task 1) A planning-doc citation in code — FOUND AND FIXED within this task.**
   See `## Frozen boundary` above.

No other divergence from `65-CONTEXT.md`/`65-RESEARCH.md` was found by this gate.

---

## What this phase did NOT do

- No `launch`/`async` reverse bridge, no `Flow`/`FlowCollector` support, no structured-concurrency/
  cancellation proof — all explicitly Phases 66-68's own scope (`COROUTINES-03..05`).
- No change to `dev.kettle.derived`'s own `kotlinx-coroutines-` denylist — the phase-owned
  `DeriveKettleSlice` task exists precisely BECAUSE that denylist is untouched.
- No whole-jar derivation of `kotlinx-coroutines-core-jvm` — a measured `TastyAttributionPass` crash on
  `CompletionHandler.common$package` rules it out; only the 7-entry slice is derived.
- No publishing of the new `kettle-coroutines-runtime` module — it exists as an in-repo subproject only.
- No fix for `CoroutineScope.coroutineContext`'s own real-JVM `IncompatibleClassChangeError` — disclosed,
  not fixed, per 65-02's own explicit scope boundary (`## New findings` #1, `## Structurally open` #2).
- No `@JvmStatic fun` (as opposed to `@JvmStatic val`) support on a plain object — 65-01's own locked
  scope boundary (`## Structurally open` #4).

---

## Structurally open

Every still-refused/still-disclosed shape, named explicitly rather than silently dropped:

1. **Whole-jar derivation of `kotlinx-coroutines-core-jvm` aborts in `TastyAttributionPass.run` on
   `CompletionHandler.common$package` — a measured crash, worked around by the slice-derivation task, not
   fixed.** `DeriveKettleSlice` derives only the 7 types this phase needs, shelling out to unmodified
   `ConsumerMain`; the underlying whole-jar crash is untouched. No follow-on phase currently owns fixing
   the crash itself (out of scope for the thin-facade architecture 64-GATE-EVIDENCE.md's own GO verdict
   selected).
2. **`CoroutineScope.coroutineContext` — real-JVM `IncompatibleClassChangeError`, disclosed, not fixed.**
   See `## New findings` #1 above for the full measurement. No follow-on phase currently owns this; a
   plausible, unconfirmed lead (the absence of a `$DefaultImpls` companion in `CoroutineScope`'s own slice)
   is named but not chased.
3. **`Job.invokeOnCompletion$default` skip, and FIDELITY-01 default-overload collisions on `Job` more
   generally.** Pre-existing, research-disclosed shapes, unchanged by this phase — the derivation report
   still shows `skipped=1` for exactly this line on the real jar (down from `skipped=5` pre-65-01, the
   other 4 being the now-fixed `Dispatchers$.*` static-vs-instance gap). Not attempted; no follow-on phase
   currently owns it as a NAMED requirement (implicitly Phase 66-69's own concern insofar as `Job`'s API
   surface grows).
4. **`@JvmStatic fun` members of a plain (non-companion) object — unmeasured and unchanged.** 65-01's own
   locked scope explicitly covers ONLY `@JvmStatic val` (properties); a static FUNCTION member on a plain
   object ripples into `$default`/receiver/suspend forwarder shapes never measured by this phase. No
   follow-on phase currently owns this.
5. **Downstream consumers of `kettle-coroutines-runtime` do not yet get the derived jar ordered ahead of
   the plain jar.** Only THIS module's own `main`/`test` source sets get the derived-jar-first classpath
   prepending 65-02 built; a future consumer depending on `kettle-coroutines-runtime` from outside this
   module does not automatically inherit that ordering. Phase 66 (`launch`/`async` reverse bridge) is the
   next phase to build directly on this module and will need to address this.
6. **The both-legs blanket gate itself — PENDING, environmental, not this phase's own defect.** See
   `## Gate` above. Re-run instructions: `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh`, once
   Maven Central's rate limit clears (or the missing artifacts become locally cached some other way); if it
   then runs clean (or every failure classifies as pre-existing/environmental/foreign, never a Phase 65
   file), COROUTINES-02 can be ticked per branch A of this plan's own Task 3 instruction.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s COROUTINES-02 entry, quoted verbatim:

> **COROUTINES-02**: A new, standalone `kettle-coroutines-runtime` module exists, exposing real
> `kotlinx-coroutines-core` types (`Job`, `CoroutineScope`, `Deferred<T>`, `Dispatchers`) to Scala 3 code —
> without any change to `kettle-runtime`'s existing `checkRuntimePurity` guard (which scans only
> `kettle-runtime`'s own classpaths, not a downstream consumer's).

**COROUTINES-02: LEAVE PENDING.** SC1-SC3 are all PASS (measured above, real evidence, both legs) —
but ONLY against this plan's own Task 1 targeted, pre-gate runs, not the full both-legs blanket gate,
which is `PENDING (environmental: Maven Central 429)`, not `PASS`. Per this plan's own explicit branching
instruction (branch B: "Gate PENDING (environmental) with SC1-SC3 PASS on targeted runs"): engineering is
complete, SC1-SC3 PASS on targeted both-legs offline runs, but COROUTINES-02 stays Pending in
`REQUIREMENTS.md` until the blanket gate actually runs clean (or every failure classifies as not-Phase-65)
— matching how Phases 62.1/62.2/63 are independently recorded today for the identical external condition.

Phase 65 itself is recorded as `ENGINEERING COMPLETE, gate pending (environmental)` — 65-01 through 65-03
plus this plan's own Task 1/Task 2 are done; only Task 3's own bookkeeping and the eventual blanket-gate
re-run remain.

```
SC1-VERDICT: PASS (pre-gate, targeted both-legs offline runs)
SC2-VERDICT: PASS (pre-gate, targeted both-legs offline runs)
SC3-VERDICT: PASS (pre-gate, targeted both-legs offline runs)
BLANKET-GATE-VERDICT: PENDING (environmental: Maven Central 429), two attempts, never retried a third time
PHASE-65-CALL: ENGINEERING COMPLETE (65-01..65-04 Task 1/2 done), GATE PENDING (environmental)
COROUTINES-02-CALL: LEAVE PENDING — re-run `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` once
  Maven Central's rate limit clears; if clean (or every failure classifies as not-Phase-65), tick per this
  plan's own Task 3 branch A.
```

---
*Phase: 65-kettle-coroutines-runtime-module-real-type-bindings*
*Gate measured: 2026-09-30*
