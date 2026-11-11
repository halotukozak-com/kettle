# Phase 143 Plan 25: Closing verification and last deferred-file migration Summary

The five files deferred as foreign-dirty by 143-02/143-03 (108 `assertTrue`/`assertFalse` sites in kettle-model and
kettle-metadata-frontend) became named Kotest matchers, and the phase closing evidence (repo-wide re-grep, parity
table, Scala keep group, coroutines pin) is in `143-VERIFICATION.md`.

## What changed

- kettle-metadata-frontend: ClassifierRefNormalizationTest (9), DataEnumSealedExtractionTest (5),
  MetadataMemberExtractionTest (18).
- kettle-model: DataObjectRequireTest (4), InnerClassDeclTest (3), Scala3TreeTest (66).
- Shapes: `x.isEmpty()` to `shouldBeEmpty()`; `"lit" in s` to `s shouldContain "lit"`; `a is T` to
  `a.shouldBeInstanceOf<T>()`; `a != null` to `shouldNotBeNull()`; `a?.b == true` to `shouldBe true`;
  `a == b` (assertFalse) to `shouldNotBe`; plain Booleans to `shouldBeTrue()`/`shouldBeFalse()`; messages kept verbatim in
  `withClue`.
- Method: a throwaway scripted rewrite (scratchpad, not committed) restricted to those shapes, with every
  non-matching call left for hand edit (6 multi-line/complex sites done by hand); full diff reviewed, compile clean,
  per-case before/after parity proves behavior.
- Hand fixes after the first run: `decl.isOverride` lost its smart cast inside `withClue` (compile error, now
  `decl!!.isOverride`); a `Result.fold` lambda started returning a value (now ends with `Unit`); a cast made
  redundant by `shouldBeInstanceOf` smart cast removed.

## Evidence

Untouched HEAD worktree vs edited worktree, `--no-daemon --no-build-cache --rerun-tasks`:

| module | before | after | compare |
|---|---|---|---|
| kettle-model | 178/0/0/0 | 178/0/0/0 | exit 0 |
| kettle-metadata-frontend | 152/0/0/0 | 152/0/0/0 | exit 0 |
| kettle-coroutines-runtime (Scala, re-run for `.after`) | 15/0/0/0 | 15/0/0/0 | exit 0 |

The committed kettle-model baseline (180) is stale relative to HEAD (see 143-VERIFICATION.md note). Artifacts:
`143-baselines/kettle-model-143-25.*`, `kettle-metadata-frontend-143-25.*`, `kettle-coroutines-runtime.after.*`.

## Kept-sites ledger

Empty for `.kt`. The 9 `.scala` files (37 sites) are kept with reason (see 143-VERIFICATION.md section 2).

## Deviations from Plan

- Precondition waiver (orchestrator decision): Phase 142 gate waived.
- Plan expected deferred files to be "migrated if now clean in the main tree": all six test files were clean in the main
  tree (`git status` showed only main-code `KotlinDecls.kt`/`Scala3Tree.kt` dirty in kettle-model), so migrated here.
- Bookkeeping (REQUIREMENTS.md, ROADMAP.md, STATE.md, TESTUTIL-02 tick) deliberately NOT done: orchestrator ticks after CI
  evidence. docs/FEATURE_PARITY.md has no row for this work (its Kotest mention concerns consumer matcher overloads), unchanged.
- Scratch path: this session's scratchpad; commit built with a temp index and explicit paths (main index holds a foreign
  staged deletion).

## Deferred: foreign-dirty

None of this plan's files were dirty. Foreign WIP untouched: PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt,
NestedClassRouting.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt, NonEmptyString.kt,
QualifiedNameTest.kt, staged deletion of kettle-util QualifiedName.kt, untracked phase 149/150 planning dirs.

## Superseded drafts for the user to delete

The untracked drafts `kettle-testkit/.../ClassFactsAssertions.kt` / `ClassFactsAssertionsTest.kt` named in the plan
were not present in git status at start; nothing to report.

## Unverified

- Modules other than kettle-model, kettle-metadata-frontend and kettle-coroutines-runtime were not re-run; their rows
  rely on the earlier plans' baselines.
- Failing-assertion message rendering of the new `withClue`/matcher forms was not exercised.
- IDE unused-import inspection not run.

## Self-Check: PASSED
