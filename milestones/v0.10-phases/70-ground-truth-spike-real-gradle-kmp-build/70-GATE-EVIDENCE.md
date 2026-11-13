# Phase 70 Gate Evidence — Ground-Truth Spike: Real Gradle KMP Build (KMP-01)

**Measured:** 2026-10-06 (plans 70-01 through 70-03) and 2026-10-07 (plan 70-04, CLOSING, this document) ·
**Requirement:** KMP-01 · **Tools:** Gradle 9.6.1 (wrapper-pinned, `gradle/wrapper/gradle-wrapper.properties`,
unchanged by this phase), Kotlin (KGP) 2.4.0, Java 21, Scala 3.9.0 (both `kettleScalaLtsVersion`/
`kettleScalaLatestVersion` pinned to the same version this run).

This is Phase 70's designated closing-plan gate (70-04), backing all four of `ROADMAP.md`'s "#### Phase 70"
success criteria and making the KMP-01 bookkeeping call. Every quoted line below comes from a committed file
under `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/evidence/` or `70-VERDICT.md`, named per
quote — never a paraphrase presented as measurement. SC1–SC4's own verdicts were already rendered PASS by
`70-VERDICT.md` (written by plan 70-03, before any blanket gate ran); this document re-confirms each is
unchanged by the gate, then adds the gate result itself and the KMP-01 bookkeeping call.

---

## Gate

Both Scala legs of `scripts/blanket-gate.sh` (default args, `check --rerun-tasks`) were run against
`HEAD=e34b2d9c6ad19fce7177f0c4b6bc583e0607f5c3`. Full detail in `evidence/70-04-gate-and-scope.txt`; summarized
here.

From `evidence/70-04-gate-and-scope.txt`'s `## Machine-readable` block, quoted verbatim:

```
GATE-OVERALL: FAIL
GATE-LEG-LATEST-RESULT: FAIL
GATE-LEG-LTS-RESULT: CANCELLED
GATE-LATEST-TESTS: 2192
GATE-LATEST-FAILURES: 2
GATE-LATEST-ERRORS: 0
GATE-LTS-TESTS: 1611
GATE-LTS-FAILURES: 2
GATE-LTS-ERRORS: 0
GATE-HTTP-429-LATEST: 0
GATE-HTTP-429-LTS: 0
GATE-PHASE-TESTS-GREEN-LATEST: true
GATE-PHASE-TESTS-GREEN-LTS: true
GATE-LINUXX64-LATEST: ran
GATE-LINUXX64-LTS: ran
```

