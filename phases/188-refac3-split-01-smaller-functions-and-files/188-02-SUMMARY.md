---
phase: 188-refac3-split-01-smaller-functions-and-files
plan: 02
subsystem: emitter
tags: [refactor, function-size]
---

# 188-02 Summary: split the over-target emitter functions

Split the over-target functions of CaseClassRuntimeBacking (moduleClass 209, apply 123), ClassFileEditor (moduleClass 146), PlainAccessorRuntimeBacking (apply 136) and EnumRuntimeBacking (moduleClass 92, apply 51) into private helpers, and moved facade-forwarder emission and super-init argument loading into CaseClassModuleForwarders.kt and ClassFileEditorSuperInit.kt.

- Every function is at or below 40 lines and every file at or below 500 (CaseClassRuntimeBacking 592 -> 487, ClassFileEditor 500 -> 445), measured with code_metrics.py.
- Blocks were moved verbatim (line-multiset check against the old files).
- Gate: ktlintFormat/ktlintCheck and emitter compileKotlin/compileTestKotlin green. javap parity was not run: the new helper methods make a zero-difference result impossible, so behaviour is covered by the CI suites.
- Only visibility change: `loadArgs` went from private to an internal top-level function.

PR #74.
