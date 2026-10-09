# Requirements: Kettle v2.3 — Kotlin Reflect Support

**Defined:** 2026-10-09
**Core Value:** A Kettle-derived member whose own Kotlin-declared type is `KFunction[0-9]+`/`KProperty[0-2]`/
`KMutableProperty[0-2]`/`KClass`/`KCallable` is actually usable from Scala — closing the one real, bounded
gap identified by a dedicated feasibility spike (`.planning/research/kotlin-reflect-feasibility.md`,
2026-10-08). Reflecting on an *original, unmodified* Kotlin class from Scala via `kotlin-reflect` already
works today with zero Kettle code changes (Kettle patches `.class` files in place, never touches
`@kotlin.Metadata`); this milestone covers the narrower, genuinely open gap: making the *type itself* of a
Kettle-derived `KFunctionN`-typed member resolve at all, and proving (not assuming) that the already-working
cases stay working.

## Scope Note

Research (`.planning/research/kotlin-reflect-feasibility.md`, confidence HIGH for the measured JVM-level
mechanism, both originally-open loops independently closed with real measurements in a follow-up session)
found this splits into two independent questions with very different sizes:

1. **`KFunctionN` (`KFunction0`/`KFunction1`/.../`KFunction22`) are Kotlin-compiler-only *fictitious*
   source-level types** — no physical `.class` file exists for any arity; real `kotlinc` erases every
   `KFunctionN` to the single, arity-less `kotlin.reflect.KFunction<R>` at the JVM level. This is the exact
   same bug shape already found and fixed once for `kotlin.FunctionN`
   (`Scala3TypeMapping.isKotlinFunctionType`). Left unmapped, a `KFunction1<Int, Int>`-typed Kettle member
   would pickle a reference to a type that does not exist, hitting the same `MissingType` failure mode.
2. **`KPropertyN`/`KMutablePropertyN`/`KClass`/`KCallable` are real, arity-preserving classes** already
   shipped in `kotlin-stdlib.jar` itself (not even `kotlin-reflect.jar`) and measured, via direct `javap`
   inspection and a real acceptance fixture run through Kettle's own production pipeline, to already flow
   through Kettle's existing generic type-mapping fallthrough correctly, with zero renaming needed and zero
   `RuntimeBackingPass` misfire. This needs a *permanent* regression test confirming it, not a mapper change
   building it — the original research's own throwaway proof was deleted after the run.

A third, measured fact shapes what's explicitly OUT of scope: once the type resolves, `KClass`/`KProperty`/
`KFunction`/`KCallable` are ordinary JVM interfaces with ordinary virtual-dispatch methods — not a
Kotlin-compiler-internal ABI needing translation the way a `suspend fun`'s CPS transform did. There is
nothing to bridge in `kettle-runtime`, and no Scala-3-side reflection facade (`scala.quoted`/`scala.reflect`)
is relevant — those solve Scala's own compile-time macro reflection, unrelated to a runtime value's
Kotlin-declared reflective shape.

## v1 Requirements

### Kotlin Reflect Support (KREFLECT)

- [x] **KREFLECT-01**: A Kettle-derived member whose Kotlin-declared type is `KFunction[0-9]+<...>` maps to a
  valid, resolvable TASTY type reference — collapsing to the real, arity-less `kotlin.reflect.KFunction<R>`
  (keeping only the return-type argument, discarding the now-unrepresentable parameter-type arguments),
  mirroring the existing `isKotlinFunctionType` mechanism in
  `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` almost verbatim. One general regex
  rule (`^KFunction[0-9]+$`) covers every arity — no per-arity table, consistent with that file's existing
  precedent. A real acceptance test proves a Scala 3 consumer can resolve and compile against a
  Kettle-derived `KFunction1`/`KFunction2`-typed member (both compiler-plugin and consumer-metadata-frontend
  paths, since `Scala3TypeMapping.kt` is shared between them).
- [x] **KREFLECT-02**: A permanent acceptance test proves `KProperty0`/`KProperty1`/`KProperty2`/
  `KMutableProperty0`/`KMutableProperty1`/`KMutableProperty2`/`KClass`/`KCallable`-typed Kettle members
  already flow through the existing generic type-mapping fallthrough correctly and derive cleanly through
  both generation paths — with zero `Scala3TypeMapping.kt`/`RuntimeBackingPass` code change needed, per the
  research's own direct `javap` + pipeline-run measurement. If the test finds a real discrepancy the
  research's measurement missed, fix it; the requirement is "proven, one way or the other," not "assumed."
