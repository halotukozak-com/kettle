---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 18
subsystem: testing
tags: [kotest, junit, kettle-model]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 18: kettle-model batch (8 files) to Kotest matchers

All 233 JUnit assertion calls in 8 kettle-model test files are now Kotest matchers; the class-scoped before/after run is identical
(180 tests, 0 failures/errors/skipped) and the 52 return-value-checker warnings these files produced are gone.

## What changed

Files (under `kettle-model/src/test/kotlin/dev/kettle/model/`): `KettlePluginCoordinatesTest`, `intermediate/DataObjectRequireTest`,
`intermediate/InnerClassDeclTest`, `intermediate/KTypeRefTest`, `intermediate/KotlinDeclsTest`,
`intermediate/UnsupportedFeatureTest`, `scala3/JvmErasureTest`, `scala3/Scala3TreeTest`.

Shapes rewritten:
- `assertEquals(e, a)` to `a shouldBe e` (argument order kept as in the original, so three `starProjectionSubstitute` sites in
  `KTypeRefTest` read `KTypeRef(...) shouldBe starProjectionSubstitute(...)`: the call under test sits on the expected side, as it
  did in the original), `assertNull` to `shouldBeNull()`, `assertNotNull` to `shouldNotBeNull()` (3), `assertNotEquals` to
  `shouldNotBe` (1), `assertSame` to `shouldBeSameInstanceAs` (1), `assertThrows<T>` to `shouldThrow<T>` (46).
- `assertEquals(n, x.size)` to `x shouldHaveSize n` (6, all in Scala3TreeTest: `enumCases`, `annotations`, `nestedClasses`,
  `nestedObjects`).
- `DataObjectRequireTest`: `assertNotNull(exception.message)` plus `exception.message!!` became
  `val message = exception.message.shouldNotBeNull()` and the later check uses `message`; the `withClue` text is unchanged.
  The `outcome.fold(onSuccess = ...)` lambda now ends in `Unit`, mirroring its `onFailure` branch, because `shouldBe` returns its
  receiver and would otherwise change the inferred result type and trip the return-value checker on `fold`.
- Multi-line string concatenations that were an `assertEquals` operand (4 messages in KTypeRefTest and 3 in Scala3TreeTest) keep
  their original two-line `"..." +` layout under `message shouldBe`.
- Import blocks: Kotest imports added per file, JUnit assertion imports removed, kept in ASCII order (all eight blocks were already
  sorted except `KettlePluginCoordinatesTest`, whose JUnit import preceded the Kotest one).

Scripted-rewrite disclosure: a Python script (scratchpad, not committed) converted `assertEquals(e, a)`, `assertNull(x)` and
`assertThrows<T>` calls that start a line, by parsing balanced call arguments, flipping operands, collapsing multi-line operands to
one line when the result fits 120 columns (else `a shouldBe` + wrapped right operand), and parenthesising an operand only when its
top level contains `?:`, `==`, `&&`, `||`, `to`, `is`, `in`, `as`, a comparison or an infix call. Calls with a message, with an
argument count other than 2/1, or not at line start were left for hand edits (there were none besides the ones listed above). Shape
proof: full diff of `KTypeRefTest` read first (it exposed two script bugs, fixed before use: unstripped operand whitespace, and
parenthesising `+` operands although `+` binds tighter than an infix call), then the diffs of the other four scripted files read,
then compile and the unchanged parity run. A second script fixed import blocks.

## Evidence

- Both worktrees cut from master 7ff4d0d9e28ac034cab0fd084a7b167ea55ad9ea. Master advanced to 8570eb0e (plan 150-13 and 149 planning
  files); `git diff 7ff4d0d9 8570eb0e -- kettle-model` is empty and none of the 8 files changed, so the build is equivalent to
  one from current HEAD plus these edits.
- Scoped run (8 test classes via `scope-tests.py`, `--rerun-tasks --no-daemon`):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 180 | 0 | 0 | 0 |
| after | 180 | 0 | 0 | 0 |

  `test-counts.py compare` exit code 0, allowed additions 0.
