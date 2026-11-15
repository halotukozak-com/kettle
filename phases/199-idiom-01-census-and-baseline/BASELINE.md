# Idiom baseline

Date: 2026-11-15. Measured on origin/main `bea0ddf0b` (detached clean worktree, removed afterwards). Script: `.planning/tools/kotlin_census.py` (stdlib only), tests `.planning/tools/test_kotlin_census.py` (65 tests across `.planning/tools`, all green with `python3 -I -m unittest discover -s .planning/tools`).

Reproduce: `python3 -I .planning/tools/kotlin_census.py --root <repo>` (Markdown) or add `--json`.

## File set

`src/main/kotlin` of the Gradle modules named in `settings.gradle.kts` that have one; comments, string and char literals blanked before matching; import lines blanked. `examples/`, `buildSrc` and every `src/test` are excluded.

**124 files, 24549 lines** (`find` over the same set agrees: 124). The plan text says 123, which was true on 2026-11-14; origin/main has since gained one file in kettle-tasty-emitter (51 to 52). The roadmap's 140 included examples and buildSrc.

## Per-module table

| module | files | lines | bang_bang | require_not_null | safe_cast | unsafe_cast | mutable_collection | builder_collection | let | for_each | else_null | pair_triple | else_error | anonymous_object | companion_object | inline_fun | value_class | string_name_param | string_name_field |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| kettle-compiler-plugin | 7 | 1015 | 0 | 1 | 6 | 0 | 4 | 0 | 9 | 0 | 0 | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 |
| kettle-consumer | 4 | 443 | 1 | 0 | 0 | 0 | 4 | 0 | 1 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 2 | 0 |
| kettle-consumer-support | 3 | 304 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 |
| kettle-gradle-plugin | 4 | 457 | 0 | 0 | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| kettle-mapper | 12 | 3778 | 0 | 5 | 0 | 0 | 17 | 1 | 19 | 0 | 1 | 4 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| kettle-metadata-frontend | 12 | 2271 | 0 | 3 | 11 | 1 | 9 | 2 | 17 | 3 | 0 | 3 | 0 | 0 | 0 | 0 | 0 | 4 | 2 |
| kettle-model | 8 | 2161 | 0 | 1 | 8 | 0 | 1 | 0 | 4 | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| kettle-tasty-emitter | 52 | 12809 | 2 | 22 | 6 | 3 | 50 | 9 | 53 | 3 | 0 | 4 | 5 | 9 | 11 | 1 | 12 | 31 | 1 |
| kettle-testkit | 12 | 861 | 0 | 0 | 0 | 2 | 2 | 2 | 0 | 0 | 0 | 4 | 0 | 2 | 0 | 0 | 0 | 39 | 7 |
| kettle-util | 10 | 450 | 0 | 0 | 0 | 0 | 0 | 2 | 2 | 0 | 1 | 5 | 0 | 0 | 1 | 35 | 3 | 3 | 0 |
| total | 124 | 24549 | 3 | 32 | 31 | 7 | 87 | 16 | 105 | 7 | 3 | 20 | 6 | 11 | 12 | 36 | 15 | 79 | 11 |

Column meaning: `bang_bang` `!!`; `require_not_null` requireNotNull/checkNotNull; `safe_cast` `as?`; `unsafe_cast` `as T`; `mutable_collection` mutableListOf/MapOf/SetOf; `builder_collection` buildList/Map/Set; `let` `.let {`; `for_each` `.forEach`; `else_null` `else null`; `pair_triple` `Pair<`/`Triple<`; `else_error` `else -> error/throw`; `anonymous_object` `object :`; `companion_object`; `inline_fun` `inline [operator|infix|suspend|tailrec|external] fun`; `value_class` declarations including nested; `string_name_param` a name/owner/descriptor/desc-style identifier typed non-null `String` without `val`/`var`; `string_name_field` the same with `val`/`var`. Counts are literal occurrences; a keyword inside a `${}` interpolation of a string is not seen. `as T` excludes import aliases.

