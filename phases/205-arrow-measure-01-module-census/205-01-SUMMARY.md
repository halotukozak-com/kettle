---
phase: 205-arrow-measure-01-module-census
plan: 01
requirements: [ARROW-01]
completed: 2026-11-15
---

# 205-01 Summary: generated list of every io.arrow-kt module

## Delivered

- `.github/scripts/arrow_modules.py` picks the stable `arrow-core` release that is at least 14 days old (by the POM `Last-Modified`) and lists every `io.arrow-kt` coordinate published at it, straight from Maven Central. Standard library only; the network is used only by the script itself. The source is injectable, so tests run offline on small inline POM, metadata and listing strings.
- `.github/scripts/test_arrow_modules.py`: 19 tests (release age and stability rules, platform-suffix filter, classifier, rendered file, error path).
- `kettle-testkit/arrow-census-modules.txt` generated at release 2.3.0: 31 coordinates, 27 candidates (22 multiplatform, 5 JVM-only) and 4 exclusions (BOM, version catalog, optics compiler plugin, optics KSP plugin).
- `kettleArrowRelease=2.3.0` in `gradle.properties`.
- Merged to `main` with green CI.

## Not covered

The candidate list is a proposal. Modules whose third-party runtime class path may not resolve are marked pending a decision; the final scope is decided after the census run (205-04).
