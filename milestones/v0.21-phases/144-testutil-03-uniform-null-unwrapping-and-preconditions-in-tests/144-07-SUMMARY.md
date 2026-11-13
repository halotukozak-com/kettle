# Phase 144 Plan 07 Summary: kettle-tasty-emitter null unwrapping and preconditions, batch 07

Test-side `!!`, `requireNotNull`, `?: error`, `check`, `require` and `error` in 24 kettle-tasty-emitter test and fixture files are now Kotest `shouldNotBeNull()` / `shouldBeInstanceOf` / `withClue` + matcher / `fail`; per-testcase parity is identical (436 tests, compare exit 0).

## What changed

Base commit both worktrees were cut from: 81c27636e91e26ab33ae29a24e95775a4d90ce89 (master moved to f1d13404 meanwhile; that commit touches only kettle-compiler-plugin, so the baselines stay valid).

Live inventory: 145 sites in 24 files (the plan listed 147; Phase 150 and the AstDecoder move changed it). All converted; none stays. `AstDecoder.kt` was edited at its new path `kettle-tasty-emitter/src/testFixtures/kotlin/dev/kettle/emitter/support/AstDecoder.kt` (1 site), not at the `src/test` path the plan lists.

| Construct | Replacement |
|-----------|-------------|
| `with(visitMethod(..)!!)`, `)!!,` / `)!!.visitEnd()` closing a call, `val mv = visitMethod(..)!!`, `accessFlagsOf(..)!!`, `hostBytes(..)!!` | `..).shouldNotBeNull()` |
| `spec.moduleInternalName!!`, `unit.objectDef!!`, `layout.section("..")!!`, `spec.library!!` | `.shouldNotBeNull()` at the same place |
| `requireNotNull(VarargOverloadDisambiguation.descriptorsOf(x))` (13) | `descriptorsOf(x).shouldNotBeNull()` |
| `check(result is BackingResult.Backed) { "expected Backed, got .." }` (about 45) | bare `result.shouldBeInstanceOf<BackingResult.Backed<T>>()` with the real payload type (`ModuleFacadeRuntimeBacking.Applied`, `RootBytesWithSkips`, `ByteArray`, `ValueClassRuntimeBacking.Applied`) |
| `check(.. is BackingResult.Skipped)`, `check(result is Ok / Skip)` | `result.shouldBeInstanceOf<..>()`; two Skipped sites whose message carries a reason keep it as `withClue("..")` |
| `check(result.success) { "reference compile failed:\n" + output }` (3) | `withClue(".." + result.output) { result.success.shouldBeTrue() }` |
| `check(ScalaOracle.scalaVersion == "3.9.0") { .. }` (4) | `withClue("unexpected -PscalaTestVersion") { ScalaOracle.scalaVersion shouldBe "3.9.0" }` |
| `?: error(msg)` (6) and `requireNotNull(x) { msg }` (2) | `withClue(msg) { x.shouldNotBeNull() }` |
| `else -> error(..)` | `else -> fail(..)` (TastyDumpFixture.parse, DirectBoxBridgeRuntimeBackingSpecTest stub) |
| other `check` / `require` (fixture shape checks, `javac` exit, `found`, `nameTableStart`, AstDecoder child end) | `withClue(..) { .. shouldHaveSize / shouldBe / shouldBeGreaterThan / shouldBeTrue }`, `shouldBeGreaterThanOrEqualTo` bare, AstDecoder with the lazy `withClue({ .. })` because it runs per decoded node |

Scripted rewrites (disclosed): one Python pass over the 23 `src/test` files for four proven shapes: `visitMethod(..)!!) {` to `.shouldNotBeNull()) {`, a line-initial `)!!,` / `)!!.visitEnd()` to `).shouldNotBeNull()`, `spec.moduleInternalName!!`, and the one-line `check(X is BackingResult.Backed|Skipped) { "expected .., got $X" }` with the type argument chosen from the `val X = Producer.apply(` line above; the pass printed NOPROD for nothing. Evidence: compile with 0 `e:` and the parity run. Everything else was edited by hand-written exact-text replacements (each asserted to match once).

