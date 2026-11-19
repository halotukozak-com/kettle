# Idiom milestone closing census

Date: 2026-11-19. Measured on origin/main `91d5bf979` (PR #228 merge; detached scratch worktree, removed afterwards) with `python3 -I .planning/tools/kotlin_census.py --root <worktree> --json`. Baseline: `bea0ddf0b` (BASELINE.md, 2026-11-15), re-measured with the same script version in a second scratch worktree; it reproduces BASELINE.md exactly (124 files, 24549 lines, every total identical, `let_chain` 3). Same file set and lens definitions as BASELINE.md, plus the `let_chain` column.

Scope caveat: `bea0ddf0b..origin/main` is 555 commits (190 merges), not only the idiom milestone. Much of the delta is unrelated feature, fix and perf work merged in the same window (reified ClassTag variants, value-class derivation, testkit growth, runtime-backing perf). Files 124 to 151, lines 24549 to 29587. The table is therefore "main before and after", not "idiom changes only".

## Per-module table, baseline to closing (delta in parentheses)

| module | files | lines | bang_bang | require_not_null | safe_cast | unsafe_cast | mutable_collection | builder_collection | let | for_each | else_null | pair_triple | else_error | anonymous_object | companion_object | inline_fun | value_class | string_name_param | string_name_field | let_chain |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| kettle-compiler-plugin | 7 | 1015 to 1149 (+134) | 0 | 1 | 6 to 7 (+1) | 0 | 4 to 5 (+1) | 0 | 9 to 12 (+3) | 0 | 0 | 0 | 1 | 0 | 0 to 1 (+1) | 0 | 0 | 0 | 0 to 2 (+2) | 0 |
| kettle-consumer | 4 | 443 to 539 (+96) | 1 to 0 (-1) | 0 | 0 | 0 | 4 to 3 (-1) | 0 | 1 | 1 to 0 (-1) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 2 | 0 | 0 |
| kettle-consumer-support | 3 | 304 to 301 (-3) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 | 0 |
| kettle-gradle-plugin | 4 | 457 to 452 (-5) | 0 | 0 | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| kettle-mapper | 12 to 16 (+4) | 3778 to 4185 (+407) | 0 | 5 to 4 (-1) | 0 to 4 (+4) | 0 | 17 to 23 (+6) | 1 to 6 (+5) | 19 to 26 (+7) | 0 | 1 | 4 to 0 (-4) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 to 0 (-1) |
| kettle-metadata-frontend | 12 | 2271 to 2518 (+247) | 0 | 3 | 11 to 13 (+2) | 1 to 0 (-1) | 9 to 11 (+2) | 2 | 17 to 12 (-5) | 3 to 0 (-3) | 0 | 3 to 1 (-2) | 0 | 0 to 1 (+1) | 0 | 0 to 1 (+1) | 0 | 4 to 1 (-3) | 2 to 0 (-2) | 2 to 0 (-2) |
| kettle-model | 8 to 12 (+4) | 2161 to 2447 (+286) | 0 | 1 | 8 | 0 | 1 to 2 (+1) | 0 | 4 to 5 (+1) | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| kettle-tasty-emitter | 52 to 67 (+15) | 12809 to 15597 (+2788) | 2 to 1 (-1) | 22 to 21 (-1) | 6 to 8 (+2) | 3 | 50 to 62 (+12) | 9 to 13 (+4) | 53 to 64 (+11) | 3 to 0 (-3) | 0 to 2 (+2) | 4 to 7 (+3) | 5 to 6 (+1) | 9 to 12 (+3) | 11 to 13 (+2) | 1 | 12 | 31 to 37 (+6) | 1 | 0 |
| kettle-testkit | 12 to 14 (+2) | 861 to 1817 (+956) | 0 to 1 (+1) | 0 | 0 to 1 (+1) | 2 to 6 (+4) | 2 to 11 (+9) | 2 | 0 to 8 (+8) | 0 to 5 (+5) | 0 to 1 (+1) | 4 to 5 (+1) | 0 to 1 (+1) | 2 | 0 | 0 | 0 | 39 to 40 (+1) | 7 to 2 (-5) | 0 |
| kettle-util | 10 to 12 (+2) | 450 to 582 (+132) | 0 | 0 | 0 | 0 | 0 | 2 | 2 to 3 (+1) | 0 | 1 to 3 (+2) | 5 | 0 | 0 | 1 | 35 to 10 (-25) | 3 to 5 (+2) | 3 to 4 (+1) | 0 to 1 (+1) | 0 |
| total | 124 to 151 (+27) | 24549 to 29587 (+5038) | 3 to 2 (-1) | 32 to 30 (-2) | 31 to 41 (+10) | 7 to 10 (+3) | 87 to 117 (+30) | 16 to 25 (+9) | 105 to 131 (+26) | 7 to 5 (-2) | 3 to 8 (+5) | 20 to 18 (-2) | 6 to 8 (+2) | 11 to 15 (+4) | 12 to 15 (+3) | 36 to 12 (-24) | 15 to 17 (+2) | 79 to 84 (+5) | 11 to 7 (-4) | 3 to 0 (-3) |

Unchanged cells show one number. Column meanings are in BASELINE.md.

## Totals of the lenses the idiom slices targeted

| lens | before | after | delta |
|---|---|---|---|
| bang_bang | 3 | 2 | -1 |
| require_not_null | 32 | 30 | -2 |
| for_each | 7 | 5 | -2 |
| pair_triple | 20 | 18 | -2 |
| let_chain | 3 | 0 | -3 |
| inline_fun | 36 | 12 | -24 |
| string_name_field | 11 | 7 | -4 |
| value_class | 15 | 17 | +2 |
| safe_cast | 31 | 41 | +10 |
| mutable_collection | 87 | 117 | +30 |
| else_error | 6 | 8 | +2 |
| let | 105 | 131 | +26 |

Number mismatch to flag: the request quoted `mutableXOf` 87 to 108 and `.let {` 105 to 128. On `91d5bf979` the script gives 117 and 131. `as?` 31 to 41 and `else -> error/throw` 6 to 8 reproduce. The 108/128 figures came from another tree or commit; they were not reproduced here.

## Why the lenses rose

Method: for each of the 555 non-merge commits in `bea0ddf0b..origin/main`, the four lens counts of every touched `src/main/kotlin` file were measured at the parent and at the commit with `kotlin_census.count_lenses`, and the differences summed (script in the session scratchpad, not committed). The per-commit sums are 11 (`as?`), 32 (`mutable*Of`), 2 (`else -> error`), 28 (`.let {`) against the file-level totals 10, 30, 2, 26. The excess is explained below. Nothing in the rises is the result of an idiom slice; every rise comes from feature, fix, perf or test-support code added to main (slices lowered `mutable*Of` and `.let` in places, see the negative rows).

Attribution by PR (net lens change per PR, only positive contributors listed; sign is the net of the PR's commits):

### `as?` +10

- #162 (expect declarations on Kotlin 1.9, commit 85cd75bfd): +1
- #42 (reified markers, front end classification, d9a7781ca): +1
- #97 (reduced-arity companion apply, 617e9d059): +2
- #102 (anonymous class cloner for reified variant, 88c8c2154 and 90a594b6f): +1 each, both commits carry the identical subject and the same delta
- #116 (AnnotationNode.value checked reified cast, 91f7bd1f6): +1
- #181 (testkit representative member call, 9dbc86edf): +1
- #191 (source-unit variants in the mapper, 94c3d9f1d): +3
- Sum +11; the file-level total is +10 because the #102 change appears in two commits (see residual).

### `mutable*Of` +30

- #221 (facade-name collision rebuild, f63811970): +8
- #179 (testkit compile every public member with scalac, 4e25a111d): +7
- #149 (lift reified functions with default parameters, 5b6d69ddf): +3
- #102 (two commits, +3 each): +6 counted, see residual
- #181 (9dbc86edf): +2; #218 (430adc5fe): +2; #219 (a3791ce7d): +2; #98 (ca72730f7): +2; #94 (05527ceef +2, 252aed3b6 +1): +3; #42 (21b404b88): +2
- #97: +1; #99: +1; #79: +1; #123: +1; #162: +1
- Decreases that offset: #140 (buildList/buildMap in mapper and emitter) -8; #204 -1; #219 f7cbf9c46 -1
- Sum +32 against +30 observed; one point (+1 net more than the commits explain, in the opposite direction after the -2 duplicate correction) is unattributed, see residual.

### `else -> error/throw` +2

- #181 (9dbc86edf): +1
- #139 (b25d4b4e7, drop trailing placeholders and braces on one-expression when): +1. Verified in the diff: an existing `else -> { throw IllegalArgumentException("unknown kettle-backing directive ...") }` lost its braces, so the census regex now sees it. Not a new catch-all.
- #191 (1100bcafd) +1 and #203 (5abe02452) -1 cancel.
- Sum +2, matches the total.

### `.let {` +26

- #101 (generic value classes in direct positions, 9e49828b1 +1, 71803f028 +1, 46fa06522 +4): +6
- #42 (21b404b88, 23ffdcf43, 4f4dcce39): +3
- #179 (4e25a111d): +4; #181 (9dbc86edf): +4; #221 (f63811970): +3
- #79 (dfd6cd128): +2; #97 (617e9d059): +2; #102 (two commits, +2 each); #167 (3d154e178): +2
- #86, #94 (05527ceef), #121, #162, #191 (94c3d9f1d), #194, #206, #210: +1 each
- Decreases that offset: #142 (nested let replaced by named locals, 8a777c810 -4, 7cfb7e4cc -1) -5; #98 -2; #92 -1; #183 -1; #218 -1
- Sum +28 against +26 observed.

### Residual (honest)

- Commits 88c8c2154 and 90a594b6f have the same subject and the same lens delta (as? +1, mutable +3, let +2) and both are reachable only through PR #102. If one is a rebased copy of the other (not verified), removing it brings `as?` to +10 and `.let` to +26, matching the totals exactly.
- After that correction `mutable*Of` is 29 by commits against 30 observed: +1 not attributed (likely a conflict-resolution edit inside a merge commit, which the non-merge walk does not see; not verified).
- Per-commit sums use `git diff-tree --first-parent -m`; file renames would count as delete plus add and net out, so they are not a source of error.

## Other notable movements (context, not requested)

- inline_fun 36 to 12 (kettle-util 35 to 10): `inline` removed from `NonEmptyString`-family members (kettle-util gained `value_class` 3 to 5). The exact commits were not attributed here.
- let_chain 3 to 0 (PR #142), for_each 7 to 5, pair_triple 20 to 18, bang_bang 3 to 2.
- kettle-testkit grew 861 to 1817 lines (PRs #179, #181), which is where `mutable*Of` +9 and `.let` +8 in that module came from.

## Test counts before and after

Before: BASELINE.md table (CI run 43613751912, head `a695335b3`, 2026-11-14). After: not measured. No existing evidence file in the repository records per-module test counts for current main, and whole-repo suites were not run. 203-05-SUMMARY.md records only that the Descriptor slice added 9 `DescriptorTest` tests and left other counts unchanged. The plan's "identical test counts" claim is therefore unverified; since #92 and later feature PRs added tests (for example #179 and #181), counts on current main are very likely not identical to the baseline.

## Deferred items, reasons and routes

Routes are recommendations for the user; none has been decided or written to BACKLOG.md.

| item | reason (source) | route |
|---|---|---|
| Row 5, requireNotNull/checkNotNull to sealed variants (30 sites remain) | 200-02: needs a model-wide Scala3SourceUnit split; the split itself landed later in #191/#203 so the remaining sites are per-site optional-input guards that were not re-audited | new milestone candidate (re-audit the 30 sites after #191) or drop |
| Row 7, `mutable*Of` accumulators that escape or feed parallel lists (IrModuleExtractor, MetadataModuleExtractor, MultiReleaseJarSupport, RuntimeBackingSpecCodec 14-17, TastyAttributionPass, RuntimeBackingPass, CaseClassRuntimeBacking, ModuleFacadeRuntimeBacking, ClassMemberTable, FunctionMapping.synthesizeDefaultOverloads, ModuleMapping keptMethods, fields) | 200-03: buildList does not fit escaping or mid-read lists | drop (design reason holds); count rose from new code, see above |
| Row 9, Pair/Triple in DeepRecursive typealiases, ClassFactsMatchers public `to` API, MetadataClassExtractor.primitiveBoundOverridePositions, ReifiedClassVariantRewriter/AnonymousClassCloner state pairs | 200-03: public or generic util API, test-visible, ASM-visitor state | drop |
| Row 10, anonymous `object :` kept (ClassReader.visit, InlineBodyTransplantRuntimeBacking, ReifiedClassVariantRewriter, AnonymousClassCloner x2, AsmClassFacts, ClassFileFacts) | 200-04: capture mutable locals or `context(BreakContext)` lambdas; named class tried and reverted | drop |
| Row 11, `as?` single-subtype projections (about 41 sites) | 200-04: a `when` is longer with no safety gain | drop |
| `!!` (2), `else null`, `as T` overload upcasts and reflection casts, `else -> throw` over strings | 200-01: moving the failure only; already idiomatic | drop |
| `.let` single null-handling sites (131) | user decision (c): only chains of 3+ or nested; let_chain is now 0 | drop |
| `companion object` (15) | RANKED-LIST: a separate skill and milestone | new milestone candidate (low value) |
| NonEmptyList.map inline | 201-02: no call sites, no measurable gain | drop |
| MetadataDiagnostic.subject (V4) | listed IN by the user; its outcome was not re-verified for this document | check 203 summaries; unverified |
| string_name_param (84) | not re-audited in this document; 203 migrated typed names where approved | unverified, candidate if the user wants a further type-driven pass |
| 203-05: PR #210 merged with `test-rest` red (ConsumerFixtureFactoryTest, two fixtures) | recorded in 203-05-SUMMARY.md; current status on main not checked here | verify on the orchestrator's green main run |
