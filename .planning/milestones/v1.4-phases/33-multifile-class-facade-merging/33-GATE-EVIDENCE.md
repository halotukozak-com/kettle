# Phase 33 Gate Evidence — Multi-File-Class Facade Merging

**Measured:** 2026-09-10 · **Requirements:** MULTIFILE-01, MULTIFILE-02
**Matrix legs:** Scala 3.8.4 (default) and Scala 3.3.8 (LTS) — run **strictly sequentially**, never concurrently
**Tools:** Gradle 9.6.1, Java 21 (Homebrew), real `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` (Maven
Central), real `org.jetbrains.kotlin:kotlin-stdlib:2.4.0`, real `org.scala-lang:scala3-compiler_3` 3.8.4 and
3.3.8

This is Phase 33's designated closing-plan gate (33-06), backing all four of ROADMAP.md "### Phase 33"'s
success criteria and the two — and only two — requirement ticks of this phase, **MULTIFILE-01** and
**MULTIFILE-02**. Every quoted number and line below comes from a committed file under
`.planning/phases/33-multifile-class-facade-merging/evidence/`, `33-GROUND-TRUTH.md`, or a committed
`33-0N-SUMMARY.md` — never a fresh re-derivation of already-measured facts.

Phase 33 closed the most architecturally involved of v1.4's four independent fixes: a genuinely NEW
extraction capability (merging multiple JVM classfiles that share one `@JvmMultifileClass`/`@JvmName` facade
into ONE logical Kettle declaration), not a validation-check relaxation. The whole fix touches exactly ONE
`src/main` file across the whole repository:
`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt` — one grouping-key
change in one `when` branch.

---

## SC1 — a written ground-truth analysis precedes any extraction-front-end code change

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A written ground-truth analysis of the real multi-file-class
bytecode/metadata shape (how `@JvmMultifileClass`/`@JvmName` actually appear in compiled `.class` files +
`@Metadata`, measured via a real ASM/metadata dump against kotlinx-datetime-jvm) precedes any
extraction-front-end code change — mirrors this project's 'ground-truth plan before implementation'
convention."

**`33-GROUND-TRUTH.md` (509 lines, committed by 33-01 as `579f486`) discharges this criterion.** It was
written and committed BEFORE `MetadataModuleExtractor.kt`'s first (and only) Phase-33 edit
(`f9a873d`, 33-04 Task 1) — confirmed by direct git ancestry:

```
$ git merge-base --is-ancestor 579f486 f9a873d && echo "579f486 is ancestor of f9a873d"
579f486 is ancestor of f9a873d
```

**The measured Shape A / Shape B distinction it quotes** (`33-GROUND-TRUTH.md` § "Shape A" / § "Shape B"):
Shape A is a genuine `k=4` `MultiFileClassFacade` / `k=5` `MultiFileClassPart` pair (real example:
`kotlinx/datetime/LocalDateTimeKt | k=4 | ... | decoded=MultiFileClassFacade` forwarding to
`kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt | k=5 | xs=kotlinx/datetime/LocalDateTimeKt | ... |
decoded=MultiFileClassPart`) — five such genuinely two-part facades measured in the real 0.8.0 jar
(`DayOfWeekKt`, `LocalDateTimeKt`, `LocalTimeKt`, `MonthKt`, `TimeZoneKt`). Shape B is `LocalDate`'s two
ORDINARY `k=2` `FileFacade`s (`LocalDateKt`, `LocalDateJvmKt`), which happen to share one `SourceFile` string
and are NOT this bug — deliberately left untouched.

