# Phase 62: Value-Class Deep-Cut - Context

**Gathered:** 2026-09-29
**Status:** Ready for research

<domain>
## Phase Boundary

Extend value-class support beyond VALCLASS-01/02's already-shipped narrow table-stakes mechanism
(erase-to-underlying at a DIRECT, non-nullable parameter/return position, primitive/`String` underlying
only) to cover: generic/nullable/`Any` position, non-primitive underlying, nesting, interface
implementation (`kotlin.time.Duration : Comparable<Duration>`), and `kotlin.Result` specifically.
**Requirements**: VALCLASS-03, VALCLASS-04, VALCLASS-05.

</domain>

<decisions>
## Implementation Decisions

This is a compiler-internals correctness phase, same mold as Phase 59/60/61 — no founder-level product
ambiguity. But this session's own pre-research investigation (below) found the ROADMAP's own goal-line
framing ("extend the VALCLASS-01/02 mechanism") likely undersells the real scope, mirroring the exact
pattern already found and corrected for Phase 61's INNER-02. **Research must confirm or correct this
before planning proceeds.**

### VALCLASS-01/02's mechanism cannot simply be "extended" — it structurally excludes every VALCLASS-03/04 shape today

Directly confirmed this session (2026-09-29), reading current code:

- `IrModuleExtractor.extractClass` (~L205-217) EXCLUDES every `@JvmInline value class` DECLARATION from
  extraction entirely (`!irClass.isValue` in its own `assume(...)` guard). Its own comment states the reason
  plainly: **"Kettle never models a value class's unboxed representation in `KClassDecl`/
  `KotlinToScala3Mapper`."** There is no real derived class for a value class anywhere in this codebase
  today — not a refused one, an ABSENT one.
- `Scala3TypeMapping.tableStakesValueClassUnderlying` (the VALCLASS-01/02 mechanism) only fires for a
  DIRECT (non-nested, non-nullable, non-`Any`) parameter/return-type reference, and only when the
  underlying type is a primitive or `String` (`VALUE_CLASS_UNDERLYING_ALLOWLIST`) with no extra supertype.
  It erases the reference to the underlying type at the call site with kotlinc's own mangled-name
  convention — the value class itself is never given a real Scala-side identity.
- Every OTHER value-class shape (generic position, nullable, `Any` position, nested, non-primitive
  underlying, ANY interface implementation) hits a blanket refuse in
  `Scala3TypeMapping.unrepresentableConstruct`/`unrepresentableReason` (`ref.isValueClass -> refuse`).

**Why this matters for scope**: `List<UserId>` (a value class in generic position) and
`kotlin.time.Duration : Comparable<Duration>` (interface implementation) BOTH require the value class to
exist as a real, nominally-addressable Scala-side type — you cannot erase `UserId` to its underlying
`String` inside `List<UserId>` (the list's own element type would silently become `List[String]`, losing
the distinction entirely) and you cannot implement `Comparable<Duration>` without `Duration` existing as a
real type to be the interface's own type argument. The erase-to-underlying trick that makes VALCLASS-01/02
work is fundamentally position-limited by construction, not merely narrow-by-policy — it cannot be
generalized by loosening a filter. VALCLASS-03/04 require building a genuinely new representational
capability: deriving a value class as a real Scala-side class matching kotlinc's actual compiled ABI
(private/synthetic constructor, a static `constructor-impl` factory returning the unboxed underlying value,
kotlinc's own undocumented parameter-position name-mangling for any function taking the value class
directly) — not extending the existing erase-to-underlying allowlist.

**Research's job**: confirm this reading against real kotlinc/scalac ground truth (get a real compiled
`@JvmInline value class` — including an interface-implementing one like a hand-written `Duration`-shaped
fixture — and `javap` its actual ABI), and determine concretely what deriving a real value-class
representation requires across the pipeline: `IrModuleExtractor`/`MetadataClassExtractor` (would need to
stop excluding `isValue` classes and instead extract a genuine, ABI-matching declaration),
`KotlinToScala3Mapper.kt`, and `Scala3TreePickler.kt`/`JvmDescriptors.kt` (the mangled-name convention and
box/unbox call shapes). Do not assume "extend VALCLASS-01/02" is sufficient framing — replace it with what
the ground truth actually requires.

### `kotlin.Result` — treat as its own fixture, per Pitfall 8, not folded into the general deep-cut mechanism

