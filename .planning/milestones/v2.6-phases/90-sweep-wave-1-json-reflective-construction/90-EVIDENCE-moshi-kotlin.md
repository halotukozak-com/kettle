# moshi-kotlin evidence

## Premise correction

Measured directly (`unzip -l`/`javap -p`) on the real cached `moshi-kotlin-1.15.2.jar`: the real reflective
factory is `com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory` (public, zero-arg constructible,
implements `com.squareup.moshi.JsonAdapter$Factory`), not `com.squareup.moshi.kotlin.KotlinJsonAdapterFactory`
as the milestone-level research originally guessed. A second, legacy `com.squareup.moshi.KotlinJsonAdapterFactory`
also exists in the same jar, in the plain `com.squareup.moshi` package -- the same package the classpath-only
`moshi-1.15.2.jar` sibling lives in (a real split package). `javap -p` shows the legacy class is a thin
delegate:

```
public final class com.squareup.moshi.KotlinJsonAdapterFactory implements com.squareup.moshi.JsonAdapter$Factory {
  private final com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory $$delegate_0;
  public com.squareup.moshi.KotlinJsonAdapterFactory();
  public com.squareup.moshi.JsonAdapter<?> create(java.lang.reflect.Type, java.util.Set<? extends java.lang.annotation.Annotation>, com.squareup.moshi.Moshi);
}
```

Every smoke call site uses the real `.reflect` factory, per the plan's own premise correction.

## Measured call shapes

Full jar listing (`unzip -l moshi-kotlin-1.15.2.jar`):

```
    17314  com/squareup/moshi/kotlin/reflect/KotlinJsonAdapterFactory.class
     6673  com/squareup/moshi/kotlin/reflect/KotlinJsonAdapter$IndexedParameterMap.class
      995  com/squareup/moshi/kotlin/reflect/KotlinJsonAdapterKt.class
     6358  com/squareup/moshi/kotlin/reflect/KotlinJsonAdapter$Binding.class
     7735  com/squareup/moshi/kotlin/reflect/KotlinJsonAdapter.class
     2083  com/squareup/moshi/KotlinJsonAdapterFactory.class
```

`javap -p` on the real `.reflect` factory and adapter:

```
public final class com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory implements com.squareup.moshi.JsonAdapter$Factory {
  public com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory();
  public com.squareup.moshi.JsonAdapter<?> create(java.lang.reflect.Type, java.util.Set<? extends java.lang.annotation.Annotation>, com.squareup.moshi.Moshi);
}

public final class com.squareup.moshi.kotlin.reflect.KotlinJsonAdapter<T> extends com.squareup.moshi.JsonAdapter<T> {
  public com.squareup.moshi.kotlin.reflect.KotlinJsonAdapter(kotlin.reflect.KFunction<? extends T>, java.util.List<...>, java.util.List<...>, com.squareup.moshi.JsonReader$Options);
  public T fromJson(com.squareup.moshi.JsonReader);
  public void toJson(com.squareup.moshi.JsonWriter, T);
  public java.lang.String toString();
}
```

`javap -p` on `moshi-1.15.2.jar` (the classpath-only plain-Java sibling):

```
public final class com.squareup.moshi.Moshi$Builder {
  public com.squareup.moshi.Moshi$Builder();
  public com.squareup.moshi.Moshi$Builder add(com.squareup.moshi.JsonAdapter$Factory);
  ...
  public com.squareup.moshi.Moshi build();
}

public final class com.squareup.moshi.Moshi {
  public <T> com.squareup.moshi.JsonAdapter<T> adapter(java.lang.Class<T>);
  ...
}

public abstract class com.squareup.moshi.JsonAdapter<T> {
  public abstract T fromJson(com.squareup.moshi.JsonReader) throws java.io.IOException;
  public final T fromJson(java.lang.String) throws java.io.IOException;
  public abstract void toJson(com.squareup.moshi.JsonWriter, T) throws java.io.IOException;
  public final java.lang.String toJson(T);
  ...
}

public final class com.squareup.moshi.JsonDataException extends java.lang.RuntimeException {
  public com.squareup.moshi.JsonDataException(java.lang.String);
  ...
}
```

