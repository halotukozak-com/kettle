# coroutines-showcase

The "consumer-side, one plugin line, a real library built on `suspend fun`" pitch: a single sbt project, the
same `addSbtPlugin` line as [`../consumer-showcase/`](../consumer-showcase/README.md), and a real,
already-published Kotlin library straight from Maven Central — `kotlinx-coroutines-core`, chosen because it
is the dominant real-world case of a JVM-only (non-multiplatform) library built almost entirely on
`suspend fun`.

Ktor was the first library tried for this showcase and does NOT work — not because of Kotlin Multiplatform
`expect`/`actual` (the JVM `actual` target has been supported since v2.1), but because of a cross-facade
top-level name collision on `HttpClient`. See
[`../../.planning/research/post-v2.0-candidates.md`](../../.planning/research/post-v2.0-candidates.md) for
the real measured failure.

## What it shows

- **Plain derived types, no suspend involved**: `Job`, `Dispatchers.Default`/`.IO`, `CompletableDeferred` —
  ordinary classes/singletons, ABI-identical to any other Kettle-derived Kotlin type.
- **`suspend[T,R]`**: `kettle-runtime`'s bridge from a plain Scala function into the raw CPS shape a real
  Kotlin suspend-functional-interface parameter expects — here, `FlowKt.onEach`'s `action`. No caller-side
  cast needed; the bridge's own return type already carries the matching contravariant wildcard bounds.
- **A derived suspend interface member**: `FlowCollector[T].emit` is a real suspend method on a derived
  interface, implemented directly (not SAM-converted) by a plain Scala class.
- **`Future.fromSuspend`**: the one place a plain Scala caller crosses into a real suspend call chain,
  completing a `scala.concurrent.Future` either synchronously or via a later `resumeWith`.

## Run it

```bash
cd examples/coroutines-showcase
./run.sh
```

Requires a JDK (21 recommended) and `sbt` on `PATH`. No Kotlin toolchain is invoked anywhere in this
example. `build.sbt` pins `scalaVersion := "3.9.0"` -- the single Scala 3 version `kettle-runtime` is built
against now that `kettleScalaLtsVersion`/`kettleScalaLatestVersion` are collapsed (see `gradle.properties`).
Pinning a different version here would make Ivy's conflict resolution pick `kettle-runtime`'s transitive
`scala3-library_3:3.9.0` over this project's own, while sbt still invokes the older compiler -- a real TASTy
major/minor mismatch. `run.sh` still accepts `SCALA_VERSION=<version>` for parity with
`../consumer-showcase/run.sh`, but there is currently only the one leg to run.

Expected output:

```
=== Job / Dispatchers: plain derived types, no suspend involved ===
job.isActive = true
job.isCompleted after complete() = true
Dispatchers.Default = Dispatchers.Default
Dispatchers.IO = Dispatchers.IO

=== Deferred: a value produced elsewhere, read back ===
deferred.isCompleted = true
deferred.getCompleted() = done

=== Flow.onEach + a real suspend-shaped FlowCollector, bridged from plain Scala ===
onEach observed: List(1, 2, 3)
collected:        List(1, 2, 3)

Done.
```

## Why `kettle-runtime` had to be published to make this work

Every derived suspend-function signature's return type references `dev.kettle.runtime.CoroutineSuspended`
(the `T | CoroutineSuspended` union `Scala3TreePickler.kt` picks for a suspend-derived `DEFDEF`'s return
type) — not just the convenience helpers (`suspend[T,R]`/`Future.fromSuspend`) this example happens to use.
Any external consumer calling ANY derived suspend member needs `kettle-runtime` resolvable by Maven
coordinate, so it was added to the root `build.gradle.kts`'s `publishableModules` set alongside
`kettle-model`/`kettle-mapper`/etc.

## Why `build.sbt` pulls a second, `derived-stdlib`-classified `kettle-runtime` artifact

`kettle-runtime`'s own hand-written Scala is compiled against a Kettle-derived `kotlin-stdlib` (every
Kotlin `object`, e.g. `kotlin.coroutines.EmptyCoroutineContext`, becomes a real Scala object with the usual
`MODULE$` shape) — published as an *additional* artifact under the same coordinate, classifier
`derived-stdlib` (see `kettle-runtime/build.gradle.kts`'s `deriveStdlibJar`/`artifacts{}` block). A Gradle
project dependency on `kettle-runtime` (e.g. `kettle-coroutines-runtime`) gets that extra artifact
automatically through Gradle's variant-aware resolution; a plain Maven coordinate — all an sbt build can
express — does not, so `build.sbt` requests it explicitly and scopes it to `Runtime` only (never `Compile`,
or `kotlin.Unit` et al. would resolve against the derived, object-shaped view instead of the plain,
class-shaped view this file's own Kotlin-interop code and `kotlinx-coroutines-core-jvm`'s own derivation
were built against). Skipping this dependency fails at run time with
`NoClassDefFoundError: kotlin/coroutines/EmptyCoroutineContext$`, not at compile time.
