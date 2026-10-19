# Reflective-target fixture evidence

## Fixture contents

```
Archive:  kettle-testkit/build/libs/kettle-testkit-0.1.0-SNAPSHOT-reflective-target-fixture.jar
  Length      Date    Time    Name
---------  ---------- -----   ----
        0  02-01-1980 00:00   META-INF/
       25  02-01-1980 00:00   META-INF/MANIFEST.MF
       24  02-01-1980 00:00   META-INF/dev.kettle_kettle-testkit_reflectiveTargetFixture.kotlin_module
        0  02-01-1980 00:00   kettle/
        0  02-01-1980 00:00   kettle/reflectivetarget/
     2233  02-01-1980 00:00   kettle/reflectivetarget/Circle.class
     2929  02-01-1980 00:00   kettle/reflectivetarget/Gadget.class
      932  02-01-1980 00:00   kettle/reflectivetarget/Shape.class
     2227  02-01-1980 00:00   kettle/reflectivetarget/Square.class
     2931  02-01-1980 00:00   kettle/reflectivetarget/Widget.class
---------                     -------
    11301                     10 files
```

## Metadata version

`javap -v -cp kettle-testkit/build/libs/*reflective-target-fixture*.jar kettle.reflectivetarget.Gadget | grep -A6 "kotlin.Metadata("`:

```
    kotlin.Metadata(
      mv=[2,4,0]
      k=1
      xi=48
      d1=["\u0000 \n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010\b\n\u0002\b\n\n\u0002\u0010\u000b\n\u0002\b\u0004\b\u0086\b\u0018\u00002\u00020\u0001B\u0019\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\b\b\u0002\u0010\u0004\u001a\u00020\u0005¢\u0006\u0004\b\u0006\u0010\u0007J\t\u0010\f\u001a\u00020\u0003HÆ\u0003J\t\u0010\r\u001a\u00020\u0005HÆ\u0003J\u001d\u0010\u000e\u001a\u00020\u00002\b\b\u0002\u0010\u0002\u001a\u00020\u00032\b\b\u0002\u0010\u0004\u001a\u00020\u0005HÆ\u0001J\u0014\u0010\u000f\u001a\u00020\u00102\b\u0010\u0011\u001a\u0004\u0018\u00010\u0001HÖ\u0083\u0004J\n\u0010\u0012\u001a\u00020\u0005HÖ\u0081\u0004J\n\u0010\u0013\u001a\u00020\u0003HÖ\u0081\u0004R\u0011\u0010\u0002\u001a\u00020\u0003¢\u0006\b\n\u0000\u001a\u0004\b\b\u0010\tR\u0011\u0010\u0004\u001a\u00020\u0005¢\u0006\b\n\u0000\u001a\u0004\b\n\u0010\u000b¨\u0006\u0014"]
      d2=["Lkettle/reflectivetarget/Gadget;","","label","","weight","","<init>","(Ljava/lang/String;I)V","getLabel","()Ljava/lang/String;","getWeight","()I","component1","component2","copy","equals","","other","hashCode","toString","dev.kettle:kettle-testkit_reflectiveTargetFixture"]
    )
```

`mv=[2,4,0]` -- the fixture is stamped with the project's own current Kotlin-compiler metadata
version (2.4.0), the default, unmodified stamp. No `-Xmetadata-version` override was applied.

## kotlin-reflect compatibility

Jars used:
- `FIX` = `kettle-testkit/build/libs/kettle-testkit-0.1.0-SNAPSHOT-reflective-target-fixture.jar`
- `STD` = `kotlin-stdlib-2.4.20.jar` (Gradle cache)
- `R21` = `kotlin-reflect-2.1.21.jar` (Gradle cache, pinned by `jacksonModuleKotlinProbe`)
- `R18` = `kotlin-reflect-1.8.21.jar` (Gradle cache, pinned by `moshiKotlinProbe`)

jshell probe (per type), via `jshell -q --class-path "$FIX:$STD:<reflect jar>" <snippet>`:

```
var k = kotlin.jvm.JvmClassMappingKt.getKotlinClass(Class.forName("kettle.reflectivetarget.<Type>"));
var c = kotlin.reflect.full.KClasses.getPrimaryConstructor(k);
System.out.println("PARAMS=" + c.getParameters().size() + " OPTIONAL2=" + c.getParameters().get(1).isOptional());
/exit
```

| Type | kotlin-reflect | Output |
|---|---|---|
| Widget | kotlin-reflect-2.1.21 (primary pair, jackson) | `PARAMS=2 OPTIONAL2=true` |
| Gadget | kotlin-reflect-1.8.21 (primary pair, moshi) | `PARAMS=2 OPTIONAL2=true` |
| Widget | kotlin-reflect-1.8.21 (cross pair) | `PARAMS=2 OPTIONAL2=true` |
| Gadget | kotlin-reflect-2.1.21 (cross pair) | `PARAMS=2 OPTIONAL2=true` |

All four pairs report `PARAMS=2 OPTIONAL2=true`: both pinned kotlin-reflect versions read the
fixture's `@Metadata` correctly, see the primary constructor's two parameters, and correctly flag
the second parameter (`priority`/`weight`) as optional (default-valued).

No Gradle change was made. The fixture's default, unmodified `kotlinc` metadata stamp
(`mv=[2,4,0]`) is already readable by both of the libraries' own pinned kotlin-reflect versions.

FIXTURE-REFLECT-COMPAT: COMPATIBLE (default metadata)
