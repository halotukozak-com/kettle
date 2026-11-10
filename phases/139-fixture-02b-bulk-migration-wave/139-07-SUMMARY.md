---
phase: 139-fixture-02b-bulk-migration-wave
plan: 07
subsystem: kettle-compiler-plugin tests
tags: [fixtures, plugin-derive, FIXTURE-02b]
requirements: [FIXTURE-02b]
key-files:
  created: [kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/{inner,nullable,typealias,funiface,funreceiver,functype,methodbody,unsupportedskip,toplevel,internalvis}-*]
  modified: [MethodBodyAcceptanceTest, UnsupportedFeatureSkipAcceptanceTest, TopLevelAndObjectAcceptanceTest]
  deleted: [InnerClassAcceptanceTest, NullableTypeAcceptanceTest, TypeAliasAcceptanceTest, FunInterfaceAcceptanceTest, FunctionLiteralWithReceiverAcceptanceTest, FunctionTypeAcceptanceTest, InternalVisibilityAcceptanceTest]
---

# Phase 139 Plan 07: Functions, nested classes and visibility to plugin-derive fixtures

36 folder fixtures replace 35 embedded-compile tests (34 migrated, 1 split; one internalvis test and one toplevel test yield 2 and 1 folders respectively) across 10 classes; 7 classes were fully migrated and their
files deleted, 3 keep derive-only tests. `manifest_check.py --final` (floor rev honoured): `MANIFEST CHECK OK
rows=38 waivers=1`. Parity: `removed=34 added=36 fail_to_pass=0 unexplained=0`.

Commits: `76ec8912` (task 1, 17 folders; its body wrongly says 19), `1960b31d` (task 2, 19 folders), plus the
docs commit for this summary.

Validation: worktree run `factory 188/188 + MethodBodyAcceptanceTest 1 + UnsupportedFeatureSkipAcceptanceTest 2 +
TopLevelAndObjectAcceptanceTest 1 = 192/192 PASSED` (`BUILD SUCCESSFUL in 24m 23s`). The 36 fixtures of this plan
are among the 188 factory cases.

## Mapping (old class#test -> folder(s) -> expect)

