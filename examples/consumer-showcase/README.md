# consumer-showcase

A Scala 3 sbt project that uses published Kotlin libraries from Maven Central without building, vendoring or
modifying them. The only Kettle-specific line is `addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % ...)` in
`project/plugins.sbt`. It replaces the Kotlin jars on the compile and runtime classpaths with jars that carry TASTy.
Unlike [`feature-showcase`](../feature-showcase/README.md), there is no Kotlin module here and `kotlinc` is never run.

## What it shows

`Main.scala` is a small event service. It serves HTTP with http4k and its routing DSL, models events with
kotlinx-datetime, returns results as Arrow `Either`, and builds an OkHttp request body.

## Libraries

These match the dependencies in `build.sbt`.

| Library          | Coordinate                                        |
|------------------|---------------------------------------------------|
| Arrow            | `io.arrow-kt:arrow-core-jvm:2.2.3`                |
| Kotlin stdlib    | `org.jetbrains.kotlin:kotlin-stdlib:2.4.0`        |
| http4k           | `org.http4k:http4k-core:6.58.0.0`                 |
| kotlinx-datetime | `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0`|
| OkHttp           | `com.squareup.okhttp3:okhttp-jvm:5.5.0`           |
| Okio (unmanaged) | `com.squareup.okio:okio-jvm:3.18.1`               |

`kotlin-stdlib` is passed through unchanged. `okio-jvm` is excluded from OkHttp's managed resolution and added back as an
unmanaged jar, so the sbt plugin does not rewrite it.

## Layout

| Path                              | Contents                                  |
|-----------------------------------|-------------------------------------------|
| `src/main/scala/Main.scala`       | The service and the output it prints      |
| `src/main/scala/Describe.scala`   | `Describe` type class used by `Main`      |
| `build.sbt`, `project/`           | Dependencies and the plugin line          |
| `run.sh`                          | Builds and runs the example               |
| `verify.sh`                       | Runs `run.sh` and checks the output       |

## Prerequisites

A JDK (25 recommended) and `sbt` on `PATH`. No Kotlin toolchain is needed.

## Run it

```bash
cd examples/consumer-showcase
./run.sh
```

`run.sh` publishes Kettle's modules and `kettle-sbt-plugin` to a build-local Maven repository, then runs `sbt run`
in a forked JVM. Set `SCALA_VERSION=<version>` to run against another Scala 3 version, or `SBT_VERSION=2.0.4` to run
under sbt 2.

`./verify.sh` runs `run.sh` and fails if any of a fixed list of expected output fragments is missing.

The output ends with a `Done --` line.

Some Kotlin constructs cannot be derived, for example `reified` type parameters. This example avoids them; see
[Reified type parameter](../../docs/guide/unsupported-constructs.md#reified-type-parameter).
