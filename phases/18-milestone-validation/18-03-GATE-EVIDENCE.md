# 18-03 Gate Evidence — Milestone's Single Both-Legs Gate (Phase 18)

**Date:** 2026-09-04

This is the milestone's ONE both-legs gate, per STATE.md's "v1.1 Phases 14-17 — fast-leg-only execution,
both-legs batched at Phase 18" policy. It discharges the fast-leg-provisional ("Validated (fast leg)") ticks
from Phases 14-17 — **DEFARG-01, DEFARG-02, DEFARG-03, GENINFER-02, VALCLASS-01, VALCLASS-02** — plus
re-confirms TYPEALIAS-01, TYPEALIAS-02, DELEG-01, INNER-01 (already both-legs-proven in their own originating
phases, 12 and 13, before the fast-leg-only policy began at Phase 14).

**Both legs run, strictly sequentially, never concurrently:** `-PscalaTestVersion=3.3.8` (Task 1, the NEW
information — this leg was never run during Phases 14-17) first, then `-PscalaTestVersion=3.8.4` (Task 2,
re-confirmation).

**No concurrent Gradle build:** confirmed `./gradlew --status` showed no `BUSY` daemon and `ps aux | grep
gradle` showed nothing but this shell's own processes before starting; confirmed the `../kettle-lts` worktree
was idle (`git worktree list` shows it detached HEAD, `ps aux | grep kettle-lts` empty) throughout. Every
Gradle/scala-cli invocation across both tasks ran strictly one at a time.

**Result: No 3.3.8-only regression found — every construct round-tripped identically to the 3.8.4 leg.**
Zero production code changed by this plan.

---

## Task 1 — 3.3.8 leg (the NEW information)

### 1. Full gate

```
./gradlew build --continue -PscalaTestVersion=3.3.8
```

`BUILD SUCCESSFUL in 8m 24s` — 49 actionable tasks: 22 executed, 27 up-to-date.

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

Identical total (1194) to the 3.8.4 fast-leg baseline (17-04-GATE-EVIDENCE.md) — no test count drift between
legs.

### 2. Mandatory regression guard, per-module `--rerun` (real re-execution, no cache), strictly sequential

```
$ ./gradlew :kettle-tasty-emitter:test --rerun -PscalaTestVersion=3.3.8
BUILD SUCCESSFUL in 1m 40s
8 actionable tasks: 1 executed, 7 up-to-date
```
51 test classes, 416 tests, 0 failures, 0 errors (covers every `dev.kettle.emitter.*GroundTruthTest` incl.
Phase 15 `IntersectionBoundGroundTruthTest`, Phase 16 `Row27GroundTruthTest`/`FBoundGroundTruthTest`, Phase 12
`TypeAliasGroundTruthTest`, Phase 13 `InnerClassGroundTruthTest`, Phase 17 `ValueClassGroundTruthTest`,
`Scala3TreePicklerTest` golden bytes, `NestedClassShapeAcceptanceTest`, `IntersectionBoundShapeAcceptanceTest`,
`NestedSealedExhaustivenessAcceptanceTest`, `AppliedGenericShapeAcceptanceTest`).

```
$ ./gradlew :kettle-testkit:test --rerun -PscalaTestVersion=3.3.8
BUILD SUCCESSFUL in 29s
6 actionable tasks: 1 executed, 5 up-to-date
```
6 test classes, 35 tests, 0 failures, 0 errors (covers `TastyQueryReadBackTest`).

```
$ ./gradlew :kettle-compiler-plugin:test --rerun -PscalaTestVersion=3.3.8
BUILD SUCCESSFUL in 9m 7s
14 actionable tasks: 1 executed, 13 up-to-date
```
71 test classes, 429 tests, 0 failures, 0 errors (covers `MirrorAcceptanceTest`, the full Arrow acceptance
suite — `ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest`, `ArrowOptionAcceptanceTest`,
`ArrowExtensionFunctionAcceptanceTest`, `ArrowModuleCompileSmokeTest` — `NestedSealedHierarchyAcceptanceTest`,
`NestedSubtypeAcceptanceTest`, `MultiFileSealedHierarchyAcceptanceTest`, `GenericSignatureAcceptanceTest`,
`GenericConstructorInferenceAcceptanceTest`, `FBoundAcceptanceTest`, `ValueClassAcceptanceTest`,
`ValueClassIrProbeTest`, `UnsignedPrimitiveAcceptanceTest`, `TypeAliasAcceptanceTest`,
`InterfaceDelegationAcceptanceTest`, `InnerClassAcceptanceTest`, `CopyPartialApplicationAcceptanceTest`,
`ConstructorDefaultAcceptanceTest`, `DefaultArgumentAcceptanceTest`, `DefaultArgumentCollisionAcceptanceTest`).

