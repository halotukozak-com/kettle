# 16-04 Gate Evidence — Phase 16 Close (Fast Leg Only)

**Date:** 2026-09-03
**Leg tested:** `-PscalaTestVersion=3.8.4` ONLY.
**both-legs (3.3.8) gate: NOT RUN — deferred to Phase 18 (#1 priority)**, per STATE.md § "v1.1 Phases 14-17 —
fast-leg-only execution" (locked user decision 2026-09-03).

---

## 1. Full fast-leg gate

```
./gradlew build --continue -PscalaTestVersion=3.8.4
```

`BUILD SUCCESSFUL in 2s` (49 actionable tasks: 18 executed, 2 from cache, 29 up-to-date — this invocation was
almost entirely served from Gradle's build cache from 16-03's own final gate run; the underlying test executions
are the real, on-disk JUnit XML results counted below, not a stale/skipped result). Confirmed no other Gradle
build / stale background agent was running beforehand (`./gradlew --status` — both daemons `IDLE`; `jobs -l`
empty; working tree clean, `git stash list` empty) — the 13-03 concurrent-Gradle-build hazard was checked and
clear.

**Per-module test counts (from `build/test-results/test/*.xml`, this same gate run), 0 failures/errors across
all 6 modules:**

| Module | Tests | Failures | Errors |
|---|---|---|---|
| kettle-model | 118 | 0 | 0 |
| kettle-mapper | 158 | 0 | 0 |
| kettle-tasty-emitter | 407 | 0 | 0 |
| kettle-testkit | 35 | 0 | 0 |
| kettle-compiler-plugin | 408 | 0 | 0 |
| kettle-gradle-plugin | 15 | 0 | 0 |
| **Total** | **1141** | **0** | **0** |

---

## 2. Mandatory regression-guard re-run, `--rerun -PscalaTestVersion=3.8.4`, batched by module

All commands run strictly sequentially (no concurrent Gradle invocations), each batch immediately after the
previous one completed.

### kettle-tasty-emitter (`:kettle-tasty-emitter:test --rerun`, 20 classes, 165 tests, `BUILD SUCCESSFUL in 51s`)

| Test class | Tests | Result |
|---|---|---|
| `Scala3TreePicklerTest` | 65 | green |
| `ArrowShapeGroundTruthTest` | 4 | green |
| `AuxConstructorGroundTruthTest` | 6 | green |
| `CaseClassGroundTruthTest` | 8 | green |
| `ContextParameterGroundTruthTest` | 5 | green |
| `EnumGroundTruthTest` | 7 | green |
| `ExtensionGroundTruthTest` | 9 | green |
| `FBoundGroundTruthTest` | 2 | green |
| `InnerClassGroundTruthTest` | 4 | green |
| `IntersectionBoundGroundTruthTest` | 8 | green |
| `MutablePropertyGroundTruthTest` | 2 | green |
| `Row27GroundTruthTest` | 3 | green |
| `Scala3ShapeGroundTruthTest` | 9 | green |
| `SealedGroundTruthTest` | 6 | green |
| `TastyGroundTruthTest` | 4 | green |
| `TypeAliasGroundTruthTest` | 3 | green |
| `IntersectionBoundShapeAcceptanceTest` | 4 | green |
| `NestedSealedExhaustivenessAcceptanceTest` | 8 | green |
| `NestedClassShapeAcceptanceTest` | 4 | green |
| `AppliedGenericShapeAcceptanceTest` | 4 | green |

(Every `*GroundTruthTest` in the module is included, per the plan's "every `*GroundTruthTest`" instruction —
`ArrowShapeGroundTruthTest`, `AuxConstructorGroundTruthTest`, `CaseClassGroundTruthTest`,
`ContextParameterGroundTruthTest`, `EnumGroundTruthTest`, `ExtensionGroundTruthTest`, `FBoundGroundTruthTest`,
`InnerClassGroundTruthTest`, `IntersectionBoundGroundTruthTest`, `MutablePropertyGroundTruthTest`,
`Row27GroundTruthTest`, `Scala3ShapeGroundTruthTest`, `SealedGroundTruthTest`, `TastyGroundTruthTest`,
`TypeAliasGroundTruthTest` — 15 total, plus the 5 named acceptance/pickler classes. Note:
`NestedSealedExhaustivenessAcceptanceTest`, `NestedClassShapeAcceptanceTest`, and
`AppliedGenericShapeAcceptanceTest` actually live in `kettle-tasty-emitter`, not `kettle-compiler-plugin` as the
plan's own module grouping assumed — run in their real module, confirmed by `find`.)

### kettle-testkit (`:kettle-testkit:test --rerun`, 1 class, 6 tests, `BUILD SUCCESSFUL in 12s`)

| Test class | Tests | Result |
|---|---|---|
| `TastyQueryReadBackTest` | 6 | green |

### kettle-compiler-plugin (`:kettle-compiler-plugin:test --rerun`, 12 classes, 69 tests, `BUILD SUCCESSFUL in 1m 55s`)

| Test class | Tests | Result |
|---|---|---|
| `MirrorAcceptanceTest` | 9 | green |
| `NestedSealedHierarchyAcceptanceTest` | 6 | green |
| `NestedSubtypeAcceptanceTest` | 5 | green |
| `MultiFileSealedHierarchyAcceptanceTest` | 5 | green |
| `GenericSignatureAcceptanceTest` | 6 | green |
| `ArrowOptionAcceptanceTest` | 6 | green |
| `ArrowEitherAcceptanceTest` | 7 | green |
| `ArrowIorAcceptanceTest` | 6 | green |
| `ArrowExtensionFunctionAcceptanceTest` | 6 | green |
| `ArrowModuleCompileSmokeTest` | 5 | green |
| `GenericConstructorInferenceAcceptanceTest` | 4 | green |
| `FBoundAcceptanceTest` | 4 | green |

**Regression-guard totals: 33 test classes, 240 tests, 0 failures, 0 errors, all `--rerun` (no cache reuse).**

---

## 3. 0 golden-movement / byte-unmoved evidence

```
$ git status --porcelain kettle-tasty-emitter/src/test
(empty)

$ git diff --stat -- kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Row27GroundTruthTest.kt \
    kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/IntersectionBoundGroundTruthTest.kt
(empty)

$ git status --porcelain | grep -i ARROW-COVERAGE-BASELINE
(empty)

$ git stash list
(empty)

$ git status --porcelain -- '*/src/main/*' | wc -l
0
```

The only already-committed test-tree change from this phase is 16-02's ADDED `GOLDEN_GENERIC_CTOR_ASTS`
(committed in 16-02, not touched by this plan). No `GOLDEN_*` constant, no `*GroundTruthTest`, and
`ARROW-COVERAGE-BASELINE.md` moved during this gate run. Zero production code changed by this plan.

---

## 4. Both showcases, 3.8.4 consumer leg only (rebuilt, not typechecked)

Both showcases' own publish steps run first (`:kettle-model:...:publishAllPublicationsToKettleTestRepoRepository`
× 5 modules, then each showcase's own `kotlin-lib` `publishIvyPublicationToIvyLocalRepository`), then
`scala-cli run <path>/Main.scala --scala 3.8.4` — overriding each `Main.scala`'s own pinned
`//> using scala 3.3.8` directive via the explicit CLI flag. Neither `Main.scala` nor any other showcase source
was edited.

### feature-showcase

`kettle-model/.../publishAllPublicationsToKettleTestRepoRepository` × 5 modules: `BUILD SUCCESSFUL in 1s`.
`kotlin-lib publishIvyPublicationToIvyLocalRepository`: `BUILD SUCCESSFUL in 15s` —
`Kettle: attributed .../kotlin-lib/build/classes/kotlin/main — backed=34 skipped=0 patched=27 created=0
unchanged=6` (zero runtime-backing gaps).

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

(`Box`/generic-constructor inference is not yet in this showcase's own source — extending the showcase with
GENINFER-02 is VALID-01's job, Phase 18; this run only proves the showcase still builds and executes clean on
the 3.8.4 leg, unaffected by Phase 16's pickler change.)

### arrow-showcase

`kotlin-lib publishIvyPublicationToIvyLocalRepository`: `BUILD SUCCESSFUL in 19s` — printed the same set of
`runtimeBacking.skipped` warnings for the `Raise`/coroutine-shaped surface (`Effect`, `ErrorHandlers`, `Fold`,
`Mappers`, `RaiseAccumulate`, `RaiseCancellationException`) that this showcase has always printed (out-of-scope
FUTURE-02 surface, unrelated to Phase 16, unchanged by this plan).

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

- Full `./gradlew build --continue -PscalaTestVersion=3.8.4`: **BUILD SUCCESSFUL**, all 6 modules, 1141 tests,
  0 failures.
- Full mandatory regression guard, `--rerun`: **33 test classes, 240 tests, 0 failures**, byte-unmoved on disk.
- 0 golden-byte / ground-truth movement (only 16-02's already-committed `GOLDEN_GENERIC_CTOR_ASTS` addition
  exists in the tree; nothing rewritten by any `--rerun`).
- Both showcases rebuilt (not typechecked) clean on the 3.8.4 consumer leg, real verbatim output above.
- **both-legs (3.3.8) gate: NOT RUN — deferred to Phase 18 (#1 priority)**.
- Zero production code changed by this plan (`git status --porcelain -- '*/src/main/*'` empty); `git stash
  list` empty throughout.
