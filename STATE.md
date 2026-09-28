---
gsd_state_version: 1.0
milestone: v2.0
milestone_name: Deferred-to-v2 Closure (Phase 56 closed, RUNTIME-01 + ERASURE-01 Validated; Phase 57 next)
status: "PHASE 56 CLOSED 2026-09-28 -- 2/2 plans complete (56-01, 56-02), all three ROADMAP success
  criteria measured PASS, RUNTIME-01 and ERASURE-01 Validated. This closes the PHASE, not the milestone:
  v2.0 has 14 phases (56-69); Phase 57 is next. 56-01 fixed both v1.7-carryover tech-debt items test-first:
  `FutureContinuation.complete` (the single choke point both `fromSuspend`'s did-not-suspend fast path and
  the suspended `resumeWith` path funnel through -- fixed there, not in `resumeWith` alone, since the fast
  path never calls `resumeWith`) now converts a `kotlin.Unit.INSTANCE`-identical resumed value to Scala's
  real `()` via an `eq`-based (AnyRef reference-identity) check, never `isInstanceOf`/`==`/`equals`, proven
  by three new `FutureContinuationOutcomesTest` `assertSame(scala.runtime.BoxedUnit.UNIT, ...)` identity
  tests reading through a `Future[Any]`-typed helper (immune to Scala's own Unit-adaptation). This closing
  plan's own both-legs gate confirmed the real, previously-failing, real-JVM end-to-end proof
  (`SuspendClassMemberRuntimeRoundTripTest :: SC2 did-not-suspend -- Unit-returning abstract interface
  member`, disclosed identically by Phases 53/54/55) now returns `true:()`, not `true:kotlin.Unit`, on both
  legs -- `kettle-compiler-plugin` drops from 1 failure to 0. Separately, `JvmErasure.overloadKey` now
  appends `listOfNotNull(def.trailingUsingParam)` after the existing own-params list, so a suspend fn and a
  same-own-params non-suspend twin never collide on the erased-signature key; the pinned `tally`-pair
  regression test flipped from `assertEquals` to `assertNotEquals` with an exact-shape pin. One new finding
  along the way: the `edge` pair (`edge(c: Continuation<Int>)` vs zero-arg `suspend fun edge()`) now
  converges on ONE `overloadKey` post-fix (both erase identically), which is harmless and pinned by the
  test's own added assertion, since `resolveDefaultOverloadCollisions` only ever drops a
  `defaultForward`-carrying synthesized overload, never a real user-declared collision. This closing plan's
  own clean `--rerun-tasks` seven-module gate ran on both Scala legs (default 3.9.0, LTS 3.3.8): both
  `BUILD SUCCESSFUL`, zero failures anywhere -- `kettle-runtime` grew 14 -> 17 tests (the three new identity
  tests), `kettle-compiler-plugin` stayed at 523 tests but dropped its one failure to zero, every other
  module byte-identical to `55-GATE-EVIDENCE.md`'s own baseline, zero golden-byte movement anywhere.
  `56-GATE-EVIDENCE.md` records all three SC verdicts (PASS) with quoted real evidence, both-legs gate
  counts, a frozen-boundary proof that `src/main` changes across the whole phase are confined to exactly
  `FutureContinuation.scala` and `JvmErasure.kt`, and the RUNTIME-01/ERASURE-01 bookkeeping call (both
  TICK). All planning-doc edits hand-made, no `gsd-tools` state/roadmap/requirements-mutating subcommand
  invoked. NEXT STEP: /gsd:plan-phase 57 (Ergonomics Ground-Truth Spikes & Verdicts).

  Previously: ROADMAP CREATED 2026-09-27 -- v2.0 Deferred-to-v2 Closure roadmap drafted: 14 phases (56-69),
  22/22 requirements mapped in ROADMAP.md's Phase Details (RUNTIME-01/ERASURE-01 -> 56;
  METALS-01/DELIVER-02/SCALACLI-02 -> 57; DEFARG-04/EXTRACT-07/FIDELITY-15/DOCTOR-01 -> 58; BOUNDS-01
  -> 59; BOUNDS-02 -> 60; INNER-02/VALCLASS-06 -> 61; VALCLASS-03/04/05 -> 62; UNSIGNED-01 -> 63;
  COROUTINES-02 -> 65; COROUTINES-03 -> 66; COROUTINES-04 -> 67; COROUTINES-05 -> 68; COROUTINES-06 ->
  69; Phase 64 is a ground-truth spike feeding 65/66, no requirement of its own), zero orphaned
  requirements. REQUIREMENTS.md traceability table updated to match (Coverage: 22/22 mapped). Sequencing
  follows this session's own research (STACK/FEATURES/ARCHITECTURE/PITFALLS.md, all read directly): tech-
  debt paydown first (kettle-runtime is exactly what COROUTINES-02..06 build on), then required ground-
  truth spikes before any BOUNDS/erasure code, then contained fixes with no file contention, then the
  shared kettle-mapper/JvmErasure/Scala3TreePickler cluster sequenced across three separate phases
  (59/60/61) to preserve golden-byte-movement attribution per the architecture research's own
  file-hotspot warning, then the value-class/unsigned cluster, then COROUTINES-01's own six-step
  sub-sequence last (spike, module, reverse bridge, Flow, structured concurrency, milestone acceptance)
  so it does not compete with or rediscover the bounds/erasure work Phases 59-61 already closed. No
  gsd-tools roadmap/state/requirements-mutating subcommand invoked -- every edit direct Edit/Write, per
  this project's own confirmed-repeatedly convention. NEXT STEP: /gsd:plan-phase 56.

  Previously: MILESTONE v1.7 COMPLETE 2026-09-25 -- audit (tech_debt, no critical blockers, 8/8 requirements
  Validated) then archived by hand: .planning/milestones/v1.7-ROADMAP.md / v1.7-REQUIREMENTS.md /
  v1.7-MILESTONE-AUDIT.md written, phase directories 49-55 moved to .planning/milestones/v1.7-phases/,
  live ROADMAP.md's v1.7 phase-detail section collapsed to a one-line SHIPPED summary, live
  REQUIREMENTS.md deleted (fresh file for the next milestone), PROJECT.md given a full evolution review
  (8 new Validated requirements, v1.7 Context/Key-Decisions entries, current-milestone section removed).
  No gsd-tools milestone/state/roadmap-mutating subcommand was invoked -- every edit was direct Edit/Write,
  per this project's own confirmed-repeatedly convention that those subcommands corrupt STATE.md/
  ROADMAP.md. Tech debt carried forward (tracked in PROJECT.md's Active section, no REQ-ID yet): the
  kettle-runtime Future.fromSuspend Unit-boxing gap, the JvmErasure.overloadKey latent trap, and one
  out-of-pipeline kettle-gradle-plugin network-outage-class gate finding (LTS leg only, judged non-blocking).
  NEXT STEP: /gsd:new-milestone.

  Previously: PHASE 55 CLOSED 2026-09-25 -- 2/2 plans complete (55-01, 55-02), all four ROADMAP success criteria
  measured PASS, SUSPEND-08 Validated. This closes the LAST phase of v1.7: all seven phases (49-55) are
  closed and all 8/8 requirements are Validated. The milestone itself is ready for the audit -> complete ->
  cleanup lifecycle, which this plan did not run. 55-01 built a purpose-built, honestly-labeled toy
  warehouse-ledger fixture (`kettle.sample.warehouse`: `LoadingDock`, `binLabel`, `StockLedger`) using only
  stdlib `kotlin.coroutines.suspendCoroutine` -- no `kotlinx-coroutines` anywhere -- compiled through the real
  kotlinc -> Kettle plugin -> `TastyAttributionPass` -> real `-Werror` scalac -> real JVM pipeline, proving all
  four SC1-4: derivation cleanliness (zero warnings, zero runtime-backing skips) and consumption on both Scala
  3 matrix legs (3.3.8 LTS, 3.9.0 default); the did-not-suspend fast path (`true:WIDGET-7/bin-3|true:13`); a
  genuine `suspendCoroutine` suspend/resume across a real background thread
  (`false:WIDGET-7:42@kettle-dock-worker`); and a cross-thread `resumeWith(Result.failure(...))` surfacing as
  a failed `Future` through the real DERIVED facade, not a raw fixture reference
  (`false:true:java.lang.IllegalStateException:shipment rejected for WIDGET-7@kettle-dock-worker|cause=null|
  crossThread=true`). This closing plan (55-02) ran `scripts/blanket-gate.sh` for real for the first time this
  milestone (every prior phase 51-54 deliberately deferred it here): both legs completed uncancelled
  `./gradlew check --rerun-tasks --continue` (lts 3.3.8 in Run 1, latest 3.9.0 in Run 2 after Run 1's
  fail-fast cancellation), `SuspendMilestoneAcceptanceTest` 5/5 green on both legs every run. The gate's only
  failure inside the suspend/coroutine pipeline was the one already-disclosed, pre-existing `kettle-runtime`
  `FutureContinuation` Unit-boxing finding (see below); a separate, out-of-pipeline `kettle-gradle-plugin`
  network-outage-class flake (HTTP 429/DNS resolution failures reaching Maven Central/the Gradle Plugin
  Portal during sbt/mill/scala-cli fixture probes) was measured on the lts leg and fully disclosed in
  `55-GATE-EVIDENCE.md`, judged not to block SUSPEND-08 since it never touches suspend-function code and
  55-01's commits (test-only, confined to `kettle-compiler-plugin/src/test`) cannot have caused it.
  `55-GATE-EVIDENCE.md` records all four SC verdicts with quoted real evidence, the blanket-gate classification
  table, a frozen-boundary scope proof (zero `src/main` changes anywhere in the whole phase), and the
  SUSPEND-08-CALL: TICK bookkeeping call. All planning files hand-edited, no `gsd-tools`
  state/roadmap/requirements-mutating subcommand invoked anywhere in this plan's execution. The one
  carried-forward open item for the milestone audit: the pre-existing `kotlin.Unit` vs `()` adapter gap in
  `kettle-runtime` `FutureContinuation`, first disclosed in `53-GATE-EVIDENCE.md`, still open -- this
  proof-only phase does not fix it (out of its own `src/main` scope). NEXT STEP: `/gsd:audit-milestone`
  (v1.7 Suspend Function Support).

  Previously: PHASE 54 CLOSED 2026-09-24 -- 3/3 plans complete (54-01, 54-02, 54-03), both ROADMAP success
  criteria measured PASS, SUSPEND-05 Validated. This closes the PHASE, not the milestone: v1.7 has seven
  phases (49-55) and one remains unstarted; Phase 55 is next. kotlinc rejects a suspend/non-suspend pair with
  identical own params (`Conflicting overloads`, real diagnostic), so every legal pair kotlinc actually
  compiles differs in its own declared params -- confirming 54-01's structural assumption and correcting
  RESEARCH.md's \"matching ordinary parameter lists\" framing of the natural case. 54-01's Wave 0 pinned the
  `JvmErasure.overloadKey` isSuspend-blindness as a named regression (the `tally(List<String>)`/`suspend
  tally(List<Int>)` pair collides on the same key but both members survive, `resolveDefaultOverloadCollisions`
  never drops a real member on a key collision) and proved, via `AstDecoder` over Kettle's own emitted TASTY,
  that every pair name carries exactly two DEFDEF nodes with diverging GIVEN/ORtype shape and distinct host
  descriptors, scalac-accepted. 54-02 proved the same on the real pipeline: `TastyInspector.signedNamesOf`
  (additive, +7 lines, the only `src/main` change in the whole phase) found exactly two distinct signed names
  per pair on the real kotlinc-derived facade for every shape (top-level `load`/`tally`/`fetch`, class member
  `Svc.get`/`Svc.describe`, interface member `Api.ping`), and real JVM execution returned each overload's own
  correct result on both CPS outcomes (did-not-suspend and genuinely-suspended-and-resumed). The flagged
  Continuation-param `edge` edge case (a non-suspend sibling sharing its suspend twin's parameter descriptor,
  differing only in return type) measured Outcome A on both the pickler level and the real pipeline: zero
  Kettle warnings, zero runtime-backing skips, two distinct real signed names, real JVM execution of both
  members. The closing gate (six modules, `--rerun-tasks`) ran with exactly one failure -- a pre-existing,
  already-disclosed-by-`53-GATE-EVIDENCE.md`, out-of-scope `kettle-runtime` `FutureContinuation` Unit-boxing
  finding, reproduced by Phase 53's own test class, not any Phase 54-authored test: 139/271/534/518/244/37
  tests, 0 failures/errors across five modules, that one disclosed finding in `kettle-compiler-plugin`, 1
  pre-existing env-gated skip in `kettle-testkit`. Every Phase 54-authored test (`SuspendOverloadRuntimeRoundTripTest`
  12/12, the extended `SuspendMappingTest` 17/17, `SuspendOverloadShapeAcceptanceTest` 4/4) is green.
  `54-GATE-EVIDENCE.md` records both SC verdicts with real, quoted evidence, the Wave 0 ground truth, the
  edge-case outcome, and a frozen-boundary scope proof (`src/main` changes confined to the one additive
  `TastyInspector.kt` file; zero `REQUIREMENTS.md`/`STATE.md` edits by 54-01/54-02, `ROADMAP.md` touched only
  by 54-01's own progress row). All planning files hand-edited, no `gsd-tools` state/roadmap/requirements-
  mutating subcommand invoked anywhere in this plan's execution. NEXT STEP: `/gsd:plan-phase 55` (Milestone
  Acceptance -- Real End-to-End Proof, SUSPEND-08).

  Previously: PHASE 53 CLOSED 2026-09-24 -- 3/3 plans complete (53-01, 53-02, 53-03), all four ROADMAP success
  criteria measured PASS, SUSPEND-04 Validated. This closes the PHASE, not the milestone: v1.7 has seven
  phases (49-55) and two remain unstarted; Phase 54 is next. Wave 0 ground truth (53-01): kotlinc's real
  descriptors/access-flags were measured for every class/interface-body suspend member shape (concrete class
  member, abstract interface member, generic interface member, interface default member, open/override
  pair), and every Scala call site scalac derived from Kettle's TASTY was confirmed to resolve on kotlinc's
  real class hierarchy -- CONFIRMING RESEARCH.md's \"pure verification, zero new bytecode\" premise. One
  correction to RESEARCH.md: `Greeting$DefaultImpls` IS emitted by the pinned toolchain's default
  `-jvm-default=enable` mode (RESEARCH.md wrongly claimed it was not) -- harmless, since every Scala call
  site resolves directly against the real default method, never `DefaultImpls`. 53-01 then closed the
  reserved `RuntimeBackingKind.SUSPEND_FORWARD` hook with a verify-only spec (`RuntimeBackingSpec.allFor`'s
  `classMemberSuspendForwarder`) + pass branch (`RuntimeBackingPass`'s new `Report.verified`), test-first,
  8/8 green, zero new runtime-backing skips anywhere in the existing suite. 53-02 proved all four SC shapes
  by real JVM execution, both CPS outcomes: SC1 concrete class member (`Counter`, 4/4 tests PASS); SC2
  abstract interface DAO member (`UserDao`/`InMemoryUserDao`/`SlowUserDao`/`Store<T>`, 4/5 tests PASS, one
  real, located, non-blocking finding -- a Unit-returning suspend member resumes with `kotlin.Unit`, not
  Scala's `()`, a `kettle-runtime` `FutureContinuation.callSuspend` adapter-layer gap, out of this phase's
  own scope, never weakened or dropped); SC3 interface default method (`Greeting`/`DefaultGreeting`/
  `LoudGreeting`, 5/5 tests PASS, unoverridden and overridden, plus a non-suspend control); SC4 open/override
  virtual dispatch (`Repo`/`CachedRepo`, 4/4 tests PASS, the first proof anywhere in the repo that an
  overridden method, suspend or not, dispatches to the subclass through a Kettle-derived facade). This plan
  (53-03) then measured the one compounding edge planning flagged for re-measurement -- a class/interface
  suspend member taking or returning a `@JvmInline` value class -- against its non-suspend twin, both at the
  mapper-unit level and on a real fixture (`Track.lengthPlusOneSuspend(m: Meters)`): resolved as Outcome A,
  the existing 51-02 `SUSPEND_VALUE_CLASS_COMPOUNDING` refusal already covers class/interface members with
  ZERO `src/main` change, because `mapClassDef` routes every member through the exact same `KFunctionDecl.
  map` call site a top-level/extension function uses. The closing gate (six modules, wider than Phase 52's
  four, because this phase touched `kettle-tasty-emitter`'s `RuntimeBackingSpec`/`RuntimeBackingPass`) ran
  genuinely clean on its second attempt (the first hit a disclosed, transient, unrelated `kettle-runtime`
  classpath race from a concurrent, out-of-scope edit session, re-run and resolved): 139/266/530/506/244/37
  tests, 0 failures/errors across five modules, exactly the one already-disclosed SC2 Unit-return finding in
  `kettle-compiler-plugin`, 1 pre-existing env-gated skip in `kettle-testkit`. `53-GATE-EVIDENCE.md` records
  all four SC verdicts with real, quoted evidence (SC2 PASS carries the disclosed limitation, argued
  explicitly, not silently dropped), the Wave 0 ground truth, the value-class outcome, and a frozen-boundary
  scope proof (`src/main` changes confined to `RuntimeBackingSpec.kt`/`RuntimeBackingPass.kt`; zero
  `REQUIREMENTS.md`/`STATE.md` edits by 53-01/53-02, `ROADMAP.md` touched only by each plan's own progress
  row). All three planning files hand-edited, no `gsd-tools` state/roadmap/requirements-mutating subcommand
  invoked anywhere in this plan's execution. NEXT STEP: `/gsd:plan-phase 54` (Overloaded Suspend/Non-Suspend
  Pairs, SUSPEND-05).

  Previously: PHASE 52 CLOSED 2026-09-24 -- 2/2 plans complete (52-01, 52-02), both ROADMAP success criteria
  measured PASS, SUSPEND-03 Validated. This closes the PHASE, not the milestone: v1.7 has seven phases
  (49-55) and three remain unstarted; Phase 53 is next. SC1 PASS: a derived Scala 3 facade for a Kotlin
  `suspend` extension function places the receiver as the leading parameter (EXT-01/02) and the
  `Continuation` as the trailing `using` parameter, matching the real compiled descriptor -- measured both
  at the mapper-unit level (52-01's `SuspendMappingTest` 8 -> 10, two new receiver+Continuation composition
  cases) and via real ASM readback (52-01's `SuspendExtensionRuntimeRoundTripTest` SC1: five suspend
  extension function descriptors byte-identical between kotlinc's own host class and the Kettle facade,
  covering arity-0, receiver+own-params, and a three-way context+receiver+continuation composition). SC2
  PASS: the composition is proven by real JVM execution, both the did-not-suspend fast path (three shapes:
  `21.doubledSuspend()` -> `42`, `\"bob\".greetSuspend(\"hello\")` -> `\"hello, bob\"`,
  `\"bob\".shoutSuspend()` -> `\"BOB!\"` with a `given Logger`) and the did-suspend-and-resumed path (two
  shapes, a consumer-opened `Gate`/`CountDownLatch` deterministically forcing genuine suspension:
  `21.doubledLater(gate)` -> `\"false:42\"`, `\"hi\".echoLater(gate, \"!\")` -> `\"false:hi!@kettle-resumer\"`,
  the `false:` prefix proving the sentinel path was taken). This plan's own Task 1 MEASURED (not reasoned
  about) the one receiver-side compounding edge planning flagged -- a `@JvmInline` value class as the
  RECEIVER of a suspend extension function, which bypasses `valueClassMangledHost` -- against its non-suspend
  twin (`fun Meters.plusOne()` vs `suspend fun Meters.plusOneSuspend()`): outcome C, both refused IDENTICALLY
  by `receiverParam`'s own unconditional `unrepresentableReason(receiver.type)` value-class check, tracked as
  the pre-existing FUTURE-05 gap, never SUSPEND-02/03 -- a real, located, non-crashing refusal for both, zero
  runtime-backing skips, zero `src/main` change anywhere in this phase. The closing gate re-ran
  `:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test
  --rerun-tasks` genuinely clean (not cache-reused, 28/28 tasks executed): 139/264/522/485 tests, 0
  failures/errors/skipped across all four modules. `52-GATE-EVIDENCE.md` records both SC verdicts with real,
  quoted evidence, the value-class-receiver outcome, and a frozen-boundary scope proof (every file this
  phase's own plan-execution commits touched sits under `kettle-mapper/src/test/` or
  `kettle-compiler-plugin/src/test/`; zero `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` edits by 52-01). All
  three planning files (`REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`) hand-edited, exactly SUSPEND-03 touched,
  no `gsd-tools` state/roadmap/requirements-mutating subcommand invoked anywhere in this plan's execution.
  NEXT STEP: `/gsd:plan-phase 53` (Suspend Class/Interface Members, SUSPEND-04).

  Previously: PHASE 51 CLOSED 2026-09-24 -- 4/4 plans complete (51-01, 51-02, 51-03, 51-04), all four ROADMAP
  success criteria measured PASS, SUSPEND-02 Validated. This closes the PHASE, not the milestone: v1.7 has
  seven phases (49-55) and four remain unstarted; Phase 52 is next. SC1 PASS: a derived Scala 3 facade for a
  plain top-level `suspend fun` carries a trailing `using Continuation[T]` parameter and a `T |
  CoroutineSuspended`-shaped return type in its pickled TASTY (51-01's `UnionReturnTypeShapeAcceptanceTest`
  4/4, `TrailingUsingClauseGroundTruthTest` 2/2, 51-02's `SuspendMappingTest` 8/8, all re-run clean), and this
  plan's own end-to-end `SuspendAbiConstructionAcceptanceTest` re-confirms the SAME shape through a real
  kotlinc -> Kettle plugin -> real scalac -> real JVM pipeline. SC2 PASS: `RuntimeBackingKind.SUSPEND_FORWARD`
  reads the real post-lowering descriptor via ASM and fails loud on mismatch (51-03's `SuspendRuntimeBackingTest`
  6/6, re-run clean) -- this plan's own Task 2 independently re-confirmed the exact \"fails loud, a located
  skip\" behavior on a genuine, newly-measured real-fixture mismatch (suspend+value-class, see SC4). SC3
  PASS: `suspend fun answer(): Int` returns 42 on a real JVM via `kettle-runtime`'s own
  `FutureContinuation.callSuspend` adapter -- this project's own named highest-probability regression class
  (forced-boxing/erasure-descriptor mismatch) closed by real execution, not typechecking; the
  primitive-vs-reference-return differential (`answer()`/`greetString()`) and a non-zero-arity case
  (`triple(x)`) all PASS too. Measured (not assumed): an arity-0 suspend function's own empty ordinary-params
  clause still needs an explicit `()` before the trailing `(using c)` -- `answer(using c)` alone fails real
  scalac (\"Missing arguments\"). SC4 PASS, all three compounding scenarios independently measured: suspend +
  context-param (`greetSuspend`, a leading `using` clause PLUS the trailing suspend continuation on the SAME
  function) PROVEN CORRECT via real execution (`\"hello bob\"`); suspend + default-argument's 51-02
  mapper-unit-level `SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING` refusal CONFIRMED to reach a real end-to-end
  compile (a located `Kettle:` warning naming `greetDefault`/SUSPEND-02, the function simply ABSENT from the
  derived facade); suspend + value-class-parameter (`addMeter`) MEASURED FIRST with no refusal -- a real,
  located runtime-backing skip (`SuspendRuntimeBacking.verify`'s EXACT host-name lookup cannot find kotlinc's
  own value-class-mangled host method name), a genuine suspend-value-class-specific failure, so ONE new,
  named refusal was added (`UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING`, mirroring
  `SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING`'s own precedent exactly) rather than shipping a signature with no
  working forwarder behind it. The closing gate re-ran `:kettle-model:test :kettle-mapper:test
  :kettle-tasty-emitter:test :kettle-compiler-plugin:test --rerun-tasks` genuinely clean (not cache-reused,
  28/28 tasks executed): 139/262/522/478 tests, 0 failures/errors/skipped across all four modules.
  `51-GATE-EVIDENCE.md` records all four SC verdicts with real, quoted evidence, a frozen-boundary scope proof
  (every one of this phase's files sits under `kettle-model/`, `kettle-mapper/`, `kettle-tasty-emitter/`,
  `kettle-compiler-plugin/`, or `.planning/`; zero `REQUIREMENTS.md` edits by plans 51-01/02/03), and three
  new findings (the `answer()(using c)` call-shape measurement, `SuspendRuntimeBacking.verify`'s EXACT-only
  lookup gap, suspend+context-param composing with zero special-casing). Disclosed, external, unrelated
  interference: a live IntelliJ Scala-compile-server process was observed mid-session lightly modifying
  several `kettle-runtime` test files (the same phenomenon `50-GATE-EVIDENCE.md` already documented) -- left
  untouched, unstaged, not committed by this plan. All three planning files (`REQUIREMENTS.md`/`ROADMAP.md`/
  `STATE.md`) hand-edited, exactly SUSPEND-02 touched, no `gsd-tools` state/roadmap/requirements-mutating
  subcommand invoked anywhere in this plan's execution. NEXT STEP: `/gsd:plan-phase 52` (Suspend Extension
  Functions, SUSPEND-03 -- composes EXT-01/02's receiver-as-leading-parameter mechanism with this phase's new
  trailing `Continuation` `using` parameter).

  Previously: 51-03 EXECUTED 2026-09-24 (wave 3 of 4, depends_on 51-01/51-02) -- gives suspend forwarding its own
  explicitly-named `RuntimeBackingKind.SUSPEND_FORWARD` (SC2), while genuinely MEASURING first (Task 1, a real
  hand-built isSuspend/trailingUsingParam Scala3DefDef routed through the then-unmodified
  `RuntimeBackingSpec.allFor` -> `ModuleFacadeRuntimeBacking.apply` pipeline) whether the pre-existing ordinary
  `Forwarder`/`ModuleFacadeRuntimeBacking` mechanism already sufficed now that 51-01's
  `VarargOverloadDisambiguation.descriptorsOf` is suspend-aware. MEASURED: yes, unmodified, zero new emission
  code needed -- proven by a real reflective invocation through a freshly loaded facade class plus a clean
  `CheckClassAdapter.verify` pass. That measured conclusion (not an assumption) drove Task 2's entire scope
  down to a thin classification layer: `RuntimeBackingKind.SUSPEND_FORWARD` + `KIND_SUSPEND_FORWARD` sidecar
  token (both `render`/`parse` `kind` when-blocks), `RuntimeBackingSpec.suspendForwarders: List<Forwarder>`
  (reusing `Forwarder` unchanged) threaded through all FOUR `facadeForwarders()` call sites (not only the two
  the plan text named -- top-level/object facade, data-class companion facade, plain-class companion facade,
  standalone nested singleton, since omitting the latter two would have silently dropped suspend forwarders
  for squarely in-scope object/companion members), a new `\"suspendforwarder\"` sidecar directive (shared
  render/parse helpers factored out of the pre-existing `\"forwarder\"` directive), a new
  `SuspendRuntimeBacking.verify` (modeled on `DefaultForwarderRuntimeBacking.verify`) gating real emission
  against the real compiled host class with every skip reason `\"kettle: suspend forwarder ...\"`-prefixed, and
  a new `spec.suspendForwarders` loop in `ModuleFacadeRuntimeBacking.apply` reusing the pre-existing
  `loadArgs`/`INVOKESTATIC`/`INVOKEVIRTUAL`/`emitReturn` body shape verbatim. A deliberately-broken-descriptor
  negative control proves a real, located, suspend-specific skip on mismatch, never silent wrong-bytecode
  emission. Two Rule auto-fixes along the way, both in Task 2 before its own commit: (1) [Rule 3] adding the
  new enum value broke `RuntimeBackingPass.kt`'s own exhaustive `when (spec.kind)` (a hard compile ERROR in
  this project's Kotlin version, not a warning) -- fixed with a safe, located no-op skip branch, since no spec
  this phase constructs ever carries `SUSPEND_FORWARD` as its own `spec.kind`; (2) [Rule 1] Task 1's own
  already-committed measurement test needed its forwarder lookup widened from `spec.forwarders` to
  `spec.forwarders + spec.suspendForwarders` once Task 2's reclassification landed in the same file -- same
  descriptor fact, same `Forwarder` value, just relocated. Full `:kettle-tasty-emitter:test` green (518/518
  including 6 new/updated `SuspendRuntimeBackingTest` cases); `:kettle-model:test`/`:kettle-mapper:test`
  unaffected (untouched modules). Per this plan's own `<output>` instruction, `REQUIREMENTS.md`/`ROADMAP.md`'s
  Progress table were NOT touched and no `gsd-tools requirements/roadmap/state`-mutating subcommand was
  invoked -- SUSPEND-02 bookkeeping remains deferred to the phase's closing plan (51-04). Still NO real
  end-to-end JVM execution proof through the full pipeline (kettle-compiler-plugin/kettle-mapper/real
  kotlinc/real scalac together) -- deliberately out of this plan's own kettle-tasty-emitter-unit-level scope;
  that is 51-04's job. The direct-dispatch (genuine class-body instance member) case stays explicitly NOT
  built here, left named and open for Phase 53 per `51-RESEARCH.md`'s own scope clarification. NEXT STEP:
  continue with 51-04 (phase close: full-pipeline proof, SUSPEND-02 bookkeeping call).

  Previously: 51-02 EXECUTED 2026-09-24 (wave 2 of 4, depends_on 51-01) -- wires `isSuspend` into `KotlinToScala3Mapper.
  KFunctionDecl.map`, the FIRST point in the whole pipeline where `isSuspend` changes emitted mapper output at
  all. Task 1: a suspend function now maps to a `Scala3DefDef` carrying `isSuspend = true` and a fixed,
  dollar-completion-named `trailingUsingParam` of type `Continuation[T]` (T being the function's own real,
  possibly value-class-erased, return type -- never the pickler's own `T | CoroutineSuspended` wrap, which
  stays `Scala3TreePickler`'s job per 51-01), proven at the mapper-unit level (no TASTY/scalac/JVM involved) for
  arity-0/generic/`Unit`-return variation, the suspend+leading-context-parameter combination (both map
  together, not refused -- opposite ends of the DEFDEF clause list), and object/companion-member routing;
  `ContextParameterMappingTest` passes unchanged, zero regression to non-suspend mapping. Task 2: a new, named
  `UnsupportedConstruct.SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING` refusal (tracked SUSPEND-02) fires for a suspend
  function with ANY default-valued parameter, mirroring the pre-existing `valueClassMangledHost`+default-
  argument refusal precedent exactly -- SC4-sanctioned per `51-RESEARCH.md`, a deliberate architectural
  decision not attempted to be made to \"work\" instead. New `SuspendMappingTest` (8 tests total across both
  tasks). One plan-internal deviation (not a code defect): Task 1's and Task 2's own action text gave mutually
  contradictory placement instructions for where `trailingUsingParam` should be computed relative to the two
  refusal checks; resolved by computing it once, after BOTH refusals, immediately before `Scala3DefDef`
  construction -- functionally identical either way since both refusals abort the whole function via
  `nullable{}`'s early return; documented in `51-02-SUMMARY.md`. Full `:kettle-model:test :kettle-mapper:test
  :kettle-tasty-emitter:test` green. Per this plan's own `<output>` instruction, `REQUIREMENTS.md`/`ROADMAP.md`'s
  Progress table were NOT touched and no `gsd-tools requirements/roadmap/state`-mutating subcommand was invoked
  -- SUSPEND-02 bookkeeping remains deferred to the phase's closing plan (51-04). NEXT STEP: continue with 51-03
  (runtime backing) per the existing wave plan; 51-04 closes the phase and makes the SUSPEND-02 bookkeeping call.

  Previously: 51-01 EXECUTED 2026-09-24 (wave 1 of 4, no dependencies) -- the pure kettle-model/kettle-tasty-
  emitter TASTY-emitter primitives Phase 51 needs, zero kettle-mapper change. Task 1
  (`TrailingUsingClauseGroundTruthTest`) measured the trailing-using-clause `SPLITCLAUSE` placement against real
  scalac 3.8.4 BEFORE any pickler code depended on it: it follows the SAME self-delimiting-unless-both-non-empty
  rule the existing leading `using` clause already uses, for both an empty and a non-empty own params clause.
  Task 2 added `Scala3DefDef.isSuspend`/`trailingUsingParam` (cross-validated by an init invariant) and
  `Scala3TypeRef.COROUTINE_SUSPENDED`/`continuation()`, plus `Scala3TreePickler`'s new `orTypePicked()` writer
  (`TastyFormat.ORtype`, modeled 1:1 on the existing `andTypePicked`) and the trailing-using-clause DEFDEF
  assembly -- proven via `UnionReturnTypeShapeAcceptanceTest` (real scalac accepts arity-0/arity-N/primitive-T
  suspend-shaped defs and a real consumer pattern-matching the union result), with zero regression to
  `IntersectionBoundShapeAcceptanceTest`. Task 3 made `VarargOverloadDisambiguation.descriptorsOf` hardcode
  `Ljava/lang/Object;` for a suspend return (matching `49-VERDICT.md`'s own measured descriptor) and append the
  trailing `Continuation` descriptor to both facade and host, zero divergence. Two Rule-1 bugs were found and
  fixed within Task 2 before its own commit (never landed broken): a trailing-clause ordering bug (SPLITCLAUSE
  placed after, not before, the trailing PARAM) caught by the new acceptance test itself, and a name-table
  intern-order regression (hoisting the conditional return-type write into an early `val` shifted every
  DEFDEF's later name-table indices) caught by the plan's own full `:kettle-model:test :kettle-tasty-emitter:
  test` verification command -- both documented in `51-01-SUMMARY.md`.

  Previously: PHASE 50 CLOSED 2026-09-24 — 4/4 plans complete (50-01, 50-02, 50-03, 50-04), all four ROADMAP
  success criteria measured PASS, SUSPEND-06 and SUSPEND-07 both Validated. This closes the PHASE, not the
  milestone: v1.7 has seven phases (49-55) and five remain unstarted; Phase 51 is next. SC1 PASS: a new
  `kettle-runtime` module (Scala 3, hand-written, compiled by real scalac) builds cleanly from clean on
  both Scala legs (LTS 3.3.8 / latest 3.9.0, 15/15 tests each), configures as part of the whole repo build
  (`check`/`build --dry-run` both green with `:kettle-runtime:checkRuntimePurity` in the graph), and stays
  pure (`COROUTINES-HITS-TOTAL: 0`, `RUNTIME-PROJECT-DEPS: 0`, both falsified-then-reverted by 50-01's own
  guard). SC2 PASS: `Continuation[T]` is a pure alias of `kotlin.coroutines.Continuation[T]` (no `.class`
  file), and `COROUTINE_SUSPENDED` is bound to the real `IntrinsicsKt.getCOROUTINE_SUSPENDED()` singleton
  via `MethodHandles.publicLookup().findStatic` -- javap-confirmed, plus a 5/5-both-legs reference-identity
  (`if_acmpne`, not `equals()`) regression test -- because scalac does not expose a static member a Java
  class only INHERITS from a package-private superclass (the direct call form does not compile; re-measured
  by 50-02 itself). SC3 PASS: `FutureContinuation`, which genuinely `implements
  kotlin.coroutines.Continuation<T>` (no reimplemented class), resolves all three real CPS outcomes
  (synchronous success, synchronous throw, asynchronous failure delivered later via
  `resumeWith(Result.failure(...))` on a different thread) each with its own dedicated passing test, 5/5 on
  both legs. SC4 PASS: a deliberate double-`resumeWith` test (5/5, both legs) exercises the adapter's
  documented swallow-and-log policy (\"the first outcome wins, any later one is logged as a warning and
  dropped\", built on the non-throwing `Promise.tryComplete`, never a throwing `Promise` method). The
  closing gate (`50-GATE-EVIDENCE.md`, `evidence/50-04-gate-and-scope.txt`) re-measured every one of these
  facts from a genuinely clean tree on both legs rather than citing the construction plans' own numbers,
  and computed this phase's reach from attribution-filtered git rather than asserting it:
  `SCOPE-ENGINE-FILES: 0` (zero `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` files touched),
  `SCOPE-OUTSIDE-ALLOWED-FILES: 0` (every one of this phase's 26 touched files sits under `kettle-runtime/`,
  `.planning/`, or the single `settings.gradle.kts` include line), `SCOPE-REQUIREMENTS-EDITS-BY-PLANS-01-03:
  0` (no earlier plan ticked SUSPEND-06/07 prematurely). Four new findings recorded in one line each: (1)
  scalac cannot see a static member a Java class only inherits from a package-private superclass, so the
  binding goes through `MethodHandles.publicLookup().findStatic` instead of a direct compiled call; (2) the
  build-spike research's `scalaVersion = scalaVersion` pattern is a circular Gradle evaluation, not a valid
  shape; (3) `kctfork`/`kotlin-compiler` would have pulled `kotlinx-coroutines` onto `testRuntimeClasspath`
  transitively, so the suspend fixtures are ordinary compiled Kotlin test sources instead; (4) a top-level
  opaque type's companion compiles to the mangled class name
  `CoroutineSuspended$package$CoroutineSuspended$`, a Phase 51 emitter-naming note, not a defect. What
  this phase did NOT do, named explicitly: no `kettle-mapper`/`kettle-tasty-emitter` file references
  `kettle-runtime`; no derived facade calls it; it is not published to `kettleTestRepo`; no
  `ExecutionContext`/`Future`-wrapper generation exists (deferred `SUSPENDCTX-01`/`SUSPENDFUTURE-01`); no
  milestone-completion tooling ran and v1.7 is not declared shipped anywhere. All three planning files
  (`REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`) hand-edited, exactly SUSPEND-06/07 touched, no `gsd-tools`
  state/roadmap/requirements-mutating subcommand invoked anywhere in this plan's execution. A live IntelliJ
  Scala-compile-server session was observed editing `CoroutineSuspended.scala` outside this session's
  control during this closing plan's own build runs (an unstaged, uncommitted local diff, module still
  compiled and all tests still passed); logged to this phase's own `deferred-items.md`, left untouched, not
  staged, not committed. NEXT STEP: `/gsd:plan-phase 51` (Suspend ABI Construction -- Base Mapping,
  SUSPEND-02 -- consumes this phase's own `kettle-runtime` type names directly).

  Previously: PHASE 49 CLOSED 2026-09-23 — 3/3 plans complete (49-01, 49-02, 49-03), all four ROADMAP success
  criteria measured PASS, SUSPEND-01 Validated. This closes the PHASE, not the milestone: v1.7 has seven
  phases (49-55) and six remain unstarted; Phase 50 is next. SC1 PASS: the suspend descriptor
  `(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;` is byte-identical across a genuinely-suspending
  fixture, a synchronous-fast-path fixture, and a primitive-returning fixture, on the pinned kotlinc 2.4.0,
  pinned in `49-VERDICT.md`. SC2 PASS: the real accessor is
  `kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED()`, declared on the PACKAGE-PRIVATE
  `IntrinsicsKt__IntrinsicsKt` (the public facade inherits it, declaring no forwarder of its own -- plain
  core reflection throws `IllegalAccessException`; a normal compiled call and `MethodHandles.publicLookup()`
  both work) -- the exact call form Phase 50 consumes. SC3 PASS: both `IrModuleExtractor` and
  `MetadataMemberExtractor` genuinely read `isSuspend` off their own pre-lowering sources, proven on one
  real compile by the committed `SuspendDetectionDifferentialTest` (7/7). SC4 PASS: the two front-ends
  genuinely DIVERGE on a suspend-function-TYPE parameter (IR sees `kotlin.coroutines.SuspendFunction1`,
  2 type args; metadata sees `kotlin.Function2`, 3 type args, suspend bit dropped) -- pinned as two honestly
  different, unfixed gaps, never forced into agreement; zero `kettle-mapper`/`kettle-tasty-emitter` files
  touched, computed not asserted. The closing gate (`49-GATE-EVIDENCE.md`, `evidence/49-03-gate-and-scope.txt`)
  ran `scripts/blanket-gate.sh` FIVE times against the same HEAD: the first, unstressed invocation reached a
  genuinely clean `OVERALL: PASS` on both legs (124/124 tasks, zero HTTP 429s); four subsequent same-session
  retries each hit a real, disclosed, external `repo1.maven.org`/`plugins.gradle.org` HTTP 429 rate-limit
  condition that visibly COMPOUNDED across retries, confined entirely and exhaustively (45/45 failures, both
  legs, confirmed by direct failure-body inspection) to the `kettle-gradle-plugin` module -- a module this
  phase's own commits never touch. Every module Phase 49 actually reaches was green on every single one of
  the five real invocations: 1759/1759 tests outside `kettle-gradle-plugin` on both legs, 0 failures/errors;
  this phase's own 14/14 test cases (`SuspendAbiGroundTruthTest` + `SuspendDetectionDifferentialTest`), both
  legs, every run. The SUSPEND-01 bookkeeping call argued this explicitly in writing before ticking:
  SUSPEND-01's own three named clauses (compiler-plugin reads `IrSimpleFunction.isSuspend`, consumer-side
  reads `KmFunction.isSuspend`, `KFunctionDecl` carries the field) are all TRUE and proven; of the four
  things that would have blocked the tick, the only contested one (a red gate) does not hold once traced
  to its root -- an external network condition in an untouched module, corroborated clean on the unstressed
  first run -- and that reasoning is on the record in `49-GATE-EVIDENCE.md`'s own `## Bookkeeping call`
  rather than asserted. What this phase did NOT do, named explicitly: no `kettle-mapper`/`kettle-tasty-emitter`
  file consumes `isSuspend`; no `kettle-runtime` module exists; no suspend-function-TYPE remediation was
  attempted (tracked informally as future `SUSPENDLAMBDA-01`); no milestone-completion tooling ran and v1.7
  is not declared shipped anywhere. All three planning files (`REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`)
  hand-edited, exactly one requirement (SUSPEND-01) touched, no `gsd-tools` state/roadmap/requirements-
  mutating subcommand invoked anywhere in this plan's execution. NEXT STEP: `/gsd:plan-phase 50`
  (kettle-runtime, SUSPEND-06/07 -- consumes this phase's own SC2 sentinel-accessor finding directly).

  Previously: PHASE 49 PLANNED 2026-09-23 — 3 plans across 2 waves, committed, zero executed. 49-01
  (wave 1) owns SC1/SC2: a new committed `SuspendAbiGroundTruthTest` in kettle-compiler-plugin pinning the
  real suspend descriptor via ASM over kctfork-compiled output, plus the real `COROUTINE_SUSPENDED`
  accessor, plus `49-VERDICT.md`. 49-02 (wave 1, no file overlap with 49-01) owns SC3/SC4: the
  `KFunctionDecl.isSuspend` field, the two one-line extractor reads, a `KModuleNormalizer.functionFields`
  line the research missed, and a new `SuspendDetectionDifferentialTest` that both proves the two
  front-ends agree on a real suspend fun AND pins, SEPARATELY per front-end, what each currently does with
  a suspend function TYPE. 49-03 (wave 2, CLOSING) runs the full both-legs `scripts/blanket-gate.sh`
  (justified on reach: this phase changes shared `KFunctionDecl`), computes scope from attribution-filtered
  git, writes `49-GATE-EVIDENCE.md` with a measured verdict per SC, and makes the SUSPEND-01 call. Three
  planning-session measurements are baked into the plans so the executor does not re-derive them: (a) the
  suspend descriptor is `(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;` for both a genuinely-
  suspending and a synchronous-fast-path fixture and for a primitive return; (b) `IntrinsicsKt` declares
  NO `getCOROUTINE_SUSPENDED` forwarder — it inherits it from the PACKAGE-PRIVATE
  `IntrinsicsKt__IntrinsicsKt`, which is why plain `Class.getMethod(...).invoke(null)` throws
  `IllegalAccessException` while a normal compiled call through the public facade and
  `MethodHandles.publicLookup()` both work (49-RESEARCH.md predicted a forwarder; it was wrong); (c) every
  `KFunctionDecl(` call site in the repo is named past the third parameter, so inserting `isSuspend` after
  `isOperator` breaks nothing. SC4 is deliberately NOT gated on the two front-ends agreeing — they really
  diverge, and the plan says so. NEXT STEP: /gsd:execute-phase 49.

  Previously: ROADMAP CREATED 2026-09-23 for v1.7 Suspend Function Support: 7 phases (49-55), all 8/8 v1
  requirements mapped 1:1 (SUSPEND-01 -> 49; SUSPEND-06/07 -> 50; SUSPEND-02 -> 51; SUSPEND-03 -> 52;
  SUSPEND-04 -> 53; SUSPEND-05 -> 54; SUSPEND-08 -> 55), zero orphaned requirements. Phase 49 is a
  dedicated ground-truth spike (mirroring CSPIKE-01/TSPIKE-01/02/GENINFER-01/v1.6 Phase 46) settling the
  real compiled ABI shape, the real COROUTINE_SUSPENDED accessor, and the suspend-function-TYPE scope
  boundary before any mapper/pickler code is written, bundled with the trivial isSuspend detection wiring
  (SUSPEND-01). Phase 50 (kettle-runtime module, SUSPEND-06/07) is independent of the mapper/pickler
  chain. Phase 51 (SUSPEND-02) is the milestone's highest-risk construction phase -- new union-return-type
  TASTY emission, new trailing-using-clause TASTY emission, a new RuntimeBackingPass SUSPEND_FORWARD
  forwarder, and explicit compounding-feature measurement (suspend+context-param/default-arg/value-class)
  all bundled under SUSPEND-02 since none of those sub-mechanisms has its own requirement ID. Phases
  52-54 (extension functions, class/interface members, overloaded suspend/non-suspend pairs) build on
  Phase 51's locked base. Phase 55 is the milestone's closing real end-to-end acceptance phase
  (SUSPEND-08), target-fixture decision already made (a purpose-built, honestly-labeled Kotlin fixture,
  not one of the four existing consumer-showcase libraries). Files written: .planning/ROADMAP.md (Phase
  49-55 detail sections + Progress table rows), .planning/REQUIREMENTS.md (traceability table filled,
  8/8 mapped), .planning/STATE.md (this file). NEXT STEP: /gsd:plan-phase 49.

  Previously (domain research, preserved as history below): v1.6 Docs & Test Speed SHIPPED 2026-09-23 and fully archived (tag `v1.6`, phases 42-48 moved to
  `.planning/milestones/v1.6-phases/`, 13 pre-existing stale leftover phase dirs from v1.3/v1.4/v1.5 swept
  during cleanup). The previously-planned standalone documentation milestone was explicitly SKIPPED by the
  user 2026-09-23: v1.6's own `docs/` currency refresh (Phases 42-43) already covered the original ask, so
  a second documentation pass had no real content left to add.

  v1.7 'Suspend Function Support' now starting. Real-code research (2026-09-23) confirmed Kettle currently
  has NO functional handling of Kotlin `suspend` functions in either front-end: a `SUSPEND_FUNCTION`/
  `FUTURE-03` registry entry exists (`UnsupportedFeature.kt:54`) but is never checked anywhere in the
  pipeline -- both `IrModuleExtractor.extractFunction` (compiler-plugin/IR) and
  `MetadataMemberExtractor.extractFunction` (consumer-side/metadata) silently drop the `isSuspend` signal
  and map suspend functions as ordinary ones, measured to produce zero `SUSPEND_FUNCTION` refusals against
  a real vendored Arrow corpus with real suspend functions in it -- a latent correctness gap independent of
  any new feature. User's design direction (2026-09-23, discussed at length): derive the REAL compiled JVM
  ABI (`Continuation[T]` threaded as a Scala 3 `using` context parameter, mirroring the existing CTXREC-01
  context-receiver mapping; return type `T | COROUTINE_SUSPENDED` as a union type) plus a new `kettle-runtime`
  bridge module, rather than reimplementing Kotlin's coroutine machinery. Explicit scope decision: this
  milestone targets 'Level 1' -- any plain `suspend fun` mapped mechanically to its ABI -- and explicitly
  EXCLUDES full `kotlinx-coroutines` primitives (`CoroutineScope`/`launch`/`async`/`Flow`/structured
  concurrency), which is deferred as a separate, materially larger future milestone (tracked as
  `COROUTINES-01` in PROJECT.md's Deferred-to-v2 section), not abandoned.

  NEXT STEP: user approved running domain research (Continuation ABI details across kotlinc versions, how
  TASTY encodes union types and context parameters, existing prior art) before defining REQUIREMENTS.md.
  4 parallel gsd-project-researcher agents about to be spawned.

  Previously (Phase 48's own closing status, preserved as history below): Phase 48 (Configuration-Cache
  Full-Gate Fix -- SPEED-05) CLOSED 2026-09-23 -- all 4/4 plans
  complete. `48-GATE-EVIDENCE.md` renders SC1 `## Verdict: PASS`, SC2 `## Verdict: PASS`, SC3
  `## Verdict: PASS` and SC4 `## Verdict: PASS`. Fix: `kettleConsumerTool` -- which resolved
  `dev.kettle:kettle-consumer` by Maven coordinate from `build/kettle-test-repo` at configuration-cache
  STORE time, the deeper incompatibility Phase 45 navigated around -- is deleted from the build entirely;
  the same coordinate is now resolved lazily at test-execution time via a GradleRunner-backed resolver
  (`BUILDFILE-KETTLECONSUMERTOOL-OCCURRENCES: 0`, a 15-jar closure including asm and kotlin-metadata-jvm,
  its own new test 4/4 green). Fix (D), a project(:kettle-consumer) dependency route -- SC1's own
  parenthetical example -- was measured working end to end and is on the record as
  considered-and-rejected on 48-CONTEXT.md's own isolation constraint (must not turn kettleConsumerTool
  into a project dependency that could leak Kettle's own build classpath into
  SbtToolClasspathIsolationProbeTest), never as failing. Measured headline numbers: a pristine tree
  stores and reuses an entry across a real snapshot publish
  (`FRESHTREE-RUN1-STORED`/`FRESHTREE-RUN2-REUSED`/`FRESHTREE-RUN3-REUSED-AFTER-PUBLISH: yes`); a real
  forced-execution whole-project `check --configuration-cache --rerun-tasks` on a fresh tree reports zero
  problems (`SC2-CC-PROBLEMS: 0`, 124/124 actionable tasks executed, 1808 tests / 0 failures);
  `org.gradle.configuration-cache=true` is persisted in `gradle.properties` and survives a real
  fresh-checkout no-flag `./gradlew check` (`OPTIN-NOFLAG-STORED: yes`); the exact both-legs
  `scripts/blanket-gate.sh --configuration-cache` invocation Phase 45 failed on both legs now reaches
  `GATE-OVERALL: PASS` (`GATE-CC-OPTIN-MODE: persistent`, both `GATE-CC-PROBLEMS-*: 0`); and a
  byte-identical second invocation inside the gate's own kept worktrees genuinely reuses the stored entry
  on both legs (`CC-RUN2-REUSED-CACHE-LTS`/`CC-RUN2-REUSED-CACHE-LATEST: yes`), closing SC4's own
  unresolved FAIL from Phase 45. SPEED-05 ticked `[x]`/Validated in `48-GATE-EVIDENCE.md`; `[x]` count
  10 -> 11 -- this is v1.6's last open requirement. This closes the PHASE only, not the milestone: v1.6
  now has all seven phases closed (42-48, 25/25 plans), but the MILESTONE is not declared shipped here --
  that is the milestone-close lifecycle's own call. Zero non-`.planning` files touched outside
  `gradle.properties` and `kettle-gradle-plugin/*`, computed from Phase 48's own attribution-filtered
  commits. All three planning files hand-edited; no `gsd-tools` mutating subcommand invoked. NEXT STEP:
  the v1.6 milestone-close lifecycle (audit -> complete -> cleanup). Phase 47 (JUnit5 Parallel Wall-Clock
  Gap Closure -- SPEED-04) CLOSED 2026-09-22 -- all 3/3 plans
  complete, and the phase changed NO repo file at all: `SCOPE-NON-PLANNING-FILES-CHANGED: 0`,
  `SCOPE-GRADLE-PLUGIN-DIFF-LINES: 0`, computed from git over Phase 47's own commits only so Phase 48's two
  concurrent commits in the same range are disclosed rather than misattributed (`SCOPE-FOREIGN-COMMITS: 2`).
  `47-GATE-EVIDENCE.md` renders SC1 `## Verdict: PASS`, SC2 `## Verdict: PASS`, SC3 `## Verdict: N/A` and
  SC4 `## Verdict: PASS`. The finding: Phase 45's blocking `PARALLEL-SPEEDUP-RATIO: 0.95` was never a
  property of the JUnit5 configuration -- it is a property of the JVM the tests execute on. The same
  byte-identical configuration, same methodology, same host, same day, measures
  `CONTROL-ISOLATED-SPEEDUP-RATIO: 0.939` on the auto-detected x86_64-under-Rosetta JDK (reproducing 0.95 to
  within 0.011) and `NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143` on a native aarch64 JDK 21 --
  `ARCH-RATIO-FLIPS: yes`, `SAME-CONFIG-BOTH-LEGS: yes`, N=9 per leg, `ZERO-SAMPLE-OVERLAP: yes`, both
  validity guards held (`SEQ-SUITESUM-OVER-SPAN-MAX: 0.993`, `PAR-SUITESUM-OVER-SPAN-MAX: 7.956`), 45
  classes / 481 tests identical across all 18 runs. Flake bar re-verified at Phase 45's own N:
  `REPEAT-GREEN-RUNS: 5`, `REPEAT-NEW-FLAKES: 0` across 225 classes / 2405 executions. The lever is the test
  JVM's `os.arch`/JDK selection (`JAVA_HOME` or `org.gradle.java.installations.paths`), which is why there is
  no repo diff: the repo cannot portably encode a machine-local JDK path and CI already runs a native
  `temurin` 21. `gradle/gradle-daemon-jvm.properties` was explicitly rejected on the record (viable but
  changes the daemon JVM for everyone, can trigger a CI JDK download, zero CI benefit) and does not exist.
  The win is published at its real size, not inflated: `CEILING-REALISED-SAVING-SECONDS: 0.198`,
  `CEILING-FIXED-COST-FRACTION: 0.658` (two thirds of Test-task time is fork/discovery/teardown),
  `CEILING-AMDAHL-MAX-RATIO: 1.356`; and under this repo's default `org.gradle.parallel=true` the win is
  absorbed entirely -- `P45-COMPARABLE-SPEEDUP-RATIO: 0.964`, with `GRADLE-OVERLAP-START-SPREAD-MS: 52`
  showing Gradle's project-level parallelism and JUnit5's class-level parallelism competing for the same 10
  cores rather than stacking. Default-toolchain gate PASS on the auto-detected x86_64 JDK (45 classes / 481
  tests / 0 failures / 0 errors, `GATE-CONFIG-CACHE-USED: no`), so an unset-JAVA_HOME developer still has a
  green suite. SPEED-04 ticked `[x]`/Validated with its limits carried in the requirement note itself;
  `[x]` count 9 -> 10. One disclosed deviation: 47-03's own `.gradle.kts` scope globs needed a `.planning/`
  exclusion because this phase's committed harness init scripts are themselves `*.init.gradle.kts` -- both
  raw and repo-scoped counts are published in `evidence/47-03-scope-and-gate.txt`, and no verdict changes.
  All three planning files hand-edited; no `gsd-tools` mutating subcommand invoked. NEXT STEP: Phase 48
  (Configuration-Cache Full-Gate Fix, SPEED-05) is v1.6's last open phase -- 4 plans planned, 0 executed;
  the milestone is NOT shipped and cannot be re-audited until it closes. Phase 46 (dotc Context-Reuse Canary
  Spike -- High-Risk, Canary-Gated) CLOSED 2026-09-22 -- all 3/3
  plans complete. This was v1.6's LAST phase; all five phases (42-46, 18/18 plans) are now closed, but the
  MILESTONE is not declared shipped here -- that is the milestone-close lifecycle's call. Phase 46 is a
  spike, and it did what a spike is for: the mechanism was built, measured, and then refused.
  `46-GATE-EVIDENCE.md` renders SC1 `## Verdict: PASS` (a real, shown red run -- both canaries GREEN under
  per-compile isolation and RED under a shared dotc `ContextBase` on BOTH Scala legs, 2 failures / 0 errors
  each, with dotc's own `[E007] Found: (Int, String) / Required: Int` captured verbatim and byte-identical
  across legs; `LTS-MATCHES-LATEST: yes`), SC2 `## Verdict: PASS` (scope proved from git, not asserted:
  `SCOPE-SCALAORACLE-DIFF-LINES: 0` -- `ScalaOracle.kt` byte-unchanged -- plus
  `SCOPE-MAIN-SRC-FILES-CHANGED: 0`, `SCOPE-TEST-SRC-FILES-CHANGED: 2`,
  `SCOPE-PRE-EXISTING-TEST-CLASSES-CHANGED: 0`, `SCOPE-BOUNDARY-VIOLATIONS: 0`, and a three-module gate PASS
  on both legs at 124 classes / 838 tests / 0 failures each), SC3 `## Verdict: PARTIAL` (its measurement
  clause is fully met -- `TIMING-LATEST-RATIO: 5.06` / `TIMING-LTS-RATIO: 5.79` from an order-balanced,
  warmed, single-JVM benchmark, independently reproduced at 4.93 -- but its second clause, the canary green
  on BOTH configurations before reuse is considered viable, is NOT met: `TIMING-CANARY-GREEN-UNDER-REUSE:
  no`) and SC4 `## Verdict: PASS` (`46-VERDICT.md` exists as a standalone document recording
  `## Verdict: NO-GO` with the mechanism explicitly NOT applied repo-wide). The headline finding is that
  both halves are real: reuse is about 5x faster per compile AND it leaks, and they are the same shared
  `Definitions` -- `ContextState.reset()` does not clear it, advancing runIds does not help (measured, runIds
  2 to 3 to 4), and dotc exposes no supported purge API. SPEED-06 ticked `[x]`/Validated on its own literal
  wording, which asks for a canary-gated spike correctly scoped and gated before being trusted, not for
  reuse to work -- the gate fired and the mechanism was refused. `[x]` count 8 -> 9. SPEED-04/05 untouched,
  still honestly Pending. Zero `kettle-*/src/main` files changed anywhere in the phase; the only
  non-planning files touched are two new `internal` spike test sources and eleven added lines in
  `kettle-testkit/build.gradle.kts`, all defaulting to the status quo. NEXT STEP: the v1.6 milestone-close
  lifecycle (audit -> complete -> cleanup); SPEED-04 and SPEED-05 remain the milestone's two open
  requirements. Phase 45 (Test Execution Speedups -- Flake Fix, JUnit5 Parallel, Configuration Cache) CLOSED
  2026-09-22 -- all 4/4 plans complete. `45-GATE-EVIDENCE.md` renders SC1 `## Verdict: PASS` (the
  DerivedTastyLoadSweep flake fix: 5/5 consecutive green runs of the exact combined invocation, plus
  `GATE-TARGETNAME-FAILURES: 0` across a full both-legs gate -- the first gate in this project's history in
  which TargetNameSpikeTest is green on both legs with no re-run), SC2 `## Verdict: PARTIAL` (class-level
  JUnit5 parallelism is correctly scoped to exactly kettle-model/kettle-mapper/kettle-metadata-frontend,
  provably engaging and flake-free over 5/5 runs, but `PARALLEL-SPEEDUP-RATIO: 0.95` is a ~5% SLOWDOWN where
  SC2 requires a measured reduction; a method-level escalation measured worse still and was reverted), SC3
  `## Verdict: PARTIAL` (all 18 problems Gradle's own report named are fixed, `CC-PROBLEMS-AFTER: 0` over a
  real 124-task check with all four purity tasks and both jvmArgumentProviders tasks executing -- but the
  phase's own full gate reported 1 unresolved problem on BOTH legs) and SC4 `## Verdict: FAIL`
  (`CC-RUN2-REUSED-CACHE: no`). The closing plan's own gate run with `--configuration-cache` FAILED on both
  legs on a real, newly-discovered store-time incompatibility: `:kettle-gradle-plugin:test`'s
  `kettleConsumerTool` configuration resolves `dev.kettle:kettle-consumer` by Maven coordinate from
  `build/kettle-test-repo`, which an in-build publish task fills at EXECUTION time, while the cache entry is
  written at the END of CONFIGURATION -- so on any checkout with an empty `build/` (every fresh clone, CI
  checkout and gate worktree) the build dies in 3 seconds before running a single test. Plan 45-03's own
  verification could not have caught it: it ran on the main checkout, whose build/kettle-test-repo already
  held jars from earlier runs. Three candidate narrow fixes were measured and ALL failed (including Gradle's
  own documented CommandLineArgumentProvider shape, and a diagnostic that removed the argument provider
  entirely and still failed against DefaultLegacyConfiguration), so the configuration is unserializable
  however it is referenced from task state. Because Gradle's default problems mode is `fail`, plan 45-03's
  persisted `org.gradle.configuration-cache=true` had therefore made `./gradlew check` -- no flags -- a hard
  failure on every fresh checkout; commit `df94d7b6` reverted it to FLAG-ONLY
  (`GATE-CC-OPTIN-MODE: flag-only`), which costs nothing measurable since SC4 shows the cache was never
  reused across consecutive check runs anyway. The re-run gate on the fixed tree then reached
  `OVERALL: PASS` -- the FIRST ever produced by scripts/blanket-gate.sh -- with 268 classes / 1800 tests /
  0 failures / 0 errors per leg (matching the 41-05 baseline cell-for-cell per module), 124/124 actionable
  tasks executed per leg, 00:54:03 wall clock for both legs, zero HTTP 429s and no ConsumerTransformCachingTest
  race. SPEED-03 ticked `[x]`/Validated; SPEED-04 and SPEED-05 left honestly `[ ]`/Pending with their single
  measured gaps named in the requirement lines themselves. `[x]` count 7 -> 8. Zero `kettle-*/src/main` files
  changed anywhere in the phase. NEXT STEP: `/gsd:plan-phase 46` (the last v1.6 phase). Phase 43 (Feature
  Parity Tables, Grounded Audit) CLOSED 2026-09-18 -- all 4/4 plans complete.
  Plan 43-04 (CLOSING) appended `### Audit notes` to `docs/FEATURE_PARITY.md` naming five caught grounding
  discrepancies (D1 conflated context-receivers/Raise row, D2 stale enclosing-class-type-parameter-bound
  enum label, D3 stale Build/Toolchain rows, D4 coarse out-of-scope/deferred classification conflict, D5
  unsigned-arithmetic Deferred-v2-vs-permanently-out-of-scope conflict) and its own stated-omissions list,
  repaired the four stale `.planning/phases/2[5678]-*` citation paths to their real
  `.planning/milestones/v1.3-phases/2[5678]-*` locations, ran the full grounding audit for real (106 distinct
  citations checked, one intentional placeholder unresolved; a 195-entry SC3 cross-reference across all eight
  source lists, 134 PRESENT/61 OMITTED/0 UNACCOUNTED), and wrote `43-GATE-EVIDENCE.md` with SC1-SC4 all
  `## Verdict: PASS`. `docs/FEATURE_PARITY.md` now carries 57 Supported rows across six subsections and 38
  Unsupported/Deferred/Out-of-scope rows across two sub-buckets, 95 grounded rows total, zero pre-existing
  lines of the file changed except the four stale-path repairs across all eight task commits this phase.
  DOCS-04 and DOCS-05 ticked `[x]`/Validated in REQUIREMENTS.md (each naming 43-GATE-EVIDENCE.md); `[x]`
  count 5 -> 7. Phase 44 (Blanket Gate Consolidation & Worktree
  Parallelism) CLOSED 2026-09-17 -- all 3/3 plans complete. 44-GATE-EVIDENCE.md renders SC1/SC2/SC3
  `## Verdict: PASS` (coverage equivalence, real measured concurrency, real measured per-leg isolation with
  zero collision) and SC4 `## Verdict: PARTIAL` (a real, substantial approximate speedup measured --
  1.94x vs. the full 8-command ritual, 1.45x vs. the redundancy-adjusted lower bound -- but no attempt
  achieved a clean both-legs-green completion across three real full-scale runs; every failure traced to
  either the already-tracked TargetNameSpikeTest flake or one of two newly-discovered, concurrency-specific,
  non-regression contention effects: a local GradleRunner-teardown race, and external
  Maven/Gradle-Plugin-Portal HTTP 429 rate-limiting under doubled concurrent network load from
  kettle-gradle-plugin's sbt/mill/scala-cli fixture-probe cluster). SPEED-01 and SPEED-02 ticked
  [x]/Validated in REQUIREMENTS.md (each naming 44-GATE-EVIDENCE.md; both requirements' own literal wording
  gates on SC1-3, not SC4, per this plan's own explicit bookkeeping instruction). Phase 42 (Core Docs
  Refresh) CLOSED 2026-09-17 -- all 4/4 plans complete, DOCS-01/02/03 Validated in 42-GATE-EVIDENCE.md,
  remains the Documentation track's own prior closing summary (retained below for continuity). Documentation
  track (Phases 42-43) now FULLY CLOSED -- DOCS-01..05 all Validated. Test Suite
  Speed track's next step is Phase 45 (Test Execution Speedups), not yet planned -- inherits an unmodified
  build.gradle.kts/gradle.properties (Phase 44's own `## Frozen boundary`: zero build files touched) plus
  the real, committed scripts/blanket-gate.sh and its own named external-rate-limiting risk. v1.5 Engine Gap
  Closure MILESTONE COMPLETE 2026-09-17 remains the prior milestone's own closing summary, retained in
  last_activity below for continuity. Phase 45 (Test Execution Speedups -- Flake Fix, JUnit5 Parallel,
  Configuration Cache) PLANNED 2026-09-18: 4 plans across 3 waves written and committed, covering
  SPEED-03 (45-01, wave 1), SPEED-04 (45-02, wave 1), SPEED-05 (45-03, wave 2) and the CLOSING gate/
  bookkeeping plan (45-04, wave 3). Zero plans executed yet; SPEED-03/04/05 all still `[ ]`/Pending.
  NEXT STEP: `/gsd:execute-phase 45`."
stopped_at: Phase 56 CLOSED 2026-09-28 (plan 56-02, CLOSING -- 56-GATE-EVIDENCE.md SC1-SC3 PASS)
  Previously: Phase 49 CLOSED 2026-09-23 (plan 49-03, CLOSING -- 49-GATE-EVIDENCE.md SC1 PASS, SC2 PASS,
  SC3 PASS, SC4 PASS; SUSPEND-01 Validated, `[x]` count 0 -> 1; ROADMAP Progress row 3/3 Complete). This
  closes the PHASE only, not the milestone: v1.7 now has one phase closed (49, 3/3 plans) and six
  not-yet-started (50-55); the milestone is NOT declared shipped here. Next step is `/gsd:plan-phase 50`.
  Previously: Phase 49 PLANNED 2026-09-23 (3 plans, 2 waves, committed; zero executed; SUSPEND-01 still
  `[ ]`/Pending, ROADMAP Progress row 0/3 In Progress); next step was `/gsd:execute-phase 49`.
  Previously: Phase 47 CLOSED 2026-09-22 (plan 47-03, CLOSING -- 47-GATE-EVIDENCE.md SC1 PASS, SC2 PASS,
  SC3 N/A, SC4 PASS; the phase closed its gap by measurement alone and changed no repo file at all,
  `SCOPE-NON-PLANNING-FILES-CHANGED: 0`; `NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143` on a native aarch64 JDK
  against `CONTROL-ISOLATED-SPEEDUP-RATIO: 0.939` on the auto-detected x86_64 JDK, `ARCH-RATIO-FLIPS: yes`,
  `REPEAT-GREEN-RUNS: 5` / `REPEAT-NEW-FLAKES: 0`, worth 0.198 s and absorbed to
  `P45-COMPARABLE-SPEEDUP-RATIO: 0.964` under default Gradle parallelism; SPEED-04 Validated, `[x]` 9 -> 10).
  v1.6 now has six phases closed (42-47, 21/21 plans) and one open (48, SPEED-05); the milestone is NOT
  declared shipped here. Next step is Phase 48. Phase 46 CLOSED 2026-09-22 (plan 46-03, CLOSING -- 46-GATE-EVIDENCE.md SC1 PASS, SC2 PASS,
  SC3 PARTIAL, SC4 PASS; 46-VERDICT.md records a NO-GO spike verdict with the dotc Context-reuse mechanism
  explicitly NOT applied repo-wide, ScalaOracle.kt byte-unchanged, both canaries RED under reuse on both
  Scala legs against a measured 5.06x/5.79x speed win; SPEED-06 Validated). Phase 46 was v1.6's LAST phase
  -- all five phases (42-46, 18/18 plans) are closed, 9/11 requirements Validated, SPEED-04 and SPEED-05
  still honestly Pending with their Phase 45 gaps named; next step is the v1.6 milestone-close lifecycle,
  which this plan deliberately does NOT declare. Phase 45 CLOSED 2026-09-22 (plan 45-04, CLOSING -- 45-GATE-EVIDENCE.md SC1 PASS, SC2 PARTIAL,
  SC3 PARTIAL, SC4 FAIL; the configuration cache reverted to flag-only after the phase's own gate proved a
  repo-wide opt-in breaks `./gradlew check` on every fresh checkout; the re-run gate reached the
  blanket-gate script's first-ever all-green both-legs verdict; SPEED-03 Validated, SPEED-04/05 Pending); next step is
  `/gsd:plan-phase 46`, the last v1.6 phase. Phase 43 CLOSED 2026-09-18 (plan 43-04, CLOSING -- 43-GATE-EVIDENCE.md SC1-SC4 all PASS,
  DOCS-04/05 Validated, Documentation track fully closed); Phase 44 CLOSED
  2026-09-17 (plan 44-03, CLOSING -- 44-GATE-EVIDENCE.md SC1/SC2/SC3 PASS, SC4 PARTIAL, SPEED-01/02
  Validated); Phase 42 CLOSED 2026-09-17 (plan 42-04, CLOSING -- 42-GATE-EVIDENCE.md all four SC PASS,
  DOCS-01/02/03 Validated); Phase 45 PLANNED 2026-09-18 (4 plans, 3 waves, committed; zero executed); next step is
  `/gsd:execute-phase 45` (Test Suite Speed track)
last_updated: "2026-09-28T00:00:00.000Z"
last_activity: 2026-09-28 — Executed plan 56-02 (CLOSING), Phase 56 closed. Ran the clean seven-module
  `--rerun-tasks` gate on both Scala legs (default 3.9.0, LTS 3.3.8): both BUILD SUCCESSFUL, zero failures
  anywhere. `kettle-runtime` grew 14 -> 17 tests (56-01's three new `FutureContinuationOutcomesTest` identity
  cases); `kettle-compiler-plugin`'s one pre-existing failure
  (`SuspendClassMemberRuntimeRoundTripTest :: SC2 did-not-suspend -- Unit-returning abstract interface
  member`, disclosed identically by Phases 53/54/55) is now gone -- confirmed `true:()` on both legs, direct
  JUnit XML inspection. Every other module's count byte-identical to `55-GATE-EVIDENCE.md`'s own baseline;
  zero golden-byte movement. Wrote `56-GATE-EVIDENCE.md` (SC1/SC2/SC3 all PASS, quoted real evidence,
  frozen-boundary proof `src/main` changes are confined to `FutureContinuation.scala` and `JvmErasure.kt`).
  Ticked RUNTIME-01 and ERASURE-01 `[x]`/Validated in REQUIREMENTS.md, Phase 56 Complete 2/2 in ROADMAP.md,
  this file pointed to Phase 57. Every planning-doc edit direct Edit/Write, no `gsd-tools`
  state/roadmap/requirements-mutating subcommand invoked.

  Previously: 2026-09-23 — Executed plan 49-03 (CLOSING, autonomous, 3 tasks) top to bottom, closing
  Phase 49 and moving SUSPEND-01 from Pending to Validated. Task 1 (`5e282172`, docs) ran
  `scripts/blanket-gate.sh` -- five real invocations disclosed in full rather than the cleanest one kept:
  Run 1 (default `KEEP_WORKTREES=0`) reached a genuinely clean, unstressed `OVERALL: PASS` on both legs
  (124/124 tasks, zero HTTP 429s) but its ephemeral worktrees were deleted by the script's own design before
  per-module JUnit XML could be read; Runs 2-4 (`KEEP_WORKTREES=1`) each hit a real, disclosed, non-Phase-49
  failure -- a `@TempDir` teardown race already documented in `48-GATE-EVIDENCE.md`, then a compounding
  external `repo1.maven.org`/`plugins.gradle.org` HTTP 429 rate-limit condition -- confined entirely
  (45/45 failures, both legs, confirmed by direct failure-body inspection) to `kettle-gradle-plugin`, a
  module this phase's own commits never touch; Run 5 ran the LTS leg's own exact per-leg command alone
  (read verbatim from `scripts/blanket-gate.sh:185-186`, not re-derived) to get one complete, JUnit-XML-
  backed LTS measurement without doubling concurrent network load. Every module Phase 49 actually reaches
  was green on every single run: 1759/1759 tests outside `kettle-gradle-plugin` on both legs, 0 failures;
  this phase's own 14/14 test cases (`SuspendAbiGroundTruthTest` + `SuspendDetectionDifferentialTest`), both
  legs, every run. Scope proof computed from attribution-filtered git (`BASE=69214762`, second `$BK` anchor):
  exactly 3 `/src/main/` + 3 `/src/test/` files, 0 build/mapper/emitter files, 0 foreign commits, 0 premature
  bookkeeping. Task 2 (`72d4be9d`, docs) wrote `49-GATE-EVIDENCE.md`: SC1 PASS (descriptor invariance,
  referencing `49-VERDICT.md` rather than restating it), SC2 PASS (names
  `IntrinsicsKt.getCOROUTINE_SUSPENDED()` as the exact call form Phase 50 consumes, and the public-facade/
  package-private-declaring-class split that answers the criterion's own "distinguishing it from any
  private/internal path" clause), SC3 PASS (both front-ends proven reading `isSuspend` on one real compile),
  SC4 PASS (both per-front-end classifier baselines rendered side by side as two honestly divergent, unfixed
  gaps -- `SuspendFunction1`/2-args vs `Function2`/3-args -- never claims the two front-ends agree). The
  `## Bookkeeping call` argued SUSPEND-01's tick in writing before Task 3 executed it: all three of
  SUSPEND-01's own named clauses proven TRUE; of the four things that would have blocked the tick, only
  "a red gate" was contested, and the reasoning for why an external-429 failure confined to an untouched
  module does not constitute that blocking condition is written out explicitly rather than assumed. Task 3
  (this commit, docs) executed exactly that decision by hand across all three planning files -- no
  `gsd-tools` state/roadmap/requirements-mutating subcommand anywhere, per this project's standing rule.
  REQUIREMENTS.md: SUSPEND-01 ticked `[x]`/Validated (`[x]` count 0 -> 1, `[ ]` count 8 -> 7, Traceability
  row Pending -> Validated, Coverage recounted); SUSPEND-02..08 untouched. ROADMAP.md: Phase 49 ticked in
  the v1.7 checklist with all four measured SC verdicts, `**Plans**: TBD` replaced with the real 3-plan list
  each carrying a measured-outcome clause, Progress row `0/3 In Progress` -> `3/3 Complete 2026-09-23`
  (byte-width-checked against rows 47/48, all three 113 chars), and the stale `not yet started`/`none
  executed yet` clause in the Execution-order paragraph corrected to name Phase 49 closed and Phase 50 next.
  Phases 50-55 rows and their own `**Plans**: TBD` lines left untouched. This closes the PHASE, not the
  milestone: v1.7 still has six unstarted phases (50-55); no milestone-completion tooling was run anywhere
  in this plan. NEXT STEP: `/gsd:plan-phase 50` (kettle-runtime, SUSPEND-06/07 -- consumes this phase's own
  SC2 sentinel-accessor finding directly).

  Previously: 2026-09-23 — Planned Phase 49 (Ground-Truth Spike & Suspend Detection, SUSPEND-01) via
  `/gsd:plan-phase 49`. Read 49-CONTEXT.md (pure spike/infra phase, everything at Claude's discretion),
  49-RESEARCH.md and 49-VALIDATION.md, then verified every load-bearing claim against the real source and
  the real pinned jars rather than trusting the research: the three edit sites and their exact line anchors
  (`KotlinDecls.kt:175`, `IrModuleExtractor.kt:405`, `MetadataMemberExtractor.kt:12/118`), that
  `KModuleNormalizer.normalizeFunction` needs NO change (it uses `copy()`) while `functionFields` at line
  239 DOES need one — a place 49-RESEARCH.md's own Open Question 1 never reached — and that no
  `KFunctionDecl(` call site in the repo passes arguments positionally past the third parameter. Also
  re-measured, for real, the two facts the plans bake in: `javap` on the pinned
  `kotlin-stdlib-2.4.0.jar` shows `IntrinsicsKt` declaring only a private constructor and INHERITING
  `getCOROUTINE_SUSPENDED()Ljava/lang/Object;` from the package-private `IntrinsicsKt__IntrinsicsKt` —
  refuting 49-RESEARCH.md's predicted delegated forwarder — and a real compiled Java caller plus
  `MethodHandles.publicLookup().findStatic(...)` both resolving it through the public facade while plain
  core reflection throws `IllegalAccessException` without `setAccessible(true)`. That asymmetry is the
  single most load-bearing fact Phase 50 inherits, so it is written into 49-01's task text verbatim rather
  than left for the executor to trip over. Three plans written and committed: 49-01 (wave 1, SC1/SC2,
  ASM-based ground truth + `49-VERDICT.md`), 49-02 (wave 1, SC3/SC4, the `isSuspend` wiring + the
  differential test) and 49-03 (wave 2, CLOSING, both-legs blanket gate + gate evidence + the SUSPEND-01
  bookkeeping call). 49-01 and 49-02 share no files, hence the same wave, each carrying the standing note
  that genuine concurrency needs separate worktrees and `GRADLE_USER_HOME`. Only 49-03 may touch
  REQUIREMENTS/ROADMAP/STATE, and its guards are attribution-filtered (`git log --grep` over the phase's
  own commits, a second `$BK` anchor so the planning commit's own ROADMAP edit cannot false-fail the
  no-premature-bookkeeping check, `|| true` on every `grep -c`, and no wildcarded git pathspecs) per the
  lessons Phases 46/47/48 paid for. SC4 is written as an explicitly two-sided, measured criterion: the IR
  front-end sees `kotlin.coroutines.SuspendFunction1` and the metadata front-end sees `kotlin/Function2`
  for the same `suspend (Int) -> String` parameter, both unrefused and both wrong in different ways, and
  49-03 is explicitly forbidden from rendering an SC4 verdict that claims they behave identically.
  ROADMAP.md hand-edited (Phase 49's `**Plans**: TBD` replaced with the real 3-plan/2-wave list, Progress
  row `0/TBD | Not started` -> `0/3 | In Progress` with column widths byte-checked against rows 47/48, and
  the stale `not yet started` clause in the Execution-order paragraph corrected) and STATE.md hand-edited
  here — never via a `gsd-tools` state/roadmap-mutating subcommand, per this project's standing rule.
  NEXT STEP: `/gsd:execute-phase 49`.

  Previously: 2026-09-22 — Executed plan 47-03 (CLOSING, autonomous, 3 tasks) top to bottom, closing
  Phase 47 and moving SPEED-04 from Pending to Validated. Task 1 (`52912d2e`, test) proved the frozen
  boundary from git rather than asserting it, with every number attribution-filtered to Phase 47's OWN
  commits (`git log --grep`) so that Phase 48's two concurrent commits in `7f19de51..HEAD` (`bb33170e`,
  `d6ae7b49`) are disclosed under `## Foreign commits` (`SCOPE-FOREIGN-COMMITS: 2`) instead of being
  misattributed — which matters, because an unfiltered guard would have failed this phase over Phase 48's
  legitimate `.planning/ROADMAP.md` edit. The computed result:
  `SCOPE-NON-PLANNING-FILES-CHANGED: 0` (all 19 paths this phase touched are under `.planning/`),
  `SCOPE-BUILD-FILES-CHANGED: 0`, `SCOPE-GRADLE-PLUGIN-DIFF-LINES: 0`, `SCOPE-BOUNDARY-VIOLATIONS: 0`. SC4's
  second half was proved on the TEXT, not the number: `grep -n` really returned `SC4-LINE-NUMBER: 301` and
  `sed -n 301p` returned `systemProperty("junit.jupiter.execution.parallel.enabled", "false")`
  byte-identical, so a line shift caused by someone else's edit could not have scored as a Phase 47
  violation. The same task ran the default-toolchain green gate with `JAVA_HOME` explicitly unset — the
  auto-detected x86_64 JDK 21.0.10, i.e. the SLOWER of the two legs — reaching `BUILD SUCCESSFUL in 5s` and
  45 classes / 481 tests / 0 failures / 0 errors read from the JUnit XML, `GATE-CONFIG-CACHE-USED: no`.
  Task 2 (`3baf9ce2`, docs) wrote `47-GATE-EVIDENCE.md`: SC1 `## Verdict: PASS` (the second measurement is
  real, valid and materially different from 45-02's in four named ways — native-arch test JVM with the
  launcher captured per run, per-task `--rerun` rather than `--rerun-tasks`, `--no-parallel` in both legs,
  and N=9 order-balanced with a sequential-validity invariant Phase 45 did not have), SC2
  `## Verdict: PASS` (`NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143` on a valid baseline —
  `SEQ-SUITESUM-OVER-SPAN-MAX: 0.993`, `PAR-SUITESUM-OVER-SPAN-MAX: 7.956`,
  `COUNTS-IDENTICAL-ACROSS-RUNS: yes`, `ZERO-SAMPLE-OVERLAP: yes` — with `REPEAT-GREEN-RUNS: 5` and
  `REPEAT-NEW-FLAKES: 0` at Phase 45's own flake bar, the lever named and its implementation honestly
  described as the deliberate zero-diff one), SC3 `## Verdict: N/A` (its "if no genuine reduction is
  achievable" precondition did not occur — the ceiling numbers are published there anyway, because the
  "measured, not forced" discipline cuts both ways and a 0.2 s win must be published as 0.2 s), and SC4
  `## Verdict: PASS`. Five alternatives are rejected on the record with their measured numbers —
  `strategy=fixed` across the 2/3/4/5/6/8/16 sweep, `maxParallelForks`, `forkEvery` (13x worse; used here
  only as an instrument to price a fork at `CEILING-PER-FORK-SECONDS: 0.477`), `--max-workers`/Gradle
  project parallelism, and `gradle/gradle-daemon-jvm.properties`, which is viable but changes the daemon JVM
  for every developer and every CI run, can trigger a CI JDK download, and buys CI nothing since CI already
  runs native `temurin` 21 — and that file was NOT created. Task 3 (this commit, docs) made the bookkeeping
  call by hand in all three planning files, with no `gsd-tools` state/roadmap/requirements-mutating
  subcommand anywhere. The call: SPEED-04 ticked `[x]`/Validated, `[x]` count 9 -> 10, traceability row
  Pending -> Validated, Coverage recounted 10/11 Validated + 1/11 Pending. The tick was earned, not forced —
  the one-way gate (ratio > 1.00 on a valid baseline, 5/5 green, 0 new flakes, SC4 intact, SC1 and SC2 both
  PASS) is met on this phase's own executed measurements, and every one of those numbers is re-read from the
  committed evidence by the plan's own verification. It is also not over-claimed: the Validated note itself
  carries the 0.198-second absolute saving, the `os.arch` it was measured on, the 66% fixed-cost fraction,
  and the `P45-COMPARABLE-SPEEDUP-RATIO: 0.964` result showing the win is absorbed under this repo's default
  `org.gradle.parallel=true`, where `GRADLE-OVERLAP-START-SPREAD-MS: 52` shows the two parallelism layers
  competing for the same 10 cores rather than stacking. SPEED-05 was not touched in any file — neither its
  requirement bullet nor its traceability row — and Phase 48 owns it. ROADMAP's two stale `Phases 42-46`
  strings were fixed to `42-48`, the Phase 47 checklist entry added, all three `47-0N-PLAN.md` entries
  ticked with measured-outcome clauses, the Progress row updated to `3/3` / `Complete` / `2026-09-22` with
  its column alignment preserved, and the Rule-1 staleness sweep rewrote the v1.6 closing paragraph (which
  still claimed FIVE phases closed and listed SPEED-04 as open) plus the Execution-order line and Phase 42's
  `Depends on` range. One deviation, disclosed rather than silently absorbed: 47-03's own scope-glob
  commands (`grep -E '\.gradle\.kts$'` and `git grep -l ... "false"`) return 4 rather than 0 and 1, because
  this phase's OWN committed harness init scripts are named `*.init.gradle.kts` and three of them set the
  parallel property to `"false"` to produce the sequential leg. They are measurement instruments under
  `.planning/`, not repo build files, so both counts were computed with a `.planning/` exclusion and both
  the raw and repo-scoped values are published in `evidence/47-03-scope-and-gate.txt`; no verdict or gate
  depends on the difference. Zero `kettle-*/src/main` files changed; zero repo files of any kind changed.
  Previously: 2026-09-22 — Executed plan 46-03 (CLOSING, autonomous, 3 tasks) top to bottom, closing
  Phase 46 and with it the last phase of v1.6. Task 1 (`6fa5d4b8`, test) proved ROADMAP SC2's scope claim
  from git rather than asserting it, and ran the phase's own gate on both Scala legs. The scope proof against
  the code-scope base `82b72a2b`: `ScalaOracle.kt` is BYTE-unchanged (`git diff ... | wc -l` = 0, i.e. no
  diff at all), zero `kettle-*/src/main` files changed anywhere in the repository, exactly two `src/test`
  files changed (both new, both in the new `dev.kettle.testkit.spike` package), exactly one build file
  (`kettle-testkit/build.gradle.kts`, eleven added lines inside `tasks.test`, zero deleted, all three added
  `systemProperty` values defaulting to the status quo), `grep -rl ContextReuseOracle` returning exactly the
  two spike files, and zero boundary violations. All SEVEN other `@TestInstance(PER_CLASS)` classes in the
  tree were named by path (five in `kettle-compiler-plugin`, plus `Http4kConsumerProofTest` and
  `TargetNameSpikeTest`) and shown absent from the phase diff — and since `ScalaOracle` is where every one of
  them actually gets its dotc `Context`, SC2's clause is satisfied by byte-identity rather than by
  inspection. One real, disclosed finding along the way: the plan's own git pathspecs
  `'kettle-*/src/main'` / `'kettle-*/src/test'` return EMPTY on git 2.47.0 even when files in those trees
  changed, because a wildcard-bearing pathspec is matched against the whole path with `*` not crossing `/`
  and is not treated as a directory prefix. That is a FALSE NEGATIVE for the `src/test` count and an
  UNFALSIFIABLE zero for the `src/main` claim, so both numbers were recomputed with `'kettle-*/src/main/*'`
  and `'kettle-*/src/test/*'` (cross-checked against `:(glob)...**` and the literal
  `kettle-testkit/src/test` forms, all three agreeing); the conclusion is unchanged but now rests on a
  command that could have failed. The same correction applies retroactively to `46-01-SUMMARY.md`'s own scope
  check. The gate itself (`:kettle-testkit:test :kettle-tasty-emitter:test :kettle-metadata-frontend:test
  --rerun-tasks`, plain Gradle, no `--configuration-cache`) was PASS on both legs and cell-for-cell
  identical: 124 test classes / 838 tests / 0 failures / 0 errors per leg, `BUILD SUCCESSFUL` in 3m 35s
  (latest 3.9.0) and 3m 14s (LTS 3.3.8), `63 actionable tasks: 63 executed` each with `grep -c FROM-CACHE`
  returning 0 — so no `--rerun` fallback was needed despite `org.gradle.caching=true`. The single skip per
  leg was attributed by name to this phase's own `@EnabledIfSystemProperty`-gated benchmark testcase, not
  left as an unexplained number. The three-module (rather than full `scripts/blanket-gate.sh`) gate was
  justified in the transcript on REACH — the build-file change reconfigures `:kettle-testkit:test` ONLY and
  the two new files are `internal` to `kettle-testkit`'s own test source set which no other module compiles
  against — with the explicitly FALSE claim that `:kettle-tasty-emitter`/`:kettle-metadata-frontend` are the
  only consumers of `:kettle-testkit` refused in writing (`:kettle-compiler-plugin`, `:kettle-gradle-plugin`
  and `:kettle-consumer` consume it too). The known `kettle.*Evidence.dir` hazard DID trigger this time, as
  expected for a full-module `:kettle-testkit:test` run: four untracked directories regenerated under
  `.planning/phases/{38,39,40,40.1}-*`. Verified with `diff -rq` against their archived counterparts under
  `.planning/milestones/v1.5-phases/` BEFORE removal — the regenerated trees held only `evidence/*.txt`
  files (30 of them, every PLAN/SUMMARY/GATE-EVIDENCE reported `Only in .planning/milestones/...`), and
  `find ... ! -path '*/evidence/*.txt'` returned nothing — then removed with `rm -rf` on exactly those four
  paths; `git clean` was NOT used. Task 2 (`78dbd23c`, docs) wrote both closing documents. `46-VERDICT.md` is
  a standalone document a future reader can open on its own: it records `## Verdict: NO-GO`, derived rather
  than chosen — its first move is to read `TIMING-CANARY-GREEN-UNDER-REUSE: no` from the committed timing
  evidence and note that a GO is therefore structurally unavailable, since SPEED-06's own wording gates on a
  canary proving no leakage BEFORE being trusted. Between the two remaining options it argues NO-GO over
  GO-with-caveats on the evidence: GO-with-caveats would have required naming a concrete, real test class in
  this repo satisfying the whole safe-reuse envelope (every compile in a globally unique package AND no
  compile resolving from `extraClasspath` anything the same class compiled from source), and Kettle's oracle
  usage is DEFINED by the pattern the second exclusion forbids — while hunting for such a class is the
  rollout the ROADMAP goal explicitly prohibits. Eight grounds, ordered by weight, each citing either this
  phase's own measurement or a dotc source location: Canary 2 invalidates the oracle rather than trading
  performance (it is `RealCompilerRoundTripTest`'s exact shape, and in this repo the stale and real shapes
  normally MATCH, so such a test would keep passing while no longer testing the round trip at all);
  `ContextState.reset()` (`Contexts.scala:1121-1132`) omits `definitions` and every package class's `decls`,
  and the persistence is deliberate (`Mode.Interactive` preserving `_platform`, the REPL's
  `importPreviousRun`); advancing runIds does not help, measured with a shared `Compiler` at runIds 2/3/4;
  dotc's own vulpix harness uses a fresh `Driver`/`ContextBase` per compilation; reuse is not even
  output-transparent, since `ContextBase.settings` is a `val` and every reused compile after the first
  re-sets `-d`/`-classpath` and warns, which breaks `RealCompilerRoundTripTest.kt:56,64`'s `-Werror`
  assertions independently of any leak; the two legs word that warning DIFFERENTLY (3.9.0 `Option -d was
  updated`, 3.3.8 `Flag -d set repeatedly` plus a `-color` warning 3.9.0 never emits), so an output-asserting
  test would answer differently per leg AND per strategy; this repo was already burned by shared dotc state
  one phase ago (Phase 45's `DerivedTastyLoadSweep` flake, fixed by making dotc state SHORTER-lived); and,
  correctly scoped, the prize is ~2.9-5.0 s per class, 1.6-3.2 % of the two-module invocation and
  0.09-0.15 % of the 54-minute both-legs gate. The verdict is careful to record what it does NOT claim: the
  timings are one machine's and the per-order ratios span 3.08x-11.42x; the mechanism was never run under
  JUnit parallel execution, so the `ContextBase` thread-affinity assert is latent and untested rather than
  cleared; and no `MutableScope.unlink` purge was attempted, so nothing here says it would fail.
  `46-GATE-EVIDENCE.md` renders one measured verdict per ROADMAP criterion, each opening with the criterion
  quoted word-for-word on one `> ` line: SC1 PASS, SC2 PASS, SC3 PARTIAL, SC4 PASS. SC3's two clauses are
  addressed SEPARATELY and the weaker one sets the verdict — the measurement clause is fully met (six-point
  methodology, each point stated with how the run satisfied it, independently reproduced at 4.93 vs the
  recorded 5.06) while the viability clause is not, and the document says plainly that the unmet clause is
  the gate working as designed rather than a phase failure. Four new findings were named rather than absorbed
  into other prose: the LTS/latest warning-text-and-count divergence; the measured ratio running higher and
  noisier than the research's own 3.1-4.6x prior; Gradle's build cache being able to serve an evidence run
  (worse, invisibly, because the benchmark report is not a declared task output) — a general hazard for any
  future evidence-producing plan in this repo, not a Phase 46 quirk; and the git pathspec false negative
  above. Task 3 (this update) made the SPEED-06 bookkeeping call: TICKED `[x]`/Validated. The reasoning is
  the one worth flagging, because SPEED-06 is unlike its four siblings. SPEED-01..05 each name an OUTCOME the
  mechanism must achieve, which is why Phase 45 correctly left SPEED-04/05 Pending. SPEED-06 names none: read
  literally it asks that reuse BE SPIKED for `ScalaOracle`, BE SCOPED to a single `@TestInstance(PER_CLASS)`
  test class, and BE GATED by a canary proving no leakage BEFORE being trusted. All three clauses are
  satisfied by committed measurement, and the third is satisfied most completely by a NO-GO — a requirement
  that asks for a gate is satisfied by a gate that fires. SC3's PARTIAL is deliberately not treated as
  gating, since its unmet half is the viability precondition, and reading it the other way would mean a
  requirement mandating a canary could only be satisfied by a canary that stays green, making the gate
  decorative and the honest answer unrecordable. The four things that WOULD have blocked the tick were
  checked explicitly and none held: a missing red/green pair, a missing wall-clock measurement, a failing
  scope proof, or an unwritten verdict. `[x]` count 8 -> 9, exactly the one requirement intentionally ticked;
  SPEED-04/05 confirmed untouched, both still `Pending` in the Traceability table; Coverage recounted to
  `Validated: 9/11` / `Pending: 2/11` and cross-checked against the real `- [x] **` count by script.
  ROADMAP.md hand-edited (v1.6 checklist line to `[x]` with the measured SC verdicts and the NO-GO named,
  all three 46-0N plan entries ticked with real measured-outcome clauses, Progress row `0/3 | Planned | -`
  -> `3/3 | Complete | 2026-09-22` with column widths byte-checked against rows 44/45, and a Rule-1
  staleness rewrite of the v1.6 closing paragraph, which still said `Only Phase 46 remains` and pointed at
  `/gsd:execute-phase 46` — now recording all five phases closed, 18/18 plans, 9/11 requirements Validated,
  and stating explicitly that the milestone is NOT marked shipped here) and STATE.md hand-edited here —
  never via a `gsd-tools` state/roadmap/requirements-mutating subcommand, per this project's standing rule.
  NEXT STEP: the v1.6 milestone-close lifecycle (audit -> complete -> cleanup). SPEED-04 and SPEED-05 are
  the milestone's two open requirements and are expected to stay open through that close.

  2026-09-22 — Executed plan 45-04 (CLOSING, autonomous, 3 tasks) top to bottom, closing
  Phase 45, resuming a prior session that a rate limit cut off just as it began monitoring its first gate
  run. That run had completed for real in the background and its result was the phase's most important
  finding, so it was harvested rather than discarded. Task 1 ran the project's real gate at full scale
  TWICE. Attempt 1 (`KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --configuration-cache"`, HEAD 69eaec73) reached
  `OVERALL: FAIL` with ZERO test XML produced on either leg: both legs died at configuration-cache STORE
  time, which happens at the end of the configuration phase, before any task runs. Gradle's own attribution
  named `field $kettleConsumerToolFiles of Build_gradle$7$5 bean found in field jvmArgumentProviders of ...
  task :kettle-gradle-plugin:test`, failing on `Could not find dev.kettle:kettle-consumer:0.1.0-SNAPSHOT`.
  Root cause isolated rather than guessed: `kettleConsumerTool` resolves that artifact BY MAVEN COORDINATE
  from the build-local `build/kettle-test-repo`, which `:kettle-consumer:publishAllPublicationsTo
  KettleTestRepoRepository` fills at EXECUTION time — deliberately a coordinate, not a project dependency,
  because SbtToolClasspathIsolationProbeTest uses it as ground truth (FC-1.2). Reproduced deterministically
  in 3 SECONDS in a fresh worktree, and the contrast that explains why plan 45-03 could not have caught it
  was measured directly with the identical command: `./gradlew check --dry-run` is `BUILD SUCCESSFUL in 5s /
  Configuration cache entry stored.` on the MAIN checkout (whose build/kettle-test-repo already held jars
  published 2026-09-06 and later) and `BUILD FAILED` in a fresh worktree. Three candidate narrow fixes were
  then measured on the 3-second loop and ALL reproduced the failure: (A) `kettleConsumerTool.incoming.files`
  instead of `files(kettleConsumerTool)` → same failure against ResolutionBackedFileCollection; (B) a
  dedicated `class ConsumerToolClasspathArgumentProvider(@get:Classpath val classpath: FileCollection)`,
  Gradle's own documented configuration-cache-friendly argument-provider shape → same failure against that
  class's own field; (C) the decisive diagnostic — delete the jvmArgumentProviders entry entirely, leaving
  only `inputs.files(kettleConsumerTool)` → STILL fails, against DefaultLegacyConfiguration. The
  configuration is unserializable HOWEVER it is referenced from task state, so this is structural, not the
  lambda-capture class of problem 45-03 fixed, and a correct fix means changing how the sbt probe obtains
  its ground-truth classpath. The real regression this exposed was the load-bearing judgment call of this
  plan: Gradle's default problems mode is `fail`, so plan 45-03's persisted `org.gradle.configuration-cache
  =true` made `./gradlew check` — the project's own gate command, WITH NO FLAGS — fail in 3 seconds on every
  fresh clone, CI checkout and gate worktree. Commit `df94d7b6` reverted it to flag-only (a Rule-2
  deviation: correctness/safety, taken under this closing plan's own scope-widening allowance, and exactly
  the fallback plan 45-03 had anticipated for a residual-problem scenario), replacing the opt-in with a
  comment explaining the measurement; the net gradle.properties diff across the whole phase is therefore
  COMMENT-ONLY, no functional setting added or removed. Reverting costs nothing measurable, because SC4
  already showed the cache was never reused across consecutive check runs — the persisted opt-in was
  carrying total breakage risk for zero measured benefit. The structural blocker was written up in the
  phase's new `deferred-items.md` with three ranked follow-up options and the note that SC3's store-half and
  SC4's reuse-half blockers are the SAME publish/consume cycle seen from two ends. Attempt 2 then ran the
  gate for real on the fixed tree with default args and reached `OVERALL: PASS` — the FIRST ever produced by
  scripts/blanket-gate.sh (Phase 44 ran it three times at full scale and never got one): both legs
  `BUILD SUCCESSFUL`, `124 actionable tasks: 124 executed` each, 268 classes / 1800 tests / 0 failures /
  0 errors per leg matching the 41-05 baseline cell-for-cell per module (3 pre-existing version-gated
  ExtensionAmbiguityAcceptanceTest skips on lts, 0 on latest), 00:54:03 wall clock for both legs together.
  Both of Phase 44's classified non-Kettle failure modes were checked by name and NEITHER occurred (`grep -ci
  429` = 0 on both legs, against Phase 44's 68-118 per leg per attempt; ConsumerTransformCachingTest passed,
  4 tests, 515.517 s on latest). The gate also corroborated SC2's scope at full scale from the real XML:
  kettle-mapper's classes start in the SAME millisecond while kettle-gradle-plugin's run strictly
  end-to-start. Pre-flight confirmed 45-03's Fix A intact (`kettleKotlinGradlePluginStdlib=2.4.0`, not
  NOT-FOUND) and `kettle-gradle-plugin/build.gradle.kts:301`'s `"false"` line byte-unchanged across the
  whole phase. Evidence committed as `evidence/45-04-blanket-gate.txt` (`2f157902`) with both attempts in
  full. Task 2 (`01e881cd`) wrote `45-GATE-EVIDENCE.md`: SC1 PASS, SC2 PARTIAL, SC3 PARTIAL, SC4 FAIL, each
  quoting committed evidence verbatim with its source file named per quote; a git-computed `## Frozen
  boundary` (the plan's own suggested anchor over-reaches into Phase 43, so a phase-attributed union of the
  24 matching commits was used instead and both results reported: 14 non-.planning files, ZERO
  `kettle-*/src/main`, every one of 45-03's nine build-file edits mapped to a numbered entry in Gradle's own
  report); a `## New findings` section naming all three discoveries explicitly; and a `## Carried-forward
  risks` table giving each of Phase 44's two risks a status (both NOT OBSERVED, both explicitly NOT retired
  on one clean sample). Task 3 (this update) made the bookkeeping call: SPEED-03 ticked `[x]`/Validated
  (gated on SC1 PASS), SPEED-04 left `[ ]`/Pending (gated on SC2 PARTIAL — the measured 0.95 slowdown) and
  SPEED-05 left `[ ]`/Pending (gated on SC3 PARTIAL + SC4 FAIL, and it is no longer even "enabled"). `[x]`
  count 7 -> 8, exactly the one requirement intentionally ticked; SPEED-06 untouched. The SPEED-04 decision
  is the one worth flagging: its own literal wording is about mechanism and scope only and IS fully
  satisfied, which under Phase 44's SPEED-01/02 precedent would argue for a tick, but 45-04-PLAN.md states
  without qualification that SPEED-04 gates on SC2 and that a PARTIAL gate leaves the requirement Pending —
  that instruction was followed, and the tension written down in the gate document rather than resolved
  quietly. ROADMAP.md hand-edited (v1.6 checklist line, all four 45-0N plan entries with measured-outcome
  clauses, Progress row 0/4 In Progress -> 4/4 Complete 2026-09-22 with column alignment preserved, a
  Rule-1 staleness fix to the stale "No plans created yet" closing sentence, and a Phase 46 `**Depends on**`
  note recording all three build changes Phase 45 leaves behind) and STATE.md hand-edited here — never via a
  `gsd-tools` state/roadmap/requirements-mutating subcommand, per this project's standing rule. NEXT STEP:
  `/gsd:plan-phase 46` (dotc Context-Reuse Canary Spike), the last v1.6 phase.

  2026-09-18 — Planned Phase 45 (Test Execution Speedups: Flake Fix, JUnit5 Parallel,
  Configuration Cache) via `/gsd:plan-phase 45`, on the third attempt (the two prior attempts both died on
  HTTP 429 rate limits before committing anything; `git status --porcelain` and `git log` confirmed zero
  partial progress, so this attempt started from a clean slate). Read `45-CONTEXT.md` (pure infra phase,
  all decisions at Claude's discretion), `45-RESEARCH.md` (root cause confirmed: `DerivedTastyLoadSweep` is
  a Kotlin `object` whose `by lazy` `readerLoader`/`reader` are JVM-singletons, so dotc's own global
  compiler state accumulates across every test class in one Gradle worker JVM) and `45-VALIDATION.md` (the
  three real Gradle-invocation checks, no new test files needed), then verified every load-bearing claim
  against the real source rather than taking the research on faith: all five `DerivedTastyLoadSweep` call
  sites (2 in `TargetNameSpikeTest.kt`, 3 in `Http4kConsumerProofTest.kt`, no others in the repo), both
  consuming test classes carrying NO `@TestInstance`/`@ExtendWith` today (resolving 45-RESEARCH.md's own
  Open Question 1), the three safe modules' bare `tasks.test { useJUnitPlatform() }` blocks,
  `kettle-metadata-frontend`'s two additive `tasks.test` blocks, `kettle-gradle-plugin/build.gradle.kts:301`'s
  deliberate `"false"` exception, root `build.gradle.kts`'s `project.configurations`-inside-`doLast`
  violation (with its load-bearing project-lock comment), and the nine `rootProject.layout` dereferences
  inside `kettle-testkit/build.gradle.kts`'s `CommandLineArgumentProvider` lambda. Wrote four plans, each
  committed as it was finished so a rate limit could not erase the work: 45-01 (`ce8da579`, SPEED-03,
  wave 1 — `object` to per-test-class `AutoCloseable` class plus a real N=5 repeat-execution proof),
  45-02 (`80e162cf`, SPEED-04, wave 1 — a measured sequential baseline BEFORE any edit, class-level
  parallelism in exactly three `build.gradle.kts` files, then an AFTER measurement plus an N=5
  zero-new-flakes check), 45-03 (`d3df37ea`, SPEED-05, wave 2 — enumerate the REAL configuration-cache
  problems from Gradle's own report before fixing anything, fix them, then prove SC3 and SC4 as two
  separate claims), and 45-04 (`4384b786`, CLOSING, wave 3 — the full both-legs `scripts/blanket-gate.sh`
  run with `--configuration-cache`, `45-GATE-EVIDENCE.md` with a measured verdict per SC, then the
  SPEED-03/04/05 bookkeeping call). Waves reflect real file overlap, verified rather than assumed: 45-01
  touches only `kettle-testkit/src/test` sources and 45-02 only the three safe modules' build files (zero
  overlap, both wave 1, each carrying an explicit note that concurrent execution requires separate
  worktrees + `GRADLE_USER_HOME` since both drive Gradle against the same project); 45-03 is wave 2
  because its report-driven fixes may land in the same build files 45-02 edits and its real `check` runs
  should exercise the final configuration. Every task carries a real, automated `<verify>` command (Gradle
  invocations, `git diff --name-only` scope checks, and `node -e` consistency assertions that a verdict
  line cannot contradict its own machine-readable counts), per `45-VALIDATION.md`. Only 45-04 may tick
  SPEED-03/04/05 or touch REQUIREMENTS/ROADMAP/STATE, and its gate-evidence task is explicitly instructed
  to leave honest PARTIAL/Pending where a criterion is not genuinely, measurably satisfied (precedent:
  Phase 41's EXAMPLE-02 at 3/5, Phase 44's SC4). `ROADMAP.md` hand-edited (Phase 45's checklist line, its
  `**Plans**: TBD` replaced with the real 4-plan/3-wave list, and its Progress row `0/TBD | Not started` ->
  `0/4 | In Progress`; Phase 46's own `**Plans**: TBD` deliberately untouched) and `STATE.md` hand-edited
  here — never via a `gsd-tools` state/roadmap-mutating subcommand, per this project's standing rule.
  NEXT STEP: `/gsd:execute-phase 45`.

  2026-09-18 — Executed plan 43-04 (CLOSING, autonomous, 3 tasks) top to bottom, the fourth
  and final plan of Phase 43 (Feature Parity Tables, Grounded Audit), after plan 43-03's own Unsupported
  section landed. Task 1 (`770d6672`, docs) appended `### Audit notes` to the end of the `## Unsupported,
  deferred, and out-of-scope constructs` section: five caught grounding discrepancies written up verbatim per
  the plan's own text (D1 the conflated "context receivers / `Raise` DSL" out-of-scope line, corrected by
  splitting into three real rows already placed by 43-01/43-03; D2 the stale `"v1.5 candidate"` enum label on
  the enclosing-class-type-parameter-bound construct, corrected against `37-GATE-EVIDENCE.md`'s own SC1 PASS
  verdict; D3 the stale Build/Toolchain "Planned" rows, corrected against real shipped VERSCFG-01..04; D4 the
  coarse project-level "Deferred v2+" grouping of reified type parameters/compiler contracts/`@DslMarker`,
  corrected against each construct's own per-construct "Out of scope" verdict; D5 the unsigned-arithmetic
  Deferred-to-v2-vs-permanently-out-of-scope conflict between `.planning/PROJECT.md` and
  `.planning/FEATURE-PARITY.md`, resolved in favor of the more recent, twice-bolded, Phase-18-confirmed
  per-construct verdict) plus a "Deliberately not given their own construct rows" list (delivery mechanisms,
  consumer-path re-validation, the interop-pain-points restatement, build/toolchain configurability,
  test-suite breadth commitments); also repaired the four stale `.planning/phases/2[5678]-*` citation paths
  in the pre-existing Delivery-mechanisms table to their real archived `.planning/milestones/v1.3-phases/
  2[5678]-*` locations -- `git diff --numstat` confirmed exactly 4 deletions (the four stale path strings),
  46 insertions, zero other pre-existing lines touched. Task 2 (`e2176afa`, docs) ran the full grounding audit
  for real and committed two transcripts: `evidence/43-citation-check.txt` (106 distinct backticked `.md`/`.kt`
  citations across the whole finished file, exactly one `MISSING:` line -- the intentional
  `vX.Y-REQUIREMENTS.md` intro-prose pattern placeholder, confirmed via `grep -n` to sit outside every table)
  and `evidence/43-construct-crossref.txt` (a 195-entry SC3 cross-reference spanning all eight source lists
  the plan named -- `.planning/FEATURE-PARITY.md`'s Core Shapes/Real-World Validation/Build-Toolchain/
  Extended-Fidelity/Context-Parameters-and-Mirror-Support/Out-of-Scope/Consumer-Side-plus-CPARITY-06, and
  `.planning/PROJECT.md`'s Validated/Active/Deferred-to-v2/Out-of-Scope -- ending `TOTALS: 134 PRESENT, 61
  OMITTED, 0 UNACCOUNTED`, every OMITTED entry carrying its own one-line reason); wrote
  `43-GATE-EVIDENCE.md` with one `## SCn` section per ROADMAP criterion, each closed by a real `## Verdict:`
  line quoting real command output -- SC1 PASS (57 Supported rows across six subsections, 106 citations
  checked), SC2 PASS (38 Unsupported rows across two sub-buckets, both sub-buckets' bare-requirement-ID check
  returning `1`, the header row only), SC3 PASS (0 UNACCOUNTED across all eight sources), SC4 PASS (all five
  D1-D5 discrepancies named with real before/after quotes, D1/D2/D5 marked load-bearing, plus the four
  repaired stale citation paths), a commit-computed `## Frozen boundary` (`git diff --name-only` against the
  phase's own first commit's parent shows exactly one non-`.planning` file touched across the whole
  four-plan phase -- `docs/FEATURE_PARITY.md` -- zero `build.gradle.kts`/`gradle.properties`/`kettle-*/src`
  files anywhere), and a `## New findings` section stating plainly that nothing surfaced beyond what SC4
  already names. Task 3 (this update) made the DOCS-04/DOCS-05 bookkeeping call: both ticked `[x]`/Validated
  in `REQUIREMENTS.md` (Traceability rows flipped to Validated naming `43-GATE-EVIDENCE.md`, Coverage block
  updated 5/11 -> 7/11 Validated, `[x]` count confirmed to move by exactly 2 -- SPEED-03/04/05/06 untouched,
  still Pending) since SC1-SC3 all rendered `## Verdict: PASS` in the gate document (SC4 is narrative per the
  plan's own instruction and does not gate either tick on its own, though it too rendered PASS this plan).
  `ROADMAP.md`'s Phase 43 checklist entry, its 43-04-PLAN.md line item, and the Progress table row all
  flipped to complete (4/4, 2026-09-18) -- the Documentation track (Phases 42-43) is now fully closed, both
  DOCS-01..05 Validated. `STATE.md` hand-edited throughout (frontmatter `status`/`stopped_at`/`last_updated`,
  this `last_activity` entry, the `progress` block recalculated to `completed_phases: 3`/`completed_plans: 11`
  /`percent: 100` against the three known-plan-count v1.6 phases, and `## Current Position` below) --
  never via a `gsd-tools` state-mutating subcommand, per this project's own established convention (first
  flagged by 43-01's own executor: `gsd-tools roadmap update-plan-progress 43` previously corrupted the
  Progress table's Phase 43 row). See `.planning/phases/43-feature-parity-tables-grounded-audit/43-04-SUMMARY.md`
  and `43-GATE-EVIDENCE.md`. NEXT STEP: `/gsd:plan-phase 45` (Test Suite Speed track) -- the Documentation
  track has no further phases scheduled in this milestone.

  2026-09-18 — Executed plan 43-03 (autonomous, 2 tasks) top to bottom, the third plan of
  Phase 43 (Feature Parity Tables, Grounded Audit). Task 1 (`1996ba3d`, docs) inserted the new
  `## Unsupported, deferred, and out-of-scope constructs` section with `### Out-of-scope (permanent)`
  (13 rows: coroutines/`suspend`, reified type parameters, compiler contracts, `@DslMarker`, Kotlin
  Multiplatform, full Java-interop annotations, higher-kinded-type emulation, byte-for-bit `lazy val`
  reconstruction, unnamed context receivers, unsigned-arithmetic semantics, a consumer-side `@Metadata`-
  reading compiler plugin, a scala-cli-native in-process integration, Scala 2 to TASTY generation). Task 2
  (`a77714ff`, docs) appended `### Deferred (v2)` (25 rows: multi-interface-bound erasure divergence,
  class/method-level F-bounded type parameters, five value-class deep-cut positions, abstract/interface
  default-argument values, arbitrary-subset default-argument omission, `PermittedSubclasses` consumption,
  nested plain-class accessor naming, generic-outer inner classes, applied class-path mixin parents,
  function-literal-with-receiver DSL ergonomics, reflective callable/property references, the `Raise` DSL
  surface, and six not-yet-owned/explicitly-requested v2 candidates including SUSPEND-01/PATHOF-01/
  JSONCOMPLETION-01). Both tasks wrote the plan's own exact verbatim content in the 2-column format
  (Construct/Reason, citation folded in). This executor split the plan's single combined `<action>` content
  into two separate edits/commits (reverting a first single-pass insertion via `git checkout --` before
  re-applying) to preserve one commit per task -- no content difference resulted. All five plan-locked
  bucket-assignment conflicts resolved exactly per 43-03-PLAN.md decisions 4 and 6: reified type parameters/
  compiler contracts/`@DslMarker` landed Out-of-scope (evidence-backed per-construct verdict overriding
  PROJECT.md's coarser "Deferred v2+" framing); callable references split (function-value half already
  Supported from 43-01/43-02, reflective half Deferred); unsigned-arithmetic semantics landed Out-of-scope
  citing `.planning/FEATURE-PARITY.md` only, deliberately excluding PROJECT.md's contradictory
  Deferred-to-v2 bullet (discrepancy D5, for 43-04 to write up). The internal tracker's stale, conflated
  "Context receivers / `Raise` DSL (v1 only) ... not permanently excluded" row was deliberately NOT copied --
  split correctly across three real statuses (named context parameters Supported, unnamed context receivers
  Out-of-scope, `Raise` DSL Deferred). All evidence file paths (`UnsupportedFeature.kt`, four acceptance test
  sources, `34.1-GATE-EVIDENCE.md`, `26-SPIKE-VERDICT.md`, `.planning/PROJECT.md`, `.planning/FEATURE-PARITY.md`,
  `.planning/REQUIREMENTS.md`) confirmed present on disk both before insertion and via CITECHECK after each
  task (zero new MISSING lines beyond the five pre-existing ones). `git diff --numstat` confirmed 23 + 30
  insertions / 0 deletions across both task commits -- zero pre-existing lines of the file changed. Same
  known-benign `grep -c "| Evidence |"` false-positive (returns 1, traces to the pre-existing, out-of-scope
  `## Delivery mechanisms — status table` header at line 15, confirmed via `git diff` on both commits to lie
  outside this plan's own edits) recurred as flagged in this plan's own prompt -- not a new defect. DOCS-05
  deliberately left `[ ]` in REQUIREMENTS.md and only this plan's own `43-03-PLAN.md` line item ticked in
  ROADMAP.md (not any phase-level checkbox) -- plan 43-04 (CLOSING) owns all phase bookkeeping. See
  `.planning/phases/43-feature-parity-tables-grounded-audit/43-03-SUMMARY.md`. NEXT STEP: plan 43-04
  (CLOSING: audit-notes subsection with caught discrepancies, stale-evidence-path repair, `43-GATE-EVIDENCE.md`,
  DOCS-04/05 bookkeeping call).

  2026-09-18 — Executed plan 43-02 (autonomous, 2 tasks) top to bottom, the second plan of
  Phase 43 (Feature Parity Tables, Grounded Audit). Task 1 (`1029e289`, docs) appended
  `### Consumer-side derivation` (4 rows) to `docs/FEATURE_PARITY.md`'s `## Supported Kotlin constructs`
  section -- capabilities reachable only from a plain, already-published jar with no compiler plugin
  (derivation mechanism, metadata-version-skew tolerance, real zero-Kettle-in-build Arrow, Gradle
  artifact-transform substitution) -- plus an explicit non-duplication note for the ten constructs
  `CPARITY-06` re-validates on the consumer path. Task 2 (`9799c524`, docs) appended
  `### Engine fidelity and interop fixes` (15 rows) covering every v1.4/v1.5 gate-evidenced fix (corrupted
  classfile, `data object`, `ByteArray`/abstract-flag fidelity, multi-file class facades, applied-type tag
  confusion, per-unit derivation robustness, http4k Lens owner, the enclosing-class-type-parameter-bound
  construct, bounded method type-parameter forwarders, companion surface backing, default-parameter bridge,
  generic-array vararg, query facade supertype, Scala 3 LTS/latest matrix legs), plus the explicit
  "On raw JVM-interop pain" cross-reference note stating the internal tracker's interop-pain-points framing
  is a re-grouping, not missing content. Both tasks wrote the plan's own exact verbatim content in the
  2-column format (Construct/Mechanism-or-Reason, citation folded in as a trailing parenthetical) locked by
  43-CONTEXT.md's mid-execution decision -- no reformat-after-the-fact needed this time, unlike 43-01. All
  evidence file paths (4 v1.2 GATE-EVIDENCE.md files, 9 v1.4/v1.5 GATE-EVIDENCE.md files including the
  fractional 34.1/40.1 phase numbers, every referenced test source file) confirmed present on disk both
  before insertion and via CITECHECK after each task (zero new MISSING lines beyond the five pre-existing
  ones). `git diff --numstat` confirmed 41 insertions / 0 deletions across both task commits -- zero
  pre-existing lines of the file changed. Resolved 43-RESEARCH.md open question 3: the
  enclosing-class-type-parameter-bound construct was placed in the SUPPORTED table, not Deferred, citing
  `37-GATE-EVIDENCE.md`'s own `## SC1 -- the enclosing-class-type-parameter-bound construct is ACTUALLY
  SUPPORTED end-to-end` heading and its immediately-following `## Verdict: PASS` -- flagged for plan 43-04 to
  cite as a caught discrepancy against the stale `"v1.5 candidate"` label still on the retained-but-unused
  `UnsupportedFeature.kt` enum entry. One verification-command note (not a content deviation, matching
  43-01's own precedent): Task 2's acceptance criteria's `grep -c "| Evidence |"` check expected `0` but
  found `1`, tracing to the pre-existing, out-of-scope `## Delivery mechanisms — status table` header
  (line 15, confirmed via `git diff` to predate and lie outside both this plan's and 43-01's own edits) --
  no table this plan added carries a separate Evidence column. No recurrence of 43-01's flagged external
  auto-format-on-save hazard (`git status --short` clean throughout). DOCS-04 deliberately left `[ ]` in
  REQUIREMENTS.md and only this plan's own `43-02-PLAN.md` line item ticked in ROADMAP.md (not any
  phase-level checkbox) -- plan 43-04 (CLOSING) owns all phase bookkeeping. See
  `.planning/phases/43-feature-parity-tables-grounded-audit/43-02-SUMMARY.md`. NEXT STEP: plan 43-03
  (Unsupported/Deferred tables, 38 rows).

  2026-09-18 — Executed plan 43-01 (autonomous, 2 tasks) top to bottom, the first plan of
  Phase 43 (Feature Parity Tables, Grounded Audit). Task 1 (`7985992a`, docs) inserted the new
  `## Supported Kotlin constructs` section into `docs/FEATURE_PARITY.md` immediately before
  `## Deferred (explicit, with reasons)`, with `### Core shapes` (10 rows) and
  `### Real-world validation (Arrow)` (6 rows) mirroring every construct in the internal
  `.planning/FEATURE-PARITY.md` tracker's own `## Core Shapes`/`## Real-World Validation` tables. Task 2
  (`42aaf49e`, docs) appended `### Extended fidelity` (17 rows) and
  `### Context parameters and Mirror support` (5 rows), deliberately excluding not-yet-shipped constructs
  (reified generics, coroutines/`suspend`, contracts, `@DslMarker`, Scala 2->TASTY, BOUNDS-01/02) reserved
  for plan 43-03's Unsupported/Deferred tables. Both tasks wrote the plan's own exact verbatim content
  (locked planning decisions: three-column Construct/Mechanism/Evidence, no version column, backticked
  real-file-path Evidence citations only); all 34 distinct evidence file paths across both tasks confirmed
  present on disk both before insertion and via the phase's own CITECHECK grep pipeline after each task
  (zero new MISSING lines beyond the five pre-existing, phase-start-documented ones). `git diff --numstat`
  confirmed 65 insertions / 0 deletions across both task commits -- zero pre-existing lines of the file
  changed. One process note (not a content deviation): after both task commits landed cleanly, an external
  process (IDE/editor auto-format-on-save, not this executor's own action) reformatted the entire
  working-tree copy of `docs/FEATURE_PARITY.md` -- including pre-existing lines outside this plan's own
  scope -- leaving it uncommitted; reverted via `git checkout -- docs/FEATURE_PARITY.md` to restore the
  verified, plan-compliant committed state before proceeding, and flagged in `43-01-SUMMARY.md` for later
  43-0x plans touching the same file. A second hazard encountered: `gsd-tools roadmap update-plan-progress
  43` corrupted the Progress table's Phase 43 row (dropped the milestone column, misaligned cells) --
  reverted and the row hand-edited instead (1/4, In Progress), consistent with this project's own
  documented history of `gsd-tools` state/roadmap-mutating commands corrupting hand-formatted files. A third
  finding, discovered only after this plan's own metadata commit had already landed: a real user commit
  (`f80324cf`, "lock two-column table format decision (user, mid-execution)") appeared in `43-CONTEXT.md`
  mid-execution, superseding the plan's own locked 3-column format with a 2-column layout (citation folded
  into the Mechanism cell as a trailing parenthetical) and explicitly naming this plan's already-committed
  rows as needing reformatting. Reformatted all 38 rows to match (`82dc3b83`) -- content/citations unchanged,
  CITECHECK still clean, row counts unchanged (10/6/17/5). Flagged for 43-02/43-03/43-04 to write their own
  row templates in the 2-column format from the start.
  DOCS-04 deliberately left `[ ]` in REQUIREMENTS.md and no phase-level ROADMAP checkbox flipped (only the
  43-01-PLAN.md line item ticked, matching the established per-plan-not-per-phase pattern from Phases 42/44)
  -- plan 43-04 (CLOSING) owns all phase bookkeeping. See
  `.planning/phases/43-feature-parity-tables-grounded-audit/43-01-SUMMARY.md`. NEXT STEP: plan 43-02
  (Consumer-side derivation and Engine fidelity/interop fixes, 19 rows) -- MUST be written/executed in the
  2-column format per `43-CONTEXT.md`'s mid-execution decision.

  2026-09-17 — Executed plan 44-03 (CLOSING, autonomous, 3 tasks) top to bottom, after plan
  44-02's own smoke-tested `scripts/blanket-gate.sh` landed. Task 1 (`02e62814`, feat) ran the real
  mechanism at full scale THREE times (`KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh`, real
  `check --rerun-tasks` on both Scala legs concurrently, real defaults throughout) -- none reached
  `OVERALL: PASS`, but every failure across all three attempts, on both legs, traced to one of exactly two
  classified, non-regression causes: the already-tracked `TargetNameSpikeTest`/`DerivedTastyLoadSweep`
  flake, or a newly-discovered concurrency-specific contention effect. Attempt 1 (63m28s/wall-clock
  01:03:41) hit the tracked flake plus a `ConsumerTransformCachingTest` JUnit-teardown race (a nested
  `GradleRunner` daemon's own `@TempDir` cleanup racing its own file-lock release under two-legs-concurrent
  system load) -- diagnostically confirmed as contention-specific via a standalone re-run of the same test
  class in the same preserved worktree with no concurrent second leg, which passed cleanly. Attempts 2 and 3
  (26m32s and 17m31s) both independently hit the SAME newly-discovered root cause instead: kettle-gradle-
  plugin's sbt/mill/scala-cli fixture-probe cluster (~20 tests, each spinning up its own always-cold nested
  build) tripped real `HTTP 429 Too Many Requests` rate-limiting from `repo.maven.apache.org`/
  `plugins.gradle.org` when both legs' clusters requested concurrently -- confirmed by direct grep (68-118
  occurrences of `429` per leg per attempt), never a Kettle-derived failure. Per the FIX ATTEMPT LIMIT
  convention, no fourth attempt was run once the SAME root cause reproduced twice. SC2 (concurrency) and SC3
  (per-leg isolation, zero collision, main checkout byte-unchanged across all three attempts including two
  with real failures) were measured `PASS`; SC4 (wall-clock) was measured `PARTIAL` using attempt 1's own
  `wall-clock-both-legs=` figure (3821s -- Gradle's own `124 actionable tasks: 124 executed` on that leg
  confirms the FULL task graph ran, matching 41-05's own clean-run task count, so the number is a faithful
  approximation despite not being green): 1.94x vs. the 7393s full-ritual BEFORE, 1.45x vs. the 5522s
  redundancy-adjusted BEFORE. Task 2 (`cde38ff2`, docs) wrote `44-GATE-EVIDENCE.md`: SC1-3 `## Verdict:
  PASS` (SC1 unaffected by the run's own outcome, already measured in plan 44-01), SC4 `## Verdict:
  PARTIAL` (explicit, not silently PASS), a git-computed `## Frozen boundary` (exactly one non-`.planning`
  production file across the whole phase -- `scripts/blanket-gate.sh` -- plus one `.gitignore` line, zero
  `build.gradle.kts`/`gradle.properties`/`kettle-*/src` changed anywhere), a `## New findings` section
  naming both concurrency-specific discoveries explicitly, and a `## The retired 37-03 hazard` section
  (proven this time under REAL failure conditions across three consecutive runs -- zero `git checkout --`
  needed, a stronger proof than a clean run alone could offer). Task 3 (this update) made the SPEED-01/
  SPEED-02 bookkeeping call: both ticked `[x]`/Validated in `REQUIREMENTS.md` (Traceability rows flipped,
  Coverage block updated 3/11 -> 5/11, `[x]` count 3 -> 5 -- exactly the two requirements this plan
  intentionally ticked, SPEED-03/04/05/06 confirmed untouched), gated per this plan's own explicit
  instruction on SC1-3 alone (SPEED-01/02's own literal wording is about mechanism/coverage/concurrency/
  isolation, not the wall-clock outcome SC4 covers) -- SC4's own PARTIAL verdict does not block either tick.
  `ROADMAP.md`'s Phase 44 checklist/Phase-Details plan list/Progress-table row all flipped to complete (3/3,
  2026-09-17), and a dependency-status note was added to Phase 45's own `**Depends on**` block. STATE.md
  hand-edited throughout (frontmatter, `last_activity`, `progress` block, `## Current Position`), never via
  a `gsd-tools` state-mutating subcommand, per this project's own established convention. See
  `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/44-03-SUMMARY.md` and
  `44-GATE-EVIDENCE.md`. NEXT STEP: `/gsd:plan-phase 43` (Documentation track) and/or `/gsd:plan-phase 45`
  (Test Suite Speed track).

  2026-09-17 — Executed plan 44-02 (autonomous, 2 tasks) top to bottom, resuming a prior
  session interrupted by an API rate limit after Task 1 had already landed. Task 1
  (`scripts/blanket-gate.sh`) was verified complete on disk and in git history (`864dfb92` feat,
  `548a1243` fix for honoring explicitly-empty `KETTLE_GATE_GRADLE_ARGS` overrides) rather than redone,
  per the resume instructions' own verify-don't-trust guidance. Task 2 (`21a2edcd`, feat) ran the script
  for real twice: Run A (`:kettle-model:test` on both legs, `KETTLE_GATE_GRADLE_ARGS=""`) proved the
  all-green concurrent path -- overlapping per-leg start/end timestamps, both worktrees removed,
  `OVERALL: PASS`, `EXIT: 0`; Run B (an unknown task on `lts`, `:kettle-compiler-plugin:test` on
  `latest`) proved the fail-one/cancel-the-other path -- `lts` FAILed in 5s and kept its worktree,
  `latest` was CANCELLED in 17s against its own 8m 31s/9m 29s historical baseline
  (`.planning/milestones/v1.5-phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/
  41-05-blanket-gate-scala-{default,3.3.8}.txt`) and had its worktree removed, its daemon confirmed
  already stopped via a `GRADLE_USER_HOME`-scoped `./gradlew --stop`, `OVERALL: FAIL`, `EXIT: 1`. Both
  runs left `git status --porcelain` empty and no `.gate-worktrees` entries in `git worktree list`
  afterward. Both real transcripts committed as
  `evidence/44-02-smoke-green.txt`/`evidence/44-02-smoke-failure-cancel.txt`, each with the plan's own
  required `## Invocation`/`## Script summary block`/`## Exit code`/`## Concurrency proof`/
  `## Post-conditions`/`## Verdict: PASS` headings. One process note (not a script deviation): this
  executor's own interactive shell is zsh, where bash's `${PIPESTATUS[0]}` is empty -- switched to
  zsh's own `$pipestatus` array to capture each smoke run's real exit code; `scripts/blanket-gate.sh`
  itself declares `#!/usr/bin/env bash` and was unaffected. SPEED-01/SPEED-02 deliberately left `[ ]` in
  `REQUIREMENTS.md`, and `ROADMAP.md`'s Phase 44 checkboxes/Progress row deliberately untouched, per
  44-02-PLAN.md's own `<output>` instruction -- plan 44-03 (CLOSING) owns that bookkeeping. See
  `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/44-02-SUMMARY.md`. NEXT STEP: plan
  44-03 (CLOSING, the real ~1-hour blanket gate run).

  2026-09-17 — Executed plan 42-04 (CLOSING, autonomous, 2 tasks) top to bottom, after all
  three wave-1 plans (42-01/42-02/42-03) landed. Task 1 (`7ce695ef`, docs) measured all four of Phase 42's
  own ROADMAP success criteria for real against the current on-disk content of docs/ARCHITECTURE.md,
  docs/USAGE.md, docs/MODULES.md, wrote `42-GATE-EVIDENCE.md` (SC1/SC2/SC3/SC4 all `## Verdict: PASS`,
  quoting real grep/diff output), and committed `evidence/42-docs-diffstat.txt` (a real `git diff --stat`/
  `--numstat` over the three files since the phase's own real start anchor). One Rule-3 deviation: the
  plan's own primary anchor-resolution command (grep for the earliest `docs(42-0` commit subject) collided
  with an unrelated, much older Phase 42 from a prior milestone that reuses the same phase number; fell
  back to the plan's own documented fallback anchor (`docs(42): create phase plan`, `60d92e01`), which
  correctly predates all five of this phase's real docs-touching commits. The diffstat's own "changed
  outside docs/.planning" check found one file, `.gitignore` — traced to Phase 44's own concurrent commit
  (`ee402376`), not Phase 42 scope creep, documented in the gate evidence's own "Scope boundary" section.
  Task 2 (docs, this plan's own closing bookkeeping commit) made the DOCS-01/02/03 bookkeeping call — all
  three ticked `[x]`/Validated in
  REQUIREMENTS.md (each naming `42-GATE-EVIDENCE.md`, Traceability rows flipped to Validated, Coverage
  block updated to 3/11 Validated), ROADMAP.md's v1.6 checklist/Phase-42-details/Progress-table row all
  flipped to complete (4/4, 2026-09-17), and this STATE.md update recording Phase 42 CLOSED. See
  `.planning/phases/42-core-docs-refresh-architecture-usage-modules/42-GATE-EVIDENCE.md` and
  `.planning/phases/42-core-docs-refresh-architecture-usage-modules/42-04-SUMMARY.md`. NEXT STEP:
  `/gsd:plan-phase 43` (Documentation track) and/or continue Phase 44 (plan 44-02).

  2026-09-17 — Executed plan 42-01 (docs/MODULES.md refresh, autonomous, 2 tasks) top to
  bottom. Task 1 (`7fced2af`, docs) rewrote the header block (10 -> 12 modules named, correct Gradle
  (first ten)/native (kettle-sbt-plugin + kettle-mill-plugin) split) and deleted the whole
  "Frozen-boundary status (current milestone: v1.3)" section plus every per-module `**Frozen** (...)` tag and
  the two longer frozen-boundary paragraphs (`kettle-compiler-plugin`, `kettle-testkit`) and the
  `kettle-sbt-plugin` "Frozen boundary: not applicable" paragraph, plus four Phase-N-citation trims
  (`kettle-consumer-support`, `kettle-gradle-plugin`, `kettle-sbt-plugin` x2). Task 2 (`3cce08e9`, docs)
  inserted a `kettle-util` section (first module section, one-sentence responsibility only, grounded in the
  real `Nullable.kt`/`Reason.kt`) and a `kettle-mill-plugin` section mirroring `kettle-sbt-plugin`'s depth
  (grounded in the real `build.mill`/`KettleModule.scala`/`KettleClasspathOverride.scala`, naming the real
  published artifact id `kettle-mill-plugin_mill1_3`), and replaced the closing "Not yet added" block to drop
  the now-false `kettle-mill-plugin` bullet, leaving only the still-deferred scala-cli entry. Zero
  deviations -- both tasks matched the plan's exact specified text; a plan-verify sequencing note (Task 1's
  own `<verify>` asserting zero file-wide `Phase N` citations, though two such citations lived only in Task
  2's edit scope) is documented in `42-01-SUMMARY.md` but is not a content deviation. DOCS-03 left `[ ]` in
  `REQUIREMENTS.md` per this plan's own instruction. STATE.md/ROADMAP.md updated by hand, not via
  `gsd-tools` state-mutating subcommands, per this project's own established convention. See
  `.planning/phases/42-core-docs-refresh-architecture-usage-modules/42-01-SUMMARY.md`. NEXT STEP: plan 42-02
  (`docs/ARCHITECTURE.md`) and/or plan 42-03 (`docs/USAGE.md`), both wave 1, independent of each other.

  2026-09-17 — Gathered Phase 44 (Blanket Gate Consolidation & Worktree Parallelism) context
  via /gsd:discuss-phase 44: read PROJECT.md/REQUIREMENTS.md/STATE.md/ROADMAP.md and Phase 42's own
  42-CONTEXT.md (unrelated track, no cross-effect confirmed), read memory
  project_kettle_test_speed_research_findings (the concrete prior research this phase's whole rationale
  rests on), scouted the real 41-05 blanket-gate evidence transcripts (8 commands/leg, confirmed redundant
  per the research), gradle.properties (kettleScalaLtsVersion=3.3.8/kettleScalaLatestVersion=3.9.0 as
  version source of truth), .github/workflows/ci.yml (proves parallel-legs-as-CI-matrix already safe),
  kettle-testkit/build.gradle.kts's per-construct evidence.dir wiring (all rootProject.layout-relative,
  confirming ephemeral worktrees naturally isolate them), and DerivedJarCache.defaultCacheRoot() (confirmed
  NOT exercised by the Gradle check suite itself, only by real end-to-end consumer-showcase runs — not a
  collision risk for this phase's scope). Confirmed no orchestration script of any kind exists anywhere in
  the repo yet. Presented 4 gray areas, user selected all 4; deep-dived each to a locked decision (see
  44-CONTEXT.md `<decisions>`). Wrote
  `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/44-CONTEXT.md` and committed it
  (`9a54de5e`). NEXT STEP: `/gsd:plan-phase 44` (or `/gsd:plan-phase 42` for the Documentation track,
  independent starting point).

  2026-09-17 — Gathered Phase 42 (Core Docs Refresh) context via /gsd:discuss-phase 42: read
  PROJECT.md/REQUIREMENTS.md/STATE.md/ROADMAP.md (no prior v1.6 CONTEXT.md files exist yet — first phase of
  the milestone), scouted docs/MODULES.md (found the "Frozen-boundary status (current milestone: v1.3)"
  section 3 milestones stale, kettle-mill-plugin still listed under "Not yet added" despite shipping in
  Phase 28, kettle-util missing from the module count), settings.gradle.kts (confirmed the real 10-module
  Gradle include list plus two non-Gradle directories, kettle-sbt-plugin/kettle-mill-plugin), and
  docs/USAGE.md (confirmed the existing `<kettle-version>` placeholder convention is already correct and
  should be preserved, not replaced with the literal 0.1.0-SNAPSHOT root version). Presented 4 gray areas,
  user selected all 4; deep-dived each to a locked decision (see 42-CONTEXT.md `<decisions>`). Wrote
  `.planning/phases/42-core-docs-refresh-architecture-usage-modules/42-CONTEXT.md` (domain, decisions,
  specifics, canonical_refs, code_context, deferred sections) and committed it (`ad6b5dd4`). NEXT STEP:
  `/gsd:plan-phase 42`.

  2026-09-17 — Roadmap created for v1.6 (Docs & Test Speed): derived 5 phases from the
  11 v1 requirements (DOCS-01..05, SPEED-01..06), split into two independent, parallel tracks per the
  requirements' own explicit design. Documentation track: Phase 42 (Core Docs Refresh -- DOCS-01/02/03,
  the three existing, mechanical "bring current" updates to ARCHITECTURE/USAGE/MODULES) then Phase 43
  (Feature Parity Tables -- DOCS-04/05, split out as its own phase since grounding every table row in real
  GATE-EVIDENCE.md files and module source across all of v1.0-v1.5 is a materially larger research task
  than Phase 42's file-current updates). Test Suite Speed track: Phase 44 (Blanket Gate Consolidation &
  Worktree Parallelism -- SPEED-01/02) then Phase 45 (Test Execution Speedups -- SPEED-03/04/05, sequenced
  after 44 since both touch build.gradle.kts/gradle.properties), and Phase 46 (dotc Context-Reuse Canary
  Spike -- SPEED-06) split out as its own dedicated phase, deliberately separated from the four
  lower-risk/mechanical SPEED requirements, per the real risk of symbol-table leakage the v1.5-close
  research flagged -- gated by a canary test and scoped to one test class only, never a repo-wide default.
  Coverage validated 11/11 v1 requirements mapped, zero orphaned requirements, zero duplicate mappings.
  Wrote `.planning/ROADMAP.md` (Milestones list entry, uncollapsed `## Phases` checklist for Phases 42-46,
  full `## Phase Details` sections with Goal/Depends-on/Requirements/Success-Criteria for each, Progress
  table rows, execution-order note, closing summary paragraph -- also removed a pre-existing stray
  `</content>` artifact found at the file's own end, unrelated to this task but corrected per this
  project's own Rule-1 staleness-fix convention) and `.planning/REQUIREMENTS.md`'s traceability table
  (all 11 rows: Phase 42/43/44/45/46, coverage 11/11). STATE.md updated by hand (frontmatter, Current
  Position) per this project's own established discipline of never invoking `gsd-tools` state-mutating
  subcommands for this repo's own STATE.md/ROADMAP.md format. NEXT STEP: `/gsd:plan-phase 42` and/or
  `/gsd:plan-phase 44` (independent starting points, no cross-track dependency).

  2026-09-17 — v1.5 milestone completion: audited (status tech_debt, no critical blockers,
  retroactive Phase 38 VERIFICATION.md backfill, integration checker confirmed zero broken flows across
  36->41), archived via `gsd-tools milestone complete` (which again corrupted STATE.md's own frontmatter
  history block on first use -- reverted via `git checkout --` and this update applied by hand instead, the
  THIRD milestone in a row this exact command class has failed this project), ROADMAP.md reorganized
  (v1.5's phase details collapsed into a `<details>` summary + archive links, matching every prior
  milestone's own collapse pattern), REQUIREMENTS.md archived then deleted, PROJECT.md given its full
  evolution review, RETROSPECTIVE.md updated with a v1.5 section and refreshed cross-milestone trend
  tables. Git tagged v1.5.

  2026-09-17 — Executed plan 41-05 (CLOSING, autonomous, 3 tasks) top to bottom, after plan
  41-04's own verify.sh/README wave landed; execution spanned multiple session resumes since the blanket
  gate (16 sequential Gradle invocations) is long-running and was interrupted mid-flight twice, each time
  resumed from the last-confirmed step rather than restarted from scratch. Task 1 (`3e521b09`, feat) ran the
  deferred v1.5 milestone-end full blanket both-legs gate for real: both legs `BUILD SUCCESSFUL` x8, 268
  classes/1800 tests/0 failures/0 errors (3.3.8 leg's 3 pre-existing version-gated skips matching Phase 37's
  own recorded baseline by test class AND method name exactly; `TargetNameSpikeTest`/`DerivedTastyLoadSweep`
  flake reproduced and cleanly re-ran on both legs, classified per the existing 40.1 deferred-items.md entry,
  not a new regression), and proved the commit-attributed frozen boundary (`evidence/41-05-frozen-boundary.txt`:
  exactly one `src/main` file across the whole five-plan phase, the example's own). Along the way, resuming
  from an interruption re-surfaced this project's own recurring stale `kettle.*Evidence.dir` regeneration
  hazard (first logged Phase 37-03): re-running `:kettle-testkit:test`/`check` silently overwrote 11+
  historical evidence `.txt` files under other CLOSED phases' own `evidence/` directories with today's
  post-fix re-run output; caught before committing and reverted via `git checkout --` each time it recurred,
  confirmed via `git status --porcelain` clean except this plan's own new files. Task 2 (`788f3aac`, docs)
  wrote `41-GATE-EVIDENCE.md`: five `## SCn` sections each with Before/After/Measured/Absence-proof
  subsections quoting committed evidence verbatim, rendering SC1/SC2/SC3 `## Verdict: PASS` and SC4/SC5
  `## Verdict: PARTIAL`, plus `## Frozen boundary`, `## Blanket gate`, `## New findings` (both NEW findings
  named explicitly, not absorbed), and `## Bookkeeping call` sections. Task 3 (docs) made the measured
  EXAMPLE-02 bookkeeping call (left `[ ]`/Pending, since 3/5 PASS not 5/5, per plan 40-07's own precedent),
  ticked all five `41-0n-PLAN.md` checkboxes in ROADMAP.md with measured-outcome clauses, updated the
  Progress table row to `5/5 | Complete`, amended both blanket-gate deferral notes (`ROADMAP.md:~610` and
  `~1205`) to record the discharge without rewriting the original deferral text, added a
  `**v1.5 milestone-completion readiness**` paragraph naming both NEW findings with a recommendation (not a
  decision) for a future follow-up, and updated STATE.md's frontmatter/progress block/Current
  Position/Performance Metrics. See `41-05-SUMMARY.md`, `41-GATE-EVIDENCE.md`.

  2026-09-17 — Executed plan 41-04 (verify.sh + README wave, autonomous, 3 tasks) top to bottom,
  after plan 41-03's own SC4/SC5 wave landed. Task 1 (`04264b65`, feat) extended verify.sh with six new
  check lines covering SC1 (Status proof: OK=200), SC2 (the real 201 on POST /events (valid)), SC3 (vararg
  routes proof: 4), SC4 (clock path proof: 2024-01-01T00:00:00Z), and SC5 (lens proof: query, plus the real
  Path round-trip GET /events/1 -> 200) -- every literal copied verbatim out of evidence/41-03-run-sh-sc45.txt,
  confirmed satisfiable before being run for real -- plus a refute helper asserting
  NoSuchMethodError/IncompatibleClassChangeError/VerifyError/LensFailure never appear in a green run; all
  seven pre-existing check lines preserved byte-identically. run.sh's step 3 now branches on
  ${SCALA_VERSION:-}, calling sbt "++$SCALA_VERSION" run when set, leaving build.sbt's pinned 3.3.8 default
  byte-unchanged when unset. Task 2 (`14e3f415`, feat) ran the extended gate for real on both matrix legs:
  3.3.8 green directly (evidence/41-04-verify-scala-3.3.8.txt); SCALA_VERSION=3.9.0 ./verify.sh's own sbt
  ++3.9.0 silently fell back to 3.3.8 ("Falling back consumer-showcase to listed 3.3.8 instead of unlisted
  3.9.0") since build.sbt declares no crossScalaVersions entry for 3.9.0 -- diagnosed as a tooling
  limitation of the example project, not an EXAMPLE-02 failure, then this plan's own mandated fallback
  applied: build.sbt line 1 temporarily changed to "3.9.0", target/+project/target/ cleared, ./verify.sh
  re-run for real (compiled to target/scala-3.9.0/classes, derived all four Kettle jars fresh under
  -3.9.0.jar cache keys, 14 such lines, fully green), then line 1 restored -- git diff --stat on build.sbt
  confirmed empty before and after. Both the false-green ++-only transcript and the real fallback transcript
  committed to evidence/41-04-verify-scala-3.9.0.txt with a header documenting the deviation. Task 3
  (`d7d5dab0`, docs) rewrote README.md's "What actually runs" http4k-core row and "What this found" section:
  a new "Fixed (v1.5, Phases 37-40.1) -- and now actually used" subsection names COMPANION-01/02, VARARG-01,
  DEFAULTBRIDGE-01, and QUERYFACADE-01/LENS-01/FBOUND-01 with their real printed fragments, stating SC4's
  still-blocked literal ROADMAP shape and SC5's split Query-lens-GREEN/Path-lens-NEW-gap/Body.auto()-
  permanent-boundary outcome plainly rather than over-claiming; a "Still residual" subsection carries
  forward every 41-WORKAROUND-SWEEP.md NO-tagged finding plus okio.ByteString/OkHttpClient-transport/
  Wildcard/Sorter/RoutingHandler.invoke()/Phase-33-cross-facade items. Historical references to the old
  fromCode/MemoryResponse/HttpKt.routes route-arounds were phrased without their own literal call text
  (Task 3's own <verify> forbids those substrings outright, even inside a "what it used to do" clause).
  EXAMPLE-02 deliberately left [ ]/Pending in REQUIREMENTS.md per this plan's own <output> instruction --
  only 41-05 (CLOSING) makes that bookkeeping call. See
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-04-SUMMARY.md`,
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-04-verify-scala-3.3.8.txt`,
  and `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-04-verify-scala-3.9.0.txt`.
  NEXT STEP: plan 41-05 (CLOSING).

  2026-09-17 — Executed plan 41-03 (SC4/SC5 wave, autonomous, 2 tasks) top to bottom, after plan
  41-02's own SC1/SC2/SC3 swap wave landed. Both remaining verdicts (VERDICT A, VERDICT C) were RED, matching
  VERDICT B's already-RED measurement from 41-01. Task 1 (`bb8413aa`, feat) closed SC4: `DateTimeSection`'s
  header/`nowKx()` comments replaced with the measured truth (41-SPIKE.md arm A -- a real, still-open dotc
  "Toplevel definition toLocalDateTime is defined in ... and also in ..." cross-facade collision, ROADMAP
  SC4's literal shape unreachable); `nowKx()` keeps its java.time bridge as a disclosed, honest partial
  (producing "now" via `atStartOfDayIn`/`toInstant` alone would require re-deriving day-precision arithmetic
  on top of their own FIXED-date inputs); a new `describeClockPath()` fragment separately demonstrates the
  real, already-proven DEFAULTBRIDGE-01 shape via a deterministic fixed-input round trip through
  `atStartOfDayIn`, printed from `describe()`. Task 2 (`e7873e03`, feat) closed SC5's query half and disclosed
  its path half: a real, constructed, extracting `statusLens` (`LensSpecKt.string(Query).optional(...)`)
  added to `EventApi`, proven via a new `lensProof` fragment reading the idiomatic `lens.meta.location`
  property spelling; `req.query("status")`/`req.path("id")` stay exactly as they are, since arm C also
  measured `Path.of("id", ...)`'s own CONSTRUCTION (not just extraction) throwing `NoSuchMethodError` at real
  JVM execution -- a NEW, still-open companion-backing-family engine gap on `Path$`'s own `of` factory
  (37-04/40.1-GATE-EVIDENCE.md's prior "already independently reachable" claim was COMPILE-only, never
  executed); no `idLens` val is constructed, since an eagerly-throwing object-level `val` would crash
  `EventApi`'s own class initializer on the very first request. `Body.auto()`/`Jackson.json()` stay unused,
  disposition documented in-source per VERDICT B (compile-time `REIFIED_TYPE_PARAMETER` mapper exclusion plus
  a second, independent `WsMessage$Companion` overload-completion block); `http4k-format-jackson` stays out
  of `build.sbt`. `EventApi`'s stale Lens-avoidance KDoc paragraph replaced with the measured truth, citing
  `41-SPIKE.md` arms B and C. A full real `./run.sh` transcript captured as `evidence/41-03-run-sh-sc45.txt`:
  all nine `HttpSection` round-trip lines behaviourally unchanged (same status codes, equivalent bodies), both
  new proof fragments (`clock path proof:`, `lens proof:`) present with their expected literals, all seven
  pre-existing `verify.sh` fragments present, zero `LensFailure`/`NoSuchMethodError`/
  `IncompatibleClassChangeError`/`VerifyError`/`BUILD FAILED`. Frozen boundary held: `git diff --name-only`
  across both commits touches only `Main.scala` and the one new evidence file. No new engine-gap finding of
  this plan's OWN making -- the `Path.of(...)` construction-time `NoSuchMethodError` was already measured and
  named by 41-01's own Wave-0 spike; this plan's job was disclosing it correctly in the shipped source, which
  it does. EXAMPLE-02 deliberately left `[ ]`/Pending in `REQUIREMENTS.md` per this plan's own `<output>`
  instruction -- only 41-05 (CLOSING) makes that bookkeeping call. See
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-03-SUMMARY.md` and
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-03-run-sh-sc45.txt`. NEXT
  STEP: plan 41-04 (verify.sh + README wave).

  2026-09-17 — Executed plan 41-02 (SC1/SC2/SC3 swap wave, autonomous, 2 tasks) top to bottom,
  after plan 41-01's own workaround sweep landed. Task 1 (`72576b9e`, feat) closed SC1/SC2: EventApi's four
  `private val` Status bindings now read the real, field-backed `Status.OK`/`.CREATED`/`.BAD_REQUEST`/
  `.NOT_FOUND` (COMPANION-01, Phase 38) instead of `Status.fromCode(Int)`, and `jsonResponse` now builds via
  the real `Response.create(status, "HTTP/1.1")` companion factory (COMPANION-02, Phase 38) instead of the
  concrete `MemoryResponse`/`MemoryBody` route-around (both now-dead imports removed); added
  `EventApi.statusProof` (reads `Status.OK.code`/`.description`), printed from `Main`, as an observable SC1
  proof fragment -- both `.code` and `.description` resolved on the first attempt, no member-spelling
  contingency needed. The plan's own suggested replacement comment text for both sites literally contained
  the strings `Status.fromCode`/`MemoryResponse` as historical citations, directly contradicting the plan's
  own `<verify>` command asserting their total absence from the file -- paraphrased both comments to keep the
  same phase citation and meaning without the self-defeating literal substrings (Rule 3, blocking). A second
  Rule-3 fix: `sbt compile` failed with `value create is not a member of object Response` even though
  COMPANION-02 is Validated -- `javap` against the cached derived jar showed its `Response$` facade had no
  `create` forwarder at all, a stale entry under Kettle's content-addressed derivation cache; clearing
  `~/.kettle/consumer-cache` and `target/kettle-derived` forced a fresh derivation with the correct facade,
  and `sbt compile` then succeeded. Task 2 (`6d0e993f`, feat) closed SC3: `router` now dispatches via a real
  Scala `T*` vararg call to `org.http4k.routing.routes(...)` (VARARG-01, Phase 40 gap-closure wave), replacing
  the fully-qualified, non-vararg `HttpKt`-overload workaround; added `EventApi.varargRoutesProof`
  (`router.getRoutes().size()`), printed from `Main` -- resolved on the first attempt, no contingency needed.
  Replaced the 25-line now-false routing comment block and the file-header comment block (lines 3-12) with
  comments stating what is now true and naming the fixing phase; preserved the pre-existing
  `router.invoke(req)` dispatch line as-is (no `.status` chained), deliberately not walking into the still-
  open `RoutingHandler<R,F,Self>.invoke(Request): R` `IncompatibleClassChangeError` trap
  (40-generic-array-vararg-support/deferred-items.md). Captured a full real `./run.sh` transcript as
  `evidence/41-02-run-sh-sc123.txt`: all nine `HttpSection` status codes unchanged from pre-plan behaviour,
  both new proof fragments present with correct values, all seven pre-existing `verify.sh` fragments present,
  zero `NoSuchMethodError`/`IncompatibleClassChangeError`/`VerifyError`. Frozen boundary held throughout --
  `git diff --name-only` across both commits touches only `examples/consumer-showcase/src/main/scala/
  Main.scala` and the one new evidence file. EXAMPLE-02 deliberately left `[ ]`/Pending in `REQUIREMENTS.md`
  per this plan's own `<output>` instruction -- only 41-05 (CLOSING) makes that bookkeeping call. See
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-02-SUMMARY.md`. NEXT STEP: plan
  41-03 (SC4/SC5 wave).

  2026-09-16 — Executed plan 41-01 (Wave-0 spike + full workaround sweep, autonomous, 3 tasks)
  top to bottom, after `/gsd:plan-phase 41` minted 41-01..41-05-PLAN.md. Task 1 (`47ca7bd7`, docs; reconciled
  with an independently-revised on-disk version in `ced0408c`) wrote `41-WORKAROUND-SWEEP.md`: a 10-row
  inventory of every workaround/route-around in `Main.scala` (not just the 5 ROADMAP-named sites) — SC1
  (`Status.fromCode`), SC2 (`MemoryResponse`), SC3 (`HttpKt.routes(java.util.List.of(...))`), SC4 (the
  `java.time` bridge), SC5 (lens-free `req.query`/`req.path` extraction, plus the hand-rolled `Json` object
  standing in for `Body.auto()`) all confirmed present and tagged with their owning plan (41-02 for SC1-3,
  41-03 for SC4/SC5); 5 further sweep-found sites each tagged `NO` with a concrete citation (`okio.ByteString`
  since 34-03, the JDK `HttpClient` transport as an explicit A1FIX-02 scope decision, `router.invoke(req)`'s
  trap-avoidance per `40-11`'s own `deferred-items.md`, `Wildcard`'s still-open JVM-execution bug). A
  stale-comment inventory names six comment blocks 41-02/41-03 must rewrite. Task 2 (`3334db76`, feat) ran a
  throwaway `kettle-testkit` probe (deleted before the plan's own final commit) measuring SC4's literal
  `Clock.System.now().toLocalDateTime(zone)` and SC5's never-exercised Lens EXTRACTION direction against the
  real, unmodified `kotlinx-datetime-jvm:0.8.0`/`http4k-core:6.58.0.0` derived jars: VERDICT A RED (the real
  "Toplevel definition toLocalDateTime is defined in ... and also in ..." collision, confirmed still present,
  not new — 41-03 substitutes the already-proven `atStartOfDayIn`/`toInstant` shape); VERDICT C RED but mixed
  (query extraction via `.extract` is fully GREEN on both present/absent cases; `Path.of("id", "", ...)`'s own
  CONSTRUCTION independently throws `NoSuchMethodError: 'org.http4k.lens.BiDiPathLens
  org.http4k.lens.Path$.of(...)'` — a genuinely NEW finding, isolated only after splitting the probe into two
  independent objects mid-task once a first, combined-object run masked it behind a shared `<clinit>`; 41-03
  uses real Query extraction and keeps `req.path("id")` as a documented route-around; 41-05 reports the new
  gap explicitly). Task 3 (`aaa8f56f`, feat) added `http4k-format-jackson:6.58.0.0` to `build.sbt`, confirmed
  it derives cleanly and `./run.sh` stays green with it unreferenced (B1), then measured `Body.auto()` and its
  documented non-inline `json()` alternative via a throwaway `BodyAutoSpike.scala` (deleted before the plan's
  own final commit): VERDICT B RED — `auto()` never compiles at all (Kettle's own existing
  `REIFIED_TYPE_PARAMETER` mapper refusal, `FUTURE-01`/`docs/FEATURE_PARITY.md`, excludes it from the derived
  facade before any other mapping step — a stronger-than-predicted but same-category permanent Kotlin
  inline/reified language boundary, refining rather than overturning 41-RESEARCH.md's own runtime-throw
  prediction); `json(Body$Companion, ...)` is ALSO blocked, by a second, independent, already-tracked
  any-overload-completion crash (the same mechanism `build.sbt`'s own `okio.ByteString` comment already
  documents for `okhttp3.RequestBody.create(...)`), newly manifesting via a sibling
  `json(WsMessage$Companion)` overload whose own type sits inside `http4k-realtime-core`'s incompletely-
  derived websocket surface. Per the plan's own mandatory disposition rule, `http4k-format-jackson` was
  reverted out of `build.sbt` (`git diff --stat` confirmed empty) and both throwaway spike source files
  deleted (`git status --porcelain examples/consumer-showcase/src/` and `kettle-testkit/` both confirmed
  empty). `41-01-SUMMARY.md` self-check PASSED. NEXT STEP: plan 41-02 (SC1/SC2/SC3 swap wave).

  Executed plan 40.1-04 (wave 4, CLOSING, autonomous, 2 tasks) top to bottom, after
  plan 40.1-03's own measured PASS landed. Task 1 (`80524786`, docs) wrote `40.1-GATE-EVIDENCE.md`: three
  `## Verdict: PASS` sections (SC1 quoting 37-04's own pre-fix `super_class: java/lang/Object` baseline
  alongside 40.1-03's post-fix `org/http4k/lens/BiDiLensSpec` measurement; SC2 quoting the pre-fix
  `VerifyError` alongside the post-fix `SUCCEEDED: query` real-JVM execution result, both matrix legs; SC3
  quoting the COMPANION-01/02 and Arrow marker-ctor non-regression sweep), a commit-computed `## Frozen
  boundary` section (`git diff --name-only` against the pre-phase commit `10531879` confirms exactly two
  `src/main` files, `ClassFileEditor.kt` and `ModuleFacadeRuntimeBacking.kt` — the TWO-file expansion beyond
  ROADMAP's own one-file expectation, named with its reason: `ClassFileEditor.moduleClass`'s `require(...)`
  guard structurally could not emit a multi-argument `super(...)`, exactly as `40.1-RESEARCH.md` predicted),
  and a `## Bookkeeping call` section. Task 2 (docs) made the gated QUERYFACADE-01 tick in `REQUIREMENTS.md`
  (`[x]` Validated, traceability row flipped, a Validated sentence naming the gate document and measured
  observable — 8/9 requirements now Validated, only EXAMPLE-02/Phase 41 Pending; re-confirmed no OTHER
  requirement's checkbox changed, `[x]` count 7→8), updated `ROADMAP.md` (40.1-04-PLAN.md ticked with its own
  outcome summary; a new "Phase 40.1 dependency status" paragraph added to Phase 41's own Depends-on block,
  stating truthfully that `Query.string()` is unblocked, `Path.of()` was already reachable per 37-04, and
  `Body.auto()` remains untested — a separate artifact-availability question, not a Kettle gap; the Progress
  table's Phase 40.1 row flipped to 4/4 Complete; a Rule-1 staleness fix to the milestone-summary paragraph's
  stale "5/6 phases, 30 plans complete" header, corrected to "6/7 phases, 34/34 known plans complete", and its
  "8/8 requirements mapped" line corrected to "9/9", adding `QUERYFACADE-01 → 40.1` — both contradicted the
  phase's own already-rendered Phase Details section, matching plan 37-07's own precedent for treating this
  as a bug fix, not scope creep). Two decisions locked this phase, recorded below: (a) the frozen boundary is
  two files, not ROADMAP's one, because `moduleClass` structurally could not emit a multi-argument
  `super(...)`; (b) the getter-sourced tier is type-matched, all-or-nothing, single-level by design. See
  `.planning/phases/40.1-query-facade-supertype-fix/40.1-GATE-EVIDENCE.md` and
  `.planning/phases/40.1-query-facade-supertype-fix/40.1-04-SUMMARY.md`. NEXT STEP: Phase 41 (Milestone
  Acceptance — Consumer-Showcase Rewrite), not yet planned.

  Executed plan 40.1-03 (wave 3, autonomous, 2 tasks) top to bottom, after plan
  40.1-02's own decision half landed. Task 1 (`3af57d11`, feat) added a new permanent
  `Http4kConsumerProofTest` case: derives the real http4k-core jar, pulls `org/http4k/lens/Query$.class` out
  of it via `ZipFile`+`ClassFileFacts`, and measures its `superName` as `org/http4k/lens/BiDiLensSpec` --
  inverting 37-04's own pre-fix `java/lang/Object` baseline. A Scala 3 consumer then calls
  `LensSpecKt.string(Query).required(...)`, executes on a real JVM, and reads the lens's own `meta.location`
  -- measured `"query"`, the real kotlinc-baked location string only a genuinely-copied facade state can
  produce. The plan's own member-spelling contingency fired for real: `lens.getMeta().getLocation()` failed
  to compile (`value getMeta is not a member of ...BiDiLens`); the idiomatic `lens.meta.location` resolved
  -- both attempts recorded verbatim in evidence. No forwarder/final-method collision surfaced;
  `ModuleFacadeRuntimeBacking.kt` stayed untouched (confirmed empty diff). New `QueryFacadeEvidence`
  recorder (verbatim twin of `VarargEvidence`) plus its own `evidence/` directory wiring in
  `kettle-testkit/build.gradle.kts`. The pre-existing LENS-01 Rung C test's KDoc updated to point at the new
  test (its own body/assertions unchanged). Evidence committed both legs (3.9.0, 3.3.8). Task 2 (`e8ec2d42`,
  docs, non-regression sweep, zero production-code changes) ran `ArrowConsumerProofTest` (the real Arrow
  `None`/`Option` marker-ctor path) green both legs -- confirms the new getter-sourced `resolveSuperInit`
  tier is unreachable for `None`. Both COMPANION-01/02 real-http4k pins confirmed green by name, both legs.
  `kettle-tasty-emitter` (506 tests) and `kettle-testkit` (240 tests) full suites run SEPARATELY, both legs,
  zero failures on a clean run. One pre-existing flake measured and classified:
  `TargetNameSpikeTest`'s `DerivedTastyLoadSweep`-backed test failed intermittently even within a STANDALONE
  `:kettle-testkit:test` invocation (refining, not superseding, Phase 40's own "combined invocation only"
  characterization) -- confirmed pre-existing via a direct `git worktree` A/B measurement against the
  pre-plan commit (`75a01ac5`), which reproduced the identical failure with zero changes from this plan
  present. Logged in a new phase-scoped `deferred-items.md`, not chased (Rule 4). QUERYFACADE-01
  deliberately NOT ticked in `REQUIREMENTS.md` -- this plan's own `<output>` instruction reserves that
  bookkeeping call for plan 04 (CLOSING). See
  `.planning/phases/40.1-query-facade-supertype-fix/40.1-03-SUMMARY.md`. NEXT STEP: plan 40.1-04 (CLOSING).

  Executed plan 40.1-02 (wave 2, TDD, autonomous, 2 tasks) top to bottom, after
  plan 40.1-01's own mechanism half landed. Task 1 (`c63829f1`, RED) added a synthetic three-level ASM
  hierarchy (`SpecRoot`/`SpecBase`/`Meta`/`Fn`/`Q`) to `ModuleFacadeRuntimeBackingTest.kt` mirroring the real
  measured `Query`/`BiDiLensSpec`/`LensSpec` shape (an inherited PROTECTED getter, a public getter, and a
  static `access$getFn$p` bridge on the middle class taking the middle class's own type), plus eight new
  tests: the happy path (real state-copy proof, asserted against the real singleton's own value), two
  precedence pins (marker-still-first, plain-still-second), and five decline paths (ambiguity, no candidate,
  abstract parent, no singleton, >1 candidate constructor). Measured RED (differs slightly from the plan's
  own prediction, recorded honestly per the plan's own instruction): only the happy-path test was actually
  RED (`expected: <kettle/sample/SpecBase> but was: <java/lang/Object>`) -- both precedence tests and all
  five decline tests were already GREEN at HEAD, since the pre-existing marker/plain branches are
  unconditional and structurally independent of the not-yet-implemented third tier. Zero `src/main` changes
  confirmed. Task 2 (`98a2bffe`, GREEN) added `getterSourcedSuperInit`: declines an abstract parent, a parent
  without exactly one accessible arguments-taking ctor, a host with no real class file or no `INSTANCE`
  singleton field, or any ctor parameter with zero or >1 matching candidate -- never a partial or fabricated
  `super()` call. The candidate pool walks `rootInternalName`'s own superclass chain (root first,
  `java.lang.Object` excluded, capped at 16 hops), collecting accessible non-static `get*()` instance getters
  (`ACC_BRIDGE`/`ACC_SYNTHETIC` excluded -- the real `BiDiLensSpec.getMulti()` bridge hazard) plus public
  static `access$get*$p` bridges whose single parameter type is itself in the walked chain.
  `resolveSuperInit` gained a `rootInternalName` parameter (threaded from `apply`'s existing
  `spec.rootInternalName`); marker/plain precedence (marker > plain > getter-sourced > Object) is completely
  untouched -- only the `else` arm changed. All eight new unit tests pass; full `:kettle-tasty-emitter:test`
  green (506 tests). Frozen boundary confirmed: exactly `ModuleFacadeRuntimeBacking.kt` under `src/main`
  (`RuntimeBackingSpec.kt` diff empty). QUERYFACADE-01 deliberately NOT ticked -- this plan is the decision
  half only; plan 04 (CLOSING) makes that bookkeeping call, gated on plan 03's real http4k execution actually
  passing. See `.planning/phases/40.1-query-facade-supertype-fix/40.1-02-SUMMARY.md`. NEXT STEP: plan 40.1-03
  (real http4k execution proof).
progress:
  # v1.7 (Suspend Function Support) SHIPPED 2026-09-25 -- all 7 phases (49-55), 21/21 plans, 8/8
  # requirements Validated. Archived to .planning/milestones/v1.7-ROADMAP.md / v1.7-REQUIREMENTS.md /
  # v1.7-MILESTONE-AUDIT.md; phase dirs moved to .planning/milestones/v1.7-phases/.
  # v2.0 (Deferred-to-v2 Closure) ROADMAP CREATED 2026-09-27 -- 14 phases (56-69). Phase 56 CLOSED
  # 2026-09-28 -- 2/2 plans, RUNTIME-01 + ERASURE-01 Validated; Phase 57 next. Remaining phases' plan
  # counts still TBD per phase during /gsd:plan-phase.
  # Prior milestone (v1.6 Docs & Test Speed) SHIPPED 2026-09-23 -- all 7 phases (42-48), 25/25 plans,
  # 11/11 requirements Validated. Archived to .planning/milestones/v1.6-ROADMAP.md /
  # v1.6-REQUIREMENTS.md / v1.6-MILESTONE-AUDIT.md.
  total_phases: 14
  completed_phases: 1
  total_plans: 2
  completed_plans: 2
  percent: 7
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-09-25, full v1.7 evolution review — 8 new Validated requirements,
  v1.7 Context/Key-Decisions entries, current-milestone section removed pending next scoping)

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from Kettle-generated TASTY, no Java-interop fallback needed.
**Current focus:** No active milestone — v1.7 Suspend Function Support SHIPPED 2026-09-25 and fully
  archived. Next milestone not yet scoped; run `/gsd:new-milestone` to start one.

**v1.7 (Suspend Function Support) shipped 2026-09-25** — all 7 phases CLOSED (49-55), 21/21 plans, 8/8
  requirements Validated. Delivered plain `suspend fun` ABI mapping ("Level 1") across every shape:
  top-level/member, extension functions, class/interface members (including interface default methods and
  open/override virtual dispatch, scope explicitly widened during Phase 53's discuss-phase), overloaded
  suspend/non-suspend name pairs, and a new `kettle-runtime` Scala-only bridge module. Milestone audit
  `tech_debt` (no critical blockers) — see `.planning/MILESTONES.md` and
  `.planning/milestones/v1.7-ROADMAP.md`/`v1.7-REQUIREMENTS.md`/`v1.7-MILESTONE-AUDIT.md` for the full
  archived record.

**v1.6 (Docs & Test Speed) shipped 2026-09-23** — all 7 phases CLOSED (42-48), 25/25 plans, 11/11
  requirements Validated. Two independent, parallel tracks: Documentation (Phases 42-43, `docs/*.md` current
  through v1.5) and Test Suite Speed (Phases 44-48, blanket-gate consolidation, a root-cause flake fix, a
  refused `dotc` Context-reuse spike, and two gap-closure phases — 47 for SPEED-04's JVM-architecture-
  conditional JUnit5-parallel win, 48 for SPEED-05's structural configuration-cache fix). First milestone
  audit returned `tech_debt` (9/11 Validated, SPEED-04/05 honestly Pending); user chose to close the debt
  before shipping ("Zatrzymaj — najpierw dopłacaj dług"); re-audit returned `passed`. Milestone-close
  lifecycle run entirely by hand (no `gsd-tools` state-mutating subcommand), matching every prior milestone's
  own convention. See `.planning/MILESTONES.md` and `.planning/milestones/v1.6-ROADMAP.md`/
  `v1.6-REQUIREMENTS.md`/`v1.6-MILESTONE-AUDIT.md` for the full archived record.

**v1.5 (Engine Gap Closure) shipped 2026-09-17** — all 7 phases CLOSED, 39/39
  plans. Phase 41 — Milestone Acceptance: Consumer-Showcase Rewrite (the milestone's own closing phase) CLOSED
  2026-09-17, all 5/5 plans. `41-GATE-EVIDENCE.md` renders SC1/SC2/SC3 PASS and SC4/SC5 PARTIAL; EXAMPLE-02
  left honestly Pending (3/5 PASS, not 5/5). Plan 41-05 (CLOSING) ran the twice-deferred v1.5 milestone-end
  full blanket both-legs gate for real (268 classes/1800 tests/0 failures/0 errors both legs), wrote
  `41-GATE-EVIDENCE.md`, made the EXAMPLE-02 bookkeeping call, and named two NEW, still-open engine findings
  for future routing (`Path$.of(...)`'s own `NoSuchMethodError`; the `json(WsMessage$Companion)`
  any-overload-completion crash) — neither assigned to a phase yet, both recommended for a future
  companion-backing/incompletely-derived-surface hardening pass. See `41-05-SUMMARY.md`. Plan 41-01
  (Wave-0 spike + full workaround sweep) COMPLETE 2026-09-16, plan 41-02
  (SC1/SC2/SC3 swap wave) COMPLETE 2026-09-17, plan 41-03 (SC4/SC5 wave) COMPLETE 2026-09-17, then plan
  41-04 (verify.sh + README wave) COMPLETE 2026-09-17. Plan 41-04 extended `verify.sh` with a
  literal proof fragment per success criterion (six new `check` lines, all seven pre-existing preserved)
  plus a four-fragment `refute` negative gate, made `run.sh` matrix-leg-selectable, ran the full gate green
  on both Scala 3 legs for real (3.9.0 via a documented sbt-`++`-fallback deviation after the leg selector
  itself proved a silent no-op on this project's own `build.sbt`), and rewrote `README.md` to name all five
  v1.5 requirement IDs with SC1-SC3 shown closed-and-used and SC4/SC5's measured PARTIAL outcomes stated
  plainly. See `41-04-SUMMARY.md`. Plan 41-03 closed SC4/SC5 to exactly the extent both remaining verdicts
  licensed (VERDICT A and
  VERDICT C both RED, matching VERDICT B's already-RED measurement from 41-01): `DateTimeSection.nowKx()`
  keeps its java.time bridge as a disclosed, honest partial, with a new `describeClockPath()` fragment
  separately demonstrating the real, already-proven DEFAULTBRIDGE-01 shape; `EventApi` gained a real,
  constructed, extracting `statusLens` (proven via a new `lensProof` fragment) while
  `req.query("status")`/`req.path("id")` stay unchanged, since arm C also measured `Path.of("id", ...)`'s
  own CONSTRUCTION throwing `NoSuchMethodError` at real JVM execution -- a NEW, still-open engine-gap
  finding disclosed in-source for 41-05 to report back. Captured as `evidence/41-03-run-sh-sc45.txt` (all
  nine `HttpSection` round-trip lines unchanged, both new proof fragments present, all seven pre-existing
  `verify.sh` fragments present, zero `LensFailure`/`NoSuchMethodError`/`IncompatibleClassChangeError`/
  `VerifyError`), see `41-03-SUMMARY.md`. Plan 41-02 removed all three ROADMAP-named route-arounds from
  `examples/consumer-showcase`'s `EventApi`: real `Status.OK`/`.CREATED`/`.BAD_REQUEST`/`.NOT_FOUND`
  (COMPANION-01, Phase 38) replace `Status.fromCode(Int)`; a real `Response.create(status, "HTTP/1.1")`
  (COMPANION-02, Phase 38) replaces the concrete-response-class workaround; a real Scala `T*` vararg call to
  `routes(...)` (VARARG-01, Phase 40) replaces the non-vararg, fully-qualified overload workaround, captured
  as `evidence/41-02-run-sh-sc123.txt`. One environment finding along the way (41-02): the local
  content-addressed Kettle derivation cache (`~/.kettle/consumer-cache`) had gone stale relative to the
  already-Validated COMPANION-02 fix and had to be cleared before `Response.create` would resolve -- not a
  new engine gap, see `41-02-SUMMARY.md`. Phase 40.1 — Query$ Facade Supertype Fix: CLOSED 2026-09-16, all 4
  plans — QUERYFACADE-01 Validated. Phase 40 — Generic-Array Vararg Support: FULLY CLOSED 2026-09-16, all 11
  plans complete, VARARG-01 Validated.
  **v1.5 MILESTONE COMPLETE 2026-09-17. NEXT STEP: `/gsd:new-milestone`.**

## Current Position

**v2.0 Deferred-to-v2 Closure — Phase 56 CLOSED (2/2 plans, RUNTIME-01 + ERASURE-01 Validated, SC1-SC3
PASS), Phase 57 (Ergonomics Ground-Truth Spikes & Verdicts) is next (2026-09-28). NEXT STEP:
`/gsd:plan-phase 57`.**

**Previously — v2.0 Deferred-to-v2 Closure, ROADMAP CREATED 2026-09-27:** 22 v1 requirements defined
(RUNTIME-01/ERASURE-01, BOUNDS-01/02, VALCLASS-03/04/05/06, UNSIGNED-01, DEFARG-04, EXTRACT-07,
FIDELITY-15, INNER-02, METALS-01, DOCTOR-01, DELIVER-02, SCALACLI-02, COROUTINES-02/03/04/05/06), mapped
1:1 across 14 phases (56-69, zero orphaned requirements) — see `.planning/ROADMAP.md`'s Phase Details.
Phase: Not started (Phase 56 was next at that point). NEXT STEP was `/gsd:plan-phase 56`.

**Previously — v2.0 Deferred-to-v2 Closure, requirements defined 2026-09-27, roadmap not yet drafted:**
Scope confirmed with the user: the full "Deferred to v2" backlog (14 items across 5 themes: coroutines &
tooling ergonomics, generics & bounds, value-class & numeric semantics, mapper/consumer-path residuals,
v1.7-audit tech debt), including `COROUTINES-01` despite it being materially larger than every other item.

**Previously — no active milestone, v1.7 Suspend Function Support MILESTONE COMPLETE 2026-09-25, fully
archived:**

Audit (`v1.7-MILESTONE-AUDIT.md`, status `tech_debt`, no critical blockers) found 8/8 requirements Validated
across three independent sources, 7/7 phases independently verified (including a verification gap this
audit found and closed for Phase 53), 8/8 checked cross-phase mechanisms wired correctly, zero broken flows.
Archived entirely by hand (no `gsd-tools` milestone/state/roadmap-mutating subcommand): `.planning/ROADMAP.md`
kept as the live roadmap with v1.7's phase-detail section collapsed to a one-line SHIPPED summary pointing
to `.planning/milestones/v1.7-ROADMAP.md`; `.planning/REQUIREMENTS.md` archived to
`.planning/milestones/v1.7-REQUIREMENTS.md` then deleted (fresh file awaits the next milestone); phase
directories 49-55 moved to `.planning/milestones/v1.7-phases/`; `.planning/MILESTONES.md` and `.planning/
PROJECT.md` both given a full entry/evolution review. See `.planning/milestones/v1.7-MILESTONE-AUDIT.md`
for the full audit report and this session's earlier Phase 55 closing narrative (below, prefixed
"Previously") for the milestone's own technical content.

**Previously — v1.7 Suspend Function Support, Phase 55 CLOSED (2/2 plans, SUSPEND-08 Validated, SC1-SC4 all
PASS); all seven v1.7 phases closed, 8/8 requirements Validated (2026-09-25):**
55-01 built a purpose-built, honestly-labeled toy warehouse-ledger Kotlin fixture (`kettle.sample.warehouse`:
`LoadingDock`, `binLabel`, `StockLedger`), stdlib `kotlin.coroutines.suspendCoroutine`-only, compiled through
the real kotlinc -> Kettle plugin -> `TastyAttributionPass` -> real `-Werror` scalac -> real JVM pipeline,
proving derivation cleanliness and consumption on both Scala 3 matrix legs, the did-not-suspend fast path, a
genuine cross-thread `suspendCoroutine` suspend/resume, and a cross-thread `resumeWith(Result.failure(...))`
surfacing as a failed `Future` through the real derived facade. This closing plan (55-02) ran
`scripts/blanket-gate.sh` for real for the first time this milestone: both legs completed a full, uncancelled
`./gradlew check` (lts 3.3.8, latest 3.9.0), `SuspendMilestoneAcceptanceTest` 5/5 green on both legs every
run. The gate's only suspend-pipeline failure was the one already-disclosed, pre-existing `kettle-runtime`
`FutureContinuation` Unit-boxing finding; a separate, out-of-pipeline `kettle-gradle-plugin` network-outage
flake was also measured and fully disclosed in `55-GATE-EVIDENCE.md`, judged non-blocking since it never
touches suspend-function code. SUSPEND-08 is now Validated (8/8 total requirements). One carried-forward open
item for the milestone audit: the pre-existing `kettle-runtime` `FutureContinuation` Unit-boxing gap
(`53-GATE-EVIDENCE.md`), still open, out of this proof-only phase's scope.
NEXT STEP: `/gsd:audit-milestone` (v1.7 Suspend Function Support).

*Previously (2026-09-24, superseded by the above):* v1.7 Suspend Function Support — Phase 54 CLOSED (3/3
plans, SUSPEND-05 Validated, SC1-SC2 both PASS), Phase 55 (Milestone Acceptance — Real End-to-End Proof,
SUSPEND-08) is next (2026-09-24).
kotlinc rejects a suspend/non-suspend pair sharing identical own params (`Conflicting overloads`, a real
diagnostic 54-02 measured verbatim), so every legal pair this phase's fixtures exercise differs in its own
declared params — correcting `54-RESEARCH.md`'s "matching ordinary parameter lists" framing of the natural
case. 54-01's Wave 0 pinned `JvmErasure.overloadKey`'s isSuspend-blindness as a named regression (the
erasure-colliding `tally(List<String>)`/`suspend tally(List<Int>)` pair shares one key but both members
survive, since `resolveDefaultOverloadCollisions` never drops a real member on a key collision) and proved,
via `AstDecoder` over Kettle's own emitted TASTY, that every pair name carries exactly two DEFDEF nodes with
diverging GIVEN/ORtype shape and distinct scalac-accepted host descriptors. 54-02 proved the same on the real
pipeline: the new `TastyInspector.signedNamesOf` (additive, +7 lines — the ONLY `src/main` change in the
whole phase) found exactly two distinct signed names per pair on the real kotlinc-derived facade for every
shape (top-level `load`/`tally`/`fetch`, class member `Svc.get`/`Svc.describe`, interface member `Api.ping`),
and real JVM execution returned each overload's own correct result on both CPS outcomes. The flagged
Continuation-param `edge` edge case (a non-suspend sibling sharing its suspend twin's parameter descriptor,
differing only in return type) measured Outcome A on both the pickler level and the real pipeline: zero
Kettle warnings, zero runtime-backing skips, two distinct real signed names, real JVM execution of both
members. The closing gate (six modules, `--rerun-tasks`) produced exactly one failure — a pre-existing,
already-disclosed-by-`53-GATE-EVIDENCE.md`, out-of-scope `kettle-runtime` `FutureContinuation` Unit-boxing
finding reproduced by Phase 53's own test class, not any Phase 54-authored test: 139/271/534/518/244/37
tests, 0 failures/errors across five modules, that one disclosed finding in `kettle-compiler-plugin`, 1
pre-existing env-gated skip in `kettle-testkit`. `54-GATE-EVIDENCE.md` records both SC verdicts with real,
quoted evidence, the Wave 0 ground truth, the edge-case outcome, and a frozen-boundary scope proof
(`src/main` changes confined to the one additive `TastyInspector.kt` file).
SUSPEND-05 is now Validated (7/8 total requirements).
NEXT STEP: `/gsd:plan-phase 55` (Milestone Acceptance — Real End-to-End Proof, SUSPEND-08).

*Previously (2026-09-24, superseded by the above):* v1.7 Suspend Function Support — Phase 53 CLOSED (3/3
plans, SUSPEND-04 Validated, SC1-SC4 all PASS), Phase 54 (Overloaded Suspend/Non-Suspend Pairs, SUSPEND-05)
is next (2026-09-24).
Phase 53 (Suspend Class/Interface Members) widened its own scope during `/gsd:discuss-phase 53` to cover
interface default methods (SC3) and open/override virtual dispatch (SC4) alongside the original concrete
class member (SC1) and abstract interface DAO/service member (SC2). 53-01's Wave 0 measured kotlinc's real
descriptors/access-flags for every shape and confirmed every Scala call site Kettle's TASTY produces resolves
on kotlinc's real class hierarchy — CONFIRMING RESEARCH.md's "pure verification, zero new bytecode" premise
— then closed the reserved `RuntimeBackingKind.SUSPEND_FORWARD` hook with a verify-only spec + pass branch,
test-first (one correction along the way: `Greeting$DefaultImpls` IS emitted by the pinned toolchain, harmless
since every call site resolves against the real default method directly). 53-02 proved all four SC shapes by
real JVM execution on both CPS outcomes: SC1 (`Counter`, 4/4 PASS), SC2 (`UserDao`/`Store<T>`, 4/5 PASS, one
real, located, non-blocking finding — a Unit-returning suspend member resumes with `kotlin.Unit` not Scala's
`()`, a `kettle-runtime` adapter-layer gap out of this phase's scope, never weakened), SC3 (`Greeting`
default method, 5/5 PASS, unoverridden and overridden), SC4 (`Repo`/`CachedRepo` open/override, 4/4 PASS —
the first proof anywhere in the repo that an overridden method dispatches to the subclass through a
Kettle-derived facade). 53-03 (this closing plan) measured the one compounding edge planning flagged — a
class/interface suspend member taking/returning a `@JvmInline` value class — against its non-suspend twin,
resolved as Outcome A: the existing 51-02 `SUSPEND_VALUE_CLASS_COMPOUNDING` refusal already covers
class/interface members with ZERO `src/main` change, since `mapClassDef` routes every member through the
same `KFunctionDecl.map` call site a top-level/extension function uses. The closing gate (six modules) ran
genuinely clean on its second attempt (the first hit a disclosed, transient, unrelated `kettle-runtime`
classpath race from a concurrent out-of-scope edit session): 139/266/530/506/244/37 tests, 0 failures/errors
across five modules, exactly the one already-disclosed SC2 Unit-return finding in `kettle-compiler-plugin`.
`53-GATE-EVIDENCE.md` records all four SC verdicts with real, quoted evidence (SC2 PASS carries the disclosed
limitation, argued explicitly, not dropped), the Wave 0 ground truth, the value-class outcome, and a
frozen-boundary scope proof (`src/main` changes confined to `RuntimeBackingSpec.kt`/`RuntimeBackingPass.kt`).
SUSPEND-04 is now Validated (6/8 total requirements).
NEXT STEP: `/gsd:plan-phase 54` (Overloaded Suspend/Non-Suspend Pairs, SUSPEND-05).

*Previously (2026-09-24, superseded by the above):* v1.7 Suspend Function Support — Phase 52 CLOSED (both
plans, SUSPEND-03 Validated, SC1+SC2 both PASS), Phase 53 (Suspend Class/Interface Members, SUSPEND-04) is
next (2026-09-24).
Phase 51 delivered the base ABI mapping: a derived suspend facade gets a trailing `using
kotlin.coroutines.Continuation[T]` clause and a `T | CoroutineSuspended` return type, erasing
unconditionally to `Object` (real, measured, not assumed). Two named refusals shipped:
`SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING` and `SUSPEND_VALUE_CLASS_COMPOUNDING` (the latter's real cause —
`SuspendRuntimeBacking.verify`'s exact-name host lookup can't resolve kotlinc's value-class-mangled
method name — was measured, not guessed). `51-GATE-EVIDENCE.md`/`51-VERIFICATION.md` both green.
After closing, `kettle-runtime`'s `FutureContinuation.callSuspend` was reopened by explicit user
instruction and changed from a plain function parameter to a Scala 3 context function
(`Continuation[T] ?=> T | CoroutineSuspended`), verified safe for existing Kotlin callers via a real
scratch compile+run before touching the already-shipped module (context functions erase to the same
`scala.Function1` shape as plain functions). `SuspendAbiConstructionAcceptanceTest.kt`'s four call sites
were simplified to `callSuspend(f())` (dropping manual `using` threading and, once confirmed safe via a
second scratch test, explicit `[T]` type arguments too — inference works in every real fixture). Also
this window: `classOf<T>()`/`primitiveClassOf<T>()` reified test helpers added to `kettle-runtime` and
`kettle-compiler-plugin` test support, replacing `::class.java`/`javaPrimitiveType!!` call sites
repo-wide, per explicit user direction (readability, not deduplication — user's own stated rationale).
`52-CONTEXT.md` found zero founder-level gray areas: the phase composes two already-independent,
already-proven mechanisms (extension-receiver-as-leading-param from EXT-01/02, and Phase 51's trailing
`using Continuation` clause) with no new design surface; `VarargOverloadDisambiguationSuspendTest.kt`
already proves the exact composed descriptor shape at unit level.
Phase 52 then executed both its plans: 52-01 proved SC1 (receiver-leading, `Continuation`-trailing, matching
kotlinc's real compiled descriptor) and SC2 (real JVM execution on both the did-not-suspend and
did-suspend-and-resumed paths) with zero `src/main` changes. 52-02 (this closing plan) measured the one
receiver-side compounding edge planning flagged — a `@JvmInline` value class as an extension function's
RECEIVER — against its non-suspend twin, and resolved it as outcome C: both twins refused identically by the
pre-existing, already-named FUTURE-05 value-class-receiver gap, not a SUSPEND-03-specific one, so no
`src/main` change was needed here either. `52-GATE-EVIDENCE.md` records both SC verdicts PASS. SUSPEND-03 is
now Validated (5/8 total requirements).
NEXT STEP: `/gsd:plan-phase 53` (Suspend Class/Interface Members, SUSPEND-04).

*Previously (2026-09-24, superseded by the above):* v1.7 Suspend Function Support — Phase 50 CLOSED (all 4 plans, SUSPEND-06/07 Validated, independently
re-verified 4/4), Phase 51 (Suspend ABI Construction — Base Mapping, SUSPEND-02) context gathered
(2026-09-24). v1.7 Suspend Function Support — Phase 50 (kettle-runtime,
SUSPEND-06/07), plan 50-03 executed. Phase 49 (SUSPEND-01) is CLOSED (see YAML `status`/`stopped_at` above). Phase 50 has 4 plans
(50-01..50-04) planned and committed. Plan 50-01 (Wave 0 build spike) is executed: `:kettle-runtime` module
stands up with Gradle's built-in scala plugin co-applied with kotlin.jvm, both Scala legs (LTS 3.3.8 /
latest 3.9.0) pass under the persisted configuration cache, and a `checkRuntimePurity` guard (proven on two
real, reverted violations) is wired into `:kettle-runtime:check`. Evidence in
`.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-01-build-spike.txt` and
`50-01-SUMMARY.md`. Plan 50-02 (real `Continuation`/`CoroutineSuspended` bindings) is executed, test-first:
`Continuation[T]` is a pure type alias of `kotlin.coroutines.Continuation[T]` (no reimplemented class), and
`CoroutineSuspended` is an opaque type whose singleton is reached via
`MethodHandles.publicLookup().findStatic(classOf[IntrinsicsKt], "getCOROUTINE_SUSPENDED", ...)` — the direct
call form was re-measured in this plan's own execution and confirmed NOT to compile, matching
49-VERDICT.md SC2's finding — with `unapply` compiling to `if_acmpne` (reference identity, not `equals`).
`CoroutineSuspendedIdentityTest` is 5/5 green on both Scala legs. Real compiled Kotlin suspend fixtures
(`syncSuccess`/`syncThrow`/`asyncSuccess`/`asyncFailure`/`resumesTwice`) and test support
(`SuspendFixture`/`ScalaSentinel`/`DiscardingContinuation`) exist in `kettle-runtime`'s test sources. Evidence
in `.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-02-sentinel-binding.txt`
and `50-02-SUMMARY.md`. One auto-fixed test bug along the way (Rule 1): the plan's own Task 1 test asserted
`assertSame` on independently-boxed `Integer`s, which is not a valid identity check — switched to
`assertEquals`. Plan 50-03 (`FutureContinuation`, the `scala.concurrent.Future` CPS adapter) is now also
executed, test-first: `FutureContinuation[T]` genuinely `implements kotlin.coroutines.Continuation<T>`
(javap-confirmed) and drives a `Promise[T]` to completion via `callSuspend`, resolving every real CPS
outcome against the 50-02 fixtures — synchronous success/throw and suspend-then-resume success/failure from
a background thread — each with its own dedicated test (`FutureContinuationOutcomesTest`, 5/5, ROADMAP SC3).
The locked log-and-drop double-resumeWith policy (first outcome wins; a later one is logged via
`java.util.logging` at WARNING and dropped, never thrown) is exercised by five deliberate tests including
the real compiled `resumesTwice` fixture (`DoubleResumeWithTest`, 5/5, ROADMAP SC4). Both test classes pass
on both Scala legs; module total 15/15 on `./gradlew :kettle-runtime:check` (purity guard stays green).
Evidence in
`.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-03-future-adapter.txt` and
`50-03-SUMMARY.md`. One auto-fixed test bug along the way (Rule 1): the plan's own prescribed
`assertDoesNotThrow` wrapper around a `Future`-returning lambda did not compile (JUnit's
`Executable`/`ThrowingSupplier<T>` overloads are ambiguous there) — removed, since a throwing `callSuspend`
already fails the test on its own. Also encountered and worked around: `CoroutineSuspended.scala` (out of
this plan's scope) was observed being actively edited by a concurrent, unrelated IntelliJ Scala-compile
session mid-execution, transiently breaking the module compile twice; handled by waiting for it to stabilize
back to its committed content rather than reverting or fighting the concurrent edit — never staged or
committed by this plan. SUSPEND-06/SUSPEND-07 both stay deliberately Pending in REQUIREMENTS.md (this plan's
own `important_context` instructs skipping that bookkeeping; only 50-04's closing step ticks them). Per this
plan's own instructions, no `gsd-tools` state/roadmap/requirements-mutating subcommand was invoked; this
note is the only planning-doc hand-edit made after 50-03 (ROADMAP.md and REQUIREMENTS.md are untouched by
design — see 50-03's own `important_context`, which defers both to plan 50-04's closing bookkeeping step).
NEXT STEP: continue Phase 50 execution with plan 50-04 (closing bookkeeping: ticks SUSPEND-06/SUSPEND-07).

Everything below this point (including the stale "Phase 49 of 55 — Not started" block immediately following)
is v1.6-and-earlier / pre-50-01 history, retained for continuity and NOT corrected here — see the YAML
`status`/`stopped_at` fields above and this note for the current, accurate position.

Phase: 49 of 55 (Ground-Truth Spike & Suspend Detection) — Not started
Plan: 0 of TBD in current phase
Status: Ready to plan
Last activity: 2026-09-23 — ROADMAP.md/REQUIREMENTS.md/STATE.md written for v1.7 (7 phases, 8/8
  requirements mapped)

Progress: [░░░░░░░░░░] 0%

Phase: 47 of 48 (JUnit5 Parallel Wall-Clock Gap Closure — SPEED-04) — CLOSED 2026-09-22, 3/3 plans
  complete. v1.6 now has six phases closed (42, 43, 44, 45, 46, 47 — 21/21 executed plans) and one open
  (48, 4 plans planned, 0 executed); 10/11 requirements Validated. Plan 47-03 (CLOSING) proved the frozen
  boundary from git rather than asserting it, with every number attribution-filtered to Phase 47's own
  commits so a concurrently-executing Phase 48 could not false-fail it (`SCOPE-FOREIGN-COMMITS: 2`,
  disclosed by sha and subject): `SCOPE-NON-PLANNING-FILES-CHANGED: 0`, `SCOPE-BUILD-FILES-CHANGED: 0`,
  `SCOPE-GRADLE-PLUGIN-DIFF-LINES: 0`, `SCOPE-BOUNDARY-VIOLATIONS: 0`, and SC4's exclusion line proved on
  its TEXT at the line number `grep -n` really returned (`SC4-LINE-NUMBER: 301`, `SC4-LINE-INTACT: yes`).
  It then ran the three target modules green on the auto-detected toolchain with `JAVA_HOME` unset
  (45 classes / 481 tests / 0 failures / 0 errors, `GATE-CONFIG-CACHE-USED: no`), so the phase's conclusion
  does not leave an unconfigured developer with an unverified suite.
  The phase's real outcome in one line: Phase 45's blocking `PARALLEL-SPEEDUP-RATIO: 0.95` was never a
  property of the JUnit5 configuration alone — it required the JVM's architecture COMBINED WITH Gradle's
  own project-level parallelism contending for the same cores. The same byte-identical configuration
  measures `CONTROL-ISOLATED-SPEEDUP-RATIO: 0.939` on the auto-detected x86_64-under-Rosetta JDK and
  `NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143` on a native aarch64 JDK 21 with `--no-parallel` (`ARCH-RATIO-FLIPS:
  yes`, `SAME-CONFIG-BOTH-LEGS: yes`, N=9 per leg, `ZERO-SAMPLE-OVERLAP: yes`, both validity guards held) —
  but under this repo's own default `org.gradle.parallel=true`, the JDK swap alone only reaches
  `P45-COMPARABLE-SPEEDUP-RATIO: 0.964`, still a slowdown. With
  `REPEAT-GREEN-RUNS: 5` / `REPEAT-NEW-FLAKES: 0` at Phase 45's own flake bar. `47-GATE-EVIDENCE.md` renders
  SC1 PASS, SC2 PASS, SC3 N/A (its "no genuine reduction" precondition did not occur) and SC4 PASS.
  The lever is the test JVM's `os.arch`/JDK selection, so the phase changed no repo file at all;
  `gradle/gradle-daemon-jvm.properties` was rejected on the record and not created. The win is recorded at
  its real size and with its limits: `CEILING-REALISED-SAVING-SECONDS: 0.198`,
  `CEILING-FIXED-COST-FRACTION: 0.658`, `CEILING-AMDAHL-MAX-RATIO: 1.356`, and absorbed entirely under this
  repo's default `org.gradle.parallel=true` (`P45-COMPARABLE-SPEEDUP-RATIO: 0.964`,
  `GRADLE-OVERLAP-START-SPREAD-MS: 52` — Gradle's project-level parallelism and JUnit5's class-level
  parallelism compete for the same 10 cores rather than stacking). Measured on one development host; not
  measured on CI. SPEED-04 ticked `[x]`/Validated with those limits carried in the requirement note itself;
  `[x]` count 9 -> 10. SPEED-05 untouched in every file.
  NEXT STEP: Phase 48 (Configuration-Cache Full-Gate Fix, SPEED-05) — v1.6's last open phase, 4 plans
  planned and 0 executed, owning the milestone's one remaining Pending requirement
  (`GATE-CC-OPTIN-MODE: flag-only` after a repo-wide opt-in was proved to break `./gradlew check` on every
  fresh checkout, and `:kettle-gradle-plugin:test` still cannot be stored in the cache). The v1.6
  milestone-close lifecycle (audit -> complete -> cleanup) cannot run until it closes, and this plan
  deliberately does not declare the milestone shipped.
  Phase 46 (dotc Context-Reuse Canary Spike — High-Risk, Canary-Gated) — CLOSED 2026-09-22, 3/3 plans
  complete. **(Superseded: this was believed to be v1.6's last phase at the time; the milestone audit then
  added Phases 47 and 48.)** All five phases (42, 43, 44, 45, 46) are closed, 18/18 plans
  executed, 9/11 requirements Validated. Plan 46-03 (CLOSING) proved the scope claim from git rather than
  asserting it (`SCOPE-SCALAORACLE-DIFF-LINES: 0` — `ScalaOracle.kt` byte-unchanged;
  `SCOPE-MAIN-SRC-FILES-CHANGED: 0`; `SCOPE-TEST-SRC-FILES-CHANGED: 2`;
  `SCOPE-PRE-EXISTING-TEST-CLASSES-CHANGED: 0`; `SCOPE-BOUNDARY-VIOLATIONS: 0`), ran the three-module gate
  green on both Scala legs (124 classes / 838 tests / 0 failures per leg, no configuration cache), and wrote
  the two closing documents. `46-GATE-EVIDENCE.md` renders SC1 PASS, SC2 PASS, SC3 PARTIAL and SC4 PASS;
  `46-VERDICT.md` records `## Verdict: NO-GO` with the mechanism explicitly NOT applied repo-wide.
  The phase's real outcome in one line: the dotc `ContextBase`-reuse mechanism works and is ~5x faster per
  compile (`TIMING-LATEST-RATIO: 5.06`, `TIMING-LTS-RATIO: 5.79`), and it is unsafe for `ScalaOracle`'s
  workload — both canaries RED under reuse on both legs (`LTS-MATCHES-LATEST: yes`), because the shared
  `Definitions` that makes reuse cheap is the same one that lets an earlier compile's symbols answer a later
  compile's lookups, and dotc exposes no supported purge between runs. Nothing was adopted; the mechanism is
  two `internal` test files that nothing in the build ever activates. SPEED-06 ticked `[x]`/Validated on its
  own literal wording (a canary-gated, correctly-scoped spike, gated before being trusted — not a working
  mechanism); `[x]` count 8 -> 9. Zero `kettle-*/src/main` files changed anywhere in the phase.
  NEXT STEP: Phase 46 was v1.6's LAST phase, so what follows is the v1.6 milestone-close lifecycle
  (audit -> complete -> cleanup), NOT another phase. This plan deliberately does not declare the milestone
  shipped. Still open in the milestone: SPEED-04 (Pending — the JUnit5 class-level parallel config is real,
  correctly scoped and flake-free but measured `PARALLEL-SPEEDUP-RATIO: 0.95`, a ~5% slowdown, where its
  gating SC2 requires a measured reduction) and SPEED-05 (Pending — `GATE-CC-OPTIN-MODE: flag-only` after a
  repo-wide configuration-cache opt-in was proved to break `./gradlew check` on every fresh checkout, and
  `CC-RUN2-REUSED-CACHE: no`); both were left honestly Pending by Phase 45 with their measured gaps named
  and ranked follow-ups recorded in that phase's `deferred-items.md`.
  Phase 45 (Test Execution Speedups — Flake Fix, JUnit5 Parallel, Configuration Cache) — CLOSED
  2026-09-22, 4/4 plans complete. Plan 45-04 (CLOSING) ran the project's real blanket gate at full scale
  twice: once with `--configuration-cache` (OVERALL FAIL on both legs, zero tests executed — a real,
  newly-found store-time incompatibility in `:kettle-gradle-plugin:test`), then, after reverting plan
  45-03's repo-wide configuration-cache opt-in to flag-only (`df94d7b6`), once more at default args —
  reaching `OVERALL: PASS`, the first ever produced by `scripts/blanket-gate.sh`, with 268 classes /
  1800 tests / 0 failures per leg and 00:54:03 wall clock. `45-GATE-EVIDENCE.md` renders SC1 PASS,
  SC2 PARTIAL (`PARALLEL-SPEEDUP-RATIO: 0.95`, a slowdown), SC3 PARTIAL (1 unresolved problem per leg on a
  fresh checkout) and SC4 FAIL (`CC-RUN2-REUSED-CACHE: no`). SPEED-03 ticked `[x]`/Validated; SPEED-04 and
  SPEED-05 left honestly Pending with their measured gaps named. Zero `kettle-*/src/main` files changed
  anywhere in the phase; the net `gradle.properties` diff across the phase is comment-only. The structural
  configuration-cache blocker is written up in the phase's `deferred-items.md` with ranked follow-ups.
  Phase 43 (Feature Parity Tables, Grounded Audit) — CLOSED 2026-09-18, 4/4 plans complete. Plan 43-04
  (CLOSING) added the `### Audit notes` subsection (five caught discrepancies D1-D5, plus a "deliberately not
  given their own construct rows" list), repaired the four stale `.planning/phases/2[5678]-*` citation paths,
  ran the full grounding audit for real, and wrote `43-GATE-EVIDENCE.md` — SC1-SC4 all `## Verdict: PASS`.
  `docs/FEATURE_PARITY.md` carries 57 Supported rows across six subsections and 38 Unsupported/Deferred/
  Out-of-scope rows across two sub-buckets, 95 grounded rows total. DOCS-04/DOCS-05 both ticked
  `[x]`/Validated. Phase 44 (Blanket Gate
  Consolidation & Worktree Parallelism) — CLOSED 2026-09-17, 3/3 plans complete. `44-GATE-EVIDENCE.md`
  renders SC1/SC2/SC3 `## Verdict: PASS` and SC4 `## Verdict: PARTIAL`. SPEED-01/SPEED-02 both ticked
  `[x]`/Validated. Phase 42 (Core Docs Refresh) — CLOSED 2026-09-17, 4/4 plans complete, DOCS-01/02/03
  Validated (retained here for continuity). Documentation track (Phases 42-43) is now FULLY CLOSED —
  DOCS-01..05 all Validated. Phase 45 (Test Execution Speedups — Flake Fix, JUnit5
  Parallel, Configuration Cache) — PLANNED 2026-09-18, 4 plans across 3 waves committed, zero executed;
  SPEED-03/04/05 all still `[ ]`/Pending, and only plan 45-04 (CLOSING) may tick them. It inherits an
  unmodified `build.gradle.kts`/`gradle.properties` and the real, committed `scripts/blanket-gate.sh`. Both tracks were independent
  starting points; the Documentation track has no further phases scheduled in this milestone.
Plan: 45-04 (CLOSING) — COMPLETE (two full-scale gate runs, the configuration-cache opt-in revert,
  `45-GATE-EVIDENCE.md`, SPEED-03/04/05 bookkeeping — Phase 45 fully closed, 4/4 plans)
Status: Plan 45-04 COMPLETE 2026-09-22 — the phase's own gate found a real regression introduced earlier in
  the same phase: plan 45-03's persisted `org.gradle.configuration-cache=true` sat on top of a store-time
  incompatibility invisible on a warm checkout, making `./gradlew check` fail in 3 seconds on every fresh
  clone, CI checkout and gate worktree. Three candidate narrow fixes were measured and all failed (the
  decisive diagnostic: removing the argument provider entirely still fails), so the opt-in was reverted to
  flag-only in `df94d7b6` and the structural blocker recorded in `deferred-items.md`. The re-run gate then
  produced `scripts/blanket-gate.sh`'s first-ever `OVERALL: PASS` — both legs green, 268 classes / 1800
  tests / 0 failures / 0 errors each, 124/124 actionable tasks executed each, 00:54:03 wall clock, zero HTTP
  429s, TargetNameSpikeTest green on both legs with no re-run. `45-GATE-EVIDENCE.md` renders SC1 PASS,
  SC2 PARTIAL, SC3 PARTIAL, SC4 FAIL. SPEED-03 ticked `[x]`/Validated in REQUIREMENTS.md (Coverage
  7/11 -> 8/11); SPEED-04 and SPEED-05 stay `[ ]`/Pending, each carrying a one-sentence measured note naming
  exactly what is missing. ROADMAP.md's Phase 45 checklist line, all four plan entries and Progress row are
  flipped to complete (4/4, 2026-09-22), and Phase 46's `**Depends on**` block now records what Phase 45
  changed in the build. Phase 45 is CLOSED; only Phase 46 remains in v1.6.
  Next: `/gsd:plan-phase 46`.

Prior status: Plan 43-04 COMPLETE 2026-09-18 — `docs/FEATURE_PARITY.md`'s `### Audit notes` subsection names five
  caught grounding discrepancies (D1 conflated context-receivers/Raise row, D2 stale enclosing-class-
  type-parameter-bound enum label, D3 stale Build/Toolchain rows, D4 coarse out-of-scope/deferred
  classification conflict, D5 unsigned-arithmetic bucket conflict) and its own justified-omissions list; the
  four stale `.planning/phases/2[5678]-*` citation paths in the Delivery-mechanisms table are repaired to
  their real `.planning/milestones/v1.3-phases/2[5678]-*` locations. `43-GATE-EVIDENCE.md` renders SC1-SC4
  all `## Verdict: PASS`, quoting `evidence/43-citation-check.txt` (106 citations, one intentional
  placeholder unresolved) and `evidence/43-construct-crossref.txt` (195-entry SC3 cross-reference, 134
  PRESENT/61 OMITTED/0 UNACCOUNTED). DOCS-04 and DOCS-05 both ticked `[x]`/Validated in REQUIREMENTS.md
  (Coverage 5/11 -> 7/11). ROADMAP.md's Phase 43 checklist/plan-list/Progress-table row all flipped to
  complete (4/4, 2026-09-18). Phase 43 is CLOSED; the Documentation track (Phases 42-43) has no further
  phases in this milestone. Next: `/gsd:plan-phase 45` (Test Suite Speed track).
Last activity: 2026-09-22 — Executed plan 45-04 (CLOSING, autonomous, 3 tasks) top to bottom, closing Phase
  45. Ran the real blanket gate twice at full scale, found and fixed a real regression the phase itself had
  introduced (the persisted configuration-cache opt-in), reached the blanket-gate script's first-ever
  `OVERALL: PASS`, and made the SPEED-03/04/05 bookkeeping call with two requirements left honestly Pending.
  See the frontmatter `last_activity` entry above and
  `.planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/45-04-SUMMARY.md`
  for full detail. NEXT STEP: `/gsd:plan-phase 46` (dotc Context-Reuse Canary Spike), the last v1.6 phase.

Prior activity: 2026-09-18 — Executed plan 43-04 (CLOSING, autonomous, 3 tasks) top to bottom, closing Phase
  43. See `.planning/phases/43-feature-parity-tables-grounded-audit/43-04-SUMMARY.md` for full detail.

Prior activity (retained for continuity):

Last activity: 2026-09-17 — Executed plan 44-03 (CLOSING, autonomous, 3 tasks) top to bottom, after plan
  44-02's own smoke-tested `scripts/blanket-gate.sh` landed. Ran the real mechanism at full scale THREE
  times; none reached `OVERALL: PASS`, but every failure traced to one of exactly two classified,
  non-regression causes (the tracked `TargetNameSpikeTest` flake, or a newly-discovered concurrency-specific
  contention effect — a local `GradleRunner`-teardown race in attempt 1, external Maven/Gradle-Plugin-Portal
  `429` rate-limiting in attempts 2 and 3). SC2/SC3 measured `PASS`; SC4 measured `PARTIAL` (1.94x/1.45x
  approximate speedup from attempt 1's own complete-task-graph run). Wrote `44-GATE-EVIDENCE.md` (SC1-3
  PASS, SC4 PARTIAL, a git-computed Frozen boundary showing zero build files touched anywhere in the phase,
  a New findings section naming both concurrency discoveries, and a retired-37-03-hazard section proven
  under real failure conditions). Made the SPEED-01/SPEED-02 bookkeeping call (both ticked, gated on SC1-3
  per this plan's own instruction, independent of SC4's own PARTIAL verdict). Full detail in the frontmatter
  `last_activity` entry above and `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/
  44-03-SUMMARY.md`. NEXT STEP: `/gsd:plan-phase 43` (Documentation track) and/or `/gsd:plan-phase 45` (Test
  Suite Speed track).

  2026-09-17 — Executed plan 42-04 (CLOSING, autonomous, 2 tasks) top to bottom, after all
  three wave-1 plans (42-01/42-02/42-03) landed. Task 1 (`7ce695ef`, docs) measured all four of Phase 42's
  own ROADMAP success criteria for real against the current on-disk content of the three refreshed docs,
  wrote `42-GATE-EVIDENCE.md` (SC1/SC2/SC3/SC4 all `## Verdict: PASS`, quoting real grep/diff output), and
  committed `evidence/42-docs-diffstat.txt` (a real `git diff --stat`/`--numstat` over the three files
  since the phase's own real start anchor). One Rule-3 deviation: the plan's own primary anchor-resolution
  command (grep for the earliest `docs(42-0` commit subject) collided with an unrelated, much older Phase
  42 from a prior milestone reusing the same phase number; fell back to the plan's own documented fallback
  anchor (`docs(42): create phase plan`, `60d92e01`), which correctly predates all five of this phase's
  real docs-touching commits. The diffstat's own "changed outside docs/.planning" check found one file,
  `.gitignore` — traced to Phase 44's own concurrent commit (`ee402376`), not Phase 42 scope creep,
  documented in the gate evidence's own "Scope boundary" section. Task 2 made the DOCS-01/02/03 bookkeeping
  call — all three ticked `[x]`/Validated in `REQUIREMENTS.md` (each naming `42-GATE-EVIDENCE.md`,
  Traceability rows flipped to Validated, Coverage block updated to 3/11 Validated), `ROADMAP.md`'s v1.6
  checklist/Phase-42-details/Progress-table row all flipped to complete (4/4, 2026-09-17), and this
  `STATE.md` update recording Phase 42 CLOSED. See
  `.planning/phases/42-core-docs-refresh-architecture-usage-modules/42-GATE-EVIDENCE.md` and
  `.planning/phases/42-core-docs-refresh-architecture-usage-modules/42-04-SUMMARY.md`. NEXT STEP:
  `/gsd:plan-phase 43` (Documentation track) and/or continue Phase 44 (plan 44-02).

  2026-09-17 — Executed plan 42-03 (autonomous, 2 tasks): Task 1 (`b2e9800c`) audited every
  snippet coordinate/version literal in `docs/USAGE.md` against the real build files and fixtures (Kotlin
  2.4.0, Scala 3.9.0, Mill 1.0.6/`kettle-mill-plugin_mill1_3`, sbt 1.10.7, arrow-core 2.2.3/arrow-core-jvm) —
  all already correct, zero literal corrections needed — and stripped `.planning/...` citations plus
  "measured" process flavor from the sbt/Mill/scala-cli sections. Task 2 appended a `## Worked example`
  section pointing at `examples/consumer-showcase`, naming all four real unversioned coordinates
  (`http4k-core`, `kotlinx-datetime-jvm`, `okhttp-jvm`, `arrow-core-jvm`) without duplicating the README's
  own findings. **Deviation:** Task 2's own diff landed inside the same concurrent, unrelated commit
  (`ee402376`, `chore(44-01)`) that also swept in 42-02's Task 1 — parallel plan executors sharing this one
  working directory; `docs/USAGE.md`'s content at `HEAD` was independently re-verified against every
  acceptance criterion in `42-03-PLAN.md` (all four delivery layers present, `<kettle-version>` intact x5,
  zero `.planning`/`Phase N`/`measured` occurrences, Worked example section last and correctly linked) — no
  history rewrite attempted, per git-safety rules, since other agents were still committing to the branch.
  DOCS-02 deliberately left `[ ]` (plan 42-04 owns that call). See
  `.planning/phases/42-core-docs-refresh-architecture-usage-modules/42-03-SUMMARY.md`. NEXT STEP: plan 42-04
  (CLOSING).

Phase 44 (Test Suite Speed track) — plan 44-01 EXECUTED 2026-09-17 (autonomous, 2 tasks), concurrently with
  the Phase 42 executor above (independent track, zero file overlap by design; see 42-03's own "Deviation"
  note above for the shared cross-contamination this concurrency caused). Task 1 (`ee402376`, chore) added
  the `.gate-worktrees/` gitignore entry plan 44-02's `scripts/blanket-gate.sh` depends on, and captured all
  nine required Gradle `--dry-run` task-graph transcripts (the 8-command gate's seven module commands plus
  root `check` on both the 3.9.0 and 3.3.8 legs) — all `BUILD SUCCESSFUL`, zero failures. Task 2 (`be7967a5`,
  docs) computed the coverage diff and wrote `evidence/44-01-check-coverage-diff.txt`: measured
  `TASKS-IN-8-COMMAND-UNION-MISSING-FROM-ROOT-CHECK: 0` (187-task union vs. root `check`'s own 268-task
  graph, 81 tasks gained including the entire `kettle-util` module), `LEG-TASK-GRAPH-DIFF-LINES: 0` (the task
  graph is byte-identical on both Scala legs), all ten subprojects' own root-`check` wiring re-confirmed by
  name, rendering `## Verdict: PASS`. **Deviation (cross-contamination, same class as 42-03's own note
  above):** Task 1's own commit (`ee402376`) absorbed the concurrent Phase 42 executor's own staged
  `docs/ARCHITECTURE.md`/`docs/USAGE.md` changes (git index race between the two agents' near-simultaneous
  `git add`/`git commit` calls) — confirmed via `git diff --name-only ee402376^ be7967a5` that this plan's
  OWN two commits touch exactly `.gitignore` and the one evidence file; no history rewrite attempted per
  git-safety rules while the other agent was still committing; Task 2's own commit was preceded by an
  explicit `git diff --cached --name-only` staged-file check to avoid repeating it (`be7967a5` is clean, one
  file). SPEED-01/SPEED-02 deliberately left `[ ]` in `REQUIREMENTS.md` per 44-01-PLAN.md's own instruction —
  plan 44-03 (CLOSING) owns that bookkeeping call. See
  `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/44-01-SUMMARY.md` and
  `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/evidence/44-01-check-coverage-diff.txt`.
  NEXT STEP: plan 44-02 (`scripts/blanket-gate.sh`).

  2026-09-17 — Executed plan 44-02 (autonomous, 2 tasks), resuming a prior session interrupted by an
  API rate limit after Task 1 had already landed (`864dfb92` feat, `548a1243` fix). Task 1 verified
  complete on disk and in git history rather than redone. Task 2 (`21a2edcd`, feat) ran
  `scripts/blanket-gate.sh` for real twice: Run A (`:kettle-model:test` both legs) proved the all-green
  concurrent path (`OVERALL: PASS`, `EXIT: 0`, both worktrees removed, overlapping per-leg timestamps);
  Run B (unknown task on `lts`, `:kettle-compiler-plugin:test` on `latest`) proved the fail-one/
  cancel-the-other path (`lts` FAIL keeps its worktree, `latest` CANCELLED in 17s vs. its own 8m 31s/9m
  29s historical baseline, worktree removed, daemon confirmed stopped via a `GRADLE_USER_HOME`-scoped
  `./gradlew --stop`, `OVERALL: FAIL`, `EXIT: 1`). Both runs left the main checkout clean and
  `.gate-worktrees`-free in `git worktree list` afterward. Real transcripts committed as
  `evidence/44-02-smoke-green.txt`/`evidence/44-02-smoke-failure-cancel.txt`. SPEED-01/SPEED-02
  deliberately left `[ ]` in `REQUIREMENTS.md`, and `ROADMAP.md`'s Phase 44 checkboxes/Progress row
  deliberately untouched, per 44-02-PLAN.md's own `<output>` instruction — plan 44-03 (CLOSING) owns that
  bookkeeping call. See
  `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/44-02-SUMMARY.md`. NEXT STEP: plan
  44-03 (CLOSING, the real ~1-hour blanket gate run).

Progress: [███░░░░░░░] ~29% of v1.6 (5/~TBD plans across 5 phases, this update's own count; Phase 42
  CLOSED at 4/4 plans, Phase 44 known at 3 plans (1/3 complete), Phases 43/45/46 plan counts TBD until
  planned)

v1.5 (Engine Gap Closure) fully shipped and archived 2026-09-17 — history retained below for continuity.

Phase 41 of 41 (Milestone Acceptance — Consumer-Showcase Rewrite) — CLOSED, 5/5 plans complete
Plan: 41-05 of 41-05 — COMPLETE.
Status: Phase 41 CLOSED 2026-09-17 — all 5 plans complete, `41-GATE-EVIDENCE.md` renders SC1-3 PASS/SC4-5
  PARTIAL, EXAMPLE-02 left honestly Pending; v1.5 (Engine Gap Closure) is now fully executed, 7/7 phases,
  39/39 plans — see the "Current focus" paragraph above for the measured outcome; full detail in
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-05-SUMMARY.md` and
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-GATE-EVIDENCE.md`.
  Plan 41-04 (verify.sh + README wave) COMPLETE 2026-09-17 — full detail in
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-04-SUMMARY.md`,
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-04-verify-scala-3.3.8.txt`,
  and `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-04-verify-scala-3.9.0.txt`.
  Plan 41-03 (SC4/SC5 wave) COMPLETE 2026-09-17 — full detail in
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-03-SUMMARY.md` and
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-03-run-sh-sc45.txt`.
  Plan 41-02 (SC1/SC2/SC3 swap wave) COMPLETE 2026-09-17 — full detail in
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-02-SUMMARY.md` and
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-02-run-sh-sc123.txt`.
  Plan 41-01 (Wave-0 spike + full workaround sweep) COMPLETE 2026-09-16 — full detail in
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-SPIKE.md`,
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-WORKAROUND-SWEEP.md`, and
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-01-SUMMARY.md`.
  Phase 40.1 (prior phase, now closed) history retained below for continuity.

Phase 40's 7 original plans CLOSED 2026-09-16 (VARARG-01 left Pending, SC1/SC2 measured PARTIAL).
  A 4-plan gap-closure wave (40-08..40-11) was then planned against `40-VERIFICATION.md` to close the
  residual routes-overload Seq-descriptor collision via `@targetName`-based JVM-name disambiguation. Gap
  wave 1 (40-08, SPIKE) COMPLETE 2026-09-16 — measured `@targetName` end to end against real scalac and a
  real JVM on both matrix legs: VERDICT: @targetName WORKS across separate compilation. Gap wave 2 (40-09,
  TASTY-emission half) COMPLETE 2026-09-16 — `VarargOverloadDisambiguation` (the one shared, deterministic
  collision decision) plus `Scala3TreePickler`'s own real `@scala.annotation.targetName` TASTY annotation,
  proven end to end against real `dotc` on both matrix legs (a hand-built two-overload facade compiles
  clean under `-Werror`, resolving `T*` on both to two distinct real JVM names). Gap wave 3 (40-10,
  runtime-backing half) COMPLETE 2026-09-16 — `facadeForwarders` now emits a colliding vararg overload
  under its `VarargOverloadDisambiguation`-decided name instead of reverting it, with the pre-existing
  array-descriptor revert kept as the residual safety net; a permanent synthetic `merge(...)` fixture pair
  proves both overloads LINK and EXECUTE with real `T*` syntax on a real JVM, both matrix legs. Gap wave 4
  (40-11, CLOSING) COMPLETE 2026-09-16 — re-ran plan 40-06's own real-http4k SC1/SC2 tests, flipped from
  record-only to hard-asserted: the derived `Http$package$` facade declares
  `routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair` (Seq-shaped, collision diagnostic absent), and
  real JVM execution of both real http4k overloads returns the correctly Seq-to-array-bridged route-list
  size (`2`/`3`), zero `NoSuchMethodError`, both matrix legs. **VARARG-01 NOW VALIDATED** in
  `REQUIREMENTS.md` — Phase 40 is fully CLOSED, 11/11 plans. See
  `.planning/phases/40-generic-array-vararg-support/40-08-SUMMARY.md`,
  `.planning/phases/40-generic-array-vararg-support/40-09-SUMMARY.md`,
  `.planning/phases/40-generic-array-vararg-support/40-10-SUMMARY.md`,
  `.planning/phases/40-generic-array-vararg-support/40-11-SUMMARY.md`, and
  `.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md` (original 7-plan close plus its
  own "Gap closure" section).
  Phase 40 plan 40-01 (foundational spike + permanent varargFixture infrastructure) COMPLETE 2026-09-16.
  Phase 40 plan 40-02 (generic kotlin.Array<T> representability) COMPLETE 2026-09-16.
  Phase 40 plan 40-03 (KValueParam.varargElementType extraction plumbing) COMPLETE 2026-09-16.
  Phase 40 plan 40-04 (scala.<repeated>[T] pickling + mapper last-param marking) COMPLETE 2026-09-16.
  Phase 40 plan 40-05 (forwarder Seq->Array bridge + synthetic rung-3 GREEN proof) COMPLETE 2026-09-16.
  Phase 40 plan 40-06 (real http4k routes(vararg ...) proof -- SC1/SC2 PARTIAL, SC3/SC4 PASS) COMPLETE
  2026-09-16.
  Phase 40 plan 40-07 (CLOSING: gate evidence, frozen-boundary attribution, VARARG-01 bookkeeping call)
  COMPLETE 2026-09-16 — VARARG-01 LEFT PENDING (measured, not forced).
  Phase 40 plan 40-08 (gap-closure wave 1, SPIKE: measure @targetName against real scalac and a real JVM)
  COMPLETE 2026-09-16 — VERDICT: @targetName WORKS across separate compilation, both matrix legs; VARARG-01
  still NOT ticked (this plan gates 40-09/40-10, it is not the requirement's own closing plan).
Last activity: 2026-09-16 — Executed plan 40-02 (autonomous, 2 tasks) top to bottom. Task 1 (`556c524d`,
  RED) deleted the obsolete negative pinning test (`generic kotlin Array is deliberately NOT
  primitive-array-mapped`) and its now-false `PRIMITIVE_ARRAY_ELEMENTS` KDoc justification, replacing it
  with five positive tests: two in `Scala3TypeMappingTest.kt` for the plain/parametrized-element mapping,
  one in `Scala3TypeMappingTest.kt` for the arity-guard refusal (0 and 2 type arguments), one in
  `Scala3TypeMappingTest.kt` for an unrepresentable element staying refused, and one in
  `kettle-tasty-emitter`'s own `JvmDescriptorsTest.kt` for the exact `javap`-measured `[Lkotlin/Pair;`
  descriptor erasure (placed there rather than in `kettle-mapper` since that module has no dependency on
  `kettle-tasty-emitter` — confirmed via `build.gradle.kts`, no new inter-module dependency added). 3 of 5
  new tests failed pre-fix as expected; the unrepresentable-element test already passed since the
  pre-existing recursive `unrepresentableReason` check already covers any container's type arguments.
  Task 2 (`6fbb2acc`, GREEN) added a `GENERIC_ARRAY` private const + a `toScala3` branch mapping
  `kotlin.Array<T>` to `Scala3TypeRef.array(mappedArguments.single())` (placed after both the primitive-array
  table and BUILTINS so neither is shadowed), plus a matching arity guard in both
  `unrepresentableConstruct`/`unrepresentableReason` reusing the existing, previously-unused
  `UnsupportedConstruct.APPLIED_GENERIC_TYPE` enum entry rather than adding a new row.
  `JvmDescriptors.kt`/`JvmErasure.kt` deliberately untouched (confirmed via `git diff --name-only`) — their
  existing `Array` erasure special case, correct since v1.0 but previously unreachable for a generic-element
  array, now fires correctly. Both `:kettle-mapper:test` and `:kettle-tasty-emitter:test` full suites green,
  zero collateral test-expectation changes needed anywhere in either module. VARARG-01 NOT ticked (this
  plan closes only the type-representability half of the gap; vararg call-site marking and forwarder-side
  ABI bridging are plans 40-03..40-07's own responsibility — matches this project's own
  multi-plan-requirement discipline). An untracked file
  (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/VarargIrProbeTest.kt`) appeared mid-session
  with no corresponding work from this plan — left untouched, not committed, consistent with this project's
  own prior cross-contamination handling precedent (37-07's own finding) given `"parallelization": true`.
  NEXT STEP (as of 40-02): re-plan 40-03..40-07 against PLAN B (likely via `/gsd:plan-phase 40` re-run or
  a manual plan-file rewrite) before resuming Phase 40 execution.

  Executed plan 40-03 (autonomous, 2 tasks, TDD) top to bottom, concurrently with 40-02 per this project's
  own `"parallelization": true` config (zero file overlap by design — 40-03's own `important_context`
  explicitly named this). Task 1 (`b926564b`, RED) added `VarargIrProbeTest.kt` (cloning
  `ContextParameterIrProbeTest`'s capture-and-freeze template) measuring real `IrValueParameter
  .varargElementType` facts against the pinned `kotlin-compiler:2.4.0` — `kotlin.String`/`kotlin.Pair`/
  `kotlin.Int` element types for `echo`/`echoPairs`/`echoInts` (all three MEASURED, matching
  40-RESEARCH.md's own HIGH-confidence claim exactly, no divergence), null for both negative controls —
  plus a final probe driving the real `IrModuleExtractor` pipeline that fails to COMPILE until Task 2 (the
  RED signal). `MetadataMemberExtractionTest.kt` gained two tests for the metadata path's own symmetric
  mapping. Confirmed RED: both modules failed with `Unresolved reference 'varargElementType'`, zero
  `src/main` changes. Task 2 (`9e04e3b3`, GREEN) added `KValueParam.varargElementType: KTypeRef?` (null
  default) plus a derived `isVararg`, appended AFTER `hasDefault` so `KotlinToScala3Mapper`'s three
  existing `{ (name, type) -> ... }` positional destructurings stay untouched; both
  `MetadataTypeMapper.KmValueParameter.toKotlin()` and `IrModuleExtractor.IrValueParameter.toKotlin()`
  populate it. The two OTHER `KValueParam(...)` construction sites in `IrModuleExtractor` (outer-instance
  ctor param, extension receiver) deliberately left untouched — neither is ever built from a parameter that
  can be `vararg`. No `KModuleNormalizer.kt` tolerance needed — `DifferentialEquivalenceTest` stayed green
  with zero changes, confirming the field is genuinely symmetric (unlike Phase 38's metadata-only JVM-ABI
  fields). `kettle-mapper`/`kettle-tasty-emitter` fully untouched (empty `git diff`/grep, confirmed). Full
  verification green (`kettle-model`/`kettle-metadata-frontend`/`kettle-compiler-plugin`, cross-checked
  directly against JUnit XML reports after three of my own overlapping Gradle invocations produced
  infra-level collisions — `java.io.EOFException`/`NoSuchFileException` on the shared
  `test-results/.../binary` files — a solo re-run confirmed `BUILD SUCCESSFUL`, zero failures). VARARG-01
  NOT ticked (plumbing only; plans 40-04..40-07 still own the mapping/pickling/forwarder work). NEXT STEP:
  re-plan 40-04..40-07 against PLAN B before resuming Phase 40 execution.

Executed plan 40-08 (gap-closure wave 1 of 4, SPIKE, autonomous, 2 tasks) top to bottom, after `40-VERIFICATION.md`
  and `/gsd:plan-phase 40 --gaps` (commit `eeeddbb8`) added plans 40-08..40-11 to close VARARG-01's own
  residual routes-overload Seq-descriptor collision. Task 1 (`4bfafb12`) measured `@targetName` end to end
  against real scalac and a real JVM, four arms: a negative control (two same-erasure vararg overloads
  without `@targetName` fail to compile, confirmed via real dotc's own "have the same type ... after
  erasure" diagnostic), the real JVM names dotc emits for two `@targetName`-annotated overloads (read via
  ASM from a real compiled classfile — `pick$vararg$String`/`pick$vararg$Integer`, both
  `(Lscala/collection/immutable/Seq;)I`, no bare `pick` member), a consumer compiled in a SEPARATE scalac
  invocation with the stage-1 SOURCES excluded from its own source list (TASTY-only visibility) resolving
  both overloads by argument type and referencing both distinct real names, and real JVM execution returning
  12 (2 from the `String*` overload + 10 from `Integer*` — a value only correct per-overload dispatch
  produces). VERDICT: `@targetName` WORKS across separate compilation, identically on both Scala 3 matrix
  legs (3.9.0, 3.3.8) — an unambiguous GO signal for plan 40-09. Task 2 (`fe181d27`) captured the verbatim
  real TASTY byte shape of `@targetName` on a `DEFDEF` by reusing `DerivedTastyLoadSweep`'s own isolated-
  classloader `TastyPrinter` reflection (lifted from a private `reader` field to an `internal
  readTasty(file: Path): String` function rather than writing a second reflection copy): `ANNOTATION ->
  TYPEREF(targetName) -> APPLY -> SELECTin(<init>) -> STRINGconst`, with `SHAREDtype`/`TERMREFdirect`/
  `TYPEREFsymbol` address back-references named explicitly under a `REFERENCE SHAPE FOR PLAN 40-09` heading
  for plan 40-09's pickler to mirror rather than guess. Zero `src/main` changes throughout (confirmed empty
  `git status --porcelain -- '*/src/main/*'` after every commit). VARARG-01 deliberately NOT ticked — this
  plan is a measurement spike gating plans 40-09/40-10, not VARARG-01's own closing plan (per
  `40-VERIFICATION.md`'s own gap-closure wave sequencing, that is plan 40-11's job, and only if the real
  http4k execution then actually passes). NEXT STEP (as of 40-08): plan 40-09 (gap wave 2 — the
  TASTY-emission half: `VarargOverloadDisambiguation` + `Scala3TreePickler` emitting a real `@targetName`
  `ANNOTATION`).

Executed plan 40-09 (gap-closure wave 2 of 4, autonomous, 3 tasks, 2 TDD) top to bottom, after plan 40-08's
  own positive VERDICT gated it. Task 1 (`a4034972`) added `VarargOverloadDisambiguation`
  (`dev.kettle.emitter` module root, importable by both `dev.kettle.emitter.pickle` and
  `dev.kettle.emitter.classfile` with neither depending on the other): `descriptorsOf`/`keyOf`/`targetNames`
  -- the facade/host descriptor-pair computation MOVED verbatim out of `RuntimeBackingSpec`'s own private
  `forwarderDescriptors`/`ForwarderDescriptors` (deleted; both of `RuntimeBackingSpec`'s own call sites
  re-pointed, including a second, previously-unlisted `extensionOperatorAliasForwarders` call site found by
  grep, not just the one the plan's own `<interfaces>` block quoted) so the computation exists exactly once
  in the repository, plus a deterministic, order-independent (shuffle/reverse-tested) collision decision
  that names a group `"<name>$vararg$<elementSimpleName>"` only when doing so is genuinely safe -- declining
  (empty map for that group) when the proposed name would collide with a sibling's, with another proposed
  name in the same group, or with any pre-existing method name. Task 2 (`dd6611a9`) added
  `Scala3TreePickler.targetNameAnnotation`, mirroring plan 40-08's own captured reference TASTY byte shape
  (`ANNOTATION -> TYPEREF(targetName) -> APPLY -> SELECTin(<init>) -> STRINGconst`) using the SAME literal
  non-address-sharing convention the pre-existing `annotation`/`constructorApply` pair already uses
  successfully (invariant 1: a back-reference is written out again by name, never as `SHAREDtype` --
  confirmed sufficient by Task 3's own real-`dotc` acceptance, so no adjustment from the plan's own sketch
  was needed); `defDef` gained a defaulted `targetName: String? = null` parameter, appended to `content`
  AFTER `flags` (mirroring `pickleClass`'s own flags-then-annotations order) as `plain(ByteArray(0))` when
  null -- a true byte-for-byte no-op for every non-colliding def; `pickleObject` computes
  `VarargOverloadDisambiguation.targetNames(obj.methods)` exactly ONCE per object, looking each method's own
  entry up by `keyOf`; the class-member `DEFDEF` path (`cls.methods.map { defDef(it, cls) }`) is untouched.
  Task 3 (`639533b1`) proved the whole mechanism end to end: a hand-built `$package` facade carrying
  `merge(String*)`/`merge(Integer*)` (both Seq-shaped-facade-descriptor colliding, mirroring http4k's own
  real `routes(vararg ...)` shape) compiles clean under real `dotc -Werror` on BOTH matrix legs (3.9.0,
  3.3.8), with a separately-written consumer's `T*` calls to both overloads resolving, in its OWN compiled
  bytecode, to the two distinct real names (`merge$vararg$String` / `merge$vararg$Integer`), never the bare,
  ambiguous `merge` -- execution deliberately NOT asserted (no real kotlinc host class exists for a
  hand-built unit; the test's own KDoc names plan 40-10 as the owner of that rung). Zero ground-truth test
  edits anywhere in `kettle-tasty-emitter/src/test` (confirmed via `git diff --stat`), the full module suite
  green throughout, and the frozen boundary holds: `git diff --name-only` against the pre-plan commit
  (`70049916`) touches ONLY `kettle-tasty-emitter/` (`kettle-model`/`kettle-mapper`/
  `kettle-metadata-frontend`/`kettle-compiler-plugin`/`kettle-testkit` all empty-diff confirmed).
  `:kettle-testkit:test --tests "*VarargFixtureTest*"` (the fixture with no colliding overload) stayed
  green, confirming the decision function returns an empty map for it, exactly as expected -- no emitted
  bytecode behaviour changed by this plan. VARARG-01 deliberately NOT ticked -- this plan closes only the
  TASTY-emission half; plan 40-10 owns the runtime-backing half, and only plan 40-11 (closing) makes the
  VARARG-01 bookkeeping call, gated on real http4k execution actually passing.

Executed plan 40-10 (gap-closure wave 3 of 4, autonomous, 2 tasks, 1 TDD) top to bottom, after plan 40-09's
  own TASTY-emission half landed. Task 1 (`99d2dd65`) re-pointed `facadeForwarders`' ordinary-forwarder
  construction site (`methodForwarders`) at `VarargOverloadDisambiguation.targetNames(objectDef.methods)`,
  computed ONCE from the FULL, unfiltered member list and looked up per-def via
  `VarargOverloadDisambiguation.keyOf(def)` -- `defaultForwarders`/`operatorAliases`/`valueForwarders`/
  `fieldForwarders` are structurally immune (none of those four forwarder-building code paths ever reads the
  map), confirmed by a dedicated operator-alias test rather than left to a comment.
  `resolveVarargDescriptorCollisions` stays completely unchanged in mechanism (it now simply finds nothing
  to revert for an already-renamed pair) with only its diagnostic string reworded for the now-residual case
  ("...and could not be given distinct JVM names..."). Found and fixed inline (Rule 1/3, blocking): eagerly
  computing `targetNames` over every method reintroduced an unguarded `VarargOverloadDisambiguation
  .descriptorsOf` call that broke a PRE-EXISTING, deliberately-throwing negative-control test
  ("a context parameter whose type has no JVM descriptor makes the forwarder SKIPPED, not wrongly emitted")
  -- `targetNames` now wraps each `descriptorsOf(def)` call in its own `runCatching`, restoring the
  pre-existing never-throw contract now that the computation runs once per object instead of once per
  forwarder. `RuntimeBackingSpecTest` gained four cases: the pre-existing collision test re-pointed onto a
  renamed/no-diagnostic assertion (distinct element simple names, e.g. `RoutingHttpHandler` vs `Pair`), a NEW
  same-simple-name (`a.Box`/`b.Box`) decline-and-revert test preserving the original assertion shape, an
  `@JvmName`-renamed vararg test confirming `hostName` never changes, and the operator-alias immunity test.
  `ModuleFacadeRuntimeBackingTest` gained a real-ASM-emitted two-overload `merge(...)` host proving both
  disambiguated forwarders really emit under their own names, both Seq-shaped, both bridging via
  `size`/`ANEWARRAY`/`copyToArray` to the real, SINGLE-named host method's own two real array descriptors.
  Task 2 (`4a5c377c`) appended the exact http4k `routes(...)` collision shape, reproduced synthetically and
  permanently, to `varargFixture`'s own `Echo.kt`: `merge(vararg String)` / `merge(vararg Pair<String, Int>)`
  (the `* 10` on the second is load-bearing -- it makes a wrong-overload dispatch produce a different number,
  never an accidentally-equal one). A new permanent `VarargFixtureTest` case drives the REAL
  `DerivedJarAssembler`, asserts the disambiguation actually succeeded (no skip mentioning `merge`, no
  decline diagnostic), asserts the derived facade declares BOTH `merge$vararg$String` and `merge$vararg$Pair`
  (both Seq-shaped) and no bare, ambiguous `merge`, then compiles and executes THREE separate real-`dotc`
  `-Werror` consumer probes (direct `String*`, direct `Pair*`, and a version-gated spread call) against a
  real JVM -- `3`/`10`/`3`, all correct per-overload dispatch. The pre-existing rung-3 test is untouched and
  stays green unchanged; its own `frontEndDiagnostics` count grows from 2 to 4 purely because the new
  `merge(Pair)` overload contributes two more of the SAME pre-existing, harmless "`kotlin/Pair` unresolved
  classifier" `MetadataDiagnostic` already emitted for `echoPairs` -- not a regression, and outside that
  test's own concerning-name filter (`echo`/`echoPairs`/`countArray`/`plain`) by construction, so no
  assertion needed changing. `build.gradle.kts` needed zero new wiring (confirmed via empty `git diff`).
  Evidence committed for both Scala matrix legs (3.9.0, 3.3.8). Frozen boundary holds: `git diff --name-only`
  against the pre-plan commit (`9500569b`) touches ONLY the two `kettle-tasty-emitter/src/main` files the
  plan's own `<interfaces>` block named (`VarargOverloadDisambiguation.kt`, `RuntimeBackingSpec.kt`) plus
  test/fixture/evidence files. VARARG-01 deliberately NOT ticked -- this plan closes only the runtime-backing
  half; only plan 40-11 (closing) makes the VARARG-01 bookkeeping call, gated on real http4k execution
  actually passing. NEXT STEP: plan 40-11 (gap wave 4, CLOSING — real http4k re-measurement against the now
  fully-landed `@targetName` disambiguation mechanism, gate evidence, and the VARARG-01 bookkeeping call).

Executed plan 40-11 (gap-closure wave 4 of 4, CLOSING, autonomous, 3 tasks) top to bottom, after plan
  40-10's own runtime-backing half landed. Task 1 (`42c302cd`) flipped plan 40-06's own SC1/SC2 real-http4k
  tests from record-only execution outcome to hard-asserted: the facade-declaration assertion now resolves
  the derived facade's own two Seq-shaped `routes`-prefixed member names dynamically
  (`routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair`) instead of the pre-existing literal `"routes"`
  filter, asserts the collision diagnostic is ABSENT from `d.skipped`, and hard-asserts the real JVM
  execution outcome. The first execution-observable choice
  (`RoutingHttpHandler.invoke(Request).status.code`) hit a real, separate, non-VARARG-01 gap
  (`IncompatibleClassChangeError: Found interface org.http4k.core.Response, but class was expected`,
  reading `.status` off a value returned through `RoutingHandler<R,F,Self>.invoke(Request): R`'s own
  generic return type) — sidestepped by switching to `RoutingHttpHandler.getRoutes().size()` (a value only
  a correctly Seq-to-array-bridged, correctly-dispatched vararg call can produce, `2` for SC1's two routes,
  `3` for SC2's three method-dispatched pairs), which does not route through the generic `invoke()` return
  type at all. Both tests pass, both matrix legs, with `NoSuchMethodError` confirmed absent from the new
  evidence. New evidence committed under `evidence/40-11-sc{1,2}-*-scala-*.txt`, plan 40-06's own four
  pre-fix evidence files left byte-for-byte untouched. Task 2 (non-regression sweep, no code changes) ran
  both touched modules' full suites: both modules pass cleanly when run independently (both legs); the
  combined `:kettle-tasty-emitter:test :kettle-testkit:test` invocation reproducibly flakes on ONE
  PRE-EXISTING, unrelated test (`TargetNameSpikeTest`, added by plan 40-08, untouched by this plan) due to
  `DerivedTastyLoadSweep`'s own lazy-singleton reader being shared across a cross-module JVM/daemon
  boundary — confirmed via five separate verification runs (isolated pass, `:kettle-testkit:test` alone
  passes both legs, `--max-workers=1` does not eliminate it) to be unrelated to plan 40-11's own changes,
  logged in `deferred-items.md` rather than fixed (Rule 4, test-infrastructure architectural finding, out
  of this plan's own task scope). Commit-attributed frozen boundary for the whole gap-closure wave: exactly
  THREE `src/main` files (`VarargOverloadDisambiguation.kt` new, `Scala3TreePickler.kt`,
  `RuntimeBackingSpec.kt`), all three mechanisms (`targetNames`, `STRINGconst`,
  `targetNames(objectDef.methods)`) re-confirmed present in `HEAD` verbatim. Task 3 recorded the measured
  outcome everywhere: `REQUIREMENTS.md`'s VARARG-01 ticked `[x]` Validated; `40-GATE-EVIDENCE.md` gained a
  "Gap closure" section re-rendering SC1/SC2 as PASS without rewriting the original honest PARTIAL
  rendering; `deferred-items.md`'s first entry marked RESOLVED with the resolving mechanism, plus two new
  entries for the `RoutingHandler.invoke()` gap and the `TargetNameSpikeTest` cross-module flake;
  `ROADMAP.md` updated (Phase 40 all 11 plans complete, Phase 41's own SC3 dependency line answered
  truthfully — unblocked for the `routes(vararg ...)` shape, the separate `RoutingHandler.invoke()` gap
  named as still open). NEXT STEP: Phase 41 (Milestone Acceptance — Consumer-Showcase Rewrite), not yet
  planned.

Executed plan 40.1-01 (wave 1 of 4, mechanism half, TDD, autonomous, 2 tasks) top to bottom, after Phase 40
  fully closed and 40.1-RESEARCH.md/40.1-01..04-PLAN.md were minted. Task 1 (RED, `c50faed5`) pinned the
  full multi-arg super-init contract against a synthetic `Base`/`Host` ASM fixture reproducing
  `Query`/`BiDiLensSpec`'s exact measured real shape. Task 2 (GREEN, `def9442b`) added
  `ClassFileEditor.SuperCtorArg` and `moduleClass`'s `superInitArgs` parameter, re-expressing the old
  two-hardcoded-shapes `require` as a real descriptor-agreement check rather than weakening it; one fresh
  `GETSTATIC host.INSTANCE` per argument, no stack juggling. `ModuleFacadeRuntimeBacking`'s marker branch
  now rides the same uniform mechanism (`SuperCtorArg.ConstNull(...)`), proving no regression to the
  already-shipped Arrow `Option`/`None` facade path. Frozen boundary: exactly `ClassFileEditor.kt`/
  `ModuleFacadeRuntimeBacking.kt`, matching the plan's own `<interfaces>` block. QUERYFACADE-01
  deliberately NOT ticked — plan 04 (CLOSING) makes that call, gated on plan 03's real http4k execution.
  NEXT STEP: plan 40.1-02 (wave 2, TDD — the decision half: `resolveSuperInit`'s third, getter-sourced
  tier). See `.planning/phases/40.1-query-facade-supertype-fix/40.1-01-SUMMARY.md`.

Executed plan 40.1-02 (wave 2 of 4, decision half, TDD, autonomous, 2 tasks) top to bottom, after plan
  40.1-01's own mechanism half landed. Task 1 (RED, `c63829f1`) pinned all three `resolveSuperInit` tiers and
  five decline paths against a synthetic three-level ASM hierarchy (`SpecRoot`/`SpecBase`/`Meta`/`Fn`/`Q`)
  mirroring `Query`/`BiDiLensSpec`/`LensSpec`'s exact measured real shape. Measured RED (recorded honestly,
  differing slightly from the plan's own prediction): only the happy-path test was actually RED
  (`expected: <kettle/sample/SpecBase> but was: <java/lang/Object>`) — both precedence tests and all five
  decline tests were already GREEN at HEAD, since the pre-existing marker/plain branches are unconditional
  and independent of the not-yet-implemented third tier. Task 2 (GREEN, `98a2bffe`) added
  `getterSourcedSuperInit`: declines an abstract parent, a parent without exactly one accessible
  arguments-taking ctor, a host with no real class file or no `INSTANCE` singleton field, or any ctor
  parameter with zero or >1 matching candidate. The candidate pool walks `rootInternalName`'s own superclass
  chain (root first, `java.lang.Object` excluded, capped at 16 hops), collecting accessible non-static
  `get*()` instance getters (`ACC_BRIDGE`/`ACC_SYNTHETIC` excluded) plus public static `access$get*$p`
  bridges whose single parameter type is itself in the walked chain. `resolveSuperInit` gained a
  `rootInternalName` parameter; marker/plain precedence completely untouched. Frozen boundary: exactly
  `ModuleFacadeRuntimeBacking.kt`, matching the plan's own `<interfaces>` block (`RuntimeBackingSpec.kt` diff
  empty). QUERYFACADE-01 deliberately NOT ticked — plan 04 (CLOSING) makes that call, gated on plan 03's real
  http4k execution. NEXT STEP: plan 40.1-03 (real http4k execution proof). See
  `.planning/phases/40.1-query-facade-supertype-fix/40.1-02-SUMMARY.md`.

Executed plan 40.1-03 (wave 3 of 4, real http4k rung-3 proof, autonomous, 2 tasks) top to bottom, after
  plan 40.1-02's own decision half landed. Task 1 (`3af57d11`, feat) added a new permanent
  `Http4kConsumerProofTest` case measuring the two falsifiable observables this plan's own objective named:
  structural (the derived `org/http4k/lens/Query$.class`'s real `super_class`, read via `ZipFile` +
  `ClassFileFacts` out of the real derived jar, measured `org/http4k/lens/BiDiLensSpec` — inverting 37-04's
  own pre-fix `java/lang/Object` baseline) and behavioural (a Scala 3 consumer calling
  `LensSpecKt.string(Query).required(...)`, executing on a real JVM, and reading the lens's own
  `meta.location` — measured `"query"`, the real kotlinc-baked location string only a genuinely-copied
  facade state can produce). The plan's own member-spelling contingency measured true: the JVM-getter
  spelling (`lens.getMeta().getLocation()`) failed to compile; the idiomatic Scala property spelling
  (`lens.meta.location`) resolved — both attempts recorded verbatim in evidence, per the plan's own
  instruction. The plan's own OTHER named contingency (a forwarder colliding with a newly-real final
  inherited method) did NOT materialize — `ModuleFacadeRuntimeBacking.kt` stayed untouched, confirmed via
  empty `git diff`. A new `QueryFacadeEvidence` recorder (verbatim twin of `VarargEvidence`) plus its own
  `evidence/` directory wiring landed in `kettle-testkit/build.gradle.kts`. The pre-existing LENS-01 Rung C
  test's KDoc was updated to point at the new test, its own body/assertions unchanged. Evidence committed
  both matrix legs (3.9.0, 3.3.8). Task 2 (`e8ec2d42`, docs, non-regression sweep, zero production-code
  changes) ran `ArrowConsumerProofTest` (the real Arrow `None`/`Option` marker-ctor path — this plan's own
  most important regression check) green both legs, confirming the new getter-sourced `resolveSuperInit`
  tier is unreachable for `None` (marker precedence still wins first). Both COMPANION-01/02 real-http4k
  acceptance pins confirmed green by name, both legs. `kettle-tasty-emitter` (506 tests) and `kettle-testkit`
  (240 tests) full suites run SEPARATELY per the plan's own instruction, both legs, zero failures on a clean
  run. One pre-existing flake measured and classified honestly rather than assumed: `TargetNameSpikeTest`'s
  `DerivedTastyLoadSweep`-backed test failed intermittently even within a STANDALONE `:kettle-testkit:test`
  invocation (refining, not superseding, Phase 40's own "combined invocation only" characterization) —
  confirmed pre-existing via a direct `git worktree add <path> 75a01ac5` A/B measurement against the
  pre-plan commit, which reproduced the identical failure with zero changes from this plan present. Logged
  in a new phase-scoped `deferred-items.md` (this phase's first), not chased (Rule 4). QUERYFACADE-01
  MEASURED PASS on both of this phase's own named ROADMAP observables but deliberately left un-ticked in
  `REQUIREMENTS.md` — this plan's own `<output>` instruction reserves that bookkeeping call for plan 04
  (CLOSING). NEXT STEP: plan 40.1-04 (CLOSING — gate evidence, frozen-boundary attribution across all three
  plans, and the QUERYFACADE-01 bookkeeping call). See
  `.planning/phases/40.1-query-facade-supertype-fix/40.1-03-SUMMARY.md`.

Progress: [██████████] 100% of v1.5 (39/39 known plans; v1.0-v1.4 all previously shipped, see MILESTONES.md;
  Phase 36, 37, 38, 39, 40, 40.1, 41 all CLOSED — Phase 41's own EXAMPLE-02 left honestly Pending at a
  measured 3/5 PASS, per `41-GATE-EVIDENCE.md`; v1.5 fully executed, milestone audit/complete/cleanup next)

## Performance Metrics

**Velocity (cumulative, v1.0-v1.4):**
- Total plans completed: 218 (68 + 29 + 36 + 22 + 41 + 8 across 34.1, folded into the 41, + 2 for 36)
- v1.5: 39 plans complete (36-01, 36-02, 37-01 through 37-07, 38-01 through 38-06, 39-01 through 39-04,
  40-01 through 40-11, 40.1-01 through 40.1-04, 41-01 through 41-05) — ALL 7 phases CLOSED (Phase 40 FULLY
  closed, all 11 plans including its 4-plan gap-closure wave; Phase 40.1, inserted, gates Phase 41's own
  SC5, all 4 plans, QUERYFACADE-01 Validated; Phase 41, the milestone's own closing phase, all 5 plans,
  EXAMPLE-02 left honestly Pending at a measured 3/5 PASS) — **v1.5 (Engine Gap Closure) is fully executed,
  next step is milestone audit/complete/cleanup**

**By Milestone:**

| Milestone | Phases | Plans | Status |
|-----------|--------|-------|--------|
| v1.0 | 10 | 68 | Shipped 2026-08-28 |
| v1.1 | 8 | 29 | Shipped 2026-09-04 |
| v1.2 | 6 | 36 | Shipped 2026-09-06 |
| v1.3 | 5 | 22 | Shipped 2026-09-09 |
| v1.4 | 7 | 41 | Shipped 2026-09-12 |
| v1.5 | 7 | 39 | All phases executed 2026-09-17 (7/7 phases closed, 39/39 plans complete) — audit/complete/cleanup next |

**Recent Trend:**
- v1.4 ran 2026-09-09 → 2026-09-12 (4 days, 7 phases). v1.5 Phase 36 (2 plans) completed 2026-09-12, same
  day as v1.5's own kickoff. Phase 37 (7 plans) closed same-day as it started, 2026-09-13. Phase 38 plan 01
  (companion fixture infrastructure) completed 2026-09-13, ~20 min. Phase 38 plan 02 (JVM-ABI facts
  plumbing) completed 2026-09-14, ~90 min (spanning two account rate-limit interruptions). Phase 38 plan 03
  (COMPANION-01 field-backed accessor) completed 2026-09-14, ~50 min. Phase 38 plan 04 (COMPANION-02
  alternate-name member) completed 2026-09-14, ~70 min. Phase 38 plan 05 (real-http4k rung-3 convergence)
  completed 2026-09-14, ~90 min. Phase 38 plan 06 (CLOSING: full blanket gate on both matrix legs + gate
  evidence + COMPANION-01/02 tick) completed 2026-09-14 — Phase 38 closed two days after it started, all 6
  plans across two sessions. Phase 39 plan 01 (emitter generalization) completed 2026-09-14, ~35 min. Phase
  39 plan 02 (mapper gate relaxation + synthetic fixture rung-3) completed 2026-09-14, ~80 min. Phase 39
  plan 03 (real kotlinx-datetime rung-3, both legs) completed 2026-09-15, ~4 min of active execution
  (resuming an already-diagnosed plan). Phase 39 plan 04 (CLOSING: frozen-boundary proof + gate evidence +
  DEFAULTBRIDGE-01 tick, full blanket-gate re-sweep explicitly deferred to milestone-end per user direction)
  completed 2026-09-16 — Phase 39 closed across three sessions spanning 2026-09-14 through 2026-09-16. Phase
  40 plan 01 (foundational spike + permanent `varargFixture` infrastructure) completed 2026-09-16. Phase 40
  plan 02 (generic `kotlin.Array<T>` representability) completed 2026-09-16, ~6 min. Phase 40 plan 03
  (`KValueParam.varargElementType` extraction plumbing, executed concurrently with 40-02, zero file
  overlap) completed 2026-09-16, ~45 min. Phase 40 plan 04 (`scala.<repeated>[T]` TASTY pickling + mapper
  last-parameter marking, re-planned against `VERDICT: C`/Plan B) completed 2026-09-16, ~55 min, 3 TDD
  tasks (RED then GREEN each). Phase 40 plan 05 (forwarder Seq->Array bridge + synthetic rung-3 GREEN
  proof, re-planned against `VERDICT: C`/Plan B) completed 2026-09-16, ~25 min, 3 tasks. Phase 40 plan 06
  (real http4k `routes(vararg ...)` proof, SC1/SC2 rendered PARTIAL against the measured overload-collision
  blocker, SC3/SC4 PASS) completed 2026-09-16, ~75 min, 2 tasks. Phase 40 plan 07 (CLOSING: gate evidence,
  frozen-boundary attribution -- 11 engine `src/main` files, exactly matching this phase's own post-re-scope
  expectation -- and the VARARG-01 bookkeeping call, left Pending per the measured SC1/SC2 PARTIAL) completed
  2026-09-16, ~35 min, 3 tasks — Phase 40 closed same-day as plan 40-06, all 7 plans across a single
  continuous multi-session execution spanning 2026-09-16. Phase 40 gap-closure plan 08 (SPIKE, VERDICT
  positive) completed 2026-09-16. Phase 40 gap-closure plan 09 (TASTY-emission half) completed 2026-09-16.
  Phase 40 gap-closure plan 10 (runtime-backing half: disambiguated facade renaming + a permanent synthetic
  `merge(...)` rung-3 GREEN proof, both matrix legs) completed 2026-09-16, ~40 min, 2 tasks. Phase 40
  gap-closure plan 11 (CLOSING: real http4k SC1/SC2 re-measurement, now hard-asserted and PASSING both
  matrix legs; non-regression sweep; VARARG-01 bookkeeping call) completed 2026-09-16, ~50 min, 3 tasks —
  Phase 40 now FULLY closed, all 11 plans (7 original + 4 gap-closure) across a single continuous
  multi-session execution spanning 2026-09-16. Phase 40.1 plan 01 (wave 1, mechanism half: `SuperCtorArg` +
  `moduleClass`'s N-argument super-init emission, TDD) completed 2026-09-16, ~20 min, 2 tasks. Phase 40.1
  plan 02 (wave 2, decision half: `resolveSuperInit`'s third, getter-sourced tier, TDD) completed
  2026-09-16, ~15 min, 2 tasks. Phase 40.1 plan 03 (wave 3, real http4k rung-3 proof: derived `Query$`
  `super_class` measured `BiDiLensSpec`, real JVM execution returning `"query"`, both matrix legs, plus a
  non-regression sweep) completed 2026-09-16, ~30 min, 2 tasks. Phase 40.1 plan 04 (CLOSING: gate evidence
  with three PASS verdicts, commit-attributed two-file frozen-boundary disclosure, QUERYFACADE-01
  bookkeeping call, ROADMAP/STATE bookkeeping plus a Rule-1 staleness fix to the v1.5 milestone-summary
  paragraph) completed 2026-09-16, ~15 min, 2 tasks — Phase 40.1 closed same-day as it started, all 4 plans
  in a single continuous session. Phase 41 plan 01 (Wave-0 spike + full workaround sweep) completed
  2026-09-16, ~25 min, 3 tasks. Phase 41 plan 02 (SC1/SC2/SC3 swap wave) completed 2026-09-17, ~30 min, 2
  tasks. Phase 41 plan 03 (SC4/SC5 wave, both verdicts RED, honest PARTIAL) completed 2026-09-17, ~7 min, 2
  tasks. Phase 41 plan 04 (verify.sh + README wave, both matrix legs proven green) completed 2026-09-17,
  ~25 min, 3 tasks. Phase 41 plan 05 (CLOSING: milestone-end blanket gate both legs green 268c/1800t/0f,
  gate evidence SC1-3 PASS/SC4-5 PARTIAL, commit-attributed frozen-boundary proof, EXAMPLE-02 left
  honestly Pending per plan 40-07's own precedent, two NEW engine findings named and routed forward) spanned
  multiple session resumes (interrupted mid-blanket-gate twice, resumed each time from the last-confirmed
  step) and completed 2026-09-17, 3 tasks — **Phase 41 CLOSED, all 5 plans, v1.5's own 7th and final phase
  complete.**

*Updated after each plan completion*
| Phase 40 P05 | 25min | 3 tasks | 10 files |
| Phase 40 P06 | 75min | 2 tasks | 4 files |
| Phase 40 P07 | 35min | 3 tasks | 6 files |
| Phase 40 P11 | 50min | 3 tasks | 8 files |
| Phase 40.1 P01 | 20min | 2 tasks | 3 files |
| Phase 40.1 P02 | 15min | 2 tasks | 2 files |
| Phase 40.1 P03 | 30min | 2 tasks | 5 files |
| Phase 40.1 P04 | 15min | 2 tasks | 4 files |
| Phase 41 P01 | 25min | 3 tasks | 5 files |
| Phase 41 P02 | 30min | 2 tasks | 2 files |
| Phase 41 P03 | 7min | 2 tasks | 2 files |
| Phase 41 P04 | 25min | 3 tasks | 5 files |
| Phase 41 P05 | see SUMMARY (spanned multiple session resumes) | 3 tasks | 9 files |

## Accumulated Context

### Roadmap Evolution

- Phase 40.1 inserted after Phase 40 (2026-09-16): Query$ Facade Supertype Fix (URGENT). Phase 37-04's own
  finding (a real, measured JVM `VerifyError` on the derived `org/http4k/lens/Query$` module-facade, routed
  to Phase 41 "for scoping" with no owning fix) blocks Phase 41's own SC5 Lens-API acceptance target
  (`Query.string()`) — Phase 41 is examples-only/zero-engine-changes by its own frozen boundary, so it
  cannot fix an engine defect itself. 40.1 closes that gap first; Phase 41's "Depends on" line updated to
  include it.

### Decisions

Decisions are logged in PROJECT.md Key Decisions table.
Recent decisions affecting current work:

- v1.5 scope confirmed 2026-09-12 (locked during v1.4 close-out, reconfirmed at `/gsd:new-milestone`
  time): fix the five real, still-open engine gaps navigated around in `examples/consumer-showcase`
  during v1.4, plus two closely-related already-diagnosed items (LENS-01, FBOUND-01), then rewrite
  `examples/consumer-showcase` to remove every workaround.
- Phase 36 (ROBUST-01) lands first, ahead of any other fix — de-risks every subsequent phase by turning
  a throwing derivation unit into a graceful skip.
- Phase 37 batches LENS-01 + FBOUND-01 (same pickler/erasure territory); Phase 38 batches COMPANION-01 +
  COMPANION-02 (suspected shared root cause); Phase 39 (DEFAULTBRIDGE-01) and Phase 40 (VARARG-01) are
  each independent root-cause investigations; Phase 41 is the milestone's closing acceptance phase.
- Plan 37-01 (2026-09-13): `primaryConstructor`'s call site deliberately keeps `owner = null` while only
  `defDef` receives the real enclosing owner — a class is not its own enclosing class, and
  `ctorTypeParamLabels` already resolves a class's own-type-parameter self-references before `typeRef`'s
  owner branch is ever reached. This asymmetry was deliberate and load-bearing for plan 37-02's re-point
  (see below — RESOLVED).
- Plan 37-02 (2026-09-13): `PerUnitEmissionRobustnessTest`'s regression trigger re-pointed from
  `LensInjector.inject`'s METHOD type parameter `R` (fixed by 37-01, no longer throws) onto
  `LensInjector`'s own CLASS type parameter `IN` (still throws via `primaryConstructor`'s `owner = null`
  path). `injectDanglingTypeParameterBound` (the method-scoped forging helper) was deleted, not kept
  dead, once its only call site was replaced. `primaryConstructor`'s `owner = null` is now an explicitly
  documented, load-bearing dependency of ROBUST-01's only regression coverage — a future phase that also
  threads a real owner through `primaryConstructor` will correctly make this fixture's `skipped`
  assertions fail loudly again, per the refreshed STALENESS MARKER in
  `PerUnitEmissionRobustnessTest.kt`'s own class KDoc.
- Plan 37-03 (2026-09-13): the mapper's `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse (Phase 31's stopgap) is
  fully removed, along with its entire `enclosingClassTypeParamNames` threading mechanism (confirmed zero
  surviving readers by grep + compile-guided removal) — nothing narrower was left in place, matching the
  plan's own RECOMMENDED full-deletion option. The `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`
  enum entry itself is retained, unused, per `UnsupportedFeature.kt`'s own retained-but-unused convention
  (do not delete it in a future plan). `Http4kConsumerProofTest`'s real-http4k assertion now requires an
  EMPTY refusal set plus a positive anti-vacuity check that `LensExtractor`/`LensInjector`/`BiDiLens` still
  emit real `.tasty` — a future regression in either direction (refusal reappears, OR the types silently
  stop deriving) will fail this test.
- Plan 37-04 (2026-09-13): Rung D (real JVM execution) is measured but deliberately NOT asserted by the
  permanent regression test — it is blocked by two real, distinct, non-LENS-01 gaps found by extracting and
  `javap`-ing the actual derived jar (not just reading the surface diagnostic): a new, unnamed `Query$`
  module-facade supertype-backing defect (no existing v1.5 requirement ID covers it — `Query$`'s real
  `super_class` is `java/lang/Object`, not `BiDiLensSpec`, despite the `.tasty` signature typechecking it as
  one), and COMPANION-02 (`Request.create(...)`, the exact shape REQUIREMENTS.md's own `Response.create(...)`
  example names, absent from the derived `Request$` facade which only forwards `invoke`/`apply`). Both are
  named explicitly in the permanent test's own KDoc and in `evidence/37-04-lens-rung3-scala-3.8.4.txt` for
  Phase 38/41 to pick up — carried forward, not silently dropped.
- Plan 37-05 (2026-09-13): `descriptorOf`/`methodDescriptor`'s new `typeParamBounds` parameter is threaded
  into ONLY `RuntimeBackingSpec`'s module-facade method-forwarder call site — the three ctor-descriptor call
  sites and `JvmErasure.overloadKey` (the DEFARG-02 collision guard) deliberately keep the empty-map
  default, per 37-RESEARCH.md's own "Anti-Patterns to Avoid" (do not widen speculatively). The
  non-recursion rule (`descriptorOf(bound, emptyMap())` on the inner recursive call, never threading the
  original map through) is a STRUCTURAL guarantee, not merely a tested one — plan 37-06 relies on this when
  narrowing the mapper's own `FBOUNDED_METHOD_TYPE_PARAMETER` refuse.
- Plan 37-06 (2026-09-13): `KotlinToScala3Mapper.mapTypeParam`'s `FBOUNDED_METHOD_TYPE_PARAMETER` guard
  gained exactly one condition, `remainingBounds.size > 1` — narrowed, never deleted, per 37-RESEARCH.md's
  own Pitfall 2. Resolved 37-05's flagged `Scala3TypeMapping.BUILTINS` gap
  (`kotlin.Comparable -> java.lang.Comparable`) as a plan-authorized prerequisite fix, kept as its own
  separate commit (`bd60b5f`) from the guard-narrowing commit. The real Scala consumer in
  `FBoundAcceptanceTest` calls `maxOf[java.lang.Integer](3, 7)`, not `maxOf[Int](3, 7)` — `scala.Int` is
  never itself a subtype of `java.lang.Comparable[Int]` (only boxed `java.lang.Integer` is), a real,
  pre-existing Scala 3 fact confirmed by a standalone `dotc` probe, unrelated to Kettle.
- Plan 37-07 (2026-09-13, CLOSING): SC2 ("A Scala 3 consumer constructs and invokes http4k's typed `Lens`
  API ... compiling and executing on a real JVM") is rendered `PARTIAL`, not `PASS` — the compile-time rung
  (including SC2's own named `Query.string()`/`Path.of()` construction) is fully proven on both matrix
  legs, but real JVM execution is blocked by two OTHER, precisely root-caused, non-LENS-01/FBOUND-01 gaps
  (37-04's own findings: an unnamed `Query$` module-facade supertype-backing defect, and COMPANION-02).
  LENS-01 itself is still fully Validated — its own criterion is SC1, which PASSED outright — this PARTIAL
  belongs to SC2, a broader ROADMAP criterion that spans requirement boundaries. The frozen boundary is SIX
  `src/main` files, not five: `Scala3TypeMapping.kt`'s single `BUILTINS` row (37-06's own plan-authorized
  prerequisite fix) sits outside this plan's own `<interfaces>`-block-enumerated five, named explicitly
  rather than silently folded in or omitted. Also corrected two pre-existing ROADMAP.md staleness bugs
  found while updating the Progress table for Phase 37's own close (Phase 36's row still showed "1/2 In
  Progress" despite closing 2026-09-12; the v1.5 milestone-summary paragraph still read "0/6 phases, 0
  plans complete" after Phase 36 had already shipped) — both are Rule-1 bug fixes (the table and its own
  Phase Details section directly disagreed), not scope creep.
- Phase 38 planner-level decisions (locked 2026-09-13, executed 2026-09-13/14): one shared
  `JvmSignatureFacts` plumbing pass (plan 38-02) lands as TWO narrow, independently-testable consuming
  changes rather than one combined COMPANION-01/02 fix — `CompanionFieldRuntimeBacking.kt` (38-03) and the
  `KotlinToScala3Mapper.mapFunction` alternate-name-member emission (38-04) each build on the same fact
  fields but ship as separate plans with their own rung-3 proofs. A getter-less `@JvmField`-hoisted
  companion accessor rides inside the EXISTING `MODULE_FACADE` `RuntimeBackingSpec` rather than a new
  `RuntimeBackingKind` — resolves `38-RESEARCH.md`'s own Open Question 1. The new JVM-ABI fact fields
  (`jvmGetterName`/`jvmFieldName`/`jvmMethodName`) are metadata-path-only by design; `IrModuleExtractor`
  stays at `null` defaults — resolves Open Question 2, deliberate not deferred-by-oversight. The
  metadata-invisible 1-arg `create(Status)` `@JvmOverloads` overload and the `Query$` module-facade
  `super_class` defect are BOTH deliberately out of Phase 38's own scope from the planning stage onward —
  the former is structurally DEFAULTBRIDGE-01's (Phase 39) territory (needs bytecode-level `@JvmOverloads`
  detection, not `KmFunction`/`KmProperty` metadata), the latter is a structurally different root cause
  (`resolveSuperInit`'s silent `Object` fallback vs. COMPANION-01/02's "wrong target name from source-level
  info" pattern) sharing only a source file with `ModuleFacadeRuntimeBacking.kt`, routed to Phase 41.
- Plan 38-02 (2026-09-14): `KModuleNormalizer.kt` (a `kettle-compiler-plugin` TEST file, not in this plan's
  own `files_modified` list) was fixed as an in-scope Rule-1 auto-fix — the new JVM-ABI fact fields made the
  IR-vs-metadata differential-test harness's full structural-equality check fail on the KNOWN, DELIBERATE
  metadata-path-only asymmetry; both sides are nulled before comparison, mirroring the harness's existing
  `KSourceLocation.line` tolerance for the same underlying reason.
- Plan 38-03 (2026-09-14): the rung-3 test deliberately avoids `ConsumerJarOracle.assertRoundTrips` (which
  hard-requires an empty `derived.skipped`) since the `companionFixture` jar's `Envelope` companion still
  carried the COMPANION-02 gap at that point in the phase (fixed by 38-04, a later plan) — `compileAgainst`
  + `run` used directly instead, with a targeted assertion scoped to the `getREADY`/`getDONE` skip shape
  only.
- Plan 38-04 (2026-09-14): the alternate-name member (`fn.jvmMethodName?.let { forwarders +=
  primary.copy(name = it) }`) is deliberately NOT gated on `fn.isOperator` — `@JvmName` divergence is
  independent of the operator modifier, pinned by a dedicated non-operator negative control. No new
  `Forwarder`/`OperatorAlias` field was needed — both already had a name-vs-real-target split
  (`hostName`/`realMethodName`) from FIDELITY-10/22-02; the fix is a one-line `?: <fallback>` on each.
- Plan 38-05 (2026-09-14): both new real-http4k probes read `Status`/`Response` members via Kettle's
  idiomatic Scala property spelling (`.code`/`.description`/`.status`), never the raw compiled JVM getter
  names (`getCode()`/`getStatus()`) — confirmed via `javap` on the real jar and via `CompanionFixtureTest`'s
  own precedent. The COMPANION-02 invoke-skip filter matches only the exact pre-fix shape
  (`"Response$Companion.invoke("`/`"Request$Companion.invoke("`, open paren included), not a blanket
  `contains("invoke")` check — avoids false-positively failing on the unrelated, already-routed
  DEFAULTBRIDGE-01 `invoke$default(...)` skips genuinely still present in `d.skipped`.
- Plan 38-06 (2026-09-14, CLOSING): all four ROADMAP Phase 38 success criteria render `PASS` — no `PARTIAL`
  this time, unlike Phase 37's own SC2. The frozen boundary is SEVEN `src/main` files, identical to the
  plan's own pre-stated `<interfaces>`-block expected shape (no divergence to explain, unlike 37-06's/
  37-07's own `Scala3TypeMapping.kt` sixth-file finding) — three of the seven sit beyond ROADMAP's own
  narrower two-module frozen-boundary EXPECTATION (`MetadataMemberExtractor.kt`/`KotlinDecls.kt`/
  `Scala3Tree.kt`, all 38-02's own plan-authorized addition, plus `CompanionFieldRuntimeBacking.kt`, 38-03's
  own new sibling file), named explicitly per this project's own convention. `deferred-items.md` (created by
  38-04) gained a fourth entry (the stale `kettle.companionEvidence.dir`/`kettle.dataObjectEvidence.dir`
  regeneration hazard, recurring on every plan from 38-02 onward) plus a closing line marking the file
  complete as of Phase 38's close.
- Phase 39 planner-level decision (locked 2026-09-14, executed 2026-09-14/15): the mapper's default-overload-
  synthesis gate (`KotlinToScala3Mapper.mapFunction`) is relaxed from `receiverParam == null` to
  `receiverParam == null || jvmOwnerIsStatic` — NOT to `|| true` unconditionally. `jvmOwnerIsStatic` is
  hardcoded `true` at exactly one call site (`mapFile`'s own top-level-function walk) and `false` at the
  other four (class/enum/companion member functions), so the relaxed gate admits exactly the measured target
  shape (a top-level/file-facade extension function with a trailing default parameter, the real
  `kotlinx-datetime` `atStartOfDayIn`/`toInstant` shape) while deliberately continuing to exclude the
  unmeasured class/object/companion-member-extension-function shape. The emitter-side half needed its own
  generalization first (plan 39-01, `DefaultReceiverSource.LOAD_LEADING_PARAM`) — the mapper gate alone would
  have synthesized a reduced-arity overload the emitter then mis-shaped (loading `this`/`GETSTATIC` instead
  of the extension receiver's own leading parameter), per 39-RESEARCH.md's own root-cause analysis.
- Plan 39-01 (2026-09-14): `OperatorAliasRuntimeBacking.emitBody`'s own receiver `when` also switches on the
  shared `DefaultReceiverSource` enum and is compiler-enforced exhaustive; adding `LOAD_LEADING_PARAM` broke
  its compilation even though the plan's own interfaces block only called out `RuntimeBackingSpec.kt`'s
  sidecar `when`-expressions. Fixed inline (Rule 3, blocking issue): a documented `error(...)` branch, since
  an `OperatorAlias` can never actually carry `LOAD_LEADING_PARAM` in practice (22-02's own
  `extensionOperatorAliasForwarders` already routes extension operators through the ordinary `Forwarder`
  shape instead).
- Plan 39-02 (2026-09-14): a real Scala 3 dot-syntax call to a top-level Kotlin extension function needs an
  explicit `import <pkg>.<methodName>` in scope — standard Scala 3 extension-method resolution (an extension
  member outside the receiver's own companion object is never found via bare dot-syntax without an import),
  re-confirmed here for `kettle.defaultbridge.describe`, matching this project's own prior
  `ExtensionContextParamProofTest` finding for an unrelated fixture (`kettle.extctx.doubled`) — not a Kettle
  representability gap. Large, unrelated, concurrent, user-authorized commits (a comment de-slop pass, and a
  bigger if/else-to-when control-flow refactor spanning `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
  `kettle-metadata-frontend`) landed on `master` during this plan's own execution window, widening the raw
  `git diff --name-only` frozen-boundary check well beyond this plan's own three-file scope — confirmed
  neither commit touches production logic this plan is responsible for beyond restyling files 39-01/39-02
  themselves already legitimately modified, every one of this plan's own tests (including the rung-3 E2E
  proof) re-run AFTER the refactor landed and stayed green.
- Plan 39-03 (2026-09-15): deliberately did NOT add a dedicated `localDateTimeToInstant` exercise
  (39-RESEARCH.md's own Open Question 3 cheap-widening suggestion) — out of scope per this plan's own literal
  Task 1 action (which names only `atStartOfDayIn`/`toInstant`), named explicitly rather than silently
  skipped, since the fix mechanism is general and the two exercised targets already prove it. The same
  concurrent-commit widening 39-02 found continued into this plan's own execution window; re-confirmed as
  NOT caused by this plan's own two commits (`38f3a344`/`2f45cc69`), which touch zero `src/main` files.
- Plan 39-04 (2026-09-16, CLOSING): a PRIOR execution attempt of this plan was mid-flight through Task 1's
  own full blanket-gate sweep when the user directly interrupted it ("skipnijmy te testy. zrobimy full rerun
  na koniec milestone" — let's skip these tests, we'll do a full rerun at the end of the milestone),
  explicitly redirecting this closing plan to DEFER the full blanket-gate re-sweep to a milestone-end v1.5
  full rerun covering Phases 39/40/41 together, rather than re-running it now — the first v1.5 closing plan
  to depart from Phase 36/37/38's own "always re-run the full gate at closing time" precedent, done openly
  (deferred-items.md's own third entry) rather than silently. The frozen-boundary proof could not reproduce a
  literal narrow `git diff --name-only` emptiness on the three ROADMAP-named conditional modules (already
  widened by 39-02/39-03's own concurrent-commit finding, now further widened by ~70 additional commits from
  an independent repo-wide cleanup initiative spanning this whole phase's execution window) — resolved by
  commit-level attribution instead: exactly two commits (`bbbc0e7c`, `bdd27331`) carry DEFAULTBRIDGE-01's own
  semantic fix logic, confirmed by per-commit `git show --stat` plus a fresh `grep -n` re-confirmation that
  the gate line and `LOAD_LEADING_PARAM`'s wiring are both still present verbatim in `HEAD`.
- Phase 40 planner-level decision (spike-driven, locked 2026-09-16 mid-phase): plan 40-01's own foundational
  spike settled `VERDICT: C` — dotc erases a `scala.<repeated>[T]` parameter learned ONLY from
  Kettle-written `.tasty` to `scala.collection.immutable.Seq`, never a raw JVM array, on every arm that
  reached a valid call site, and Kettle's own forwarder classfile carrying `ACC_VARARGS` makes ZERO
  difference to that erasure decision (Arm D, byte-identical `NoSuchMethodError` with or without the flag —
  `ACC_VARARGS` is deliberately never set anywhere in `kettle-tasty-emitter/src/main`, confirmed by an empty
  `grep -rn`). This forced plans 40-04 through 40-07 to be RE-PLANNED against PLAN B before execution
  continued (commit `810f7dbf`): keep the TASTY-side `<repeated>[T]` pickling for `T*` call-site SYNTAX, but
  move the array/Seq ABI bridging into Kettle's own already-controlled module-facade forwarder body instead
  of relying on any classfile-level flag or a raw-array call site dotc was never going to produce.
- Plan 40-02 (2026-09-16): `kotlin.Array<T> -> Scala3TypeRef.array(element)` is generalized in
  `Scala3TypeMapping.toScala3` at ANY position (parameter, return, field, type argument) — not gated to the
  vararg position specifically — since PLAN B's own forwarder-side `Seq -> Array[T]` conversion needs
  `kotlin.Array<T>` to be a representable TYPE regardless of which pickling approach the downstream
  vararg-specific plans eventually took, and a plain (non-vararg) `Array<T>`-typed parameter/return is
  equally real Kotlin surface with no reason to stay unrepresentable.
- Plan 40-04 (2026-09-16): the PICKLED type (`scala.<repeated>[T]`, what dotc's own `T*` call-site
  typechecking sees) and the DESCRIPTOR-bearing host type (`scala.Array[T]`, what
  `RuntimeBackingSpec`/`JvmDescriptors` still use for the real, unmodified kotlinc method's own descriptor)
  are DELIBERATELY split at `Scala3TreePickler.defDef` — only the pickled tpt is swapped, `Scala3Param.type`
  itself stays the `scala.Array[T]` mapping. A non-last vararg, a value-class-erased vararg, and a
  primitive-element vararg (`kotlin.IntArray` etc.) are all refused via the existing, previously
  one-off-only `UnsupportedConstruct.OTHER` category rather than minting three new enum rows.
- Plan 40-05 (2026-09-16): the module-facade forwarder for a vararg method DECLARES the Seq-shaped
  descriptor dotc's own erasure actually calls with (`Forwarder.descriptor`), while separately carrying the
  real host's own array-shaped descriptor (`Forwarder.hostDescriptor`) for the `INVOKESTATIC`/`INVOKEVIRTUAL`
  to kotlinc's real, unmodified method — the two fields are guarded by an `init` invariant so they can never
  fall out of sync. The forwarder body converts `Seq -> Array[T]` itself (`size`/`ANEWARRAY`/`copyToArray`),
  javap-confirmed against the real `scala-library` jar. `resolveVarargDescriptorCollisions` reverts BOTH
  forwarders to their array descriptors when Seq-shaping would collapse two same-named vararg overloads onto
  one identical descriptor (the exact shape SC1/SC2 later measured firing for real against http4k) — a
  correctness-preserving fallback (no silently-broken bytecode ships) whose own DOWNSTREAM consequence
  (plan 40-04's mapper is not aware of this later, emitter-time collision decision) plan 40-06 then measured
  as VARARG-01's own residual PARTIAL, not a flaw in the fallback rule itself.
- Gap-closure wave (planned 2026-09-16 via `/gsd:plan-phase 40 --gaps` against `40-VERIFICATION.md`, commit
  `eeeddbb8`): four more plans (40-08..40-11) pursue option (a) — `@targetName`-based JVM-name
  disambiguation, keeping real `T*` syntax on BOTH colliding overloads under two distinct real JVM names.
  Option (b) (mapper-time fallback to plain `Array[T]`, no `T*`) is deliberately rejected — it links but
  loses `T*` sugar, which SC1/SC2's own literal wording ("not a fully-qualified non-vararg overload
  workaround") forbids. Plan 40-08 is a pure measurement spike (writes zero `src/main`); only if its VERDICT
  is positive do plans 40-09/40-10 proceed, and only plan 40-11 (closing) ticks VARARG-01, and only if real
  http4k execution then actually passes.
- Plan 40-08 (2026-09-16, gap-closure wave 1, SPIKE): VERDICT: `@targetName` WORKS across separate
  compilation, measured (not assumed) on both Scala 3 matrix legs — real dotc accepts two same-source-named
  vararg overloads erasing to an identical `Seq` descriptor when annotated with distinct `@targetName`
  values, emits those literal strings as the real JVM method names, a separately-compiled consumer resolves
  both by argument type and calls both real names, and real JVM execution returns the value only correct
  per-overload dispatch produces. `DerivedTastyLoadSweep.readTasty` was lifted from a private field to an
  `internal` function so the new `TargetNameSpikeTest` reuses the same reflective `TastyPrinter` invocation
  mechanism rather than a second copy — the only file besides the new test class this plan touched, and it
  is a `kettle-testkit` test-infrastructure file, not `src/main`. VARARG-01 deliberately NOT ticked (this
  plan gates 40-09/40-10, it is not VARARG-01's own closing plan).
- Plan 40-09 (2026-09-16, gap-closure wave 2, TASTY-emission half): `VarargOverloadDisambiguation` lives at
  the `kettle-tasty-emitter` module ROOT (`dev.kettle.emitter`), not inside `dev.kettle.emitter.pickle` or
  `dev.kettle.emitter.classfile`, specifically so neither of those two packages has to depend on the other
  to share the one decision both need — resolves the plan's own stated design constraint with no new
  inter-package dependency edge. The pickled `@targetName` annotation shape needed NO adjustment from the
  plan's own sketch (modeled on the pre-existing `annotation`/`constructorApply` pair): the one difference
  visible in plan 40-08's own captured reference dump — real scalac's OWN printer showing an `IDENTtpt`
  wrapper on the ctor's first NEW-target occurrence and a `SHAREDtype` address back-reference on the second
  — is real dotc's own address-compression choice on ITS OWN output, not a TASTY grammar requirement; Kettle
  never writes `SHAREDtype`/`TYPEREFsymbol`/`TERMREFdirect` back-references at all (this pickler's own
  invariant 1), so the existing "write the referenced node out again by name" convention already produces
  bytes a real `dotc` reader accepts unchanged — confirmed directly by Task 3's own real-`dotc` round trip,
  not merely assumed. `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`/`kettle-compiler-plugin`/
  `kettle-testkit` are all untouched (frozen boundary confirmed via `git diff --name-only` against the
  pre-plan commit) — every change lives inside `kettle-tasty-emitter`. VARARG-01 deliberately NOT ticked
  (this plan closes only the TASTY-emission half; plan 40-10 owns the runtime-backing half, and only plan
  40-11, closing, makes the VARARG-01 bookkeeping call).
- Plan 40-10 (2026-09-16, gap-closure wave 3, runtime-backing half): the rename decision is wired into
  ONLY `facadeForwarders`' ordinary-forwarder construction site (`methodForwarders`) — `defaultForwarders`/
  `operatorAliases`/`valueForwarders`/`fieldForwarders` never consult `VarargOverloadDisambiguation
  .targetNames` at all, a structural (not merely tested) guarantee confirmed by a dedicated operator-alias
  test rather than left as a code comment, per the plan's own explicit instruction. Computing
  `targetNames` EAGERLY, once per object from the full unfiltered member list (required so the pickler and
  this forwarder never disagree), surfaced a real, pre-existing latent bug: `VarargOverloadDisambiguation
  .descriptorsOf` can throw for a method whose type is not descriptor-representable, and unlike the
  per-forwarder `runCatching` sites that already tolerated this, the new eager, whole-object call had no
  such guard — broke a pre-existing negative-control test, fixed inline (Rule 1/3) by wrapping each
  `descriptorsOf(def)` call inside `targetNames` in its own `runCatching`. This same latent gap already
  existed, unexercised, in `Scala3TreePickler.pickleObject`'s own identical eager call (added by 40-09) —
  not fixed there in this plan (out of this plan's own file scope), named here for a future plan to pick up
  if a colliding-vararg-adjacent unrepresentable-type method is ever measured against it.
- Plan 40-11 (2026-09-16, gap-closure wave 4, CLOSING): confirms the planning-stage decision above — option
  (a) (`@targetName`-based JVM-name disambiguation) is the mechanism that actually shipped and was measured
  to work against real, unmodified http4k-core:6.58.0.0, both matrix legs; option (b) (mapper-time fallback
  to plain `Array[T]`, no `T*` sugar) was never built, per the same rejection reasoning recorded at planning
  time. This plan's own new decision: when the first-chosen execution observable
  (`RoutingHttpHandler.invoke(Request).status.code`) hit a real, separate, non-VARARG-01 gap
  (`IncompatibleClassChangeError` reading `.status` off a value returned through a THREE-type-parameter
  generic class's own `invoke(Request): R`), the plan did NOT attempt to diagnose or fix that gap (Rule 4 —
  a genuinely different generics-substitution mechanism, out of this plan's own `@targetName`-disambiguation
  scope) and instead switched the observable to `RoutingHttpHandler.getRoutes().size()`, a value that still
  only a correctly Seq-to-array-bridged, correctly-dispatched vararg call can produce, without routing
  through the generic `invoke()` return type at all. The new gap and a separate, confirmed-unrelated
  `TargetNameSpikeTest` cross-module Gradle-parallelism flake (found during the non-regression sweep) are
  both named in `deferred-items.md` rather than chased further.
- Plan 40.1-01 (2026-09-16, wave 1, mechanism half): `ClassFileEditor.moduleClass`'s old
  `require(superInitDescriptor == "()V" || superInitDescriptor == DEFAULT_CONSTRUCTOR_MARKER_DESC)` guard is
  RE-EXPRESSED as a structural descriptor-agreement check (`superInitArgs.map { it.descriptor }` must equal
  `Type.getMethodType(superInitDescriptor).argumentTypes.map { it.descriptor }`), never weakened — this is
  what lets the pre-existing marker/plain-`()V` shapes and the new arbitrary-arity shape share one mechanism
  without losing the original "never emit a `super()` call that cannot link" guarantee. One fresh
  `GETSTATIC host.INSTANCE` per argument (not a single load plus `DUP`/`SWAP`), per 40.1-RESEARCH.md's own
  explicit recommendation. `resolveSuperInit`'s marker branch now builds an explicit
  `SuperCtorArg.ConstNull(...)` rather than special-casing `ACONST_NULL` at the `moduleClass` call site —
  its resolution LOGIC (which branch fires, in what precedence) is untouched, confirmed by the pre-existing
  Arrow `Option`/`None` test staying green with zero changes. Getter-matching / host-scanning (deciding
  WHICH `SuperCtorArg` plan to build for a given real parent) deliberately stayed out of this plan —
  `ClassFileEditor` remains the one ASM-only, policy-free file; plan 40.1-02 owns that decision.
- Plan 40.1-02 (2026-09-16, wave 2, decision half): `resolveSuperInit` gained a `rootInternalName` parameter
  rather than widening `readHostShape`/`HostShape`'s existing single-class, no-inheritance-walk contract —
  the new tier's superclass-chain walk is a genuinely different, root-relative, multi-class traversal.
  `getterSourcedSuperInit` is all-or-nothing per constructor: any one unmatched or ambiguous parameter
  declines the WHOLE tier back to `java.lang.Object`, mirroring this file's own pre-existing VALCLASS-01
  "0 or >1 candidates => decline" idiom, reused for BOTH the parent's own ctor-candidate count and each
  argument's own getter-candidate count. The candidate pool is built in two passes (collect the full ordered
  chain of class NAMES first, then scan every visited class's MEMBERS against that already-complete set) so
  a static `access$get*$p` bridge's own single parameter type can validate against the FULL chain, not just
  classes visited earlier in a single interleaved pass — matches the real
  `BiDiLensSpec.access$getSet$p(BiDiLensSpec)` shape where the accessor's declaring class and its own
  parameter's class are the same class. Measured (not merely assumed) that the plan's own RED prediction for
  both precedence tests didn't hold — they were already GREEN at HEAD, since marker/plain resolution is
  unconditional and independent of the third tier; recorded honestly rather than forced, per the plan's own
  explicit permission to do so.
- Plan 40.1-04 (2026-09-16, wave 4, CLOSING) locked two decisions for this phase's own gate: (a) the frozen
  boundary is TWO `src/main` files, not ROADMAP's planning-time one, because `ClassFileEditor.moduleClass`'s
  own `require(...)` guard and zero-or-one-argument `<init>` emission structurally could not call a
  multi-argument `super(...)` — the mechanism half HAD to land in `ClassFileEditor.kt` alongside
  `resolveSuperInit`'s decision half in `ModuleFacadeRuntimeBacking.kt`, exactly as `40.1-RESEARCH.md`
  predicted before any code was written; (b) `getterSourcedSuperInit`'s own third tier is deliberately
  type-matched, all-or-nothing, and single-level by design — a parameter that is ambiguous or unmatched
  declines the WHOLE tier back to `java.lang.Object` rather than fabricating a value, because `LensSpec`'s
  own `Intrinsics.checkNotNullParameter` would turn a fabricated `null` into an NPE inside the facade's own
  `<clinit>` rather than a safe, silent fallback. Both decisions are load-bearing for any future phase that
  touches either file.

### Pending Todos

None yet for v1.5 — see `.planning/todos/pending/` if any exist from prior milestones.

### Blockers/Concerns

**RESOLVED (56-01/56-02, 2026-09-28):** kettle-runtime `FutureContinuation` returned Kotlin's
`kotlin.Unit.INSTANCE` instead of Scala `()` for a Unit-returning suspend call
(`SuspendClassMemberRuntimeRoundTripTest` "Unit-returning abstract interface member", red on both legs of
the Phase 55 blanket gate; first disclosed in 53-GATE-EVIDENCE.md, carried open through the v1.7 milestone
audit as `RUNTIME-01`). Fixed by `FutureContinuation.complete`'s `eq`-based Unit-singleton normalization;
the same real end-to-end test now returns `true:()` on both legs, confirmed by `56-GATE-EVIDENCE.md`.

**RESOLVED (40-01..40-07, 2026-09-16):** Phase 40's own foundational spike (plan 40-01 Task 3) measured
`40-RESEARCH.md`'s Open Question 1 by REAL compile + REAL JVM execution: `VERDICT: C` — dotc erases a Scala
`T*` call site against a `scala.<repeated>[T]` parameter learned ONLY from Kettle-written `.tasty` into a
`scala.collection.immutable.Seq`, NEVER a raw JVM array, and the callee classfile's own `ACC_VARARGS` bit
has ZERO effect on that decision (Arm D). This forced plans 40-04 through 40-07 to be RE-PLANNED against
PLAN B (keep the TASTY-side `<repeated>[T]` pickling for `T*` call-site SYNTAX, but move the array/Seq ABI
bridging into Kettle's own already-controlled module-facade forwarder body — commit `810f7dbf`) before any
of them proceeded; plans 40-02/40-03 were unaffected and executed as originally written. **Resolution, as of
plan 40-07's close:** PLAN B landed and works end-to-end for the non-colliding case (plan 40-05's synthetic
rung-3 GREEN proof, both matrix legs) — but plan 40-06's real http4k measurement then found a genuinely NEW,
previously-unmeasured residual: http4k's own `routes(vararg RoutingHttpHandler)`/`routes(vararg
Pair<Method, HttpHandler>)` collide on an identical Seq-shaped facade descriptor, so plan 40-05's own
correctness-preserving collision fallback reverts both to array descriptors while plan 40-04's TASTY pickler
(unaware of that later, emitter-time decision) still marks both `isVararg` — SC1/SC2 render PARTIAL, not
PASS. Plan 40-07 (closing) rendered the full gate evidence, attributed the 11-file frozen boundary
commit-by-commit (exactly matching this phase's own post-re-scope expectation, zero divergence), and made
the honest bookkeeping call: `VARARG-01` is LEFT `[ ]`/Pending in `REQUIREMENTS.md`, NOT ticked — its own
literal acceptance bar is not met at that point. The follow-up (`@targetName`-based disambiguation of
same-erasure repeated-parameter overloads) was named and routed in
`.planning/phases/40-generic-array-vararg-support/deferred-items.md`, with a direct, disclosed consequence
for Phase 41.

**RESOLVED (gap-closure wave 40-08..40-11, 2026-09-16):** the follow-up above is exactly what was built.
Option (b) from `deferred-items.md`'s own two named directions (mapper-time fallback to plain `Array[T]`,
compiling but losing `T*` sugar) was explicitly REJECTED — SC1/SC2's own literal wording ("not a
fully-qualified non-vararg overload workaround") forbids it. Option (a) (`@targetName`-based JVM-name
disambiguation, keeping real `T*` syntax on BOTH overloads) was built instead: plan 40-08 (SPIKE) measured
it works across separate compilation, real scalac, real JVM, both matrix legs; 40-09 built the
TASTY-emission half (`VarargOverloadDisambiguation` + `Scala3TreePickler`'s real
`@scala.annotation.targetName` annotation); 40-10 built the runtime-backing half
(`RuntimeBackingSpec.facadeForwarders` naming a colliding forwarder from that same shared decision instead
of reverting it); 40-11 (closing) re-ran plan 40-06's own real-http4k SC1/SC2 tests, now hard-asserted: the
derived `Http$package$` facade declares `routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair` (both
Seq-shaped, collision diagnostic absent), and real JVM execution of both real http4k overloads returns the
correctly Seq-to-array-bridged route-list size (`2`/`3`), zero `NoSuchMethodError`, both matrix legs.
**`VARARG-01` is now `[x]`/Validated in `REQUIREMENTS.md`.** Frozen boundary for the whole gap-closure wave:
exactly THREE `src/main` files (`VarargOverloadDisambiguation.kt` new, `Scala3TreePickler.kt`,
`RuntimeBackingSpec.kt`). Two new, non-VARARG-01 findings surfaced and were deliberately NOT fixed (named in
`deferred-items.md`): a separate `IncompatibleClassChangeError` reading `.status` off a value returned
through `RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return type (a `RoutingHandler`
generics-substitution question, unrelated to `@targetName` disambiguation), and a pre-existing
`TargetNameSpikeTest` flake (added by plan 40-08, untouched by 40-11) that surfaces only when
`:kettle-tasty-emitter:test` and `:kettle-testkit:test` run in the SAME Gradle invocation (a
`DerivedTastyLoadSweep` lazy-singleton cross-task JVM-sharing hazard, confirmed unrelated to the vararg
mechanism — passes 100% of the time in isolation or when either module runs alone). See
`.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md`'s "Gap closure" section and
`.planning/phases/40-generic-array-vararg-support/40-11-SUMMARY.md`.

Phase 40 (Generic-Array Vararg Support) is CLOSED (11/11 plans complete — 7 original plus the 4-plan
gap-closure wave, 2026-09-16) — see `.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md`
and `.planning/phases/40-generic-array-vararg-support/40-11-SUMMARY.md`. Phase 41 (Milestone Acceptance —
Consumer-Showcase Rewrite) is next, not yet planned. Phase 41's own SC3 dependency on real
`routes(vararg ...)` is now UNBLOCKED for that specific shape; the separate `RoutingHandler.invoke()`
generics gap above remains open and unrelated.

**LOAD-BEARING INVARIANT (confirmed at Phase 37's own close, 37-07, 2026-09-13; reconfirmed untouched at
Phase 38's own close, 38-06, 2026-09-14; reconfirmed untouched at Phase 39's own close, 39-04, 2026-09-16 —
`Scala3TreePickler.kt` DID change this phase, but a hand-inspected, formatting-only diff, `owner = null`
confirmed still present verbatim at every one of its pre-existing call sites):**
`Scala3TreePickler.primaryConstructor`'s call site must keep `owner = null` — do NOT thread a real
enclosing owner into it in a future phase without first re-pointing
`PerUnitEmissionRobustnessTest`'s (ROBUST-01's own) regression trigger, or that fixture's `skipped`
assertions go vacuous (the exact staleness mode 37-02 already measured and fixed once for the METHOD-level
path 37-01 closed). The refreshed STALENESS MARKER in `PerUnitEmissionRobustnessTest.kt`'s own class KDoc
documents this explicitly.

**Carried forward (39-04, 2026-09-16), five items, none fixed this phase, all named and routed — full
detail in `.planning/phases/39-default-parameter-bridge-exposure/deferred-items.md` (now marked complete)
and `.planning/phases/39-default-parameter-bridge-exposure/39-GATE-EVIDENCE.md`'s own "Scope Held"
section:**
1. **The class/object-member extension-function-with-default-parameter shape** (this phase's own PLANNER
   DECISION, plan 39-02's objective): `receiverParam != null && !jvmOwnerIsStatic` still produces only the
   uncallable full-arity form, unmeasured and unfixed, confirmed unchanged by
   `DefaultArgumentMappingTest.kt`'s own pre-existing test. No regression (it already didn't work before
   this phase), but a real, narrower gap than DEFAULTBRIDGE-01's own literal scope. No requirement ID; not
   previously tracked anywhere. Routed to Phase 41/future.
2. **The `invoke$default`/`jvmMethodName` bonus fix** (39-RESEARCH.md Pitfall 5 / Open Question 1) —
   `DefaultForwarderRuntimeBacking.verify`/`emitBody` still hardcode `"${forwarder.name}$default"` as the
   target `$default` method name (never `def.jvmMethodName`), so `Response$Companion`/`Request$Companion`'s
   own residual `invoke$default(...)` skips (38-05-SUMMARY.md finding) are NOT fixed by this phase —
   deliberately deferred, a PLANNER DECISION from plan 39-02's own planning stage. Still has no dedicated
   requirement ID. Routed to Phase 41/future.
3. **The `Query$` module-facade `super_class` defect** (Phase 37's own 37-04 finding, re-confirmed a
   structurally DIFFERENT root cause from COMPANION-01/02 by `38-RESEARCH.md`'s own Open Question 4):
   `ModuleFacadeRuntimeBacking.resolveSuperInit`'s silent `java.lang.Object` fallback fires when the real
   parent class has no accessible no-arg/`DefaultConstructorMarker` constructor. Confirmed untouched this
   phase too (zero `resolveSuperInit` matches in any Phase 39 commit). Routed to Phase 41 / a future
   milestone. Still has no requirement ID.
   **RESOLVED (Phase 40.1, 2026-09-16):** minted `QUERYFACADE-01`, planned and closed as its own inserted
   4-plan phase rather than left for Phase 41 (whose own examples-only frozen boundary could never have
   fixed an engine defect). `resolveSuperInit` gained a third, getter-sourced tier
   (`ModuleFacadeRuntimeBacking.kt`) backed by `ClassFileEditor.moduleClass`'s new N-argument `super(...)`
   emission mechanism (`ClassFileEditor.kt`) — the derived `org/http4k/lens/Query$` now carries
   `super_class org/http4k/lens/BiDiLensSpec`, and real JVM execution of `LensSpecKt.string(Query)` succeeds,
   both matrix legs, zero regression. See
   `.planning/phases/40.1-query-facade-supertype-fix/40.1-GATE-EVIDENCE.md`.
4. **The metadata-invisible 1-arg `create(Status)` `@JvmOverloads` overload**: `Response$Companion`'s real
   compiled bytecode declares a genuinely separate, non-`$default` 1-arg `create(Status)` overload,
   invisible at the `kotlin-metadata-jvm` level entirely. Phase 38 routed this to Phase 39, but
   `39-RESEARCH.md`'s own Pitfall 4 explicitly excluded it from this phase's own scope (`@JvmOverloads`
   generates multiple, genuinely separate real JVM methods per defaulted-parameter suffix — a
   STRUCTURALLY DIFFERENT mechanism from the `$default`/`OverloadMarker` mask/marker bridge DEFAULTBRIDGE-01
   actually targets, confirmed by direct `KmClass.functions` inspection: `create(Status)` is invisible at
   the metadata level entirely). RE-ROUTED to Phase 41 / a future milestone — still needs bytecode-level
   `@JvmOverloads` detection (ASM-level, not `kotlin-metadata-jvm`-level).
5. **The stale `kettle.dataObjectEvidence.dir`/`kettle.companionEvidence.dir`-class Gradle-property evidence
   regeneration hazard** (pre-existing, first logged by 37-03 below; recurred again this phase — a prior,
   user-interrupted attempt at plan 39-04's own Task 1 regenerated six evidence files elsewhere in this repo
   with non-deterministic temp-dir paths, reverted via `git checkout --` before this plan's own resumed
   execution). Still not fixed — a future plan could point every one of these properties at a build-output
   path copied into the committed `evidence/` directory only by an explicit, deliberate step.
6. **The IR-path asymmetry** (Phase 38's own Open Question 2, unchanged this phase): `IrModuleExtractor`
   still does not compute `jvmGetterName`/`jvmFieldName`/`jvmMethodName` at all — null on that path by
   construction. Deliberate, not a bug — COMPANION-01/02's/DEFAULTBRIDGE-01's own acceptance criteria are
   all explicitly jar-derivation (metadata-path) scenarios; the IR path inherits Phase 39's fix with zero
   IR-extractor change for the same reason, confirmed by the frozen-boundary's own negative proof on
   `kettle-compiler-plugin/src/main`.

**Carried forward (40-07, 2026-09-16; updated 40-11, 2026-09-16), full detail in
`.planning/phases/40-generic-array-vararg-support/deferred-items.md` (now marked complete as of the
gap-closure close) and `.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md`'s own "Scope
Held" section:** the `routes`-overload Seq-descriptor collision (VARARG-01-owned, the SC1/SC2 PARTIAL
blocker) is now **RESOLVED** by the gap-closure wave (40-08..40-11, `@targetName`-based disambiguation —
see the RESOLVED paragraph above); the remaining items are unchanged and still carried forward, none fixed:
the `kettle.dataObjectEvidence.dir` stale-property hazard worked around (not fixed) again via
`VarargEvidence`, same mitigation as 37/38/39; fully type-parameter-erased generic varargs (no requirement
ID, 40-CONTEXT.md's own locked deferral); JVM-primitive-element varargs; vararg forwarding on a case-class
runtime backing; constructor vararg parameters; vararg on a reduced-arity `$default` overload/operator
alias; the `ACC_VARARGS`-never-set note (not a gap, a recorded non-load-bearing fact); a recurrence check
confirming the stale `*Evidence.dir`-regeneration hazard did NOT itself recur Phase 40 (unlike Phase 39);
plus two NEW items added at plan 40-11's own close: a separate `IncompatibleClassChangeError` reading
`.status` off a value returned through `RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return
type (unrelated to `@targetName` disambiguation), and a pre-existing `TargetNameSpikeTest` flake that
surfaces only when `:kettle-tasty-emitter:test`/`:kettle-testkit:test` run in the same Gradle invocation (a
`DerivedTastyLoadSweep` lazy-singleton cross-task hazard, confirmed unrelated to this plan's own changes).

**Non-blocking (37-07, 2026-09-13):** Task 1's own full blanket gate run (the first Phase 37 invocation to
exercise `kettle-gradle-plugin`'s FULL test suite via the root `check` sweep, not just 34.1-08's own
10-class subset) surfaced two out-of-scope findings, both logged in `deferred-items.md`, neither fixed:
(1) seven MORE stale pre-archival `*Evidence.dir`-regenerated directories beyond the one 37-03 already
found (26-foundation-spikes-sbt-mill-scope-lock, 27-sbt-delivery, 28-mill-delivery,
29-scala-cli-honest-answer, 30-corrupted-classfile-root-cause-fix,
32-requestbody-fidelity-bytearray-abstract, 33-multifile-class-facade-merging,
34.1-a1-tag-confusion-family-fix) — same root cause, same mitigation (gitignored); (2) a two-file,
in-place, UNCOMMITTED `src/main` mutation of unexplained origin appeared mid-sweep with no corresponding
commit (most plausibly cross-contamination from a concurrent `.claude/worktrees/` agent session, this
project's own `"parallelization": true` config making that plausible) — reverted byte-for-byte from `HEAD`
before anything was staged; the frozen boundary was re-confirmed clean immediately after.

**RESOLVED (37-06, 2026-09-13):** `kettle-mapper`'s `Scala3TypeMapping.BUILTINS` table had no entry
mapping `kotlin.Comparable` to `java.lang.Comparable` (unlike `kotlin.CharSequence`/`Iterable`/`List`/etc.,
which were already present) — the real `KotlinToScala3Mapper.mapTypeParam`-produced upper bound for a
Kotlin `T : Comparable<T>` erased to `Lkotlin/Comparable;`, NOT the real kotlinc-measured
`Ljava/lang/Comparable;`. Fixed by adding the single `BUILTINS` row
(`"kotlin.Comparable" to Scala3TypeRef("java.lang", "Comparable")`), the same shape as the pre-existing
`kotlin.CharSequence`/`kotlin.collections.*` rows. Confirmed resolved: `FBoundAcceptanceTest`'s `MaxOf`
test now compiles and executes end-to-end on both matrix legs, with the `javap`-measured real forwarder
descriptor (`(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;`) matching kotlinc's own.
See `.planning/phases/37-lens-f-bound-erasure-fixes/37-06-SUMMARY.md`.

**Non-blocking, new finding (37-04, 2026-09-13):** the derived `org/http4k/lens/Query$.class` module-facade
(Kettle's synthetic Scala-module wrapper for a plain Kotlin `object X : SomeGenericSuperclass(...)`, as
opposed to a companion object) does not propagate that object's own real supertype onto the facade class —
real, measured JVM `VerifyError` (`Type 'org/http4k/lens/Query$' ... is not assignable to
'org/http4k/lens/BiDiLensSpec'`) when a value typed via that object is passed where its declared supertype is
statically required, even though it type-checks cleanly at compile time from the `.tasty` signature. Not
caught by any existing `frontEndDiagnostics`/`mapperUnsupported`/`skipped` diagnostic. Does not match
COMPANION-01 (constant getters) or COMPANION-02 (invoke-style factories) by their own REQUIREMENTS.md
definitions — no requirement ID names it today. Full technical detail:
`.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-04-lens-rung3-scala-3.8.4.txt`. Not fixed (outside
this plan's frozen boundary); handed to Phase 38/41 for scoping.

**Non-blocking (37-03, 2026-09-13):** `kettle-testkit`'s `kettle.dataObjectEvidence.dir` Gradle property
still points at the pre-archival `.planning/phases/31-data-object-derivation/evidence` path (v1.4's own
milestone archival moved that phase directory to `.planning/milestones/v1.4-phases/31-data-object-
derivation/evidence/` without updating the Gradle wiring). Any `Http4kConsumerProofTest` run regenerates a
stray, now-gitignored directory at the old path. Logged in
`.planning/phases/37-lens-f-bound-erasure-fixes/deferred-items.md`; not fixed (unrelated to LENS-01, outside
this plan's frozen boundary).

**RESOLVED (37-02, 2026-09-13):** `PerUnitEmissionRobustnessTest`'s synthetic dangling-bound trigger (a
forged `@kotlin.Metadata` dangling type-parameter-id bound, landed 36-01) sat at a METHOD-level type
parameter — the exact path plan 37-01 fixed, which would have silently disabled ROBUST-01's only
regression coverage. Measured the staleness for real (staleness proof:
`.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-02-repoint-spike.txt`), then re-pointed the
trigger onto `LensInjector`'s own CLASS type parameter `IN` (`primaryConstructor`'s call site, which 37-01
deliberately keeps at `owner = null`). All four robustness tests green again, `skipped.isNotEmpty()`
assertions unchanged. See `.planning/phases/37-lens-f-bound-erasure-fixes/37-02-SUMMARY.md`.

**RESOLVED (36-01, 2026-09-12):** Plan 36-01's Task 2 regression fixture could not reproduce LENS-01 (the
`Lens owner=null` emission-time throw) at `DerivedJarAssembler`'s catch site — `kettle-mapper`'s
`KotlinToScala3Mapper.kt:1620-1644` (Phase 31's `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse) already
intercepts every measured `LensInjector`-shaped trigger upstream of the emitter. Further research confirmed
no natural, currently-open construct throws at this catch site at all (every other v1.5 gap is likewise
mapper-refused or non-crashing). Re-scoped per CONTEXT.md's own sanctioned synthetic-fault-injection
fallback: a forged `@kotlin.Metadata` dangling type-parameter-id bound reaches the identical real throw
site/exception shape. Plan 36-01 is now COMPLETE (all 3 tasks). Full trace:
`.planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt` (current, re-scoped
measurement), `evidence/36-01-red-before-fix-v1-lens01-superseded.txt` (original 4-shape measurement,
preserved), and `.planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md`.

Carried awareness from v1.4 research (non-blocking, informational): `okio.ByteString`'s
A1-family status remains deliberately unmeasured (not in v1.5 scope); A8/A9/A10 (`Wildcard` stale
`toString`, `Sorter` cyclic-reference, `AppliedIntRepo` `NoSuchMethodError`) explicitly deferred past v1.5.

## Session Continuity

Last session: 2026-09-16T12:18:28.254Z
  SCOPE CHANGE: a PRIOR execution attempt of this same plan was mid-flight through Task 1's own full
  blanket-gate sweep when the user directly interrupted it ("skipnijmy te testy. zrobimy full rerun na
  koniec milestone" — let's skip these tests, we'll do a full rerun at the end of the milestone), redirecting
  this closing plan to DEFER the full blanket-gate re-sweep to a milestone-end v1.5 full rerun covering
  Phases 39/40/41 together, rather than re-running it now. That prior attempt was killed cleanly (no
  orphaned Gradle processes); its one side effect (six evidence files elsewhere in this repo regenerated
  with non-deterministic temp-dir paths by the known stale-property bug) was reverted via `git checkout --`
  before this session resumed; `git status --porcelain` confirmed clean both before and after. Task 1 was
  therefore SKIPPED per the scope change (not run, not fabricated). Task 2 (`500cb90d`) proved the frozen
  boundary — commit-level attribution (exactly two commits, `bbbc0e7c`/`bdd27331`, carry DEFAULTBRIDGE-01's
  own semantic logic across FOUR `src/main` files) against a much wider raw `git diff` caused by an
  unrelated, concurrent, user-authorized repo-wide cleanup wave (already disclosed by 39-02/39-03-SUMMARY.md)
  — and wrote `39-GATE-EVIDENCE.md`: four PASS verdicts (SC1-SC4), each citing plans 39-01/39-02/39-03's own
  already-committed task-level evidence instead of a fresh sweep, honestly documenting the blanket-gate
  deferral rather than fabricating one. `deferred-items.md` created (Phase 39's first plan to touch it) with
  three named entries: the blanket-gate deferral, the class/object-member extension-function-with-default
  shape, and the `invoke$default`/`jvmMethodName` bonus fix. Task 3 hand-edited `REQUIREMENTS.md`
  (DEFAULTBRIDGE-01 ticked `[x]`/Validated, confirmed the ONLY commit across the whole phase touching that
  file), `ROADMAP.md` (Phase 39 `[x]` complete, Progress row 4/4 Complete 2026-09-16, all four plans listed
  with outcomes, v1.5 milestone-summary paragraph updated to "4/6 phases, 19 plans complete"), and this file
  — all hand-edited per this project's own discipline, no `gsd-tools` state-mutating subcommand invoked,
  frontmatter re-read to confirm it still parses as valid YAML before committing.
Last session: 2026-09-16T13:00:00.000Z
  Executed plan 40-01 (Phase 40's own foundational spike, autonomous, 3 tasks) top to bottom. Task 1
  (`a3f33a4d`) built the permanent `varargFixture` source set + Gradle wiring + `VarargEvidence`, verified
  against real `javap`-measured `ACC_VARARGS` descriptors. Task 2 (`d15b5019`) recorded the pre-fix RED
  baseline via `VarargFixtureTest`: the negative control (`kettle.vararg.plain`) compiles/executes today;
  both trigger attempts (bare qualified `T*` call, and an import+bare-call fallback per plan 39-02's own
  prior finding) fail to compile today with a real, measured `kotlin.Array[String]` unresolved-reference
  dotc diagnostic. Task 3 ran the plan's own decisive spike: a throwaway, fully-reverted three-file
  production patch (`Scala3TypeMapping.kt`/`Scala3Tree.kt`/`Scala3TreePickler.kt`) plus a temporary,
  deleted-before-commit `VarargSpikeScratchTest.kt` drove Arms A/B/C/D through real
  `DerivedJarAssembler.assemble` + real `-Werror` scalac + real JVM execution. `VERDICT: C` — dotc erases
  a `scala.<repeated>[T]` parameter learned only from Kettle-written `.tasty` to
  `scala.collection.immutable.Seq`, never a raw array, and Kettle's own forwarder classfile carrying
  `ACC_VARARGS` (Arm D, a fourth throwaway patch to `ModuleFacadeRuntimeBacking.kt`, also reverted) makes
  zero difference — both produce the identical `NoSuchMethodError`. Committed (`17cd6296`)
  `40-SPIKE-FINDINGS.md` with the full per-arm table, evidence-file links, and the PLAN B re-scope
  recommendation for downstream plans; frozen boundary re-confirmed clean via `git diff --name-only`
  against every Kettle engine `src/main` tree across all three of this plan's own commits (empty). Since
  the verdict is C, appended the re-scope note to this file's own Blockers/Concerns section, per the
  plan's own explicit VERDICT-C instruction to do so and stop — this plan's own Task 3 is the plan's last
  task, so no separate "stop" action was needed beyond normal plan completion. `REQUIREMENTS.md`
  deliberately NOT touched: VARARG-01 stays Pending (this plan covers only the foundational spike +
  fixture infrastructure, not the actual fix — matches this project's own carried-forward discipline
  around multi-plan requirements, see `project_kettle_requirements_bug` in memory). `ROADMAP.md` hand-edited
  (Phase 40's own Plans list, Progress row 1/7 In Progress, v1.5 milestone-summary paragraph updated to
  "4/6 phases, 20 plans complete" plus a new Phase-40-in-progress paragraph naming the re-scope), and this
  file — all hand-edited per this project's own discipline (this repo's `STATE.md` format does not parse
  under `gsd-tools state advance-plan`, confirmed by a direct invocation attempt this session), frontmatter
  re-read to confirm it still parses as valid YAML before committing.
Last session: 2026-09-16T15:13:11.000Z
  Executed plan 40-02 (generic `kotlin.Array<T>` representability, autonomous, 2 tasks) top to bottom. Task 1
  (`556c524d`, RED) deleted the obsolete negative pinning test and its now-false `PRIMITIVE_ARRAY_ELEMENTS`
  KDoc paragraph, replacing it with five positive tests (four in `Scala3TypeMappingTest.kt`, one in
  `kettle-tasty-emitter`'s own `JvmDescriptorsTest.kt` — confirmed via `build.gradle.kts` that `kettle-mapper`
  has no dependency on `kettle-tasty-emitter`, so no new inter-module dependency was added). 3 of 5 tests
  failed pre-fix as expected; the unrepresentable-element test already passed via the pre-existing recursive
  check. Task 2 (`6fbb2acc`, GREEN) added the `GENERIC_ARRAY` branch to `toScala3` plus a matching arity guard
  in `unrepresentableConstruct`/`unrepresentableReason`, reusing the existing, previously-unused
  `UnsupportedConstruct.APPLIED_GENERIC_TYPE` enum entry. `JvmDescriptors.kt`/`JvmErasure.kt` confirmed
  untouched (`git diff --name-only` empty). Both `:kettle-mapper:test` and `:kettle-tasty-emitter:test` full
  suites green with zero collateral test-expectation changes. `REQUIREMENTS.md` deliberately NOT touched:
  VARARG-01 stays Pending (this plan closes only the type-representability half of the gap; vararg call-site
  marking and forwarder-side ABI bridging are plans 40-03..40-07's own responsibility — matches this
  project's own carried-forward multi-plan-requirement discipline). `ROADMAP.md` hand-edited (Phase 40's own
  Plans list, Progress row 2/7 In Progress, v1.5 milestone-summary paragraph updated to "4/6 phases, 21 plans
  complete" plus an explicit note that 40-02 proceeded unaffected by `VERDICT: C`), and this file (Blockers/
  Concerns UPDATE note added distinguishing plan 40-02 from the still-blocked 40-03..40-07) — all hand-edited
  per this project's own discipline (this repo's `STATE.md` format does not parse under `gsd-tools state
  advance-plan`, per 40-01's own prior confirmed finding), frontmatter re-read to confirm it still parses as
  valid YAML before committing. An untracked file
  (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/VarargIrProbeTest.kt`) appeared mid-session with
  no relation to this plan's own two files — left untouched and uncommitted, per this project's own prior
  cross-contamination handling precedent (37-07) given `"parallelization": true`.
Last session: 2026-09-16T15:46:00.000Z
  Executed plan 40-03 (`KValueParam.varargElementType` extraction plumbing, autonomous, 2 tasks, TDD) top
  to bottom, concurrently with plan 40-02 per this project's own `"parallelization": true` config (zero
  file overlap by design, confirmed in this plan's own `important_context`). Task 1 (`b926564b`, RED) added
  `VarargIrProbeTest.kt` (cloning `ContextParameterIrProbeTest`'s capture-and-freeze template) — measured,
  not assumed: `echo(vararg parts: String)` -> element `kotlin.String`; `echoPairs(vararg pairs:
  Pair<String,Int>)` -> element `kotlin.Pair` (generics erased at this layer); `echoInts(vararg ns: Int)`
  -> element `kotlin.Int`, param `type` the JVM-specialized `kotlin.IntArray`; both `countArray(parts:
  Array<String>)` and `plain(name: String)` carry null (negative controls) — all confirmed against the
  pinned `kotlin-compiler:2.4.0`, matching 40-RESEARCH.md's own HIGH-confidence Pattern 1 claim exactly,
  zero divergence. A final probe driving the real `IrModuleExtractor` pipeline failed to COMPILE (the RED
  signal) until Task 2. `MetadataMemberExtractionTest.kt` gained two tests for the metadata path's own
  symmetric mapping (directly-constructed `KmValueParameter`, vararg and non-vararg). Confirmed RED: both
  modules failed with `Unresolved reference 'varargElementType'`, zero `src/main` changes. Task 2
  (`9e04e3b3`, GREEN) added `KValueParam.varargElementType: KTypeRef?` (null default) plus a derived
  `isVararg`, appended AFTER `hasDefault` so `KotlinToScala3Mapper`'s three existing `{ (name, type) -> ...
  }` positional destructurings stay untouched; both `MetadataTypeMapper.KmValueParameter.toKotlin()` and
  `IrModuleExtractor.IrValueParameter.toKotlin()` populate it symmetrically. The two OTHER
  `KValueParam(...)` construction sites in `IrModuleExtractor` (outer-instance ctor param, extension
  receiver) deliberately left untouched — neither is ever built from a parameter that can be `vararg`. No
  `KModuleNormalizer.kt` tolerance needed — `DifferentialEquivalenceTest` stayed green with zero changes,
  confirming the field is genuinely symmetric (unlike Phase 38's metadata-only JVM-ABI fields).
  `kettle-mapper`/`kettle-tasty-emitter` fully untouched (empty `git diff --name-only`, and a repo-wide
  `grep -rn "varargElementType"` across both returns nothing). Full verification green across
  `kettle-model`/`kettle-metadata-frontend`/`kettle-compiler-plugin` — three of my own overlapping Gradle
  invocations (launched while waiting on a slow background command) collided with each other, producing
  infra-level failures (`java.io.EOFException`, then `java.nio.file.NoSuchFileException` on the shared
  `test-results/.../binary` files) at the very end of the `kettle-compiler-plugin:test` task, even though
  every individual test (including all six `VarargIrProbeTest` cases) had already reported PASSED in each
  overlapping run before the collision; a clean solo `--rerun-tasks` re-run confirmed `BUILD SUCCESSFUL`,
  cross-checked directly against the JUnit XML reports (`failures="0" errors="0"` everywhere, including
  `DifferentialEquivalenceTest` and `MetadataMemberExtractionTest tests="8"`) — not a real regression, an
  artifact of my own concurrent invocations. `REQUIREMENTS.md` deliberately NOT touched: VARARG-01 stays
  Pending (plumbing only; plans 40-04..40-07 still own the mapping/pickling/forwarder work — matches this
  project's own carried-forward multi-plan-requirement discipline). `ROADMAP.md` hand-edited (Phase 40's
  own Plans list, Progress row 3/7 In Progress, v1.5 milestone-summary paragraph updated to "4/6 phases, 22
  plans complete" plus an explicit note that 40-03 proceeded unaffected by `VERDICT: C`), and this file
  (Blockers/Concerns UPDATE note added distinguishing plan 40-03 from the still-blocked 40-04..40-07) — all
  hand-edited per this project's own discipline (this repo's `STATE.md` format does not parse under
  `gsd-tools state advance-plan`, per 40-01's own prior confirmed finding), frontmatter re-read to confirm
  it still parses as valid YAML before committing. The stray `VarargIrProbeTest.kt` file the concurrent
  40-02 session noted as "appeared mid-session, unrelated" was in fact MY OWN Task 1 file, created before I
  committed it — resolved by that commit (`b926564b`), no actual cross-contamination.
Last session: 2026-09-16T16:55:00.000Z
  Executed plan 40-04 (`scala.<repeated>[T]` TASTY pickling + mapper last-parameter marking + non-last/
  primitive-element refusals, autonomous, 3 tasks, TDD) top to bottom. Task 1 (`c66f3ee4` RED, `9abcda5f`
  GREEN) added `Scala3TypeRef.repeated(element)` (building `scala.<repeated>[T]`) and
  `Scala3TypeRef.SCALA_IMMUTABLE_SEQ` (`scala.collection.immutable.Seq`, erasing to
  `Lscala/collection/immutable/Seq;` -- the Seq-shaped descriptor 40-05's forwarder needs) to `kettle-model`,
  a defaulted `Scala3Param.isVararg` (every existing positional construction unaffected), and a hard
  `JvmDescriptors.descriptorOf` guard (`require`) refusing to erase `scala.<repeated>` at all -- structural
  enforcement of 40-RESEARCH.md's own Anti-Pattern. Task 2 (`84de467a` RED, `b8023b72` GREEN) changed
  `Scala3TreePickler.defDef`'s own-parameter clause to swap ONLY the PICKLED tpt for a repeated parameter to
  `Scala3TypeRef.repeated(...)`, leaving `Scala3Param.type` (the real host-descriptor-bearing `scala.Array[T]`
  mapping) untouched -- two `require`s guard malformed input. `RepeatedParamShapeAcceptanceTest` (new,
  cloning `AppliedGenericShapeAcceptanceTest`'s hand-built-unit + `ScalaOracle` + negative-control template)
  proved, through a REAL scalac under `-Werror`, that direct `T*` calls, a spread call, and an
  applied-element repeated parameter (a JDK `java.util.List[String]`, not `kotlin.Pair` -- avoiding spike Arm
  C's classpath confound) all TYPECHECK, with a negative control (`countArray`, `isVararg = false`) proving
  the assertion is not vacuous; COMPILE-ONLY by design, per `VERDICT: C` -- execution is plan 40-05's own
  proof bar. The spread-call consumer's own splice syntax (`xs*` vs `xs: _*`) is chosen via
  `ScalaVersions.atLeast(ScalaOracle.scalaVersion, 3, 4)`, not hardcoded -- measured directly: `xs: _*` is a
  hard `-Werror` failure on the resolved 3.9.0 leg ("no longer supported for vararg splices"), a real Scala 3
  deprecation this session discovered while running the test, fixed inline (Rule 1) by making the syntax
  choice version-gated exactly as the plan's own action steps anticipated. Task 3 (`148a3b42` RED, `3f01dfcd`
  GREEN) changed `KotlinToScala3Mapper.mapFunction`'s value-parameter block to read the whole `KValueParam`
  (not just name/type), marking the last vararg parameter `isVararg = true` and refusing -- with located
  diagnostics, reusing `UnsupportedConstruct.OTHER` (no existing category fits either shape; already
  precedented elsewhere in this file for equally one-off refusals) -- a non-last vararg, a value-class-erased
  vararg, and a primitive-element vararg (`kotlin.IntArray` etc., since plan 40-05's forwarder adapter
  rebuilds the array via `ANEWARRAY`, reference arrays only). The two primary-constructor-parameter
  `Scala3Param` sites (`mapClassDef`/`mapEnumClass`) deliberately left untouched, per the plan's own explicit
  instruction -- a vararg PRIMARY CONSTRUCTOR parameter is unmeasured and no ROADMAP success criterion needs
  it. `VarargMappingTest` (new) covers every behaviour bullet, asserting on diagnostic CONTENT for both
  refusals, not merely absence. Full `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` suites green
  throughout, zero `*GroundTruthTest` expectation changes, frozen boundary clean
  (`RuntimeBackingSpec.kt`/`ModuleFacadeRuntimeBacking.kt` untouched across all three tasks' own commits --
  plan 40-05's own job). `REQUIREMENTS.md` deliberately NOT touched: `VARARG-01` stays Pending -- this plan
  proves only the TASTY/signature-side typecheck against hand-built units; the requirement's own acceptance
  bar (real `org.http4k.routing.routes(vararg ...)` fixed, real JVM execution) needs plans 40-05/40-06.
  `ROADMAP.md` hand-edited (Phase 40's own Plans list entry for 40-04 ticked `[x]` with full detail, Progress
  row corrected to "4/7 In Progress" after `gsd-tools roadmap update-plan-progress 40` mangled the table
  row's own column alignment -- fixed by hand, v1.5 milestone-summary paragraph updated), and this file
  (Current Position/Progress/Performance Metrics/Blockers-Concerns all updated to reflect 40-04 COMPLETE,
  distinguishing it from the still-remaining 40-05..40-07) -- all hand-edited per this project's own
  discipline (`gsd-tools state advance-plan` still cannot parse this repo's own `STATE.md` format, confirmed
  again this session), frontmatter re-read to confirm it still parses as valid YAML before committing.
Stopped at: Plan 40-04 complete; plans 40-05..40-07 are already re-planned against PLAN B and ready to
  execute, starting with wave 4 (40-05, the forwarder `ACC_VARARGS` + Seq->Array bridge + synthetic rung-3
  GREEN proof). See .planning/phases/40-generic-array-vararg-support/40-04-SUMMARY.md and
  .planning/phases/40-generic-array-vararg-support/40-SPIKE-FINDINGS.md.
Resume file: .planning/phases/40-generic-array-vararg-support/40-05-PLAN.md

Last session: 2026-09-16T14:45:00.000Z
  Executed plan 40-05 (autonomous, 3 tasks) top to bottom. Task 1 (`4af54efc`) gave
  `RuntimeBackingSpec.Forwarder` a `hostDescriptor`/`varargElementInternalName` pair (defaulted equal/null,
  guarded by an `init` invariant so the two can never fall out of sync), a `forwarderDescriptors` helper
  (replacing, not tripling, the duplicated descriptor-building expression at both `methodForwarders`/
  `extensionOperatorAliasForwarders`), and `resolveVarargDescriptorCollisions` (both overloads revert to
  their array descriptors when Seq-shaping collapses them onto one signature, with a located diagnostic on a
  new `RuntimeBackingSpec.varargCollisionDiagnostics` field, round-tripped through the sidecar). Fixed inline
  (Rule 1) one pre-existing `OperatorAliasRuntimeBackingSpecTest` negative control the new invariant broke
  (it overrode `descriptor` without `hostDescriptor`). Task 2 (`e09ce38d`) added the Seq-to-array adapter
  (`size`/`ANEWARRAY`/`DUP_X1`/`copyToArray`, branch-free) to `ModuleFacadeRuntimeBacking`'s forwarder body,
  re-keyed host verification onto `hostDescriptor`, appended collision diagnostics to `skippedMembers`, and
  added the explicit vararg skip to `CaseClassRuntimeBacking` -- verified via a real `CheckClassAdapter` pass
  on the generated facade (new `asm-util` test dependency) and javap-confirmed against the real
  `scala-library-2.13.18.jar` that `IterableOnceOps.size()I`/`copyToArray(Ljava/lang/Object;)I` both resolve
  through ordinary superinterface lookup. `ACC_VARARGS` deliberately never set anywhere (confirmed empty via
  `grep -rn "ACC_VARARGS" kettle-tasty-emitter/src/main`). Task 3 (`d1b094b4`) inverted plan 40-01's own RED
  baseline into the permanent GREEN rung-3 proof: the `varargFixture` derives, compiles four real Scala 3
  probes (direct/spread/parametrized-element/negative-control) under `-Werror`, and executes all four on a
  real JVM (3/2/2/4), on BOTH the 3.9.0 and 3.3.8 matrix legs, with the consumer's own compiled call site
  confirmed reaching `kettle/vararg/Echo$package$.echo(Lscala/collection/immutable/Seq;)I` and never
  `EchoKt` directly. Widened `ConsumerJarOracle.kotlinStdlibJar` to public (visibility-only diff) so
  `echoPairs`' `kotlin.Pair` reference resolves at compile time too. `REQUIREMENTS.md` deliberately NOT
  touched: `VARARG-01` stays Pending, per `40-04-SUMMARY.md`'s own explicit note that the requirement's
  acceptance bar is the real `org.http4k.routing.routes(vararg ...)` shape, plan 40-06's job. `ROADMAP.md`
  and this file hand-edited (Current Position/Progress/Performance Metrics/Blockers-Concerns updated to
  reflect 40-05 COMPLETE) -- `gsd-tools state advance-plan` still cannot parse this repo's own `STATE.md`
  format, confirmed again this session; `gsd-tools state update-progress`/`record-metric` were used where
  they worked. Frontmatter re-read to confirm it still parses as valid YAML before committing.
Stopped at: Plan 40-05 complete; plans 40-06 (real http4k proof) and 40-07 (closing) remain, ready to
  execute, starting with wave 5 (40-06). See
  .planning/phases/40-generic-array-vararg-support/40-05-SUMMARY.md.

Last session: 2026-09-16T17:40:00.000Z
  Executed plan 40-06 (real http4k `routes(vararg ...)` proof, autonomous, 2 tasks) top to bottom. Task 1
  (`f54db32f`) measured Step 0 BEFORE writing any permanent test: `javap` against the resolved
  `http4k-core-6.58.0.0.jar` confirms `org/http4k/routing/HttpKt` declares `routes(RoutingHttpHandler...)`
  (`([Lorg/http4k/routing/RoutingHttpHandler;)L...;`) and `routes(Pair<Method,HttpHandler>...)`
  (`([Lkotlin/Pair;)L...;`), same name/class/return type, both `ACC_VARARGS`; a throwaway, uncommitted
  scratch spike (`Scratch4006Test.kt`, deleted before the real commit) established that the derived
  Scala-facing facade is `org/http4k/routing/Http$package$` -- NOT the real, untouched `HttpKt` classfile,
  which carries zero `.tasty`. Both overloads Seq-shape to the identical facade descriptor, so plan 40-05's
  `resolveVarargDescriptorCollisions` fires for real (located diagnostic confirmed in `d.skipped`). A
  previously-unmeasured consequence: plan 40-04's mapper marks `isVararg = true` from the Kotlin source
  shape alone, independent of the emitter's later collision decision, so the TASTY pickler still emits
  `scala.<repeated>[T]` for both -- a real Scala `T*`/spread call COMPILES `-Werror` but throws
  `NoSuchMethodError: 'org.http4k.routing.RoutingHttpHandler org.http4k.routing.Http$package$.routes
  (scala.collection.immutable.Seq)'` at real JVM execution (confirmed via the scratch spike before writing
  the permanent test). The new SC1 test hard-asserts everything measured TRUE regardless of the collision
  (facade declares `routes`, no unexpected skip/mapperUnsupported entries, T*/spread COMPILE, consumer
  Seq-shaped call site, zero direct `HttpKt` references, the facade's own correct array-shaped
  `INVOKESTATIC` to the real host) and RECORDS (never hard-asserts) the execution outcome. Updated the
  pre-existing `classParentApply` test's own KDoc (the only change to any pre-existing assertion in the
  whole 967-line file, confirmed via `git diff`). Task 2 (`270f93fd`) mirrored SC1's structure for
  `routes(vararg Pair<Method, HttpHandler>)` (SC2) -- `kotlin.Pair` constructed explicitly via
  `new kotlin.Pair(...)` with an explicit `Function1` type ascription on the lambda argument (a Scala
  `Tuple2` is NOT a `kotlin.Pair`) -- identical measured outcome (COMPILES, throws `NoSuchMethodError`).
  Ran the whole `Http4kConsumerProofTest` class fresh (`--rerun-tasks`, not cache-reused) on both Scala 3
  matrix legs (3.9.0, 3.3.8): 11/11 tests green on each. Rendered explicit verdicts: SC1 PARTIAL, SC2
  PARTIAL, SC3 PASS, SC4 PASS. `REQUIREMENTS.md` deliberately NOT touched: `VARARG-01` stays Pending --
  its own literal acceptance bar is not yet met; plan 40-07's own job is the final bookkeeping call given
  this measured PARTIAL. Created `.planning/phases/40-generic-array-vararg-support/deferred-items.md`
  (two entries: the routes-overload collision blocker with its routed `@targetName` follow-up, and the
  pre-existing `kettle.dataObjectEvidence.dir` stale-property hazard worked around -- not fixed -- by using
  plan 40-05's own already-correctly-wired `VarargEvidence` recorder for the two new tests only, leaving
  every pre-existing test's own evidence path in this file untouched). `ROADMAP.md` hand-edited (Phase 40's
  own Plans list entry for 40-06 ticked `[x]` with full detail, Progress table row corrected by hand after
  `gsd-tools roadmap update-plan-progress 40` again mangled the row's own column alignment -- exactly the
  same tool defect 40-04 already found -- v1.5 milestone-summary paragraph updated), and this file (Current
  Position/Progress/Performance Metrics/Blockers-Concerns all updated to reflect 40-06 COMPLETE) -- all
  hand-edited per this project's own discipline; `gsd-tools state advance-plan`/`state update-progress`
  both re-confirmed this session to still mis-parse this repo's own `STATE.md` format (the latter silently
  substituted STALE content from elsewhere in the file into `stopped_at`/`last_activity` -- caught via
  `git diff` before committing, reverted with `git checkout --`, then hand-edited instead). Frontmatter
  re-read to confirm it still parses as valid YAML before committing.
Last session: 2026-09-16T18:30:00.000Z
  Executed plan 40-07 (CLOSING, autonomous, 3 tasks) top to bottom. Task 1 attributed this phase's own 24
  commits (all dated 2026-09-16, filtered by date from a phase-NUMBER-reused git history -- an unrelated,
  much-earlier "TASTY driver harness" Phase 40 also used `(40-0X)` commit tags) via `git show --stat` on
  every `feat`/`test` commit, confirmed each of the 11 real engine `src/main` files still carries its own
  semantic change verbatim in `HEAD` by a fresh `grep -n` re-confirmation, and wrote `40-GATE-EVIDENCE.md`:
  SC1 and SC2 both rendered PARTIAL (real http4k `routes(vararg RoutingHttpHandler)`/`routes(vararg
  Pair<Method, HttpHandler>)` collide on an identical Seq-shaped facade descriptor on the derived
  `org/http4k/routing/Http$package$` facade; plan 40-05's collision fallback correctly reverts both to array
  descriptors, but plan 40-04's TASTY pickler marks `isVararg` from Kotlin source shape alone, independent
  of that later emitter decision, so a real Scala `T*` call COMPILES `-Werror` but throws
  `NoSuchMethodError` at real JVM execution -- quoted verbatim from `evidence/40-06-sc{1,2}-*.txt`, not
  paraphrased), SC3 and SC4 both PASS. The mid-phase `VERDICT: C` re-scope (40-01) is recorded as its own
  section citing all four spike-arm evidence files. The 11-file engine frozen boundary matches this phase's
  own post-re-scope `<interfaces>`-block expectation EXACTLY, with zero unexplained divergence (a first for
  this phase -- every other v1.5 closing plan found at least one unplanned extra file); one
  `kettle-testkit/.../ConsumerJarOracle.kt` test-infrastructure file (the `kotlinStdlibJar` visibility
  widening) disclosed separately, per this project's own convention. `git status --porcelain --ignored`
  confirmed the stale `*Evidence.dir`-regeneration hazard (STATE.md carried-forward item 5) did NOT recur
  this phase, unlike 39-04. Task 2 added eight more `deferred-items.md` entries beyond plan 40-06's original
  two (fully type-erased generic varargs, primitive-element varargs, case-class vararg forwarding,
  constructor vararg parameters, vararg-on-default-overload combination, the `ACC_VARARGS`
  non-load-bearing note, and the recurrence-check entry itself), then made the closing bookkeeping call:
  re-reading `40-GATE-EVIDENCE.md`'s own SC1/SC2 PARTIAL verdicts, `VARARG-01` is LEFT `[ ]`/Pending in
  `REQUIREMENTS.md` (checkbox and mapping-table row both unchanged), with a new trailing "Last updated" note
  explaining exactly why, per this plan's own explicit instruction not to force a tick that is not true.
  Confirmed this closing plan's own commit is the ONLY Phase-40 commit touching `REQUIREMENTS.md`
  (`git log --oneline -- .planning/REQUIREMENTS.md` showed zero prior Phase-40 commits). Task 3 closed
  `ROADMAP.md` (Phase 40 `[x]`, Progress row `7/7 Complete 2026-09-16`, the stale "need re-planning" mid-phase
  warning removed, the Phase 40 Plans-list entry for 40-07 filled in, the long Phase-40 narrative paragraph
  rewritten from "IN PROGRESS (6/7 plans complete)" to "CLOSED 2026-09-16", and the v1.5 milestone-summary
  paragraph corrected from "4/6 phases, 22 plans complete" to "5/6 phases, 26 plans complete" -- a Rule-1 bug
  fix: the "22 plans complete" figure had already drifted stale by plan 40-06's own close, since 36+37+38+39
  alone already summed to 19 and 40-01..40-06 added 6 more = 25, not 22; recomputed here as 36(2)+37(7)+
  38(6)+39(4)+40(7)=26) and this file (frontmatter `completed_phases: 5`, `stopped_at`/`last_activity`
  rewritten for Phase 40's close, Current Position repointed to Phase 41/plan-phase-41, Performance Metrics
  Recent Trend/table row updated, Blockers/Concerns' `RE-SCOPE NEEDED` chain resolved and every other
  carried-forward item preserved verbatim, Session Continuity rewritten) -- all hand-edited per this
  project's own discipline (`gsd-tools state advance-plan`/`state update-progress` both still mis-parse this
  repo's own `STATE.md` format, per every prior Phase 40 plan's own confirmed finding), frontmatter re-read
  to confirm it still parses as valid YAML before committing. No `gsd-tools` state-mutating subcommand was
  invoked for the `REQUIREMENTS.md` edit itself, per the plan's own explicit instruction.
Stopped at: Phase 40 CLOSED 2026-09-16 (VARARG-01 stays Pending, measured not forced -- SUPERSEDED, see the
  next session block below: the gap-closure wave then closed this); Phase 41 (Milestone
  Acceptance -- Consumer-Showcase Rewrite) is next, not yet planned. See
  .planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md,
  .planning/phases/40-generic-array-vararg-support/40-07-SUMMARY.md, and
  .planning/phases/40-generic-array-vararg-support/deferred-items.md.
Resume file: none (superseded -- gap-closure wave 40-08..40-11 ran next; see below).

Last session: 2026-09-16T20:10:00.000Z
  Executed the gap-closure wave (plans 40-08..40-11) to completion. 40-08 (SPIKE) measured `@targetName`
  works across separate compilation, real scalac, real JVM, both matrix legs. 40-09 built the
  TASTY-emission half (`VarargOverloadDisambiguation` + `Scala3TreePickler`'s real `@targetName`
  annotation). 40-10 built the runtime-backing half (`RuntimeBackingSpec.facadeForwarders` naming a
  colliding forwarder from that shared decision instead of reverting it), proven on a permanent synthetic
  fixture. 40-11 (closing, this session) re-ran plan 40-06's own real-http4k SC1/SC2 tests, flipped from
  record-only to hard-asserted: the derived `Http$package$` facade declares
  `routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair` (Seq-shaped, collision diagnostic absent), and
  real JVM execution of both real http4k overloads returns the correctly Seq-to-array-bridged route-list
  size (`2`/`3`), zero `NoSuchMethodError`, both matrix legs -- new evidence committed alongside plan
  40-06's untouched pre-fix evidence. A separate, non-VARARG-01 gap was found and sidestepped (not fixed):
  `IncompatibleClassChangeError` reading `.status` off a value returned through
  `RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return type. The non-regression sweep found
  one pre-existing, unrelated flake (`TargetNameSpikeTest`, plan 40-08's own test) that surfaces only when
  `:kettle-tasty-emitter:test`/`:kettle-testkit:test` run in the SAME Gradle invocation (a
  `DerivedTastyLoadSweep` lazy-singleton cross-task hazard) -- confirmed unrelated via five verification
  runs, logged not fixed. `REQUIREMENTS.md`'s VARARG-01 ticked `[x]` Validated; `40-GATE-EVIDENCE.md` gained
  a "Gap closure" section (original PARTIAL preserved); `deferred-items.md`'s first entry marked RESOLVED
  plus two new entries added; `ROADMAP.md` updated (Phase 40 all 11 plans complete, Phase 41's own SC3
  dependency answered truthfully); this file hand-edited throughout (frontmatter, Current Position, Blockers/
  Concerns, Decisions, Performance Metrics) per this project's own discipline (`gsd-tools` state-mutating
  subcommands still unreliable for this repo's own `STATE.md` format, per every prior Phase 40 plan's own
  confirmed finding), frontmatter re-read to confirm it still parses as valid YAML before committing.
Stopped at: Phase 40 FULLY CLOSED 2026-09-16 (all 11 plans complete, VARARG-01 Validated); Phase 41
  (Milestone Acceptance -- Consumer-Showcase Rewrite) is next, not yet planned. See
  .planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md,
  .planning/phases/40-generic-array-vararg-support/40-11-SUMMARY.md, and
  .planning/phases/40-generic-array-vararg-support/deferred-items.md.
Resume file: none -- run /gsd:plan-phase 41 to plan the next phase.