- [x] **KREFLECT-03**: A permanent acceptance test proves a real Scala 3 consumer can call the full, rich
  `kotlin-reflect` introspection surface (`KClass.members`, `KCallable.parameters`/`.returnType`,
  `.call(...)`/`.callBy(...)`) against a genuinely Kettle-derived (in-place-patched) class when
  `kotlin-reflect.jar` is present on the consumer's own runtime classpath, AND that it throws the expected
  `KotlinReflectionNotSupportedError` when the jar is absent — reconfirming the measured JVM-level boundary
  (identity/name/get/invoke/simpleName/isInstance work with zero extra dependency; full declaration
  enumeration needs the real jar) as a durable regression test, not a one-off research spike.
- [ ] **KREFLECT-04**: `docs/USAGE.md` documents that a Scala consumer wanting the full/rich `kotlin-reflect`
  introspection surface must add `org.jetbrains.kotlin:kotlin-reflect` as an ordinary dependency on their own
  classpath (exactly as a Java project consuming Kotlin would) — and states which operations already work
  without it (`simpleName`/`qualifiedName`/`.java`/`isInstance`/property `.get()`/`.name`/a function
  reference's direct `.invoke(...)` call-through).
- [ ] **KREFLECT-05**: `docs/FEATURE_PARITY.md`'s "Reflective callable and property references" row is
  corrected to reflect the measured per-*operation* boundary (identity/name/get/invoke/simpleName/isInstance
  work out of the box; `.members`/`.parameters`/`.call(...)`/full declaration enumeration need the
  consumer's own `kotlin-reflect.jar`) instead of a blanket "separate and heavier mechanism" framing that
  overstated the cost of the cheap half. NOTE for whichever phase implements this: `docs/FEATURE_PARITY.md`
  has a long-standing, unrelated uncommitted edit by the project owner as of v2.2's close — read the live
  file at execution time and merge this correction into it; do not silently discard or overwrite that edit.

## v2 Requirements

Deferred to a future milestone. Tracked but not in current roadmap.

### Tooling Differentiators (KTOOL)

- **KTOOL-03**: A derivation-time or `kettle doctor` diagnostic hint when a derived class exposes a
  `KCallable`-family-typed member and the consumer's final runtime classpath is plausibly missing
  `kotlin-reflect` — research's own explicit recommendation was "a documentation note is sufficient; this is
  not a derivation-time concern" (Kettle has no way to see the consumer's final runtime classpath at
  derivation time), so this stays deferred, not dropped, in case real user confusion ever surfaces it as
  worth building.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| A Scala-3-side reflection bridge or facade for `KClass`/`KProperty`/`KFunction`/`KCallable` | Research found there is nothing to bridge — these are ordinary JVM interfaces with ordinary virtual-dispatch methods once the type resolves, ship their real implementations in `kotlin-stdlib`/`kotlin-reflect` themselves, and have no relationship to `scala.quoted`/`scala.reflect` (which solve Scala's own unrelated compile-time macro reflection) |
| New `kettle-runtime` bridge code for `kotlin-reflect` | `kettle-runtime`'s existing bridges (suspend ABI, coroutines) exist because those are genuine external-runtime-calling-convention translation problems; `kotlin-reflect` has no analogous ABI to translate — a correctly-typed reference needs no helper at all |
| A derivation-time diagnostic for a missing consumer-side `kotlin-reflect.jar` | Not observable at derivation time (Kettle never sees the consumer's final runtime classpath); deferred to v2 (KTOOL-03), not dropped |
| Per-arity `KFunction0`/`KFunction1`/.../`KFunction22` special-casing | The existing `isKotlinFunctionType`-style single-regex precedent already covers every arity with one rule; a per-arity table would be pure duplication for no additional correctness |
| `.klib`/Kotlin-Native/Kotlin-JS reflection shapes | Kettle is JVM-only by repeatedly-reaffirmed, written project scope; `kotlin-reflect`'s JVM implementation is the only one in scope |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| KREFLECT-01 | Phase 78 | Complete |
| KREFLECT-02 | Phase 78 | Complete |
| KREFLECT-03 | Phase 78 | Complete |
| KREFLECT-04 | Phase 79 | Pending |
| KREFLECT-05 | Phase 79 | Pending |

**Coverage:**
- v1 requirements: 5 total
- Mapped to phases: 5/5
- Unmapped: 0 ✓

---
*Requirements defined: 2026-10-09*
*Last updated: 2026-10-09 after Phase 78 closed — KREFLECT-01/02/03 complete (the `KFunctionN` mapper fix,
plus both-path acceptance tests proving the `KFunction`/`KProperty`/`KMutableProperty`/`KClass`/`KCallable`
fallthrough and the measured `kotlin-reflect.jar` presence/absence boundary against a genuinely
Kettle-derived class); KREFLECT-04/05 remain Pending, carried to Phase 79. Zero orphaned requirements.*
