# Program: support every unsupported construct (future milestone "UNSUP")

Created 2026-11-10 on user request ("zaplanujmy zrobienie wszystkich unsupported constructs w przyszlosci").
Status: planning note for a milestone that does not exist yet (ROADMAP/REQUIREMENTS untouched). Nothing here changes v0.21.

Scope: the 18 `UnsupportedConstruct` categories that remain after the executor removes the three never-reported ones
(`HIGHER_KINDED_TYPE`, `CONTEXT_RECEIVER_OR_RAISE`, `ENCLOSING_CLASS_TYPE_PARAM_BOUND`). Source for "status today":
`docs/UNSUPPORTED_CONSTRUCTS.md` (commit 8faa3ffe). Demand numbers come from the repo's own sweeps; "(inferred)"
marks reading-the-code claims, "unmeasured" marks no count anywhere in the repo.

## 0. Evidence base and its limits

Real-library refusal counts (entries = refused declarations), all single Scala leg 3.9.0, v0.21 sweeps (Phases 132-134)
plus older pool; per-category tallies re-derived in `.planning/phases/134-closing-disclosure-full-collision-check-blanket-gate/134-EVIDENCE-disclosure.md`
and the ranked pool at the end of `134-GATE-EVIDENCE.md`:

| Library | mapperUnsupported total | Breakdown (from evidence) |
|---|---|---|
| ktor-server-core 3.6.1 | 69 | reified 25, suspend+default 24, default-arg 7, vararg-not-last/other 6, type alias 3, nested class 2, nested-type-ref 1, class-level f-bound 1 |
| mockk 1.14.11 | 89 | headline `mockk<T>()` reified, `mockkClass` vararg-not-last; per-category split not committed (unmeasured) |
| kotest-assertions-core | 127 | primitive vararg 48, reified 52 (134 pool), name collision 9, default-arg 5, value class 4 + suspend-VC 6, alias/applied/vararg-not-last 1 each |
| okio | 22 | default-arg 12, value class (`Unsigned.write*`) 7, sealed-unemittable 2, + `ByteString.of` primitive vararg (blocks call site) |
| sqldelight-runtime | 11 | suspend+default 2, sealed 1, reified 1, generic value class `QueryResult.Value<T>` (call-site blocker), vararg-not-last 4 |
| arrow-fx-coroutines | 44 | "most" suspend+default (all 8 `parZip`), NonEmptyList value-class users, generic aliases (no per-category count committed) |
| kotlinx-io | 3 | sealed-unemittable 3 (`Sink`, `Source`, `FileSystem`; non-public impls) |
| clikt | 8 | `CliktTesting.test` overloads (vararg-not-last, defaulted) |
| older pool | | jackson-module-kotlin reified 19, koin-core reified 7, exposed-core nested enums/objects + `ForUpdateOption` sealed |

Arrow baseline (`kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md`, 2026-08-28 vintage,
stale for value classes: 106 `VALUE_CLASS`, 9 reified, 9 f-bounded method, 6 alias, 2 sealed; many value-class cases
shipped since). Treat Arrow numbers as order-of-magnitude only.

Zero measured hits anywhere in the repo for: `UNNAMED_PACKAGE`, `NON_IDENTIFIER_NAME` (the sweep libraries have no
backticked public functions; real hazard is JVM-name hyphens from value-class mangling, a different cause),
`APPLIED_GENERIC_TYPE` (one `Array<*>` entry in kotest per the doc), `INNER_CLASS`, `VALUE_CLASS_MEMBER_BRIDGE`
(measured only in synthetic fixtures), `CLASS_LEVEL_APPLIED_FBOUND` beyond http4k's 2 and Ktor's 1.

Out-of-enum but adjacent and bigger than most categories (not in the 18, listed so the program is not blind to it):
"extension property refused by the metadata front end" (Ktor 31, clikt 7, Okio 9, arrow-fx 1 = 4 libs, rank 1 in the
134 pool) and "unresolved supertype classifier" (3 libs). These are front-end diagnostics, not `UnsupportedConstruct`;
recommended as a bonus phase or separate milestone (decision D-1 below).

## 1. Groups by root cause / unlocking capability

### G1. Suspend ABI family: SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING, SUSPEND_VALUE_CLASS_COMPOUNDING

- Root cause: the suspend forwarder (`SuspendRuntimeBacking.verify`) resolves the kotlinc host method by exact name
  and has never been combined with kotlinc's `$default` mask method or `-<hash>` mangled names.
- Build: (a) suspend-aware default forwarder: reduced-arity Scala overloads whose backing calls
  `name$default(args..., mask, marker, Continuation)`; (b) reuse the non-suspend mangled-name resolution in the suspend
  path. Mapper change = remove two refusals; runtime-backing change = new forwarder shapes; no new TASTY form
  (inferred: both halves ship separately today).