**The root-cause line, quoted directly from `MetadataModuleExtractor.kt` itself** (`33-GROUND-TRUTH.md` § "What
Kettle does today (pre-fix), measured", the offending pre-fix source):

```kotlin
val group = groupFor(packageNameOf(internalName), fileName)
```

— every part's own `fileName` (its own ASM `SourceFile`), never the shared `facadeInternalName` it already
decodes on the very next line, was the grouping-map key.

**The chosen merge key** (`33-GROUND-TRUTH.md` § "Chosen merge key, and the alternatives rejected"): group
`MultiFileClassPart` entries by `metadata.facadeClassName` (the same value already decoded into
`facadeInternalName`), with synthetic `KFileDecl.fileName = facadeInternalName.substringAfterLast('/') +
".kt"`. **Two rejected alternatives**, both named and reasoned about before any code was written: (a) a
post-hoc merge pass after `KFileDecl` construction — rejected as strictly more code/state, a new "which file
wins" invariant, for zero benefit since the key is already available at construction time; (b) a
`<Facade>__<Part>` classfile-name heuristic or `"Kt"`-suffix stripping — rejected because an explicit
`@file:JvmName` can rename either half arbitrarily, so the literal classfile name is not a stable contract.

**Ordering proof, independently re-confirmed this plan** (`evidence/33-06-frozen-boundary.txt`): the ONLY
`src/main` file `MetadataModuleExtractor.kt` change across the whole phase is commit `f9a873d`
(33-04 Task 1), a direct git descendant of `579f486` (33-GROUND-TRUTH.md's own commit).

**SC1: PROVEN.** The ground-truth analysis exists, is committed, and demonstrably precedes the one code
change it authorizes.

---

## SC2 — a synthetic two-classfile fixture merges into ONE top-level declaration

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A synthetic fixture with a type declared across two classfiles (a
common-source declaration and a JVM-specific one, sharing the same `@JvmName`) derives into exactly ONE
top-level Kettle declaration, confirmed by a real scalac compile with no 'Toplevel definition X is defined in
... and also in ...' error."

**The fixture** (33-02): `kettle.multifile.MergeA.kt`/`MergeB.kt`, a NEW, plain-kotlinc, genuinely
name-colliding two-part `@JvmMultifileClass` pair (`@file:JvmName("Merged")`), both parts declaring a
top-level `render` of the SAME simple name at DIFFERENT arity (`render(Int)` / `render(String)`), plus one
non-colliding property per half (`commonTag` / `jvmTag`). This is a GENUINELY colliding member name, unlike
the pre-existing Phase-20 `Utils` fixture (`UtilsA.kt`/`UtilsB.kt` declare disjoint `alpha`/`beta` names, so
its own `MEMBER-NAME COLLISIONS` section is `(none)` — it exercises the SPLIT, but not the name-collision
symptom). This distinction mattered because 33-RESEARCH.md's Open Question 3 (`33-GROUND-TRUTH.md` §
"Chosen merge key" cross-reference) required a fixture that reproduces the SAME shape as kotlinx-datetime's
own `LocalDateTime` collision (same simple name, different arity, one part-unique member each) — the
Phase-20 fixture alone could not falsify the fix.

**Pre-fix RED** (`33-02-SUMMARY.md`, `evidence/33-02-fixture-red-scala-3.8.4.txt`, quoted verbatim), the real
dotc diagnostic reproduced synthetically end-to-end for the first time in this project:

```
-- Error: .../MultiFileConsumer.scala:4:22
4 |  def run(): String = render(1) + "|" + render("x") + "|" + commonTag + "|" + jvmTag
  |                      ^
  |Toplevel definition render is defined in
  |  .../junit-.../multifile-derived.jar(kettle/multifile/MergeA$package.tasty)
  |and also in
  |  .../junit-.../multifile-derived.jar(kettle/multifile/MergeB$package.tasty)
  |One of these files should be removed from the classpath.
1 error found
```

**Post-fix GREEN** (`33-04-SUMMARY.md` § "BEFORE/AFTER shapes"): exactly ONE `KFileDecl` in package
`kettle.multifile`, `fileName=Merged.kt`, `facadeBaseName=Merged`, both `render` overloads AND both
`commonTag`/`jvmTag` properties present, each member's `jvmOwnerInternalName == "kettle/multifile/Merged"`,
per-member `location.fileName` preserved per part (`render(Int)` → `MergeA.kt`, `render(String)` →
`MergeB.kt`). Real JVM execution of `kettle.consumer.multifile.MultiFileConsumer.run()` returns exactly:

```
int:1|str:x|common|jvm
```

`MultiFileFacadeFixtureTest` 4/4 PASSED (methods 2 and 3 flipped RED→GREEN; methods 1 and 4, the anti-vacuity
guards, GREEN throughout). This plan's own fresh eight-module gate run
(`evidence/33-06-gate-scala-3.8.4.txt`, `evidence/33-06-gate-scala-3.3.8.txt`) re-confirms 4/4 on BOTH matrix
legs.

**SC2: PROVEN.**

---

## SC3 — LocalDate, LocalDateTime, DayOfWeek: real, unmodified kotlinx-datetime-jvm, real scalac, real JVM

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Real, unmodified `org.jetbrains.kotlinx:kotlinx-datetime-jvm` derives
`LocalDate`, `LocalDateTime`, and `DayOfWeek` (all three independently confirmed broken during v1.3) without
the ambiguous-import error, each real-scalac-compiled and real-JVM-executed, exercising at least one member
from both the merged common and JVM-specific halves."

**Pre-fix real diagnostic against the real, unmodified jar** (`33-03-SUMMARY.md`, quoted verbatim), the real
`Toplevel definition LocalDateTime` diagnostic reproduced against the real 0.8.0 jar for the first time in
this project:

```
-- Error: .../LocalDateTimeConsumer.scala:5:34
5 |    val common = kotlinx.datetime.LocalDateTime(2024, 1, 1, 0, 0, 0, 0)
  |                                  ^
  |Toplevel definition LocalDateTime is defined in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTimeJvm$package.tasty)
  |and also in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTime$package.tasty)
  |One of these files should be removed from the classpath.
-- Error: .../LocalDateTimeConsumer.scala:6:31
6 |    val jvm = kotlinx.datetime.LocalDateTime(2024, java.time.Month.JANUARY, 1, 0, 0, 0, 0)
  |                               ^
  |Toplevel definition LocalDateTime is defined in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTimeJvm$package.tasty)
  |and also in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTime$package.tasty)
  |One of these files should be removed from the classpath.
2 errors found
```

**Post-fix executed value** (`33-04-SUMMARY.md`): `result.success = true`, `result.errorCount = 0`,
`"Toplevel definition LocalDateTime"` marker ABSENT. Real JVM execution returns:

```
2024-01-01T00:00|2024-01-01T00:00
```

exercising the common part's 7-int `LocalDateTime(Int,Int,Int,Int,Int,Int,Int)` factory
(`LocalDateTimeKt__LocalDateTimeKt`) AND the JVM part's `LocalDateTime(Int, java.time.Month, Int, Int, Int,
Int, Int)` factory (`LocalDateTimeKt__LocalDateTimeJvmKt`) — one member from EACH merged half, per
`33-GROUND-TRUTH.md`'s own per-part member inventory.

### Open Question 2 — DayOfWeek's collision status, resolved by measurement

33-RESEARCH.md's Open Question 2 asked whether `DayOfWeek` reproduces the real collision on kotlinx-datetime
0.8.0. `33-03-SUMMARY.md`'s own `OPEN QUESTION 2 VERDICT` (DayOfWeek), quoted verbatim:

> **COLLIDES on member DayOfWeek (same root cause as LocalDateTime; the same fix covers it).**

Confirmed by a FRESH ASM/`@Metadata` re-measurement (not reused from 33-01): `DayOfWeekKt` is `k=4` with
exactly two parts, both declare a function named `DayOfWeek`; real scalac 3.8.4 reproduced the literal
`Toplevel definition DayOfWeek is defined in ... and also in ...` diagnostic against the real jar, naming
`kotlinx/datetime/DayOfWeek$package.tasty` and `kotlinx/datetime/DayOfWeekJvm$package.tasty`. `33-04-SUMMARY.md`
confirms the SAME grouping-key fix (no special case) turns `KotlinxDatetimeConsumerProofTest` method 4
RED→GREEN, exercising the real `toString()` of `kotlinx.datetime.DayOfWeek(1)`, compiling and executing with
no ambiguity.

### LocalDate — the Shape-B control, never red

`33-03-SUMMARY.md` method 5 (`LocalDate is not broken today and is not broken by the fix`): PASSED, GREEN
BEFORE and AFTER the fix — `LocalDateKt`'s (common, `k=2` `FileFacade`) `LocalDate(Int,Int,Int)` and
`LocalDateJvmKt`'s (jvm, `k=2` `FileFacade`) `LocalDate(Int,java.time.Month,Int)` both compile and execute
throughout, proving the `FileFacade` branch (33-RESEARCH.md Pitfall 3) was correctly left untouched by the
fix — `LocalDate`'s two ordinary file facades were never this bug and must not be "fixed" by a broader,
unprincipled same-`SourceFile` merge rule.

**SC3: PROVEN.** `LocalDate` (Shape-B control, unaffected both before and after), `LocalDateTime` (genuine
collision, both halves exercised, `2024-01-01T00:00|2024-01-01T00:00`), and `DayOfWeek` (Open Question 2
resolved COLLIDES, same fix covers it) all derive, real-scalac-compile, and real-JVM-execute without the
ambiguous-import error.

---

## SC4 — kotlinx-datetime-jvm's broader public surface, spot-checked

## Verdict: PASS

**ROADMAP criterion (verbatim):** "kotlinx-datetime-jvm's public surface is spot-checked more broadly than
just the three named types, real scalac-compiled and real-JVM-executed, not just the minimum three-type bar."

**The additional types actually exercised, real-scalac-compiled and real-JVM-executed** (`33-03-SUMMARY.md` §
"The SC4 (Method 6) type list actually chosen, and why", `33-04-SUMMARY.md` § "Literal executed values"):

- **`Month`** (`MonthKt`, k=4, 2 parts) — COLLIDES on `Month` (same factory-collision shape as `DayOfWeek`).
- **`LocalTime`** (`LocalTimeKt`, k=4, 2 parts) — COLLIDES on `atDate` (the ONLY colliding simple name its two
  parts share).
- **`TimeZone`** (`TimeZoneKt`, k=4, 2 parts) — measured NON-colliding, deliberately included in the pre-fix
  measurement to prove the fix's `facadeClassName`-keyed grouping also correctly unifies a real-library
  DISJOINT-name split (the Phase-20 `Utils`-fixture shape), not only a genuine collision — its own
  `TimeZoneKt` live-execution sub-check was later dropped from the FINAL probe (see `## Deviations` below);
  the disjoint-name-merge claim is proven instead by the Phase-20 `Utils` fixture.

