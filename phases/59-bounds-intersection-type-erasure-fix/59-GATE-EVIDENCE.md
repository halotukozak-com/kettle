# Phase 59 Gate Evidence — Bounds & Intersection-Type Erasure Fix

**Measured:** 2026-09-28 (plans 59-01..59-04 built the fix/proofs test-first; this plan, 59-05, is the
CLOSING plan and ran the both-legs blanket gate) · **Requirements:** BOUNDS-01 (in full), BOUNDS-02
(method-level half only) · **Tools:** Gradle 9.6.1, Java 21 (OpenJDK 21.0.10, Homebrew), Kotlin 2.4.0,
kotlinc 2.0.21 + 2.4.0 (cross-version), BOTH Scala 3 matrix legs — default/latest 3.9.0 and LTS 3.3.8
(`-PscalaTestVersion=3.3.8`).

This is Phase 59's designated closing-plan gate (59-05), backing all four of `ROADMAP.md`'s "#### Phase 59"
success criteria. Plan commits: `97cb4f66`/`442bd7fc`/`ab1cdcd3`/`76ef80e7` (59-01, metadata front end
populates `KTypeRef.isInterface`), `05fd130c`/`17d84ece`/`e49d4a7f` (59-02, erasure-table ground-truth
sync), `a6c6b430`/`919f474c`/`c36fa0fa` (59-03, real-JVM intersection-bound dispatch), `e7673926`/
`fb43eb84`/`dacd1b66` (59-04, real-stdlib Comparable execution). Every quoted line below comes from a
committed evidence file, this plan's own gate run's console log, or `git` output — never a paraphrase
presented as measurement.

---

## SC1 — All-interface intersection-bound dispatch on a real JVM

**ROADMAP criterion (verbatim):**

> A purpose-built all-interface intersection-bound value (`where T : A, T : B`) dispatches correctly
> through the type parameter on a real JVM execution, not just a typecheck.

**(a) The safe-pattern proof (59-03), real kotlinc -> Kettle -> scalac -> JVM**
(`evidence/59-03-intersection-dispatch-javap.txt`, PART 2, quoted verbatim):

```
INTERSECTION-SAFE-PATTERN: PickFactory.make().total()/label() from Scala = 7,ann+bob
INTERSECTION-ALIGNED-DIRECT: Describe.describe[Person] from Scala = ann:3 (forwarder descriptor (Lkettle/sample/Aged;)Ljava/lang/String;)
INTERSECTION-MIXED-DIRECT: MixedPick.pick[Dog] from Scala = rex:5 (forwarder descriptor (Lkettle/sample/Animal;)Ljava/lang/String;, kotlinc host descriptor (Lkettle/sample/Animal;)Ljava/lang/String;)
```

