# 226-01 Measurements: ktlint 2.0.0-ALPHA-4

Measured 2026-11-18 on a scratch branch (`scratch/ktlint-2-alpha4`, local only, deleted afterwards) cut from main at
`04b01d17c`. Version printed by `--version` through the same classpath: `ktlint version 2.0.0-ALPHA-4`
(entry point `io.github.ktlint.core.Main`, jar resolved from the GitHub release asset; no resolution problem).

## Predictions (written before any run) versus results

| Quantity | Predicted | Measured |
|---|---|---|
| Listed unparseable files | 195 (plan) | 198 (`config/ktlint/unparseable.txt` on current main; the plan number was stale) |
| Listed files ALPHA-4 parses | 195 of 195 | 198 of 198 (regenerated list is empty, 0 bytes) |
| Crashes | 0 | 0 |
| 1.8.0 control violations | 0 | 0 (1392 files checked, 198 excluded) |

Files ALPHA-4 still cannot parse: 0, so there is no per-file cause to classify (companion block, collection literal,
collection destructuring and positional destructuring all parse). Total files in the source set under ALPHA-4: 1590.

## Findings census before format (list emptied, `ktlintCheck`)

1830 violations in 151 files out of 1590. Per rule:

| Rule | Count |
|---|---|
| property-naming | 386 |
| chain-method-continuation | 341 |
| argument-list-wrapping | 242 |
| indent | 159 |
| when-entry-bracing | 129 |
| function-signature | 113 |
| max-line-length | 109 |
| function-literal | 62 |
| binary-expression-wrapping | 52 |
| class-signature | 51 |
| blank-line-between-when-conditions | 43 |
| wrapping | 42 |
| no-consecutive-blank-lines | 15 |
| no-consecutive-comments | 14 |
| if-else-wrapping | 12 |
| multiline-if-else | 9 |
| kdoc | 8 |
| import-ordering | 7 |
| no-blank-line-before-rbrace | 7 |
| parameter-list-wrapping | 4 |
| no-empty-first-line-in-class-body | 4 |
| property-wrapping | 3 |
| blank-line-before-declaration | 3 |
| if-else-bracing | 3 |
| enum-wrapping | 2 |
| function-expression-body | 2 |
| annotation | 2 |
| final-newline, string-template, no-blank-line-in-list, function-naming | 1 each |
| (rule name on a continuation line, "Missing newline before" messages) | 2 |

Per module and scope (violations / files): compiler-plugin main 101/1, test 276/33; gradle-plugin main 5/3, test 38/11;
mapper main 85/5, test 185/6; metadata-frontend main 130/6, test 8/1; model main 142/5; tasty-emitter main 258/20,
other 13/1, test 364/49; testkit main 118/2, test 66/7; util main 41/1. Nothing under `src/test/resources`.
The 1.8.0 control over main with the committed 198-entry list: 0 violations.

## After `ktlintFormat` (one pass), then `ktlintCheck`

648 findings in 100 files remain (not autofixable) and 1 file became unparseable (see the format bug below).
The format changed 107 `.kt` files (109 paths with the pin and the emptied list): +1546 / -1006 lines after two
passes (+1483 / -982 after the first). No file under `src/test/resources` was touched. A second format pass only
moved the total to 628 (when-entry-bracing 37 to 17), so the format does not converge in one run.

Residue after one pass, by cause (not autofixable):

| Rule | Count | Cause / proposed fix |
|---|---|---|
| property-naming | 381 | All 381 are SCREAMING_CASE `val`s inside `companion { ... }` blocks (checked mechanically). ALPHA-4 does not treat a companion block as an object scope, so constants such as `val PKG = NES("...")` are flagged. Not code fixable without renaming 381 properties; needs a narrow suppress or an upstream fix. USER DECISION. |
| chain-method-continuation | 109 | Format reports but does not rewrite these; manual reflow, or a code change per site. |
| max-line-length | 40 | Manual rewrap. |
| when-entry-bracing | 37 | Autofix only partly applied; see data-corrupting bug below. |
| argument-list-wrapping | 20 | Manual wrap. |
| no-consecutive-comments | 14 | Manual (KDoc followed by EOL comment). |
| binary-expression-wrapping | 12 | Manual. |
| kdoc | 8 | Manual (dangling or misplaced KDoc). |
| function-literal 6, wrapping 5, no-consecutive-blank-lines 4, blank-line-between-when-conditions 4, import-ordering 2, others 1 each | 24 | Manual, small. |

## Surprises and user decisions

1. Data-corrupting autofix. `standard:when-entry-bracing` in ALPHA-4 rewrites a guarded `when` entry such as
   `is IrFunction if declaration.isExpect -> ...` into `if declaration.isExpect -> { ... }`, dropping the type
   condition (3 entries were rewritten this way, all in
   `kettle-compiler-plugin/.../ir/IrModuleExtractor.kt`). The result no longer parses
   (`154:19 expecting a condition in parentheses`). Plan 02 must not blindly run `ktlintFormat`: either disable
   when-entry-bracing in `.editorconfig` for the bump, or format with that rule off, or fix guards by hand and
   report upstream. Disabling a rule in `.editorconfig` is a user decision.
2. property-naming vs companion blocks (381 findings): conflicts with the repository style (SCREAMING_CASE constants in
   `companion { }`). Options: wait for a later 2.0 build, narrow `@Suppress("ktlint:standard:property-naming")`, or
   disable the rule for the repo. USER DECISION.
3. Size of the diff plan 02 would produce even before the residue: 107 files, about 2500 changed lines; mostly
   `when-entry-bracing` (braces around every entry once any is braced) and `chain-method-continuation` reflow.
4. The plan said 195 listed files; the list on main is 198. The roadmap claim "ALPHA-4 parses all listed files" holds:
   198 of 198 parse.
5. Not a ktlint issue but a plan input: `ktlintCheck` and `ktlintFormat` print findings only through the lifecycle
   logger, so `-q` hides them; the plain report is `build/reports/ktlint/ktlint.txt`.
