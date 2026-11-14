# Idiom baseline

Date: 2026-11-14. Base commit: e9af640e2 (main). Script: `.github/scripts/kotlin_census.py` (branch `chore/idiom-census`), tests `.github/scripts/test_kotlin_census.py` (29 cases, green).

Reproduce: `python3 -I .github/scripts/kotlin_census.py --root <repo>` (Markdown) or `--json`.

## File set

`src/main/kotlin` of the Gradle modules listed in `settings.gradle.kts` that have one; comments, string and char literals blanked before matching; import lines blanked. `examples/`, `buildSrc` and every `src/test` are excluded.

**123 files, 24384 lines.** The plan text says 126; the per-module sum in its own context (51+12+12+12+10+8+7+4+4+3) is 123, and `find` agrees (123). 126 was an arithmetic slip, 140 in the roadmap included examples and buildSrc.

## Per-module table

| module | files | lines | `!!` | req/checkNotNull | `as?` | `as T` | mutable*Of | build* | `.let {` | `.forEach` | `else null` | Pair/Triple | `else -> error/throw` | `object :` | companion object | inline fun | value class | String name param | String name field |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| kettle-compiler-plugin | 7 | 1015 | 0 | 1 | 6 | 0 | 4 | 0 | 9 | 0 | 0 | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 |
| kettle-consumer | 4 | 443 | 1 | 0 | 0 | 0 | 4 | 0 | 1 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 2 | 0 |
| kettle-consumer-support | 3 | 304 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 |
| kettle-gradle-plugin | 4 | 457 | 0 | 0 | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| kettle-mapper | 12 | 3788 | 0 | 5 | 0 | 0 | 17 | 1 | 18 | 0 | 1 | 4 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| kettle-metadata-frontend | 12 | 2271 | 0 | 3 | 11 | 1 | 9 | 2 | 17 | 3 | 0 | 3 | 0 | 0 | 0 | 0 | 0 | 4 | 2 |
| kettle-model | 8 | 2157 | 0 | 1 | 8 | 0 | 1 | 0 | 4 | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| kettle-tasty-emitter | 51 | 12638 | 2 | 22 | 6 | 3 | 51 | 9 | 51 | 3 | 0 | 3 | 5 | 9 | 11 | 1 | 12 | 31 | 1 |
| kettle-testkit | 12 | 861 | 0 | 0 | 0 | 2 | 2 | 2 | 0 | 0 | 0 | 4 | 0 | 2 | 0 | 0 | 0 | 39 | 7 |
| kettle-util | 10 | 450 | 0 | 0 | 0 | 0 | 0 | 2 | 2 | 0 | 1 | 5 | 0 | 0 | 1 | 30 | 3 | 3 | 0 |
| **total** | 123 | 24384 | 3 | 32 | 31 | 7 | 88 | 16 | 102 | 7 | 3 | 19 | 6 | 11 | 12 | 31 | 15 | 79 | 11 |

(The table above is the output before the `inline` modifier fix. After the fix `inline fun` is 36 in total: kettle-util 35, kettle-tasty-emitter 1, kettle-model 0. The earlier plan figure of 37 differs by one; the script now counts `inline [operator|infix|suspend|tailrec|external] fun` and not `inline val`, `inline class` bodies or inline properties. All other columns are unchanged.)

Definitions worth knowing: `string_name_param` is a `name/owner/descriptor/desc`-style identifier typed non-null `String` without `val`/`var` (parameters), `string_name_field` the same with `val`/`var` (properties and constructor fields). `as T` excludes import aliases. Counts are literal occurrences, so a keyword inside an interpolated `${}` expression of a string is not seen.

## Top files per lens

- `!!`: RuntimeBackingSpecBuilders, InlineBodyTransplantRuntimeBacking, DerivedJarAssembler (1 each).
- requireNotNull/checkNotNull: Scala3TreePickler 4, RuntimeBackingSpecCodec 4, RuntimeBackingSpecBuilders 4, RuntimeBackingPass 4, ModuleMapping 3.
- `as?`: RuntimeBackingSpecBuilders 6, KotlinDecls 6, MetadataClassExtractor 6, IrModuleExtractor 5.
- `mutable*Of`: RuntimeBackingSpecCodec 14, ModuleFacadeRuntimeBacking 7, OverloadCollisionResolution 5.
- `.let {`: RuntimeBackingSpecBuilders 19, Scala3TreePickler 11, MetadataTypeMapperImpl 9, IrModuleExtractor 9.
- `Pair<`/`Triple<`: DeepRecursive 5, ClassFactsMatchers 4, ModuleMapping 3.
- `else -> error/throw`: RuntimeBackingSpecCodec 4.
- anonymous `object :`: ClassFileEditor 4, ClassFileFacts 2.
- companion object: AsmCode 8, Type 2.
- inline fun: NonEmptyString 25, Nullable 4, Reason 3.
- value class (15 declarations incl. nested): AsmCode 8, ZipFile 2, Type 2, NonEmptyString 1, QualifiedRef 1, ClassReader 1.
- String name params: ClassFileFacts 18, MethodVisitor 18, ClassFactsMatchers 14, ClassVisitor 12.

## Test counts per module

Source: static count of `@Test`/`@ParameterizedTest`/`@TestFactory`/`@TestTemplate` annotations in each module's test source sets. CI does not expose JUnit totals (latest green-ish `main` run 43578870038 for 95a8f604551d: job logs carry no per-module counts, and the run also has one failed leg, test-gradle-plugin on Scala 3.10.1, so it is not fully green; the previous main run was not inspected). No local test run was done in this task. Annotation counts undercount parameterised invocations and overcount nothing; fixture trees inflate the file counts of kettle-compiler-plugin and kettle-testkit but not the annotation counts.

| module | test annotations |
|---|---|
| kettle-util | 20 |
| kettle-model | 258 |
| kettle-mapper | 520 |
| kettle-tasty-emitter | 742 |
| kettle-metadata-frontend | 164 |
| kettle-compiler-plugin | 358 |
| kettle-consumer | 45 |
| kettle-consumer-support | 40 |
| kettle-gradle-plugin | 92 |
| kettle-testkit | 368 |
| kettle-runtime | 0 |
| kettle-coroutines-runtime | 0 |

For a true P2 baseline, take the JUnit XML artifacts of one chosen CI run (`gh run download <id>`), not these static counts.

## Proof P1 command

```
javap -public -s -cp <module jar> <fully.qualified.Class> ...
```
Run before and after a slice on the same class list from the module jar (`kettle-*/build/libs/*.jar`) and `diff` the outputs; empty diff except the signatures a value-class plan intends to change.
