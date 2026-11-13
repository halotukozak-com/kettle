# Phase 148 Plan 04: ktlint mass format, kettle-testkit / kettle-gradle-plugin / kettle-consumer / kettle-consumer-support Summary

The four modules are ktlint-clean (scoped `ktlintCheck`: 240 files checked, 189 unparseable excluded, BUILD SUCCESSFUL) via
layout-only commits plus a small set of suppressions, with javap and class-scoped test parity. Pre-format commit and whole-repo
parity base for 148-07: master `4d796abc`.

## Scope and counts

- Scope globs: `kettle-{testkit,gradle-plugin,consumer,consumer-support}/src/**/*.kt` (`src/test/resources` is not matched by
  the task globs and no resource file changed).
- `ktlintFormat` formatted 240 files; 80 `.kt` files changed: kettle-testkit 55, kettle-gradle-plugin 19, kettle-consumer 6,
  kettle-consumer-support 0 (every parseable file there was already clean). 396 insertions, 179 deletions.
- Commits: one per module (more than 60 files overall), then one evidence commit.
- Residual after format and hand handling: 0 in every module. Ledger `148-04-residual.tsv`: kettle-testkit 27 SUPPRESSED + 11
  FIXED, kettle-gradle-plugin 10 SUPPRESSED + 4 FIXED (counts are findings, not annotations).
- Deferred: foreign-dirty: none (worktree cut from clean master); `kettle-compiler-plugin` untouched (plan 148-05).

## Residual ledger

Rules left after `ktlintFormat`: max-line-length (backtick test names, templated string lines, when branches), kdoc,
no-consecutive-comments, no-wildcard-imports, property-naming.
- SUPPRESSED: `@Suppress("ktlint:standard:max-line-length")` on 23 test or helper functions (backtick names cannot be wrapped;
  templated string lines would change the StringBuilder sequence; one when branch would trip when-entry-bracing);
  `@file:Suppress(no-wildcard-imports)` on `KtorGlue.kt`; class-level `@Suppress(property-naming)` on
  `KotlinxSerializationJsonRealLibraryConsumerProofTest`; `@Suppress` of function-signature, if-else-wrapping and
  multiline-if-else on `discoverFixtureDirs`; `@file:Suppress(chain-method-continuation)` on `CiMirror.kt`.
- FIXED: five wraps (constant string splits, infix wraps) and dangling or consecutive KDocs turned into block comments in
  `ArrowGlue.kt`, `InnerAndValue.kt`, `ReachSurface.kt`, `Http4kConsumerProofTest.kt` and two KNOWN-GAP spots in
  `FidelityReachProofTest.kt` (KDoc turned into a block comment, blank line, marker text and position next to `@Test` unchanged;
  no test renamed). `.editorconfig` unchanged.

## Behaviour parity (`148-04-parity.txt`, verbatim)

- Compile: `:kettle-{testkit,gradle-plugin,consumer,consumer-support}:testClasses` with `--rerun-tasks --no-build-cache`, before
  and after: BUILD SUCCESSFUL both, 0 `e:` and 0 `w:` lines both.
- `javap-parity.py` first run: `classes compared=2535 normalised-noise=17 differences=5`. Three were genuine and were hand-fixed:
  a property-level `@Suppress` added a synthetic `$annotations` method (moved to the class); `FixtureDirectoriesKt.discoverFixtureDirs`
  changed its null-check intrinsic and `CiMirrorKt` changed the elvis branch structure (the format of both reverted and
  replaced with `@Suppress` / `@file:Suppress` so the original code stays). Final run: `differences=2`, both spill-only
  (`ConsumerFixtureKnownGapTest` one method, `SqldelightRuntimeRealLibraryConsumerProofTest.compile`): with dup/pop/swap/load/store
  removed, branch operands and pool indices dropped, every member's opcode and operand sequence is equal. ConsumerFixtureKnownGapTest is
  a NEW class (SqldelightRuntimeRealLibraryConsumerProofTest is 148-01 pre-accepted); neither bisected to a rule; accepted on the
  spill evidence plus test parity exit 0.
- Coverage gap: the tool covers `build/classes/kotlin/{main,test}` only; `kettle-testkit` `testFixtures` classes
  (`CallSiteMatchers.kt`, `JarEntryMatchers.kt`) and the fixture source sets (arrowGlue, ktorGlue, reach) are not javap-compared.
- Test parity, class-scoped, before and after, `--rerun-tasks --no-build-cache --no-daemon --continue`, `test-counts.py compare` exit 0:

| Module | Classes | Before BUILD | After BUILD | tests / failures / errors / skipped |
|--------|---------|--------------|-------------|-------------------------------------|
| kettle-testkit | 74 | BUILD SUCCESSFUL in 4m 53s | BUILD SUCCESSFUL in 4m 53s | 259 / 0 / 0 / 0 |
| kettle-consumer | 6 | BUILD SUCCESSFUL in 21s | BUILD SUCCESSFUL in 22s | 32 / 0 / 0 / 0 |
| kettle-gradle-plugin | 28 | BUILD FAILED in 3m 8s | BUILD FAILED in 3m 8s | 45 / 29 / 0 / 11 (identical set before and after) |

kettle-gradle-plugin: the nested TestKit builds still hit Maven Central HTTP 429 (the local init-script mirror does not reach
them); the 29 failures are the same cases before and after, so only before/after equality is proven, not that the tests pass.

## Deviations from Plan

1. [Method] Worktree `wt-148-04` (branch `wt-148-04`) is the after tree and a detached worktree at `4d796abc` is the before
   tree; commits are made with `git commit -- <paths>` on the branch, split per module.
2. [Rule 1] Three classes had real structural changes; hand-fixed as described. A stale suppress-insertion run added 5 needless
   `@Suppress` lines; all added max-line suppressions were removed and re-derived from a fresh ktlint run.
3. New spill class `ConsumerFixtureKnownGapTest` accepted (see above).

## Not proven locally

kettle-gradle-plugin test pass state (429); `testFixtures` and fixture source-set bytecode; full module suites (only changed classes
and dependants); CI cold-cache run; ktlint was run with the scope property, not whole-repo.

## Known Stubs

None.
