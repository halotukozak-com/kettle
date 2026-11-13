---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 12
subsystem: testing
tags: [kotest, junit, kettle-mapper]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 12: kettle-mapper second-half batch (11 files) to Kotest matchers

All JUnit assertion calls in 11 kettle-mapper test files are now Kotest matchers; the class-scoped before/after run is identical
(187 tests, 0 failures/errors/skipped).

## What changed

Files (all under `kettle-mapper/src/test/kotlin/dev/kettle/mapper/`): `JvmAbiFactMappingTest`, `JvmErasureBoundsTest`,
`JvmNameAlternateMemberTest`, `KotlinToScala3MapperTest`, `NestedClassMappingTest`, `NestedObjectSealedChildTest`,
`OperatorAliasMappingTest`, `PermittedSubclassesPrecedenceTest`, `PlatformTypeAliasMappingTest`, `Scala3TypeMappingTest`,
`SealedMappingTest`.

Shapes rewritten:
- `assertEquals(e, a)` to `a shouldBe e` (argument order flipped), `assertNull(x)` to `x.shouldBeNull()`, `assertNotNull(x)` to
  `x.shouldNotBeNull()` (1), `assertNotEquals` to `shouldNotBe` (1), `assertThrows<T>` to `shouldThrow<T>` (2).
- `assertEquals(n, c.size)` to `c shouldHaveSize n` (8; all receivers are `List`).
- `assertTrue(a && b)` in `NestedClassMappingTest` split into `node.isTypeParameterRef.shouldBeTrue()` plus
  `node.simpleName.toString() shouldBe "TOuter"` (two checks, equivalent conjunction); `assertTrue(x == "Int")` to `shouldBe`;
  `assertTrue(reason.orEmpty().contains("Box"))` to `reason.shouldNotBeNull() shouldContain "Box"` (null still fails).
- Messages that carry a reason or identify a parameterised row are kept as `withClue(...) { ... }` (12 sites); messages that only
  printed the collection were dropped together with the `.size` form.
- Two refusal-count assertions use the 150-02 catalogue: `result.unsupported.shouldHaveRefusals(FBOUNDED_METHOD_TYPE_PARAMETER, 1)`
  (JvmErasureBoundsTest, replaces filter plus `.size` plus message) and `result.unsupported shouldHaveSingleRefusal
  SEALED_HIERARCHY_NOT_EMITTABLE` bound to `refusal` (PermittedSubclassesPrecedenceTest).

Scripted-rewrite disclosure: one Python rewrite (not committed; lives in the session scratchpad) converted `assertEquals(e, a)` and
`assertNull(x)` calls whose two operands are each single-line, wrapping an operand in parentheses only when its top level contains
an infix token. It skipped (and printed) every call with a message, a `.size` actual, multi-line operands, or a result over 120
columns; those 40 or so sites were hand edits via exact old/new text pairs. The shape was proven on `Scala3TypeMappingTest` first
(full diff read), then applied to the other ten files (full diff read), then proven by compile plus the unchanged parity run. A
second small script fixed the import blocks (added the Kotest imports each file uses, dropped the JUnit assertion imports, kept
the already-sorted order).

## Evidence

- Both worktrees were cut from master 1ad91e2bb67b42605e786fbc29bbddf4e7b05009. Master advanced to c29185f7 (150-11) while working;
  `git diff 1ad91e2b c29185f7` touches none of the 11 migrated files. The after side was compiled and run without the 150-11 edits
  (disjoint files); the combined tree was not rebuilt.
- Scoped run (11 test classes via `scope-tests.py`, `--rerun-tasks --no-daemon`):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 187 | 0 | 0 | 0 |
| after | 187 | 0 | 0 | 0 |

  `test-counts.py compare` exit code 0, allowed additions 0.
- `:kettle-mapper:compileTestKotlin` (`--rerun`): `e:` 0 before and 0 after; `w:` lines 5 before, 3 after (the two
  `Unused return value of 'toScala3' ... coerced to 'Unit'` warnings in Scala3TypeMappingTest disappeared with `shouldThrow`;
  no warning gained).