**Byte-unmoved on disk:**
```
$ git status --porcelain -- kettle-tasty-emitter/src/test kettle-testkit/src/test kettle-compiler-plugin/src/test
(empty)
```

**Regression-guard totals on the 3.3.8 leg: 128 test classes, 880 tests, 0 failures, all `--rerun` (no cache
reuse).**

### 3. Both showcases — rebuilt (not typechecked) on the 3.3.8 consumer leg via `run.sh`

This is the **FIRST TIME 18-01's new v1.1-construct assertions (22 `assert(...)` statements across all 9
in-scope v1.1 constructs) run on the 3.3.8 leg.**

#### feature-showcase (`./run.sh`)

`kotlin-lib` publish step: `Kettle: attributed .../feature-showcase/kotlin-lib/build/classes/kotlin/main —
backed=49 skipped=0 patched=36 created=0 unchanged=8`.

Verbatim `scala-consumer/Main.scala` output (Scala 3.3.8):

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
new Box(Circle(1.0)) [inferred] = com.example.features.Box@61dc03ce, Box(Circle(1.0)) [bare, inferred] = com.example.features.Box@50f8360d
Pair(Tag("k"), Circle(2.0)) [both type args inferred] -> k:2.0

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

=== v1.1 Extended Kotlin Fidelity ===
person.copy(name = "bob") = Person(name=bob, age=30), person.copy(age = 31) = Person(name=ann, age=31)
middleDefault(1, 3) = 5, middleDefault(a = 1, c = 3) = 5
new Sized(3).area() = 15
store.find(7) = row7, store.count = 3, cursor 0->9 (written from Scala), Store as Repo = row1:3
typealias BoxAlias = AliasedBox -- signature=11, Mirror=5, match=8
typealias Handler = (Int) -> String -- applyHandler(n => "n="+n, 3) = n=3
new Outer.Inner(outer, 5).describe() = L:5
raw(stretch(3.0)) = 6.0, nameOf(greetName("bob")) = hi bob
addU(2,3) = 5, wideU(2L,3L) = 5, byteU(7) = 7, shortU(9) = 9

Done.
```

Exit code 0. Zero occurrences of `AssertionError`. All 22 v1.1-construct assertions (DEFARG-01/02/03,
GENINFER-02, VALCLASS-01/02, TYPEALIAS-01/02, DELEG-01, INNER-01) pass on 3.3.8, matching the exact values
18-01 recorded for the 3.8.4 leg.

#### arrow-showcase (`./run.sh`)

`kotlin-lib` publish step: `Kettle: attributed .../arrow-showcase/kotlin-lib/build/classes/kotlin/main —
backed=58 skipped=28 patched=23 created=0 unchanged=25` (`skipped=28` is the unchanged out-of-scope FUTURE-02
`Raise`/coroutine surface, identical to every prior phase).

Verbatim `scala-consumer/Main.scala` output (Scala 3.3.8):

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

Exit code 0.

**Task 1 contingency:** not triggered. No genuine 3.3.8-only regression was found anywhere — full gate,
regression guard, and both showcases were all green on the first attempt. No production-code change was made.

---

## Task 2 — 3.8.4 leg (re-confirmation)

Confirmed Task 1 fully finished (`./gradlew --status` showed both daemons `IDLE`, `ps aux` clean) before
starting.

### 1. Full gate

```
./gradlew build --continue -PscalaTestVersion=3.8.4
```

`BUILD SUCCESSFUL in 2s` — 49 actionable tasks: 18 executed, 4 from cache, 27 up-to-date. Served largely from
Gradle's build cache (HEAD had not moved since the last green 3.8.4 run); the underlying on-disk test XML from
the `--rerun` step below is the real, current result.

### 2. Mandatory regression guard, per-module `--rerun`, strictly sequential

```
$ ./gradlew :kettle-tasty-emitter:test --rerun -PscalaTestVersion=3.8.4
BUILD SUCCESSFUL in 1m 47s
```
51 classes, 416 tests, 0 failures.

```
$ ./gradlew :kettle-testkit:test --rerun -PscalaTestVersion=3.8.4
BUILD SUCCESSFUL in 40s
```
6 classes, 35 tests, 0 failures.

```
$ ./gradlew :kettle-compiler-plugin:test --rerun -PscalaTestVersion=3.8.4
BUILD SUCCESSFUL in 8m 40s
```
71 classes, 429 tests, 0 failures.

**Byte-unmoved on disk, identical to Task 1** (no Task-1 fix was made, so this is a plain re-confirmation, not
the "fix's own files are the only expected diff" branch):
```
$ git status --porcelain -- kettle-tasty-emitter/src/test kettle-testkit/src/test kettle-compiler-plugin/src/test
(empty)
```

**Regression-guard totals on the 3.8.4 leg: 128 test classes, 880 tests, 0 failures — identical class/test
counts to the 3.3.8 leg above.**

### 3. Both showcases — rebuilt (not typechecked) on the 3.8.4 consumer leg (publish + `scala-cli --scala 3.8.4` override)

Kettle's 5 modules republished to `KettleTestRepo`:
```
$ ./gradlew :kettle-model:publishAllPublicationsToKettleTestRepoRepository :kettle-mapper:... :kettle-tasty-emitter:... :kettle-compiler-plugin:... :kettle-gradle-plugin:...
BUILD SUCCESSFUL in 3s
```

#### feature-showcase

`kotlin-lib publishIvyPublicationToIvyLocalRepository`: `BUILD SUCCESSFUL in 2s` —
`Kettle: attributed .../feature-showcase/kotlin-lib/build/classes/kotlin/main — backed=0 skipped=0 patched=0
created=0 unchanged=44` (cached — no `kotlin-lib` source changed since the last publish; the actual
attribution was already verified by Task 1's own `run.sh`, above).

Verbatim `scala-cli run scala-consumer/Main.scala --scala 3.8.4` output — identical to the 3.3.8 run above,
including all 22 v1.1-construct assertion lines, ending:
```
...
addU(2,3) = 5, wideU(2L,3L) = 5, byteU(7) = 7, shortU(9) = 9