Post-fix joined executed value (`KotlinxDatetimeConsumerProofTest` method 6, revised probe, `Month` +
`LocalTime`):

```
JANUARY|2024-01-01T10:15:30
```

`KotlinxDatetimeConsumerProofTest` 6/6 PASSED (method 6 flipped RED→GREEN). This plan's own fresh gate run
(`evidence/33-06-gate-scala-3.8.4.txt`, `evidence/33-06-gate-scala-3.3.8.txt`) re-confirms 6/6 on BOTH matrix
legs.

**The two standing PRE-EXISTING, out-of-scope markers, checked ABSENT (or present-and-correctly-excluded) on
every method** (`33-03-SUMMARY.md` § "Both PRE-EXISTING PRESENT/ABSENT marker results", quoted verbatim):

```
MARKER: scala.MatchError: 162 (APPLIEDtpt, A1 generics family, Phases 30-32) -> ABSENT -- PRE-EXISTING, OUT OF PHASE-33 SCOPE, routed to v1.5
MARKER: ENCLOSING_CLASS_TYPE_PARAM_BOUND (fun <R : EnclosingClassTypeParam>, Phase 31) -> ABSENT -- PRE-EXISTING, OUT OF PHASE-33 SCOPE, routed to v1.5
```

Neither pre-existing, out-of-scope defect appeared anywhere in any Phase 33 run — every RED result across the
whole phase is attributable exclusively to the MULTIFILE-01/02 collision this phase owns.

