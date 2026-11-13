---
phase: 156-pkg-rename
plan: 03
subsystem: build-tooling
tags: [rename, ktlint, goldens]
requires: [156-02]
provides:
  - format commit e2be34dda on rename/halotukozak
requirements: [PKG-RENAME-01]
metrics:
  completed: 2026-11-13
---

# Phase 156 Plan 03: import order and goldens

## Result

- `ktlintFormat` touched 8 parseable files; `ktlintCheck` is green afterwards (1251 checked, 190 unparseable excluded). The two filename findings (RegistrarCompat.kt) are baselined and unchanged.
- `156-tools/sort-imports.py` (+ `test_sort_imports.py`, passing) sorted the import block of 25 of the 190 unparseable files. Layout `*,java.**,javax.**,kotlin.**,^` (no override in .editorconfig; confirmed against buildSrc imports). Files without a `halotukozak.` import are left byte-identical.
- Commit e2be34dda `style(156): reorder imports after the package rename` (33 files, import-only except the hunks below).
- Non-import hunks: all in `kettle-compiler-plugin/src/testFixtures/.../LookupMatchers.kt` (3 lambda messages). Each is a pure re-wrap of one over-120 line (ktlint adds `,` before `)` in `joinToString(\n"\n",\n)`); listed in `156-tools/non-import-hunks.txt`.
- Goldens: none needed regenerating. No `expected.check` or dump golden contains the package name, and `:kettle-tasty-emitter:test`, `:kettle-compiler-plugin:test`, `:kettle-testkit:test` and `:kettle-model:test` (plan 02) pass without golden changes, so there is no golden commit.

## Deviations

- `rm -rf ~/.kettle/consumer-cache` was blocked by the permission classifier (outside the worktree), so the cache was not cleared. Tests still passed; if a cache hit is a concern, clear it manually.
- Over-120 lines in the 190 unparseable files are not wrapped (ktlint cannot parse them); lines in docs, markdown and mirror.init.gradle untouched.
- `:kettle-gradle-plugin:test` not run: deferred to CI (HTTP 429 from Maven Central, see 156-02).

## Known Stubs

None.

## Self-Check: PASSED
