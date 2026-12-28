# Compatibility

## Kotlin

The `kotlinc` that built the jar you derive from, or the one the author-side plugin runs in. One patch release of each line is tested; other patches are expected to behave the same.

| Kotlin | Jar derivation | Compiler plugin |
|---|---|---|
| `1.9.25` | tested | tested, not published |
| `2.0.21` | tested | tested |
| `2.1.21` | tested | tested |
| `2.2.21` | tested | tested |
| `2.3.21` | tested | tested |
| `2.4.21` | tested | tested |
| `2.5.0` | tested | tested |

## Scala 3

Kettle writes TASTy 28.3, which Scala 3.3 and newer read.

| Scala | Role | kotlin-stdlib `sorted` and `maxOf` |
|---|---|---|
| `3.3.9` | oldest supported, LTS | no |
| `3.9.0` | current LTS | no |
| `3.10.1` | newest release | yes |

A Java static inherited from a superclass, which multi-file facades and these two functions rely on, needs a compiler fix that only 3.10.1 has ([scala/scala3#27176](https://github.com/scala/scala3/issues/27176)). The backport to the 3.9 LTS was declined and none is open for 3.3. Separately, Scala 3.3 (older than 3.5.2) erases a type parameter with several bounds differently from kotlinc; see [Class type parameter with several interface bounds](guide/unsupported-constructs.md#class-type-parameter-with-several-interface-bounds-on-scala-33).

## Real-world validation

Kettle is tested against real `arrow-core`: its source compiled with the plugin, and the published jar consumed through Gradle and sbt. Two companion artifacts, `arrow-core-high-arity` and `arrow-core-result4k`, add top-level functions to a package that `arrow-core` also fills, and Scala 3 cannot merge those across jars; see [the limit](guide/unsupported-constructs.md#limits-that-follow-from-a-jvm-or-scala-rule).