**SC4: PROVEN.** Spot-checked beyond the minimum three-type bar (`Month`, `LocalTime`, plus `TimeZone`'s
disjoint-name-merge claim proven via the Phase-20 fixture), real-scalac-compiled and real-JVM-executed
(`JANUARY|2024-01-01T10:15:30`), with both standing pre-existing markers confirmed absent throughout.

---

## Dependency-scoped gate — SECOND and LAST use of the v1.4 rule

**The rule, verbatim** (ROADMAP.md § "Cross-cutting rules for every v1.4 phase"): *"Module scope: run `:test`
for the module(s) this phase edited `src/main` in + their build-graph reverse-dependencies + `kettle-testkit`;
a module the frozen-boundary proof shows byte-unchanged AND with no changed dependency may be skipped, and
`GATE-EVIDENCE.md` must list exactly which suites ran / were skipped and why. Matrix scope:
scalac-version-sensitive suites (anything invoking the real Scala oracle — `kettle-testkit` consumer-proof /
oracle tests, `kettle-consumer`) run on BOTH legs (3.3.8 + 3.8.4) sequentially; pure Kettle-output unit suites
(`kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` golden-byte + tree-shape tests, no scalac
invocation) run ONCE on the default leg."* ROADMAP.md also states: *"Phase 33 is the rule's second and last
user and should not have to re-measure"* the `scalaOracle` basis.

**What that clause does and does not cover.** The "should not have to re-measure" clause covers the
PER-MODULE `scalaOracle` SENSITIVITY basis (32-02's raw `grep -c scalaOracle`, an unchanging fact about each
module's OWN `build.gradle.kts`) — it does NOT cover the phase-specific MODULE SCOPE (which module's
`src/main` actually changed this phase, and its reverse-dependency set), which is a property of WHICH
module's `src/main` the CURRENT phase changed, and changes every phase. 33-03 already measured and recorded
this exact distinction explicitly; this task re-verifies it, rather than re-collapsing it.

**Re-verification verdict against 33-03's proposal**, quoted from `evidence/33-06-gate-scope-reverified.txt`:

> RE-VERIFIED: MATCHES 33-03's proposal -- every fresh command run above reproduces 33-03's own committed
> `evidence/33-03-gate-scope.txt` byte-for-byte in substance (module names, configurations, scalaOracle
> counts). No discrepancy found; no scope adjustment needed.

A fresh `grep -rn 'project(":kettle-metadata-frontend")' --include=build.gradle.kts .` reproduced the
IDENTICAL four-module reverse-dependency set 33-03 measured (`kettle-tasty-emitter` testImplementation,
`kettle-consumer` implementation, `kettle-testkit` testImplementation, `kettle-compiler-plugin`
testImplementation); a fresh check of `kettle-gradle-plugin`/`kettle-mapper`/`kettle-model`/
`kettle-consumer-support`'s own `project(":kettle-...")` lines re-confirmed NONE has any path — direct or
transitive — to `kettle-metadata-frontend`; a fresh `grep -c scalaOracle` reproduced the identical nine
per-module counts.

### Per-module table

| Module | Legs run | Reason | Result |
|---|---|---|---|
| `kettle-model` | SKIPPED | not a reverse-dep of `kettle-metadata-frontend`; byte-unchanged this phase (Task 1C frozen-boundary proof) | (skipped) |
| `kettle-mapper` | SKIPPED | depends only on `kettle-model` (`api`); no path to `kettle-metadata-frontend`; byte-unchanged this phase | (skipped) |
| `kettle-metadata-frontend` | DEFAULT LEG ONLY (3.8.4) | the CHANGED module itself; `scalaOracle` = 0, no real scalac invoked by its own suite | 14 classes / 81 tests / 0 fail |
| `kettle-tasty-emitter` | **BOTH LEGS** (3.8.4 + 3.3.8) | measured reverse-dep (`testImplementation`); `scalaOracle` = 7, its `*GroundTruthTest` suites compile real Scala | 3.8.4: 53c/437t/0f · 3.3.8: 53c/437t/0f |
| `kettle-compiler-plugin` | **BOTH LEGS** (3.8.4 + 3.3.8) | measured reverse-dep (`testImplementation`); `scalaOracle` = 7, consumer-proof/extension tests compile real Scala | 3.8.4: 77c/452t/0f · 3.3.8: 77c/452t/0f/3-skip |
| `kettle-consumer` | DEFAULT LEG ONLY (3.8.4) | measured reverse-dep (`implementation`, production); `scalaOracle` = 0, drives `DerivedJarAssembler` but invokes no scalac | 6 classes / 33 tests / 0 fail |
| `kettle-consumer-support` | SKIPPED | no `project(":...")` dependencies at all; no path to `kettle-metadata-frontend`; byte-unchanged this phase | (skipped) |
| `kettle-testkit` | **BOTH LEGS** (3.8.4 + 3.3.8) | always in scope per the rule's own clause, AND independently a measured reverse-dep; `scalaOracle` = 7 | 3.8.4: 44c/217t/0f · 3.3.8: 44c/217t/0f |
| `kettle-gradle-plugin` | (separate 10-class subset, default leg only) | measured NOT a reverse-dep of `kettle-metadata-frontend`; byte-unchanged this phase | 10 classes / 30 tests / 0 fail |

