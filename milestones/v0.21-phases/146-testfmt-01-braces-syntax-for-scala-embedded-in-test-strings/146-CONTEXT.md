# Phase 146 Context: Braces Syntax for Scala Embedded in Test Strings (TESTFMT-01)

Research was skipped by decision; the measurements that replace it are made by plan 146-01 with `146-tools/census.py`.

## Goal

Scala source held in Kotlin test strings (triple-quoted raw strings, escaped strings, string-builder lines) uses braces `{}`
syntax wherever Scala 3 would otherwise rely on significant indentation, so that IntelliJ's formatter, which re-indents Scala
inside `//language=Scala` / `@Language("Scala")` strings, cannot collapse a block header and its body onto one line and turn a
valid fixture into `[E018]`. Acceptance (REQUIREMENTS TESTFMT-01): no collapsed lines remain, no indentation-block opener
remains in a test string unless a ledger row explains it, per-module test counts and per-testcase outcomes are unchanged.

## Ordering decision (user, 2026-11-09)

The user placed this phase LAST. It executes after Phases 138, 139, 140, 141, 142, 143, 144 and 150 (they move inline Scala out
of strings, rewrite assertions and null-handling in the same test files, and Phase 144 and 150 rewrite the same Kotlin lines).
Every plan in this phase carries that dependency in its Preconditions: `150-VERIFICATION.md` and `144-18-SUMMARY.md` must exist
(plus the verification files of 138-143), otherwise the executor stops and edits nothing. Worktrees are cut from `master` HEAD
at plan start, so earlier phases' edits are always in the base. The batch lists in `146-tools/batch-lists.tsv` were frozen at
planning time (HEAD 2ba9848f, before Phases 138-144 and 150 were executed in full): plan 146-01 re-measures and writes a drift
report, and the closing plan 146-06 migrates every file the drift report calls UNLISTED.

## Known state at planning time (measured by `census.py`, heuristic, to be re-measured)

- The roadmap figures (>=176 collapsed lines in ~67 files; ~498 openers in ~111 files; compiler-plugin 51 files) are from
  2026-11-09, before Phases 138-140 moved most Scala fixtures into `.scala` resources. At planning time `census.py` finds 100
  files with Scala strings in test sources, 48 of them with indentation-significant constructs (about 281 openers: colon
  openers 156, `=` blocks 101, control blocks 24) and ZERO collapsed lines. kettle-compiler-plugin shrank to 5 work files.
- The roadmap's success criterion 3 (9 failing `:kettle-testkit:test` classes with `[E018]`) is very likely STALE:
  kettle-testkit runs 414 tests with 0 failures locally and CI is green. Plan 146-01 measures which classes, if any, fail with
  E018 and whether any test depends on the indentation-versus-braces form; plan 146-06 records criterion 3 as "no failing
  classes, verified" or as the actual finding. The phase must not pretend a failure existed.
- Foreign-dirty main-tree files (off-limits for every plan, deferred to the closing plan if they hold Scala strings):
  PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt, NestedClassRouting.kt, KotlinDecls.kt, Scala3Tree.kt,
  MinimalClassDef.kt, QualifiedRef.kt, NonEmptyString.kt, QualifiedNameTest.kt, and the staged deletion of kettle-util
  `QualifiedName.kt`; also untracked `.planning/phases/149-*`.

## Decisions carried into the plans

1. Braces over indentation for every block that a one-line collapse would break (all template bodies, `given ... with`,
   multi-statement `=` bodies, multi-line control bodies, `match`/`catch` case lists). See `146-RULES.md` section 3.
2. Strings that are EXPECTED OUTPUT (golden text produced by Kettle or by the Scala compiler and compared textually) are
   not rewritten unless the producer's own output form changes; both-sides rewrite applies only where an input string is
   compared with itself or with an expected string in the same test. See `146-RULES.md` section 4.
3. Semantics must be preserved: compiled strings are proven by the real Scala compiler through the class-scoped parity run;
   strings whose positions matter (expected line/column numbers) are re-measured, section 6.
4. No production source is edited; no test method is added, removed, renamed or reordered.
5. Scope excludes Scala held in `.scala` resource files (never in strings) and Kotlin/Java/JSON strings.
6. Phase 146 does not install a formatter check or an IDE inspection; the verification that formatting cannot reintroduce
   the problem is the script `146-tools/check-braces.py` (no indentation-significant constructs remain), section 7.
