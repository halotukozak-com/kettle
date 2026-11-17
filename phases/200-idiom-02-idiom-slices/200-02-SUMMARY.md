---
phase: 200-idiom-02-idiom-slices
plan: 02
requirements: [IDIOM-02]
completed: 2026-11-17
status: deferred, decision needed
---

# 200-02 Summary: requireNotNull to sealed variants (deferred)

No code changed, no branch or PR kept.

## Finding

Re-measured on main (972abf16a): 25 `requireNotNull`/`checkNotNull` sites in main code, not 32. They fall into three groups:

- `RuntimeBackingSpec.moduleInternalName` (CaseClass, EnumClass, ValueClass, ModuleFacade): 7 sites (CaseClassRuntimeBacking, EnumRuntimeBacking, four in RuntimeBackingPass). Making the field non-null on those variants only moves the throw into `RuntimeBackingSpecBuilders.allFor` and the codec, because the builder gets the module from `Scala3SourceUnit.objectDef`, which is nullable.
- `Scala3SourceUnit.objectDef`/`classDef` correlations: ModuleMapping 3, Scala3TastyEmitter 1, RuntimeBackingSpecBuilders (enum objectDef, `objectDef!!`), SealedHierarchySynthesis, CompanionSynthesis. The real invariant is "unit is a facade / enum root / case root", encoded in a data class with two nullable parts and roughly 2750 test construction sites.
- Genuine optional-input guards (codec parse of a malformed sidecar 4, `substitutes[index]` 2, label map lookup, `facadeInternalName`): these are not variant invariants and stay.

## Decision needed

A real fix is to split `Scala3SourceUnit` into sealed variants (class-only, object-only, class+companion, facade). That is a model-wide change touching mapper, emitter, tests (Rule 4 scope) and cannot be behaviour-neutral by local edits. Options: (a) approve the Scala3SourceUnit split as its own phase; (b) close row 5 as Deferred with this reason. Row 11 (`as?`) in 200-04 does not depend on it in practice.