- `:kettle-model:compileTestKotlin --rerun`: `e:` 0 before and 0 after; `w:` 52 before, 0 after (all 52 were `Unused return value of
  '<X>'. It was coerced to 'Unit' due to a functional parameter type.` on `assertThrows` lambdas; `shouldThrow` takes `() -> Any?`).
  No warning gained.
- Kotest inspectors were not used (no `all`/`any`/`none` predicate asserts in these files), so the RULES 12.1 measurement of the
  return-value checker and the inspector failure text was not taken here.

## Residual grep

`git grep` over the 8 files for JUnit assertion calls and imports (plan verify pattern, comments excluded): 0 hits. Kotlin's own
`assert(a != c) { ... }` in `KTypeRefTest` (line 70) is not a JUnit assertion and was left untouched. The dotted-infix finder lists
no site in these 8 files (its hits are the declarations in kettle-model testFixtures).

## Type ledger

150 `assertEquals`/`assertNotEquals` sites checked (per census: 6, 2, 1, 23, 23, 2, 18, 75). Sites whose static operand types differ,
all passing under Kotest at runtime (confirmed by the unchanged parity run) and none a vacuous `shouldNotBe`:
- nullable actual vs non-null expected: `valueClassUnderlying?.dottedName` (`NES?` vs `NES`, 2), `ref.packageName` (`NES?` vs `NES`),
  `error.message`/`e.message` (`String?` vs `String`, 7), `unit.moduleClassPath` (`String?` vs `String`, 4).
- nullable expected vs non-null actual: the three `starProjectionSubstitute` sites (`KTypeRef?` expected, `KTypeRef` actual).
- collection-literal expected (`[NES("x")]`, `[Scala3TypeRef.STRING]`, ...) against `List<...>` actuals: same element types, the
  receiver fixes `T`; compiled and passed.
- `NES` expected vs `NES` actual wherever a name or descriptor is compared; `.toString()` stays on the actual where the original
  compared a plain `String` (`ref.descriptor().toString() shouldBe "[".repeat(DEPTH) + "I"`).
- The one `assertNotEquals` (`KTypeRef.INT` vs `ref`, both `KTypeRef`): identical static types, not vacuous.
No numeric-width, `NonEmptyString` vs `String`, Set/List/Array or `Char` vs `Int` mismatch was found.

## Non-infix matchers

None. `shouldBeNull()` is zero-argument, dotted by rule.

## Matchers used from the catalogue

- `shouldHaveKind` (150-05): 2 sites (`DataObjectRequireTest` `decl`, `KotlinDeclsTest` `companion`), replacing
  `assertEquals(KDeclKind.OBJECT, x.kind)`; the parity run was repeated after this change (180/0/0/0, compare exit 0).
- Not applicable: UnsupportedFeature refusal-list matchers (150-02; `UnsupportedFeatureTest` builds one feature and checks `render()`
  text and constructor refusals) and Scala3 tree matchers (150-04; `Scala3TreeTest` asserts construction guards, type-ref fields
  and sizes, none of the signature/default-forward/JVM-owner shapes).

## Kept sites

None.

## Deferred: foreign-dirty

None of the 8 files was dirty in the main tree. Foreign-dirty paths seen at start and not touched:
`kettle-compiler-plugin/.../IrModuleExtractor.kt`, `ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`,
`kettle-tasty-emitter/.../Scala3ShapeGroundTruthTest.kt`, untracked `.planning/phases/149-*` content.

## Deviations

- The plan text expects some catalogue matchers; none fit (see above).
- Counts: the plan header says 233 calls; the file census lists 6+4+2+35+37+7+18+124 = 233, of which 3 are `assertNotNull`, 1
  `assertSame`, 1 `assertNotEquals` and 46 `assertThrows`; all are migrated.

## Unverified

- IDE inspections; the failure rendering of the new `withClue`/matcher texts (nothing was made to fail); full-module run of
  kettle-model (CI does that after the orchestrator pushes); a build of the combined tree with plan 150-13's edits (disjoint module).
- Inspector return-value-checker behaviour and failure text (no inspector used).
