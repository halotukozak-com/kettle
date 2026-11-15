# 185-02 Inspection census (generated, not CI)

Run date 2026-11-15, repo `main` at 713e95610 (the IDE opens the main checkout, which has an uncommitted `gradle/libs.versions.toml` change; no other file differs from git).

## How it was run, and why not headless
- The IntelliJ IDEA MCP server `idea` was reachable this time, so the inspection ran inside the already open IDE through `mcp__idea__lint_files` (`min_severity` default `warning`), which runs the project's active inspection profile on each file and returns problems. This is not `idea.sh inspect <project> <profile> <out> -format json`: no IDEA launcher exists under `/Applications` on this machine (`ls /Applications | grep -i -E 'idea|intellij'` is empty), so the headless command with a named profile could not be run or settled here. Consequence: the profile is the IDE's current one (not a committed profile file), the tool reports no inspection ids (the `category` column is the description with quoted names replaced by `X`), and the IDE version is not exposed by the tool.
- Read-only: no `apply_patch`, `rename_refactoring`, `reformat_file` or quick-fix was used; no Gradle was run. After the run `git status --short` shows only the pre-existing ` M gradle/libs.versions.toml`.
- Scope: 134 tracked non-test `.kt`/`.scala` files under `src/main` (excluding `examples/`), listed by `git ls-files`. The 2 files of `kettle-sbt-plugin` (Scala) came back `notAnalyzedReason: outside project content roots`, so they are not covered; the 5 `kettle-runtime` Scala files were analysed and reported nothing. `kettle-coroutines-runtime`, `kettle-mill-plugin` have no tracked main sources. `.kts` build scripts and `examples/` were not inspected.
- Raw output stays in the session scratchpad (not committed): `scratchpad/raw.json`. Reproducibility: the 134-file call was made twice (batched, then once in full); the findings are identical except two `ERROR` rows (`ClassFileEditor.kt:419`, `DirectBoxBridgeRuntimeBacking.kt:170`, "No value passed for parameter 'p1'") that appeared only in the batched run; both lines call a `() -> Unit` lambda, so they are recorded as dropped, not reproduced.
- Tooling: `185-tools/triage.py` (rule-based routing, 3 tests in `185-tools/test_triage.py`: `python3 -I -m unittest discover -s 185-tools`), regenerate with `python3 -I 185-tools/triage.py raw.json > 185-inspection.tsv` (the two non-reproduced rows were appended by hand).

## Counts (948 rows in `185-inspection.tsv`)
| module | ERROR | WARNING | WEAK WARNING | total |
|---|---|---|---|---|
| buildSrc | 0 | 1 | 0 | 1 |
| kettle-compiler-plugin | 0 | 8 | 5 | 13 |
| kettle-consumer | 0 | 1 | 0 | 1 |
| kettle-consumer-support | 0 | 1 | 0 | 1 |
| kettle-gradle-plugin | 0 | 0 | 3 | 3 |
| kettle-mapper | 0 | 4 | 6 | 10 |
| kettle-metadata-frontend | 0 | 12 | 9 | 21 |
| kettle-model | 0 | 0 | 50 | 50 |
| kettle-tasty-emitter | 420 | 376 | 13 | 809 |
| kettle-testkit | 33 | 2 | 3 | 38 |
| kettle-util | 0 | 0 | 1 | 1 |

Severity totals: 453 ERROR, 405 WARNING, 90 WEAK WARNING. Routing: 935 dropped, 10 to Phase 186, 3 to Phase 188, 0 to 187. Kinds: 210 dead-code, 6 duplicate, 732 other, 0 reinvented-wheel, 0 size.

## Triage
| group | rows | route | reason |
|---|---|---|---|
| unresolved references, unreachable code, cannot-infer, "too many arguments" (ClassPickler, NameTableWriter, Scala3TreePickler, StdlibSymbols, TastyFileWriter, TastyInspector, ScalaInterop, ScalaListInterop, TastyAttributionPass) | 582 | dropped | the IDE does not resolve the Scala 3 compiler/stdlib classes (`TastyFormat`, `TastyBuffer`, `Symbols`, `defn`); the files compile under Gradle, so this is IDE classpath noise (cause inferred from the names, not diagnosed) |
| unused members of the ASM facade (`emitter/asm/*`: AsmCode constants, ClassReader, ClassWriter, Type, visitors) | 205 | dropped | a complete typed wrapper; `git grep` finds no use outside `asm/` for the sampled members (ASM4, V1_1, V27, DUP_X2, FLOAD, visitEnum, readUTF8, newConstantDynamic, getArgumentCount); removal is a member-level CLEAN-01 decision for Phase 189, not dedup, wheels or split |
| constant/factory naming (`INT`, `NES`, `JAVA_OBJECT`) | 71 | dropped | deliberate; style, v0.30 |
| other style (square-bracket destructuring 20, interpolation, trailing comma, template) | 32 | dropped | style-only, v0.30 |
| KDoc "Cannot resolve link" | 31 | dropped | comment prose; Phase 190 |
| "Receiver parameter is never used" on `companion fun` | 6 | dropped | false positive: companion-block syntax |
| "Value class cannot have properties with backing fields" (QualifiedRef) | 5 | dropped | false positive: `companion { val ... }` |
| `registerScalafmtTasks` never used | 1 | dropped | false positive: called from root `build.gradle.kts` (`git grep`) |
| 2 non-reproduced errors | 2 | dropped | see above |
| duplicate fragments: NestedClassRouting 199/226 (6 lines), CaseClassRuntimeBacking 333 vs ModuleFacadeRuntimeBacking 847 (10 lines), ConsumerJarOracle 104/131 (4 lines) | 6 | 186 | real duplicates; ModuleFacade (and RuntimeBackingSpecBuilders) wait for #40/#42 per SLICE-MAP |
| `KotlinJarClassifier.indexOfBytes` parameter `needle` always `KOTLIN_METADATA_MARKER` | 1 | 186 | real redundant argument (source line 45 is its only caller) |
| unused imports `halotukozak.kettle.util.dot` (CompanionSynthesis:25), `Scala3ClassDef` (RuntimeBackingSpecBuilders:24, named only in KDoc/comments) | 2 | 186 | real dead imports |
| `standaloneNestedModuleSpecsFor` (RuntimeBackingSpecBuilders:513) | 1 | 186 | private forwarder, referenced only from KDoc |
| `ByteArray` in a data class (Scala3TreePickler:1516), destructuring name mismatch (1530, 2 rows) | 3 | 188 | belongs to the pickler split (188-01), which waits for #42/#52 |

Dropped-row check: 28 dropped rows, stratified over every dropped category (3 per category), were opened at their line in the source and read; all are style-only, KDoc, false positives or IDE-resolution noise as stated. This is a sample, not a review of all 935.

## What the inspection did not find
No reinvented wheel, no oversized function or file (the IDE has no size inspection; 185-01 METRICS.md covers size), and no cross-file duplicate beyond the six listed. The headless profile-file run remains open until a launcher is available.
