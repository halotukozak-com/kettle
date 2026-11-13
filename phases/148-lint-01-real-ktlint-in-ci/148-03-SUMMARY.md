# Phase 148 Plan 03: ktlint mass format, first module group Summary

kettle-mapper, kettle-model, kettle-metadata-frontend, kettle-tasty-emitter, kettle-util, buildSrc and examples are ktlint-clean
(scoped `ktlintCheck`: 228 files checked, 189 unparseable excluded, BUILD SUCCESSFUL) via layout-only commits, with a
javap and test-parity proof. Measured from master `3bee1db9` (the pre-format commit and whole-repo parity base for 148-07).

## Scope and counts

- Scope globs: `kettle-{mapper,model,metadata-frontend,tasty-emitter,util,runtime,coroutines-runtime}/src/**/*.kt`,
  `buildSrc/src/**/*.kt`, `examples/**/*.kt`. kettle-runtime and kettle-coroutines-runtime needed no change
  (kettle-coroutines-runtime has no Kotlin sources).
- `ktlintFormat` formatted 228 files in scope; 100 `.kt` files changed: kettle-mapper 42, kettle-metadata-frontend 17,
  kettle-model 10, kettle-tasty-emitter 26, kettle-util 1, buildSrc 1, examples 3 (1441 insertions, 575 deletions).
- Pre-format violations (148-02): mapper 653, tasty-emitter 319, model 72, metadata-frontend 49, util 16, buildSrc 10,
  examples 3. Residual after format and hand handling: 0 in every module.
- Excluded on request: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyVersionTarget.kt` (edited by plan
  145-04 in another worktree; restored to HEAD after the format run). Deferred: foreign-dirty: it, for plan 148-07. The
  planning-time foreign-dirty list (NestedClassRouting.kt etc.) did not apply: this worktree was cut from clean master.

## Residual ledger (`148-03-residual.tsv`)

After `ktlintFormat`, 110 unique findings could not be fixed automatically: 96 `max-line-length` (92 backtick test function
names, 1 `when` condition, 1 string concatenation line, 1 enum line; one finding is a duplicate position, see ledger), 4 `filename`, 4 `kdoc`,
4 `no-consecutive-comments`, 3 `property-naming`, 1 `comment-wrapping`.
- SUPPRESSED (98 annotations): `@Suppress("ktlint:standard:max-line-length")` on 92 test functions whose backtick names
  cannot be wrapped (renaming changes test case names), `@file:Suppress("ktlint:standard:filename")` on 4 files (3 examples,
  `ClassNames.kt`), `@Suppress("ktlint:standard:property-naming")` on `Scala3TypeRefPicklingPinTest` (class level) and on
  one local in `SealedMappingTest`.
- FIXED (12): wrapped one `when` condition and one string concatenation (`SuspendRuntimeBacking.kt`), an enum
  entry list (`ModuleFacadeRuntimeBackingTest.kt`), an inline block comment (`asm/Type.kt`), and 4 dangling KDocs turned into
  plain block comments (`CoreFixtureJars.kt`, `MetadataFixtures.kt`, `CtorDefaultForwarderRuntimeBacking.kt`,
  `OperatorAliasRuntimeBacking.kt`). `.editorconfig` unchanged.

## Behaviour parity (`148-03-parity.txt`, verbatim)

- Compile: `:kettle-{mapper,model,metadata-frontend,tasty-emitter,util,runtime,coroutines-runtime}:testClasses` with
  `--rerun-tasks --no-build-cache` before and after: BUILD SUCCESSFUL both, 0 `e:` and 0 `w:` lines both (Kotlin warning
  guard green).
- `javap-parity.py` (normalised) over mapper, model, metadata-frontend, tasty-emitter, util, runtime, buildSrc:
  `classes compared=1468 normalised-noise=20 differences=4`. The 4 differing classes are STRUCTURAL-DIFF, 11 methods, all of
  one shape: an extra `astore`/`aload` pair (spilled temporary local) replacing a `dup` around a safe call. Evidence that
  nothing else differs: with `dup`, `pop`, `*load`, `*store` removed and branch targets dropped, the opcode and operand
  sequence of every one of the 11 methods is equal before and after (`OK-SPILL-ONLY`, in the parity file). Classes:
  `ClassMemberVarargMappingTest` (1 method), `SuspendMappingTest` (2), `SuspendValueClassReturnMappingTest` (1) and
  `RuntimeBackingSpecTest` (7). The first two are 148-01 pre-accepted classes; the last two are NEW (not in the 148-01 list),
  accepted under the plan's rule with this evidence plus test parity exit 0. They were not bisected to a single rule.
  `Scala3TypeRefPicklingPinTest`: an `@Suppress` on a property created a synthetic `getPKG$annotations` method; moved to the class
  and the diff disappeared (no longer reported).
- kettle-coroutines-runtime has no classes, so the tool refuses it ("no classes under ...: compile first"); it was dropped from
  the pair list. buildSrc compared clean.
- Test parity: class-scoped (every changed test file's classes, plus support-file dependants via `scope-tests.py`), before and after,
  `--rerun-tasks --no-build-cache --no-daemon --continue`, one module per invocation; `test-counts.py compare` exit 0 each:

| Module | Classes | Before BUILD | After BUILD | tests / failures / errors / skipped |
|--------|---------|--------------|-------------|-------------------------------------|
| kettle-util | 1 | BUILD SUCCESSFUL in 47s | BUILD SUCCESSFUL in 47s | 4 / 0 / 0 / 0 |
| kettle-model | 6 | BUILD SUCCESSFUL in 58s | BUILD SUCCESSFUL in 58s | 151 / 0 / 0 / 0 |
| kettle-metadata-frontend | 25 | BUILD SUCCESSFUL in 1m 49s | BUILD SUCCESSFUL in 1m 49s | 142 / 0 / 0 / 0 |
| kettle-mapper | 38 | BUILD SUCCESSFUL in 58s | BUILD SUCCESSFUL in 57s | 324 / 0 / 0 / 0 |
| kettle-tasty-emitter | 29 | BUILD SUCCESSFUL in 1m 11s | BUILD SUCCESSFUL in 1m 12s | 475 / 0 / 0 / 3 (same 3 skipped before and after) |

- examples: the three files get exactly one `@file:Suppress("ktlint:standard:filename")` line plus a blank line (SOURCE retention;
  the examples are separate builds not compiled here).

## Deviations from Plan

1. [Method] The caller supplied one pre-created worktree (`wt-148-03`, the after tree) and a second detached worktree cut from
   `3bee1db9` served as before; commits were made with `git commit -- <paths>` on branch `wt-148-03`, not the temp-index
   recipe on master. The format is split into several commits by module group (more than 60 files).
2. [Rule 1] A property-level `@Suppress` changed the class (synthetic `$annotations` method); replaced by a class-level one.
3. Two new classes join the accepted structural-diff list (see above).
4. `kettle-coroutines-runtime` dropped from the javap pairs (no Kotlin sources).

## Not proven locally

CI's cold-cache run; only the changed test classes were run, not the full module suites; the accepted spill classes were not
bisected to a rule; examples were not compiled; `ktlintCheck` was run with the scope property, not whole-repo.

## Known Stubs

None.