Changes against the 2026-11-14 baseline (e9af640e2): files 123 to 124, lines 24384 to 24549, mutable_collection 88 to 87, let 102 to 105, pair_triple 19 to 20, tasty-emitter mutable_collection 51 to 50, let 51 to 53, pair_triple 3 to 4; kettle-mapper lines 3788 to 3778 and let 18 to 19. Every other cell is unchanged. inline_fun is 36 (kettle-util 35, kettle-tasty-emitter 1, kettle-model 0); the 37 in the phase context counted something the script does not (inline val, inline class bodies or properties).

## Top files per lens

- `!!`: RuntimeBackingSpecBuilders, InlineBodyTransplantRuntimeBacking, DerivedJarAssembler (1 each).
- requireNotNull/checkNotNull: Scala3TreePickler 4, RuntimeBackingSpecCodec 4, RuntimeBackingSpecBuilders 4, RuntimeBackingPass 4, ModuleMapping 3.
- `as?`: RuntimeBackingSpecBuilders 6, MetadataClassExtractor 6, KotlinDecls 6, IrModuleExtractor 5.
- `as T`: MethodVisitor 3, ScalaOracle 2, MetadataReader 1, KettleGradlePlugin 1.
- mutable*Of: RuntimeBackingSpecCodec 14, ModuleFacadeRuntimeBacking 7, OverloadCollisionResolution 5, TastyAttributionPass 4, NestedClassRouting 4.
- `.let {`: RuntimeBackingSpecBuilders 20, Scala3TreePickler 11, MetadataTypeMapperImpl 9, IrModuleExtractor 9, FunctionMapping 7.
- `.forEach`: NameTableWriter 2, MetadataModuleExtractor 2.
- `Pair<`/`Triple<`: DeepRecursive 5, ClassFactsMatchers 4, ModuleMapping 3.
- `else -> error/throw`: RuntimeBackingSpecCodec 4.
- anonymous `object :`: ClassFileEditor 4, ClassFileFacts 2.
- companion object: AsmCode 8, Type 2.
- inline fun: NonEmptyString 25, Nullable 4, Reason 3.
- value class (15 declarations incl. nested): AsmCode 8, ZipFile 2, Type 2, QualifiedRef 1, NonEmptyString 1.
- String name params: MethodVisitor 18, ClassFileFacts 18, ClassFactsMatchers 14, ClassVisitor 12.
- Largest files: Scala3TreePickler 1779 lines, RuntimeBackingSpecBuilders 1367, Scala3Tree 1050, ModuleFacadeRuntimeBacking 971, FunctionMapping 750.

## Test counts per module (CI)

Source: newest green `main` CI run 43613751912 (head `a695335b3`, 2026-11-14, all jobs success), artifact `test-reports-scala-3.9.0`, the Gradle HTML report `index.html` of each module test task (tests / failures / ignored). That run is 11 Kotlin files behind origin/main `bea0ddf0b` (some are tests), so test counts can be slightly lower than on the measured commit; the newer main runs were cancelled or still running when read.

| module (task) | tests | failures | ignored |
|---|---|---|---|
| kettle-util | 20 | 0 | 0 |
| kettle-model | 258 | 0 | 0 |
| kettle-mapper | 553 | 0 | 0 |
| kettle-tasty-emitter | 860 | 0 | 3 |
| kettle-metadata-frontend | 170 | 0 | 0 |
| kettle-compiler-plugin (test, Kotlin 2.4 default) | 1003 | 0 | 1 |
| kettle-compiler-plugin (testKt19 / Kt20 / Kt21 / Kt22 / Kt23 / Kt24) | 963 / 966 / 973 / 986 / 1002 / 1003 | 0 | 65 / 50 / 50 / 24 / 1 / 1 |
| kettle-consumer | 45 | 0 | 0 |
| kettle-consumer-support | 40 | 0 | 0 |
| kettle-gradle-plugin | 88 | 0 | 25 |
| kettle-testkit | 474 | 0 | 1 |
| kettle-runtime | 35 | 0 | 0 |
| kettle-coroutines-runtime | 15 | 0 | 0 |

## Proof P1 (public API parity) command

```
javap -public -s -cp <module jar> <fully.qualified.Class> [...]
```

Run it on the jar built before the slice and after it, for every class the slice touches, and diff the two listings; `-s` prints JVM descriptors so value-class name mangling shows up. Only the signatures a value-class plan lists as intended changes may differ. No jar was built for this baseline (no Gradle in this task).