| Old test | Folder(s) | expect | Restored checks |
|---|---|---|---|
| InnerClass#a Scala consumer constructs a Kotlin inner class... | inner-a-scala-consumer-constructs-a-kotlin-inner | success (`L:5`) | W+S |
| #two inner instances of two different outers | inner-two-inner-instances-of-two-different-outers-do | success (`A:1\|B:2`) | W+S |
| #omitting the outer instance is a compile-time error | inner-omitting-the-outer-instance-is-a-compile-time | compile-error (`Required: kettle.sample.Outer`, scalaOptions blank) | W+S |
| #a sibling declaration in the same file | inner-a-sibling-declaration-in-the-same-file-is | success (`sibling:x`) | W+S |
| NullableType#passing null where Kotlin expects a nullable String | nullable-passing-null-where-kotlin-expects-a-nullable | success (`hello nobody`) | W+S |
| #a Kotlin function returning a nullable type | nullable-a-kotlin-function-returning-a-nullable-type | success (`null,4`) | W+S |
| #a nullable Int return boxes | nullable-a-nullable-int-return-boxes-to-a-real-java-lang | success (`java.lang.Integer`) | W+S |
| #passing null where Kotlin expects a NON-nullable String | nullable-passing-null-where-kotlin-expects-a-non | runtime-error (`java.lang.NullPointerException: Parameter specified as non-null is null: method kettle.sample.NullableKt.greetNonNull`) | W+S |
| TypeAlias#monomorphic typealias | typealias-a-monomorphic-typealias-is-nameable-in-a | success (`11`) | W+S |
| #Mirror derivation resolves through the alias | typealias-mirror-derivation-resolves-through-the-alias | success (`5`) | W+S |
| #pattern matching resolves through the alias | typealias-pattern-matching-resolves-through-the-alias | success (`8`) | W+S |
| #function-type alias | typealias-a-function-type-alias-is-usable-from-scala-as | success (`n=3`) | W+S |
| FunInterface#top-level function | funiface-a-top-level-function-taking-a-fun-interface-is | success (`10`) | W+S |
| #instance method | funiface-an-instance-method-taking-a-fun-interface-is | success (`105`) | W+S |
| #explicit anonymous class | funiface-an-explicit-anonymous-class-instance-of-the-fun | success (`4`) | W+S |
| FunctionLiteralWithReceiver#Unit-returning | funreceiver-a-kotlin-function-taking-a-receiver-scoped-unit | success (`hi`) | W+S |
| #value-returning | funreceiver-a-kotlin-function-taking-a-receiver-scoped | success (`13`) | W+S |
| FunctionType#top-level function | functype-a-top-level-function-taking-a-kotlin-function | success (`5`) | W |
| #List after mapping | functype-a-top-level-function-returning-a-list-after | success (`2,4,6`) | W |
| #instance method | functype-an-instance-method-taking-a-kotlin-function | success (`30`) | W |
| #function returning a function type | functype-a-function-returning-a-kotlin-function-type-is | success (`15`) | W |
| MethodBody#a Kotlin class with a control-flow method body compiles... | stays-derive-only (no compile call; W and Calc.tasty assertions stay in Kotlin) | - | - |
| #consumer typechecks under -Werror | methodbody-a-scala-3-consumer-of-the-control-flow-method | compile-success | - |
| #caller EXECUTES the if-call | methodbody-the-scala-3-caller-executes-the-kotlin-if-call | success (`positive\|zero\|negative:-3`, scalaOptions blank as the original passed no options) | - |
| #reads classify's return type | methodbody-the-scala-3-caller-genuinely-reads-classify-s | compile-error (`(new kettle.sample.Calc).classify(5)`, scalaOptions blank) | - |
| #method Kettle never emitted | methodbody-a-method-kettle-never-emitted-is-genuinely-not | compile-error (`value classifyMissing is not a member of kettle.sample.Calc`, scalaOptions blank) | - |
| UnsupportedFeatureSkip#module compiles... / #located warning | stays-derive-only (unchanged) | - | - |
| #a real scala 3 consumer can still use the supported declaration | unsupportedskip-a-real-scala-3-consumer-can-still-use-the | success (`42`) | - |
| TopLevelAndObject#top-level function and property | toplevel-a-kotlin-top-level-function-and-property-are | compile-success | W + files (`Tops$package.tasty`, `Tops$package.class`, `TopsKt.class`) |
| #function the facade never declared | toplevel-a-function-the-dollar-package-facade-never | compile-error (`Not found: neverDeclaredTopFun`, scalaOptions blank) | - (waiver, see below) |
| #a Kotlin object is a Scala 3 object (split) | toplevel-a-kotlin-object-is-a-scala-3-object; Kotlin test keeps W, files and TastyInspector halves without a compile call | compile-success | W + files (`Solo.tasty`, `Solo$.class`) |
| #companion object | toplevel-a-kotlin-companion-object-is-the-companion-of | compile-success | files (`Config.tasty`, `Config$.class` present, `Config$.tasty` absent) |
| #the generated tasty is really read | toplevel-the-generated-tasty-is-really-read-not-silently | compile-error (`value neverDeclared is not a member of object kettle.sample.Solo`, scalaOptions blank) | - |
| InternalVisibility#public and internal top-level function | internalvis-a-public-top-level-function-and-an-internal-top | success (`public:internal-value`) | - |
| #consumer cannot reference the internal function | internalvis-a-scala-consumer-cannot-reference-the-internal | compile-error (`value internalFun is not a member of kettle.sample`, scalaOptions blank) | W+S |
| #internal top-level class absent | internalvis-an-internal-top-level-class-is-genuinely-absent | compile-error (`value x is not a member of kettle.sample.InternalWidget`, scalaOptions blank) | W+S |
| #internal member of a public class | internalvis-an-internal-member-of-a-public-class-is-a (success `widget:internal-method`) and -b (compile-error `value internalMethod is not a member of kettle.sample.Widget`, scalaOptions blank) | success / compile-error | W+S on both |

## Counts
- 38 manifest rows: 34 migrated, 1 split, 3 stays-derive-only. 36 folders created; 36 new PASS factory cases.
- FAIL -> PASS in place: 0. The 12 BEFORE FAILs of these classes (the collapsed-Scala E018 family) were all removed
  with their tests and are replaced by PASS fixtures: inner x2, nullable x2, typealias x2, funiface x2, functype x2,
  methodbody x2 (the consumer-typecheck and execution tests), internalvis x1 (the public-member test).
- Waivers used: 1.

