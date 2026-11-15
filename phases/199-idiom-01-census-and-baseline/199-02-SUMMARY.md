---
phase: 199-idiom-01-census-and-baseline
plan: 02
requirements: [IDIOM-01]
completed: 2026-11-14
---

# 199-02 Summary: ranked slice list

`RANKED-LIST.md` holds the ranked rows (lens fixes R1 to R11, inline audits I1 and I2, value-class candidates V1 to V6), each with module, file, site count, risk, proof type and the owning phase.

## Findings that changed the plan

- The 14 queued model fields and the RuntimeBackingSpec forwarder cluster are already `NonEmptyString`, so the migration to a name type needs no batch (V5 and V6 are closed).
- The main-source construction sites are under 110; the roughly 3400 in the earlier estimate are test-heavy.

## User approval (2026-11-14)

"Name" is `NonEmptyString`; V2, V3 and V4 are in; the `.let` row covers only chains of three or more or nested ones, not wholesale. The order of slices is fixed by the ordering note in the list.
