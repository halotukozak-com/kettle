# Phase 60 Gate Evidence — F-Bounded Class-Level Type Parameter Pickler Fix

**Measured:** 2026-09-28/29 (plans 60-01..60-03 built the ground truth/writer/guard-narrowing test-first;
this plan, 60-04, is the CLOSING plan and ran the SC4 regression re-verification plus the both-legs blanket
gate) · **Requirements:** BOUNDS-02 (class-level half) · **Tools:** Gradle 9.6.1, Java 21, Kotlin 2.4.0, BOTH
Scala 3 matrix legs — default/latest 3.9.0 and LTS 3.3.8 (`-PscalaTestVersion=3.3.8`).

This is Phase 60's designated closing-plan gate (60-04), backing all four of `ROADMAP.md`'s "#### Phase 60"
success criteria. Plan commits: `79a36fe6`/`184ea71a`/`e7ebbd71` (60-01, ground-truth re-measurement),
`42039372`/`b9dbd90f`/`1f6e59c6` (60-02, TYPEREFsymbol writer), `44a8de4d`/`f4e608ba`/`1f1f208f`/`549389ec`/
`e3b6f5cc` (60-03, guard narrowing + SC1 proof + http4k check), `[Task 1 of this plan]` (60-04's own SC4
regression re-run and frozen boundary, committed `00dc90d2`). Every quoted line below comes from a committed
evidence file, this plan's own gate run's console log, or `git` output — never a paraphrase presented as
measurement.

---

## SC1 — CRTP class-level F-bound compiles, derives and executes

**ROADMAP criterion (verbatim):**

> A real CRTP-builder-shaped class-level F-bound (`class Builder<T : Builder<T>>`) compiles, derives, and
> executes on a real JVM without dotc's `[E046]` error.

**(a) Real compiler-plugin path (kotlinc + Kettle plugin + scalac + JVM), both legs, `evidence/60-03-rung3-
scala-3.9.0.txt` / `evidence/60-03-rung3-scala-3.3.8.txt`, quoted verbatim:**

```
[FBoundAcceptanceTest] RUNG3 3.9.0 Labeled run=1
[FBoundAcceptanceTest] RUNG3 3.9.0 Builder run=5 inherited=7 scalaSide=11
[FBoundAcceptanceTest] RUNG3 3.9.0 Sorter run=5
SC1-CRTP-EXECUTES: yes

[FBoundAcceptanceTest] RUNG3 3.3.8 Labeled run=1
[FBoundAcceptanceTest] RUNG3 3.3.8 Builder run=5 inherited=7 scalaSide=11
[FBoundAcceptanceTest] RUNG3 3.3.8 Sorter run=5
SC1-CRTP-EXECUTES: yes
```

`Builder` (`new Builder[Counter](2).total(new Counter(3))`): `run=5` — the CRTP self-referencing class-level
bound. `inherited=7`/`scalaSide=11` prove a real Scala subclass (`Leaf extends Builder[Leaf](1)`) also
derives and executes correctly through the Kettle-derived open class. `Sorter` (argument-position
self-reference): `run=5`. Both legs, `TEST-dev.kettle.plugin.FBoundAcceptanceTest.xml`: `tests="6"
skipped="0" failures="0" errors="0"`.

**(b) This gate's own re-run reproduces the identical green result, both attempts, both legs** (this plan's
own `evidence/60-04-blanket-gate.txt`): `FBoundAcceptanceTest` 6/6 `PASSED`, zero failures/skips, on both
legs, in BOTH of this gate's two attempts (32/32 leg-class-attempt combinations green for the full
SC-critical class list, of which `FBoundAcceptanceTest` is one).

