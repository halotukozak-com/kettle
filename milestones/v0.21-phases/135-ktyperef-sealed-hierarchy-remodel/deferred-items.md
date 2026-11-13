# Phase 135 deferred items

## (a) The flat-shape bridge and its remaining callers

`KTypeRef`'s companion `operator fun invoke` (the validating flat-shape bridge, re-running the old
`require()` verbatim) still has 317 real construction-site callers across 5 modules (census item a) and
cannot be deleted:

- Both real producers — `IrModuleExtractor.kt` (`kettle-compiler-plugin`, the Kotlin IR path) and
  `MetadataClassExtractor.kt`/`MetadataTypeMapperImpl.kt` (`kettle-metadata-frontend`, the
  `.kotlin_metadata` path) — construct every `KTypeRef` through the flat bridge, including
  `IrModuleExtractor.kt:648`'s and `MetadataTypeMapperImpl.kt:357`'s own `isTypeParameterRef = false`
  arguments (census item f). Moving either producer to `KTypeRef(KTypeRef.Named(pkg), ...)` directly would
  let it drop that now-redundant flag — a real simplification, but a separate change from this phase's
  scope (zero behavior change to the flat shape, not a producer rewrite).
- `kettle-mapper`'s 32 construction sites and `kettle-tasty-emitter`'s 3 stay on the bridge for the same
  reason as `kettle-model`'s own 3 named-constant sites (`INT`, `STRING`, etc. — those were migrated to
  `Named(kotlinPkg)` directly by this phase, since they live inside `KTypeRef`'s own companion; call sites
  outside the companion were not touched).
- ~300 test sites across all 5 modules construct via the flat bridge directly; migrating them was
  explicitly out of scope — the bridge's whole purpose is to keep them compiling unchanged.

Deleting the bridge entirely needs every caller's package parameter typed non-null first (so the bridge's
own `require()` becomes unreachable), which is not true of any producer or test site today.

## (b) Test-side null-checks of the computed `packageName` — foreign-dirty, left as-is

Two test-source sites still null-check `KTypeRef.packageName` (census item e, test-source half), both in
files that were foreign-dirty (owned by a different concurrently-running session) throughout this phase:

- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt:23` —
  `assertNull(ref.packageName)`. A valid assertion either way: `packageName` is still a real (now computed)
  property, so this assertion's behavior is unchanged by the remodel. Nothing to migrate.
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/PermittedSubclassesExtractionTest.kt:90` —
  a private `KTypeRef.internalName()` test helper built on `packageName?.let { ... }`. Could be rewritten
  to pattern-match `shape` directly once this file is no longer under a live foreign writer; functionally
  unchanged either way since `packageName` still correctly reflects `shape`.

## (c) `isTypeParameterRef` boolean reads — kept on the computed property by design

`kettle-mapper`'s `FunctionMapping.kt:411,770,776`, `NestedClassRouting.kt:89`, and
`Scala3TypeMapping.kt:247,375` all read `KTypeRef.isTypeParameterRef` as a plain boolean (census item f).
`KotlinDecls.kt:364`'s `KSealedSubclass` init block (`require(!type.isTypeParameterRef) { ... }`) does the
same. All six are intentionally left reading the computed property rather than migrated to pattern-match
`shape` directly — the computed property exists specifically so these simple boolean-predicate call sites
don't need an exhaustive `when`. `SealedHierarchySynthesis.jvmInternalName` was the one call site that
migrated to exhaustive `when (shape)`, because it also needed the package string, not just the boolean.

## (d) Structural siblings

No new structural sibling — another model type whose `require()` cross-checks a nullable field against a
boolean flag, the same shape `KTypeRef` had before this phase — was found during this phase's work. The
census (Plan 01) and the criterion grep sweep (this plan) both scanned every `kettle-*/src` null-check and
`require()` site touching `packageName`/`isTypeParameterRef`; the only other nullable-`packageName` types
encountered (`KFileDecl`, `Scala3TypeRef`, `Scala3ClassDef`) either carry no paired boolean flag
(`KFileDecl`) or were already remodeled by Phase 125 (`Scala3TypeRef`/`Scala3ClassDef`, INVARIANT-01).
REQUIREMENTS.md's own Out-of-Scope row for INVARIANT-06 anticipated this outcome; recorded here as "none
observed" rather than silently dropped.

## (e) Phase 125 deferred item (b) — RESOLVED by this phase

Phase 125's own `deferred-items.md` item (b) named `KotlinDecls.kt`'s `KTypeRef` as deferred pending
INVARIANT-01's outcome, and sketched a literal mirror of `Scala3TypeRef`'s full sealed-outer-class design
(sealed base + nested data-class subtypes, each storing only its own fields) as the reusable pattern.

This phase's research found `KTypeRef`'s real shape diverges from that assumption: only ONE real
`require()` (not four), and 6 of its 10 non-identity fields (`isNullable`, `isInterface`, `isValueClass`,
`valueClassUnderlying`, `valueClassHasExtraSupertype`, `overridesPrimitiveGenericSupertypeMember`,
`abbreviation`, `typeArguments`) are genuinely shared across both shapes, not variant-owned — a literal
mirror would have forced 6 new `withX`-style copy helpers (Phase 125's own blast radius was 1 shared field)
instead of the 1 this phase actually needed. INVARIANT-06 is RESOLVED with a smaller, deliberately
different design: `KTypeRef` stays one `data class`, and only the single real invariant moves into a
nested `sealed interface Shape` (`Named(packageName)` / `TypeParam`), with `packageName`/
`isTypeParameterRef` becoming computed properties over `shape`. The companion `operator fun invoke` bridge
plays the same zero-migration role Phase 125's own flat-shape factory played. See
`135-GATE-EVIDENCE.md`'s Criteria section and `135-03-SUMMARY.md` for the full before/after proof.
