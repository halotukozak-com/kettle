---
phase: 180-pins-companion-01-companion-nested-types-and-real-class-names
plan: 02
requirements: [PINS-05]
completed: 2026-11-15
---

# 180-02 Summary: refuse non-identifier nested class names

## Delivered

- A real nested class whose own name is not a plain identifier (`` `Weird name` ``) is refused early with a diagnostic naming the class, instead of compiling and failing with `NoClassDefFoundError`. It is not emitted under another name. A new `UnsupportedFeature` entry carries the reason.
- Fixtures `unsup151-52-real-class-unreachable` and its `-jar` twin rewritten to assert the refusal; `unsup151-52-nested-class-name-refused` and `unsup151-15-control-nested-class-name` gain the class-level warning in `expected.warnings`.
- `ObjectNestedDeclarationsMappingTest` updated to the new contract; `docs/guide/unsupported-constructs.md` updated.
- Merged to `main` as PR #95 (plans 01 and 02 together; budget 62 to 54 covers both).

## Not covered

None for this plan.
