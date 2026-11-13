---
phase: 05-sealed-hierarchies
plan: 04
subsystem: mapper
tags: [kotlin-to-scala3, sealed-classes, sealed-traits, child-annotation, kettle-mapper]

# Dependency graph
requires:
  - phase: 05-sealed-hierarchies
    provides: "05-02's KClassDecl.isSealed/sealedSubclasses/KSealedSubclass (extractor-populated,
      direct-children-only) and 05-03's Scala3Annotation typeArgument/termArgumentPackage @Child shapes
      plus the settled SEALED-before-TRAIT flag order in Scala3TreePickler"
provides:
  - "SealedHierarchySynthesis.childAnnotations()/unrepresentableReason() -- the sealed synthesis rules,
     stateless and independently testable, mirroring EnumSynthesis"
  - "KotlinToScala3Mapper.mapClassDef wires isSealed/isAbstract/annotations from the same code path for a
     root and an intermediate sealed node, with no root-detection logic anywhere"
  - "KotlinToScala3Mapper.mapObjectDef resolves classParent from decl.superClass, so an object sealed
     subtype of a sealed CLASS keeps that class as its Scala 3 parent instead of always defaulting to
     java.lang.Object"
  - "sealedChildMappingFailureReason()/typeParamIsMappable() -- closes the plan-checker-flagged gap: a
     top-level sealed child that itself fails to map (bad superClass/superInterfaces/ctorParams/type
     parameters, missing from the module, or non-public) now also refuses to seal, instead of leaving a
     dangling @Child"
affects: [05-06-sealed-tasty-acceptance]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "SealedHierarchySynthesis.unrepresentableReason() takes an optional childMappingFailureReason
       lambda (default: every child maps cleanly) so the stateless synthesis object stays independently
       testable while the mapper supplies the real, module-aware failure check at the real call site"
    - "A module-wide topLevelDeclsByFullName index, built once per KotlinToScala3Mapper.map() call, lets
       a sealed parent look up a sibling child's own declaration even when it lives in a different file --
       needed to predict whether that child will itself map successfully, without a recursive trial
       mapping (bounded by direct field checks, so it cannot loop through a chain of intermediate sealed
       nodes)"

key-files:
  created:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SealedMappingTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "Resolved the plan-checker's flagged gap (unrepresentableReason guards empty/non-top-level children
     but not a top-level child that fails to map for an unrelated reason) by EXTENDING
     unrepresentableReason with a childMappingFailureReason lambda, not by documenting it as an accepted
     risk -- the gap is real and reachable (e.g. a top-level data-class child with an unrepresentable
     generic constructor-parameter type still appears in sealedSubclasses and still fails mapClassDef), so
     'prove it cannot happen' would have been factually wrong. See <deviations> below for full reasoning."
  - "The child-mapping-failure check is a direct field-level predictor (superClass/superInterfaces/
     primaryConstructorParams/typeParameters checked via Scala3TypeMapping.unrepresentableReason and a
     typeParamIsMappable mirror of mapTypeParam's own success condition), not a recursive call into
     mapClassDef/mapObjectDef -- avoids any risk of infinite recursion through nested sealed hierarchies
     and avoids duplicate diagnostics from a discarded trial run"
  - "SEALED-01/SEALED-02/SEALED-03 deliberately remain [ ] Pending in REQUIREMENTS.md -- this plan drives
     the mapper with hand-built KClassDecl trees only, no real kotlinc/scalac involved yet; only 05-06 may
     tick those boxes, per this plan's own success_criteria"

# Metrics
duration: 45min
completed: 2026-08-25
---

# Phase 5 Plan 4: Sealed Hierarchy Mapper Summary

**`KotlinToScala3Mapper` now turns any `KClassDecl` with `isSealed = true` into a Scala 3 sealed trait or sealed abstract class carrying one `@Child` per direct subclass, or safely downgrades it to an ordinary open type with a diagnostic whenever ANY direct child — nested, missing, or simply unrepresentable — cannot itself be emitted.**

## Performance

- **Duration:** ~45min
- **Completed:** 2026-08-25
- **Tasks:** 2/2 completed
- **Files modified:** 3 (2 created, 1 modified)

## Accomplishments

- `SealedHierarchySynthesis` (new, mirrors `EnumSynthesis`/`CaseClassSynthesis`) provides
  `childAnnotations()` (one `@scala.annotation.internal.Child` per direct subclass — a type-shaped argument
  for a class child, a top-level term-shaped argument for an object child) and `unrepresentableReason()`
  (the refuse-to-seal safety rule).
- `KotlinToScala3Mapper.mapClassDef` wires `isSealed`/`isAbstract`/`annotations` from
  `SealedHierarchySynthesis` uniformly for a sealed root AND an intermediate sealed node — proven by a
  dedicated test (`Root` -> `Nested` -> `Leaf`) that both `Root` and `Nested` get their own correct
  `@Child` list from the identical code path, with zero `isRoot`/`rootSealed`/`topOfHierarchy`-style
  branching anywhere in `kettle-mapper/src/main` (grep-verified).