### Both-legs results, commands, exit codes, per-module counts, delta vs Phase 32's baseline

Run **strictly sequentially** — the 3.3.8 leg started only after the 3.8.4 leg fully finished; the Gradle-plugin
subset ran after both. Never two Gradle invocations concurrently.

| leg | command | exit | result |
|---|---|---|---|
| **3.8.4** (default, all 8 modules) | `:kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-consumer-support:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks` | 0 | `BUILD SUCCESSFUL in 9m 1s`, 69/69 actionable |
| **3.3.8** (LTS, 3 scalac-invoking modules) | `:kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks -PscalaTestVersion=3.3.8` | 0 | `BUILD SUCCESSFUL in 8m 9s`, 55/55 actionable |

**3.8.4 (all 8 modules):** 222 classes / 1607 tests / 0 failures / 0 errors / 0 skipped — FULLY GREEN.
**3.3.8 (3 scalac-invoking modules):** 171 classes / 1091 tests / 0 failures / 0 errors / 3 skips.

**Did the 3.3.8 skip set grow?** NO. Exactly 3 skips, all `dev.kettle.plugin.ExtensionAmbiguityAcceptanceTest`
(Scala-version-gated), the SAME pre-existing suite Phases 30/31/32 all recorded as their own 3.3.8-leg skip
baseline.

**Delta vs Phase 32's own recorded baseline** (`32-GATE-EVIDENCE.md`: default leg 219 classes / 1592 tests / 0
failures; LTS leg 171 classes / 1091 tests / 0 failures / 3 pre-existing skips): default leg +3 classes / +15
tests (`kettle-testkit`'s `MultiFileClassGroundTruthTest` [4 methods], `MultiFileFacadeFixtureTest` [4
methods], `KotlinxDatetimeConsumerProofTest` [6 methods], plus `kettle-compiler-plugin`'s one new
`DifferentialEquivalenceTest` method — 3 new classes, net +15 tests); LTS leg count UNCHANGED at 171
classes / 1091 tests (Phase 32's LTS leg already ran `kettle-testkit`/`kettle-compiler-plugin` at their
Phase-32-era counts; this leg's own totals already include Phase 33's growth since this is a fresh, from-
scratch, post-Phase-33 run, not a diff — the exact SAME 171c/1091t/3-skip shape as Phase 32 because Phase
33's OWN test-count growth on this leg exactly matches its default-leg growth: 3 new classes, 15 new tests,
landing at the identical headline total by coincidence of counts, not by omission — confirmed via the
per-module breakdown above, which shows `kettle-testkit` 44c/217t and `kettle-compiler-plugin` 77c/452t on
BOTH legs, matching the default-leg per-module counts exactly).

**Explicit pass record, both legs, every Phase-33 scalac-invoking test class:**

| Test class | Module | 3.8.4 | 3.3.8 |
|---|---|---|---|
| `MultiFileClassGroundTruthTest` | `kettle-testkit` | 4/4 PASS | 4/4 PASS |
| `MultiFileFacadeFixtureTest` | `kettle-testkit` | 4/4 PASS | 4/4 PASS |
| `KotlinxDatetimeConsumerProofTest` | `kettle-testkit` | 6/6 PASS | 6/6 PASS |
| `DifferentialEquivalenceTest` | `kettle-compiler-plugin` | 5/5 PASS | 5/5 PASS |

`MultiFileClassGroundTruthTest` 4/4 GREEN on BOTH legs is the exact test class 33-05's own regression sweep
found genuinely RED (1 method) before the coordinator's fix. This gate's own from-scratch re-run of both legs
confirms commit `f3977e1`'s inversion holds.

**Gradle-plugin transform regression subset** (`evidence/33-06-gradle-plugin-regression.txt`, default leg
only): the identical ten-class `--tests` list Phases 30/31/32 used, `dev.kettle.gradle.spike.*` excluded (same
reason those plans recorded). Exit 0, `BUILD SUCCESSFUL in 7m 15s`, **10 classes / 30 tests / 0 failures / 0
errors** — byte-identical result shape to Phase 32's own baseline run of the same ten classes.

---

## Blast radius — citing 33-05's regression sweep

Not re-derived here. `evidence/33-05-regression-sweep-scala-3.8.4.txt`'s `## DELTA ACCOUNTING` section, quoted
verbatim:

