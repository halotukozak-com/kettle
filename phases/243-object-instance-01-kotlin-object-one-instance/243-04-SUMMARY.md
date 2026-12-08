# Phase 243 Plan 04: Untested shapes Summary

Seven shapes were run end to end in both delivery modes. Five work as they are, one needed a fix (private constructors), one is a documented limit (enum companions).

## Per shape

1. Member sharing a name with a nested data class or object (`objectshape-member-named-like-nested`, `-jar`): works as far as the nested type goes (`new Registry.Name(3)`, type tests, Kotlin signatures). The member wins the term name, so `Registry.Name(3)` selects the function and a `case Registry.Name(v)` pattern is not reachable. Documented limit. (Kotlin itself rejects a property named like a nested object, so only a function was tested.)
2. Default package (`objectshape-default-package`, `-jar`): an object, a hosting object and a named companion of an abstract class, used from a default-package Scala consumer. Works.
3. Private constructors. Found: a Scala `new X` and `class Y extends X` compiled against a class whose Kotlin primary constructor is private, and would fail at run time. Fixed: `Scala3ClassDef.hasPrivateConstructor` (plain classes) and the pickler marks the primary constructor `private`, also for object and companion classes. A private primary constructor no longer gets default-argument overloads. Fixtures: `objectshape-private-constructor` (private primary plus public secondary with a default, with and without a companion, next to an object), `-private-constructor-new-rejected`, `-extend-object-rejected`, all with `-jar`. Mapper test added.
4. Nested type aliases in an object (`objectshape-nested-typealias`, `-jar`): the object still derives and members that mention the aliases are callable with the aliased types; the alias itself is not nameable from Scala. Documented limit.
5. Scala library on a derived jar, consumed again (`objectshape-scala-library-on-derived`, `-jar`): no existing harness covered a Scala library stage in the plugin-derive fixtures (the consumer fixtures chain derive stages, not Scala compiles). Added a small `scalaLibrary` key to the plugin-derive fixture runner (a subfolder of `.scala` sources compiled first, then on the consumer compile and invoke classpath). The library uses `Solo.type` in signatures, an interface implementor, sealed matches, hosted classes and a named companion. Works.
6. The two plan 03b gaps: a companion extending its own class (`objectshape-companion-extends-class`, `-jar`) works with the instance shape; a private primary plus public secondary constructor works end to end after the fix in shape 3.
7. Enum companions: not fixed. Giving the companion's interfaces to the enum module is small, but the companion's functions then compile and fail at run time with `NoSuchMethodError` (the enum module has no forwarders for them, and `Color.Companion` is not exposed). A real fix needs forwarders onto the enum's companion class, which is a separate piece of work. I reverted the interface-only attempt and committed no fixture; documented as a limit.

## Not tested

- Value-class constructor parameters in the creator applies, other Scala legs, Kotlin lines, build-tool plugins, Arrow and community builds.
- The two rows of the "not supported yet" table about passing an object into Kotlin and overriding with an object parameter now describe fixed behaviour; I did not edit them.
- A property named like a nested object (Kotlin rejects it); an object in the default package hosting nested classes was covered only for a class-valued `make` member.

## Results (Scala 3.9.0, `--no-daemon`)

Last full run after the final source change: plugin-derive and other compiler-plugin tests 1424 (1 skipped, 0 failed), kettle-testkit 601 (includes the consumer fixture factory), model 280, mapper 738, emitter 1067; ktlintCheck and detektMain/detektTest for model, mapper, emitter and compiler-plugin green.

The first full run of the whole compiler-plugin and testkit modules (earlier plans ran fixtures and unit tests only) found twelve tests that still pinned the old module shape (`Foo$` classes, the Arrow `ExitCase$Completed$` text, the http4k `Query$` facade, the derived surface smoke finding objects through a module class). They were updated to the single-instance shape, and the surface smoke now recognises an object by its holder class.
