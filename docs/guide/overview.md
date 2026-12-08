# How Kettle works

How Kettle turns a Kotlin JVM library into TASTy that a Scala 3 compiler reads natively: the problem, the two ways in, and what the pipeline does.

## The problem

A Scala 3 project that depends on a Kotlin library normally sees it through plain Java interop: no case classes, no exhaustive `match` over sealed hierarchies, no extension-method dot syntax, `Companion.method()` instead of `Class.method()`, no named or default arguments. Kettle closes that gap by generating a real `.tasty` file per class, in the same typed-AST format `scalac` itself produces, so a Kotlin declaration is typechecked as if it had been written in Scala 3.

There is no public, general-purpose TASTy writer to build on. Kettle has its own pickler, written against the format constants of `dotty.tools.tasty`, and it writes TASTy 28.3-0, the version the Scala 3.3 compiler line reads.

## One pipeline

Both ways in feed the same pipeline. Only the first step differs.

1. **Read** the Kotlin declarations into a language-neutral model.
2. **Map** that model to Scala 3 declarations: case classes, `enum`, `sealed trait`, extension methods, `using` clauses.
3. **Emit** a `.tasty` file per class and patch the class files with the attributes scalac's TASTy loader looks for. Method bodies are never translated; the Scala method calls kotlinc's own bytecode.

A test harness checks that the two ways of reading produce the same model for the same source, so a fix made once in the mapper or the pickler benefits both.

## Author-side: your own Kotlin build

For a Kotlin library whose own build applies Kettle. A Kotlin compiler plugin runs inside kotlinc, after the IR is built and before any JVM lowering, and reads the declarations from the IR. It writes the `.tasty` files next to the classes kotlinc produces, together with the few class files kotlinc never emits itself, such as an `object`'s `Solo$.class`. After compilation a Gradle task patches kotlinc's class files with the `TASTY` and `Scala` attributes; without that step scalac silently ignores every `.tasty` file. The jar you publish then works for any Scala 3 consumer with no plugin on their side.

## Consumer-side: a jar you do not control

For an already-published, plain Kotlin jar whose author never ran Kettle, such as `io.arrow-kt:arrow-core`. Kettle reads the jar's `@Metadata` annotations with JetBrains' own `kotlin-metadata-jvm`, plus the raw bytecode with ASM for the JVM-level facts `@Metadata` omits (erased descriptors, mangled default-argument methods). No Kotlin compiler is involved anywhere. The sbt, Mill and Gradle plugins substitute the derived jar for the original on your classpath, so your build and your code never mention it.

For each jar the derivation:

1. copies the jar into a fresh work directory, because a dependency-manager cache entry is shared and patching it in place would corrupt every other consumer of it;
2. reads, maps and emits exactly as the author-side path does;
3. patches the copied class files, strips signature entries a patch would invalidate, and handles multi-release jars;
4. writes the result deterministically, so identical input gives a byte-identical derived jar, which is what makes the on-disk cache safe.

## Refusals, not failures

Every construct Kettle cannot represent is a located skip with a warning, never a silent drop and never a failure of the whole derivation. A diagnosable gap must not fail your own Kotlin build. [Unsupported features](unsupported-constructs.md) lists the categories.

## Where to go next

[Features](features.md) lists what works, [Usage](usage.md) shows the setup per build tool, and [Runtime](runtime.md) covers the small Scala artifacts some Kotlin features need.
