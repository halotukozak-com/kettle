# 151-56 measurements: residual MEMBER_NAME_COLLISION cells

Pinned-compiler facts come from the `unsup151-56-*` fixture runs (offline, Scala 3.9.0 leg, `PluginDeriveFixtureFactoryTest`).
Local `kotlinc 2.0.21`, `scalac 3.9.0` and `javap` are spike tools only (RULES section 5); every fact below has a committed fixture
or test that re-runs it on the pinned compiler in CI.

| cell | shape | before (old build) | Kotlin-direct | verdict | evidence |
|---|---|---|---|---|---|
| cell 1 | suspend factory `suspend fun Foo(x: Int): Foo` beside `class Foo { companion object }`, re-homed as companion `apply` | plugin: refused "cannot be re-homed there as apply (suspend)"; derived-jar twin ran green (empty companion is not relocated at all, so the twin was never RED) | `s5` | lift | `unsup151-56-suspend-factory` red then green; `-jar` twin green before and after (regression guard) |
| cell 2 | value-class-mangled default factory `fun Foo(m: Meters, n: Int = 1): Foo` | plugin: refused "(value-class mangled default)"; the derived-jar twin on the old build already relocated it and the forwarder skipped: `Foo$.apply -> a name-mangled value-class method on FooKt: expected exactly one method matching 'apply-*(DI)Lkettle/sample/Foo;', found 0` (real host is `Foo-t0GqYWM(DI)` / `Foo-t0GqYWM$default`, `javap` of the Kotlin-direct facade) | `2.0-1|2.0-3` | lift, needs the Kotlin source name carried through the rename (`Scala3DefDef.hostSourceName`) | `unsup151-56-mangled-default-factory` (+ `-jar`) red, then green |
| cell 3 | synthesized-copy-overload factory | never reachable: `Scala3DefDef` validates `synthesis is Scala3CopyOverload => name == copy`, and only `CaseClassSynthesis` creates one, onto a case class's own `methods`; a top-level function never carries it, so the relocation branch for it could not fire | n/a | (a) unreachable, dead branch removed | `git grep Scala3CopyOverload -- '*/src/main/*'` lists `CaseClassSynthesis.kt` and the emitter's class-level reads only |
| cell 4 | getter-less `@JvmField` top-level property beside a zero-argument function of the same name in another file | metadata path: old build skipped the function and reported; plugin path: not measurable, see finding below | n/a | lift (property keeps its Scala name and gets the conventional accessor `@targetName`, the facade accessor reads the static field) | mapper test `a zero-argument function beside a getter-less property keeps both and aliases the property accessor`, emitter test `a getter-less JvmField top-level val carrying a targetName gets its field forwarder under that name`; no fixture possible, see finding |
| cell 5 | value-class companion declaring `apply(n: Int): String` beside the synthesized `apply(raw: String): UserId` | refused name-only: "its companion already declares 'apply'"; Scala side `UserId("x")` then fails `Found: ("x" : String) Required: Int` (derived-jar twin) | `u5|x` | lift when the erased parameters differ; refused only when they are equal | `unsup151-56-value-class-companion-apply` (+ `-jar`) red then green; control `unsup151-56-control-value-class-same-apply` pins the refusal text "with the same erased signature" |
| cell 6 | re-homed `apply` whose erased signature is already occupied by the companion's own `apply(Int)` | refused: "an existing apply already occupies" | n/a | (c): one Scala companion cannot hold two `apply(Int): Foo`; a `@targetName` only separates the JVM names, the Scala-level signatures stay identical and overload resolution is ambiguous | control `unsup151-56-control-occupied-apply` ran green on the pinned compiler (refusal pinned, companion's `apply` reachable: `c5`) |
| cell 7 | top-level property named like a class that has a companion | the shape does not exist: kotlinc rejects it | pinned compiler: `Conflicting declarations: val Foo: Int` and `Conflicting declarations: class Foo : Any` | (a) unreachable; the raise site stays as a defensive guard for foreign metadata, no committed fixture can exist because the Kotlin source does not compile | recorded from the red-run output of a throw-away `unsup151-56-control-property-named-like-companion` fixture (removed) |

## Findings outside the plan's file list

- Plugin front end and `@JvmField`: `IrModuleExtractor.extractProperty` sets `jvmGetterName` from `property.getter != null` and never `jvmFieldName`, so a top-level
  `@JvmField val tag` derived through the compiler plugin is described as having a getter `getTag` that kotlinc does not emit. Measured on the pinned
  compiler (fixture `Alpha.kt`: `@JvmField val tag`, `Beta.kt`: `fun tag()`): `kettle: kettle/sample/Alpha$package$.getTag expected kettle/sample/AlphaKt.getTag()I,
  but that host declares under 'getTag': []`. Independent of any name collision. Plan 56 does not own `IrModuleExtractor.kt`; plans 50 and 57 name it. The
  two-file shape also cannot be a derived-jar-mode fixture (one `.kt` file only), so cell 4 has unit-level proof and a CI-PENDING real two-facade run.
- Derived-jar mode never relocates a factory when the class's companion is empty (no `objectDef`), which is why the suspend `-jar` twin passed before the change.

## Raise sites of MEMBER_NAME_COLLISION after this plan

See the SUMMARY (`git grep -nw MEMBER_NAME_COLLISION -- '*/src/main/*'`).