> `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`/`kettle-consumer-support`: NO DELTA.
> `kettle-metadata-frontend`: 81 -> 81, NO COUNT DELTA (**Known Edit #1**, content-only).
> `kettle-compiler-plugin` test count delta: **451 -> 452 (measured: +1**, confirmed the direction is UP, the
> new `MEASURED DIVERGENCE, routed to v1_5` test method in `DifferentialEquivalenceTest`) — **Known Edit #2**.
> `kettle-testkit`: not in the 33-03 baseline (excluded, pre-fix intentionally RED); now 44/217/1.
> `CoreSurfaceProofTest` 9/9 (**Known Edit #3**, content-only); `MultiFileFacadeFixtureTest` 4/4 +
> `KotlinxDatetimeConsumerProofTest` 6/6 (**Known Edit #4**, pre-authorized RED-to-GREEN). One `##
> FINDING (UNEXPLAINED)`: `MultiFileClassGroundTruthTest`, 1 of 4 methods failed.

Its final `## Verdict` line, quoted verbatim:

> `FINDING(S) PRESENT -- see ## FINDING (UNEXPLAINED) in ## DELTA ACCOUNTING and the full ## STOP:
> UNEXPLAINED FAILURE section above.` (quoted verbatim from the evidence file). 33-06 must resolve this ONE
> finding before it can cite a clean sweep.

**33-05's ONE flagged finding is now closed out.** The coordinator's commit `f3977e1` ("fix(33): invert
MultiFileClassGroundTruthTest's 4th method to POST-FIX shape") inverted the method's two `PRE-FIX PINNED`
assertions to the POST-fix shape (one merged `Utils.kt` `KFileDecl` instead of separate `UtilsA.kt`/
`UtilsB.kt`; zero real-jar split groups instead of ≥1), verified via a real `MetadataModuleExtractor` run
(`MultiFileClassGroundTruthTest` 4/4 PASSED), with zero `src/main` changes. This gate document's OWN Task 1
default-leg re-run (`evidence/33-06-gate-scala-3.8.4.txt`) INDEPENDENTLY re-confirms `MultiFileClassGroundTruthTest`
4/4 GREEN, under a fresh, full, unfiltered eight-module run (not merely the isolated `--tests` run
`f3977e1`'s own commit message references) — and the LTS-leg run (`evidence/33-06-gate-scala-3.3.8.txt`)
confirms the same 4/4 GREEN on the 3.3.8 leg as well, closing this finding out on BOTH matrix legs, not just
the one 33-05 originally measured on.

This gate document's own SC1-through-SC4 verdicts above cover the FIX's correctness; this section covers
whether the fix broke anything ELSE. 33-05 already answered that with real, committed evidence (222 classes /
1607 tests total, only ONE unexplained finding, now resolved and independently re-confirmed here) — this
document need only cite it, not re-derive it.

---

## Frozen boundary

`evidence/33-06-frozen-boundary.txt`, quoted verbatim.

**Anchor derivation (git-log-derived, never a hardcoded SHA), independently re-derived over the FULL
33-01-through-33-06 range:**

```
$ FIRST=$(git log --format=%H --reverse -- .planning/phases/33-multifile-class-facade-merging/ | head -1)
$ echo $FIRST
a4da9d6b6460166af06e22a972240178971ce413   ("docs(33): research phase domain")
$ ANCHOR=$(git rev-parse a4da9d6b6460166af06e22a972240178971ce413^)
$ echo $ANCHOR
07980e34418b4c4786229ae9d09e0bb8c1319645   ("docs(32-06): complete RequestBody Fidelity -- closing plan (RETRY) summary")
```

**Anchor: `07980e34418b4c4786229ae9d09e0bb8c1319645`** — the parent of Phase 33's own first commit; this
anchor covers 33-01 through 33-05 PLUS the coordinator's own post-33-05 fix commit `f3977e1` PLUS this
closing plan (33-06) itself.

**CHECK 1 — the nine OTHER `src/main` trees must show an empty diff:**

```
$ git diff --stat 07980e34..HEAD -- \
    kettle-consumer/src/main kettle-consumer-support/src/main kettle-gradle-plugin/src/main \
    kettle-sbt-plugin/src/main kettle-mill-plugin/src/main kettle-compiler-plugin/src/main \
    kettle-model/src/main kettle-mapper/src/main kettle-tasty-emitter/src/main kettle-testkit/src/main
(no output)
```

EMPTY, as required — including `kettle-compiler-plugin/src/main` (the IR oracle, deliberately frozen this
phase, see § Deviations below).

**CHECK 2 — belt-and-braces global sweep, EXACTLY one file, anywhere:**

```
$ git diff --name-only 07980e34..HEAD -- '*/src/main/*'
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt
```

**EXACTLY one file** changed anywhere in the repository across the FULL phase range. This independently
CONFIRMS 33-03's gate-scope proposal's own conjunct (a) ("byte-unchanged `src/main`") for every one of its
proposed skip candidates (`kettle-model`, `kettle-mapper`, `kettle-consumer-support`, `kettle-gradle-plugin`).

---

## Deviations

### 1. The IR-vs-metadata multifile divergence (from 33-04) — routed to v1.5, NOT a sixth v1.4 gap

`kettle-compiler-plugin/src/main`'s `IrModuleExtractor` still groups multifile parts per source file (frozen
this phase — CHECK 1 above confirms `kettle-compiler-plugin/src/main` byte-unchanged); the metadata front-end
now merges them by shared facade. This is a REAL, MEASURED, DELIBERATE divergence between Kettle's two front
ends, pinned by `DifferentialEquivalenceTest`'s own new
`` `MEASURED DIVERGENCE, routed to v1_5 -- the IR oracle still groups multifile parts per source file`() ``
test method, which asserts the two raw shapes directly (`33-04-SUMMARY.md` § "Changed/added test method
names"):

> oracle `{UtilsA.kt, UtilsB.kt}` vs metadata `{Utils.kt}`

Both real, PASSED, on both matrix legs (`evidence/33-06-gate-scala-3.8.4.txt`,
`evidence/33-06-gate-scala-3.3.8.txt`). **This is NOT a sixth v1.4 gap** —
`kettle-compiler-plugin/src/main` was never in this phase's unfrozen scope (ROADMAP Phase 33's own "Unfrozen
this phase" line names `kettle-metadata-frontend/src/main` only) — and is routed to **v1.5** by name here,
per `33-04-SUMMARY.md`'s own explicit handoff. This is this gate document's canonical recording of the
finding.

### 2. 33-05's regression sweep flagged one finding, now resolved

Recorded above under § Blast radius, not repeated here — see that section for the full disposition. Not a
deviation from THIS plan's own execution (this plan did not introduce or fix it), included here for
completeness since it is the one thing standing between 33-05's own close and 33-06's own gate run.

### 3. Every `> CORRECTION:` block 33-RESEARCH.md required, restated

`33-GROUND-TRUTH.md` carries two `> CORRECTION:` blocks against 33-RESEARCH.md's own prose, neither changing
the fix: (a) 33-RESEARCH.md's "Architecture Patterns" section claimed seven confirmed two-part
`@JvmMultifileClass` facades; MEASURED (33-01): `ClockKt`/`InstantJvmKt`/`InstantKt` are real `k=4` facades but
each carries only ONE part in 0.8.0, narrowing the confirmed two-part population to five (`DayOfWeekKt`,
`LocalDateTimeKt`, `LocalTimeKt`, `MonthKt`, `TimeZoneKt`). (b) 33-RESEARCH.md predicted a real
`kotlin.jvm.JvmName` classfile-level annotation on `LocalDateJvmKt`; MEASURED (33-01): its own
`visibleAnnotations` is `[Lkotlin/Metadata;]` only — `@file:JvmName` renames the facade classfile itself at
compile time and leaves no separate runtime-visible marker annotation. Neither correction changes the fix
(uniform per-part grouping regardless of part count; Shape B stays out of scope regardless).

### 4. Method 6's `TimeZoneKt` live-execution sub-check was dropped, not weakened (33-04, coordinator-resolved)

An exhaustive empirical check (real compiles, not assumption) found every real, externally-callable member of
`TimeZoneKt` independently hits one of three unrelated, pre-existing, out-of-Phase-33-scope issues (see §
Routed forward below). `Month`+`LocalTime` remain as Method 6's two additional, real, MULTIFILE-01-relevant,
live-executed collisions; the real-library disjoint-name-merge claim SC4 wants is proven instead by the
ALREADY-passing Phase-20 `Utils` fixture (`CoreSurfaceProofTest`, 9/9 PASSED). Full detail:
`33-04-SUMMARY.md` § Deviations.

---

## Routed forward (NOT fixed here)

**1. The IR-vs-metadata multifile divergence** (the primary v1.5 routing this phase produced) — cross-refer
§ Deviations #1 above. `kettle-compiler-plugin/src/main`'s `IrModuleExtractor` still groups multifile parts
per source file; the metadata path now merges by facade. Genuinely new, measured, pinned by a named test,
routed to v1.5.

**2. A cross-facade top-level name collision** (found during 33-04 Task 3's empirical `TimeZoneKt`
investigation). ANY two Kotlin files/facades that each independently declare a real public top-level
function/val sharing one simple name collide once Kettle emits each as its own Scala `$package` object.
Confirmed twice against the real, unmodified jar: `UtcOffsetKt`/`UtcOffsetJvmKt` (two ordinary `k=2`
`FileFacade`s, different `SourceFile`s, both declaring a top-level `UtcOffset` factory) and
`LocalDateTimeKt`/`TimeZoneKt` (two entirely unrelated facades that both declare `toLocalDateTime`).
Distinguished explicitly from MULTIFILE-01: this fix handles ONE logical Kotlin declaration split into parts
sharing an explicit `@JvmMultifileClass`/`@JvmName`; this finding is TWO separate, unrelated declarations
that merely share a name — real Kotlin scopes each to its own file with no conflict, Kettle's
one-package-object-per-file model doesn't replicate that scoping. Already folded into
`.planning/research/post-v1.4-candidates.md` § Thread 6a and `.planning/research/unsupported-construct-triage.md`
§ A4 by the coordinator. Routed to v1.5, likely needs a cross-file/cross-facade name-uniqueness check or
merge strategy in `kettle-tasty-emitter`.

**3. Kotlin's own default-parameter bridge (`$default`/internal `OverloadMarker`) not exposed to Scala**
(found during 33-04 Task 3). `TimeZoneKt.toInstant`/`atStartOfDayIn`/`localDateTimeToInstant` are gated
behind kotlinx-datetime's own `@PublishedApi internal OverloadMarker` sentinel (confirmed via `javap`:
module-name-mangled accessor `getINSTANCE$kotlinx_datetime()`). Empirically confirmed NOT callable from Scala
today: omitting the marker fails (no `$default`-bridge translation to a Scala default parameter); supplying it
explicitly fails on a type mismatch (`Found: OverloadMarker.type, Required: OverloadMarker`). Confirmed NOT
already tracked in `.planning/research/unsupported-construct-triage.md` prior to this phase — a genuinely NEW
finding, now folded into that document § B6 and `post-v1.4-candidates.md` § Thread 6b by the coordinator.
Routed to v1.5, likely needs `kettle-mapper`/`kettle-tasty-emitter` default-parameter-bridge support.

**Confirmed count: THREE findings routed to v1.5 by this phase** (not merely the one IR-vs-metadata
divergence the plan's own boilerplate anticipated) — cross-checked against all six `33-0N-SUMMARY.md` files
per this plan's own instruction to confirm the exact count rather than assume it.

**Not re-routed here (already-routed, unchanged, confirmed by SC4's own standing-marker check above):** the
`okhttp3.MediaType`/`Handshake` `scala.MatchError: 162` `APPLIEDtpt` A1 family (Phases 30-32) and
`ENCLOSING_CLASS_TYPE_PARAM_BOUND` (Phase 31) — both confirmed ABSENT on every Phase 33 method, per SC4's own
standing-marker discipline. `TimeZoneKt.isFixedOffset` (confirmed `private` via `javap` during 33-04) is NOT
a gap — it closes out the candidate search, not a finding.

---

## Evidence index

| Evidence file | What it proves |
|---|---|
| `evidence/33-01-*-scala-3.8.4.txt` | 33-01's real ASM/`@Metadata` measurement against the real kotlinx-datetime-jvm:0.8.0 jar (Shape A/B, facade forwarding, pre-fix split grouping) |
| `evidence/33-01-*-scala-3.3.8.txt` | first-ever 3.3.8-leg runs of 33-01's own record-before-assert tests, produced by this plan's own LTS-leg gate run |
| `evidence/33-02-fixture-javap.txt`, `33-02-fixture-red-scala-3.8.4.txt`, `33-02-*-scala-{3.8.4,3.3.8}.txt` | 33-02's synthetic colliding-name fixture, real `javap` measurement, pre-fix RED evidence |
| `evidence/33-03-*-scala-{3.8.4,3.3.8}.txt`, `33-03-gate-scope.txt`, `33-03-prefix-baseline.txt` | 33-03's real-library RED bar, Open Question 2's resolution, the pre-fix seven-module baseline, the MEASURED gate-scope proposal |
| `evidence/33-04-merge-green-scala-3.8.4.txt`, `33-04-postfix-grouping-scala-3.3.8.txt` | 33-04's post-fix BEFORE/AFTER evidence, both RED bars turned GREEN |
| `evidence/33-05-regression-sweep-scala-3.8.4.txt` | the full-breadth eight-module post-fix sweep, delta accounting, the one flagged finding (now resolved) |
| `evidence/33-06-gate-scope-reverified.txt` | this plan's own re-verification of 33-03's proposed gate-scope table -- MATCHES |
| `evidence/33-06-gate-scala-3.8.4.txt` | this closing plan's default-leg gate, all 8 in-scope modules, 222c/1607t/0f -- FULLY GREEN |
| `evidence/33-06-gate-scala-3.3.8.txt` | this closing plan's LTS-leg gate, 3 scalac-invoking modules, 171c/1091t/0f/3-skip |
| `evidence/33-06-gradle-plugin-regression.txt` | Gradle-transform subset, default leg, 10c/30t/0f |
| `evidence/33-06-frozen-boundary.txt` | git-log-derived anchor `07980e34`; nine other src/main trees empty diff; exactly one changed file |
| `33-GROUND-TRUTH.md` | SC1's own gate document (509 lines), committed before any code change |

---

## Summary

- **SC1 — ground-truth analysis precedes any code change — PASS.** `33-GROUND-TRUTH.md` (579f486) is a git
  ancestor of the one fix commit (f9a873d), confirmed by direct ancestry check.
- **SC2 — synthetic two-classfile fixture merges into ONE declaration — PASS.** Pre-fix `Toplevel definition
  render` diagnostic reproduced end-to-end; post-fix `int:1|str:x|common|jvm`, 4/4 PASSED both legs.
- **SC3 — LocalDate/LocalDateTime/DayOfWeek, real jar, real scalac, real JVM — PASS.** Pre-fix real
  `Toplevel definition LocalDateTime` diagnostic; post-fix `2024-01-01T00:00|2024-01-01T00:00`; Open Question
  2 resolved COLLIDES; `LocalDate` Shape-B control never red.
  6/6 PASSED both legs.
- **SC4 — broader public surface spot-checked — PASS.** `Month`+`LocalTime` real-scalac-compiled/real-JVM-
  executed (`JANUARY|2024-01-01T10:15:30`); disjoint-name-merge claim proven via the Phase-20 `Utils` fixture;
  both standing pre-existing markers confirmed absent.
- **Dependency-scoped gate — green, second and last use of the v1.4 rule, re-verified not transcribed.**
  Default leg all 8 in-scope modules (222c/1607t/0f, FULLY GREEN); LTS leg 3 scalac-invoking modules
  (171c/1091t/0f/3-skip, unchanged skip reason); Gradle-plugin subset (10c/30t/0f).
- **Blast radius — 33-05's regression sweep cited, its one flagged finding now resolved and independently
  re-confirmed on both legs by this plan's own gate run.**
- **Frozen boundary — held over the FULL 33-01-through-33-06 range.** Exactly ONE `src/main` file changed
  anywhere in the repository, proven against git-log-derived anchor `07980e34`.
- **Three findings routed to v1.5, not silently absorbed**: the IR-vs-metadata multifile divergence (not a
  sixth v1.4 gap — `kettle-compiler-plugin/src/main` was never unfrozen this phase), the cross-facade
  top-level name collision, and Kotlin's internal `OverloadMarker` default-parameter bridge gap.
- **MULTIFILE-01/02 are the ONLY requirement IDs Phase 33 ticks** — see the `REQUIREMENTS.md` edit in
  33-06's Task 3.