**Triage (full detail: `evidence/70-04-gate-and-scope.txt` `## Failure triage`).** The literal, JUnit-XML-
measured result is `FAIL` (latest) / `CANCELLED` (lts, killed early per `blanket-gate.sh`'s own "a leg that
fails cancels the other" design, after independently reproducing the SAME failures first). Three distinct
failures, byte-identical on both legs: (1) `:kettle-runtime:compileTestScala` — a compile error, not a test
failure, in `RuntimeTestSupport.DiscardingContinuation` overriding `kotlin.coroutines.Continuation`; (2)
`DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match`
(`IncompatibleClassChangeError`); (3) `RequestBodyFixtureTest > a Scala subclass implements only the
genuinely abstract members` (an `AssertionFailedError` on an expected-RED-before-fix probe, now seeing a
different compile error than originally pinned). **All three independently reproduce byte-for-byte on
`7df34e90`** (the last commit of v0.9, one commit before Phase 70/v0.10 began — confirmed via a disposable
worktree + the gate's own cached `GRADLE_USER_HOME`, zero re-download) — **confirmed PRE-EXISTING, not a
Phase 70 regression.** None of the three failing modules/files (`kettle-runtime`, `kettle-testkit`) appears
anywhere in Phase 70's own frozen boundary (`SCOPE-MAIN-SRC-FILES: 0`, below). Logged to this phase's new
`deferred-items.md`, not fixed — outside this phase's own scope (KMP-01's four success criteria, not a
general engine-hardening pass) per this project's scope-boundary discipline.

Real HTTP-429 count, both legs: **0** (`GATE-HTTP-429-LATEST`/`GATE-HTTP-429-LTS` both `0` — the two raw
`grep -ci 429` hits on the `latest` log are substrings of an unrelated temp-file name, inspected directly, not
a real rate-limit). The `TargetNameSpikeTest`/`DerivedTastyLoadSweep` flake class ran clean (2/2) on both legs
— NOT OBSERVED this run.

Phase 70's own three committed test classes were independently confirmed green on both legs, in this same
real whole-build gate run:

```
GATE-KETTLEKMPGROUNDTRUTHTEST-LATEST: 6/6 (0 failures)        GATE-KETTLEKMPGROUNDTRUTHTEST-LTS: 6/6 (0 failures)
GATE-KETTLEKMPGROUNDTRUTHDUALTARGETTEST-LATEST: 9/9 (0 failures)  GATE-KETTLEKMPGROUNDTRUTHDUALTARGETTEST-LTS: 9/9 (0 failures)
GATE-KMPLIBRARYMETADATASKEWTEST-LATEST: 11/11 (0 failures)     GATE-KMPLIBRARYMETADATASKEWTEST-LTS: 11/11 (0 failures)
```

26/26 test cases across the three classes, both legs, zero failures — matching 70-01's 6/6, 70-03's 9/9, and
70-02's 11/11 own prior per-plan measurements exactly, now reconfirmed from a fresh `--rerun-tasks` whole-build
gate rather than a targeted run. `DUAL-LINUXX64-MEASURED: yes` on both legs — `linuxX64` ran for real, not
merely toolchain-gated-and-skipped.

**The gate changed nothing about SC1–SC4's own conclusions below** (all four were already measured and PASSed
by `70-VERDICT.md`, written by plan 70-03, before this gate ran): the three failing tests belong to modules no
SC references, and the two KMP-specific modules (`kettle-gradle-plugin`, `kettle-metadata-frontend`) are
fully green, both legs.

---

## SC1 — real jvm()-only KMP build; actual declarations structurally ordinary

> A real, minimal `kotlin("multiplatform") { jvm() }` module (`commonMain` + `jvmMain`, covering
> `expect`/`actual` class/fun/val/object/interface/annotation class/typealias) builds via a real
> `./gradlew` invocation with Kettle's real, unmodified `kettle-compiler-plugin` applied, and the
> derived TASTY for every `actual` declaration is confirmed structurally ordinary — zero `isExpect`
> nodes ever reach `IrModuleExtractor` — recorded in a written, evidence-backed spike verdict.

## Verdict: PASS

Unchanged from `70-VERDICT.md`'s own SC1 verdict. From `evidence/70-01-kmp-jvm-ground-truth.txt`'s
`## Machine-readable` block, quoted verbatim (re-confirmed green this gate: `GATE-KETTLEKMPGROUNDTRUTHTEST-
LATEST: 6/6`, both legs):

```
KMP-JVM-COMPILE-TASK: :compileKotlinJvm
KMP-JVM-COMPILE-OUTCOME: SUCCESS
KMP-ATTRIBUTION-TASK: :kettleAttachTastyjvmMain
KMP-ATTRIBUTION-OUTCOME: SUCCESS
KMP-CONTROL-TASTY-FILES-IDENTICAL: true
KMP-CONTROL-CLASS-FILES-IDENTICAL: true
KMP-TASTY-BYTE-IDENTICAL-COUNT: 5/5
KMP-STRUCTURAL-DECLS-COMPARED: 7
KMP-STRUCTURAL-DECLS-EQUAL: 7
KMP-EXPECT-ONLY-ARTIFACTS: none
KMP-POSITIVE-CONTROL-COMMON-PACKAGE-TASTY: true
KMP-KETTLE-DIAGNOSTICS-KMP: 0
KMP-KETTLE-DIAGNOSTICS-CONTROL: 0
```

