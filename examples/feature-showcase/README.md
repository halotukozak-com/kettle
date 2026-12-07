# feature-showcase

A Kotlin library built with the Kettle compiler plugin, consumed from a Scala 3 program. It shows the author-side
path: Kotlin source goes in, a jar with TASTy comes out, and Scala code calls it with ordinary Scala syntax.
[`consumer-showcase`](../consumer-showcase/README.md) covers the other path, with published third-party libraries.

## What it shows

Each Kotlin file covers a group of constructs, and `scala-consumer/Main.scala` calls all of them and prints the results:

- classes, interfaces, objects, companion factories, top-level functions and extension functions
- data classes, enum classes, sealed hierarchies with `when` and `match`
- `in`/`out` variance, nullable types, `internal` visibility, inner classes, type aliases
- default and named arguments, operator overloading, delegated properties, interface delegation
- `@JvmInline value classes` and unsigned primitives
- context parameters, function types, callable references, `fun interface`

The supported and unsupported lists are in [`docs/guide/features.md`](../../docs/guide/features.md) and
[`docs/guide/unsupported-constructs.md`](../../docs/guide/unsupported-constructs.md).

## Layout

| Path                                                        | Contents                                             |
|-------------------------------------------------------------|------------------------------------------------------|
| `kotlin-lib/src/main/kotlin/com/example/features/*.kt`      | `Basics`, `Variance`, `Shapes`, `Defaults`, `Operators`, `Nullables`, `Delegated`, `Factory`, `Internal`, `ContextParams`, `Functional`, `ValueClasses`, `TypeAliases`, `InterfaceDelegation`, `InnerClasses` |
| `scala-consumer/Main.scala`                                 | Scala 3 program that calls the library               |
| `run.sh`                                                    | Builds and runs the example                          |

## Prerequisites

A JDK (25 recommended) and [scala-cli](https://scala-cli.virtuslab.org/install) on `PATH`. `kotlin-lib` has its own
Gradle wrapper.

## Run it

```bash
cd examples/feature-showcase
./run.sh
```

`run.sh` publishes Kettle's modules to a build-local Maven repository, builds `kotlin-lib` with the Kettle plugin and
publishes it to `~/.ivy2/local`, then runs `scala-cli run scala-consumer/Main.scala`.

The output starts like this:

```
=== Core Shapes ===
p1 = Point(3, 4), as case class toString: Point(x=3, y=4)
p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)
...
Done.
```

After a Kettle change, clear the library build before running again:

```bash
rm -rf kotlin-lib/build kotlin-lib/.gradle kotlin-lib/.kotlin
```

The `showcase` job in the repository's CI workflow builds `kotlin-lib` and runs `Main.scala`.
