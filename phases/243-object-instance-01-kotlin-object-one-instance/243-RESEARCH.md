# Spike B: a Kotlin object as its real class plus a stable value

Branch `spike/object-as-val` (local only), worktree
`/Users/bartlomiejkozak/IdeaProjects/kettle/.claude/worktrees/object-as-val`.

## Verdict

B works as a real engine prototype, for leaf objects and (second round, see "Objects with nested
declarations") for objects that host declarations: one instance, #381, #369 and #380 fixed, both delivery
modes. `@JvmStatic` members with defaults or overloads still regress. The sections below "Shape" to "Final
full run" describe the first round; gap 1 there is closed.

## Shape

For `object X` (class `p.X`):

- TASTy `abstract class X extends <parents>` with the object's members as class members. `abstract` stops
  `new X`.
- A `CASE`-flagged stable `val X: X`. Top level: in a synthetic holder `p.X$object$package`. Nested: in the
  enclosing class's companion.
- `X.type` pickles as before (singleton of the term `X`) and now erases to `X`, not `X$`.
- Sealed `@Child` keeps naming the term. The `CASE` flag makes dotc treat it like an enum value, so
  exhaustiveness works.
- Runtime: no `X$`. The existing module-facade forwarders are added onto Kotlin's own `X.class` (ASM
  augment). The holder getter is `getstatic X.INSTANCE`.

What scalac itself says (hand-written Scala, 3.9.0):