## Evidence

| Module | Before (tests/fail/err/skip) | After | compare exit |
|--------|------------------------------|-------|--------------|
| kettle-tasty-emitter (46 class filters from `scope-tests.py`) | 436/0/0/0 | 436/0/0/0 | 0 |

Test counts are equal before and after (436 each, 436 cases lines) before trusting compare. Compile: `e:` 0 after; the normalised `w:` multiset gained no line (49 before, 48 after, all pre-existing ClassPicklerTest-style "unused return value" lines). Run with `--offline` and the external init script forcing scala3-library 3.9.0 on the testFixtures configurations.

## Residual

`residual.py` with the shared ledger and `144-07-keep.tsv`: `UNEXPLAINED 0`, `ASSUME 0` (the plan's files held no `assume*` call before either). `git grep '!!'` over the plan's files shows only one KDoc mention in `TastyDumpFixture.kt:29`. No `error(`, `check(`, `require(` or `requireNotNull(` call remains.

## Kept sites

None. `144-07-keep.tsv` holds only its header.

## Ledgers

- Boolean fallback: none.
- Type ledger (9 `==` / `!=` sites checked): `scalaVersion shouldBe "3.9.0"` (4, String against String), `lastDot > 0`, `exit shouldBe 0`, `nameTableStart >= 0`, `reader.currentAddr() shouldBe end` (Int against Int), `order.toSet() shouldBe scalaSources.keys` (Set<String> against Set<String>). One nullable-versus-non-null site: `spec.rootInternalName shouldNotBe spec.moduleInternalName` in `ValueClassRuntimeBackingSpecTest` (non-null NonEmptyString against NonEmptyString?); both are the same wrapper type and a null module name counts as "different", exactly as `!=` did, so no vacuous pass appears; the following `shouldNotBeNull()` still guards it.
- Exception-type sites examined: the module's test and testFixtures tree holds no `shouldThrow<IllegalStateException>`, `catch (e: ..)` or `runCatching` that wraps any converted helper (`ScalaExecFixtureSpec.parse`, `TastyDumpFixtureSpec.parse`, `JavaClassStub.compile`, `AstDecoder.decode`, `TastyDump.parse`); the two `runCatching` in testFixtures wrap `TastyFormat.astTagToString`, which holds no converted construct. Nothing kept.
- Smart-cast rebinds: `OperatorAliasRuntimeBackingSpecTest` `backed` (1, check message carried a reason so the cast would be lost outside `withClue`), `ValueClassErasureBridgeRuntimeBackingTest` `skipped` (1, same reason); every bare `shouldBeInstanceOf` statement smart-casts the local `val result` / `expected`.
- Name clashes found: `TastyDumpFixture.run` declares a local `fun fail(message)`; no `Nothing` conversion was needed inside `run`, the converted `else -> fail(..)` sits in `parse` where the Kotest import resolves (compile proves the type is `SourceKind`). `ScalaExecFixture` declares the same local `fail` and needed none.
- Production-source sites seen: none, no `src/main` file edited.
- Matchers used: Kotest `shouldNotBeNull` (about 100 sites plus the `withClue` ones), `shouldBeInstanceOf` (about 50), `withClue` (24), `shouldBeTrue` (6), `shouldBe` / `shouldNotBe` (8), `shouldHaveSize` (2, maps), `shouldNotBeEmpty` (2), `shouldBeGreaterThan` / `shouldBeGreaterThanOrEqualTo` (2), `fail` (2).

## Deferred: foreign-dirty

None; the main tree was clean at start and every migrated path was clean at commit time.

## Deviations

1. [Plan path drift] `AstDecoder.kt` edited under `src/testFixtures` (moved there by Phase 150), as instructed by the orchestrator.
2. Messages that merely restated values were dropped (`got $result`, scalaVersion value, `($order)`); messages with reasons or identities kept as clues.

## Unverified

- Failing-assertion render of the new `withClue` and matcher texts was not run (only the passing path is exercised).
- IDE inspections and full-module runs were not run (CI does that).
