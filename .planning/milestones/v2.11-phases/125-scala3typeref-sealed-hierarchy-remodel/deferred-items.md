# Phase 125 deferred items

## (a) The flat-shape factory and its remaining callers

`Scala3TypeRef`'s companion `operator fun invoke` (the validating flat-shape factory, re-running R1-R4)
still has real callers and cannot be deleted yet:

- `RuntimeBackingSpecBuilders.kt` (3 sites) — inside the still-off-limits-to-this-phase
  `kettle-tasty-emitter/.../classfile/` zone at planning time; the milestone-wide exclusion on that
  directory was lifted mid-phase (see Criterion 5's correction in ROADMAP.md), but migrating these 3 call
  sites was not part of this phase's own scope and was not attempted. Re-check this item alongside
  DECOMP-01 (Phase 129, RuntimeBackingPass.kt Decomposition), which already touches the same directory.
- `kettle-mapper`'s own construction sites — stay on the factory by design while the package field they
  read from is `NonEmptyString?` (`Scala3ObjectDef.packageName`, `Scala3ClassDef.packageName`). A later
  change that types the package as non-null upstream (at the model level) could move these to
  `TopLevel`/`Nested` directly and then let the factory be deleted.
- `Scala3TreePickler.kt`'s own `nestedObjectMembers`'s `standaloneOwner` site — same reason
  (`Scala3ObjectDef.packageName` is nullable); Plan 03 measured this fresh and confirmed the research's
  assumption that it could migrate was wrong.
- Various test suites across `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter` construct via the
  flat factory directly; left as-is since migrating ~300+ existing call sites to per-variant constructors
  was explicitly out of scope (the factory's whole purpose is to keep them compiling unchanged).

## (b) INVARIANT-06 (`KTypeRef`)

`kettle-model/.../KotlinDecls.kt:86-91`'s `KTypeRef` carries the same nullable-field tagged-union shape as
`Scala3TypeRef` did, on a smaller scale. Was deferred pending INVARIANT-01's outcome — now unblocked.

A validated pattern is now available from this phase, reusable for `KTypeRef`:
- sealed base + nested data-class subtypes, each storing only its own fields, no stored nullables on the
  base
- `final override fun toString()` on the base — required, confirmed via a compiled probe: without it, each
  data-class subtype silently regenerates its own `toString()` instead of inheriting one
- a validating companion `operator fun invoke` flat-shape factory, re-running the old constructor's
  `require()`s verbatim, dispatching to the matching variant — preserves existing flat-construction call
  sites with zero migration
- a `withX(...)`-style copy replacement for the one property every variant shares, in place of a positional
  `.copy(...)` that breaks the moment variants have different shapes

Caution carried forward: a same-module smart-cast on a base-type property breaks the moment the type goes
sealed with an `open`/custom-getter base property (`JvmErasure.kt` needed migrating to exhaustive `when`
dispatch for exactly this reason in Plan 02). Any `KTypeRef`-typed property read via smart-cast instead of
`when` dispatch will need the same treatment.

## (c) `namesOwnerClass` asymmetry — observation, not a fix

`Scala3TreePickler.kt`'s `namesOwnerClass` compares `ref.packageName == owner.packageName && ... &&
ref.owner == owner.owner` against a `Scala3ClassDef`. Under the sealed type: an `Alias` ref CAN match its
owner class (both carry a package); a `Nested` ref can NEVER match a nested `ClassDef`, because
`Scala3ClassDef` keeps its own package field while a `Nested` ref has none (its qualifier comes from its
owner chain, not a stored package). This asymmetry was present before the remodel and preserved, per
Plan 03's explicit decision not to touch `namesOwnerClass` (confirmed byte-for-byte unchanged in both Plan
03 and the Phase 125 gate). Recorded here as an observed property of the design, not something to fix.

## (d) Stale KDoc in `Scala3TypeMapping.kt`

`Scala3TypeMapping.kt`'s `ownerQualified` KDoc still shows the pre-remodel flat-constructor spelling
(`Scala3TypeRef("", Name("Left"), ...)`), which no longer matches the sealed type's real shape. Recorded
for the Phase 128 comment-cleanup sweep (Build Hygiene, Semantic Helper & Comment Cleanup) rather than
fixed here, since Phase 125's own scope was the production code, not a comment-only pass across files this
phase didn't otherwise touch.

## (e) Phase 124's deferred `Scala3TypeRef.dottedName` item — RESOLVED

Phase 124's own `deferred-items.md` recorded `Scala3TypeRef.dottedName`'s package/simple-name join as an
out-of-scope site for `DEDUP-08`'s `qualifiedName` helper. Resolved by Plan 125-02: `dottedName` (now a
member of the sealed `PackageRooted` interface) uses the shared `qualifiedName` helper. No further action
needed.
