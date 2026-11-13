---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 13
subsystem: testing
tags: [kotest, matchers, kettle-mapper, junit-removal]
requires: ["150-01", "150-02", "150-03", "150-04", "150-05", "150-06"]
provides:
  - 5 kettle-mapper test files free of JUnit assertion calls
key-files:
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/TypeAliasMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/UnsupportedFeatureRegistryTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/VarargMappingTest.kt
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 13: kettle-mapper batch (last part) Summary

All 113 JUnit assertion calls (assertEquals 109, assertNotEquals 1, assertNull 3) in the 5 planned kettle-mapper test files are
Kotest matchers or catalogue matchers from 150-02; the class-scoped per-testcase parity run is identical (89 tests, compare exit 0).

## What changed

- 5 files migrated (the frozen list, none skipped). JUnit assertion imports dropped, Kotest imports inserted at their sorted
  position (no pre-existing import moved).
- Mapping: `assertEquals(e, a)` to `a shouldBe e`; `assertEquals(n, c.size)` to `c shouldHaveSize n`; message-carrying calls to
  `withClue("msg") { ... }` with the message kept verbatim (4 sites: two in `pairNamed`, one in SuspendMappingTest, one in
  ValueClassMappingTest); `assertNull(x)` to `x.shouldBeNull()`; `assertNotEquals(u, a, msg)` to
  `withClue(msg) { a shouldNotBe u }`.
- Multi-line `assertEquals(` operand chains (`method.suspendClause\n?.param\n?.name\n?.toString()`) were joined onto one line
  where the result stays within 120 columns; the long NES reason in ValueClassMappingTest keeps its wrapped form.

### Matchers used from the catalogue (150-02)

| Matcher | Sites | Where |
|---------|-------|-------|
| `shouldHaveConstruct` | 9 | SuspendMappingTest 3, TypeAliasMappingTest 3 (one chained second call on the same refusal), UnsupportedFeatureRegistryTest 3 (`result.unsupported.single() shouldHaveConstruct X`) |
| `shouldBeLocatedAt` | 3 | TypeAliasMappingTest 2, UnsupportedFeatureRegistryTest 1 |

Not used: `shouldHaveSingleRefusal`, `shouldHaveRefusals`, `shouldHaveNoRefusals`. Per the 150-11 note, every `unsupported` list
here is the unfiltered list, so `unsupported shouldHaveSize 1` plus `single() shouldHaveConstruct X` was kept (the pairing is
as strong as the original; `shouldHaveSingleRefusal` would accept an extra refusal of another construct). The Scala3 tree
matchers of 150-04 have no matching block in these files.

One site stayed `refusal.construct shouldBe Scala3TypeMapping.unrepresentableConstruct(target)`: that function returns
`UnsupportedConstruct?`, and `shouldHaveConstruct` takes a non-null construct (compile error), so the nullable-vs-non-null
comparison is kept as the original asserted it.

### Scripted rewrite disclosure

- Scratch tool `mig13.py` (not committed), shapes: statement-level two-argument `assertEquals(expected, actual)` to
  `actual shouldBe expected`; `assertEquals(<digits>, <expr>.size)` to `<expr> shouldHaveSize <n>`; three-argument
  `assertEquals` / `assertNotEquals` to `withClue(msg) { ... }`; single-argument `assertNull`; import adjustment. Operands copied
  verbatim; skipped `true/false/null` expectations (none occurred). It also parenthesises operands with top-level infix tokens
  (never triggered in this batch).
- Evidence: module test compile with zero `e:`, the per-testcase parity run below, and a read of the full diff. One defect was
  found by reading the diff, not by the compiler: the line-collapsing pass turned the wrapped
  `NES("..." + "...",)` operand into a one-line `NES( "..." + "...", )` (valid Kotlin, wrong formatting); fixed by hand
  before any run. The domain-matcher substitutions, the 120-column re-wraps and the `TypeAliasMappingTest` nullable case were
  hand edits.