- Measurement first (spike G1-S): real kotlinc compile of fixtures `suspend fun f(a: String, b: Int = 3): String`,
  `suspend fun g(id: UserId): String`, plus their combination, member and top-level, with a defaulted trailing and
  non-trailing parameter; `javap -p -c` the host (`f`, `f$default`, mangled `g-<hash>`); then hand-write the Scala 3
  forwarder shape and run it through real scalac and a real JVM, comparing the result against calling the Kotlin
  directly through a coroutine runner. Pass: derived jar compiles with scalac and the three call forms (all args,
  defaulted, mangled) return the Kotlin result on a real JVM; fail: any `NoSuchMethodError` / wrong mask semantics.
- Upstream dependency: none (kotlinc ABI only; stable within the 2.x line, re-spike on newest Kotlin in matrix).
- Demand: highest in the repo. Suspend+default: Ktor 24, arrow-fx most of 44 (all 8 `parZip`), SQLDelight 2, Kotest 6
  (via value-class variant), 4 libraries; `parZip` is a call-site blocker for arrow-fx (COMMUNITY2-08 stays PARTIAL).
- Effort M (default half) + S (mangled half). Risk: low-medium (mask handling with non-trailing defaults, Continuation
  placement); regression risk contained to suspend path.
- Verdict: **DO, first** (rank 1).

### G2. Vararg family (OTHER corner 1+2; also interface vararg runtime gap)

- Root cause: Scala 3 requires the repeated parameter to be last; primitive `vararg` needs Seq-to-primitive-array
  unpacking; interface `vararg` has no runtime forwarder (SQLDelight `notifyListeners` NoSuchMethodError).
- Build: (a) primitive-element vararg: emit `xs: Byte*` and a forwarder that copies into `ByteArray` and calls the
  real method (mapper plus runtime backing); (b) non-last vararg: expose with the vararg moved last is a call-shape
  change, so instead emit an additional overload taking `Seq[T]`/`Array[T]` in the original position (or
  `@targetName` alias), decision D-3; (c) interface vararg forwarder.
- Measurement first (spike G2-S): kotlinc fixtures `fun of(vararg b: Byte)`, `fun f(vararg xs: String, flag: Boolean)`,
  interface `fun notify(vararg t: String)`; javap to confirm Kotlin's `[B`/`[Ljava/lang/String;` real signatures; Scala
  prototype built by hand and compiled with real scalac 3.3 floor, 3.9 and next. Pass: Scala call `of(1.toByte, 2.toByte)`
  and the chosen non-last encoding execute on a JVM and reproduce Kotlin results; interface case implemented from
  Scala without `NoSuchMethodError`. Fail: the Scala varargs-to-Array spelling differs per Scala version (this
  is why the 3.3 floor matters).
- Upstream: none known.
- Demand: vararg-not-last: Ktor 6, MockK `mockkClass`, SQLDelight 4, Kotest 1, clikt (4 libs, call-site blockers
  SQLDelight `addListener`/`removeListener`, MockK); primitive vararg: Kotest 48, Okio `ByteString.of` (2 libs,
  call-site blocker for Okio).
- Effort M. Risk low (call-shape decision is the only real risk).
- Verdict: **DO, second** (cheap, 4+2 libs, unblocks Okio and SQLDelight call sites).

### G3. Value-class ABI family: VALUE_CLASS, VALUE_CLASS_MEMBER_BRIDGE (+ the value-class+default overlap with G1)

- Root cause: box/unbox decision and `-<hash>` mangling for five unmeasured shapes: generic value class `Box<T>`;
  value-class param + defaulted param (needs mangled `$default` name); value-class param with bare type-parameter
  return; `vararg` of a value class; non-public primary constructor; and per-member bridge shapes (extension receiver,
  context param, suspend, default, vararg, direct `Result`).
- Build: per shape, a measured mangling/boxing rule in the mapper plus a runtime-backing bridge; generic value class is
  the only shape that likely needs a new emitter form (a Scala class with a boxed field and `apply`; whether
  an `opaque type` is usable is inferred NOT possible because erasure of `Box<T>` is Object, to be measured).
- Measurement first (spike G3-S): one kotlinc fixture per shape (7-8 files), `javap` all of `constructor-impl`,
  `box-impl`, `unbox-impl`, `-<hash>`, `$default-<hash>` outputs; for the generic value-class and bare-T-return
  shapes also record how kotlinc itself boxes at a call site for `T = String` and `T = Int` (call-site-dependent boxing is
  the stated reason for refusal; if the callee result is always boxed Object for non-reified T the shape may be
  tractable). Pass: a table "shape -> JVM descriptor -> Scala forwarder -> executes on a JVM identical to Kotlin" with at
  least the default-argument and vararg shapes green. The bare-T-return shape is allowed to end in a measured "refuse
  stays" verdict.
