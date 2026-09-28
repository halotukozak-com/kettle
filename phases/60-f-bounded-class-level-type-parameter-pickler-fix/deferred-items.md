# Deferred Items -- Phase 60 (F-Bounded Class-Level Type-Parameter Pickler Fix)

## `kotlin.Enum` is never mapped to `java.lang.Enum` -- no real class can satisfy an `Enum<T>` class-level bound from Scala

**Found during:** plan 60-03's Task 3, the real http4k `EnumParam<T : Enum<T>>` consumer probe.

**Issue:** the class-level bound guard narrowing (this plan's Task 1) and the TYPEREFsymbol writer (plan
60-02) are both measured CORRECT for this shape -- `EnumParam.T` is no longer refused, no `Cyclic
reference`, no `MatchError: 162`. The consumer compile still fails: `java.util.concurrent.TimeUnit` (a real
Java enum) and `org.http4k.core.Method` (a Kettle-derived Kotlin enum) BOTH fail identically with `Type
argument ... does not conform to upper bound kotlin.Enum[...]`. Root cause: Kotlin's `Enum<T>` is a
compiler-only alias with no real runtime class -- `kotlin/Enum.class` does not exist anywhere on the
resolved classpath, including `kotlin-stdlib-2.4.0.jar` (confirmed: `javap` reports "class not found";
`unzip -l` over every jar in `~/.gradle/caches` finds no `kotlin/Enum.class` at all). Kotlin's own compiler
performs an implicit `java.lang.Enum` <-> `kotlin.Enum` bridge with zero runtime representation, the same
family of built-in name mapping `kotlin.Comparable`/`kotlin.CharSequence` already get -- but `kotlin.Enum`
is missing from Kettle's `BUILTINS` table, so the pickler faithfully emits the un-mapped, unsatisfiable name.

**Why not fixed here:** the class-level bound guard/writer this plan owns are unaffected and correct --
`Sorter<T : Comparable<T>>` and `Builder<T : Builder<T>>` (this phase's own target shapes) both execute
successfully on a real JVM, proving the guard narrowing and the TYPEREFsymbol writer are sound. This is a
separate, pre-existing `BUILTINS` name-mapping gap in `KotlinToScala3Mapper.kt`/`Scala3TypeMapping`, invisible
until now only because `EnumParam.T` was unconditionally refused before this plan's guard narrowing. Fixing
`BUILTINS` is out of this plan's own `files_modified` scope and unrelated to the guard/writer work.

**Suggested follow-up (not actioned):** add `kotlin.Enum` -> `java.lang.Enum` to the `BUILTINS` mapping table,
mirroring the existing `kotlin.Comparable`/`kotlin.CharSequence` entries. No requirement ID; route to a
future v2 representability pass. Full detail: `evidence/60-03-http4k-class-fbound-scala-3.9.0.txt` and
`evidence/60-03-http4k-class-fbound-scala-3.3.8.txt` (identical finding on both legs).
