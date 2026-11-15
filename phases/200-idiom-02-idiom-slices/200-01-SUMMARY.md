---
phase: 200-idiom-02-idiom-slices
plan: 01
requirements: [IDIOM-02]
completed: 2026-11-15
---

# 200-01 Summary: low-risk idiom rows

## Delivered

- Seven `forEach` lambdas became plain `for` loops in `MultiReleaseJarSupport`, `MetadataModuleExtractor` (two), `InheritedPropertyNames`, `TastyAttributionPass` and `NameTableWriter` (two). This removed the `return@forEach` early exits and an empty `if` branch.
- `DerivedJarAssembler` reads the manifest bytes straight from the entry stream instead of re-looking it up by name and asserting non-null (one `!!` removed).
- `ZipFile.kt` changed alongside, with 4 tests in `ZipFileTest`.
- No public signature changed. Merged to `main` as PR #92.

## Not covered

- Skipped on purpose, per the PR: the other two `!!` sites (a post-`reason {}` unwrap and a `when`-branch unwrap would only move the failure), `else -> throw` catch-alls over strings, `else null` ternaries that are already idiomatic, and `as T` casts that are overload upcasts, reflection results or erased generics. The planned 26-site count was therefore not reached; the rest is Deferred by reason, not applied.