## Residual grep

`git grep` over the 11 files for JUnit assertion calls and imports (plan verify pattern): 0 hits. The dotted-infix finder listed one
site in these files (`.shouldHaveSingleRefusal(...)` in PermittedSubclassesPrecedenceTest) and it was rewritten to infix.

## Type ledger

181 lines matching `assertEquals(`/`assertNotEquals(` checked (179 `assertEquals`, 1 `assertNotEquals` per census, plus the
multi-line openers). Sites whose static operand types differ, all equal under Kotest at runtime (confirmed by the unchanged parity
run) and none a vacuous `shouldNotBe`:
- nullable actual vs non-null expected (many): `result.packageName`, `ref.owner!!.packageName`, `classDef.classParent`,
  `valDef.jvmFieldName`, `valDef.jvmGetterName`, `jvmMethodName`, `jvmOwnerInternalName` comparisons, `tableStakesValueClassUnderlying(...)`,
  `Scala3TypeMapping.unrepresentableReason` string comparison in PermittedSubclassesPrecedenceTest (`String?` vs `String`).
- `NES` expected vs `NES` actual everywhere a name or internal name is compared; `.toString()` stays on the actual where the original
  compared a plain `String` list (`methods.map { it.name.toString() } shouldBe listOf("invoke", ...)`).
- `Set<NES>` actual (`builtinNames`, `primitiveArrayNames`) vs `MutableSet<NES>` expected built by `mapTo(mutableSetOf())`.
- The one `assertNotEquals` (`objectDef.simpleName` vs `NES("Companion")`): both `NES`, identical static types, not vacuous.
No numeric-width, `NonEmptyString` vs `String`, Set/List/Array or `Char` vs `Int` mismatch was found.

## Non-infix matchers

None. `shouldHaveRefusals(construct, 1)` is a two-argument call and stays dotted by rule.

## Matchers used from the catalogue

- `shouldHaveRefusals` (150-02): 1 site (JvmErasureBoundsTest).
- `shouldHaveSingleRefusal` (150-02): 1 site (PermittedSubclassesPrecedenceTest).
- Not applicable: Scala3 tree matchers (150-04); these tests assert on `Scala3TypeRef`, annotations, names and parents, not on
  parameter-type, return-type or default-forward shapes.
- `shouldHaveConstruct` was not used: the 4 `assertEquals(CONSTRUCT, <x>.construct)` sites (NestedClassMappingTest,
  NestedObjectSealedChildTest, PlatformTypeAliasMappingTest, OperatorAliasMappingTest) became `shouldBe` on the already-selected
  refusal (`result.unsupported.single().construct shouldBe ...` or a bound `refusal`/`unsupported` variable), which keeps the exact
  original assertion; `shouldHaveSingleRefusal` would only require one refusal with that construct, which is weaker than
  `single()` over all refusals.

## Kept sites

None.

## Deferred: foreign-dirty

None of the 11 files was dirty in the main tree. Foreign-dirty paths seen at start and not touched:
`kettle-compiler-plugin/.../IrModuleExtractor.kt`, `ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`,
`kettle-tasty-emitter/.../Scala3ShapeGroundTruthTest.kt`, untracked `.planning/phases/149-*/149-RESIDUAL.md`.

## Deviations

- No Kotest inspector (`forAll`/`forAny`...) was used in these files, so the return-value-checker and failure-text measurement
  requested by RULES 12.1 was not taken here.
- `assertTrue` appeared in two files (NestedClassMappingTest, Scala3TypeMappingTest) although the census counted 0; all 4 sites
  were migrated (see above) because the plan's residual grep covers `assertTrue`.
- The plan frontmatter lists baseline names `.before.totals`/`.before.cases`/`.after.totals`/`.after.cases`; those four files are
  committed.

## Unverified

- IDE inspections; the failure rendering of the new `withClue`/matcher texts (nothing was made to fail); full-module runs of
  kettle-mapper (CI does that after the orchestrator pushes); a build of the combined tree with the 150-11 edits.