Every `actual` declaration derives byte-identical (`KMP-TASTY-BYTE-IDENTICAL-COUNT: 5/5`) and structurally
identical (`KMP-STRUCTURAL-DECLS-EQUAL: 7/7`) output compared to a plain `kotlin("jvm")` control, while the
`expect`-only file produces zero JVM artifacts (`KMP-EXPECT-ONLY-ARTIFACTS: none`) and the positive control in
the same source set does produce one (`KMP-POSITIVE-CONTROL-COMMON-PACKAGE-TASTY: true`). **Inference-chain
limit, carried forward unchanged:** a direct IR-node-level count of `isExpect` nodes reaching
`IrGenerationExtension.generate` is NOT available without instrumenting `kettle-compiler-plugin`'s own
production code, which this phase is scoped not to do; the real `-Xfragment-sources`/`-Xmulti-platform` args
plus the byte/structural-identity differential is the strongest available real-Gradle-level substitute,
stated exactly as `70-VERDICT.md`'s own SC1 section states it.

---

## SC2 — second, non-JVM target sharing commonMain

> The same module, with a second, non-JVM target added alongside `jvm()` (e.g. `linuxX64()`) sharing the
> same `commonMain`, is built the same real way; the verdict records whether this routes through the
> same single-fragment actualization path Kettle's hook already sees, or differently — either outcome
> is a located, measured finding, not an assumption.

## Verdict: PASS

Unchanged from `70-VERDICT.md`'s own SC2 verdict. From `evidence/70-03-kmp-dual-target-gate.txt`'s
`## Machine-readable` block, quoted verbatim (re-confirmed green this gate:
`GATE-KETTLEKMPGROUNDTRUTHDUALTARGETTEST-LATEST: 9/9`, both legs):

```
DUAL-JS-JVM-FRAGMENT-FLAGS-EQUAL-SINGLE-TARGET: true
DUAL-LINUXX64-JVM-FRAGMENT-FLAGS-EQUAL-SINGLE-TARGET: true
DUAL-JS-JVM-TASTY-SET-EQUALS-SINGLE-TARGET: true
DUAL-LINUXX64-JVM-TASTY-SET-EQUALS-SINGLE-TARGET: true
DUAL-JS-JVM-STRUCTURE-EQUALS-SINGLE-TARGET: 7/7
DUAL-LINUXX64-JVM-STRUCTURE-EQUALS-SINGLE-TARGET: 7/7
DUAL-JS-COMMONMAIN-COMPILE-COUNT: 3
DUAL-LINUXX64-COMMONMAIN-COMPILE-COUNT: 2
DUAL-LINUXX64-MEASURED: yes
```

Adding a second, non-JVM target does NOT change the single-fragment actualization path Kettle's JVM hook
already sees — the JVM target's own compile logs byte-identical `-Xfragment-*`/`-Xmulti-platform` flags
whether or not a `js`/`linuxX64` target also exists, and the derived `.tasty` set/structure are unchanged
(both variants). `linuxX64` was REALLY measured this gate run too (`GATE-LINUXX64-LATEST`/`GATE-LINUXX64-LTS`
both `ran`, re-confirming `DUAL-LINUXX64-MEASURED: yes` from a fresh whole-build gate) — not merely
toolchain-gated-and-skipped. ROADMAP's own criterion text uses "e.g. `linuxX64()`" (non-binding example); both
the always-run `js` leg and the really-measured `linuxX64` leg independently confirm the same conclusion.

---

## SC3 — isApplicable against the real task graph

> The real build confirms `kettle-gradle-plugin`'s `isApplicable` gate correctly applies Kettle's plugin
> to the module's `jvm()` compilation and correctly skips the non-JVM target's compilation — no misfire
> in either direction, checked directly against the real Gradle task graph.

## Verdict: PASS

Unchanged from `70-VERDICT.md`'s own SC3 verdict. From `evidence/70-03-kmp-dual-target-gate.txt`'s
`## Machine-readable` block, quoted verbatim:

```
DUAL-JS-KETTLE-ATTACHED-COMPILES: :compileKotlinJvm
DUAL-LINUXX64-KETTLE-ATTACHED-COMPILES: :compileKotlinJvm
DUAL-JS-ATTRIBUTION-TASKS-REGISTERED: kettleAttachTastyjvmMain,kettleAttachTastyjvmTest
DUAL-LINUXX64-ATTRIBUTION-TASKS-REGISTERED: kettleAttachTastyjvmMain,kettleAttachTastyjvmTest
DUAL-JS-NONJVM-COMPILE-OUTCOME: SUCCESS
DUAL-LINUXX64-NONJVM-COMPILE-OUTCOME: SUCCESS
DUAL-JS-TASTY-OUTSIDE-JVM-DIR: 0
DUAL-LINUXX64-TASTY-OUTSIDE-JVM-DIR: 0
```

