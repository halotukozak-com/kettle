---
phase: 216-perf-census-01-census-of-superlinear-sites
plan: 02
status: partial
---
# 216-02 summary (partial)

Local scratch probes measured the pickler recursion sites, sibling lookup, classpath-index reads and a kotlin-stdlib derivation. Three quadratic re-copy sites are confirmed (RuntimeBackingSpec nested builders, type-argument pickling, TypeRef.toString). Static suspects 4.1, 3.3, 1.4 and 1.13/3.1 were refuted or downgraded. Details: `216-02-MEASUREMENTS.md`.

Not done: CI-only runs, per-stage split, Area 8, I/O call counts, several probe rows. No PR, no repo changes. Requirement PERF-01 is not complete.