`.planning/research/PITFALLS.md` § Pitfall 8 ("Value-class deep-cut — `kotlin.Result` is compiler magic,
not an ordinary value class") is directly on point and must be read in full before planning. Its core
warning: `kotlin.Result<T>` LOOKS like just another interface-implementing/non-primitive-underlying value
class (so the ROADMAP backlog groups it alongside VALCLASS-03/04), but its real *usage* surface (suspend-call
outcome type, `runCatching`, `getOrThrow`) is far more special-cased in real Kotlin than a typical
user-defined value class, and it can collide with this project's ALREADY-SHIPPED v1.7 suspend-facade ABI
(`Continuation[T]`/`Future.fromSuspend`'s own `T | COROUTINE_SUSPENDED` union-return convention — a
DIFFERENT mechanism from `Result`'s own success/failure encoding). `VALCLASS-05`'s own requirement text
already names this interaction explicitly. Pitfall 8's prescribed approach: a dedicated
`suspend fun f(): Result<T>` fixture, tested against the real suspend-facade mechanism, sequenced as its
own plan within this phase rather than one more row in a generic fixture table.

### Claude's Discretion
- Whether VALCLASS-03 (generic/nullable/Any/nested) and VALCLASS-04 (interface implementation) end up as
  one combined "derive a real value-class representation" plan or two, once research clarifies the real
  ABI requirements.
- Exact new fixture/test shapes, following this project's own ground-truth-first methodology.
- Whether the full real-value-class-derivation capability is reachable within this phase's own budget, or
  should itself be split — flag honestly rather than force a fix that only covers the ROADMAP's one named
  example (`kotlin.time.Duration`) while leaving the general shape broken (this milestone's own recurring
  failure mode, per Pitfall 6/12/8 all).

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The phase's real spec — read in full, not skimmed
- `.planning/research/PITFALLS.md` § Pitfall 8 — the `kotlin.Result` scoping hazard; read in full.
- `.planning/REQUIREMENTS.md` — full `VALCLASS-03`, `VALCLASS-04`, `VALCLASS-05` text (Value-Class & Numeric
  Semantics section).
- `.planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/` (once closed) — Phase
  61's own VALCLASS-06 finding (whether `List<UserId>` already works via some other mechanism this session
  did not find) directly bears on this phase's own starting point; do not duplicate investigation, read its
  RESEARCH.md/closing evidence first.

### Prior findings this phase must build on
- Wherever VALCLASS-01/02 were originally shipped (locate during research — the `tableStakesValueClassUnderlying`
  mechanism's own commit history) — the existing table-stakes erase-to-underlying approach and exactly why
  it is structurally position-limited (see Decisions above).
- `.planning/research/unsupported-construct-triage.md` — any existing triage entries for value-class shapes
  beyond the table-stakes case.

### Existing code to understand before touching
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (~L205-217) — the
  `!irClass.isValue` extraction exclusion and its own KDoc explaining why.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — `tableStakesValueClassUnderlying`
  (~L396), `VALUE_CLASS_UNDERLYING_ALLOWLIST` (~L358), `unrepresentableConstruct`/`unrepresentableReason`'s
  `ref.isValueClass` refuse branches (~L264-326) — the exact current boundary this phase must move.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — `KTypeRef.isValueClass`,
  `valueClassUnderlying`, `valueClassHasExtraSupertype` fields and their own KDoc (already documents the
  measured real-ABI hazards: private/synthetic `<init>`, static `constructor-impl` factory, parameter-position
  name mangling).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (~L1182, ~L1234) — the two call
  sites currently using `tableStakesValueClassUnderlying` (return type, value parameter).

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable assets
- Phase 57/59/60/61's ground-truth-first methodology — apply identically: a real kotlinc-compiled,
  `javap`-verified interface-implementing value class (e.g. a hand-written `Duration`-shaped fixture) before
  any derivation code is designed.
- `KTypeRef.isValueClass`/`valueClassUnderlying`/`valueClassHasExtraSupertype`'s existing KDoc already
  documents several of the measured real-ABI hazards (private/synthetic constructor, mangled parameter
  names) — read before assuming these are unknowns to re-derive.

### Established patterns
- Guard-and-test pairing (Phase 59/60's narrowing-test precedent): whichever refuse this phase narrows
  needs a dedicated test pinning the new accept/refuse boundary, not just one acceptance test per named
  ROADMAP example.
- This project's "measured, not forced" verdict discipline — if the full real-ABI derivation proves too
  large or risky for one phase, say so plainly rather than force a partial fix that looks complete.

### Integration points
- `Scala3TreePickler.kt` and `JvmDescriptors.kt` are the likely downstream integration points for a real
  value-class derivation (mangled-name emission, box/unbox call shapes) — both were heavily touched by
  Phase 60's own class-level type-parameter work; read their current state, not a stale mental model.

</code_context>

<specifics>
## Specific Ideas

No specific product references — this phase's shape (correctness against real kotlinc's compiled value-class
ABI) is entirely determined by the three requirements' own success criteria and Pitfall 8, not by a
stylistic or UX preference.

</specifics>

<deferred>
## Deferred Ideas

None new — if research confirms the full real-value-class-derivation capability is larger than one phase's
budget, Claude's Discretion above already covers splitting it; that is a planning-time call, not a deferred
idea to record here.

</deferred>

---

*Phase: 62-value-class-deep-cut*
*Context gathered: 2026-09-29*
