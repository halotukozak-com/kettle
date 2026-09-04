# 17-04 Gate Evidence — Phase 17 Close (Fast Leg Only)

**Date:** 2026-09-04
**Leg tested:** `-PscalaTestVersion=3.8.4` ONLY.
**both-legs (3.3.8) gate: NOT RUN — deferred to Phase 18**, per STATE.md § "v1.1 Phases 14-17 —
fast-leg-only execution" (locked user decision 2026-09-03). VALCLASS-01/02 are ticked
`"Validated (fast leg)"` — provisional pending the Phase-18 3.3.8 confirmation.

**Ship-or-refuse fork outcome: FULL SHIP.** Both VALCLASS-01 and VALCLASS-02 round-trip rung-3 on the fast
leg (17-02 / 17-03). No branch re-litigated here — the verdict lines `valclass-01 route: ship` /
`valclass-02 route: rides-01` were re-read from `17-VALUE-CLASS-VERDICT.md`, not re-measured.

**No concurrent Gradle build:** checked `./gradlew --status` (daemon `IDLE`) and `ps aux` before every
invocation; the `kettle-lts` worktree was idle; `git stash list` empty throughout; every Gradle / scala-cli
invocation ran strictly one at a time (13-03 / 08-05 / 08-10 concurrent-build hazard respected).

---

## 1. Full fast-leg gate

```
./gradlew build --continue -PscalaTestVersion=3.8.4
```

`BUILD SUCCESSFUL in 11s` — 49 actionable tasks: 19 executed, 2 from cache, 28 up-to-date. This invocation was
served almost entirely from Gradle's build cache from 17-03's own final gate run (`:kettle-tasty-emitter:test
FROM-CACHE`, `:kettle-compiler-plugin:test FROM-CACHE`); the underlying test executions are the real on-disk
JUnit XML results counted below (and independently re-executed with `--rerun` in §2). Zero production code
changed since 17-03, so a cached green is the correct expected result.

**Per-module test counts (`build/test-results/test/*.xml`), 0 failures / 0 errors across all 6 modules:**

| Module | Tests | Failures | Errors |
|---|---|---|---|
| kettle-model | 122 | 0 | 0 |
| kettle-mapper | 177 | 0 | 0 |
| kettle-tasty-emitter | 416 | 0 | 0 |
| kettle-testkit | 35 | 0 | 0 |
| kettle-compiler-plugin | 429 | 0 | 0 |
| kettle-gradle-plugin | 15 | 0 | 0 |
| **Total** | **1194** | **0** | **0** |

---

## 2. Every Phase-17 test class + the mandatory regression guard, `--rerun` (real re-execution, no cache)

All commands ran strictly sequentially, one module at a time.

### kettle-tasty-emitter — `:kettle-tasty-emitter:test --rerun`, `BUILD SUCCESSFUL in 44s`, 18 classes, 153 tests, 0 failures

| Test class | Tests | Result |
|---|---|---|
| `Scala3TreePicklerTest` | 65 | green |
| `ValueClassGroundTruthTest` (17-01) | 4 | green |
| `Row27GroundTruthTest` (Phase 11/16) | 3 | green |
| `IntersectionBoundGroundTruthTest` (Phase 15) | 8 | green |
| `FBoundGroundTruthTest` (Phase 16) | 2 | green |
| `ArrowShapeGroundTruthTest` | 4 | green |
| `AuxConstructorGroundTruthTest` | 6 | green |
| `CaseClassGroundTruthTest` | 8 | green |
| `ContextParameterGroundTruthTest` | 5 | green |
| `EnumGroundTruthTest` | 7 | green |
| `ExtensionGroundTruthTest` | 9 | green |
| `InnerClassGroundTruthTest` | 4 | green |
| `MutablePropertyGroundTruthTest` | 2 | green |
| `Scala3ShapeGroundTruthTest` | 9 | green |
| `SealedGroundTruthTest` | 6 | green |
| `TastyGroundTruthTest` | 4 | green |
| `TypeAliasGroundTruthTest` | 3 | green |
| `NestedClassShapeAcceptanceTest` | 4 | green |