- A source `class Loud` plus a top-level `val Loud` in one compilation is rejected ("the two must be defined
  together"). From separately compiled TASTy it resolves fine, which is the case Kettle is in.
- `r: Loud.type` erases to `pick(p.Loud)`.
- A plain val does not cover its class in a sealed match; the `CASE` flag (not expressible in source) does.
- A class nested in the object's class body gets an outer-instance constructor parameter, so nested
  declarations cannot simply move into the class.

## Matrix

All rows ran through fixtures `object-as-val-matrix` (author-side plugin) and `object-as-val-matrix-jar`
(derived-jar mode), on Scala 3.3.9, 3.9.0 and 3.10.1. "main" is the same consumer run on unchanged main
sources (plugin mode, 3.9.0).

| # | Row | B | main | Notes |
|---|-----|---|------|-------|
| 1 | `x === X` for a top-level object from Scala | PASS | FAIL | |
| 2 | nested object in sealed class, Kotlin `when`/`is` | PASS | FAIL (NoWhenBranchMatchedException) | |
| 3 | generic sealed Option/None shape | PASS | not comparable | The main run used an equality branch, not `is`. Real Arrow 2.2.3 `None` also passes (derived-jar, 3 Scala versions): `fold`, `eq`, Scala `match` |
| 4 | object as Any / as implemented interface | PASS | FAIL | |
| 5 | object extending a class with ctor args | PASS | FAIL (VerifyError: `Derived$` not assignable to `Base`) | The main failure is a separate existing bug worth filing |
| 6 | data object toString / equals / hashCode | PASS | FAIL (`Datum$@..`) | |
| 7 | #380 Scala override taking and returning the object, called from Kotlin | PASS | FAIL (AbstractMethodError) | Scala source unchanged (`Loud.type`) |
| 8 | Kotlin implementor called from Scala and Kotlin | PASS | PASS | |
| 9 | members from Scala | PASS except `@JvmField var` write | same | fun, default arg, vararg, val, var, const val, `@JvmStatic` (plain), `X.type` parameter, `case X =>`, exhaustive match under -Werror, missing case still reported (`-nonexhaustive`, `-nonexhaustive-top`). `@JvmField var` write throws NoSuchMethodError on main too. `@JvmStatic` with defaults/overloads FAILS (see gaps) |
| 10 | companion (default and named) as interface | PASS for `Owner.Companion` / `Factory.Fac`; FAIL for bare `Owner` / `Factory` | `.Companion` did not type-check as the interface; bare gives a second instance | B only added the interfaces to the existing companion handle. Bare `Owner` is still the Scala module |
| 11 | javaClass.name, simpleName, toString, `x::class == X::class`, objectInstance, sealedSubclasses, serialization | PASS | `x::class` FAIL, rest PASS | Java serialization returns a new instance both from Kotlin and Scala: kotlinc generated no `readResolve` in this setup, and main behaves the same, so behaviour is unchanged |

`kotlin-reflect` was on the run classpath for objectInstance and sealedSubclasses.

## Test runs

- Plugin-derive fixtures, full folder: see "Final full run" below.
- Consumer fixtures (testkit, 3.9.0): 126 tests, 2 failed: the then-empty placeholder of the new Arrow
  fixture (now filled and passing) and `koin-core-static-only-component` (real regression).
- `:kettle-mapper:test` 26 of 730 failed, `:kettle-model:test` 2 failed, `:kettle-tasty-emitter:test` 4 of
  1061 failed. Those inspected or named are shape pins (they expect a `Scala3ObjectDef`, one unit per object,
  or `X$` erasure). I did not open each of the 26 mapper failures.
- NOT TESTED: other compiler-plugin acceptance tests, other testkit tests, the sbt, Mill and Gradle plugins,
  Kotlin version lines other than the default, community builds, docs site.

## What changes for Scala users

Compiles as today: `X`, `X.member`, `X.type`, `case X =>`, `import p.X`.

Changes:

- `X` is now also a type name (`val a: X`), alongside `X.type`.
- `X` is not a Scala module: anything needing a module symbol or `X$`/`MODULE$` breaks (Java or reflection
  code naming `p.X$`, `getClass.getName == "p.X$"`, one existing fixture pins this). I did not test
  `export X.*`, `import X.*`, `ValueOf`, `Mirror` or macros that check the `Module` flag.
- `Owner.Companion` now type-checks where an implemented interface is expected.
- Binary incompatible with Scala code compiled against the old derived jar (`X$` disappears). Libraries and
  consumers must be rebuilt together.
- The exhaustivity warning prints the same case names (`Empty`, `Low`).

## Gaps and unsolved

1. Objects with nested classes, objects, enums or typealias hosting (common namespace pattern) are not
   converted. They keep two instances, as today. Worse, because the erasure change is global in the prototype,
   a Kotlin signature that mentions such an object now throws NoSuchMethodError
   (fixture `object-as-val-hosting-fallback`). That is a prototype bug: the type ref needs to know which
   shape its target has.
   Candidate solution, only hand-verified: emit the nested class as a top-level class named `Registry$Entry`
   with `type Entry` (and a value member) on class `Registry`. `new Registry.Entry(1)` compiled to
   `new p/Registry$Entry`. It needs every reference to the nested name rewritten.
2. `@JvmStatic`: Kotlin's class has only a static method, and an instance method with the same signature
   cannot be added. The prototype renames plain ones with `@targetName` (`name$static`), which passes the
   `jvmstatic-*` fixtures. Synthesized overloads (defaults, `@JvmOverloads`) are not handled:
   `koin-core-static-only-component` fails with IncompatibleClassChangeError. Alternative to try: the TASTy
   `STATIC` flag so dotc emits `invokestatic` (NOT TESTED).
3. Forwarders now live on the real Kotlin class, so they are visible to Java and reflection
   (`declaredMethods`), and a forwarder name can collide with a real or inherited final method.
4. Bare companion name (`Owner`) is still a second instance. B does not solve this: the Scala companion has to
   stay for `apply` and nested classes. Options: drop the interfaces from the Scala companion so passing the
   bare name no longer compiles, or keep the `equals` trick and document it.
5. Hidden (private) sealed objects keep the module shape. Fine, nobody can name them.
6. `abstract` as the way to block `new X` lets Scala write `class Y extends X`, which would fail at run time
   (NOT TESTED). Needs a private constructor plus FINAL in the pickler.
7. Suspend, reified, value-class members on objects: covered only by whatever the existing fixtures exercise
   (they passed in the full run); no dedicated rows.

## Diff and cleanup

Main sources: 12 files, +161 / -12, of which `SingletonObjects.kt` is 96 new lines. The model gained
`Scala3ClassDef.singleton`, `Scala3ObjectDef.isKotlinObject` and `Scala3ValDef.isSingletonCase`. The runtime
sidecar format did not change (a `ModuleFacade` whose module equals its root means "augment").

Could be deleted once every object is converted (not before gap 1):

- `ObjectTypeOverloadRuntimeBacking.kt` (203 lines), its spec, codec entries, builders and tests.
- `Scala3TypeRef.withObjectsAsHostClasses` and the facade/host descriptor split for object positions.
- For objects: the synthesized module class, `equals` override, `PermittedSubclasses` patching, super-init
  resolution (`ClassFileEditorSuperInit.kt`, 83 lines). Check first whether companion facades still need it.
- `Scala3TypeRef.ModuleSingleton` stays (it is how `X.type` is written).

## Estimate to production

About 2 to 3 weeks of focused work:

- nested declarations inside objects: 5 to 8 days (the risk item);
- `@JvmStatic` variants: 1 to 2 days;
- proper model (a singleton class kind instead of the post-pass and flags), private constructor, collision
  handling: 2 to 3 days;
- updating about 32 shape-pinning unit tests and the fixtures, deleting the overload machinery, docs, Kotlin
  lines and community builds: 3 to 4 days.

## Final full run

`PluginDeriveFixtureFactoryTest` with the final code, Scala 3.9.0: 983 tests, 3 failed, 1 skipped. All three
pin the old shape:

- `sealedjvm17-a-kotlin-object-child-of-a-jvm-17-sealed-class` expects class name `kettle.sample.Off$`;
- `toplevel-a-kotlin-object-is-a-scala-3-object` expects `Solo$.class` to be emitted;
- `toplevel-the-generated-tasty-is-really-read-not-silently` expects "not a member of object
  kettle.sample.Solo"; the message now omits "object".

## Objects with nested declarations (second round)

`origin/main` merged into the branch first.

**It works**, with one instance and unchanged Kotlin behaviour.

Shape for `object X { class Entry; object Sub }`:

- class `X` and value `X`, as for a leaf object.
- The nested declarations stay members of a module class `X$` that has no module value. Every reference to
  them keeps today's form (owner `X$`), so references from other modules need no new knowledge, and JVM names
  stay kotlinc's `X$Entry`.
- Class `X` re-exposes them: `type Entry = X$.Entry`, and a value per nested object or nested companion, which
  is what a Scala `X.Sub` or `X.Entry(...)` selects.
- scalac turns `X$.this.Entry` into a path through the module's self type. Pointing it at `X` is a cycle and
  leaving it out crashes scalac, so it points at a handle value `X$ns` next to the object value.
- For a top-level `X$`, scalac's loader invents a module `X` for `X.tasty`. It needs a definition, otherwise a
  Scala `X` loads `X$.MODULE$`. The definition is a value of class `X` flagged `OBJECT`; scalac then resolves
  `X` to the value in the `$package` object.

**The main risk to know about.** That last point relies on how scalac picks between two package members of
the same name. The `OBJECT` flag was found by experiment: without it 3.3.9 and 3.9.0 resolve correctly and
3.10.1 fails at run time with `NoClassDefFoundError`. No documented rule backs it, so a new Scala release
could change it. The fixtures would catch it. The hand-verified flat-name alternative (top-level
`X$Entry` plus aliases) has no such dependency but needs every reference to know which owners are objects.

Fixtures (plugin and derived-jar, Scala 3.3.9, 3.9.0, 3.10.1, all pass):
`object-as-val-nested(-jar)`, `-nested-edges(-jar)`, `-nested-nonexhaustive` (plugin mode only),
`-hosting-signature` (plugin mode only). They cover nested class, data class, generic and bounded class,
interface (implemented in Scala), enum, sealed class and sealed interface inside objects, data object, objects
three levels deep, objects nested in a class, interface, companion or sealed parent, a hosting object that
extends a class, a hidden private sealed child, a member function named like a nested class, signatures
naming the object and nested types (Scala override and Kotlin implementor), wildcard, selective and
fully-qualified imports.

Checked by hand with scala-cli against one derived output, not in fixtures: a second Scala library compiled
against it and an app against both (3.3.9, 3.9.0, 3.10.1); a consumer in the same package (3 versions);
`Mirror.ProductOf`, `ValueOf`, `Row.apply` eta, `Row.type`, `classOf` (3.3.9 and 3.10.1).

**Source changes for Scala users compared with main:** none found for hosting objects. `X.Nested`,
`new X.Nested`, `X.Sub.member`, `X.type`, `case X.Obj =>`, imports and `X.DataClass(...)` compile as written.
Binary shape changes (rebuild needed), as for leaf objects.

**Not available, same as main:** nested typealiases are not exposed (`type Ref is not a member`); functions of
a nested class's companion are not exposed.

**Not tested:** a member function or property with the same name as a nested data class or object (the
prototype keeps the member and drops the value, so `case X.Name(..)` would stop compiling); an object in the
empty package that hosts declarations; real-library shapes beyond the existing fixtures (no dedicated
real-library hosting-object fixture was added); sbt, Mill, Gradle plugins; other Kotlin lines; IDE behaviour
(Metals/IntelliJ reading the two same-named definitions).

**Test runs on the final code (3.9.0):**

- plugin-derive fixtures: 988, 3 failed (the same old-shape pins), 1 skipped;
- consumer fixtures: 126, 1 failed (`koin-core-static-only-component`, the `@JvmStatic` gap);
- unit tests: mapper 31 of 730, model 2 of 280, emitter 4 of 1061 fail. By failure message they expect the
  old shape (one unit per object, nested objects in `nestedObjects`, `X$` erasure).

**What remains:** `@JvmStatic` with defaults/overloads; bare companion name; `@JvmField var` write (fails on
main too); private constructor instead of `abstract`; replacing the post-pass and flags with a proper model
kind; sidecar names (`X$ns` is used as a fake root to avoid two sidecars overwriting each other); updating the
shape pins; deleting the overload machinery. The estimate drops to about 1.5 to 2 weeks, plus the decision on
the scalac-resolution risk above.
