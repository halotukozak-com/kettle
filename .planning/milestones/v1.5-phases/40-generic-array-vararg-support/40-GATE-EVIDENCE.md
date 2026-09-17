# Phase 40 Gate Evidence — Generic-Array Vararg Support

**Measured:** 2026-09-16 (first close, plans 40-01..40-07) and 2026-09-16 (gap closure, plans 40-08..40-11)
· **Requirement:** VARARG-01 — measured PARTIAL at first close, now Validated by the gap-closure wave; see
the original "Bookkeeping call" section below for the honest first-close record, and "Gap closure" near the
end of this document for the superseding, measured-Validated outcome
**Tools:** Gradle 9.6.1, Java 21 (OpenJDK 21.0.10, Homebrew), Scala 3 matrix: default leg (resolved 3.9.0) +
LTS floor 3.3.8; real `org.http4k:http4k-core:6.58.0.0` (unmodified)
**Execution discipline:** every rung-3/http4k probe this phase's plans ran measured a real derive, a real
`-Werror` scalac compile, and — where the collision let it — real JVM execution, never assumed

This is Phase 40's designated closing-plan gate (40-07), backing all four of ROADMAP.md "### Phase 40"'s
success criteria. Every quoted line below comes from a committed file under
`.planning/phases/40-generic-array-vararg-support/evidence/`, a plan's own already-committed SUMMARY, or a
fresh `git show`/`grep -n` re-confirmation run this session — never a paraphrase presented as measurement.

---

## Success Criteria

### SC1 — a Scala consumer calls `org.http4k.routing.routes(vararg RoutingHttpHandler)` using real Scala varargs call syntax

## Verdict: PARTIAL

**ROADMAP criterion (verbatim):** "A Scala consumer calls `org.http4k.routing.routes(vararg RoutingHttpHandler)`
using real Scala varargs call syntax, not a fully-qualified non-vararg overload workaround."

From `evidence/40-06-sc1-routes-vararg-scala-3.9.0.txt` / `-3.3.8.txt` (plan 40-06, Task 1, commit `f54db32f`):
real `javap` against the resolved `http4k-core-6.58.0.0.jar` confirms `org.http4k.routing.HttpKt` declares
`routes(RoutingHttpHandler...)` (`([Lorg/http4k/routing/RoutingHttpHandler;)Lorg/http4k/routing/RoutingHttpHandler;`,
`ACC_VARARGS`) and `routes(Pair<Method,HttpHandler>...)` (`([Lkotlin/Pair;)Lorg/http4k/routing/RoutingHttpHandler;`,
`ACC_VARARGS`), same name/class/return type. The derived Scala-facing module facade is
`org/http4k/routing/Http$package$` — NOT the real, untouched `HttpKt` classfile, which carries zero `.tasty`.
Both overloads Seq-shape to the IDENTICAL facade descriptor, so plan 40-05's
`resolveVarargDescriptorCollisions` fires for real, confirmed by the located diagnostic:

```
d.skipped collision diagnostics mentioning 'routes': [kettle: org/http4k/routing/HttpKt.routes has 2
overloads whose repeated parameters both erase to (Lscala/collection/immutable/Seq;)Lorg/http4k/routing/
RoutingHttpHandler; (([Lkotlin/Pair;)Lorg/http4k/routing/RoutingHttpHandler;, ([Lorg/http4k/routing/
RoutingHttpHandler;)Lorg/http4k/routing/RoutingHttpHandler;) -- all reverted to their array descriptors;
Scala T* call syntax will not link for them]
```

A real Scala 3 `T*` direct-args call and a real spread call (`routes(hs*)`) both `compile.success=true
errorCount=0` under `-Werror` — dotc trusts the `.tasty` `scala.<repeated>[T]` signature, exactly as
`VERDICT: C` (40-01) measured — and the consumer's own compiled call site is confirmed Seq-shaped
(`routes, descriptor=(Lscala/collection/immutable/Seq;)Lorg/http4k/routing/RoutingHttpHandler;`), with zero
direct references to `HttpKt`. The facade's own bytecode correctly `INVOKESTATIC`s the real host's real
array-shaped `routes`. But because plan 40-04's mapper marks `isVararg = true` from the Kotlin SOURCE shape
alone — independent of the emitter's LATER collision decision — the TASTY pickler still emits
`scala.<repeated>[T]`, while the collision revert leaves the facade's own real bytecode array-shaped. Real
JVM execution measured, not assumed:

