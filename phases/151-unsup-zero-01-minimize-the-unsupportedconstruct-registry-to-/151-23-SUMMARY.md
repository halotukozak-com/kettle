---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 23
subsystem: model, docs
tags: [registry, retire, KDoc]
requirements: [UNSUP-ZERO-01]
status: merged via PR #43; main CI run not yet confirmed green
completed: 2026-11-14
---

# Phase 151 Plan 23: retire NESTED_CLASS and restate the nested, inner and sealed KDocs Summary

`NESTED_CLASS` is retired (zero raise sites); the KDoc and docs of the three constructs that stay now describe only live shapes.

## What landed

- `NESTED_CLASS` deleted; pin test added first. Missing `@Test` on the plan 20 retired-categories test added.
- `NESTED_TYPE_REFERENCE`, `INNER_CLASS`, `SEALED_HIERARCHY_NOT_EMITTABLE` stay: each still has a live raise site.
- Not proven as genuine limits, so lift candidates (postponed by the user): inner data class, inner class in object or companion, the non-disagreement sealed triggers. `NESTED_TYPE_REFERENCE` stays unconfirmed until its fixtures are green in CI.
- Local: targeted `kettle-model`/`kettle-mapper` tests and `compileTestKotlin`. Everything else CI-pending.