**(c) Zero `Cyclic reference`/`MatchError: 162`.** `ClassLevelFBoundShapeAcceptanceTest` (5/5, both legs,
this gate's own re-run) independently pins the exact TASTY tag/address shape the writer emits for both
Sorter and Builder, matching 60-01's own native ground truth (see SC2 below) and confirming no regression
was introduced by 60-03's own guard-narrowing commit.

### Verdict: PASS

---

## SC2 — Native TYPEREFsymbol ground truth before the writer

**ROADMAP criterion (verbatim):**

> A real dotc-compiled TASTY dump of an equivalent hand-written Scala F-bounded class is studied and matched
> in `TYPEREFsymbol` shape before the writer is coded — a ground-truth spike, not a spec-only design.

**(a) Commit order, ground-truth-before-writer, proven by `git log`:**

```
184ea71a test(60-01): measure native CRTP class-level f-bound TASTY and address targets
...
42039372 test(60-02): class-level f-bound must match native TYPEREFsymbol shape (RED)
b9dbd90f fix(60-02): write class-level self-referencing bounds as TYPEREFsymbol addresses
```

`184ea71a` (60-01's own native-measurement commit) precedes `b9dbd90f` (60-02's own writer-fix commit) in
`git log` — the ground truth was measured and committed BEFORE any writer code existed, matching this
criterion's own literal requirement, not merely a design that happened to agree afterward.

**(b) Four `WRITER-SHAPE` decision lines, `evidence/60-01-native-fbound-ground-truth.txt`, quoted verbatim:**

```
WRITER-SHAPE self-reference: TYPEREFsymbol(116) -> <target> , prefix THIS(90) -> TYPEREFsymbol(116) -> <target> -> TERMREFpkg(64)
WRITER-SHAPE CRTP-HEAD-TAG: 116, target = the owning class's own TYPEDEF, prefix TERMREFpkg(64) only (no THIS)
WRITER-SHAPE CTOR-COPY: [133, 164, 61, 162, 111, 61, 111, 63] ; self-reference form: TYPEREFdirect ; Kettle today writes TYPEREFdirect via selfAwareConstructorLevelTypeParam
WRITER-SHAPE SCOPE: only a class-level TYPEPARAM whose own bound references itself (or, if CRTP-HEAD-TAG=116, the owner class) changes; every other class-type-parameter reference stays by-name
```

These four lines were frozen from real scalac's own compiled output (both legs, byte-identical) BEFORE
60-02 wrote a single line of writer code — Sorter's argument-position self-reference (`TYPEREFsymbol` with a
`THIS`-chained prefix) and Builder's CRTP head-position self-reference (`TYPEREFsymbol` with a bare
`TERMREFpkg` prefix, no `THIS`) are two genuinely DIFFERENT prefix shapes, both measured, both matched by the
writer 60-02 built.

**(c) `ClassLevelFBoundShapeAcceptanceTest`'s two shape tests (Kettle output tags/address targets == native
ground truth) are green on both legs, this gate's own re-run** (`evidence/60-04-blanket-gate.txt`): 5/5
`PASSED`, zero failures, both legs, both attempts.

### Verdict: PASS

---

## SC3 — Zero golden-byte movement

**ROADMAP criterion (verbatim):**

> Zero golden-byte movement on every existing non-self-referential `TYPEBOUNDS` fixture.

