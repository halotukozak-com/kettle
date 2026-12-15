# TASTy member existence check

`TastyMemberExistence` (kettle-testkit) answers one question without running scalac or any code: for every member a
derived jar declares in TASTy, does a class file provide the matching JVM member? A member that fails the check is
one a Scala caller compiles against and then fails on at run time with `NoSuchMethodError` or `NoSuchFieldError`.

`TastyMemberExistenceTest` runs it over the derived `kotlin-stdlib` jar and over the derived surface fixture.

## What it checks

For each `.tasty` entry the check walks the declarations with tasty-query and, for every non-private term:

- computes the JVM owner: the class `X`, the module class `X$`, or a facade `Name$package$`;
- computes the erased descriptor with tasty-query's erasure, then encodes the name the way scalac does
  (`+` becomes `$plus`, `-` becomes `$minus`, `@targetName` is honoured);
- looks `owner.name+descriptor` up in the jar's class files, following superclasses and interfaces into the
  classpath (the real `kotlin-stdlib`, the Scala library, the JDK);
- checks a `var` setter (`name_$eq`), a constructor (`<init>`), and the static field of a Java or Scala enum constant;
- checks that every class the TASTy declares has a class file.

## Reading a miss

A pinned line looks like this:

```
miss kotlin/ranges/IntRange.start()I
```

The id is `<JVM owner>.<JVM name><erased descriptor>`. Read it as: the TASTy of `kotlin.ranges.IntRange` declares a
member that scalac compiles to a call of `IntRange.start()I`, and no class in the derived jar or on the classpath has
it. Look at the class with `javap` to see what the JVM has instead (here `getStart()Ljava/lang/Long;`).

`miss class <name>` means the TASTy declares a class that has no class file.

A miss is either a real gap or a place where the erasure computed here differs from scalac. Verify the descriptor
by hand against the Scala definition before treating it as a bug in the emitter, and fix the check when it is the
erasure that is wrong.

## Skips

A construct whose erasure the check cannot compute faithfully is skipped, and the count per reason is pinned as
`skipped <reason>: <n>`. Nothing is skipped silently. The reasons in use:

- `constructor of an enum class`: Scala enum constructors take extra synthetic parameters.
- `tasty-query erasure does not terminate`: the type refers to an alias tasty-query cannot resolve; the erasure
  runs on a daemon thread with a timeout.
- `type parameter with an intersection bound`: tasty-query erases `C <: Array[?] & R` to `[Object`, scalac to
  `Object` (measured with scalac 3.9.0), so the descriptor cannot be trusted.
- `type reference unresolvable by tasty-query`, `array or compound type over an unresolvable type reference`:
  the signature names a type that is neither on the classpath nor a class type parameter.

## Updating the pins

The pins live in `kettle-testkit/src/test/resources/tasty-member-misses/`. The test fails on a new line and on a
vanished line, so a fix shrinks the file and a regression is visible. To accept the current state:

```
./gradlew --no-daemon :kettle-testkit:test --tests '*TastyMemberExistenceTest*' -Pkettle.updateTastyMemberMisses=true
```

Review the diff of the pin file before committing it. A new `miss` line is a regression until shown otherwise.
This inventory is the one kind of pin the repository keeps next to `known-skips.txt`; it is not a place to park a
known bug (see `test-pins.md`): fix the gap and delete its line.
