# Phase 144 Plan 14 Summary: kettle-testkit null unwrapping and preconditions, batch 14

Test-side `!!`, `requireNotNull`, `?: error`, `check` and `require` in 25 kettle-testkit consumer test files are now Kotest `shouldNotBeNull()` / `withClue` / `shouldBeEmpty` / `shouldNotBeEmpty` / `shouldHaveSize` / `shouldBe`; per-testcase parity is identical (210 tests).

## What changed

Base commit both worktrees were cut from: f221d3ef7cd7e375fcabbaef35603e0a0ef14ecd (master did not move during the plan).

Live inventory at that base: 60 sites in 25 files by kind: bang 5, reqnn 9, check 12, require 2, error 32 (all `?: error`) (the plan said 61; `DerivedJarAssemblyTest` had lost one `!!` to Phase 150). All were converted; none stays.

| Construct | Replacement |
|-----------|-------------|
| `System.getProperty(..) ?: error("... is not set ...")` and the `(.. ?: error(..)).split(..)` file-list form | `withClue("..." verbatim) { System.getProperty(..).shouldNotBeNull() }` |
| `files.singleOrNull { .. } ?: error("expected exactly one ..: $files")` and the `java.class.path` / `candidates` variants | `withClue({ "..: $files" }) { ..singleOrNull { .. }.shouldNotBeNull() }` (lazy, message interpolates a list) |
| `getBytes(..)!!`, `requireNotNull(getBytes(..))`, `requireNotNull(entryBytes(..))` (value used) | `.shouldNotBeNull()` |
| `requireNotNull(entryBytes(..)) { "$name missing .." }` | `withClue("$name missing ..") { entryBytes(..).shouldNotBeNull() }` |
| `?: error(..)` on `metadataAnnotation()`, `functions.firstOrNull`, `entries[..]`, `getBytes(..)`, `sections(..).firstOrNull`, the `needle` search | `withClue(..) { ..shouldNotBeNull() }` (lazy where the message interpolates) |
| `requireNotNull(System.getProperty(p)) { "$p is not set .." }` (DeriveWithEvidence) | `withClue({ .. }) { System.getProperty(p).shouldNotBeNull() }` |
| `check(x.diagnostics.isEmpty()) { "..: $list" }`, `check(d.skipped.isEmpty())`, `check(mapped.unsupported.isEmpty())` | `withClue({ "..: $list" }) { list.shouldBeEmpty() }` |
| `check(ScalaOracle.scalaVersion == "3.9.0") { "unexpected Scala version .. -- possible matrix-leg mix-up" }` | `withClue("possible matrix-leg mix-up") { ScalaOracle.scalaVersion shouldBe "3.9.0" }` (the value restating part of the message is dropped, the reason stays) |
| `check(asts.bytes.isNotEmpty()) { .. }` | `withClue(..) { asts.bytes.shouldNotBeEmpty() }` |
| `check(Files.walk(work).use { anyMatch { .. } }) { "emitter wrote no sidecar .." }` | collect the sidecars into a list, `withClue({ .. }) { sidecars.shouldNotBeEmpty() }` |
| `require(needle.size == replacement.size)` | `needle shouldHaveSize replacement.size` |
| `require(entries.isNotEmpty()) { .. }` (Map) | `withClue({ .. }) { entries.shouldNotBeEmpty() }` (`io.kotest.matchers.maps`) |
| `if (t is InvocationTargetException && t.cause != null) t.cause!! else t` | `(t as? InvocationTargetException)?.cause ?: t` (a fallback, not an assertion; `cause` is an open property so no smart cast was possible) |
| `.maxByOrNull { .. }!!` (CollisionClasspathHelpers) | `.shouldNotBeNull()` |

No scripted rewrite beyond a Python helper that applied each exact-text replacement once (asserting a single match) and inserted imports in order; every edit was written by hand and proven by compile plus the parity run.

## Evidence

| Module | Before (tests/fail/err/skip) | After | compare exit |
|--------|------------------------------|-------|--------------|
| kettle-testkit (66 classes selected, 210 tests) | 210/0/0/0 | 210/0/0/0 | 0 |

Compile: `e:` 0 before and after; `w:` multiset identical (5 pre-existing `Unused return value of 'fold'`, only line numbers shifted by the import additions in CompanionFixtureTest and DefaultBridgeFixtureTest). Run with `--offline` and the external init script forcing scala3-library 3.9.0 for the testFixtures configurations.

## Residual

`residual.py` with the shared ledger and `144-14-keep.tsv`: `UNEXPLAINED 0` (60 before). `ASSUME 1` before and after. `git grep '!!'` and `git grep -E '\b(error|check|require|requireNotNull)\('` on the plan's files show nothing.

## Kept sites

None. `144-14-keep.tsv` holds only its header.

## Ledgers

- Boolean fallback: none.
- Type ledger: 2 `==` conditions checked (`ScalaOracle.scalaVersion == "3.9.0"`, both `String`) plus `needle.size == replacement.size` (both `Int`); no mismatched-type site found.
- Exception-type sites examined: the rewrap blocks `catch (e: IllegalStateException)` in `ConsumerJarProofTest:115`, `DerivedJarSubstitutionTest:101`, `ExtensionOperatorAliasProofTest:85` and `if (e is IllegalStateException)` in `CorruptedClassfileFixtureTest:171` wrap only `ConsumerJarOracle.assertRoundTrips` / `runCatching { assertRoundTrips }` calls; none of the converted constructs sits inside them, and the survey already cleared the rewraps (an `AssertionFailedError` passes through and fails the test either way). `runCatching` in `DeriveWithEvidence.deriveWithEvidence` and `CorruptedClassfileFixtureTest` catches `Throwable` and wraps only the derive / oracle call. `DerivedTastyLoadSweep.sweep` and `DerivedTastyInspector.astsLastByte` have no `shouldThrow`, `catch (Exception)` or `runCatching` caller. No site is EXCEPTION-TYPE.
- Smart-cast rebinds: none needed; every unwrapped value is bound at first use (`val bytes = ...shouldNotBeNull()`), no later use relied on a `!!`.
- Name clashes: none (no member `fail`, `check`, `require` or `error` in these files).
- Production-source sites seen: none, no `src/main` file edited.
- Matchers used: Kotest `shouldNotBeNull`, `withClue`, `shouldBeEmpty`, `shouldNotBeEmpty` (one from `maps`), `shouldHaveSize` (on `ByteArray`), `shouldBe`.

## Deferred: foreign-dirty

None; the main tree was clean at start and every migrated path was clean at commit time.

## Deviations

- Plan count was 61 sites, live inventory 60 (Phase 150 drift in `DerivedJarAssemblyTest`, already reported in the drift report).
- `check(Files.walk(..).anyMatch { .. })` was restructured to collect the matching paths first; the assertion (at least one `.kettle-backing` file) is the same, only the evaluation is no longer short-circuiting.

## Unverified

- Failing-assertion render of the new `withClue` and matcher texts was not run (only the passing path is exercised).
- IDE inspections and full-module runs were not run (CI does that).
