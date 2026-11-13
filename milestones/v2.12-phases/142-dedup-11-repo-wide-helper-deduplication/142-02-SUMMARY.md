# Phase 142 Plan 02: classNamed and metadataCarryingClassBytes dedup Summary

Consolidated two duplicated test helpers into one shared definition each, with zero behavior change.

## Verdicts
| Helper | Verdict | Target | Copies removed |
|--------|---------|--------|----------------|
| classNamed | CONSOLIDATE | kettle-metadata-frontend MetadataFixtures.kt (public top-level) | DataEnumSealedExtractionTest, PermittedSubclassesExtractionTest (bodies byte-identical) |
| metadataCarryingClassBytes | CONSOLIDATE | new kettle-consumer-support ClassFileFixtures.kt (internal top-level) | KettleDoctorReportTest, KotlinJarClassifierTest (bodies byte-identical; no existing helper in other test files) |

## KEEP
- ClassifierRefNormalizationTest.classNamed (R-DIVERGE): recursive search over nested classes returning KClassDecl with a custom error message, versus `single` over top-level classes in the others. Different semantics, kept private.

## Verification
- Targeted `:kettle-metadata-frontend:compileTestKotlin :kettle-consumer-support:compileTestKotlin` passed (first attempt hit a transient Kotlin build-tools failure, rerun clean).
- Scan/group-check scripts, IDE duplicate lint (idea MCP unavailable: UNMEASURED) and CI before/after counts were not run here; CI run id and per-module totals are pending the orchestrator push.
- Foreign dirty files: none (main tree clean at start). Edited in the main tree, no worktree.
