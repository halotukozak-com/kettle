# Kettle examples

Real, independently-buildable example projects that consume a Kettle-built Kotlin library from Scala 3 —
not string-embedded test fixtures. Each one is genuinely built and run end-to-end (real `kotlinc`, the real
Kettle compiler plugin, a real `scalac`, real JVM execution) as part of maintaining it; none of it is
typecheck-only or illustrative pseudocode.

## arrow-showcase

`arrow-showcase/` is a two-module example:

- **`kotlin-lib/`** — a standalone Gradle project (its own Gradle wrapper, its own `settings.gradle.kts`)
  that applies the real `dev.kettle` plugin and builds a jar containing both this module's own showcase
  types (a data class, an extension function, a sealed hierarchy, generics with declaration-site variance,
  an object singleton) AND a vendored, unmodified subset of real Arrow 2.2.3 source
  (`ATTRIBUTION.md`/`../../kettle-compiler-plugin/src/test/resources/arrow/ARROW-PIN.md` for provenance) —
  so the showcase's own code can use real `Either`/`Option`/`Ior` in its own function signatures, not just
  Arrow-in-isolation.
- **`scala-consumer/Main.scala`** — a plain Scala 3 source file (no `sbt`/build config of its own) that
  depends on the jar `kotlin-lib` produces and calls into it with ordinary Scala 3 syntax: case-class
  pattern matching with binding, exhaustive `match` with no `case _ =>` fallback, dot-syntax extension
  calls, and a real generic-variance assignment.

### Run it

```bash
cd examples/arrow-showcase
./run.sh
```

`run.sh` does exactly three things, each a real build/compile/execute step:

1. `./gradlew ... publishAllPublicationsToKettleTestRepoRepository` at the repo root — publishes Kettle's
   own modules to a build-local Maven repo (`build/kettle-test-repo`), the same mechanism
   `kettle-gradle-plugin`'s own tests use.
2. `kotlin-lib/gradlew assemble` — builds the jar with the real Kettle plugin. `kotlin-lib` carries its own
   copy of the Gradle wrapper, so this step needs nothing beyond a JDK (21 recommended).
3. `scala-cli run scala-consumer/Main.scala --jar <the jar> --dep org.jetbrains.kotlin:kotlin-stdlib:2.4.0
   --scala 3.3.8` — compiles and runs the consumer with a real `scalac`, resolving the Scala 3 toolchain and
   `kotlin-stdlib` itself. Needs [scala-cli](https://scala-cli.virtuslab.org/install) on `PATH`.

Expected output:

```
=== Kettle's own features ===
p1 = Point(3, 4), as case class toString: Point(x=3, y=4)
p1.manhattanDistanceTo(p2) = 7
describePoint(p1) = Point(3, 4)
defaultOrigin = Point(x=0, y=0)
  circle(r=2.0) -> circle, area = 12.566370614359172
  rectangle(3.0x4.0) -> rectangle, area = 12.0
  triangle(base=5.0, height=6.0) -> triangle, area = 15.0
boxedShape.value = Circle(radius=1.0)
sink.count() = 1
Registry.describe(p1's shape) = registry: circle(r=1.0)

=== Real vendored Arrow, with native Scala 3 fidelity ===
  parsePositive(42) = Right(42)
  parsePositive(-7) = Left(negative: -7)
  lookupGreeting(kettle) = Some(Hello from Kettle!)
  Left(no scores provided)
  Right(5)
  Both(both scores provided, summing, 7)

Done.
```

### What this proves, and what it found

Getting this example to genuinely run — not just typecheck — surfaced **five real runtime gaps** that no
existing test in this repository had caught, because each one needs a shape none of the existing acceptance
tests happened to exercise (a custom companion method on a data class; a top-level property actually read,
not just typechecked; a plain class's own property; a real Gradle build targeting JVM 17+; a value a Kotlin
function returns rather than one a Scala literal constructs). All five are tracked in
[`.planning/REQUIREMENTS.md`](../.planning/REQUIREMENTS.md) as **FIDELITY-09 through FIDELITY-13** — three
(09/10/11) were fixed the same day, real-pipeline-proven right here; two (12/13) remain open. In short, today:

- ✅ Case-class construction, pattern-matching-with-binding, `equals`/`toString`/`copy`, sealed-hierarchy
  exhaustiveness (including nested case classes), extension-method dot-syntax, top-level functions AND
  properties, a data class's own companion methods beyond `apply`/`unapply`, a plain (non-data) class's own
  constructor property accessor, declaration-site variance (as a real widening assignment), object
  singletons called from Scala, and a real Gradle-built jar resolved by `scalac` with no Java-interop
  fallback — all genuinely work, proven by this example actually running (`p2 = Point.origin()`,
  `defaultOrigin`, and `boxedShape.value` in the output above are exactly the three that once crashed).
- ⚠️ Sealed hierarchies under a JVM 17+ bytecode target (FIDELITY-12 — this example works around it by
  pinning `kotlin-lib`'s own `jvmTarget` to 11) and a Kotlin `object` singleton value produced by real Kotlin
  code rather than constructed as a Scala literal (FIDELITY-13, worked around by never calling
  `lookupGreeting("nope")` from Scala) still crash at runtime with `ClassCastException`/`MatchError` despite
  typechecking cleanly — see each requirement's entry in `REQUIREMENTS.md` for the exact mechanism and where
  it's worked around here.

None of these are hidden: `kotlin-lib`'s own source comments point at the exact gap wherever the showcase
works around one, and `scala-consumer/Main.scala` does the same at each call site it still avoids.

### Rebuilding after a Kettle change

If you're iterating on Kettle itself, re-run `run.sh` from a clean state to make sure the whole chain still
holds:

```bash
rm -rf kotlin-lib/build kotlin-lib/.gradle kotlin-lib/.kotlin
./run.sh
```