- `isAbstract = decl.isAbstract && !isTrait` is now set on every `Scala3ClassDef`: a Kotlin `sealed class`/
  `abstract class` carries Scala 3's ABSTRACT flag; a trait never does (a Scala 3 trait is implicitly
  abstract, and Phase 3's already-frozen trait output must not change).
- `mapObjectDef` now reads `decl.superClass` (mirroring `mapClassDef`'s own superClass handling, including
  its diagnostic-and-bail behaviour on an unrepresentable parent) so a Kotlin `object` sealed subtype of a
  sealed CLASS keeps that class as its `Scala3ObjectDef.classParent`, instead of always defaulting to
  `java.lang.Object`. No `kettle-tasty-emitter` change was needed — `Scala3TreePickler.moduleClass()`
  already honours `classParent` via `classParentApply` (verified: `git diff --stat kettle-tasty-emitter/src/main`
  is empty for this plan).
- Closed a real gap the plan review flagged (see `<deviations>`): a TOP-LEVEL sealed child that itself
  cannot be mapped — an unrepresentable constructor-parameter/superClass/superInterface type, an
  unrepresentable type parameter, a non-public declaration, or simply absent from the module — now ALSO
  unseals the hierarchy with a diagnostic, exactly like the already-planned nested-child case.
- 15 new tests in `SealedMappingTest.kt` cover every `<behavior>` bullet from both tasks plus the new
  child-mapping-failure case, all following the "hand-build a `KModule`, run the real mapper, assert on the
  resulting `Scala3ClassDef`/`Scala3ObjectDef` and on `diagnostics`" style established by
  `EnumMappingTest`/`DataClassMappingTest`.

## Task Commits

Each task was committed atomically, following strict TDD (RED confirmed before GREEN):

1. **Task 1: SealedHierarchySynthesis and sealed-root mapping** — `89544a7` (feat)
2. **Task 2: Object subtypes keep their sealed parent** — `2ffdf58` (feat)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt` — new: `childAnnotations()`
  and `unrepresentableReason()` (with the `childMappingFailureReason` extension point), mirroring
  `EnumSynthesis`'s stateless, independently-testable shape.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `mapClassDef` wires the
  sealed synthesis; `mapObjectDef` resolves `classParent` from `decl.superClass`; new
  `topLevelDeclsByFullName` module-wide index plus `sealedChildMappingFailureReason()`/
  `typeParamIsMappable()` private helpers; class KDoc extended with a Phase 5 paragraph.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SealedMappingTest.kt` — new: 15 tests, 10 under the
  default "sealed root/intermediate mapping" section, 5 under `// --- Phase 5 (05-04): object subtypes ---`.

## The Refuse-to-Seal Diagnostic Text (for 05-06)

`SealedHierarchySynthesis.unrepresentableReason()` returns one of three reasons, each wrapped by
`KotlinToScala3Mapper.diagnostic("sealed interface"|"sealed class", decl.fullName, reason)` into a line of
the exact shape `"$kind $fullName: $reason"`:

1. **No subclasses:** `"it declares no subclasses in this module, so a Scala 3 sealed type would have no cases"`
   — contains the substring `"no subclasses"`.
2. **A non-top-level (nested) child:** `"its subclass(es) <dotted names> are declared inside another class
   body, which Kettle does not emit; it is emitted as an ordinary open type instead, so Scala 3
   exhaustiveness checking will not apply to it"` — contains the substring `"exhaustiveness"`.
3. **A top-level child that itself fails to map (new in this plan):**
   `"its subclass <dotted name> cannot itself be mapped to Scala 3 (<reason>); a Scala 3 consumer must
   never see a sealed hierarchy whose @Child points at a declaration Kettle does not emit, so it is emitted
   as an ordinary open type instead"` — contains the substring `"cannot itself be mapped"`. `<reason>` is
   whichever `Scala3TypeMapping.unrepresentableReason`-style message applies (e.g. `"applied generic type
   ... is not representable in Phase 3"`), or `"no public top-level declaration named ... was found in
   this module"`, or `"<name> is not public"`, or `"one of <name>'s type parameters is not representable"`.

All three are asserted verbatim (by substring) in `SealedMappingTest.kt`.

## Deviations from Plan

### Auto-fixed / Extended Issues