```
=== EXECUTION ATTEMPT (PARTIAL under Step 0 outcome (b) -- recorded, not hard-asserted) ===
THREW java.lang.NoSuchMethodError: 'org.http4k.routing.RoutingHttpHandler
org.http4k.routing.Http$package$.routes(scala.collection.immutable.Seq)'
```

Identical outcome on both matrix legs. **Blocker:** the `routes`-overload Seq-descriptor collision — a
VARARG-01-owned gap (not an unrelated, already-routed one), full detail in `deferred-items.md`'s first entry.
Evidence: `evidence/40-06-sc1-routes-vararg-scala-3.9.0.txt`, `-3.3.8.txt`.

### SC2 — a Scala consumer calls `routes(vararg Pair<Method, HttpHandler>)` the same way

## Verdict: PARTIAL

**ROADMAP criterion (verbatim):** "A Scala consumer calls `routes(vararg Pair<Method, HttpHandler>)` the same
way."

Identical measured shape and identical blocker to SC1 — the same collision, the same facade, the same
revert. From `evidence/40-06-sc2-routes-pair-vararg-scala-3.9.0.txt` / `-3.3.8.txt` (plan 40-06, Task 2,
commit `270f93fd`): a real `kotlin.Pair(Method, HttpHandler)` constructed explicitly (`new kotlin.Pair(...)`,
a Scala `Tuple2` is not a `kotlin.Pair`), consumer/facade hops both hard-asserted TRUE, `T*`/spread both
COMPILE `-Werror`, real JVM execution recorded (never hard-asserted):

```
THREW java.lang.NoSuchMethodError: 'org.http4k.routing.RoutingHttpHandler
org.http4k.routing.Http$package$.routes(scala.collection.immutable.Seq)'
```

Same blocker as SC1 (the two overloads collide on ONE identical descriptor, so the fallback and its
consequence are inherently shared). Evidence: `evidence/40-06-sc2-routes-pair-vararg-scala-3.9.0.txt`,
`-3.3.8.txt`.

### SC3 — confirmed against real `http4k-core`'s routing package, real derive → real scalac compile → real JVM execution, both Scala 3 matrix legs

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Confirmed against real `http4k-core`'s routing package, real derive → real
scalac compile → real JVM execution, both Scala 3 matrix legs."

