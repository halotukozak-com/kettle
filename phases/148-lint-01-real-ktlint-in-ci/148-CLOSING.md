# Phase 148 closing (LINT-01)

## Verdicts
- Local: `ktlintCheck` passes with no baseline (1264 files checked, 190 unparseable excluded, equal to `config/ktlint/unparseable.txt`); configuration cache reused. Parse coverage is 1264 of 1454 files (about 87 percent); the 190 unparseable files carry no style check until ktlint parses the Kotlin 2.5 syntax they use.
- Baseline: `config/ktlint/baseline.xml` removed. LookupMatchers.kt was already clean (ktlintFormat changed nothing); the two RegistrarCompat.kt files suppress `ktlint:standard:filename` at file level (source retention, no class change). PR https://github.com/halotukozak-com/kettle/pull/54 (branch chore/ktlint-baseline, commit 115e5c7dd).
- No foreign-dirty deferral remains.
- Commit purity: all 8 style(148-*) commits touch only `.kt` files (205 paths).

## Proven
kettle-compiler-plugin javap parity base vs head: 900 classes, differences=0 (148-07-parity.txt). Format commits' own parity: 148-03/04/05-parity.txt.

## Not proven
- Whole-repo javap parity across the formatting history: not run; main holds 83 behaviour commits after the oldest format commit, so base-vs-HEAD cannot isolate formatting.
- The second RegistrarCompat.kt compat source set is not compiled in a default build; its change is the same one-line annotation.
- A fresh-checkout run with empty build/ was not repeated; CI does that.
- IDE format-on-save guidance never verified in an IDE. Resource fixtures excluded by choice. scalafmt remains a non-goal.

## CI hand-off
After PR 54 merges: `gh run list --branch main --limit 1 --json databaseId,status,conclusion`, `gh run watch <databaseId> --exit-status`, `gh run view <databaseId> --log --job <lint job id>`; expect step `Kotlin style (ktlint)` once with `ktlint: checked N files, excluded M unparseable files` and a green job. On failure run `ktlint-census.py summary` on the log; never regenerate a baseline from CI output. No CI evidence exists yet.