`PickFactory.make().total()`/`.label()` is exactly Phase 15's already-proven-safe pattern (`15-02-SUMMARY.md`
"What DOES work end-to-end through the Kettle path"): a `Pick<T> where T : Named, T : Aged` value, all
built in Kotlin, dispatched via Scala. `Describe.describe[Person]` (all-interface, declaration order aligned
with dotc's own tie-break) and `MixedPick.pick[Dog]` (mixed class+interface, declared interface-first) are
Scala-direct method calls that also dispatch correctly.

**(b) Both legs, real JUnit console, zero failures**
(`evidence/59-03-intersection-dispatch-javap.txt` PART 3, this gate's own console log reproduces the same
five green tests on both legs):

```
IntersectionBoundDispatchAcceptanceTest > a Kotlin-built all-interface intersection-bound value dispatches through T from Scala(Path) PASSED
IntersectionBoundDispatchAcceptanceTest > a Scala call into an all-interface method bound executes when declaration order matches dotc's choice(Path) PASSED
IntersectionBoundDispatchAcceptanceTest > a Scala call into a mixed class and interface method bound declared interface-first executes(Path) PASSED
IntersectionBoundDispatchAcceptanceTest > emits every intersection-bound declaration with no warnings or runtime-backing skips(Path) PASSED
IntersectionBoundDispatchAcceptanceTest > known limitation - a Scala-side call or construction whose interface order differs from dotc's choice fails to link(Path) PASSED
```

This gate's own run (`.gate-worktrees/logs/{latest,lts}.log`): `IntersectionBoundDispatchAcceptanceTest`
5/5 `PASSED`, 0 non-`PASSED` lines, on **both** legs (`grep -c "^IntersectionBoundDispatchAcceptanceTest > " .gate-worktrees/logs/latest.log` = 5, same count in `lts.log`, every line ending `PASSED`).

**(c) The pinned open case does not block PASS, per this plan's own rule** — it is disclosed in full in
`## Structurally open` below, not hidden.

### Verdict: PASS

---

## SC2 — kotlin-stdlib sorted/maxOf/minOf from Scala

**ROADMAP criterion (verbatim):**

> kotlin-stdlib's real `.sorted()`/`maxOf`/`minOf` (F-bounded method type parameter) is callable from
> Scala and returns the correct result on a real JVM.

**(a) The table-stakes half is proven, real stdlib bytecode, real JVM** (`evidence/59-04-stdlib-comparable.txt`
PART 5, machine-readable, quoted verbatim):

```
STDLIB-VIA-KETTLE-FBOUND: [1, 2, 3]|7|apple (both legs)
STDLIB-VIA-KETTLE-EXTENSION: [1, 2, 3] (both legs)
```

A Kettle-derived `object StdlibSorting` (`sortedOf`/`largest`/`smallest`, single-bound
`<T : Comparable<T>>`) calls straight into the real, unmodified `kotlin-stdlib-2.4.0.jar` bytecode and
returns the correct results, on both Scala legs — this is the shape kotlin-stdlib's own `sorted`/`maxOf`/
`minOf` actually have (javap-confirmed single-bound `<T extends java.lang.Comparable<? super T>>`,
`evidence/59-04-stdlib-comparable.txt` PART 2), already supported by the existing `FBOUND-01` mechanism and
now proven against the real stdlib jar itself for the first time (not merely a same-shaped fixture).

**(b) Direct reach of the stdlib's OWN symbols is measured, and it fails, on both legs**
(`evidence/59-04-stdlib-comparable.txt` PART 5, quoted verbatim):

```
STDLIB-DIRECT-CALL-FACADE: value sorted is not a member of object kotlin.collections.CollectionsKt (latest) / value sorted is not a member of object kotlin.collections.CollectionsKt (3.3.8)
STDLIB-DIRECT-CALL-PART: private[collections] object CollectionsKt___CollectionsKt can only be accessed from package kotlin.collections (latest) / private[collections] object CollectionsKt___CollectionsKt can only be accessed from package kotlin.collections (3.3.8)
STDLIB-DIRECT-CALL: unreachable - Scala 3 does not expose a Java static member inherited from a superclass through the subclass's own type, and the underlying part class is itself package-private, so neither the facade nor the part is callable from ordinary Scala static-call syntax on either leg
```

The public facade (`kotlin.collections.CollectionsKt`) declares no methods of its own — everything is
inherited from a part superclass (`CollectionsKt___CollectionsKt`), and Scala 3 does not surface a Java
static method inherited from a superclass through a subclass reference; the part class itself is
package-private in the real jar. A `classOf[kotlin.collections.CollectionsKt].getName` control compiled and
ran correctly on both legs, proving the jar was genuinely resolvable and these two failures are
member-visibility rejections, not a missing-dependency artifact.

**(c) `59-RESEARCH.md`'s "pure verification gap" claim is corrected by this measurement.** `59-RESEARCH.md`
line 90 stated: *"SC2 is very likely a pure verification/acceptance-test gap, not a code gap."* This plan's
own real measurement shows that is only true for the table-stakes half (the method-level F-bound erasure
path, proven end-to-end above) — the stdlib's own top-level symbols are **structurally** unreachable from
Scala (an inheriting-facade + package-private-part visibility shape, not a missing test), which is a
different, narrower claim than "verification gap" implies. This is a scope finding, not a bug: kotlin-stdlib
is deliberately pass-through (`StdlibPassThroughTest.kt`, untouched — `git diff HEAD -- kettle-gradle-plugin`
over Phase 59's own commits is empty), so making its own symbols directly reachable would require deriving
kotlin-stdlib, reversing that design decision. That is a user-level product-scope call, not something this
plan changes (see `## Structurally open`, subsection 2).

**(d) Both legs, real JUnit console, zero failures** — this gate's own run reproduces all three
`StdlibComparableAcceptanceTest` cases green, identically to `evidence/59-04-stdlib-comparable.txt` PART 3:

```
StdlibComparableAcceptanceTest > real stdlib sorted, maxOf and minOf execute from Scala through F-bounded Kettle methods(Path) PASSED
StdlibComparableAcceptanceTest > the stdlib's own multi-file facade statics are not reachable from Scala directly(Path) PASSED
StdlibComparableAcceptanceTest > the stdlib-shaped Iterable extension sorts from Scala with dot syntax(Path) PASSED
```

3/3 `PASSED`, 0 non-`PASSED` lines, on both legs (`grep -c "^StdlibComparableAcceptanceTest > " .gate-worktrees/logs/{latest,lts}.log` = 3 each, all ending `PASSED`).

### Verdict: PARTIAL — the method-level F-bound erasure path against real stdlib bytecode is fully proven
(a Kettle-derived F-bounded wrapper calling real `sorted`/`maxOf`/`minOf` executes correctly on a real JVM,
both legs) / what is open is that kotlin-stdlib's own top-level symbols (`CollectionsKt.sorted`,
`ComparisonsKt.maxOf`/`minOf`) are not directly callable from Scala, a structural Java-interop visibility
gap disclosed in `## Structurally open`, not a Kettle bug.

---

## SC3 — JvmErasure and JvmDescriptors in sync with the javap ground truth

**ROADMAP criterion (verbatim):**

> Both `JvmErasure.kt` (`kettle-mapper`) and `JvmDescriptors.kt` (`kettle-tasty-emitter`) are updated
> together in the same change, verified in sync against Phase 57's own `javap` ground truth.

**(a) Per-shape sync, all 7 ground-truth rows, `ERASURE-SYNC-ALL-MATCH: yes`**
(`evidence/59-02-erasure-sync.txt`, quoted verbatim):

```
ERASURE-SYNC BOUNDS-METHOD-AB-PICK: kotlinc=(LA;)LA; JvmErasure=(Lbounds/A;)Lbounds/A; JvmDescriptors=(Lbounds/A;)Lbounds/A; pipeline=(Lbounds/A;)Lbounds/A; MATCH=yes
ERASURE-SYNC BOUNDS-METHOD-BA-PICK: kotlinc=(LB;)LB; JvmErasure=(Lbounds/B;)Lbounds/B; JvmDescriptors=(Lbounds/B;)Lbounds/B; pipeline=(Lbounds/B;)Lbounds/B; MATCH=yes
ERASURE-SYNC BOUNDS-METHOD-MIXED-INTERFACE-FIRST-PICK: kotlinc=(LBase;)LBase; JvmErasure=(Lbounds/Base;)Lbounds/Base; JvmDescriptors=(Lbounds/Base;)Lbounds/Base; pipeline=(Lbounds/Base;)Lbounds/Base; MATCH=yes
ERASURE-SYNC BOUNDS-METHOD-MIXED-CLASS-FIRST-PICK: kotlinc=(LBase;)LBase; JvmErasure=(Lbounds/Base;)Lbounds/Base; JvmDescriptors=(Lbounds/Base;)Lbounds/Base; pipeline=(Lbounds/Base;)Lbounds/Base; MATCH=yes
ERASURE-SYNC BOUNDS-METHOD-FBOUND-PLUS-INTERFACE-PICK: kotlinc=(Ljava/lang/Comparable;)Ljava/lang/Comparable; JvmErasure=(Ljava/lang/Comparable;)Ljava/lang/Comparable; JvmDescriptors=(Ljava/lang/Comparable;)Ljava/lang/Comparable; pipeline=refused (FBOUNDED_METHOD_TYPE_PARAMETER) MATCH=yes
ERASURE-SYNC BOUNDS-CONTROL-UNBOUNDED-PICK: kotlinc=(Ljava/lang/Object;)Ljava/lang/Object; JvmErasure=(Ljava/lang/Object;)Ljava/lang/Object; JvmDescriptors=(Ljava/lang/Object;)Ljava/lang/Object; pipeline=not applicable (table-level only, no multi-bound shape) MATCH=yes
ERASURE-SYNC BOUNDS-CONTROL-SINGLE-BOUND-PICK: kotlinc=(LA;)LA; JvmErasure=(Lbounds/A;)Lbounds/A; JvmDescriptors=(Lbounds/A;)Lbounds/A; pipeline=not applicable (table-level only, no multi-bound shape) MATCH=yes

ERASURE-SYNC-ALL-MATCH: yes
ERASURE-FALSIFIABILITY: without isInterface, MethodMixedInterfaceFirst pipeline = (Lbounds/A;)Lbounds/A; (bare-package equivalent (LA;)LA;) -- proves the class-first sort, not accident, produces (LBase;)LBase; when the flags are set
```

The `FBOUND-PLUS-INTERFACE` row's `pipeline=refused (FBOUNDED_METHOD_TYPE_PARAMETER)` is `MATCH=yes` on
purpose — the still-refused multi-bound F-bound guard blocks zero real kotlin-stdlib signatures
(`59-RESEARCH.md`, confirmed again by SC2's own measurement above), so the table-level erasure agreeing
with kotlinc while the live pipeline correctly refuses to synthesize a forwarder for that shape is the
expected, correct outcome — not a divergence.

**(b) One commit touched both erasure files, comment-only, mechanically verified.** `17d84ece` ("docs(erasure):
state the class-first bound rule in both JvmErasure and JvmDescriptors") is the single commit that changed
both `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` (+4/-3) and
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` (+10/-9) — KDoc-only
in both (`git show --stat 17d84ece`, `59-02-SUMMARY.md` "No functional source change needed. Confirmed by
re-reading both files: each already erases a bound to whatever ... `upperBound` ... supplies, and
`upperBound` is already class-first sorted"). Zero bytecode change.

**(c) `JvmErasure`'s bound-aware path has no non-empty-map production caller, by design, and is now directly
tested.** `JvmErasureTest.kt` (new, `kettle-mapper`'s first direct regression test file for `JvmErasure` at
all) pins the table-level shapes plus a real-mapper-pipeline parameterized test (4 shapes through
`KotlinToScala3Mapper`) plus a falsifiability control and a guard-unchanged refusal test —
`overloadKey`'s own bound-aware descriptor computation is exercised directly for the first time, closing a
pre-existing test-coverage gap `59-RESEARCH.md` identified, not a functional gap.

**(d) Both legs, real JUnit console, zero failures.** This gate's own run: `JvmDescriptorsTest` 47/47
`PASSED` on both legs (`grep -c "^JvmDescriptorsTest > " .gate-worktrees/logs/{latest,lts}.log` = 47 each,
zero non-`PASSED`). `JvmErasureTest` lives in `kettle-mapper`, a module without per-test console logging
configured in this repo (same disclosed pattern `58-GATE-EVIDENCE.md` already named for
`PermittedSubclassesExtractionTest`/`KettleDoctorReportTest`) — `kettle-mapper:test`'s own zero-failure
module result (part of this gate's overall `BUILD SUCCESSFUL`, both legs, see `## Gate`) is the leg-wide
proof; `59-02-erasure-sync.txt`'s own committed evidence separately states "Both legs green for
JvmErasureTest and JvmDescriptorsTest."

### Verdict: PASS

---

## SC4 — Zero golden-byte movement

**ROADMAP criterion (verbatim):**

> Zero golden-byte movement on every existing non-multi-bound generic fixture.

**(a) Zero real test-resource/golden-byte movement over the full raw range** (`git diff --stat
"$BASE"..HEAD -- '*/src/test/resources'`, `BASE` = `388a981e` per `## Frozen boundary` below):

```
(empty)
```

The companion `'*golden*'` glob is NOT empty over the raw range — but its one match,
`.planning/phases/60-bounds-intersection-type-erasure-fix.../evidence/60-02-golden-movement-scala-3.9.0.txt`,
is a Phase 60 **planning evidence document** (a `.txt` write-up, not a test-resource or ground-truth
bytecode fixture) that happens to contain the word "golden" in its own filename; excluding `.planning`
(`git diff --stat "$BASE"..HEAD -- '*golden*' ':!.planning'`) is also empty. Confirmed not a Phase 59 file
(not among the 13 commits listed in `## Frozen boundary`) and not a real golden-byte artifact either way.

**(b) Every named golden/ground-truth test class ran green with zero skips on both legs, this gate's own
console log** (`.gate-worktrees/logs/{latest,lts}.log`, `grep -c "^<Class> > " | grep -c "PASSED$"`):

```
DifferentialEquivalenceTest:                 5 tests, 0 failures, 0 skips -- latest AND lts
NestedClassifierDifferentialTest:            4 tests, 0 failures, 0 skips -- latest AND lts
JvmDescriptorsTest:                         47 tests, 0 failures, 0 skips -- latest AND lts
IntersectionBoundDispatchAcceptanceTest:      5 tests, 0 failures, 0 skips -- latest AND lts
StdlibComparableAcceptanceTest:               3 tests, 0 failures, 0 skips -- latest AND lts
FBoundAcceptanceTest:                         4 tests, 0 failures, 0 skips -- latest AND lts
IntersectionBoundShapeAcceptanceTest:         4 tests, 0 failures, 0 skips -- latest AND lts
Scala3TreePicklerTest:                       65 tests, 0 failures, 0 skips -- latest AND lts
TastyQueryReadBackTest:                       6 tests, 0 failures, 0 skips -- latest AND lts
```

`MetadataTypeMappingTest` (`kettle-metadata-frontend`), `JvmErasureTest`/`KotlinToScala3MapperTest`/
`FBoundedMethodTypeParamNarrowingTest` (`kettle-mapper`) print no per-test console lines at all — those two
modules have no per-test console logging configured in this repo (the identical process gap
`58-GATE-EVIDENCE.md` disclosed for `PermittedSubclassesExtractionTest`/`KettleDoctorReportTest`, confirmed
recurring here rather than a new finding). Their pass status rests on the leg-wide zero-failure `BUILD
SUCCESSFUL` result below, which Gradle's own `test` task guarantees covers every test in every module
unconditionally (a single test failure anywhere fails the whole build), plus each plan's own already-committed
task-level evidence (`59-01-red.txt`'s own GREEN confirmation for `MetadataTypeMappingTest`; `59-02-erasure-sync.txt`'s
own "Both legs green for JvmErasureTest").

**(c) Zero non-`PASSED` lines anywhere in either leg's console log** (`grep -c "FAILED" .gate-worktrees/logs/{latest,lts}.log` = 0, both legs).

### Verdict: PASS

---

## Consumer-path parity

`8ff33b52` ("fix(mapper): sort type-param bounds class-first, matching kotlinc erasure order") populated
`isInterface` only on the IR path, leaving the metadata (consumer) front end silently defaulting every
`KTypeRef.isInterface` to `false`. This meant the class-first bound sort `8ff33b52` itself introduced had
real data to sort on for the IR path but NOT for the metadata path, producing 4 real, measured differential
failures (`59-01-red.txt`, quoted verbatim):

```
DifferentialEquivalenceTest > per-construct attribution -- each of the five locked rung-3 constructs matches independently
  org.opentest4j.AssertionFailedError: class EnglishGreeter diverges between the IR oracle and the metadata path ==> expected superInterfaces=[kettle.core.Greeter] with isInterface=true on the Greeter ref, actual isInterface=false
NestedClassifierDifferentialTest > per-construct attribution -- Node's own nested Impl, Wrapper's nested-supertype, and both Tree leaves match independently
  org.opentest4j.AssertionFailedError: class Node diverges between the IR oracle and the metadata path
```

59-01's fix (`442bd7fc`) makes `MetadataTypeMapper.classifierRef` compute and set `isInterface` the same way
`IrModuleExtractor` does (resolved classifier's own kind, or a new `KOTLIN_BUILTIN_INTERFACES` name lookup
for never-resolved built-ins), so the class-first sort applies identically on both front ends. All 4
originally-red differential tests are green on both legs, this gate's own run (`DifferentialEquivalenceTest`
5/5, `NestedClassifierDifferentialTest` 4/4, see `## SC4` above) — independently reproducing what
`58-GATE-EVIDENCE.md` already confirmed once for this same fix.

---

## Structurally open

### Scala-side all-interface call or construction with non-lexicographic declaration order

Measured and pinned, not hidden (`evidence/59-03-intersection-dispatch-javap.txt` PART 2, quoted verbatim):

```
INTERSECTION-OPEN-CASE-METHOD: DescribeReversed.describe[Person] -> java.lang.NoSuchMethodError: 'java.lang.String kettle.sample.DescribeReversed$.describe(kettle.sample.Aged)'
INTERSECTION-OPEN-CASE-CONSTRUCTOR: new Pick[Person](...) -> java.lang.NoSuchMethodError: 'void kettle.sample.Pick.<init>(kettle.sample.Aged, kettle.sample.Aged)'
INTERSECTION-OPEN-CASE: dotc's caller computes Named & Aged's erasure lexicographically (always Aged, "Aged" < "Named"), while kotlinc's real host/forwarder erases to the first-declared interface bound (Named here) -- no Kettle-side reordering of the emitted intersection changes dotc's own commutative erasedGlb tie-break, so this divergence cannot be fixed from Kettle's emission side alone.
```

This is exactly Phase 15's original "Problem A" (`15-02-SUMMARY.md`): "Scala's `TypeErasure.erasedGlb`
(`compiler/src/dotty/tools/dotc/core/TypeErasure.scala`) is commutative with a lexicographic full-name
tie-break ... Emitted `ANDtype` operand order does NOT fix it (`erasedGlb` is commutative)." Both a method
call (`DescribeReversed.describe[Person]`) and a constructor call (`new Pick[Person](...)`) typecheck under
`-Werror` and then fail at real JVM link time with the exact `NoSuchMethodError`s quoted above, whenever the
Kotlin-declared bound order does not coincide with dotc's own lexicographic tie-break. The locked project
decision (per `59-RESEARCH.md`/Phase 15's own original finding) forbids re-deriving dotc's own `erasedGlb`
algorithm inside Kettle — that is dotc's own compiler-internal tie-break, not something Kettle's emission
side can influence by reordering the emitted intersection type, since `erasedGlb` is commutative regardless
of operand order.

One untried idea is named here as a candidate for a **future ground-truth spike**, not as a recommendation:
object/module forwarders are Kettle-owned bytes and already support a facade/host descriptor split (the
same mechanism `VarargOverloadDisambiguation` already uses to give a module-facade forwarder a different
descriptor from its Kotlin-compiled host method when needed) — a method-level facade descriptor matching
dotc's own erasure choice could in principle bridge the object-member case
(`DescribeReversed.describe[Person]`, `Describe$`-style forwarders). It could NOT help constructors
(`new Pick[Person](...)`) or ordinary instance methods on kotlinc-compiled classes, since neither has a
Kettle-owned facade to redescribe — dotc's caller-side erasure looks up the symbol directly against
kotlinc's own real, unmodified classfile in those cases, which Kettle cannot alter without literally
recompiling kotlin-stdlib/kotlinc's own output.

### Direct Scala reach of kotlin-stdlib's own top-level functions

(SC2 is PARTIAL, so this subsection applies.) `kotlin.collections.CollectionsKt`/`kotlin.comparisons.ComparisonsKt`
are public facades that declare no members of their own — every method (`sorted`, `maxOf`, `minOf`) is
inherited from a multi-file, package-private "part" class (`CollectionsKt___CollectionsKt`,
`ComparisonsKt___ComparisonsJvmKt`). Scala 3 does not expose a Java static member inherited from a
superclass through the subclass's own type, and the part class itself is package-private, so neither the
facade nor the part is callable from ordinary Scala static-call syntax — measured identically on both Scala
legs (`evidence/59-04-stdlib-comparable.txt` PART 4).

The scope decision this implies: making kotlin-stdlib's own top-level symbols directly reachable from Scala
would require Kettle to derive kotlin-stdlib's own TASTY (exposing the inherited facade members the way it
already does for ordinary Kettle-derived libraries), which **reverses** the deliberate pass-through design
`StdlibPassThroughTest.kt` protects (kotlin-stdlib/kotlin-reflect/kotlin-stdlib-jdk8 are denylisted from
`KettleDerivedJarTransform`, confirmed unchanged — `git diff "$BASE"..HEAD -- kettle-gradle-plugin` over
Phase 59's own 13 commits is empty). The alternative is to accept the stdlib's own symbols as unreachable
from Scala by design, permanently, and rely exclusively on the already-proven Kettle-derived F-bounded
wrapper path (SC2(a) above) for any Scala consumer that needs `sorted`/`maxOf`/`minOf`-shaped behavior. This
is a genuine user-level product-scope decision for a future milestone — not something this plan, or Phase
60, changes.

---

## Gate

```
./scripts/blanket-gate.sh
```

**Pre-flight:** the working tree carried two pre-existing, unrelated modifications not made by this plan —
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IntersectionBoundDispatchAcceptanceTest.kt` and
`StdlibComparableAcceptanceTest.kt` (both already-committed 59-03/59-04 test files, reformatted by an
external formatter pass outside any plan's own task list — whitespace/multi-line-call-wrapping/`$$"""`
raw-string-prefix changes only, confirmed by inspection, zero assertion-text change) — plus one untracked
file, `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstAddress.kt` (Phase 60 plan 60-01's
own new test-support file, landed in this shared working tree by a concurrently-executing Phase 60
executor). Neither belongs to this plan or this phase. Since the gate's own worktrees are cut from `HEAD`
via `git worktree add --detach`, uncommitted working-tree changes are never included in either leg's build
regardless — the clean-tree pre-flight check exists only to prevent silently-untested local edits from being
mistaken for tested ones, not because a dirty tree could otherwise leak into the ephemeral worktrees. Re-run
with `KETTLE_GATE_ALLOW_DIRTY=1`, per this plan's own instruction.

**HEAD the worktrees were cut from:** `56c249863249c9e41ab253ca8fd92c49899e04f3` (immediately after
`docs(58-07): complete closing plan summary`, the last commit before this plan started its own gate run).
Phase 60's own plans continued committing to `master` in the shared main working tree throughout this gate's
~77-minute run (`549389ec`, `e3b6f5cc`, etc.) — expected and harmless, since the gate's worktrees are frozen
copies of `HEAD` at invocation time, isolated from any further concurrent commits, per this project's own
established parallel-execution precedent (`57-GATE-EVIDENCE.md`, `58-GATE-EVIDENCE.md`).

**Both legs, real `./gradlew check --rerun-tasks --max-workers=5`, run to completion, from a cold
`--rerun-tasks` start (no cached test results reused):**

```
leg=lts     scala=3.3.8  verdict=PASS duration=01:16:48 start=2026-09-28T18:54:36Z end=2026-09-28T20:11:24Z
leg=latest  scala=3.9.0  verdict=PASS duration=01:16:30 start=2026-09-28T18:54:36Z end=2026-09-28T20:11:06Z
wall-clock-both-legs=01:16:48
OVERALL: PASS
```

`BUILD SUCCESSFUL in 1h 16m 46s` (LTS) / `1h 16m 28s` (latest), **134/134 actionable tasks executed on both
legs, zero failing tasks, zero `FAILED` lines anywhere in either leg's full console log**
(`grep -c "FAILED" .gate-worktrees/logs/{latest,lts}.log` = 0, both). This is a fully clean gate — unlike
`58-GATE-EVIDENCE.md`'s own immediately-prior run (one transient `ConsumerTransformCachingTest` failure,
classified and re-run-confirmed), this gate found nothing to classify or re-run.

**The Phase-57-disclosed, 59-01-fixed bound-ordering failure stays confirmed gone** (already independently
verified once by `58-GATE-EVIDENCE.md`): `DifferentialEquivalenceTest` 5/5, `NestedClassifierDifferentialTest`
4/4, zero failures, both legs, this gate's own run (see `## Consumer-path parity` above).

**Confirmed from each leg's own console log that these classes ran green with zero skips on BOTH legs**
(per this plan's own instruction; `grep -c "^<Class> > " .gate-worktrees/logs/<leg>.log`, every counted line
ending `PASSED`, zero `FAILED`/`SKIPPED` lines for any of them):

```
MetadataTypeMappingTest:                     no per-test console output configured (kettle-metadata-frontend) -- leg-wide zero-failure BUILD SUCCESSFUL covers it; 59-01-red.txt's own GREEN confirmation on record
DifferentialEquivalenceTest:                  5 tests, 0 failures, 0 skips -- latest AND lts
NestedClassifierDifferentialTest:             4 tests, 0 failures, 0 skips -- latest AND lts
JvmErasureTest:                               no per-test console output configured (kettle-mapper) -- leg-wide zero-failure BUILD SUCCESSFUL covers it; 59-02-erasure-sync.txt's own "Both legs green" on record
JvmDescriptorsTest:                          47 tests, 0 failures, 0 skips -- latest AND lts
IntersectionBoundDispatchAcceptanceTest:      5 tests, 0 failures, 0 skips -- latest AND lts
StdlibComparableAcceptanceTest:               3 tests, 0 failures, 0 skips -- latest AND lts
FBoundAcceptanceTest:                         4 tests, 0 failures, 0 skips -- latest AND lts
FBoundedMethodTypeParamNarrowingTest:         no per-test console output configured (kettle-mapper) -- leg-wide zero-failure BUILD SUCCESSFUL covers it
IntersectionBoundShapeAcceptanceTest:         4 tests, 0 failures, 0 skips -- latest AND lts
KotlinToScala3MapperTest:                    no per-test console output configured (kettle-mapper) -- leg-wide zero-failure BUILD SUCCESSFUL covers it
Scala3TreePicklerTest:                       65 tests, 0 failures, 0 skips -- latest AND lts
TastyQueryReadBackTest:                        6 tests, 0 failures, 0 skips -- latest AND lts
```

**Per-module JUnit XML was not captured this run.** Both legs PASSed, so `scripts/blanket-gate.sh` removed
both worktrees automatically before this plan could copy per-module XML out of them (`KETTLE_GATE_KEEP_WORKTREES`
defaults to `"0"`) — the exact same process gap `58-GATE-EVIDENCE.md` New-findings #3 already disclosed for
future closing-plan authors, recurring here rather than a new finding (this plan did not set
`KETTLE_GATE_KEEP_WORKTREES=1` before the run). In its place: each leg's own console summary
(`134/134 actionable tasks executed, BUILD SUCCESSFUL`) is authoritative zero-test-failure proof for the
**entire** leg (Gradle's `test`/`check` tasks fail the whole build on any test failure, unconditionally),
and the per-class console-log counts above independently confirm, by name, zero non-`PASSED` lines for every
required class that has per-test console logging configured.

**`git worktree list` shows only the main worktree** after this gate's own automatic cleanup of both PASSing
legs' worktrees, plus two pre-existing, unrelated worktrees this plan never created or touched
(`kettle-lts`, `.claude/worktrees/agent-a11cad7520f52a5f4` — both belong to other concurrent sessions,
matching `57-GATE-EVIDENCE.md`/`58-GATE-EVIDENCE.md`'s own identical disclosure).

### GATE-VERDICT: real, BOTH legs BUILD SUCCESSFUL, 134/134 actionable tasks each, zero failing tasks, zero
### `FAILED` lines in either console log; every SC-critical test class named above is green with zero skips
### on both legs (via console log where configured, via leg-wide zero-failure result plus committed
### task-level evidence where per-test console logging is not configured for that module).

---

## Frozen boundary

**Raw, unfiltered range is NOT phase-59-exclusive.** `BASE` (the commit before Phase 59's first execution
commit) is `388a981e3e3666567e1f54894bc0cbb82d1d53cf` (`docs(59): create phase plan`, immediately preceding
59-01's first commit chronologically). `git log --oneline "$BASE"..HEAD` contains **35 commits** (growing
further as concurrently-executing Phase 60/61 sessions kept committing throughout this plan's own gate-run
window), of which only **13** are Phase 59's own (its four plans' task/docs commits — none of them use a
uniform `(59-0N)` commit-message tag: two, `442bd7fc` and `17d84ece`, use a bare `fix(metadata):`/
`docs(erasure):` scope instead, confirmed by cross-checking each plan's own SUMMARY "Task Commits" section
rather than a commit-message grep alone). The rest are Phase 60's own full execution (context/research/
validation docs and real code: `60-01` through `60-03`, e.g. `Scala3TreePickler.kt`'s `TYPEREFsymbol` writer,
`ClassLevelFBoundNarrowingTest.kt`) and Phase 61-forward planning-doc traffic — this repo's Phase 59/60/61
plans are explicitly a strict dependency chain by `ROADMAP.md` design for golden-byte attribution, but still
executed with overlapping wall-clock windows in this shared working tree, matching this project's own
established `SCOPE-FOREIGN-COMMITS` precedent (`47-GATE-EVIDENCE.md`, `57-GATE-EVIDENCE.md`,
`58-GATE-EVIDENCE.md`). The proof below is attribution-filtered to Phase 59's own 13 commits instead, each
one's own `git diff-tree` computed individually and unioned.

**Phase 59's own 13 commits** (`97cb4f66`, `442bd7fc`, `ab1cdcd3`, `76ef80e7` — 59-01; `05fd130c`,
`17d84ece`, `e49d4a7f` — 59-02; `a6c6b430`, `919f474c`, `c36fa0fa` — 59-03; `e7673926`, `fb43eb84`,
`dacd1b66` — 59-04), unioned file list (3 production `src/main` files, 8 test/evidence/doc files):

```
$ for sha in <the 13 shas above>; do git diff-tree --no-commit-id --name-only -r "$sha"; done | sort -u
.planning/phases/59-bounds-intersection-type-erasure-fix/59-01-SUMMARY.md
.planning/phases/59-bounds-intersection-type-erasure-fix/59-02-SUMMARY.md
.planning/phases/59-bounds-intersection-type-erasure-fix/59-03-SUMMARY.md
.planning/phases/59-bounds-intersection-type-erasure-fix/59-04-SUMMARY.md
.planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-01-red.txt
.planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-02-erasure-sync.txt
.planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-03-intersection-dispatch-javap.txt
.planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-04-stdlib-comparable.txt
kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IntersectionBoundDispatchAcceptanceTest.kt
kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/StdlibComparableAcceptanceTest.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt
kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmErasureTest.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt
kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt
kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt
```

**Attribution-filtered forbidden-path check — the real answer to "did Phase 59 itself touch anything
forbidden":** for each of the 3 production `src/main` files above, every commit in `$BASE..HEAD` touching it
is one of Phase 59's own 13:

```
$ for f in JvmErasure.kt MetadataTypeMapper.kt JvmDescriptors.kt; do
    for sha in $(git log --format=%h "$BASE"..HEAD -- "$f"); do
      echo "$sha" | grep -qE "^(97cb4f66|442bd7fc|ab1cdcd3|76ef80e7|05fd130c|17d84ece|e49d4a7f|a6c6b430|919f474c|c36fa0fa|e7673926|fb43eb84|dacd1b66)" || echo "UNEXPECTED: $f <- $sha"
    done
  done
check complete   # zero UNEXPECTED lines
```

**The 3 production `src/main` files Phase 59 touched, attribution-filtered diffstat (exactly matching the
plan's own expected-changes list):**

```
$ git diff --stat "$BASE"..HEAD -- kettle-mapper/.../JvmErasure.kt kettle-metadata-frontend/.../MetadataTypeMapper.kt kettle-tasty-emitter/.../JvmDescriptors.kt
 .../main/kotlin/dev/kettle/mapper/JvmErasure.kt    |  7 ++--
 .../dev/kettle/metadata/MetadataTypeMapper.kt      | 41 ++++++++++++++++++++++
 .../dev/kettle/emitter/classfile/JvmDescriptors.kt | 19 +++++-----
 3 files changed, 54 insertions(+), 13 deletions(-)
```

Matches the plan's own expected-changes list exactly: `MetadataTypeMapper.kt` (the real fix, `isInterface`
population + `KOTLIN_BUILTIN_INTERFACES`), plus comment-only `JvmErasure.kt` and `JvmDescriptors.kt` (the
synchronized KDoc correction, `17d84ece`). Tests: `MetadataTypeMappingTest.kt`, `JvmErasureTest.kt` (new),
`JvmDescriptorsTest.kt`, `IntersectionBoundDispatchAcceptanceTest.kt` (new),
`StdlibComparableAcceptanceTest.kt` (new), plus `MetadataClassExtractionTest.kt` (a disclosed one-line
deviation fix in 59-01, updating a stale expectation the real fix exposed).

**`kettle-compiler-plugin/src/main`, `KotlinToScala3Mapper.kt`, `kettle-gradle-plugin/src/main` — zero Phase
59 touches; the one raw-range hit belongs to Phase 60, not Phase 59:**

```
$ git diff --stat "$BASE"..HEAD -- kettle-compiler-plugin/src/main kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt kettle-gradle-plugin/src/main
 .../main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt | 30 ++++++++++------------
 1 file changed, 13 insertions(+), 17 deletions(-)
$ git log --oneline "$BASE"..HEAD -- kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
f4e608ba fix(60-03): narrow class-level applied-bound refusal to shapes without a TASTY form
```

`f4e608ba` is Phase 60 plan 60-03's own commit (confirmed NOT among Phase 59's own 13 commits above) — zero
`kettle-compiler-plugin/src/main`, `KotlinToScala3Mapper.kt`, or `kettle-gradle-plugin/src/main` code was
written by any Phase 59 plan. No IR front end, mapper guard, or stdlib pass-through change.

**Zero golden/test-resource byte movement:**

```
$ git diff --stat "$BASE"..HEAD -- '*/src/test/resources'
(empty)
$ git diff --stat "$BASE"..HEAD -- '*golden*' ':!.planning'
(empty)
```

(The raw, un-excluded `'*golden*'` glob has exactly one match, a Phase 60 planning-evidence `.txt` file, not
a real fixture — see `## SC4` above.)

**Zero `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` edits by any of 59-01..59-04:**

```
$ for sha in <the 13 shas>; do git show --stat "$sha" -- .planning/REQUIREMENTS.md .planning/STATE.md .planning/ROADMAP.md; done
(empty for all 13 -- zero output)
```

Consistent with every 59-01..59-04 plan's own stated instruction that only this closing plan (59-05)
performs the bookkeeping.

---

## New findings

1. **`59-RESEARCH.md`'s "pure verification/acceptance-test gap" characterization of SC2 is corrected, not
   just confirmed** (see `## SC2` above): the table-stakes method-level F-bound path was indeed only a
   verification gap (now closed), but the stdlib's own top-level symbols are a genuinely **structural**
   Scala/Java-interop visibility limitation (inheriting facade + package-private part), not merely an
   untested claim.
2. **`scripts/blanket-gate.sh` again removed both PASSing legs' worktrees before this closing plan could
   harvest per-module JUnit XML** (`KETTLE_GATE_KEEP_WORKTREES` defaults to `"0"`) — the identical process
   gap `58-GATE-EVIDENCE.md` New-findings #3 already disclosed, recurring here (this plan did not set
   `KETTLE_GATE_KEEP_WORKTREES=1` ahead of the run either). Repeating the recommendation for the next
   closing-plan author: set it if per-module XML is wanted post-hoc.
3. **This gate found genuinely zero failures on either leg** — a cleaner result than `58-GATE-EVIDENCE.md`'s
   own immediately-prior run (one classified-transient failure there). No re-run, no classification exercise
   was needed here.
4. **Two pre-existing 59-03/59-04 test files carried uncommitted, cosmetic-only reformatting** in the shared
   working tree at gate time (`IntersectionBoundDispatchAcceptanceTest.kt`, `StdlibComparableAcceptanceTest.kt`
   — multi-line-call wrapping and `$$"""`-prefixed raw strings, zero assertion-text change, confirmed by
   inspection), plus one untracked Phase-60 test-support file (`AstAddress.kt`). None belong to this plan;
   `KETTLE_GATE_ALLOW_DIRTY=1` was used, per this plan's own instruction, since the gate's worktrees are cut
   from `HEAD` and are unaffected either way.

No other divergence from `59-RESEARCH.md`/`59-CONTEXT.md` was found by this gate.

---

## What this phase did NOT do

- No re-derivation of dotc's own `erasedGlb` algorithm — the Scala-side non-lexicographic-order
  all-interface case (`## Structurally open`) stays a real, pinned, structural divergence, not silently
  worked around.
- No kotlin-stdlib derivation — `StdlibPassThroughTest.kt`'s pass-through guarantee is untouched; the
  stdlib's own top-level symbols staying unreachable from Scala is a disclosed, honest residual, not a bug
  fixed by reversing that design.
- No relaxation of `FBOUNDED_METHOD_TYPE_PARAMETER`'s multi-bound refusal — confirmed (again) to block zero
  real kotlin-stdlib signatures (`59-02-erasure-sync.txt`'s `FBOUND-PLUS-INTERFACE` row, `MATCH=yes` with
  `pipeline=refused`).
- No class-level F-bounded type parameter work — that is Phase 60's own scope (`Scala3TreePickler`'s
  `TYPEREFsymbol`+prefix writer), confirmed not touched by any Phase 59 commit above (Phase 60's own
  `f4e608ba`/`b9dbd90f` etc. are excluded from Phase 59's 13-commit attribution).
- No `Scala3TypeMapping.BUILTINS` Comparable work — disclosed in `59-RESEARCH.md`'s own scope notes, not
  triggered by anything measured in this phase.
- No IR-front-end, mapper-guard, or `kettle-gradle-plugin` `src/main` change of any kind (confirmed by
  `## Frozen boundary` above).

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s BOUNDS-01 and BOUNDS-02 entries, quoted verbatim:

> **BOUNDS-01**: Multiple upper-bound type parameters (`where T : A, T : B` / `<T : A & B>`), all-interface
> bounds, round-trip correctly through a real JVM execution — not just typecheck — resolving the
> Kotlin↔Scala `erasedGlb` commutativity divergence plus Kettle's own `JvmErasure` erasing a bounded
> type-param to `Object` in forwarders.

> **BOUNDS-02**: F-bounded type parameters (`class Sorter<T : Comparable<T>>`, `fun <T : Comparable<T>>
> f()`) work correctly end-to-end, both class-level (a genuine dotc `[E046]` cyclic-reference error needing
> a `TYPEREFsymbol`+prefix writer this pickler doesn't have) and method-level (the same erasure residual as
> BOUNDS-01) — the method-level half is confirmed table-stakes, triggered by kotlin-stdlib's own `fun <T :
> Comparable<T>> Iterable<T>.sorted(): List<T>`.

Per this plan's own rule (`BOUNDS-01 TICKs iff SC1, SC3, SC4 are all PASS, with the open residual named in
the requirement line`): SC1 PASS, SC3 PASS, SC4 PASS.

```
SC1-VERDICT: PASS
SC2-VERDICT: PARTIAL
SC3-VERDICT: PASS
SC4-VERDICT: PASS
BOUNDS-01-CALL: TICK -- SC1 PASS, SC3 PASS, SC4 PASS (SC2 not required for BOUNDS-01; it feeds BOUNDS-02's
  method-level half instead)
BOUNDS-02-CALL: LEAVE PENDING (Phase 60) -- method-level half PARTIAL per SC2 (real stdlib bytecode proven
  end-to-end through Kettle's F-bounded path; the stdlib's OWN top-level symbols remain structurally
  unreachable from Scala, a scope decision not fixed here); class-level half untouched, Phase 60's own scope.
```

**The call: BOUNDS-01 is ticked `[x]`/Validated, with its own residual named in the requirement line (the
Scala-direct, non-lexicographic-order all-interface case stays structurally open, per `## Structurally
open`). BOUNDS-02 stays `[ ]`/Pending, carrying a one-line method-level-half status note; its class-level
half is Phase 60's own scope.**

---
*Phase: 59-bounds-intersection-type-erasure-fix*
*Gate measured: 2026-09-28*
