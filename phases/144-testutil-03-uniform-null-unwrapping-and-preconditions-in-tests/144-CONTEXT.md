# Phase 144 Context: Uniform Null Unwrapping & Preconditions in Tests

Decisions locked by the user on 2026-11-11 (answers to the discuss questions):

1. Null unwrapping convention: `x.shouldNotBeNull()` (Kotest, returns the non-null value, smart-casts) replaces test-side `!!`, `requireNotNull(x)` and `x ?: error(..)` / `x ?: fail(..)`. Not requireNotNull, not `!!`.
2. Conditions: test-side `check(cond)` / `require(cond)` on a test condition become a Kotest matcher on the underlying value (for example `a shouldBe b`, `xs.shouldNotBeEmpty()`), not a boolean. `error(..)` stays in genuinely unreachable branches (when-else, exhaustive fallthrough) because it is control flow, not an assertion.
3. `assume*` stays JUnit `Assumptions` (skips, not failures).

Scope rules carried from Phase 143 and 150:
- Only test sources (`src/test`, `src/testFixtures`) and testkit test-support. Production helpers in `kettle-testkit/src/main` and any non-test module are out of scope unless the measurement shows the construct is an assertion there; record such sites in a ledger, do not edit them by default.
- Smart-cast loss: `x!!` inside a lambda or after `shouldNotBeNull()` assignment changes flow typing; prefer `val y = x.shouldNotBeNull()` at the first use, keep `y` afterwards.
- Per-module pass/fail/skip per testcase unchanged (same method as 143/150: test-counts.py class-scoped before/after in detached worktrees).
- Depends on Phase 143 (done) and must not overlap Phase 150 files in the same wave: schedule 144 after 150, or per module after that module's 150 batch, because both rewrite the same test files.
- Foreign-dirty main-tree files stay off-limits (PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt, NestedClassRouting.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt, NonEmptyString.kt, QualifiedNameTest.kt, staged QualifiedName.kt deletion).
- Initial measurement (roadmap, 2026-11-09): `!!` 649, requireNotNull 198, check 228, require 27, error 310, `?: error` 289, assume* 20 across 468 files; must be re-measured at HEAD and split into test vs production sites before any edit.

## Amendment 2026-11-11 (user, supersedes decision 2 and the scheduling rule)

- `error(..)` in tests is replaceable too: "error() tez mozna bedzie zastapic; zawsze mozemy robic wlasne Matchery". Test-side `error(..)` (including unreachable-branch `error()` and `?: error(..)`) becomes a Kotest matcher, a domain matcher written for the shape (modelled on `ClassFactsMatchers`, each with its own test incl. the failure message), or `io.kotest.assertions.fail`/`withClue` where no value matcher fits. Only sites where the thrown exception TYPE is observed (EXCEPTION-TYPE rule) and production code stay. A `when`-`else -> error(..)` that makes an expression exhaustive may become `else -> fail(..)` (type Nothing), keeping control flow.
- Scheduling: speed up. Phase 144 plans for a module may run as soon as that module's Phase 150 batch plans have landed (not after all of Phase 150), still never concurrently with a Phase 150 plan that edits the same files, and still gated per plan on the specific 150 batch SUMMARYs of that module. Plan 144-01 (census) may run after 150-01 and re-measure per module later.