(Every `dev.kettle.emitter.*GroundTruthTest` is included by the wildcard — 15 total, incl. Phase 15's
`IntersectionBoundGroundTruthTest` and Phase 16's `Row27GroundTruthTest` / `FBoundGroundTruthTest`.)

### kettle-testkit — `:kettle-testkit:test --tests 'dev.kettle.testkit.TastyQueryReadBackTest' --rerun`, `BUILD SUCCESSFUL in 10s`

| Test class | Tests | Result |
|---|---|---|
| `TastyQueryReadBackTest` | 6 | green |

### kettle-compiler-plugin — `:kettle-compiler-plugin:test --rerun`, `BUILD SUCCESSFUL in 1m 43s`, 7 classes, 50 tests, 0 failures

| Test class | Tests | Result |
|---|---|---|
| `ValueClassIrProbeTest` (17-01) | 10 | green |
| `ValueClassAcceptanceTest` (17-02/17-03) | 10 | green |
| `UnsignedPrimitiveAcceptanceTest` (17-03) | 4 | green |
| `MirrorAcceptanceTest` | 9 | green |
| `ArrowEitherAcceptanceTest` | 7 | green |
| `ArrowIorAcceptanceTest` | 6 | green |
| `GenericConstructorInferenceAcceptanceTest` (Phase 16 GENINFER-02) | 4 | green |

**Regression-guard + Phase-17 re-run totals: 26 test classes, 209 tests, 0 failures, all `--rerun` (no cache
reuse).**

Note: the plan's Task-1 step-3 command lists `dev.kettle.emitter.MirrorAcceptanceTest` — the class actually
lives in `kettle-compiler-plugin` (`dev.kettle.plugin.MirrorAcceptanceTest`) and was re-run there, exactly as
16-04's own gate evidence recorded for the same class.

---

## 3. Byte-unmoved / golden-byte evidence (whole phase, 17-01 → 17-04)

```
$ git diff --stat -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
(empty)

$ git diff --stat -- kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
(empty)

$ git diff --stat -- 'kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/*GroundTruthTest.kt'
(empty)

$ git diff --stat -- kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md
(empty)

$ git status --porcelain | wc -l
0

$ git stash list
(empty)

$ git log --oneline -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt | head -1
bd67202 fix(16-02): preserve unconditional IDENTtpt wrap for non-type-param ctor params
```

- **`Scala3TreePickler.kt` is byte-identical across the ENTIRE phase** — last touched by 16-02
  (`bd67202` / `2ef0397`, the GENINFER-02 primary-constructor change). No 17-* commit touches it.
- **Phase 16's generic-constructor inference is unmoved** — `GenericConstructorInferenceAcceptanceTest` (4)
  green on `--rerun`; `Row27GroundTruthTest` (3) green + byte-unmoved; the pickler's `primaryConstructor` /
  `selfAwareConstructorLevelTypeParam` / `selfAwareCtorParamTpt` code is byte-identical.
- **Phase 15's `ANDtype` intersection-bound emission is unmoved** — `IntersectionBoundGroundTruthTest` (8)
  green + byte-unmoved; the pickler's shared `andType` writer is byte-identical.
- `IntersectionBoundGroundTruthTest.kt` history: only `feb99de test(15-01)` — no Phase-17 commit.
  `Row27GroundTruthTest.kt` history: only `148f414 test(11-02)` — no Phase-17 commit.

---

## 4. Arrow `@JvmInline value class` baseline — confirmed unmoved at 106

```
$ git diff --stat -- kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md
(empty)

$ grep -n '@JvmInline value class' kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md
15:| @JvmInline value class | 106 |
```

The row is **106**, not 111. 17-03-SUMMARY established this: Phase 16 (16-03) re-categorized 5 `NonEmptyList`
`compareTo`-shaped refusals from `@JvmInline value class` → `f-bounded method type parameter`. The plan's
original `must_haves` / `key_links` text said "111" (pre-Phase-16 stale). `ValueClassAcceptanceTest > the Arrow
JvmInline value-class refusal count in the baseline stays unmoved` pins `"106"` (`assertEquals`), green on
`--rerun`; `ArrowEitherAcceptanceTest` (7) + `ArrowIorAcceptanceTest` (6) green + byte-unedited.

---

## 5. ROADMAP success criterion 4 — `runtimeBacking.skipped.isEmpty()` for every SHIPPED fixture; a located diagnostic for every STILL-REFUSED sub-case

### Shipped fixtures — `runtimeBacking.skipped` asserted empty (verbatim assertion lines)

`ValueClassAcceptanceTest` (`METERS_FIXTURE`, `stretch`/`raw` — `Meters` over `Double`):
```
assertTrue(out.kettleWarnings.isEmpty(), "no declaration in METERS_FIXTURE should be refused; got:\n${out.kettleWarnings}")
assertTrue(
    out.attribution.runtimeBacking.skipped.isEmpty(),
    "the value-class forwarder must resolve kotlinc's real mangled method, not skip; got:\n${out.attribution.runtimeBacking.skipped}",
)
```
`ValueClassAcceptanceTest` (`NAME_FIXTURE`, `greet`/`label` — `Name` over `String`):
```
assertTrue(out.kettleWarnings.isEmpty(), "no declaration in NAME_FIXTURE should be refused; got:\n${out.kettleWarnings}")
assertTrue(out.attribution.runtimeBacking.skipped.isEmpty(), "got skips:\n${out.attribution.runtimeBacking.skipped}")
```
`UnsignedPrimitiveAcceptanceTest` (`addU`/`wideU`/`byteU`/`shortU` — `UInt`/`ULong`/`UByte`/`UShort`):
```
out.kettleWarnings.isEmpty(),
    "no unsigned-primitive declaration should be refused (valclass-02 rides valclass-01); got:\n${out.kettleWarnings}",
...
out.attribution.runtimeBacking.skipped.isEmpty(),
    "...got:\n${out.attribution.runtimeBacking.skipped}",
```

Executed round-trip values (fast leg, 3.8.4, `-Werror` consumer):

| Fixture | Consumer call | Value |
|---|---|---|
| `raw(stretch(3.0))` | `Meters` over `Double`, consumer writes `Double` | `6.0` |
| `label(greet("bob"))` | `Name` over `String` | `"hi bob"` |
| `addU(2, 3)` | `UInt` → `Int` | `5` (raw round-trip) |
| `wideU(2L, 3L)` | `ULong` → `Long` | `5` (raw round-trip) |
| `byteU(7)` | `UByte` → `Byte` | `7` (raw round-trip) |
| `shortU(9)` | `UShort` → `Short` | `9` (raw round-trip) |

The showcase publish steps additionally reported `backed=34 skipped=0` (feature-showcase) — zero
runtime-backing gaps.

### Still-refused sub-cases — each with a green located-diagnostic assertion

| Sub-case | Test (by name) | Diagnostic |
|---|---|---|
| value class at a generic position (`List<Meters>`) | `ValueClassAcceptanceTest > a value class at a generic position stays refused with a located FUTURE-05 diagnostic and is absent from TASTY` | located `FUTURE-05` naming `inList` |
| value class at an `Any` position (`asAny`) | `ValueClassIrProbeTest > a non-primitive-underlying value class and an Any-position value class stay refused` | located `FUTURE-05` |
| nullable value class (`Meters?`) | `ValueClassAcceptanceTest > a nullable value class stays refused with a located diagnostic and is absent from TASTY` | located `FUTURE-05` naming `boxNullable` |
| non-primitive underlying (`List<String>`, the `NonEmptyList` shape) | `ValueClassAcceptanceTest > a non-primitive-underlying value class (List underlying, the NonEmptyList shape) stays refused` | located `FUTURE-05` naming `namesFirst` |
| interface-implementing value class (`Ordinal : Comparable<Ordinal>`) | `ValueClassAcceptanceTest > an interface-implementing value class stays refused - iface-impl guard targeted` | located `FUTURE-05` naming `bumpOrdinal` |
| `kotlin.Result<T>` | `ValueClassAcceptanceTest > kotlin Result stays refused with an explicit named kotlin_Result diagnostic and is absent from TASTY` | located `FUTURE-05`, text contains `kotlin.Result` |

Mapper-level coverage of the same guards: `Scala3TypeMappingTest` (nullable / nullable-unsigned /
non-primitive-underlying / nested-value-class-underlying / interface-impl / `kotlin.Result` × 2).

---

## 6. Both showcases — rebuilt (not typechecked) on the 3.8.4 consumer leg

Both showcases' own publish steps ran first (Kettle's 5 modules →
`publishAllPublicationsToKettleTestRepoRepository`, then each showcase's `kotlin-lib`
`publishIvyPublicationToIvyLocalRepository`), then `scala-cli run scala-consumer/Main.scala --scala 3.8.4`
(overriding each `Main.scala`'s own `//> using scala 3.3.8`). Neither showcase source was edited.

### feature-showcase

`kotlin-lib publishIvyPublicationToIvyLocalRepository`: `BUILD SUCCESSFUL in 25s` —
`Kettle: attributed .../feature-showcase/kotlin-lib/build/classes/kotlin/main — backed=34 skipped=0
patched=27 created=0 unchanged=6`.

Verbatim `scala-cli run scala-consumer/Main.scala --scala 3.8.4` output:

```
=== Core Shapes ===
p1 = Point(3, 4), as case class toString: Point(x=3, y=4)
p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)
  Hello, Ada!
  Good day, Dr. Ada.
  Good day, Mx. Ada.
describePoint(p1) = Point(3, 4)
defaultOrigin = Point(x=0, y=0)
p1.manhattanDistanceTo(defaultOrigin) = 7
Registry.describe(a circle) = registry: circle, Registry.count() = 1
counter.value = 10 [written from Scala], counter.increment() = 11, counter.value = 11
  circle -> circle, area = 12.566370614359172
  rectangle -> rectangle, area = 12.0
  triangle -> triangle, area = 15.0
Direction.values.length = 4
  NORTH -> opposite = SOUTH
  SOUTH -> opposite = NORTH
  EAST -> opposite = WEST
  WEST -> opposite = EAST
boxedShape.value = Circle(radius=1.0)
sink.count() = 1

=== Extended Fidelity ===
greet("Bob", "hi") = hi, Bob
greet("Bob") [defaulted greeting] = hello, Bob
describePoint(p = p1) [named] = Point(3, 4)
r.area() = 12, r.resize(newWidth = 10).area() = 50
(v1 + v2).show() = 11,22
(-v1).show() = -1,-2
grid(3) = 35
adder(7) = 107
greetNullable(null) = hello nobody
greetNullable("Cleo") = hello Cleo
findEven(4) = 4, findEven(5) = null
lazyHolder.value [by lazy] = computed-once
tracked.current [custom delegate] = 42
mutableTracked.current [custom read-write delegate, written from Scala] = 7
Coord(7, 8).show() = (7, 8)
widget.publicMethod() = widget:gadget:internal-detail
applyTransformer(5, x => x * x) = 25
applyTwice(3, x => x + 1) = 5
build(b => { b.append("hello "); b.append("world") }) = hello world
applyRef(6) [built from ::square] = 36

=== JVM Interop Pain Points row 7: context parameters ===
greetWithLog("Grace") = hello Grace, logger.seen = greeting Grace

Done.
```

(`Box`/generic-constructor inference and the value-class constructs are not yet in this showcase's own source
— extending the showcase is VALID-01's job, Phase 18. This run proves the showcase still builds and executes
clean on 3.8.4, unaffected by Phase 17.)

### arrow-showcase

`kotlin-lib publishIvyPublicationToIvyLocalRepository`: `BUILD SUCCESSFUL in 17s` —
`Kettle: attributed .../arrow-showcase/kotlin-lib/build/classes/kotlin/main — backed=58 skipped=28 patched=23
created=0 unchanged=25` (the `skipped=28` is the unchanged out-of-scope FUTURE-02 `Raise`/coroutine surface,
identical to every prior phase).

Verbatim `scala-cli run scala-consumer/Main.scala --scala 3.8.4` output:

```
=== Kettle's own features ===
p1 = Point(3, 4), as case class toString: Point(x=3, y=4)
p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)
p1.manhattanDistanceTo(p2) = 7
describePoint(p1) = Point(3, 4)
defaultOrigin = Point(x=0, y=0)
  circle(r=2.0) -> circle, area = 12.566370614359172
  rectangle(3.0x4.0) -> rectangle, area = 12.0
  triangle(base=5.0, height=6.0) -> triangle, area = 15.0
boxedShape.value = Circle(radius=1.0)
sink.count() = 1
Registry.describe(p1's shape) = registry: circle(r=1.0)
applyTwice(3, x => x + 1) = 5
mapAll([1,2,3], x => x * 2) = [2, 4, 6]

=== Kotlin enum -> Scala 3 enum ===
Direction.values.length = 4
Direction.valueOf("NORTH") = NORTH, ordinal = 0
  NORTH (N) -> opposite(d) = SOUTH
  SOUTH (S) -> opposite(d) = NORTH
  EAST (E) -> opposite(d) = WEST
  WEST (W) -> opposite(d) = EAST

=== scala.deriving.Mirror -- typeclass derivation over Kettle-emitted types ===
Point is a Mirror.Product, element labels = (x,y)
Shape is a Mirror.Sum, case labels = (Triangle,Rectangle,Circle)
p1's elements via Mirror.fromProduct: (3,4)

=== Real vendored Arrow, with native Scala 3 fidelity ===
  parsePositive(42) = Right(42)
  parsePositive(-7) = Left(negative: -7)
  Either.Right(99).swap() = Either.Left(99)
  lookupGreeting(kettle) = Some(Hello from Kettle!)
  lookupGreeting(nope) = None
  Left(no scores provided)
  Right(5)
  Both(both scores provided, summing, 7)

Done.
```

---

## Summary

- Full `./gradlew build --continue -PscalaTestVersion=3.8.4`: **BUILD SUCCESSFUL**, all 6 modules, 1194
  tests, 0 failures.
- Every Phase-17 test class + the full mandatory regression guard re-run `--rerun`: **26 classes, 209 tests,
  0 failures**, byte-unmoved on disk.
- `Scala3TreePickler.kt` byte-identical across the WHOLE phase (17-01 → 17-04); Phase 15 `ANDtype` and
  Phase 16 generic-constructor inference both re-confirmed unmoved.
- Arrow `@JvmInline value class` baseline confirmed unmoved at **106**.
- ROADMAP criterion 4 proven: `runtimeBacking.skipped.isEmpty()` for every shipped fixture; a located
  `FUTURE-05` diagnostic for every still-refused sub-case.
- Both showcases rebuilt (not typechecked) clean on the 3.8.4 consumer leg, real verbatim output above.
- **both-legs (3.3.8) gate: NOT RUN — deferred to Phase 18.**
- Zero production code changed by this plan (`git status --porcelain` empty throughout); `git stash list`
  empty.
