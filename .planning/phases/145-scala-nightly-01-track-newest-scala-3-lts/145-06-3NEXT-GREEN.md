# 145-06: Scala 3.10.1 leg green

Measured on 3.10.1 with tasty-query 1.10.0 (master 27cbeec3 base). The 74 failures from 145-03:

- 73 `TastyDumpFixtureFactoryTest` goldens. Cause: scalac 3.10 no longer pickles the `SourceFile` annotation. Kettle's emitter never wrote it (Scala3TreePickler omits it on purpose), so the emitter needs no change. Removing it also shifts the enclosing `len=` values, the name-table indexes behind address operands the decoder renders as names (`SHARED*`, `*REFdirect`, `*REFsymbol`), and moves the first full write of the `scala.annotation.internal` prefix to the next annotation (a `SHAREDtype` in the golden became a `TERMREFpkg`). `TastyDumpFixtureRunner` now normalises both the dump and the golden on a 3.10+ `scala` oracle (strip the SourceFile annotation subtree, drop `len=`, drop address-operand names, read that prefix as shared); one golden serves all legs; 3.3 and 3.9 stay exact.
- 1 `stdlibcmp-...-facade-statics-are-b`: 3.10 resolves Java statics inherited from a superclass (scala/scala3#27178, milestone 3.10.1); `CollectionsKt.sorted` lives in the facade's superclass. Not a product bug. The fixture now carries `maxScalaVersion=3.9` (new key, README documented) and a `-scala-3-10` sibling (`minScalaVersion=3.10`, expects `[1, 2, 3]7apple`).

## Results (`-PscalaTestVersion=<ver>`)

| leg | task | result |
|-----|------|--------|
| 3.10.1 | emitter, compiler-plugin, testkit, runtime, coroutines-runtime `test` (full) | all BUILD SUCCESSFUL |
| 3.9.0 | emitter TastyDumpFixtureFactoryTest, plugin PluginDeriveFixtureFactoryTest | BUILD SUCCESSFUL |
| 3.3.9 | same two | BUILD SUCCESSFUL |

Not run: full module suites on 3.9.0 and 3.3.9 after this change, kettle-gradle-plugin, CI.
