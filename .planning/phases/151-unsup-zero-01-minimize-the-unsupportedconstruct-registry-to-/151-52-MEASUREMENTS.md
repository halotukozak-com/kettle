# 151-52 Measurements: nested class with a non-identifier name

Spike tools only (not the pinned compilers): scalac 3.9.0 (the pinned Scala leg), kotlinc 2.0.21 (local; the pinned kotlinc is 2.4.x), JDK 21 `javap`/`java`. Scratch sources lived in the session scratchpad; every fact below is re-asserted on the pinned compilers by the `unsup151-52-*` fixtures (CI-confirm line at the end).

Kotlin source (`p` package):

```kotlin
class Outer { class `Weird name`(val n: Int) { fun twice() = n * 2 } }
class `Top name`(val n: Int)
fun describe(w: Outer2.`Weird name`): String   // Outer2 is the same shape, in a file-level function signature
fun make(): Outer2.`Weird name`
```

## Kotlin JVM names (kotlinc, `find` over the output)

```
p/Outer$Weird name.class        <- real class, a literal space in the binary name
p/Top name.class
p/Obj name.class
```

`javap -p 'p.Outer$Weird name'`: `public final class p.Outer$Weird name { ... public final int twice(); }`.

## Rows

| # | Mechanism | Source | Exact output | Verdict |
|---|---|---|---|---|
| 0 | scalac flat name of the same source name | `object Outer { class \`Weird name\`(val n: Int) }` | classes: `p/Outer$.class`, `p/Outer$Weird$u0020name.class`, `p/Outer.class` | scalac encodes the space; the flat name is `Outer$Weird$u0020name`, never `Outer$Weird name` |
| 1 | pickled simple name is the plain text `Weird name`, consumer reads the REAL Kotlin class | `new p.Outer.\`Weird name\`(4).twice()` against the Kotlin output | compiles (scalac reads `Outer$Weird name` from the InnerClasses attribute); run: `NoClassDefFoundError: p/Outer$Weird$u0020name` (javap of the consumer: `new p/Outer$Weird$u0020name`) | red: the Scala compiler derives the flat name by encoding, even for a symbol it read from the real classfile |
| 2 | already-encoded name `Weird$u0020name` pickled as the simple name | `object Outer3 { class \`Weird$u0020name\` }` | classes: `p/Outer3$Weird$u0020name.class` (identical to row 0) | red: `$u0020` is the encoded form of a space, so the result is the same encoded flat name; a raw space can never come out of the encoder |
| 3 | type alias to the real class | `type Alias = p.Outer2.\`Weird name\`; new Alias(3)` | compiles; run: `NoClassDefFoundError: p/Outer2$Weird$u0020name` | red: an alias resolves to the same symbol, same flat name |
| 4 | Scala forwarder class that wraps the real class and is passed to the Kotlin function | `class Fwd(val d: p.Outer2.\`Weird name\`)`; `p.W2Kt.describe(new Fwd(null).d)` | run: `NoSuchMethodError: 'java.lang.String p.W2Kt.describe(p.Outer2$Weird$u0020name)'`; a Kotlin-returned value: `NoSuchMethodError: 'p.Outer2$Weird$u0020name p.W2Kt.make()'` | red: any forwarder still names the real class in Scala and so uses the encoded descriptor; the Kotlin descriptors (`Lp/Outer2$Weird name;`) in signature position are unreachable |
| 5 | `@targetName` on the class | `@targetName("Outer2$Weird name") class Foo` | `@targetName annotation not allowed on top-level class Foo` (Scala accepts it on definitions only) | invalid |
| 6 | combination with the `Outer$` companion hosting | hosting only decides the owner (`Outer$`); the last segment is encoded by the same flat-name rule | same output as rows 0, 1 and 3 | red: hosting changes nothing for the final segment |
| 7 | scope: top-level class with a space | `new p.\`Top name\`(1).getN()` | compiles; run: `NoClassDefFoundError: p/Top$u0020name` | the limit is the class name, not the nesting; a top-level class is refused independently of this lane |

No pickled-name form and no Scala-source construct produces a descriptor or a `new` instruction containing the raw space of `Outer$Weird name`. A forwarder written as hand-emitted bytecode under the encoded name would not be the real class: a function taking or returning `Outer.\`Weird name\`` (descriptor `Lp/Outer$Weird name;`) would be called with a different type, so the real class is still unreachable in signature position, and member identity (equals, Kotlin callers) is lost. That is a representation change, not a way to reach the class, and is not adopted.

## Fixtures (pinned compiler, CI)

- `unsup151-52-real-class-unreachable` and `-jar`: Scala compiles `new Outer.\`Weird name\`(4).twice()`, run fails with `NoClassDefFoundError: kettle/sample/Outer$Weird$u0020name` (rows 0, 1).
- `unsup151-52-nested-class-name-refused` and `-jar`: a function with a `Outer.\`Weird name\`` parameter is refused ("non-identifier path segment", plugin mode asserts the warning) and the rest of the file derives and runs.
- `NonIdentifierNestedClassPathTest` (mapper): the refusal text and construct for space, hyphen, digit-leading and type-argument forms, plus the plain-nested-class control.

adopted: (c)

CI-confirm: PENDING -- `unsup151-52-real-class-unreachable`, `unsup151-52-real-class-unreachable-jar`, `unsup151-52-nested-class-name-refused`, `unsup151-52-nested-class-name-refused-jar` must be green on the pinned kotlinc/scalac in CI before NESTED_TYPE_REFERENCE may be retained as a (c). They pass locally on scalac 3.9.0 with the repo's pinned Kotlin test toolchain.