Applied direction: `:compileKotlinJvm` is the ONLY compile task whose own logged kotlinc args ever carry
`kettle-compiler-plugin`, both variants. Skipped direction: the non-JVM compile still runs to real `SUCCESS`
with zero Kettle output anywhere outside the JVM classes dir. A real `tasks --all` invocation confirms the
REGISTERED task graph too (not just executed tasks): exactly `kettleAttachTastyjvmMain`/
`kettleAttachTastyjvmTest` register, both `platformType == jvm` compilations — correct in both directions.

---

## SC4 — metadata-version-skew pre-flight

> A metadata-version-skew pre-flight check — current published KMP-library `@Metadata` versions against
> Kettle's existing `readMetadataLenient` tolerance — is run and its result recorded in the same verdict
> document, re-confirming EXTRACT-04's mechanism on current releases rather than the stale two-version
> gap it was last measured against.

## Verdict: PASS

Unchanged from `70-VERDICT.md`'s own SC4 verdict. From `evidence/70-02-metadata-skew-preflight.txt`'s
`## Machine-readable` block, quoted verbatim (re-confirmed green this gate:
`GATE-KMPLIBRARYMETADATASKEWTEST-LATEST: 11/11`, both legs):

| library (coordinate) | with-metadata | lenient-ok | lenient-null | mv max | above ceiling |
| --- | --- | --- | --- | --- | --- |
| `org.jetbrains.kotlinx:atomicfu-jvm:0.33.0` | 46 | 46 | 0 | `[2, 2, 0]` | 0 |
| `org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.11.0` | 228 | 228 | 0 | `[2, 3, 0]` | 0 |
| `io.ktor:ktor-client-core-jvm:3.6.0` | 500 | 500 | 0 | `[2, 3, 0]` | 0 |

```
SKEW-READER-CEILING: [2, 4, 0]
SKEW-STRIP-CONTROL-DISTINGUISHES: true (kotlinx/atomicfu/AtomicArray)
```

All 774 `@Metadata`-bearing classes across all three current, published, real `-jvm` jars yield a non-null
`MetadataReader.readMetadataLenient` result; the highest observed metadata version (`[2, 3, 0]`) is strictly
below the pinned reader ceiling (`[2, 4, 0]`). This measures the lenient metadata READ only — see
`## What this phase does NOT claim` below.

---

## Frozen boundary

Computed from `evidence/70-04-gate-and-scope.txt`'s scope proof, not asserted — attribution-filtered to this
phase's own commits (`BASE=d9ee8079`, `BK=6bd8ab1f` "docs(70): create phase plan").

Full file list this phase's own commits touched (21 files):

```
.planning/ROADMAP.md
.planning/STATE.md
.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-01-PLAN.md
.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-01-SUMMARY.md
.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-02-PLAN.md
.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-02-SUMMARY.md
.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-03-PLAN.md
.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-03-SUMMARY.md
.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-04-PLAN.md
.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-VALIDATION.md
.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-VERDICT.md
.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/evidence/70-01-kmp-jvm-ground-truth.txt
.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/evidence/70-02-metadata-skew-preflight.txt
.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/evidence/70-03-kmp-dual-target-gate.txt
kettle-gradle-plugin/build.gradle.kts
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthDualTargetTest.kt
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthTest.kt
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleKmpSampleProject.kt
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KmpGroundTruthSupport.kt
kettle-metadata-frontend/build.gradle.kts
kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/KmpLibraryMetadataSkewTest.kt
```

```
SCOPE-PHASE-COMMIT-COUNT: 15
SCOPE-PHASE-FILES: 21
SCOPE-NON-PLANNING-FILES: 7
SCOPE-MAIN-SRC-FILES: 0
SCOPE-TEST-SRC-FILES: 5
SCOPE-BUILD-FILES: 2
SCOPE-FOREIGN-COMMITS: 0
SCOPE-PREMATURE-BOOKKEEPING-FILES: 0
```

