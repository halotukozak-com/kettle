# Kettle examples

Independently buildable projects that use Kettle from Scala 3.

| Example | Shows | Path |
|---|---|---|
| [`feature-showcase`](feature-showcase/README.md) | One demo per supported Kotlin construct, a Kotlin library and a Scala consumer | author-side compiler plugin |
| [`consumer-showcase`](consumer-showcase/README.md) | Real published libraries (Arrow, http4k, kotlinx-datetime, OkHttp) in one small service | sbt, consumer-side |
| [`coroutines-showcase`](coroutines-showcase/README.md) | `suspend` functions and `Flow` through `kettle-runtime` | sbt, consumer-side |

Each directory has a `run.sh` that publishes Kettle to a local repository and then builds and runs the example. You need a JDK and the tools the example's README names. Which workflows run them is in the repository's CI configuration.