## Waivers and disclosures
- `REREAD-NOT-IN-ORIGINAL:files` on `TopLevelAndObject#a function the dollar-package facade never declared`: the
  planner floor had `files`, but the original (HEAD lines 134-139) asserts only `bad.success == false` and
  `errorCount >= 1`; no emitted-file assertion exists there.
- Lost with no runner key: `TopLevelAndObject#top-level function and property` also asserted that the consumer
  SOURCE never names `TopsKt` or `Tops$package`. The fixture consumer file is static and names neither, so the
  property holds by construction; the check itself is not enforced (recorded in the manifest note).
- Stricter than the original: negative-compile fixtures pin a real scalac message (the originals asserted failure and
  `errorCount >= 1`, or a loose `contains`); `nullable-passing-null-...-non` pins `NullPointerException` where the
  original accepted NPE or IAE. `InternalVisibility#internal top-level class` message is `value x is not a member of
  kettle.sample.InternalWidget`: the class itself still resolves through Java interop from the untouched `.class`,
  only its TASTY-declared member is absent; the original asserted only that compilation fails.
- Literal check: every success fixture was written with the original assertion literal and passed on the first run,
  so each `expected.check` equals the original literal (no mismatch found). Negative/runtime-error checks were
  PLACEHOLDER-first and pasted from the real diagnostic.
- Scalac options: originals without `options =` carry `scalaOptions=` (blank): inner omit, methodbody exec and both
  negatives, toplevel negatives (102, 227), internalvis negatives (121, 149, 172-b). `-Werror` kept elsewhere.
- Additions beyond the original: `internalvis-...-a` carries W+S although the original asserted them only in the
  negative half of the same test (same emitted fixture; needed because the manifest applies one group to both folders).
- Dual-outcome originals: none. Real scalac internal-assertion crash site: none (`expect=crash` still unexercised).
- Scala was recovered from `git show 0c221ed1` for the E018 classes and written with braces; a whitespace-insensitive
  comparison showed no semantic edit between 0c221ed1 and HEAD in any of the 10 classes other than the collapse.
- Commit-body slip: commit `76ec8912` says 19 folders; it actually adds 17 (inner 4, nullable 4, typealias 4, funiface 3,
  funreceiver 2). `1960b31d` adds the other 19 (functype 4, methodbody 4, unsupportedskip 1, toplevel 5, internalvis 5).

## Residue and kept-in-Kotlin
- Residue (remaining `ScalaOracle.compile(` sites for Phase 140's exception list): none. All ten classes now have zero
  compile sites.
- Stays in Kotlin without a compile call: `MethodBodyAcceptanceTest#a Kotlin class with a control-flow method body
  compiles through the real plugin with no Kettle diagnostics`; `UnsupportedFeatureSkipAcceptanceTest#the module compiles
  and the supported declaration still emits tasty` and `#the unsupported declaration produces a located, categorised
  warning`; `TopLevelAndObjectAcceptanceTest#a Kotlin object is a Scala 3 object` (W, files, TastyInspector declared names).

## Foreign dirty files observed
At start the main tree had 75 modified or staged entries by others (IDE edits in buildSrc, docs/FEATURE_PARITY.md,
kettle-compiler-plugin/src/main, kettle-mapper, kettle-consumer, kettle-gradle-plugin and many tests; staged
`buildSrc/settings.gradle.kts`); the snapshot is in the session scratchpad (`main-status-before.txt`). None touched
this plan's owned paths. At landing time `git status` of the main tree was clean (those entries had been committed or
cleaned by others in between), so every owned main-tree path was refreshed from HEAD.

## Commands
- `./gradlew :kettle-compiler-plugin:test --rerun --continue --console=plain --tests PluginDeriveFixtureFactoryTest`
  (first run, 9 expected PLACEHOLDER failures, 20m 59s), then the same with `--tests MethodBodyAcceptanceTest
  --tests UnsupportedFeatureSkipAcceptanceTest --tests TopLevelAndObjectAcceptanceTest` (BUILD SUCCESSFUL, 24m 23s;
  slow because other agents shared the machine). Deleted classes cannot be named in `--tests`, so they were omitted.
- `manifest_check.py --final --floor-rev 7248aca7` -> `MANIFEST CHECK OK rows=38 waivers=1`.
- `cases.py | sort` then `parity_diff.py` -> `removed=34 added=36 fail_to_pass=0 unexplained=0`.

## Self-Check: PASSED
Commits 76ec8912 and 1960b31d on master touch only owned paths; main-tree owned paths equal HEAD.