Done.
```
Exit code 0. Zero occurrences of `AssertionError`.

#### arrow-showcase

`kotlin-lib publishIvyPublicationToIvyLocalRepository`: `BUILD SUCCESSFUL in 2s` —
`Kettle: attributed .../arrow-showcase/kotlin-lib/build/classes/kotlin/main — backed=0 skipped=0 patched=0
created=0 unchanged=48` (cached, same reasoning).

Verbatim `scala-cli run scala-consumer/Main.scala --scala 3.8.4` output — identical to the 3.3.8 run above,
ending:
```
...
  Both(both scores provided, summing, 7)

Done.
```
Exit code 0.

### 4. Arrow `@JvmInline value class` baseline — confirmed unmoved at 106

```
$ grep -A1 '@JvmInline value class' kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md
| @JvmInline value class | 106 |
```
`git status --short` on the whole repo: empty.

---

## Deviation account

**No 3.3.8-only regression found — every construct round-tripped identically to the 3.8.4 leg.** The full
gate, the complete mandatory regression guard (byte-unmoved), and both showcases (including 18-01's brand-new
v1.1-construct assertions, run on 3.3.8 for the first time ever) were all green on the very first attempt on
BOTH legs. The Task 1 contingency (narrow production fix / requirement downgrade / escalation) was never
triggered. Zero production code was changed by this plan; `git status --porcelain -- '*/src/main/*'` empty
throughout.

The one operational hiccup — the harness's own 5-minute tool-call timeout killed the client mid-run during the
first `:kettle-compiler-plugin:test --rerun -PscalaTestVersion=3.3.8` invocation (Task 1, step 2) — was not a
build failure: the Gradle daemon had already returned to `IDLE` cleanly by the time this was noticed, `git
status` was empty, and no corruption occurred. The command was simply re-run (as a longer-lived background
job) and completed green in 9m 7s. Not a regression, not a deviation requiring a production fix — a tooling
artifact of the execution environment, not of Kettle's own build.

---

## Summary

- **3.3.8 leg:** full gate `BUILD SUCCESSFUL in 8m 24s` (1194 tests, 0 failures, 6 modules); regression guard
  `--rerun` green + byte-unmoved (128 classes, 880 tests, 0 failures); both showcases rebuilt clean, including
  the FIRST-EVER 3.3.8 run of 18-01's 22 v1.1-construct assertions.
- **3.8.4 leg:** full gate `BUILD SUCCESSFUL in 2s` (cache-served, real on-disk result); regression guard
  `--rerun` green + byte-unmoved (128 classes, 880 tests, 0 failures — identical counts to 3.3.8); both
  showcases rebuilt clean.
- Arrow `@JvmInline value class` baseline confirmed unmoved at **106** on the 3.8.4 leg.
- **No 3.3.8-only regression found — every construct round-tripped identically to the 3.8.4 leg.**
- Zero production code changed by this plan.

**Both-legs gate complete. DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02 are now confirmed on BOTH matrix
legs — Plan 04 may drop every "Validated (fast leg)" qualifier.**
