# Phase 187: Replace Reinvented Wheels - Context

Milestone v0.26 item (3): hand-rolled helpers that the Kotlin stdlib, kotlinx libraries or the JDK already provide.

## Method
- The census (METRICS.md / `.planning/tools/code_metrics.py` function sizes plus a targeted grep list; IDEA findings only if the optional 185-02 was run) produces candidates: manual `indexOfFirst`/loop scans, hand-written `chunked`/`windowed`/`zip`, custom `Pair`/`Triple` wrappers, home-made `Path`/`File` joins and temp-dir helpers, `use`-less closing, string builders replaceable by `buildString`/`joinToString`, hand-rolled `ZipFile` reading (skill kettle-zipfile-wrapper owns the sanctioned wrapper), `Optional`/null helpers duplicating `?.let`/`takeIf`.
- Every candidate is judged: is the stdlib form equivalent in edge cases (empty input, ordering, null, Unicode)? Where not equivalent, the helper stays and the reason goes in the table. A characterisation test pins the edge case BEFORE the swap.
- Not in scope: rewrites for style only (v0.30), and anything that changes emitted bytes.