**1. [Rule 2 - missing critical functionality, per this plan's own explicit note] Extended `unrepresentableReason` to fail-safe when a top-level child itself fails to map**

- **Found during:** Task 1, before writing any test — the orchestrator's note called this out explicitly
  as a known plan-checker warning to resolve, with two options: prove it can't happen, or extend the
  fail-safe.
- **Why "prove it can't happen" was rejected:** it is factually possible today. `KSealedSubclass` only
  requires `isTopLevel = true` and a named (non-type-parameter) type; nothing about being reported as a
  sealed subclass by Kotlin's frontend implies the child's OWN declaration will successfully map through
  `mapClassDef`/`mapObjectDef` (e.g. a top-level data-class child with a `List<Int>`-typed constructor
  parameter is reported as a perfectly normal top-level sealed subclass, and still fails `mapClassDef`'s
  own ctor-param check). Emitting `@Child` at such a child regardless would put a Scala 3 consumer in
  exactly the situation `SealedHierarchySynthesis`'s own KDoc warns about for the nested case: an
  exhaustive-looking `match` with no real symbol backing one of its branches.
- **Fix:** `SealedHierarchySynthesis.unrepresentableReason()` gained an optional
  `childMappingFailureReason: (KSealedSubclass) -> String? = { null }` parameter (default keeps the object
  itself stateless/pure for direct unit testing). `KotlinToScala3Mapper` supplies the real check via a new
  private `sealedChildMappingFailureReason()`, backed by a module-wide `topLevelDeclsByFullName` index
  (built once per `map()` call, since a sealed child may live in a different file than its parent). The
  check mirrors, field-by-field, the exact conditions that already make `mapClassDef`/`mapObjectDef`
  return null: an unrepresentable `superClass`/`superInterfaces`/`primaryConstructorParams` entry (via
  `Scala3TypeMapping.unrepresentableReason`), an unrepresentable type parameter (new `typeParamIsMappable`,
  mirroring `mapTypeParam`'s own success condition), a non-public child, or a child not found in the module
  at all. It deliberately does NOT recursively call `mapClassDef`/`mapObjectDef` (which would risk
  recursion through a chain of intermediate sealed nodes and would double-report diagnostics); it
  re-derives success/failure from the child's own declared shape instead.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt`,
  `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`.
- **Tests added:** `a sealed hierarchy is unsealed when a top-level child itself fails to map` and
  `a sealed hierarchy is unsealed when a child is not found anywhere in this module` in
  `SealedMappingTest.kt`.
- **Verification:** Both new tests pass; the existing 13 tests (including the 4 happy-path sealed-mapping
  tests, which now construct real sibling `KClassDecl`s for every child so this new check does not
  spuriously unseal them) all pass; whole `:kettle-mapper:test` module green.
- **Committed in:** `89544a7` (Task 1 commit).
- **Residual scope note:** this check does not attempt to detect every conceivable mapping failure (e.g.
  a name-collision diagnostic from a data-class companion, which is orthogonal to sealedness and does not
  change whether the child's own `.tasty` is emitted); it covers exactly the conditions that make
  `mapClassDef`/`mapObjectDef` themselves return `null`, which is the only way a child's `.tasty` ends up
  never emitted.

**Total deviations:** 1 (Rule 2, explicitly requested by the orchestrator's note; not a self-discovered
architectural change — no user decision was required since the note itself specified the two acceptable
resolutions and this is the more correct of the two).

## Issues Encountered

None beyond the transient, previously-documented `:kettle-tasty-emitter:test` Gradle daemon race from a
concurrent session (05-05 running in parallel against the same module) — one `EOFException` build failure
that disappeared on an immediate retry with no code changes, confirming it was infrastructure noise, not a
real regression. `git diff --stat kettle-tasty-emitter/src/main` stayed empty throughout this plan's
execution, confirming this plan itself made zero emitter changes.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- `SEALED-01`/`SEALED-02`/`SEALED-03` deliberately remain `[ ]` Pending in `REQUIREMENTS.md` — this plan
  drives the mapper with hand-built `KClassDecl` trees only; no real kotlinc or scalac has run against this
  code yet. Only 05-06 (real Kotlin source through the real pipeline, against a real scalac) may tick
  these boxes.
- 05-06 can now drive `KotlinToScala3Mapper` with genuine Kotlin-derived sealed hierarchies (from 05-02's
  real IR extraction) all the way through `Scala3TreePickler` (05-03) to a real `.tasty`, and assert real
  scalac accepts and exhaustiveness-checks it — including asserting on the exact refuse-to-seal diagnostic
  text this plan freezes (see the dedicated section above).
- No blockers for 05-05/05-06.

---
*Phase: 05-sealed-hierarchies*
*Completed: 2026-08-25*

## Self-Check: PASSED

- FOUND: kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt
- FOUND: kettle-mapper/src/test/kotlin/dev/kettle/mapper/SealedMappingTest.kt
- FOUND: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt modified (SealedHierarchySynthesis wiring, sealedChildMappingFailureReason, mapObjectDef classParent)
- FOUND commit 89544a7 (git log)
- FOUND commit 2ffdf58 (git log)
- `./gradlew :kettle-mapper:test` — BUILD SUCCESSFUL (74 tests)
- `./gradlew :kettle-mapper:test :kettle-model:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test` — BUILD SUCCESSFUL
- `grep -rn "isRoot\|rootSealed\|topOfHierarchy" kettle-mapper/src/main` — no matches (no root-detection logic)
- `grep -rn "sealedSubclasses" kettle-tasty-emitter/src/main` — no matches (pickler stays model-driven)
- `git diff --stat kettle-tasty-emitter/src/main` — empty (Task 2 needed no emitter change)
- `grep -n "Scala3ClassDef(" kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — enum path's construction (line 247, inside `mapEnumClass`) unchanged