`SCOPE-MAIN-SRC-FILES: 0` — zero `/src/main/` files anywhere in the phase; every measurement in SC1–SC4 above
comes from Kettle's real, UNMODIFIED production code, exactly as KMP-01 itself requires. `SCOPE-BUILD-FILES: 2`
(`kettle-gradle-plugin/build.gradle.kts`'s `testImplementation(libs.tasty.query)` line;
`kettle-metadata-frontend/build.gradle.kts`'s `kmpVersionSkewProbe` configuration) — both disclosed and
justified in 70-01/70-02's own SUMMARY.md, mechanical test-dependency additions, not production-behavior
changes. `SCOPE-FOREIGN-COMMITS: 0` — every commit in the phase's own range carries a `(70` or `(70-0N)` scope
tag. `SCOPE-PREMATURE-BOOKKEEPING-FILES: 0` against this guard's real target (`.planning/REQUIREMENTS.md`
touches, a Phase-70-level ROADMAP-checklist tick, or a `gsd-tools` state/roadmap/requirements-mutating
subcommand invocation, all before this plan's own Task 3) — see `evidence/70-04-gate-and-scope.txt`'s own
`## Boundary observations` #1 for the full accounting of why the LITERAL grep this plan's own
`important_context` specifies returns `2`, not `0`: those 2 touches (`.planning/ROADMAP.md`,
`.planning/STATE.md`) are the SAME established, already-disclosed per-plan convention every prior plan in this
phase — and every prior phase in this entire project's history — follows (each plan hand-edits its own
ROADMAP `**Plans**:` line-item and its own STATE.md `Current Position` narrative on close); the Phase-70-level
top-line ROADMAP checklist entry stays unticked until this plan's own Task 3, and zero commits before this
plan's own Task 3 touch `.planning/REQUIREMENTS.md` at all.

---

## New findings

1. **Three gate failures, newly surfaced by this closing plan's own full-build gate, independently confirmed
   PRE-EXISTING (not a Phase 70 regression)** — see `## Gate` above and `deferred-items.md` for full detail:
   `:kettle-runtime:compileTestScala`'s compile error, and two `kettle-testkit` test failures
   (`DataObjectFixtureTest`, `RequestBodyFixtureTest`), all three reproduced byte-identically against
   `7df34e90` (one commit before Phase 70 began), all three in modules this phase never touches.
2. All five "New findings" from `70-VERDICT.md` (70-01's own real-name corrections and scope-guard
   reconfirmation; 70-03's two corrected planning-time predictions on the attribution-task count and the
   Kotlin/Native toolchain availability; the real task-graph asymmetry between js/linuxX64 backends; 70-02's
   coordinate/version corrections) carry forward unchanged into this gate — none is altered by the blanket
   gate run, since none of SC1–SC4's own evidence files or test classes changed behavior this run.

---

## Carried-forward risks

| Failure mode | Status this run | Note |
|---|---|---|
| `TargetNameSpikeTest` / `DerivedTastyLoadSweep` flake class | `NOT OBSERVED` | 2/2 clean, both legs. |
| External Maven/Gradle-Plugin-Portal HTTP 429 rate limiting | `NOT OBSERVED` | 0 real 429s, both legs (the 2 raw `grep` hits on `latest` are a temp-filename substring, not a rate-limit). |
| `kettle-runtime:compileTestScala` / `kettle-testkit` (`DataObjectFixtureTest`, `RequestBodyFixtureTest`) pre-existing failures | `OBSERVED, NEW TO THIS GATE'S WRITTEN RECORD` | Confirmed pre-existing (predates Phase 70); logged to `deferred-items.md`, unassigned to any phase. A future phase picking up general engine hardening should check this list before assuming a clean baseline. |
| `linuxX64` real-Gradle gate coverage | `MEASURED, both legs` | `GATE-LINUXX64-LATEST`/`GATE-LINUXX64-LTS` both `ran` — not merely toolchain-gated-and-skipped. |