- Run discipline: the first background before-run was started with an empty `FILTERS` because zsh did not split the file list;
  it was killed before it reached the test task and restarted from a bash script. The first after-run had the same zsh
  problem (ran no matching filter: 17 tests, compare exit 1) and was discarded; the committed snapshot is from the bash rerun.

## Evidence

- Both worktrees cut from master c29185f7 (`git rev-parse HEAD`). Master advanced to 7ff4d0d9 (plan 150-12 and a compiler-plugin
  commit) while working; `git diff c29185f7 HEAD -- kettle-mapper kettle-model kettle-util` touches only 150-12's own kettle-mapper
  test files (none of this plan's 5 files, no production or fixture source), so the result equals HEAD plus this plan's changes.
- Scoped run (5 classes, `scope-tests.py`, `--rerun-tasks --no-daemon`):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 89 | 0 | 0 | 0 |
| after | 89 | 0 | 0 | 0 |

  `test-counts.py compare` exit code 0, allowed additions 0.
- Compile (`:kettle-mapper:compileTestKotlin --rerun`): `e:` 0 before, 0 after; normalised `w:` multiset 4 lines before, 4 after,
  identical (Scala3TypeMappingTest `toScala3` twice, SuspendMappingTest `pairNamed` twice, all pre-existing and not touched here).
- Baselines: `150-baselines/kettle-mapper-150-13.{before,after}.{totals,cases}`.

## Residual grep

`git grep -E` for JUnit assertion calls, `org.junit.jupiter.api.(Assertions|assert*|fail)` imports and `Assertions.` qualifiers
over the 5 files (comments excluded): 0 hits. The dotted-infix finder lists no hit in these 5 files.

## Type ledger

109 `assertEquals` sites and 1 `assertNotEquals` site checked. Sites where the static types differ, all recorded, none vacuous:
- Nullable actual versus non-null expected: `method.suspendClause?.param?.type shouldBe Scala3TypeRef...`,
  `method.suspendClause?.param?.name?.toString() shouldBe $$"$completion"`, `method.receiverParam?.name?.toString() shouldBe "self"`,
  `method.receiverParam?.type shouldBe ...` (SuspendMappingTest, about 12 sites); all pass in the parity run.
- `refusal.construct` (`UnsupportedConstruct`) versus `Scala3TypeMapping.unrepresentableConstruct(target)` (`UnsupportedConstruct?`):
  kept as `shouldBe`.
- `assertNotEquals(plainKey, suspendKey, msg)`: both operands are `jvmOverloadKey` (same NES type); written
  `suspendKey shouldNotBe plainKey`, no conversion needed. `plainDef.jvmOverloadKey` versus `NES(...)`: same type.
- `directBridgeParamIndices shouldBe setOf(0)`: `Set<Int>` both sides. `refusal.reason.toString()` versus `String` reasons:
  String both sides; `collision.reason` versus `NES(...)`: NES both sides.
No `Set`/`List`/`Array` mismatch, no `Char` versus `Int`, no `NES` versus `String` mismatch.

## Non-infix matchers

None. The only dot-form calls are zero-argument `shouldBeNull()` / `shouldBeEmpty()`.

## Kept sites

None.

## Inspectors

Not used in this batch; the return-value-checker and failure-message measurement for inspectors was therefore not made.

## Deferred: foreign-dirty

None. None of the 5 files was dirty in the main tree at start or at commit time (dirty at start: kettle-compiler-plugin
IrModuleExtractor.kt and two ProbeTests, kettle-tasty-emitter Scala3ShapeGroundTruthTest.kt, plus untracked 149 planning
content; all outside this plan).

## Deviations

- Plan text expected `shouldHaveSingleRefusal` / `shouldHaveRefusals` candidates; not applicable for the reason above.

## Unverified

- IDE inspections.
- A failing-assertion render of the new `withClue` / `shouldHaveConstruct` / `shouldBeLocatedAt` texts (no failure provoked).
- Full kettle-mapper suite (only the 5 affected classes were run; CI runs the rest).
