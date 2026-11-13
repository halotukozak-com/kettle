# Milestone version renumbering

On 2026-11-13 every milestone label was renumbered from the original `v1.0`..`v2.17` scheme to pre-1.0 versions (`v0.1`..`v0.26`), because `1.0.0` is reserved for the first public release. The mapping is sequential: `v1.N` became `v0.(N+1)` and `v2.N` became `v0.(N+9)`. It was applied in a single pass (never chained) to all planning documents, to milestone file and directory names under `milestones/` and `research/`, and to STATE.md and ROADMAP.md. Third-party versions (for example scala-cli `v1.17.1`, tasty-query `v1.8.0`, Scala `v2.13.18`) and bare `v1`/`v2` or `v1.x` wording were left unchanged. Local git tags were not renamed by this change.

| Old | New |
|-----|-----|
| v1.0 | v0.1 |
| v1.1 | v0.2 |
| v1.2 | v0.3 |
| v1.3 | v0.4 |
| v1.4 | v0.5 |
| v1.5 | v0.6 |
| v1.6 | v0.7 |
| v1.7 | v0.8 |
| v2.0 | v0.9 |
| v2.1 | v0.10 |
| v2.2 | v0.11 |
| v2.3 | v0.12 |
| v2.4 | v0.13 |
| v2.5 | v0.14 |
| v2.6 | v0.15 |
| v2.7 | v0.16 |
| v2.8 | v0.17 |
| v2.9 | v0.18 |
| v2.10 | v0.19 |
| v2.11 | v0.20 |
| v2.12 | v0.21 |
| v2.13 | v0.22 |
| v2.14 | v0.23 |
| v2.15 | v0.24 |
| v2.16 | v0.25 |
| v2.17 | v0.26 |
