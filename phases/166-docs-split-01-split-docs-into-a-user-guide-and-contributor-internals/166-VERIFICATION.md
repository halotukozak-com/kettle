---
phase: 166-docs-split-01
verified: 2026-11-16
status: partial
---

# Phase 166 verification: DOCS-SPLIT-01

Goal: `docs/` separates adopter pages from contributor pages, with an index. Checked against origin/main (fetched 2026-11-16), read-only.

## Delivery path

PR #60 (the branch named in the summaries) is CLOSED, not merged. The commits (`9da19efe1`, `a16ed8a5b`, `039b84457`) are ancestors of origin/main anyway: they arrived through PR #61 "docs: keep README facts in the docs pages" (merged 2026-11-15T09:26:25Z, merge commit `5497b9e88`; 14 checks SUCCESS, 1 empty). The summaries' PR reference is therefore wrong; the content is on main.

## Success criteria

| # | Criterion | Status | Evidence |
|---|---|---|---|
| 1 | `docs/` index; guide part (overview, adoption, configuration, troubleshooting); contributor part (modules, CI, pins, version targets) | VERIFIED | `git ls-tree origin/main docs`: `README.md`, `COMPATIBILITY.md`, `guide/{overview,usage,supported,feature-parity,unsupported-constructs,configuration,troubleshooting}.md`, `contributing/{architecture,ci,modules,test-pins,tasty-version-target,version-configuration}.md` |
| 2 | Mapping table of the 11 old pages | VERIFIED (summary) | Table in 166-04-SUMMARY.md has 11 rows; every old filename is absent from the `docs/` top level on main except COMPATIBILITY.md (row: stays). Not re-derived page by page |
| 3 | Build claims checked against build files; no planning IDs in the guide | PARTIAL | `BUILD-CLAIMS.md` exists in the phase dir and 166-04 records two corrected claims. `git grep` on main for `Phase <n>` and `SUSPEND-0`/`SEALED-0` in `docs/guide`, `docs/README.md`, `README.md`: 0 hits. I did not re-check each build claim; the summary lists unresolved "published artifact" claims in COMPATIBILITY.md and modules.md left for the owner |
| 4 | Link check green; CI selector tests pass | UNCERTAIN | Summaries report `ok: 24 files, 99 links` and 70 helper tests OK, but I did not run them against a full checkout (a partial `git archive` gave false broken links). PR #61 CI was green (14 SUCCESS). `.github` untouched per 166-03 |

Requirement DOCS-02: SATISFIED for the structure. ROADMAP bookkeeping: the phase line (776) is `[x]`, but DOCS-02 (line ~1732) and the four plan checkboxes (1755+) are still `[ ]`.

## Gaps

- The link checker lives in `.planning/tools/check_md_links.py` only and is not run in CI; "link check green" is not enforced on main.
- Some pages carry unverified "published" claims; `ci.md:7` keeps a `.planning/` mention.
- Summaries cite PR #60 (closed); correct to #61.
- I did not run the checker, tests or Gradle.