A single run (clean or not) does not retire a NOT-OBSERVED risk — it only shows the risk did not manifest on
this particular attempt.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s KMP-01 entry, quoted verbatim:

> **KMP-01**: A real, unmodified `./gradlew` build of a real `kotlin("multiplatform") { jvm() }` module,
> run through Kettle's real, unmodified `kettle-compiler-plugin`, confirms the direct-probe findings
> generalize: zero `expect` IR nodes reach `IrModuleExtractor`, every `actual` declaration is structurally
> ordinary. Also confirms `kettle-gradle-plugin`'s existing `isApplicable` JVM-only gate behaves correctly
> against a module declaring `jvm()` alongside a non-JVM target (e.g. `linuxX64()`) — the one shape no prior
> probe exercised.

Walking each clause in turn, against this document's own measured evidence:

**Clause (a) — "A real, unmodified `./gradlew` build ... Kettle's real, unmodified `kettle-compiler-plugin`":**
TRUE. `SCOPE-MAIN-SRC-FILES: 0` (zero production-code changes anywhere in the phase); every SC1–SC3
measurement above comes from a real `GradleRunner`/`./gradlew` invocation against the unmodified
`kettle-compiler-plugin`/`kettle-gradle-plugin` jars (`KMP-JVM-ARGS-HAS-KETTLE-PLUGIN: true` in
`evidence/70-01-kmp-jvm-ground-truth.txt`, confirming the real `-Xplugin=...kettle-compiler-plugin...jar` arg
on the real compile).

**Clause (b) — "zero `expect` IR nodes reach `IrModuleExtractor`":** TRUE, with its own stated limit. SC1's
inference chain (real `-Xplugin` presence, the real `-Xfragment-sources` line showing the `expect`-only file
folded into the SAME actualized single-module compile Kettle's hook runs inside, zero JVM output for that
file, byte/structurally identical `actual`-side output, zero Kettle diagnostics) is the strongest available
real-Gradle-level substitute for a direct IR-node count — NOT an equivalent replacement for it, exactly as
`70-VERDICT.md`'s own SC1 section states. This limit is disclosed, not hidden, and does not block the tick:
KMP-01's own clause (b) speaks to a conclusion ("zero... reach..."), and every real, measurable proxy for that
conclusion this project's own engine architecture permits (without instrumenting production code, out of
scope for every plan in this phase) agrees with it.

**Clause (c) — "every `actual` declaration is structurally ordinary":** TRUE. SC1: 7/7 structural
equivalence, 5/5 byte-identical TASTY, single-target. SC2: 7/7 structural equivalence unchanged by a second,
non-JVM target (both `js` and `linuxX64` variants) — `DUAL-JS-JVM-STRUCTURE-EQUALS-SINGLE-TARGET: 7/7`,
`DUAL-LINUXX64-JVM-STRUCTURE-EQUALS-SINGLE-TARGET: 7/7`.

**Clause (d) — "`isApplicable` ... behaves correctly against a module declaring `jvm()` alongside a non-JVM
target (e.g. `linuxX64()`)":** TRUE, measured against BOTH a `js()` and a `linuxX64()` non-JVM target (SC3):
`:compileKotlinJvm` is the only compile task ever carrying `kettle-compiler-plugin`, both directions, both
variants, checked against the REGISTERED task graph (`tasks --all`), not just executed tasks. KMP-01's own
"(e.g. `linuxX64()`)" is a non-binding example; this document measures both the named example AND the
always-run alternative, and both independently confirm the same conclusion.

**SC2's own PARTIAL-licensing clause, checked explicitly:** SC2 itself rendered a full PASS, not merely
PARTIAL — `linuxX64` was REALLY measured, not just toolchain-gated-and-skipped, on every single run across
70-03 (3 runs) and this gate (2 more legs, 5 total) — so the "SC2 PARTIAL does not itself block" allowance
`important_context` names is not needed here; it is noted only because `important_context` requires the
reasoning be written even when unused.