**(a) `evidence/60-02-golden-movement-scala-3.9.0.txt`, quoted verbatim:** `GOLDEN-MOVEMENT: none`. The
before/after `kettle-tasty-emitter:test` counts (65 classes both times; 551 → 558 tests) attribute every
single non-zero delta by name to `FBoundGroundTruthTest` (+3, 60-01's own ground-truth extension) and
`ClassLevelFBoundShapeAcceptanceTest` (+4, this phase's own RED-to-GREEN test) — every other golden-list
class (`Scala3TreePicklerTest`'s `GOLDEN_BOX_ASTS`/`GOLDEN_GENERIC_CTOR_ASTS`, every other `*GroundTruthTest`,
`EnclosingClassTypeParamBoundShapeAcceptanceTest`) stayed byte-identical.

**(b) The frozen boundary's own test-resource/golden diff is empty** (`evidence/60-04-frozen-boundary.txt`):

```
$ git diff --stat 78073d0d19b2893dfa7bf5f012da0061da17b1b5..HEAD -- '*/src/test/resources' '*golden*' ':!.planning'
(empty)
```

Zero real test-resource/golden-byte movement anywhere across the whole phase (78073d0d..00dc90d2, the full
BASE..HEAD range including all four plans).

**(c) Every pre-existing golden/ground-truth class ran green with zero skips on both legs, this gate's own
re-run** (`evidence/60-04-blanket-gate.txt`): `Scala3TreePicklerTest` 65/65, `IntersectionBoundShapeAcceptanceTest`
4/4, `IntersectionBoundGroundTruthTest` 8/8, `AppliedGenericShapeAcceptanceTest` 4/4,
`EnclosingClassTypeParamBoundShapeAcceptanceTest` 3/3, `TastyQueryReadBackTest` 6/6, `A1FixtureProofTest`
4/4, `ArrowModuleCompileSmokeTest` 5/5 — all zero failures/skips, both legs, both gate attempts.

### Verdict: PASS

---

## SC4 — Enclosing-class type-parameter bound re-verified

**ROADMAP criterion (verbatim):**

> A LENS-01-shaped regression fixture (a constructor-level type-parameter bound referencing an enclosing
> class type parameter) is re-verified in the same closing gate, not just the roadmap's one named CRTP
> example.

This is a REGRESSION re-verification of the enclosing-class-bound shape (http4k's `LensInjector<IN, OUT> {
fun <R : OUT> ... }`) already fixed and its refuse removed in v1.5 (`.planning/milestones/v1.5-phases/
37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md`, SC1 PASS: *"the enclosing-class-type-parameter-bound
construct is ACTUALLY SUPPORTED end-to-end ... real `owner` threaded into the pickler's `defDef` type-param-
bound writing"*), NOT a new fix by this phase. The `CLASS_LEVEL_APPLIED_FBOUND` guard this phase narrowed
(60-03) and the `TYPEREFsymbol` writer this phase built (60-02) are a different construct entirely (the
class's own F-bound), targeting a different pickler code path (`classLevelTypeParam`/`pickleClass`, not
`defDef`'s own `owner`-threading). SC4 proves this phase's new writer did NOT regress that separately-fixed
shape.

**(a) Task 1's own regression re-run, both legs, `evidence/60-04-sc4-regression-scala-3.9.0.txt` /
`evidence/60-04-sc4-regression-scala-3.3.8.txt`:** `EnclosingClassTypeParamBoundRefusalTest`,
`EnclosingClassTypeParamBoundShapeAcceptanceTest`, `PerUnitEmissionRobustnessTest`, and
`Http4kConsumerProofTest`'s own real-Lens test all green, and the four test files' own `git diff --stat`
against `BASE` (`78073d0d19b2893dfa7bf5f012da0061da17b1b5`) prints nothing (zero line changed on the three
first-named files) / adds only a NEW test with zero existing line removed or changed (`Http4kConsumerProofTest.kt`,
60-03's own addition) — `SC4-REGRESSION 3.9.0: GREEN`, `SC4-REGRESSION 3.3.8: GREEN`.

**(b) This gate's own re-run independently reproduces the same green result, both legs, both attempts**
(`evidence/60-04-blanket-gate.txt`): `EnclosingClassTypeParamBoundShapeAcceptanceTest` 3/3 `PASSED`,
`EnclosingClassTypeParamBoundRefusalTest` `tests="10" failures="0" errors="0"` (JUnit XML, kettle-mapper has
no per-test console logging configured, same disclosed pattern `59-GATE-EVIDENCE.md` already named),
`PerUnitEmissionRobustnessTest` `tests="4" failures="0" errors="0"` (JUnit XML, kettle-consumer), and
`Http4kConsumerProofTest` 13/13 `PASSED` — all zero failures/skips, both legs, both gate attempts.

**(c) The unmodified-files proof holds across the WHOLE phase, not just Task 1's own BASE..00dc90d2 range**
(`evidence/60-04-frozen-boundary.txt`): none of the three regression test files
(`EnclosingClassTypeParamBoundRefusalTest.kt`, `EnclosingClassTypeParamBoundShapeAcceptanceTest.kt`,
`PerUnitEmissionRobustnessTest.kt`) appear anywhere in Phase 60's own 11-commit file footprint.

### Verdict: PASS

---

## Call-site audit

The six `CALLSITE` lines from `60-02-SUMMARY.md` (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/
pickle/Scala3TreePickler.kt`), quoted verbatim:

- **CALLSITE classLevelTypeParam: changed** — this plan's own writer; now returns `Picked` and emits
  `TYPEREFsymbol` addresses for a self-referencing class-level bound (or one naming the owner class
  directly).
- **CALLSITE selfAwareConstructorLevelTypeParam: unchanged** — the ctor-copy production (`primaryConstructor`'s
  own re-pickle of the class's type parameters); 60-01 measured and 60-02 re-confirmed it already resolves a
  self-reference via the existing `TYPEREFdirect`/`selfReference` mechanism and does not cycle.
- **CALLSITE upperBoundTreePicked: unchanged** — feeds only `selfAwareConstructorLevelTypeParam` (the
  ctor-copy); never reached by `classLevelTypeParam`'s own TEMPLATE-level copy.
- **CALLSITE classParentApply: unchanged** — writes a class's own `extends Parent` clause, not a
  type-parameter bound; neither Sorter nor Builder extends an applied generic parent naming itself, so this
  call site is never reached by either named shape.
- **CALLSITE identTpt: unchanged** — writes trait parents and (via `selfAwareCtorParamTpt`'s own fallback)
  constructor parameter types, never a class-level `TYPEBOUNDS` lo/hi slot.
- **CALLSITE selfAwareCtorParamTpt: unchanged** — the primary constructor's own value-parameter type writer;
  the constructor's own type-parameter bounds still route through `selfAwareConstructorLevelTypeParam`/
  `upperBoundTreePicked`, untouched by this plan.

**Did the ctor copy need a change?** No. `primaryConstructor`'s own ctor-copy of the class type parameters
needed NO change — 60-01 measured (and 60-02/60-04 re-confirmed) it uses `TYPEBOUNDStpt`/`TYPEREFdirect`, a
production that never cycles (`WRITER-SHAPE CTOR-COPY` line above). `evidence/60-04-frozen-boundary.txt`
re-confirms the `owner = null` asymmetry line is intact: `selfAwareConstructorLevelTypeParam(param, owner =
null, ctorTypeParamLabels)` at `Scala3TreePickler.kt:311`, unchanged by this phase.

---

## Real-library check

60-03's http4k MARKER lines, identical both legs (`evidence/60-03-http4k-class-fbound-scala-3.9.0.txt` /
`evidence/60-03-http4k-class-fbound-scala-3.3.8.txt`), quoted verbatim as originally measured by 60-03:

```
MARKER: EnumParam.T refused -> no
MARKER: UriValueFactory.DOMAIN -> emitted
MARKER: EnumParam consumer compile -> FAILED
MARKER: EnumParam compile failure is ONLY the known kotlin.Enum mapping gap -> yes
MARKER: Cyclic reference -> ABSENT
```

`classRefusals (CLASS_LEVEL_APPLIED_FBOUND)`: `[org.http4k.routing.RoutingHandler.Self,
org.http4k.routing.TemplatedRoute.F]` — exactly the two sibling-referencing shapes, both legs.
`EnumParam.T` (self-referencing, `EnumParam<T : Enum<T>>`) is no longer refused and its owning
`ParamMeta.tasty` derives with no `Cyclic reference`/`MatchError: 162` — the guard/writer this phase owns are
measured correct for this shape; the consumer compile itself failed only because of a separate, pre-existing
`kotlin.Enum` BUILTINS name-mapping gap (`deferred-items.md`, 60-03's own finding, explicitly out of this
phase's `files_modified` scope). `UriValueFactory.DOMAIN` (no type-param reference) is now also emitted.
`RoutingHandler.Self`/`TemplatedRoute.F` (sibling-referencing) correctly stay refused.

**Update since 60-03 measured the above:** a foreign, concurrent-session commit (`1c64da4b`, landed on
`master` between this gate's own two attempts, NOT a 60-0N commit, NOT in this phase's `files_modified`
scope — full disclosure in `evidence/60-04-blanket-gate.txt`'s own "Foreign commits disclosure" section)
added `kotlin.Enum` to `Scala3TypeMapping.BUILTINS` and updated `Http4kConsumerProofTest.kt`'s own EnumParam
test to assert success. This gate's own attempt 2 (cut from `HEAD=1c64da4b`) independently reproduces the
new green result: `Http4kConsumerProofTest > real http4k's class-level f-bounded EnumParam derives and a
Scala 3 consumer compiles against it(Path) PASSED`, both legs. This is a welcome confirmation that the
class-level writer/guard this phase built are sound for a THIRD independent real-library shape beyond
Sorter/Builder — but it is not Phase 60's own work and is not counted toward any SC verdict above (SC1-SC4
never depended on EnumParam's own consumer compile succeeding; 60-03's own scope there was measured, not
forced).

---

## Structurally open

Class-level applied bounds the writer/guard still refuse, per this phase's own measured scope:

1. **A class-level bound that is one of several bounds** (`class Ranked<T> where T : Comparable<T>, T :
   java.io.Serializable`-shaped, or Kotlin's own multi-bound `where` syntax). `60-03-rung3-scala-*.txt`'s own
   `Ranked` diagnostic: *"class-level bound 'java.lang.Comparable[T]' is one of several bounds or references
   another type parameter; Kettle cannot yet emit this shape for a real Scala consumer"*. Not measured
   against a real dotc erasure choice (`erasedGlb`-shaped ambiguity, same family as `BOUNDS-01`'s own
   structurally-open residual) — no TASTY form has been frozen for it.
2. **A class-level bound naming a SIBLING type parameter** (`class Paired<A, B : Comparable<A>>`-shaped;
   real, measured examples: http4k's `org.http4k.routing.RoutingHandler.Self`/`TemplatedRoute.F`, both
   confirmed still refused on both legs by this gate's own real-library check above). No TASTY form has been
   measured for this shape either — `boundReferencesOtherTypeParam` (60-03) refuses it by construction,
   deliberately, not by omission.
3. **A self-referencing bound on a NESTED class.** The writer handles the OUTER class's own self-reference
   prefix (`classSymbolRef`/`classTypeParamSymbolRef`, both address a TYPEDEF via `TERMREFpkg`-only or
   `THIS`-chained prefixes measured for top-level classes) — no fixture exercises a nested class's own
   self-referencing class-level bound, so the prefix shape for that case is unmeasured, not merely untested.
4. **`kotlin.Enum`'s own BUILTINS mapping gap** (60-03's own New finding #1) is now CLOSED by the foreign
   commit disclosed above (`1c64da4b`) — no longer open, recorded here only for continuity with 60-03's own
   `deferred-items.md` (now deleted by that same foreign commit).

---

## Gate

```
./scripts/blanket-gate.sh
```

Full detail, both attempts, in `evidence/60-04-blanket-gate.txt`. Summary: **two attempts** (this plan's own
rule: "re-run that leg once, disclose both attempts" for a pre-existing/environmental classification).
Attempt 1 (`HEAD=00dc90d2`, this plan's own Task 1 commit) and attempt 2 (`HEAD=1c64da4b`, one foreign
commit later — see `## Real-library check` above) both produced the IDENTICAL result: `lts` leg FAIL,
`latest` leg CANCELLED (this script's own documented divergence from CI — a leg that fails cancels the
other early). Both attempts' failures are the SAME 51 test methods, confined ENTIRELY to
`kettle-gradle-plugin`'s own nested-build integration tests (Gradle/sbt/Mill/scala-cli sub-builds that must
resolve `kotlin-stdlib` from the network), with the IDENTICAL root cause both times: `Received status code
429 from server: Too Many Requests` from Maven Central / the Gradle Plugin Portal — a sustained,
environmental rate-limit outage spanning this gate's own ~75-minute combined run window, confirmed NOT
caused by any Phase 60 file (`kettle-gradle-plugin/src/main` is byte-unchanged by Phase 60's own 11 commits;
Phase 60's only two production files are `Scala3TreePickler.kt`/`KotlinToScala3Mapper.kt`, neither reachable
from those nested-build resolution steps).

**All 16 SC-critical classes this plan's own action step 2 names are green with ZERO failures/skips, on
BOTH legs, in BOTH attempts** (`ClassLevelFBoundShapeAcceptanceTest`, `FBoundGroundTruthTest`,
`Scala3TreePicklerTest`, `IntersectionBoundShapeAcceptanceTest`, `IntersectionBoundGroundTruthTest`,
`AppliedGenericShapeAcceptanceTest`, `EnclosingClassTypeParamBoundShapeAcceptanceTest`,
`EnclosingClassTypeParamBoundRefusalTest`, `ClassLevelFBoundNarrowingTest`,
`FBoundedMethodTypeParamNarrowingTest`, `FBoundAcceptanceTest`, `ArrowModuleCompileSmokeTest`,
`PerUnitEmissionRobustnessTest`, `Http4kConsumerProofTest`, `A1FixtureProofTest`, `TastyQueryReadBackTest`) —
32/32 leg-class-attempt combinations green. Per this plan's own classification rule, a failure confined to
an unrelated module with a fully-identified, reproduced-twice, network-class root cause is disclosed and
classified, not forced to green and not blocking SC1-SC4 (none of which depend on `kettle-gradle-plugin`).

**`git worktree list` before this task's first invocation** (recorded in `evidence/60-04-blanket-gate.txt`):
main worktree + `kettle-lts` + `.claude/worktrees/agent-a11cad7520f52a5f4` + two STALE `.gate-worktrees/*`
entries left over from a previously-interrupted gate run (both cut from the same `00dc90d2` HEAD; the
script's own `setup_worktree()` is idempotent against this and cleanly re-created both paths). **After**
this task's own cleanup (`git worktree remove --force` against only the two `.gate-worktrees/*` paths this
task itself created): only the main worktree remains — `kettle-lts` and the agent worktree vanished
independently during this task's own ~75-minute run window, evidently cleaned up by their own owning
concurrent sessions, NOT by this task (full disclosure in `evidence/60-04-blanket-gate.txt`).

### GATE-VERDICT: real, both attempts reproduced the identical, fully-classified, pre-existing/environmental
### `kettle-gradle-plugin`-only network-429 outage; every one of the 16 SC-critical classes this plan names
### is green with zero failures/skips on both legs, both attempts (32/32); zero Phase-60 file implicated.

---

## Frozen boundary

Computed from `git log`/`git diff --stat` (`evidence/60-04-frozen-boundary.txt`), not asserted. `BASE`
(immediately before 60-01's first commit, `docs(60): create phase plan`) = `78073d0d19b2893dfa7bf5f012da0061da17b1b5`.
`HEAD` (this plan's own Task 1 commit) = `2523951822da1f4a12d1fd8e9e7d072f7e21cd2c` — but per Task 1's own
already-committed evidence, the range through Task 1's own last commit (`00dc90d2`, this gate's own attempt
1 HEAD) is the one Task 1 itself proved.

**16 commits in the raw `BASE..HEAD` range** (through `00dc90d2`), **11 are Phase 60's own**: `79a36fe6`,
`184ea71a`, `e7ebbd71` (60-01); `42039372`, `b9dbd90f`, `1f6e59c6` (60-02); `44a8de4d`, `f4e608ba`,
`1f1f208f`, `549389ec`, `e3b6f5cc` (60-03). **5 are foreign**, landed by Phase 58's and Phase 59's own
closing plans executing concurrently on the same shared branch/working tree (matching this project's own
established `SCOPE-FOREIGN-COMMITS` precedent — `47/57/58/59-GATE-EVIDENCE.md`): `132a4018`/`56c24986`
(Phase 58's own closing commits), `2d95d8a3`/`6175d1ad`/`25239518` (Phase 59's own closing commits) — each
confirmed, individually, to touch ONLY `.planning/*` files.

**Production changes confined to exactly the 2 files every plan named**: `kettle-tasty-emitter/src/main/
kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/
KotlinToScala3Mapper.kt`. Zero golden/test-resource byte movement anywhere. Zero forbidden-path touch
(`kettle-model`, `kettle-compiler-plugin/src/main`, `kettle-metadata-frontend/src/main`,
`kettle-consumer/src/main` all empty over `BASE..HEAD`). The `primaryConstructor`'s own `owner = null`
asymmetry line (`Scala3TreePickler.kt:311`) is confirmed intact. Full detail:
`evidence/60-04-frozen-boundary.txt`.

**Beyond `00dc90d2`, this gate's OWN run window** (attempt 1 start through attempt 2 end and this task's own
finish) saw SIX further foreign commits from concurrent sessions, none tagged `60-0N`, none touching Phase
60's own two production files or any of the 16 SC-critical test classes' own source: `1c64da4b` (kotlin.Enum
BUILTINS fix, see `## Real-library check` above), `2c0dd2a1` (Phase 59 test-file reformat cleanup),
`b55147fa`/`c59f5810`/`b30dd30e`/`9854cf25` (Phase 61/62 planning-doc-only commits). Full disclosure,
commit-by-commit, in `evidence/60-04-blanket-gate.txt`'s own "Foreign commits disclosure" section.

**Zero `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` edits by 60-01, 60-02, 60-03, or this plan's own Tasks 1-2**
— consistent with every plan's own stated instruction that only this closing plan's Task 3 performs the
bookkeeping.

---

## New findings

1. **A sustained `kettle-gradle-plugin`-only network-429 outage, reproduced identically twice.** Both gate
   attempts (`~35 min` and `~33 min` apart) hit the EXACT SAME 51 failing test methods with the EXACT SAME
   `Received status code 429 from server: Too Many Requests` root cause (Maven Central / Gradle Plugin
   Portal). This is a genuinely new, disclosed environmental finding for this gate's own run window — not a
   Phase 60 regression (zero Phase 60 file is reachable from any of the 51 failing tests) and not previously
   recorded by any prior phase's own `*-GATE-EVIDENCE.md`.
2. **`scripts/blanket-gate.sh`'s own log-reset step overwrote attempt 1's raw console logs before this task
   could archive them to a separate file** — the same class of process gap `58/59-GATE-EVIDENCE.md` already
   disclosed for the worktree-removal case (`KETTLE_GATE_KEEP_WORKTREES` defaults to `"0"`), but a NEW
   variant: even with `KETTLE_GATE_KEEP_WORKTREES=1` set for BOTH attempts, `.gate-worktrees/logs/*.log` is
   unconditionally reset (`rm -f`) at the START of every invocation, regardless of that flag — so a
   two-attempt run must copy attempt N's logs to a separate path BEFORE starting attempt N+1, or lose them.
   This task's own attempt-1 measurements were captured via `grep`/`sed` against the live log during the run
   (quoted verbatim in `evidence/60-04-blanket-gate.txt`), not lost, but the raw file itself is gone.
   Recommendation for the next closing-plan author needing a multi-attempt gate: `cp -r .gate-worktrees/logs
   /a/safe/path` immediately after each attempt's own `GATE_EXIT` line, before invoking the script again.
3. **This gate's own gate window overlapped with unusually heavy concurrent-session activity** on the shared
   `master` branch (7 foreign commits total across both attempts and cleanup: one production BUILTINS fix
   directly resolving Phase 60's own 60-03 deferred item, one test-file reformat cleanup, five Phase 61/62
   planning-doc commits) plus two entire worktrees (`kettle-lts`, the agent worktree) being torn down by
   their own owning sessions mid-run. None of this affected Phase 60's own frozen boundary or any SC
   verdict, but it is the highest concurrent-commit volume any `*-GATE-EVIDENCE.md` in this project has
   disclosed to date.

No other divergence from `60-CONTEXT.md`/`60-RESEARCH.md` was found by this gate.

---

## What this phase did NOT do

- No change to `primaryConstructor`'s own `owner = null` — the ctor-copy production
  (`selfAwareConstructorLevelTypeParam`) already resolved its own self-reference via `TYPEREFdirect` and
  needed zero change, confirmed by 60-01's measurement and re-confirmed by this gate's own frozen-boundary
  proof.
- No change to the method-level `FBOUNDED_METHOD_TYPE_PARAMETER` guard — `FBoundedMethodTypeParamNarrowingTest`
  stayed green, unmodified, both legs, both gate attempts.
- No second address mechanism — `classSymbolRef`/`classTypeParamSymbolRef` extend the EXISTING `Picked`/
  `Patch`/`resolvePatches`/`addrPlaceholder` machinery `selfReference` already used for the method-level
  case; no parallel addressing scheme was built.
- No `UnsupportedFeature.kt` change.
- No consumer-path parity work — that is Phase 61's own scope (`INNER-02`/`VALCLASS-06`), untouched by any
  Phase 60 commit.
- No re-derivation of dotc's own `erasedGlb` tie-break for the still-refused several-bounds/sibling-reference
  shapes (`## Structurally open` above) — those stay refused by explicit, measured design, not silently
  worked around.
- No fix for the `kotlin.Enum` BUILTINS gap — that was fixed by a foreign, concurrent-session commit
  (`1c64da4b`, disclosed above), not by any Phase 60 plan; Phase 60's own scope there was to discover and
  defer it (60-03), which it did.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s BOUNDS-02 entry, quoted verbatim:

> **BOUNDS-02**: F-bounded type parameters (`class Sorter<T : Comparable<T>>`, `fun <T : Comparable<T>>
> f()`) work correctly end-to-end, both class-level (a genuine dotc `[E046]` cyclic-reference error needing
> a `TYPEREFsymbol`+prefix writer this pickler doesn't have) and method-level (the same erasure residual as
> BOUNDS-01) — the method-level half is confirmed table-stakes, triggered by kotlin-stdlib's own `fun <T :
> Comparable<T>> Iterable<T>.sorted(): List<T>`. — Method-level half measured 2026-09-28 in
> `59-GATE-EVIDENCE.md`: real stdlib `sorted`/`maxOf`/`minOf` bytecode executes correctly through Kettle's
> F-bounded wrapper path, but kotlin-stdlib's own top-level symbols remain structurally unreachable from
> Scala (inheriting facade + package-private part, a scope decision, not a bug); class-level half is Phase 60

**Class-level half: DONE.** SC1, SC2, SC3, SC4 all PASS (measured above, real evidence, both gate attempts).
The `TYPEREFsymbol`+prefix writer (60-02) closes the dotc `[E046]` cyclic-reference crash for both the
argument-position (`Sorter`) and CRTP head-position (`Builder`) self-reference shapes, proven end-to-end
through the real compiler-plugin path on both Scala legs, with zero golden-byte movement and the
already-fixed enclosing-bound (LENS-01) shape independently re-verified regression-clean.

**Method-level half: per this plan's own rule** ("`TICK` if the class-level half is DONE and
`59-GATE-EVIDENCE.md` exists with its BOUNDS-02 method-level note not marked failing and no unresolved
BOUNDS-02 user-decision entry remains in STATE.md Blockers; otherwise `LEAVE PENDING`"):

- `59-GATE-EVIDENCE.md` exists and its own BOUNDS-02 method-level note is `PARTIAL`, not `FAILING` — the
  table-stakes path (real stdlib bytecode through Kettle's F-bounded wrapper) is fully proven; only the
  stdlib's own top-level symbols stay structurally unreachable (a disclosed scope decision).
- **`STATE.md`'s own `### Blockers/Concerns` section still carries an UNRESOLVED BOUNDS-02 user-decision
  entry**, added by plan 59-05 and never marked RESOLVED since (`grep -n "BOUNDS-02" .planning/STATE.md`
  confirms this is the only, most recent BOUNDS-02 Blockers entry, dated 59-05/2026-09-28, still headed
  `**OPEN**`), quoted verbatim:

  > **OPEN (59-05, 2026-09-28):** BOUNDS-02 method-level: kotlin-stdlib's own top-level functions
  > (`sorted`/`maxOf`/`minOf`) are unreachable from Scala via Java interop (an inheriting multi-file facade
  > plus a package-private part class, measured on both Scala legs, see `59-GATE-EVIDENCE.md` SC2/
  > Structurally open). **Needs a user decision before Phase 60 closes BOUNDS-02**: derive kotlin-stdlib's
  > own facades (reverses the deliberate pass-through design `StdlibPassThroughTest.kt` protects) or accept
  > as permanently out of scope. The table-stakes method-level F-bound path itself (real stdlib bytecode
  > through a Kettle-derived wrapper) is fully proven and not blocked by this.

  This entry is about a DIFFERENT topic than the foreign commit disclosed in `## Real-library check` above
  (that commit fixed `kotlin.Enum`'s BUILTINS mapping, a class-level-bound-argument satisfiability gap; this
  Blockers entry is about kotlin-stdlib's own top-level `sorted`/`maxOf`/`minOf` FACADE symbols being
  unreachable from Scala at all — an entirely separate, still-genuinely-open visibility/design question). No
  commit, foreign or otherwise, resolved it during this plan's own execution window.

**Decision: `LEAVE PENDING`.** Per this plan's own explicit, literal rule, an unresolved BOUNDS-02
user-decision entry in `STATE.md` Blockers blocks the `TICK` — this is exactly the condition the rule names,
not a close call. The one-line reason, matching the rule's own suggested wording: **"method-level stdlib
direct-reach decision still open."** The class-level half's own real, measured completion is recorded in
`REQUIREMENTS.md`'s own BOUNDS-02 bullet (Task 3) so the requirement's own text reflects the true, current
state without prematurely ticking the whole requirement.

**Phase 60 itself is `CLOSED`** — SC1, SC2, SC3, and SC4 are all PASS, which is this plan's own, separate,
literal closing bar ("Phase 60 itself is CLOSED if SC1-SC4 are all PASS, regardless of the tick").

```
SC1-VERDICT: PASS
SC2-VERDICT: PASS
SC3-VERDICT: PASS
SC4-VERDICT: PASS
PHASE-60-CALL: CLOSED (SC1-SC4 all PASS)
BOUNDS-02-CALL: LEAVE PENDING -- class-level half DONE (this gate); method-level stdlib direct-reach
  decision still open (STATE.md Blockers, unresolved since 59-05)
```

---
*Phase: 60-f-bounded-class-level-type-parameter-pickler-fix*
*Gate measured: 2026-09-29*
