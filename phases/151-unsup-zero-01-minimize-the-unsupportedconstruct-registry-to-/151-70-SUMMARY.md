---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 70
requirements: [UNSUP-ZERO-01]
completed: 2026-11-15
---

# 151-70 Summary: a reason for every refused construct

UNSUP-ZERO-01 stays unticked; only plan 39 completes it.

## Delivered

- `UnsupportedConstruct` carries a one-sentence `reason` next to its `label`. Every entry states whether the refusal is by design, a platform limit, or pending (four entries: value class, value-class member bridge, class-level applied F-bounded types, F-bounded method type parameters).
- `docs/guide/unsupported-constructs.md` lists each construct with its reason in a "Why each construct is refused" table.
- `UnsupportedFeatureTest` pins: reason is non-blank, at most 200 characters, unique, free of planning identifiers; `render()` output is unchanged; every label and reason appears on the guide page.
- No change to what is refused. Merged to `main` with green CI.

## Not covered

- The four "pending" reasons must be rewritten or the entries removed when plans 62 to 64 land (generic value class, F-bounded shapes). The enum KDoc still cites planning history and is to be cleaned.