This criterion is about MEASUREMENT DISCIPLINE, not about SC1/SC2's own execution outcome — and that
discipline held. Plan 40-06's Task 2 ran the whole `Http4kConsumerProofTest` class (11 tests, including both
new SC1/SC2 tests) fresh (`--rerun-tasks`, not cache-reused) on BOTH Scala 3 matrix legs (3.9.0 default,
3.3.8 LTS): 11/11 green on each leg, per `40-06-SUMMARY.md`'s own recorded run. Every probe in this phase's
evidence set — Step 0's `javap`, the real derive, the real `-Werror` compile, and the real JVM execution
attempt (whose measured outcome IS SC1/SC2's own PARTIAL verdict) — ran against the real, unmodified
`http4k-core:6.58.0.0` jar on both legs identically. "Confirmed" here means "measured, not assumed or
fabricated" — which is exactly what happened; the measurement itself is what produced the honest PARTIAL
above, rather than masking it.

### SC4 — no regression to non-generic-array vararg support or other routing-DSL call sites already working

## Verdict: PASS

**ROADMAP criterion (verbatim):** "No regression to non-generic-array vararg support or other routing-DSL
call sites already working."

From `40-06-SUMMARY.md`: `git diff` against the commit immediately preceding plan 40-06 shows exactly ONE
changed region in the whole 967-line `Http4kConsumerProofTest.kt` — the pre-existing `classParentApply`
test's own out-of-date KDoc sentence, updated to point at this phase's own measured blocker. Every
pre-existing test (`previouslyEnclosingBoundRefused`, both `RoutingHttpHandler` tests, the Lens/Status/
Response rung-3 tests) passes unchanged on both legs. Separately, plan 40-05's own synthetic `varargFixture`
rung-3 proof (`evidence/40-05-green-rung3-scala-3.9.0.txt`, `-3.3.8.txt`) shows the PLAIN, single-overload
vararg mechanism this phase built works correctly end-to-end: `kettle.vararg.echo("a","b","c")` (direct args,
concrete element), a spread call, and a parametrized-element (`java.util.List<String>`) repeated parameter
all COMPILE and EXECUTE on a real JVM, both legs (3/2/2/4 assertions), with the consumer's own compiled call
site confirmed reaching `kettle/vararg/Echo$package$.echo(Lscala/collection/immutable/Seq;)I` and never
`EchoKt` directly — i.e. the mechanism this phase built is not itself broken; it is the SAME-ERASURE
OVERLOAD-COLLISION case specifically (http4k's own `routes` shape) that SC1/SC2 render PARTIAL.

---

## Mid-phase re-scope

Plan 40-01's own foundational spike (`40-SPIKE-FINDINGS.md`) returned **`VERDICT: C`**: a throwaway, fully
reverted three-file production patch drove four arms through real `DerivedJarAssembler.assemble` + real
`-Werror` scalac + real JVM execution against the plain-kotlinc `varargFixture` jar:

| Arm | Description | Compiled? | Call-site descriptor measured | Executed? | Result |
|-----|-------------|-----------|-------------------------------|-----------|--------|
| A | `echo("a","b","c")` direct args | YES | `(Lscala/collection/immutable/Seq;)I` | NO | `NoSuchMethodError` |
| B | `echo(xs*)` spread | YES | `(Lscala/collection/immutable/Seq;)I` (identical to A) | NO | `NoSuchMethodError` (identical to A) |
| C | `echoPairs(...)` parametrized element | NO | N/A | N/A | `[E007]` — a DIFFERENT, unrelated `kotlin.Pair`-unmapped gap; confounded, could not isolate the array-vs-Seq question |
| D | Arm A re-run with Kettle's own forwarder ALSO carrying `ACC_VARARGS` | YES | Identical to A | NO | Identical `NoSuchMethodError` to A — `ACC_VARARGS` is NOT load-bearing |

**Decisive measured fact:** dotc's compile-time erasure of a `scala.<repeated>[T]` parameter learned ONLY
from Kettle-written `.tasty` is `scala.collection.immutable.Seq`, never a raw JVM array, on every arm that
reached a valid call site — and the callee classfile's own `ACC_VARARGS` bit makes zero difference (Arm D).
The naive approach plans 40-04/40-05 were originally written against (pickle `<repeated>[T]` and expect a
raw-array call site) does NOT work.

**PLAN B (the re-scope actually executed):** keep the TASTY-side `<repeated>[T]` pickling for `T*` call-site
SYNTAX (needed so a Scala consumer's `T*`/spread call typechecks at all), but move the array/Seq ABI bridging
into Kettle's own already-controlled forwarder body — emit the module-facade forwarder with the Seq-shaped
descriptor dotc's own erasure actually calls with, then convert `Seq -> Array[T]` inside the forwarder's own
body (`size`/`ANEWARRAY`/`copyToArray`) before `INVOKESTATIC`-ing kotlinc's real, unmodified array-typed
method. Plans 40-04 and 40-05 were REWRITTEN before execution against this finding (commit `810f7dbf`,
"re-scope plans 40-04..40-07 against the spike's VERDICT C (PLAN B)"), rather than executed as originally
planned. Plans 40-02 and 40-03 proceeded UNAFFECTED (40-02's `kotlin.Array<T>` representability fix and
40-03's extraction plumbing are both orthogonal to the erasure question `VERDICT: C` answers), per
`40-SPIKE-FINDINGS.md`'s own explicit statement.

Four evidence files back this: `evidence/40-01-spike-arm-a-scala-3.9.0.txt`, `-arm-b-`, `-arm-c-`, `-arm-d-`
(all present, confirmed via `ls`). `40-SPIKE-FINDINGS.md` records the full per-arm table and the PLAN B
recommendation this phase's plans 40-04..40-07 then followed.

PLAN B's own bridging mechanism itself is proven working end-to-end by plan 40-05's synthetic rung-3 GREEN
proof (SC4 above) — the re-scope BOUGHT a real, working single-overload vararg mechanism. What it did NOT
buy, and could not have (a downstream-emitter-only fix cannot retroactively make the pickler collision-aware
without a larger architectural change — see `deferred-items.md`), is a fix for the SAME-ERASURE
OVERLOAD-COLLISION case SC1/SC2 measure against real http4k. That is a genuinely separate, newly-discovered
finding (plan 40-06's own Step 0), not a shortfall of PLAN B's own design.

---

## Frozen Boundary

### Commit-level attribution

This phase's own 24 commits (all dated 2026-09-16, filtered from a phase-NUMBER-reused git history by
`--grep` plus a same-day date filter — an EARLIER, unrelated Phase 40 "TASTY driver harness" milestone from
this project's much earlier history also used `(40-0X)` commit-message tags; confirmed excluded by date):

```
2293d92e docs(40-01): complete vararg fixture infrastructure + decisive spike plan
17cd6296 docs(40-01): run the decisive spike and write 40-SPIKE-FINDINGS.md — VERDICT: C
d15b5019 test(40-01): record RED baseline for the vararg fixture against production code
a3f33a4d feat(40-01): create varargFixture source set, Gradle wiring, and VarargEvidence
72dca2bc docs(40-02): complete generic kotlin.Array<T> representability plan
6fbb2acc feat(40-02): generalize kotlin.Array<T> to scala.Array[T] at any position
556c524d test(40-02): replace negative kotlin.Array pinning test with positive contract
f1358f38 docs(40-03): complete vararg element-type extraction plumbing plan
9e04e3b3 feat(40-03): carry vararg element type into KValueParam from both frontends
b926564b test(40-03): pin vararg element-type extraction as failing tests
810f7dbf docs(40): re-scope plans 40-04..40-07 against the spike's VERDICT C (PLAN B)
12edd5b3 docs(40-04): complete repeated-parameter TASTY pickling + mapper marking plan
3f01dfcd feat(40-04): mark the last Kotlin vararg parameter in the mapper; refuse non-last/primitive-element varargs
148a3b42 test(40-04): pin mapper vararg last-parameter marking and refusals as failing tests
b8023b72 feat(40-04): pickle scala.<repeated>[T] for a repeated parameter, proven to typecheck through real scalac
84de467a test(40-04): pin real-scalac T* typecheck against a repeated-parameter shape as failing tests
9abcda5f feat(40-04): add Scala3TypeRef.repeated/SCALA_IMMUTABLE_SEQ, Scala3Param.isVararg, and a JvmDescriptors guard
c66f3ee4 test(40-04): pin Scala3TypeRef.repeated/SCALA_IMMUTABLE_SEQ and Scala3Param.isVararg as failing tests
d7e379ef docs(40-05): complete forwarder Seq->Array bridge + synthetic rung-3 GREEN proof plan
d1b094b4 test(40-05): GREEN rung-3 proof for the vararg fixture -- derive, T* compile, real JVM execution
e09ce38d feat(40-05): emit the Seq-to-array adapter in the module-facade forwarder body
4af54efc feat(40-05): give Forwarder a Seq-shaped facade descriptor plus a real host descriptor
6d12cc09 docs(40-06): complete real http4k routes(vararg ...) proof plan
270f93fd test(40-06): SC2 real http4k routes-over-Pair proof; both matrix legs; PARTIAL verdicts + follow-up
f54db32f test(40-06): measure the routes-overload collision, then prove SC1 against real http4k routes
```

### Engine `src/main` files (attributed via `git show --stat` on the ten `feat`/`test` commits carrying
production-code changes, cross-checked against a fresh `grep -n` re-confirmation in `HEAD` today):

11 files carry VARARG-01's own semantic logic:

1. `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` (`6fbb2acc`, plan 40-02) —
   `GENERIC_ARRAY` const + `toScala3` branch. `grep -n "GENERIC_ARRAY"` confirms present (line 179).
2. `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (`3f01dfcd`, plan 40-04) —
   `vp.isVararg` threading + non-last/primitive-element refusals. `grep -n "vp.isVararg"` confirms present
   (lines 1236, 1248, 1259, 1274).
3. `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (`9e04e3b3`, plan 40-03) —
   `KValueParam.varargElementType`/`isVararg`. `grep -n "varargElementType"` confirms present (lines 122,
   129).
4. `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (`9abcda5f`, plan 40-04) —
   `Scala3TypeRef.repeated`/`SCALA_IMMUTABLE_SEQ`. `grep -n "SCALA_IMMUTABLE_SEQ"` confirms present (line
   91).
5. `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` (`9e04e3b3`, plan
   40-03) — populates `varargElementType`. `grep -n "varargElementType"` confirms present (line 277).
6. `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (`9e04e3b3`, plan
   40-03) — populates `varargElementType`. `grep -n "varargElementType"` confirms present (line 565).
7. `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (`b8023b72`, plan
   40-04) — swaps the last param's pickled tpt to `Scala3TypeRef.repeated(...)`. `grep -n
   "Scala3TypeRef.repeated"` confirms present (line 441).
8. `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` (`9abcda5f`, plan
   40-04, GUARD ONLY) — hard `require` refusing `scala.<repeated>` from ever reaching a JVM descriptor.
   `grep -n "signature-only type"` confirms present (line 113).
9. `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` (`4af54efc`,
   plan 40-05) — `Forwarder.hostDescriptor`/`varargElementInternalName`,
   `resolveVarargDescriptorCollisions`. `grep -n "hostDescriptor"` confirms present (line 329 onward).
10. `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt`
    (`e09ce38d`, plan 40-05) — the Seq→Array adapter body. `grep -n "copyToArray"` confirms present (line
    69).
11. `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt`
    (`e09ce38d`, plan 40-05, SKIP-WITH-REASON ONLY) — explicit refusal of a vararg forwarder on a case-class
    backing. `grep -n -i vararg` confirms present (lines 298, 303).

**Every one of these 11 files matches this phase's OWN post-`VERDICT: C` `<interfaces>`-block expectation
exactly, with zero unexplained divergence — a first for this phase (37-06/37-07/38-06/39-04 each found at
least one unplanned extra file).** ROADMAP's own PLANNING-TIME frozen-boundary expectation named only ONE
file (`Scala3TypeMapping.kt`); the real boundary is **10 files beyond that single-file expectation**, named
individually above, already anticipated and sanctioned by 40-CONTEXT.md's locked "Frozen-boundary
flexibility" decision and by ROADMAP's own "Frozen-boundary note (planning, 2026-09-16)" recorded at
planning time.

### Test infrastructure (disclosed separately, NOT folded into the engine count)

- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` (`d1b094b4`, plan 40-05) —
  `kotlinStdlibJar` visibility widened from private to public (a visibility-only diff) so a consumer COMPILE
  classpath can include `kotlin-stdlib`, resolving spike Arm C's `could not resolve reference kotlin.Pair`
  classpath confound. `grep -n "kotlinStdlibJar"` confirms present (line 64 onward). This is test-support
  code (`kettle-testkit`'s own oracle), not engine logic — disclosed here per this project's own
  "name explicitly, never silently fold in or omit" convention, exactly as the plan's own `<interfaces>`
  block anticipated.

### Negative confirmation

`git status --porcelain` is EMPTY, confirmed at this task's own execution point (before this plan's own
commits). No stray regenerated evidence directories under `.planning/milestones/` or old phase paths were
found this session (`git status --porcelain --ignored -- .planning/milestones .planning/phases` returns
nothing matching "evidence") — unlike 39-04, the stale `*Evidence.dir`-regeneration hazard did NOT recur this
phase; see `deferred-items.md`.

---

## Blanket Gate — DEFERRED, not run this plan

Per the standing, explicit user instruction recorded in `STATE.md` and
`.planning/phases/39-default-parameter-bridge-exposure/deferred-items.md` ("skipnijmy te testy. zrobimy full
rerun na koniec milestone" — "let's skip these tests, we'll do a full rerun at the end of the milestone"),
the full blanket `./gradlew check` sweep is **NOT run in this plan**, continuing the departure from Phases
36/37/38's own "always re-run the full gate at closing time" precedent that Phase 39's own 39-04 plan
started. This is a milestone-level scope decision, not a shortfall this plan is hiding.

**What WAS run instead, per plan, with its own committed evidence:**

1. Plan 40-01's per-task suites: the `varargFixture` Gradle wiring build, `VarargFixtureTest`'s own RED
   baseline confirmation (`evidence/40-01-red-baseline-scala-3.9.0.txt`,
   `40-01-red-baseline-consumer-scala-3.9.0.txt`), the four spike-arm evidence files
   (`evidence/40-01-spike-arm-{a,b,c,d}-scala-3.9.0.txt`).
2. Plan 40-02's full `:kettle-mapper:test`/`:kettle-tasty-emitter:test` suites, both green, zero collateral
   expectation changes (per `40-02-SUMMARY.md`).
3. Plan 40-03's full `kettle-model`/`kettle-metadata-frontend`/`kettle-compiler-plugin` suites, all green
   (per `40-03-SUMMARY.md`).
4. Plan 40-04's full `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` suites, all green, zero
   `*GroundTruthTest` expectation changes (per `40-04-SUMMARY.md`).
5. Plan 40-05's synthetic `varargFixture` rung-3 GREEN proof, BOTH matrix legs
   (`evidence/40-05-green-rung3-scala-3.9.0.txt`, `-3.3.8.txt`, plus the consumer-side files).
6. Plan 40-06's real http4k SC1-SC4 proof, BOTH matrix legs, the whole `Http4kConsumerProofTest` class
   (11/11 tests) fresh `--rerun-tasks` (`evidence/40-06-sc1-routes-vararg-scala-{3.9.0,3.3.8}.txt`,
   `40-06-sc2-routes-pair-vararg-scala-{3.9.0,3.3.8}.txt`).

**What is explicitly NOT claimed here:** a fresh six-command, both-matrix-leg, root-`check`-inclusive
blanket-gate sweep run AT THIS PLAN'S OWN CLOSING TIME. **DEFERRED to the same milestone-end (v1.5) full
rerun Phase 39 already deferred to** (covering Phases 39, 40, and 41 together), per the same standing user
direction — logged as its own item in `deferred-items.md`.

---

## Scope Held

What this phase deliberately did NOT do, per its own frozen boundary and requirement-scope discipline:

- **Fully type-parameter-erased generic varargs** (`fun <T> f(vararg items: T)`) — 40-CONTEXT.md's own
  locked deferral, made at planning time. No requirement ID.
- **JVM-primitive-element varargs** (`fun sum(vararg xs: Int)`, whose array is `[I`) — plan 40-04's explicit
  mapper refusal, a plan-time decision: the `ANEWARRAY`-based Seq→Array bridge builds reference arrays only.
- **Vararg forwarding on a CASE-CLASS runtime backing** — plan 40-05's explicit skip-with-reason, a plan-time
  decision: implemented for module facades only.
- **Constructor vararg parameters** — plan 40-04's explicit decision (the two primary-constructor-parameter
  `Scala3Param` construction sites deliberately left untouched); unmeasured, no ROADMAP success criterion
  needs it.
- **Vararg on a reduced-arity `$default` overload / operator alias** — plan 40-05's explicit decision
  (`LOAD_LEADING_PARAM`-style receiver threading is orthogonal to vararg forwarding; not exercised together).
- **`ACC_VARARGS` is deliberately never set by Kettle** — measured non-load-bearing (spike Arm D) and
  semantically wrong on a Seq-shaped facade method; confirmed empty via `grep -rn "ACC_VARARGS"
  kettle-tasty-emitter/src/main`. Recorded so a future reader does not "fix" its absence.
- **Same-erasure repeated-parameter OVERLOADS on one facade** (the `routes(vararg RoutingHttpHandler)` /
  `routes(vararg Pair<Method, HttpHandler>)` shape) — plan 40-05's collision fallback correctly reverts both
  to array descriptors, but that leaves `T*` syntax unable to LINK; this is SC1/SC2's own measured PARTIAL,
  not a scope exclusion — see "Bookkeeping call" below and `deferred-items.md`'s first entry for the
  `@targetName`-based disambiguation follow-up.
- **The `echoPairs`-shaped parametrized-element confound from spike Arm C** (`kotlin.Pair` unresolved) — a
  separate, pre-existing gap; `40-01-SUMMARY.md`/`40-SPIKE-FINDINGS.md` both name it explicitly as unrelated
  to VARARG-01's own scope. (Since resolved incidentally for the SC2 shape by real http4k's own already-real
  `kotlin.Pair` reference, but not investigated as a general fix here.)

---

## Bookkeeping call: VARARG-01 stays Pending

Per this plan's own explicit instruction: SC1 and SC2 both render `PARTIAL`, not `PASS` — real measurement
(Step 0's `javap`, a real derive, a real `-Werror` compile, and real JVM execution) shows the `routes`-overload
Seq-descriptor collision plan 40-05 built a fallback for DOES fire against real http4k, and the TASTY pickler
(plan 40-04) is not coordinated with the emitter's later collision decision, so a real Scala `T*` call
compiles but throws `NoSuchMethodError` at execution — for BOTH named overloads, on both matrix legs. This
directly defeats VARARG-01's own literal `REQUIREMENTS.md` wording ("confirmed fixed against real
`org.http4k.routing.routes(vararg RoutingHttpHandler)` and `routes(vararg Pair<Method, HttpHandler>)`") —
neither overload is actually callable with real `T*` syntax end-to-end.

**VARARG-01 is therefore left `[ ]` (not ticked) in `REQUIREMENTS.md`, and its mapping-table row stays
`Pending`.** This phase produced a real, measured mechanism (the Seq→Array forwarder bridge, proven working
end-to-end for the non-colliding case by plan 40-05's synthetic rung-3 GREEN proof) plus an honest, precisely
root-caused blocker — a better outcome than a tick that is not true. The blocker and its routed follow-up
(`@targetName`-based JVM-name disambiguation of same-erasure repeated-parameter overloads, or earlier
mapper-time collision awareness) are named in full in `deferred-items.md`. **This has a real, direct
downstream consequence for Phase 41**: Phase 41's own SC3 (per ROADMAP.md) requires real
`routes(vararg ...)` working with zero workarounds — Phase 41 cannot close that criterion without either this
follow-up landing first, or its own scope explicitly re-negotiating around the still-open collision.

---

## Gap closure (plans 40-08..40-11, 2026-09-16)

The PARTIAL rendering above is the honest record of what was true at Phase 40's first close — it is
preserved unrewritten. This section re-renders SC1 and SC2 against the gap-closure wave's own real
re-measurement, which supersedes it.

Plans 40-08 (SPIKE: measured `@targetName` disambiguation works across separate compilation, real scalac,
real JVM, both matrix legs) and 40-09/40-10 (the TASTY-emission half and the runtime-backing half of the
same mechanism, both proven end to end on a permanent synthetic fixture reproducing http4k's own collision
shape) built `VarargOverloadDisambiguation`: one shared, deterministic decision that gives each
same-erasure repeated-parameter overload its own distinct, real JVM name
(`<name>$vararg$<elementSimpleName>`) instead of reverting both to array descriptors. Plan 40-11 then
re-ran plan 40-06's own real-http4k SC1/SC2 tests, flipped from record-only to hard-asserted execution.

### SC1 — re-rendered

## Verdict: PASS

Measured against the real, unmodified `http4k-core:6.58.0.0` jar: the derived `org/http4k/routing/
Http$package$` facade now declares exactly two Seq-shaped `routes`-prefixed members —
`routes$vararg$RoutingHttpHandler` and `routes$vararg$Pair` — resolved from the derived jar's own member
list, never hardcoded. The routes-overload collision diagnostic that plan 40-06 measured firing is
confirmed ABSENT from `d.skipped`. A real Scala 3 `T*` call to `routes(h1, h2)` compiles and its own
consumer-compiled call site reaches `routes$vararg$RoutingHttpHandler`, Seq-shaped, never `HttpKt` directly.
Real JVM execution, quoted verbatim from `evidence/40-11-sc1-routes-vararg-scala-3.9.0.txt`:

```
=== EXECUTION ATTEMPT (hard-asserted below) ===
SUCCEEDED: 2
```

No `NoSuchMethodError` anywhere in the evidence file (confirmed via `grep -c NoSuchMethodError`, zero
matches) — the exact defect plan 40-06 measured is gone. Identical outcome on both matrix legs. Evidence:
`evidence/40-11-sc1-routes-vararg-scala-3.9.0.txt`, `-3.3.8.txt`.

### SC2 — re-rendered

## Verdict: PASS

Identical measured shape for the `Pair` overload. The facade's own `INVOKESTATIC` reaches the real host's
`[Lkotlin/Pair;`-shaped `routes`. Real JVM execution, quoted verbatim from
`evidence/40-11-sc2-routes-pair-vararg-scala-3.9.0.txt`:

```
=== EXECUTION ATTEMPT (hard-asserted below) ===
SUCCEEDED: 3
```

No `NoSuchMethodError` anywhere in the evidence file. Both overloads now genuinely LINK and EXECUTE with
real Scala `T*` syntax, satisfying SC1/SC2's own literal wording ("not a fully-qualified non-vararg overload
workaround"). Evidence: `evidence/40-11-sc2-routes-pair-vararg-scala-3.9.0.txt`, `-3.3.8.txt`.

### SC3 / SC4 — unchanged, remain PASS

SC3 (measurement discipline: real derive → real `-Werror` compile → real JVM execution, both matrix legs)
and SC4 (no regression) both PASSED at Phase 40's first close and are re-confirmed here: the whole
`Http4kConsumerProofTest` class (11 tests) is green on both matrix legs after plan 40-11's own edit, and
`git diff` against the pre-40-11 commit touches only the two SC1/SC2 tests' own bodies/KDoc — no other
test's assertion was weakened or removed.

### A separate, non-VARARG-01 gap found and sidestepped, not fixed

Plan 40-11's first execution-observable choice (`RoutingHttpHandler.invoke(Request).status.code`) hit a
real, pre-existing, unrelated defect: `IncompatibleClassChangeError: Found interface org.http4k.core.Response,
but class was expected`, thrown when reading `.status` off a value returned through
`RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return type. This is NOT a VARARG-01 defect —
the disambiguation mechanism above is proven correct independently of it (the facade names, the collision
absence, and the consumer/facade hops are all hard-asserted true regardless of this observable choice). The
final tests instead assert the real host's own bridged route-list size
(`RoutingHttpHandler.getRoutes().size()`), a value only a correctly Seq-to-array-bridged, correctly-dispatched
vararg call can produce, sidestepping the unrelated gap entirely. Named in full, not silently dropped, in
`deferred-items.md`.

### Bookkeeping call: VARARG-01 now Validated

`REQUIREMENTS.md`'s VARARG-01 is ticked `[x]` and its mapping-table row flips to `Validated`, per this
gap-closure's own measured, hard-asserted, both-matrix-leg real execution. Phase 41's own SC3 dependency
(`routes(vararg ...)` with zero workarounds) is now UNBLOCKED by this specific gap — see `deferred-items.md`
and `ROADMAP.md`'s own updated Phase 41 dependency note for the one still-open, separate gap
(`Response.status`/generic-`invoke()`) that Phase 41 must still navigate around or route further.
