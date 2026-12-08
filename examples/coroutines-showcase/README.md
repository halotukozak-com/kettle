# coroutines-showcase

A Scala 3 sbt project that calls `kotlinx-coroutines-core-jvm` from Maven Central, a library built around `suspend fun`.
It uses the same one-line sbt plugin setup as [`consumer-showcase`](../consumer-showcase/README.md).

## What it shows

- Plain derived types: `Job`, `Dispatchers.Default` and `Dispatchers.IO`, `CompletableDeferred`.
- `suspend[T, R]` from `kettle-runtime`, which turns a plain Scala function into the suspend-function shape that
  `Flow.onEach` expects.
- `FlowCollector[T].emit`, a suspend method on a derived interface, implemented by a plain Scala class.
- `Future.fromSuspend`, which completes a `scala.concurrent.Future` from a suspend call.

## Layout

| Path                        | Contents                                              |
|-----------------------------|-------------------------------------------------------|
| `src/main/scala/Main.scala` | The program                                           |
| `build.sbt`, `project/`     | Dependencies, the plugin line, and `kettle-runtime`   |
| `run.sh`                    | Builds and runs the example                           |

`build.sbt` depends on `kettle-runtime` and also on its `derived-stdlib`-classified artifact, scoped to `Runtime`.
Without that artifact the run fails with `NoClassDefFoundError: kotlin/coroutines/EmptyCoroutineContext$`.

## Prerequisites

A JDK (25 recommended) and `sbt` on `PATH`. No Kotlin toolchain is needed. Keep `scalaVersion` in `build.sbt` equal to
the Scala 3 version `kettle-runtime` is built against.

## Run it

```bash
cd examples/coroutines-showcase
./run.sh
```

`run.sh` publishes Kettle's modules and `kettle-sbt-plugin` to a build-local Maven repository, then runs `sbt run`
in a forked JVM. The output looks like this:

```
=== Job / Dispatchers: plain derived types, no suspend involved ===
job.isActive = true
...
Done.
```

See [`docs/guide/runtime.md`](../../docs/guide/runtime.md) for the runtime artifacts.