- Upstream: none. Reuses value-class work from v0.2 Phase 17 and v0.9 Phases 62-62.2.
- Demand: Kotest 4+6, Okio 7, SQLDelight 3 (generic `QueryResult.Value<T>`, call-site blocker), arrow-fx NonEmptyList
  users: 4 libs; generic value class alone 2 libs. `VALUE_CLASS_MEMBER_BRIDGE`: unmeasured in real libraries.
- Effort L (five shapes plus member bridges, each its own measurement). Risk high: undocumented kotlinc mangling, one
  wrong guess is a runtime trap (the exact failure the refusals prevent).
- Verdict: **DO, third, split**: G3a (value class + default, vararg, non-public constructor; M) then G3b (generic
  value class and bare-T return; L). Member bridges: **DEFER** until a real library hit exists (trigger: a sweep
  reports a `VALUE_CLASS_MEMBER_BRIDGE` entry in a real jar).

### G4. Nested / inner family: NESTED_CLASS, NESTED_TYPE_REFERENCE, INNER_CLASS

- Root cause: nested declarations are hosted on the outer companion, which only handles class/interface/sealed-child
  object; nested `object` (non-sealed-child) and `enum class` are refused and cascade into
  `NESTED_TYPE_REFERENCE`; `inner` data class, inner in `object`/companion, and multi-level inner are unmeasured.
- Build: extend companion hosting (and runtime backing) to plain nested objects and nested enums (the enum needs the
  enum runtime backing inside a companion); then the cascade shrinks by itself. Inner: measure the three shapes, or
  switch to path-dependent types which needs a `SELECTtpt` form the pickler has never written (new TASTY form).
- Measurement first (spike G4-S): kotlinc fixtures for `class Outer { object Registry; enum class Mode {A,B} }`;
  write the Scala 3 shape scalac itself emits for `class Outer; object Outer { object Registry; enum Mode { case A, B } }`
  as the reference TASTY (`dotc -Yprint-tasty` / tasty-query dump), diff against what Kettle emits for a hosted nested
  class today. Pass: real scalac accepts consumer code `Outer.Registry` and `Outer.Mode.A` against Kettle's
  derived TASTY and a JVM run resolves the Kotlin `Outer$Registry` / `Outer$Mode` classes. For inner: a separate
  ground-truth for `outer.Inner` path-dependent vs ctor-folded shape; may end in a measured "stay refused".
- Upstream: none expected (enum constants via tasty-query worth a check, inferred).
- Demand: Ktor nested class 2 + type-ref 1; exposed-core `Table`/`Op` nested objects and enums (many, uncounted;
  unmeasured), `ForUpdateOption` sealed (see G6). Inner class: unmeasured in any real library.
- Effort M (objects), L (enums, inner). Risk medium (enum runtime backing).
- Verdict: nested object + nested enum **DO, fourth**; inner variants **DEFER** (trigger: a real library hit; the
  single-level supported shape already covers common Kotlin).

### G5. Type alias: TYPE_ALIAS

- Root cause: mapper gate predates the generic-alias writer; the emitter already writes `LAMBDAtpt` and
  `GenericTypeAliasShapeAcceptanceTest` shows real scalac accepts it (doc says so, inferred that only the gate is
  left).
- Build: lift the gate for Kotlin-compiled targets; handle alias-to-unrepresentable by following the target's own status.
- Measurement first (spike G5-S): one consumer-compile test per shape: `typealias Handler<T> = (T) -> Unit`,
  `typealias Table<K,V> = Map<K,List<V>>`, alias to a refused type. Pass: real scalac `-Werror` compiles a consumer
  that names the generic alias and passes a lambda, on 3.3 floor, 3.9, next. Note the 134 baseline lists
  `GenericTypeAliasGroundTruthTest` as failing at base with an E018 syntax error in the test source itself (fixture
  collapse, a Phase 139/140 migration matter), so the ground truth must be rerun first, not assumed.