**SC4's own gating question, checked explicitly:** SC4 (metadata-version-skew pre-flight) is a Phase 70
success criterion but is NOT named anywhere in KMP-01's own literal text above (KMP-01 speaks only to
`expect`/`actual`/`isApplicable`; the metadata-skew mechanism is EXTRACT-04's, re-confirmed here as a phase
deliverable, not a KMP-01 clause). SC4's own PASS does not gate this call either way — it is recorded in this
document for completeness and for Phase 72's (KMP-06's) own benefit, not as a KMP-01-blocking input.

**Blocking conditions, checked explicitly:**

1. *Any of SC1/SC3 FAIL* — did not hold. Both PASS, unchanged by the gate.
2. *A red gate with a genuine regression* — this needs arguing, not a checkbox. `## Gate` above records
   `GATE-OVERALL: FAIL`. However, all three failing tests/tasks are independently confirmed, by direct
   reproduction against `7df34e90` (one commit before Phase 70 began), to be PRE-EXISTING — not caused by any
   Phase 70 commit, and not in any module Phase 70 touches (`SCOPE-MAIN-SRC-FILES: 0`; neither
   `kettle-runtime` nor `kettle-testkit` appears in the Frozen-boundary file list). Every module Phase 70's
   own commits DO touch (`kettle-gradle-plugin`: 84/84 green; `kettle-metadata-frontend`: 110/110 green) is
   unconditionally green, both legs. Read literally, "a red gate" is present; read as KMP-01's own test —
   whether the redness reflects on the real-Gradle KMP build/`isApplicable` claim — it does not. **This
   blocking condition is judged NOT to hold, for the reasons argued here, not asserted.**
3. *Any `/src/main/` change* — did not hold. `SCOPE-MAIN-SRC-FILES: 0`, confirmed by the full frozen-boundary
   file list above.

**The call: KMP-01 is ticked `[x]`/Validated.**

All four of KMP-01's own clauses are TRUE (clause (b) with its own disclosed, honest inference-chain limit,
not a gap in the call). None of the three blocking conditions holds, including "a red gate" — argued above
rather than assumed either way. SC4 (PASS) is recorded for completeness, not as a gating input, since KMP-01's
own text does not name it.

KMP-01-CALL: tick

---

## What this phase does NOT claim

- No end-to-end consumption of `atomicfu`/`kotlinx-serialization-core`/`ktor-client-core` through Kettle's
  consumer path (metadata extractor → mapper → scalac) — that is Phase 72's (KMP-06's) job. SC4 here measures
  the lenient metadata READ only.
- No real `scalac` compile + JVM execution of each `actual` declaration kind driven through this phase's own
  fixtures — SC1/SC2/SC3 measure the derived `.tasty`'s structural shape via `tasty-query`, not a round-trip
  Scala consumption. That full round-trip is Phase 72's regression-fixture sweep.
- No fix for the two already-known, separately-tracked engine gaps this milestone's research located
  (`expect`-side-only default parameter values narrowing the derived Scala facade; `actual typealias` to a
  generic platform class losing its alias name) — both are Phase 71's (KMP-04/KMP-05's) job; this phase only
  confirms the baseline extraction those fixes land against.
- No fix for the three pre-existing, out-of-scope gate failures this closing plan's own gate run surfaced
  (`kettle-runtime:compileTestScala`, `DataObjectFixtureTest`, `RequestBodyFixtureTest`) — logged to
  `deferred-items.md`, unassigned to any phase, confirmed to predate Phase 70 and to live in modules this
  phase never touches.
- JS and Native (linuxX64) compiled outputs (`.klib`, `.js`) are not read by Kettle at all, and this verdict
  makes no claim about them beyond "the non-JVM compile itself succeeds and carries no Kettle output."
- No direct IR-node-level (`isExpect`) count from inside `IrGenerationExtension.generate` — see SC1's own
  stated inference-chain limit above.
- Every fact in SC1–SC4 is pinned to Kotlin 2.4.0 / KGP 2.4.0 / Gradle 9.6.1 / Scala 3.9.0, on this one
  capture host (`macos`, JVM `os.arch=x86_64` under Rosetta 2) and says nothing about any other
  Kotlin/Gradle/Scala version combination or host architecture.
- This closes the PHASE, not the milestone. Phases 71–73 remain; KMP-02 through KMP-07 all stay Pending.
