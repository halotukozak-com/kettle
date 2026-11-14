---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 36
subsystem: mapper, emitter, metadata-frontend, compiler-plugin
tags: [reified, ClassTag, bytecode-rewrite]
requirements: [UNSUP-ZERO-01]
status: merged via PR #42 (open); main CI run not yet confirmed green
completed: 2026-11-14
---

# Phase 151 Plan 36: reified top-level functions as `using ClassTag` clauses Summary

Top-level inline functions whose reified markers are only `is`, `as` or `T::class.java` derive as `def f[T: ClassTag](x: Any)`; the body is a bytecode rewrite of the Kotlin fallback.

## What landed

- `ReifiedClassVariantRewriter` swaps each marker placeholder for the tag's class. `is`/`as` use the boxed class (primitive type arguments behave like Kotlin); the class literal keeps the raw class.
- CI found two defects after the first push: the rewriter refused a type instruction on `arrow/core/None` (fixed: a public class of the same input is accepted, three tests); the Arrow baseline still named the retired "nested class" (cleared by merging `main`).
- Still refused: `typeOf`, enum kind, `as?`, member functions, default/vararg/context params, try/catch/switch/invokedynamic, delegation in plugin mode.
- Status: PR #42 open, not merged. Per-library reified counts (ktor-server-core, kotest-assertions-core, arrow) come from CI.