- Upstream: none.
- Demand: Ktor 3, arrow-fx 2 (`RaiseHandler`), Kotest 1 = 3 libs; no call-site blockers measured.
- Effort S. Risk low.
- Verdict: **DO, early** (cheapest item in the program; do it with the first phase's tail or as part of G7 quick wins).

### G6. Sealed hierarchy: SEALED_HIERARCHY_NOT_EMITTABLE

- Root cause: cascade. Causes: nested object/enum child (closes with G4), no subclass in module, child cannot be mapped,
  metadata/`PermittedSubclasses` disagreement, and non-public children (`kotlinx-io` `Sink`/`Source`/`FileSystem`
  with `internal` implementations; Okio `BufferedSink`/`BufferedSource`; SQLDelight 1; exposed-core `ForUpdateOption`).
- Build: nothing new for the cascade causes. For the non-public child, the only exhaustive-safe options are (a) emit
  the hierarchy as sealed with a synthetic hidden child standing for "unknown internal impl" (changes exhaustiveness
  meaning, needs a user decision), (b) keep the open-type fallback.
- Measurement first (spike G6-S): after G4, re-run the five libraries and count how many `SEALED_HIERARCHY_NOT_EMITTABLE`
  entries remain by cause. Pass: the report is a table cause -> count; the metric is not a thing to implement against.
- Demand: 4 libs (kotlinx-io 3, Okio 2, SQLDelight 1, exposed-core).
- Effort S (measurement) to M. Risk low.
- Verdict: **DO as a metric only, inside G4's closing gate**; the non-public-child case is **WILL NEVER as sealed**
  (structural: a sealed Scala type whose `@Child` points at an unemitted type compiles `match` as exhaustive and fails
  at run time; open-type fallback is the permanent right answer), unless D-5 (synthetic child) is approved.

### G7. Bounds family: CLASS_LEVEL_APPLIED_FBOUND, FBOUNDED_METHOD_TYPE_PARAMETER

- Root cause (method level): kotlinc erases a multi-bound method type parameter to its first bound, Scala's `erasedGlb`
  picks lexicographically, so the forwarder descriptor cannot match. Root cause (class level): several bounds share the
  same erasure ambiguity; a sibling-parameter bound (`class Paired<A, B : Comparable<A>>`) has no measured TASTY shape.
- Build: method level: forwarder that targets kotlinc's real descriptor regardless of what scalac erasure would choose
  (e.g. emit the method with the first bound as the only erased bound via an explicit cast bridge in the runtime
  backing). Class level: sibling-bound TASTY shape (new, measured) and multi-bound via the same bridge.
- Measurement first (spike G7-S): dump real scalac TASTY for `class Paired[A, B <: Comparable[A]]` and
  `class Ranked[T <: Comparable[T] & java.io.Serializable]`; kotlinc fixtures for the two Kotlin shapes; compare
  erased descriptors (`javap`) on both sides. Pass: a consumer calls the derived member and a JVM executes it without
  `NoSuchMethodError` for the sibling case; for multi-bound, a descriptor-reconciling bridge executes. Fail: the only
  way to match kotlinc is to change dotc erasure (stated not an option).
- Upstream: scala/scala3#27176 applies ONLY to reaching kotlin-stdlib's own `@JvmMultifileClass` static members
  (`sorted`/`maxOf`), not to these two refusals; do not cite it for the bounds themselves. Enum KDoc labels both
  "BOUNDS-02 residual (v2)".
- Demand: http4k 2 (`RoutingHandler.Self`, `TemplatedRoute.F`), Ktor 1, Arrow baseline method-level 9 (2026-08 vintage);
  call-site blockers: none measured.
- Effort M-L. Risk medium-high (erasure bridging is subtle).
- Verdict: **DEFER**, trigger: a real library call-site blocker (none today). If measured only as noise, stays refused.
  Possible honest outcome after spike: method-level multi-bound is an erasure impossibility without a bridge: mark
  per spike result.

### G8. Naming family: NON_IDENTIFIER_NAME, MEMBER_NAME_COLLISION, UNNAMED_PACKAGE

- NON_IDENTIFIER_NAME: Scala backticks are representable in source, but scalac re-encodes the hyphen/non-ASCII
  characters in the JVM name (`NoSuchMethodError`, measured for `plus-LRDsOJo`). Possible fix: carry the real JVM name
  with `@targetName("...")` on a Scala-legal alias (inferred; unmeasured). Measurement spike G8-S: kotlinc fixture
  ``fun `parses empty input`()`` and `fun größe()`; hand-write Scala `@targetName("parses empty input") def parsesEmptyInput()`
  and `@targetName` on a method whose JVM name has a space; check scalac accepts `@targetName` strings that are not valid
  Scala identifiers on 3.3 floor (a JVM-legal name with `-` or space) and TASTY carries the name. Pass: real call executes.
  Demand: unmeasured in all sweeps (0). Effort S-M.
- MEMBER_NAME_COLLISION: several unrelated causes (cross-file top-level merge, companion `apply` relocation, operator
  alias collision, synthesized companion member collision, extension receiver-vs-param name). Demand: Kotest 9 (cross-file
  same-erased-signature). Build: a placement scheme per collision kind (`@targetName` disambiguation is the common
  tool, inferred). Effort M (many small cases). Verdict: **DEFER**, trigger: a real library call-site blocker; the
  Kotest 9 are non-call-site.
- UNNAMED_PACKAGE: Scala rule: definitions in the empty package are not accessible from a named package, so even
  with a TASTY shape nothing useful could consume them (inferred from the Scala spec; not measured). Demand 0.
  Verdict: **WILL NEVER** (not worth any spike; structural reason: consumers cannot name it).
- Overall verdict for G8: NON_IDENTIFIER_NAME **DEFER with a cheap spike** (S) bundled into a "quick wins" phase;
  MEMBER_NAME_COLLISION **DEFER**; UNNAMED_PACKAGE **WILL NEVER**.

### G9. Default-argument corners: DEFAULT_ARGUMENT

- Root cause: (1) reduced-arity overloads that collide in JVM erasure (`clash(a, b=1, c, d=2)`), a JVM limit for
  synthesized overloads; (2) secondary constructors with defaults, which the model does not represent.
- Build: (1) Alternative to synthesized overloads: emit real Scala default parameters (`b: Int = ...`) whose default
  getters call kotlinc's `name$default` method with the mask. This removes the erasure collision entirely
  because Scala default getters are named by position (`f$default$2`), not erasure, but needs a new TASTY shape
  (DEFAULTparam + getters with runtime-backing for the getters) and a measured interaction with `@targetName`.
  (2) Model secondary constructors (new `KConstructor` list in the model, mapper, emitter: `apply` overloads on the
  companion or Scala auxiliary constructors).
- Measurement first (spike G9-S): real scalac output for a Scala class with default params; kotlinc `$default` call
  semantics from Scala bytecode; check that Scala default getters can legally return a value computed by invoking the
  Kotlin `$default` method (the mask contract is "pass zero for omitted"). Pass: a consumer omitting an arbitrary
  subset (`clash(1, c = 3)`) executes and gives the Kotlin result for each overload that is ambiguous today.
- Upstream: none.
- Demand: Ktor 7, Okio 12, Kotest 5, MockK `verify`/`internalVerify` (4 libs, none a blocker: MockK worked around).
- Effort L (new default-parameter model). Risk medium-high (changes the shipped default-argument surface).
- Verdict: secondary-constructor half **DO** (S-M, contained, Phase 14 residual); erasure-collision half **DEFER**,
  trigger: a measured call-site blocker. Not impossible: Scala's default getters sidestep the JVM collision, but the
  shipped overload strategy already covers most cases (the 24-overload budget fallback).

### G10. APPLIED_GENERIC_TYPE (`Array<*>`)

- Root cause: a star-projected `kotlin.Array` reaches the mapper with no element type. Build: map `Array<*>` to
  `Array[?]`/`Array[Any]` (Scala 3 `Array[?]`); measure TASTY wildcard bound shape. Measurement first (spike G10-S): scalac
  dump of `def size(a: Array[?]): Int` and a consumer calling it with `Array[String]` on a JVM. Pass: real scalac
  accepts; descriptor `[Ljava/lang/Object;` matches kotlinc. Demand: 1 (kotest), unmeasured elsewhere. Effort S.
  Risk low.
- Verdict: **DO as part of quick wins** (bundle with G5, G8's NON_IDENTIFIER spike).

### G11. REIFIED_TYPE_PARAMETER

- Root cause: reification is kotlinc substituting the type argument into the inlined body at each call site. The
  compiled method that remains for Java interop contains the body with `reifiedOperationMarker` placeholders and throws
  when called without inlining (measured `InvocationTargetException`). A Scala caller cannot trigger Kotlin inlining.
- Honest assessment: **not impossible in principle**, only impossible via call-site inlining of the pre-compiled jar.
  Three routes exist: (a) Kettle rewrites the bytecode of each reified function at derivation time into a variant
  taking a `Class<T>`/`ClassTag[T]` parameter, replacing the `reifiedOperationMarker` + following instanceof /
  checkcast / ldc / `typeOf` sequences (this is the same transformation kotlinc's own reified inliner performs; large,
  fragile, kotlinc-version-coupled; effort L); (b) curated hand-written Scala replacements per high-value function in
  `kettle-consumer-support` (`filterIsInstance`, Kotest `shouldBeInstanceOf<T>`, `mockk<T>()` forwarding to the
  `KClass` overload that already exists); (c) status quo. Library demand is the largest of all categories: Ktor 25,
  Kotest 52, jackson 19, koin 7, MockK headline, SQLDelight 1, arrow 9 (6+ libs; call-site blockers MockK, Kotest).
- Measurement first (spike G11-S): kotlinc fixtures `inline fun <reified T> isA(x: Any?) = x is T`,
  `... = T::class.java`, `... = typeOf<T>()`; `javap -c` to list which marker/operation shapes the body contains
  (INSTANCEOF, CHECKCAST, LDC class, NEW array, typeOf, plus nested inline-reified calls passing T on); classify the
  marker kinds in a real jar (Kotest, Ktor, Arrow: count each marker operation). Pass for route (a): >= 90% of the
  real reified functions use only the simple markers (INSTANCEOF/CHECKCAST/class-literal/delegating to another
  reified call) and a prototype ASM rewrite of three of them executes with `Class[T]` on a JVM. Fail: nested
  inline lambdas with `crossinline` bodies or `typeOf` with generics appear in a large share. Route (b) pass:
  curated list of N functions covering >= 80% of call-site-blocking cases (MockK/Kotest headline).
- Upstream: none. Reified inline TASTY (Scala `inline` with a transparent body) is a different route that would need
  Kettle to emit Scala source-level bodies in TASTY, an INLINE-flag form with trees; (inferred) it would need the full
  Kotlin body re-expressed in Scala trees, out of reach for a bytecode-derived pipeline.
- Effort L-XL (route a), M (route b). Risk high (a): kotlinc-version-coupled; low-medium (b).
- Verdict: **DEFER** (not WILL NEVER): trigger = decision D-4. Route (b) curated KClass-overload helpers first
  (cheap, demand-driven); route (a) only after the marker-kind census passes. Prior triage rated curated helpers
  "medium ROI" (`.planning/research/unsupported-construct-triage.md` C1); the 134 pool calls the general case a
  "PERMANENT boundary" (kept: general call-site inlining is permanent).

### G12. OTHER (catch-all)

- Four shapes: non-last vararg and primitive vararg (G2), empty `enum class` (Scala 3 enum needs a case; could be emitted
  as an `object` with no values; effort S; demand 0, unmeasured), enum entry with a body (entry ships, members dropped;
  a located warning not a refusal; could emit entry-specific members via anonymous subclasses, needs enum-case bodies
  the Scala 3 enum lacks, so **WILL NEVER** as members on cases: Scala 3 enum cases carry no members; workaround is a
  sealed class instead of an enum, which breaks `values`/`valueOf` parity).
- Verdict: vararg shapes inside G2; empty enum **DEFER**; enum-entry bodies **WILL NEVER** as cases (structural).

## 2. Ranking: (real-library impact x feasibility) / effort

Impact = distinct libraries blocked plus call-site blockers (from the 134 pool); feasibility from the doc "Could we?" column.

| Rank | Group | Libs / call-site blockers | Feasibility | Effort | Verdict |
|---|---|---|---|---|---|
| 1 | G1 suspend + default, suspend + value class | 4 / arrow-fx `parZip` | high (both halves exist) | M | DO first |
| 2 | G2 vararg family | 4+2 / SQLDelight, MockK, Okio | high | M | DO second |
| 3 | G5 TYPE_ALIAS + G10 `Array<*>` + G8 NON_IDENTIFIER spike (quick wins) | 3 / none | high | S | DO (quick wins phase) |
| 4 | G3a value class: default, vararg, non-public ctor | 3-4 / Okio, Kotest | medium | M | DO |
| 5 | G4 nested object + enum, G6 sealed metric | 3-4 / none | medium | M-L | DO |
| 6 | G3b generic value class, bare-T return | 2 / SQLDelight `QueryResult.Value` | low-medium | L | DO, last, measured |
| 7 | G9 secondary-ctor defaults | 4 / none | high | S-M | DO inside G2's neighbor or own phase |
| 8 | G11 reified route (b) curated, route (a) census | 6+ / MockK, Kotest | medium (b), low (a) | M / XL | DEFER (D-4) |
| 9 | G9 erasure-collision half, G7 bounds, G8 MEMBER_NAME_COLLISION, inner variants, VALUE_CLASS_MEMBER_BRIDGE | 1-3 / none measured | low-medium | M-L each | DEFER (trigger: real call-site blocker) |
| - | UNNAMED_PACKAGE, enum-entry bodies, non-public sealed child as sealed | 0 | none | - | WILL NEVER |

## 3. Impossibility, honestly

None of the 18 is provably impossible for every case. The structural ones:

- `UNNAMED_PACKAGE`: Scala does not let named-package code reference the empty package (language rule, inferred
  from the spec, not measured here); a tool can emit a TASTY shape but no consumer can name it. WILL NEVER.
- `REIFIED_TYPE_PARAMETER` general case: a pre-compiled Kotlin jar cannot provide call-site inlining, and a Scala
  caller can never trigger kotlinc's inliner. WILL NEVER as "call it like Kotlin"; but per-function replacement
  (route b) and bytecode re-inlining (route a) are possible, so the category as a whole is DEFER.
- Enum entry with a body: Scala 3 enum cases cannot carry members. WILL NEVER as enum-case members.
- Non-public sealed child: a sealed Scala type with an unemitted `@Child` is unsound for exhaustivity.
  WILL NEVER as `sealed` (open fallback stays) unless D-5.
- `DEFAULT_ARGUMENT` erasure collision of synthesized overloads: a JVM limit only for the overload strategy;
  not a limit for the Scala default-getter strategy (G9). Not impossible.
- `FBOUNDED_METHOD_TYPE_PARAMETER`/multi-bound: impossible only if matched by changing dotc erasure, which is
  excluded; a bridge may work. Not impossible.

## 4. Proposed milestone: "UNSUP — Unsupported Constructs, Measured Closure" (name tentative)

Phases 3-8; each phase = (plan 1) measurement spike per the kettle-measurement-first-planning rule (real kotlinc
and real scalac ground truth, results committed as evidence, pass/fail stated above), (plan 2) implementation,
(plan 3) closing gate: the enum entry/label reconciled, `docs/UNSUPPORTED_CONSTRUCTS.md` row updated,
sweep libraries re-derived, zero new failure versus a frozen baseline.

| Phase | Name | Group | Requirement | Verdict if spike fails |
|---|---|---|---|---|
| A | Suspend + default, suspend + value class forwarders | G1 | UNSUP-01 | record measured shape, keep refusal |
| B | Vararg: primitive element, non-last, interface forwarder | G2 | UNSUP-02 | keep non-last refused, ship the rest |
| C | Quick wins: generic type alias, `Array<*>`, non-identifier names via `@targetName`, secondary-constructor defaults | G5, G10, G8-ident, G9-ctor | UNSUP-03 | per-item verdict |
| D | Value class corners: default, vararg, non-public ctor; then generic value class and bare-T return | G3 | UNSUP-04 | generic shapes stay refused with a measured reason |
| E | Nested object and nested enum hosting; sealed metric | G4, G6 | UNSUP-05 | enum may split to its own phase |
| F | Reified: marker census plus curated `KClass`-overload helpers (route b) | G11 | UNSUP-06 | census fail = route (a) rejected on record |

Deferred (no phase): bounds family G7, MEMBER_NAME_COLLISION, inner variants, VALUE_CLASS_MEMBER_BRIDGE,
erasure-collision defaults, empty enum. Closing: UNSUP-07 = reconcile the enum, doc, FEATURE_PARITY and BACKLOG
after the last phase (a docs/metrics phase G or folded into F's gate).

Proposed ROADMAP-style success criteria (per phase sample, A):
  1. A real kotlinc fixture of each shape (`suspend fun f(a, b = 3)`, `suspend fun g(id: UserId)` and their
     combination) derives through the real Kettle pipeline with no refusal, and a real Scala 3 consumer compiled with
     `-Werror` calls all forms and a real JVM returns the Kotlin-identical results.
  2. The spike evidence (kotlinc `javap`, scalac compile output) is committed before the first implementation commit.
  3. Ktor server-core's suspend+default entry count (24) drops to 0 and arrow-fx's `ParZip.parZip` is callable from
     derived Scala (COMMUNITY2-08 re-measured, not ticked blindly).
  4. The corresponding `UnsupportedConstruct` entry and `docs/UNSUPPORTED_CONSTRUCTS.md` row say what is supported now;
     every other category's count in the sweep is unchanged (zero collateral movement).
  5. Verified on all Phase 145 push legs (3.3 floor, 3.9 LTS, 3-next).

Ordering constraints:
- Start after Phase 145 lands (three push legs; every new capability must be green on 3.3 floor + 3.9 + next, and the
  3.3 floor is exactly where Scala varargs and default-getter behavior may differ) and after Phases 139/140 (fixture
  migration, so new tests are written as plugin-derive fixtures, not as `ScalaOracle.compile` strings; many
  ground-truth tests, e.g. `GenericTypeAliasGroundTruthTest`, are currently red at base from collapsed fixtures, so the
  G5 spike must start by rerunning them).
- Phase A before D (both need the mangled-name resolution in forwarders; reuse, do not duplicate).
- Phase E before the sealed metric is read; Phase C's secondary-constructor model change should not run in parallel with
  anything touching `KotlinDecls.kt` (the model is the hot file in the v0.21 refactors).
- `trackedAs` labels are pinned: `UnsupportedFeatureTest` requires non-blank label and trackedAs; the text
  "tracked as ..." is asserted in 7 test files plus the plugin-derive fixture expected warnings
  (`pluginDeriveFixtures/ctordefault-secondary-ctor-refused/expected.warnings`). When a refusal is lifted, the enum
  constant stays while any shape is still refused; removing a constant is a coordinated edit of enum, tests,
  fixture `expected.warnings` and docs. Do not rename labels (`SUSPEND-02`, `FUTURE-05`, ...) opportunistically.
- Foreign uncommitted edits in kettle-model/mapper/metadata-frontend (the enum-removal refactor) must be merged
  before Phase A starts.

## 5. Decisions for the user

- D-1: include the extension-property front-end gap (4 libs, rank 1 in the 134 pool, not an enum category) as a Phase
  A-bis, or keep this milestone strictly the 18?
- D-2: milestone order: ship G1+G2 first (recommended) or start with the quick wins as a warm-up?
- D-3: non-last vararg encoding: overload with `Seq`/`Array` in original position (call shape differs) or leave refused?
- D-4: reified: approve route (b) curated helpers only now, and fund the route (a) bytecode re-inlining census, or
  declare the category a permanent boundary as the 134 pool does?
- D-5: non-public sealed child: stay open-type (recommended) or emit sealed with a synthetic hidden child?
- D-6: generic value class (`QueryResult.Value<T>`): worth the L effort and risk, given 2 libraries?
- D-7: remove vs retain the enum constants whose categories end fully supported (changes the enum, tests and fixtures)?
- D-8: should the milestone gate every phase on a real-library re-sweep (cost: sweep time) or only on the
  affected libraries?

## Decyzje usera (2026-11-10, po raporcie planisty)

- **D-1 TAK:** luka front-endu dla extension property wchodzi do milestone'u jako osobna grupa (blokuje Ktor 31, clikt 7, Okio 9, arrow-fx 1).
- **D-2 OK:** kolejność: najpierw suspend (A), potem vararg (B).
- **D-3 BADANIE:** kodowanie varargu nie na końcu wymaga najpierw researchu (notatka `2026-11-10-non-last-vararg-research.md`); do czasu wyniku zostaje odrzucane.
- **D-4 ZOSTAWIĆ:** reified zostaje w DEFER, bez decyzji o ścieżce (a) ani (b).
- **D-5 OTWARTE:** user potrzebuje więcej informacji (wyjaśnienie w rozmowie, trzy opcje i ich skutki dla `match`); do tego czasu obowiązuje dzisiejsze zachowanie (klasa zostaje otwartym typem).
- **D-6 TAK:** generyczna value class jest warta nakładu L (ostatni krok fazy D, z możliwym zmierzonym "stays refused").
- **D-7 TAK:** stałe enuma dla kategorii, które skończą w pełni wspierane, są usuwane razem z testami, fixture'ami i dokumentami (jedna zmiana na kategorię przy zamknięciu jej fazy).
- **D-8 TYLKO DOTKNIĘTE:** bramka fazy wymaga ponownego przeglądu tylko dotkniętych bibliotek, nie pełnego sweepu.

### D-5 uzupełnienie (2026-11-10, pomiar scalac 3.9.0)

Sonda: `sealed trait Result` + `object Result { class Ok; private class Failure }` skompilowane osobno od klienta.
- Klient z samym `case _: Result.Ok`: ostrzeżenie E029 "match may not be exhaustive. It would fail on pattern case: _: Result.Failure" (scalac zna prywatne dziecko z TASTY).
- Z `case _ =>`: bez ostrzeżenia. Nazwanie `Result.Failure` w kliencie: błąd E173 (private).
- Wniosek: poprzednia opcja "sealed z widocznymi dziećmi = ciche MatchError" była błędna. Cel dla D-5: opcja 4 = zachować `sealed` i wyemitować ukryte dziecko jako prywatną klasę zagnieżdżoną w companion (zachowanie identyczne z natywnym Scala), fallback = otwarty typ (dzisiejsze zachowanie). Niezmierzone: czy emiter Kettle potrafi wyemitować prywatne dziecko z flagą PRIVATE i listą dzieci; spike w fazie E (Kotlin sealed interface + private class, klient jak wyżej, nogi 3.3/3.9/next). Decyzja usera ("to zrobmy 4", 2026-11-10): D-5 = opcja 4, fallback = otwarty typ jeśli spike w fazie E pokaże, że emisja jest niewykonalna.

### Korekty tabeli i ścieżka dla value class (2026-11-10, rozmowa z userem)

- **TYPE_ALIAS:** Scala ma aliasy, także generyczne, a writer już istnieje. Jedynym blockerem jest nasza bramka w mapperze (quick win, grupa C).
- **APPLIED_GENERIC_TYPE (`Array<*>`):** `Array[?]` jest poprawnym zapisem w Scali 3. Brakuje wsparcia wildcardu w modelu, mapperze i pickerze (`TypeBounds` jako argument typu) oraz pomiaru TASTY. Dziś `starProjectionSubstitute` zwraca `null` dla `kotlin.*`. Wildcard odblokuje też inne gwiazdki.
- **CLASS_LEVEL_APPLIED_FBOUND / FBOUNDED_METHOD_TYPE_PARAMETER:** `where T : X, T : Y` mapuje się na `T <: X & Y`. Zostają kształt z ograniczeniem na inny parametr typu oraz niezgodność erasure dla metod (kotlinc: pierwsze ograniczenie, scalac: leksykograficznie). Wracamy do tego w odpowiedniej fazie.
- **Value class (grupa D), ścieżka:** odtworzyć desugaring kotlinca. Najpierw czytać źródło kotlinca (`InlineClassAbi`, `mangleSignature`), a pomiar na pinie 2.4.0 i na liniach testKt19..24 traktować jako test potwierdzający.
  1. `Box<T>` (kształt 1) razem z członkami value class (default, vararg, suspend, `Result`): spike z fixture na kształt, w trybach plugin-derive i derived-jar.
  2. Funkcja z value class i defaultem (kształt 2): mangling nazwy `$default`, deterministyczny.
  3. Vararg o elemencie value class (kształt 4): zależy od decyzji D-3.
  4. Niepubliczny konstruktor (kształt 5): decyzja o widoczności, bez pomiaru ABI.
  5. `fun <T> f(m: Meters): T` (kształt 3): boxing zależy od argumentu typu w miejscu wywołania. Zostaje na koniec, prawdopodobnie odrzucone albo "zawsze boxuj", wymaga decyzji usera.
