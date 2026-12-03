# Troubleshooting

What a refusal looks like, how to see what Kettle would do to a build without running it, and the rough edges
known today.

## A declaration is missing from the Scala side

Kettle refuses a construct it cannot translate by leaving that one declaration out and reporting a located
line; the rest of the module still derives. On the author-side compiler plugin the report is a compiler
`WARNING`, on the consumer-side path it lands in the `mapperUnsupported` list of the derivation result.
[`unsupported-constructs.md`](unsupported-constructs.md) shows the exact line for each category, explains how to
read the bracketed tail, and says what each refusal would take to lift. The wider status per construct is in
[`features.md`](features.md) and [`unsupported-constructs.md`](unsupported-constructs.md).

## Which dependencies Kettle would substitute

`kettleDoctor` prints, for the compile and runtime classpaths, which dependencies Kettle would substitute and
which it would skip, and why. It is read-only: it never derives anything.

| Build tool | Command | Applies to |
|---|---|---|
| Gradle | `./gradlew kettleDoctor` | projects with `com.halotukozak.kettle.consumer` applied |
| sbt | `sbt kettleDoctor` | projects with the sbt plugin |
| Mill | `mill <module>.kettleDoctor` | modules that mix in `KettleModule` |

## A fix does not seem to show up

A stale local derived-jar cache can hide a fix that has already landed. Clear `~/.kettle/consumer-cache` (or the
directory set by `kettleCacheRoot`, see [`configuration.md`](configuration.md)) and build again. This cache is used
by sbt and Mill; Gradle keeps derived jars in its own transform cache.

## Known rough edges

[`unsupported-constructs.md`](unsupported-constructs.md#known-rough-edges) lists the rough edges known today: Arrow `Raise`-DSL members,
Scala-constructed `Option` and `Either` values passed into Kotlin code that tests `is None` or `is Left`, and
for-comprehensions over a bare extension-name import.