A direct jshell round trip against the real jars (`moshi-kotlin-1.15.2.jar` + `moshi-1.15.2.jar` +
`okio-jvm-3.7.0.jar` + `kotlin-reflect-1.8.21.jar` + `kotlin-stdlib-jdk7/jdk8-1.8.21.jar` +
`kotlin-stdlib-2.4.20.jar` + the real `reflectiveTargetFixture` jar's `kettle.reflectivetarget.Gadget`)
measured every value this plan's 7 planned assertions depend on, BEFORE the production derivation attempt
below was known to abort:

```
WEIGHT=7
LABEL=g
TOJSON={"label":"g","weight":3}
EQUALS=true
ADAPTER_TOSTRING=KotlinJsonAdapter(kettle.reflectivetarget.Gadget).nullSafe()
FACTORY_CREATE_GADGET=KotlinJsonAdapter(kettle.reflectivetarget.Gadget).nullSafe()
FACTORY_CREATE_STRING=null
MISSING=Required value 'label' missing at $
```

`moshi.adapter(Class)` and the factory's own direct `create(...)` both return the SAME
`.nullSafe()`-wrapped adapter instance shape -- the Kotlin implementation itself wraps its returned adapter
in `nullSafe()` before returning it from `create`, not something `Moshi.adapter` adds afterward.

## Derivation report

The real production entrypoint, `DerivedJarAssembler.assemble(plainJar = moshi-kotlin-1.15.2.jar, classpath =
siblings, ...)`, throws before ever returning a `DerivedJar` report -- there is no `frontEndDiagnostics`/
`skipped`/`mapperUnsupported`/`.tasty`-keys report to print, because the exception is thrown from inside
`assembleFromModule` before the `return DerivedJar(...)` statement is reached. Verbatim, from a real run
(`kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.MoshiKotlinRealLibraryConsumerProofTest.xml`):

```
java.lang.IllegalStateException: emitter wrote no runtime-backing sidecar into
<tmp>/work/derived-work -- RuntimeBackingPass would silently no-op
  at dev.kettle.consumer.DerivedJarAssembler.assembleFromModule(DerivedJarAssembler.kt:143)
  at dev.kettle.consumer.DerivedJarAssembler.assemble(DerivedJarAssembler.kt:72)
```

To find the mechanism without fixing anything, a throwaway diagnostic (reverted before this commit, never
part of the committed test file) called the same lower-level steps `DerivedJarAssembler.assemble` itself
calls -- `MetadataModuleExtractor.extractFrom`, `KModule.map()`, then `Scala3TastyEmitter().writeTo` per
unit -- directly, catching per-unit exceptions instead of letting the whole-jar guard abort first. Measured
result, verbatim from that diagnostic run:

```
SCRATCH module.files=2
  file: com.squareup.moshi/KotlinJsonAdapter.kt classes=1 topLevelFunctions=0 topLevelProperties=0
    class: KotlinJsonAdapterFactory kind=CLASS
  file: com.squareup.moshi.kotlin.reflect/KotlinJsonAdapter.kt classes=2 topLevelFunctions=0 topLevelProperties=2
    class: KotlinJsonAdapter kind=CLASS
    class: KotlinJsonAdapterFactory kind=CLASS
SCRATCH diagnostics=2
  diag: MetadataDiagnostic(subject=create, reason=MemberKind.DELEGATION function, not a declared member, location=KotlinJsonAdapter.kt)
  diag: MetadataDiagnostic(subject=kotlin/collections/MutableMap.MutableEntry, reason=unresolved classifier on the classpath, location=KotlinJsonAdapter.kt)
SCRATCH mapped.units=2
SCRATCH mapped.unsupported=0
  emitted com.squareup.moshi.KotlinJsonAdapterFactory: wrote 1 files -> [com/squareup/moshi/KotlinJsonAdapterFactory.tasty]
  emitted com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory: wrote 1 files -> [com/squareup/moshi/kotlin/reflect/KotlinJsonAdapterFactory.tasty]
SCRATCH all emitted files: [com/squareup/moshi/kotlin/reflect/KotlinJsonAdapterFactory.tasty, com/squareup/moshi/KotlinJsonAdapterFactory.tasty]
SCRATCH has .kettle-backing sidecar: false
```

Both of the jar's two units (the legacy delegate and the real `.reflect` factory) map with zero
`mapperUnsupported` entries and emit a valid, standalone `.tasty` each with zero emission exceptions --
meaning the per-unit emission pipeline (metadata extraction, mapping, TASTY pickling) has no problem with
this jar at all. `skipped (0)` at every per-unit layer measured above. The whole-jar abort comes from a
THIRD, separate step in `DerivedJarAssembler.assembleFromModule` (line 143): a guard that requires at least
one `.kettle-backing` runtime-backing sidecar to exist anywhere in the exploded work directory before it
will proceed to `TastyAttributionPass`/`RuntimeBackingPass`, on the reasoning that zero sidecars means
`RuntimeBackingPass` would silently no-op over a mapper that produced nothing useful. For
`moshi-kotlin-1.15.2.jar`, that reasoning does not hold: BOTH of this jar's classes are plain classes with no
constructor properties, no companion, no enum/case shape, and no default-valued or operator member -- so
`RuntimeBackingSpec.allFor(unit)` legitimately returns an empty list for both, and legitimately zero
sidecars is the CORRECT outcome for a jar shaped exactly like this one, not a sign anything went wrong. The
guard cannot currently tell those two cases apart.

## Call-site gate

There is no per-call-site report to gate against, because the production entrypoint never returns one for
this jar -- the whole-jar abort happens before either of this plan's own call sites
(`com/squareup/moshi/kotlin/reflect/KotlinJsonAdapterFactory.<init>`/`.create`) could ever be checked against
a `skipped`/`mapperUnsupported` list. The single taxonomy-1 whole-jar abort subsumes every one of this
plan's planned call sites: all 7 planned assertions are unreachable for the same reason, not 7 independent
per-call-site skips.

## Split package note

The legacy `com.squareup.moshi.KotlinJsonAdapterFactory` and the classpath-only sibling
`moshi-1.15.2.jar` share the plain `com.squareup.moshi` package -- a real split package across two separate
jars on the same derivation's classpath. The diagnostic measurement above shows this does NOT, by itself,
cause the whole-jar abort: both `KotlinJsonAdapterFactory` classes (the legacy delegate under
`com.squareup.moshi` and the real one under `com.squareup.moshi.kotlin.reflect`) emit a valid, independent
`.tasty` each with zero exceptions when driven directly through the extractor/mapper/emitter -- so the split
package is not the mechanism. `MOSHI-KOTLIN-FACTORY-TASTY:` cannot be measured through the production
`DerivedJarAssembler.assemble` entrypoint for this jar (it never returns a derived jar to inspect), but the
bypass diagnostic above confirms both individual `.tasty` files ARE produced correctly at the per-unit
emission layer before the separate, unrelated whole-jar sidecar guard aborts the assembly.

## Smoke results

| Probe | Expected | Actual | Result (PASS / PINNED-GAP) |
|---|---|---|---|
| A1 `adapter.fromJson({"label":"g"}).getWeight` | `7` | unreachable (whole-jar abort) | PINNED-GAP |
| A2 `g.getLabel` | `"g"` | unreachable (whole-jar abort) | PINNED-GAP |
| A3 `adapter.toJson(new Gadget("g", 3))` | `{"label":"g","weight":3}` | unreachable (whole-jar abort) | PINNED-GAP |
| A4 `g == new Gadget("g", 7)` | `true` | unreachable (whole-jar abort) | PINNED-GAP |
| B1 `factory.create(classOf[Gadget], empty, moshi)` | `KotlinJsonAdapter(kettle.reflectivetarget.Gadget).nullSafe()` | unreachable (whole-jar abort) | PINNED-GAP |
| B2 `factory.create(classOf[String], empty, moshi)` | `null` | unreachable (whole-jar abort) | PINNED-GAP |
| C1 missing-`label` `JsonDataException.getMessage` | `Required value 'label' missing at $` | unreachable (whole-jar abort) | PINNED-GAP |

All 7 rows share the exact same measured root cause (see "Derivation report" above), pinned once per
isolated `@Test` call site as `MoshiKotlinRealLibraryConsumerProofTest` requires, via
`assertThrows(IllegalStateException::class.java) { derive(tmp) }` asserting the message contains
`"RuntimeBackingPass would silently no-op"`. Every expected value above was independently measured directly
against the real jars (jshell, see "Measured call shapes") so each pinned tripwire's restoration target is
a real, confirmed value, not a guess.

No compile failure occurred for any probe (none of them ever reached `ConsumerJarOracle.compileAgainst`,
since no derived jar exists to compile against).

## Gaps found

**Taxonomy 1 -- derivation crash, the whole jar aborts.**
- **Call site:** `DerivedJarAssembler.assemble(plainJar = moshi-kotlin-1.15.2.jar, ...)` (not any single
  Kotlin declaration -- the guard fires before any unit-level attribution).
- **Verbatim error:** `java.lang.IllegalStateException: emitter wrote no runtime-backing sidecar into
  <tmp>/work/derived-work -- RuntimeBackingPass would silently no-op` at
  `DerivedJarAssembler.assembleFromModule` (line 143).
- **Mechanism (one line, not a fix):** the whole-jar "at least one `.kettle-backing` sidecar must exist"
  guard cannot distinguish "the mapper silently produced nothing" from "every unit in this jar is a plain
  class with no constructor properties, companion, enum, or default/operator member, so zero sidecars is the
  genuinely correct outcome" -- `moshi-kotlin-1.15.2.jar`'s two classes are the latter, measured directly
  (see "Derivation report").
- Per the milestone's scope override, not fixed inline. Disclosed here and in `docs/FEATURE_PARITY.md` (plan
  90-06's own job), left for a dedicated future fix milestone.

## Evidence row

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| moshi-kotlin | BLOCKED | 7 / 0 | data, defaultArgs, companion/object factory | n/a -- `DerivedJarAssembler.assemble` never returns a skip list for this jar | n/a -- whole-jar abort precedes every call site | 1 (derivation crash, whole jar aborts) | `moshi-1.15.2.jar`, `okio-jvm-3.7.0.jar` (both carry real `@Metadata`); denylisted pass-through: `kotlin-reflect-1.8.21.jar`, `kotlin-stdlib-jdk7-1.8.21.jar`, `kotlin-stdlib-jdk8-1.8.21.jar`, `kotlin-stdlib-2.4.20.jar` |

MOSHI-KOTLIN-VERDICT: BLOCKED
