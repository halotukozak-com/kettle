---
phase: 14
slug: default-argument-values-full
status: passed
verified: 2026-09-03
verifier: orchestrator (inline — gsd-verifier not spawned; session rate-limit conditions)
---

# Phase 14 — Verification

Goal-backward check against `.planning/ROADMAP.md` § Phase 14 Success Criteria. Verification is **fast-leg
(3.8.4) only**, per the locked user decision recorded in `.planning/STATE.md` § "v1.1 Phases 14-17 —
fast-leg-only execution". Both-legs re-confirmation for DEFARG-01/02/03 is batched into Phase 18; the
traceability rows read `Validated (fast leg)` to reflect this. (DEFARG-03's own acceptance test,
`ConstructorDefaultAcceptanceTest`, was additionally run green on 3.3.8 by 14-04 — bonus, not required.)

## Success Criteria

### 1. `copy()` partial application (DEFARG-01) — PASS

`CopyPartialApplicationAcceptanceTest` (7 tests, rung-3, `-Werror`, dual-channel) green on 3.8.4
(bonus: also green on 3.3.8 via 14-03). `Point(1,2).copy(x = 10)` → `"10:2"` — omitted `y` keeps its
current value, not a class default. Mechanism: real reduced-arity `copy` sibling overloads whose omitted
args are read `ALOAD 0; GETFIELD this.<field>` — NOT Scala's native `copy$default$N` / `HASDEFAULT`
(measured absent on this pinned scala3 anyway). `Scala3TreePickler.kt` byte-identical.

**Shipped scope:** top-level data classes only. Synthesizing partial-`copy` siblings for a *nested* data
class (Arrow's `Either.Left`/`Right` shape) crashed real scalac's `patternMatcher` phase — found by 14-03's
own mandatory full-gate step, fixed by scoping to `!nested`. Deliberate, documented in FEATURE-PARITY.md's
dated footer; Arrow/nested regression tripwires (`ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest`,
`NestedSubtypeAcceptanceTest`) green and unedited afterward, `ARROW-COVERAGE-BASELINE.md` unmoved.

### 2. Non-trailing function default (DEFARG-02) — PASS

`DefaultArgumentAcceptanceTest` (extended) + `DefaultArgumentCollisionAcceptanceTest` (3) green on 3.8.4.
`middleDefault(1, 3)` == `middleDefault(a = 1, c = 3)` == `5` (the real Kotlin default, not `0`); full-arity
`middleDefault(1, 2, 3)` still `6`. An erased-signature collision between a synthesized non-trailing-drop
overload and an existing overload is refused with a located `[default argument; tracked as FIDELITY-01]`
diagnostic — module still compiles ("skip with warning, never abort"). `DefaultForwarderRuntimeBacking`'s
trailing-drop path is byte-identical to pre-DEFARG-02 (pinned by `TRAILING_DROP_INSTRUCTIONS`);
`DefaultArgumentGroundTruthTest` (the Phase 11 FIDELITY-01a ABI freeze) unedited, zero Phase-14 commits.

### 3. Constructor / secondary-constructor default omission (DEFARG-03) — PASS

`ConstructorDefaultAcceptanceTest` (7 tests) green on BOTH legs (14-04). `new Sized(3).area()` == `15`
(uses real default `h = 5`); `new Point(1)` → `x + y == 3`. Mechanism per `14-DEFARG-VERDICT.md`:
`ctor default abi: marker-mask`, `aux ctor route: methods-list` — a reduced-arity
`Scala3DefDef(name = "<init>", …)` appended to `Scala3ClassDef.methods` (existing generic `defDef()`
writer, ZERO pickler change), with a new `CtorDefaultForwarderRuntimeBacking` emitting `INVOKESPECIAL` into
kotlinc's real marker+mask `<init>`. Primary-constructor case ships fully (top-level only, same `!nested`
scoping as DEFARG-01). **Secondary constructor: `secondary ctor scope: refuse`** — a Kotlin secondary
constructor carrying a defaulted parameter is refused with a located `UnsupportedConstruct.DEFAULT_ARGUMENT`
diagnostic (closing today's silent, undiagnosed drop); a secondary constructor without defaults keeps
today's silent-unrepresented behaviour. Authorized by DEFARG-03's own requirement text (covers "whichever
constructor kind carries the defaults") + the INNER-01 / Phase 13 precedent (requirement text allowing a
safe located refusal). One real bug found and fixed by 14-04's verification: `RuntimeBackingSpec.allFor`'s
`DEFAULT_FORWARD` walk needed `name != CONSTRUCTOR_NAME` (constructors have no static `<init>$default`).

### 4. No `DefaultConstructorMarker` / int mask in emitted TASTY; `runtimeBacking.skipped` empty; showcases rebuild — PASS (fast leg)

`ConstructorDefaultAcceptanceTest > the emitted TASTY contains no DefaultConstructorMarker and no int mask`
(real `TastyInspector`/tasty-query read-back) green. All 4 Phase-14 acceptance test classes carry
`out.attribution.runtimeBacking.skipped.isEmpty()` assertions. Full fast-leg gate
`./gradlew build --continue -PscalaTestVersion=3.8.4`: BUILD SUCCESSFUL, 1118 tests, 0 failures. Both
showcases REBUILT (real kotlinc + Kettle plugin) and run via `scala-cli run Main.scala --scala 3.8.4` —
`p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)` and the full Arrow section produced their expected output.
No showcase source edited. The ground-truth plan (14-01) carried no requirement ID.

## Regression Guard

11 guard tests green on 3.8.4 (`--rerun`); 10 of 11 guard files byte-identical on disk
(`DefaultArgumentAcceptanceTest` is the one legitimately extended — its whole-phase diff reviewed line by
line, `invokeObjectMethod`/`-Werror`/`runtimeBacking.skipped` counts unchanged 2/2/3, `must NOT compile`
count 0). `Scala3TreePicklerTest`, `TastyQueryReadBackTest`, `CaseClassGroundTruthTest`,
`MirrorAcceptanceTest`, `NestedClassShapeAcceptanceTest`, `ARROW-COVERAGE-BASELINE.md` — green and unmoved.

## Bookkeeping

REQUIREMENTS.md: DEFARG-01/02/03 checkboxes `[x]`, traceability rows `Validated (fast leg)`, plus the
authorized secondary-constructor deferred-note sentence (numstat 7/7). Pending 9→6. Coverage block unmoved.
No other requirement row touched. FEATURE-PARITY.md: row 8 + the Extended Fidelity default/named-parameters
row updated Partial→Complete in place (no duplicate row), "roughly 55%"→"roughly 70%" (disclosed), dated
2026-09-03 footer with full evidence + the deviation list. `Scala3TreePickler.kt` byte-identical across the
entire phase. `git stash list` empty. Zero production code outside the planned files.

## Verdict

**PASSED** (fast leg). All 4 success criteria true. Both-legs confirmation for DEFARG-01/02/03 deferred to
Phase 18 per the locked policy.
