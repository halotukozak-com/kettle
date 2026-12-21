# TASTy member existence check

`TastyMemberExistence` (kettle-testkit) answers one question without running scalac or any code: for every member a
derived jar declares in TASTy, does a class file provide the matching JVM member? A member that fails the check is
one a Scala caller compiles against and then fails on at run time with `NoSuchMethodError` or `NoSuchFieldError`.

`TastyMemberExistenceTest` runs it over the derived `kotlin-stdlib` jar and over the derived surface fixture.

The plugin derive fixtures run it too, over their own derived output (not the Arrow ones): a fixture fails when the TASTy declares a member no class file provides, whether or not its Scala consumer calls it. A known gap goes in the fixture's `known-missing-members.txt`, one `<member id>|#<issue>` per line, and the fixture fails when a listed member is provided after all, so the line is deleted with the fix.

`FeatureInteractionMatrixTest` runs the same check over both derived outputs of its generated cases (jar and plugin) on every run, and fails on any miss.

## What it checks

For each `.tasty` entry the check walks the declarations with tasty-query and, for every non-private term:

- computes the JVM owner: the class `X`, the module class `X$`, or a facade `Name$package$`;
- computes the erased descriptor with tasty-query's erasure, then encodes the name the way scalac does
  (`+` becomes `$plus`, `-` becomes `$minus`, `@targetName` is honoured);
- looks `owner.name+descriptor` up in the jar's class files, following superclasses and interfaces into the
  classpath (the real `kotlin-stdlib`, the Scala library, the JDK);
- checks a `var` setter (`name_$eq`, under the Scala name: scalac does not carry `@targetName` over to it), a constructor (`<init>`), and the static field of a Java or Scala enum constant;
- checks that every class the TASTy declares has a class file.

## Reading a miss

A miss id looks like this:

```
kotlin/ranges/IntRange.start()I
```

The id is `<JVM owner>.<JVM name><erased descriptor>`. Read it as: the TASTy of `kotlin.ranges.IntRange` declares a
member that scalac compiles to a call of `IntRange.start()I`, and no class in the derived jar or on the classpath has
it. Look at the class with `javap` to see what the JVM has instead (here `getStart()Ljava/lang/Long;`).

`class <name>` means the TASTy declares a class that has no class file.

A miss is either a real gap or a place where the erasure computed here differs from scalac. Verify the descriptor
by hand against the Scala definition before treating it as a bug in the emitter, and fix the check when it is the
erasure that is wrong.

## Skips

A construct whose erasure the check cannot compute faithfully is skipped, and the count per reason is printed by the
test (`skips=...`). A skip is a limit of the check, not a miss, so it never fails the test. Nothing is skipped
silently. The reasons in use:

- `constructor of an enum class`: Scala enum constructors take extra synthetic parameters.
- `tasty-query erasure does not terminate`: the type refers to an alias tasty-query cannot resolve; the erasure
  runs on a daemon thread with a timeout.
- `type parameter with an intersection bound`: tasty-query erases `C <: Array[?] & R` to `[Object`, scalac to
  `Object` (measured with scalac 3.9.0), so the descriptor cannot be trusted.
- `inline`: scalac expands the method at the call site, so no class file has to provide it.
- `private class`: a class declared private, such as the stand-in the derived TASTy hosts for a private implementor of
  a sealed type. A Scala caller cannot name it, so it is neither checked nor walked, and it needs no class file of
  its own (the real class keeps its Kotlin name).
- `type reference unresolvable by tasty-query`, `array or compound type over an unresolvable type reference`:
  the signature names a type that is neither on the classpath nor a class type parameter.

## Known failures

The repository holds no pin of the misses (see `test-pins.md`). Every miss is a real gap and has a GitHub issue,
one per cause. `TastyMemberExistenceTest` sorts each miss into a `MissCause` and reads
`kettle-testkit/src/test/resources/tasty-member-known-failures.txt`, whose lines are `<MissCause>|#<issue>`:

- a miss whose cause is not listed fails the test: fix it, or file an issue and add the line;
- a listed cause with no miss left fails the test: delete the line when the issue is fixed.

A miss that fits no cause is classified `OTHER`, which has no line, so it always fails. Add a `MissCause` for it
together with its issue.
