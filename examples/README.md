# Kettle examples

Real, independently-buildable example projects that consume a Kettle-built Kotlin library from Scala 3 —
not string-embedded test fixtures. Each one is genuinely built and run end-to-end (real `kotlinc`, the real
Kettle compiler plugin, a real `scalac`, real JVM execution) as part of maintaining it; none of it is
typecheck-only or illustrative pseudocode.

## feature-showcase

[`feature-showcase/`](feature-showcase/README.md) is Kettle's complete feature map — its own README opens
with a top-level table of every tracked Kotlin construct, its Scala 3 mapping, and whether Kettle handles it
(and where it doesn't). Two-module (`kotlin-lib` + `scala-consumer`) shape, the author-side compiler-plugin
path.

## coroutines-showcase

[`coroutines-showcase/`](coroutines-showcase/README.md) is `consumer-showcase`'s shape (single sbt project,
one `addSbtPlugin` line) applied to a real, already-published library built almost entirely on `suspend
fun` — `kotlinx-coroutines-core`. Demonstrates `Job`/`Dispatchers`/`Deferred` (plain derived types) and
`Flow.onEach` bridged from plain Scala via `kettle-runtime`'s `suspend[T,R]`/`Future.fromSuspend`. Ktor was
tried first and does not work (Kotlin Multiplatform `expect`/`actual`, a separate boundary) — see the
example's own README.

## consumer-showcase

[`consumer-showcase/`](consumer-showcase/README.md) is the "consumer-side, one plugin line, real libraries"
pitch with no producer-side step at all: a single sbt project, one `addSbtPlugin` line, and a real,
already-published Kotlin library straight from Maven Central (Arrow) — no `kotlin-lib` module, no vendored
source, nothing built with `kotlinc`. The original plan was four real libraries (Arrow, kotlinx-datetime,
http4k, OkHttp) wired into one small real service (an in-memory event-scheduling REST API); trying that
surfaced **five separate, real Kettle engine gaps**, all disclosed in the example's own README rather than
hidden — arguably the more valuable half of this example. Arrow's `Either`/`Option`/`Ior` drive real
validation/reporting logic in a REST API built on plain JDK server/client APIs. Ktor was never wired in here:
`kotlinx-coroutines`/`suspend fun` themselves are fully supported (see
[`coroutines-showcase/`](coroutines-showcase/README.md) below), but a real Ktor jar still fails to derive
cleanly — not because of Kotlin Multiplatform `expect`/`actual` (the JVM `actual` target is supported), but
because of a real top-level-name collision between its `expect`/`actual` facades.
